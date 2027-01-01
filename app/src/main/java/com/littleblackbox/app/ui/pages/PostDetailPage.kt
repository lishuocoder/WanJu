package com.littleblackbox.app.ui.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.littleblackbox.app.data.Comment
import com.littleblackbox.app.data.BOTTOM_BAR_LIQUID_GLASS
import com.littleblackbox.app.data.CommentFloor
import com.littleblackbox.app.data.EmojiCatalog
import com.littleblackbox.app.data.FavFolder
import com.littleblackbox.app.data.GameDetail
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.XhhEmoji
import com.littleblackbox.app.data.XhhEmojiGroup
import com.littleblackbox.app.data.emojiInsertToken
import com.littleblackbox.app.data.readImagePayload
import com.littleblackbox.app.data.PostBlock
import com.littleblackbox.app.data.PostDetail
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.data.UserBrief
import com.littleblackbox.app.data.XhhException
import com.littleblackbox.app.data.parsePostBody
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.AppTabRow
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.BackIconButton
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.CommentImages
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.FeedCard
import com.littleblackbox.app.ui.components.ImageGrid
import com.littleblackbox.app.ui.components.ImageViewer
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.LocalStatusBarScrimController
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.SingleLineInput
import com.littleblackbox.app.ui.components.SharePoster
import com.littleblackbox.app.ui.components.TopicChip
import com.littleblackbox.app.ui.components.VideoPlayerOverlay
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.collapsibleHeader
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.formatTime
import com.littleblackbox.app.ui.components.insertAtCursor
import com.littleblackbox.app.ui.components.maxLengthInput
import com.littleblackbox.app.ui.components.maxLinesInput
import com.littleblackbox.app.ui.components.needsLogin
import com.littleblackbox.app.ui.components.nonTopWindowInsets
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.components.rememberBarBackdrop
import com.littleblackbox.app.ui.components.rememberFloatingBarBlurStyle
import com.littleblackbox.app.ui.components.rememberHideHeaderConnection
import com.littleblackbox.app.ui.components.rememberHideHeaderState
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import com.littleblackbox.app.ui.rememberLoad
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Image
import top.yukonga.miuix.kmp.icon.symbol.LikeFill
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.ReplyAll
import top.yukonga.miuix.kmp.icon.symbol.Report
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.StarFill
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 评论/回复的发送目标：顶级评论 replyId 与 rootId 均为 -1。 */
private data class ReplyTarget(val replyId: Long, val rootId: Long, val name: String)

/** 底部悬浮评论栏（胶囊 56dp + 上留白 8dp + 与首页悬浮导航栏一致的底部留白 24dp）额外占用的高度：列表底部多留这一段，最后一条内容才能滚到胶囊上方。 */
private val POST_FLOATING_BAR_SPACE = 88.dp


/**
 * 帖子详情页：
 * - 正文（JSON 块 / HTML 两种形态统一解析为段落 + 图片）、站内视频播放
 * - 楼层评论列表（分页加载更多 + 热门/最新/最早排序）、楼中楼回复预览与完整展开
 * - 点赞 / 收藏（可选收藏夹）/ 评论点赞 / 发表评论与回复（均需登录，未登录时引导到登录页）
 * - 点击评论直接回复；自己的帖子可编辑/删除，自己的评论可删除
 * - 分享面板：复制链接 / 系统分享 / 生成带二维码的海报图片
 * - 详情接口匿名访问会触发验证码（show_captcha），因此匿名状态下展示登录引导
 */
