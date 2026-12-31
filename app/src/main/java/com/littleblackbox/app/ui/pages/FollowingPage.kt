package com.littleblackbox.app.ui.pages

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.FollowUser
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.XhhRepository
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.FeedCard
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.PullRefresh
import com.littleblackbox.app.ui.components.PullablePlaceholder
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 我的关注：
 * - 未登录时引导去登录；
 * - 已登录时先拉取关注列表（/bbs/app/profile/following/list，数据在响应顶层），
 *   再并发拉取各关注用户的动态（/bbs/app/profile/events，lastval 游标分页），
 *   合并去重后按发布时间倒序展示；
 * - 顶部横排展示关注的人（点击进用户主页），下方是帖子信息流，触底分批继续加载。
 */
@Composable
fun FollowingPage(navigator: AppNavigator) {
    val session = Graph.session
    val profile = session.profile

    SubPageScaffold(
        title = "我的关注",
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (profile == null) {
                LoginRequiredView(
                    message = "登录后即可查看你关注的人和他们发布的帖子",
                    actionText = "登录 / 注册",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else {
                FollowingContent(userId = profile.userId, navigator = navigator)
            }
        }
    }
}

@Composable
private fun FollowingContent(userId: String, navigator: AppNavigator) {
    val repo = Graph.repo
    val scope = rememberCoroutineScope()
    val state = remember(userId) { FollowingFeedState(repo, userId) }
    val bottomInset = LocalBottomContentInset.current
    LaunchedEffect(state) { state.initialLoad() }

    Column(Modifier.fillMaxSize()) {
        // 顶部横排：我关注的人
        if (state.users.isNotEmpty()) {
            FollowedUsersRow(
                users = state.users,
                followNum = state.followNum,
                onOpenUser = { navigator.push(Screen.User(it.user.userId, it.user.displayName)) },
            )
            HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
        }

        PullRefresh(
            isRefreshing = state.isRefreshing,
            onRefresh = { state.refresh(scope) },
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) {
            when {
                state.isLoading && state.links.isEmpty() -> PullablePlaceholder { LoadingView() }
                state.error != null && state.links.isEmpty() -> PullablePlaceholder {
                    ErrorView(
                        message = state.error.orEmpty(),
                        onRetry = { state.retry(scope) },
                    )
                }
                state.users.isEmpty() && !state.isLoading -> PullablePlaceholder {
                    EmptyView("还没有关注任何人\n去社区里发现感兴趣的盒友吧")
                }
                state.links.isEmpty() && !state.isLoading -> PullablePlaceholder {
                    EmptyView("关注的人最近还没有发布动态，下拉刷新试试")
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp + bottomInset),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.links, key = { it.linkId }) { link ->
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
                    item(key = "following_footer") {
                        FollowingFooter(state = state, onLoadMore = { state.loadMore(scope) })
                    }
                }
            }
        }
    }
}

