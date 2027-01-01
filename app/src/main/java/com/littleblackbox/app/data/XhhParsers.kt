package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

private val lenientJson = Json { isLenient = true; ignoreUnknownKeys = true }

private val SCRIPT_STYLE_REGEX = Regex("(?is)<(script|style)[^>]*>.*?</\\1>")
private val TAG_REGEX = Regex("(?s)<[^>]+>")
private val BR_REGEX = Regex("(?i)<br\\s*/?>")
private val P_END_REGEX = Regex("(?i)</p\\s*>")
private val IMG_TAG_REGEX = Regex("""(?i)<img\b[^>]*>""")
private val IMG_ATTR_REGEX = Regex("""(?i)\b([a-zA-Z_:][-a-zA-Z0-9_:.]*)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
private val HREF_ATTR_REGEX = Regex("""(?i)\bhref\s*=\s*(?:"([^"]*)"|'([^']*)')""")
private val ENTITY_NUM_REGEX = Regex("&#(\\d+);")

internal fun cleanUrl(raw: String): String {
    val url = raw.trim()
    return when {
        url.isEmpty() -> ""
        url.startsWith("//") -> "https:$url"
        url.startsWith("http://") -> "https://" + url.removePrefix("http://")
        url.startsWith("https://") -> url
        else -> ""
    }
}

/** 去除 HTML 标签并解码常见实体。 */
internal fun stripHtml(input: String): String {
    if (input.isEmpty()) return input
    if (!input.contains('<') && !input.contains('&')) return input
    var s = SCRIPT_STYLE_REGEX.replace(input, "")
    s = BR_REGEX.replace(s, "\n")
    s = P_END_REGEX.replace(s, "\n")
    s = TAG_REGEX.replace(s, "")
    s = s.replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
    s = ENTITY_NUM_REGEX.replace(s) { m ->
        m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value
    }
    return s.trim()
}

private data class HtmlImage(val url: String, val caption: String, val width: Int, val height: Int)

/** 解析单个 `<img>` 标签：优先 data-original / data-src 取原图，data-description / alt 取图片说明，data-width / data-height 取宽高。 */
private fun parseHtmlImageTag(tag: String): HtmlImage? {
    val attrs = LinkedHashMap<String, String>()
    IMG_ATTR_REGEX.findAll(tag).forEach { m ->
        val key = m.groupValues[1].lowercase()
        if (!attrs.containsKey(key)) {
            attrs[key] = m.groups[2]?.value ?: m.groups[3]?.value ?: ""
        }
    }
    fun attr(vararg keys: String): String =
        keys.firstNotNullOfOrNull { attrs[it]?.takeIf { v -> v.isNotBlank() } }.orEmpty()
    val src = attr("data-original", "data-src", "src")
    val url = cleanUrl(decodeHtmlEntities(src))
    if (url.isBlank()) return null
    val captionRaw = decodeHtmlEntities(attr("data-description", "alt", "title")).trim()
    val caption = captionRaw.takeUnless { it.lowercase() in GENERIC_IMAGE_CAPTIONS }.orEmpty()
    val width = attr("data-width", "width").trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    val height = attr("data-height", "height").trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    return HtmlImage(url, caption, width, height)
}

private val GENERIC_IMAGE_CAPTIONS = setOf("图片", "image", "img", "null", "undefined")

/** 解析 `<img>` 的游戏卡片标记：`data-type="game_card"` 或 class 含 `mention-game` / `game-card`，ID 取 data-gameid / data-appid。 */
private fun parseHtmlGameCardTag(tag: String): PostBlock.GameCard? {
    val attrs = LinkedHashMap<String, String>()
    IMG_ATTR_REGEX.findAll(tag).forEach { m ->
        val key = m.groupValues[1].lowercase()
        if (!attrs.containsKey(key)) {
            attrs[key] = m.groups[2]?.value ?: m.groups[3]?.value ?: ""
        }
    }
    val dataType = attrs["data-type"]?.trim()?.lowercase().orEmpty()
    val classes = attrs["class"]?.split(Regex("\\s+"))?.map { it.lowercase() }.orEmpty()
    val isCard = dataType == "game_card" || dataType == "game-card" ||
        classes.any { it == "mention-game" || it == "game-card" || it == "com-game-card" }
    if (!isCard) return null
    val appId = listOf("data-gameid", "data-game-id", "data-appid", "data-game-appid")
        .firstNotNullOfOrNull { key -> attrs[key]?.trim()?.toLongOrNull()?.takeIf { it > 0L } }
        ?: return null
    val gameType = attrs["data-game-type"]?.trim()?.ifBlank { null } ?: "pc"
    val name = decodeHtmlEntities(attrs["data-name"] ?: attrs["title"].orEmpty()).trim()
    return PostBlock.GameCard(appId = appId, gameType = gameType, name = name, image = "")
}

private fun extractInlineImages(html: String): List<String> {
    // 正文里的图片可能只写在 data-original / data-src（懒加载），逐标签优先取这些属性
    return IMG_TAG_REGEX.findAll(html).mapNotNull { tag -> parseHtmlImageTag(tag.value)?.url }.toList()
}

internal fun parseImageList(el: JsonElement?): List<String> {
    val out = ArrayList<String>()
    when (el) {
        is JsonArray -> el.forEach { item ->
            when (item) {
                is JsonPrimitive -> {
                    val raw = item.content
                    if (raw.contains(';')) {
                        raw.split(';').map { cleanUrl(it).ifBlank { null } }.filterNotNull().forEach { out.add(it) }
                    } else {
                        cleanUrl(raw).takeIf { it.isNotBlank() }?.let { out.add(it) }
                    }
                }
                is JsonObject -> {
                    val url = item.str("url").ifBlank { item.str("thumb") }.ifBlank { item.str("src") }
                    cleanUrl(url).takeIf { it.isNotBlank() }?.let { out.add(it) }
                }
                else -> Unit
            }
        }
        is JsonPrimitive -> {
            val raw = el.content
            raw.split(';').map { cleanUrl(it).ifBlank { null } }.filterNotNull().forEach { out.add(it) }
        }
        else -> Unit
    }
    return out.distinct()
}

internal fun parseMedals(el: JsonElement?): List<Medal> {
    val arr = el as? JsonArray ?: return emptyList()
    return arr.objects().mapNotNull { m ->
        val name = m.str("name")
        val img = cleanUrl(m.str("img_url"))
        val achieved = m.bool("achieved", true)
        if (name.isBlank() && img.isBlank()) null else if (!achieved) null else Medal(name, img, m.str("description"))
    }
}

internal fun parseUser(obj: JsonObject?): UserBrief {
    if (obj == null) return UserBrief("", "", "")
    val level = obj.obj("level_info")?.int("level") ?: obj.int("level")
    val medalArr = (obj["medal"] as? JsonArray)?.objects().orEmpty() + (obj["medals"] as? JsonArray)?.objects().orEmpty()
    val medalUrl = medalArr.mapNotNull { cleanUrl(it.str("img_url")).ifBlank { null } }
        .firstOrNull { it.isNotBlank() }.orEmpty()
    val uid = obj.str("userid").ifBlank { obj.str("user_id") }
    return UserBrief(
        userId = uid,
        username = obj.str("username").ifBlank { obj.str("nickname") },
        avatar = cleanUrl(obj.str("avatar").ifBlank { obj.str("avartar") }),
        level = level,
        medalUrl = medalUrl,
    )
}

internal fun parseTopic(o: JsonObject): Topic {
    val pic = cleanUrl(o.str("pic_url").ifBlank { o.str("small_pic_url") }.ifBlank { o.str("bg_pic_url") })
    // 实测部分社区（校园生活、动漫、影视、职场工作、绘画等）的 pic_url 是一张横向纯色纹理底图，
    // 官方在其上叠加图标；真正的方形图标在 small_pic_url。图标展示统一用 iconUrl。
    val icon = cleanUrl(o.str("small_pic_url")).ifBlank { pic }
    // 社区对应某款游戏时：帖子 topic 里是 app_id + game_type，社区目录里嵌套在 game.app_id 中
    val gameAppId = o.long("app_id").takeIf { it != 0L }
        ?: o.obj("game")?.long("app_id")?.takeIf { it != 0L }
        ?: 0L
    val gameType = o.str("game_type").ifBlank { o.obj("game")?.str("game_type").orEmpty() }
    return Topic(
        topicId = o.long("topic_id").takeIf { it != 0L } ?: o.long("id"),
        name = o.str("name").ifBlank { o.str("title") },
        picUrl = pic,
        iconUrl = icon,
        gameAppId = gameAppId,
        gameType = gameType,
    )
}

