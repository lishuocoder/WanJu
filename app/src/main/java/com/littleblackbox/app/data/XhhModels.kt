package com.littleblackbox.app.data

/** 用户勋章/成就。 */
data class Medal(val name: String, val imgUrl: String, val desc: String = "")

/** 轻量用户信息（帖子作者、评论作者、搜索结果）。 */
data class UserBrief(
    val userId: String,
    val username: String,
    val avatar: String,
    val level: Int = 0,
    val medalUrl: String = "",
) {
    val displayName: String get() = username.ifBlank { if (userId.isBlank()) "盒友" else "盒友 $userId" }
}

/** 社区（话题）。[picUrl] 为横幅图（部分社区是纯色纹理底图，不是图标），图标展示统一用 [iconUrl]。 */
data class Topic(
    val topicId: Long,
    val name: String,
    val picUrl: String = "",
    /** 方形小图标：优先 small_pic_url，缺失时回退 pic_url，避免把横幅纹理当图标显示成空白色块。 */
    val iconUrl: String = "",
    /** 关联游戏 appid（社区对应某款游戏时接口会返回 app_id / game.app_id），0 表示无关联游戏。 */
    val gameAppId: Long = 0L,
    /** 关联游戏平台（pc / console / mobile），用于选择游戏详情接口。 */
    val gameType: String = "",
)

/**
 * 关联话题（hashtag）：发帖页可搜索/选择的话题标签（topic_selection/search 的 search_type=hashtag
 * 与 topic_selection/index 的 hashtag_list）。官网规则：单帖最多 5 个，活动话题最多 1 个。
 */
data class EditorHashtag(
    val name: String,
    val id: Long = 0L,
    val description: String = "",
    val isActivity: Boolean = false,
    val subTitle: String = "",
) {
    /** 列表副标题：活动话题显示「活动」，其余取讨论/参与人数描述。 */
    val subtitle: String get() = when {
        subTitle.isNotBlank() -> subTitle
        isActivity -> "活动"
        else -> description
    }
}

/** 发帖页一次搜索/推荐的社区与话题标签结果（同一接口返回，混合 search_result 按 search_type 拆分）。 */
data class EditorSearchResult(val topics: List<Topic> = emptyList(), val hashtags: List<EditorHashtag> = emptyList())

/** 发帖「其他声明」选项（topic/index 的 extra_declaration_choice：key 为整数，name 为文案）。 */
data class ExtraDeclarationOption(val key: Int, val name: String)

/** 发帖「创作计划」选项（topic/index 的 post_pic_link_plan：key 为计划标识，name 为名称）。 */
data class CreationPlanOption(val key: String, val name: String)

/**
 * 登录后发帖设置能力（/bbs/app/api/topic/index?is_post=1 随账号返回）：
 * 缺失字段按不可用/空处理，避免匿名或接口变更导致发帖页异常。
 */
data class PublishOptions(
    val extraDeclarations: List<ExtraDeclarationOption> = emptyList(),
    val plans: List<CreationPlanOption> = emptyList(),
    val planApply: Boolean = false,
    val allowSchedule: Boolean = false,
)

/** 草稿箱条目（/bbs/app/link/drafts 的 result.links[]）。 */
data class DraftItem(
    val linkId: Long,
    val title: String = "",
    val description: String = "",
    val thumbs: List<String> = emptyList(),
    val linkTag: Int = 0,
    val hasVideo: Boolean = false,
    val modifyAt: Long = 0L,
) {
    /** 草稿列表展示标题：标题为空回退摘要，再为空显示「未填写内容」。 */
    val displayTitle: String get() = title.ifBlank { description.ifBlank { "未填写内容" } }

    /** 图文/动态草稿（link_tag 26/27/28，或带视频）与文章草稿的展示区分。 */
    val isImageText: Boolean get() = hasVideo || linkTag in setOf(26, 27, 28)
}

/** 草稿箱一页。 */
data class DraftsPage(val drafts: List<DraftItem> = emptyList(), val hasMore: Boolean = false)

