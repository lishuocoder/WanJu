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

/** 社区（话题）。 */
data class Topic(val topicId: Long, val name: String, val picUrl: String = "")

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
        get() = when (linkTag) {
            1 -> "视频"
            11 -> "文章"
            27 -> "图文"
            28 -> "动态"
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

/** 帖子编辑回填数据。 */
data class EditInfo(
    val title: String = "",
    val content: String = "",
    val images: List<UploadedImage> = emptyList(),
    val topics: List<Topic> = emptyList(),
    val linkTag: Int = 27,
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
