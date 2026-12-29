package com.littleblackbox.app.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/**
 * 主 Tab 内容需要在底部额外留出的高度：
 * 使用悬浮导航栏时，胶囊浮在内容之上，列表底部要自己补一段空白，避免最后一条被胶囊挡住。
 */
val LocalBottomContentInset = compositionLocalOf<Dp> { 0.dp }

/**
 * 「向下滑动隐藏顶栏、向上滑动显示顶栏」的状态。
 * 记录累计滚动距离并换算成 0f（完全展开）~ 1f（完全隐藏）的进度。
 */
@Stable
class HideHeaderState internal constructor(private val thresholdPx: Float) {
    private var scrolled by mutableFloatStateOf(0f)

    /** 0 = 完全展开，1 = 完全隐藏。 */
    val progress: Float
        get() = if (thresholdPx <= 0f) 0f else (scrolled / thresholdPx).coerceIn(0f, 1f)

    /**
     * [deltaY] 为嵌套滚动里内容已滚动的距离：
     * 负值代表内容向上翻（手指上滑、看下面的内容）→ 累积隐藏；正值代表内容回滚 → 恢复显示。
     */
    fun onScrolled(deltaY: Float) {
        if (deltaY == 0f) return
        val next = (scrolled - deltaY).coerceIn(0f, thresholdPx)
        if (next != scrolled) scrolled = next
    }

    fun reset() {
        scrolled = 0f
    }
}

/** 创建一个隐藏顶栏状态；[threshold] 为触发完全隐藏所需的累计滚动距离。 */
@Composable
fun rememberHideHeaderState(threshold: Dp = 110.dp): HideHeaderState {
    val px = with(LocalDensity.current) { threshold.toPx() }
    return remember(px) { HideHeaderState(px) }
}

/**
 * 只观察、不消费滚动的 NestedScrollConnection：
 * 在 onPostScroll 里读取内层（列表、miuix 下拉刷新/顶栏折叠）累计消费的滚动距离并驱动 [state]。
 * 把它挂在滚动内容的祖先容器上即可生效。
 */
@Composable
fun rememberHideHeaderConnection(state: HideHeaderState, enabled: Boolean = true): NestedScrollConnection {
    val stateRef = rememberUpdatedState(state)
    val enabledRef = rememberUpdatedState(enabled)
    return remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (enabledRef.value) stateRef.value.onScrolled(consumed.y)
                return Offset.Zero
            }
        }
    }
}

/**
 * 让作为顶栏的 Composable 随 [state] 向上滑出并收缩自身占位：
 * - 顶栏高度减小的同时整体上移，列表会平滑地跟着上移；
 * - 最多只隐藏到状态栏下沿（保留状态栏高度的空白），避免内容钻到状态栏文字底下；
 * - 顶栏上移过程中标题/返回键会滑入状态栏区域，这里用顶栏底色把状态栏高度的那一条盖住，
 *   保证标题不会和系统状态栏的时间、电量图标重叠；
 * - 状态读取发生在 measure 阶段，进度变化会触发重新测量，无需额外动画。
 */
@Composable
fun Modifier.collapsibleHeader(state: HideHeaderState, enabled: Boolean = true): Modifier {
    val keepTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val keepPx = with(LocalDensity.current) { keepTop.toPx() }
    val maskColor = MiuixTheme.colorScheme.surface
    // clipToBounds：顶栏上移后超出自身占位的部分不能绘制到页面内容上
    return this
        .clipToBounds()
        .drawWithContent {
            drawContent()
            // 顶栏（含 miuix TopAppBar 自带的 systemBars 顶部 inset）整体上移后，
            // 标题会进入状态栏区域；用顶栏底色盖住最上方 keepPx 高的一条，裁掉重叠部分。
            if (enabled && keepPx > 0f && size.height > 0f) {
                drawRect(
                    color = maskColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width, keepPx),
                )
            }
        }
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val hideable = if (enabled) (placeable.height - keepPx).coerceAtLeast(0f) else 0f
            val hidden = (hideable * state.progress).roundToInt().coerceIn(0, placeable.height)
            layout(placeable.width, placeable.height - hidden) {
                placeable.place(0, -hidden)
            }
        }
}

/**
 * 让页面内一块「非状态栏区域」的区块（如首页顶部的分类行）随 [state] 向上滑出并收缩自身占位：
 * 与 [collapsibleHeader] 的区别是不保留状态栏高度、也不绘制状态栏遮罩，整块内容可以完全收起。
 * 需配合 [rememberHideHeaderConnection] 使用（同一滚动连接驱动顶栏与区块一起隐藏 / 恢复）。
 */
@Composable
fun Modifier.collapsibleSection(state: HideHeaderState, enabled: Boolean = true): Modifier {
    return this
        .clipToBounds()
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            val hidden = if (enabled) {
                (placeable.height * state.progress).roundToInt().coerceIn(0, placeable.height)
            } else {
                0
            }
            layout(placeable.width, placeable.height - hidden) {
                placeable.place(0, -hidden)
            }
        }
}