/** 帖子 / 动态卡片。 */
data class LinkItem(
    val linkId: Long,
    val title: String = "",
    val description: String = "",
    val rawText: String = "",
    val linkTag: Int = 0,
    val user: UserBrief = UserBrief("", "", ""),
    val topics: List<Topic> = emptyList(),
    val hashtags: List<String> = emptyList(),
    val imgs: List<String> = emptyList(),
    val videoUrl: String = "",
    val videoThumb: String = "",
    val hasVideo: Boolean = false,
    val commentNum: Int = 0,
    val awardNum: Int = 0,
    val downNum: Int = 0,
    val forwardNum: Int = 0,
    val createAt: Long = 0L,
    val timeDesc: String = "",
    val ipLocation: String = "",
    val isAward: Boolean = false,
    val favourCount: Int = 0,
    val isFavour: Boolean = false,
    val followStatus: Int = 0,
    val shareUrl: String = "",
    val postTag: String = "",
) {
    val kindLabel: String
        get() = when {
            // link_tag=1 不一定是视频：接口给部分图文 / 网页来源帖子也返回 1，只有 hasVideo 才显示「视频」
            hasVideo -> "视频"
            linkTag == 11 -> "文章"
            linkTag == 27 || linkTag == 1 -> "图文"
            linkTag == 28 -> "动态"
            else -> ""
        }

    val cover: String get() = videoThumb.ifBlank { imgs.firstOrNull().orEmpty() }
}

/** 评论（楼层主评论或楼中楼回复）。 */
data class Comment(
    val id: Long,
    val user: UserBrief,
    val text: String,
    val imgs: List<String> = emptyList(),
    val up: Int = 0,
    val supported: Boolean = false,
    val createAt: Long = 0L,
    val timeDesc: String = "",
    val ipLocation: String = "",
    val isLinkOwner: Boolean = false,
    val isTop: Boolean = false,
    val childNum: Int = 0,
    val hasMore: Boolean = false,
    val replyToName: String = "",
    val replyId: Long = 0L,
)

/** 一个楼层：主评论 + 预览回复。 */
data class CommentFloor(val root: Comment, val replies: List<Comment>)

/** 帖子详情。 */
data class PostDetail(
    val link: LinkItem,
    val floors: List<CommentFloor> = emptyList(),
    val hasMoreFloors: Boolean = false,
    val totalFloorNum: Int = 0,
)

/** 用户主页资料。 */
data class UserProfile(
    val userId: String,
    val username: String,
    val avatar: String,
    val signature: String = "",
    val ipLocation: String = "",
    val level: Int = 0,
    val medals: List<Medal> = emptyList(),
    val followNum: Int = 0,
    val fanNum: Int = 0,
    val postLinkNum: Int = 0,
    val awdNum: Int = 0,
    /** 被收藏数（别人收藏了你的帖子），不是「我的收藏」数量；我的收藏数由收藏夹接口统计（[FavFolderSummary]）。 */
    val favNum: Int = 0,
    val friendNum: Int = 0,
    val followStatus: Int = 0,
)

/** 社区分类分组。 */
data class TopicCategory(val key: String, val name: String, val topics: List<Topic>)

sealed interface SearchItem {
    data class LinkResult(val link: LinkItem) : SearchItem
    data class UserResult(val user: UserBrief, val fansText: String = "", val signature: String = "") : SearchItem
    data class TextResult(val text: String, val summary: String = "") : SearchItem
}

data class SearchPage(val items: List<SearchItem>, val hasMore: Boolean)

/** 帖子正文块：普通段落 / 标题（h1~h6）/ 引用（blockquote）/ 内嵌图片（附图片说明与原始宽高）。 */
sealed interface PostBlock {
    val text: String

    data class Paragraph(override val text: String, val bold: Boolean = false) : PostBlock
    data class Heading(override val text: String, val level: Int = 3) : PostBlock
    data class Quote(override val text: String) : PostBlock

    /** 正文中按原始位置穿插的图片；[caption] 取自 data-description / alt，[text] 与说明保持一致。 */
    data class Image(
        val url: String,
        val caption: String = "",
        val width: Int = 0,
        val height: Int = 0,
    ) : PostBlock {
        override val text: String get() = caption
    }

    /**
     * 正文里插入的游戏卡片：小黑盒网页端文章中的游戏卡片在正文块里是 `type = game_card` + `appid`，
     * 或在 HTML 里是带 `data-type="game_card"` / `mention-game` 标记的 `<img>`。
     * 名称、封面、价格等在展示时按 [appId] 补全，点开直达游戏详情页。
     */
    data class GameCard(
        val appId: Long,
        val gameType: String = "pc",
        val name: String = "",
        val image: String = "",
    ) : PostBlock {
        override val text: String get() = name
    }
}