internal fun parseLink(o: JsonObject, fallbackUser: UserBrief? = null): LinkItem {
    val own = parseUser(o.obj("user"))
    // 绝大多数条目自带嵌套 user；profile/events 的 moment.user 实测字段齐全，
    // 仅当条目缺少 user 时由调用方传入兜底用户
    val user = if (own.userId.isBlank() && own.username.isBlank() && fallbackUser != null) fallbackUser else own
    val topics = o.arr("topics")?.objects().orEmpty().map { parseTopic(it) }.filter { it.topicId != 0L }
    val hashtags = ((o["hashtags"] as? JsonArray)?.objects().orEmpty() + (o["act_hashtags"] as? JsonArray)?.objects().orEmpty())
        .mapNotNull { it.str("name").ifBlank { null } }
        .distinct()
    val imgs = parseImageList(o["imgs"]).ifEmpty { parseImageList(o["thumbs"]) }
    val linkId = o.long("linkid").takeIf { it != 0L }
        ?: o.long("link_id")
        ?: 0L
    val safeLinkId = if (linkId != 0L) linkId else o.long("linkId")
    val videoUrl = cleanUrl(o.str("video_url"))
    val videoThumb = cleanUrl(o.str("video_thumb").ifBlank { o.str("thumb") })
    val rawTime = o.long("create_at").takeIf { it != 0L } ?: o.long("modify_at")
    return LinkItem(
        linkId = safeLinkId,
        // 搜索结果的标题/摘要带有 <em> 高亮标签，统一去标签后再展示
        title = stripHtml(o.str("title")).trim(),
        description = stripHtml(o.str("description")).trim(),
        rawText = o.str("text"),
        linkTag = o.int("link_tag"),
        user = user,
        topics = topics,
        hashtags = hashtags,
        imgs = imgs,
        videoUrl = videoUrl,
        videoThumb = videoThumb,
        // 是否视频只看 has_video 标记或真实视频地址：实测接口会给部分图文 / 网页来源的帖子也返回 link_tag=1，
        // 单凭 link_tag 判断会把这类帖子误当成视频（列表标「视频」、详情里却没有播放入口）
        hasVideo = o.bool("has_video") || videoUrl.isNotBlank(),
        commentNum = o.int("comment_num"),
        awardNum = o.int("link_award_num"),
        downNum = o.int("down"),
        forwardNum = o.int("forward_num"),
        createAt = rawTime,
        timeDesc = o.str("formated_time").ifBlank { o.str("formatted_time") },
        ipLocation = o.str("ip_location").trim(),
        isAward = o.bool("is_award_link"),
        favourCount = o.int("favour_count"),
        isFavour = o.bool("is_favour"),
        followStatus = o.int("follow_status"),
        shareUrl = o.str("share_url"),
        postTag = o.str("post_tag"),
    )
}

internal fun parseComment(o: JsonObject): Comment {
    val user = parseUser(o.obj("user"))
    val rawText = o.str("text").ifBlank { o.str("content") }
    val imgs = parseImageList(o["imgs"]).ifEmpty { extractInlineImages(rawText).map { cleanUrl(it) }.filter { it.isNotBlank() } }
    val replyUser = o.obj("replyuser")
    return Comment(
        id = o.long("commentid").takeIf { it != 0L } ?: o.long("comment_id"),
        user = user,
        text = stripHtml(rawText),
        imgs = imgs,
        up = o.int("up").takeIf { it > 0 } ?: o.int("support_num"),
        supported = o.int("is_support") == 1,
        createAt = o.long("create_at"),
        timeDesc = o.str("create_at_desc").ifBlank { o.str("formated_time") },
        ipLocation = o.str("ip_location").trim(),
        isLinkOwner = o.bool("is_link_owner"),
        isTop = o.bool("top_comment") || o.bool("is_top"),
        childNum = o.int("child_num"),
        hasMore = o.bool("has_more"),
        replyToName = replyUser?.str("username").orEmpty(),
        replyId = o.long("replyid"),
    )
}

internal fun parseFloors(result: JsonObject): List<CommentFloor> {
    val arr = result.arr("comments") ?: return emptyList()
    val floors = ArrayList<CommentFloor>()
    for (el in arr) {
        val list: List<JsonObject> = when (el) {
            is JsonArray -> el.objects()
            is JsonObject -> el.arr("comment")?.objects() ?: listOf(el)
            else -> emptyList()
        }
        if (list.isEmpty()) continue
        val root = parseComment(list[0])
        if (root.id == 0L) continue
        floors.add(CommentFloor(root, list.drop(1).map { parseComment(it) }))
    }
    return floors
}

internal fun parsePostDetail(result: JsonObject): PostDetail {
    val linkObj = result.obj("link")
    val link = parseLink(linkObj ?: result)
    return PostDetail(
        link = link,
        floors = parseFloors(result),
        hasMoreFloors = result.bool("has_more_floors"),
        totalFloorNum = result.int("total_floor_num"),
    )
}

internal fun parseUserProfile(result: JsonObject): UserProfile {
    val acc = result.obj("account_detail") ?: result
    val bbs = acc.obj("bbs_info")
    val level = acc.obj("level_info")?.int("level") ?: acc.int("level")
    return UserProfile(
        userId = acc.str("userid").ifBlank { acc.str("user_id") },
        username = acc.str("username"),
        avatar = cleanUrl(acc.str("avatar").ifBlank { acc.str("avartar") }),
        signature = acc.str("signature").trim(),
        ipLocation = acc.str("ip_location").trim(),
        level = level,
        medals = parseMedals(acc["medals"] ?: acc["medal"]),
        followNum = bbs?.int("follow_num") ?: 0,
        fanNum = bbs?.int("fan_num") ?: 0,
        postLinkNum = bbs?.int("post_link_num") ?: 0,
        awdNum = bbs?.int("awd_num") ?: 0,
        favNum = bbs?.int("be_favoured_num") ?: 0,
        friendNum = bbs?.int("friend_num") ?: 0,
        followStatus = bbs?.int("follow_status") ?: 0,
    )
}

internal fun parseTopicCategories(result: JsonObject): List<TopicCategory> {
    val out = ArrayList<TopicCategory>()
    val used = HashSet<String>()
    fun addSection(sec: JsonObject?) {
        if (sec == null) return
        val name = sec.str("name").ifBlank { "社区" }
        val key = sec.str("key").ifBlank { name }
        val topics = (sec["children"] as? JsonArray)?.objects().orEmpty()
            .map { parseTopic(it) }
            .filter { it.topicId != 0L && it.name.isNotBlank() }
            .distinctBy { it.topicId }
        if (topics.isNotEmpty() && used.add(key)) out.add(TopicCategory(key, name, topics))
    }
    addSection(result.obj("recommend_for_user_topics"))
    addSection(result.obj("subscribed_topics"))
    addSection(result.obj("latest_hot_topics"))
    addSection(result.obj("categories"))
    (result["categories"] as? JsonArray)?.objects().orEmpty().forEach { addSection(it) }
    return out
}

private fun fansText(info: JsonObject): String {
    val bbs = info.obj("bbs_info")
    val fans = bbs?.int("fan_num") ?: info.int("fan_num")
    return if (fans > 0) "粉丝 $fans" else ""
}

internal fun parseSearchPage(result: JsonObject, limit: Int): SearchPage {
    val items = ArrayList<SearchItem>()
    // 是否还有下一页按接口返回的原始条数判断（需计入被忽略的 space 占位项）
    val rawItems = (result["items"] as? JsonArray)?.objects().orEmpty()
    rawItems.forEach { item ->
        val type = item.str("type")
        val info = item.obj("info") ?: item.obj("user") ?: item
        val isLink = info.long("linkid") != 0L || info.long("link_id") != 0L
        when {
            type == "user" || (!isLink && (info.containsKey("userid") || info.containsKey("user_id")) && info.containsKey("username")) -> {
                val u = parseUser(info.obj("user") ?: info)
                if (u.userId.isNotBlank() || u.username.isNotBlank()) {
                    items.add(SearchItem.UserResult(u, fansText(info), info.str("signature").trim()))
                }
            }
            type == "link" || isLink -> {
                val link = parseLink(info)
                if (link.linkId != 0L) items.add(SearchItem.LinkResult(link))
            }
            // 搜索接口会在结果之间插入 type=space 的占位项（仅含 color/height），直接忽略
            type == "space" -> Unit
            else -> {
                val text = info.str("name").ifBlank { info.str("title") }
                if (text.isNotBlank()) items.add(SearchItem.TextResult(text, info.str("description").ifBlank { info.str("desc") }))
            }
        }
    }
    return SearchPage(items, rawItems.size >= limit)
}

/** 搜索发现词条（/bbs/app/api/search/found：search_found.list[]），带图标与条目类型（search_word / tool / short_desc）。 */
internal fun parseSearchFoundWords(result: JsonObject): List<SearchFoundWord> {
    val list = result.obj("search_found")?.arr("list") ?: result.arr("list") ?: return emptyList()
    val out = ArrayList<SearchFoundWord>()
    val seen = HashSet<String>()
    list.objects().forEach { o ->
        val name = o.str("name").trim()
        if (name.isNotEmpty() && seen.add(name)) {
            out.add(
                SearchFoundWord(
                    name = name,
                    iconUrl = cleanUrl(o.str("icon_url")),
                    itemType = o.obj("report_extra")?.str("welcome_page_item_type").orEmpty(),
                ),
            )
        }
    }
    return out
}

internal fun parseSearchFound(result: JsonObject): List<String> = parseSearchFoundWords(result).map { it.name }

internal fun parseFavFolder(o: JsonObject): FavFolder {
    // 接口可能把无效收藏夹的 id 返回为 0，这里统一视为空 id
    val id = o.str("folder_id").ifBlank { o.str("id") }.ifBlank { o.str("folderId") }
        .takeUnless { it == "0" }.orEmpty()
    val name = o.str("name").ifBlank { o.str("folder_name") }.ifBlank { o.str("title") }
    val count = o.int("link_num").takeIf { it > 0 }
        ?: o.int("count").takeIf { it > 0 }
        ?: o.int("total")
        ?: o.int("link_count")
    return FavFolder(id, name, count)
}

/** 「全部」类伪收藏夹名称：它们的 count 代表收藏总数，与具体收藏夹求和时会重复计数。 */
private val FAV_ALL_FOLDER_NAMES = setOf("全部", "全部收藏", "全部收藏夹", "所有收藏", "全部内容")

/**
 * 收藏夹列表接口顶层可能携带的收藏总数；接口未返回时返回 null。
 * 网页端实际返回的总数字段是 cy_fav_num（社区收藏 / 插眼数），其余字段为旧版或其它来源兼容；
 * 多个字段同时存在时优先取正数，全部为 0 才返回 0。
 */
