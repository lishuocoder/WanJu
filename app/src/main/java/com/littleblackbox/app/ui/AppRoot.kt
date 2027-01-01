package com.littleblackbox.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.BuildConfig
import com.littleblackbox.app.data.AppRelease
import com.littleblackbox.app.data.BOTTOM_BAR_CLASSIC
import com.littleblackbox.app.data.BOTTOM_BAR_LIQUID_GLASS
import com.littleblackbox.app.data.BottomNavOrder
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.RiskNoticeStore
import com.littleblackbox.app.data.UiSettings
import com.littleblackbox.app.data.UpdateChecker
import com.littleblackbox.app.data.compareVersions
import com.littleblackbox.app.ui.components.AppBottomBar
import com.littleblackbox.app.ui.components.BottomNavItem
import com.littleblackbox.app.ui.components.CardTransitionController
import com.littleblackbox.app.ui.components.ImagePreviewHost
import com.littleblackbox.app.ui.components.ImageViewer
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.LocalImagePreviewHost
import com.littleblackbox.app.ui.components.LocalLinkOpener
import com.littleblackbox.app.ui.components.LocalStatusBarScrimController
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.RiskNoticeDialog
import com.littleblackbox.app.ui.components.StatusBarScrimController
import com.littleblackbox.app.ui.components.UpdateAvailableDialog
import com.littleblackbox.app.ui.components.bottomNavLabels
import com.littleblackbox.app.ui.components.rememberBarBackdrop
import com.littleblackbox.app.ui.components.rememberBottomNavIcons
import com.littleblackbox.app.ui.pages.AboutPage
import com.littleblackbox.app.ui.pages.AllCategoriesPage
import com.littleblackbox.app.ui.pages.ChangelogPage
import com.littleblackbox.app.ui.pages.DraftsPage
import com.littleblackbox.app.ui.pages.FavFolderLinksPage
import com.littleblackbox.app.ui.pages.FavFoldersPage
import com.littleblackbox.app.ui.pages.FollowersPage
import com.littleblackbox.app.ui.pages.FollowingPage
import com.littleblackbox.app.ui.pages.GameDetailPage
import com.littleblackbox.app.ui.pages.GameLibraryPage
import com.littleblackbox.app.ui.pages.HistoryPage
import com.littleblackbox.app.ui.pages.HomePage
import com.littleblackbox.app.ui.pages.HotPage
import com.littleblackbox.app.ui.pages.LoginPage
import com.littleblackbox.app.ui.pages.MessagesPage
import com.littleblackbox.app.ui.pages.PostDetailPage
import com.littleblackbox.app.ui.pages.ProfilePage
import com.littleblackbox.app.ui.pages.PublishPage
import com.littleblackbox.app.ui.pages.SearchPage
import com.littleblackbox.app.ui.pages.SettingsPage
import com.littleblackbox.app.ui.pages.TopicDetailPage
import com.littleblackbox.app.ui.pages.UserProfilePage
import com.littleblackbox.app.ui.pages.WebPage
import com.littleblackbox.app.ui.pages.createHomePager
import com.littleblackbox.app.ui.theme.AppTheme
import kotlinx.coroutines.CancellationException
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 二级页面入栈动画时长：从右侧滑入 + 淡入。 */
private const val NAV_ENTER_DURATION_MILLIS = 300

/** 二级页面返回动画时长：向右滑出。 */
private const val NAV_EXIT_DURATION_MILLIS = 260

/** 主 Tab 切换动画时长：方向性平移 + 淡入淡出。 */
private const val TAB_TRANSITION_DURATION_MILLIS = 260
/** 首页 Tab 判定双击的时间窗口（毫秒）。 */
private const val HOME_TAB_DOUBLE_TAP_MILLIS = 500L

/** 主 Tab 切换的平移幅度：页面宽度的 1/4，避免整页横移太生硬。 */
private const val TAB_SLIDE_FRACTION = 4

/** 卡片缩放转场时详情页容器在卡片状态下的圆角（与列表卡片圆角一致）。 */
private val CARD_HERO_CORNER_RADIUS = 16.dp

/** 卡片缩放入场时长（毫秒）：从卡片位置放大到全屏。 */
private const val HERO_ENTER_DURATION_MILLIS = 360

/** 卡片缩放退场时长（毫秒）：从全屏缩回卡片位置。 */
private const val HERO_EXIT_DURATION_MILLIS = 280

/**
 * 卡片缩放转场的入场 / 退场缓动：
 * 都是「零初速」曲线——起步速度从 0 开始平滑加速，不会出现第一帧还没动、第二帧已经展开一大截的跳帧；
 * 入场用强调减速曲线（快速展开、末尾柔和落定），退场用略带加速后段的曲线收缩回卡片。
 */
private val HeroEnterEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val HeroExitEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

/** 卡片缩放转场的内容淡入 / 淡出区间（按转场进度）：低于起点只显示卡片底色面板，超过终点内容完全显示。 */
private const val HERO_CONTENT_FADE_START = 0.45f
private const val HERO_CONTENT_FADE_END = 0.9f

/** 卡片缩放转场的底色面板淡入 / 淡出区间终点（按转场进度）：起点处面板完全透明，露出底层列表里原位的真实卡片。 */
private const val HERO_SURFACE_FADE_END = 0.18f

