package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.UserBrief
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.StatItem
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.maxLinesInput
import com.littleblackbox.app.ui.components.needsLogin
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import com.littleblackbox.app.ui.rememberLoad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Blocklist
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 举报目标：帖子（commentId = 0）或评论（commentId > 0），附带作者与内容摘要用于弹窗展示。 */
internal data class ReportTarget(
    val linkId: Long,
    val commentId: Long = 0L,
    val author: UserBrief,
    val preview: String = "",
) {
    val isComment: Boolean get() = commentId > 0L
}

/**
 * 举报弹窗：加载举报原因列表（单选）+ 补充说明输入 + 可选「拉黑作者」，提交调用帖子 / 评论举报接口。
 * 未登录或登录失效由调用方引导到登录页。
 */
@Composable
internal fun PostReportDialog(
    target: ReportTarget,
    onDismiss: () -> Unit,
    onNeedLogin: () -> Unit,
) {
    val repo = Graph.repo
    val session = Graph.session
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val colors = MiuixTheme.colorScheme
    val descState = rememberTextFieldState()
    var reason by remember(target) { mutableStateOf<String?>(null) }
    var submitting by remember(target) { mutableStateOf(false) }
    var blocking by remember(target) { mutableStateOf(false) }
    var blockBusy by remember(target) { mutableStateOf(false) }

    val reasonsLoad = rememberLoad(target) {
        repo.forbidReasons(if (target.isComment) "comment" else "link", target.linkId)
    }
    val authorLoad = rememberLoad(target) {
        runCatching {
            repo.authorInfo(
                linkId = if (target.isComment) null else target.linkId,
                commentId = if (target.isComment) target.commentId else null,
            )
        }.getOrNull()
    }
    LaunchedEffect(authorLoad.state) {
        val info = (authorLoad.state as? LoadState.Ready)?.data
        if (info?.blocking == true) blocking = true
    }

    fun submitReport() {
        val picked = reason ?: return
        if (submitting) return
        scope.launch {
            submitting = true
            try {
                val desc = descState.text.toString().trim()
                if (target.isComment) {
                    repo.reportComment(target.commentId, picked, desc)
                } else {
                    repo.reportLink(target.linkId, picked, desc)
                }
                toast("举报成功")
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    onDismiss()
                    onNeedLogin()
                } else {
                    toast(e.userMessage())
                }
            } finally {
                submitting = false
            }
        }
    }

    fun blockAuthor() {
        if (blocking || blockBusy) return
        if (target.author.userId.isBlank()) {
            toast("用户信息缺失，无法拉黑")
            return
        }
        if (!session.isLoggedIn) {
            toast("请先登录小黑盒账号")
            onDismiss()
            onNeedLogin()
            return
        }
        scope.launch {
            blockBusy = true
            try {
                repo.blockUser(target.author.userId)
                blocking = true
                toast("已拉黑")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    onDismiss()
                    onNeedLogin()
                } else {
                    toast(e.userMessage())
                }
            } finally {
                blockBusy = false
            }
        }
    }

    val canBlock = target.author.userId.isNotBlank() && target.author.userId != session.profile?.userId

    OverlayDialog(
        show = true,
        title = if (target.isComment) "举报评论" else "举报帖子",
        summary = "请选择举报原因，恶意举报可能影响你的账号",
        onDismissRequest = { if (!submitting && !blockBusy) onDismiss() },
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (target.preview.isNotBlank()) {
                Text(
                    text = target.preview.replace('\n', ' ').take(90),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onBackgroundVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            when (val st = reasonsLoad.state) {
                is LoadState.Loading -> Box(
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    InfiniteProgressIndicator(size = 24.dp, color = colors.primary)
                }
                is LoadState.Error -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "举报原因加载失败：${st.message}",
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    ActionTextButton(text = "重试", onClick = { reasonsLoad.retry() }, primary = true)
                }
                is LoadState.Ready -> {
                    val reasons = st.data
                    if (reasons.isEmpty()) {
                        Text(
                            text = "暂无可选的举报原因，请稍后再试",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            reasons.forEach { item ->
                                val selected = reason == item
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(9.dp))
                                        .clickable(enabled = !submitting) { reason = item }
                                        .padding(horizontal = 8.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) colors.primary else colors.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            MiuixIcon(MiuixIcons.Symbol.Ok, null, Modifier.size(12.dp), colors.onPrimary)
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = item,
                                        style = MiuixTheme.textStyles.body2,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) colors.primary else colors.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            TextField(
                state = descState,
                modifier = Modifier.fillMaxWidth(),
                label = "补充说明（选填）",
                useLabelAsPlaceholder = true,
                lineLimits = maxLinesInput(3),
            )
            if (canBlock) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerHigh)
                        .clickable(enabled = !blocking && !blockBusy) { blockAuthor() }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixIcon(
                        MiuixIcons.Symbol.Blocklist,
                        null,
                        Modifier.size(17.dp),
                        if (blocking) colors.onBackgroundVariant else colors.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            blocking -> "已拉黑 @${target.author.displayName}"
                            blockBusy -> "正在拉黑…"
                            else -> "同时拉黑作者 @${target.author.displayName}"
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (blocking) colors.onBackgroundVariant else colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionTextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    enabled = !submitting && !blockBusy,
                )
                ActionTextButton(
                    text = if (submitting) "提交中…" else "提交举报",
                    onClick = { submitReport() },
                    modifier = Modifier.weight(1f),
                    enabled = !submitting && !blockBusy && reason != null,
                    primary = true,
                )
            }
        }
    }
}

