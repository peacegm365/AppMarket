package com.app.market.install

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.Notification
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import com.app.market.R
import com.app.market.data.install.HyperOsFocusCapability
import com.app.market.domain.diagnostic.AppLog
import com.app.market.domain.model.download.DownloadPhase
import com.app.market.domain.model.download.DownloadState
import com.app.market.domain.repository.DownloadRepository
import com.app.market.domain.repository.InstallerPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * 安装通知的唯一出口：决定「什么时候发、发哪一种」。
 *
 * 四种档位（设置 - 下载与安装 - 下载通知，存储键 download_notification_style）：
 * - OFF    什么通知都不发（任务仍在前台服务里跑）；
 * - NORMAL 普通进度条通知；
 * - LIVE   Android 16 Live Update（实时通知），不挂超级岛载荷；
 * - ISLAND 挂焦点通知载荷（超级岛），且不申请 Live Update，二者互斥。
 *
 * 进程级单例，生命周期长于 InstallForegroundService，以便提交安装后才到达的终态
 * （成功 / 失败）在后台仍能通知到用户。
 */
@SuppressLint("MissingPermission")
internal class InstallNotificationCoordinator(
    private val context: Context,
    private val downloads: DownloadRepository,
    private val preferences: InstallerPreferencesRepository,
    private val firewall: XmsfFirewallGate,
    private val icons: NotificationIconLoader,
) {
    private data class TrackedTask(val displayName: String, val phase: DownloadPhase, val icon: String)

    private data class FocusDecision(val mode: HyperOsFocusCapability.FocusMode, val needsBypass: Boolean)

    private sealed interface Event {
        data class States(val states: Map<String, DownloadState>) : Event
        data class Installed(val packageName: String) : Event
    }

    private val notificationManager = NotificationManagerCompat.from(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val tracked = HashMap<String, TrackedTask>()
    private val confirmIntents = ConcurrentHashMap<String, Intent>()
    private val userAborted = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var foregroundActive = false

    /**
     * 前台服务在 onStartCommand 里注入：把通知交回 startForeground 更新。
     *
     * 进度通知与 FGS 通知是同一个 id，用 notify 去替换「已经被 startForeground 注册过」的
     * 那条通知，系统会连同附加载荷一起丢弃（现象：选了档却没有通知）。
     */
    @Volatile
    var foregroundUpdater: ((Notification) -> Unit)? = null

    // 档位缓存：设置改完立刻生效，但不必每帧都读一次存储
    @Volatile
    private var styleCache: NotificationStyle? = null

    @Volatile
    private var styleCacheAt = 0L

    // 焦点通知能力快照（协议版本 / 岛支持 / 权限 / 实时通知授权）
    @Volatile
    private var capabilitySnapshot: HyperOsFocusCapability.Snapshot? = null

    @Volatile
    private var lastCapabilityProbe = 0L

    private var lastSignature: List<String>? = null
    private var lastPhaseSignature: List<String>? = null
    private var lastOngoingTime = 0L

    enum class NotificationStyle { OFF, NORMAL, LIVE, ISLAND }

    init {
        InstallNotifications.createChannels(context)
        // 预热档位缓存，让 startForeground 的首次通知就用正确形态（避免类型切换）
        scope.launch { notificationStyle() }
        scope.launch { firewall.sweepLeakedRule() }
        scope.launch {
            merge(
                downloads.states.map { Event.States(it) },
                downloads.installedPackages.map { Event.Installed(it) },
            ).collect { event ->
                when (event) {
                    is Event.States -> onStates(event.states)
                    is Event.Installed -> onInstalled(event.packageName)
                }
            }
        }
    }

    /**
     * 前台服务启动时用的占位通知。
     *
     * 刻意做成「与当前档位一致」的形态：如果先发普通进度、随后再换成带岛载荷的同 id 通知，
     * 系统会把它当成类型变化而丢弃整条通知。
     */
    fun foregroundNotification(): Notification {
        val active = downloads.states.value.values
            .filter { it.phase in ActivePhases }
            .sortedBy { it.packageName }
        if (active.isEmpty()) return InstallNotifications.preparing(context)
        val style = styleCache ?: NotificationStyle.ISLAND
        val content = InstallNotifications.ongoingContent(context, active)
        val builder = InstallNotifications.ongoing(
            context,
            content,
            promoteLiveUpdate = style == NotificationStyle.LIVE,
        )
        if (style == NotificationStyle.ISLAND) {
            val snapshot = capabilitySnapshot ?: HyperOsFocusCapability.probe(context).also {
                capabilitySnapshot = it
                lastCapabilityProbe = SystemClock.elapsedRealtime()
            }
            snapshot.mode?.let { mode ->
                builder.addExtras(
                    MiIslandExtras.build(
                        context = context,
                        mode = mode,
                        title = content.title,
                        content = content.text,
                        percent = content.percent,
                        capsuleStatus = content.capsuleStatus,
                        actions = content.cancelablePackage?.let { packageName ->
                            listOf(
                                MiIslandExtras.Action(
                                    key = "miui_action_cancel",
                                    title = context.getString(R.string.notif_action_cancel),
                                    pendingIntent = InstallNotifications.cancelIntent(context, packageName),
                                )
                            )
                        } ?: emptyList(),
                    )
                )
            }
        }
        return builder.build()
    }

    fun onForegroundChanged(active: Boolean) {
        foregroundActive = active
        if (active) {
            lastSignature = null
            lastPhaseSignature = null
            lastOngoingTime = 0L
            // 重探能力：用户可能刚在系统里授予焦点通知 / 实时通知权限
            if (SystemClock.elapsedRealtime() - lastCapabilityProbe > CAPABILITY_PROBE_INTERVAL_MS) {
                capabilitySnapshot = null
            }
        } else {
            // 服务收尾：只有确实没有活动任务时才撤通知。
            // 之前这里无条件 cancel，导致「退出应用 → 通知消失 → 再补发」，
            // 系统对同一条通知反复重建，岛就时有时无。
            val hasActive = downloads.states.value.values.any { it.phase in ActivePhases }
            if (!hasActive) {
                notificationManager.cancel(InstallNotifications.ONGOING_ID)
            }
        }
    }

    /** 前台服务启动后主动补发一次，确保刚点下载就回桌面时岛也在。 */
    suspend fun refreshOngoing() {
        val active = downloads.states.value.values
            .filter { it.phase in ActivePhases }
            .sortedBy { it.packageName }
        updateOngoing(active, force = true)
    }

    /** 前台直接拉起系统确认页；后台或拉起失败时改发通知让用户点回，返回是否已拉起。 */
    suspend fun handleUserConfirmation(packageName: String, displayName: String, confirmIntent: Intent?): Boolean {
        confirmIntent?.let { confirmIntents[packageName] = it }
        if (confirmIntent != null && appInForeground()) {
            val launched = runCatching {
                context.startActivity(Intent(confirmIntent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (launched) return true
        }
        if (notificationStyle() == NotificationStyle.OFF) return false
        val icon = downloads.states.value[packageName]?.icon?.let { icons.remoteIcon(it) }
        notify(
            InstallNotifications.alertId(packageName),
            InstallNotifications.awaitingConfirm(context, displayName, confirmIntent, icon),
            needsBypass = false,
        )
        return false
    }

    /** 用户在系统确认页主动取消：抑制紧随其后的失败态通知。 */
    fun onUserAborted(packageName: String) {
        userAborted.add(packageName)
    }

    private suspend fun onStates(states: Map<String, DownloadState>) {
        var phaseChanged = false
        states.forEach { (packageName, state) ->
            val previous = tracked[packageName]?.phase
            tracked[packageName] = TrackedTask(state.displayName, state.phase, state.icon)
            if (previous != state.phase) {
                phaseChanged = true
                onPhaseTransition(packageName, previous, state)
            }
        }
        // 已从状态表消失且不再等待系统安装结果的条目直接清理
        tracked.entries.removeAll { (packageName, task) ->
            packageName !in states && task.phase !in PendingResultPhases
        }
        // 阶段变化（开始下载 / 转入安装）立刻发一次，不等节流：
        // 通知在应用还处于前台时就已经存在，退出瞬间系统直接拿现成通知渲染胶囊。
        updateOngoing(
            states.values.filter { it.phase in ActivePhases }.sortedBy { it.packageName },
            force = phaseChanged,
        )
    }

    private suspend fun onPhaseTransition(packageName: String, previous: DownloadPhase?, state: DownloadState) {
        when (state.phase) {
            DownloadPhase.QUEUED, DownloadPhase.DOWNLOADING, DownloadPhase.INSTALLING -> {
                // 重试 / 新任务：清掉遗留的确认或失败通知
                cancelAlert(packageName)
                userAborted.remove(packageName)
            }

            DownloadPhase.FAILED -> postFailure(state)

            DownloadPhase.DOWNLOADED -> when {
                state.errorMessage.isNotBlank() -> postFailure(state)
                previous == DownloadPhase.QUEUED || previous == DownloadPhase.DOWNLOADING -> {
                    val icon = icons.remoteIcon(state.icon)
                    postAlert(
                        packageName = packageName,
                        notification = InstallNotifications.downloadComplete(context, state.displayName, icon),
                        islandTitle = state.displayName,
                        islandContent = context.getString(R.string.notif_download_complete),
                        icon = icon,
                        dismissAfterSeconds = InstallNotifications.AUTO_HIDE_SECONDS,
                    )
                }

                // 用户从等待确认态取消：只撤掉确认通知
                else -> cancelAlert(packageName)
            }

            DownloadPhase.PAUSED -> cancelAlert(packageName)
            DownloadPhase.AWAITING_USER_ACTION -> Unit // 确认通知由 handleUserConfirmation 负责
        }
    }

    private suspend fun onInstalled(packageName: String) {
        val task = tracked.remove(packageName) ?: return
        confirmIntents.remove(packageName)
        userAborted.remove(packageName)
        if (appInForeground()) {
            cancelAlert(packageName)
            return
        }
        val icon = icons.installedIcon(packageName) ?: icons.remoteIcon(task.icon)
        postAlert(
            packageName = packageName,
            notification = InstallNotifications.installSuccess(context, packageName, task.displayName, icon),
            islandTitle = task.displayName,
            islandContent = context.getString(R.string.notif_install_success),
            icon = icon,
            dismissAfterSeconds = InstallNotifications.AUTO_HIDE_SECONDS,
        )
    }

    private suspend fun postFailure(state: DownloadState) {
        confirmIntents.remove(state.packageName)
        if (userAborted.remove(state.packageName) || appInForeground()) {
            cancelAlert(state.packageName)
            return
        }
        val icon = icons.remoteIcon(state.icon)
        postAlert(
            packageName = state.packageName,
            notification = InstallNotifications.installFailed(context, state.displayName, state.errorMessage, icon),
            islandTitle = state.displayName,
            islandContent = state.errorMessage.ifBlank { context.getString(R.string.notif_install_failed) },
            icon = icon,
        )
    }

    private suspend fun updateOngoing(active: List<DownloadState>, force: Boolean = false) {
        // 不依赖前台服务是否在跑：只要有活动任务，通知就常驻。
        // 应用在前台/后台走同一条路径，退出应用时系统直接用现成通知渲染胶囊，没有补发延迟。
        if (active.isEmpty()) return
        val style = notificationStyle()
        if (style == NotificationStyle.OFF) return

        val signature = active.map { "${it.packageName}:${it.phase}:${it.progress}" }
        if (!force && signature == lastSignature) return
        val phaseSignature = active.map { "${it.packageName}:${it.phase}" }
        val now = SystemClock.elapsedRealtime()
        // 同一阶段内的进度更新限速，避免高频 notify 被系统丢弃更新
        if (!force && phaseSignature == lastPhaseSignature && now - lastOngoingTime < ONGOING_MIN_INTERVAL_MS) return
        lastSignature = signature
        lastPhaseSignature = phaseSignature
        lastOngoingTime = now

        val content = InstallNotifications.ongoingContent(context, active)
        val appIcon = content.iconUrl.takeIf { it.isNotBlank() }?.let { icons.remoteIcon(it) }

        // 只有 ISLAND 档才探测/挂焦点载荷；其余档位完全不碰（关掉开关就得真的不挂）
        val focus = if (style == NotificationStyle.ISLAND) resolveFocus() else null
        val promoteLiveUpdate = style == NotificationStyle.LIVE
        val builder = InstallNotifications.ongoing(context, content, appIcon, promoteLiveUpdate)
        if (focus != null) {
            builder.addExtras(
                MiIslandExtras.build(
                    context = context,
                    mode = focus.mode,
                    title = content.title,
                    content = content.text,
<<<<<<< HEAD
                    percent = content.percent?.toInt(),
                    float = false,
                    appIcon = appIcon,
=======
                    percent = content.percent,
>>>>>>> 4fd553c (fix: 通知常驻（前台也发，退出即刻有胶囊/岛）+ OS4 支持 + 依赖同步（未发版）)
                    capsuleStatus = content.capsuleStatus,
                    appIcon = appIcon,
                    actions = content.cancelablePackage?.let { packageName ->
                        listOf(
                            MiIslandExtras.Action(
                                key = "miui_action_cancel",
                                title = context.getString(R.string.notif_action_cancel),
                                pendingIntent = InstallNotifications.cancelIntent(context, packageName),
                            )
                        )
                    } ?: emptyList(),
                )
            )
        }
        AppLog.log(
            "Ongoing: style=$style percent=${content.percent} phase=${content.capsuleStatus} " +
                "focus=${focus?.mode ?: "none"} live=$promoteLiveUpdate"
        )
        notify(InstallNotifications.ONGOING_ID, builder.build(), focus?.needsBypass == true)
    }

    private suspend fun postAlert(
        packageName: String,
        notification: Notification,
        islandTitle: String,
        islandContent: String,
        icon: Bitmap? = null,
        dismissAfterSeconds: Int? = null,
    ) {
        val style = notificationStyle()
        if (style == NotificationStyle.OFF) return
        val focus = if (style == NotificationStyle.ISLAND) resolveFocus() else null
        if (focus != null) {
            notification.extras.putAll(
                MiIslandExtras.build(
                    context = context,
                    mode = focus.mode,
                    title = islandTitle,
                    content = islandContent,
                    percent = null,
                    capsuleStatus = islandContent,
                    float = true,
                    appIcon = icon,
                    dismissAfterSeconds = dismissAfterSeconds,
                )
            )
        }
        notify(InstallNotifications.alertId(packageName), notification, focus?.needsBypass == true)
    }

    private suspend fun notify(id: Int, notification: Notification, needsBypass: Boolean) {
        if (!notificationManager.areNotificationsEnabled()) {
            AppLog.log("Notify: id=$id 通知被系统关闭，跳过")
            return
        }
        AppLog.log("Notify: id=$id bypass=$needsBypass fgs=$foregroundActive")
        val updater = foregroundUpdater
        if (id == InstallNotifications.ONGOING_ID && foregroundActive && updater != null) {
            val updated = runCatching { updater(notification) }
            if (updated.isSuccess) return
            AppLog.log("Notify: startForeground 更新失败，回退 notify - ${updated.exceptionOrNull()?.message}")
        }
        if (needsBypass && firewall.available()) {
            firewall.blockDuring { notificationManager.notify(id, notification) }
        } else {
            notificationManager.notify(id, notification)
        }
    }

    /** 当前档位；设置改动后 5 秒内跟随（缓存只是省存储读取，不是状态机）。 */
    private suspend fun notificationStyle(): NotificationStyle {
        val now = SystemClock.elapsedRealtime()
        styleCache?.let { cached ->
            if (now - styleCacheAt < STYLE_CACHE_TTL_MS) return cached
        }
        val raw = runCatching { preferences.downloadNotificationStyle() }.getOrDefault("island")
        val style = when (raw.lowercase()) {
            "off" -> NotificationStyle.OFF
            "normal" -> NotificationStyle.NORMAL
            "live" -> NotificationStyle.LIVE
            else -> NotificationStyle.ISLAND
        }
        styleCache = style
        styleCacheAt = now
        AppLog.log("Style: raw=$raw -> $style")
        return style
    }

    /**
     * 探测焦点通知能力。
     *
     * 不申请也不检查「运行时授权」：这条链路在用户设备上由模块解限，靠的就是
     * 「下载与安装进度」这条通知渠道，载荷发出去由系统决定渲染成岛还是忽略。
     */
    private suspend fun resolveFocus(): FocusDecision? {
        val snapshot = capabilitySnapshot ?: HyperOsFocusCapability.probe(context).also {
            capabilitySnapshot = it
            lastCapabilityProbe = SystemClock.elapsedRealtime()
        }
        AppLog.log(
            "Focus: protocol=${snapshot.protocol} osMajor=${snapshot.osMajor} island=${snapshot.supportsIsland} " +
                "perm=${snapshot.hasPermission} promoted=${snapshot.promoted} mode=${snapshot.mode}"
        )
        val mode = snapshot.mode ?: return null
        return FocusDecision(mode, needsBypass = !snapshot.hasPermission)
    }

    private fun cancelAlert(packageName: String) {
        notificationManager.cancel(InstallNotifications.alertId(packageName))
    }

    private fun appInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private companion object {
        const val ONGOING_MIN_INTERVAL_MS = 500L
        const val CAPABILITY_PROBE_INTERVAL_MS = 60_000L
        const val STYLE_CACHE_TTL_MS = 5_000L
        val ActivePhases = setOf(DownloadPhase.QUEUED, DownloadPhase.DOWNLOADING, DownloadPhase.INSTALLING)
        val PendingResultPhases = setOf(DownloadPhase.INSTALLING, DownloadPhase.AWAITING_USER_ACTION)
    }
}
