package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 社区图标没有图片时的占位底色（对应截图中各社区的圆角方块配色）。 */
private val TopicFallbackColors = listOf(
    Color(0xFF5B5BD6), // 靛紫
    Color(0xFF3F444E), // 深灰
    Color(0xFF4A7DBE), // 蓝
    Color(0xFF3FA3B5), // 青
    Color(0xFF4E9F6A), // 绿
    Color(0xFFD97A2B), // 橙
    Color(0xFFB5567A), // 玫红
    Color(0xFF7A5BC4), // 紫
)

/** 按社区名称稳定取一个占位底色，保证同名始终同色。 */
internal fun topicFallbackColor(seed: String): Color {
    if (seed.isBlank()) return TopicFallbackColors[0]
    var hash = 0
    seed.forEach { c -> hash = hash * 31 + c.code }
    val index = ((hash % TopicFallbackColors.size) + TopicFallbackColors.size) % TopicFallbackColors.size
    return TopicFallbackColors[index]
}

/**
 * 社区圆角方形图标：有图标地址就加载图片，没有则用「与名称绑定的底色 + 白色首字」占位。
 * 图片加载失败（如个别社区的图标托管在 Steam CDN、被防盗链或网络不可达）时同样回退到占位，
 * 避免显示成一个空白色块。
 * 首页分类行与全部分类页共用，保证两处样式一致。
 */
@Composable
fun TopicIconTile(
    url: String,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    cornerRadius: Dp = 15.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    // url 为空视为直接走占位；有 url 时先尝试加载，失败再回退（url 变化时重置状态）
    var failed by remember(url) { mutableStateOf(url.isBlank()) }
    val showPlaceholder = failed
    val background = if (showPlaceholder) topicFallbackColor(name) else MiuixTheme.colorScheme.surfaceContainerHigh
    Box(
        modifier = modifier.size(size).clip(shape).background(background),
        contentAlignment = Alignment.Center,
    ) {
        if (!showPlaceholder) {
            AsyncImage(
                model = url,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onState = { state ->
                    if (state is AsyncImagePainter.State.Error) failed = true
                },
            )
        } else {
            Text(
                text = name.trim().take(1).ifBlank { "社" },
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}
