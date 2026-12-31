package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 游戏详情扩展数据解析测试：
 * - user_num.game_data[]：当前在线 / 史低价格 / 昨日峰值在线 / 全球销量排行等统计项，以及「15日在线趋势」的 peak_values 曲线；
 * - heybox_price：cost_coin / original_coin 按 1000 盒币 = 1 元换算、折扣、史低标记与优惠券；
 * - comment_stats：五星占比、评分人数、期待人数；
 * - multidimensional_score_radar：多元评分维度；
 * - common_tags[].detail_list[]：游戏特性；menu_v2 dlc：DLC 数量。
 * 字段取自真实接口响应（PUBG 578080 与赛博朋克 2077 1091500）。
 */
class GameDetailExtraTest {

    private fun resultOf(raw: String): JsonObject {
        val root = Json.parseToJsonElement(raw) as JsonObject
        return (root["result"] as? JsonObject) ?: root
    }

    @Test
    fun parseGameDetail_readsStatsTrendPriceRatingRadarFeaturesAndDlc() {
        val detail = parseGameDetail(
            resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "appid": 1091500,
                    "steam_appid": 1091500,
                    "name": "赛博朋克 2077",
                    "is_free": false,
                    "score": "8.7",
                    "menu_v2": [
                      { "type": "release_date", "value": "2020年12月10日" },
                      { "type": "developer", "value": "CD PROJEKT RED" },
                      { "type": "dlc", "value": "查看4款" }
                    ],
                    "user_num": {
                      "game_data": [
                        { "desc": "当前在线", "value": "4.3" },
                        { "desc": "史低价格", "value": "￥89.4" },
                        { "desc": "15日在线趋势", "value": "-", "peak_values": [
                          { "peak_value": "120000", "time": 1797436800 },
                          { "peak_value": "98000", "time": 1797350400 }
                        ] },
                        { "desc": "昨日峰值在线", "value": "5.8", "rank": "#32" },
                        { "desc": "全球销量排行", "value": "#12" },
                        { "desc": "空数据", "value": "-" }
                      ]
                    },
                    "heybox_price": {
                      "discount": 70,
                      "is_lowest": 1,
                      "new_lowest": 0,
                      "cost_coin": 89400,
                      "original_coin": 298000,
                      "coupon_info": { "coupon_desc": "领券9折", "final_price": "81" }
                    },
                    "comment_stats": {
                      "star_1": "4.5644",
                      "star_2": "2.1065",
                      "star_3": "5.8264",
                      "star_4": "16.2813",
                      "star_5": "71.2214",
                      "expect_num": 3924,
                      "score_comment": "51507.5"
                    },
                    "multidimensional_score_radar": {
                      "total_num": 14062,
                      "dimension_list": [
                        { "dimension_name": "故事剧情", "score": "9.4" },
                        { "dimension_name": "视觉画面", "score": "9.6" },
                        { "dimension_name": "", "score": "1.0" }
                      ]
                    },
                    "common_tags": [
                      { "desc_list": ["中文"], "detail_list": [
                        { "name": "支持中文", "desc": "是" },
                        { "name": "支持Steam Deck", "desc": "不支持/未知" },
                        { "name": "支持中文", "desc": "重复项应忽略" }
                      ] }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        // 统计项：跳过「15日在线趋势」与值为 "-" 的占位项
        assertEquals(4, detail.stats.size)
        assertEquals(GameStat("当前在线", "4.3"), detail.stats[0])
        assertEquals(GameStat("史低价格", "￥89.4"), detail.stats[1])
        assertEquals(GameStat("昨日峰值在线", "5.8", "#32"), detail.stats[2])
        assertEquals("#12", detail.stats[3].value)

        // 在线趋势按时间升序
        assertEquals(2, detail.onlineTrend.size)
        assertEquals(1797350400L, detail.onlineTrend[0].time)
        assertEquals(98000L, detail.onlineTrend[0].value)
        assertEquals(120000L, detail.onlineTrend[1].value)

        // 价格：盒币换算为元，含折扣 / 史低 / 优惠券
        assertEquals(
            GamePrice(
                current = "89.4",
                original = "298",
                discount = 70,
                isLowest = true,
                newLowest = false,
                couponDesc = "领券9折",
                couponPrice = "81",
            ),
            detail.price,
        )

        // 评分分布与人数
        assertEquals(5, detail.rating.starPercents.size)
        assertEquals(4.5644f, detail.rating.starPercents[0], 0.0001f)
        assertEquals(71.2214f, detail.rating.starPercents[4], 0.0001f)
        assertEquals(51507, detail.rating.total)
        assertEquals(3924, detail.rating.expectNum)

        // 多元评分与特性
        assertEquals(14062, detail.radarTotal)
        assertEquals(
            listOf(GameRadarScore("故事剧情", "9.4"), GameRadarScore("视觉画面", "9.6")),
            detail.radarScores,
        )
        assertEquals(listOf("支持中文" to "是", "支持Steam Deck" to "不支持/未知"), detail.features)

        // DLC 去掉「查看」前缀
        assertEquals("4款", detail.dlcText)
        assertEquals("2020年12月10日", detail.releaseDate)
    }

    @Test
    fun parseGameDetail_freeGameHasNoPriceAndMissingSectionsDefaultEmpty() {
        val detail = parseGameDetail(
            resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "appid": 578080,
                    "name": "PUBG",
                    "is_free": true,
                    "heybox_price": { "cost_coin": 6700, "original_coin": 6700, "discount": 0 }
                  }
                }
                """.trimIndent(),
            ),
        )
        assertTrue(detail.isFree)
        assertEquals(GamePrice(), detail.price)
        assertTrue(detail.stats.isEmpty())
        assertTrue(detail.onlineTrend.isEmpty())
        assertTrue(detail.rating.starPercents.isEmpty())
        assertEquals(0, detail.rating.total)
        assertTrue(detail.radarScores.isEmpty())
        assertTrue(detail.features.isEmpty())
        assertEquals("", detail.dlcText)
    }

    @Test
    fun formatCoinYuan_trimsTrailingZeros() {
        assertEquals("89.4", formatCoinYuan(89400))
        assertEquals("298", formatCoinYuan(298000))
        assertEquals("6.7", formatCoinYuan(6700))
        assertEquals("89.45", formatCoinYuan(89450))
        assertEquals("", formatCoinYuan(0))
        assertEquals("", formatCoinYuan(-5))
    }

    @Test
    fun parseGameSearch_readsGameItemsAndSkipsOtherTypes() {
        val page = parseGameSearch(
            resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "items": [
                      { "type": "space" },
                      { "type": "game", "info": {
                        "steam_appid": 1091500,
                        "name": "赛博朋克2077",
                        "image": "http://img.example/cp.jpg",
                        "appicon": "https://img.example/cp-icon.png",
                        "score": "8.7",
                        "game_type": "pc",
                        "is_free": false,
                        "price": { "current": "89.4", "initial": "298", "discount": 70 }
                      } },
                      { "type": "game", "info": {
                        "steam_appid": 578080,
                        "name": "绝地求生",
                        "is_free": true,
                        "game_type": "pc"
                      } },
                      { "type": "topic", "info": { "name": "话题不算游戏" } }
                    ]
                  }
                }
                """.trimIndent(),
            ),
            limit = 3,
        )

        assertEquals(2, page.items.size)
        // 原始条目 4 条（含 space / topic）达到 limit，视为可能还有下一页
        assertTrue(page.hasMore)
        val cp = page.items[0]
        assertEquals(1091500L, cp.appId)
        assertEquals(1091500L, cp.steamAppId)
        assertEquals("赛博朋克2077", cp.name)
        // http 图片地址统一升为 https
        assertEquals("https://img.example/cp.jpg", cp.image)
        assertEquals("https://img.example/cp-icon.png", cp.icon)
        assertEquals("8.7", cp.score)
        assertEquals("89.4", cp.priceCurrent)
        assertEquals("298", cp.priceInitial)
        assertEquals(70, cp.discount)
        assertFalse(cp.isFree)
        val pubg = page.items[1]
        assertEquals(578080L, pubg.steamAppId)
        assertTrue(pubg.isFree)
        assertEquals("pc", pubg.gameType)

        // 少于 limit 条时没有下一页
        assertFalse(parseGameSearch(resultOf("""{"items":[{"type":"game","info":{"steam_appid":1,"name":"A"}}]}"""), limit = 20).hasMore)
    }
}
