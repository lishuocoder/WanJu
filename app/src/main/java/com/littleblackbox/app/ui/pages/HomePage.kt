package com.littleblackbox.app.ui.pages

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_LIST
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_WATERFALL
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.data.TopicCategory
import com.littleblackbox.app.data.XhhRepository
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadHandle
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.LargeTitleTopAppBar
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalImagePreviewHost
import com.littleblackbox.app.ui.components.MessageCenterIconButton
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PagedFeedList
import com.littleblackbox.app.ui.components.SkeletonCategoryRow
import com.littleblackbox.app.ui.components.TopicIconTile
import com.littleblackbox.app.ui.components.collapsibleHeader
import com.littleblackbox.app.ui.components.rememberHideHeaderConnection
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.rememberHideHeaderState
import com.littleblackbox.app.ui.rememberLoad
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.FloatingToolbar
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 首页综合信息流分页器（匿名可读）。
 * 推荐流非确定性，偏移量按「已消费条数」推进；广告（content_type=18）已在仓库层过滤，重复内容由 keyOf 去重。
 */
fun createHomePager(repo: XhhRepository): PagedList<LinkItem> = PagedList(keyOf = { it.linkId }) { key ->
    val offset = key?.toIntOrNull() ?: 0
    val (items, more) = repo.homeFeeds(offset)
    val hasMore = more && items.isNotEmpty()
    PageResult(
        items = items,
        nextKey = if (hasMore) (offset + items.size).toString() else null,
        hasMore = hasMore,
    )
}

/** 首页信息流展示方式切换：列表 ↔ 瀑布流。 */
internal fun nextHomeFeedLayout(current: Int): Int =
    if (current == HOME_FEED_LAYOUT_WATERFALL) HOME_FEED_LAYOUT_LIST else HOME_FEED_LAYOUT_WATERFALL

