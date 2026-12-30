package com.littleblackbox.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_LIST
import com.littleblackbox.app.data.HOME_FEED_LAYOUT_WATERFALL
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.ui.PagedList
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 瀑布流单张卡片的最小舒适宽度：容器变窄时减少列数，避免卡片内容挤成一团。 */
private val WATERFALL_MIN_CARD_WIDTH = 148.dp

/** 瀑布流网格两侧留白（左右各 6dp）以及每张卡片自身左右留白（各 6dp）各自的总宽度。 */
private val WATERFALL_HORIZONTAL_GUTTER = 12.dp

/** 瀑布流最多显示的列数。 */
private const val WATERFALL_MAX_COLUMNS = 4

/**
 * 按瀑布流所在容器的可用宽度计算列数（2~4 列）：
 * 网格左右各留 6dp、每张卡片左右各留 6dp，保证单卡宽度不低于 [WATERFALL_MIN_CARD_WIDTH]。
 * 平行窗口（折叠屏展开 / 平板横屏）拖动中间分割线改变左栏宽度时，会随容器宽度实时切换列数。
 */
internal fun waterfallColumnCount(containerWidth: Dp): Int {
    if (containerWidth <= 0.dp) return 2
    val usable = containerWidth - WATERFALL_HORIZONTAL_GUTTER
    val perColumn = WATERFALL_MIN_CARD_WIDTH + WATERFALL_HORIZONTAL_GUTTER
    return (usable.value / perColumn.value).toInt().coerceIn(2, WATERFALL_MAX_COLUMNS)
}