/**
 * 卡片缩放转场退场时内容的淡出区间（按转场进度）：进度高于 [HERO_EXIT_CONTENT_FADE_START] 时内容保持完全显示，
 * 收缩到卡片附近才快速淡出。不能沿用入场的曲线在退场开头就把内容淡掉——
 * 那样整页会先变成一块空白面板再收缩，返回列表时看起来就是闪一下白。
 */
private const val HERO_EXIT_CONTENT_FADE_START = 0.35f
private const val HERO_EXIT_CONTENT_FADE_END = 0.12f

/**
 * 卡片缩放转场的容器缩放比例：进度 0（卡片状态）时缩到卡片尺寸，进度 1（全屏）时为 1。
 * 宽 / 高分别按卡片矩形与全屏尺寸求出比例，使容器在起点正好覆盖卡片矩形。
 */
internal fun heroCardScale(progress: Float, originExtent: Float, fullExtent: Float): Float {
    val collapse = 1f - progress.coerceIn(0f, 1f)
    if (originExtent <= 0f || fullExtent <= 0f) return 1f
    val target = (originExtent / fullExtent).coerceIn(0.02f, 1f)
    return 1f + (target - 1f) * collapse
}

/** 卡片缩放转场的容器平移量：进度 0 时平移到卡片左上角，进度 1 时回到原点。 */
internal fun heroCardOffset(progress: Float, originOffset: Float): Float =
    originOffset * (1f - progress.coerceIn(0f, 1f))

/** 卡片缩放转场的容器圆角（图层本地 px）：进度 0 时是卡片圆角，完全展开后归零。 */
internal fun heroCardCornerRadius(progress: Float, cornerRadiusPx: Float): Float =
    cornerRadiusPx * (1f - progress.coerceIn(0f, 1f))

/**
 * 卡片缩放转场的详情页内容透明度：容器还在卡片尺寸附近时内容透明（只看到卡片色面板飞出），
 * 放大到一定程度后内容淡入；返回时反过来，内容先淡出留下纯色面板缩回卡片，避免文字被压扁的割裂感。
 */
internal fun heroContentAlpha(progress: Float): Float =
    ((progress - HERO_CONTENT_FADE_START) / (HERO_CONTENT_FADE_END - HERO_CONTENT_FADE_START))
        .coerceIn(0f, 1f)

/**
 * 卡片缩放转场退场时的内容透明度：进度 1（全屏）到 0.35 之间内容保持完全显示、随容器一起收缩，
 * 最后一段（0.35 → 0.12）再快速淡出交还给底层卡片，避免出现整页空白面板的闪白。
 */
internal fun heroExitContentAlpha(progress: Float): Float =
    ((progress.coerceIn(0f, 1f) - HERO_EXIT_CONTENT_FADE_END) /
        (HERO_EXIT_CONTENT_FADE_START - HERO_EXIT_CONTENT_FADE_END)).coerceIn(0f, 1f)

/**
 * 卡片缩放转场的容器底部面板透明度：进度 0（卡片状态）时面板透明，露出底层列表里原位的卡片本身，
 * 随后很快淡入成不透明面板放大；返回时反过来，面板在缩回卡片位置前淡出，让真实卡片平滑接上，不会留下一块生硬的色块。
 */
internal fun heroSurfaceAlpha(progress: Float): Float =
    (progress.coerceIn(0f, 1f) / HERO_SURFACE_FADE_END).coerceIn(0f, 1f)

/**
 * 是否启用平行窗口（双栏）布局：
 * 折叠屏展开 / 平板在横屏（宽度大于高度）且屏幕最短边 ≥ 580dp 时启用。
 * 普通手机横屏最短边只有 360~430dp 左右，不会命中；折叠屏合盖后的外屏同理。
 */
@Composable
private fun rememberParallelWindowEnabled(): Boolean {
    val config = LocalConfiguration.current
    return config.smallestScreenWidthDp >= 580 && config.screenWidthDp > config.screenHeightDp
}

/** 顶部渐变遮罩在状态栏高度之外向下延伸的渐隐高度（遮罩从屏幕最顶端开始渐变到透明）。 */
private val STATUS_BAR_GRADIENT_EXTRA = 24.dp

/** 平行窗口左右分栏可拖动的最小宽度：左栏 / 右栏各保留的最小宽度。 */
private val PARALLEL_MIN_LEFT_WIDTH = 260.dp
private val PARALLEL_MIN_RIGHT_WIDTH = 300.dp

/**
 * 平行窗口左侧栏宽度：
 * 未手动拖动过分割线（[customWidth] 为 null）时按窗口宽度的 40% 取值并限制在 320~420dp；
 * 拖动后使用 [customWidth]，但始终限制在 [parallelLeftWidthRange] 范围内，保证左右两栏都留得出最小宽度。
 */
internal fun parallelLeftWidth(totalWidth: Dp, customWidth: Dp? = null): Dp {
    if (totalWidth <= 0.dp) return 0.dp
    val range = parallelLeftWidthRange(totalWidth)
    val desired = customWidth ?: (totalWidth * 0.4f).coerceIn(320.dp, 420.dp)
    return desired.coerceIn(range.start, range.endInclusive)
}