/**
 * 首页：顶栏（向下滚动隐藏、反向滚动恢复）+ 信息流；顶栏右上角可一键切换列表 / 瀑布流展示，偏好写入设置。
 * 瀑布流列数按当前容器宽度自适应 2~4 列，平行窗口拖动分栏宽度时会实时调整。
 * 图标式横向分类行作为信息流列表的头部，和帖子一起滚动。
 * 悬浮工具栏 / 悬浮按钮可按设置叠加在页面上；悬浮工具栏里带「发布帖子」入口。
 * 悬浮刷新按钮不常驻：信息流累计向下滚动约两屏后才出现；点击刷新时同时把列表滚回顶部。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomePage(
    pager: PagedList<LinkItem>,
    navigator: AppNavigator,
    reselectTick: Int = 0,
    reselectRefresh: Boolean = false,
) {
    val repo = Graph.repo
    val ui = Graph.ui.state
    val toast = rememberToaster()
    val scope = rememberCoroutineScope()
    // 信息流里的图片交给根布局最上层的全屏预览（盖住底部导航栏），多图可左右滑动
    val imagePreviewHost = LocalImagePreviewHost.current
    val categories = rememberLoad(Unit) { repo.topicCategories() }
    val showTopBar = ui.showTopAppBar
    val isWaterfall = ui.homeFeedLayout == HOME_FEED_LAYOUT_WATERFALL
    val hideState = rememberHideHeaderState()
    // 顶栏随列表滚动收起 / 恢复；分类行已并入列表，跟内容一起滚走，不再单独控制显隐
    val hideConnection = rememberHideHeaderConnection(hideState)
    val bottomInset = LocalBottomContentInset.current

    val feedListState = rememberLazyListState()
    val gridState = rememberLazyStaggeredGridState()
    val scrollDistance = remember { FeedScrollDistance() }
    val scrollConnection = rememberScrollDistanceConnection(scrollDistance)
    // 悬浮刷新按钮：信息流累计向下滚动约两屏（2 × 当前布局视口高度）后才出现
    val showRefreshFab by remember {
        derivedStateOf {
            val viewport = if (isWaterfall) {
                gridState.layoutInfo.viewportSize.height
            } else {
                feedListState.layoutInfo.viewportSize.height
            }
            viewport > 0 && scrollDistance.distance >= viewport * 2f
        }
    }

    fun scrollFeedToTop() {
        scope.launch {
            if (isWaterfall) gridState.scrollToItem(0) else feedListState.scrollToItem(0)
        }
    }

    // 切换展示方式后回到新布局顶部，并重置悬浮刷新按钮的滚动距离
    LaunchedEffect(isWaterfall) {
        scrollDistance.reset()
        scrollFeedToTop()
    }

    // 直接读取当前真实偏好，避免顶栏按钮持有旧的组合闭包导致反复写入同一展示方式
    fun toggleFeedLayout() {
        val next = nextHomeFeedLayout(Graph.ui.state.homeFeedLayout)
        Graph.ui.update { it.copy(homeFeedLayout = next) }
        toast(if (next == HOME_FEED_LAYOUT_WATERFALL) "已切换为瀑布流展示" else "已切换为列表展示")
    }

    // 刷新信息流并把列表滚回顶部（否则刷新后仍停在原滚动位置）
    fun refreshFromTop() {
        scrollDistance.reset()
        pager.refresh(scope)
        scrollFeedToTop()
    }

    /** 仅回到顶部（不刷新）：再次点击首页 Tab 时触发。 */
    fun scrollToTop() {
        scrollDistance.reset()
        scrollFeedToTop()
    }

    // 底部导航栏再次点击「首页」：reselectTick 自增即表示一次点击；reselectRefresh 为 true 表示双击（回顶 + 刷新）
    LaunchedEffect(reselectTick) {
        if (reselectTick > 0) {
            if (reselectRefresh) refreshFromTop() else scrollToTop()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (showTopBar) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .collapsibleHeader(hideState),
                ) {
                    LargeTitleTopAppBar(
                        title = "玩聚",
                        subtitle = "看看盒友们都在聊什么",
                    ) {
                        HomeFeedLayoutToggleButton(isWaterfall = isWaterfall, onClick = { toggleFeedLayout() })
                        MessageCenterIconButton { navigator.push(Screen.Messages) }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
        containerColor = MiuixTheme.colorScheme.surface,
    ) { inner ->
        // 顶栏展开时 inner.top 是顶栏高度（miuix TopAppBar 自带状态栏 inset）；顶栏收起后 miuix Scaffold 会把它归 0，
        // 内容直接铺到屏幕最顶端、滚动时从透明状态栏下方穿过（状态栏图标可读性由根布局顶部自上而下的渐变遮罩保证）。
        // 设置里关闭顶栏时不再用外层 padding 把内容拦在状态栏下沿，而是让分类行自己避让状态栏，
        // 这样滚动时列表内容同样能进入状态栏下方，保持沉浸效果一致。
        val topInset = if (showTopBar) inner.calculateTopPadding() else 0.dp
        Box(Modifier.fillMaxSize().padding(top = topInset)) {
            Box(Modifier.fillMaxSize().nestedScroll(hideConnection).nestedScroll(scrollConnection)) {
                PagedFeedList(
                    pager = pager,
                    onOpenPost = { navigator.push(Screen.Post(it)) },
                    onOpenUser = { navigator.push(Screen.User(it)) },
                    onOpenTopic = { navigator.push(Screen.Topic(it.topicId, it.name)) },
                    onImageClick = { images, index -> imagePreviewHost.show(images, index) },
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 0.dp, bottom = 20.dp),
                    listState = feedListState,
                    gridState = gridState,
                    feedLayout = ui.homeFeedLayout,
                    header = {
                        // 分类行作为列表第一项，和帖子一起滚出/滚回屏幕；顶栏关闭时由它自己避让状态栏
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .then(if (showTopBar) Modifier else Modifier.statusBarsPadding()),
                        ) {
                            CategoryStrip(
                                handle = categories,
                                onOpenTopic = { navigator.push(Screen.Topic(it.topicId, it.name)) },
                                onOpenAll = { navigator.push(Screen.AllCategories) },
                                // 瀑布流外层已预留半份左右边距，分类行只补剩下半份即可与卡片对齐
                                edgePadding = if (isWaterfall) 6.dp else 12.dp,
                            )
                        }
                    },
                )
            }

            if (ui.showFloatingToolbar) {
                FloatingToolbar(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 16.dp + bottomInset),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HomeToolbarAction(MiuixIcons.Symbol.Refresh, "刷新信息流") { refreshFromTop() }
                        HomeToolbarAction(MiuixIcons.Symbol.AddCircle, "发布帖子") { navigator.push(Screen.Publish()) }
                        HomeToolbarAction(MiuixIcons.Symbol.Profile, "我的关注") { navigator.push(Screen.Following) }
                        HomeToolbarAction(MiuixIcons.Symbol.Settings, "设置") { navigator.push(Screen.Settings) }
                    }
                }
            }

            if (ui.showFloatingActionButton) {
                val alignment = when (ui.floatingActionButtonPosition) {
                    0 -> Alignment.BottomStart
                    1 -> Alignment.BottomCenter
                    else -> Alignment.BottomEnd
                }
                AnimatedVisibility(
                    visible = showRefreshFab,
                    modifier = Modifier
                        .align(alignment)
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp + bottomInset),
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                ) {
                    FloatingActionButton(onClick = { refreshFromTop() }) {
                        MiuixIcon(
                            MiuixIcons.Symbol.Refresh,
                            "刷新信息流",
                            Modifier.size(24.dp),
                            MiuixTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

/** 信息流累计滚动距离（像素）：向下翻阅为正，向上回滚减小，最小为 0。 */
@Stable
private class FeedScrollDistance {
    var distance by mutableFloatStateOf(0f)
        private set

    fun onScrolled(consumedY: Float) {
        if (consumedY == 0f) return
        // 嵌套滚动里 consumed.y 为负表示内容向上翻（往后看），取反后累加为「离顶部多远」
        distance = (distance - consumedY).coerceAtLeast(0f)
    }

    fun reset() {
        distance = 0f
    }
}

/** 只观察、不消费滚动：把内层列表消费的纵向滚动距离累计到 [FeedScrollDistance]。 */
@Composable
private fun rememberScrollDistanceConnection(state: FeedScrollDistance): NestedScrollConnection {
    val stateRef = rememberUpdatedState(state)
    return remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                stateRef.value.onScrolled(consumed.y)
                return Offset.Zero
            }
        }
    }
}

