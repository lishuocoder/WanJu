package com.littleblackbox.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * 本地搜索数据：
 * - 搜索历史：去重、最新在前、最多保留 [MAX_ITEMS] 条；
 * - 搜索热榜（welcome_page/v2，含分组图文条目）缓存：接口成功时写入，离线或接口失败时回退展示上次缓存；
 * - 搜索发现（search/found）词条缓存：同上。
 * 均持久化到 SharedPreferences。
 */
class SearchHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xhh_search", Context.MODE_PRIVATE)

    var items by mutableStateOf(load())
        private set

    /** 上次成功拉取到的热搜 / 搜索热榜；没有缓存时为 null。 */
    var welcome by mutableStateOf(loadWelcome())
        private set

    /** 上次成功拉取到的搜索发现词条；没有缓存时为空列表。 */
    var foundWords by mutableStateOf(loadFound())
        private set

    /** 写入热搜缓存（空数据不覆盖已有缓存）。 */
    fun cacheWelcome(value: SearchWelcome) {
        if (value.hotWords.isEmpty() && value.lists.isEmpty() && value.defaultQuery.isBlank()) return
        welcome = value
        prefs.edit().putString(KEY_WELCOME, encodeWelcome(value)).apply()
    }

    /** 写入搜索发现缓存（空数据不覆盖已有缓存）。 */
    fun cacheFound(words: List<SearchFoundWord>) {
        if (words.isEmpty()) return
        foundWords = words
        prefs.edit().putString(KEY_FOUND, encodeFoundWords(words)).apply()
    }

    fun add(word: String) {
        val w = word.trim()
        if (w.isEmpty()) return
        val next = buildList {
            add(w)
            addAll(items.filter { it != w })
        }.take(MAX_ITEMS)
        update(next)
    }

    fun remove(word: String) {
        if (items.none { it == word }) return
        update(items.filter { it != word })
    }

    fun clear() {
        if (items.isEmpty()) return
        update(emptyList())
    }

    private fun update(next: List<String>) {
        items = next
        prefs.edit().putString(KEY_HISTORY, JSONArray(next).toString()).apply()
    }

    private fun load(): List<String> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val s = arr.optString(i).trim()
            if (s.isNotEmpty() && !out.contains(s)) out.add(s)
        }
        return out.take(MAX_ITEMS)
    }

    private fun encodeWelcome(value: SearchWelcome): String {
        val root = JSONObject()
        root.put("defaultQuery", value.defaultQuery)
        root.put("hotWords", JSONArray(value.hotWords))
        val lists = JSONArray()
        value.lists.forEach { group ->
            val g = JSONObject()
            g.put("title", group.title)
            g.put("items", JSONArray(group.items))
            g.put("tabType", group.tabType)
            g.put("isHot", group.isHot)
            val found = JSONArray()
            group.foundItems.forEach { item -> found.put(encodeFoundItem(item)) }
            g.put("found", found)
            lists.put(g)
        }
        root.put("lists", lists)
        return root.toString()
    }

    private fun encodeFoundItem(item: SearchFoundItem): JSONObject = JSONObject().apply {
        put("text", item.text)
        put("image", item.image)
        put("imageDark", item.imageDark)
        put("icon", item.icon)
        put("desc", item.desc)
        put("tag", item.tag)
        put("tagStartColor", item.tagStartColor)
        put("tagEndColor", item.tagEndColor)
        put("indexStartColor", item.indexStartColor)
        put("indexEndColor", item.indexEndColor)
        put("reportType", item.reportType)
        put("reportId", item.reportId)
    }

    private fun decodeFoundItem(o: JSONObject): SearchFoundItem? {
        val text = o.optString("text").trim()
        if (text.isEmpty()) return null
        return SearchFoundItem(
            text = text,
            image = o.optString("image"),
            imageDark = o.optString("imageDark"),
            icon = o.optBoolean("icon"),
            desc = o.optString("desc"),
            tag = o.optString("tag"),
            tagStartColor = o.optString("tagStartColor"),
            tagEndColor = o.optString("tagEndColor"),
            indexStartColor = o.optString("indexStartColor"),
            indexEndColor = o.optString("indexEndColor"),
            reportType = o.optString("reportType"),
            reportId = o.optLong("reportId"),
        )
    }

    private fun loadWelcome(): SearchWelcome? {
        val raw = prefs.getString(KEY_WELCOME, null) ?: return null
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val defaultQuery = root.optString("defaultQuery").trim()
        val hotWords = ArrayList<String>()
        val hotArr = root.optJSONArray("hotWords")
        if (hotArr != null) {
            for (i in 0 until hotArr.length()) {
                val s = hotArr.optString(i).trim()
                if (s.isNotEmpty() && !hotWords.contains(s)) hotWords.add(s)
            }
        }
        val lists = ArrayList<SearchWelcomeList>()
        val listsArr = root.optJSONArray("lists")
        if (listsArr != null) {
            for (i in 0 until listsArr.length()) {
                val group = listsArr.optJSONObject(i) ?: continue
                val items = ArrayList<String>()
                val arr = group.optJSONArray("items")
                if (arr != null) {
                    for (j in 0 until arr.length()) {
                        val s = arr.optString(j).trim()
                        if (s.isNotEmpty() && !items.contains(s)) items.add(s)
                    }
                }
                val foundItems = ArrayList<SearchFoundItem>()
                val foundArr = group.optJSONArray("found")
                if (foundArr != null) {
                    for (j in 0 until foundArr.length()) {
                        val o = foundArr.optJSONObject(j) ?: continue
                        val item = decodeFoundItem(o) ?: continue
                        if (foundItems.none { it.text == item.text }) foundItems.add(item)
                    }
                }
                // 旧版本缓存只有纯文字 items，没有 found 数组：回退成只有文字的热榜条目
                if (items.isEmpty() && foundItems.isNotEmpty()) items.addAll(foundItems.map { it.text })
                if (items.isNotEmpty()) {
                    lists.add(
                        SearchWelcomeList(
                            title = group.optString("title"),
                            items = items,
                            tabType = group.optString("tabType"),
                            isHot = group.optBoolean("isHot"),
                            foundItems = if (foundItems.isNotEmpty()) foundItems else items.map { SearchFoundItem(it) },
                        ),
                    )
                }
            }
        }
        if (hotWords.isEmpty() && lists.isEmpty() && defaultQuery.isBlank()) return null
        return SearchWelcome(defaultQuery, hotWords, lists)
    }

    private fun encodeFoundWords(words: List<SearchFoundWord>): String {
        val arr = JSONArray()
        words.forEach { w ->
            val o = JSONObject()
            o.put("name", w.name)
            o.put("iconUrl", w.iconUrl)
            o.put("itemType", w.itemType)
            arr.put(o)
        }
        return arr.toString()
    }

    private fun loadFound(): List<SearchFoundWord> {
        val raw = prefs.getString(KEY_FOUND, null) ?: return emptyList()
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<SearchFoundWord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isNotEmpty() && out.none { it.name == name }) {
                out.add(SearchFoundWord(name, o.optString("iconUrl"), o.optString("itemType")))
            }
        }
        return out
    }

    companion object {
        private const val KEY_HISTORY = "history"
        private const val KEY_WELCOME = "welcome"
        private const val KEY_FOUND = "found"
        private const val MAX_ITEMS = 20
    }
}