/** 平行窗口左侧栏可拖动到的宽度范围（左栏不少于 [PARALLEL_MIN_LEFT_WIDTH]，右栏不少于 [PARALLEL_MIN_RIGHT_WIDTH]）。 */
internal fun parallelLeftWidthRange(totalWidth: Dp): ClosedRange<Dp> {
    if (totalWidth <= 0.dp) return 0.dp..0.dp
    val minLeft = PARALLEL_MIN_LEFT_WIDTH.coerceAtMost(totalWidth / 2)
    val maxLeft = (totalWidth - PARALLEL_MIN_RIGHT_WIDTH).coerceAtLeast(minLeft)
    return minLeft..maxLeft
}

/**
 * 应用根界面：
 * - 四个主 Tab（首页 / 热榜 / 搜索 / 我的），切换时按 Tab 顺序方向性滑动 + 淡入淡出；
 * - 二级页面以回退栈管理：单栏时覆盖在 Tab 之上；折叠屏 / 平板横屏时切换为平行窗口（左侧列表 + 右侧详情）；
 *   入栈页面从右侧滑入，返回时滑出；
 * - 回退栈内的页面全部保留在组合中（仅栈顶可见可交互），返回上一页不会重建刷新；
 * - 返回键优先关闭栈顶二级页面，其次回到首页 Tab；
 * - 启动时若本地存在登录 Cookie，则静默恢复账号资料；
 * - 顶栏 / 底部导航栏（经典 / 悬浮胶囊 / OS4 玻璃 / 液体玻璃四种样式）/ 底栏排序 / 导航角标 / FPS 监视器
 *   由「设置 → 界面布局」控制；底栏使用内容层的实时模糊（miuix-blur，Android 13 以下自动降级为纯色），
 *   内容从导航栏下方穿过；
 *   顶部状态栏为从屏幕顶端开始的「页面底色 → 透明」竖向渐变遮罩；
 *   折叠屏 / 平板横屏的平行窗口中间有可拖动的分割线，可左右拖动调整两栏宽度，
 *   瀑布流信息流会随左栏宽度在 2~4 列之间自适应切换。
 */
