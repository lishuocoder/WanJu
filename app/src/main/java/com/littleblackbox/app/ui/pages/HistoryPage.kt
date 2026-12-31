package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.VisitHistoryItem
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.PullRefresh
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatTime
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.rememberToaster
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 浏览历史分类 Tab（对应接口 type 参数）：全部 / 内容 / 游戏 / 数据库。 */
private data class HistoryTab(val label: String, val type: String)

private val HISTORY_TABS = listOf(
    HistoryTab("全部", "all"),
    HistoryTab("内容", "link"),
    HistoryTab("游戏", "game"),
    HistoryTab("数据库", "wiki_article"),
)

private const val HISTORY_PAGE_SIZE = 30

/** 浏览历史日期分组标题：今天 / 昨天 / M月d日（当年）/ yyyy年M月d日（跨年）。 */
internal fun historyDateLabel(date: LocalDate, today: LocalDate): String = when {
    date == today -> "今天"
    date == today.minusDays(1) -> "昨天"
    date.year == today.year -> "${date.monthValue}月${date.dayOfMonth}日"
    else -> "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
}

/** 把秒级（或毫秒级）时间戳转为本地日期。 */
internal fun historyDateKey(timestampSeconds: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate {
    val millis = if (timestampSeconds < 100_000_000_000L) timestampSeconds * 1000L else timestampSeconds
    return Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
}

/** 浏览历史列表行：日期分组标题或一条记录。 */
internal sealed interface HistoryRow {
    data class Header(val label: String) : HistoryRow
    data class Entry(val item: VisitHistoryItem) : HistoryRow
}

/** 把按时间倒序的浏览记录整理成带日期分组标题的行（相邻同一天的条目共用一个标题）。 */
internal fun buildHistoryRows(
    items: List<VisitHistoryItem>,
    today: LocalDate,
    zone: ZoneId = ZoneId.systemDefault(),
): List<HistoryRow> {
    val rows = ArrayList<HistoryRow>(items.size + 4)
    var lastDate: LocalDate? = null
    items.forEach { item ->
        val date = if (item.timestamp > 0L) historyDateKey(item.timestamp, zone) else null
        if (date != null && date != lastDate) {
            rows.add(HistoryRow.Header(historyDateLabel(date, today)))
            lastDate = date
        }
        rows.add(HistoryRow.Entry(item))
    }
    return rows
}

/** 浏览记录点击后的目标页面：帖子进详情、游戏进游戏详情，数据库等暂不支持打开时返回 null。 */
internal fun historyTarget(item: VisitHistoryItem): Screen? = when (item.type) {
    "link" -> item.linkId.takeIf { it > 0L }?.let { Screen.Post(it) }
    "game" -> item.steamAppId.takeIf { it > 0L }?.let {
        Screen.Game(
            appId = it,
            name = item.title,
            gameType = if (item.gameType.equals("console", ignoreCase = true)) "console" else "pc",
        )
    }
    else -> null
}

/**
 * 浏览历史页（云端记录，需要登录）：
 * 读取 /bbs/app/profile/history/visit，按「全部 / 内容 / 游戏 / 数据库」分类分页展示，
 * 同一日期的记录按「今天 / 昨天 / 日期」分组；点击帖子进详情、点击游戏进游戏详情页。
 */
@Composable
fun HistoryPage(navigator: AppNavigator) {
    val profile = Graph.session.profile

    SubPageScaffold(
        title = "浏览历史",
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (profile == null) {
                LoginRequiredView(
                    message = "登录后可查看云端同步的浏览历史",
                    actionText = "登录 / 注册",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else {
                HistoryContent(userId = profile.userId, navigator = navigator)
            }
        }
    }
}

@Composable
private fun HistoryContent(userId: String, navigator: AppNavigator) {
    val repo = Graph.repo
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val bottomInset = LocalBottomContentInset.current
    var tabIndex by remember(userId) { mutableIntStateOf(0) }
    val safeTab = tabIndex.coerceIn(0, HISTORY_TABS.lastIndex)
    val tab = HISTORY_TABS[safeTab]

    val pager = remember(userId, safeTab) {
        PagedList<VisitHistoryItem>(keyOf = { it.rowKey }) { key ->
            val offset = key?.toIntOrNull() ?: 0
            val page = repo.visitHistory(type = tab.type, offset = offset, limit = HISTORY_PAGE_SIZE)
            val hasMore = page.hasMore && page.items.isNotEmpty()
            PageResult(
                items = page.items,
                nextKey = if (hasMore) (offset + page.items.size).toString() else null,
                hasMore = hasMore,
            )
        }
    }
    LaunchedEffect(pager) { pager.initialLoad() }

    Column(Modifier.fillMaxSize()) {
        AppTabRow(
            tabs = HISTORY_TABS.map { it.label },
            selectedTabIndex = safeTab,
            onTabSelected = { tabIndex = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                pager.isLoading && pager.items.isEmpty() -> LoadingView()
                pager.error != null && pager.items.isEmpty() -> ErrorView(
                    message = pager.error.orEmpty(),
                    onRetry = { pager.retry(scope) },
                )
                pager.items.isEmpty() -> EmptyView(
                    when (tab.type) {
                        "game" -> "还没有浏览过游戏\n看过的游戏详情会同步保存在这里"
                        "wiki_article" -> "还没有浏览过数据库内容"
                        "link" -> "还没有浏览过帖子或资讯"
                        else -> "还没有浏览记录\n登录后看过的帖子和游戏会同步保存在云端"
                    },
                )
                else -> {
                    val rows = remember(pager.items) { buildHistoryRows(pager.items, LocalDate.now()) }
                    PullRefresh(
                        isRefreshing = pager.isRefreshing,
                        onRefresh = { pager.refresh(scope) },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 20.dp + bottomInset),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                count = rows.size,
                                key = { index ->
                                    when (val row = rows[index]) {
                                        is HistoryRow.Header -> "h_${row.label}"
                                        is HistoryRow.Entry -> "e_${row.item.rowKey}"
                                    }
                                },
                            ) { index ->
                                when (val row = rows[index]) {
                                    is HistoryRow.Header -> Text(
                                        text = row.label,
                                        style = MiuixTheme.textStyles.footnote1,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp),
                                    )
                                    is HistoryRow.Entry -> {
                                        val target = historyTarget(row.item)
                                        HistoryRowCard(
                                            item = row.item,
                                            target = target,
                                            onClick = {
                                                if (target != null) {
                                                    navigator.push(target)
                                                } else {
                                                    toast(
                                                        if (row.item.type == "wiki_article") "数据库内容暂不支持在应用内打开"
                                                        else "这条记录暂不支持在应用内打开",
                                                    )
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                            item(key = "history_footer") { PagerFooter(pager) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRowCard(item: VisitHistoryItem, target: Screen?, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    Card(
        modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
        onClick = { transition.openFromCard(target, cardBounds, onClick) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XImage(
                url = item.image,
                modifier = Modifier.width(84.dp).height(60.dp),
                cornerRadius = 10.dp,
                contentDescription = if (item.type == "game") "游戏封面" else "内容缩略图",
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                EmojiText(
                    text = item.title.ifBlank {
                        when (item.type) {
                            "game" -> "游戏 #${item.steamAppId}"
                            else -> "帖子 #${item.linkId}"
                        }
                    },
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                val meta = buildList {
                    when (item.type) {
                        "game" -> add("游戏")
                        "wiki_article" -> add("数据库")
                        "link" -> add("内容")
                    }
                    if (item.type != "game" && item.extraTag.isNotBlank()) add(item.extraTag)
                    val time = formatTime(item.timestamp)
                    if (time.isNotBlank()) add(time)
                }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
