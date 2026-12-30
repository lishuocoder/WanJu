package com.littleblackbox.app.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 根布局顶部「状态栏渐变遮罩」的显隐控制器：
 * 正常页面滚动时遮罩始终显示（状态栏高度内为页面底色、向下渐隐到透明，让滚到状态栏下方的内容柔和淡出）；
 * 需要自己完全接管状态栏区域的全屏层（如全屏视频播放、评论编辑遮罩）通过 [suppress] / [release] 临时隐藏遮罩，
 * 多个来源同时申请时会累计计数，全部释放后恢复显示。
 */
@Stable
class StatusBarScrimController {
    private var suppressCount by mutableIntStateOf(0)

    /** 当前是否应该绘制状态栏遮罩。 */
    val visible: Boolean
        get() = suppressCount == 0

    /** 申请隐藏状态栏遮罩（与 [release] 成对调用）。 */
    fun suppress() {
        suppressCount += 1
    }

    /** 释放一次隐藏申请；计数不会小于 0。 */
    fun release() {
        suppressCount = (suppressCount - 1).coerceAtLeast(0)
    }
}

/** 由 AppRoot 提供，页面 / 全屏覆盖层用它临时隐藏根布局顶部的状态栏渐变遮罩。 */
val LocalStatusBarScrimController = staticCompositionLocalOf { StatusBarScrimController() }