internal fun parseFavTotalCount(result: JsonObject): Int? {
    var zeroFallback: Int? = null
    for (key in listOf("cy_fav_num", "fav_total", "total", "total_num", "link_num", "fav_num", "count", "num")) {
        if (!result.containsKey(key)) continue
        val n = result.long(key, -1L)
        if (n > 0L) return n.toInt()
        if (n == 0L && zeroFallback == null) zeroFallback = 0
    }
    return zeroFallback
}

/**
 * 计算「我的」页展示的收藏总数：
 * 1) 接口顶层显式总数（如 cy_fav_num）大于 0 时优先采用；
 * 2) 否则累加各收藏夹数量（跳过「全部」类伪收藏夹）；
 * 3) 两者都为 0 时返回 0。
 */
internal fun resolveFavTotalCount(result: JsonObject, folders: List<FavFolder>): Int {
    val explicit = parseFavTotalCount(result)
    val sum = sumFavFolderCounts(folders)
    return when {
        explicit != null && explicit > 0 -> explicit
        sum > 0 -> sum
        explicit != null -> explicit
        else -> sum
    }
}

/** 按各收藏夹的帖子数求和得到收藏总数（跳过「全部」类伪收藏夹，避免重复计数）。 */
internal fun sumFavFolderCounts(folders: List<FavFolder>): Int {
    return folders.filterNot { it.name.trim() in FAV_ALL_FOLDER_NAMES }.sumOf { it.count.coerceAtLeast(0) }
}

/** 收藏夹列表：兼容 folders / folder_list / list 容器，过滤掉既无 id 又无名称的无效项。 */
internal fun parseFavFolders(result: JsonObject): List<FavFolder> {
    val arr = result.arr("folders") ?: result.arr("folder_list") ?: result.arr("list") ?: return emptyList()
    val out = ArrayList<FavFolder>()
    val used = HashSet<String>()
    arr.objects().forEach { o ->
        val folder = parseFavFolder(o)
        if (folder.id.isBlank() && folder.name.isBlank()) return@forEach
        val displayName = folder.name.ifBlank { "默认收藏夹" }
        val item = folder.copy(name = displayName)
        if (used.add("${item.id}|${item.name}")) out.add(item)
    }
    return out
}

/**
 * 「我的插眼」列表：GET /bbs/app/profile/bbs/comment/list?only_cy=1。
 * 插眼本质是一条 is_cy=1 的评论，所以响应是评论列表结构：顶层 result[]，每项含
 * comment_id / text（插眼留言，可为空）/ create_at（插眼时间）/ link{...被插眼的帖子}，
 * 顶层 lastval 为下一页游标（为空表示没有更多）。只保留 is_cy=1 且 link.id 有效的条目。
 */
private fun JsonObject.hasNumericIdOnly(): Boolean =
    !containsKey("linkid") && !containsKey("link_id") && (this["id"] is JsonPrimitive)

internal fun parseCyFavLinks(root: JsonObject): CyFavPage {
    val arr = root.arr("result")
        ?: root.arr("comments")
        ?: root.arr("list")
        ?: JsonArray(emptyList())
    val items = ArrayList<CyFavItem>()
    val seen = HashSet<Long>()
    arr.objects().forEach { o ->
        if (o.containsKey("is_cy") && !o.bool("is_cy", false)) return@forEach
        val linkObj = o.obj("link") ?: return@forEach
        // 该接口的 link 对象里帖子 ID 字段名是 id（而非 linkid / link_id），先归一再交给 parseLink
        val normalized = if (linkObj.hasNumericIdOnly()) {
            JsonObject(linkObj + ("linkid" to (linkObj["id"] ?: JsonPrimitive(0))))
        } else {
            linkObj
        }
        val link = parseLink(normalized)
        if (link.linkId == 0L || !seen.add(link.linkId)) return@forEach
        items.add(
            CyFavItem(
                link = link,
                text = o.str("text"),
                cyAt = o.long("create_at"),
            )
        )
    }
    return CyFavPage(items = items, lastval = root.str("lastval"))
}

/**
 * 收藏夹内帖子：实测/开源实现中条目通常嵌套在 item.link 中，容器字段可能是
 * links / link_infos / items / link_list / list 之一；逐项兼容并过滤无效 ID。
 */
internal fun parseFavLinks(result: JsonObject): FavLinksPage {
    val arr = result.arr("links")
        ?: result.arr("link_infos")
        ?: result.arr("items")
        ?: result.arr("link_list")
        ?: result.arr("list")
        ?: JsonArray(emptyList())
    val links = ArrayList<LinkItem>()
    val used = HashSet<Long>()
    arr.objects().forEach { item ->
        val inner = item.obj("link") ?: item.obj("link_info") ?: item
        val itemUser = parseUser(item.obj("user"))
        val fallbackUser = itemUser.takeIf { it.userId.isNotBlank() || it.username.isNotBlank() }
        val link = parseLink(inner, fallbackUser)
        if (link.linkId != 0L && used.add(link.linkId)) links.add(link)
    }
    // 新版接口分页字段是 has_next（"1" / 1 / true 表示还有下一页）；旧版兼容 has_more / no_more
    val noMore = when {
        result.containsKey("has_next") -> !result.bool("has_next", false)
        result.containsKey("has_more") -> !result.bool("has_more", true)
        else -> result.bool("no_more") || result.bool("noMore")
    }
    return FavLinksPage(links, noMore)
}

/**
 * 发帖页社区候选：兼容 search_result / topic_list / list 容器与嵌套 topic 对象。
 * topic_selection/search 的 search_result 是社区与话题标签（hashtag）混排，仅保留 search_type 缺省或为 topic 的条目。
 */
internal fun parseEditorTopics(result: JsonObject): List<Topic> {
    val arr = result.arr("search_result")
        ?: result.arr("topic_list")
        ?: result.arr("list")
        ?: result.arr("topics")
        ?: return emptyList()
    return arr.objects().mapNotNull { item ->
        val searchType = item.str("search_type")
        if (searchType.isNotBlank() && searchType != "topic") return@mapNotNull null
        val inner = item.obj("topic") ?: item.obj("topic_info") ?: item
        val topic = parseTopic(inner)
        if (topic.topicId == 0L || topic.name.isBlank()) null else topic
    }.distinctBy { it.topicId }
}

/**
 * 发帖页话题标签（hashtag）候选：search_result 中 search_type=hashtag 的条目
 * （name、id、description 如「55.0万讨论 23.9万人参与」、is_act_hashtag=1 活动话题 + sub_title=活动）
 * 或 topic_selection/index 的 hashtag_list；名称去首尾空白与多余的 # 前缀，按名称去重。
 */
internal fun parseEditorHashtags(result: JsonObject): List<EditorHashtag> {
    val searchResult = result.arr("search_result")
    val list = result.arr("hashtag_list") ?: result.arr("hashtags") ?: result.arr("list")
    val items = if (searchResult != null) {
        searchResult.objects().filter { it.str("search_type") == "hashtag" }
    } else {
        list?.objects().orEmpty()
    }
    return items.mapNotNull { item ->
        val name = item.str("name").trim().trimStart('#').trim()
        if (name.isBlank()) return@mapNotNull null
        EditorHashtag(
            name = name,
            id = item.long("id").takeIf { it != 0L } ?: item.long("hashtag_id"),
            description = item.str("description").trim(),
            isActivity = item.bool("is_act_hashtag"),
            subTitle = item.str("sub_title").trim(),
        )
    }.distinctBy { it.name }
}

private val IMAGE_BLOCK_TYPES = setOf("img", "image", "live", "live_photo")
private val TEXT_BLOCK_TYPES = setOf("", "text", "html", "rich_text")
private val GAME_CARD_BLOCK_TYPES = setOf("game_card", "gamecard")

/** 解析 JSON 正文块里的游戏卡片：`{type: "game_card", appid: 123, ...}`，兼容字符串 ID 与 steam_appid 别名。 */
private fun parseGameCardBlock(block: JsonObject): PostBlock.GameCard? {
    val appId = block.long("appid").takeIf { it > 0L }
        ?: block.long("app_id").takeIf { it > 0L }
        ?: block.long("steam_appid").takeIf { it > 0L }
        ?: block.long("game_appid").takeIf { it > 0L }
        ?: return null
    return PostBlock.GameCard(
        appId = appId,
        gameType = block.str("game_type").trim().ifBlank { "pc" },
        name = stripHtml(block.str("name")).trim(),
        image = cleanUrl(block.str("image")),
    )
}
private val HTML_TOKEN_REGEX = Regex("(?s)<!--.*?-->|<![^>]*>|<[^>]+>|[^<]+")
private val HTML_TAG_NAME_REGEX = Regex("^<\\s*/?\\s*([a-zA-Z][a-zA-Z0-9]*)")
private val HTML_ENTITY_REGEX = Regex("&(#\\d+|#[xX][0-9a-fA-F]+|[a-zA-Z]+);")
private val JSON_UNICODE_ESCAPE_REGEX = Regex("\\\\u([0-9a-fA-F]{4})")
private val INLINE_SPACE_REGEX = Regex("[ \\t\\u000C\\u00A0]+")

private fun codePointToString(code: Int): String? =
    if (code in 0..0x10FFFF) runCatching { String(Character.toChars(code)) }.getOrNull() else null

