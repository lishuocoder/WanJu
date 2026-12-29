package com.littleblackbox.app.ui.pages

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.littleblackbox.app.data.EmojiCatalog
import com.littleblackbox.app.data.EditorHashtag
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.ImagePayload
import com.littleblackbox.app.data.LinkPostSettings
import com.littleblackbox.app.data.PublishOptions
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.data.UploadedImage
import com.littleblackbox.app.data.emojiInsertToken
import com.littleblackbox.app.data.extractIntrasiteLinkId
import com.littleblackbox.app.data.readImagePayload
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.AtMentionPanel
import com.littleblackbox.app.ui.components.EmojiPickerPanel
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.SingleLineInput
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.insertAtCursor
import com.littleblackbox.app.ui.components.maxLengthInput
import com.littleblackbox.app.ui.components.multiLineInput
import com.littleblackbox.app.ui.components.needsLogin
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 已选中的本地图片：保留 content Uri 用于缩略图预览，payload 用于上传（发帖与评论带图共用）。 */
internal data class PickedImage(val uri: Uri, val payload: ImagePayload)

/** 图文帖数量限制（对齐网页端发帖页：标题 30 字、图片 9 张、社区 2 个、话题标签 5 个）。 */
private const val MAX_TITLE_LENGTH = 30
private const val MAX_IMAGES = 9
private const val MAX_TOPICS = 2
private const val MAX_HASHTAGS = 5

/** 权限设置 view_limit：1 所有人可见 / 2 仅粉丝可见 / 3 仅自己可见。 */
private val VIEW_LIMIT_LABELS = listOf("所有人可见", "仅粉丝可见", "仅自己可见")

/** 内容声明 original：1 原创 / 0 转载。 */
private val ORIGINAL_LABELS = listOf("原创", "转载")

/** 原创时的「转载权限」declaration 选项（下标即取值 0/1/2）。 */
private val DECLARATION_ORIGINAL_LABELS = listOf("未选择", "未经授权禁止转载或摘编", "转载请注明作者及出处")

/** 转载时的「转载声明」declaration 选项（下标即取值 0/1/2）。 */
private val DECLARATION_REPOST_LABELS = listOf("未选择", "已授权", "未授权")

/** 发布设置里单选弹窗的描述：标题、说明、选项文案、当前选中下标与选中后的回调。 */
private data class ChoiceSpec(
    val title: String,
    val summary: String,
    val choices: List<String>,
    val selectedIndex: Int,
    val onPick: (Int) -> Unit,
)

