package com.littleblackbox.app.ui.components

import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_LIST
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_WATERFALL
import com.littleblackbox.app.ui.pages.nextHomeFeedLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaterfallFeedCardTest {
    @Test
    fun coverAspectRatioIsStableByLinkId() {
        for (id in listOf(0L, 1L, 42L, 1_000_000L, Long.MAX_VALUE)) {
            assertEquals(waterfallCoverAspectRatio(id), waterfallCoverAspectRatio(id))
        }
    }

    @Test
    fun coverAspectRatioProducesStaggeredHeights() {
        val ratios = (0L..19L).map { waterfallCoverAspectRatio(it) }.toSet()
        assertTrue("瀑布流应包含多种封面宽高比", ratios.size >= 4)
        assertTrue(ratios.all { it in 0.7f..1.5f })
    }

    @Test
    fun negativeLinkIdDoesNotCrash() {
        assertEquals(waterfallCoverAspectRatio(Long.MAX_VALUE), waterfallCoverAspectRatio(-1L))
    }

    @Test
    fun columnCountStaysWithinTwoToFour() {
        for (width in -100..2000 step 13) {
            assertTrue(waterfallColumnCount(width.dp) in 2..4)
        }
    }

    @Test
    fun columnCountFollowsContainerWidthThresholds() {
        // 手机竖屏与较窄的左栏：2 列
        assertEquals(2, waterfallColumnCount(0.dp))
        assertEquals(2, waterfallColumnCount(360.dp))
        assertEquals(2, waterfallColumnCount(420.dp))
        assertEquals(2, waterfallColumnCount(491.dp))
        // 左栏拖宽到 492dp 起：3 列
        assertEquals(3, waterfallColumnCount(492.dp))
        assertEquals(3, waterfallColumnCount(600.dp))
        assertEquals(3, waterfallColumnCount(651.dp))
        // 再拖宽到 652dp 起：4 列（上限 4 列，不会无限增加）
        assertEquals(4, waterfallColumnCount(652.dp))
        assertEquals(4, waterfallColumnCount(900.dp))
        assertEquals(4, waterfallColumnCount(1600.dp))
    }

    @Test
    fun columnCountNeverDecreasesWhenContainerGrows() {
        var previous = 2
        for (width in 0..1600 step 8) {
            val current = waterfallColumnCount(width.dp)
            assertTrue("宽度从 ${width - 8}dp 增至 ${width}dp 时列数不应减少", current >= previous)
            previous = current
        }
    }

    @Test
    fun feedLayoutToggleAlternatesBetweenListAndWaterfall() {
        var layout = HOME_FEED_LAYOUT_LIST
        repeat(6) {
            layout = nextHomeFeedLayout(layout)
            assertEquals(if (it % 2 == 0) HOME_FEED_LAYOUT_WATERFALL else HOME_FEED_LAYOUT_LIST, layout)
        }
        // 非法值也兜底为瀑布流，避免卡在未知状态
        assertEquals(HOME_FEED_LAYOUT_WATERFALL, nextHomeFeedLayout(-1))
    }
}
