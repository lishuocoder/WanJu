package com.littleblackbox.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 小黑盒接口仓库：封装所有只读接口与已实现写操作。
 * 说明：帖子详情（link/tree）、收藏夹等接口需要登录态；匿名访问时服务端返回 show_captcha / login。
 */
class XhhRepository(private val client: XhhClient, val session: SessionStore) {

    /** 首页综合信息流（匿名可读，推荐流非确定性，按 offset 翻页）。 */
    suspend fun homeFeeds(offset: Int, pageSize: Int = 30): Pair<List<LinkItem>, Boolean> {
        val result = client.get(
            "/bbs/app/feeds",
            mapOf("pull" to if (offset == 0) 1 else 0, "offset" to offset, "dw" to 604),
        )
        val links = result.arr("links")?.objects().orEmpty()
            .filter { it.int("content_type") != 18 }
            .map { parseLink(it) }
            .filter { it.linkId != 0L }
        return links to links.isNotEmpty()
    }

    /** 社区分类与推荐社区列表（匿名可读）。 */
    suspend fun topicCategories(): List<TopicCategory> {
        return parseTopicCategories(client.get("/bbs/app/topic/categories"))
    }

    /** 社区帖子列表（社区 tab，匿名可读；lastval 恒为空，使用 offset 翻页）。 */
    suspend fun topicFeeds(topicId: Long, offset: Int, limit: Int = 20): Pair<List<LinkItem>, Boolean> {
        val links = fetchTopicLinks(topicId = topicId, offset = offset, limit = limit, sortFilter = "")
        return links to links.isNotEmpty()
    }

    /**
     * 社区帖子列表底层请求：sortFilter 非空时按官方排序取（如 hot-rank 智能排序，与官网社区默认排序一致），
     * 只有带排序参数时才附加 dw=604；content_type=18 的广告 / 推广条目直接过滤。
     */
    private suspend fun fetchTopicLinks(
        topicId: Long,
        offset: Int,
        limit: Int,
        sortFilter: String,
    ): List<LinkItem> {
        val params = linkedMapOf<String, Any?>(
            "topic_id" to topicId,
            "limit" to limit,
            "offset" to offset,
            "lastval" to "",
        )
        if (sortFilter.isNotBlank()) {
            params["dw"] = 604
            params["sort_filter"] = sortFilter
        }
        val result = client.get("/bbs/app/topic/feeds", params)
        return result.arr("links")?.objects().orEmpty()
            .filter { it.int("content_type") != 18 }
            .map { parseLink(it) }
            .filter { it.linkId != 0L }
    }

    /** 社区头条列表（头条 tab，唯一确定性 + lastval 毫秒游标分页）。 */
    suspend fun topicNews(topicId: Long, lastval: String, limit: Int = 20): Pair<List<LinkItem>, String> {
        val result = client.get(
            "/bbs/app/topic/feeds/news",
            mapOf("topic_id" to topicId, "limit" to limit, "lastval" to lastval),
        )
        val links = result.arr("links")?.objects().orEmpty()
            .map { parseLink(it) }
            .filter { it.linkId != 0L }
        return links to result.str("lastval")
    }

    /** 通用搜索（匿名可读）：type 取 link / user / hashtag / general 等。 */
    suspend fun search(
        keyword: String,
        type: String,
        offset: Int,
        limit: Int = 20,
        filterTag: String = "",
    ): SearchPage {
        val params = mutableMapOf<String, Any?>(
            "q" to keyword,
            "search_type" to type,
            "offset" to offset,
            "limit" to limit,
            "dw" to 604,
            "is_pull_down" to 0,
        )
        if (filterTag.isNotBlank()) params["filter_tag"] = filterTag
        val result = client.get("/bbs/app/api/general/search/v1", params)
        return parseSearchPage(result, limit)
    }

    /** 搜索发现热门词（匿名可读，失败时静默返回空）。 */
    suspend fun searchFound(): List<String> {
        return runCatching { parseSearchFound(client.get("/bbs/app/api/search/found")) }.getOrDefault(emptyList())
    }

    /** 搜索发现词条（含可选图标与条目类型，匿名可读，失败时静默返回空）。 */
    suspend fun searchFoundWords(): List<SearchFoundWord> {
        return runCatching { parseSearchFoundWords(client.get("/bbs/app/api/search/found")) }.getOrDefault(emptyList())
    }

    /** 用户主页资料（匿名可读）；userId 为空表示当前登录用户。 */
    suspend fun userProfile(userId: String): UserProfile {
        val params: Map<String, Any?> = if (userId.isBlank()) emptyMap() else mapOf("userid" to userId)
        return parseUserProfile(client.get("/bbs/app/profile/user/profile", params))
    }

    /** 帖子详情 + 楼层列表（需要登录，匿名会触发验证码）。page 从 1 开始。 */
    suspend fun postDetail(linkId: Long, page: Int, limit: Int = 20, sortFilter: String = ""): PostDetail {
        val params = mutableMapOf<String, Any?>(
            "link_id" to linkId,
            "page" to page,
            "is_first" to if (page == 1) 1 else 0,
            "index" to 1,
            "limit" to limit,
            "owner_only" to 0,
        )
        // 评论排序：hot 热门 / time_desc 最新 / time_aes 正序；留空走服务端默认
        if (sortFilter.isNotBlank()) params["sort_filter"] = sortFilter
        return parsePostDetail(client.get("/bbs/app/link/tree", params))
    }

