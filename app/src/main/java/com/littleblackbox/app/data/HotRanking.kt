package com.littleblackbox.app.data

import kotlin.math.pow
import kotlin.math.sqrt

/**
 * 帖子热榜聚合的单个来源：一个热门板块 + 该板块按官方热榜排序（sort_filter=hot-rank）取到的一页帖子。
 */
data class HotPostSource(val topic: HotTopic, val links: List<LinkItem>)

/** 帖子热榜条目：帖子本身、它来自哪个板块的第几名，以及综合得分。 */
data class HotPost(
    val link: LinkItem,
    val topicName: String,
    val topicHot: Long,
    val topicRank: Int,
    val score: Double,
)

/** 单个板块参与聚合时取的帖子数（热榜接口一页 20 条）。 */
internal const val HOT_POSTS_PER_TOPIC = 20

/** 参与聚合的热门板块数量：按板块热度取前 N 个，避免请求过多。 */
internal const val HOT_POST_SOURCE_TOPICS = 10

/** 帖子热榜最终返回的条数上限。 */
internal const val HOT_POST_LIMIT = 50

/**
 * 把多个板块的热帖聚合为一份帖子热榜（纯函数，便于单测）。
 * 官方没有全站文章热榜接口，这里用「热门板块的官方热帖榜」近似聚合：
 * - 得分 = sqrt(板块热度) / (板块内名次 ^ 0.55)：
 *   板块热度先开方，压平头部大板块与中小板块的数量级差；名次越靠后缓慢衰减，
 *   让各板块前几名都能露脸，又不至于冷门帖被大板块的权重硬抬上来；
 * - 同一帖子出现在多个板块时，只保留得分最高的一次（最靠前 / 板块最热的那条来源）；
 * - 板块热度 <= 0 的帖子无法跨板块比较，直接跳过；
 * - 得分相同时互动（评论 + 奖赏）多的在前，再按帖子 ID 倒序，保证结果稳定。
 */
internal fun rankHotPosts(
    sources: List<HotPostSource>,
    limit: Int = HOT_POST_LIMIT,
): List<HotPost> {
    if (sources.isEmpty() || limit <= 0) return emptyList()
    val best = LinkedHashMap<Long, HotPost>()
    sources.forEach { source ->
        val hot = source.topic.hotValue
        if (hot <= 0L) return@forEach
        val topicFactor = sqrt(hot.toDouble())
        source.links.forEachIndexed { index, link ->
            if (link.linkId <= 0L) return@forEachIndexed
            val rank = index + 1
            val score = topicFactor / rank.toDouble().pow(0.55)
            val prev = best[link.linkId]
            if (prev == null || score > prev.score) {
                best[link.linkId] = HotPost(
                    link = link,
                    topicName = source.topic.topic.name,
                    topicHot = hot,
                    topicRank = rank,
                    score = score,
                )
            }
        }
    }
    return best.values
        .sortedWith(
            compareByDescending<HotPost> { it.score }
                .thenByDescending { it.link.awardNum + it.link.commentNum }
                .thenByDescending { it.link.linkId },
        )
        .take(limit)
}
