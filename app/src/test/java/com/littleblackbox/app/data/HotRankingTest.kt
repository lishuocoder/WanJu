package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 帖子热榜聚合排序纯函数测试：
 * 板块热度与板块内名次的加权、跨板块去重、无效数据跳过、条数上限与同分兜底。
 */
class HotRankingTest {

    private fun topic(id: Long, name: String, hot: Long) = HotTopic(
        topic = Topic(topicId = id, name = name),
        hotValue = hot,
    )

    private fun link(
        id: Long,
        title: String = "帖子$id",
        commentNum: Int = 0,
        awardNum: Int = 0,
    ) = LinkItem(
        linkId = id,
        title = title,
        commentNum = commentNum,
        awardNum = awardNum,
    )

    @Test
    fun rankHotPosts_weightsTopicHeatAndTopicRank() {
        // A 板块热度 100（开方 10），B 板块热度 400（开方 20）
        val a = topic(1, "冷门板块", 100)
        val b = topic(2, "热门板块", 400)
        val sources = listOf(
            HotPostSource(a, listOf(link(11), link(12), link(13))),
            HotPostSource(b, listOf(link(21), link(22), link(23), link(24), link(25))),
        )
        val ranked = rankHotPosts(sources)
        // B#1(20) > B#2(13.7) > B#3(10.9) > A#1(10) > B#4(9.35) > B#5(8.25) > A#2(6.83) > A#3(5.47)
        assertEquals(
            listOf(21L, 22L, 23L, 11L, 24L, 25L, 12L, 13L),
            ranked.map { it.link.linkId },
        )
        // 板块内名次与来源板块一并保留
        val first = ranked.first()
        assertEquals("热门板块", first.topicName)
        assertEquals(1, first.topicRank)
        assertEquals(400L, first.topicHot)
        // 得分随名次单调递减
        val bScores = ranked.filter { it.topicName == "热门板块" }.map { it.score }
        assertEquals(bScores.sortedDescending(), bScores)
    }

    @Test
    fun rankHotPosts_dedupesSamePostKeepingBestSource() {
        val low = topic(1, "小板块", 100)
        val high = topic(2, "大板块", 900)
        val dup = link(99, title = "多板块热帖")
        val sources = listOf(
            // 99 在小板块排第 1，在大板块排第 3：保留大板块的来源
            HotPostSource(low, listOf(dup, link(100))),
            HotPostSource(high, listOf(link(200), link(201), dup)),
        )
        val ranked = rankHotPosts(sources)
        assertEquals(listOf(200L, 201L, 99L, 100L), ranked.map { it.link.linkId })
        val hit = ranked.first { it.link.linkId == 99L }
        assertEquals("大板块", hit.topicName)
        assertEquals(3, hit.topicRank)
        assertEquals(900L, hit.topicHot)
    }

    @Test
    fun rankHotPosts_skipsInvalidLinksAndZeroHotTopics() {
        val valid = topic(1, "正常板块", 100)
        val zero = topic(2, "无热度板块", 0)
        val sources = listOf(
            HotPostSource(zero, listOf(link(10))),
            HotPostSource(valid, listOf(link(0), link(11), link(-5))),
        )
        assertEquals(listOf(11L), rankHotPosts(sources).map { it.link.linkId })
        // 空来源 / 非法条数直接返回空列表
        assertTrue(rankHotPosts(emptyList()).isEmpty())
        assertTrue(rankHotPosts(listOf(HotPostSource(valid, listOf(link(11)))), limit = 0).isEmpty())
    }

    @Test
    fun rankHotPosts_respectsLimitAndTieBreaksByInteractionThenId() {
        val t1 = topic(1, "板块甲", 100)
        val t2 = topic(2, "板块乙", 100)
        // 两个板块热度相同、同为第 1 名，得分相同：评论 + 奖赏多的排前，再相同按帖子 ID 倒序
        val sources = listOf(
            HotPostSource(t1, listOf(link(5, commentNum = 1, awardNum = 1), link(6, commentNum = 50))),
            HotPostSource(t2, listOf(link(7, commentNum = 10, awardNum = 10), link(8))),
        )
        val ranked = rankHotPosts(sources)
        assertEquals(listOf(7L, 5L, 6L, 8L), ranked.map { it.link.linkId })
        // limit 截断
        assertEquals(listOf(7L, 5L), rankHotPosts(sources, limit = 2).map { it.link.linkId })
    }
}
