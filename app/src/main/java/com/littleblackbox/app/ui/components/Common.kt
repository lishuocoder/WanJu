package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 全应用统一的主操作按钮：miuix primary 配色 + 统一圆角 / 最小高度 + 加粗文字。
 * [loading] 为 true 时在文字左侧显示进度指示（跟随按钮内容色，禁用态也能看清）。
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = 44.dp,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        cornerRadius = 14.dp,
        minHeight = minHeight,
        colors = ButtonDefaults.buttonColorsPrimary(),
    ) {
        if (loading) {
            // 按钮禁用时内容色会自动切换为 disabledOnPrimaryButton，进度条跟随 LocalContentColor
            InfiniteProgressIndicator(size = 16.dp, color = LocalContentColor.current)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MiuixTheme.textStyles.button,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/**
 * 全应用统一的弹窗 / 页脚操作按钮：
 * [primary] 为 true 时为确认等主操作（primary 底 + onPrimary 文字），否则为取消等次要操作（默认次要配色）。
 */
@Composable
fun ActionTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    minWidth: Dp = ButtonDefaults.MinWidth,
) {
    TextButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        cornerRadius = 13.dp,
        minWidth = minWidth,
        minHeight = 42.dp,
        colors = if (primary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
    )
}

/** 使用 miuix 符号图标（可按需着色）。 */
@Composable
fun MiuixIcon(
    symbol: VariableSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    if (tint != null) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = contentDescription,
            modifier = modifier,
            tint = tint,
        )
    } else {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = contentDescription,
            modifier = modifier,
        )
    }
}

/** 网络图片：自动裁切圆角并提供占位底色；加载失败时保留占位块。 */
@Composable
fun XImage(
    url: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
) {
    Box(modifier = modifier.clip(RoundedCornerShape(cornerRadius)).background(MiuixTheme.colorScheme.surfaceContainerHigh)) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** 圆形头像。 */
@Composable
fun Avatar(
    url: String,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    /** 头像缺失时用于绘制首字占位的名字；为 null 则只显示底色圆。 */
    name: String = "",
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (url.isBlank()) topicFallbackColor(name) else MiuixTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (name.isNotBlank()) {
            Text(
                text = name.trim().take(1),
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

/** 等级徽标：Lv.xx。 */
@Composable
fun LevelBadge(level: Int, modifier: Modifier = Modifier) {
    if (level <= 0) return
    Text(
        text = "Lv.$level",
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MiuixTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        color = MiuixTheme.colorScheme.onTertiaryContainer,
        style = MiuixTheme.textStyles.footnote2,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

/** 社区 / 话题小标签。 */
@Composable
fun TopicChip(name: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Text(
        text = name,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MiuixTheme.colorScheme.tertiaryContainer)
            .then(clickModifier)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        color = MiuixTheme.colorScheme.onTertiaryContainer,
        style = MiuixTheme.textStyles.footnote2,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 数量格式化：1.2万 / 3亿。 */
fun formatCount(count: Int): String = when {
    count >= 100_000_000 -> trimZero(count / 100_000_000.0) + "亿"
    count >= 10_000 -> trimZero(count / 10_000.0) + "万"
    else -> count.toString()
}

private fun trimZero(value: Double): String {
    val s = String.format(Locale.CHINA, "%.1f", value)
    return if (s.endsWith(".0")) s.dropLast(2) else s
}

/** 时间格式化：优先使用接口返回的相对时间描述，否则根据秒级时间戳推算。 */
fun formatTime(createAt: Long, fallback: String = ""): String {
    if (fallback.isNotBlank()) return fallback
    if (createAt <= 0L) return ""
    val now = System.currentTimeMillis() / 1000
    val diff = now - createAt
    return when {
        diff < 0 -> "刚刚"
        diff < 60 -> "刚刚"
        diff < 3600 -> "${diff / 60} 分钟前"
        diff < 86400 -> "${diff / 3600} 小时前"
        diff < 86400L * 30 -> "${diff / 86400} 天前"
        else -> SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(createAt * 1000))
    }
}

/** 加载中占位。 */
@Composable
fun LoadingView(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        InfiniteProgressIndicator(size = 36.dp, color = MiuixTheme.colorScheme.primary)
    }
}

/** 空内容占位。 */
@Composable
fun EmptyView(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** 错误占位（可重试）。 */
@Composable
fun ErrorView(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MiuixIcon(MiuixIcons.Symbol.Info, null, Modifier.size(40.dp), MiuixTheme.colorScheme.onBackgroundVariant)
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            Spacer(Modifier.height(16.dp))
            PrimaryButton(text = "重试", onClick = onRetry)
        }
    }
}

/** 需要登录时的占位页。 */
@Composable
fun LoginRequiredView(
    message: String,
    modifier: Modifier = Modifier,
    actionText: String = "去登录",
    onLogin: () -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MiuixIcon(MiuixIcons.Symbol.Profile, null, Modifier.size(42.dp), MiuixTheme.colorScheme.onBackgroundVariant)
        Spacer(Modifier.height(12.dp))
        Text(
            text = message,
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(text = actionText, onClick = onLogin)
    }
}

/** 数据统计小项（数字 + 说明）；传入 [onClick] 时整项可点击。 */
@Composable
fun StatItem(value: String, label: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val clickModifier = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    } else {
        Modifier
    }
    Column(modifier = modifier.then(clickModifier), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MiuixTheme.textStyles.title3, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onBackgroundVariant, maxLines = 1)
    }
}