@Composable
fun AppRoot() {
    val session = Graph.session
    val repo = Graph.repo
    val ui = Graph.ui.state
    val backStack = rememberSaveable(saver = ScreenStackSaver) { mutableStateListOf<Screen>() }
    // 切换动画状态：单栏导航器与平行窗口左侧列表导航器挂在同一个回退栈上，共享同一份动画状态
    val navTransitions = remember(backStack) { NavTransitions() }
    // 列表卡片缩放转场：点击卡片时登记这张卡片的位置，入栈对应详情页时取走（用一次就清）
    val cardTransition = remember { CardTransitionController() }
    val originRectFor: (Screen) -> Rect? = remember(cardTransition) {
        { screen -> cardTransitionKey(screen)?.let(cardTransition::takeOrigin) }
    }
    // 右侧详情区 / 单栏覆盖层使用的导航器：push 追加到栈顶
    val navigator = remember(backStack, navTransitions, originRectFor) {
        AppNavigator(backStack, transitions = navTransitions, originRectFor = originRectFor)
    }
    // 平行窗口下左侧列表使用的导航器：点击新内容时先清空右侧已有层级，直接展示新内容
    val listNavigator = remember(backStack, navTransitions, originRectFor) {
        AppNavigator(backStack, clearStackOnPush = true, transitions = navTransitions, originRectFor = originRectFor)
    }
    // 当前主页面：保存的是稳定的页面 ID（BottomNavOrder.HOME / HOT / SEARCH / PROFILE），
    // 与底栏上的显示位置无关，所以调整底栏排序后当前页面不会跳变
    var tab by rememberSaveable { mutableIntStateOf(BottomNavOrder.HOME) }
    // 首页 Tab 再次点击：单击回到顶部，500ms 内连点两次则回到顶部并刷新信息流。
    // 用一个自增的「指令序号」传给 HomePage，由它在 LaunchedEffect 里响应（0 表示尚无指令）。
    var homeReselectTick by remember { mutableIntStateOf(0) }
    var homeReselectRefresh by remember { mutableStateOf(false) }
    var lastHomeTapAt by remember { mutableLongStateOf(0L) }
    fun onTabSelected(pageId: Int) {
        if (pageId == BottomNavOrder.HOME && tab == BottomNavOrder.HOME) {
            val now = System.currentTimeMillis()
            val doubleTap = now - lastHomeTapAt <= HOME_TAB_DOUBLE_TAP_MILLIS
            lastHomeTapAt = if (doubleTap) 0L else now
            homeReselectRefresh = doubleTap
            homeReselectTick += 1
        } else {
            lastHomeTapAt = 0L
        }
        tab = pageId
    }
    // 首页信息流分页状态提升到根节点：切换 Tab、返回或折叠 / 展开切换平行窗口时都不会重新加载
    val homePager = remember { createHomePager(repo) }
    // 每次安装 / 更新后的首次进入都展示一次风控使用提醒：判定基准是「版本组合 + 本次安装时间」，
    // 升级、覆盖安装或同版本重新打包安装都会弹出；确认后记录本次安装，同一安装内不再重复弹出
    val riskNoticeVersionKey = remember {
        RiskNoticeStore.versionKey(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE.toLong())
    }
    var showRiskNotice by remember { mutableStateOf(Graph.riskNotice.shouldShow(riskNoticeVersionKey)) }
    // 启动时自动检查更新（设置 → 关于 可关闭）：静默请求 GitHub 最新正式版，有比当前版本新的才弹窗；
    // 无新版本或网络失败都静默忽略。挂在根组合的 LaunchedEffect 里，每次进入应用只检查一次，切换 Tab / 返回不重复触发
    var autoUpdateRelease by remember { mutableStateOf<AppRelease?>(null) }

    LaunchedEffect(Unit) {
        if (session.hasCookie("user_pkey")) {
            runCatching { repo.restoreLogin() }
        }
    }

    LaunchedEffect(Unit) {
        if (!Graph.ui.state.autoCheckUpdate) return@LaunchedEffect
        val release = try {
            UpdateChecker.latestRelease()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (release != null && compareVersions(BuildConfig.VERSION_NAME, release.versionName) < 0) {
            autoUpdateRelease = release
        }
    }

    BackHandler(enabled = backStack.isNotEmpty() || tab != BottomNavOrder.HOME) {
        if (backStack.isNotEmpty()) navigator.pop() else tab = BottomNavOrder.HOME
    }

    val parallel = rememberParallelWindowEnabled()
    // 平行窗口左侧栏宽度（dp，0f 表示跟随默认 40% 比例）；拖动中间分割线后保存用户手动调整的宽度
    var splitLeftWidthDp by rememberSaveable { mutableFloatStateOf(0f) }
    // 顶部状态栏渐变遮罩的显隐控制器：全屏视频、评论编辑遮罩等需要自己接管状态栏区域时临时隐藏遮罩
    val scrimController = remember { StatusBarScrimController() }
    // 全屏图片预览宿主：页面（如首页信息流的图片）通过 LocalImagePreviewHost 请求，根布局最上层渲染预览，盖住底部导航栏与顶栏
    val imagePreviewHost = remember { ImagePreviewHost() }

    AppTheme(themeMode = session.themeMode) {
        // 顶部状态栏渐变遮罩的高度：状态栏本身的高度（含挖孔区域）
        val statusBarTop = WindowInsets.systemBars
            .union(WindowInsets.displayCutout)
            .asPaddingValues()
            .calculateTopPadding()
        // 文本中的外部链接统一在应用内网页页打开：由根布局提供入口，正文 / 评论 / 消息里的链接共用
        val linkOpener: (String, String?) -> Unit = remember(navigator) {
            { url, title -> navigator.push(Screen.Web(url, title.orEmpty())) }
        }
        CompositionLocalProvider(
            LocalStatusBarScrimController provides scrimController,
            LocalImagePreviewHost provides imagePreviewHost,
            LocalLinkOpener provides linkOpener,
            LocalCardTransitionController provides cardTransition,
        ) {
        // 根 Scaffold：不放置任何栏，只作为全局弹窗宿主（MiuixPopupHost）。
        // miuix 的 OverlayDialog 默认 renderInRootScaffold = true，会注册到最外层 Scaffold 的弹窗宿主；
        // 有这一层后，各页面（包括写在页面自身 Scaffold 之外的退出登录、免责声明、文章页菜单等弹窗）
        // 都统一渲染在整个界面最上方，不会被主 Tab 的底部导航栏或二级页覆盖层遮挡。
        // 根 Scaffold 不处理 insets，内容仍由各页面自行处理状态栏 / 导航栏留白。
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MiuixTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MiuixTheme.colorScheme.surface),
            ) {
            // 左栏宽度：平行窗口下默认约占 40%（限制在 320~420dp），拖动中间分割线后按用户调整的宽度显示（夹在允许范围内）；单栏时占满整个窗口
            val leftWidth = if (parallel) parallelLeftWidth(maxWidth, splitLeftWidthDp.takeIf { it > 0f }?.dp) else maxWidth
            val splitRange = parallelLeftWidthRange(maxWidth)
            // 内容层（主 Tab + 二级页覆盖层）
            Box(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(leftWidth).fillMaxHeight()) {
                    MainTabs(
                        selectedTab = tab,
                        onSelectTab = { onTabSelected(it) },
                        homeReselectTick = homeReselectTick,
                        homeReselectRefresh = homeReselectRefresh,
                        navigator = if (parallel) listNavigator else navigator,
                        ui = ui,
                        homePager = homePager,
                    )
                }
                if (parallel) {
                    ParallelSplitDivider(
                        onDragBy = { delta ->
                            val base = splitLeftWidthDp.takeIf { it > 0f }?.dp ?: leftWidth
                            val next = (base + delta).coerceIn(splitRange.start, splitRange.endInclusive)
                            splitLeftWidthDp = next.value
                        },
                    )
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        // 空态占位始终垫在最底层：详情页滑入 / 滑出时能透出占位提示（有详情页时对无障碍隐藏）
                        Box(
                            Modifier
                                .fillMaxSize()
                                .then(if (backStack.isNotEmpty()) Modifier.clearAndSetSemantics { } else Modifier),
                        ) {
                            ParallelPlaceholder()
                        }
                        if (backStack.isNotEmpty() || navigator.exiting != null) {
                            // 平行窗口左右分栏时列表与详情不在同一栏，不启用卡片「一镜到底」，保持滑入滑出
                            DetailStack(
                                backStack = backStack,
                                navigator = navigator,
                                allowCardTransition = false,
                            )
                        }
                    }
                }
            }

            // 单栏模式：二级页面作为不透明覆盖层压在 Tab 之上；
            // 最后一个页面返回时保留到退出动画播完（navigator.exiting 非空）再移除覆盖层，露出下面的主 Tab
            if (!parallel && (backStack.isNotEmpty() || navigator.exiting != null)) {
                DetailStack(
                    backStack = backStack,
                    navigator = navigator,
                    modifier = Modifier.fillMaxSize(),
                    // 设置里可关闭「一镜到底动画」，关闭后二级页面统一回退为普通的左右滑入滑出
                    allowCardTransition = ui.heroTransitionEnabled,
                )
            }
            }

            // 顶部状态栏渐变遮罩：从屏幕最顶端开始，页面底色向下逐渐淡出到透明
            // （与底部悬浮导航栏「透明 → 页面底色」的自下而上渐变镜像呼应）；不拦截触摸
            if (statusBarTop > 0.dp && scrimController.visible) {
                val scrimHeight = statusBarTop + STATUS_BAR_GRADIENT_EXTRA
                val surface = MiuixTheme.colorScheme.surface
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(scrimHeight)
                        .background(
                            Brush.verticalGradient(
                                0f to surface,
                                0.5f to surface.copy(alpha = 0.72f),
                                1f to Color.Transparent,
                            ),
                        )
                        .clearAndSetSemantics { },
                )
            }

            if (ui.showFpsMonitor) {
                FpsMonitor(
                    Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 4.dp, end = 8.dp),
                )
            }

            // 全屏图片预览：放在内容层最后（含顶部遮罩与 FPS 监视器之上），手机 / 平行窗口、各主 Tab 与二级页通用
            imagePreviewHost.request?.let { request ->
                key(request) {
                    ImageViewer(
                        images = request.images,
                        initialIndex = request.initialIndex,
                        onDismiss = { imagePreviewHost.dismiss() },
                    )
                }
            }
            }

            // 新安装 / 更新后首次进入时的「风控使用提醒」弹窗：放在根 Scaffold 内容内，才能注册到根弹窗宿主并显示在最上层
            if (showRiskNotice) {
                RiskNoticeDialog(
                    onConfirm = {
                        Graph.riskNotice.markShown(riskNoticeVersionKey)
                        showRiskNotice = false
                    },
                )
            }

            // 启动时自动检查到新版本：等「风控使用提醒」确认后再弹，避免两个弹窗叠在一起
            val autoUpdate = autoUpdateRelease
            if (autoUpdate != null && !showRiskNotice) {
                UpdateAvailableDialog(
                    release = autoUpdate,
                    currentVersion = BuildConfig.VERSION_NAME,
                    onDismiss = { autoUpdateRelease = null },
                    onDownload = {
                        autoUpdateRelease = null
                        navigator.push(Screen.Web(UpdateChecker.RELEASES_URL, "版本发布"))
                    },
                )
            }
        }
        }
    }
}