/**
 * 发布 / 编辑图文帖（需要登录）：
 * - 标题（最多 30 字）、正文（支持插入表情 token）、最多 9 张图片；
 * - 关联社区（最多 2 个）与关联话题（最多 5 个，活动话题最多 1 个），两者共用发帖编辑器搜索接口；
 * - 发布设置：权限设置、创作计划（满足申请条件且选择计划时 post_type=2 并带 post_plan / thumb）、
 *   内容声明（原创 / 转载）、转载权限 / 转载声明、转载来源（站外来源或站内链接）、其他声明；
 * - 底部「保存草稿 / 草稿箱 / 发布」：保存草稿走 draft=1（不校验标题、社区与转载来源，但服务端要求正文或图片至少一项），
 *   编辑已有帖子 / 草稿（editLinkId 非空）追加 edit=1&link_id；asDraft=true 表示正在编辑草稿箱里的草稿；
 * - 编辑模式先回填原帖标题 / 正文 / 社区 / 话题 / 图片与全部发布设置，远端图片与本地新增图片合并提交；
 * - 发布成功后跳到帖子详情页；保存草稿后新草稿跳到草稿箱，编辑中的草稿 / 帖子则返回上一页。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PublishPage(navigator: AppNavigator, editLinkId: Long? = null, asDraft: Boolean = false) {
    val repo = Graph.repo
    val session = Graph.session
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val keyboard = LocalSoftwareKeyboardController.current
    val loggedIn = session.isLoggedIn
    val profileUserId = session.profile?.userId
    val editing = editLinkId != null && editLinkId > 0L
    val isDraftEditing = editing && asDraft

    val titleState = rememberTextFieldState()
    val contentState = rememberTextFieldState()
    val sourceState = rememberTextFieldState()
    val titleInputFilter = remember { maxLengthInput(MAX_TITLE_LENGTH) }
    val images = remember { mutableStateListOf<PickedImage>() }
    // 编辑模式下原帖已有的图片（远端 URL），与本地新选图片合并展示与提交
    val remoteImages = remember { mutableStateListOf<UploadedImage>() }
    val selectedTopics = remember { mutableStateListOf<Topic>() }
    val selectedHashtags = remember { mutableStateListOf<EditorHashtag>() }
    var readingImages by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var submittingDraft by remember { mutableStateOf(false) }
    var publishingStatus by remember { mutableStateOf("") }

    // 发布设置状态
    var options by remember { mutableStateOf(PublishOptions()) }
    var optionsLoading by remember { mutableStateOf(true) }
    var viewLimit by remember { mutableIntStateOf(1) }
    var postType by remember { mutableIntStateOf(1) }
    var planKey by remember { mutableStateOf("") }
    var original by remember { mutableIntStateOf(1) }
    var declaration by remember { mutableIntStateOf(0) }
    var transInSite by remember { mutableStateOf(false) }
    var extraDeclaration by remember { mutableStateOf<Int?>(null) }
    // 定时发布时间戳：目前不提供 UI，仅在编辑回填时保留原值，避免丢失
    var scheduleTs by remember { mutableLongStateOf(0L) }
    var choiceDialog by remember { mutableStateOf<ChoiceSpec?>(null) }
    var showPlanNotEligibleDialog by remember { mutableStateOf(false) }

    // 正文表情面板
    var showEmojiPanel by remember { mutableStateOf(false) }
    var emojiGroups by remember { mutableStateOf(EmojiCatalog.cachedGroups()) }
    var emojiLoading by remember { mutableStateOf(false) }

    // 编辑回填状态
    var editLoading by remember { mutableStateOf(editing) }
    var editError by remember { mutableStateOf<String?>(null) }
    var editNeedsLogin by remember { mutableStateOf(false) }
    var editAttempt by remember { mutableIntStateOf(0) }

    // 社区 / 话题选择弹窗
    var showEditorPicker by remember { mutableStateOf(false) }
    var pickerTab by remember { mutableIntStateOf(0) }
    val topicQueryState = rememberTextFieldState()
    val topicQuery = topicQueryState.text.toString()
    var baseTopics by remember { mutableStateOf<List<Topic>>(emptyList()) }
    var baseHashtags by remember { mutableStateOf<List<EditorHashtag>>(emptyList()) }
    var pickerTopics by remember { mutableStateOf<List<Topic>>(emptyList()) }
    var pickerHashtags by remember { mutableStateOf<List<EditorHashtag>>(emptyList()) }
    var pickerLoading by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_IMAGES),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            readingImages = true
            try {
                val remain = (MAX_IMAGES - remoteImages.size - images.size).coerceAtLeast(0)
                if (remain == 0) {
                    toast("最多添加 $MAX_IMAGES 张图片")
                    return@launch
                }
                if (uris.size > remain) toast("最多添加 $MAX_IMAGES 张图片，已保留前 $remain 张")
                uris.take(remain).forEach { uri ->
                    val payload = readImagePayload(context, uri)
                    if (payload != null) {
                        images.add(PickedImage(uri, payload))
                    } else {
                        toast("有图片读取失败，已跳过")
                    }
                }
            } finally {
                readingImages = false
            }
        }
    }

    // 编辑 / 编辑草稿：拉取原帖内容与发布设置回填
    LaunchedEffect(editing, editLinkId, editAttempt, loggedIn, profileUserId) {
        if (!editing || editLinkId == null || !loggedIn) {
            if (!editing) editLoading = false
            return@LaunchedEffect
        }
        editLoading = true
        editError = null
        editNeedsLogin = false
        try {
            val info = repo.editInfo(editLinkId)
            titleState.setTextAndPlaceCursorAtEnd(info.title)
            contentState.setTextAndPlaceCursorAtEnd(info.content)
            selectedTopics.clear()
            selectedTopics.addAll(info.topics.distinctBy { it.topicId })
            selectedHashtags.clear()
            selectedHashtags.addAll(info.hashtags.distinct().map { EditorHashtag(name = it) })
            remoteImages.clear()
            remoteImages.addAll(info.images.filter { it.url.isNotBlank() }.distinctBy { it.url }.take(MAX_IMAGES))
            viewLimit = info.viewLimit.coerceIn(1, 3)
            postType = if (info.postType == 2) 2 else 1
            planKey = info.planKey
            original = info.original.coerceIn(0, 1)
            declaration = info.declaration.coerceIn(0, 2)
            transInSite = info.transInSite
            sourceState.setTextAndPlaceCursorAtEnd(
                if (info.transInSite) info.intrasiteSourceLinkId.ifBlank { info.source } else info.source,
            )
            extraDeclaration = info.extraDeclaration
            scheduleTs = info.scheduleTs.coerceAtLeast(0L)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            editError = e.userMessage()
            editNeedsLogin = e.needsLogin()
        } finally {
            editLoading = false
        }
    }

    // 发帖推荐：社区（失败时回退到首页社区分类）+ 话题标签
    LaunchedEffect(loggedIn) {
        if (!loggedIn) return@LaunchedEffect
        val suggestions = repo.editorSuggestions()
        baseTopics = suggestions.topics.ifEmpty {
            runCatching { repo.topicCategories() }.getOrDefault(emptyList()).flatMap { it.topics }
        }.distinctBy { it.topicId }
        baseHashtags = suggestions.hashtags
    }

    // 发布设置能力（extra_declaration_choice / 创作计划 / 申请资格）：匿名不可用，失败按空处理
    LaunchedEffect(loggedIn, editing, editLinkId) {
        if (!loggedIn) {
            optionsLoading = false
            return@LaunchedEffect
        }
        optionsLoading = true
        try {
            options = repo.publishOptions(editLinkId?.takeIf { editing } ?: 0L)
        } finally {
            optionsLoading = false
        }
    }

    // 弹窗内的社区 / 话题搜索（带 280ms 防抖；关键词为空时直接展示候选列表）
    LaunchedEffect(showEditorPicker, topicQuery, baseTopics, baseHashtags) {
        if (!showEditorPicker) return@LaunchedEffect
        val keyword = topicQuery.trim()
        if (keyword.isEmpty()) {
            pickerTopics = baseTopics
            pickerHashtags = baseHashtags
            pickerLoading = false
            return@LaunchedEffect
        }
        pickerLoading = true
        try {
            delay(280)
            val result = repo.searchEditor(keyword)
            if (result.topics.isEmpty() && result.hashtags.isEmpty()) {
                // 接口无结果或失败时回退到本地候选过滤
                pickerTopics = baseTopics.filter { it.name.contains(keyword, ignoreCase = true) }
                pickerHashtags = baseHashtags.filter { it.name.contains(keyword, ignoreCase = true) }
            } else {
                pickerTopics = result.topics
                pickerHashtags = result.hashtags
            }
        } finally {
            pickerLoading = false
        }
    }

    // 首次展开表情面板时加载分组（EmojiCatalog 内部缓存与失败退避）
    LaunchedEffect(showEmojiPanel) {
        if (showEmojiPanel && emojiGroups.isEmpty() && !emojiLoading) {
            emojiLoading = true
            try {
                emojiGroups = EmojiCatalog.groups(repo)
            } finally {
                emojiLoading = false
            }
        }
    }

    fun toggleTopic(topic: Topic) {
        val index = selectedTopics.indexOfFirst { it.topicId == topic.topicId }
        when {
            index >= 0 -> selectedTopics.removeAt(index)
            selectedTopics.size >= MAX_TOPICS -> toast("最多选择 $MAX_TOPICS 个社区")
            else -> selectedTopics.add(topic)
        }
    }

    fun toggleHashtag(tag: EditorHashtag) {
        val index = selectedHashtags.indexOfFirst { it.name == tag.name }
        when {
            index >= 0 -> selectedHashtags.removeAt(index)
            selectedHashtags.size >= MAX_HASHTAGS -> toast("最多选择 $MAX_HASHTAGS 个话题")
            tag.isActivity && selectedHashtags.any { it.isActivity } -> toast("活动话题最多选择 1 个")
            else -> selectedHashtags.add(tag)
        }
    }

    fun openImagePicker() {
        if (readingImages) return
        if (remoteImages.size + images.size >= MAX_IMAGES) {
            toast("最多添加 $MAX_IMAGES 张图片")
            return
        }
        runCatching {
            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            toast("无法打开图片选择器，请检查系统版本")
        }
    }

    fun openViewLimitDialog() {
        choiceDialog = ChoiceSpec(
            title = "权限设置",
            summary = "设置谁可以看到这篇帖子",
            choices = VIEW_LIMIT_LABELS,
            selectedIndex = (viewLimit - 1).coerceIn(0, 2),
            onPick = { viewLimit = it + 1 },
        )
    }

    fun openPlanDialog() {
        if (optionsLoading) {
            toast("发布设置选项加载中，请稍候")
            return
        }
        if (!options.planApply) {
            showPlanNotEligibleDialog = true
            return
        }
        val plans = options.plans
        if (plans.isEmpty()) {
            toast("暂无可参加的创作计划")
            return
        }
        val labels = listOf("不参加创作计划") + plans.map { it.name.ifBlank { it.key } }
        val currentIndex = if (postType == 2 && planKey.isNotBlank()) {
            plans.indexOfFirst { it.key == planKey }.let { if (it >= 0) it + 1 else 0 }
        } else {
            0
        }
        choiceDialog = ChoiceSpec(
            title = "创作计划",
            summary = "选择要投稿的创作计划",
            choices = labels,
            selectedIndex = currentIndex,
            onPick = { index ->
                if (index <= 0) {
                    postType = 1
                    planKey = ""
                } else {
                    val plan = plans.getOrNull(index - 1)
                    if (plan != null) {
                        postType = 2
                        planKey = plan.key
                    }
                }
            },
        )
    }

    fun openOriginalDialog() {
        choiceDialog = ChoiceSpec(
            title = "内容声明",
            summary = "原创内容受平台保护；转载内容需要填写转载来源",
            choices = ORIGINAL_LABELS,
            selectedIndex = if (original == 1) 0 else 1,
            onPick = { index ->
                val next = if (index == 0) 1 else 0
                if (next != original) {
                    original = next
                    // 原创与转载的声明含义不同，切换时重置为「未选择」
                    declaration = 0
                }
            },
        )
    }

    fun openDeclarationDialog() {
        val isOriginal = original == 1
        choiceDialog = ChoiceSpec(
            title = if (isOriginal) "转载权限" else "转载声明",
            summary = if (isOriginal) "设置他人转载这篇原创内容时需要遵守的规则" else "说明转载内容的授权情况",
            choices = if (isOriginal) DECLARATION_ORIGINAL_LABELS else DECLARATION_REPOST_LABELS,
            selectedIndex = declaration.coerceIn(0, 2),
            onPick = { declaration = it },
        )
    }

    fun openExtraDeclarationDialog() {
        if (optionsLoading) {
            toast("发布设置选项加载中，请稍候")
            return
        }
        val opts = options.extraDeclarations
        if (opts.isEmpty()) {
            toast("暂无可选的其他声明")
            return
        }
        val labels = listOf("无") + opts.map { it.name }
        val currentIndex = extraDeclaration?.let { key ->
            opts.indexOfFirst { it.key == key }.let { if (it >= 0) it + 1 else 0 }
        } ?: 0
        choiceDialog = ChoiceSpec(
            title = "其他声明",
            summary = "选择与帖子内容相关的声明（可清除）",
            choices = labels,
            selectedIndex = currentIndex,
            onPick = { index ->
                extraDeclaration = if (index <= 0) null else opts.getOrNull(index - 1)?.key
            },
        )
    }

    fun submit(draft: Boolean) {
        if (publishing) return
        val trimmedTitle = titleState.text.toString().trim()
        val trimmedContent = contentState.text.toString().trim()
        val rawSource = sourceState.text.toString().trim()
        if (trimmedTitle.length > MAX_TITLE_LENGTH) {
            toast("标题最多 $MAX_TITLE_LENGTH 个字")
            return
        }
        // 保存草稿：服务端要求正文内容不能为空（文字或图片至少有一项），其余必填项可留空
        if (draft && trimmedContent.isEmpty() && images.isEmpty() && remoteImages.isEmpty()) {
            toast("正文内容不能为空，无法保存空白草稿")
            return
        }
        // 正式发布时校验必填项；保存草稿允许内容为空 / 未填完整
        if (!draft) {
            when {
                trimmedTitle.isEmpty() -> {
                    toast("请填写标题")
                    return
                }
                trimmedContent.isEmpty() && images.isEmpty() && remoteImages.isEmpty() -> {
                    toast("正文和图片不能同时为空")
                    return
                }
                selectedTopics.isEmpty() -> {
                    toast("请至少选择一个社区")
                    return
                }
                original == 0 && transInSite && extractIntrasiteLinkId(rawSource) == null -> {
                    toast("请输入正确的站内内容链接")
                    return
                }
                original == 0 && !transInSite && rawSource.isEmpty() -> {
                    toast("请输入转载来源")
                    return
                }
            }
        }
        if (!loggedIn) {
            toast("请先登录小黑盒账号")
            navigator.push(Screen.Login)
            return
        }
        if (editing && editLoading) {
            toast("原帖内容加载中，请稍候")
            return
        }
        scope.launch {
            publishing = true
            submittingDraft = draft
            try {
                val uploaded = ArrayList<UploadedImage>(images.size)
                images.forEachIndexed { index, image ->
                    publishingStatus = "正在上传图片 ${index + 1}/${images.size}…"
                    uploaded += repo.uploadImage(image.payload)
                }
                val allImages = remoteImages + uploaded
                val repost = original == 0
                val settings = LinkPostSettings(
                    hashtags = selectedHashtags.map { it.name },
                    viewLimit = viewLimit,
                    postType = postType,
                    postPlan = if (postType == 2) planKey else "",
                    thumb = if (postType == 2) allImages.firstOrNull()?.url.orEmpty() else "",
                    original = original,
                    declaration = declaration,
                    source = if (repost && !transInSite) rawSource else "",
                    transInSite = repost && transInSite,
                    intrasiteSourceLinkId = if (repost && transInSite) {
                        extractIntrasiteLinkId(rawSource).orEmpty()
                    } else {
                        ""
                    },
                    extraDeclaration = extraDeclaration,
                    scheduleTs = scheduleTs,
                )
                publishingStatus = when {
                    draft -> "正在保存草稿…"
                    editing -> "正在保存…"
                    else -> "正在发布…"
                }
                val linkId = repo.publishLinkPost(
                    title = trimmedTitle,
                    content = trimmedContent,
                    images = allImages,
                    topicIds = selectedTopics.map { it.topicId },
                    editLinkId = editLinkId.takeIf { editing },
                    settings = settings,
                    draft = draft,
                )
                // 草稿可能新增 / 被发布 / 内容变更，通知草稿箱重新加载
                Graph.notifyDraftsChanged()
                if (draft) {
                    toast(if (editing) "草稿已保存" else "已保存到草稿箱")
                    if (editing) navigator.pop() else navigator.replace(Screen.Drafts)
                } else {
                    toast(if (editing && !isDraftEditing) "修改成功" else "发布成功")
                    navigator.replace(Screen.Post(linkId))
                }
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
                publishing = false
                submittingDraft = false
                publishingStatus = ""
            }
        }
    }

    // 发布设置各项的展示值
    val viewLimitLabel = VIEW_LIMIT_LABELS[viewLimit.coerceIn(1, 3) - 1]
    val planName = options.plans.firstOrNull { it.key == planKey }?.name?.takeIf { it.isNotBlank() } ?: planKey
    val planValue = when {
        postType == 2 && planName.isNotBlank() -> planName
        postType == 2 -> "已选择投稿计划"
        optionsLoading -> "加载中…"
        !options.planApply -> "未满足申请条件"
        options.plans.isEmpty() -> "暂无可选计划"
        else -> "未选择"
    }
    val originalLabel = if (original == 1) "原创" else "转载"
    val declarationLabel = (if (original == 1) DECLARATION_ORIGINAL_LABELS else DECLARATION_REPOST_LABELS)
        .getOrElse(declaration.coerceIn(0, 2)) { "未选择" }
    val extraDeclarationLabel = extraDeclaration?.let { key ->
        options.extraDeclarations.firstOrNull { it.key == key }?.name ?: "声明 $key"
    } ?: "无"

    SubPageScaffold(
        title = when {
            isDraftEditing -> "编辑草稿"
            editing -> "编辑帖子"
            else -> "发布帖子"
        },
        onBack = { if (!publishing) navigator.pop() },
        hideHeaderOnScroll = false,
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (!loggedIn) {
                LoginRequiredView(
                    message = when {
                        isDraftEditing -> "登录后才能继续编辑草稿"
                        editing -> "登录后才能编辑帖子"
                        else -> "登录后才能发布帖子"
                    },
                    actionText = "去登录",
                    onLogin = { navigator.push(Screen.Login) },
                )
            } else if (editing && editLoading) {
                LoadingView()
            } else if (editing && editError != null) {
                if (editNeedsLogin) {
                    LoginRequiredView(
                        message = editError.orEmpty(),
                        actionText = "去登录",
                        onLogin = { navigator.push(Screen.Login) },
                    )
                } else {
                    ErrorView(editError.orEmpty(), onRetry = { editAttempt += 1 })
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item(key = "publish_text") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PublishSectionHeader(MiuixIcons.Symbol.Edit, "标题") {
                                        Text(
                                            text = "${titleState.text.length}/$MAX_TITLE_LENGTH",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                    TextField(
                                        state = titleState,
                                        modifier = Modifier.fillMaxWidth(),
                                        label = "一句话概括你的帖子（最多 $MAX_TITLE_LENGTH 字）",
                                        useLabelAsPlaceholder = true,
                                        inputTransformation = titleInputFilter,
                                        lineLimits = SingleLineInput,
                                    )
                                    HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                                    PublishSectionHeader(MiuixIcons.Symbol.Messages, "正文") {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "支持换行与表情",
                                                style = MiuixTheme.textStyles.footnote2,
                                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(50))
                                                    .background(
                                                        if (showEmojiPanel) {
                                                            MiuixTheme.colorScheme.primary
                                                        } else {
                                                            MiuixTheme.colorScheme.surfaceContainerHigh
                                                        },
                                                    )
                                                    .clickable {
                                                        keyboard?.hide()
                                                        showEmojiPanel = !showEmojiPanel
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                val emojiTint = if (showEmojiPanel) {
                                                    MiuixTheme.colorScheme.onPrimary
                                                } else {
                                                    MiuixTheme.colorScheme.primary
                                                }
                                                MiuixIcon(MiuixIcons.Symbol.Smile, null, Modifier.size(15.dp), emojiTint)
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = "表情",
                                                    style = MiuixTheme.textStyles.footnote2,
                                                    color = emojiTint,
                                                )
                                            }
                                        }
                                    }
                                    // 多行正文：初始至少 6 行高度（之前只设了上限，初始仅 1 行高），最多 14 行后内部滚动
                                    TextField(
                                        state = contentState,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 168.dp)
                                            .onFocusChanged { if (it.isFocused && showEmojiPanel) showEmojiPanel = false },
                                        label = "分享你的见闻、经验或想法…",
                                        useLabelAsPlaceholder = true,
                                        lineLimits = multiLineInput(6, 14),
                                    )
                                    AtMentionPanel(
                                        draftState = contentState,
                                        modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                                    )
                                    if (showEmojiPanel) {
                                        EmojiPickerPanel(
                                            groups = emojiGroups,
                                            loading = emojiLoading,
                                            onPick = { group, emoji ->
                                                contentState.insertAtCursor(emojiInsertToken(group, emoji))
                                            },
                                            modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "publish_topics") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    PublishSectionHeader(MiuixIcons.Symbol.Messages, "关联社区") {
                                        Text(
                                            text = "${selectedTopics.size}/$MAX_TOPICS",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    // 已选社区与「选择社区」入口按流式布局自动换行
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        selectedTopics.forEach { topic ->
                                            RemovableChip(
                                                text = topic.name,
                                                removeDescription = "移除 ${topic.name}",
                                                onClick = { toggleTopic(topic) },
                                            )
                                        }
                                        AddChip(text = "选择社区") {
                                            pickerTab = 0
                                            topicQueryState.clearText()
                                            showEditorPicker = true
                                        }
                                    }
                                    if (selectedTopics.isEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "还没有选择社区，点击「选择社区」挑一个吧（最多 $MAX_TOPICS 个，至少 1 个）",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "publish_hashtags") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    PublishSectionHeader(MiuixIcons.Symbol.Tags, "关联话题") {
                                        Text(
                                            text = "${selectedHashtags.size}/$MAX_HASHTAGS",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        selectedHashtags.forEach { tag ->
                                            val label = if (tag.isActivity) "#${tag.name} · 活动" else "#${tag.name}"
                                            RemovableChip(
                                                text = label,
                                                removeDescription = "移除话题 ${tag.name}",
                                                onClick = { toggleHashtag(tag) },
                                            )
                                        }
                                        AddChip(text = "添加话题") {
                                            pickerTab = 1
                                            topicQueryState.clearText()
                                            showEditorPicker = true
                                        }
                                    }
                                    if (selectedHashtags.isEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "还没有关联话题，点击「添加话题」搜索或选择推荐话题（最多 $MAX_HASHTAGS 个，活动话题最多 1 个）",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "publish_images") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    PublishSectionHeader(
                                        symbol = MiuixIcons.Symbol.Photos,
                                        title = "图片（${remoteImages.size + images.size}/$MAX_IMAGES）",
                                    ) {
                                        if (remoteImages.isNotEmpty() || images.isNotEmpty()) {
                                            Text(
                                                text = "点击右上角可移除",
                                                style = MiuixTheme.textStyles.footnote2,
                                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    if (remoteImages.isEmpty() && images.isEmpty() && !readingImages) {
                                        Text(
                                            text = "图文帖最多可添加 $MAX_IMAGES 张图片，正文和图片至少填一项",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    PublishImageGrid(
                                        images = images,
                                        remoteImages = remoteImages,
                                        canAddMore = remoteImages.size + images.size < MAX_IMAGES,
                                        reading = readingImages,
                                        onRemoveRemote = { index -> if (index in remoteImages.indices) remoteImages.removeAt(index) },
                                        onRemoveLocal = { index -> if (index in images.indices) images.removeAt(index) },
                                        onAdd = { openImagePicker() },
                                    )
                                }
                            }
                        }

                        item(key = "publish_settings") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    PublishSectionHeader(MiuixIcons.Symbol.Settings, "发布设置")
                                    Spacer(Modifier.height(2.dp))
                                    SettingRow(
                                        title = "权限设置",
                                        value = viewLimitLabel,
                                        onClick = { openViewLimitDialog() },
                                    )
                                    SettingsDivider()
                                    SettingRow(
                                        title = "创作计划",
                                        value = planValue,
                                        placeholder = postType != 2,
                                        onClick = { openPlanDialog() },
                                    )
                                    SettingsDivider()
                                    SettingRow(
                                        title = "内容声明",
                                        value = originalLabel,
                                        onClick = { openOriginalDialog() },
                                    )
                                    SettingsDivider()
                                    SettingRow(
                                        title = if (original == 1) "转载权限" else "转载声明",
                                        value = declarationLabel,
                                        placeholder = declaration == 0,
                                        onClick = { openDeclarationDialog() },
                                    )
                                    if (original == 0) {
                                        SettingsDivider()
                                        RepostSourceSection(
                                            transInSite = transInSite,
                                            sourceState = sourceState,
                                            onToggleSite = { next ->
                                                if (next != transInSite) {
                                                    transInSite = next
                                                    // 站外来源与站内链接格式不同，切换后清空避免提交错误内容
                                                    sourceState.clearText()
                                                }
                                            },
                                        )
                                    }
                                    SettingsDivider()
                                    SettingRow(
                                        title = "其他声明",
                                        value = extraDeclarationLabel,
                                        placeholder = extraDeclaration == null,
                                        onClick = { openExtraDeclarationDialog() },
                                    )
                                }
                            }
                        }
                    }

                    // 底部操作栏：保存草稿 / 草稿箱 / 发布（编辑帖子时为保存修改）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MiuixTheme.colorScheme.surface),
                    ) {
                        HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                        if (publishing && publishingStatus.isNotBlank()) {
                            Text(
                                text = publishingStatus,
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 8.dp),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ActionTextButton(
                                text = if (publishing && submittingDraft) "保存中…" else "保存草稿",
                                onClick = { submit(draft = true) },
                                modifier = Modifier.weight(1f),
                                enabled = !publishing && !readingImages && !(editing && editLoading),
                                minWidth = 0.dp,
                            )
                            ActionTextButton(
                                text = "草稿箱",
                                onClick = { navigator.push(Screen.Drafts) },
                                modifier = Modifier.weight(1f),
                                enabled = !publishing,
                                minWidth = 0.dp,
                            )
                            PrimaryButton(
                                text = when {
                                    publishing && !submittingDraft && isDraftEditing -> "发布中"
                                    publishing && !submittingDraft && editing -> "保存中"
                                    publishing && !submittingDraft -> "发布中"
                                    isDraftEditing -> "发布"
                                    editing -> "保存修改"
                                    else -> "发布"
                                },
                                onClick = { submit(draft = false) },
                                modifier = Modifier.weight(1.2f),
                                enabled = !publishing && !readingImages,
                                loading = publishing && !submittingDraft,
                            )
                        }
                    }
                }
            }

            // 发布设置单选弹窗
            val dialog = choiceDialog
            if (dialog != null) {
                ChoiceDialog(
                    spec = dialog,
                    onPick = { index ->
                        dialog.onPick(index)
                        choiceDialog = null
                    },
                    onDismiss = { choiceDialog = null },
                )
            }

            // 创作计划：未满足申请条件时的说明弹窗
            if (showPlanNotEligibleDialog) {
                OverlayDialog(
                    show = true,
                    title = "创作计划",
                    summary = "当前账号未满足创作计划申请条件。\n\n" +
                        "创作计划面向持续产出优质内容的创作者开放，具体申请条件与开通方式请到小黑盒 App 或网页端的「创作中心」查看。",
                    onDismissRequest = { showPlanNotEligibleDialog = false },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ActionTextButton(
                            text = "我知道了",
                            onClick = { showPlanNotEligibleDialog = false },
                            modifier = Modifier.fillMaxWidth(),
                            primary = true,
                        )
                    }
                }
            }

            // 选择社区 / 话题弹窗：必须位于 SubPageScaffold 内容 lambda 内，
            // 否则 miuix 的 OverlayDialog 注册不到本页 Scaffold 的弹窗宿主（MiuixPopupHost），表现为点击无反应。
            if (showEditorPicker) {
                OverlayDialog(
                    show = showEditorPicker,
                    title = "关联社区与话题",
                    summary = "社区 ${selectedTopics.size}/$MAX_TOPICS · 话题 ${selectedHashtags.size}/$MAX_HASHTAGS",
                    onDismissRequest = { showEditorPicker = false },
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PickerTabChip(
                                text = "社区 ${selectedTopics.size}/$MAX_TOPICS",
                                selected = pickerTab == 0,
                                onClick = { pickerTab = 0 },
                            )
                            PickerTabChip(
                                text = "话题 ${selectedHashtags.size}/$MAX_HASHTAGS",
                                selected = pickerTab == 1,
                                onClick = { pickerTab = 1 },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        TextField(
                            state = topicQueryState,
                            modifier = Modifier.fillMaxWidth(),
                            label = if (pickerTab == 0) "搜索社区名称" else "搜索话题名称",
                            useLabelAsPlaceholder = true,
                            lineLimits = SingleLineInput,
                            // miuix TextField 的图标槽自身没有内边距（贴边），这里补上留白
                            leadingIcon = {
                                MiuixIcon(
                                    MiuixIcons.Symbol.Search,
                                    null,
                                    Modifier
                                        .padding(start = 12.dp, end = 6.dp)
                                        .size(18.dp),
                                    MiuixTheme.colorScheme.onBackgroundVariant,
                                )
                            },
                            trailingIcon = {
                                if (topicQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .clip(CircleShape)
                                            .clickable { topicQueryState.clearText() }
                                            .padding(4.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MiuixIcon(
                                            MiuixIcons.Symbol.SearchBoxClear,
                                            "清空搜索词",
                                            Modifier.size(18.dp),
                                            MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                }
                            },
                        )
                        // 当前标签页的已选项胶囊：点击即可取消选择
                        val selectedChips: @Composable () -> Unit = {
                            if (pickerTab == 0 && selectedTopics.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    selectedTopics.forEach { topic ->
                                        RemovableChip(
                                            text = topic.name,
                                            removeDescription = "移除 ${topic.name}",
                                            small = true,
                                            onClick = { toggleTopic(topic) },
                                        )
                                    }
                                }
                            } else if (pickerTab == 1 && selectedHashtags.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    selectedHashtags.forEach { tag ->
                                        RemovableChip(
                                            text = "#${tag.name}",
                                            removeDescription = "移除话题 ${tag.name}",
                                            small = true,
                                            onClick = { toggleHashtag(tag) },
                                        )
                                    }
                                }
                            }
                        }
                        selectedChips()
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                            val emptyText = when {
                                pickerLoading -> ""
                                pickerTab == 0 -> when {
                                    topicQuery.isBlank() -> "暂时没有可选社区，请稍后重试"
                                    pickerHashtags.isNotEmpty() -> "没有找到相关社区，试试切换到「话题」查看"
                                    else -> "没有找到相关社区"
                                }
                                else -> when {
                                    topicQuery.isBlank() -> "暂时没有推荐话题，试试搜索关键词"
                                    pickerTopics.isNotEmpty() -> "没有找到相关话题，试试切换到「社区」查看"
                                    else -> "没有找到相关话题"
                                }
                            }
                            val listEmpty = if (pickerTab == 0) pickerTopics.isEmpty() else pickerHashtags.isEmpty()
                            if (pickerLoading) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(110.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    InfiniteProgressIndicator(size = 24.dp, color = MiuixTheme.colorScheme.primary)
                                }
                            } else if (listEmpty) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(110.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = emptyText,
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else if (pickerTab == 0) {
                                LazyColumn(Modifier.fillMaxWidth()) {
                                    items(pickerTopics, key = { "topic_${it.topicId}" }) { topic ->
                                        val selected = selectedTopics.any { it.topicId == topic.topicId }
                                        PickerResultRow(
                                            title = topic.name,
                                            selected = selected,
                                            onClick = { toggleTopic(topic) },
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(Modifier.fillMaxWidth()) {
                                    items(pickerHashtags, key = { "tag_${it.name}" }) { tag ->
                                        val selected = selectedHashtags.any { it.name == tag.name }
                                        HashtagResultRow(
                                            tag = tag,
                                            selected = selected,
                                            onClick = { toggleHashtag(tag) },
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ActionTextButton(
                                text = "取消",
                                onClick = { showEditorPicker = false },
                                modifier = Modifier.weight(1f),
                            )
                            ActionTextButton(
                                text = "完成（${selectedTopics.size + selectedHashtags.size}）",
                                onClick = { showEditorPicker = false },
                                modifier = Modifier.weight(1f),
                                primary = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 发布页分区标题：图标 + 标题 + 可选右侧说明。 */
