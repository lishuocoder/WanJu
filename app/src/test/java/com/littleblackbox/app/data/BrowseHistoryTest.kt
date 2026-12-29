package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 本机浏览历史纯函数（合并去重 / 上限 / 非法输入）测试。 */
class BrowseHistoryTest {

    private fun item(id: Long, title: String = "帖子$id", at: Long = id) =
        BrowseHistoryItem(linkId = id, title = title, author = "作者", cover = "", viewedAt = at)

    @Test
    fun mergeBrowseHistory_dedupesAndMovesToTop() {
        val existing = listOf(item(1), item(2), item(3))
        val merged = mergeBrowseHistory(existing, item(2, title = "新标题", at = 99))
        assertEquals(listOf(2L, 1L, 3L), merged.map { it.linkId })
        assertEquals("新标题", merged[0].title)
        assertEquals(99L, merged[0].viewedAt)
        assertEquals("帖子1", merged[1].title)
    }

    @Test
    fun mergeBrowseHistory_capsAtMaxItems() {
        var list = emptyList<BrowseHistoryItem>()
        repeat(40) { i -> list = mergeBrowseHistory(list, item((i + 1).toLong())) }
        assertEquals(30, BrowseHistoryStore.MAX_ITEMS)
        assertEquals(BrowseHistoryStore.MAX_ITEMS, list.size)
        assertEquals(40L, list.first().linkId)
        assertEquals(11L, list.last().linkId)
        assertEquals(list.size, list.map { it.linkId }.distinct().size)
    }

    @Test
    fun mergeBrowseHistory_ignoresInvalidItemAndNonPositiveMax() {
        val existing = listOf(item(1))
        assertEquals(existing, mergeBrowseHistory(existing, item(0)))
        assertEquals(existing, mergeBrowseHistory(existing, item(2), max = 0))
        assertTrue(mergeBrowseHistory(emptyList(), item(5)).single().linkId == 5L)
    }
}
