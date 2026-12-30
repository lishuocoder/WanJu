package com.littleblackbox.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 首页信息流展示方式：0 = 列表，1 = 瀑布流。 */
const val HOME_FEED_LAYOUT_LIST = 0
const val HOME_FEED_LAYOUT_WATERFALL = 1

/**
 * 界面偏好：对应 miuix 示例设置页里的布局选项（顶栏 / 导航栏 / 悬浮组件 / FPS 监视器）。
 * 每一项都会真实影响界面，并持久化到本机 SharedPreferences。
 */
data class UiSettings(
    val showFpsMonitor: Boolean = false,
    /** 首页信息流展示方式：[HOME_FEED_LAYOUT_LIST] 列表 / [HOME_FEED_LAYOUT_WATERFALL] 瀑布流。 */
    val homeFeedLayout: Int = HOME_FEED_LAYOUT_LIST,
    val showTopAppBar: Boolean = true,
    val showNavigationBar: Boolean = true,
    val navigationBarMode: Int = 0,
    val showNavigationBarBadge: Boolean = false,
    val useFloatingNavigationBar: Boolean = true,
    val floatingNavigationBarPosition: Int = 0,
    val showFloatingToolbar: Boolean = false,
    val showFloatingActionButton: Boolean = false,
    val floatingActionButtonPosition: Int = 2,
    // 文章正文排版（只影响帖子正文：字号 / 行高倍率 / 段间距）
    val articleFontSizeSp: Int = 16,
    /** 行高倍率 ×100（120~240，对应 1.20x~2.40x，每格 10）。 */
    val articleLineHeightX100: Int = 176,
    val articleParagraphSpacingDp: Int = 20,
    /** 启动时自动检查更新：进入应用时静默请求 GitHub 最新正式版，有新版本弹窗提示。 */
    val autoCheckUpdate: Boolean = true,
)

class UiSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xhh_ui", Context.MODE_PRIVATE)

    var state by mutableStateOf(load())
        private set

    fun update(transform: (UiSettings) -> UiSettings) {
        val next = transform(state)
        state = next
        prefs.edit()
            .putBoolean(KEY_FPS, next.showFpsMonitor)
            .putInt(KEY_HOME_FEED_LAYOUT, next.homeFeedLayout.coerceIn(HOME_FEED_LAYOUT_LIST, HOME_FEED_LAYOUT_WATERFALL))
            .putBoolean(KEY_TOP_BAR, next.showTopAppBar)
            .putBoolean(KEY_NAV_BAR, next.showNavigationBar)
            .putInt(KEY_NAV_MODE, next.navigationBarMode.coerceIn(0, 2))
            .putBoolean(KEY_NAV_BADGE, next.showNavigationBarBadge)
            .putBoolean(KEY_FLOATING_NAV, next.useFloatingNavigationBar)
            .putInt(KEY_FLOATING_NAV_POS, next.floatingNavigationBarPosition.coerceIn(0, 2))
            .putBoolean(KEY_FLOATING_TOOLBAR, next.showFloatingToolbar)
            .putBoolean(KEY_FAB, next.showFloatingActionButton)
            .putInt(KEY_FAB_POS, next.floatingActionButtonPosition.coerceIn(0, 2))
            .putInt(KEY_ARTICLE_FONT_SIZE, next.articleFontSizeSp.coerceIn(14, 26))
            .putInt(KEY_ARTICLE_LINE_HEIGHT, next.articleLineHeightX100.coerceIn(120, 240))
            .putInt(KEY_ARTICLE_PARAGRAPH_SPACING, next.articleParagraphSpacingDp.coerceIn(8, 40))
            .putBoolean(KEY_AUTO_CHECK_UPDATE, next.autoCheckUpdate)
            .apply()
    }

    private fun load(): UiSettings = UiSettings(
        showFpsMonitor = prefs.getBoolean(KEY_FPS, false),
        homeFeedLayout = prefs.getInt(KEY_HOME_FEED_LAYOUT, HOME_FEED_LAYOUT_LIST)
            .coerceIn(HOME_FEED_LAYOUT_LIST, HOME_FEED_LAYOUT_WATERFALL),
        showTopAppBar = prefs.getBoolean(KEY_TOP_BAR, true),
        showNavigationBar = prefs.getBoolean(KEY_NAV_BAR, true),
        navigationBarMode = prefs.getInt(KEY_NAV_MODE, 0).coerceIn(0, 2),
        showNavigationBarBadge = prefs.getBoolean(KEY_NAV_BADGE, false),
        useFloatingNavigationBar = prefs.getBoolean(KEY_FLOATING_NAV, true),
        floatingNavigationBarPosition = prefs.getInt(KEY_FLOATING_NAV_POS, 0).coerceIn(0, 2),
        showFloatingToolbar = prefs.getBoolean(KEY_FLOATING_TOOLBAR, false),
        showFloatingActionButton = prefs.getBoolean(KEY_FAB, false),
        floatingActionButtonPosition = prefs.getInt(KEY_FAB_POS, 2).coerceIn(0, 2),
        articleFontSizeSp = prefs.getInt(KEY_ARTICLE_FONT_SIZE, 16).coerceIn(14, 26),
        articleLineHeightX100 = prefs.getInt(KEY_ARTICLE_LINE_HEIGHT, 176).coerceIn(120, 240),
        articleParagraphSpacingDp = prefs.getInt(KEY_ARTICLE_PARAGRAPH_SPACING, 20).coerceIn(8, 40),
        autoCheckUpdate = prefs.getBoolean(KEY_AUTO_CHECK_UPDATE, true),
    )

    companion object {
        private const val KEY_FPS = "show_fps_monitor"
        private const val KEY_HOME_FEED_LAYOUT = "home_feed_layout"
        private const val KEY_TOP_BAR = "show_top_app_bar"
        private const val KEY_NAV_BAR = "show_navigation_bar"
        private const val KEY_NAV_MODE = "navigation_bar_mode"
        private const val KEY_NAV_BADGE = "show_navigation_bar_badge"
        private const val KEY_FLOATING_NAV = "use_floating_navigation_bar"
        private const val KEY_FLOATING_NAV_POS = "floating_navigation_bar_position"
        private const val KEY_FLOATING_TOOLBAR = "show_floating_toolbar"
        private const val KEY_FAB = "show_floating_action_button"
        private const val KEY_FAB_POS = "floating_action_button_position"
        private const val KEY_ARTICLE_FONT_SIZE = "article_font_size_sp"
        private const val KEY_ARTICLE_LINE_HEIGHT = "article_line_height_x100"
        private const val KEY_ARTICLE_PARAGRAPH_SPACING = "article_paragraph_spacing_dp"
        private const val KEY_AUTO_CHECK_UPDATE = "auto_check_update"
    }
}
