package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.BackIconButton
import com.littleblackbox.app.ui.components.LocalImagePreviewHost
import com.littleblackbox.app.ui.components.PagedFeedList
import com.littleblackbox.app.ui.components.collapsibleHeader
import com.littleblackbox.app.ui.components.nonTopWindowInsets
import com.littleblackbox.app.ui.components.rememberHideHeaderConnection
import com.littleblackbox.app.ui.components.rememberHideHeaderState
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 社区详情页：
 * - 「最新」使用 /bbs/app/topic/feeds（offset 翻页，非确定性）
 * - 「头条」使用 /bbs/app/topic/feeds/news（lastval 游标翻页，确定性）
 */
@Composable
fun TopicDetailPage(topicId: Long, topicName: String, navigator: AppNavigator) {
    val repo = Graph.repo
    var tab by rememberSaveable(topicId) { mutableIntStateOf(0) }
    // 社区帖子里点击图片同样直接全屏预览（多图可左右滑动），不必先进入帖子
    val imagePreviewHost = LocalImagePreviewHost.current

    val latestPager = remember(topicId) {
        PagedList<LinkItem>(keyOf = { it.linkId }) { key ->
            val offset = key?.toIntOrNull() ?: 0
            val (items, more) = repo.topicFeeds(topicId, offset)
            val hasMore = more && items.isNotEmpty()
            PageResult(
                items = items,
                nextKey = if (hasMore) (offset + items.size).toString() else null,
                hasMore = hasMore,
            )
        }
    }
    val newsPager = remember(topicId) {
        PagedList<LinkItem>(keyOf = { it.linkId }) { key ->
            val (items, lastval) = repo.topicNews(topicId, key.orEmpty())
            val hasMore = items.isNotEmpty() && lastval.isNotBlank() && lastval != key
            PageResult(
                items = items,
                nextKey = if (hasMore) lastval else null,
                hasMore = hasMore,
            )
        }
    }

    val hideState = rememberHideHeaderState()
    val hideConnection = rememberHideHeaderConnection(hideState)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            // 标题栏 + Tab 一起随列表滚动方向隐藏/恢复
            Box(Modifier.fillMaxWidth().collapsibleHeader(hideState)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MiuixTheme.colorScheme.surface),
                ) {
                    SmallTopAppBar(
                        title = topicName.ifBlank { "社区" },
                        navigationIcon = { BackIconButton { navigator.pop() } },
                    )
                    AppTabRow(
                        tabs = listOf("最新", "头条"),
                        selectedTabIndex = tab,
                        onTabSelected = { tab = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
                    )
                }
            }
        },
        contentWindowInsets = nonTopWindowInsets(),
        containerColor = MiuixTheme.colorScheme.surface,
    ) { inner ->
        Box(Modifier.fillMaxSize().nestedScroll(hideConnection)) {
            Box(Modifier.fillMaxSize().padding(inner)) {
                val pager = if (tab == 0) latestPager else newsPager
                PagedFeedList(
                    pager = pager,
                    onOpenPost = { navigator.push(Screen.Post(it)) },
                    onOpenUser = { navigator.push(Screen.User(it)) },
                    onOpenTopic = { navigator.push(Screen.Topic(it.topicId, it.name)) },
                    onImageClick = { images, index -> imagePreviewHost.show(images, index) },
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
                )
            }
        }
    }
}
