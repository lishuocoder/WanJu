package com.littleblackbox.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect

/**
 * 悬浮底栏 / 导航栏共用的磨砂玻璃背景样式：背景模糊 + 主题容器色半透明着色（参照 Haze 官方材质的写法）。
 * Android 12+ 为真实背景模糊；更低版本 Haze 不做 RenderEffect 模糊，退化为高不透明度纯色（[HazeColorEffect] 的 fallback），
 * 保证底栏上的图标与文字始终清晰可读。
 * 调用方需要把内容层标记为模糊源（`Modifier.hazeSource(state)`），并在胶囊上 `clip` 后 `hazeBlur` 该样式。
 */
@Composable
internal fun rememberFloatingBarBlurStyle(containerColor: Color): HazeBlurStyle {
    val dark = containerColor.luminance() < 0.5f
    return remember(containerColor, dark) {
        HazeBlurStyle {
            blurRadius(24.dp)
            backgroundColor(containerColor)
            colorEffects(
                listOf(
                    HazeColorEffect.tint(
                        containerColor.copy(alpha = if (dark) 0.82f else 0.72f),
                    ),
                ),
            )
            fallbackColorEffect(
                HazeColorEffect.tint(
                    containerColor.copy(alpha = if (dark) 0.94f else 0.90f),
                ),
            )
        }
    }
}