/** 二级页栈中的一个槽位：栈内页面，或正在播放退出动画的页面。 */
private data class DetailSlotEntry(
    val index: Int,
    val screen: Screen,
    /** 是否为当前真正可交互的栈顶页面。 */
    val isTop: Boolean,
    /** 是否需要绘制：栈顶、栈顶下一层（滑入 / 滑出动画时露出的底图）以及正在退出的页面。 */
    val drawEnabled: Boolean,
    /** 是否播放「从右侧滑入」的入栈动画（仅新 push / replace 进来的栈顶页面）。 */
    val animateEnter: Boolean,
    /** 退出动画 id；非 null 表示这是正在播放滑出动画的页面。 */
    val exitId: Long? = null,
)

/**
 * 二级页面栈：回退栈里的页面全部保留在组合中，只显示栈顶页面（及其下一层、正在退出的页面）。
 * 这样从文章返回话题列表、再返回热榜等上一页时，列表数据、滚动位置与页内状态都原样保留，不会重新加载刷新。
 * 新入栈的页面从右侧滑入；返回时被 pop 的页面继续复用原槽位（保留页内状态）向右滑出，播完动画后从组合中移除。
 */
@Composable
private fun DetailStack(
    backStack: List<Screen>,
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
    /** 是否启用列表卡片「一镜到底」转场：单栏模式按设置开关启用；平行窗口左右分栏时坐标不在同一栏，回退为滑入滑出。 */
    allowCardTransition: Boolean = true,
) {
    val exiting = navigator.exiting
    val pushCount = navigator.pushCount
    val entries = ArrayList<DetailSlotEntry>(backStack.size + 1)
    backStack.forEachIndexed { index, screen ->
        val isTop = index == backStack.lastIndex
        entries += DetailSlotEntry(
            index = index,
            screen = screen,
            isTop = isTop,
            // 栈顶与栈顶下一层保持绘制：滑入 / 滑出动画时底图不透明，不会透出下面的主 Tab
            drawEnabled = index >= backStack.lastIndex - 1,
            // 只有新入栈的栈顶页面滑入；返回露出已有页面、从保存状态恢复（pushCount == 0）时不播
            animateEnter = isTop && exiting == null && pushCount > 0L,
        )
    }
    if (exiting != null) {
        // 退出中的页面复用原槽位 key（原栈顶 index == 当前栈长度），页内状态（滚动位置等）原样保留
        entries += DetailSlotEntry(
            index = backStack.size,
            screen = exiting.screen,
            isTop = false,
            drawEnabled = true,
            animateEnter = false,
            exitId = exiting.id,
        )
    }
    Box(modifier.fillMaxSize()) {
        entries.forEach { entry ->
            key(entry.index, entry.screen) {
                DetailSlot(
                    entry = entry,
                    navigator = navigator,
                    allowCardTransition = allowCardTransition,
                )
            }
        }
    }
}