/** 帖子正文（由 text 字段解析出的段落、图片与保留 HTML 结构的正文块）。 */
data class PostBody(
    val paragraphs: List<String>,
    val images: List<String>,
    val blocks: List<PostBlock> = emptyList(),
)

/** 扫码登录二维码。 */
data class QrCode(val qrUrl: String, val expireSeconds: Int)

/** 发送短信验证码结果。 */
data class SmsCodeResult(
    val remainSeconds: Int = 60,
    val notRegister: Boolean = false,
    val code: String = "",
)

/** 关注列表中的用户。 */
data class FollowUser(
    val user: UserBrief,
    val followAt: Long = 0L,
    val lastEventAt: Long = 0L,
)

/** 关注列表结果：关注的人 + 关注总数。 */
data class FollowingResult(val users: List<FollowUser>, val followNum: Int = 0)

/** 粉丝列表结果（结构与关注列表一致，复用 [FollowUser]）：粉丝 + 粉丝总数。 */
data class FollowersResult(val users: List<FollowUser>, val fanNum: Int = 0)

/** 用户动态（帖子）一页。 */
data class UserEventsPage(val links: List<LinkItem>, val lastval: String = "")

/** 扫码状态轮询结果。 */
data class QrPollResult(val error: String, val errorMsg: String, val loggedIn: Boolean)

/** 收藏夹。 */
data class FavFolder(val id: String, val name: String, val count: Int = 0)

/**
 * 收藏夹列表与「我的收藏」总数：
 * totalCount 优先取收藏夹列表接口顶层的显式总数字段，接口没给时按各收藏夹的帖子数求和
 * （求和时跳过「全部」类的伪收藏夹，避免与具体收藏夹重复计数）。
 */
data class FavFolderSummary(val folders: List<FavFolder> = emptyList(), val totalCount: Int = 0)

/** 收藏夹列表项（供「我的收藏」选择）。 */
data class FavFolderLink(val link: LinkItem)

/** 「插眼」过的帖子一条：[link] 为被插眼的帖子，[text] 为插眼留言（可为空），[cyAt] 为插眼时间（秒）。 */
data class CyFavItem(
    val link: LinkItem,
    val text: String = "",
    val cyAt: Long = 0L,
)

/** 插眼列表一页：items 为解析后的条目，lastval 为下一页游标（空表示没有更多）。 */
data class CyFavPage(val items: List<CyFavItem>, val lastval: String = "")

/** 收藏夹内帖子一页：links 为解析后的帖子，noMore 表示接口明确告知没有更多。 */
data class FavLinksPage(val links: List<LinkItem>, val noMore: Boolean = false)

/** 登录会话资料。 */
data class SessionProfile(val userId: String, val username: String, val avatar: String)

/** 热榜话题（带热度值）。 */
data class HotTopic(
    val topic: Topic,
    val hotValue: Long = 0L,
    val desc: String = "",
    val level: Int = 0,
)

/** 楼中楼（子评论）一页。 */
data class SubCommentsPage(
    val comments: List<Comment> = emptyList(),
    val hasMore: Boolean = false,
    val lastval: String = "",
)

/** 帖子编辑回填数据（含话题标签与发布设置项；草稿继续编辑同样走该接口）。 */
data class EditInfo(
    val title: String = "",
    val content: String = "",
    val images: List<UploadedImage> = emptyList(),
    val topics: List<Topic> = emptyList(),
    val linkTag: Int = 27,
    val hashtags: List<String> = emptyList(),
    /** 1 原创 / 0 转载。 */
    val original: Int = 1,
    /** 转载权限（原创：0 未选择 / 1 未经授权禁止转载或摘编 / 2 转载请注明作者及出处）；转载声明（转载：0 未选择 / 1 已授权 / 2 未授权）。 */
    val declaration: Int = 0,
    val source: String = "",
    val transInSite: Boolean = false,
    val intrasiteSourceLinkId: String = "",
    val extraDeclaration: Int? = null,
    val viewLimit: Int = 1,
    val postType: Int = 1,
    val planKey: String = "",
    val scheduleTs: Long = 0L,
)

/** 消息中心条目（回复 / 点赞与收藏 / 关注 / @我的）。 */
data class MessageItem(
    val messageId: String = "",
    val user: UserBrief = UserBrief("", "", ""),
    val targetName: String = "",
    val text: String = "",
    val quote: String = "",
    val linkId: Long = 0L,
    val linkTitle: String = "",
    val linkDesc: String = "",
    val linkImg: String = "",
    val timestamp: Long = 0L,
    val timeDesc: String = "",
    val messageType: Int = 0,
    val rootCommentId: Long = 0L,
    val commentId: Long = 0L,
)

