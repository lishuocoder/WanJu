package com.littleblackbox.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** 底栏排序拖拽的位置换算 [dragReorderTarget]：行高相同时按位移跨过半行即换位。 */
class BottomNavDragTest {

    private val heights = listOf(150, 150, 150, 150)

    @Test
    fun smallDelta_keepsSameTargetAndAccumulatesOffset() {
        val (target, offset) = dragReorderTarget(from = 1, heights = heights, currentOffset = 0f, deltaY = 40f)
        assertEquals(1, target)
        assertEquals(40f, offset, 0.001f)
    }

    @Test
    fun dragPastHalfRow_movesDownAndSubtractsRowHeight() {
        val (target, offset) = dragReorderTarget(from = 1, heights = heights, currentOffset = 0f, deltaY = 90f)
        assertEquals(2, target)
        assertEquals(-60f, offset, 0.001f)
    }

    @Test
    fun dragUpPastHalfRow_movesUpAndAddsRowHeight() {
        val (target, offset) = dragReorderTarget(from = 2, heights = heights, currentOffset = 0f, deltaY = -100f)
        assertEquals(1, target)
        assertEquals(50f, offset, 0.001f)
    }

    @Test
    fun largeDelta_crossesMultipleRows() {
        // 位移先夹到其余行的总高度（3 行 × 150 = 450），再逐行跨过：450 - 150 - 150 - 150 = 0，落在最后一行
        val (target, offset) = dragReorderTarget(from = 0, heights = heights, currentOffset = 0f, deltaY = 500f)
        assertEquals(3, target)
        assertEquals(0f, offset, 0.001f)
    }

    @Test
    fun offsetIsClampedToContentBounds() {
        val (downTarget, downOffset) = dragReorderTarget(from = 1, heights = heights, currentOffset = 0f, deltaY = 9999f)
        assertEquals(3, downTarget)
        assertEquals(0f, downOffset, 0.001f)

        val (upTarget, upOffset) = dragReorderTarget(from = 2, heights = heights, currentOffset = 0f, deltaY = -9999f)
        assertEquals(0, upTarget)
        assertEquals(0f, upOffset, 0.001f)
    }

    @Test
    fun zeroDelta_keepsCurrentOffset() {
        val (target, offset) = dragReorderTarget(from = 1, heights = heights, currentOffset = 30f, deltaY = 0f)
        assertEquals(1, target)
        assertEquals(30f, offset, 0.001f)
    }

    @Test
    fun invalidHeights_returnsInputUnchanged() {
        assertEquals(1 to 12f, dragReorderTarget(from = 1, heights = listOf(150, 0, 150, 150), currentOffset = 12f, deltaY = 300f))
        assertEquals(5 to 12f, dragReorderTarget(from = 5, heights = heights, currentOffset = 12f, deltaY = 300f))
        assertEquals(-1 to 12f, dragReorderTarget(from = -1, heights = heights, currentOffset = 12f, deltaY = 300f))
    }
}