@Composable
private fun PublishSectionHeader(
    symbol: VariableSymbol,
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(symbol, null, Modifier.size(18.dp), MiuixTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            style = MiuixTheme.textStyles.subtitle,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** 可移除的已选项胶囊（社区 / 话题共用）。 */
@Composable
private fun RemovableChip(
    text: String,
    removeDescription: String,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .widthIn(max = if (small) 200.dp else 240.dp)
            .clip(RoundedCornerShape(50))
            .background(MiuixTheme.colorScheme.tertiaryContainer)
            .clickable(onClick = onClick)
            .padding(
                start = if (small) 8.dp else 10.dp,
                end = if (small) 6.dp else 8.dp,
                top = if (small) 4.dp else 6.dp,
                bottom = if (small) 4.dp else 6.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = if (small) MiuixTheme.textStyles.footnote2 else MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onTertiaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(if (small) 3.dp else 4.dp))
        MiuixIcon(
            MiuixIcons.Symbol.Close1,
            removeDescription,
            Modifier.size(if (small) 12.dp else 13.dp),
            MiuixTheme.colorScheme.onTertiaryContainer,
        )
    }
}

/** 「+ 选择社区 / 添加话题」入口胶囊。 */
@Composable
private fun AddChip(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MiuixTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(
            MiuixIcons.Symbol.AddCircle,
            null,
            Modifier.size(16.dp),
            MiuixTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.primary,
        )
    }
}