@Composable
private fun DetailSlot(
    entry: DetailSlotEntry,
    navigator: AppNavigator,
    allowCardTransition: Boolean = true,
) {
    // 每次 push / replace 只播一次入场动画：折叠 / 展开切换平行窗口导致页面重建时不重复播放
    val playEnter = remember {
        entry.animateEnter && navigator.transitions.beginEnterAnimation()
    }
    // 转场进度：0f = 卡片位置（一镜到底）或屏幕右侧（普通页面），1f = 停在原位。
    // 入场 0→1 与退场 1→0 共用同一进度：转场中途被返回打断时能从当前位置平滑折返，不会跳回起点或终点
    val progress = remember { Animatable(if (playEnter) 0f else 1f) }
    // 「一镜到底」来源矩形：从列表卡片点开时记下卡片位置（只取一次），返回时收缩回同一个位置
    val heroOrigin = remember {
        if (playEnter) navigator.transitions.takeEnterOrigin() else null
    }?.takeIf { allowCardTransition && it.width > 1f && it.height > 1f }
    // 是否处于退场（播放收缩 / 滑出动画）
    val exiting = entry.exitId != null
    // 卡片缩放转场的内容透明度：入场用「面板先展开、内容再淡入」，退场用「内容随页面一起收缩、末尾再淡出」
    val heroContentAlphaAt: (Float) -> Float = if (exiting) {
        { p -> heroExitContentAlpha(p) }
    } else {
        { p -> heroContentAlpha(p) }
    }
    val cornerRadiusPx = with(LocalDensity.current) { CARD_HERO_CORNER_RADIUS.toPx() }
    val pageSurface = MiuixTheme.colorScheme.surface
    val cardSurface = MiuixTheme.colorScheme.surfaceContainer
    LaunchedEffect(Unit) {
        if (progress.value < 1f) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = if (heroOrigin != null) {
                    tween(HERO_ENTER_DURATION_MILLIS, easing = HeroEnterEasing)
                } else {
                    tween(NAV_ENTER_DURATION_MILLIS, easing = FastOutSlowInEasing)
                },
            )
        }
    }
    LaunchedEffect(entry.exitId) {
        val id = entry.exitId ?: return@LaunchedEffect
        progress.animateTo(
            targetValue = 0f,
            animationSpec = if (heroOrigin != null) {
                tween(HERO_EXIT_DURATION_MILLIS, easing = HeroExitEasing)
            } else {
                tween(NAV_EXIT_DURATION_MILLIS, easing = FastOutLinearInEasing)
            },
        )
        navigator.clearExiting(id)
    }
    val screen = entry.screen
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // graphicsLayer 的 lambda 是增量赋值：未赋值的属性会保留上一帧的值，
                // 所以这里每帧都无条件写入，避免动画结束帧残留微小的偏移 / 透明度
                val p = progress.value
                val origin = heroOrigin
                if (origin != null && size.width > 1f && size.height > 1f) {
                    // 卡片缩放转场：整个页面容器从卡片矩形放大到全屏（位置 + 尺寸 + 圆角随进度变化），
                    // 返回时从全屏缩回卡片位置；面板在起点 / 终点附近淡入淡出，与底层原位的真实卡片平滑衔接
                    val sx = heroCardScale(p, origin.width, size.width)
                    val sy = heroCardScale(p, origin.height, size.height)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = sx
                    scaleY = sy
                    translationX = heroCardOffset(p, origin.left)
                    translationY = heroCardOffset(p, origin.top)
                    // 圆角按视觉尺寸计算：图层会被缩放，本地圆角需要除以缩放比例才能在卡片状态看起来与卡片圆角一致
                    val radius = heroCardCornerRadius(p, cornerRadiusPx) /
                        minOf(sx, sy).coerceAtLeast(0.01f)
                    shape = if (radius > 0f) RoundedCornerShape(radius) else RectangleShape
                    clip = radius > 0f
                    alpha = heroSurfaceAlpha(p)
                } else {
                    // 普通二级页面（或平行窗口）：保持原有从右侧滑入 / 向右滑出
                    transformOrigin = TransformOrigin.Center
                    shape = RectangleShape
                    clip = false
                    scaleX = 1f
                    scaleY = 1f
                    translationX = size.width * (1f - p)
                    translationY = 0f
                    alpha = if (exiting) 1f else p
                }
            }
            // 容器底色（位于缩放图层内部，随容器一起缩放 / 裁剪）：
            // 卡片转场时从卡片底色过渡到页面底色，普通页面直接铺页面底色
            .then(
                if (heroOrigin != null) {
                    Modifier.drawBehind {
                        drawRect(lerp(cardSurface, pageSurface, heroContentAlphaAt(progress.value)))
                    }
                } else {
                    Modifier.background(pageSurface)
                },
            )
            // 非栈顶 / 正在退出的页面：不参与无障碍
            .then(if (entry.isTop) Modifier else Modifier.clearAndSetSemantics { })
            // 深层页面：保活但不绘制
            .then(if (entry.drawEnabled) Modifier else Modifier.drawWithContent { })
            // 覆盖层 / 详情区挂一个只占位、不消费事件的指针节点，避免触摸穿透到下层页面或主 Tab。
            // 注意不能在这里 consume 事件：父节点的 Main pass 晚于子节点滚动组件执行，
            // 一旦消费，子节点会在 Final pass 判定手势「被他人消费」而放弃拖动，导致列表滑不动。
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            },
    ) {
        // 卡片转场时内容随进度淡入淡出：放大时先看到卡片色面板「飞出去」再浮现正文，
        // 返回时正文先淡出、面板缩回卡片位置并淡出，露出底层原位的卡片，避免整页文字被压扁 / 缩小的割裂感
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = if (heroOrigin != null) heroContentAlphaAt(progress.value) else 1f
            },
        ) {
            when (screen) {
                is Screen.Post -> PostDetailPage(screen.linkId, navigator)
                is Screen.Topic -> TopicDetailPage(screen.topicId, screen.name, navigator)
                is Screen.User -> UserProfilePage(screen.userId, screen.fallbackName, navigator)
                is Screen.Game -> GameDetailPage(screen.appId, screen.name, screen.gameType, navigator)
                Screen.AllCategories -> AllCategoriesPage(navigator)
                Screen.Following -> FollowingPage(navigator)
                Screen.Followers -> FollowersPage(navigator)
                Screen.FavFolders -> FavFoldersPage(navigator)
                is Screen.FavFolderLinks -> FavFolderLinksPage(screen.folderId, screen.name, navigator)
                is Screen.Publish -> PublishPage(navigator, editLinkId = screen.editLinkId, asDraft = screen.asDraft)
                Screen.Login -> LoginPage(navigator)
                Screen.Settings -> SettingsPage(navigator)
                Screen.About -> AboutPage(navigator)
                Screen.Messages -> MessagesPage(navigator)
                Screen.History -> HistoryPage(navigator)
                Screen.Drafts -> DraftsPage(navigator)
                Screen.Changelog -> ChangelogPage(navigator)
                Screen.GameLibrary -> GameLibraryPage(navigator)
                is Screen.Web -> WebPage(screen.url, screen.title, navigator)
            }
        }
    }
}

