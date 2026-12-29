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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.DraftItem
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatTime
import com.littleblackbox.app.ui.components.needsLogin
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 草稿箱每页条数：与网页端草稿箱分页大小一致（offset 按已加载条数递增）。 */
private const val DRAFTS_PAGE_SIZE = 40

/**
 * 草稿箱页（需要登录）：
 * - 列表来自 GET /bbs/app/link/drafts（offset 为已加载条数，按 limit=40 分页）；
 * - 展示草稿标题 / 摘要 / 缩略图 / 类型（图文 / 视频 / 文章）与上次编辑时间；
 * - 点击图文草稿进入发帖页继续编辑（edit/info 回填后再次保存走 edit=1&link_id）；
 * - 单条可删除（确认后调 change/status?status=0），删除成功后本地移除；
 * - 返回本页或保存草稿后，通过 Graph.draftsVersion 触发重新加载。
 */
@Composable
fun DraftsPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val session = Graph.session
    val toast = rememberToaster()
    val scope = rememberCoroutineScope()
    val loggedIn = session.isLoggedIn
    val profileUserId = session.profile?.userId
    val draftsVersion = Graph.draftsVersion
    val bottomInset = LocalBottomContentInset.current

    var items by remember { mutableStateOf<List<DraftItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var needsLogin by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<DraftItem?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // 首次加载 / 登录状态变化 / 草稿变更版本递增 / 点击重试：重新拉取第一页
    LaunchedEffect(loggedIn, profileUserId, draftsVersion, attempt) {
        if (!loggedIn) {
            items = emptyList()
            loading = false
            error = null
            needsLogin = false
            hasMore = false
            return@LaunchedEffect
        }
        loading = true
        error = null
        needsLogin = false
        try {
            val page = repo.drafts(offset = 0, limit = DRAFTS_PAGE_SIZE)
            items = page.drafts.distinctBy { it.linkId }
            hasMore = page.hasMore && page.drafts.isNotEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.userMessage()
            needsLogin = e.needsLogin()
        } finally {
            loading = false
        }
    }

    // 接近列表底部时自动加载下一页
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, hasMore, loading, loadingMore, loggedIn, items.size) {
        if (!nearEnd || !hasMore || loading || loadingMore || !loggedIn || items.isEmpty()) return@LaunchedEffect
        loadingMore = true
        try {
            val page = repo.drafts(offset = items.size, limit = DRAFTS_PAGE_SIZE)
            val known = items.mapTo(HashSet()) { it.linkId }
            val fresh = page.drafts.filter { known.add(it.linkId) }
            items = items + fresh
            // 返回空页时立刻停止，避免触底后反复请求同一 offset
            hasMore = page.hasMore && fresh.isNotEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            hasMore = false
            toast(e.userMessage())
        } finally {
            loadingMore = false
        }
    }

    val openDraft: (DraftItem) -> Unit = { item ->
        when {
            item.hasVideo -> toast("暂不支持在 App 内编辑视频草稿，请到网页端编辑")
            item.linkTag in setOf(26, 27, 28) ->
                navigator.push(Screen.Publish(editLinkId = item.linkId, asDraft = true))
            else -> toast("暂不支持在 App 内编辑文章草稿，请到网页端编辑")
        }
    }

    SubPageScaffold(
        title = "草稿箱",
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when {
                !loggedIn -> LoginRequiredView(
                    message = "登录后才能查看草稿箱",
                    actionText = "去登录",
                    onLogin = { navigator.push(Screen.Login) },
                )
                loading && items.isEmpty() -> LoadingView()
                error != null && items.isEmpty() -> {
                    if (needsLogin) {
                        LoginRequiredView(
                            message = error.orEmpty(),
                            actionText = "去登录",
                            onLogin = { navigator.push(Screen.Login) },
                        )
                    } else {
                        ErrorView(error.orEmpty(), onRetry = { attempt += 1 })
                    }
                }
                items.isEmpty() -> EmptyView(
                    "草稿箱是空的\n在发帖页点击「保存草稿」，未发布的帖子会保存在这里",
                )
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp + bottomInset),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.linkId }) { item ->
                        DraftRow(
                            item = item,
                            onClick = { openDraft(item) },
                            onDelete = { pendingDelete = item },
                        )
                    }
                    if (loadingMore) {
                        item(key = "loading_more") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                InfiniteProgressIndicator(size = 22.dp, color = MiuixTheme.colorScheme.primary)
                            }
                        }
                    } else if (!hasMore) {
                        item(key = "footer") {
                            Text(
                                text = "没有更多草稿了",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            // 删除确认弹窗（位于 SubPageScaffold 内容作用域内，渲染到根 Scaffold 的弹窗宿主）
            val target = pendingDelete
            if (target != null) {
                OverlayDialog(
                    show = true,
                    title = "删除草稿",
                    summary = "确定要删除草稿「${target.displayTitle}」吗？删除后无法恢复。",
                    onDismissRequest = { if (!deleting) pendingDelete = null },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActionTextButton(
                            text = "取消",
                            onClick = { pendingDelete = null },
                            modifier = Modifier.weight(1f),
                            enabled = !deleting,
                        )
                        ActionTextButton(
                            text = if (deleting) "删除中…" else "删除",
                            onClick = {
                                if (!deleting) {
                                    scope.launch {
                                        deleting = true
                                        try {
                                            repo.deleteDraft(target.linkId)
                                            items = items.filterNot { it.linkId == target.linkId }
                                            pendingDelete = null
                                            toast("已删除草稿")
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            toast(e.userMessage())
                                            if (e.needsLogin()) {
                                                pendingDelete = null
                                                navigator.push(Screen.Login)
                                            }
                                        } finally {
                                            deleting = false
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !deleting,
                            primary = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DraftRow(
    item: DraftItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val thumb = item.thumbs.firstOrNull().orEmpty()
            if (thumb.isNotBlank()) {
                XImage(
                    url = thumb,
                    modifier = Modifier.width(84.dp).height(64.dp),
                    cornerRadius = 10.dp,
                    contentDescription = "草稿缩略图",
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(84.dp)
                        .height(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(MiuixIcons.Symbol.Edit, null, Modifier.size(24.dp), colors.onBackgroundVariant)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.displayTitle,
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val desc = item.description.trim()
                if (item.title.isNotBlank() && desc.isNotEmpty() && desc != item.title.trim()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = desc,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                val typeLabel = when {
                    item.hasVideo -> "视频"
                    item.linkTag in setOf(26, 27, 28) -> "图文"
                    else -> "文章"
                }
                val time = formatTime(item.modifyAt)
                Text(
                    text = if (time.isBlank()) typeLabel else "$typeLabel · 上次编辑 $time",
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onDelete,
                minWidth = 34.dp,
                minHeight = 34.dp,
            ) {
                MiuixIcon(
                    MiuixIcons.Symbol.Delete,
                    "删除草稿",
                    Modifier.size(17.dp),
                    colors.onSurfaceVariantActions,
                )
            }
        }
    }
}
