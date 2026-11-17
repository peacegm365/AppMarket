package com.app.market.data.remote.google

/** 桌面端没有 Android Build：返回空表，继续用预置指纹。 */
<<<<<<< HEAD
internal actual fun localDeviceBuildProperties(): Map<String, String> = emptyMap()
=======
internal actual fun localDeviceBuildProperties(): Map<String, String> = emptyMap()

/** 桌面端没有真机硬件配置：返回空表，继续用预置值。 */
internal actual fun localDeviceDeliveryConfig(): Map<String, String> = emptyMap()
>>>>>>> 4fd553c (fix: 通知常驻（前台也发，退出即刻有胶囊/岛）+ OS4 支持 + 依赖同步（未发版）)