/** 顶部横排：关注的人数 + 横向滚动的头像列表。 */
@Composable
private fun FollowedUsersRow(users: List<FollowUser>, followNum: Int, onOpenUser: (FollowUser) -> Unit) {
    val colors = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "关注 ${if (followNum > 0) followNum else users.size} 人",
                style = MiuixTheme.textStyles.footnote1,
                color = colors.onBackgroundVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "按最近活跃排序",
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onBackgroundVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(users, key = { it.user.userId }) { follow ->
                val transition = LocalCardTransitionController.current
                val cardBounds = remember { CardBounds() }
                val target = Screen.User(follow.user.userId, follow.user.displayName)
                Column(
                    modifier = Modifier
                        .width(58.dp)
                        .recordCardBounds(cardBounds)
                        .clickable { transition.openFromCard(target, cardBounds) { onOpenUser(follow) } }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Avatar(
                        url = follow.user.avatar,
                        size = 42.dp,
                        contentDescription = "${follow.user.displayName} 的头像",
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = follow.user.displayName,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** 关注流页脚：加载中 / 失败重试 / 触底自动加载 / 到底提示。 */
@Composable
private fun FollowingFooter(state: FollowingFeedState, onLoadMore: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        when {
            state.isLoadingMore -> InfiniteProgressIndicator(size = 24.dp, color = MiuixTheme.colorScheme.primary)
            state.error != null -> ActionTextButton(text = "加载失败，点击重试", onClick = onLoadMore, primary = true)
            state.hasMore -> {
                // 页脚进入可视区域（触底）时自动加载下一批
                LaunchedEffect(state.links.size) { onLoadMore() }
                ActionTextButton(text = "加载更多动态", onClick = onLoadMore)
            }
            state.links.isNotEmpty() -> Text(
                text = "— 已经到底啦 —",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
        }
    }
}

/**
 * 关注流聚合状态机：
 * - 关注列表按「最近活跃时间」倒序排成待拉取队列；
 * - 每次加载窗口最多发 [WINDOW] 个请求：先给还没拉过第一页的关注用户补位（最多 [FIRST_PAGE_SHARE] 个），
 *   再给已有游标的用户翻下一页；并发度由 [Semaphore] 限制；
 * - 单个用户请求失败不影响其他人：保留其游标，下次加载自动重试；全部失败才向上暴露错误；
 * - 所有条目按 linkId 去重，合并后按发布时间倒序输出。
 */
@Stable
private class FollowingFeedState(private val repo: XhhRepository, private val userId: String) {
    var users by mutableStateOf<List<FollowUser>>(emptyList())
        private set
    var followNum by mutableIntStateOf(0)
        private set
    var links by mutableStateOf<List<LinkItem>>(emptyList())
        private set
    var isLoading by mutableStateOf(false)
        private set
    var isRefreshing by mutableStateOf(false)
        private set
    var isLoadingMore by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var loaded = false
    private val semaphore = Semaphore(CONCURRENCY)

    /** 尚未拉取过第一页的关注用户（按最近活跃倒序）。 */
    private val pending = ArrayDeque<FollowUser>()

    /** 已纳入聚合、且确认还有下一页的用户：uid -> lastval（"" 表示第一页尚未成功）。 */
    private val cursors = LinkedHashMap<String, String>()
    private val collected = LinkedHashMap<Long, LinkItem>()

    suspend fun initialLoad() {
        if (loaded || isLoading) return
        isLoading = true
        error = null
        try {
            loadFirstPage()
            loaded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.userMessage()
        } finally {
            isLoading = false
        }
    }

    fun refresh(scope: CoroutineScope) {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            error = null
            try {
                loadFirstPage()
                loaded = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.userMessage()
            } finally {
                isRefreshing = false
            }
        }
    }

    fun retry(scope: CoroutineScope) {
        if (links.isEmpty()) {
            loaded = false
            scope.launch { initialLoad() }
        } else {
            refresh(scope)
        }
    }

    fun loadMore(scope: CoroutineScope) {
        if (isLoading || isRefreshing || isLoadingMore || !hasMore) return
        scope.launch {
            isLoadingMore = true
            error = null
            try {
                val err = loadStep()
                publish()
                hasMore = pending.isNotEmpty() || cursors.isNotEmpty()
                error = err
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.userMessage()
            } finally {
                isLoadingMore = false
            }
        }
    }

    private suspend fun loadFirstPage() {
        val following = repo.followingList(userId)
        users = following.users
        followNum = following.followNum
        pending.clear()
        cursors.clear()
        collected.clear()
        links = emptyList()
        pending.addAll(
            following.users
                .filter { it.user.userId.isNotBlank() }
                .sortedByDescending { it.lastEventAt },
        )
        val err = loadStep()
        publish()
        hasMore = pending.isNotEmpty() || cursors.isNotEmpty()
        error = if (collected.isEmpty()) err else null
    }

    /** 组装这一轮要发的请求：先补新用户第一页，再给已有游标的用户翻页。 */
    private fun nextBatch(): List<Pair<String, String>> {
        val batch = ArrayList<Pair<String, String>>(WINDOW)
        while (batch.size < FIRST_PAGE_SHARE && pending.isNotEmpty()) {
            val uid = pending.removeFirst().user.userId
            // 先用 "" 占位：即使首屏失败也会留在 cursors 中，下一轮自动重试
            cursors[uid] = ""
            batch += uid to ""
        }
        if (batch.size < WINDOW && cursors.isNotEmpty()) {
            for ((uid, lastval) in cursors) {
                if (batch.size >= WINDOW) break
                if (batch.any { it.first == uid }) continue
                batch += uid to lastval
            }
        }
        return batch
    }

    /** 执行一轮请求；返回 null 表示本轮至少有一个请求成功，否则返回首个错误信息。 */
    private suspend fun loadStep(): String? {
        val batch = nextBatch()
        if (batch.isEmpty()) return null
        var firstError: String? = null
        var anySuccess = false
        val knownUsers = users.associateBy { it.user.userId }
        coroutineScope {
            val results = batch.map { (uid, lastval) ->
                async {
                    uid to lastval to semaphore.withPermit {
                        runCatching { repo.userEvents(uid, lastval) }
                    }
                }
            }.awaitAll()
            results.forEach { (task, outcome) ->
                val (uid, lastval) = task
                val page = outcome.getOrElse { e ->
                    if (e is CancellationException) throw e
                    if (firstError == null) firstError = e.userMessage()
                    return@forEach
                }
                anySuccess = true
                val fallback = knownUsers[uid]?.user
                page.links.forEach { raw ->
                    // 动态条目通常不带嵌套 user，缺失时用关注列表里的资料补齐
                    val link = if (fallback != null && raw.user.userId.isBlank() && raw.user.username.isBlank()) {
                        raw.copy(user = fallback)
                    } else {
                        raw
                    }
                    collected.putIfAbsent(link.linkId, link)
                }
                val next = page.lastval
                if (next.isBlank() || next == lastval || page.links.isEmpty()) {
                    cursors.remove(uid)
                } else {
                    cursors[uid] = next
                }
            }
        }
        return if (anySuccess) null else firstError
    }

    private fun publish() {
        links = collected.values.sortedWith(
            compareByDescending<LinkItem> { it.createAt }.thenByDescending { it.linkId },
        )
    }

    private companion object {
        /** 单轮最多发出的请求数。 */
        const val WINDOW = 10

        /** 单轮里最多给几个新关注用户拉第一页（其余名额留给已有用户的翻页）。 */
        const val FIRST_PAGE_SHARE = 6

        /** 并发请求上限，避免一次性打爆接口。 */
        const val CONCURRENCY = 4
    }
}
