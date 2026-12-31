package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.GameLibraryItem
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.WishlistGame
import com.littleblackbox.app.data.filterWishlistGames
import com.littleblackbox.app.data.toLibraryItem
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.PullRefresh
import com.littleblackbox.app.ui.components.SingleLineInput
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 游戏库分类 Tab：拥有游戏（/game/owned_game/game_list，需登录）、心愿单（本机保存，需登录）、热门游戏（/game/owned_game/hot_list）。 */
private data class GameLibraryTab(val label: String, val key: String)

private val GAME_LIBRARY_TABS = listOf(
    GameLibraryTab("拥有游戏", "owned"),
    GameLibraryTab("心愿单", "wishlist"),
    GameLibraryTab("热门游戏", "hot"),
)

private const val GAME_LIBRARY_PAGE_SIZE = 40

/**
 * 游戏库页（入口：「我的」页功能卡片的「游戏库」）：
 * - 「拥有游戏」读取 /game/owned_game/game_list（需登录且账号绑定 Steam），「热门游戏」读取 /game/owned_game/hot_list（匿名可读），
 *   都是每页 40 条的 offset 分页列表；
 * - 「心愿单」展示本机保存的、已加入心愿单的游戏（需登录）：可按游戏名搜索过滤，没找到时可以「在全站搜索」游戏并直接加入心愿单；
 * 卡片展示封面、评分、心愿单人数与价格（免费 / 现价 / 原价划线 / 折扣），已拥有的游戏在封面左上角标「已拥有」；
 * 点击卡片进入游戏详情页（加入 / 移出心愿单在详情页操作）。
 */
@Composable
fun GameLibraryPage(navigator: AppNavigator) {
    SubPageScaffold(
        title = "游戏库",
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            GameLibraryContent(navigator = navigator)
        }
    }
}

@Composable
private fun GameLibraryContent(navigator: AppNavigator) {
    val session = Graph.session
    val loggedIn = session.isLoggedIn
    val userId = session.profile?.userId
    val ownerId = session.heyboxId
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
            when {
                tab.key == "owned" && !loggedIn -> LoginRequiredView(
                    message = "登录后可查看你拥有的 Steam 游戏",
                    actionText = "登录 / 注册",
                    onLogin = { navigator.push(Screen.Login) },
                )
                tab.key == "wishlist" && !loggedIn -> LoginRequiredView(
                    message = "登录后可查看和管理你的心愿单",
                    actionText = "登录 / 注册",
                    onLogin = { navigator.push(Screen.Login) },
                )
                tab.key == "wishlist" -> WishlistTab(ownerId = ownerId, navigator = navigator)
                else -> GameLibraryList(tabKey = tab.key, userId = userId, navigator = navigator)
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
                    val target = Screen.Game(
                        appId = item.steamAppId.takeIf { it > 0L } ?: item.appId,
                        name = item.name,
                        gameType = item.gameType,
                    )
                    GameLibraryRow(
                        item = item,
                        target = target,
                        onClick = { navigator.push(target) },
                    )
                }
                item(key = "game_library_footer") { PagerFooter(pager) }
            }
        }
    }
}

/**
 * 心愿单 Tab：展示本机保存的、已加入心愿单的游戏（按账号隔离，最近加入的在前），支持按中英文名搜索过滤；
 * 搜索时可点「在全站搜索」调用综合搜索（search_type=game）查找游戏，并在结果里直接点「加入」加入心愿单。
 */
