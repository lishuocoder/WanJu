package com.littleblackbox.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * 一条本机浏览历史记录（帖子）。
 * [viewedAt] 为秒级时间戳，可直接交给 formatTime 展示相对时间。
 */
data class BrowseHistoryItem(
    val linkId: Long,
    val title: String = "",
    val author: String = "",
    val cover: String = "",
    val viewedAt: Long = 0L,
)

/**
 * 把一条新浏览记录合并进已有历史：去重置顶（同一帖子只保留最新一条），最多保留 [max] 条。
 * 纯函数，便于单元测试；[BrowseHistoryStore] 与单测共用。
 */
internal fun mergeBrowseHistory(
    existing: List<BrowseHistoryItem>,
    item: BrowseHistoryItem,
    max: Int = BrowseHistoryStore.MAX_ITEMS,
): List<BrowseHistoryItem> {
    if (item.linkId == 0L || max <= 0) return existing
    return buildList {
        add(item)
        addAll(existing.filter { it.linkId != item.linkId })
    }.take(max)
}

/** 序列化浏览历史为 JSON 字符串。 */
internal fun encodeBrowseHistory(items: List<BrowseHistoryItem>): String {
    val arr = JSONArray()
    items.forEach { item ->
        val o = JSONObject()
        o.put("linkId", item.linkId)
        o.put("title", item.title)
        o.put("author", item.author)
        o.put("cover", item.cover)
        o.put("viewedAt", item.viewedAt)
        arr.put(o)
    }
    return arr.toString()
}

/** 反序列化浏览历史：容错解析，跳过损坏条目并去重（保留先出现的较新记录）。 */
internal fun decodeBrowseHistory(raw: String?): List<BrowseHistoryItem> {
    if (raw.isNullOrBlank()) return emptyList()
    val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
    val out = ArrayList<BrowseHistoryItem>()
    val seen = HashSet<Long>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val linkId = o.optLong("linkId", 0L)
        if (linkId == 0L || !seen.add(linkId)) continue
        out.add(
            BrowseHistoryItem(
                linkId = linkId,
                title = o.optString("title"),
                author = o.optString("author"),
                cover = o.optString("cover"),
                viewedAt = o.optLong("viewedAt", 0L),
            ),
        )
        if (out.size >= BrowseHistoryStore.MAX_ITEMS) break
    }
    return out
}

/**
 * 本机浏览历史：接口不提供「浏览历史」时保留最近 [MAX_ITEMS]（30）条记录。
 * 数据持久化到 SharedPreferences，打开帖子详情时写入（去重置顶），支持单条删除与清空。
 */
class BrowseHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xhh_browse", Context.MODE_PRIVATE)

    var items by mutableStateOf(decodeBrowseHistory(prefs.getString(KEY_ITEMS, null)))
        private set

    fun record(item: BrowseHistoryItem) {
        if (item.linkId == 0L) return
        val next = mergeBrowseHistory(items, item)
        items = next
        prefs.edit().putString(KEY_ITEMS, encodeBrowseHistory(next)).apply()
    }

    fun remove(linkId: Long) {
        if (items.none { it.linkId == linkId }) return
        val next = items.filter { it.linkId != linkId }
        items = next
        prefs.edit().putString(KEY_ITEMS, encodeBrowseHistory(next)).apply()
    }

    fun clear() {
        if (items.isEmpty()) return
        items = emptyList()
        prefs.edit().remove(KEY_ITEMS).apply()
    }

    companion object {
        /** 本机最多保留的浏览记录条数。 */
        const val MAX_ITEMS = 30
        private const val KEY_ITEMS = "items"
    }
}
