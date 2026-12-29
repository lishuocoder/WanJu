package com.littleblackbox.app.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/** 小黑盒表情（/bbs/app/api/emojis/list 中的单个表情）。 */
data class XhhEmoji(
    val code: String,
    val name: String = "",
    val img: String,
    val type: Int = 0,
)

/** 表情分组（cube / heygirl / grandemoji / bigemoji 等）。 */
data class XhhEmojiGroup(
    val groupCode: String,
    val groupName: String = "",
    val type: Int = 0,
    val emojis: List<XhhEmoji> = emptyList(),
)

/** 表情查表项：token 用于 alt，type == 2 为大号表情。 */
data class EmojiEntry(
    val img: String,
    val token: String,
    val type: Int = 0,
    val code: String = "",
)

/** 表情文本切分结果：普通文字或一个表情。 */
sealed interface EmojiSegment {
    data class Text(val text: String) : EmojiSegment
    data class Image(val entry: EmojiEntry) : EmojiSegment
}

private val CUBE_PREFIX_REGEX = Regex("""\[cube_([^\]]+)\]""")
private val EMOJI_TOKEN_REGEX = Regex("""\[[^\]\r\n]{1,40}\]""")

/** 把 `[cube_xxx]` 归一化为 `[xxx]`（与网页端 normalizeCommentText 一致）。 */
fun normalizeCommentText(text: String): String {
    if (!text.contains("[cube_")) return text
    return CUBE_PREFIX_REGEX.replace(text) { "[${it.groupValues[1]}]" }
}

/** 去掉 token 开头的 `cube_` 前缀。 */
fun normalizeEmojiToken(token: String): String = token.removePrefix("cube_")

/** 取图片 URL 路径最后一段并去掉扩展名，如 `.../cube_194.png` -> `cube_194`。 */
internal fun emojiImageKey(img: String): String {
    val path = img.substringBefore('?').substringBefore('#').trimEnd('/')
    val last = path.substringAfterLast('/')
    val dot = last.lastIndexOf('.')
    return if (dot > 0) last.substring(0, dot) else last
}

/** 解析表情列表接口的 result（emoji_groups）。 */
internal fun parseEmojiGroups(result: JsonObject): List<XhhEmojiGroup> {
    val groups = result.arr("emoji_groups") ?: return emptyList()
    return groups.objects().mapNotNull { group ->
        val groupCode = group.str("group_code").trim().ifBlank { group.str("group_name").trim() }
        val groupName = group.str("group_name").trim()
        val groupType = group.int("type")
        val emojis = (group.arr("emojis") ?: return@mapNotNull null).objects().mapNotNull { e ->
            val img = cleanUrl(e.str("img"))
            if (img.isBlank()) return@mapNotNull null
            val name = e.str("name").trim()
            XhhEmoji(
                code = e.str("code").trim().ifBlank { name },
                name = name,
                img = img,
                type = e.int("type", groupType),
            )
        }
        if (groupCode.isBlank() && emojis.isEmpty()) return@mapNotNull null
        XhhEmojiGroup(groupCode = groupCode, groupName = groupName, type = groupType, emojis = emojis)
    }
}

/**
 * 按网页端规则构建表情查表：每个表情依次写入 code、去 cube_ 前缀的 code、`分组_code`、
 * `分组_原始code`、图片文件名、`分组_图片文件名` 六类键；先到先得，不覆盖已有键。
 */
fun buildEmojiLookup(groups: List<XhhEmojiGroup>): Map<String, EmojiEntry> {
    val map = HashMap<String, EmojiEntry>()
    fun add(key: String, entry: EmojiEntry) {
        if (key.isNotEmpty() && !map.containsKey(key)) map[key] = entry
    }
    groups.forEach { group ->
        val groupCode = group.groupCode
        group.emojis.forEach { emoji ->
            if (emoji.img.isBlank()) return@forEach
            val code = emoji.code.trim()
            val normalizedCode = normalizeEmojiToken(code)
            val imageKey = emojiImageKey(emoji.img)
            val token = if (groupCode.isNotEmpty() && normalizedCode.isNotEmpty()) {
                "${groupCode}_$normalizedCode"
            } else {
                code.ifEmpty { imageKey }
            }
            val entry = EmojiEntry(
                img = emoji.img,
                token = token,
                type = emoji.type,
                code = code.ifEmpty { token },
            )
            add(code, entry)
            add(normalizedCode, entry)
            add(token, entry)
            add("${groupCode}_$code", entry)
            add(imageKey, entry)
            add(
                "${groupCode}_$imageKey",
                entry.copy(token = if (groupCode.isNotEmpty() && imageKey.isNotEmpty()) "${groupCode}_$imageKey" else token),
            )
        }
    }
    return map
}