    /** 楼中楼子评论（rootCommentId 为顶层评论 ID，不是楼中楼里的回复 ID）。 */
    suspend fun subComments(
        linkId: Long,
        rootCommentId: Long,
        lastval: String = "",
        offset: Int = 0,
        limit: Int = 10,
    ): SubCommentsPage {
        val params = mutableMapOf<String, Any?>(
            "link_id" to linkId,
            "root_comment_id" to rootCommentId,
            "offset" to if (lastval.isBlank()) offset else 0,
            "limit" to limit,
        )
        if (lastval.isNotBlank()) params["lastval"] = lastval
        return parseSubComments(client.get("/bbs/app/comment/sub/comments", params))
    }

    /** 帖子编辑回填信息（需要登录且拥有编辑权限）。 */
    suspend fun editInfo(linkId: Long): EditInfo {
        return parseEditInfo(client.get("/bbs/app/link/edit/info", mapOf("link_id" to linkId)))
    }

    /** 删除帖子（仅自己的帖子，需要登录）。 */
    suspend fun deleteLink(linkId: Long) {
        client.post("/bbs/app/link/delete", mapOf("link_id" to linkId), offset = 0)
    }

    /** 删除评论（仅自己的评论，需要登录；文档参数为 comment_id）。 */
    suspend fun deleteComment(commentId: Long) {
        client.post("/bbs/app/comment/delete", mapOf("comment_id" to commentId), offset = 0)
    }

    /** 热榜话题：取社区目录里的 latest_hot_topics 并按热度值降序。 */
    suspend fun hotTopics(): List<HotTopic> {
        return parseHotTopics(client.get("/bbs/app/topic/categories"))
    }

    /**
     * 帖子热榜：官方没有全站文章热榜接口，这里取「板块热榜」里最热的若干个板块，
     * 并发拉取各板块的官方热帖榜（sort_filter=hot-rank，匿名可读），再交给 [rankHotPosts] 去重、综合排序。
     * 单个板块失败不影响其它板块；只有全部板块都失败时才抛出第一个异常，让页面进入可重试的错误态。
     */
    suspend fun hotPosts(limit: Int = HOT_POST_LIMIT): List<HotPost> {
        val topics = hotTopics().take(HOT_POST_SOURCE_TOPICS)
        if (topics.isEmpty()) return emptyList()
        val results = coroutineScope {
            topics.map { topic ->
                async {
                    runCatching {
                        HotPostSource(
                            topic = topic,
                            links = fetchTopicLinks(
                                topicId = topic.topic.topicId,
                                offset = 0,
                                limit = HOT_POSTS_PER_TOPIC,
                                sortFilter = "hot-rank",
                            ),
                        )
                    }
                }
            }.awaitAll()
        }
        val sources = results.mapNotNull { it.getOrNull() }
        if (sources.isEmpty()) {
            throw results.firstNotNullOfOrNull { it.exceptionOrNull() }
                ?: XhhException(XhhException.Kind.API, "热榜帖子加载失败，请稍后重试")
        }
        return rankHotPosts(sources, limit)
    }

    /** 搜索首页（热搜词 / 榜单），失败时静默返回空。 */
    suspend fun searchWelcome(): SearchWelcome {
        return runCatching { parseSearchWelcome(client.get("/bbs/app/api/search/welcome_page/v2")) }
            .getOrDefault(SearchWelcome())
    }

    /** 搜索输入联想词，失败或为空时静默返回空列表。 */
    suspend fun searchSuggestion(keyword: String): List<String> {
        if (keyword.isBlank()) return emptyList()
        return runCatching {
            parseSearchSuggestions(client.get("/bbs/app/api/search/suggestion/v2", mapOf("q" to keyword)))
        }.getOrDefault(emptyList())
    }

    /** 相似内容推荐（匿名可读，失败时静默返回空）。 */
    suspend fun relatedLinks(linkId: Long): List<LinkItem> {
        return runCatching {
            val result = client.get("/bbs/app/link/related/recommend_web", mapOf("link_id" to linkId))
            result.obj("related_links")?.arr("link_infos")?.objects().orEmpty()
                .map { parseLink(it) }
                .filter { it.linkId != 0L }
        }.getOrDefault(emptyList())
    }

    /** 收藏夹列表（需要登录）；带 enable_new_style_collect=1 才能拿到新版收藏夹结构。 */
    suspend fun favFolders(): List<FavFolder> {
        val result = client.get(
            "/bbs/app/profile/fav/folders",
            mapOf("enable_new_style_collect" to 1),
        )
        return parseFavFolders(result)
    }

    /**
     * 收藏夹列表 + 我的收藏总数（用于「我的」页展示真实收藏数量）。
     * /fav/folders 实际返回 { folders, cy_fav_num, game_list_fav_num, wiki_fav_num, user }，
     * 总数优先取顶层 cy_fav_num，缺失或为 0 时回退为各收藏夹数量之和。
     */
    suspend fun favFolderSummary(): FavFolderSummary {
        val result = client.get(
            "/bbs/app/profile/fav/folders",
            mapOf("enable_new_style_collect" to 1),
        )
        val folders = parseFavFolders(result)
        return FavFolderSummary(folders, resolveFavTotalCount(result, folders))
    }

    /**
     * 收藏夹内帖子（需要登录，folderId 为空表示全部收藏）。
     * 条目常嵌套在 item.link 中，统一交给 parseFavLinks 兼容解析；
     * 分页是否还有更多综合接口的 no_more / has_more 与本页条数判断。
     */
    suspend fun favFolderLinks(folderId: String, offset: Int, limit: Int = 20): Pair<List<LinkItem>, Boolean> {
        val params = mutableMapOf<String, Any?>(
            "enable_new_style_collect" to 1,
            "dw" to 604,
            "offset" to offset,
            "limit" to limit,
            "no_more" to "false",
        )
        if (folderId.isNotBlank()) params["folder_id"] = folderId
        val result = client.get("/bbs/app/profile/fav/folder/v2/links", params)
        val page = parseFavLinks(result)
        val hasMore = !page.noMore && page.links.isNotEmpty() && page.links.size >= limit
        return page.links to hasMore
    }

