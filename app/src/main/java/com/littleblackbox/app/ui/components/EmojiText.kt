package com.littleblackbox.app.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.littleblackbox.app.data.EmojiCatalog
import com.littleblackbox.app.data.EmojiEntry
import com.littleblackbox.app.data.EmojiSegment
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.XhhRepository
import com.littleblackbox.app.data.splitEmojiSegments
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 表情表加载器：全局只保留一份已加载表情表，加载完成后触发使用处重组。 */
private object EmojiLoader {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var lookup by mutableStateOf(EmojiCatalog.cached())
        private set

    private var loading = false

    fun ensureLoaded(repo: XhhRepository) {
        if (lookup.isNotEmpty() || loading) return
        loading = true
        scope.launch {
            try {
                val loaded = EmojiCatalog.lookup(repo)
                if (loaded.isNotEmpty()) lookup = loaded
            } finally {
                loading = false
            }
        }
    }
}

/** 表情文本中单个表情的展示尺寸（sp）：行内表情略大于字号，大号表情（type == 2）约两倍。 */
private fun emojiDisplaySize(emojiSizeSp: Float, entry: EmojiEntry): Float {
    return if (entry.type == 2) emojiSizeSp * 2.2f else emojiSizeSp * 1.3f
}

/** 把一段普通文字追加到 AnnotatedString：其中的 http(s) / www 链接渲染为可点击链接，点击交给应用内网页页打开。 */
private fun appendTextWithLinks(
    builder: AnnotatedString.Builder,
    text: String,
    linkStyles: TextLinkStyles,
    opener: ((String, String?) -> Unit)?,
) {
    if (opener == null) {
        builder.append(text)
        return
    }
    val links = findTextLinks(text)
    if (links.isEmpty()) {
        builder.append(text)
        return
    }
    var cursor = 0
    for (link in links) {
        if (link.start > cursor) builder.append(text.substring(cursor, link.start))
        builder.withLink(
            LinkAnnotation.Url(
                url = link.url,
                styles = linkStyles,
                linkInteractionListener = { opener(link.url, null) },
            ),
        ) {
            append(link.display)
        }
        cursor = link.end
    }
    if (cursor < text.length) builder.append(text.substring(cursor))
}

/**
 * 支持小黑盒表情的文本组件：把 `[cube_xxx]` 等 token 渲染为表情图片，文字部分保持 miuix Text 样式。
 * 表情表尚未加载完成或加载失败时退化为纯文字（未识别的 `[cube_xxx]` 显示为 `[xxx]`）。
 * 文字里的 http(s) / www 链接会渲染成主题色下划线，并通过 [LocalLinkOpener] 在应用内打开。
 */
@Composable
fun EmojiText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = MiuixTheme.textStyles.main,
    fontWeight: FontWeight? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
) {
    val repo = Graph.repo
    SideEffect { EmojiLoader.ensureLoaded(repo) }
    val lookup = EmojiLoader.lookup
    val segments = remember(text, lookup) { splitEmojiSegments(text, lookup) }
    val hasImage = segments.any { it is EmojiSegment.Image }
    val linkOpener = LocalLinkOpener.current
    val linkColor = MiuixTheme.colorScheme.primary
    val hasLink = linkOpener != null && segments.any { seg ->
        seg is EmojiSegment.Text && findTextLinks(seg.text).isNotEmpty()
    }
    if (!hasImage && !hasLink) {
        val plain = remember(segments) {
            buildString { segments.forEach { if (it is EmojiSegment.Text) append(it.text) } }
        }
        MiuixText(
            text = plain,
            modifier = modifier,
            color = color,
            fontSize = fontSize,
            fontWeight = fontWeight,
            lineHeight = lineHeight,
            textAlign = textAlign,
            overflow = overflow,
            maxLines = maxLines,
            minLines = minLines,
            style = style,
        )
        return
    }

    val resolvedStyle = style.merge(fontSize = fontSize, fontWeight = fontWeight)
    val baseSp = resolvedStyle.fontSize.takeIf { it.isSp }?.value?.takeIf { it > 0f } ?: 16f
    val content = remember(segments, baseSp, linkOpener, linkColor) {
        val builder = AnnotatedString.Builder()
        val inline = LinkedHashMap<String, InlineTextContent>()
        val linkStyles = TextLinkStyles(
            style = SpanStyle(
                color = linkColor,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline,
            ),
        )
        var index = 0
        segments.forEach { segment ->
            when (segment) {
                is EmojiSegment.Text -> appendTextWithLinks(builder, segment.text, linkStyles, linkOpener)
                is EmojiSegment.Image -> {
                    val id = "emoji_${index++}"
                    val entry = segment.entry
                    builder.appendInlineContent(id, "[${entry.code.ifEmpty { entry.token }}]")
                    val sizeSp = emojiDisplaySize(baseSp, entry).sp
                    inline[id] = InlineTextContent(
                        Placeholder(width = sizeSp, height = sizeSp, placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter),
                    ) {
                        AsyncImage(
                            model = entry.img,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
        builder.toAnnotatedString() to inline
    }
    MiuixText(
        text = content.first,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        lineHeight = lineHeight,
        textAlign = textAlign,
        overflow = overflow,
        maxLines = maxLines,
        minLines = minLines,
        inlineContent = content.second,
        style = style,
    )
}
