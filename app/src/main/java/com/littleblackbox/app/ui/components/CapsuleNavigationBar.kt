package com.littleblackbox.app.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 底栏底部安全区：导航栏 + 挖孔 / 标题栏区域（与 c001apk 的 navigationBarBottomInsets 一致）。 */
@Composable
internal fun navigationBarBottomInsets(): WindowInsets =
    WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .union(WindowInsets.captionBar)

private val CAPSULE_NAVIGATION_BAR_BOTTOM_MARGIN = 16.dp

/**
 * 悬浮胶囊底栏的统一容器（移植自 c001apk 的 CapsuleNavigationBar）：
 * 跟随真实底部安全区、左右各留 24dp、底部留 16dp，并按内容偏好宽度做宽度动画，
 * 迷你胶囊（如 OS4 / 液态玻璃）在外层 Box 内居中贴底。
 */
@Composable
internal fun CapsuleNavigationBar(
    preferredWidth: Dp,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
    bottomWindowInsets: WindowInsets = navigationBarBottomInsets(),
    content: @Composable (Modifier, Dp) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(bottomWindowInsets.only(WindowInsetsSides.Bottom))
            .padding(horizontal = 24.dp)
            .padding(bottom = CAPSULE_NAVIGATION_BAR_BOTTOM_MARGIN),
        contentAlignment = Alignment.BottomCenter,
    ) {
        val animatedWidth by animateDpAsState(
            targetValue = preferredWidth.coerceIn(0.dp, maxWidth),
            label = "navigationCapsuleWidth",
        )
        val contentWidth = animatedWidth.coerceIn(0.dp, maxWidth)
        val capsuleAlignment = when (horizontalAlignment) {
            Alignment.Start -> Alignment.BottomStart
            Alignment.End -> Alignment.BottomEnd
            else -> Alignment.BottomCenter
        }
        // 外边距由父层处理，避免原生底栏把留白也画进胶囊背景。
        Box(Modifier.width(contentWidth).align(capsuleAlignment), propagateMinConstraints = true) {
            content(Modifier.fillMaxWidth(), contentWidth)
        }
    }
}

/** 按各项文字宽度与最小项宽计算胶囊底栏的偏好总宽度（OS4 / 液态玻璃样式使用）。 */
@Composable
internal fun capsuleNavigationBarWidth(
    labels: List<String>,
    labelStyle: TextStyle,
    minItemWidth: Dp,
    itemHorizontalPadding: Dp,
    horizontalPadding: Dp,
): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelWidth = remember(labels, labelStyle, measurer, density) {
        with(density) {
            labels.maxOf { measurer.measure(it, labelStyle, maxLines = 1).size.width }.toDp()
        }
    }
    val itemWidth = maxOf(minItemWidth, labelWidth + itemHorizontalPadding * 2)
    return itemWidth * labels.size + horizontalPadding * 2
}