/**
 * 首页顶部的分类行（参照官方 App 样式）：
 * 横向滚动的「圆角方形图标 + 下方居中单行文字」，第一项固定为「全部」（四宫格图标，进入全部分类页）。
 */
@Composable
private fun CategoryStrip(
    handle: LoadHandle<List<TopicCategory>>,
    onOpenTopic: (Topic) -> Unit,
    onOpenAll: () -> Unit,
    edgePadding: Dp = 12.dp,
) {
    val colors = MiuixTheme.colorScheme
    val state = handle.state
    val topics = (state as? LoadState.Ready)?.data.orEmpty()
        .flatMap { it.topics }
        .distinctBy { it.topicId }
    Column(Modifier.fillMaxWidth()) {
        when (state) {
            is LoadState.Loading -> SkeletonCategoryRow()
            is LoadState.Error -> Text(
                text = "分类加载失败，点击重试",
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { handle.retry() }
                    .padding(horizontal = 14.dp, vertical = 22.dp),
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onBackgroundVariant,
                maxLines = 1,
            )
            else -> LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = edgePadding, end = edgePadding, top = 10.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "category_all") {
                    CategoryIconItem(label = "全部", onClick = onOpenAll) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(Color(0xFF8E8E93)),
                            contentAlignment = Alignment.Center,
                        ) {
                            MiuixIcon(MiuixIcons.Symbol.GridView, "全部分类", Modifier.size(28.dp), Color.White)
                        }
                    }
                }
                items(topics, key = { it.topicId }) { topic ->
                    CategoryIconItem(label = topic.name, onClick = { onOpenTopic(topic) }) {
                        TopicIconTile(url = topic.iconUrl, name = topic.name, size = 52.dp, cornerRadius = 15.dp)
                    }
                }
            }
        }
        HorizontalDivider(color = colors.dividerLine)
    }
}

/** 分类行里的单个入口：图标在上、单行文字居中在下。 */
@Composable
private fun CategoryIconItem(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 悬浮工具栏里的图标按钮。 */
@Composable
private fun HomeToolbarAction(symbol: VariableSymbol, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, minWidth = 44.dp, minHeight = 44.dp) {
        MiuixIcon(symbol, label, Modifier.size(22.dp), MiuixTheme.colorScheme.onSurface)
    }
}

/** 首页顶栏右上角的展示方式切换：当前为列表时显示四宫格（点切瀑布流），反之显示列表图标。 */
@Composable
private fun HomeFeedLayoutToggleButton(isWaterfall: Boolean, onClick: () -> Unit) {
    val label = if (isWaterfall) "切换为列表展示" else "切换为瀑布流展示"
    IconButton(onClick = onClick, minWidth = 44.dp, minHeight = 44.dp) {
        MiuixIcon(
            if (isWaterfall) MiuixIcons.Symbol.ListView else MiuixIcons.Symbol.GridView,
            label,
            Modifier.size(22.dp),
        )
    }
}