/** 平行窗口右侧空态：尚未打开内容时的占位提示。 */
@Composable
private fun ParallelPlaceholder() {
    val colors = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                MiuixIcon(MiuixIcons.Symbol.Photos, null, Modifier.size(44.dp), colors.onBackgroundVariant)
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "选择左侧内容",
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "从列表打开帖子、话题或用户，内容会显示在这里",
                style = MiuixTheme.textStyles.body2,
                color = colors.onBackgroundVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MainTabs(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    navigator: AppNavigator,
    ui: UiSettings,
    homePager: PagedList<LinkItem>,
    homeReselectTick: Int = 0,
    homeReselectRefresh: Boolean = false,
) {
    val saveableStateHolder = rememberSaveableStateHolder()
    val density = LocalDensity.current
    val icons = rememberBottomNavIcons()
    // 底栏页面顺序（设置里可拖动调整）；底栏项与当前选中位置都按这个顺序换算
    val order = BottomNavOrder.normalize(ui.bottomNavOrder)
    val navItems = remember(order) {
        order.map { pageId ->
            BottomNavItem(
                pageId = pageId,
                icon = icons.getValue(pageId),
                label = bottomNavLabels.getValue(pageId),
            )
        }
    }
    val selectedIndex = order.indexOf(selectedTab).coerceAtLeast(0)
    val showNavigationBar = ui.showNavigationBar
    val bottomBarStyle = ui.bottomBarStyle.coerceIn(BOTTOM_BAR_CLASSIC, BOTTOM_BAR_LIQUID_GLASS)

    // 底栏背景材质：内容层录制进 miuix-blur 图层，底栏再对身后的内容做实时模糊 / 折射（Android 13 以下自动降级）
    val backdrop = rememberBarBackdrop(enabled = showNavigationBar)
    // 经典底栏的实测高度（含底部安全区）：内容按这个高度在底部留白，避免最后一条内容被导航栏挡住
    var classicBarHeight by remember { mutableStateOf(0.dp) }
    // 内容延伸到底部导航栏下方：经典样式按实测高度留白；悬浮胶囊 / OS4 / 液体玻璃样式浮在内容上方，
    // 给各页面列表底部留出约等于胶囊高度 + 底部外边距的额外空白
    val bottomContentInset = when {
        !showNavigationBar -> 0.dp
        bottomBarStyle == BOTTOM_BAR_CLASSIC -> classicBarHeight
        else -> 84.dp
    }

    Box(Modifier.fillMaxSize()) {
        // 内容层：始终铺满整个区域（延伸到底部导航栏下方，模糊才能透出滚动内容）；
        // 需要贴在底部的元素按 LocalBottomContentInset 自行留白。
        Box(
            Modifier
                .fillMaxSize()
                .then(backdrop?.recordModifier() ?: Modifier)
                .then(if (!showNavigationBar) Modifier.navigationBarsPadding() else Modifier),
        ) {
            CompositionLocalProvider(LocalBottomContentInset provides bottomContentInset) {
                // Tab 切换动画：往右切 Tab 时新页面从右侧滑入、旧页面向左滑出；往左切反向，同时淡入淡出
                AnimatedContent(
                    targetState = selectedTab,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        // 按底栏顺序里的位置判断滑动方向，调整排序后切换标签仍按视觉方向滑入滑出
                        val direction =
                            if (order.indexOf(targetState) > order.indexOf(initialState)) 1 else -1
                        (
                            slideInHorizontally(
                                tween(TAB_TRANSITION_DURATION_MILLIS, easing = FastOutSlowInEasing),
                            ) { width -> direction * width / TAB_SLIDE_FRACTION } +
                                fadeIn(tween(TAB_TRANSITION_DURATION_MILLIS, easing = FastOutSlowInEasing))
                            ) togetherWith (
                            slideOutHorizontally(
                                tween(TAB_TRANSITION_DURATION_MILLIS, easing = FastOutSlowInEasing),
                            ) { width -> -direction * width / TAB_SLIDE_FRACTION } +
                                fadeOut(tween(TAB_TRANSITION_DURATION_MILLIS, easing = FastOutSlowInEasing))
                            )
                    },
                    label = "mainTab",
                ) { pageId ->
                    // 每个 Tab 的页内状态（滚动位置、搜索输入等）照旧由 SaveableStateHolder 保存，按稳定页面 ID 存取
                    saveableStateHolder.SaveableStateProvider(pageId) {
                        when (pageId) {
                            BottomNavOrder.HOME -> HomePage(
                                pager = homePager,
                                navigator = navigator,
                                reselectTick = homeReselectTick,
                                reselectRefresh = homeReselectRefresh,
                            )
                            BottomNavOrder.HOT -> HotPage(navigator)
                            BottomNavOrder.SEARCH -> SearchPage(navigator)
                            else -> ProfilePage(navigator)
                        }
                    }
                }
            }
        }

        // 底部导航栏：覆盖在内容之上，样式由设置里的「底栏样式」决定（经典 / 悬浮胶囊 / OS4 玻璃 / 液体玻璃）；
        // 后三种自带底部安全区与 16dp 底边距，经典样式自带底部安全区占位。
        if (showNavigationBar) {
            AppBottomBar(
                style = bottomBarStyle,
                items = navItems,
                selectedIndex = selectedIndex,
                onSelect = { index -> onSelectTab(order[index]) },
                backdrop = backdrop,
                navigationBarMode = ui.navigationBarMode,
                floatingPosition = ui.floatingNavigationBarPosition,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { classicBarHeight = with(density) { it.height.toDp() } },
            )
        }
    }
}

