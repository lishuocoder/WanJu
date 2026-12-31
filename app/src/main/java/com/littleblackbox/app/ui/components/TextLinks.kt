package com.littleblackbox.app.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 应用内打开外部链接的入口：由根布局提供，点击正文 / 评论 / 消息里的链接时通过它打开内置网页页，
 * 而不是跳转系统浏览器。为 null 时（例如预览或未提供根布局的场景）文本中的链接不做可点击处理。
 */
val LocalLinkOpener = staticCompositionLocalOf<((url: String, title: String?) -> Unit)?> { null }

/** 文本中识别出的一条链接（[start] / [end] 为在原字符串中的下标，[display] 为原文片段）。 */
internal data class TextLinkSpan(
    val start: Int,
    val end: Int,
    val display: String,
    val url: String,
)

/** 链接匹配：http(s):// 或 www. 开头，遇到空白、引号、尖括号与中文标点时截断。 */
private val URL_REGEX = Regex(
    """(?i)(?<![A-Za-z0-9])(?:https?://|www\.)[^\s<>"'，。！？、；：（）【】《》]+""",
)

/** 链接末尾常见的英文标点：多数是句子标点而不是链接的一部分，需要从末尾剥掉。 */
private const val TRAILING_PUNCTUATION = ".,;:!?)]}'\""

private val SCHEME_REGEX = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

/**
 * 把一段普通文本里的 http(s) / www 链接找出来（按出现顺序返回，不重叠）。
 * 末尾多余的句号、逗号、右括号等标点会被裁掉，避免把整句话后半段当成链接。
 */
internal fun findTextLinks(text: String): List<TextLinkSpan> {
    if (text.isEmpty()) return emptyList()
    val lower = text.lowercase()
    if (!lower.contains("http://") && !lower.contains("https://") && !lower.contains("www.")) return emptyList()
    val spans = ArrayList<TextLinkSpan>()
    for (match in URL_REGEX.findAll(text)) {
        var raw = match.value
        while (raw.isNotEmpty() && raw.last() in TRAILING_PUNCTUATION) {
            // 保留成对的右括号：如 https://en.wikipedia.org/wiki/Foo_(bar)
            if (raw.last() == ')' && raw.count { it == '(' } >= raw.count { it == ')' }) break
            raw = raw.dropLast(1)
        }
        if (raw.isBlank()) continue
        val url = normalizeWebUrl(raw)
        if (url.isBlank()) continue
        spans += TextLinkSpan(
            start = match.range.first,
            end = match.range.first + raw.length,
            display = raw,
            url = url,
        )
    }
    return spans
}

/**
 * 把用户 / 正文里拿到的地址整理成可直接加载的 http(s) 地址：
 * - 空串、`javascript:` / `mailto:` 等非网页协议、缺少主机名时返回空串；
 * - `//host/path` 补 `https:`，`http://` 升级为 `https://`，`www.` 或裸域名补 `https://`。
 */
internal fun normalizeWebUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val lower = trimmed.lowercase()
    val candidate = when {
        trimmed.startsWith("//") -> "https:$trimmed"
        lower.startsWith("http://") -> "https://" + trimmed.substring(7)
        lower.startsWith("https://") -> "https://" + trimmed.substring(8)
        SCHEME_REGEX.containsMatchIn(trimmed) -> return ""
        else -> "https://$trimmed"
    }
    val rest = candidate.removePrefix("https://")
    if (rest.isBlank() || rest.startsWith("/") || rest.startsWith(".")) return ""
    return candidate
}
