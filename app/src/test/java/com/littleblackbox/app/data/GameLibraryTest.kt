package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 游戏库列表解析测试（/game/owned_game/game_list 与 /game/owned_game/hot_list）。
 * 返回结构来自网页端 JS 与匿名探测：result.game_list[]，条目含 appid / steam_appid、name、image / appicon、
 * score、follow_num、follow_state / own_state、is_free 与 price（current / initial / discount）。
 */
class GameLibraryTest {

    private fun json(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    private fun resultOf(raw: String): JsonObject {
        val root = json(raw)
        return (root["result"] as? JsonObject) ?: root
    }

    @Test
    fun parseGameLibrary_readsFreeAndDiscountedGames() {
        val page = parseGameLibrary(
            resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "game_list": [
                      {
                        "appid": 1203220,
                        "steam_appid": 1203220,
                        "name": "永劫无间",
                        "image": "https://img.example/naraka.jpg",
                        "appicon": "https://img.example/naraka-icon.webp",
                        "score": "5.6",
                        "score_desc": "",
                        "follow_num": 508822,
                        "follow_state": "unfollowing",
                        "is_free": true,
                        "game_type": "pc"
                      },
                      {
                        "appid": 1426210,
                        "steam_appid": 1426210,
                        "name": "双人成行",
                        "image": "http://img.example/it-takes-two.jpg",
                        "appicon": "https://img.example/it-takes-two-icon.webp",
                        "score": "8.8",
                        "follow_num": 123456,
                        "follow_state": "following",
                        "is_free": false,
                        "game_type": "pc",
                        "price": {
                          "initial": "198",
                          "current": "39.6",
                          "discount": 80,
                          "deadline_date": "剩余5天"
                        }
                      }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        assertEquals(2, page.items.size)
        assertFalse(page.hasMore)

        val free = page.items[0]
        assertEquals(1203220L, free.appId)
        assertEquals(1203220L, free.steamAppId)
        assertEquals("永劫无间", free.name)
        assertEquals("https://img.example/naraka.jpg", free.image)
        assertEquals("https://img.example/naraka-icon.webp", free.icon)
        assertEquals("5.6", free.score)
        assertEquals(508822, free.followNum)
        assertTrue(free.isFree)
        assertFalse(free.followed)
        assertFalse(free.owned)
        assertEquals("", free.priceCurrent)
        assertEquals(0, free.discount)

        val paid = page.items[1]
        assertEquals("双人成行", paid.name)
        // http 图片地址统一升为 https
        assertEquals("https://img.example/it-takes-two.jpg", paid.image)
        assertEquals("8.8", paid.score)
        assertFalse(paid.isFree)
        assertTrue(paid.followed)
        assertEquals("39.6", paid.priceCurrent)
        assertEquals("198", paid.priceInitial)
        assertEquals(80, paid.discount)
    }

    @Test
    fun parseGameLibrary_readsOwnedStateAndFallbacks() {
        val page = parseGameLibrary(
            resultOf(
                """
                {
                  "status": "ok",
                  "result": {
                    "game_list": [
                      {
                        "appid": 730,
                        "name": "反恐精英：全球攻势",
                        "follow_state": "owned",
                        "head_image_616_353": "https://img.example/cs2-header.jpg",
                        "game_type": "pc"
                      },
                      {
                        "appid": 578080,
                        "steam_appid": 578080,
                        "name": "绝地求生",
                        "own_state": 1,
                        "follow_state_v2": "following",
                        "image": "https://img.example/pubg.jpg"
                      },
                      { "name": "缺少 appid 的条目应被忽略" },
                      { "steam_appid": 0, "appid": 0, "name": "全零 appid 也应被忽略" }
                    ]
                  }
                }
                """.trimIndent(),
            ),
        )

        assertEquals(2, page.items.size)
        val cs2 = page.items[0]
        assertEquals(730L, cs2.appId)
        assertEquals(730L, cs2.steamAppId)
        assertEquals("https://img.example/cs2-header.jpg", cs2.image)
        assertTrue(cs2.owned)
        assertFalse(cs2.followed)

        val pubg = page.items[1]
        assertEquals(578080L, pubg.steamAppId)
        assertTrue(pubg.owned)
        assertTrue(pubg.followed)
        assertEquals("pc", pubg.gameType)
    }

    @Test
    fun parseGameLibrary_hasMoreOnlyWhenPageIsFull() {
        val two = """
            {"status":"ok","result":{"game_list":[
              {"appid":1,"name":"A"},
              {"appid":2,"name":"B"}
            ]}}
        """.trimIndent()
        assertTrue(parseGameLibrary(resultOf(two), limit = 2).hasMore)
        assertFalse(parseGameLibrary(resultOf(two), limit = 3).hasMore)

        val empty = parseGameLibrary(resultOf("""{"status":"ok","result":{}}"""), limit = 40)
        assertTrue(empty.items.isEmpty())
        assertFalse(empty.hasMore)
    }
}
