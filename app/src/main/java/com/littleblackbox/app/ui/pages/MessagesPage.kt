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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.MessageItem
import com.littleblackbox.app.data.OfficialMessage
import com.littleblackbox.app.data.parseOfficialTarget
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatTime
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.rememberToaster
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 消息中心 Tab：listType 0 评论回复 / 1 赞与收藏；messageType 4 关注 / 16 @我的；
 * official 为官方消息（接口匿名可读，不要求登录）。
 */
private data class MessageTab(
    val label: String,
    val listType: Int? = null,
    val messageType: Int? = null,
    val official: Boolean = false,
)

private val MESSAGE_TABS = listOf(
    MessageTab("评论回复", listType = 0),
    MessageTab("赞与收藏", listType = 1),
    MessageTab("关注", messageType = 4),
    MessageTab("@我的", messageType = 16),
    MessageTab("官方", official = true),
)

private fun messageKey(m: MessageItem): String =
    m.messageId.ifBlank { "${m.timestamp}_${m.user.userId}_${m.messageType}_${m.text.take(24)}" }

private fun officialMessageKey(m: OfficialMessage): String =
    "${m.timestamp}_${m.title.hashCode()}_${m.text.hashCode()}"

/**
 * 消息通知中心：
 * - 评论回复 / 赞与收藏 / 关注 / @我的 / 官方 五个 Tab，各自独立分页，支持左右滑动切换 Tab；
 * - 前四个 Tab 需要登录，点击消息优先跳转到关联帖子，没有关联帖子时跳转到触发消息的用户主页；
 * - 官方消息 Tab 匿名可读，点击按 protocol 解析出的目标跳转帖子 / 用户 / 网页。
 */