/**
 * 通用帖子分页列表：下拉刷新 + 触底加载更多 + 空/错/加载态。
 * 用于首页信息流、社区帖子、社区头条、我的收藏等。
 *
 * 下拉刷新使用自研 [PullRefresh]（只在顶部下拉时消费手势，不干扰列表滚动）。
 *
 * [header] 传进来后会作为列表的第一项，和帖子一起滚动（首页分类行就挂在这里）；
 * 加载中 / 错误 / 空态时同样显示在占位内容上方，并保持可下拉刷新。
 * [feedLayout] 为 [HOME_FEED_LAYOUT_WATERFALL] 时按容器宽度自适应 2~4 列瀑布流，否则为单列列表；
 * 头部与页脚始终通栏。
 * [onImageClick] 不为空时，列表与瀑布流里点击帖子的图片 / 封面直接全屏查看（多图可左右滑动），
 * 不再先进入帖子详情；传入的参数是帖子图片列表与点击的那一张下标。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PagedFeedList(
    pager: PagedList<LinkItem>,
    onOpenPost: (Long) -> Unit,
    onOpenUser: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenTopic: ((Topic) -> Unit)? = null,
    onImageClick: ((List<String>, Int) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 16.dp),
    listState: LazyListState = rememberLazyListState(),
    gridState: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    feedLayout: Int = HOME_FEED_LAYOUT_LIST,
    header: (@Composable () -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager) { pager.ensureLoaded(scope) }
    // 悬浮导航栏浮在内容之上：在调用方给的底部留白上再补一段，避免最后一条内容被胶囊挡住
    val bottomInset = LocalBottomContentInset.current
    val layoutDirection = LocalLayoutDirection.current
    // 横向留白改为加在每个列表项上（而不是 LazyColumn 的 contentPadding），这样 header 可以通栏铺满
    val itemHorizontalPadding = remember(contentPadding, layoutDirection) {
        PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = contentPadding.calculateEndPadding(layoutDirection),
        )
    }
    val listPadding = remember(contentPadding, bottomInset) {
        PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + bottomInset,
        )
    }
    // 瀑布流把左右留白拆成两半：外层内容留一半、每张卡片自身再留一半，
    // 这样两列之间的间距与卡片到屏幕边缘的距离一致（各 12dp），同时通栏头部仍从同一水平线开始。
    val halfHorizontalPadding = PaddingValues(
        start = itemHorizontalPadding.calculateStartPadding(layoutDirection) / 2f,
        end = itemHorizontalPadding.calculateEndPadding(layoutDirection) / 2f,
    )
    val gridPadding = PaddingValues(
        start = halfHorizontalPadding.calculateStartPadding(layoutDirection),
        end = halfHorizontalPadding.calculateEndPadding(layoutDirection),
        top = contentPadding.calculateTopPadding(),
        bottom = contentPadding.calculateBottomPadding() + bottomInset,
    )
    PullRefresh(
        isRefreshing = pager.isRefreshing,
        onRefresh = { pager.refresh(scope) },
        modifier = modifier.fillMaxSize(),
    ) {
        when {
            pager.isLoading && pager.items.isEmpty() -> PaddedBox(listPadding, header) {
                SkeletonFeedList(modifier = Modifier.fillMaxSize())
            }
            pager.error != null && pager.items.isEmpty() -> PaddedBox(listPadding, header) {
                ErrorView(pager.error.orEmpty(), onRetry = { pager.retry(scope) })
            }
            pager.items.isEmpty() -> PaddedBox(listPadding, header) { EmptyView("这里暂时没有内容，下拉刷新试试") }
            feedLayout == HOME_FEED_LAYOUT_WATERFALL -> BoxWithConstraints(Modifier.fillMaxSize()) {
                val columns = waterfallColumnCount(maxWidth)
                LazyVerticalStaggeredGrid(
                    state = gridState,
                    columns = StaggeredGridCells.Fixed(columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = gridPadding,
                    verticalItemSpacing = 10.dp,
                ) {
                    if (header != null) {
                        item(key = "paged_header", span = StaggeredGridItemSpan.FullLine) { header() }
                    }
                    items(pager.items, key = { it.linkId }) { link ->
                        WaterfallFeedCard(
                            link = link,
                            onClick = { onOpenPost(link.linkId) },
                            onUserClick = { if (link.user.userId.isNotBlank()) onOpenUser(link.user.userId) },
                            onTopicClick = onOpenTopic,
                            onImageClick = onImageClick,
                            modifier = Modifier.padding(halfHorizontalPadding),
                        )
                    }
                    item(key = "paged_footer", span = StaggeredGridItemSpan.FullLine) {
                        PagerFooter(pager)
                    }
                }
            }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (header != null) {
                    item(key = "paged_header") { header() }
                }
                items(pager.items, key = { it.linkId }) { link ->
                    FeedCard(
                        link = link,
                        onClick = { onOpenPost(link.linkId) },
                        onUserClick = { if (link.user.userId.isNotBlank()) onOpenUser(link.user.userId) },
                        onTopicClick = onOpenTopic,
                        onImageClick = onImageClick,
                        modifier = Modifier.padding(itemHorizontalPadding),
                    )
                }
                item(key = "paged_footer") {
                    PagerFooter(pager, modifier = Modifier.padding(itemHorizontalPadding))
                }
            }
        }
    }
}

/** 状态占位视图需要避开顶部标题栏区域，同时保持可下拉刷新；有 [header] 时先显示在占位内容上方。 */
@Composable
private fun PaddedBox(
    contentPadding: PaddingValues,
    header: (@Composable () -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    PullablePlaceholder(contentPadding = contentPadding) {
        if (header == null) {
            content()
        } else {
            Column(Modifier.fillMaxSize()) {
                header()
                Box(Modifier.fillMaxWidth().weight(1f), content = content)
            }
        }
    }
}

/** 分页页脚：加载中 / 加载失败重试 / 自动触底加载 / 到底提示。 */
@Composable
fun PagerFooter(pager: PagedList<*>, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    Box(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            pager.isLoadingMore -> InfiniteProgressIndicator(size = 24.dp, color = MiuixTheme.colorScheme.primary)
            pager.error != null -> ActionTextButton(
                text = "加载失败，点击重试",
                onClick = { pager.loadMore(scope) },
                primary = true,
            )
            pager.hasMore -> {
                LaunchedEffect(pager.items.size) { pager.loadMore(scope) }
                Text(
                    text = "正在加载更多…",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                )
            }
            else -> Text(
                text = "— 已经到底啦 —",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
        }
    }
}
