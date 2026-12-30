package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.BuildConfig
import com.littleblackbox.app.data.Changelog
import com.littleblackbox.app.data.ChangelogBlock
import com.littleblackbox.app.data.ChangelogSpanStyle
import com.littleblackbox.app.data.parseChangelog
import com.littleblackbox.app.data.parseChangelogSpans
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.SubPageScaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 更新日志页：展示打包在 assets 里的 CHANGELOG.md（构建时由根目录同步）。
 * 最新版本在最上面，当前安装版本带「当前版本」标记；`**加粗**`、`` `代码` `` 与链接按行内样式渲染。
 */
@Composable
fun ChangelogPage(navigator: AppNavigator) {
    val context = LocalContext.current
    val blocks = remember { parseChangelog(Changelog.load(context)) }
    val bottomInset = LocalBottomContentInset.current
    SubPageScaffold(title = "更新日志", onBack = { navigator.pop() }) { inner ->
        if (blocks.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(inner)) {
                EmptyView("暂无更新日志")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(inner),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 4.dp,
                    bottom = 16.dp + bottomInset,
                ),
            ) {
                itemsIndexed(blocks) { index, block ->
                    ChangelogBlockView(block = block, isFirst = index == 0)
                }
            }
        }
    }
}

@Composable
private fun ChangelogBlockView(block: ChangelogBlock, isFirst: Boolean) {
    val colors = MiuixTheme.colorScheme
    val annotated: (String) -> AnnotatedString = { text ->
        buildChangelogAnnotated(text, linkColor = colors.primary, codeBackground = colors.surfaceContainerHigh)
    }
    when (block) {
        is ChangelogBlock.Version -> {
            val isCurrent = block.version == BuildConfig.VERSION_NAME
            val unreleased = block.version == "未发布"
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = if (isFirst) 6.dp else 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (unreleased) "未发布" else "v${block.version}",
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                )
                if (block.date.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = block.date,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                    )
                }
                if (isCurrent) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.primary)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "当前版本",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onPrimary,
                        )
                    }
                }
            }
        }

        is ChangelogBlock.Section -> {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .width(3.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = block.heading,
                    style = MiuixTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                )
            }
        }

        is ChangelogBlock.Bullet -> {
            val depth = block.depth.coerceIn(0, 3)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (depth * 18).dp, top = if (depth == 0) 8.dp else 4.dp),
            ) {
                Box(
                    Modifier
                        .padding(top = if (depth == 0) 7.dp else 6.dp)
                        .size(if (depth == 0) 4.dp else 3.dp)
                        .clip(CircleShape)
                        .background(if (depth == 0) colors.primary else colors.onBackgroundVariant),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = annotated(block.text),
                    style = MiuixTheme.textStyles.body2,
                    color = if (depth == 0) colors.onSurface else colors.onBackgroundVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        is ChangelogBlock.Paragraph -> {
            if (block.quote) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .height(IntrinsicSize.Min),
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(colors.onBackgroundVariant.copy(alpha = 0.45f)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = annotated(block.text),
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onBackgroundVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Text(
                    text = annotated(block.text),
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurface,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }
}

/** 把一行更新日志文字按 `**加粗**`、`` `代码` ``、`[文字](链接)` 拼成带样式的文本。 */
private fun buildChangelogAnnotated(
    text: String,
    linkColor: Color,
    codeBackground: Color,
): AnnotatedString = buildAnnotatedString {
    for (span in parseChangelogSpans(text)) {
        when (span.style) {
            ChangelogSpanStyle.Plain -> append(span.text)
            ChangelogSpanStyle.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(span.text)
            }
            ChangelogSpanStyle.Code -> withStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground),
            ) {
                append(span.text)
            }
            ChangelogSpanStyle.Link -> withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)) {
                append(span.text)
            }
        }
    }
}
