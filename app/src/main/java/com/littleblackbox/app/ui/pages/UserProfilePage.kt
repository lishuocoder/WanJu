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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.UserProfile
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.FeedCard
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.StatItem
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.needsLogin
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import com.littleblackbox.app.ui.rememberLoad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 用户主页：
 * - 头像、昵称、等级、签名、IP 属地、统计与勋章；
 * - 关注 / 取关（未登录时引导登录，取关前二次确认，本人主页不显示）；
 * - 「动态」按 lastval 游标分页（/bbs/app/profile/events），「帖子」按 offset 分页（/bbs/app/profile/user/link/list_v2）；
 *   两个列表都可能因匿名访问触发验证码，页面内给出错误与登录 / 重试入口。
 */
@Composable
fun UserProfilePage(userId: String, fallbackName: String, navigator: AppNavigator) {
    val repo = Graph.repo
    val session = Graph.session
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val loggedIn = session.isLoggedIn
    val profileUserId = session.profile?.userId
    val handle = rememberLoad(userId to profileUserId) { repo.userProfile(userId) }

    var tabIndex by remember(userId) { mutableIntStateOf(0) }
    var followOverride by remember(userId, profileUserId) { mutableStateOf<Boolean?>(null) }
    var followBusy by remember(userId) { mutableStateOf(false) }
    var showUnfollowDialog by remember(userId) { mutableStateOf(false) }

    // 动态：lastval 游标分页；帖子：offset 分页
    val dynamicPager = remember(userId, loggedIn) {
        PagedList<LinkItem>(keyOf = { it.linkId }) { key ->
            val lastval = key.orEmpty()
            val page = repo.userEvents(userId, lastval)
            val next = page.lastval
            val hasMore = page.links.isNotEmpty() && next.isNotBlank() && next != lastval
            PageResult(
                items = page.links,
                nextKey = if (hasMore) next else null,
                hasMore = hasMore,
            )
        }
    }
    val postPager = remember(userId, loggedIn) {
        PagedList<LinkItem>(keyOf = { it.linkId }) { key ->
            val offset = key?.toIntOrNull() ?: 0
            val (items, more) = repo.userLinks(userId, offset, 20)
            val hasMore = more && items.isNotEmpty()
            PageResult(
                items = items,
                nextKey = if (hasMore) (offset + items.size).toString() else null,
                hasMore = hasMore,
            )
        }
    }
    LaunchedEffect(tabIndex, userId, loggedIn) {
        if (tabIndex == 0) dynamicPager.ensureLoaded(scope) else postPager.ensureLoaded(scope)
    }

    fun toggleFollow(profile: UserProfile) {
        if (!loggedIn) {
            toast("请先登录小黑盒账号")
            navigator.push(Screen.Login)
            return
        }
        if (followBusy) return
        val target = profile.userId.ifBlank { userId }
        if (target.isBlank()) {
            toast("用户信息缺失，无法关注")
            return
        }
        val current = followOverride ?: (profile.followStatus > 0)
        if (current) {
            showUnfollowDialog = true
            return
        }
        scope.launch {
            followBusy = true
            try {
                repo.setUserFollow(target, true)
                followOverride = true
                toast("已关注")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            } finally {
                followBusy = false
            }
        }
    }

    fun confirmUnfollow(profile: UserProfile) {
        if (followBusy) return
        val target = profile.userId.ifBlank { userId }
        scope.launch {
            followBusy = true
            try {
                repo.setUserFollow(target, false)
                followOverride = false
                showUnfollowDialog = false
                toast("已取消关注")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showUnfollowDialog = false
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            } finally {
                followBusy = false
            }
        }
    }

    val bottomInset = LocalBottomContentInset.current

    SubPageScaffold(
        title = fallbackName.ifBlank { "用户主页" },
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (val state = handle.state) {
                LoadState.Loading -> LoadingView()
                is LoadState.Error -> ErrorView(state.message, onRetry = { handle.retry() })
                is LoadState.Ready -> {
                    val p = state.data
                    val isSelf = !profileUserId.isNullOrBlank() &&
                        (userId == profileUserId || p.userId == profileUserId)
                    val serverFollowing = p.followStatus > 0
                    val following = followOverride ?: serverFollowing
                    val fanDelta = (if (following) 1 else 0) - (if (serverFollowing) 1 else 0)
                    val pager = if (tabIndex == 0) dynamicPager else postPager

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 10.dp,
                            bottom = 24.dp + bottomInset,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "profile_card") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Avatar(
                                        url = p.avatar,
                                        size = 76.dp,
                                        contentDescription = p.username.ifBlank { fallbackName.ifBlank { "盒友" } } + " 的头像",
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = p.username.ifBlank { fallbackName.ifBlank { "盒友" } },
                                            style = MiuixTheme.textStyles.title2,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        LevelBadge(p.level)
                                    }
                                    if (p.signature.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        EmojiText(
                                            text = p.signature,
                                            style = MiuixTheme.textStyles.body2,
                                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    val meta = buildList {
                                        if (p.ipLocation.isNotBlank()) add("IP 属地：${p.ipLocation}")
                                        if (p.userId.isNotBlank()) add("ID：${p.userId}")
                                    }.joinToString(" · ")
                                    if (meta.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = meta,
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                    if (!isSelf && (p.userId.isNotBlank() || userId.isNotBlank())) {
                                        Spacer(Modifier.height(14.dp))
                                        if (following) {
                                            ActionTextButton(
                                                text = "已关注",
                                                onClick = { toggleFollow(p) },
                                                enabled = !followBusy,
                                            )
                                        } else {
                                            PrimaryButton(
                                                text = "关注",
                                                onClick = { toggleFollow(p) },
                                                enabled = !followBusy,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Row(Modifier.fillMaxWidth()) {
                                        StatItem(formatCount(p.followNum), "关注", Modifier.weight(1f))
                                        StatItem(
                                            formatCount((p.fanNum + fanDelta).coerceAtLeast(0)),
                                            "粉丝",
                                            Modifier.weight(1f),
                                        )
                                        StatItem(formatCount(p.postLinkNum), "发帖", Modifier.weight(1f))
                                        StatItem(formatCount(p.awdNum), "获赞", Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        if (p.medals.isNotEmpty()) {
                            item(key = "profile_medals_title") {
                                SmallTitle(
                                    text = "勋章",
                                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                )
                            }
                            item(key = "profile_medals") {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        p.medals.forEach { medal ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                XImage(
                                                    url = medal.imgUrl,
                                                    modifier = Modifier.size(34.dp),
                                                    cornerRadius = 8.dp,
                                                    contentDescription = medal.name.ifBlank { "勋章" },
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = medal.name.ifBlank { "勋章" },
                                                        style = MiuixTheme.textStyles.subtitle,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    if (medal.desc.isNotBlank()) {
                                                        Text(
                                                            text = medal.desc,
                                                            style = MiuixTheme.textStyles.footnote2,
                                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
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

                        item(key = "profile_tabs") {
                            AppTabRow(
                                tabs = listOf("动态", "帖子"),
                                selectedTabIndex = tabIndex,
                                onTabSelected = { tabIndex = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        when {
                            pager.isLoading && pager.items.isEmpty() -> item(key = "profile_feed_loading") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(160.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    InfiniteProgressIndicator(size = 28.dp, color = MiuixTheme.colorScheme.primary)
                                }
                            }
                            pager.error != null && pager.items.isEmpty() -> item(key = "profile_feed_error") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = pager.error.orEmpty(),
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!loggedIn) {
                                            ActionTextButton(
                                                text = "去登录",
                                                onClick = { navigator.push(Screen.Login) },
                                            )
                                        }
                                        ActionTextButton(
                                            text = "重试",
                                            onClick = { pager.retry(scope) },
                                            primary = true,
                                        )
                                    }
                                }
                            }
                            pager.items.isEmpty() -> item(key = "profile_feed_empty") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (tabIndex == 0) "TA 还没有发布动态" else "TA 还没有发布帖子",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    )
                                }
                            }
                            else -> {
                                items(pager.items, key = { "${tabIndex}_${it.linkId}" }) { link ->
                                    FeedCard(
                                        link = link,
                                        onClick = { navigator.push(Screen.Post(link.linkId)) },
                                        onUserClick = {
                                            if (link.user.userId.isNotBlank()) {
                                                navigator.push(Screen.User(link.user.userId, link.user.displayName))
                                            }
                                        },
                                        onTopicClick = { navigator.push(Screen.Topic(it.topicId, it.name)) },
                                    )
                                }
                                item(key = "profile_feed_footer_$tabIndex") { PagerFooter(pager) }
                            }
                        }
                    }

                    if (showUnfollowDialog) {
                        OverlayDialog(
                            show = showUnfollowDialog,
                            title = "取消关注",
                            summary = "确定不再关注 ${p.username.ifBlank { fallbackName.ifBlank { "TA" } }} 吗？",
                            onDismissRequest = { if (!followBusy) showUnfollowDialog = false },
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ActionTextButton(
                                    text = "再想想",
                                    onClick = { showUnfollowDialog = false },
                                    modifier = Modifier.weight(1f),
                                    enabled = !followBusy,
                                )
                                ActionTextButton(
                                    text = if (followBusy) "处理中…" else "取消关注",
                                    onClick = { confirmUnfollow(p) },
                                    modifier = Modifier.weight(1f),
                                    enabled = !followBusy,
                                    primary = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
