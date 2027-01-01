package com.littleblackbox.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡片缩放转场几何曲线测试：容器在不同进度下的缩放、平移、圆角与内容透明度。 */
class HeroTransitionTest {

    @Test
    fun heroCardScale_startsAtCardSizeAndEndsAtFullScreen() {
        // 进度 0：缩到卡片尺寸（与卡片矩形对齐）
        assertEquals(0.5f, heroCardScale(0f, originExtent = 300f, fullExtent = 600f), 0.0001f)
        // 进度 0.5：卡片尺寸与全屏正中间
        assertEquals(0.75f, heroCardScale(0.5f, originExtent = 300f, fullExtent = 600f), 0.0001f)
        // 进度 1：完全展开
        assertEquals(1f, heroCardScale(1f, originExtent = 300f, fullExtent = 600f), 0f)
    }

    @Test
    fun heroCardScale_clampsProgressAndDegenerateSizes() {
        // 进度超出 0..1 时夹紧，不会放大过猛或继续缩小
        assertEquals(0.5f, heroCardScale(-1f, originExtent = 300f, fullExtent = 600f), 0.0001f)
        assertEquals(1f, heroCardScale(2f, originExtent = 300f, fullExtent = 600f), 0f)
        // 卡片比全屏还大（异常数据）时最多按全屏比例（不放大）
        assertEquals(1f, heroCardScale(0f, originExtent = 900f, fullExtent = 600f), 0f)
        // 尺寸为 0（尚未布局）时保持全屏，避免缩放成 0
        assertEquals(1f, heroCardScale(0f, originExtent = 0f, fullExtent = 600f), 0f)
        assertEquals(1f, heroCardScale(0f, originExtent = 300f, fullExtent = 0f), 0f)
        // 极小的卡片按最小比例夹紧
        assertEquals(0.02f, heroCardScale(0f, originExtent = 1f, fullExtent = 600f), 0.0001f)
    }

    @Test
    fun heroCardScale_isMonotonicIncreasing() {
        var prev = -1f
        for (i in 0..100) {
            val v = heroCardScale(i / 100f, originExtent = 300f, fullExtent = 600f)
            assertTrue("缩放比例应随进度单调不减", v >= prev)
            prev = v
        }
    }

    @Test
    fun heroCardOffset_movesFromCardOriginToZero() {
        // 进度 0：容器平移到卡片左上角
        assertEquals(120f, heroCardOffset(0f, originOffset = 120f), 0f)
        // 进度 0.5：中间位置
        assertEquals(60f, heroCardOffset(0.5f, originOffset = 120f), 0.0001f)
        // 进度 1：回到全屏原点
        assertEquals(0f, heroCardOffset(1f, originOffset = 120f), 0f)
        // 超出范围时夹紧
        assertEquals(120f, heroCardOffset(-2f, originOffset = 120f), 0f)
        assertEquals(0f, heroCardOffset(3f, originOffset = 120f), 0f)
    }

    @Test
    fun heroCardCornerRadius_roundsAtCardAndZeroWhenExpanded() {
        // 卡片状态：圆角与列表卡片一致
        assertEquals(16f, heroCardCornerRadius(0f, cornerRadiusPx = 16f), 0f)
        // 展开一半：圆角减半
        assertEquals(8f, heroCardCornerRadius(0.5f, cornerRadiusPx = 16f), 0.0001f)
        // 完全展开：无圆角（矩形）
        assertEquals(0f, heroCardCornerRadius(1f, cornerRadiusPx = 16f), 0f)
        // 进度超出范围时夹紧
        assertEquals(16f, heroCardCornerRadius(-1f, cornerRadiusPx = 16f), 0f)
        assertEquals(0f, heroCardCornerRadius(2f, cornerRadiusPx = 16f), 0f)
    }

