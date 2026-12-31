package com.littleblackbox.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Rect

/** 应用内二级页面（叠加在四个主 Tab 之上）。 */
sealed interface Screen {
    data class Post(val linkId: Long) : Screen
    data class Topic(val topicId: Long, val name: String = "") : Screen
    data class User(val userId: String, val fallbackName: String = "") : Screen
    /** 游戏详情页：appId 为 Steam appid（移动端游戏为对应 appid），gameType 为 pc / console / mobile。 */
    data class Game(val appId: Long, val name: String = "", val gameType: String = "pc") : Screen
    data object AllCategories : Screen
    data object Following : Screen
    /** 粉丝列表（我的页点击「粉丝」进入）。 */
    data object Followers : Screen
    data object FavFolders : Screen
    data class FavFolderLinks(val folderId: String, val name: String) : Screen
    /**
     * 发布帖子；editLinkId 非空时为编辑已有帖子。
     * asDraft 为 true 表示正在编辑草稿箱里的草稿（主按钮仍显示「发布」，保存草稿后返回草稿箱）。
     */
    data class Publish(val editLinkId: Long? = null, val asDraft: Boolean = false) : Screen
    data object Login : Screen
    data object Settings : Screen
    /** 关于页（设置 → 关于玩聚）：应用信息、检查更新、GitHub 仓库、更新日志、免责声明与开源许可。 */
    data object About : Screen
    /** 消息通知中心（回复 / 赞与收藏 / 关注 / @我的 / 官方消息）。 */
    data object Messages : Screen
    /** 云端浏览历史（按内容 / 游戏 / 数据库分类）。 */
    data object History : Screen
    /** 服务端草稿箱（图文帖草稿，可继续编辑、发布或删除）。 */
    data object Drafts : Screen
    /** 更新日志（读取打包在 assets 里的 CHANGELOG.md）。 */
    data object Changelog : Screen
    /** 游戏库（我的页入口）：我拥有的 Steam 游戏（需登录）与热门游戏（匿名可读）。 */
    data object GameLibrary : Screen
    /** 应用内网页页：官方消息、帖子正文等外部链接用内置 WebView 打开，title 为入口给出的标题（可为空）。 */
    data class Web(val url: String, val title: String = "") : Screen
}

/**
 * 正在播放退出动画的页面（最近一次 pop 出栈的页面）。
 * [id] 每次 pop 自增，界面层动画结束后按 id 清除，避免误清掉后一次退出动画。
 */
data class ExitingScreen(val screen: Screen, val id: Long)

/**
 * 导航切换动画状态：界面层据此决定栈顶页面播放入场动画、被 pop 的页面播放退出动画。
 * 同一回退栈可能同时挂在两个 [AppNavigator] 上（单栏导航器 + 平行窗口左侧列表导航器），
 * 所以这份状态由两个导航器共享；它不放进可保存的页面栈里，进程重建恢复后不重播动画。
 */
@Stable
class NavTransitions {
    /** 正在播放退出动画的页面；没有时为 null。 */
    var exiting: ExitingScreen? by mutableStateOf(null)
        internal set

    /** 入栈事件计数：push / replace 生效时递增；刚从保存状态恢复时为 0（不播入场动画）。 */
    var pushCount: Long by mutableLongStateOf(0L)
        internal set

    /**
     * 本次入栈页面的「一镜到底」来源矩形（根坐标 px）：用户点击列表卡片时登记，入栈时写入；
     * 不是从卡片打开的页面（或平行窗口下不启用该动效时）为 null。
     * 只在页面第一次组合时读取一次，不需要参与快照状态观察。
     */
    var enterOrigin: Rect? = null
        private set

    private var nextExitId: Long = 0L

    /** 已经播过入场动画的入栈事件计数：保证每次 push / replace 只播一次（页面因布局切换重建时不重播）。 */
    private var animatedPushCount: Long = -1L

    internal fun newExitId(): Long = ++nextExitId

    internal fun clearExiting(id: Long) {
        if (exiting?.id == id) exiting = null
    }

    /** 若本次入栈事件还没播过入场动画，则标记为已播并返回 true。 */
    internal fun beginEnterAnimation(): Boolean {
        if (pushCount <= 0L || animatedPushCount == pushCount) return false
        animatedPushCount = pushCount
        return true
    }

    internal fun setEnterOrigin(rect: Rect?) {
        enterOrigin = rect
    }

    /** 取走本次入栈的来源矩形（只消费一次），并清空，避免影响后续入栈。 */
    internal fun takeEnterOrigin(): Rect? {
        val rect = enterOrigin
        enterOrigin = null
        return rect
    }
}

/**
 * 简单的回退栈导航器。
 * [clearStackOnPush] 为 true 时（平行窗口下左侧列表使用）每次 push 先清空已有层级再展示新内容，
 * 避免在左侧反复点选导致右侧详情层层叠加；单栏模式的导航器保持默认 false，行为等同于普通入栈。
 * [transitions] 保存切换动画所需的共享状态，同一回退栈上的多个导航器需传入同一个实例。
 */