/** 解码 HTML 实体（命名实体 + 十进制 / 十六进制数字实体，含代理对 emoji）。 */
private fun decodeHtmlEntities(input: String): String {
    if (!input.contains('&')) return input
    return HTML_ENTITY_REGEX.replace(input) { m ->
        val entity = m.groupValues[1]
        val decoded: String? = when {
            entity.startsWith("#x", ignoreCase = true) ->
                entity.substring(2).toIntOrNull(16)?.let(::codePointToString)
            entity.startsWith("#") -> entity.substring(1).toIntOrNull()?.let(::codePointToString)
            else -> when (entity.lowercase()) {
                "nbsp" -> " "
                "amp" -> "&"
                "lt" -> "<"
                "gt" -> ">"
                "quot" -> "\""
                "apos" -> "'"
                else -> null
            }
        }
        decoded ?: m.value
    }
}

/** 解码字符串里残留的 JSON Unicode 转义（如 `\u003c`），兼容正文 HTML 被二次转义的情况。 */
internal fun decodeJsonUnicodeEscapes(input: String): String {
    if (!input.contains("\\u") && !input.contains("\\/") && !input.contains("\\\"")) return input
    var out = JSON_UNICODE_ESCAPE_REGEX.replace(input) { m ->
        m.groupValues[1].toInt(16).toChar().toString()
    }
    out = out.replace("\\/", "/").replace("\\\"", "\"")
    return out
}

private class HtmlListState(val ordered: Boolean) {
    var index: Int = 0
}

private class HtmlBodyResult(val blocks: List<PostBlock>, val images: List<String>)

private fun normalizeBlockText(raw: String): String {
    if (raw.isEmpty()) return ""
    return raw.replace("\r\n", "\n").replace('\r', '\n')
        .split('\n')
        .map { INLINE_SPACE_REGEX.replace(it, " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
}

/**
 * 把正文 HTML 解析为结构化块：
 * - `<blockquote>` 内的段落 → 引用块，`<h1>`~`<h6>` → 标题，`<p>` / `<div>` / `<li>` → 段落；
 * - `<ol>` / `<ul>` 的列表项自动加「1、」「• 」前缀；
 * - 整段都被 `<b>` / `<strong>` 包裹的段落标记为加粗；
 * - `<img>` 收集到图片列表，`<br>` 作为换行，其余内联标签忽略。
 */
private fun parseHtmlBlocks(rawHtml: String): HtmlBodyResult {
    val html = SCRIPT_STYLE_REGEX.replace(rawHtml, "")
    val blocks = ArrayList<PostBlock>()
    val images = ArrayList<String>()
    val lists = ArrayList<HtmlListState>()
    val buffer = StringBuilder()
    var boldChars = 0
    var plainChars = 0
    var quoteDepth = 0
    var headingLevel = 0
    var boldDepth = 0
    var pendingPrefix: String? = null
    // 正在收集的 <a> 链接：href 与锚文本在 buffer 里的起始位置；锚文本本身不含链接地址时在末尾补上（地址）
    var anchorHref: String? = null
    var anchorStart = -1

    fun appendText(text: String) {
        if (text.isEmpty()) return
        val prefix = pendingPrefix
        if (prefix != null && (text.isNotBlank() || buffer.isNotEmpty())) {
            buffer.append(prefix)
            pendingPrefix = null
        }
        buffer.append(text)
        for (ch in text) {
            if (!ch.isWhitespace()) {
                if (boldDepth > 0) boldChars++ else plainChars++
            }
        }
    }

    fun flush() {
        val raw = buffer.toString()
        buffer.setLength(0)
        val wasBold = boldChars > 0 && plainChars == 0
        boldChars = 0
        plainChars = 0
        pendingPrefix = null
        anchorHref = null
        anchorStart = -1
        val text = normalizeBlockText(raw)
        if (text.isBlank()) return
        blocks.add(
            when {
                headingLevel > 0 -> PostBlock.Heading(text, headingLevel)
                quoteDepth > 0 -> PostBlock.Quote(text)
                else -> PostBlock.Paragraph(text, bold = wasBold)
            },
        )
    }

    for (token in HTML_TOKEN_REGEX.findAll(html).map { it.value }) {
        if (token.startsWith("<")) {
            if (token.startsWith("<!--") || token.startsWith("<!")) continue
            val name = HTML_TAG_NAME_REGEX.find(token)?.groupValues?.get(1)?.lowercase() ?: continue
            val closing = token.startsWith("</")
            when (name) {
                "blockquote" -> {
                    flush()
                    quoteDepth = if (closing) (quoteDepth - 1).coerceAtLeast(0) else quoteDepth + 1
                }
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    flush()
                    headingLevel = if (closing) 0 else name.substring(1).toIntOrNull() ?: 3
                }
                "p" -> {
                    // 位于 <li> 内时，<p> 开始不能把刚写入的列表序号前缀单独刷成一段
                    if (closing || pendingPrefix == null) flush()
                }
                "div", "section", "article" -> flush()
                "li" -> {
                    flush()
                    if (!closing) {
                        val top = lists.lastOrNull()
                        pendingPrefix = when {
                            top == null -> null
                            top.ordered -> {
                                top.index += 1
                                "${top.index}、"
                            }
                            else -> "• "
                        }
                    }
                }
                "ol", "ul" -> {
                    flush()
                    if (closing) {
                        if (lists.isNotEmpty()) lists.removeAt(lists.lastIndex)
                    } else {
                        lists.add(HtmlListState(ordered = name == "ol"))
                    }
                }
                "br" -> buffer.append('\n')
                "hr" -> flush()
                "img" -> {
                    // 正文里插入的游戏卡片在 HTML 中也是 <img>，先识别卡片标记，再按普通图片处理
                    val gameCard = parseHtmlGameCardTag(token)
                    if (gameCard != null) {
                        flush()
                        blocks.add(gameCard)
                    } else {
                        // 图片按在 HTML 中的顺序插进正文块，保留图片下方的文字说明
                        val image = parseHtmlImageTag(token)
                        if (image != null) {
                            flush()
                            blocks.add(PostBlock.Image(image.url, image.caption, image.width, image.height))
                            images.add(image.url)
                        }
                    }
                }
                "b", "strong" -> {
                    boldDepth = if (closing) (boldDepth - 1).coerceAtLeast(0) else boldDepth + 1
                }
                "a" -> {
                    if (closing) {
                        val href = anchorHref
                        val start = anchorStart
                        anchorHref = null
                        anchorStart = -1
                        // 锚文本不是完整 URL 时把目标地址补在括号里，正文文本里的链接识别才能把它变成可点击链接
                        if (href != null && start in 0..buffer.length) {
                            val anchorText = buffer.substring(start)
                            if (!anchorText.contains(href, ignoreCase = true)) {
                                appendText(if (anchorText.isBlank()) href else " ($href)")
                            }
                        }
                    } else {
                        val rawHref = HREF_ATTR_REGEX.find(token)?.let { it.groups[1]?.value ?: it.groups[2]?.value }.orEmpty()
                        val href = cleanUrl(decodeHtmlEntities(rawHref))
                        anchorHref = href.takeIf { it.isNotBlank() }
                        anchorStart = if (anchorHref != null) buffer.length else -1
                    }
                }
            }
        } else {
            appendText(decodeHtmlEntities(token))
        }
    }
    flush()
    return HtmlBodyResult(blocks, images.distinct())
}

/**
 * 解析帖子正文：
 * - 若 text 是 JSON 块数组，逐块解析：文本块（type 为 text / html / rich_text，或缺少 type）把内容按 HTML 解析成
 *   段落 / 标题 / 引用块，图片块（img / image / live / live_photo）收集图片，游戏卡片块（game_card / gamecard）
 *   解析成 [PostBlock.GameCard]（HTML 里带 `data-type="game_card"` / `mention-game` 标记的 `<img>` 同样按卡片解析）；
 *   兼容 HTML 被 `\u003c` 等 Unicode 转义二次编码的情况；
 * - 否则把 text 本身当作 HTML 或纯文本解析。
 */
internal fun parsePostBody(raw: String): PostBody? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("[")) {
        val parsedArray = runCatching { lenientJson.parseToJsonElement(trimmed) as? JsonArray }.getOrNull()
        if (parsedArray != null) {
            val blocks = ArrayList<PostBlock>()
            val images = ArrayList<String>()
            parsedArray.objects().forEach { block ->
                val type = block.str("type").trim().lowercase()
                val rawText = block.str("text").ifBlank { block.str("content") }
                val url = cleanUrl(block.str("url").ifBlank { block.str("thumb") }.ifBlank { block.str("src") })
                when {
                    type in GAME_CARD_BLOCK_TYPES -> parseGameCardBlock(block)?.let { blocks.add(it) }
                    type in IMAGE_BLOCK_TYPES -> if (url.isNotBlank()) images.add(url)
                    type in TEXT_BLOCK_TYPES -> {
                        val html = decodeJsonUnicodeEscapes(rawText)
                        if (html.isNotBlank()) {
                            val parsed = parseHtmlBlocks(html)
                            blocks.addAll(parsed.blocks)
                            images.addAll(parsed.images)
                        } else if (url.isNotBlank()) {
                            images.add(url)
                        }
                    }
                    else -> Unit
                }
            }
            if (blocks.isNotEmpty() || images.isNotEmpty()) {
                return PostBody(blocks.textParagraphs(), images.distinct(), blocks)
            }
            // 合法 JSON 块数组但没有可识别内容：宁可回退到简介，也不把原始 JSON 当正文展示
            return null
        }
    }
    val decoded = decodeJsonUnicodeEscapes(trimmed)
    val parsed = parseHtmlBlocks(decoded)
    val images = parsed.images
    if (parsed.blocks.isEmpty() && images.isEmpty()) return null
    return PostBody(parsed.blocks.textParagraphs(), images, parsed.blocks)
}

