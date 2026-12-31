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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.CyFavItem
import com.littleblackbox.app.data.FavFolder
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.PageResult
import com.littleblackbox.app.ui.PagedList
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.FavPostCard
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PagerFooter
import com.littleblackbox.app.ui.components.PullRefresh
import com.littleblackbox.app.ui.components.PullablePlaceholder
import com.littleblackbox.app.ui.components.SingleLineInput
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.maxLengthInput
import com.littleblackbox.app.ui.components.needsLogin
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import com.littleblackbox.app.ui.rememberLoad
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddFolder
import top.yukonga.miuix.kmp.icon.symbol.Bookmarked
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 收藏夹弹窗状态：folder 为空表示新建，否则为重命名该收藏夹。 */
private data class FolderDialogState(val folder: FavFolder?)

/**
 * 收藏页：
 * - 顶部分段标签：「内容」（全部收藏）、「插眼」（我插眼过的帖子）、「收藏夹」（管理收藏夹）；
 * - 内容标签下展示新版大卡片（作者行 + 标题 + 摘要 + 图片拼图 + 话题/日期/互动数据）；
 * - 插眼标签下复用同一卡片，并在卡片上方显示插眼时间与留言；
 * - 收藏夹标签下可新建 / 重命名收藏夹，点击收藏夹进入该收藏夹的独立页面（Screen.FavFolderLinks）；
 * - 卡片右上角「更多」可取消收藏；弹窗均位于 SubPageScaffold 内容作用域内，并统一渲染到根 Scaffold 的弹窗宿主。
 */
