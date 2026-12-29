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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.ImagePayload
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.data.UploadedImage
import com.littleblackbox.app.data.readImagePayload
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LoginRequiredView
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.SingleLineInput
import com.littleblackbox.app.ui.components.maxLengthInput
import com.littleblackbox.app.ui.components.multiLineInput
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.SubPageScaffold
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
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 已选中的本地图片：保留 content Uri 用于缩略图预览，payload 用于上传。 */
private data class PickedImage(val uri: Uri, val payload: ImagePayload)

/**
 * 发布 / 编辑图文帖（需要登录）：
 * - 标题（最多 30 字）、正文、最多 9 张图片、最多 3 个社区；
 * - 图片通过系统照片选择器多选，读取字节与宽高后逐张上传到小黑盒图床；
 * - 社区列表来自发帖编辑器接口（失败时回退到首页社区分类），支持关键词搜索；
 * - editLinkId 非空时为编辑已有帖子：先回填原帖标题 / 正文 / 社区 / 已上传图片，
 *   保存时携带 edit=1 与 link_id，远端图片与本地新增图片合并提交；
 * - 发布 / 保存成功后直接跳到帖子详情页。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PublishPage(navigator: AppNavigator, editLinkId: Long? = null) {
    val repo = Graph.repo
    val session = Graph.session
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val loggedIn = session.isLoggedIn
    val profileUserId = session.profile?.userId
    val editing = editLinkId != null && editLinkId > 0L

    val titleState = rememberTextFieldState()
    val contentState = rememberTextFieldState()
    val titleInputFilter = remember { maxLengthInput(30) }
    val images = remember { mutableStateListOf<PickedImage>() }
    // 编辑模式下原帖已有的图片（远端 URL），与本地新选图片合并展示与提交
    val remoteImages = remember { mutableStateListOf<UploadedImage>() }
    val selectedTopics = remember { mutableStateListOf<Topic>() }
    var readingImages by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }
    var publishingStatus by remember { mutableStateOf("") }

    // 编辑回填状态
    var editLoading by remember { mutableStateOf(editing) }
    var editError by remember { mutableStateOf<String?>(null) }
    var editNeedsLogin by remember { mutableStateOf(false) }
    var editAttempt by remember { mutableIntStateOf(0) }

    var showTopicPicker by remember { mutableStateOf(false) }
    val topicQueryState = rememberTextFieldState()
    val topicQuery = topicQueryState.text.toString()
    var baseTopics by remember { mutableStateOf<List<Topic>>(emptyList()) }
    var pickerTopics by remember { mutableStateOf<List<Topic>>(emptyList()) }
    var pickerLoading by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(9),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            readingImages = true
            try {
                val remain = (9 - remoteImages.size - images.size).coerceAtLeast(0)
                if (remain == 0) {
                    toast("最多添加 9 张图片")
                    return@launch
                }
                if (uris.size > remain) toast("最多添加 9 张图片，已保留前 $remain 张")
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

    // 编辑模式：拉取原帖内容回填（标题 / 正文 / 社区 / 已上传图片）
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
            selectedTopics.addAll(info.topics.distinctBy { it.topicId }.take(3))
            remoteImages.clear()
            remoteImages.addAll(info.images.filter { it.url.isNotBlank() }.distinctBy { it.url }.take(9))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            editError = e.userMessage()
            editNeedsLogin = e.needsLogin()
        } finally {
            editLoading = false
        }
    }

    // 社区候选：优先发帖编辑器接口，失败或为空时回退到首页社区分类
    LaunchedEffect(loggedIn) {
        if (!loggedIn) return@LaunchedEffect
        val fromEditor = runCatching { repo.editorTopics() }.getOrDefault(emptyList())
        baseTopics = fromEditor.ifEmpty {
            runCatching { repo.topicCategories() }.getOrDefault(emptyList()).flatMap { it.topics }
        }.distinctBy { it.topicId }
    }

    // 弹窗内的社区搜索（带 280ms 防抖；关键词为空时直接展示候选列表）
    LaunchedEffect(showTopicPicker, topicQuery, baseTopics) {
        if (!showTopicPicker) return@LaunchedEffect
        val keyword = topicQuery.trim()
        if (keyword.isEmpty()) {
            pickerTopics = baseTopics
            pickerLoading = false
            return@LaunchedEffect
        }
        pickerLoading = true
        try {
            delay(280)
            val searched = repo.searchEditorTopics(keyword)
            pickerTopics = searched.ifEmpty {
                baseTopics.filter { it.name.contains(keyword, ignoreCase = true) }
            }
        } finally {
            pickerLoading = false
        }
    }

    fun toggleTopic(topic: Topic) {
        val index = selectedTopics.indexOfFirst { it.topicId == topic.topicId }
        when {
            index >= 0 -> selectedTopics.removeAt(index)
            selectedTopics.size >= 3 -> toast("最多选择 3 个社区")
            else -> selectedTopics.add(topic)
        }
    }

    fun openImagePicker() {
        if (readingImages) return
        if (remoteImages.size + images.size >= 9) {
            toast("最多添加 9 张图片")
            return
        }
        runCatching {
            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }.onFailure {
            toast("无法打开图片选择器，请检查系统版本")
        }
    }

    fun submit() {
        if (publishing) return
        val trimmedTitle = titleState.text.toString().trim()
        val trimmedContent = contentState.text.toString().trim()
        when {
            trimmedTitle.isEmpty() -> {
                toast("请填写标题")
                return
            }
            trimmedTitle.length > 30 -> {
                toast("标题最多 30 个字")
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
            try {
                val uploaded = ArrayList<UploadedImage>(images.size)
                images.forEachIndexed { index, image ->
                    publishingStatus = "正在上传图片 ${index + 1}/${images.size}…"
                    uploaded += repo.uploadImage(image.payload)
                }
                val allImages = remoteImages + uploaded
                publishingStatus = if (editing) "正在保存…" else "正在发布…"
                val linkId = repo.publishLinkPost(
                    title = trimmedTitle,
                    content = trimmedContent,
                    images = allImages,
                    topicIds = selectedTopics.map { it.topicId },
                    editLinkId = editLinkId.takeIf { editing },
                )
                toast(if (editing) "修改成功" else "发布成功")
                navigator.replace(Screen.Post(linkId))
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
                publishingStatus = ""
            }
        }
    }

    SubPageScaffold(
        title = if (editing) "编辑帖子" else "发布帖子",
        onBack = { if (!publishing) navigator.pop() },
        hideHeaderOnScroll = false,
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (!loggedIn) {
                LoginRequiredView(
                    message = if (editing) "登录后才能编辑帖子" else "登录后才能发布帖子",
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
                                            text = "${titleState.text.length}/30",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                    TextField(
                                        state = titleState,
                                        modifier = Modifier.fillMaxWidth(),
                                        label = "一句话概括你的帖子（最多 30 字）",
                                        useLabelAsPlaceholder = true,
                                        inputTransformation = titleInputFilter,
                                        lineLimits = SingleLineInput,
                                    )
                                    HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                                    PublishSectionHeader(MiuixIcons.Symbol.Messages, "正文") {
                                        Text(
                                            text = "支持换行与表情",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                    }
                                    // 多行正文：初始至少 6 行高度（之前只设了上限，初始仅 1 行高），最多 14 行后内部滚动
                                    TextField(
                                        state = contentState,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 168.dp),
                                        label = "分享你的见闻、经验或想法…",
                                        useLabelAsPlaceholder = true,
                                        lineLimits = multiLineInput(6, 14),
                                    )
                                }
                            }
                        }

                        item(key = "publish_topics") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    PublishSectionHeader(MiuixIcons.Symbol.Tags, "发布到社区") {
                                        Text(
                                            text = "最多 3 个，至少 1 个",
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
                                            Row(
                                                modifier = Modifier
                                                    .widthIn(max = 240.dp)
                                                    .clip(RoundedCornerShape(50))
                                                    .background(MiuixTheme.colorScheme.tertiaryContainer)
                                                    .clickable { toggleTopic(topic) }
                                                    .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = topic.name,
                                                    style = MiuixTheme.textStyles.footnote1,
                                                    color = MiuixTheme.colorScheme.onTertiaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                MiuixIcon(
                                                    MiuixIcons.Symbol.Close1,
                                                    "移除 ${topic.name}",
                                                    Modifier.size(13.dp),
                                                    MiuixTheme.colorScheme.onTertiaryContainer,
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                                                .clickable {
                                                    topicQueryState.clearText()
                                                    showTopicPicker = true
                                                }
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
                                                text = "选择社区",
                                                style = MiuixTheme.textStyles.footnote1,
                                                color = MiuixTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    if (selectedTopics.isEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "还没有选择社区，点击「选择社区」挑一个吧",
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
                                        title = "图片（${remoteImages.size + images.size}/9）",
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
                                            text = "图文帖最多可添加 9 张图片，正文和图片至少填一项",
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onBackgroundVariant,
                                        )
                                        Spacer(Modifier.height(8.dp))
                                    }
                                    PublishImageGrid(
                                        images = images,
                                        remoteImages = remoteImages,
                                        canAddMore = remoteImages.size + images.size < 9,
                                        reading = readingImages,
                                        onRemoveRemote = { index -> if (index in remoteImages.indices) remoteImages.removeAt(index) },
                                        onRemoveLocal = { index -> if (index in images.indices) images.removeAt(index) },
                                        onAdd = { openImagePicker() },
                                    )
                                }
                            }
                        }
                    }

                    // 底部提交栏
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MiuixTheme.colorScheme.surface),
                    ) {
                        HorizontalDivider(color = MiuixTheme.colorScheme.dividerLine)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    publishing -> publishingStatus.ifBlank { if (editing) "正在保存…" else "正在发布…" }
                                    titleState.text.isBlank() -> if (editing) "填写标题后即可保存" else "填写标题后即可发布"
                                    selectedTopics.isEmpty() -> "请至少选择一个社区"
                                    else -> if (editing) "保存后会更新帖子内容" else "发布后会立即出现在社区里"
                                },
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onBackgroundVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            PrimaryButton(
                                text = when {
                                    publishing && editing -> "保存中"
                                    publishing -> "发布中"
                                    editing -> "保存修改"
                                    else -> "发布"
                                },
                                onClick = { submit() },
                                enabled = !publishing && !readingImages,
                                loading = publishing,
                            )
                        }
                    }
                }
            }

            // 选择社区弹窗：必须位于 SubPageScaffold 内容 lambda 内，
            // 否则 miuix 的 OverlayDialog 注册不到本页 Scaffold 的弹窗宿主（MiuixPopupHost），表现为点击无反应。
            if (showTopicPicker) {
                OverlayDialog(
                    show = showTopicPicker,
                    title = "选择社区",
                    summary = "已选 ${selectedTopics.size}/3，再次点击已选项可取消",
                    onDismissRequest = { showTopicPicker = false },
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        TextField(
                            state = topicQueryState,
                            modifier = Modifier.fillMaxWidth(),
                            label = "搜索社区名称",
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
                        // 已选社区胶囊：点击即可取消选择
                        if (selectedTopics.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                selectedTopics.forEach { topic ->
                                    Row(
                                        modifier = Modifier
                                            .widthIn(max = 200.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(MiuixTheme.colorScheme.tertiaryContainer)
                                            .clickable { toggleTopic(topic) }
                                            .padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = topic.name,
                                            style = MiuixTheme.textStyles.footnote2,
                                            color = MiuixTheme.colorScheme.onTertiaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        MiuixIcon(
                                            MiuixIcons.Symbol.Close1,
                                            "移除 ${topic.name}",
                                            Modifier.size(12.dp),
                                            MiuixTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                            when {
                                pickerLoading -> Box(
                                    modifier = Modifier.fillMaxWidth().height(110.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    InfiniteProgressIndicator(size = 24.dp, color = MiuixTheme.colorScheme.primary)
                                }
                                pickerTopics.isEmpty() -> Box(
                                    modifier = Modifier.fillMaxWidth().height(110.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (topicQuery.isBlank()) "暂时没有可选社区，请稍后重试" else "没有找到相关社区",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    )
                                }
                                else -> LazyColumn(Modifier.fillMaxWidth()) {
                                    items(pickerTopics, key = { it.topicId }) { topic ->
                                        val selected = selectedTopics.any { it.topicId == topic.topicId }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (selected) MiuixTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                                                )
                                                .clickable { toggleTopic(topic) }
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = topic.name,
                                                style = MiuixTheme.textStyles.body1,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                                maxLines = 1,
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
                                onClick = { showTopicPicker = false },
                                modifier = Modifier.weight(1f),
                            )
                            ActionTextButton(
                                text = "完成（${selectedTopics.size}/3）",
                                onClick = { showTopicPicker = false },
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