@Composable
fun MessagesPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val loggedIn = Graph.session.isLoggedIn
    val scope = rememberCoroutineScope()
    val bottomInset = LocalBottomContentInset.current
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeTabIndex = tabIndex.coerceIn(0, MESSAGE_TABS.lastIndex)
    // 顶部标签与下方内容共用同一个 pagerState：左右滑动切换 Tab，点击标签时平滑滚动到对应页
    val pagerState = rememberPagerState(initialPage = safeTabIndex) { MESSAGE_TABS.size }
    // 每个 Tab 各自的分页器与列表滚动位置：滑走再滑回来不重新加载，列表还停在原来的位置
    val messagePagers = remember(loggedIn) { arrayOfNulls<PagedList<MessageItem>>(MESSAGE_TABS.size) }
    val listStates = remember { List(MESSAGE_TABS.size) { LazyListState() } }
    val officialPager = remember {
        PagedList<OfficialMessage>(keyOf = { officialMessageKey(it) }) { key ->
            val offset = key?.substringBefore('|')?.toIntOrNull() ?: 0
            val lastval = key?.substringAfter('|', "") ?: ""
            val page = repo.officialMessages(offset = offset, lastval = lastval, limit = 20)
            val hasMore = page.hasMore && page.messages.isNotEmpty()
            val nextLast = page.messages.lastOrNull()?.timestamp?.toString().orEmpty()
            PageResult(
                items = page.messages,
                nextKey = if (hasMore) "${offset + page.messages.size}|$nextLast" else null,
                hasMore = hasMore,
            )
        }
    }
    val officialListState = remember { LazyListState() }

    // 左右滑动后同步顶部选中分段（点击标签切换时也会收敛到同一页，不重复触发加载）
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            tabIndex = page.coerceIn(0, MESSAGE_TABS.lastIndex)
        }
    }

    SubPageScaffold(title = "消息中心", onBack = { navigator.pop() }) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            Column(Modifier.fillMaxSize()) {
                AppTabRow(
                    tabs = MESSAGE_TABS.map { it.label },
                    selectedTabIndex = safeTabIndex,
                    onTabSelected = { index ->
                        tabIndex = index
                        if (index != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                )
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    key = { it },
                ) { page ->
                    val tab = MESSAGE_TABS[page]
                    when {
                        tab.official -> OfficialMessagesContent(
                            navigator = navigator,
                            bottomInset = bottomInset,
                            pager = officialPager,
                            listState = officialListState,
                        )
                        !loggedIn -> LoginRequiredView(
                            message = "登录后才能查看消息通知",
                            onLogin = { navigator.push(Screen.Login) },
                        )
                        else -> {
                            val pager = messagePagers[page] ?: PagedList<MessageItem>(
                                keyOf = { messageKey(it) },
                            ) { key ->
                                val offset = key?.toIntOrNull() ?: 0
                                val result = repo.messages(
                                    offset = offset,
                                    listType = tab.listType,
                                    messageType = tab.messageType,
                                    limit = 20,
                                )
                                val hasMore = result.hasMore && result.messages.isNotEmpty()
                                PageResult(
                                    items = result.messages,
                                    nextKey = if (hasMore) (offset + result.messages.size).toString() else null,
                                    hasMore = hasMore,
                                )
                            }.also { messagePagers[page] = it }
                            LaunchedEffect(pager) { pager.initialLoad() }
                            MessageListContent(
                                navigator = navigator,
                                bottomInset = bottomInset,
                                pager = pager,
                                listState = listStates[page],
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 单个消息 Tab 的列表：加载中 / 错误重试 / 空态 / 消息卡片列表 + 分页页脚。 */
@Composable
private fun MessageListContent(
    navigator: AppNavigator,
    bottomInset: Dp,
    pager: PagedList<MessageItem>,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    when {
        pager.isLoading && pager.items.isEmpty() -> LoadingView()
        pager.error != null && pager.items.isEmpty() -> ErrorView(
            message = pager.error.orEmpty(),
            onRetry = { pager.retry(scope) },
        )
        pager.items.isEmpty() -> EmptyView("暂时没有新消息")
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = 20.dp + bottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(pager.items, key = { messageKey(it) }) { item ->
                val messageTarget: Screen? = when {
                    item.linkId != 0L -> Screen.Post(item.linkId)
                    item.user.userId.isNotBlank() ->
                        Screen.User(item.user.userId, item.user.displayName)
                    else -> null
                }
                MessageCard(
                    item = item,
                    target = messageTarget,
                    onClick = { if (messageTarget != null) navigator.push(messageTarget) },
                )
            }
            item(key = "message_footer") { PagerFooter(pager) }
        }
    }
}

/** 官方消息列表：offset + lastval（上一页最后一条 timestamp）分页，匿名可读。 */
@Composable
private fun OfficialMessagesContent(
    navigator: AppNavigator,
    bottomInset: Dp,
    pager: PagedList<OfficialMessage>,
    listState: LazyListState,
) {
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    LaunchedEffect(pager) { pager.initialLoad() }

    when {
        pager.isLoading && pager.items.isEmpty() -> LoadingView()
        pager.error != null && pager.items.isEmpty() -> ErrorView(
            message = pager.error.orEmpty(),
            onRetry = { pager.retry(scope) },
        )
        pager.items.isEmpty() -> EmptyView("暂时没有官方消息")
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp + bottomInset),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(pager.items, key = { officialMessageKey(it) }) { item ->
                val parsed = parseOfficialTarget(item.protocol)
                val postTarget = parsed?.linkId?.let { Screen.Post(it) }
                val userTarget = parsed?.userId?.let { Screen.User(it) }
                val webTarget = parsed?.url?.let { Screen.Web(it, item.title) }
                val cardTarget = postTarget ?: userTarget ?: webTarget
                OfficialMessageCard(
                    item = item,
                    target = cardTarget,
                    onClick = {
                        when {
                            postTarget != null -> navigator.push(postTarget)
                            userTarget != null -> navigator.push(userTarget)
                            webTarget != null -> navigator.push(webTarget)
                            else -> toast("暂不支持在应用内打开这条消息")
                        }
                    },
                )
            }
            item(key = "official_footer") { PagerFooter(pager) }
        }
    }
}

@Composable
private fun OfficialMessageCard(item: OfficialMessage, target: Screen?, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    Card(
        modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
        onClick = { transition.openFromCard(target, cardBounds, onClick) },
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.senderAvatar.isNotBlank()) {
                    Avatar(
                        url = item.senderAvatar,
                        size = 30.dp,
                        contentDescription = item.senderName.ifBlank { "官方消息" },
                    )
                } else {
                    Box(
                        modifier = Modifier.size(30.dp).clip(CircleShape).background(colors.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        MiuixIcon(MiuixIcons.Symbol.Notifications, null, Modifier.size(16.dp), colors.onPrimary)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.senderName.ifBlank { "小黑盒官方" },
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val time = formatTime(item.timestamp)
                if (time.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = time,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                    )
                }
            }
            if (item.title.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                EmojiText(
                    text = item.title,
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (item.largeThumb && item.thumb.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                XImage(
                    url = item.thumb,
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    cornerRadius = 10.dp,
                    contentDescription = item.title.ifBlank { "官方消息图片" },
                )
            }
            if (item.text.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Top) {
                    EmojiText(
                        text = item.text,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurface,
                        maxLines = if (item.largeThumb) 3 else 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (!item.largeThumb && item.thumb.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        XImage(
                            url = item.thumb,
                            modifier = Modifier.size(64.dp),
                            cornerRadius = 8.dp,
                            contentDescription = item.title.ifBlank { "官方消息图片" },
                        )
                    }
                }
            } else if (!item.largeThumb && item.thumb.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                XImage(
                    url = item.thumb,
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    cornerRadius = 10.dp,
                    contentDescription = item.title.ifBlank { "官方消息图片" },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "点击查看详情",
                style = MiuixTheme.textStyles.footnote2,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun MessageCard(item: MessageItem, target: Screen?, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    val bodyText = item.text.ifBlank {
        when (item.messageType) {
            4 -> "关注了你"
            16 -> "在评论中提到了你"
            else -> ""
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
        onClick = { transition.openFromCard(target, cardBounds, onClick) },
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp)) {
            Avatar(
                url = item.user.avatar,
                size = 42.dp,
                contentDescription = "${item.user.displayName} 的头像",
            )
            Spacer(Modifier.width(10.dp))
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
                    Spacer(Modifier.weight(1f))
                    val time = formatTime(item.timestamp, item.timeDesc)
                    if (time.isNotBlank()) {
                        Text(
                            text = time,
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            maxLines = 1,
                        )
                    }
                }
                if (bodyText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    EmojiText(
                        text = bodyText,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.quote.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    EmojiText(
                        text = "「${item.quote}」",
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.linkTitle.isNotBlank() || item.linkDesc.isNotBlank() || item.linkImg.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceContainerHigh)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (item.linkImg.isNotBlank()) {
                            XImage(
                                url = item.linkImg,
                                modifier = Modifier.size(42.dp),
                                cornerRadius = 8.dp,
                                contentDescription = item.linkTitle.ifBlank { "帖子图片" },
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            if (item.linkTitle.isNotBlank()) {
                                EmojiText(
                                    text = item.linkTitle,
                                    style = MiuixTheme.textStyles.footnote1,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (item.linkDesc.isNotBlank()) {
                                EmojiText(
                                    text = item.linkDesc,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onBackgroundVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