/** 发布设置单行：左侧标题，右侧当前值与进入箭头，整行可点击。 */
@Composable
private fun SettingRow(
    title: String,
    value: String,
    placeholder: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MiuixTheme.textStyles.body2,
            color = if (placeholder) {
                MiuixTheme.colorScheme.onBackgroundVariant
            } else {
                MiuixTheme.colorScheme.primary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 190.dp),
        )
        Spacer(Modifier.width(4.dp))
        MiuixIcon(
            MiuixIcons.Symbol.ChevronForward,
            null,
            Modifier.size(16.dp),
            MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
}

/** 转载来源设置区：站外来源 / 站内内容切换 + 来源输入框。 */
@Composable
private fun RepostSourceSection(
    transInSite: Boolean,
    sourceState: TextFieldState,
    onToggleSite: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "转载来源",
                style = MiuixTheme.textStyles.body1,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SourceModeChip(text = "站外来源", selected = !transInSite) { onToggleSite(false) }
                SourceModeChip(text = "站内内容", selected = transInSite) { onToggleSite(true) }
            }
        }
        Spacer(Modifier.height(8.dp))
        TextField(
            state = sourceState,
            modifier = Modifier.fillMaxWidth(),
            label = if (transInSite) "粘贴站内内容链接" else "作者、媒体或原文链接",
            useLabelAsPlaceholder = true,
            lineLimits = SingleLineInput,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (transInSite) {
                "支持 https://www.xiaoheihe.cn/app/bbs/link/123 或带 link_id=123 的站内链接"
            } else {
                "转载内容必须注明来源；原创内容无需填写"
            },
            style = MiuixTheme.textStyles.footnote2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
        )
    }
}