    @Test
    fun heroContentAlpha_isInvisibleAtCardAndOpaqueWhenExpanded() {
        // 卡片状态：内容完全透明（只显示卡片色面板）
        assertEquals(0f, heroContentAlpha(0f), 0f)
        // 开始淡入前仍为 0
        assertEquals(0f, heroContentAlpha(0.3f), 0f)
        // 淡入区间中段：部分显示
        val mid = heroContentAlpha(0.675f)
        assertTrue("淡入区间中段应部分显示", mid > 0f && mid < 1f)
        // 超过淡入终点：完全显示
        assertEquals(1f, heroContentAlpha(0.95f), 0f)
        assertEquals(1f, heroContentAlpha(1f), 0f)
        // 超出范围时夹紧
        assertEquals(0f, heroContentAlpha(-1f), 0f)
        assertEquals(1f, heroContentAlpha(2f), 0f)
    }

    @Test
    fun heroContentAlpha_isMonotonicIncreasing() {
        var prev = -1f
        for (i in 0..100) {
            val v = heroContentAlpha(i / 100f)
            assertTrue("内容透明度应随进度单调不减", v >= prev)
            prev = v
        }
    }

    @Test
    fun heroExitContentAlpha_staysOpaqueWhileShrinkingThenFadesAtEnd() {
        // 退场开头（全屏）内容完全显示，不会先淡成一整页白板
        assertEquals(1f, heroExitContentAlpha(1f), 0f)
        assertEquals(1f, heroExitContentAlpha(0.8f), 0f)
        assertEquals(1f, heroExitContentAlpha(0.35f), 0f)
        // 收缩到卡片附近才开始淡出
        val mid = heroExitContentAlpha(0.235f)
        assertTrue("退场末尾淡出中段应部分显示", mid > 0f && mid < 1f)
        assertEquals(0f, heroExitContentAlpha(0.12f), 0f)
        assertEquals(0f, heroExitContentAlpha(0f), 0f)
        // 超出范围时夹紧
        assertEquals(0f, heroExitContentAlpha(-1f), 0f)
        assertEquals(1f, heroExitContentAlpha(2f), 0f)
    }

    @Test
    fun heroExitContentAlpha_isMonotonicIncreasing() {
        var prev = -1f
        for (i in 0..100) {
            val v = heroExitContentAlpha(i / 100f)
            assertTrue("退场内容透明度应随进度单调不减", v >= prev)
            prev = v
        }
    }

    @Test
    fun heroSurfaceAlpha_isTransparentAtCardAndOpaqueOnceExpanding() {
        // 卡片状态：面板透明，露出底层原位的真实卡片
        assertEquals(0f, heroSurfaceAlpha(0f), 0f)
        // 淡入区间中段：部分显示
        val mid = heroSurfaceAlpha(0.09f)
        assertTrue("面板淡入中段应部分显示", mid > 0f && mid < 1f)
        // 超过淡入终点：面板完全不透明
        assertEquals(1f, heroSurfaceAlpha(0.18f), 0f)
        assertEquals(1f, heroSurfaceAlpha(0.5f), 0f)
        assertEquals(1f, heroSurfaceAlpha(1f), 0f)
        // 超出范围时夹紧
        assertEquals(0f, heroSurfaceAlpha(-1f), 0f)
        assertEquals(1f, heroSurfaceAlpha(2f), 0f)
    }

    @Test
    fun heroSurfaceAlpha_isMonotonicIncreasing() {
        var prev = -1f
        for (i in 0..100) {
            val v = heroSurfaceAlpha(i / 100f)
            assertTrue("面板透明度应随进度单调不减", v >= prev)
            prev = v
        }
    }

    @Test
    fun heroCardTransform_atZero_mapsContainerExactlyOntoCardRect() {
        val fullWidth = 1080f
        val fullHeight = 1712f
        val left = 30f
        val top = 200f
        val cardWidth = 600f
        val cardHeight = 480f
        val sx = heroCardScale(0f, originExtent = cardWidth, fullExtent = fullWidth)
        val sy = heroCardScale(0f, originExtent = cardHeight, fullExtent = fullHeight)
        val tx = heroCardOffset(0f, originOffset = left)
        val ty = heroCardOffset(0f, originOffset = top)
        // 缩放后的容器左 / 上边正好落在卡片左上角，右 / 下边正好落在卡片右下角
        assertEquals(left, tx, 0.01f)
        assertEquals(top, ty, 0.01f)
        assertEquals(left + cardWidth, tx + fullWidth * sx, 0.01f)
        assertEquals(top + cardHeight, ty + fullHeight * sy, 0.01f)
    }
}
