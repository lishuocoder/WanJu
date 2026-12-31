package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.HotPost
import com.littleblackbox.app.data.HotTopic
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadHandle
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LargeTitleTopAppBar
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.SkeletonFeedList
import com.littleblackbox.app.ui.components.TopicChip
import com.littleblackbox.app.ui.components.TopicIconTile
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.collapsibleHeader
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.rememberHideHeaderConnection
import com.littleblackbox.app.ui.components.rememberHideHeaderState
import com.littleblackbox.app.ui.rememberLoad
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.LikeFill
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale
import kotlinx.coroutines.launch

/** 热榜页分段：帖子热榜（热门板块官方热帖榜聚合，默认）/ 板块热度榜（社区目录的 latest_hot_topics）。 */
private val HOT_TABS = listOf("帖子热榜", "板块热榜")
private const val HOT_TAB_POSTS = 0
private const val HOT_TAB_TOPICS = 1

/**
 * 热榜 Tab：
 * - 「帖子热榜」（默认展示）聚合板块热榜中最热的若干个板块的官方热帖榜（sort_filter=hot-rank），去重后按板块热度与板块内名次综合排序，点击进入帖子详情页；
 * - 「板块热榜」取社区目录里的 latest_hot_topics，按热度值从高到低排列，点击进入话题详情页；
 * 顶栏跟随「设置 → 显示顶栏」开关，向下滚动自动收起、反向滚动恢复；分段栏吸顶停在状态栏下方（不随顶栏收起而隐藏），
 * 两个榜单放在横向分页里，左右滑动页面或点击分段都能切换。
 * 两个分段都是首次切到（或首次进入）时才发起请求；加载过一次后在本页内保留结果，来回切换不重复加载。
 */
@Composable
fun HotPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val ui = Graph.ui.state
    var tabIndex by rememberSaveable { mutableIntStateOf(HOT_TAB_POSTS) }
    val safeTab = tabIndex.coerceIn(0, HOT_TABS.lastIndex)
    // 帖子热榜在首屏，首次进入即加载；板块热榜等切过去再加载
    var postRequested by rememberSaveable { mutableStateOf(safeTab == HOT_TAB_POSTS) }
    var topicRequested by rememberSaveable { mutableStateOf(safeTab == HOT_TAB_TOPICS) }
    val topicHandle = rememberLoad(if (topicRequested) "hot_topics" else "hot_topics_idle") {
        if (topicRequested) repo.hotTopics() else emptyList()
    }
    val postHandle = rememberLoad(if (postRequested) "hot_posts" else "hot_posts_idle") {
        if (postRequested) repo.hotPosts() else emptyList()
    }
    val bottomInset = LocalBottomContentInset.current
    val showTopBar = ui.showTopAppBar
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hideState = rememberHideHeaderState()
    val hideConnection = rememberHideHeaderConnection(hideState, enabled = showTopBar)
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = safeTab) { HOT_TABS.size }

    // 左右滑动切换榜单后同步选中分段，并触发对应榜单的首次加载；点击分段切换时不重复触发
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            tabIndex = page
            if (page == HOT_TAB_POSTS) postRequested = true
            if (page == HOT_TAB_TOPICS) topicRequested = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (showTopBar) {
                Box(Modifier.fillMaxWidth().collapsibleHeader(hideState)) {
                    LargeTitleTopAppBar(title = "热榜", subtitle = "")
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
        containerColor = MiuixTheme.colorScheme.surface,
    ) { inner ->
        // 顶栏展开时 inner.top 是顶栏高度（miuix TopAppBar 自带状态栏 inset）；顶栏收起时 miuix Scaffold 会把它逐渐归 0。
        // 分段栏吸顶：顶栏收起时不再跟着滑进状态栏被渐变遮罩盖住，而是停在状态栏正下方（关闭顶栏时同样直接停在状态栏下方）。
        val topInset = if (showTopBar) inner.calculateTopPadding() else 0.dp
        val stickyTop = if (showTopBar) maxOf(topInset, statusTop) else statusTop
        Box(Modifier.fillMaxSize().nestedScroll(hideConnection)) {
            Column(Modifier.fillMaxSize().padding(top = stickyTop)) {
                AppTabRow(
                    tabs = HOT_TABS,
                    selectedTabIndex = safeTab,
                    onTabSelected = { index ->
                        tabIndex = index
                        if (index == HOT_TAB_POSTS) postRequested = true
                        if (index == HOT_TAB_TOPICS) topicRequested = true
                        if (index != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 6.dp, bottom = 4.dp),
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    key = { it },
                ) { page ->
                    if (page == HOT_TAB_POSTS) {
                        HotPostsContent(
                            handle = postHandle,
                            bottomInset = bottomInset,
                            onPostClick = { link -> navigator.push(Screen.Post(link.linkId)) },
                        )
                    } else {
                        HotTopicsContent(
                            handle = topicHandle,
                            bottomInset = bottomInset,
                            onTopicClick = { topic -> navigator.push(Screen.Topic(topic.topicId, topic.name)) },
                        )
                    }
                }
            }
        }
    }
}

/** 分段顶部提示文案。 */
@Composable
private fun HotTip(text: String) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.onBackgroundVariant,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

/** 板块热榜列表：加载中骨架屏 / 错误重试 / 空态 / 按热度降序的板块卡片。 */
@Composable
private fun HotTopicsContent(
    handle: LoadHandle<List<HotTopic>>,
    bottomInset: Dp,
    onTopicClick: (Topic) -> Unit,
) {
    when (val state = handle.state) {
        LoadState.Loading -> SkeletonFeedList(
            modifier = Modifier.fillMaxSize(),
            count = 4,
        )
        is LoadState.Error -> ErrorView(state.message, onRetry = { handle.retry() })
        is LoadState.Ready -> {
            val topics = state.data
            if (topics.isEmpty()) {
                EmptyView("热榜暂时没有内容，稍后再来看看吧")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 10.dp,
                        bottom = 24.dp + bottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "hot_tip") { HotTip("社区话题热度榜 · 按当前热度值排序") }
                    itemsIndexed(
                        items = topics,
                        key = { _, item -> "hot_${item.topic.topicId}" },
                    ) { index, item ->
                        HotTopicCard(
                            rank = index + 1,
                            item = item,
                            onClick = { onTopicClick(item.topic) },
                        )
                    }
                }
            }
        }
    }
}

