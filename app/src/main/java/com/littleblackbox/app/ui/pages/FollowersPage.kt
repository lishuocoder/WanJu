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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.FollowUser
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.XhhRepository
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.PullRefresh
import com.littleblackbox.app.ui.components.PullablePlaceholder
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 粉丝列表（我的页点击「粉丝」进入）：读取 /bbs/app/profile/follower/list?userid=（数据在响应顶层），
 * 列表项点击进入对方主页；支持下拉刷新。
 */
@Composable
fun FollowersPage(navigator: AppNavigator) {
    val profile = Graph.session.profile

    SubPageScaffold(
        title = "我的粉丝",
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (profile == null) {
                LoginRequiredView(
                    message = "登录后即可查看你的粉丝",
                    actionText = "登录 / 注册",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else {
                FollowersContent(userId = profile.userId, navigator = navigator)
            }
        }
    }
}

@Composable
private fun FollowersContent(userId: String, navigator: AppNavigator) {
    val repo = Graph.repo
    val scope = rememberCoroutineScope()
    val bottomInset = LocalBottomContentInset.current
    var users by remember(userId) { mutableStateOf<List<FollowUser>>(emptyList()) }
    var fanNum by remember(userId) { androidx.compose.runtime.mutableIntStateOf(0) }
    var isLoading by remember(userId) { mutableStateOf(false) }
    var isRefreshing by remember(userId) { mutableStateOf(false) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    var attempt by remember(userId) { androidx.compose.runtime.mutableIntStateOf(0) }

    fun load(refresh: Boolean) {
        scope.launch {
            if (refresh) isRefreshing = true else isLoading = true
            error = null
            try {
                val result = repo.followersList(userId)
                users = result.users
                fanNum = result.fanNum
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.userMessage()
            } finally {
                isLoading = false
                isRefreshing = false
            }
        }
    }

    LaunchedEffect(userId, attempt) { load(refresh = false) }

    val colors = MiuixTheme.colorScheme
    PullRefresh(
        isRefreshing = isRefreshing,
        onRefresh = { load(refresh = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            isLoading && users.isEmpty() -> PullablePlaceholder { LoadingIndicator() }
            error != null && users.isEmpty() -> PullablePlaceholder {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = error.orEmpty(),
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onBackgroundVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    ActionTextButton(text = "重试", onClick = { attempt += 1 }, primary = true)
                }
            }
            users.isEmpty() -> PullablePlaceholder {
                EmptyView("还没有粉丝\n多发点帖子，让更多盒友认识你吧")
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp + bottomInset),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "followers_header") {
                    Text(
                        text = "共 ${if (fanNum > 0) fanNum else users.size} 位粉丝",
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                items(users, key = { it.user.userId.ifBlank { it.user.username } }) { follow ->
                    val target = Screen.User(follow.user.userId, follow.user.displayName)
                    FollowerCard(
                        follow = follow,
                        target = target,
                        onClick = { navigator.push(target) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingIndicator() {
    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
        InfiniteProgressIndicator(size = 28.dp, color = MiuixTheme.colorScheme.primary)
    }
}

/** 粉丝卡片：头像 + 昵称 / 等级 + 关注时间，点击进入主页。 */
@Composable
private fun FollowerCard(follow: FollowUser, target: Screen?, onClick: () -> Unit) {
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
                url = follow.user.avatar,
                size = 46.dp,
                contentDescription = "${follow.user.displayName} 的头像",
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = follow.user.displayName,
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (follow.user.level > 0) {
                        Spacer(Modifier.width(6.dp))
                        LevelBadge(follow.user.level)
                    }
                }
                val sub = buildList {
                    if (follow.followAt > 0L) add("关注于 ${formatFollowTime(follow.followAt)}")
                }.joinToString(" · ")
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
        }
    }
}

/** 粉丝列表里的「关注时间」：仅精确到日期，避免误导（接口返回的是对方关注你的时间）。 */
private fun formatFollowTime(timestampSeconds: Long): String {
    if (timestampSeconds <= 0L) return ""
    val millis = if (timestampSeconds < 100_000_000_000L) timestampSeconds * 1000L else timestampSeconds
    val zone = java.time.ZoneId.systemDefault()
    val date = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    return "${date.year}-${date.monthValue.toString().padStart(2, '0')}-${date.dayOfMonth.toString().padStart(2, '0')}"
}