@Composable
fun FavFoldersPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val loggedIn = Graph.session.isLoggedIn
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val handle = rememberLoad(loggedIn) { if (loggedIn) repo.favFolders() else emptyList() }

    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<FolderDialogState?>(null) }
    val nameInputState = rememberTextFieldState()
    val nameInputFilter = remember { maxLengthInput(20) }
    var saving by remember { mutableStateOf(false) }
    // 按 folderId 缓存分页状态，切换标签再切回来时不重新加载
    val pagers = remember { mutableMapOf<String, PagedList<LinkItem>>() }

    fun pagerFor(folderId: String): PagedList<LinkItem> = pagers.getOrPut(folderId) {
        PagedList(keyOf = { it.linkId }) { key ->
            val offset = key?.toIntOrNull() ?: 0
            val (items, more) = repo.favFolderLinks(folderId, offset)
            val hasMore = more && items.isNotEmpty()
            PageResult(
                items = items,
                nextKey = if (hasMore) (offset + items.size).toString() else null,
                hasMore = hasMore,
            )
        }
    }

    // 「插眼」列表：服务端按 lastval 游标分页，key 即上一页返回的 lastval（首页为 null）
    val cyPager = remember(loggedIn) {
        PagedList<CyFavItem>(keyOf = { it.link.linkId }) { key ->
            val page = repo.cyFavLinks(lastval = key.orEmpty())
            val hasMore = page.items.isNotEmpty() && page.lastval.isNotBlank() && page.lastval != key
            PageResult(
                items = page.items,
                nextKey = if (hasMore) page.lastval else null,
                hasMore = hasMore,
            )
        }
    }

    fun openDialog(state: FolderDialogState, initialName: String) {
        nameInputState.setTextAndPlaceCursorAtEnd(initialName)
        dialog = state
    }

    fun submitFolderDialog() {
        val current = dialog ?: return
        val name = nameInputState.text.toString().trim()
        if (name.isEmpty()) {
            toast("请输入收藏夹名称")
            return
        }
        if (saving) return
        val renaming = current.folder
        scope.launch {
            saving = true
            try {
                repo.addFavFolder(name, renaming?.id.orEmpty())
                dialog = null
                nameInputState.clearText()
                toast(if (renaming == null) "已新建收藏夹" else "已重命名收藏夹")
                handle.retry()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    dialog = null
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            } finally {
                saving = false
            }
        }
    }

    fun refreshCurrent() {
        handle.retry()
        // 「内容」「插眼」标签各自持有分页；「收藏夹」标签只刷新收藏夹列表本身（已由 handle.retry 触发）
        if (selectedIndex == 0) pagers[""]?.refresh(scope)
        if (selectedIndex == 1) cyPager.refresh(scope)
    }

    val listPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp)

    SubPageScaffold(
        title = "收藏",
        onBack = { navigator.pop() },
        actions = {
            IconButton(
                onClick = { refreshCurrent() },
                minWidth = 44.dp,
                minHeight = 44.dp,
            ) {
                MiuixIcon(MiuixIcons.Symbol.Refresh, "刷新收藏", Modifier.size(22.dp))
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (!loggedIn) {
                LoginRequiredView(
                    message = "登录后才能查看我的收藏",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else {
                when (val state = handle.state) {
                    LoadState.Loading -> LoadingView()
                    is LoadState.Error -> ErrorView(state.message, onRetry = { handle.retry() })
                    is LoadState.Ready -> {
                        val folders = state.data
                        val safeIndex = selectedIndex.coerceIn(0, 2)
                        Column(Modifier.fillMaxSize()) {
                            FavTabBar(
                                selectedIndex = safeIndex,
                                onSelect = { selectedIndex = it },
                            )
                            Box(Modifier.fillMaxWidth().weight(1f)) {
                                when (safeIndex) {
                                    0 -> FavLinksView(
                                        folderId = "",
                                        pager = pagerFor(""),
                                        navigator = navigator,
                                        emptyText = "还没有收藏的帖子\n遇到喜欢的内容记得点个收藏",
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = listPadding,
                                    )
                                    1 -> CyFavView(
                                        pager = cyPager,
                                        navigator = navigator,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = listPadding,
                                    )
                                    else -> FavFoldersManageView(
                                        folders = folders,
                                        onOpenFolder = { folder ->
                                            // 自定义收藏夹改为进入独立页面查看，顶部保持只有两个标签
                                            navigator.push(Screen.FavFolderLinks(folder.id, folder.name))
                                        },
                                        onCreate = { openDialog(FolderDialogState(folder = null), "") },
                                        onRename = { folder -> openDialog(FolderDialogState(folder = folder), folder.name) },
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = listPadding,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 新建 / 重命名收藏夹弹窗（必须位于 SubPageScaffold 内容 lambda 内才能被 MiuixPopupHost 渲染）
            dialog?.let { current ->
                val renaming = current.folder
                OverlayDialog(
                    show = true,
                    title = if (renaming == null) "新建收藏夹" else "重命名收藏夹",
                    summary = if (renaming == null) {
                        "给收藏夹起个名字，收藏帖子时可以选择它"
                    } else {
                        "修改收藏夹名称（原名称：${renaming.name}）"
                    },
                    onDismissRequest = { if (!saving) dialog = null },
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        TextField(
                            state = nameInputState,
                            modifier = Modifier.fillMaxWidth(),
                            label = "收藏夹名称（最多 20 字）",
                            useLabelAsPlaceholder = true,
                            inputTransformation = nameInputFilter,
                            lineLimits = SingleLineInput,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${nameInputState.text.length}/20",
                            style = MiuixTheme.textStyles.footnote2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ActionTextButton(
                                text = "取消",
                                onClick = { dialog = null },
                                modifier = Modifier.weight(1f),
                                enabled = !saving,
                            )
                            ActionTextButton(
                                text = when {
                                    saving -> "保存中…"
                                    renaming == null -> "创建"
                                    else -> "保存"
                                },
                                onClick = { submitFolderDialog() },
                                modifier = Modifier.weight(1f),
                                enabled = !saving && nameInputState.text.isNotBlank(),
                                primary = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 顶部分段标签：统一 AppTabRow（「内容」「插眼」「收藏夹」三个标签）。 */
@Composable
private fun FavTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    AppTabRow(
        tabs = listOf("内容", "插眼", "收藏夹"),
        selectedTabIndex = selectedIndex,
        onTabSelected = onSelect,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
    )
}

/** 收藏夹管理视图：新建入口 + 收藏夹列表（点击进入对应收藏夹页面，右侧可重命名）。 */
@Composable
private fun FavFoldersManageView(
    folders: List<FavFolder>,
    onOpenFolder: (FavFolder) -> Unit,
    onCreate: () -> Unit,
    onRename: (FavFolder) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val colors = MiuixTheme.colorScheme
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "fav_folder_create") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = onCreate,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        MiuixIcon(MiuixIcons.Symbol.AddFolder, null, Modifier.size(21.dp), colors.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "新建收藏夹",
                            style = MiuixTheme.textStyles.subtitle,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "收藏帖子时可选择收藏到哪个收藏夹",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                        )
                    }
                    MiuixIcon(
                        MiuixIcons.Symbol.ChevronForward,
                        null,
                        Modifier.size(16.dp),
                        colors.onSurfaceVariantActions,
                    )
                }
            }
        }
        itemsIndexed(
            items = folders,
            key = { index, folder -> "fav_folder_${folder.id}_${folder.name}_$index" },
        ) { _, folder ->
            val transition = LocalCardTransitionController.current
            val cardBounds = remember { CardBounds() }
            val target = Screen.FavFolderLinks(folder.id, folder.name)
            Card(
                modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
                onClick = { transition.openFromCard(target, cardBounds) { onOpenFolder(folder) } },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        MiuixIcon(MiuixIcons.Symbol.Folder, null, Modifier.size(20.dp), colors.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = folder.name,
                            style = MiuixTheme.textStyles.subtitle,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (folder.count > 0) "${folder.count} 篇帖子" else "点击查看收藏夹内容",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                        )
                    }
                    IconButton(
                        onClick = { onRename(folder) },
                        minWidth = 34.dp,
                        minHeight = 34.dp,
                    ) {
                        MiuixIcon(
                            MiuixIcons.Symbol.Edit,
                            "重命名 ${folder.name}",
                            Modifier.size(17.dp),
                            colors.onSurfaceVariantActions,
                        )
                    }
                    MiuixIcon(
                        MiuixIcons.Symbol.ChevronForward,
                        null,
                        Modifier.size(16.dp),
                        colors.onSurfaceVariantActions,
                    )
                }
            }
        }
        if (folders.isEmpty()) {
            item(key = "fav_folder_empty") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MiuixIcon(
                            MiuixIcons.Symbol.Folder,
                            null,
                            Modifier.size(36.dp),
                            colors.onBackgroundVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "还没有自定义收藏夹",
                            style = MiuixTheme.textStyles.subtitle,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "点击上方「新建收藏夹」创建一个，收藏帖子时可以选择它",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        item(key = "fav_folder_tip") {
            Text(
                text = "提示：收藏夹支持新建与重命名；接口暂不提供删除收藏夹，如需删除请到官方 App 操作。",
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onBackgroundVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}

/**
 * 收藏帖子列表视图（内容标签与自定义收藏夹共用）：
 * 下拉刷新 + 触底加载更多；卡片「更多」→ 确认弹窗取消收藏。
 */
@Composable
private fun FavLinksView(
    folderId: String,
    pager: PagedList<LinkItem>,
    navigator: AppNavigator,
    emptyText: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val repo = Graph.repo
    val profile = Graph.session.profile
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    var unfavourTarget by remember { mutableStateOf<LinkItem?>(null) }
    var unfavouring by remember { mutableStateOf(false) }

    LaunchedEffect(pager) { pager.ensureLoaded(scope) }

    Box(modifier) {
        PullRefresh(
            isRefreshing = pager.isRefreshing,
            onRefresh = { pager.refresh(scope) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                pager.isLoading && pager.items.isEmpty() -> PullablePlaceholder(contentPadding = contentPadding) {
                    LoadingView()
                }
                pager.error != null && pager.items.isEmpty() -> PullablePlaceholder(contentPadding = contentPadding) {
                    ErrorView(pager.error.orEmpty(), onRetry = { pager.retry(scope) })
                }
                pager.items.isEmpty() -> PullablePlaceholder(contentPadding = contentPadding) {
                    EmptyView(emptyText)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(pager.items, key = { it.linkId }) { link ->
                        FavPostCard(
                            link = link,
                            onClick = { navigator.push(Screen.Post(link.linkId)) },
                            onUserClick = {
                                if (link.user.userId.isNotBlank()) {
                                    navigator.push(Screen.User(link.user.userId, link.user.username))
                                }
                            },
                            onTopicClick = { navigator.push(Screen.Topic(it.topicId, it.name)) },
                            onMoreClick = { unfavourTarget = link },
                        )
                    }
                    item(key = "fav_links_footer_$folderId") { PagerFooter(pager) }
                }
            }
        }

        unfavourTarget?.let { target ->
            OverlayDialog(
                show = true,
                title = "取消收藏",
                summary = "确定要将「${target.title.ifBlank { "这条内容" }}」移出收藏吗？",
                onDismissRequest = { if (!unfavouring) unfavourTarget = null },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActionTextButton(
                        text = "取消",
                        onClick = { unfavourTarget = null },
                        modifier = Modifier.weight(1f),
                        enabled = !unfavouring,
                    )
                    ActionTextButton(
                        text = if (unfavouring) "处理中…" else "取消收藏",
                        onClick = {
                            val uid = profile?.userId.orEmpty()
                            if (uid.isBlank()) {
                                unfavourTarget = null
                                toast("请先登录小黑盒账号")
                                navigator.push(Screen.Login)
                            } else if (!unfavouring) {
                                scope.launch {
                                    unfavouring = true
                                    try {
                                        repo.favourLink(target.linkId, uid, favour = false)
                                        unfavourTarget = null
                                        toast("已取消收藏")
                                        pager.refresh(scope)
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        toast(e.userMessage())
                                    } finally {
                                        unfavouring = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = !unfavouring,
                        primary = true,
                    )
                }
            }
        }
    }
}

/**
 * 「插眼」列表视图：下拉刷新 + 触底加载更多（lastval 游标）。
 * 卡片复用 FavPostCard，上方附加一行「插眼于 时间 · 留言」；点击进入帖子详情。
 * 插眼在服务端是一条评论，取消插眼没有独立接口（需删除对应评论），这里不提供移除操作。
 */
@Composable
private fun CyFavView(
    pager: PagedList<CyFavItem>,
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val colors = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager) { pager.ensureLoaded(scope) }

    Box(modifier) {
        PullRefresh(
            isRefreshing = pager.isRefreshing,
            onRefresh = { pager.refresh(scope) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                pager.isLoading && pager.items.isEmpty() -> PullablePlaceholder(contentPadding = contentPadding) {
                    LoadingView()
                }
                pager.error != null && pager.items.isEmpty() -> PullablePlaceholder(contentPadding = contentPadding) {
                    ErrorView(pager.error.orEmpty(), onRetry = { pager.retry(scope) })
                }
                pager.items.isEmpty() -> PullablePlaceholder(contentPadding = contentPadding) {
                    EmptyView("还没有插眼过的帖子\n在帖子评论区点「插眼」可以稍后再看")
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(pager.items, key = { it.link.linkId }) { item ->
                        Column(Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MiuixIcon(
                                    MiuixIcons.Symbol.Bookmarked,
                                    null,
                                    Modifier.size(15.dp),
                                    colors.onBackgroundVariant,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = buildString {
                                        append("插眼于 ")
                                        append(formatCyTime(item.cyAt))
                                        if (item.text.isNotBlank()) {
                                            append(" · ")
                                            append(item.text)
                                        }
                                    },
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onBackgroundVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            FavPostCard(
                                link = item.link,
                                onClick = { navigator.push(Screen.Post(item.link.linkId)) },
                                onUserClick = {
                                    if (item.link.user.userId.isNotBlank()) {
                                        navigator.push(Screen.User(item.link.user.userId, item.link.user.username))
                                    }
                                },
                                onTopicClick = { navigator.push(Screen.Topic(it.topicId, it.name)) },
                            )
                        }
                    }
                    item(key = "fav_cy_footer") { PagerFooter(pager) }
                }
            }
        }
    }
}

/** 插眼时间：只精确到分钟（列表场景不需要秒）。 */
private fun formatCyTime(seconds: Long): String {
    if (seconds <= 0L) return "未知时间"
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
    return sdf.format(Date(seconds * 1000L))
}

/** 收藏夹内的帖子列表（需要登录；由收藏页「收藏夹」标签点击某个收藏夹进入）。 */
@Composable
fun FavFolderLinksPage(folderId: String, name: String, navigator: AppNavigator) {
    val repo = Graph.repo
    val loggedIn = Graph.session.isLoggedIn
    val pager = remember(folderId, loggedIn) {
        PagedList<LinkItem>(keyOf = { it.linkId }) { key ->
            val offset = key?.toIntOrNull() ?: 0
            val (items, more) = repo.favFolderLinks(folderId, offset)
            val hasMore = more && items.isNotEmpty()
            PageResult(
                items = items,
                nextKey = if (hasMore) (offset + items.size).toString() else null,
                hasMore = hasMore,
            )
        }
    }

    SubPageScaffold(
        title = name.ifBlank { "收藏夹" },
        onBack = { navigator.pop() },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (!loggedIn) {
                LoginRequiredView(
                    message = "登录后才能查看收藏夹内容",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else {
                FavLinksView(
                    folderId = folderId,
                    pager = pager,
                    navigator = navigator,
                    emptyText = "这个收藏夹还没有帖子\n去收藏一些喜欢的内容吧",
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 16.dp),
                )
            }
        }
    }
}
