package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 举报 / 作者卡片 / @用户 / 云浏览历史 / 官方消息 / 游戏详情解析测试。
 * 接口返回结构来自网页端 JS 与匿名探测：
 * - /bbs/app/api/get/forbid_reason：result 为字符串或对象数组；
 * - /bbs/app/link/author_info：result.author_info + bbs_info.blocking / follow_status；
 * - /bbs/app/api/at/search：result.users[]；
 * - /bbs/app/profile/history/visit：result.history_visit[]，content 内嵌；
 * - /bbs/notify/official_msg_v2/list：result.entry_info.name + result.messages[]，thumb_size == 2 为大图；
 * - /game/get_game_detail/：顶层字段 + screenshots / menu_v2 / platforms_list / common_tags / game_award / morelike / topic_detail。
 */
class NewFeaturesParsersTest {

    private fun json(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    /** 与 XhhClient.get 的解包行为一致：优先取 result 对象，数据在顶层时退回 root。 */
    private fun resultOf(raw: String): JsonObject {
        val root = json(raw)
        return (root["result"] as? JsonObject) ?: root
    }

    @Test
    fun parseReportReasons_readsStringAndObjectArrays() {
        val strings = parseReportReasons(
            json("""{"status":"ok","result":["垃圾广告","人身攻击","  ","垃圾广告","色情低俗"]}"""),
        )
        assertEquals(listOf("垃圾广告", "人身攻击", "色情低俗"), strings)

        val objects = parseReportReasons(
            json("""{"status":"ok","result":[{"reason":"引战"},{"name":"抄袭"},{"title":"其他","text":"备用"}]}"""),
        )
        assertEquals(listOf("引战", "抄袭", "其他"), objects)

        assertEquals(listOf("低俗"), parseReportReasons(json("""{"status":"ok","reasons":["低俗"]}""")))
        assertTrue(parseReportReasons(json("""{"status":"ok"}""")).isEmpty())
    }

    @Test
    fun parseAuthorInfo_readsNestedAuthorInfoAndBbsState() {
        val info = parseAuthorInfo(resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "author_info": {
                      "userid": 19162052,
                      "username": "君遥",
                      "avatar": "http://img.cn/1.jpg",
                      "level_info": { "level": 25 },
                      "signature": " 签名在这里 ",
                      "bbs_info": { "blocking": 1, "follow_status": 2 }
                    }
                  }
                }
                """.trimIndent(),
            ),
        )
        assertEquals("19162052", info.user.userId)
        assertEquals("君遥", info.user.username)
        assertEquals("https://img.cn/1.jpg", info.user.avatar)
        assertEquals(25, info.user.level)
        assertEquals("签名在这里", info.signature)
        assertTrue(info.blocking)
        assertEquals(2, info.followStatus)

        val flat = parseAuthorInfo(resultOf("""{"userid":"7","username":"甲","blocking":0,"follow_status":0,"signature":""}"""),
        )
        assertEquals("7", flat.user.userId)
        assertFalse(flat.blocking)
        assertEquals(0, flat.followStatus)
    }

    @Test
    fun parseAtUsers_readsUsersAndDedupes() {
        val users = parseAtUsers(resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "users": [
                      { "userid": "1", "username": "君遥", "avatar": "http://img.cn/1.jpg", "level_info": { "level": 25 } },
                      { "userid": "1", "username": "君遥", "avatar": "http://img.cn/1.jpg" },
                      { "user_id": "2", "nickname": "乙" },
                      { "userid": "", "username": "" }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )
        assertEquals(2, users.size)
        assertEquals("1", users[0].userId)
        assertEquals("君遥", users[0].username)
        assertEquals("https://img.cn/1.jpg", users[0].avatar)
        assertEquals(25, users[0].level)
        assertEquals("2", users[1].userId)
        assertEquals("乙", users[1].username)
        assertTrue(parseAtUsers(resultOf("""{"status":"ok"}""")).isEmpty())
    }

    @Test
    fun parseVisitHistory_readsLinkGameWikiItems() {
        val page = parseVisitHistory(resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "history_visit": [
                      {
                        "type": "link",
                        "timestamp": 1798536659,
                        "id": 555,
                        "content": { "linkid": "201345536", "title": "帖子标题", "image": "http://img.cn/1.jpg", "extra_tag": "原神" }
                      },
                      {
                        "type": "game",
                        "timestamp": 1798530000,
                        "id": 730,
                        "content": { "name": "反恐精英", "image": "//img.cn/g.jpg", "steam_appid": "730", "game_type": "pc" }
                      },
                      {
                        "type": "wiki_article",
                        "timestamp": 1798520000,
                        "content": { "title": "图鉴条目", "image": "https://img.cn/w.jpg", "extra_tag": "原神" }
                      },
                      {
                        "type": "",
                        "timestamp": 0,
                        "content": { "title": "无类型游戏", "steam_appid": 12345 }
                      },
                      { "timestamp": 0, "content": {} }
                    ]
                  }
                }
                """.trimIndent(),
            ),
            limit = 2,
        )
        assertEquals(4, page.items.size)
        assertTrue(page.hasMore)

        val link = page.items[0]
        assertEquals("link", link.type)
        assertEquals(1798536659L, link.timestamp)
        assertEquals("帖子标题", link.title)
        assertEquals("https://img.cn/1.jpg", link.image)
        assertEquals("原神", link.extraTag)
        assertEquals(201345536L, link.linkId)
        assertEquals(0L, link.steamAppId)

        val game = page.items[1]
        assertEquals("game", game.type)
        assertEquals("反恐精英", game.title)
        assertEquals("https://img.cn/g.jpg", game.image)
        assertEquals(0L, game.linkId)
        assertEquals(730L, game.steamAppId)
        assertEquals("pc", game.gameType)

        val wiki = page.items[2]
        assertEquals("wiki_article", wiki.type)
        assertEquals("图鉴条目", wiki.title)
        assertEquals("原神", wiki.extraTag)
        assertEquals(0L, wiki.linkId)
        assertEquals(0L, wiki.steamAppId)

        val inferred = page.items[3]
        assertEquals("game", inferred.type)
        assertEquals(12345L, inferred.steamAppId)

        assertFalse(parseVisitHistory(resultOf("""{"status":"ok","result":{"history_visit":[]}}"""), limit = 30).hasMore)
        // 条数不足一页时没有更多
        val short = parseVisitHistory(resultOf("""{"status":"ok","result":{"history_visit":[{"type":"link","timestamp":1,"content":{"linkid":1,"title":"a"}}]}}"""),
            limit = 30,
        )
        assertFalse(short.hasMore)
    }

    @Test
    fun parseOfficialMessages_readsEntryAndLargeThumb() {
        val page = parseOfficialMessages(resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "entry_info": { "name": " 官方消息 " },
                    "messages": [
                      {
                        "timestamp": 1798500000,
                        "title": "<b>版本更新</b>",
                        "text": "<p>新功能上线</p>",
                        "thumb": "http://img.cn/t.jpg",
                        "thumb_size": 2,
                        "sender_name": "小黑盒官方",
                        "sender_avatar": "//img.cn/a.jpg",
                        "protocol": "heybox://{\"link_id\":123}"
                      },
                      {
                        "time": 1798400000,
                        "title": "活动",
                        "content": "活动内容",
                        "image": "https://img.cn/t2.jpg",
                        "thumb_size": 1,
                        "protocol": ""
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
            limit = 20,
        )
        assertEquals("官方消息", page.entryName)
        assertEquals(2, page.messages.size)
        assertFalse(page.hasMore)

        val first = page.messages[0]
        assertEquals(1798500000L, first.timestamp)
        assertEquals("版本更新", first.title)
        assertEquals("新功能上线", first.text)
        assertEquals("https://img.cn/t.jpg", first.thumb)
        assertTrue(first.largeThumb)
        assertEquals("小黑盒官方", first.senderName)
        assertEquals("https://img.cn/a.jpg", first.senderAvatar)
        assertEquals("heybox://{\"link_id\":123}", first.protocol)

        val second = page.messages[1]
        assertEquals(1798400000L, second.timestamp)
        assertEquals("活动", second.title)
        assertEquals("活动内容", second.text)
        assertEquals("https://img.cn/t2.jpg", second.thumb)
        assertFalse(second.largeThumb)
        assertEquals("", second.senderName)
        assertEquals("", second.senderAvatar)

        val full = parseOfficialMessages(resultOf("""{"status":"ok","result":{"messages":[{"title":"a"},{"title":"b"}]}}"""),
            limit = 2,
        )
        assertTrue(full.hasMore)
    }

    @Test
    fun parseOfficialTarget_extractsLinkUserAndUrl() {
        assertEquals(
            OfficialTarget(linkId = 201345536L),
            parseOfficialTarget("heybox://{\"link_id\":201345536,\"source\":\"official\"}"),
        )
        assertEquals(
            OfficialTarget(userId = "19162052"),
            parseOfficialTarget("heybox://open?{\"params\":{\"user_id\":\"19162052\"},\"title\":\"作者\"}"),
        )
        assertEquals(
            OfficialTarget(url = "https://www.xiaoheihe.cn/app"),
            parseOfficialTarget("heybox://{\"url\":\"http://www.xiaoheihe.cn/app\"}"),
        )
        assertNull(parseOfficialTarget("heybox://{\"path\":\"/app/bbs/link/88\"}"))
        assertNull(parseOfficialTarget(""))
        assertNull(parseOfficialTarget("https://example.com"))
        // JSON 非法时回退正则兜底
        assertEquals(
            OfficialTarget(linkId = 777L),
            parseOfficialTarget("heybox://{\"link_id\": 777, bad}"),
        )
    }

    @Test
    fun parseGameDetail_readsCoreFieldsMediaTagsAndMoreLike() {
        val detail = parseGameDetail(resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "appid": 730,
                    "steam_appid": 730,
                    "name": "反恐精英：全球攻势",
                    "name_en": "Counter-Strike: Global Offensive",
                    "appicon": "http://img.cn/icon.jpg",
                    "image": "//img.cn/cover.jpg",
                    "score": "9.1",
                    "score_desc": "特别好评",
                    "follow_num": 1234567,
                    "follow_num_str": "123.4万",
                    "follow_state": "following",
                    "is_free": true,
                    "purchase_url": "https://store.steampowered.com/app/730",
                    "game_type": "pc",
                    "about_the_game": "<p>经典射击游戏</p>",
                    "screenshots": [
                      { "url": "https://img.cn/s1.jpg", "thumbnail": "https://img.cn/s1_t.jpg", "type": "image" },
                      { "url": "https://img.cn/v.mp4", "thumbnail": "https://img.cn/v_t.jpg", "type": "movie" },
                      { "url": "", "thumbnail": "" }
                    ],
                    "menu_v2": [
                      { "type": "release_date", "value": "2012-08-21" },
                      { "type": "developer", "value": "Valve" },
                      { "type": "publisher", "value": "Valve" }
                    ],
                    "platforms_list": [{ "name": "PC" }, { "name": "Mac" }],
                    "common_tags": [{ "desc_list": ["射击", "多人", "竞技", "射击"] }],
                    "game_award": [
                      { "desc": "金摇杆奖", "detail_name": "年度游戏" },
                      { "desc": "", "detail_name": "" }
                    ],
                    "morelike": [
                      { "steam_appid": 570, "name": "Dota 2", "image": "https://img.cn/d.jpg", "game_type": "pc" },
                      { "appid": 0, "name": "无效" },
                      { "appid": 440, "name": "TF2" }
                    ],
                    "comment_stats": { "score_comment": "98542.5" },
                    "topic_detail": { "topic_id": 7214, "name": "CSGO" }
                  }
                }
                """.trimIndent(),
            ),
        )
        assertEquals(730L, detail.appId)
        assertEquals(730L, detail.steamAppId)
        assertEquals("反恐精英：全球攻势", detail.name)
        assertEquals("Counter-Strike: Global Offensive", detail.nameEn)
        assertEquals("https://img.cn/icon.jpg", detail.icon)
        assertEquals("https://img.cn/cover.jpg", detail.cover)
        assertEquals("9.1", detail.score)
        assertEquals("特别好评", detail.scoreDesc)
        assertEquals(98542, detail.scoreCount)
        assertEquals(1234567, detail.followNum)
        assertEquals("123.4万", detail.followNumStr)
        assertTrue(detail.followed)
        assertTrue(detail.isFree)
        assertEquals("https://store.steampowered.com/app/730", detail.purchaseUrl)
        assertEquals("pc", detail.gameType)
        assertEquals("经典射击游戏", detail.description)
        assertEquals("2012-08-21", detail.releaseDate)
        assertEquals("Valve", detail.developer)
        assertEquals("Valve", detail.publisher)
        assertEquals(7214L, detail.topicId)
        assertEquals("CSGO", detail.topicName)

        assertEquals(2, detail.media.size)
        assertEquals(GameMedia("https://img.cn/s1.jpg", "https://img.cn/s1_t.jpg", false), detail.media[0])
        assertEquals(GameMedia("https://img.cn/v.mp4", "https://img.cn/v_t.jpg", true), detail.media[1])

        assertEquals(listOf("免费", "PC", "Mac", "射击", "多人", "竞技"), detail.tags)
        assertEquals(listOf("金摇杆奖 年度游戏"), detail.awards)

        assertEquals(2, detail.moreLike.size)
        assertEquals(GameBrief(570L, "Dota 2", "https://img.cn/d.jpg", "pc"), detail.moreLike[0])
        assertEquals(GameBrief(440L, "TF2", "", "pc"), detail.moreLike[1])
    }

    @Test
    fun parseGameDetail_followedViaBindFollowAndDefaults() {
        val followed = parseGameDetail(resultOf("""{"status":"ok","result":{"appid":570,"bind_follow":1,"follow_state":"none"}}"""),
        )
        assertEquals(570L, followed.appId)
        assertEquals(570L, followed.steamAppId)
        assertTrue(followed.followed)
        assertEquals("pc", followed.gameType)
        assertFalse(followed.isFree)
        assertEquals(0, followed.scoreCount)
        assertTrue(followed.media.isEmpty())
        assertTrue(followed.moreLike.isEmpty())
    }

    @Test
    fun parseTopic_readsGameAppIdFromBothShapes() {
        val direct = parseTopic(json("""{"topic_id":1,"name":"CSGO","app_id":730,"game_type":"pc"}"""))
        assertEquals(730L, direct.gameAppId)
        assertEquals("pc", direct.gameType)

        val nested = parseTopic(json("""{"topic_id":2,"name":"原神","game":{"app_id":123456,"game_type":"mobile"}}"""))
        assertEquals(123456L, nested.gameAppId)
        assertEquals("mobile", nested.gameType)

        val plain = parseTopic(json("""{"topic_id":3,"name":"校园生活"}"""))
        assertEquals(0L, plain.gameAppId)
        assertEquals("", plain.gameType)
    }

    @Test
    fun buildReportForm_onlyCarriesMatchingTargetId() {
        val link = buildReportForm("link", "垃圾广告", "广告内容", linkId = 201345536L)
        assertEquals("link", link["object_type"])
        assertEquals("垃圾广告", link["report_reason"])
        assertEquals("广告内容", link["report_desc"])
        assertEquals(201345536L, link["link_id"])
        assertEquals("", link["comment_id"])

        val comment = buildReportForm("comment", "人身攻击", "", commentId = 9988L)
        assertEquals("comment", comment["object_type"])
        assertEquals("人身攻击", comment["report_reason"])
        assertEquals("", comment["report_desc"])
        assertEquals("", comment["link_id"])
        assertEquals(9988L, comment["comment_id"])
    }
}