/** 帖子热榜列表：加载中骨架屏 / 错误重试 / 空态 / 热帖卡片。 */
@Composable
private fun HotPostsContent(
    handle: LoadHandle<List<HotPost>>,
    bottomInset: Dp,
    onPostClick: (LinkItem) -> Unit,
) {
    when (val state = handle.state) {
        LoadState.Loading -> SkeletonFeedList(
            modifier = Modifier.fillMaxSize(),
            count = 5,
        )
        is LoadState.Error -> ErrorView(state.message, onRetry = { handle.retry() })
        is LoadState.Ready -> {
            val posts = state.data
            if (posts.isEmpty()) {
                EmptyView("热榜暂时没有内容，稍后再来看看吧")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 10.dp,
                        bottom = 24.dp + bottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "hot_post_tip") { HotTip("热门板块热帖聚合 · 按板块热度与排名综合排序") }
                    itemsIndexed(
                        items = posts,
                        key = { _, item -> "hot_post_${item.link.linkId}" },
                    ) { index, item ->
                        HotPostCard(
                            rank = index + 1,
                            item = item,
                            onClick = { onPostClick(item.link) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HotTopicCard(rank: Int, item: HotTopic, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val hotText = formatHotValue(item.hotValue)
    val sub = buildList {
        if (hotText.isNotBlank()) add("热度 $hotText")
        if (item.desc.isNotBlank()) add(item.desc)
    }.joinToString(" · ")
    // 卡片缩放转场：布局时记录卡片矩形，点击时把当前位置上报给转场控制器
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    val openTopic = { transition.openFromCard(Screen.Topic(item.topic.topicId, item.topic.name), cardBounds, onClick) }
    Card(modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds), onClick = openTopic) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                color = if (rank <= 3) colors.primary else colors.onBackgroundVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp),
            )
            TopicIconTile(url = item.topic.iconUrl, name = item.topic.name, size = 42.dp, cornerRadius = 11.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.topic.name,
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (sub.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = sub,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            MiuixIcon(
                MiuixIcons.Symbol.ChevronForward,
                null,
                Modifier.size(16.dp),
                colors.onSurfaceVariantActions,
            )
        }
    }
}

@Composable
private fun HotPostCard(rank: Int, item: HotPost, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val link = item.link
    val title = link.title.ifBlank { link.description }
    val cover = link.cover
    // 卡片缩放转场：布局时记录卡片矩形，点击时把当前位置上报给转场控制器
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    val openPost = { transition.openFromCard(Screen.Post(link.linkId), cardBounds, onClick) }
    Card(modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds), onClick = openPost) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = rank.toString(),
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                color = if (rank <= 3) colors.primary else colors.onBackgroundVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                EmojiText(
                    text = title,
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val topicName = item.topicName.trim()
                        if (topicName.isNotBlank()) {
                            TopicChip(
                                name = topicName,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        val kind = link.kindLabel
                        if (kind.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = kind,
                                style = MiuixTheme.textStyles.footnote2,
                                color = colors.onBackgroundVariant,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    MiuixIcon(
                        MiuixIcons.Symbol.Messages,
                        "评论",
                        Modifier.size(15.dp),
                        colors.onSurfaceVariantActions,
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = formatCount(link.commentNum),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurfaceVariantActions,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(10.dp))
                    MiuixIcon(
                        MiuixIcons.Symbol.LikeFill,
                        "点赞",
                        Modifier.size(15.dp),
                        colors.onSurfaceVariantActions,
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = formatCount(link.awardNum),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurfaceVariantActions,
                        maxLines = 1,
                    )
                }
            }
            if (cover.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                XImage(
                    url = cover,
                    modifier = Modifier.size(64.dp),
                    cornerRadius = 10.dp,
                    contentDescription = "帖子配图",
                )
            }
        }
    }
}

/** 热度值格式化：1.2亿 / 345.6万 / 8214。 */
private fun formatHotValue(value: Long): String {
    if (value <= 0L) return ""
    return when {
        value >= 100_000_000L -> trimOneDecimal(value / 100_000_000.0) + "亿"
        value >= 10_000L -> trimOneDecimal(value / 10_000.0) + "万"
        else -> value.toString()
    }
}

private fun trimOneDecimal(value: Double): String {
    val s = String.format(Locale.CHINA, "%.1f", value)
    return if (s.endsWith(".0")) s.dropLast(2) else s
}
