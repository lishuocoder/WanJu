package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.SearchFoundItem
import com.littleblackbox.app.data.SearchFoundWord
import com.littleblackbox.app.data.SearchItem
import com.littleblackbox.app.data.SearchWelcome
import com.littleblackbox.app.data.SearchWelcomeList
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.data.UserBrief
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.FeedCard
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.SingleLineInput
import com.littleblackbox.app.ui.components.SkeletonBox
import com.littleblackbox.app.ui.components.SkeletonFeedList
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.rememberToaster
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextFieldDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 搜索结果条目的稳定 key（用于分页去重）。 */
private fun searchItemKey(item: SearchItem): String = when (item) {
    is SearchItem.LinkResult -> "link_${item.link.linkId}"
    is SearchItem.UserResult -> "user_${item.user.userId.ifBlank { item.user.username }}"
    is SearchItem.TextResult -> "text_${item.text}_${item.summary.take(12)}"
}

/** 将文本中与 [keyword] 匹配的片段（忽略大小写）着色加粗，用于联想词高亮。 */
private fun highlightKeyword(text: String, keyword: String, color: Color): AnnotatedString {
    if (keyword.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        var cursor = 0
        while (cursor < text.length) {
            val index = text.indexOf(keyword, cursor, ignoreCase = true)
            if (index < 0) {
                append(text.substring(cursor))
                break
            }
            if (index > cursor) append(text.substring(cursor, index))
            withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
                append(text.substring(index, index + keyword.length))
            }
            cursor = index + keyword.length
        }
    }
}

/** 热榜序号回退色（接口未给 index_color 时）：1 蓝、2 绿、3 橙、4 及之后为灰。 */
private val RANK_COLOR_BLUE = Color(0xFF4E93C6)
private val RANK_COLOR_GREEN = Color(0xFF5CBB46)
private val RANK_COLOR_ORANGE = Color(0xFFE8862D)
private val RANK_COLOR_GRAY = Color(0xFF767D7B)

/** 解析接口返回的 #RRGGBB / #AARRGGBB 颜色；格式不合法时返回 null（不崩溃）。 */
private fun parseHexColor(raw: String): Color? {
    val hex = raw.trim().removePrefix("#")
    if (hex.length != 6 && hex.length != 8) return null
    val value = hex.toLongOrNull(16) ?: return null
    return if (hex.length == 6) Color(0xFF000000L or value) else Color(value)
}

/** 热榜序号颜色：优先接口 index_color 的起始色，其次结束色，缺失时按名次回退。 */
private fun rankColor(item: SearchFoundItem, rank: Int): Color {
    parseHexColor(item.indexStartColor)?.let { return it }
    parseHexColor(item.indexEndColor)?.let { return it }
    return when (rank) {
        1 -> RANK_COLOR_BLUE
        2 -> RANK_COLOR_GREEN
        3 -> RANK_COLOR_ORANGE
        else -> RANK_COLOR_GRAY
    }
}

/** 条目右侧小标签（史低 / 热门等）的底色画刷：优先接口渐变色，缺失时按标签文字回退。 */
private fun tagBrush(item: SearchFoundItem): Brush {
    val start = parseHexColor(item.tagStartColor)
    val end = parseHexColor(item.tagEndColor)
    if (start != null && end != null) return Brush.linearGradient(listOf(start, end))
    if (start != null) return SolidColor(start)
    if (end != null) return SolidColor(end)
    val text = item.tag
    val (fallbackStart, fallbackEnd) = when {
        text.contains("史低") -> Color(0xFFD45FC4) to Color(0xFFA83A9C)
        text.contains("热门") -> Color(0xFF3BB3A6) to Color(0xFF24897E)
        else -> Color(0xFF8A8F8D) to Color(0xFF6B706E)
    }
    return Brush.linearGradient(listOf(fallbackStart, fallbackEnd))
}

/** 热榜分组标题：首个分组（黑盒热榜，接口 head_text 为空 / is_hot=true）统一显示为「黑盒热榜」。 */
private fun hotGroupTitle(group: SearchWelcomeList): String {
    return if (group.isHot || group.title.isBlank() || group.tabType == "fusion") "黑盒热榜" else group.title
}

