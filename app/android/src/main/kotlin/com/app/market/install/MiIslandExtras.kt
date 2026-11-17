package com.app.market.install

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import com.app.market.R
import com.app.market.data.install.HyperOsFocusCapability.FocusMode
import com.xzakota.hyper.notification.focus.FocusNotification

/**
 * 超级岛 / 焦点通知载荷（miui.focus.param）。
 *
 * 结构取自「最初能正常显示」的那版，不要随意删组件：
 * - bigIslandArea：左侧 图文组件5（图标 + 短状态词），有进度时用 progressTextInfo 画环，
 *   无进度时右侧放短状态词；
 * - smallIslandArea：胶囊收缩态，缺了系统拿不到小岛形态；
 * - chatInfo：下拉展开的正文，缺了整条焦点通知会被判为不可渲染而丢弃。
 *
 * 模板编号：OS3 用 buildV3（带岛胶囊），OS2 用 buildV2（仅焦点通知）。
 */
internal object MiIslandExtras {

    data class Action(
        val key: String,
        val title: String,
        val pendingIntent: PendingIntent,
    )

    fun build(
        context: Context,
        mode: FocusMode,
        title: String,
        content: String,
        percent: Int?,
        capsuleStatus: String? = null,
        float: Boolean = false,
        appIcon: Bitmap? = null,
        dismissAfterSeconds: Int? = null,
        actions: List<Action> = emptyList(),
    ): Bundle = when (mode) {
        // 上游 focus-api（xzakota/HyperNotification，main 分支）只有两套模板：
        // FocusTemplate(V2) 与 FocusTemplateV3(V3，继承 V2 全部字段并增加 iconTextInfo/
        // multiProgressInfo/island 等)，没有 V4。OS4 的超级岛仍由 V3 模板承载，
        // 但系统对胶囊/展开态解析更严格，所以单独标记模式，结构不做任何删减。
        FocusMode.OS3, FocusMode.OS4 -> FocusNotification.buildV3 {
            val logo = createPicture("key_logo", Icon.createWithResource(context, R.drawable.ic_launcher))
            val avatar = appIcon?.let { createPicture("key_avatar", Icon.createWithBitmap(it)) } ?: logo

            islandFirstFloat = float
            enableFloat = float
            updatable = true
            ticker = title
            tickerPic = logo

            island {
                islandProperty = 1
                dismissAfterSeconds?.let { islandTimeout = it }
                bigIslandArea {
                    // 左侧：图标 + 短状态词（type=5 图文组件，picInfo type=4 为应用图标）
                    imageTextInfoLeft {
                        type = 5
                        picInfo {
                            type = 4
                            pic = avatar
                        }
                        textInfo {
                            this.title = (capsuleStatus ?: content).ifEmpty { title }
                        }
                    }
                    if (percent != null) {
                        // 进度环 + 数字百分比：数字单独占一行，宽度固定，不会随位数抖动
                        progressTextInfo {
                            textInfo {
                                this.title = percent.toString()
                                this.content = "%"
                            }
                            progressInfo {
                                isCCW = true
                                progress = percent
                            }
                        }
                    } else {
                        imageTextInfoRight {
                            type = 2
                            textInfo {
                                this.title = (capsuleStatus ?: content).ifEmpty { title }
                            }
                        }
                    }
                }
                smallIslandArea {
                    picInfo {
                        type = 1
                        pic = avatar
                    }
                }
            }

            // 展开态正文：缺这一块焦点通知不成立
            chatInfo {
                this.title = title
                this.content = content.ifEmpty { " " }
                picProfile = avatar
                picProfileDark = avatar
            }

            // 进度组件与按钮组件互斥：有进度优先画进度，否则才挂按钮
            if (percent != null) {
                multiProgressInfo {
                    progress = percent
                }
            } else if (actions.isNotEmpty()) {
                textButton {
                    actions.take(2).forEach { item ->
                        addActionInfo {
                            val nativeAction = Notification.Action.Builder(
                                Icon.createWithResource(context, R.drawable.ic_launcher),
                                item.title,
                                item.pendingIntent,
                            ).build()
                            action = createAction(item.key, nativeAction)
                            actionTitle = item.title
                        }
                    }
                }
            }
        }

        FocusMode.OS2 -> FocusNotification.buildV2 {
            val logo = createPicture("key_logo", Icon.createWithResource(context, R.drawable.ic_launcher))
            val avatar = appIcon?.let { createPicture("key_avatar", Icon.createWithBitmap(it)) } ?: logo

            enableFloat = float
            updatable = true
            ticker = title
            tickerPic = logo

            chatInfo {
                this.title = title
                this.content = content.ifEmpty { " " }
                picProfile = avatar
                picProfileDark = avatar
            }
            if (percent != null) {
                progressInfo {
                    progress = percent
                }
            }
            picInfo {
                type = 1
                pic = logo
                picDark = logo
            }
        }
    }
}