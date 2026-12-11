package com.app.market.platform

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.app.market.domain.model.market.AppSource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The enabled launcher component is the persisted identity. UI state mirrors it. */
object AndroidLauncherIdentity {
    data class Choice(val source: AppSource?, val badged: Boolean = false, val appStore: Boolean = false) {
        val isOriginal: Boolean get() = source == null && !appStore
        val key: String get() = if (appStore) "app-store" else source?.token ?: "original"
        val base: Choice get() = if (badged) copy(badged = false) else this
        internal val className: String
            get() {
                val id = if (appStore) "AppStore" else when (source) {
                    null -> return "com.app.market.LauncherDefault"
                    AppSource.FDROID -> "Fdroid"
                    AppSource.XIAOMI -> "Xiaomi"
                    AppSource.GOOGLE -> "GooglePlay"
                    else -> "Source" + source.name
                }
                return "com.app.market.Launcher" + id + if (badged) "Badged" else "Trial"
            }
        fun withBadge(enabled: Boolean) = if (isOriginal) ORIGINAL else copy(badged = enabled)
        companion object { val ORIGINAL = Choice(null); val APP_STORE = Choice(null, appStore = true) }
    }

    private val selected = MutableStateFlow<Choice?>(null)
    val current = selected.asStateFlow()

    fun isEnabled(context: Context): Boolean =
        context.packageName.endsWith(".dotdebug") && runCatching { iconInfo(context, Choice.ORIGINAL) }.isSuccess

    fun refresh(context: Context) {
        selected.value = if (isEnabled(context)) {
            availableChoices(context).firstOrNull { choice ->
                context.packageManager.getComponentEnabledSetting(component(context, choice)) ==
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } ?: Choice.ORIGINAL
        } else null
    }

    fun availableChoices(context: Context): List<Choice> =
        if (!isEnabled(context)) emptyList() else buildList {
            add(Choice.ORIGINAL)
            (AppSource.UpdateSourceOptions.map { Choice(it) } + Choice.APP_STORE).forEach { choice ->
                for (badged in listOf(false, true)) {
                    val candidate = choice.withBadge(badged)
                    if (runCatching { iconInfo(context, candidate) }.isSuccess) add(candidate)
                }
            }
        }

    fun switchTo(context: Context, choice: Choice): Boolean = runCatching {
        if (choice !in availableChoices(context)) return@runCatching false
        refresh(context)
        val previous = selected.value ?: return@runCatching false
        if (choice == previous) return@runCatching true
        val pm = context.packageManager
        val target = component(context, choice)
        val old = component(context, previous)
        val enabled = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        val disabled = PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val flags = PackageManager.DONT_KILL_APP
        if (Build.VERSION.SDK_INT >= 33) {
            pm.setComponentEnabledSettings(
                listOf(
                    PackageManager.ComponentEnabledSetting(target, enabled, flags),
                    PackageManager.ComponentEnabledSetting(old, disabled, flags),
                ),
            )
        } else {
            val priorTargetSetting = pm.getComponentEnabledSetting(target)
            pm.setComponentEnabledSetting(target, enabled, flags)
            try {
                pm.setComponentEnabledSetting(old, disabled, flags)
            } catch (failure: Exception) {
                pm.setComponentEnabledSetting(target, priorTargetSetting, flags)
                throw failure
            }
        }
        refresh(context)
        selected.value == choice
    }.getOrDefault(false)

    fun painter(context: Context, choice: Choice?): BitmapPainter? {
        if (choice == null) return null
        return runCatching {
            BitmapPainter(iconInfo(context, choice).loadIcon(context.packageManager).toBitmap(256, 256).asImageBitmap())
        }.getOrNull()
    }

    /** Use the same Market ribbon as the launcher, without replacing the base preview. */
    fun marketRibbonPainter(context: Context): BitmapPainter? = runCatching {
        val id = context.resources.getIdentifier("ic_grid_market_ribbon", "drawable", context.packageName)
        if (id == 0) null
        else BitmapPainter(context.getDrawable(id)?.toBitmap(256, 256)?.asImageBitmap() ?: return@runCatching null)
    }.getOrNull()

    @Suppress("DEPRECATION")
    fun syncRecentTask(activity: Activity, choice: Choice?) {
        if (choice == null) return
        runCatching {
            val info = iconInfo(activity, choice)
            val label = activity.applicationInfo.loadLabel(activity.packageManager).toString()
            val description = when {
                Build.VERSION.SDK_INT >= 33 ->
                    ActivityManager.TaskDescription.Builder().setLabel(label).setIcon(info.iconResource).build()
                Build.VERSION.SDK_INT >= 28 ->
                    ActivityManager.TaskDescription(label, info.iconResource)
                else -> ActivityManager.TaskDescription(label, info.loadIcon(activity.packageManager).toBitmap(144, 144))
            }
            activity.setTaskDescription(description)
        }
    }

    @Suppress("DEPRECATION")
    private fun iconInfo(context: Context, choice: Choice) = context.packageManager.getActivityInfo(
        component(context, choice),
        PackageManager.MATCH_DISABLED_COMPONENTS,
    )

    private fun component(context: Context, choice: Choice) = ComponentName(context.packageName, choice.className)
}
