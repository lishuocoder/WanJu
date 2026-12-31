package com.littleblackbox.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val wishlistJson = Json { isLenient = true; ignoreUnknownKeys = true }

/**
 * 心愿单里的一款游戏（本机保存，用于「游戏库 → 心愿单」展示与搜索）。
 * [owner] 为账号标识（小黑盒 heybox_id），不同账号的心愿单互不影响；
 * [key] 由游戏类型与 AppID 拼成，同一款游戏在同一个账号的心愿单里只保留一条。
 */
data class WishlistGame(
    val owner: String = "",
    val appId: Long,
    val steamAppId: Long = appId,
    val name: String,
    val nameEn: String = "",
    val image: String = "",
    val icon: String = "",
    val score: String = "",
    val isFree: Boolean = false,
    val priceCurrent: String = "",
    val priceInitial: String = "",
    val discount: Int = 0,
    val gameType: String = "pc",
    val addedAt: Long = 0L,
) {
    val key: String get() = "${gameType}_${steamAppId.takeIf { it > 0L } ?: appId}"
}

/** 转为游戏库卡片条目（复用游戏库列表行渲染）。 */
fun WishlistGame.toLibraryItem(): GameLibraryItem = GameLibraryItem(
    appId = appId,
    steamAppId = steamAppId,
    name = name,
    image = image,
    icon = icon,
    score = score,
    followNum = 0,
    followed = true,
    owned = false,
    isFree = isFree,
    priceCurrent = priceCurrent,
    priceInitial = priceInitial,
    discount = discount,
    gameType = gameType,
)

/**
 * 把一款游戏合并进心愿单：同一账号下同 key 的旧记录被替换并置顶，超出 [max] 条时淘汰最早加入的。
 * 纯函数，便于单元测试。
 */
internal fun mergeWishlist(
    existing: List<WishlistGame>,
    game: WishlistGame,
    max: Int = WishlistStore.MAX_ITEMS,
): List<WishlistGame> {
    if (game.owner.isBlank() || game.name.isBlank() || max <= 0) return existing
    val merged = buildList {
        add(game)
        addAll(existing.filterNot { it.owner == game.owner && it.key == game.key })
    }
    return if (merged.size <= max) merged else merged.sortedByDescending { it.addedAt }.take(max)
}

/** 按账号筛选心愿单，[query] 非空时按游戏名（中文名 / 英文名）不区分大小写模糊搜索，最近加入的在前。 */
internal fun filterWishlistGames(
    items: List<WishlistGame>,
    owner: String,
    query: String = "",
): List<WishlistGame> {
    if (owner.isBlank()) return emptyList()
    val keyword = query.trim().lowercase()
    return items
        .filter { it.owner == owner }
        .filter { game ->
            keyword.isEmpty() ||
                game.name.lowercase().contains(keyword) ||
                game.nameEn.lowercase().contains(keyword)
        }
        .sortedByDescending { it.addedAt }
}

/** 序列化心愿单为 JSON 字符串（用 kotlinx.serialization，便于本地单测验证）。 */
internal fun encodeWishlist(items: List<WishlistGame>): String = buildJsonArray {
    items.forEach { item ->
        add(
            buildJsonObject {
                put("owner", item.owner)
                put("appId", item.appId)
                put("steamAppId", item.steamAppId)
                put("name", item.name)
                put("nameEn", item.nameEn)
                put("image", item.image)
                put("icon", item.icon)
                put("score", item.score)
                put("isFree", item.isFree)
                put("priceCurrent", item.priceCurrent)
                put("priceInitial", item.priceInitial)
                put("discount", item.discount)
                put("gameType", item.gameType)
                put("addedAt", item.addedAt)
            },
        )
    }
}.toString()

/** 反序列化心愿单：容错解析，跳过缺账号 / 缺名称的损坏条目，同账号同 key 去重（保留先出现的较新记录）。 */
internal fun decodeWishlist(raw: String?): List<WishlistGame> {
    if (raw.isNullOrBlank()) return emptyList()
    val arr = runCatching { wishlistJson.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return emptyList()
    val out = ArrayList<WishlistGame>()
    val seen = HashSet<String>()
    arr.objects().forEach { o ->
        val owner = o.str("owner").trim()
        val name = o.str("name").trim()
        val appId = o.long("appId")
        if (owner.isEmpty() || name.isEmpty() || appId <= 0L) return@forEach
        val item = WishlistGame(
            owner = owner,
            appId = appId,
            steamAppId = o.long("steamAppId", appId).takeIf { it > 0L } ?: appId,
            name = name,
            nameEn = o.str("nameEn"),
            image = o.str("image"),
            icon = o.str("icon"),
            score = o.str("score"),
            isFree = o.bool("isFree"),
            priceCurrent = o.str("priceCurrent"),
            priceInitial = o.str("priceInitial"),
            discount = o.int("discount"),
            gameType = o.str("gameType").ifBlank { "pc" },
            addedAt = o.long("addedAt"),
        )
        if (!seen.add("${item.owner}|${item.key}")) return@forEach
        out.add(item)
    }
    return out
}

/**
 * 本机心愿单：官方接口只提供「加入 / 移出心愿单」（/account/follow_game/、/account/unfollow_game/），
 * 没有返回心愿单列表的接口，因此在本机按账号保存一份加入过的心愿单游戏，用于「游戏库 → 心愿单」Tab 查看与搜索；
 * 加入 / 移出时仍会同步调用官方接口，游戏详情页的「已在心愿单」状态以服务端为准。
 * 数据持久化到 SharedPreferences，最多保留 [MAX_ITEMS] 条。
 */
class WishlistStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xhh_wishlist", Context.MODE_PRIVATE)

    var items by mutableStateOf(decodeWishlist(prefs.getString(KEY_ITEMS, null)))
        private set

    /** 某个账号的心愿单（最近加入的在前）；未登录（[owner] 为空）时返回空列表。 */
    fun gamesOf(owner: String?): List<WishlistGame> = filterWishlistGames(items, owner.orEmpty())

    /** 加入心愿单（同账号同游戏已存在时更新信息并置顶）。 */
    fun add(game: WishlistGame) {
        if (game.owner.isBlank() || game.name.isBlank()) return
        val next = mergeWishlist(items, game)
        if (next == items) return
        items = next
        prefs.edit().putString(KEY_ITEMS, encodeWishlist(next)).apply()
    }

    /** 移出心愿单。 */
    fun remove(owner: String?, key: String) {
        if (owner.isNullOrBlank() || key.isBlank()) return
        val next = items.filterNot { it.owner == owner && it.key == key }
        if (next.size == items.size) return
        items = next
        prefs.edit().putString(KEY_ITEMS, encodeWishlist(next)).apply()
    }

    companion object {
        /** 本机最多保留的心愿单条数。 */
        const val MAX_ITEMS = 200
        private const val KEY_ITEMS = "items"
    }
}
