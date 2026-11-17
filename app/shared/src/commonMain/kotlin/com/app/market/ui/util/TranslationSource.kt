package com.app.market.ui.util

import com.app.market.domain.model.market.AppDetail
import com.app.market.domain.model.market.AppSource
import com.app.market.domain.model.market.ModuleRelease

/** HTML → 纯文本：翻译接口只吃文本，标签/脚本先清掉。 */
fun htmlToPlainText(html: String): String {
    if (html.isBlank()) return ""
    var text = html
    text = text.replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
    text = text.replace(Regex("(?i)<br\\s*/?>"), "\n")
    text = text.replace(Regex("(?i)</p>"), "\n")
    text = text.replace(Regex("(?s)<[^>]+>"), " ")
    text = text
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;quot;", "\u0022")
        .replace("&#39;", "'")
    text = text.replace(Regex("[ \\t]+"), " ")
    text = text.replace(Regex(" *\n *"), "\n")
    text = text.replace(Regex("\n{3,}"), "\n\n")
    return text.trim()
}

/**
 * 详情页要翻译的内容：
 * - 仓库来源（GitHub / LSPosed）：Releases 页签翻版本说明，其余翻 README
 * - 普通来源：简介 + 详情 + 更新日志
 */
fun detailTranslationSource(
    detail: AppDetail,
    releasesTab: Boolean,
    releases: List<ModuleRelease>,
): String {
    if (detail.app.source in AppSource.RepositorySources) {
        if (releasesTab) {
            val text = releases.take(6).joinToString("\n\n") { release ->
                buildString {
                    append(release.tagName.ifBlank { release.name })
                    val log = htmlToPlainText(release.changeLog)
                    if (log.isNotBlank()) {
                        append('\n')
                        append(log)
                    }
                }
            }
            if (text.isNotBlank()) return text
        }
        val readme = htmlToPlainText(detail.introductionHtml)
        if (readme.isNotBlank()) return readme
    }
    return listOf(detail.brief, detail.introduction, detail.changeLog)
        .map { htmlToPlainText(it) }
        .filter { it.isNotBlank() }
        .joinToString("\n\n")
}