@Composable
fun PostDetailPage(linkId: Long, navigator: AppNavigator) {
    val repo = Graph.repo
    val session = Graph.session
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val accentColor = MiuixTheme.colorScheme.primary.toArgb()

    var detail by remember(linkId) { mutableStateOf<PostDetail?>(null) }
    var loading by remember(linkId) { mutableStateOf(true) }
    var loadError by remember(linkId) { mutableStateOf<XhhException?>(null) }
    var attempt by remember(linkId) { mutableIntStateOf(0) }
    var page by remember(linkId) { mutableIntStateOf(1) }
    var loadingMore by remember(linkId) { mutableStateOf(false) }
    var moreError by remember(linkId) { mutableStateOf<String?>(null) }
    var sortFilter by remember(linkId) { mutableStateOf("hot") }
    var ownerOnly by rememberSaveable(linkId) { mutableStateOf(false) }
    // 顶部「正文 / 评论」切换：0 = 正文，1 = 评论；两页用 HorizontalPager 承载，可左右滑动切换
    var viewMode by rememberSaveable(linkId) { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(initialPage = viewMode) { 2 }
    val bodyListState = rememberLazyListState()
    val commentsListState = rememberLazyListState()
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { viewMode = it }
    }

    // 点赞 / 收藏 / 评论点赞 在本地先行覆盖（写接口不返回最新计数）
    var liked by remember(linkId) { mutableStateOf<Boolean?>(null) }
    var likeCount by remember(linkId) { mutableStateOf<Int?>(null) }
    var favoured by remember(linkId) { mutableStateOf<Boolean?>(null) }
    var favourCount by remember(linkId) { mutableStateOf<Int?>(null) }
    var commentDelta by remember(linkId) { mutableIntStateOf(0) }
    val supportOverrides = remember(linkId) { mutableStateMapOf<Long, Boolean>() }
    val subStates = remember(linkId) { mutableStateMapOf<Long, SubState>() }

    // 评论输入区状态
    var showComposer by remember(linkId) { mutableStateOf(false) }
    val draftState = rememberTextFieldState()
    var draftOwnerLinkId by rememberSaveable { mutableLongStateOf(linkId) }
    var replyTarget by remember(linkId) { mutableStateOf<ReplyTarget?>(null) }
    var submitting by remember(linkId) { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    // 评论带图 / 表情 / 插眼状态
    val pendingCommentImages = remember(linkId) { mutableStateListOf<PickedImage>() }
    var readingCommentImages by remember(linkId) { mutableStateOf(false) }
    var sendingCy by remember(linkId) { mutableStateOf(false) }
    var commentEmojiGroups by remember { mutableStateOf(EmojiCatalog.cachedGroups()) }
    var commentEmojiLoading by remember { mutableStateOf(false) }

    // 评论图片：系统照片选择器多选（最多 9 张），读取字节与宽高后暂存，发送时随评论一起上传
    val commentImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            readingCommentImages = true
            try {
                val remain = (9 - pendingCommentImages.size).coerceAtLeast(0)
                if (remain == 0) {
                    toast("最多添加 9 张图片")
                    return@launch
                }
                if (uris.size > remain) toast("最多添加 9 张图片，已保留前 $remain 张")
                uris.take(remain).forEach { uri ->
                    val payload = readImagePayload(context, uri)
                    if (payload != null) {
                        pendingCommentImages.add(PickedImage(uri, payload))
                    } else {
                        toast("有图片读取失败，已跳过")
                    }
                }
            } finally {
                readingCommentImages = false
            }
        }
    }

    // 视频 / 分享 / 收藏夹 / 删除 弹层状态
    var videoUrl by remember(linkId) { mutableStateOf<String?>(null) }
    var showShareDialog by remember(linkId) { mutableStateOf(false) }
    var sharingPoster by remember(linkId) { mutableStateOf(false) }
    var showFolderDialog by remember(linkId) { mutableStateOf(false) }
    var folderLoading by remember(linkId) { mutableStateOf(false) }
    var folderError by remember(linkId) { mutableStateOf<String?>(null) }
    var folders by remember(linkId) { mutableStateOf<List<FavFolder>>(emptyList()) }
    var selectedFolderId by remember(linkId) { mutableStateOf("") }
    val newFolderNameState = rememberTextFieldState()
    val newFolderNameFilter = remember { maxLengthInput(20) }
    var creatingFolder by remember(linkId) { mutableStateOf(false) }
    var favourBusy by remember(linkId) { mutableStateOf(false) }
    var showDeletePostDialog by remember(linkId) { mutableStateOf(false) }
    var deletePostBusy by remember(linkId) { mutableStateOf(false) }
    var deleteCommentTarget by remember(linkId) { mutableStateOf<Comment?>(null) }
    var deleteCommentBusy by remember(linkId) { mutableStateOf(false) }
    var commentMenuTarget by remember(linkId) { mutableStateOf<Comment?>(null) }
    var reportTarget by remember(linkId) { mutableStateOf<ReportTarget?>(null) }
    var authorCardTarget by remember(linkId) { mutableStateOf<AuthorCardTarget?>(null) }

    val loggedIn = session.isLoggedIn
    val profileUserId = session.profile?.userId

    // 详情 + 第一页楼层；登录态 / 排序变化时自动重新加载
    LaunchedEffect(linkId, attempt, profileUserId, sortFilter) {
        loading = true
        loadError = null
        moreError = null
        try {
            val d = repo.postDetail(linkId, 1, sortFilter = sortFilter)
            detail = d
            page = 1
            liked = null
            likeCount = null
            favoured = null
            favourCount = null
            commentDelta = 0
            supportOverrides.clear()
            subStates.clear()
        } catch (e: CancellationException) {
            throw e
        } catch (e: XhhException) {
            if (detail == null) loadError = e else toast(e.userMessage())
        } catch (e: Exception) {
            val err = XhhException(XhhException.Kind.NETWORK, e.message ?: "加载失败")
            if (detail == null) loadError = err else toast(err.userMessage())
        } finally {
            loading = false
        }
    }

    // 切换到另一篇帖子（同一组合位置复用）时清空输入框
    LaunchedEffect(linkId) {
        if (draftOwnerLinkId != linkId) {
            draftOwnerLinkId = linkId
            draftState.clearText()
            newFolderNameState.clearText()
            pendingCommentImages.clear()
        }
    }

    LaunchedEffect(showComposer) {
        if (showComposer) {
            runCatching {
                withFrameNanos { }
                focusRequester.requestFocus()
            }
            // 首次打开评论编辑区时加载表情分组（失败由 EmojiCatalog 做 60 秒退避，面板显示暂无表情）
            if (commentEmojiGroups.isEmpty() && !commentEmojiLoading) {
                commentEmojiLoading = true
                try {
                    commentEmojiGroups = EmojiCatalog.groups(repo)
                } finally {
                    commentEmojiLoading = false
                }
            }
        }
    }

    // 相似推荐（匿名可读，失败静默）
    val related = rememberLoad(linkId to "related") { repo.relatedLinks(linkId) }

    fun requireLogin(): Boolean {
        if (loggedIn) return true
        toast("请先登录小黑盒账号")
        navigator.push(Screen.Login)
        return false
    }

    /** 打开话题：关联了游戏的社区优先进入游戏详情页，其余进入社区帖子列表。 */
    fun openTopic(topic: Topic) {
        if (topic.gameAppId > 0L) {
            navigator.push(Screen.Game(topic.gameAppId, topic.name.trim(), topic.gameType.ifBlank { "pc" }))
        } else {
            navigator.push(Screen.Topic(topic.topicId, topic.name))
        }
    }

    fun loadMore() {
        val current = detail ?: return
        if (loadingMore || !current.hasMoreFloors) return
        scope.launch {
            loadingMore = true
            moreError = null
            try {
                val next = repo.postDetail(linkId, page + 1, sortFilter = sortFilter)
                page += 1
                val known = current.floors.mapTo(HashSet()) { it.root.id }
                val merged = current.floors + next.floors.filter { known.add(it.root.id) }
                detail = current.copy(
                    floors = merged,
                    hasMoreFloors = next.hasMoreFloors,
                    totalFloorNum = if (next.totalFloorNum > 0) next.totalFloorNum else current.totalFloorNum,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                moreError = e.userMessage()
            } finally {
                loadingMore = false
            }
        }
    }

    fun toggleLike() {
        val link = detail?.link ?: return
        if (!requireLogin()) return
        val current = liked ?: link.isAward
        val count = likeCount ?: link.awardNum
        scope.launch {
            try {
                repo.awardLink(link.linkId, !current)
                liked = !current
                likeCount = (count + if (current) -1 else 1).coerceAtLeast(0)
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            }
        }
    }

    /** 加载收藏夹列表（收藏弹窗内展示 / 重试）。 */
    fun reloadFolders() {
        if (folderLoading) return
        folderLoading = true
        folderError = null
        scope.launch {
            try {
                folders = repo.favFolders()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                folderError = e.userMessage()
            } finally {
                folderLoading = false
            }
        }
    }

    /** 在收藏弹窗内新建收藏夹，成功后自动选中它。 */
    fun createFolder() {
        val name = newFolderNameState.text.toString().trim()
        if (name.isEmpty()) {
            toast("请输入收藏夹名称")
            return
        }
        if (creatingFolder) return
        scope.launch {
            creatingFolder = true
            try {
                val created = repo.addFavFolder(name)
                val refreshed = runCatching { repo.favFolders() }.getOrDefault(folders)
                folders = refreshed
                val picked = created?.let { c ->
                    refreshed.firstOrNull { it.id.isNotBlank() && it.id == c.id }
                        ?: refreshed.firstOrNull { it.name == c.name }
                        ?: c
                } ?: refreshed.lastOrNull { it.name == name }
                if (picked != null && picked.id.isNotBlank()) {
                    selectedFolderId = picked.id
                    if (refreshed.none { it.id == picked.id }) folders = refreshed + picked
                }
                newFolderNameState.clearText()
                toast("已新建收藏夹")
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
                creatingFolder = false
            }
        }
    }

    /** 把帖子收藏到当前选中的收藏夹。 */
    fun confirmFavour() {
        val link = detail?.link ?: return
        if (favourBusy || folderLoading) return
        val count = favourCount ?: link.favourCount
        scope.launch {
            favourBusy = true
            try {
                repo.favourLink(link.linkId, session.heyboxId, true, selectedFolderId)
                favoured = true
                favourCount = count + 1
                showFolderDialog = false
                toast("已收藏")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    showFolderDialog = false
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            } finally {
                favourBusy = false
            }
        }
    }

    /** 收藏按钮：已收藏则直接取消；未收藏则打开收藏夹选择弹窗。 */
    fun toggleFavour() {
        val link = detail?.link ?: return
        if (!requireLogin()) return
        if (favourBusy) return
        val current = favoured ?: link.isFavour
        if (current) {
            val count = favourCount ?: link.favourCount
            scope.launch {
                favourBusy = true
                try {
                    repo.favourLink(link.linkId, session.heyboxId, false)
                    favoured = false
                    favourCount = (count - 1).coerceAtLeast(0)
                    toast("已取消收藏")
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
                    favourBusy = false
                }
            }
        } else {
            selectedFolderId = ""
            newFolderNameState.clearText()
            folderError = null
            showFolderDialog = true
            reloadFolders()
        }
    }

    fun toggleSupport(comment: Comment) {
        if (!requireLogin()) return
        val current = supportOverrides[comment.id] ?: comment.supported
        val target = !current
        scope.launch {
            try {
                repo.supportComment(comment.id, like = target)
                supportOverrides[comment.id] = target
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            }
        }
    }

    fun startReply(floorRoot: Comment, target: Comment) {
        if (!requireLogin()) return
        replyTarget = if (target.id == floorRoot.id) {
            ReplyTarget(floorRoot.id, floorRoot.id, target.user.displayName)
        } else {
            ReplyTarget(target.id, floorRoot.id, target.user.displayName)
        }
        showComposer = true
    }

    fun openCommentImagePicker() {
        if (readingCommentImages) return
        if (pendingCommentImages.size >= 9) {
            toast("最多添加 9 张图片")
            return
        }
        runCatching {
            commentImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            toast("无法打开图片选择器，请检查系统版本")
        }
    }

    /**
     * 发表评论 / 回复 / 插眼：
     * - 文本与图片至少一项，或纯图片也可发送；发送前逐张上传待发图片为图床 URL，多张用 ";" 连接提交；
     * - cy=true 为插眼（is_cy=1 的顶级评论，不挂回复关系），文本为空时默认发 "CY"。
     */
    fun submitComment(cy: Boolean = false) {
        if (submitting || sendingCy) return
        val text = draftState.text.toString().trim()
        if (!cy && text.isEmpty() && pendingCommentImages.isEmpty()) {
            toast("先写点内容吧")
            return
        }
        val cyText = if (cy) text.ifEmpty { "CY" } else text
        scope.launch {
            if (cy) sendingCy = true else submitting = true
            try {
                val uploaded = ArrayList<String>(pendingCommentImages.size)
                pendingCommentImages.forEach { image ->
                    uploaded += repo.uploadImage(image.payload).url
                }
                if (cy) {
                    repo.createComment(linkId = linkId, text = cyText, isCy = 1, imgs = uploaded)
                } else {
                    val target = replyTarget
                    repo.createComment(
                        linkId = linkId,
                        text = text,
                        replyId = target?.replyId ?: -1L,
                        rootId = target?.rootId ?: -1L,
                        imgs = uploaded,
                    )
                }
                draftState.clearText()
                pendingCommentImages.clear()
                replyTarget = null
                showComposer = false
                toast(if (cy) "插眼成功" else "发表成功")
                // 重新拉取详情与第一页楼层，展示服务端最新数据
                attempt += 1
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
                if (cy) sendingCy = false else submitting = false
            }
        }
    }

    fun buildShareUrl(): String = buildWebShareUrl(linkId, detail?.link?.shareUrl.orEmpty())

    fun copyShareLink() {
        val url = buildShareUrl()
        val ok = runCatching {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            manager.setPrimaryClip(ClipData.newPlainText("帖子链接", url))
        }.isSuccess
        toast(if (ok) "链接已复制" else "复制失败，请稍后重试")
        showShareDialog = false
    }

    fun shareToSystem() {
        val url = buildShareUrl()
        val title = detail?.link?.title.orEmpty().ifBlank { "分享帖子" }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TITLE, title)
            putExtra(Intent.EXTRA_TEXT, url)
        }
        val ok = runCatching { context.startActivity(Intent.createChooser(intent, "分享帖子")) }.isSuccess
        if (!ok) toast("未找到可用的分享应用")
        showShareDialog = false
    }

    fun makePosterAndShare() {
        val currentLink = detail?.link ?: return
        if (sharingPoster) return
        val url = buildShareUrl()
        val summary = currentLink.description.ifBlank {
            parsePostBody(currentLink.rawText)?.paragraphs?.joinToString(" ").orEmpty()
        }.ifBlank { currentLink.title }
        scope.launch {
            sharingPoster = true
            try {
                val file = SharePoster.createPng(context, currentLink, url, summary, accentColor)
                if (file == null) {
                    toast("海报生成失败，请稍后重试")
                    return@launch
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val started = runCatching { context.startActivity(Intent.createChooser(intent, "分享海报")) }.isSuccess
                if (!started) toast("未找到可用的分享应用")
                showShareDialog = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(e.userMessage())
            } finally {
                sharingPoster = false
            }
        }
    }

    /** 展开某楼的子评论：首次从第一页开始，已展开时按游标加载更多。 */
    fun loadSubComments(root: Comment, loadMore: Boolean) {
        val prev = subStates[root.id] ?: SubState()
        if (prev.loading) return
        subStates[root.id] = prev.copy(loading = true, error = null)
        scope.launch {
            try {
                val page = repo.subComments(
                    linkId = linkId,
                    rootCommentId = root.id,
                    lastval = if (loadMore) prev.lastval else "",
                    offset = if (loadMore) prev.replies.size else 0,
                )
                val cur = subStates[root.id] ?: prev
                val known = cur.replies.mapTo(HashSet()) { it.id }
                val merged = cur.replies + page.comments.filter { known.add(it.id) }
                subStates[root.id] = cur.copy(
                    expanded = true,
                    replies = merged,
                    loading = false,
                    hasMore = page.hasMore && page.comments.isNotEmpty(),
                    lastval = page.lastval.ifBlank { cur.lastval },
                    error = null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val cur = subStates[root.id] ?: prev
                subStates[root.id] = cur.copy(loading = false, error = e.userMessage())
            }
        }
    }

    fun deletePost() {
        if (deletePostBusy) return
        scope.launch {
            deletePostBusy = true
            try {
                repo.deleteLink(linkId)
                showDeletePostDialog = false
                toast("帖子已删除")
                navigator.pop()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showDeletePostDialog = false
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            } finally {
                deletePostBusy = false
            }
        }
    }

    fun confirmDeleteComment() {
        val target = deleteCommentTarget ?: return
        if (deleteCommentBusy) return
        scope.launch {
            deleteCommentBusy = true
            try {
                repo.deleteComment(target.id)
                deleteCommentTarget = null
                // 本地立即移除该评论（楼层或楼中楼回复），不再重新拉取第一页：
                // 重新加载会丢掉已翻出的后续楼层，且用户看到的列表在重新进入页面前仍会显示已删评论
                val removedFloor = removeDeletedFloor(detail, target.id)
                if (removedFloor != null) {
                    // 删的是整条楼层：连带丢弃它已展开的楼中楼
                    detail = removedFloor
                    subStates.remove(target.id)
                } else {
                    // 删的是楼中楼回复：从已展开的回复里移除，并同步所在楼层的子评论数
                    val floorId = removeDeletedReply(subStates, target.id)
                    if (floorId != null) {
                        detail = decrementFloorChildNum(detail, floorId)
                    }
                }
                commentDelta -= 1
                toast("评论已删除")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                deleteCommentTarget = null
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    navigator.push(Screen.Login)
                } else {
                    toast(e.userMessage())
                }
            } finally {
                deleteCommentBusy = false
            }
        }
    }

    val link = detail?.link
    val isOwner = link != null && !profileUserId.isNullOrBlank() && link.user.userId == profileUserId
    // 评论总数（含本地删除 / 未刷新计数），评论区标题与底部悬浮栏的「转到评论区」按钮共用
    val commentsTotal = detail?.let { maxOf(it.link.commentNum + commentDelta, it.totalFloorNum + commentDelta) } ?: 0
    // 底部悬浮评论栏背景材质：默认 Haze 磨砂（页面内容层作为模糊源，两段胶囊对身后内容做背景模糊 + 主题色半透明着色）；
    // 设置里底栏样式选「液体玻璃」时同步切换为与主底栏一致的液态玻璃（内容层录制为 miuix-blur 图层，低版本自动降级为纯色胶囊）
    val bottomBarStyle = Graph.ui.state.bottomBarStyle
    val liquidGlassBar = bottomBarStyle == BOTTOM_BAR_LIQUID_GLASS
    val hazeState = rememberHazeState()
    val hazeInput = remember(hazeState) { HazeInput.Sources(hazeState) }
    val blurStyle = rememberFloatingBarBlurStyle(MiuixTheme.colorScheme.surfaceContainer)
    val liquidBarBackdrop = rememberBarBackdrop(enabled = liquidGlassBar)
    val liquidBarRawBackdrop = liquidBarBackdrop?.rawBackdrop
    val isLightTheme = MiuixTheme.colorScheme.background.luminance() >= 0.5f
    val contentBackdropModifier = if (liquidGlassBar) {
        liquidBarBackdrop?.recordModifier() ?: Modifier
    } else {
        Modifier.hazeSource(hazeState)
    }

    /** 底部悬浮栏的「转到评论区」：正文页滚到评论区标题（post_header 之后的 comments_title），评论页滚回列表顶部。 */
    fun jumpToComments() {
        scope.launch {
            if (pagerState.currentPage == 1) {
                commentsListState.animateScrollToItem(0)
            } else {
                bodyListState.animateScrollToItem(if (detail == null) 0 else 1)
            }
        }
    }

    // 图片全屏预览：图片列表 + 起始下标（null 表示未打开）
    var preview by remember(linkId) { mutableStateOf<Pair<List<String>, Int>?>(null) }
    // 顶栏随正文向下滚动隐藏、反向滚动恢复
    val hideState = rememberHideHeaderState()
    val hideConnection = rememberHideHeaderConnection(hideState)
    // 评论编辑态会在全屏盖一层浅色遮罩：遮罩显示期间临时隐藏根布局顶部的状态栏渐变遮罩，让遮罩覆盖整个屏幕
    val scrimController = LocalStatusBarScrimController.current
    DisposableEffect(showComposer) {
        if (showComposer) scrimController.suppress()
        onDispose { if (showComposer) scrimController.release() }
    }

    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Box(Modifier.fillMaxWidth().collapsibleHeader(hideState)) {
                PostDetailTopBar(
                    selectedTab = viewMode,
                    onSelectTab = { index ->
                        viewMode = index
                        if (index != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    },
                    onBack = { navigator.pop() },
                ) {
                    if (link != null) {
                        if (isOwner) {
                            IconButton(
                                onClick = { navigator.push(Screen.Publish(link.linkId)) },
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                            ) {
                                MiuixIcon(MiuixIcons.Symbol.Edit, "编辑帖子", Modifier.size(22.dp))
                            }
                            IconButton(
                                onClick = { showDeletePostDialog = true },
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                            ) {
                                MiuixIcon(MiuixIcons.Symbol.Delete, "删除帖子", Modifier.size(22.dp))
                            }
                        }
                        if (!isOwner) {
                            IconButton(
                                onClick = {
                                    if (requireLogin()) {
                                        reportTarget = ReportTarget(
                                            linkId = link.linkId,
                                            author = link.user,
                                            preview = link.title.ifBlank { link.description },
                                        )
                                    }
                                },
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                            ) {
                                MiuixIcon(MiuixIcons.Symbol.Report, "举报帖子", Modifier.size(22.dp))
                            }
                        }
                        IconButton(
                            onClick = { showShareDialog = true },
                            minWidth = 44.dp,
                            minHeight = 44.dp,
                        ) {
                            MiuixIcon(MiuixIcons.Symbol.Share, "分享", Modifier.size(22.dp))
                        }
                    }
                }
            }
        },
        bottomBar = {
            // 收起态是悬浮在页面底部的胶囊栏（见下方 outer Box 内的 PostFloatingBar），
            // 只有展开评论编辑区时才占用 Scaffold 的 bottomBar（随键盘上移并把内容顶上去）
            if (showComposer && link != null && loadError == null) {
                PostComposerSheet(
                    onCancelComposer = {
                        showComposer = false
                        replyTarget = null
                        pendingCommentImages.clear()
                        focusManager.clearFocus()
                    },
                    draftState = draftState,
                    replyTargetName = replyTarget?.name,
                    onCancelReply = { replyTarget = null },
                    onSend = { submitComment() },
                    sending = submitting,
                    focusRequester = focusRequester,
                    emojiGroups = commentEmojiGroups,
                    emojiLoading = commentEmojiLoading,
                    onPickEmoji = { group: XhhEmojiGroup, emoji: XhhEmoji ->
                        draftState.insertAtCursor(emojiInsertToken(group, emoji))
                    },
                    pendingImages = pendingCommentImages.map { it.uri },
                    pickingImage = readingCommentImages,
                    onAddImage = { if (requireLogin()) openCommentImagePicker() },
                    onRemoveImage = { index -> if (index in pendingCommentImages.indices) pendingCommentImages.removeAt(index) },
                    onSendCy = { if (requireLogin()) submitComment(cy = true) },
                    cySending = sendingCy,
                )
            }
        },
        contentWindowInsets = nonTopWindowInsets(),
        containerColor = MiuixTheme.colorScheme.surface,
    ) { inner ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .then(contentBackdropModifier),
        ) {
            val current = detail
            val ownerId = link?.user?.userId.orEmpty()
            val visibleFloors = when {
                current == null -> emptyList()
                ownerOnly && ownerId.isNotBlank() -> current.floors.filter { it.root.user.userId == ownerId }
                else -> current.floors
            }
            // 正文 / 评论两页横向翻页：正文页向左滑进入评论，评论页向右滑回到正文（均跟手并带动画）
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { it },
            ) { page ->
            if (page == 1) {
                // 评论视图：只展示评论区，也可点顶部「正文」或向右滑返回正文
                LazyColumn(
                    state = commentsListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 20.dp + POST_FLOATING_BAR_SPACE),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (current == null) {
                        item(key = "c_state") {
                            Box(Modifier.fillParentMaxSize()) {
                                when {
                                    loading -> LoadingView()
                                    loadError != null -> {
                                        val err = loadError!!
                                        if (err.needsLogin()) {
                                            LoginRequiredView(
                                                message = err.userMessage(),
                                                onLogin = { navigator.push(Screen.Login) },
                                            )
                                        } else {
                                            ErrorView(err.userMessage(), onRetry = { attempt += 1 })
                                        }
                                    }
                                    else -> LoadingView()
                                }
                            }
                        }
                    } else {
                        item(key = "c_comments_title") {
                            CommentsTitle(
                                count = commentsTotal,
                                sortFilter = sortFilter,
                                onSortChange = { value -> if (value != sortFilter) sortFilter = value },
                                ownerOnly = ownerOnly,
                                onOwnerOnlyChange = { ownerOnly = it },
                                showOwnerFilter = ownerId.isNotBlank(),
                            )
                        }
                        if (visibleFloors.isEmpty()) {
                            item(key = "c_comments_empty") {
                                Text(
                                    text = when {
                                        ownerOnly -> if (loading || loadingMore) "评论加载中…" else "楼主还没有发表评论"
                                        loading -> "评论加载中…"
                                        else -> "还没有评论，快来抢沙发吧～"
                                    },
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                )
                            }
                        }
                        items(visibleFloors, key = { "c_floor_${it.root.id}" }) { floor ->
                            FloorView(
                                floor = floor,
                                sub = subStates[floor.root.id] ?: SubState(),
                                canDelete = { c -> !profileUserId.isNullOrBlank() && c.user.userId == profileUserId },
                                supported = { c -> supportOverrides[c.id] ?: c.supported },
                                onLike = { c -> toggleSupport(c) },
                                onReply = { root, target -> startReply(root, target) },
                                onLongClick = { c -> commentMenuTarget = c },
                                onUserClick = { c -> authorCardTarget = AuthorCardTarget(c.user.userId, c.user.displayName, commentId = c.id) },
                                onOpenImages = { images, index -> preview = images to index },
                                onExpandSub = { root, loadMore -> loadSubComments(root, loadMore) },
                                onDelete = { c -> deleteCommentTarget = c },
                            )
                        }
                        item(key = "c_floors_footer") {
                            FloorsFooter(
                                loadingMore = loadingMore,
                                hasMore = current.hasMoreFloors,
                                error = moreError,
                                onLoadMore = { loadMore() },
                            )
                        }
                    }
                }
            } else {
                // 加载态 / 错误态同样渲染在 LazyColumn 内：列表节点自进入页面起就存在，
                // 加载完成后无需抬手重按即可继续拖动（此前 LoadingView 期间没有可滚动节点，期间的手势全部失效）。
                LazyColumn(
                    state = bodyListState,
                    modifier = Modifier.fillMaxSize().nestedScroll(hideConnection),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 20.dp + POST_FLOATING_BAR_SPACE),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                if (current == null) {
                    item(key = "state") {
                        Box(Modifier.fillParentMaxSize()) {
                            when {
                                loading -> LoadingView()
                                loadError != null -> {
                                    val err = loadError!!
                                    if (err.needsLogin()) {
                                        LoginRequiredView(
                                            message = err.userMessage(),
                                            onLogin = { navigator.push(Screen.Login) },
                                        )
                                    } else {
                                        ErrorView(err.userMessage(), onRetry = { attempt += 1 })
                                    }
                                }
                                else -> LoadingView()
                            }
                        }
                    }
                } else {
                    item(key = "post_header") {
                        PostHeader(
                            link = current.link,
                            onUserClick = { authorCardTarget = AuthorCardTarget(current.link.user.userId, current.link.user.displayName, linkId = current.link.linkId) },
                            onTopicClick = { openTopic(it) },
                            onOpenVideo = { url -> videoUrl = url },
                            onOpenImages = { images, index -> preview = images to index },
                            // 正文游戏卡片：点击直达游戏详情页（名称优先用卡片加载到的官方名称）
                            onGameClick = { card, name ->
                                navigator.push(Screen.Game(card.appId, name.ifBlank { card.name }, card.gameType.ifBlank { "pc" }))
                            },
                        )
                    }

                    item(key = "comments_title") {
                        CommentsTitle(
                            count = commentsTotal,
                            sortFilter = sortFilter,
                            onSortChange = { value -> if (value != sortFilter) sortFilter = value },
                            ownerOnly = ownerOnly,
                            onOwnerOnlyChange = { ownerOnly = it },
                            showOwnerFilter = ownerId.isNotBlank(),
                        )
                    }

                    if (visibleFloors.isEmpty()) {
                        item(key = "comments_empty") {
                            Text(
                                text = when {
                                    ownerOnly -> if (loading || loadingMore) "评论加载中…" else "楼主还没有发表评论"
                                    loading -> "评论加载中…"
                                    else -> "还没有评论，快来抢沙发吧～"
                                },
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            )
                        }
                    }

                    items(visibleFloors, key = { it.root.id }) { floor ->
                        FloorView(
                            floor = floor,
                            sub = subStates[floor.root.id] ?: SubState(),
                            canDelete = { c -> !profileUserId.isNullOrBlank() && c.user.userId == profileUserId },
                            supported = { c -> supportOverrides[c.id] ?: c.supported },
                            onLike = { c -> toggleSupport(c) },
                            onReply = { root, target -> startReply(root, target) },
                            onLongClick = { c -> commentMenuTarget = c },
                            onUserClick = { c -> authorCardTarget = AuthorCardTarget(c.user.userId, c.user.displayName, commentId = c.id) },
                            onOpenImages = { images, index -> preview = images to index },
                            onExpandSub = { root, loadMore -> loadSubComments(root, loadMore) },
                            onDelete = { c -> deleteCommentTarget = c },
                        )
                    }

                    item(key = "floors_footer") {
                        FloorsFooter(
                            loadingMore = loadingMore,
                            hasMore = current.hasMoreFloors,
                            error = moreError,
                            onLoadMore = { loadMore() },
                        )
                    }

                    val relatedState = related.state
                    if (relatedState is LoadState.Ready && relatedState.data.isNotEmpty()) {
                        item(key = "related_title") {
                            Text(
                                text = "相关推荐",
                                style = MiuixTheme.textStyles.title3,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(relatedState.data.take(5), key = { "related_${it.linkId}" }) { item ->
                            FeedCard(
                                link = item,
                                onClick = { navigator.push(Screen.Post(item.linkId)) },
                                onUserClick = { if (item.user.userId.isNotBlank()) navigator.push(Screen.User(item.user.userId, item.user.displayName)) },
                                onTopicClick = { openTopic(it) },
                            )
                        }
                    }
                }
            }
            }
            }
            // 回复输入框弹出时的浅色遮罩：点击遮罩收起输入框
            if (showComposer) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                showComposer = false
                                replyTarget = null
                                pendingCommentImages.clear()
                                focusManager.clearFocus()
                            },
                        ),
                )
            }
        }
    }
    // 底部悬浮评论栏：收起态两段磨砂胶囊浮在页面底部（正文 / 评论两页共用），背后垫一层自下而上的渐变遮罩让滚动内容柔和淡出；
    // 展开评论编辑区（showComposer）时换由 Scaffold 的 bottomBar 承载编辑面板，胶囊隐藏
    if (link != null && loadError == null && !showComposer) {
        val surface = MiuixTheme.colorScheme.surface
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(132.dp)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to surface.copy(alpha = 0.6f),
                        1f to surface,
                    ),
                )
                .clearAndSetSemantics { },
        )
        // 底部留白对齐首页悬浮导航栏：至少 24dp，三键导航等有系统导航栏 inset 时取 inset 高度
        val navBarBottom = with(LocalDensity.current) {
            WindowInsets.navigationBars.getBottom(this).toDp()
        }
        PostFloatingBar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 8.dp,
                    bottom = maxOf(24.dp, navBarBottom),
                ),
            hazeInput = hazeInput,
            blurStyle = blurStyle,
            liquidGlass = liquidGlassBar,
            liquidBackdrop = liquidBarRawBackdrop,
            isInLightTheme = isLightTheme,
            commentCount = commentsTotal,
            onShowComposer = {
                if (requireLogin()) {
                    replyTarget = null
                    showComposer = true
                }
            },
            onJumpToComments = { jumpToComments() },
            liked = liked ?: link.isAward,
            likeCount = likeCount ?: link.awardNum,
            onLike = { toggleLike() },
            favoured = favoured ?: link.isFavour,
            favourCount = favourCount ?: link.favourCount,
            onFavour = { toggleFavour() },
        )
    }
    // 全屏图片预览覆盖层：盖住顶栏与底栏
    preview?.let { (images, index) ->
        ImageViewer(images = images, initialIndex = index, onDismiss = { preview = null })
    }
    // 站内视频播放覆盖层
    videoUrl?.let { url ->
        VideoPlayerOverlay(url = url, onDismiss = { videoUrl = null })
    }

    // 分享面板：复制链接 / 系统分享 / 分享海报
    if (showShareDialog && link != null) {
        OverlayDialog(
            show = showShareDialog,
            title = "分享帖子",
            summary = link.title.ifBlank { "把这篇帖子分享给盒友" },
            onDismissRequest = { if (!sharingPoster) showShareDialog = false },
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareActionRow(
                    symbol = MiuixIcons.Symbol.Copy,
                    title = "复制链接",
                    summary = "复制帖子网页链接到剪贴板",
                    onClick = { copyShareLink() },
                )
                ShareActionRow(
                    symbol = MiuixIcons.Symbol.Share,
                    title = "系统分享",
                    summary = "通过其他应用分享帖子链接",
                    onClick = { shareToSystem() },
                )
                ShareActionRow(
                    symbol = MiuixIcons.Symbol.Image,
                    title = if (sharingPoster) "正在生成海报…" else "分享海报",
                    summary = "生成带标题、作者与二维码的分享图片",
                    enabled = !sharingPoster,
                    onClick = { makePosterAndShare() },
                )
                Spacer(Modifier.height(2.dp))
                ActionTextButton(
                    text = "取消",
                    onClick = { showShareDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !sharingPoster,
                )
            }
        }
    }

    // 收藏夹选择弹窗（收藏时选择目标收藏夹，可现场新建）
    if (showFolderDialog && link != null) {
        OverlayDialog(
            show = showFolderDialog,
            title = "收藏帖子",
            summary = "选择要收藏到的收藏夹",
            onDismissRequest = { if (!favourBusy && !creatingFolder) showFolderDialog = false },
        ) {
            Column(Modifier.fillMaxWidth()) {
                when {
                    folderLoading -> Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator(size = 24.dp, color = MiuixTheme.colorScheme.primary)
                    }
                    folderError != null -> Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = folderError.orEmpty(),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        ActionTextButton(text = "重试", onClick = { reloadFolders() }, primary = true)
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            FolderOptionRow(
                                symbol = MiuixIcons.Symbol.StarFill,
                                name = "默认收藏夹",
                                summary = "不指定收藏夹",
                                selected = selectedFolderId.isBlank(),
                                onClick = { selectedFolderId = "" },
                            )
                            folders.forEach { folder ->
                                FolderOptionRow(
                                    symbol = MiuixIcons.Symbol.Folder,
                                    name = folder.name,
                                    summary = if (folder.count > 0) "${folder.count} 篇" else "",
                                    selected = selectedFolderId == folder.id,
                                    onClick = { selectedFolderId = folder.id },
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextField(
                                state = newFolderNameState,
                                modifier = Modifier.weight(1f),
                                label = "新建收藏夹名称",
                                useLabelAsPlaceholder = true,
                                inputTransformation = newFolderNameFilter,
                                lineLimits = SingleLineInput,
                            )
                            Spacer(Modifier.width(8.dp))
                            ActionTextButton(
                                text = if (creatingFolder) "创建中" else "新建",
                                onClick = { createFolder() },
                                enabled = !creatingFolder && newFolderNameState.text.isNotBlank(),
                                primary = true,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ActionTextButton(
                                text = "取消",
                                onClick = { showFolderDialog = false },
                                modifier = Modifier.weight(1f),
                                enabled = !favourBusy && !creatingFolder,
                            )
                            ActionTextButton(
                                text = if (favourBusy) "收藏中…" else "收藏",
                                onClick = { confirmFavour() },
                                modifier = Modifier.weight(1f),
                                enabled = !favourBusy && !creatingFolder,
                                primary = true,
                            )
                        }
                    }
                }
            }
        }
    }

    // 删除帖子确认
    if (showDeletePostDialog && link != null) {
        OverlayDialog(
            show = showDeletePostDialog,
            title = "删除帖子",
            summary = "删除后无法恢复，确定要删除这篇帖子吗？",
            onDismissRequest = { if (!deletePostBusy) showDeletePostDialog = false },
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTextButton(
                    text = "取消",
                    onClick = { showDeletePostDialog = false },
                    modifier = Modifier.weight(1f),
                    enabled = !deletePostBusy,
                )
                ActionTextButton(
                    text = if (deletePostBusy) "删除中…" else "删除",
                    onClick = { deletePost() },
                    modifier = Modifier.weight(1f),
                    enabled = !deletePostBusy,
                    primary = true,
                )
            }
        }
    }

    // 删除评论确认
    deleteCommentTarget?.let { target ->
        OverlayDialog(
            show = true,
            title = "删除评论",
            summary = "删除后无法恢复，确定要删除这条评论吗？",
            onDismissRequest = { if (!deleteCommentBusy) deleteCommentTarget = null },
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTextButton(
                    text = "取消",
                    onClick = { deleteCommentTarget = null },
                    modifier = Modifier.weight(1f),
                    enabled = !deleteCommentBusy,
                )
                ActionTextButton(
                    text = if (deleteCommentBusy) "删除中…" else "删除",
                    onClick = { confirmDeleteComment() },
                    modifier = Modifier.weight(1f),
                    enabled = !deleteCommentBusy,
                    primary = true,
                )
            }
        }
    }

    // 评论长按弹出的操作菜单：复制评论内容 / 举报评论
    commentMenuTarget?.let { target ->
        CommentActionDialog(
            comment = target,
            onReport = {
                commentMenuTarget = null
                if (requireLogin()) {
                    reportTarget = ReportTarget(
                        linkId = linkId,
                        commentId = target.id,
                        author = target.user,
                        preview = target.text,
                    )
                }
            },
            onDismiss = { commentMenuTarget = null },
        )
    }

    // 举报帖子 / 评论弹窗
    reportTarget?.let { target ->
        PostReportDialog(
            target = target,
            onDismiss = { reportTarget = null },
            onNeedLogin = {
                reportTarget = null
                authorCardTarget = null
                navigator.push(Screen.Login)
            },
        )
    }

    // 作者名片弹窗
    authorCardTarget?.let { target ->
        AuthorCardDialog(
            target = target,
            onDismiss = { authorCardTarget = null },
            onOpenProfile = {
                authorCardTarget = null
                navigator.push(Screen.User(target.userId, target.fallbackName))
            },
            onNeedLogin = { navigator.push(Screen.Login) },
        )
    }
    }
}