data class MessagePage(val messages: List<MessageItem> = emptyList(), val hasMore: Boolean = false)

/** 搜索发现词条（/bbs/app/api/search/found）：name 为搜索词，工具类条目带图标。 */
data class SearchFoundWord(val name: String, val iconUrl: String = "", val itemType: String = "")

/**
 * 搜索热榜 / 搜索欢迎页里的单个条目（/bbs/app/api/search/welcome_page/v2 的 Lists[].items[]）：
 * 真实接口每个条目都带缩略图（普通 URL，或 {"light","dark"} 的 JSON 字符串）、右侧标签（热门 / 史低 / 新史低）、
 * 序号颜色与跳转信息，这里全部解析出来供搜索页热榜展示。
 */
data class SearchFoundItem(
    val text: String,
    val image: String = "",
    val imageDark: String = "",
    /** 接口 image.style == 1：方形图标类条目（小程序等）。 */
    val icon: Boolean = false,
    val desc: String = "",
    val tag: String = "",
    val tagStartColor: String = "",
    val tagEndColor: String = "",
    val indexStartColor: String = "",
    val indexEndColor: String = "",
    val reportType: String = "",
    val reportId: Long = 0L,
)

/** 搜索热榜分组（黑盒热榜 / 热门游戏 / 黑盒热议 / 小程序）；items 为纯文字列表，foundItems 为带图文的完整条目。 */
data class SearchWelcomeList(
    val title: String,
    val items: List<String> = emptyList(),
    val tabType: String = "",
    val isHot: Boolean = false,
    val foundItems: List<SearchFoundItem> = emptyList(),
)

/** 搜索首页热搜。 */
data class SearchWelcome(
    val defaultQuery: String = "",
    val hotWords: List<String> = emptyList(),
    val lists: List<SearchWelcomeList> = emptyList(),
)

/** 作者卡片信息（/bbs/app/link/author_info 的 result.author_info）。 */
data class AuthorInfo(
    val user: UserBrief = UserBrief("", "", ""),
    val blocking: Boolean = false,
    val signature: String = "",
    val followStatus: Int = 0,
)

/** 云端浏览历史条目：type 取 link（内容）/ game（游戏）/ wiki_article（数据库）。 */
data class VisitHistoryItem(
    val type: String = "",
    val timestamp: Long = 0L,
    val title: String = "",
    val image: String = "",
    val extraTag: String = "",
    val linkId: Long = 0L,
    val steamAppId: Long = 0L,
    val gameType: String = "",
) {
    /** 列表项唯一键：同一条目可能被多次浏览，按时间戳区分。 */
    val rowKey: String get() = "${type}_${linkId}_${steamAppId}_${timestamp}_${title.hashCode()}"
}

/** 云端浏览历史一页（/bbs/app/profile/history/visit）。 */
data class VisitHistoryPage(val items: List<VisitHistoryItem> = emptyList(), val hasMore: Boolean = false)

/** 官方消息条目（/bbs/notify/official_msg_v2/list 的 result.messages[]）。 */
data class OfficialMessage(
    val timestamp: Long = 0L,
    val title: String = "",
    val text: String = "",
    val thumb: String = "",
    /** thumb_size == 2：大图模式（图片在上、文字在下）。 */
    val largeThumb: Boolean = false,
    val senderName: String = "",
    val senderAvatar: String = "",
    val protocol: String = "",
)

/** 官方消息一页：entryName 为分组名（如「官方消息」），hasMore 依据本页条数判断。 */
data class OfficialMessagePage(
    val entryName: String = "",
    val messages: List<OfficialMessage> = emptyList(),
    val hasMore: Boolean = false,
)

/** 官方消息 protocol（heybox://{...}）中可解析出的跳转目标。 */
data class OfficialTarget(val linkId: Long? = null, val userId: String? = null, val url: String? = null)

/** 游戏详情页媒体项（截图或视频封面）。 */
data class GameMedia(val url: String, val thumbnail: String = "", val isVideo: Boolean = false)

/** 游戏条目摘要（相关推荐 / 列表复用）。 */
data class GameBrief(
    val appId: Long,
    val name: String,
    val image: String = "",
    val gameType: String = "pc",
)

/** 游戏数据统计项（游戏详情 user_num.game_data[]）：如「当前在线 41.1」「全球销量排行 #8」，[rank] 为可选的排名标签。 */
data class GameStat(val label: String, val value: String, val rank: String = "")

