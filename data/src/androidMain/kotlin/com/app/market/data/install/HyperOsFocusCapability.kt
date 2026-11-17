package com.app.market.data.install

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.Settings

// HyperOS 焦点通知 / 超级岛能力探测；查询耗时，结果由调用方缓存。
object HyperOsFocusCapability {

    enum class FocusMode { OS2, OS3, OS4 }

    fun protocolVersion(context: Context): Int =
        runCatching {
            Settings.System.getInt(context.contentResolver, FOCUS_PROTOCOL_KEY, 0)
        }.getOrDefault(0)

    fun supportsIsland(): Boolean =
        runCatching {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getDeclaredMethod("getBoolean", String::class.java, Boolean::class.javaPrimitiveType)
            method.invoke(null, ISLAND_FEATURE_KEY, false) as Boolean
        }.getOrDefault(false)

    fun hasFocusPermission(context: Context): Boolean =
        runCatching {
            val extras = Bundle().apply { putString("package", context.packageName) }
            context.contentResolver.call(FOCUS_PERMISSION_AUTHORITY, "canShowFocus", null, extras)
                ?.getBoolean("canShowFocus", false) ?: false
        }.getOrDefault(false)

    /** 设备是否支持焦点通知 / 超级岛（不查权限）；用于设置项显隐。 */
    fun supportsFocus(context: Context): Boolean {
        val protocol = protocolVersion(context)
        if (protocol == 2) return true
        if (!supportsIsland()) return false
        // OS4 部分机型读不到 notification_focus_protocol，用系统大版本兜底
        return protocol >= 3 || osMajorVersion() >= 4
    }

    /** 是否为带岛胶囊的超级岛（OS3 / OS4）模式；OS2 仅焦点通知无岛，用于设置项措辞。 */
    fun isIslandMode(context: Context): Boolean {
        if (!supportsIsland()) return false
        return protocolVersion(context) >= 3 || osMajorVersion() >= 4
    }

    /** Android 16 的「实时通知」权限；未授予时系统不会把通知渲染成实时活动/超级岛。 */
    fun canPostPromoted(context: Context): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 36) {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .canPostPromotedNotifications()
        } else {
            false
        }
    }.getOrDefault(false)

    data class Snapshot(
        val protocol: Int,
        val supportsIsland: Boolean,
        val hasPermission: Boolean,
        val promoted: Boolean,
        /** HyperOS 大版本号（OS4.0 → 4）；读不到为 0。 */
        val osMajor: Int = 0,
    ) {
        /**
         * 模板族选择。
         *
         * 上游 focus-api 只有 V2/V3 两套模板，OS4 没有独立模板，仍需走 V3；
         * 但 OS4 对岛胶囊、展开态解析更严格，所以单独标记出来，
         * 便于按系统版本走不同细节，而不是一律当 OS3。
         */
        val mode: FocusMode? = when {
            supportsIsland && (protocol >= 4 || osMajor >= 4) -> FocusMode.OS4
            protocol >= 3 && supportsIsland -> FocusMode.OS3
            protocol == 2 -> FocusMode.OS2
            else -> null
        }
    }

    fun probe(context: Context): Snapshot = Snapshot(
        protocol = protocolVersion(context),
        supportsIsland = supportsIsland(),
        hasPermission = hasFocusPermission(context),
        promoted = canPostPromoted(context),
        osMajor = osMajorVersion(),
    )

    /**
     * HyperOS 大版本号：优先读 ro.mi.os.version.name（如 "OS4.0"），
     * 读不到再退回 ro.mi.os.version.incremental（如 "OS4.0.6.0.XPMCNXM"）。
     */
    fun osMajorVersion(): Int = runCatching {
        val name = readSystemProperty("ro.mi.os.version.name")
            .ifEmpty { readSystemProperty("ro.mi.os.version.incremental") }
        OS_MAJOR_REGEX.find(name)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }.getOrDefault(0)

    private fun readSystemProperty(key: String): String = runCatching {
        val clazz = Class.forName("android.os.SystemProperties")
        val get = clazz.getMethod("get", String::class.java)
        get.invoke(null, key) as? String ?: ""
    }.getOrDefault("")

    private const val FOCUS_PROTOCOL_KEY = "notification_focus_protocol"
    private const val ISLAND_FEATURE_KEY = "persist.sys.feature.island"
    private const val FOCUS_PERMISSION_AUTHORITY = "miui.statusbar.notification.public"

    /** 从 "OS4.0" / "OS4.0.6.0.XPMCNXM" 里取大版本号。 */
    private val OS_MAJOR_REGEX = Regex("""OS(\d+)""")
}
