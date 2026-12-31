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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.Medal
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

private val USER_PROFILE_TABS = listOf("动态", "帖子")
private val USER_PROFILE_TAB_ROW_HEIGHT = 40.dp
private const val HEADER_SPACER_KEY = "profile_header_spacer"

/**
 * 用户主页：
 * - 头像、昵称、等级、签名、IP 属地、统计与勋章；资料卡与勋章随列表向上滚走，分段栏吸顶停在顶栏下方；
 * - 「动态」与「帖子」两页放在横向分页里，左右滑动页面或点击分段都能切换；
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

    var tabIndex by rememberSaveable(userId) { mutableIntStateOf(0) }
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
    val pagerState = rememberPagerState(initialPage = tabIndex.coerceIn(0, USER_PROFILE_TABS.lastIndex)) {
        USER_PROFILE_TABS.size
    }
    val dynamicListState = rememberLazyListState()
    val postListState = rememberLazyListState()
    // 左右滑动切换后同步选中分段，并触发对应列表的首次加载
    LaunchedEffect(pagerState, userId, loggedIn) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            tabIndex = page
            if (page == 0) dynamicPager.ensureLoaded(scope) else postPager.ensureLoaded(scope)
        }
    }

    // 资料卡 + 勋章区域（含与分段栏的间距）的高度；分段栏吸顶所需的向上滚走距离取自当前页列表的滚动位置
    var headerCollapseHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val tabRowHeightPx = with(density) { USER_PROFILE_TAB_ROW_HEIGHT.roundToPx() }
    val headerHeight: Dp = with(density) { (headerCollapseHeightPx + tabRowHeightPx).toDp() }
    val collapsePx by remember(pagerState, dynamicListState, postListState) {
        derivedStateOf {
            val listState = if (pagerState.currentPage == 0) dynamicListState else postListState
            val info = listState.layoutInfo
            if (info.totalItemsCount == 0) return@derivedStateOf 0
            val spacer = info.visibleItemsInfo.firstOrNull { it.key == HEADER_SPACER_KEY }
            val scrolled = if (spacer != null) -spacer.offset else headerCollapseHeightPx
            scrolled.coerceIn(0, headerCollapseHeightPx)
        }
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
        Box(Modifier.fillMaxSize().padding(inner).clipToBounds()) {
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

                    Box(Modifier.fillMaxSize()) {
                        // 头部高度量出来之后再放列表，避免首帧列表内容顶到资料卡后面
                        if (headerCollapseHeightPx > 0) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize(),
                                key = { it },
                            ) { page ->
                                val feedPager = if (page == 0) dynamicPager else postPager
                                val listState = if (page == 0) dynamicListState else postListState
                                UserProfileFeed(
                                    tab = page,
                                    pager = feedPager,
                                    listState = listState,
                                    loggedIn = loggedIn,
                                    headerHeight = headerHeight,
                                    bottomInset = bottomInset,
                                    navigator = navigator,
                                )
                            }
                        }

                        // 资料卡 + 勋章 + 吸顶分段栏：整体随列表向上滚走，分段栏滚到顶栏下方后停住
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopStart)
                                .offset { IntOffset(0, -collapsePx) },
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { headerCollapseHeightPx = it.size.height },
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp)
                                        .padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ProfileHeaderCard(
                                        profile = p,
                                        fallbackName = fallbackName,
                                        showFollowButton = !isSelf && (p.userId.isNotBlank() || userId.isNotBlank()),
                                        following = following,
                                        fanDelta = fanDelta,
                                        followBusy = followBusy,
                                        onToggleFollow = { toggleFollow(p) },
                                    )
                                    if (p.medals.isNotEmpty()) {
                                        SmallTitle(
                                            text = "勋章",
                                            insideMargin = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                        )
                                        ProfileMedalsCard(medals = p.medals)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MiuixTheme.colorScheme.surface)
                                    .padding(horizontal = 12.dp),
                            ) {
                                AppTabRow(
                                    tabs = USER_PROFILE_TABS,
                                    selectedTabIndex = tabIndex.coerceIn(0, USER_PROFILE_TABS.lastIndex),
                                    onTabSelected = { index ->
                                        if (index != pagerState.currentPage) {
                                            tabIndex = index
                                            scope.launch { pagerState.animateScrollToPage(index) }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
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

/** 资料卡：头像、昵称与等级、签名、IP 属地 / ID、关注按钮与统计数字。 */
@Composable
private fun ProfileHeaderCard(
    profile: UserProfile,
    fallbackName: String,
    showFollowButton: Boolean,
    following: Boolean,
    fanDelta: Int,
    followBusy: Boolean,
    onToggleFollow: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Avatar(
                url = profile.avatar,
                size = 76.dp,
                contentDescription = profile.username.ifBlank { fallbackName.ifBlank { "盒友" } } + " 的头像",
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = profile.username.ifBlank { fallbackName.ifBlank { "盒友" } },
                    style = MiuixTheme.textStyles.title2,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                LevelBadge(profile.level)
            }
            if (profile.signature.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                EmojiText(
                    text = profile.signature,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }
            val meta = buildList {
                if (profile.ipLocation.isNotBlank()) add("IP 属地：${profile.ipLocation}")
                if (profile.userId.isNotBlank()) add("ID：${profile.userId}")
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
            if (showFollowButton) {
                Spacer(Modifier.height(14.dp))
                if (following) {
                    ActionTextButton(
                        text = "已关注",
                        onClick = onToggleFollow,
                        enabled = !followBusy,
                    )
                } else {
                    PrimaryButton(
                        text = "关注",
                        onClick = onToggleFollow,
                        enabled = !followBusy,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth()) {
                StatItem(formatCount(profile.followNum), "关注", Modifier.weight(1f))
                StatItem(
                    formatCount((profile.fanNum + fanDelta).coerceAtLeast(0)),
                    "粉丝",
                    Modifier.weight(1f),
                )
                StatItem(formatCount(profile.postLinkNum), "发帖", Modifier.weight(1f))
                StatItem(formatCount(profile.awdNum), "获赞", Modifier.weight(1f))
            }
        }
    }
}

/** 勋章卡片：图标 + 名称 + 描述。 */
@Composable
private fun ProfileMedalsCard(medals: List<Medal>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            medals.forEach { medal ->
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

/** 用户主页单个分段的列表：顶部用占位项留出资料卡 + 分段栏的高度，下面接该分段的动态 / 帖子列表。 */
@Composable
private fun UserProfileFeed(
    tab: Int,
    pager: PagedList<LinkItem>,
    listState: LazyListState,
    loggedIn: Boolean,
    headerHeight: Dp,
    bottomInset: Dp,
    navigator: AppNavigator,
) {
    val scope = rememberCoroutineScope()
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            bottom = 24.dp + bottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = HEADER_SPACER_KEY) {
            Spacer(Modifier.fillMaxWidth().height(headerHeight))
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
                        text = if (tab == 0) "TA 还没有发布动态" else "TA 还没有发布帖子",
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                    )
                }
            }
            else -> {
                items(pager.items, key = { "${tab}_${it.linkId}" }) { link ->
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
                item(key = "profile_feed_footer") { PagerFooter(pager) }
            }
        }
    }
}