/**
 * 生成插入输入框的表情 token（形如 `[cube_xxx]`）：优先用 `分组Code_归一化Code`（与 [buildEmojiLookup]
 * 写入的 token 键一致，展示时可直接命中查表），缺分组或 code 时退回原始 code / 图片文件名。
 */
fun emojiInsertToken(group: XhhEmojiGroup, emoji: XhhEmoji): String {
    val code = emoji.code.trim()
    val normalizedCode = normalizeEmojiToken(code)
    val key = if (group.groupCode.isNotEmpty() && normalizedCode.isNotEmpty()) {
        "${group.groupCode}_$normalizedCode"
    } else {
        code.ifEmpty { emojiImageKey(emoji.img) }
    }
    return "[$key]"
}

/**
 * 将文本按表情 token（`[xxx]`，1~40 字符）切分：
 * 命中查表则输出表情片段；未命中（含 `[cube_xxx]`）回退为去掉 cube_ 前缀的文字。
 */
fun splitEmojiSegments(input: String, lookup: Map<String, EmojiEntry>): List<EmojiSegment> {
    if (input.isEmpty()) return emptyList()
    if (lookup.isEmpty()) return listOf(EmojiSegment.Text(normalizeCommentText(input)))
    val out = ArrayList<EmojiSegment>()
    val pending = StringBuilder()
    fun flush() {
        if (pending.isNotEmpty()) {
            out.add(EmojiSegment.Text(normalizeCommentText(pending.toString())))
            pending.setLength(0)
        }
    }
    var cursor = 0
    EMOJI_TOKEN_REGEX.findAll(input).forEach { match ->
        val start = match.range.first
        val end = match.range.last + 1
        if (start > cursor) pending.append(input, cursor, start)
        val token = match.value.substring(1, match.value.length - 1)
        val entry = lookup[token] ?: lookup[normalizeEmojiToken(token)]
        if (entry != null) {
            flush()
            out.add(EmojiSegment.Image(entry))
        } else {
            pending.append(match.value)
        }
        cursor = end
    }
    if (cursor < input.length) pending.append(input, cursor, input.length)
    flush()
    return out
}

/**
 * 进程内表情表缓存：首次使用时请求接口并构建查表；失败后 60 秒内不重复请求，
 * 避免离线或接口异常时每张卡片都触发一次网络请求。
 */
object EmojiCatalog {
    private const val RETRY_INTERVAL_MS = 60_000L

    private val mutex = Mutex()

    @Volatile
    private var cache: Map<String, EmojiEntry> = emptyMap()

    @Volatile
    private var lastAttemptAt: Long = 0L

    @Volatile
    private var groupsCache: List<XhhEmojiGroup> = emptyList()

    /** 已加载的表情表（未加载完成时为空表，调用方回退为纯文字）。 */
    fun cached(): Map<String, EmojiEntry> = cache

    /** 已加载的表情分组列表（供表情选择面板展示，未加载完成时为空表）。 */
    fun cachedGroups(): List<XhhEmojiGroup> = groupsCache

    suspend fun lookup(repo: XhhRepository, now: Long = System.currentTimeMillis()): Map<String, EmojiEntry> {
        cache.takeIf { it.isNotEmpty() }?.let { return it }
        return mutex.withLock {
            cache.takeIf { it.isNotEmpty() }?.let { return@withLock it }
            if (lastAttemptAt != 0L && now - lastAttemptAt < RETRY_INTERVAL_MS) return@withLock cache
            lastAttemptAt = now
            val groups = runCatching { repo.emojiGroups() }.getOrDefault(emptyList())
            val built = buildEmojiLookup(groups)
            if (groups.isNotEmpty()) groupsCache = groups
            if (built.isNotEmpty()) cache = built
            built
        }
    }

    /** 表情分组列表（表情选择面板用）：与查表共用同一次请求与 60 秒失败退避。 */
    suspend fun groups(repo: XhhRepository, now: Long = System.currentTimeMillis()): List<XhhEmojiGroup> {
        groupsCache.takeIf { it.isNotEmpty() }?.let { return it }
        lookup(repo, now)
        return groupsCache
    }
}