@Stable
class AppNavigator internal constructor(
    private val stack: SnapshotStateList<Screen>,
    private val clearStackOnPush: Boolean = false,
    internal val transitions: NavTransitions = NavTransitions(),
    /** 入栈页面的「一镜到底」来源矩形提供器：点击列表卡片时登记，入栈时取走；未登记时返回 null。 */
    private val originRectFor: (Screen) -> Rect? = { null },
) {
    /** 正在播放退出动画的页面（最近一次 pop 出栈的页面）。 */
    val exiting: ExitingScreen?
        get() = transitions.exiting

    /** 入栈事件计数：每次 push / replace 生效时递增，供界面层判断新入栈的栈顶页面需要播放入场动画。 */
    val pushCount: Long
        get() = transitions.pushCount

    fun push(screen: Screen) {
        transitions.exiting = null
        transitions.setEnterOrigin(originRectFor(screen))
        if (clearStackOnPush) stack.clear()
        stack.add(screen)
        transitions.pushCount++
    }

    fun pop() {
        if (stack.isNotEmpty()) {
            val popped = stack.removeAt(stack.lastIndex)
            transitions.exiting = ExitingScreen(popped, transitions.newExitId())
        }
    }

    fun replace(screen: Screen) {
        transitions.exiting = null
        transitions.setEnterOrigin(originRectFor(screen))
        if (stack.isEmpty()) stack.add(screen) else stack[stack.lastIndex] = screen
        transitions.pushCount++
    }

    /** 退出动画播放完毕：按 id 清除 [exiting]（期间若又发生了新的 pop 则保持不变）。 */
    fun clearExiting(id: Long) {
        transitions.clearExiting(id)
    }
}

/**
 * 卡片缩放转场的来源标识：点击卡片登记位置、入栈页面取用位置时用同一个键。
 * 只有带独立详情页、且能从列表卡片打开的页面类型才有标识；其余页面返回 null（走普通滑入动画）。
 * 键带上页面类型前缀（游戏再带上类型），不同内容类型的相同 id 不会互相串用。
 */
internal fun cardTransitionKey(screen: Screen): String? = when (screen) {
    is Screen.Post -> "post:${screen.linkId}"
    is Screen.Topic -> "topic:${screen.topicId}"
    is Screen.User -> "user:${screen.userId}"
    is Screen.Game -> "game:${screen.gameType}:${screen.appId}"
    is Screen.FavFolderLinks -> "favfolder:${screen.folderId}"
    else -> null
}

private const val FIELD_SEP = '\u001F'

/**
 * 把单个二级页面编码为可保存到 Bundle 的字符串（用于配置变化 / 进程被回收后恢复回退栈）。
 * 字段以 U+001F（单元分隔符）分隔，避免与话题名、用户名中的普通标点冲突。
 */
internal fun Screen.encodeToString(): String = when (this) {
    is Screen.Post -> "post${FIELD_SEP}$linkId"
    is Screen.Topic -> "topic${FIELD_SEP}$topicId${FIELD_SEP}$name"
    is Screen.User -> "user${FIELD_SEP}$userId${FIELD_SEP}$fallbackName"
    is Screen.Game -> "game${FIELD_SEP}$appId${FIELD_SEP}$name${FIELD_SEP}$gameType"
    Screen.AllCategories -> "all_categories"
    Screen.Following -> "following"
    Screen.Followers -> "followers"
    Screen.FavFolders -> "fav_folders"
    is Screen.FavFolderLinks -> "fav_folder_links${FIELD_SEP}$folderId${FIELD_SEP}$name"
    is Screen.Publish -> "publish${FIELD_SEP}${editLinkId ?: ""}" + if (asDraft) "${FIELD_SEP}1" else ""
    Screen.Login -> "login"
    Screen.Settings -> "settings"
    Screen.About -> "about"
    Screen.Messages -> "messages"
    Screen.History -> "history"
    Screen.Drafts -> "drafts"
    Screen.Changelog -> "changelog"
    Screen.GameLibrary -> "game_library"
    is Screen.Web -> "web${FIELD_SEP}$url${FIELD_SEP}$title"
}

/** [encodeToString] 的逆操作；无法识别时返回 null（恢复时直接跳过，不让旧数据导致崩溃）。 */
internal fun decodeScreen(raw: String): Screen? {
    val parts = raw.split(FIELD_SEP)
    return when (parts.firstOrNull()) {
        "post" -> parts.getOrNull(1)?.toLongOrNull()?.let { Screen.Post(it) }
        "topic" -> parts.getOrNull(1)?.toLongOrNull()?.let {
            Screen.Topic(it, parts.getOrElse(2) { "" })
        }
        "user" -> parts.getOrNull(1)?.let { Screen.User(it, parts.getOrElse(2) { "" }) }
        "game" -> parts.getOrNull(1)?.toLongOrNull()?.let {
            Screen.Game(it, parts.getOrElse(2) { "" }, parts.getOrElse(3) { "pc" }.ifBlank { "pc" })
        }
        "all_categories" -> Screen.AllCategories
        "following" -> Screen.Following
        "followers" -> Screen.Followers
        "fav_folders" -> Screen.FavFolders
        "fav_folder_links" -> parts.getOrNull(1)?.let {
            Screen.FavFolderLinks(it, parts.getOrElse(2) { "" })
        }
        "publish" -> Screen.Publish(
            editLinkId = parts.getOrNull(1)?.toLongOrNull(),
            asDraft = parts.getOrNull(2) == "1",
        )
        "login" -> Screen.Login
        "settings" -> Screen.Settings
        "about" -> Screen.About
        "messages" -> Screen.Messages
        "history" -> Screen.History
        "drafts" -> Screen.Drafts
        "changelog" -> Screen.Changelog
        "game_library" -> Screen.GameLibrary
        "web" -> parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.let {
            Screen.Web(it, parts.getOrElse(2) { "" })
        }
        else -> null
    }
}

/** 回退栈保存器：转屏、分屏或进程被回收后，`rememberSaveable` 可据此恢复整个二级页面栈。 */
val ScreenStackSaver = listSaver<SnapshotStateList<Screen>, String>(
    save = { stack -> stack.map { it.encodeToString() } },
    restore = { saved ->
        mutableStateListOf<Screen>().apply {
            saved.forEach { raw -> decodeScreen(raw)?.let(::add) }
        }
    },
)
