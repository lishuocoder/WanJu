package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.BuildConfig
import com.littleblackbox.app.data.AppRelease
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.UpdateChecker
import com.littleblackbox.app.data.compareVersions
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.LargeTitleTopAppBar
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.MessageCenterIconButton
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.StatItem
import com.littleblackbox.app.ui.components.UpdateAvailableDialog
import com.littleblackbox.app.ui.components.collapsibleHeader
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.rememberHideHeaderConnection
import com.littleblackbox.app.ui.components.rememberHideHeaderState
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.rememberLoad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 「我的」Tab：未登录展示登录引导；已登录展示个人资料卡片、功能入口与退出登录。 */
@Composable
fun ProfilePage(navigator: AppNavigator) {
    val session = Graph.session
    val repo = Graph.repo
    val profile = session.profile
    val toast = rememberToaster()
    val scope = rememberCoroutineScope()
    val ui = Graph.ui.state
    val showTopBar = ui.showTopAppBar
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val hideState = rememberHideHeaderState()
    val hideConnection = rememberHideHeaderConnection(hideState, enabled = showTopBar)
    val bottomInset = LocalBottomContentInset.current
    val uriHandler = LocalUriHandler.current
    var showLogoutDialog by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateRelease by remember { mutableStateOf<AppRelease?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }

    fun openLink(url: String) {
        val ok = runCatching { uriHandler.openUri(url) }.isSuccess
        if (!ok) toast("没有可用的浏览器，无法打开链接")
    }

    fun checkUpdate() {
        if (checkingUpdate) return
        checkingUpdate = true
        scope.launch {
            try {
                val release = UpdateChecker.latestRelease()
                when {
                    release == null -> toast("暂未发布可用的正式版本")
                    compareVersions(BuildConfig.VERSION_NAME, release.versionName) < 0 -> {
                        updateRelease = release
                        showUpdateDialog = true
                    }
                    else -> toast("当前已是最新版本 v${BuildConfig.VERSION_NAME}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast("检查更新失败，请检查网络后重试")
            } finally {
                checkingUpdate = false
            }
        }
    }
    // 我的收藏数量：取自收藏夹接口统计（不是资料里的 be_favoured_num「被收藏数」）；
    // 收藏 / 取消收藏后 Graph.favVersion 递增，作为 key 触发重新统计
    val favVersion = Graph.favVersion
    val favHandle = rememberLoad("${profile?.userId.orEmpty()}:$favVersion") {
        if (profile == null) null else runCatching { repo.favFolderSummary() }.getOrNull()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (showTopBar) {
                Box(Modifier.fillMaxWidth().collapsibleHeader(hideState)) {
                    LargeTitleTopAppBar(
                        title = "我的",
                        // 已登录时不再显示「已登录：xxx」副标题（subtitle 为非空 String，传空串即不显示）
                        subtitle = if (profile == null) "登录后体验完整功能" else "",
                    ) {
                        MessageCenterIconButton { navigator.push(Screen.Messages) }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
        containerColor = MiuixTheme.colorScheme.surface,
    ) { inner ->
        // 顶栏展开时 inner.top 是顶栏高度（miuix TopAppBar 自带状态栏 inset）；顶栏收起后 miuix Scaffold 会把它归 0，
        // 内容直接铺到屏幕最顶端、滚动时从透明状态栏下方穿过。
        // 设置里关闭顶栏时把状态栏高度并入滚动内容的顶部留白，滚动时内容同样能进入状态栏下方（保持沉浸效果一致）。
        val topInset = if (showTopBar) inner.calculateTopPadding() else 0.dp
        val extraTop = if (showTopBar) 0.dp else statusTop
        if (profile == null) {
            // 未登录：整页可滚动。登录面板不再用 weight 抢固定剩余高度——链接卡片（GitHub 仓库 / 检查更新 /
            // 更新日志）在小屏上变高时，面板内容会被压到卡片下面、登录按钮被挡住且无法点击
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(hideConnection)
                    .padding(top = topInset)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp)
                    .padding(top = 8.dp + extraTop, bottom = 16.dp + bottomInset),
            ) {
                NotLoggedInPanel(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 24.dp),
                    onLogin = { navigator.push(Screen.Login) },
                )
                ProfileLinksCard(
                    checkingUpdate = checkingUpdate,
                    onOpenRepository = { openLink(UpdateChecker.REPOSITORY_URL) },
                    onCheckUpdate = { checkUpdate() },
                    onOpenChangelog = { navigator.push(Screen.Changelog) },
                )
            }
        } else {
            val userHandle = rememberLoad(profile.userId) { repo.userProfile(profile.userId) }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(hideConnection)
                    .padding(top = topInset)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp)
                    .padding(top = 8.dp + extraTop, bottom = 24.dp + bottomInset),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { navigator.push(Screen.User(profile.userId, profile.username)) },
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(
                                url = profile.avatar,
                                size = 60.dp,
                                contentDescription = profile.username.ifBlank { "盒友" } + " 的头像",
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile.username.ifBlank { "盒友" },
                                        style = MiuixTheme.textStyles.title3,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    val level = (userHandle.state as? LoadState.Ready)?.data?.level ?: 0
                                    if (level > 0) {
                                        Spacer(Modifier.width(6.dp))
                                        LevelBadge(level)
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "小黑盒 ID：${profile.userId}",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                                )
                            }
                            MiuixIcon(
                                MiuixIcons.Symbol.ChevronForward,
                                null,
                                Modifier.size(18.dp),
                                MiuixTheme.colorScheme.onSurfaceVariantActions,
                            )
                        }
                        val state = userHandle.state
                        if (state is LoadState.Ready) {
                            val data = state.data
                            if (data.signature.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                EmojiText(
                                    text = data.signature,
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            val favCountText = when (val favState = favHandle.state) {
                                is LoadState.Ready -> favState.data?.let { formatCount(it.totalCount) } ?: "—"
                                else -> "…"
                            }
                            Row(Modifier.fillMaxWidth()) {
                                StatItem(
                                    value = formatCount(data.followNum),
                                    label = "关注",
                                    modifier = Modifier.weight(1f),
                                    onClick = { navigator.push(Screen.Following) },
                                )
                                StatItem(
                                    value = formatCount(data.fanNum),
                                    label = "粉丝",
                                    modifier = Modifier.weight(1f),
                                    onClick = { navigator.push(Screen.Followers) },
                                )
                                StatItem(formatCount(data.postLinkNum), "发帖", Modifier.weight(1f))
                                StatItem(
                                    value = favCountText,
                                    label = "收藏",
                                    modifier = Modifier.weight(1f),
                                    onClick = { navigator.push(Screen.FavFolders) },
                                )
                            }
                        } else if (state is LoadState.Error) {
                            Spacer(Modifier.height(8.dp))
                            ActionTextButton(
                                text = "资料加载失败，点击重试",
                                onClick = { userHandle.retry() },
                                primary = true,
                            )
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "发布帖子",
                        summary = "分享你的动态、图片与话题",
                        onClick = { navigator.push(Screen.Publish()) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MiuixTheme.colorScheme.dividerLine,
                    )
                    ArrowPreference(
                        title = "草稿箱",
                        summary = "未发布的帖子草稿，可继续编辑、发布或删除",
                        onClick = { navigator.push(Screen.Drafts) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MiuixTheme.colorScheme.dividerLine,
                    )
                    // 消息中心入口已挪到首页 / 我的页顶栏右上角的信封图标；关闭顶栏时保留这里作为兜底入口
                    if (!showTopBar) {
                        ArrowPreference(
                            title = "消息中心",
                            summary = "评论回复、赞与收藏、关注、@我的与官方消息",
                            onClick = { navigator.push(Screen.Messages) },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MiuixTheme.colorScheme.dividerLine,
                        )
                    }
                    ArrowPreference(
                        title = "浏览历史",
                        summary = "云端同步的浏览内容、游戏与数据库记录",
                        onClick = { navigator.push(Screen.History) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MiuixTheme.colorScheme.dividerLine,
                    )
                    ArrowPreference(
                        title = "游戏库",
                        summary = "我拥有的 Steam 游戏与热门游戏",
                        onClick = { navigator.push(Screen.GameLibrary) },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MiuixTheme.colorScheme.dividerLine,
                    )
                    ArrowPreference(
                        title = "设置",
                        summary = "界面布局、主题外观、账号与关于",
                        onClick = { navigator.push(Screen.Settings) },
                    )
                }

                ProfileLinksCard(
                    checkingUpdate = checkingUpdate,
                    onOpenRepository = { openLink(UpdateChecker.REPOSITORY_URL) },
                    onCheckUpdate = { checkUpdate() },
                    onOpenChangelog = { navigator.push(Screen.Changelog) },
                )

                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "退出登录",
                        summary = "清除本机登录凭据",
                        onClick = { showLogoutDialog = true },
                    )
                }

                Text(
                    text = "本应用为第三方学习项目，与小黑盒官方无关",
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                )
            }
        }
    }

    if (showLogoutDialog) {
        OverlayDialog(
            show = showLogoutDialog,
            title = "退出登录",
            summary = "退出后需要重新登录，确定要退出当前账号吗？",
            onDismissRequest = { showLogoutDialog = false },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ActionTextButton(
                    text = "取消",
                    onClick = { showLogoutDialog = false },
                    modifier = Modifier.weight(1f),
                )
                ActionTextButton(
                    text = "退出登录",
                    onClick = {
                        showLogoutDialog = false
                        scope.launch {
                            repo.logout()
                            toast("已退出登录")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    primary = true,
                )
            }
        }
    }

    val release = updateRelease
    if (showUpdateDialog && release != null) {
        UpdateAvailableDialog(
            release = release,
            currentVersion = BuildConfig.VERSION_NAME,
            onDismiss = { showUpdateDialog = false },
            onDownload = {
                showUpdateDialog = false
                openLink(UpdateChecker.RELEASES_URL)
            },
        )
    }
}

/** 「我的」页通用卡片：GitHub 仓库、检查更新与更新日志入口（登录前后均可见）。 */
@Composable
private fun ProfileLinksCard(
    checkingUpdate: Boolean,
    onOpenRepository: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenChangelog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        ArrowPreference(
            title = "GitHub 仓库",
            summary = UpdateChecker.REPOSITORY_URL,
            onClick = onOpenRepository,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MiuixTheme.colorScheme.dividerLine,
        )
        ArrowPreference(
            title = "检查更新",
            summary = if (checkingUpdate) {
                "正在检查 GitHub Releases…"
            } else {
                "当前版本 v${BuildConfig.VERSION_NAME}，发现新版本可跳转 Releases 下载"
            },
            onClick = onCheckUpdate,
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = MiuixTheme.colorScheme.dividerLine,
        )
        ArrowPreference(
            title = "更新日志",
            summary = "查看当前版本 v${BuildConfig.VERSION_NAME} 与历史版本的更新内容",
            onClick = onOpenChangelog,
        )
    }
}

@Composable
private fun NotLoggedInPanel(modifier: Modifier = Modifier, onLogin: () -> Unit) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            MiuixIcon(
                MiuixIcons.Symbol.Profile,
                null,
                Modifier.size(44.dp),
                MiuixTheme.colorScheme.onBackgroundVariant,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "还没有登录",
            style = MiuixTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "使用小黑盒 App 扫码登录后，即可查看关注、收藏、发表评论并管理个人主页",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onBackgroundVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        PrimaryButton(text = "登录 / 注册", onClick = onLogin)
    }
}