@Composable
private fun SourceModeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onBackgroundVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainerHigh,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** 选择社区 / 话题弹窗顶部的标签页胶囊。 */
@Composable
private fun PickerTabChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        style = MiuixTheme.textStyles.footnote1,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onBackgroundVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainerHigh,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** 搜索结果中的社区行。 */
@Composable
private fun PickerResultRow(
    title: String,
    selected: Boolean,
    subtitle: String = "",
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MiuixTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            MiuixIcon(
                MiuixIcons.Symbol.Ok,
                "已选择",
                Modifier.size(18.dp),
                MiuixTheme.colorScheme.primary,
            )
        }
    }
}

/** 搜索结果中的话题标签行：话题名 + 活动角标 + 讨论/参与人数描述。 */
@Composable
private fun HashtagResultRow(
    tag: EditorHashtag,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MiuixTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "#${tag.name}",
                    style = MiuixTheme.textStyles.body1,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (tag.isActivity) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "活动",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MiuixTheme.colorScheme.tertiaryContainer)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            if (tag.subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = tag.subtitle,
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            MiuixIcon(
                MiuixIcons.Symbol.Ok,
                "已选择",
                Modifier.size(18.dp),
                MiuixTheme.colorScheme.primary,
            )
        }
    }
}

/** 发布设置通用单选弹窗：选项列表 + 当前选中项打勾，点击即选中并关闭。 */
@Composable
private fun ChoiceDialog(
    spec: ChoiceSpec,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = spec.title,
        summary = spec.summary,
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth()) {
            if (spec.choices.size > 6) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(spec.choices.size) { index ->
                        ChoiceRow(
                            label = spec.choices[index],
                            selected = index == spec.selectedIndex,
                            onClick = { onPick(index) },
                        )
                    }
                }
            } else {
                spec.choices.forEachIndexed { index, label ->
                    ChoiceRow(
                        label = label,
                        selected = index == spec.selectedIndex,
                        onClick = { onPick(index) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            ActionTextButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            MiuixIcon(
                MiuixIcons.Symbol.Ok,
                "已选择",
                Modifier.size(18.dp),
                MiuixTheme.colorScheme.primary,
            )
        }
    }
}

/** 图片网格（3 列）：远端已有图片在前、本地新选图片在后，每张右上角带移除按钮，末尾是「添加图片」入口。 */
@Composable
private fun PublishImageGrid(
    images: List<PickedImage>,
    remoteImages: List<UploadedImage>,
    canAddMore: Boolean,
    reading: Boolean,
    onRemoveRemote: (Int) -> Unit,
    onRemoveLocal: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val remoteCount = remoteImages.size
    val totalImages = remoteCount + images.size
    val totalCells = totalImages + if (canAddMore) 1 else 0
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        var start = 0
        while (start < totalCells) {
            val end = minOf(start + 3, totalCells)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (cell in start until end) {
                    when {
                        cell < remoteCount -> {
                            val index = cell
                            Box(modifier = Modifier.weight(1f).aspectRatio(1f)) {
                                AsyncImage(
                                    model = remoteImages[index].url,
                                    contentDescription = "已上传图片 ${index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceContainerHigh),
                                )
                                RemoveImageButton(
                                    contentDescription = "移除图片 ${index + 1}",
                                    onClick = { onRemoveRemote(index) },
                                )
                            }
                        }
                        cell < totalImages -> {
                            val index = cell - remoteCount
                            Box(modifier = Modifier.weight(1f).aspectRatio(1f)) {
                                AsyncImage(
                                    model = images[index].uri,
                                    contentDescription = "已选图片 ${remoteCount + index + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.surfaceContainerHigh),
                                )
                                RemoveImageButton(
                                    contentDescription = "移除图片 ${remoteCount + index + 1}",
                                    onClick = { onRemoveLocal(index) },
                                )
                            }
                        }
                        else -> {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceContainerHigh)
                                    .clickable(enabled = !reading, onClick = onAdd),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (reading) {
                                    InfiniteProgressIndicator(size = 22.dp, color = colors.primary)
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        MiuixIcon(
                                            MiuixIcons.Symbol.Add,
                                            "添加图片",
                                            Modifier.size(24.dp),
                                            colors.onBackgroundVariant,
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = "添加图片",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = colors.onBackgroundVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                repeat(3 - (end - start)) {
                    Spacer(Modifier.weight(1f))
                }
            }
            start = end
        }
    }
}

/** 图片右上角的移除按钮。 */
@Composable
private fun BoxScope.RemoveImageButton(contentDescription: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(4.dp)
            .size(22.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(
            MiuixIcons.Symbol.Close1,
            contentDescription,
            Modifier.size(13.dp),
            Color.White,
        )
    }
}