/** 正文纯文字段落（不含图片块、游戏卡片与其说明），用于分享摘要与编辑回填。 */
private fun List<PostBlock>.textParagraphs(): List<String> =
    filterNot { it is PostBlock.Image || it is PostBlock.GameCard }.map { it.text }

/** 关注列表：数据直接在响应顶层（follow_list / follow_cnt），没有 result 包装。 */
internal fun parseFollowing(root: JsonObject): FollowingResult {
    val users = root.arr("follow_list")?.objects().orEmpty().mapNotNull { o ->
        val u = parseUser(o)
        if (u.userId.isBlank() && u.username.isBlank()) null
        else FollowUser(u, followAt = o.long("follow_at"), lastEventAt = o.long("last_event_at"))
    }
    val followNum = root.obj("follow_cnt")?.int("follow_num")?.takeIf { it > 0 } ?: users.size
    return FollowingResult(users, followNum)
}

/**
 * 粉丝列表：接口 /bbs/app/profile/follower/list?userid=，数据直接在响应顶层。
 * 容器字段兼容 follower_list / fans_list / list；总数兼容 follower_cnt.fan_num / fan_cnt.fan_num / fan_num。
 */
internal fun parseFollowers(root: JsonObject): FollowersResult {
    val arr = root.arr("follower_list") ?: root.arr("fans_list") ?: root.arr("list") ?: return FollowersResult(emptyList())
    val users = arr.objects().mapNotNull { o ->
        val u = parseUser(o)
        if (u.userId.isBlank() && u.username.isBlank()) null
        else FollowUser(u, followAt = o.long("follow_at"), lastEventAt = o.long("last_event_at"))
    }
    val fanNum = root.obj("follower_cnt")?.int("fan_num")
        ?: root.obj("fan_cnt")?.int("fan_num")
        ?: root.int("fan_num").takeIf { it > 0 }
        ?: users.size
    return FollowersResult(users, fanNum)
}

/**
 * 用户动态：result.moments[] 条目结构与帖子一致，且自带嵌套 user（userid / username / avatar / level_info）。
 * 实测 result.user 只有 post_article_count，不含任何用户资料，因此仅作为缺 user 条目时的占位兜底；
 * 动态流里作者资料缺失时，由调用方（FollowingPage）用关注列表的 UserBrief 补齐。
 */
internal fun parseUserEvents(result: JsonObject): UserEventsPage {
    val owner = parseUser(result.obj("user"))
    val links = result.arr("moments")?.objects().orEmpty()
        .map { parseLink(it, owner) }
        .filter { it.linkId != 0L }
    return UserEventsPage(links, result.str("lastval"))
}

/**
 * 热榜话题：取自 /bbs/app/topic/categories 的 latest_hot_topics.children[]，
 * 每项附带 hot{raw_hot_value, desc, level}，按热度值降序。
 */
internal fun parseHotTopics(result: JsonObject): List<HotTopic> {
    val section = result.obj("latest_hot_topics") ?: result
    val children = section.arr("children")?.objects() ?: return emptyList()
    val out = ArrayList<HotTopic>()
    val used = HashSet<Long>()
    children.forEach { o ->
        val topic = parseTopic(o)
        if (topic.topicId == 0L || topic.name.isBlank()) return@forEach
        val hot = o.obj("hot")
        val item = HotTopic(
            topic = topic,
            hotValue = hot?.long("raw_hot_value") ?: 0L,
            desc = hot?.str("desc").orEmpty(),
            level = hot?.int("level") ?: 0,
        )
        if (used.add(topic.topicId)) out.add(item)
    }
    return out.sortedWith(compareByDescending<HotTopic> { it.hotValue }.thenBy { it.topic.name })
}

/** 楼中楼子评论：result.comments[] + has_more + lastval。 */
internal fun parseSubComments(result: JsonObject): SubCommentsPage {
    val arr = result.arr("comments") ?: result.arr("sub_comments") ?: return SubCommentsPage()
    val comments = ArrayList<Comment>()
    for (el in arr) {
        val obj = when (el) {
            is JsonObject -> el
            is JsonArray -> el.objects().firstOrNull()
            else -> null
        } ?: continue
        val comment = parseComment(obj)
        if (comment.id != 0L) comments.add(comment)
    }
    return SubCommentsPage(
        comments = comments,
        hasMore = result.bool("has_more"),
        lastval = result.str("lastval"),
    )
}

/** 消息中心列表：兼容 messages / list / message_list / items 容器。 */
internal fun parseMessagePage(result: JsonObject, limit: Int = 20): MessagePage {
    val arr = result.arr("messages")
        ?: result.arr("list")
        ?: result.arr("message_list")
        ?: result.arr("items")
        ?: JsonArray(emptyList())
    val messages = ArrayList<MessageItem>()
    arr.objects().forEach { o ->
        val userA = parseUser(o.obj("user_a"))
        val mainText = o.str("comment_a_text").ifBlank { o.str("text") }.trim()
        val item = MessageItem(
            messageId = o.str("message_id").ifBlank { o.str("id") },
            user = userA,
            targetName = o.obj("user_b")?.str("username").orEmpty(),
            text = stripHtml(mainText),
            quote = stripHtml(o.str("comment_b_text").trim()),
            linkId = o.long("linkid").takeIf { it != 0L } ?: o.long("link_id"),
            linkTitle = stripHtml(o.str("link_title")).trim(),
            linkDesc = stripHtml(o.str("link_desc")).trim(),
            linkImg = cleanUrl(o.str("link_img").ifBlank { o.str("link_image") }),
            timestamp = o.long("timestamp").takeIf { it != 0L } ?: o.long("create_at"),
            timeDesc = o.str("time_desc").ifBlank { o.str("formated_time") },
            messageType = o.int("message_type"),
            rootCommentId = o.long("root_comment_id"),
            commentId = o.long("comment_id").takeIf { it != 0L } ?: o.long("comment_a_id"),
        )
        if (item.messageId.isNotBlank() || item.text.isNotBlank() || item.linkId != 0L) messages.add(item)
    }
    val hasMore = when {
        result.containsKey("has_more") -> result.bool("has_more")
        result.containsKey("no_more") -> !result.bool("no_more")
        else -> messages.size >= limit
    }
    return MessagePage(messages, hasMore)
}

/**
 * 帖子编辑回填：/bbs/app/link/edit/info 的 result.link（或 result 本身）。
 * text 为内容段 JSON 数组（text / img 段带 url、width、height），兼容纯 HTML 与 imgs 字段。
 */
internal fun parseEditInfo(result: JsonObject): EditInfo {
    val link = result.obj("link") ?: result
    val rawText = link.str("text").ifBlank { link.str("content") }
    val body = parsePostBody(rawText)
    val images = ArrayList<UploadedImage>()
    val trimmed = rawText.trim()
    if (trimmed.startsWith("[")) {
        val arr = runCatching { lenientJson.parseToJsonElement(trimmed) as? JsonArray }.getOrNull()
        arr?.objects().orEmpty().forEach { block ->
            val type = block.str("type")
            if (type == "img" || type == "image") {
                val url = cleanUrl(block.str("url").ifBlank { block.str("thumb") }.ifBlank { block.str("text") })
                if (url.isNotBlank()) {
                    images.add(UploadedImage(url, block.int("width"), block.int("height")))
                }
            }
        }
    }
    if (images.isEmpty() && body != null) {
        body.images.forEach { images.add(UploadedImage(it, 0, 0)) }
    }
    if (images.isEmpty()) {
        parseImageList(link["imgs"]).forEach { images.add(UploadedImage(it, 0, 0)) }
    }
    val topics = link.arr("topics")?.objects().orEmpty()
        .map { parseTopic(it) }
        .filter { it.topicId != 0L && it.name.isNotBlank() }
        .distinctBy { it.topicId }
    // 话题标签：对象列表（含 name）或字符串数组
    val hashtags = ArrayList<String>()
    link.arr("hashtags")?.forEach { el ->
        val raw = when (el) {
            is JsonObject -> el.str("name")
            is JsonPrimitive -> el.content
            else -> ""
        }
        val name = raw.trim().trimStart('#').trim()
        if (name.isNotBlank() && name !in hashtags) hashtags.add(name)
    }
    // 编辑回填：原创/转载信息实测在 original_info.original，也兼容平铺的 original
    val originalInfo = link.obj("original_info")
    val original = (if (originalInfo != null) originalInfo.int("original", 1) else link.int("original", 1))
        .takeIf { it == 0 || it == 1 } ?: 1
    val planKey = link.arr("plan_tags")?.objects().orEmpty().firstOrNull()?.str("key").orEmpty()
        .ifBlank { link.str("post_plan") }
    return EditInfo(
        title = stripHtml(link.str("title")).trim(),
        content = body?.paragraphs?.joinToString("\n\n").orEmpty(),
        images = images.distinctBy { it.url },
        topics = topics,
        linkTag = link.int("link_tag").takeIf { it != 0 } ?: 27,
        hashtags = hashtags,
        original = original,
        declaration = link.int("declaration", 0).coerceIn(0, 2),
        source = link.str("source").trim(),
        transInSite = link.bool("trans_in_site"),
        intrasiteSourceLinkId = link.str("intrasite_source_link_id").ifBlank {
            originalInfo?.str("intrasite_source_link_id").orEmpty()
        }.trim(),
        extraDeclaration = link.str("extra_declaration").trim().toIntOrNull(),
        viewLimit = link.int("view_limit", 1).takeIf { it in 1..3 } ?: 1,
        postType = link.int("post_type", 1).takeIf { it == 1 || it == 2 || it == 4 } ?: 1,
        planKey = planKey,
        scheduleTs = link.long("schedule_ts").coerceAtLeast(0L),
    )
}

