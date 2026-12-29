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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.MessageItem
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatTime
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 消息中心 Tab：listType 0 评论回复 / 1 赞与收藏；messageType 4 关注 / 16 @我的。 */
private data class MessageTab(val label: String, val listType: Int? = null, val messageType: Int? = null)

private val MESSAGE_TABS = listOf(
    MessageTab("评论回复", listType = 0),
    MessageTab("赞与收藏", listType = 1),
    MessageTab("关注", messageType = 4),
    MessageTab("@我的", messageType = 16),
)

private fun messageKey(m: MessageItem): String =
    m.messageId.ifBlank { "${m.timestamp}_${m.user.userId}_${m.messageType}_${m.text.take(24)}" }

/**
 * 消息通知中心（需要登录）：
 * - 评论回复 / 赞与收藏 / 关注 / @我的 四个 Tab，各自独立分页；
 * - 点击消息优先跳转到关联帖子，没有关联帖子时跳转到触发消息的用户主页。
 */
@Composable
fun MessagesPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val loggedIn = Graph.session.isLoggedIn
    val scope = rememberCoroutineScope()
    val bottomInset = LocalBottomContentInset.current
    var tabIndex by remember { mutableIntStateOf(0) }
    val safeTabIndex = tabIndex.coerceIn(0, MESSAGE_TABS.lastIndex)
    val tab = MESSAGE_TABS[safeTabIndex]

    val pager = remember(safeTabIndex, loggedIn) {
        PagedList<MessageItem>(keyOf = { messageKey(it) }) { key ->
            val offset = key?.toIntOrNull() ?: 0
            val page = repo.messages(
                offset = offset,
                listType = tab.listType,
                messageType = tab.messageType,
                limit = 20,
            )
            val hasMore = page.hasMore && page.messages.isNotEmpty()
            PageResult(
                items = page.messages,
                nextKey = if (hasMore) (offset + page.messages.size).toString() else null,
                hasMore = hasMore,
            )
        }
    }
    LaunchedEffect(pager) { if (loggedIn) pager.initialLoad() }

    SubPageScaffold(title = "消息中心", onBack = { navigator.pop() }) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (!loggedIn) {
                LoginRequiredView(
                    message = "登录后才能查看消息通知",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    AppTabRow(
                        tabs = MESSAGE_TABS.map { it.label },
                        selectedTabIndex = safeTabIndex,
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
                            pager.items.isEmpty() -> EmptyView("暂时没有新消息")
                            else -> LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    end = 12.dp,
                                    top = 8.dp,
                                    bottom = 20.dp + bottomInset,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(pager.items, key = { messageKey(it) }) { item ->
                                    MessageCard(
                                        item = item,
                                        onClick = {
                                            if (item.linkId != 0L) {
                                                navigator.push(Screen.Post(item.linkId))
                                            } else if (item.user.userId.isNotBlank()) {
                                                navigator.push(Screen.User(item.user.userId, item.user.displayName))
                                            }
                                        },
                                    )
                                }
                                item(key = "message_footer") { PagerFooter(pager) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageCard(item: MessageItem, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    val bodyText = item.text.ifBlank {
        when (item.messageType) {
            4 -> "关注了你"
            16 -> "在评论中提到了你"
            else -> ""
        }
    }
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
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