/** 在线趋势数据点（game_data 中「15日在线趋势」的 peak_values[]，[time] 为秒级时间戳）。 */
data class GameTrendPoint(val time: Long, val value: Long)

/** 游戏价格信息（heybox_price）：现价 / 原价 / 折扣 / 是否史低 / 优惠券；免费游戏为空对象。 */
data class GamePrice(
    val current: String = "",
    val original: String = "",
    /** 折扣百分比（70 表示 -70%），0 为无折扣。 */
    val discount: Int = 0,
    /** 当前是否为历史最低价。 */
    val isLowest: Boolean = false,
    /** 是否刷新了历史最低价（新史低）。 */
    val newLowest: Boolean = false,
    /** 优惠券说明，如「领券9折」。 */
    val couponDesc: String = "",
    /** 券后价（元）。 */
    val couponPrice: String = "",
)

/** 玩家评分分布（comment_stats）：[starPercents] 依次为 1 星到 5 星的百分比。 */
data class GameRating(
    val starPercents: List<Float> = emptyList(),
    val total: Int = 0,
    val expectNum: Int = 0,
)

/** 多元评分维度（multidimensional_score_radar.dimension_list）：如「视觉画面 8.3」。 */
data class GameRadarScore(val name: String, val score: String)

/** 游戏详情（/game/get_game_detail/ 及 mobile / console 变体）。 */
data class GameDetail(
    val appId: Long,
    val steamAppId: Long = appId,
    val name: String,
    val nameEn: String = "",
    val icon: String = "",
    val cover: String = "",
    val score: String = "",
    val scoreDesc: String = "",
    val scoreCount: Int = 0,
    val followNum: Int = 0,
    val followNumStr: String = "",
    val followed: Boolean = false,
    val isFree: Boolean = false,
    val purchaseUrl: String = "",
    val gameType: String = "pc",
    val description: String = "",
    val media: List<GameMedia> = emptyList(),
    val tags: List<String> = emptyList(),
    val releaseDate: String = "",
    val developer: String = "",
    val publisher: String = "",
    val awards: List<String> = emptyList(),
    val topicId: Long = 0L,
    val topicName: String = "",
    val moreLike: List<GameBrief> = emptyList(),
    /** 游戏数据（当前在线 / 史低价格 / 全球销量排行 / 好评率 / 平均游戏时间等）。 */
    val stats: List<GameStat> = emptyList(),
    /** 近 15 日在线峰值趋势。 */
    val onlineTrend: List<GameTrendPoint> = emptyList(),
    /** 价格与折扣信息（免费游戏为空）。 */
    val price: GamePrice = GamePrice(),
    /** 玩家评分分布与人数。 */
    val rating: GameRating = GameRating(),
    /** 多元评分维度。 */
    val radarScores: List<GameRadarScore> = emptyList(),
    val radarTotal: Int = 0,
    /** 游戏特性（支持中文 / Steam Deck / 手柄等）：名称 to 说明。 */
    val features: List<Pair<String, String>> = emptyList(),
    /** DLC 数量文案（如「4款」），无 DLC 时为空。 */
    val dlcText: String = "",
)

/** 游戏库条目（/game/owned_game/game_list 与 /game/owned_game/hot_list 的 game_list 项，网页端两处共用同一张游戏卡片）。 */
data class GameLibraryItem(
    val appId: Long,
    val steamAppId: Long = appId,
    val name: String,
    val image: String = "",
    val icon: String = "",
    val score: String = "",
    val followNum: Int = 0,
    /** 是否已关注该游戏（follow_state 为 following / followed 或 follow_state_v2 为 following）。 */
    val followed: Boolean = false,
    /** 是否已拥有（own_state == 1 或 follow_state 为 owned）。 */
    val owned: Boolean = false,
    val isFree: Boolean = false,
    /** 现价（以接口返回的字符串为准，可能是「39.6」这样的折后价）。 */
    val priceCurrent: String = "",
    /** 原价。 */
    val priceInitial: String = "",
    /** 折扣百分比（80 表示 -80%），0 为无折扣。 */
    val discount: Int = 0,
    val gameType: String = "pc",
)

/** 游戏库分页（拥有游戏 / 热门游戏共用）：条目列表与是否还有更多。 */
data class GameLibraryPage(val items: List<GameLibraryItem> = emptyList(), val hasMore: Boolean = false)
