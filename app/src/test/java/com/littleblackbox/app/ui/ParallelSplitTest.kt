package com.littleblackbox.app.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 平行窗口（折叠屏 / 平板横屏）左右分栏宽度规则：
 * - 默认按窗口宽度的 40% 取左栏宽度，并限制在 320~420dp；
 * - 拖动分割线后可指定自定义宽度，但左栏不小于 260dp、右栏不小于 300dp（窗口过窄时各占一半）。
 */
class ParallelSplitTest {

    @Test
    fun defaultWidth_followsFortyPercentClampedTo320_420() {
        // 800dp 的 40% = 320dp
        assertEquals(320.dp, parallelLeftWidth(800.dp))
        // 1000dp 的 40% = 400dp
        assertEquals(400.dp, parallelLeftWidth(1000.dp))
        // 1200dp 的 40% = 480dp，超过上限回落到 420dp
        assertEquals(420.dp, parallelLeftWidth(1200.dp))
        // 700dp 的 40% = 280dp，低于下限抬到 320dp，但右栏至少 300dp → 400dp 上限内仍为 320dp
        assertEquals(320.dp, parallelLeftWidth(700.dp))
        // 600dp 的 40% = 240dp → 先抬到 320dp，再被右栏最小宽度限制到 300dp
        assertEquals(300.dp, parallelLeftWidth(600.dp))
    }

    @Test
    fun customWidth_isClampedToKeepBothPanesUsable() {
        // 800dp 窗口：左栏 260~500dp（右栏至少 300dp）
        assertEquals(380.dp, parallelLeftWidth(800.dp, 380.dp))
        assertEquals(260.dp, parallelLeftWidth(800.dp, 100.dp))
        assertEquals(500.dp, parallelLeftWidth(800.dp, 700.dp))
        // 刚好落在边界上保持不变
        assertEquals(260.dp, parallelLeftWidth(800.dp, 260.dp))
        assertEquals(500.dp, parallelLeftWidth(800.dp, 500.dp))
    }

    @Test
    fun narrowOrInvalidWidth_keepsAtLeastHalfOrZero() {
        // 窗口窄于 560dp（实际不会进入平行窗口）：两侧各占一半
        val range = parallelLeftWidthRange(500.dp)
        assertEquals(250.dp, range.start)
        assertEquals(250.dp, range.endInclusive)
        assertEquals(250.dp, parallelLeftWidth(500.dp, 400.dp))
        // 非法宽度返回 0
        assertEquals(0.dp, parallelLeftWidth(0.dp))
        assertEquals(0.dp..0.dp, parallelLeftWidthRange(0.dp))
    }

    @Test
    fun range_matchesClampBounds() {
        val range = parallelLeftWidthRange(900.dp)
        assertEquals(260.dp, range.start)
        assertEquals(600.dp, range.endInclusive)
        assertTrue(parallelLeftWidth(900.dp, 1000.dp) == range.endInclusive)
        assertTrue(parallelLeftWidth(900.dp, 1.dp) == range.start)
        // 范围始终允许左栏放下最小宽度
        assertTrue(range.start <= range.endInclusive)
    }
}
