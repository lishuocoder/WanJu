package com.littleblackbox.app.ui.pages

import com.littleblackbox.app.data.VisitHistoryItem
import com.littleblackbox.app.ui.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/**
 * 云浏览历史的日期分组与点击跳转规则：
 * - 分组标题：今天 / 昨天 / 当年 M月d日 / 跨年 yyyy年M月d日；
 * - 时间戳兼容秒级与毫秒级；
 * - 帖子进详情、游戏进游戏详情，数据库等暂不支持打开。
 */
class HistoryGroupingTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 3, 15)

    @Test
    fun historyDateLabel_formatsTodayYesterdayAndDates() {
        assertEquals("今天", historyDateLabel(today, today))
        assertEquals("昨天", historyDateLabel(LocalDate.of(2026, 3, 14), today))
        assertEquals("3月10日", historyDateLabel(LocalDate.of(2026, 3, 10), today))
        assertEquals("1月1日", historyDateLabel(LocalDate.of(2026, 1, 1), today))
        assertEquals("2025年12月31日", historyDateLabel(LocalDate.of(2025, 12, 31), today))
    }

    @Test
    fun historyDateKey_supportsSecondsAndMillis() {
        // 2026-03-15 23:30:00 +08:00
        assertEquals(LocalDate.of(2026, 3, 15), historyDateKey(1773588600L, zone))
        assertEquals(LocalDate.of(2026, 3, 15), historyDateKey(1773588600000L, zone))
        assertEquals(LocalDate.of(1970, 1, 1), historyDateKey(0L, zone))
        // 毫秒级与秒级转换结果一致
        assertEquals(
            historyDateKey(1_700_000_000L, zone),
            historyDateKey(1_700_000_000_000L, zone),
        )
    }

    @Test
    fun buildHistoryRows_groupsAdjacentSameDayItems() {
        val items = listOf(
            item("link", 1773540000L, "今天 10 点"),
            item("link", 1773532800L, "今天 8 点"),
            item("game", 1773500400L, "昨天 23 点"),
            item("link", 1773288000L, "3月12日"),
            item("wiki_article", 1767142800L, "去年跨年"),
        )
        val rows = buildHistoryRows(items, today, zone)
        val expected = listOf(
            HistoryRow.Header("今天"),
            HistoryRow.Entry(items[0]),
            HistoryRow.Entry(items[1]),
            HistoryRow.Header("昨天"),
            HistoryRow.Entry(items[2]),
            HistoryRow.Header("3月12日"),
            HistoryRow.Entry(items[3]),
            HistoryRow.Header("2025年12月31日"),
            HistoryRow.Entry(items[4]),
        )
        assertEquals(expected, rows)
    }

    @Test
    fun buildHistoryRows_skipsHeaderForMissingTimestamp() {
        val items = listOf(
            item("link", 0L, "无时间"),
            item("link", 1773532800L, "今天"),
        )
        val rows = buildHistoryRows(items, today, zone)
        assertEquals(
            listOf(
                HistoryRow.Entry(items[0]),
                HistoryRow.Header("今天"),
                HistoryRow.Entry(items[1]),
            ),
            rows,
        )
        assertEquals(emptyList<HistoryRow>(), buildHistoryRows(emptyList(), today, zone))
    }

    @Test
    fun historyTarget_mapsLinkAndGameOnly() {
        assertEquals(Screen.Post(201345536L), historyTarget(item("link", 1L, "帖子", linkId = 201345536L)))
        assertNull(historyTarget(item("link", 1L, "无 id 帖子")))
        assertEquals(
            Screen.Game(730L, "反恐精英", "pc"),
            historyTarget(item("game", 1L, "反恐精英", steamAppId = 730L, gameType = "pc")),
        )
        assertEquals(
            Screen.Game(730L, "反恐精英", "console"),
            historyTarget(item("game", 1L, "反恐精英", steamAppId = 730L, gameType = "console")),
        )
        assertEquals(
            Screen.Game(730L, "反恐精英", "console"),
            historyTarget(item("game", 1L, "反恐精英", steamAppId = 730L, gameType = "CONSOLE")),
        )
        // 缺省或未知游戏类型统一按 pc 处理
        assertEquals(
            Screen.Game(730L, "反恐精英", "pc"),
            historyTarget(item("game", 1L, "反恐精英", steamAppId = 730L, gameType = "")),
        )
        assertNull(historyTarget(item("game", 1L, "无 id 游戏")))
        assertNull(historyTarget(item("wiki_article", 1L, "数据库条目", linkId = 9L, steamAppId = 9L)))
        assertNull(historyTarget(item("", 1L, "未知类型", linkId = 9L, steamAppId = 9L)))
    }

    private fun item(
        type: String,
        timestamp: Long,
        title: String,
        linkId: Long = 0L,
        steamAppId: Long = 0L,
        gameType: String = "",
    ) = VisitHistoryItem(
        type = type,
        timestamp = timestamp,
        title = title,
        linkId = linkId,
        steamAppId = steamAppId,
        gameType = gameType,
    )
}
