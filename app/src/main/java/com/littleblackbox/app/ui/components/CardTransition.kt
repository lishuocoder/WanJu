package com.littleblackbox.app.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * 列表卡片「一镜到底」转场控制器：
 * 卡片布局时把最新的根坐标矩形记在 [CardBounds] 里，用户点击卡片时由列表把这张卡片的位置上报到本控制器；
 * 紧接着入栈的帖子详情页从控制器取出该位置（取一次即清），
 * 入栈时容器从卡片矩形展开到全屏、返回时从全屏收缩回卡片矩形。
 */
@Stable
class CardTransitionController {
    private val origins = HashMap<Long, Rect>()

    /** 记录用户点击某张卡片时的位置（根坐标 px）；尚未完成布局（尺寸为 0）时不记录。 */
    fun recordOrigin(linkId: Long, rect: Rect) {
        if (rect.width > 0f && rect.height > 0f) origins[linkId] = rect
    }

    /** 取出并清除某张卡片的来源位置：一次点击只对应一次入栈转场。 */
    fun takeOrigin(linkId: Long): Rect? = origins.remove(linkId)

    /** 丢弃尚未被取走的来源位置（例如切换布局后不再适用）。 */
    fun clear() {
        origins.clear()
    }
}

/** 卡片位置记录：普通对象，不参与重组；滚动时只在布局回调里写入，不触发界面刷新。 */
class CardBounds {
    var rect: Rect = Rect.Zero
}

/** 由根布局提供；没有提供时（预览等）卡片不记录位置，详情页回退为普通滑入滑出动画。 */
val LocalCardTransitionController = staticCompositionLocalOf<CardTransitionController?> { null }

/** 卡片布局时持续把根坐标矩形写入 [bounds]。 */
fun Modifier.recordCardBounds(bounds: CardBounds): Modifier =
    onGloballyPositioned { bounds.rect = it.boundsInRoot() }
