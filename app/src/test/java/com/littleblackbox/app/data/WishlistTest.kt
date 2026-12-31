package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 本机心愿单纯函数测试：合并置顶（同账号同游戏去重）、按账号与关键词筛选、序列化往返与容错。
 */
class WishlistTest {

    private fun game(
        owner: String = "u1",
        appId: Long = 1091500,
        name: String = "赛博朋克2077",
        nameEn: String = "Cyberpunk 2077",
        addedAt: Long = 1L,
        gameType: String = "pc",
    ) = WishlistGame(
        owner = owner,
        appId = appId,
        steamAppId = appId,
        name = name,
        nameEn = nameEn,
        addedAt = addedAt,
        gameType = gameType,
    )

    @Test
    fun mergeWishlist_replacesSameKeyAndPutsNewestFirst() {
        val a = game(appId = 1091500, name = "赛博朋克2077", addedAt = 1L)
        val b = game(appId = 578080, name = "绝地求生", nameEn = "PUBG", addedAt = 2L)
        val merged = mergeWishlist(listOf(a), b)
        assertEquals(listOf(578080L, 1091500L), merged.map { it.appId })

        // 重复加入同一款游戏：替换旧记录并置顶，数量不增加
        val again = a.copy(name = "赛博朋克 2077", addedAt = 3L)
        val replaced = mergeWishlist(merged, again)
        assertEquals(2, replaced.size)
        assertEquals(1091500L, replaced[0].appId)
        assertEquals("赛博朋克 2077", replaced[0].name)

        // 不同账号的同款游戏互不影响
        val otherOwner = game(owner = "u2", addedAt = 4L)
        assertEquals(3, mergeWishlist(replaced, otherOwner).size)

        // 缺账号 / 缺名称的无效数据被忽略
        assertEquals(replaced, mergeWishlist(replaced, game(owner = "", addedAt = 5L)))
        assertEquals(replaced, mergeWishlist(replaced, game(name = "", addedAt = 5L)))
    }

    @Test
    fun mergeWishlist_evictsOldestBeyondMax() {
        val items = listOf(
            game(appId = 1, name = "A", addedAt = 1L),
            game(appId = 2, name = "B", addedAt = 2L),
        )
        val merged = mergeWishlist(items, game(appId = 3, name = "C", addedAt = 3L), max = 2)
        assertEquals(2, merged.size)
        assertEquals(listOf(3L, 2L), merged.map { it.appId })
    }

    @Test
    fun filterWishlistGames_isolatesOwnersAndSearchesName() {
        val items = listOf(
            game(appId = 1, name = "黑神话：悟空", nameEn = "Black Myth: Wukong", addedAt = 1L),
            game(appId = 2, name = "赛博朋克2077", nameEn = "Cyberpunk 2077", addedAt = 3L),
            game(appId = 3, name = "绝地求生", nameEn = "PUBG", addedAt = 2L),
            game(owner = "u2", appId = 4, name = "黑神话：悟空", addedAt = 4L),
        )

        // 只返回当前账号的，按加入时间倒序
        assertEquals(
            listOf(2L, 3L, 1L),
            filterWishlistGames(items, "u1").map { it.appId },
        )
        // 中文名搜索
        assertEquals(listOf(1L), filterWishlistGames(items, "u1", "黑神话").map { it.appId })
        // 英文名不区分大小写
        assertEquals(listOf(2L), filterWishlistGames(items, "u1", "cyberpunk").map { it.appId })
        assertEquals(listOf(3L), filterWishlistGames(items, "u1", "pub").map { it.appId })
        // 搜索不跨越账号
        assertTrue(filterWishlistGames(items, "u2", "赛博").isEmpty())
        // 未登录返回空
        assertTrue(filterWishlistGames(items, "", "").isEmpty())
    }

    @Test
    fun encodeDecodeWishlist_roundTripAndSkipsBrokenEntries() {
        val items = listOf(
            game(appId = 1091500, addedAt = 3L).copy(
                image = "https://img.example/cp.jpg",
                icon = "https://img.example/cp-icon.png",
                score = "8.7",
                isFree = false,
                priceCurrent = "89.4",
                priceInitial = "298",
                discount = 70,
            ),
            game(appId = 578080, name = "绝地求生", nameEn = "PUBG", addedAt = 1L).copy(isFree = true),
        )
        val encoded = encodeWishlist(items)
        assertEquals(items, decodeWishlist(encoded))

        // 损坏数据 / 无效条目被容错跳过
        val broken = """[{"owner":"u1","appId":0,"name":"无效"},{"owner":"","appId":1,"name":"无账号"},"oops",{"owner":"u1","appId":7,"name":"正常"}]"""
        val decoded = decodeWishlist(broken)
        assertEquals(1, decoded.size)
        assertEquals("正常", decoded[0].name)
        assertTrue(decodeWishlist(null).isEmpty())
        assertTrue(decodeWishlist("not json").isEmpty())
    }

    @Test
    fun wishlistGameKey_distinguishesGameType() {
        val pc = game(appId = 1091500, gameType = "pc")
        val console = game(appId = 1091500, gameType = "console")
        assertEquals("pc_1091500", pc.key)
        assertEquals("console_1091500", console.key)
        assertFalse(pc.key == console.key)
    }

    @Test
    fun toLibraryItem_carriesDisplayFields() {
        val item = game(appId = 1091500, addedAt = 1L).copy(
            image = "https://img.example/cp.jpg",
            score = "8.7",
            isFree = false,
            priceCurrent = "89.4",
            priceInitial = "298",
            discount = 70,
        ).toLibraryItem()
        assertEquals(1091500L, item.appId)
        assertEquals("赛博朋克2077", item.name)
        assertEquals("https://img.example/cp.jpg", item.image)
        assertEquals("8.7", item.score)
        assertTrue(item.followed)
        assertEquals(0, item.followNum)
        assertEquals("89.4", item.priceCurrent)
        assertEquals("298", item.priceInitial)
        assertEquals(70, item.discount)
        assertEquals("pc", item.gameType)
    }
}
