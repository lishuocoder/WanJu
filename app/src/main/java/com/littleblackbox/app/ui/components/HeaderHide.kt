package com.littleblackbox.app.ui.components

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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
 * - 不再为状态栏保留固定高度：顶栏可以完全收起（高度归 0），页面内容一直铺到屏幕最顶端，
 *   滚动时内容直接从透明状态栏下方穿过；状态栏图标可读性由根布局顶部自上而下的渐变遮罩（不透明页面底色渐变到透明）保证；
 * - 状态读取发生在 measure 阶段，进度变化会触发重新测量，无需额外动画。
 */
@Composable
fun Modifier.collapsibleHeader(state: HideHeaderState, enabled: Boolean = true): Modifier =
    collapsibleSection(state, enabled)

/**
 * 让页面内一块区块（如首页顶部的分类行）随 [state] 向上滑出并收缩自身占位，整块内容可以完全收起。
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