/** 搜索历史默认折叠时展示的条数，超过该数量时提供「展开全部 / 收起」。 */
private const val HISTORY_COLLAPSED_COUNT = 6

/**
 * 搜索 Tab（参考小黑盒搜索页）：
 * - 顶部：全宽圆角搜索框（无返回箭头，输入法搜索键提交，清空按钮回到发现页）；
 * - 输入为空时展示搜索发现：搜索历史（圆角胶囊，数量过多可折叠，右上角垃圾桶清空）、搜索发现（双列词条 + 刷新）、
 *   热榜分组标签（统一 AppTabRow）与带序号色 / 缩略图 / 标签的榜单行；
 * - 输入关键词时展示防抖后的搜索联想词，点击直接搜索；
 * - 提交后展示分页搜索结果，支持综合 / 帖子 / 用户 / 话题类型切换（统一 AppTabRow）。
 * 热榜与搜索发现来自接口并缓存到本地，离线或接口失败时回退缓存。
 */
@Composable
fun SearchPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val history = Graph.searchHistory
    val toast = rememberToaster()
    val focusManager = LocalFocusManager.current
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var submitted by rememberSaveable { mutableStateOf("") }
    var typeIndex by rememberSaveable { mutableIntStateOf(0) }
    var seed by remember { mutableIntStateOf(0) }
    var selectedGroup by rememberSaveable { mutableIntStateOf(0) }
    val types = remember {
        listOf("综合" to "general", "帖子" to "link", "用户" to "user", "话题" to "hashtag")
    }

    // 输入联想
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var suggestLoading by remember { mutableStateOf(false) }

    // 搜索热榜 / 欢迎页（含本地缓存回退）
    var welcome by remember { mutableStateOf<SearchWelcome?>(history.welcome) }
    var welcomeLoading by remember { mutableStateOf(true) }
    var welcomeFromCache by remember { mutableStateOf(false) }
    var welcomeAttempt by remember { mutableIntStateOf(0) }

    // 搜索发现词条（含本地缓存回退）
    var foundWords by remember { mutableStateOf(history.foundWords) }
    var foundLoading by remember { mutableStateOf(history.foundWords.isEmpty()) }
    var foundAttempt by remember { mutableIntStateOf(0) }

    fun startSearch(keyword: String = query) {
        val q = keyword.trim()
        if (q.isEmpty()) return
        queryState.setTextAndPlaceCursorAtEnd(q)
        submitted = q
        seed += 1
        focusManager.clearFocus()
        history.add(q)
    }

    // 清空输入时回到搜索发现（历史 / 热搜）
    LaunchedEffect(query) {
        if (query.isBlank() && submitted.isNotEmpty()) submitted = ""
    }

    // 输入内容与已提交关键词不一致时，防抖 280ms 拉取联想词
    val trimmedQuery = query.trim()
    val showSuggestions = trimmedQuery.isNotEmpty() && trimmedQuery != submitted
    LaunchedEffect(trimmedQuery, showSuggestions) {
        if (!showSuggestions) {
            suggestions = emptyList()
            suggestLoading = false
            return@LaunchedEffect
        }
        delay(280)
        suggestLoading = true
        suggestions = repo.searchSuggestion(trimmedQuery)
        suggestLoading = false
    }

    // 拉取热榜：成功写入本地缓存，失败回退上次缓存
    LaunchedEffect(welcomeAttempt) {
        welcomeLoading = true
        val remote = runCatching { repo.searchWelcome() }.getOrNull()
        if (remote != null && (remote.hotWords.isNotEmpty() || remote.lists.isNotEmpty())) {
            history.cacheWelcome(remote)
            welcome = remote
            welcomeFromCache = false
        } else {
            val cached = history.welcome
            welcome = cached
            welcomeFromCache = cached != null
        }
        welcomeLoading = false
    }

    // 拉取搜索发现：成功写入缓存，失败回退缓存；手动刷新时给加载态和结果提示
    LaunchedEffect(foundAttempt) {
        val manual = foundAttempt > 0
        if (manual || foundWords.isEmpty()) foundLoading = true
        val previous = foundWords
        val remote = runCatching { repo.searchFoundWords() }.getOrNull()
        if (!remote.isNullOrEmpty()) {
            history.cacheFound(remote)
            foundWords = remote
        } else {
            foundWords = history.foundWords
        }
        foundLoading = false
        if (manual) {
            toast(
                when {
                    remote.isNullOrEmpty() -> "刷新失败，已保留上次内容"
                    remote == previous -> "搜索发现已是最新"
                    else -> "搜索发现已更新"
                },
            )
        }
    }

    // 每次搜索/切换类型都会创建新的分页器并自动加载
    val pager = remember(submitted, typeIndex, seed) {
        if (submitted.isBlank()) {
            null
        } else {
            PagedList<SearchItem>(keyOf = { searchItemKey(it) }) { key ->
                val offset = key?.toIntOrNull() ?: 0
                val page = repo.search(submitted, types[typeIndex].second, offset)
                val hasMore = page.hasMore && page.items.isNotEmpty()
                PageResult(
                    items = page.items,
                    nextKey = if (hasMore) (offset + page.items.size).toString() else null,
                    hasMore = hasMore,
                )
            }
        }
    }
    LaunchedEffect(pager) { pager?.initialLoad() }

    val colors = MiuixTheme.colorScheme
    val placeholder = welcome?.defaultQuery?.takeIf { it.isNotBlank() } ?: "搜索帖子、盒友、话题"

    Box(Modifier.fillMaxSize().background(colors.surface)) {
        Column(Modifier.fillMaxSize()) {
            // 顶部搜索栏：无返回键的全宽圆角搜索框（搜索键提交，清空按钮回到发现页）。
            // 搜索栏底色一直铺到透明状态栏下方（statusBarsPadding 仅给内容留出避让），与其它 Tab 一样 edge-to-edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp)
                    .padding(top = 10.dp, bottom = 8.dp),
            ) {
                TextField(
                    state = queryState,
                    modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.textFieldColors(
                        backgroundColor = colors.surfaceContainerHigh,
                    ),
                    cornerRadius = 16.dp,
                    label = placeholder,
                    useLabelAsPlaceholder = true,
                    lineLimits = SingleLineInput,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { startSearch() },
                    // miuix TextField 的图标槽自身没有内边距（贴边），这里给图标与清空按钮补上留白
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
            Box(Modifier.fillMaxWidth().weight(1f)) {
                val currentPager = pager
                when {
                    showSuggestions -> SuggestionList(
                        keyword = trimmedQuery,
                        suggestions = suggestions,
                        loading = suggestLoading,
                        onPick = { word -> startSearch(word) },
                    )
                    submitted.isBlank() || currentPager == null -> DiscoverSection(
                        historyItems = history.items,
                        welcome = welcome,
                        loading = welcomeLoading,
                        fromCache = welcomeFromCache,
                        foundWords = foundWords,
                        foundLoading = foundLoading,
                        selectedGroup = selectedGroup,
                        onSelectGroup = { selectedGroup = it },
                        onPick = { word -> startSearch(word) },
                        onOpenGame = { item -> navigator.push(Screen.Game(item.reportId, item.text, "pc")) },
                        onClearHistory = { history.clear() },
                        onRefreshFound = { foundAttempt += 1 },
                        onRetryWelcome = { welcomeAttempt += 1 },
                    )
                    else -> Column(Modifier.fillMaxSize()) {
                        AppTabRow(
                            tabs = types.map { it.first },
                            selectedTabIndex = typeIndex,
                            onTabSelected = { typeIndex = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .padding(top = 2.dp, bottom = 4.dp),
                        )
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            SearchResultList(
                                pager = currentPager,
                                onOpenPost = { navigator.push(Screen.Post(it)) },
                                onOpenUser = { user -> navigator.push(Screen.User(user.userId, user.displayName)) },
                                onOpenTopic = { navigator.push(Screen.Topic(it.topicId, it.name)) },
                                onTextClick = { text -> startSearch(text) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 搜索联想列表：首行始终提供「直接搜索当前关键词」，其余联想词在卡片内高亮匹配片段。 */
@Composable
private fun SuggestionList(
    keyword: String,
    suggestions: List<String>,
    loading: Boolean,
    onPick: (String) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val bottomInset = LocalBottomContentInset.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(top = 6.dp, bottom = 20.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth(), onClick = { onPick(keyword) }) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(MiuixIcons.Symbol.Search, null, Modifier.size(17.dp), colors.onPrimary)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = highlightKeyword("搜索 “$keyword”", keyword, colors.primary),
                    style = MiuixTheme.textStyles.subtitle,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "直接搜索",
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimary,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        if (loading && suggestions.isEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    InfiniteProgressIndicator(size = 24.dp, color = colors.primary)
                }
            }
        } else if (suggestions.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    suggestions.forEachIndexed { index, word ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(word) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MiuixIcon(
                                MiuixIcons.Symbol.Search,
                                null,
                                Modifier.size(15.dp),
                                colors.onBackgroundVariant,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = highlightKeyword(word, keyword, colors.primary),
                                style = MiuixTheme.textStyles.body2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (index != suggestions.lastIndex) {
                            HorizontalDivider(
                                color = colors.dividerLine,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultList(
    pager: PagedList<SearchItem>,
    onOpenPost: (Long) -> Unit,
    onOpenUser: (UserBrief) -> Unit,
    onOpenTopic: (Topic) -> Unit,
    onTextClick: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val bottomInset = LocalBottomContentInset.current
    when {
        pager.isLoading && pager.items.isEmpty() -> SkeletonFeedList(
            modifier = Modifier.fillMaxSize(),
            count = 3,
        )
        pager.error != null && pager.items.isEmpty() -> ErrorView(
            message = pager.error.orEmpty(),
            onRetry = { pager.retry(scope) },
        )
        pager.items.isEmpty() -> EmptyView("没有找到相关内容，换个关键词试试")
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(pager.items, key = { searchItemKey(it) }) { item ->
                when (item) {
                    is SearchItem.LinkResult -> FeedCard(
                        link = item.link,
                        onClick = { onOpenPost(item.link.linkId) },
                        onUserClick = {
                            if (item.link.user.userId.isNotBlank()) onOpenUser(item.link.user)
                        },
                        onTopicClick = onOpenTopic,
                    )
                    is SearchItem.UserResult -> UserResultCard(
                        item = item,
                        target = Screen.User(item.user.userId, item.user.displayName),
                        onClick = { onOpenUser(item.user) },
                    )
                    is SearchItem.TextResult -> TextResultCard(
                        item = item,
                        onClick = { onTextClick(item.text) },
                    )
                }
            }
            item(key = "search_footer") { PagerFooter(pager) }
        }
    }
}

@Composable
private fun UserResultCard(item: SearchItem.UserResult, target: Screen?, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    Card(
        modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
        onClick = { transition.openFromCard(target, cardBounds, onClick) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(
                url = item.user.avatar,
                size = 48.dp,
                contentDescription = "${item.user.displayName} 的头像",
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.user.displayName,
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    LevelBadge(item.user.level)
                }
                if (item.signature.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    EmojiText(
                        text = item.signature,
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.fansText.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.fansText,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceContainerHigh)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            MiuixIcon(MiuixIcons.Symbol.ChevronForward, null, Modifier.size(16.dp), colors.onBackgroundVariant)
        }
    }
}

@Composable
private fun TextResultCard(item: SearchItem.TextResult, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                MiuixIcon(MiuixIcons.Symbol.Tags, null, Modifier.size(17.dp), colors.onTertiaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "#${item.text}",
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.summary.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    EmojiText(
                        text = item.summary,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.primary)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixIcon(MiuixIcons.Symbol.Search, null, Modifier.size(12.dp), colors.onPrimary)
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "搜索",
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * 搜索发现页（参考页）：
 * 搜索历史（圆角胶囊，右上角垃圾桶一键清空）→ 搜索发现（双列词条 + 刷新）→
 * 热榜分组标签 + 榜单行（彩色序号 + 缩略图 + 标题 + 标签）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverSection(
    historyItems: List<String>,
    welcome: SearchWelcome?,
    loading: Boolean,
    fromCache: Boolean,
    foundWords: List<SearchFoundWord>,
    foundLoading: Boolean,
    selectedGroup: Int,
    onSelectGroup: (Int) -> Unit,
    onPick: (String) -> Unit,
    onOpenGame: (SearchFoundItem) -> Unit,
    onClearHistory: () -> Unit,
    onRefreshFound: () -> Unit,
    onRetryWelcome: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val bottomInset = LocalBottomContentInset.current
    val current = welcome
    var historyExpanded by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(historyItems.isEmpty()) {
        if (historyItems.isEmpty()) historyExpanded = false
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(top = 4.dp, bottom = 24.dp + bottomInset),
    ) {
        if (historyItems.isNotEmpty()) {
            val collapsible = historyItems.size > HISTORY_COLLAPSED_COUNT
            val visibleHistory = if (collapsible && !historyExpanded) {
                historyItems.take(HISTORY_COLLAPSED_COUNT)
            } else {
                historyItems
            }
            SearchSectionTitle(
                title = "搜索历史",
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (collapsible) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { historyExpanded = !historyExpanded }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (historyExpanded) "收起" else "展开全部（${historyItems.size}）",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.width(2.dp))
                                MiuixIcon(
                                    if (historyExpanded) MiuixIcons.Symbol.ExpandLess else MiuixIcons.Symbol.ExpandMore,
                                    null,
                                    Modifier.size(16.dp),
                                    colors.primary,
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                historyExpanded = false
                                onClearHistory()
                            },
                            minWidth = 36.dp,
                            minHeight = 36.dp,
                        ) {
                            MiuixIcon(
                                MiuixIcons.Symbol.Delete,
                                "清空搜索历史",
                                Modifier.size(20.dp),
                                colors.onBackgroundVariant,
                            )
                        }
                    }
                },
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                visibleHistory.forEach { word ->
                    HistoryChip(word = word, onClick = { onPick(word) })
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        SearchSectionTitle(
            title = "搜索发现",
            trailing = {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.surfaceContainerHigh)
                        .clickable(enabled = !foundLoading) { onRefreshFound() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (foundLoading) {
                        InfiniteProgressIndicator(size = 15.dp, color = colors.primary)
                    } else {
                        MiuixIcon(
                            MiuixIcons.Symbol.Refresh,
                            "刷新搜索发现",
                            Modifier.size(15.dp),
                            colors.primary,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (foundLoading) "刷新中" else "刷新",
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                    )
                }
            },
        )
        when {
            foundLoading && foundWords.isEmpty() -> FoundSkeleton()
            foundWords.isEmpty() -> Text(
                text = "搜索发现加载失败，点击右上角「刷新」重试",
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onBackgroundVariant,
                modifier = Modifier.padding(vertical = 10.dp),
            )
            else -> FoundGrid(words = foundWords, onPick = onPick)
        }

        Spacer(Modifier.height(16.dp))

        when {
            current == null && loading -> HotListSkeleton()
            current == null -> Column(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "热榜加载失败",
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onBackgroundVariant,
                )
                ActionTextButton(text = "重试", onClick = onRetryWelcome, primary = true)
            }
            else -> {
                val groups = current.lists
                if (groups.isNotEmpty()) {
                    val index = selectedGroup.coerceIn(0, groups.lastIndex)
                    AppTabRow(
                        tabs = groups.map { hotGroupTitle(it) },
                        selectedTabIndex = index,
                        onTabSelected = onSelectGroup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 6.dp),
                    )
                    val group = groups[index]
                    val items = group.foundItems.ifEmpty { group.items.map { SearchFoundItem(it) } }
                    if (items.isEmpty()) {
                        Text(
                            text = "暂无内容",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        items.forEachIndexed { i, item ->
                            val isGame = item.reportType == "game" && item.reportId > 0L
                            RankRow(
                                rank = i + 1,
                                item = item,
                                onClick = { if (isGame) onOpenGame(item) else onPick(item.text) },
                            )
                        }
                    }
                } else if (current.hotWords.isNotEmpty()) {
                    current.hotWords.forEachIndexed { i, word ->
                        RankRow(rank = i + 1, item = SearchFoundItem(word), onClick = { onPick(word) })
                    }
                }
                if (fromCache) {
                    Text(
                        text = "当前展示的是上次缓存的内容，联网后会自动更新",
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        modifier = Modifier.padding(top = 10.dp, start = 2.dp, end = 2.dp),
                    )
                }
            }
        }
    }
}

/** 搜索发现分区标题：左侧加粗标题，右侧放置操作（清空 / 刷新）。 */
@Composable
private fun SearchSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.subtitle,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        trailing()
    }
}

/** 搜索历史胶囊：圆角矩形，点击搜索；清空由标题右侧垃圾桶统一完成（参考页无单条删除）。 */
@Composable
private fun HistoryChip(word: String, onClick: () -> Unit) {
    Text(
        text = word,
        modifier = Modifier
            .widthIn(max = 240.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        style = MiuixTheme.textStyles.body2,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** 搜索发现双列词条：按行优先铺成两列，带图标的工具类词条在文字前展示小图标。 */
@Composable
private fun FoundGrid(words: List<SearchFoundWord>, onPick: (String) -> Unit) {
    val colors = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        words.chunked(2).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                row.forEach { word ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onPick(word.name) }
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (word.iconUrl.isNotBlank()) {
                            XImage(word.iconUrl, Modifier.size(18.dp), cornerRadius = 5.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        EmojiText(
                            text = word.name,
                            style = MiuixTheme.textStyles.body1,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** 搜索发现加载骨架：两列文字条占位。 */
@Composable
private fun FoundSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        repeat(4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                SkeletonBox(Modifier.weight(0.42f).height(14.dp), RoundedCornerShape(5.dp))
                SkeletonBox(Modifier.weight(0.52f).height(14.dp), RoundedCornerShape(5.dp))
            }
        }
    }
}

/** 热榜首次加载骨架：分组标签条 + 榜单行（序号 / 缩略图 / 标题）占位。 */
@Composable
private fun HotListSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            SkeletonBox(Modifier.width(70.dp).height(17.dp), RoundedCornerShape(6.dp))
            SkeletonBox(Modifier.width(60.dp).height(17.dp), RoundedCornerShape(6.dp))
            SkeletonBox(Modifier.width(60.dp).height(17.dp), RoundedCornerShape(6.dp))
            SkeletonBox(Modifier.width(48.dp).height(17.dp), RoundedCornerShape(6.dp))
        }
        repeat(5) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.width(14.dp).height(15.dp), RoundedCornerShape(4.dp))
                Spacer(Modifier.width(12.dp))
                SkeletonBox(Modifier.size(36.dp), RoundedCornerShape(8.dp))
                Spacer(Modifier.width(10.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.55f).height(15.dp), RoundedCornerShape(5.dp))
            }
        }
    }
}

/** 热榜榜单行：彩色序号 + 缩略图（无图灰块 # 占位）+ 标题（+ 标签 / 小程序副标题）。 */
@Composable
private fun RankRow(rank: Int, item: SearchFoundItem, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val thumbUrl = if (dark) item.imageDark.ifBlank { item.image } else item.image.ifBlank { item.imageDark }
    val brush = remember(item.tag, item.tagStartColor, item.tagEndColor) { tagBrush(item) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = rank.toString(),
            modifier = Modifier.width(26.dp),
            style = MiuixTheme.textStyles.body1,
            fontWeight = FontWeight.Bold,
            color = rankColor(item, rank),
            maxLines = 1,
        )
        if (thumbUrl.isNotBlank()) {
            XImage(thumbUrl, Modifier.size(36.dp), cornerRadius = 8.dp, contentDescription = null)
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "#",
                    style = MiuixTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackgroundVariant,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EmojiText(
                    text = item.text,
                    style = MiuixTheme.textStyles.body1,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.tag.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    HotTagBadge(text = item.tag, brush = brush)
                }
            }
            if (item.desc.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                EmojiText(
                    text = item.desc,
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 榜单行右侧的小标签（史低 / 热门等）：渐变小圆角底 + 白色文字。 */
@Composable
private fun HotTagBadge(text: String, brush: Brush) {
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(brush)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        style = MiuixTheme.textStyles.footnote2,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
    )
}