    /**
     * 新建 / 重命名收藏夹：POST /bbs/app/profile/fav/folder/add，body {name[, folder_id]}。
     * 接口无删除收藏夹能力；成功时返回解析到的收藏夹（可能缺少 id，调用方可按需刷新列表）。
     */
    suspend fun addFavFolder(name: String, folderId: String = ""): FavFolder? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw XhhException(XhhException.Kind.API, "请输入收藏夹名称")
        val body = mutableMapOf<String, Any?>("name" to trimmed)
        if (folderId.isNotBlank()) body["folder_id"] = folderId
        val result = client.post("/bbs/app/profile/fav/folder/add", body, offset = 0)
        val folderObj = result.obj("folder") ?: result
        return parseFavFolder(folderObj).takeIf { it.id.isNotBlank() || it.name.isNotBlank() }
    }

    // ---------------- 登录 ----------------

    /** 获取登录二维码（不要带 heybox_id）。 */
    suspend fun getQrCode(): QrCode {
        val result = client.get("/account/get_qrcode_url/", includeHeyboxId = false, rnd = false)
        val url = result.str("qr_url")
        if (url.isBlank()) throw XhhException(XhhException.Kind.API, "未获取到二维码地址，请稍后重试")
        val expire = result.int("expire", 120).let { if (it in 10..600) it else 120 }
        return QrCode(url, expire)
    }

    /** 轮询扫码状态；将 qr_url 中的查询串原样带到 /account/qr_state/。 */
    suspend fun pollQr(qrUrl: String): QrPollResult {
        val query = qrUrl.substringAfter('?', "").split('&').mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i) to part.substring(i + 1)
        }.toMap()
        return client.pollQrState(query)
    }

    /** 通过 Cookie 恢复登录态并刷新本地账号资料。 */
    suspend fun restoreLogin(): SessionProfile? {
        if (!session.hasCookie("user_pkey")) return null
        val result = runCatching { client.get("/account/restore_login") }.getOrNull() ?: return null
        return applyLoginResult(result)
    }

    private fun applyLoginResult(result: JsonObject): SessionProfile? {
        val detail = result.obj("account_detail") ?: return null
        val uid = detail.str("userid").ifBlank { detail.str("user_id") }
        if (uid.isBlank()) return null
        val name = detail.str("username")
        val avatar = cleanUrl(detail.str("avatar").ifBlank { detail.str("avartar") })
        return session.setProfile(SessionProfile(uid, name, avatar))
    }

    /**
     * 发送手机验证码：POST /account/get_login_code/，表单体 phone_num = RSA(区号+手机号)。
     * 成功返回倒计时秒数、是否未注册等提示信息。
     */
    suspend fun sendSmsCode(phone: String, areaCode: String = "+86"): SmsCodeResult {
        val encrypted = XhhRsa.encrypt(areaCode + phone)
            ?: throw XhhException(XhhException.Kind.API, "手机号加密失败，请重试")
        val resp = client.postForResponse(
            path = "/account/get_login_code/",
            body = mapOf("phone_num" to encrypted),
            includeHeyboxId = false,
        )
        if (resp.status == "ok") {
            val result = resp.result
            val remain = result?.int("remain_time", 60)?.takeIf { it in 1..600 } ?: 60
            return SmsCodeResult(
                remainSeconds = remain,
                notRegister = result?.bool("not_register") ?: false,
                code = result?.str("code").orEmpty(),
            )
        }
        // 该接口依赖官方风控令牌 x_xhh_tokenid（由网页风控 SDK 生成，无法在本地伪造）。
        // 第三方客户端拿不到有效令牌，服务端会直接返回 show_captcha，无法真正下发短信。
        if (resp.status == "show_captcha") {
            throw XhhException(
                XhhException.Kind.CAPTCHA,
                "验证码登录需要通过官方人机验证，本应用暂不支持，请改用扫码登录",
            )
        }
        throw XhhException(XhhException.Kind.API, resp.msg.ifBlank { "验证码发送失败，请稍后重试" })
    }

    /**
     * 手机验证码登录：POST /account/login_code/。
     * 与登录页 JS 保持一致（yt.$post(url, 查询参数, 表单体)）：
     * 查询串带 code，表单体带 phone_num = RSA(区号+手机号)。
     * 成功后把 pkey 写入 Cookie、保存账号资料，并返回最新资料。
     */
    suspend fun loginByCode(phone: String, code: String, areaCode: String = "+86"): SessionProfile {
        val encrypted = XhhRsa.encrypt(areaCode + phone)
            ?: throw XhhException(XhhException.Kind.API, "手机号加密失败，请重试")
        val resp = client.postForResponse(
            path = "/account/login_code/",
            query = mapOf("code" to code),
            body = mapOf("phone_num" to encrypted),
            includeHeyboxId = false,
        )
        if (resp.status != "ok") {
            val raw = resp.msg.ifBlank { resp.status }
            val message = when {
                resp.status == "need_google_check" -> "该账号已开启谷歌验证，暂不支持验证码登录，请改用扫码登录"
                resp.status == "relogin" || resp.status == "login" -> "登录状态已失效，请重试"
                resp.status == "show_captcha" -> "操作过于频繁，请稍后再试或改用扫码登录"
                raw.contains("INVALID_CODE", ignoreCase = true) -> "验证码错误或已过期"
                raw.contains("UNKNOWN_ERROR", ignoreCase = true) -> "登录失败，请稍后重试"
                else -> raw.ifBlank { "登录失败，请稍后重试" }
            }
            throw XhhException(
                if (resp.status == "show_captcha") XhhException.Kind.CAPTCHA else XhhException.Kind.API,
                message,
            )
        }
        val result = resp.result ?: throw XhhException(XhhException.Kind.API, "登录失败：服务器未返回数据")
        val pkey = result.str("pkey")
        if (pkey.isBlank()) throw XhhException(XhhException.Kind.API, "登录失败：未返回登录凭据")
        val profileObj = result.obj("profile")
        val detail = result.obj("account_detail") ?: result.obj("account")
        val uid = profileObj?.str("heybox_id").orEmpty()
            .ifBlank { detail?.str("userid").orEmpty() }
            .ifBlank { detail?.str("user_id").orEmpty() }
        if (uid.isBlank()) throw XhhException(XhhException.Kind.API, "登录失败：未获取到账号信息")
        // 与登录页 JS 的 eE() 取值顺序一致：昵称优先 profile.nickname，其次 account_detail.username
        val name = profileObj?.str("nickname").orEmpty()
            .ifBlank { detail?.str("username").orEmpty() }
            .ifBlank { profileObj?.str("username").orEmpty() }
        val avatar = cleanUrl(
            profileObj?.str("avatar").orEmpty()
                .ifBlank { detail?.str("avatar").orEmpty() }
                .ifBlank { detail?.str("avartar").orEmpty() }
                .ifBlank { profileObj?.str("avartar").orEmpty() },
        )
        // 与网页端保持一致：同时写入 pkey / user_pkey 与 heybox_id / user_heybox_id
        session.setCookie("pkey", pkey)
        session.setCookie("user_pkey", pkey)
        session.setCookie("heybox_id", uid)
        session.setCookie("user_heybox_id", uid)
        if (name.isNotBlank()) session.setCookie("nickname", name)
        if (avatar.isNotBlank()) session.setCookie("avatar", avatar)
        val profile = SessionProfile(uid, name, avatar)
        session.setProfile(profile)
        return profile
    }

    /** 下载图片原始字节（用于保存图片到相册等场景）。 */
    suspend fun downloadImage(url: String): ByteArray {
        if (url.isBlank()) throw XhhException(XhhException.Kind.API, "图片地址为空")
        return client.getBytes(url)
    }

    /** 退出登录：通知服务端并清理本地 Cookie 与资料。 */
    suspend fun logout() {
        runCatching { client.get("/account/logout") }
        session.logoutLocal()
    }

    /**
     * 「我的插眼」列表（需要登录）。
     * 插眼在服务端是一条 is_cy=1 的评论，列表走评论列表接口 only_cy=1；
     * 必须显式带 userid；用 lastval 游标分页（首页不传），返回的 lastval 为空表示没有更多。
     */
    suspend fun cyFavLinks(lastval: String = "", limit: Int = 20): CyFavPage {
        val params = mutableMapOf<String, Any?>(
            "only_cy" to 1,
            "filter_type" to 0,
            "enable_new_style_collect" to 1,
            // 实测必须显式带 userid（仅靠公共参数里的 heybox_id 会返回 invalid params）
            "userid" to session.heyboxId,
            "offset" to 0,
            "limit" to limit,
            "no_more" to "false",
        )
        if (lastval.isNotBlank()) params["lastval"] = lastval
        val root = client.getRoot("/bbs/app/profile/bbs/comment/list", params)
        return parseCyFavLinks(root)
    }

    // ---------------- 关注与用户动态 ----------------

    /** 关注列表（匿名可读，数据在响应顶层：follow_list / follow_cnt）。userId 为空表示当前登录用户。 */
    suspend fun followingList(userId: String): FollowingResult {
        val params: Map<String, Any?> = if (userId.isBlank()) emptyMap() else mapOf("userid" to userId)
        return parseFollowing(client.getRoot("/bbs/app/profile/following/list", params))
    }

    /** 粉丝列表（数据在响应顶层；实测必须带 userid）。userId 为空表示当前登录用户。 */
    suspend fun followersList(userId: String): FollowersResult {
        val params: Map<String, Any?> = if (userId.isBlank()) emptyMap() else mapOf("userid" to userId)
        return parseFollowers(client.getRoot("/bbs/app/profile/follower/list", params))
    }

    /**
     * 关注 / 取关用户：POST /bbs/app/profile/follow/user(/cancel)，offset 0。
     * 网页端传 following_id（可带 link_id），上游源码传 userid，这里两者都带上以兼容。
     */
    suspend fun setUserFollow(userId: String, follow: Boolean, linkId: Long? = null) {
        if (userId.isBlank()) throw XhhException(XhhException.Kind.API, "用户信息缺失，无法关注")
        val body = mutableMapOf<String, Any?>("userid" to userId, "following_id" to userId)
        if (linkId != null && linkId > 0L) body["link_id"] = linkId
        val path = if (follow) "/bbs/app/profile/follow/user" else "/bbs/app/profile/follow/user/cancel"
        client.post(path, body, offset = 0)
    }

    /** 消息中心列表（需要登录）：listType 0 评论回复 / 1 赞与收藏；follow 传 messageType=4，@我的传 messageType=16。 */
    suspend fun messages(
        offset: Int,
        listType: Int? = null,
        messageType: Int? = null,
        limit: Int = 20,
    ): MessagePage {
        val params = mutableMapOf<String, Any?>("offset" to offset, "limit" to limit)
        if (listType != null) params["list_type"] = listType
        if (messageType != null) params["message_type"] = messageType
        return parseMessagePage(client.get("/bbs/app/user/message", params), limit)
    }

    /** 用户动态 / 帖子（匿名可读）：lastval 为「秒.毫秒」游标，首页传空串。 */
    suspend fun userEvents(userId: String, lastval: String = ""): UserEventsPage {
        val result = client.get(
            "/bbs/app/profile/events",
            mapOf(
                "list_type" to "moment",
                "userid" to userId,
                "dw" to 628,
                "lastval" to lastval,
            ),
        )
        return parseUserEvents(result)
    }

    /**
     * 用户主页投稿 / 帖子列表（offset 分页，匿名可能触发验证码）：
     * 返回 (帖子列表, 是否还有更多)。结构与收藏夹帖子列表接近，统一交给 parseUserLinksPage 兼容解析。
     */
    suspend fun userLinks(userId: String, offset: Int = 0, limit: Int = 20): Pair<List<LinkItem>, Boolean> {
        val result = client.get(
            "/bbs/app/profile/user/link/list_v2",
            mapOf("userid" to userId, "offset" to offset, "limit" to limit),
        )
        return parseUserLinksPage(result, limit)
    }

    // ---------------- 写操作（需登录） ----------------

    /** 帖子点赞 / 取消（award_type：1 点赞，0 取消，显式非 toggle）。 */
    suspend fun awardLink(linkId: Long, like: Boolean) {
        client.post(
            "/bbs/app/profile/award/link",
            mapOf("link_id" to linkId, "award_type" to if (like) 1 else 0),
            offset = 0,
        )
    }

    /** 收藏 / 取消收藏（网页端实参：favour_type 1 收藏 / 2 取消，folder_id 留空为默认收藏夹）。 */
    suspend fun favourLink(linkId: Long, userId: String, favour: Boolean, folderId: String = "") {
        client.post(
            "/bbs/app/link/favour",
            mapOf(
                "favour_type" to if (favour) 1 else 2,
                "link_id" to linkId,
                "userid" to userId,
                "folder_id" to folderId,
            ),
            offset = 0,
        )
        Graph.notifyFavourChanged()
    }

    /**
     * 评论点赞 / 取消点赞（POST /bbs/app/comment/support）。
     * 网页端传 comment_id 与 support_type：1 点赞、2 取消；缺少 support_type 会被服务端拒绝。
     */
    suspend fun supportComment(commentId: Long, like: Boolean) {
        client.post(
            "/bbs/app/comment/support",
            buildCommentSupportForm(commentId, like),
            offset = 0,
        )
    }

    // ---------------- 发帖（需登录） ----------------

    /**
     * 上传单张图片到小黑盒图床（腾讯云 COS 四步流程）：
     * info/v2 申请对象 key → token/v2 换取 COS 临时密钥 → PUT 直传 COS → callback/v2 通知上传完成。
     * 返回最终可访问的图片 URL 与原始宽高。
     */
    suspend fun uploadImage(payload: ImagePayload): UploadedImage {
        if (payload.bytes.isEmpty()) throw XhhException(XhhException.Kind.API, "图片内容为空，请重新选择")

        // 1) 申请上传信息（对象 key / bucket / region / 访问域名 host）
        val fileInfo = buildJsonObject {
            put("name", payload.fileName)
            put("mimetype", payload.mime)
            put("fsize", payload.bytes.size)
            put("width", payload.width)
            put("height", payload.height)
        }
        val info = client.post(
            "/bbs/app/api/qcloud/cos/upload/info/v2",
            mapOf(
                "webVersion" to "3.0",
                "file_infos" to buildJsonArray { add(fileInfo) }.toString(),
                "scope" to "bbs",
                "need_cache" to "0",
            ),
            offset = 1,
        )
        val keys = info.arr("keys")?.strings().orEmpty().filter { it.isNotBlank() }
        val key = keys.firstOrNull()
        val region = info.str("region").trim()
        val bucket = info.str("bucket").trim()
        val host = info.str("host").trim()
        if (key.isNullOrBlank() || region.isBlank() || bucket.isBlank() || host.isBlank()) {
            throw XhhException(XhhException.Kind.API, "获取图片上传地址失败，请稍后重试")
        }

        // 2) 换取 COS 临时密钥
        val token = client.post(
            "/bbs/app/api/qcloud/cos/upload/token/v2",
            mapOf(
                "webVersion" to "3.0",
                "bucket" to bucket,
                "keys" to buildJsonArray { keys.forEach { add(it) } }.toString(),
                "mimetypes" to buildJsonArray { repeat(keys.size) { add(payload.mime) } }.toString(),
                "is_multipart_upload" to "0",
            ),
            offset = 1,
        )
        val credentials = token.obj("credentials")
            ?: throw XhhException(XhhException.Kind.API, "获取图片上传凭证失败，请稍后重试")
        val secretId = credentials.str("tmpSecretId")
        val secretKey = credentials.str("tmpSecretKey")
        val sessionToken = credentials.str("sessionToken")
        if (secretId.isBlank() || secretKey.isBlank()) {
            throw XhhException(XhhException.Kind.API, "获取图片上传凭证失败，请稍后重试")
        }

        // 3) 签名并 PUT 原始字节到 COS（只签 host 头）
        val now = System.currentTimeMillis() / 1000
        val startTime = token.long("startTime").takeIf { it > 0L } ?: now
        val expiredTime = token.long("expiredTime").takeIf { it > startTime } ?: (now + 600)
        val signTime = "$startTime;$expiredTime"
        val cosHost = "$bucket.cos.$region.myqcloud.com"
        val authorization = XhhCosSigner.authorization(
            secretId = secretId,
            secretKey = secretKey,
            method = "PUT",
            pathname = key,
            host = cosHost,
            signTime = signTime,
        )
        val code = client.putBytes(
            url = "https://$cosHost$key",
            body = payload.bytes,
            contentType = payload.mime,
            headers = mapOf(
                "Authorization" to authorization,
                "x-cos-security-token" to sessionToken,
            ),
        )
        if (code !in 200..299) throw XhhException(XhhException.Kind.API, "图片上传失败（HTTP $code），请重试")

        // 4) 通知服务端上传完成；callback 失败不阻断（COS 直链仍可访问）
        val callback = runCatching {
            client.post(
                "/bbs/app/api/qcloud/cos/upload/callback/v2",
                mapOf(
                    "webVersion" to "3.0",
                    "keys" to buildJsonArray { keys.forEach { add(it) } }.toString(),
                    "is_finished" to "true",
                ),
                offset = 1,
            )
        }.getOrNull()
        val preview = cleanUrl(callback?.arr("preview_urls")?.strings()?.firstOrNull().orEmpty())
        val fallbackUrl = if (host.startsWith("http://") || host.startsWith("https://")) "$host$key" else "https://$host$key"
        return UploadedImage(preview.ifBlank { fallbackUrl }, payload.width, payload.height)
    }

    /**
     * 发布 / 保存草稿 / 编辑图文帖（link_tag=27）：POST /bbs/app/api/link/post
     * （表单体，hkey offset=1，网页写接口必须带 v16 _rnd 签名 rnd=true，否则服务端返回「缺失参数」）。
     * editLinkId 非空时走编辑模式（表单追加 edit=1 与 link_id）；draft=true 只保存草稿（draft=1），否则正式发布（不带 draft）。
     * 正式发布校验：标题必填且 ≤30 字、正文与图片不同时为空、至少一个社区、转载来源必填、话题标签 ≤5；
     * 保存草稿放宽为：仅校验标题长度上限，且正文与图片不能同时为空（服务端要求「正文内容不能为空」，空白草稿无法保存）。
     * 成功后返回帖子 link_id；编辑/提交草稿未返回新 ID 时回退为 editLinkId。失败按业务状态映射为 [XhhException]。
     */
    suspend fun publishLinkPost(
        title: String,
        content: String,
        images: List<UploadedImage>,
        topicIds: List<Long>,
        editLinkId: Long? = null,
        settings: LinkPostSettings = LinkPostSettings(),
        draft: Boolean = false,
    ): Long {
        val editing = editLinkId != null && editLinkId > 0L
        val action = when {
            draft -> "保存草稿"
            editing -> "保存"
            else -> "发布"
        }
        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        if (trimmedTitle.length > 30) throw XhhException(XhhException.Kind.API, "标题最多 30 个字")
        if (draft) {
            if (trimmedContent.isEmpty() && images.isEmpty()) {
                throw XhhException(XhhException.Kind.API, "正文内容不能为空，无法保存空白草稿")
            }
        } else {
            if (trimmedTitle.isEmpty()) throw XhhException(XhhException.Kind.API, "请填写标题")
            if (trimmedContent.isEmpty() && images.isEmpty()) {
                throw XhhException(XhhException.Kind.API, "正文和图片不能同时为空")
            }
            if (topicIds.isEmpty()) throw XhhException(XhhException.Kind.API, "请至少选择一个社区")
            if (settings.original == 0) {
                if (settings.transInSite) {
                    if (settings.intrasiteSourceLinkId.isBlank()) {
                        throw XhhException(XhhException.Kind.API, "请输入正确的站内内容链接")
                    }
                } else if (settings.source.isBlank()) {
                    throw XhhException(XhhException.Kind.API, "请输入转载来源")
                }
            }
        }
        val cleanedHashtags = settings.hashtags.map { it.trim().trimStart('#').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (cleanedHashtags.size > 5) throw XhhException(XhhException.Kind.API, "最多选择 5 个话题")
        val cleanSettings = settings.copy(
            hashtags = cleanedHashtags,
            declaration = settings.declaration.coerceIn(0, 2),
            viewLimit = settings.viewLimit.coerceIn(1, 3),
        )

        val resp = client.postForResponse(
            path = "/bbs/app/api/link/post",
            body = buildLinkPostForm(
                title = trimmedTitle,
                content = trimmedContent,
                images = images,
                topicIds = topicIds,
                editLinkId = editLinkId.takeIf { editing },
                settings = cleanSettings,
                draft = draft,
            ),
            offset = 1,
            rnd = true,
        )
        when (resp.status) {
            "ok" -> Unit
            "login", "lack_token" -> throw XhhException(XhhException.Kind.LOGIN_REQUIRED, "请先登录小黑盒账号")
            "show_captcha" -> throw XhhException(XhhException.Kind.CAPTCHA, "操作过于频繁，需要完成验证后才能$action")
            else -> throw XhhException(
                XhhException.Kind.API,
                resp.msg.ifBlank { "${action}失败，请稍后重试（${resp.status.ifBlank { "unknown" }}）" },
            )
        }
        val returned = resp.root.long("link_id").takeIf { it != 0L }
            ?: resp.result?.long("link_id")?.takeIf { it != 0L }
            ?: resp.result?.obj("link")?.long("link_id")?.takeIf { it != 0L }
            ?: 0L
        val linkId = returned.takeIf { it != 0L } ?: (if (editing) editLinkId!! else 0L)
        if (linkId == 0L) {
            throw XhhException(XhhException.Kind.API, resp.msg.ifBlank { "${action}成功但未返回帖子 ID，请到社区确认" })
        }
        return linkId
    }

    /**
     * 发帖页搜索：同一接口（topic_selection/search）的 search_result 混排社区与话题标签，
     * 按 search_type 拆分为社区（Topic）与话题标签（EditorHashtag）；需要登录，失败时静默返回空。
     */
    suspend fun searchEditor(keyword: String): EditorSearchResult {
        return runCatching {
            val result = client.get(
                "/bbs/app/api/post_editor/topic_selection/search",
                mapOf("q" to keyword, "only_hashtag" to 0, "limit" to 20),
            )
            EditorSearchResult(parseEditorTopics(result), parseEditorHashtags(result))
        }.getOrDefault(EditorSearchResult())
    }

    /** 发帖页推荐（topic_selection/index）：社区 + 话题标签（hashtag_list）；失败时静默返回空。 */
    suspend fun editorSuggestions(): EditorSearchResult {
        return runCatching {
            val result = client.get("/bbs/app/api/post_editor/topic_selection/index")
            EditorSearchResult(parseEditorTopics(result), parseEditorHashtags(result))
        }.getOrDefault(EditorSearchResult())
    }

    /** 发帖页社区搜索（兼容旧调用）。 */
    suspend fun searchEditorTopics(keyword: String): List<Topic> = searchEditor(keyword).topics

    /** 发帖页推荐社区（兼容旧调用）。 */
    suspend fun editorTopics(): List<Topic> = editorSuggestions().topics

    /** 发帖页话题标签搜索。 */
    suspend fun searchEditorHashtags(keyword: String): List<EditorHashtag> = searchEditor(keyword).hashtags

    /** 发帖页推荐话题标签（topic_selection/index 的 hashtag_list）。 */
    suspend fun editorHashtags(): List<EditorHashtag> = editorSuggestions().hashtags

    /**
     * 登录后发帖设置能力：GET /bbs/app/api/topic/index?is_post=1&post_tab=1&is_new_style=1&type=list&link_id=...
     * 匿名或接口变更时 extra_declaration_choice / 创作计划 / allow_schedule 缺失，按空/不可用处理。
     */
    suspend fun publishOptions(linkId: Long = 0L): PublishOptions {
        return runCatching {
            val result = client.get(
                "/bbs/app/api/topic/index",
                linkedMapOf(
                    "is_post" to 1,
                    "post_tab" to 1,
                    "is_new_style" to 1,
                    "type" to "list",
                    "link_id" to linkId,
                ),
            )
            parsePublishOptions(result)
        }.getOrDefault(PublishOptions())
    }

    /** 草稿箱列表（需要登录）：offset 为已加载条数（按 limit 递增），配合 result.total_page 分页。 */
    suspend fun drafts(offset: Int = 0, limit: Int = 40): DraftsPage {
        val result = client.get(
            "/bbs/app/link/drafts",
            linkedMapOf("offset" to offset, "limit" to limit, "no_more" to "false"),
        )
        return parseDrafts(result, offset, limit)
    }

    /** 删除草稿：与网页草稿箱一致调用 GET /bbs/app/link/change/status?status=0&link_id=...；失败时兜底旧删除接口。 */
    suspend fun deleteDraft(linkId: Long) {
        try {
            client.get(
                "/bbs/app/link/change/status",
                linkedMapOf("status" to 0, "link_id" to linkId),
            )
        } catch (e: XhhException) {
            if (e.kind == XhhException.Kind.LOGIN_REQUIRED || e.kind == XhhException.Kind.CAPTCHA) throw e
            client.post("/bbs/app/link/delete", linkedMapOf("link_id" to linkId), offset = 0)
        }
    }

    /** 表情列表（匿名可读），解析为分组列表；调用方通常经 [EmojiCatalog.lookup] 取查表。 */
    suspend fun emojiGroups(): List<XhhEmojiGroup> {
        return parseEmojiGroups(client.get("/bbs/app/api/emojis/list"))
    }

    /**
     * 发表评论 / 回复（顶级评论 reply_id 与 root_id 传 -1；评论创建使用 _rnd 签名与 offset=1）。
     * 无图时不传 imgs（传 "[]" 会被服务端以「错误的图片链接」拒绝）；有图时多张用 ";" 连接。
     */
    suspend fun createComment(
        linkId: Long,
        text: String,
        replyId: Long = -1L,
        rootId: Long = -1L,
        isCy: Int = 0,
        imgs: List<String> = emptyList(),
    ) {
        val resp = client.postForResponse(
            path = "/bbs/app/comment/create",
            body = buildCommentCreateForm(
                linkId = linkId,
                text = text,
                replyId = replyId,
                rootId = rootId,
                isCy = isCy,
                imgs = imgs,
            ),
            offset = 1,
            rnd = true,
        )
        when (resp.status) {
            "ok" -> Unit
            "login", "lack_token" -> throw XhhException(XhhException.Kind.LOGIN_REQUIRED, "请先登录小黑盒账号")
            // 已登录用户发评论命中风控：这是人机验证，不是未登录，不要误导用户去重新登录
            "show_captcha" -> throw XhhException(XhhException.Kind.CAPTCHA, "发表评论需要完成人机验证，请稍后再试")
            else -> throw XhhException(
                XhhException.Kind.API,
                resp.msg.ifBlank { "发表评论失败，请稍后重试（${resp.status.ifBlank { "unknown" }}）" },
            )
        }
    }

    // ---------------- 举报 / 作者信息 / 拉黑 ----------------

    /** 举报原因列表：objectType 为 "link"（帖子）或 "comment"（评论）；评论举报网页端 link_id 传空串。 */
    suspend fun forbidReasons(objectType: String, linkId: Long? = null): List<String> {
        val params = linkedMapOf<String, Any?>(
            "type" to "report",
            "object_type" to objectType,
        )
        params["link_id"] = if (objectType == "link") (linkId ?: 0L) else ""
        return parseReportReasons(client.get("/bbs/app/api/get/forbid_reason", params))
    }

    /** 帖子 / 评论作者信息（含是否已拉黑）；linkId 与 commentId 二选一。 */
    suspend fun authorInfo(linkId: Long? = null, commentId: Long? = null): AuthorInfo {
        val params = linkedMapOf<String, Any?>()
        if (linkId != null && linkId > 0L) params["link_id"] = linkId
        if (commentId != null && commentId > 0L) params["comment_id"] = commentId
        return parseAuthorInfo(client.get("/bbs/app/link/author_info", params))
    }

    /** 举报帖子。 */
    suspend fun reportLink(linkId: Long, reason: String, desc: String = "") {
        client.post(
            "/bbs/app/link/report",
            buildReportForm("link", reason, desc, linkId = linkId),
            offset = 0,
        )
    }

    /** 举报评论。 */
    suspend fun reportComment(commentId: Long, reason: String, desc: String = "") {
        client.post(
            "/bbs/app/comment/report",
            buildReportForm("comment", reason, desc, commentId = commentId),
            offset = 0,
        )
    }

    /** 拉黑用户（relation_type = -1）。 */
    suspend fun blockUser(userId: String) {
        client.post(
            "/bbs/app/profile/build/relation",
            linkedMapOf("relation_type" to -1, "userid" to userId),
            offset = 0,
        )
    }

    // ---------------- @ 用户 ----------------

    /** @用户候选搜索；关键词空白时直接返回空列表，接口失败不打断输入。 */
    suspend fun atSearch(keyword: String): List<UserBrief> {
        val q = keyword.trim()
        if (q.isEmpty()) return emptyList()
        return runCatching {
            parseAtUsers(client.get("/bbs/app/api/at/search", linkedMapOf("q" to q)))
        }.getOrDefault(emptyList())
    }

    // ---------------- 云浏览历史 ----------------

    /** 云端浏览历史（按类型 all / link / game / wiki_article 分页）。 */
    suspend fun visitHistory(type: String, offset: Int, limit: Int = 30): VisitHistoryPage {
        val params = linkedMapOf<String, Any?>(
            "dw" to 604,
            "type" to type,
            "offset" to offset,
            "limit" to limit,
        )
        return parseVisitHistory(client.get("/bbs/app/profile/history/visit", params), limit)
    }

    // ---------------- 官方消息 ----------------

    /** 官方消息列表（匿名可读，lastval 传上一页最后一条 timestamp）。 */
    suspend fun officialMessages(offset: Int = 0, lastval: String = "", limit: Int = 20): OfficialMessagePage {
        val params = linkedMapOf<String, Any?>(
            "offset" to offset,
            "limit" to limit,
            "lastval" to lastval,
        )
        return parseOfficialMessages(client.get("/bbs/notify/official_msg_v2/list", params), limit)
    }

    // ---------------- 游戏详情 ----------------

    /** 游戏详情；gameType 为 pc / console / mobile，默认 pc。 */
    suspend fun gameDetail(appId: Long, gameType: String = "pc"): GameDetail {
        val path = when (gameType.lowercase()) {
            "console" -> "/game/console/get_game_detail/"
            "mobile" -> "/game/mobile/get_game_detail/"
            else -> "/game/get_game_detail/"
        }
        return parseGameDetail(client.get(path, linkedMapOf("appid" to appId)))
    }

    /** 关注 / 取消关注游戏（需登录）。 */
    suspend fun followGame(steamAppId: Long, follow: Boolean) {
        val path = if (follow) "/account/follow_game/" else "/account/unfollow_game/"
        client.post(
            path,
            linkedMapOf("steam_appid" to steamAppId.toString(), "source" to "link"),
            offset = 0,
        )
    }

    // ---------------- 游戏库 ----------------

    /** 我拥有的游戏（/game/owned_game/game_list，需登录且账号绑定 Steam；offset / limit 分页，每页最多 40 条）。 */
    suspend fun ownedGames(offset: Int = 0, limit: Int = 40): GameLibraryPage {
        val params = linkedMapOf<String, Any?>(
            "game_type" to "steam",
            "offset" to offset,
            "limit" to limit,
        )
        return parseGameLibrary(client.get("/game/owned_game/game_list", params), limit)
    }

    /** 游戏库热门游戏（/game/owned_game/hot_list，匿名可读；offset / limit 分页）。 */
    suspend fun hotGames(offset: Int = 0, limit: Int = 40): GameLibraryPage {
        val params = linkedMapOf<String, Any?>(
            "game_type" to "steam",
            "offset" to offset,
            "limit" to limit,
        )
        return parseGameLibrary(client.get("/game/owned_game/hot_list", params), limit)
    }

    /** 搜索游戏（综合搜索 search_type=game，匿名可读；offset / limit 分页，每页最多 20 条）。 */
    suspend fun searchGames(keyword: String, offset: Int = 0, limit: Int = 20): GameLibraryPage {
        val params = linkedMapOf<String, Any?>(
            "q" to keyword,
            "search_type" to "game",
            "offset" to offset,
            "limit" to limit,
            "dw" to 604,
            "is_pull_down" to 0,
        )
        return parseGameSearch(client.get("/bbs/app/api/general/search/v1", params), limit)
    }
}

/** 构造发表评论表单：无图时完全省略 imgs 字段；多图 URL 以 ";" 连接。 */
internal fun buildCommentCreateForm(
    linkId: Long,
    text: String,
    replyId: Long = -1L,
    rootId: Long = -1L,
    isCy: Int = 0,
    imgs: List<String> = emptyList(),
): Map<String, Any?> {
    val form = linkedMapOf<String, Any?>(
        "is_cy" to isCy,
        "link_id" to linkId,
        "reply_id" to replyId,
        "root_id" to rootId,
        "text" to text,
    )
    val urls = imgs.map { it.trim() }.filter { it.isNotEmpty() }
    if (urls.isNotEmpty()) form["imgs"] = urls.joinToString(";")
    return form
}

/** 构造评论点赞表单：comment_id + support_type（1 点赞 / 2 取消），与网页端一致。 */
internal fun buildCommentSupportForm(commentId: Long, like: Boolean): Map<String, Any?> {
    val form = linkedMapOf<String, Any?>("comment_id" to commentId)
    form["support_type"] = if (like) 1 else 2
    return form
}