/** 作者卡片目标：linkId 非 0 表示帖子作者，commentId 非 0 表示评论作者。 */
internal data class AuthorCardTarget(
    val userId: String,
    val fallbackName: String,
    val linkId: Long = 0L,
    val commentId: Long = 0L,
)

/**
 * 作者卡片弹窗：头像 / 昵称 / 等级 / 签名 / 关注与粉丝数 + 关注按钮 + 进入主页 + 拉黑。
 * 基础资料取用户主页接口（匿名可读），拉黑状态取作者信息接口（需登录，失败时忽略）。
 */
@Composable
internal fun AuthorCardDialog(
    target: AuthorCardTarget,
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit,
    onNeedLogin: () -> Unit,
) {
    val repo = Graph.repo
    val session = Graph.session
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val colors = MiuixTheme.colorScheme
    var followOverride by remember(target) { mutableStateOf<Boolean?>(null) }
    var followBusy by remember(target) { mutableStateOf(false) }
    var blocking by remember(target) { mutableStateOf(false) }
    var blockBusy by remember(target) { mutableStateOf(false) }

    val load = rememberLoad(target) {
        val profile = runCatching { repo.userProfile(target.userId) }.getOrNull()
        val info = runCatching {
            repo.authorInfo(
                linkId = target.linkId.takeIf { it > 0L && target.commentId == 0L },
                commentId = target.commentId.takeIf { it > 0L },
            )
        }.getOrNull()
        profile to info
    }
    val ready = (load.state as? LoadState.Ready)?.data
    val profile = ready?.first
    val info = ready?.second
    LaunchedEffect(ready) {
        if (info?.blocking == true) blocking = true
    }
    val user = when {
        info != null && (info.user.userId.isNotBlank() || info.user.username.isNotBlank()) -> info.user
        profile != null -> UserBrief(
            userId = profile.userId.ifBlank { target.userId },
            username = profile.username,
            avatar = profile.avatar,
            level = profile.level,
        )
        else -> UserBrief(target.userId, target.fallbackName, "")
    }
    val displayName = user.displayName
    val signature = profile?.signature?.takeIf { it.isNotBlank() } ?: info?.signature.orEmpty()
    val self = !target.userId.isBlank() && target.userId == session.profile?.userId
    val following = followOverride ?: ((profile?.followStatus ?: 0) > 0 || (info?.followStatus ?: 0) > 0)

    fun toggleFollow() {
        if (followBusy || target.userId.isBlank()) return
        if (!session.isLoggedIn) {
            toast("请先登录小黑盒账号")
            onNeedLogin()
            return
        }
        val next = !following
        scope.launch {
            followBusy = true
            try {
                repo.setUserFollow(
                    userId = target.userId,
                    follow = next,
                    linkId = target.linkId.takeIf { it > 0L && target.commentId == 0L },
                )
                followOverride = next
                toast(if (next) "已关注" else "已取消关注")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    onNeedLogin()
                } else {
                    toast(e.userMessage())
                }
            } finally {
                followBusy = false
            }
        }
    }

    fun blockAuthor() {
        if (blocking || blockBusy || target.userId.isBlank()) return
        if (!session.isLoggedIn) {
            toast("请先登录小黑盒账号")
            onNeedLogin()
            return
        }
        scope.launch {
            blockBusy = true
            try {
                repo.blockUser(target.userId)
                blocking = true
                toast("已拉黑")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e.needsLogin()) {
                    toast(e.userMessage())
                    onNeedLogin()
                } else {
                    toast(e.userMessage())
                }
            } finally {
                blockBusy = false
            }
        }
    }

    OverlayDialog(
        show = true,
        title = "作者名片",
        onDismissRequest = { if (!followBusy && !blockBusy) onDismiss() },
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    url = user.avatar,
                    size = 54.dp,
                    name = displayName,
                    contentDescription = "$displayName 的头像",
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayName,
                            style = MiuixTheme.textStyles.title3,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        LevelBadge(user.level)
                    }
                    if (blocking) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "已拉黑",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                        )
                    }
                    if (signature.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = signature,
                            style = MiuixTheme.textStyles.footnote1,
                            color = colors.onBackgroundVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (profile != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    StatItem(value = formatCount(profile.followNum), label = "关注")
                    StatItem(value = formatCount(profile.fanNum), label = "粉丝")
                    StatItem(value = formatCount(profile.postLinkNum), label = "帖子")
                }
            } else if (load.state is LoadState.Loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InfiniteProgressIndicator(size = 16.dp, color = colors.primary)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "正在加载作者资料…",
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                    )
                }
            }
            if (!self && target.userId.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionTextButton(
                        text = when {
                            followBusy -> "处理中…"
                            following -> "已关注"
                            else -> "关注"
                        },
                        onClick = { toggleFollow() },
                        modifier = Modifier.weight(1f),
                        enabled = !followBusy && !blockBusy,
                        primary = !following,
                    )
                    ActionTextButton(
                        text = "进入主页",
                        onClick = onOpenProfile,
                        modifier = Modifier.weight(1f),
                        enabled = !followBusy && !blockBusy,
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerHigh)
                        .clickable(enabled = !blocking && !blockBusy) { blockAuthor() }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixIcon(
                        MiuixIcons.Symbol.Blocklist,
                        null,
                        Modifier.size(17.dp),
                        if (blocking) colors.onBackgroundVariant else colors.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            blocking -> "已拉黑该用户"
                            blockBusy -> "正在拉黑…"
                            else -> "拉黑该用户"
                        },
                        style = MiuixTheme.textStyles.footnote1,
                        color = if (blocking) colors.onBackgroundVariant else colors.onSurface,
                    )
                }
            }
            PrimaryButton(
                text = "关闭",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                enabled = !followBusy && !blockBusy,
            )
        }
    }
}
