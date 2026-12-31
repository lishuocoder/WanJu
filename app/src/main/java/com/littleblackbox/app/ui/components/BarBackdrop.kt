package com.littleblackbox.app.ui.components

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 底栏背景材质（移植自 c001apk 的 BarBackdrop / Api33BarBackdrop / BlurredBar）：
 * 内容层用 [recordModifier] 录制到 miuix-blur 的图层里，悬浮胶囊 / OS4 玻璃底栏 / 液态玻璃底栏
 * 再通过 [rawBackdrop] 或 [blurModifier] 对身后的内容做实时模糊与折射。
 * Android 13 以下或不支持 RuntimeShader 的设备返回 null，由底栏自身降级为不透明容器色。
 */
internal val LocalBarBackdrop = staticCompositionLocalOf<BarBackdrop?> { null }

/** 不向低版本暴露任何 AGSL / RenderNode 类型。 */
internal interface BarBackdrop {
    val rawBackdrop: Backdrop

    fun recordModifier(): Modifier

    @Composable
    fun blurModifier(shape: Shape): Modifier
}

@Composable
internal fun rememberBarBackdrop(enabled: Boolean): BarBackdrop? =
    if (enabled && Build.VERSION.SDK_INT >= 33 && isRuntimeShaderSupported()) rememberApi33BarBackdrop() else null

@Composable
internal fun Modifier.barBlur(backdrop: BarBackdrop, shape: Shape = RectangleShape): Modifier =
    if (Build.VERSION.SDK_INT >= 33) then(backdrop.blurModifier(shape))
    else background(MiuixTheme.colorScheme.surface, shape)

/** 仅在通过运行时 API 检查后加载。 */
@RequiresApi(33)
@Composable
private fun rememberApi33BarBackdrop(): BarBackdrop {
    val surface = MiuixTheme.colorScheme.surface
    val layer = rememberLayerBackdrop(onDrawUnderlay = { drawRect(surface) })
    return remember(layer) { Api33BarBackdrop(layer) }
}

@RequiresApi(33)
private class Api33BarBackdrop(private val layer: LayerBackdrop) : BarBackdrop {
    override val rawBackdrop: Backdrop get() = layer

    override fun recordModifier(): Modifier = Modifier.layerBackdrop(layer)

    @Composable
    override fun blurModifier(shape: Shape): Modifier =
        Modifier.textureBlur(
            backdrop = layer,
            shape = shape,
            blurRadius = 25f,
            colors =
                BlurDefaults.blurColors(
                    blendColors =
                        listOf(BlendColorEntry(MiuixTheme.colorScheme.surface.copy(alpha = 0.8f))),
                ),
        )
}
