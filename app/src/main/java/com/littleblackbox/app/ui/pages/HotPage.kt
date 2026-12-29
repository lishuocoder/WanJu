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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.HotTopic
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.SkeletonFeedList
import com.littleblackbox.app.ui.components.TopicIconTile
import com.littleblackbox.app.ui.components.collapsibleHeader
import com.littleblackbox.app.ui.components.rememberHideHeaderConnection
import com.littleblackbox.app.ui.components.rememberHideHeaderState
import com.littleblackbox.app.ui.rememberLoad
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

/**
 * 热榜 Tab：取社区目录里的 latest_hot_topics，按热度值从高到低排列。
 * 顶栏跟随「设置 → 显示顶栏」开关，向下滚动自动收起、反向滚动恢复；点击话题进入话题详情页。
 */
@Composable
fun HotPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val ui = Graph.ui.state
    val handle = rememberLoad("hot_topics") { repo.hotTopics() }
    val bottomInset = LocalBottomContentInset.current
    val showTopBar = ui.showTopAppBar
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hideState = rememberHideHeaderState()
    val hideConnection = rememberHideHeaderConnection(hideState, enabled = showTopBar)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (showTopBar) {
                Box(Modifier.fillMaxWidth().collapsibleHeader(hideState)) {
                    TopAppBar(
                            title = "热榜",
                            largeTitle = "热榜",
                        )
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
        containerColor = MiuixTheme.colorScheme.surface,
    ) { inner ->
        // 顶栏展开时 inner.top 是顶栏高度（miuix TopAppBar 自带状态栏 inset）；顶栏收起后 miuix Scaffold 会把它归 0，
        // 列表直接铺到屏幕最顶端、滚动时从透明状态栏下方穿过。
        // 设置里关闭顶栏时把状态栏高度并入列表顶部留白，滚动时内容同样能进入状态栏下方（保持沉浸效果一致）。
        val topInset = if (showTopBar) inner.calculateTopPadding() else 0.dp
        val extraTop = if (showTopBar) 0.dp else statusTop
        Box(Modifier.fillMaxSize().nestedScroll(hideConnection)) {
            Column(Modifier.fillMaxSize().padding(top = topInset)) {
                when (val state = handle.state) {
                    LoadState.Loading -> SkeletonFeedList(
                        modifier = Modifier.fillMaxSize().padding(top = extraTop),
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
                                    top = 10.dp + extraTop,
                                    bottom = 24.dp + bottomInset,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                item(key = "hot_tip") {
                                    Text(
                                        text = "社区话题热度榜 · 按当前热度值排序",
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                    )
                                }
                                itemsIndexed(
                                    items = topics,
                                    key = { _, item -> "hot_${item.topic.topicId}" },
                                ) { index, item ->
                                    HotTopicCard(
                                        rank = index + 1,
                                        item = item,
                                        onClick = { navigator.push(Screen.Topic(item.topic.topicId, item.topic.name)) },
                                    )
                                }
                            }
                        }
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
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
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