/**
 * 平行窗口左右分栏之间的分割线：视觉上是一条 1dp 分割线 + 竖向小把手，
 * 整条 16dp 宽的触摸区域可左右拖动；拖动时分割线与把手高亮为主题色，松手恢复，用来调整左右两栏的宽度。
 */
@Composable
private fun ParallelSplitDivider(
    onDragBy: (Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    var dragging by remember { mutableStateOf(false) }
    val currentOnDragBy by rememberUpdatedState(onDragBy)
    val dragState = rememberDraggableState { deltaPx ->
        currentOnDragBy(with(density) { deltaPx.toDp() })
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(16.dp)
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStarted = { dragging = true },
                onDragStopped = { dragging = false },
            )
            .semantics { contentDescription = "左右拖动调整分栏宽度" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .width(if (dragging) 2.dp else 1.dp)
                .background(if (dragging) colors.primary else colors.dividerLine),
        )
        Box(
            Modifier
                .width(if (dragging) 5.dp else 4.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(50))
                .background(if (dragging) colors.primary else colors.dividerLine),
        )
    }
}

/** 实时 FPS 监视器（设置里可开关）：每 0.5 秒按帧回调统计一次帧率。 */
@Composable
private fun FpsMonitor(modifier: Modifier = Modifier) {
    var fps by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        var frames = 0
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last == 0L) last = now
                frames += 1
                val elapsed = now - last
                if (elapsed >= 500_000_000L) {
                    fps = (frames * 1_000_000_000L / elapsed).toInt()
                    frames = 0
                    last = now
                }
            }
        }
    }
    Text(
        text = "$fps FPS",
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MiuixTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.onTertiaryContainer,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}