/**
 * 发帖发布设置能力（/bbs/app/api/topic/index?is_post=1 登录态返回）：
 * extra_declaration_choice（[{key:int, name:label}]）、post_pic_link_plan（图文创作计划 [{key, name}]）、
 * post_plan_apply（是否有资格参与）、allow_schedule（==1 才支持定时发布）。
 * 字段可能缺失或为 null，一律宽容缺省。
 */
internal fun parsePublishOptions(result: JsonObject): PublishOptions {
    val extraDeclarations = result.arr("extra_declaration_choice")?.objects().orEmpty().mapNotNull { o ->
        val key = o.str("key").trim().toIntOrNull() ?: return@mapNotNull null
        val name = o.str("name").trim()
        if (name.isBlank()) null else ExtraDeclarationOption(key, name)
    }.distinctBy { it.key }
    val plansArr = result.arr("post_pic_link_plan")
        ?: result.arr("post_article_plan")
        ?: result.arr("plan_list")
        ?: result.arr("plans")
    val plans = plansArr.orEmpty().mapNotNull { el ->
        when (el) {
            is JsonObject -> {
                val key = el.str("key").ifBlank { el.str("plan_key") }.ifBlank { el.str("id") }.trim()
                val name = el.str("name").ifBlank { el.str("title") }.trim()
                if (key.isBlank() || name.isBlank()) null else CreationPlanOption(key, name)
            }
            is JsonPrimitive -> {
                val key = el.content.trim()
                if (key.isBlank()) null else CreationPlanOption(key, key)
            }
            else -> null
        }
    }.distinctBy { it.key }
    return PublishOptions(
        extraDeclarations = extraDeclarations,
        plans = plans,
        planApply = result.bool("post_plan_apply"),
        allowSchedule = result.bool("allow_schedule"),
    )
}

/**
 * 草稿箱列表（/bbs/app/link/drafts 的 result）：
 * 条目字段 linkid/link_id、has_video、link_tag、title、description、thumbs/imgs、modify_at/create_at（秒）；
 * 分页有 total_page（offset 为页序号，从 0 起）时按 offset+1 >= total_page 判定无更多，否则兼容 has_more / no_more。
 */
internal fun parseDrafts(result: JsonObject, offset: Int = 0, limit: Int = 40): DraftsPage {
    val arr = result.arr("links") ?: result.arr("list") ?: result.arr("drafts")
    val drafts = arr?.objects().orEmpty().mapNotNull { o ->
        val linkId = o.long("linkid").takeIf { it != 0L } ?: o.long("link_id")
        if (linkId == 0L) return@mapNotNull null
        val linkTag = o.int("link_tag")
        DraftItem(
            linkId = linkId,
            title = stripHtml(o.str("title")).trim(),
            description = stripHtml(o.str("description")).trim(),
            thumbs = parseImageList(o["thumbs"]).ifEmpty { parseImageList(o["imgs"]) },
            linkTag = linkTag,
            hasVideo = o.bool("has_video"),
            modifyAt = o.long("modify_at").takeIf { it != 0L } ?: o.long("create_at"),
        )
    }
    val totalPage = result.int("total_page")
    val hasMore = when {
        // 网页端：已加载页数 = offset/limit + 1，小于 total_page 才有下一页；空页也视为没有更多
        totalPage > 0 -> drafts.isNotEmpty() && offset / limit.coerceAtLeast(1) + 1 < totalPage
        result.containsKey("has_more") -> result.bool("has_more")
        result.containsKey("no_more") -> !result.bool("no_more") && drafts.isNotEmpty()
        else -> drafts.size >= limit
    }
    return DraftsPage(drafts, hasMore)
}

