package com.littleblackbox.app.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** 一次全屏图片预览请求：展示的图片地址列表（已过滤空地址）与起始下标。 */
data class ImagePreviewRequest(
    val images: List<String>,
    val initialIndex: Int,
)

/**
 * 全屏图片预览的全局宿主：
 * 根布局最上层渲染 [ImageViewer]，所以从主 Tab 页面（如首页信息流）发起的预览
 * 也能盖住底部导航栏、顶栏与状态栏遮罩，而不必先进帖子详情。
 */
@Stable
class ImagePreviewHost {
    /** 当前预览请求；null 表示未打开预览。 */
    var request by mutableStateOf<ImagePreviewRequest?>(null)
        private set

    /**
     * 请求全屏预览 [images]，从第 [initialIndex] 张开始（越界或负数时夹到有效范围）。
     * 过滤后没有有效图片时忽略本次请求，不打开空预览。
     */
    fun show(images: List<String>, initialIndex: Int = 0) {
        val shown = images.filter { it.isNotBlank() }
        if (shown.isEmpty()) return
        request = ImagePreviewRequest(
            images = shown,
            initialIndex = initialIndex.coerceIn(0, shown.lastIndex),
        )
    }

    /** 关闭预览。 */
    fun dismiss() {
        request = null
    }
}

/** 由 AppRoot 提供，任意页面通过它把图片交给根布局最上层的全屏预览。 */
val LocalImagePreviewHost = staticCompositionLocalOf { ImagePreviewHost() }