/** 分享面板里的操作行：图标 + 标题 + 说明。 */
@Composable
private fun ShareActionRow(
    symbol: VariableSymbol,
    title: String,
    summary: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(symbol, null, Modifier.size(22.dp), colors.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.subtitle,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = summary,
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onBackgroundVariant,
            )
        }
    }
}

/** 收藏夹选择行：图标 + 名称 + 说明 + 选中标记。 */
@Composable
private fun FolderOptionRow(
    symbol: VariableSymbol,
    name: String,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(symbol, null, Modifier.size(18.dp), if (selected) colors.primary else colors.onBackgroundVariant)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MiuixTheme.textStyles.body1,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary.isNotBlank()) {
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onBackgroundVariant,
                )
            }
        }
        if (selected) {
            MiuixIcon(MiuixIcons.Symbol.Ok, "已选择", Modifier.size(18.dp), colors.primary)
        }
    }
}

/** 帖子正文头部：作者、标题、正文、图片、视频入口、话题与标签。 */
@Composable
private fun PostHeader(
    link: LinkItem,
    onUserClick: () -> Unit,
    onTopicClick: (Topic) -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenImages: (List<String>, Int) -> Unit,
    onGameClick: (PostBlock.GameCard, String) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val body = remember(link.rawText) { parsePostBody(link.rawText) }
    // 正文排版设置（设置 → 阅读体验 → 正文排版）：只影响正文块的字号、行高倍率与段间距
    val reading = Graph.ui.state
    val bodyFontSp = reading.articleFontSizeSp.coerceIn(14, 26)
    val lineHeightX = reading.articleLineHeightX100.coerceIn(120, 240) / 100f
    val bodyLineHeight = (bodyFontSp * lineHeightX).sp
    val paragraphSpacing = reading.articleParagraphSpacingDp.coerceIn(8, 40).dp
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                url = link.user.avatar,
                size = 40.dp,
                modifier = Modifier.clickable(onClick = onUserClick),
                contentDescription = "${link.user.displayName} 的头像",
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = link.user.displayName,
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    LevelBadge(link.user.level)
                }
                val meta = listOf(formatTime(link.createAt, link.timeDesc), link.ipLocation, link.kindLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (link.title.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            EmojiText(
                text = link.title,
                style = MiuixTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
            )
        }

        val blocks = when {
            body != null && body.blocks.isNotEmpty() -> body.blocks
            body != null && body.paragraphs.isNotEmpty() -> body.paragraphs.map { PostBlock.Paragraph(it) }
            body == null && link.description.isNotBlank() -> listOf(PostBlock.Paragraph(link.description))
            else -> emptyList()
        }
        val images = body?.images.orEmpty().ifEmpty { link.imgs }
        val hasInlineImages = body?.blocks?.any { it is PostBlock.Image } == true
        if (blocks.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(paragraphSpacing)) {
                blocks.forEach { block ->
                    PostBlockView(
                        block = block,
                        bodyFontSp = bodyFontSp,
                        bodyLineHeight = bodyLineHeight,
                        lineHeightX = lineHeightX,
                        onImageClick = { url ->
                            val index = images.indexOf(url)
                            if (index >= 0) onOpenImages(images, index) else onOpenImages(listOf(url), 0)
                        },
                        onGameClick = onGameClick,
                    )
                }
            }
        }

        // 正文里已按原位置穿插图片（带说明）时不再在底部重复展示九宫格；纯图片帖仍用九宫格兜底
        if (!hasInlineImages && images.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            ImageGrid(images = images, onImageClick = { index -> onOpenImages(images, index) })
        }

        if (link.hasVideo && link.videoUrl.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenVideo(link.videoUrl) },
            ) {
                XImage(
                    url = link.cover,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 12.dp,
                    contentDescription = link.title.ifBlank { "视频封面" },
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(MiuixIcons.Symbol.Play, "播放视频", Modifier.size(24.dp), Color.White)
                }
                Text(
                    text = "视频 · 点击在应用内播放",
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MiuixTheme.textStyles.footnote2,
                    color = Color.White,
                )
            }
        }

        if (link.topics.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                link.topics.take(3).forEach { topic ->
                    TopicChip(name = topic.name, onClick = { onTopicClick(topic) })
                }
            }
        }

        if (link.hashtags.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = link.hashtags.joinToString("  ") { "#$it" },
                style = MiuixTheme.textStyles.footnote1,
                color = colors.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 帖子正文的单个结构化块：参考小黑盒正文样式区分标题、引用（左竖线 + 次要色）与普通 / 加粗段落。
 * 字号、行高与段间距来自「设置 → 阅读体验 → 正文排版」。
 */
@Composable
private fun PostBlockView(
    block: PostBlock,
    bodyFontSp: Int,
    bodyLineHeight: TextUnit,
    lineHeightX: Float,
    onImageClick: (String) -> Unit,
    onGameClick: (PostBlock.GameCard, String) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    when (block) {
        is PostBlock.Image -> {
            // 图文混排图片：按原始宽高比铺满正文宽度，图片下方展示说明文字
            val ratio = if (block.width > 0 && block.height > 0) {
                (block.width.toFloat() / block.height.toFloat()).coerceIn(0.4f, 2.5f)
            } else {
                4f / 3f
            }
            Column(Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(ratio)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onImageClick(block.url) },
                ) {
                    XImage(
                        url = block.url,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 12.dp,
                        contentScale = ContentScale.Fit,
                        contentDescription = block.caption.ifBlank { "正文图片" },
                    )
                }
                if (block.caption.isNotBlank()) {
                    Text(
                        text = block.caption,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, start = 2.dp, end = 2.dp),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        is PostBlock.Heading -> {
            // 小标题随正文字号同比放大：一级 / 二级标题 +6sp，其余 +2sp
            val headingSp = bodyFontSp + if (block.level <= 2) 6 else 2
            EmojiText(
                text = block.text,
                style = if (block.level <= 2) MiuixTheme.textStyles.title2 else MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                fontSize = headingSp.sp,
                lineHeight = (headingSp * lineHeightX).sp,
                color = colors.onSurface,
            )
        }
        is PostBlock.Quote -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(start = 2.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(colors.onBackgroundVariant.copy(alpha = 0.45f)),
            )
            Spacer(Modifier.width(12.dp))
            EmojiText(
                text = block.text,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.body2,
                fontSize = bodyFontSp.sp,
                lineHeight = bodyLineHeight,
                color = colors.onBackgroundVariant,
            )
        }
        is PostBlock.Paragraph -> EmojiText(
            text = block.text,
            style = MiuixTheme.textStyles.body1,
            fontSize = bodyFontSp.sp,
            lineHeight = bodyLineHeight,
            fontWeight = if (block.bold) FontWeight.Bold else null,
            color = colors.onSurface,
        )
        is PostBlock.GameCard -> GameCardBlock(block = block, onClick = onGameClick)
    }
}

/**
 * 正文里的小黑盒游戏卡片：封面 + 名称 + 评分/心愿单人数 + 价格（免费 / 现价 / 原价划线 / 折扣），点击直达游戏详情页。
 * 解析阶段只保证拿到 appId，名称、封面、评分与价格按 appId 调游戏详情接口补全；加载中或接口失败时退回解析时已有的名称/封面。
 */
@Composable
private fun GameCardBlock(
    block: PostBlock.GameCard,
    onClick: (PostBlock.GameCard, String) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    val gameType = block.gameType.ifBlank { "pc" }
    var detail by remember(block.appId, gameType) { mutableStateOf<GameDetail?>(null) }
    LaunchedEffect(block.appId, gameType) {
        if (block.appId <= 0L) return@LaunchedEffect
        try {
            detail = Graph.repo.gameDetail(block.appId, gameType)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 补全失败不打断正文：保留解析阶段拿到的名称 / 封面，仍可点击进入详情页
        }
    }
    val name = detail?.name?.trim().orEmpty()
        .ifBlank { block.name.trim() }
        .ifBlank { "游戏 #${block.appId}" }
    val cover = detail?.cover.orEmpty().ifBlank { detail?.icon.orEmpty() }.ifBlank { block.image }
    val score = detail?.score.orEmpty()
    val followNum = detail?.followNum ?: 0
    val target: Screen? = if (block.appId > 0L) Screen.Game(block.appId, name, gameType) else null
    Card(
        modifier = Modifier.fillMaxWidth().recordCardBounds(cardBounds),
        onClick = { transition.openFromCard(target, cardBounds) { onClick(block, name) } },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XImage(
                url = cover,
                modifier = Modifier.width(116.dp).height(66.dp),
                cornerRadius = 10.dp,
                contentDescription = name.ifBlank { "游戏封面" },
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (score.isNotBlank() || followNum > 0) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (score.isNotBlank()) {
                            Text(
                                text = "$score 分",
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                        }
                        if (followNum > 0) {
                            if (score.isNotBlank()) {
                                Text(
                                    text = " · ",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onBackgroundVariant,
                                )
                            }
                            Text(
                                text = "${formatCount(followNum)} 人在心愿单",
                                style = MiuixTheme.textStyles.footnote2,
                                color = colors.onBackgroundVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                val isFree = detail?.isFree == true
                val priceCurrent = detail?.price?.current.orEmpty()
                val priceInitial = detail?.price?.original.orEmpty()
                val discount = detail?.price?.discount ?: 0
                if (isFree || priceCurrent.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isFree) {
                            Text(
                                text = "免费",
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                        } else {
                            Text(
                                text = "¥$priceCurrent",
                                style = MiuixTheme.textStyles.footnote1,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                maxLines = 1,
                            )
                            if (priceInitial.isNotBlank() && priceInitial != priceCurrent) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "¥$priceInitial",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onBackgroundVariant,
                                    textDecoration = TextDecoration.LineThrough,
                                    maxLines = 1,
                                )
                            }
                            if (discount > 0) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "-$discount%",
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
            Spacer(Modifier.width(6.dp))
            MiuixIcon(MiuixIcons.Symbol.ChevronForward, null, Modifier.size(18.dp), colors.onBackgroundVariant)
        }
    }
}

/**
 * 生成对外分享的官方网页链接。
 * 详情接口返回的 share_url 形如 https://api.xiaoheihe.cn/v3/bbs/app/api/web/share?...&link_id=<hash>，
 * 是接口域名的跳转链接，在聊天软件里容易被拦截或提示非官方页面；这里取出其中 hash 形式的 link_id，
 * 拼成官方网页分享链接 https://www.xiaoheihe.cn/app/bbs/link/<hash>（打开后会跳到 H5 分享页）。
 * 取不到 hash 时退回数字 linkId 兜底。
 */
internal fun buildWebShareUrl(linkId: Long, rawShareUrl: String): String {
    val shareId = Regex("""[?&]link_id=([A-Za-z0-9]+)""").find(rawShareUrl)?.groupValues?.getOrNull(1)
        ?.takeIf { it.isNotBlank() }
        ?: linkId.toString()
    return "https://www.xiaoheihe.cn/app/bbs/link/$shareId"
}

/**
 * 帖子详情顶栏：返回键 + 居中「正文 / 评论」胶囊标签（AppTabRow，样式对齐底部悬浮导航栏）+ 右侧操作按钮。
 * 对应参考图三：评论既可在正文页滑到底部查看，也可点这里或直接在正文页右滑直达评论视图。
 */
@Composable
private fun PostDetailTopBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .statusBarsPadding()
            .height(56.dp),
    ) {
        // 右侧操作按钮的实测宽度：胶囊以整屏水平居中，宽度按「两侧按钮中较宽的一侧」各占一份来收窄，避免与按钮重叠
        var actionsWidth by remember { mutableStateOf(0.dp) }
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackIconButton(onClick = onBack)
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.onSizeChanged { actionsWidth = with(density) { it.width.toDp() } },
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        val sideReserve = maxOf(44.dp, actionsWidth)
        val capsuleWidth = (maxWidth - sideReserve * 2 - 8.dp).coerceIn(96.dp, 160.dp)
        AppTabRow(
            tabs = listOf("正文", "评论"),
            selectedTabIndex = selectedTab,
            onTabSelected = onSelectTab,
            modifier = Modifier
                .align(Alignment.Center)
                .width(capsuleWidth),
            height = 38.dp,
        )
    }
}


/**
 * 删除楼层评论：从详情里移除 root.id 等于 [commentId] 的楼层，返回更新后的详情；找不到时返回 null。
 */
internal fun removeDeletedFloor(detail: PostDetail?, commentId: Long): PostDetail? {
    val current = detail ?: return null
    val index = current.floors.indexOfFirst { it.root.id == commentId }
    if (index < 0) return null
    return current.copy(
        floors = current.floors.filterIndexed { i, _ -> i != index },
        totalFloorNum = (current.totalFloorNum - 1).coerceAtLeast(0),
    )
}

/**
 * 删除楼中楼回复：在所有已展开的楼中楼里移除 id 等于 [commentId] 的回复，并同步楼层的 childNum。
 * 返回被移除回复所在的楼层 id，没有命中时返回 null。
 */
internal fun removeDeletedReply(
    subStates: MutableMap<Long, SubState>,
    commentId: Long,
): Long? {
    for ((floorId, state) in subStates) {
        val index = state.replies.indexOfFirst { it.id == commentId }
        if (index >= 0) {
            subStates[floorId] = state.copy(replies = state.replies.filterIndexed { i, _ -> i != index })
            return floorId
        }
    }
    return null
}


/** 楼中楼回复被删除后，把所在楼层的子评论数减一（不低于 0）。 */
internal fun decrementFloorChildNum(detail: PostDetail?, floorId: Long): PostDetail? {
    val current = detail ?: return null
    return current.copy(
        floors = current.floors.map { floor ->
            if (floor.root.id == floorId) floor.copy(root = floor.root.copy(childNum = (floor.root.childNum - 1).coerceAtLeast(0)))
            else floor
        },
    )
}