/** 解析搜索热榜条目里的图片：普通 URL 直接返回；{"light":"...","dark":"..."} 拆出浅色 / 深色两张。 */
private fun parseSearchItemImage(item: JsonObject): Pair<String, String> {
    val img = item.obj("image") ?: return "" to ""
    val raw = img.str("image").trim()
    if (!raw.startsWith("{")) return cleanUrl(raw) to ""
    val obj = runCatching { lenientJson.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return "" to ""
    return cleanUrl(obj.str("light")) to cleanUrl(obj.str("dark"))
}

/** 解析搜索热榜单个条目（text / image / right_tag / index_color / report / desc）。 */
private fun parseSearchFoundItem(item: JsonObject): SearchFoundItem? {
    val text = item.str("text").trim().ifBlank { null } ?: return null
    val (image, imageDark) = parseSearchItemImage(item)
    val tag = item.obj("right_tag")
    val tagBg = tag?.obj("background_color")
    val index = item.obj("index_color")
    val report = item.obj("report")
    return SearchFoundItem(
        text = text,
        image = image,
        imageDark = imageDark,
        icon = item.obj("image")?.int("style", 0) == 1,
        desc = item.str("desc").trim(),
        tag = tag?.str("text")?.trim().orEmpty(),
        tagStartColor = tagBg?.str("start_color").orEmpty(),
        tagEndColor = tagBg?.str("end_color").orEmpty(),
        indexStartColor = index?.str("start_color").orEmpty(),
        indexEndColor = index?.str("end_color").orEmpty(),
        reportType = report?.str("type").orEmpty(),
        reportId = report?.long("id") ?: 0L,
    )
}

/** 搜索首页：Lists[] 分组（head_text + items[]，条目带图片 / 标签 / 序号色 / 跳转信息），default_q 为默认热搜词。 */
internal fun parseSearchWelcome(result: JsonObject): SearchWelcome {
    val lists = result.arr("Lists")?.objects().orEmpty().mapNotNull { group ->
        val foundItems = ArrayList<SearchFoundItem>()
        val seen = HashSet<String>()
        group.arr("items")?.objects().orEmpty().forEach { raw ->
            val parsed = parseSearchFoundItem(raw) ?: return@forEach
            if (seen.add(parsed.text)) foundItems.add(parsed)
        }
        if (foundItems.isEmpty()) {
            null
        } else {
            SearchWelcomeList(
                title = group.str("head_text").trim(),
                items = foundItems.map { it.text },
                tabType = group.str("tab_type").trim(),
                isHot = group.bool("is_hot"),
                foundItems = foundItems,
            )
        }
    }
    val defaultQuery = when (val dq = result["default_q"]) {
        is JsonArray -> dq.strings().firstOrNull().orEmpty().trim()
        else -> result.str("default_q").trim()
    }
    val hot = lists.firstOrNull { it.title.isBlank() }?.items.orEmpty()
        .ifEmpty { lists.firstOrNull()?.items.orEmpty() }
    val hotWords = ArrayList<String>()
    if (defaultQuery.isNotBlank()) hotWords.add(defaultQuery)
    hot.forEach { if (it != defaultQuery) hotWords.add(it) }
    return SearchWelcome(defaultQuery, hotWords.distinct(), lists)
}

/** 搜索联想词：result.suggestions[].text。 */
internal fun parseSearchSuggestions(result: JsonObject): List<String> {
    val arr = result.arr("suggestions") ?: result.arr("list") ?: return emptyList()
    return arr.objects().mapNotNull { o ->
        o.str("text").trim().ifBlank { o.str("desc").trim() }.ifBlank { null }
    }.distinct()
}

/**
 * 用户主页投稿 / 帖子列表（/bbs/app/profile/user/link/list_v2）：
 * 兼容 links / link_infos / items / link_list / articles / list 容器与 item.link / item.link_info / item.article 嵌套；
 * 是否还有更多优先看 no_more / has_more，否则以本页条数 >= limit 判断。
 */
internal fun parseUserLinksPage(result: JsonObject, limit: Int): Pair<List<LinkItem>, Boolean> {
    val arr = result.arr("links")
        ?: result.arr("link_infos")
        ?: result.arr("items")
        ?: result.arr("link_list")
        ?: result.arr("articles")
        ?: result.arr("list")
        ?: JsonArray(emptyList())
    val links = ArrayList<LinkItem>()
    val used = HashSet<Long>()
    arr.objects().forEach { item ->
        val inner = item.obj("link") ?: item.obj("link_info") ?: item.obj("article") ?: item
        val itemUser = parseUser(item.obj("user"))
        val fallbackUser = itemUser.takeIf { it.userId.isNotBlank() || it.username.isNotBlank() }
        val link = parseLink(inner, fallbackUser)
        if (link.linkId != 0L && used.add(link.linkId)) links.add(link)
    }
    val explicitFlag = result.containsKey("no_more") || result.containsKey("noMore") || result.containsKey("has_more")
    val noMore = result.bool("no_more") || result.bool("noMore") ||
        (result.containsKey("has_more") && !result.bool("has_more", true))
    val hasMore = if (explicitFlag) !noMore && links.isNotEmpty() else links.size >= limit
    return links to hasMore
}

/** 空 JSON 对象工厂。 */
internal fun emptyJsonObject(): JsonObject = buildJsonObject { }

/** 举报原因列表：接口 result 可能是字符串数组，也可能是对象数组（取 reason / name / title）。 */
internal fun parseReportReasons(root: JsonObject): List<String> {
    val arr = (root["result"] as? JsonArray)
        ?: root.arr("reasons")
        ?: root.arr("reason_list")
        ?: root.arr("list")
        ?: return emptyList()
    return arr.mapNotNull { el ->
        val text = when (el) {
            is JsonPrimitive -> el.content
            is JsonObject -> el.str("reason").ifBlank { el.str("name") }.ifBlank { el.str("title") }.ifBlank { el.str("text") }
            else -> ""
        }.trim()
        text.takeIf { it.isNotEmpty() }
    }.distinct()
}

/** 作者卡片信息（author_info）：解析用户资料、是否已拉黑与关注状态。 */
internal fun parseAuthorInfo(result: JsonObject): AuthorInfo {
    val a = result.obj("author_info") ?: result
    val bbs = a.obj("bbs_info")
    val blocking = bbs?.bool("blocking", false) ?: a.bool("blocking", false)
    val followStatus = bbs?.int("follow_status") ?: a.int("follow_status")
    return AuthorInfo(
        user = parseUser(a),
        blocking = blocking,
        signature = a.str("signature").trim(),
        followStatus = followStatus,
    )
}

/** @ 用户搜索候选（/bbs/app/api/at/search 的 result.users[]）。 */
internal fun parseAtUsers(result: JsonObject): List<UserBrief> {
    val arr = result.arr("users") ?: result.arr("user_list") ?: result.arr("list") ?: return emptyList()
    return arr.objects()
        .map { parseUser(it) }
        .filter { it.userId.isNotBlank() || it.username.isNotBlank() }
        .distinctBy { it.userId.ifBlank { it.username } }
}

/**
 * 云端浏览历史（/bbs/app/profile/history/visit 的 result.history_visit[]）：
 * - type = link：content { linkid, title, image, extra_tag }；
 * - type = game：content { name, image, game_type, steam_appid }；
 * - type = wiki_article：content { title, image, extra_tag }。
 */
internal fun parseVisitHistory(result: JsonObject, limit: Int): VisitHistoryPage {
    val arr = result.arr("history_visit") ?: result.arr("list") ?: result.arr("items") ?: return VisitHistoryPage()
    val items = arr.objects().mapNotNull { o ->
        val type = o.str("type").ifBlank { o.str("object_type") }.trim()
        val content = o.obj("content") ?: o
        val timestamp = o.long("timestamp").takeIf { it > 0L } ?: o.long("time")
        val title = content.str("title").ifBlank { content.str("name") }.trim()
        val image = cleanUrl(content.str("image").ifBlank { content.str("cover") })
        val linkId = content.long("linkid").takeIf { it != 0L }
            ?: content.long("link_id").takeIf { it != 0L }
            ?: (if (type == "link") o.long("id").takeIf { it != 0L } ?: 0L else 0L)
        val steamAppId = content.long("steam_appid").takeIf { it != 0L }
            ?: content.long("appid").takeIf { it != 0L }
            ?: (if (type == "game") o.long("id").takeIf { it != 0L } ?: 0L else 0L)
        val resolvedType = type.ifBlank { if (steamAppId > 0L) "game" else "link" }
        if (title.isBlank() && linkId == 0L && steamAppId == 0L) null else VisitHistoryItem(
            type = resolvedType,
            timestamp = timestamp,
            title = title,
            image = image,
            extraTag = content.str("extra_tag").trim(),
            linkId = linkId,
            steamAppId = steamAppId,
            gameType = content.str("game_type").trim(),
        )
    }
    return VisitHistoryPage(items = items, hasMore = limit > 0 && items.size >= limit)
}

/** 官方消息列表（/bbs/notify/official_msg_v2/list）：result.entry_info.name + result.messages[]。 */
internal fun parseOfficialMessages(result: JsonObject, limit: Int): OfficialMessagePage {
    val entry = result.obj("entry_info")
    val messages = result.arr("messages")?.objects().orEmpty().map { o ->
        OfficialMessage(
            timestamp = o.long("timestamp").takeIf { it > 0L } ?: o.long("time"),
            title = stripHtml(o.str("title")).trim(),
            text = stripHtml(o.str("text").ifBlank { o.str("content") }).trim(),
            thumb = cleanUrl(o.str("thumb").ifBlank { o.str("image") }),
            largeThumb = o.int("thumb_size") == 2,
            senderName = o.str("sender_name").trim(),
            senderAvatar = cleanUrl(o.str("sender_avatar")),
            protocol = o.str("protocol").trim(),
        )
    }
    return OfficialMessagePage(
        entryName = entry?.str("name").orEmpty().trim(),
        messages = messages,
        hasMore = limit > 0 && messages.size >= limit,
    )
}

/** 从官方消息的 protocol（heybox://{...}）中解析可跳转的帖子 / 用户 / 网页地址。 */
internal fun parseOfficialTarget(protocol: String): OfficialTarget? {
    val raw = protocol.trim()
    if (raw.isEmpty()) return null
    val brace = raw.indexOf('{')
    if (brace >= 0) {
        val obj = runCatching {
            lenientJson.parseToJsonElement(raw.substring(brace)) as? JsonObject
        }.getOrNull()
        if (obj != null) {
            var linkId: Long? = null
            var userId: String? = null
            var url: String? = null
            fun walk(el: JsonElement?) {
                when (el) {
                    is JsonObject -> for ((k, v) in el) {
                        val key = k.lowercase()
                        if (v is JsonPrimitive) {
                            val c = v.content.trim()
                            when {
                                key == "link_id" || key == "linkid" || key == "link" -> {
                                    if (linkId == null) linkId = c.toLongOrNull()?.takeIf { it > 0L }
                                }
                                key == "user_id" || key == "userid" -> {
                                    if (userId == null && c.isNotEmpty() && c != "0") userId = c
                                }
                                key == "url" && c.startsWith("http") -> {
                                    if (url == null) url = cleanUrl(c).takeIf { it.isNotBlank() }
                                }
                            }
                        } else {
                            walk(v)
                        }
                    }
                    is JsonArray -> el.forEach { walk(it) }
                    else -> Unit
                }
            }
            walk(obj)
            if (linkId != null || userId != null || url != null) return OfficialTarget(linkId, userId, url)
        }
    }
    val directLink = Regex("\"(?:link_id|linkId|linkid)\"\\s*:\\s*\"?(\\d+)").find(raw)?.groupValues?.get(1)?.toLongOrNull()?.takeIf { it > 0L }
    val directUser = Regex("\"(?:user_id|userId|userid)\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
    val directUrl = Regex("\"url\"\\s*:\\s*\"(https?://[^\"]+)\"").find(raw)?.groupValues?.get(1)?.let { cleanUrl(it) }?.takeIf { it.isNotBlank() }
    return if (directLink != null || directUser != null || directUrl != null) OfficialTarget(directLink, directUser, directUrl) else null
}

/** 游戏详情解析（/game/get_game_detail/）：基础信息、评分、关注状态、媒体、标签、相关推荐等。 */
internal fun parseGameDetail(result: JsonObject): GameDetail {
    val rawAppId = result.long("appid").takeIf { it != 0L } ?: result.long("steam_appid")
    val steamAppId = result.long("steam_appid").takeIf { it != 0L } ?: rawAppId
    val topic = result.obj("topic_detail")
    val followState = result.str("follow_state").ifBlank { result.str("follow_state_v2") }.lowercase()
    val followed = followState == "following" || followState == "followed" || result.int("bind_follow") == 1
    val media = result.arr("screenshots")?.objects().orEmpty().mapNotNull { s ->
        val thumb = cleanUrl(s.str("thumbnail").ifBlank { s.str("thumb") }.ifBlank { s.str("image") })
        val url = cleanUrl(s.str("url"))
        if (thumb.isBlank() && url.isBlank()) null else GameMedia(
            url = url.ifBlank { thumb },
            thumbnail = thumb.ifBlank { url },
            isVideo = s.str("type").lowercase() == "movie",
        )
    }
    var releaseDate = ""
    var developer = ""
    var publisher = ""
    var dlcText = ""
    result.arr("menu_v2")?.objects().orEmpty().forEach { item ->
        val value = item.str("value").trim()
        when (item.str("type")) {
            "release_date" -> if (releaseDate.isBlank()) releaseDate = value
            "developer" -> if (developer.isBlank()) developer = value
            "publisher" -> if (publisher.isBlank()) publisher = value
            // DLC 条目值是「查看4款」这类带动作词的文案，去掉前缀只留数量
            "dlc" -> if (dlcText.isBlank()) dlcText = value.removePrefix("查看").trim()
        }
    }
    val platforms = result.arr("platforms_list")?.objects().orEmpty()
        .mapNotNull { it.str("name").trim().ifBlank { null } }
        .distinct()
    val tags = buildList {
        if (result.bool("is_free")) add("免费")
        addAll(platforms)
        result.arr("common_tags")?.objects().orEmpty().forEach { tag ->
            tag.arr("desc_list")?.strings().orEmpty().forEach { d ->
                val t = d.trim()
                if (t.isNotEmpty()) add(t)
            }
        }
    }.distinct().take(8)
    val awards = result.arr("game_award")?.objects().orEmpty().mapNotNull { a ->
        listOf(a.str("desc").trim(), a.str("detail_name").trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { null }
    }.take(4)
    val moreLike = result.arr("morelike")?.objects().orEmpty().mapNotNull { g ->
        val id = g.long("steam_appid").takeIf { it != 0L } ?: g.long("appid").takeIf { it != 0L } ?: return@mapNotNull null
        GameBrief(
            appId = id,
            name = g.str("name").trim(),
            image = cleanUrl(g.str("image")),
            gameType = g.str("game_type").ifBlank { "pc" },
        )
    }.take(12)
    val commentStats = result.obj("comment_stats")
    val scoreCount = commentStats?.let { st ->
        st.str("score_comment").toDoubleOrNull()?.toInt() ?: st.int("score_comment")
    } ?: 0
    // 游戏数据（user_num.game_data[]）：每项是「名称 + 数值」，其中「15日在线趋势」没有数值、
    // 只有 peak_values 曲线，单独解析成在线趋势点，其余作为统计卡片展示（值为 "-" 的占位项跳过）
    val stats = ArrayList<GameStat>()
    var onlineTrend: List<GameTrendPoint> = emptyList()
    result.obj("user_num")?.arr("game_data")?.objects().orEmpty().forEach { item ->
        val label = item.str("desc").trim()
        val value = item.str("value").trim()
        val peaks = item.arr("peak_values")?.objects().orEmpty()
        if (peaks.isNotEmpty() && onlineTrend.isEmpty()) {
            onlineTrend = peaks.mapNotNull { p ->
                val count = p.long("peak_value").takeIf { it > 0L }
                    ?: p.str("peak_value").replace(",", "").toLongOrNull()?.takeIf { it > 0L }
                    ?: return@mapNotNull null
                val time = p.long("time")
                if (time <= 0L) null else GameTrendPoint(time, count)
            }.sortedBy { it.time }
        }
        if (peaks.isEmpty() && label.isNotBlank() && value.isNotBlank() && value != "-") {
            stats.add(GameStat(label = label, value = value, rank = item.str("rank").trim()))
        }
    }
    // 价格（heybox_price）：cost_coin / original_coin 以 1000 盒币 = 1 元换算；免费游戏不展示价格信息
    val isFree = result.bool("is_free")
    val hbPrice = result.obj("heybox_price")
    val price = if (hbPrice != null && !isFree) {
        val coupon = hbPrice.obj("coupon_info")
        GamePrice(
            current = formatCoinYuan(hbPrice.long("cost_coin")),
            original = formatCoinYuan(hbPrice.long("original_coin")),
            discount = hbPrice.int("discount").coerceAtLeast(0),
            isLowest = hbPrice.bool("is_lowest") || hbPrice.int("is_lowest") == 1,
            newLowest = hbPrice.bool("new_lowest") || hbPrice.int("new_lowest") == 1,
            couponDesc = coupon?.str("coupon_desc").orEmpty().trim(),
            couponPrice = coupon?.str("final_price").orEmpty().trim(),
        )
    } else {
        GamePrice()
    }
    // 评分分布（comment_stats.star_1 ~ star_5 为 1~5 星百分比）与期待人数
    val stars = (1..5).mapNotNull { i -> commentStats?.str("star_$i")?.toFloatOrNull() }
    val rating = if (stars.size == 5) {
        GameRating(starPercents = stars, total = scoreCount, expectNum = commentStats?.int("expect_num") ?: 0)
    } else {
        GameRating(total = scoreCount, expectNum = commentStats?.int("expect_num") ?: 0)
    }
    // 多元评分维度（multidimensional_score_radar）
    val radar = result.obj("multidimensional_score_radar")
    val radarScores = radar?.arr("dimension_list")?.objects().orEmpty().mapNotNull { d ->
        val dimName = d.str("dimension_name").trim()
        val dimScore = d.str("score").trim()
        if (dimName.isBlank() || dimScore.isBlank()) null else GameRadarScore(dimName, dimScore)
    }
    // 游戏特性（common_tags[].detail_list[]）：名称 → 说明，去重保序
    val features = LinkedHashMap<String, String>()
    result.arr("common_tags")?.objects().orEmpty().forEach { tag ->
        tag.arr("detail_list")?.objects().orEmpty().forEach { d ->
            val featureName = d.str("name").trim()
            if (featureName.isNotBlank() && !features.containsKey(featureName)) {
                features[featureName] = d.str("desc").trim()
            }
        }
    }
    return GameDetail(
        appId = rawAppId,
        steamAppId = steamAppId,
        name = result.str("name").trim(),
        nameEn = result.str("name_en").trim(),
        icon = cleanUrl(result.str("appicon").ifBlank { result.str("icon") }),
        cover = cleanUrl(result.str("image").ifBlank { result.str("cover") }),
        score = result.str("score").trim(),
        scoreDesc = result.str("score_desc").trim(),
        scoreCount = scoreCount,
        followNum = result.int("follow_num"),
        followNumStr = result.str("follow_num_str").trim(),
        followed = followed,
        isFree = isFree,
        purchaseUrl = cleanUrl(result.str("purchase_url")),
        gameType = result.str("game_type").ifBlank { "pc" },
        description = stripHtml(result.str("about_the_game").ifBlank { result.str("description") }).trim(),
        media = media,
        tags = tags,
        releaseDate = releaseDate,
        developer = developer,
        publisher = publisher,
        awards = awards,
        topicId = topic?.long("topic_id") ?: 0L,
        topicName = topic?.str("name").orEmpty().trim(),
        moreLike = moreLike,
        stats = stats,
        onlineTrend = onlineTrend,
        price = price,
        rating = rating,
        radarScores = radarScores,
        radarTotal = radar?.int("total_num") ?: 0,
        features = features.entries.take(12).map { it.key to it.value },
        dlcText = dlcText,
    )
}

/** 把盒币金额换算为元并去掉多余小数位（1000 盒币 = 1 元）：89400 → 89.4、298000 → 298。 */
internal fun formatCoinYuan(coin: Long): String {
    if (coin <= 0L) return ""
    val whole = coin / 1000
    val fraction = coin % 1000
    if (fraction == 0L) return whole.toString()
    val decimals = fraction.toString().padStart(3, '0').trimEnd('0')
    return "$whole.$decimals"
}

/**
 * 游戏库列表解析（/game/owned_game/game_list 与 /game/owned_game/hot_list）：取 result.game_list 数组。
 * 网页端「拥有游戏」与「热门游戏」共用同一张游戏卡片组件，字段结构一致：
 * appid / steam_appid、name、image（横图）、appicon、score、follow_num、follow_state（owned 表示已拥有）、
 * is_free 与 price（current / initial / discount，折扣为百分比整数）。
 * 返回 hasMore：本页条数达到 limit 才可能还有下一页（少于 limit 即已到末尾）。
 */
internal fun parseGameLibrary(result: JsonObject, limit: Int = 40): GameLibraryPage {
    val rawList = (result.arr("game_list") ?: result.arr("items"))?.objects().orEmpty()
    val items = rawList.mapNotNull { g ->
        val steamAppId = g.long("steam_appid").takeIf { it != 0L }
            ?: g.long("appid").takeIf { it != 0L }
            ?: return@mapNotNull null
        val appId = g.long("appid").takeIf { it != 0L } ?: steamAppId
        val price = g.obj("price")
        val followState = g.str("follow_state").lowercase()
        val followStateV2 = g.str("follow_state_v2").lowercase()
        GameLibraryItem(
            appId = appId,
            steamAppId = steamAppId,
            name = g.str("name").trim(),
            image = cleanUrl(g.str("image").ifBlank { g.str("head_image_616_353") }),
            icon = cleanUrl(g.str("appicon").ifBlank { g.str("icon") }),
            score = g.str("score").trim(),
            followNum = g.int("follow_num"),
            followed = followState == "following" || followState == "followed" || followStateV2 == "following",
            owned = g.int("own_state") == 1 || followState == "owned",
            isFree = g.bool("is_free") || price?.bool("is_free") == true,
            priceCurrent = price?.str("current").orEmpty().trim(),
            priceInitial = price?.str("initial").orEmpty().trim(),
            discount = price?.int("discount") ?: 0,
            gameType = g.str("game_type").ifBlank { "pc" },
        )
    }
    return GameLibraryPage(items = items, hasMore = rawList.size >= limit)
}

/**
 * 游戏搜索结果解析（/bbs/app/api/general/search/v1 且 search_type=game）：
 * items[] 每项为 { type, info }，只取 type=game 的条目；info 含 steam_appid（无独立 appid 字段时当作游戏 ID）、
 * name、image、appicon / icon、score、game_type、is_free 与 price（current / initial / discount），
 * 结构与游戏库卡片一致，直接复用 [GameLibraryItem] 展示。
 */
internal fun parseGameSearch(result: JsonObject, limit: Int = 20): GameLibraryPage {
    val rawItems = result.arr("items")?.objects().orEmpty()
    val items = rawItems.mapNotNull { item ->
        val info = item.obj("info") ?: return@mapNotNull null
        if (item.str("type") != "game" && info.long("steam_appid") == 0L) return@mapNotNull null
        val steamAppId = info.long("steam_appid").takeIf { it > 0L }
            ?: info.long("appid").takeIf { it > 0L }
            ?: return@mapNotNull null
        val appId = info.long("appid").takeIf { it > 0L } ?: steamAppId
        val price = info.obj("price")
        GameLibraryItem(
            appId = appId,
            steamAppId = steamAppId,
            name = info.str("name").trim(),
            image = cleanUrl(info.str("image")),
            icon = cleanUrl(info.str("appicon").ifBlank { info.str("icon") }),
            score = info.str("score").trim(),
            isFree = info.bool("is_free"),
            priceCurrent = price?.str("current").orEmpty().trim(),
            priceInitial = price?.str("initial").orEmpty().trim(),
            discount = price?.int("discount") ?: 0,
            gameType = info.str("game_type").ifBlank { "pc" },
        )
    }
    return GameLibraryPage(items = items, hasMore = rawItems.size >= limit)
}

/** 构造举报表单：链接举报只带 link_id，评论举报只带 comment_id（与网页端一致，另一字段为空串）。 */
internal fun buildReportForm(
    objectType: String,
    reason: String,
    desc: String,
    linkId: Long = 0L,
    commentId: Long = 0L,
): Map<String, Any?> = linkedMapOf(
    "object_type" to objectType,
    "report_desc" to desc,
    "report_reason" to reason,
    "link_id" to if (objectType == "link") linkId else "",
    "comment_id" to if (objectType == "comment") commentId else "",
)
