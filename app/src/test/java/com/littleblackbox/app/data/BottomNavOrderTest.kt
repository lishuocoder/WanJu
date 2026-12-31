package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 底栏排序模型 [BottomNavOrder] 的规范化、移动、编解码与位置换算测试。 */
class BottomNavOrderTest {

    @Test
    fun defaultOrder_isHomeHotSearchProfile() {
        assertEquals(listOf(0, 1, 2, 3), BottomNavOrder.default)
        assertEquals(
            listOf(BottomNavOrder.HOME, BottomNavOrder.HOT, BottomNavOrder.SEARCH, BottomNavOrder.PROFILE),
            BottomNavOrder.default,
        )
    }

    @Test
    fun normalize_dropsUnknownAndDuplicates_andAppendsMissingPages() {
        assertEquals(listOf(2, 0, 1, 3), BottomNavOrder.normalize(listOf(2, 0)))
        assertEquals(listOf(3, 1, 2, 0), BottomNavOrder.normalize(listOf(3, 3, 99, 1, -1, 2)))
        assertEquals(listOf(0, 1, 2, 3), BottomNavOrder.normalize(emptyList()))
        assertEquals(listOf(0, 1, 2, 3), BottomNavOrder.normalize(listOf(99, -3)))
    }

    @Test
    fun move_movesItemToTargetIndex() {
        val order = BottomNavOrder.default
        assertEquals(listOf(0, 2, 3, 1), BottomNavOrder.move(order, from = 1, to = 3))
        assertEquals(listOf(1, 0, 2, 3), BottomNavOrder.move(order, from = 1, to = 0))
        assertEquals(listOf(0, 1, 2, 3), BottomNavOrder.move(order, from = 2, to = 2))
    }

    @Test
    fun move_outOfRangeOrInvalid_returnsNormalizedOrderUnchanged() {
        val messy = listOf(2, 2, 0)
        assertEquals(listOf(2, 0, 1, 3), BottomNavOrder.move(messy, from = -1, to = 2))
        assertEquals(listOf(2, 0, 1, 3), BottomNavOrder.move(messy, from = 0, to = 9))
        assertEquals(listOf(2, 0, 1, 3), BottomNavOrder.move(messy, from = 5, to = 1))
    }

    @Test
    fun encodeDecode_roundTripsAndRepairsCorruptInput() {
        val moved = listOf(1, 0, 3, 2)
        assertEquals(moved, BottomNavOrder.decode(BottomNavOrder.encode(moved)))

        assertEquals("0,1,2,3", BottomNavOrder.encode(listOf(0, 1)))
        assertEquals(BottomNavOrder.default, BottomNavOrder.decode(null))
        assertEquals(BottomNavOrder.default, BottomNavOrder.decode(""))
        assertEquals(BottomNavOrder.default, BottomNavOrder.decode("abc,def"))
        assertEquals(listOf(2, 0, 1, 3), BottomNavOrder.decode(" 2 , x , 0 "))
        assertEquals(listOf(3, 1, 2, 0), BottomNavOrder.decode("3,1,1,2,0"))
    }

    @Test
    fun indexOf_returnsPositionInOrder_orZeroWhenMissing() {
        val order = listOf(2, 0, 3, 1)
        assertEquals(0, BottomNavOrder.indexOf(order, BottomNavOrder.SEARCH))
        assertEquals(3, BottomNavOrder.indexOf(order, BottomNavOrder.HOT))
        assertEquals(2, BottomNavOrder.indexOf(order, BottomNavOrder.PROFILE))
        assertEquals(0, BottomNavOrder.indexOf(order, 99))
    }

    @Test
    fun normalize_resultAlwaysContainsAllFourPagesOnce() {
        var seed = 7
        repeat(50) {
            seed = seed * 31 + 13
            val random = List(seed and 7) { ((seed shr (it * 3)) and 7) - 1 }
            val normalized = BottomNavOrder.normalize(random)
            assertEquals(4, normalized.size)
            assertTrue(normalized.toSet() == BottomNavOrder.default.toSet())
        }
    }
}
