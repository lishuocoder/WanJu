package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.GameLibraryItem
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.PullRefresh
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatCount
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 游戏库分类 Tab：拥有游戏（/game/owned_game/game_list，需登录）与热门游戏（/game/owned_game/hot_list）。 */
private data class GameLibraryTab(val label: String, val key: String)

private val GAME_LIBRARY_TABS = listOf(
    GameLibraryTab("拥有游戏", "owned"),
    GameLibraryTab("热门游戏", "hot"),
)

private const val GAME_LIBRARY_PAGE_SIZE = 40

/**
 * 游戏库页（入口：「我的」页功能卡片的「游戏库」）：
 * 「拥有游戏」读取 /game/owned_game/game_list（需登录且账号绑定 Steam），「热门游戏」读取 /game/owned_game/hot_list（匿名可读）；
 * 两个 Tab 都是每页 40 条的 offset 分页列表，卡片展示封面、评分、关注数与价格（免费 / 现价 / 原价划线 / 折扣），
 * 已拥有的游戏在封面左上角标「已拥有」；点击卡片进入游戏详情页（关注 / 取消关注在详情页）。
 */
@Composable
fun GameLibraryPage(navigator: AppNavigator) {
    val userId = Graph.session.profile?.userId
    SubPageScaffold(
        title = "游戏库",
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            GameLibraryContent(userId = userId, navigator = navigator)
        }
    }
}

@Composable
private fun GameLibraryContent(userId: String?, navigator: AppNavigator) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeTab = tabIndex.coerceIn(0, GAME_LIBRARY_TABS.lastIndex)
    val tab = GAME_LIBRARY_TABS[safeTab]

    Column(Modifier.fillMaxSize()) {
        AppTabRow(
            tabs = GAME_LIBRARY_TABS.map { it.label },
            selectedTabIndex = safeTab,
            onTabSelected = { tabIndex = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        )
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (tab.key == "owned" && userId == null) {
                LoginRequiredView(
                    message = "登录后可查看你拥有的 Steam 游戏",
                    actionText = "登录 / 注册",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else {
                GameLibraryList(tabKey = tab.key, userId = userId, navigator = navigator)
            }
        }
    }
}

@Composable
private fun GameLibraryList(tabKey: String, userId: String?, navigator: AppNavigator) {
    val repo = Graph.repo
    val scope = rememberCoroutineScope()
    val bottomInset = LocalBottomContentInset.current
    // 切换 Tab 或账号变化时重建分页状态，避免「拥有游戏」残留上一个账号的数据
    val pager = remember(tabKey, userId) {
        PagedList<GameLibraryItem>(
            keyOf = { it.steamAppId.takeIf { id -> id > 0L } ?: it.appId },
        ) { key ->
            val offset = key?.toIntOrNull() ?: 0
            val page = if (tabKey == "owned") {
                repo.ownedGames(offset = offset, limit = GAME_LIBRARY_PAGE_SIZE)
            } else {
                repo.hotGames(offset = offset, limit = GAME_LIBRARY_PAGE_SIZE)
            }
            val hasMore = page.hasMore && page.items.isNotEmpty()
            PageResult(
                items = page.items,
                nextKey = if (hasMore) (offset + page.items.size).toString() else null,
                hasMore = hasMore,
            )
        }
    }
    LaunchedEffect(pager) { pager.initialLoad() }

    when {
        pager.isLoading && pager.items.isEmpty() -> LoadingView()
        pager.error != null && pager.items.isEmpty() -> ErrorView(
            message = pager.error.orEmpty(),
            onRetry = { pager.retry(scope) },
        )
        pager.items.isEmpty() -> EmptyView(
            if (tabKey == "owned") {
                "还没有拥有游戏\n绑定 Steam 账号后，你拥有的游戏会显示在这里"
            } else {
                "暂无热门游戏"
            },
        )
        else -> PullRefresh(
            isRefreshing = pager.isRefreshing,
            onRefresh = { pager.refresh(scope) },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = 4.dp,
                    bottom = 20.dp + bottomInset,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = pager.items,
                    key = { "game_${it.steamAppId.takeIf { id -> id > 0L } ?: it.appId}" },
                ) { item ->
                    GameLibraryRow(
                        item = item,
                        onClick = {
                            navigator.push(
                                Screen.Game(
                                    appId = item.steamAppId.takeIf { it > 0L } ?: item.appId,
                                    name = item.name,
                                    gameType = item.gameType,
                                ),
                            )
                        },
                    )
                }
                item(key = "game_library_footer") { PagerFooter(pager) }
            }
        }
    }
}

@Composable
private fun GameLibraryRow(item: GameLibraryItem, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                XImage(
                    url = item.image.ifBlank { item.icon },
                    modifier = Modifier.width(124.dp).height(70.dp),
                    cornerRadius = 10.dp,
                    contentDescription = item.name.ifBlank { "游戏封面" },
                )
                if (item.owned) {
                    Text(
                        text = "已拥有",
                        style = MiuixTheme.textStyles.footnote2,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onPrimary,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.primary)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.name.ifBlank { "游戏 #${item.appId}" },
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.score.isNotBlank()) {
                        Text(
                            text = "${item.score} 分",
                            style = MiuixTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                            maxLines = 1,
                        )
                    }
                    if (item.followNum > 0) {
                        if (item.score.isNotBlank()) {
                            Text(
                                text = " · ",
                                style = MiuixTheme.textStyles.footnote2,
                                color = colors.onBackgroundVariant,
                            )
                        }
                        Text(
                            text = "${formatCount(item.followNum)} 人关注",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val hasPriceRow = item.isFree || item.priceCurrent.isNotBlank()
                if (hasPriceRow) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isFree) {
                            Text(
                                text = "免费",
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                        } else {
                            Text(
                                text = "¥${item.priceCurrent}",
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                            if (item.priceInitial.isNotBlank() && item.priceInitial != item.priceCurrent) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "¥${item.priceInitial}",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onBackgroundVariant,
                                    textDecoration = TextDecoration.LineThrough,
                                    maxLines = 1,
                                )
                            }
                            if (item.discount > 0) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "-${item.discount}%",
                                    style = MiuixTheme.textStyles.footnote2,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onPrimary,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.primary)
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