@Composable
private fun WishlistTab(ownerId: String, navigator: AppNavigator) {
    val wishlist = Graph.wishlist
    val repo = Graph.repo
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val colors = MiuixTheme.colorScheme
    val bottomInset = LocalBottomContentInset.current
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    val keyword = query.trim()
    // 直接读心愿单状态：加入 / 移出后列表、「已加入」标记会自动刷新
    val saved = remember(wishlist.items, ownerId) { filterWishlistGames(wishlist.items, ownerId) }
    val matched = remember(wishlist.items, ownerId, keyword) {
        filterWishlistGames(wishlist.items, ownerId, keyword)
    }
    val savedKeys = remember(saved) { saved.map { it.key }.toSet() }

    // 全站搜索状态：remoteQuery 记录这次搜索结果对应的关键词
    var remoteQuery by remember { mutableStateOf("") }
    var remoteResults by remember { mutableStateOf<List<GameLibraryItem>>(emptyList()) }
    var remoteLoading by remember { mutableStateOf(false) }
    var remoteError by remember { mutableStateOf<String?>(null) }
    var remoteAttempt by remember { mutableIntStateOf(0) }
    var addingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }

    // 关键词变了，之前的全站搜索结果不再对应当前输入，清掉
    LaunchedEffect(keyword) {
        if (keyword != remoteQuery) {
            remoteQuery = ""
            remoteResults = emptyList()
            remoteError = null
            remoteLoading = false
        }
    }

    fun runRemoteSearch() {
        if (keyword.isEmpty() || remoteLoading) return
        remoteQuery = keyword
        remoteAttempt += 1
    }

    LaunchedEffect(remoteQuery, remoteAttempt) {
        if (remoteQuery.isEmpty()) return@LaunchedEffect
        remoteLoading = true
        remoteError = null
        try {
            remoteResults = repo.searchGames(remoteQuery, offset = 0, limit = 20).items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            remoteError = e.userMessage()
            remoteResults = emptyList()
        } finally {
            remoteLoading = false
        }
    }

    fun addToWishlist(item: GameLibraryItem) {
        val targetId = item.steamAppId.takeIf { it > 0L } ?: item.appId
        val key = "${item.gameType}_$targetId"
        if (ownerId.isBlank() || addingKeys.contains(key)) return
        addingKeys = addingKeys + key
        scope.launch {
            try {
                repo.followGame(targetId, true)
                wishlist.add(
                    WishlistGame(
                        owner = ownerId,
                        appId = item.appId,
                        steamAppId = targetId,
                        name = item.name,
                        image = item.image,
                        icon = item.icon,
                        score = item.score,
                        isFree = item.isFree,
                        priceCurrent = item.priceCurrent,
                        priceInitial = item.priceInitial,
                        discount = item.discount,
                        gameType = item.gameType,
                        addedAt = System.currentTimeMillis(),
                    ),
                )
                toast("已加入心愿单")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(e.userMessage())
            } finally {
                addingKeys = addingKeys - key
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(top = 8.dp, bottom = 6.dp),
        ) {
            TextField(
                state = queryState,
                modifier = Modifier.fillMaxWidth(),
                colors = TextFieldDefaults.textFieldColors(backgroundColor = colors.surfaceContainerHigh),
                cornerRadius = 16.dp,
                label = "搜索心愿单游戏",
                useLabelAsPlaceholder = true,
                lineLimits = SingleLineInput,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { if (keyword.isNotEmpty() && matched.isEmpty()) runRemoteSearch() },
                leadingIcon = {
                    MiuixIcon(
                        MiuixIcons.Symbol.Search,
                        null,
                        Modifier
                            .padding(start = 14.dp, end = 8.dp)
                            .size(20.dp),
                        colors.primary,
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHighest)
                                .clickable { queryState.clearText() },
                            contentAlignment = Alignment.Center,
                        ) {
                            MiuixIcon(
                                MiuixIcons.Symbol.SearchBoxClear,
                                "清空搜索词",
                                Modifier.size(15.dp),
                                colors.onBackgroundVariant,
                            )
                        }
                    }
                },
            )
        }
        if (saved.isEmpty() && keyword.isEmpty() && remoteQuery.isEmpty()) {
            EmptyView("心愿单还是空的\n在游戏详情页点击「加入心愿单」后，游戏会出现在这里")
        } else {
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
                if (matched.isNotEmpty()) {
                    item(key = "wishlist_count") {
                        Text(
                            text = if (keyword.isEmpty()) "共 ${matched.size} 款心愿单游戏" else "心愿单里找到 ${matched.size} 款",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    items(matched, key = { "wish_${it.key}" }) { game ->
                        val target = Screen.Game(
                            appId = game.steamAppId.takeIf { it > 0L } ?: game.appId,
                            name = game.name,
                            gameType = game.gameType,
                        )
                        GameLibraryRow(
                            item = game.toLibraryItem(),
                            target = target,
                            onClick = { navigator.push(target) },
                        )
                    }
                }
                if (keyword.isNotEmpty() && matched.isEmpty()) {
                    item(key = "wishlist_no_match") {
                        Text(
                            text = "心愿单里没有找到「$keyword」",
                            style = MiuixTheme.textStyles.footnote1,
                            color = colors.onBackgroundVariant,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 14.dp),
                        )
                    }
                }
                if (keyword.isNotEmpty() && remoteQuery != keyword) {
                    item(key = "wishlist_remote_entry") {
                        Card(modifier = Modifier.fillMaxWidth(), onClick = { runRemoteSearch() }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MiuixIcon(MiuixIcons.Symbol.Search, null, Modifier.size(18.dp), colors.primary)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "在全站搜索「$keyword」并加入心愿单",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = colors.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                MiuixIcon(
                                    MiuixIcons.Symbol.ChevronForward,
                                    null,
                                    Modifier.size(16.dp),
                                    colors.onBackgroundVariant,
                                )
                            }
                        }
                    }
                }
                if (remoteQuery.isNotEmpty()) {
                    item(key = "wishlist_remote_header") {
                        Text(
                            text = "全站搜索结果 · 点「加入」加入心愿单",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                    if (remoteLoading) {
                        item(key = "wishlist_remote_loading") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                InfiniteProgressIndicator(size = 22.dp, color = colors.primary)
                            }
                        }
                    } else if (remoteError != null) {
                        item(key = "wishlist_remote_error") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = remoteError.orEmpty(),
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = colors.onBackgroundVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(8.dp))
                                PrimaryButton(text = "重试", onClick = { runRemoteSearch() }, minHeight = 34.dp)
                            }
                        }
                    } else if (remoteResults.isEmpty()) {
                        item(key = "wishlist_remote_empty") {
                            Text(
                                text = "全站没有找到「$remoteQuery」相关游戏",
                                style = MiuixTheme.textStyles.footnote1,
                                color = colors.onBackgroundVariant,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 14.dp),
                            )
                        }
                    } else {
                        items(
                            items = remoteResults,
                            key = { "remote_${it.gameType}_${it.steamAppId}_${it.appId}" },
                        ) { item ->
                            val targetId = item.steamAppId.takeIf { it > 0L } ?: item.appId
                            val key = "${item.gameType}_$targetId"
                            val gameTarget = Screen.Game(
                                appId = targetId,
                                name = item.name,
                                gameType = item.gameType,
                            )
                            WishlistSearchRow(
                                item = item,
                                target = gameTarget,
                                added = savedKeys.contains(key),
                                busy = addingKeys.contains(key),
                                onClick = { navigator.push(gameTarget) },
                                onAdd = { addToWishlist(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 全站搜索结果行：封面、名称、评分与价格，右侧「加入」按钮把该游戏加入心愿单。 */
@Composable
private fun WishlistSearchRow(
    item: GameLibraryItem,
    target: Screen?,
    added: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
    onAdd: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    Card(
        modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
        onClick = { transition.openFromCard(target, cardBounds, onClick) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XImage(
                url = item.image.ifBlank { item.icon },
                modifier = Modifier.width(100.dp).height(56.dp),
                cornerRadius = 10.dp,
                contentDescription = item.name.ifBlank { "游戏封面" },
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.name.ifBlank { "游戏 #${item.appId}" },
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.score.isNotBlank()) {
                        Text(
                            text = "${item.score} 分",
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    if (item.isFree) {
                        Text(
                            text = "免费",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            maxLines = 1,
                        )
                    } else if (item.priceCurrent.isNotBlank()) {
                        Text(
                            text = "¥${item.priceCurrent}",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            maxLines = 1,
                        )
                        if (item.discount > 0) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "-${item.discount}%",
                                style = MiuixTheme.textStyles.footnote2,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            if (added) {
                Text(
                    text = "已加入",
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onBackgroundVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            } else {
                PrimaryButton(
                    text = if (busy) "加入中…" else "加入",
                    onClick = onAdd,
                    enabled = !busy,
                    minHeight = 32.dp,
                )
            }
        }
    }
}

@Composable
private fun GameLibraryRow(item: GameLibraryItem, target: Screen?, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    Card(
        modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
        onClick = { transition.openFromCard(target, cardBounds, onClick) },
    ) {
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
                            text = "${formatCount(item.followNum)} 人在心愿单",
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
