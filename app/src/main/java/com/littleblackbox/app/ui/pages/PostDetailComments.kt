package com.littleblackbox.app.ui.pages

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Comment
import com.littleblackbox.app.data.CommentFloor
import com.littleblackbox.app.data.UserBrief
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.Avatar
import com.littleblackbox.app.ui.components.CommentImages
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.LevelBadge
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.formatTime
import com.littleblackbox.app.ui.components.rememberToaster
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.LikeFill
import top.yukonga.miuix.kmp.icon.symbol.ReplyAll
import top.yukonga.miuix.kmp.icon.symbol.Report
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 楼层子评论的展开状态：已加载的额外回复 + 分页游标 + 加载/错误态。 */
internal data class SubState(
    val expanded: Boolean = false,
    val replies: List<Comment> = emptyList(),
    val loading: Boolean = false,
    val hasMore: Boolean = false,
    val lastval: String = "",
    val error: String? = null,
)

/** 评论排序选项：接口 sort_filter 值。 */
private val SORT_OPTIONS = listOf("hot" to "热门", "time_desc" to "最新", "time_aes" to "最早")

/** 评论区标题 + 排序切换（热门 / 最新 / 最早）+ 只看楼主。 */
@Composable
internal fun CommentsTitle(
    count: Int,
    sortFilter: String,
    onSortChange: (String) -> Unit,
    ownerOnly: Boolean,
    onOwnerOnlyChange: (Boolean) -> Unit,
    showOwnerFilter: Boolean,
) {
    val colors = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "全部评论",
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (count > 0) "共 $count 条" else "",
                style = MiuixTheme.textStyles.footnote1,
                color = colors.onBackgroundVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            SORT_OPTIONS.forEach { (value, label) ->
                val selected = sortFilter == value
                Text(
                    text = label,
                    style = MiuixTheme.textStyles.footnote2,
                    color = if (selected) colors.onPrimary else colors.onBackgroundVariant,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) colors.primary else colors.surfaceContainerHigh)
                        .clickable { onSortChange(value) }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
        if (showOwnerFilter) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = "只看楼主",
                    style = MiuixTheme.textStyles.footnote2,
                    color = if (ownerOnly) colors.onPrimary else colors.onBackgroundVariant,
                    fontWeight = if (ownerOnly) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (ownerOnly) colors.primary else colors.surfaceContainerHigh)
                        .clickable { onOwnerOnlyChange(!ownerOnly) }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** 单个楼层：主评论 + 楼中楼回复预览（可展开查看全部回复）。 */
@Composable
internal fun FloorView(
    floor: CommentFloor,
    sub: SubState,
    canDelete: (Comment) -> Boolean,
    supported: (Comment) -> Boolean,
    onLike: (Comment) -> Unit,
    onReply: (floorRoot: Comment, target: Comment) -> Unit,
    onLongClick: (Comment) -> Unit,
    onUserClick: (Comment) -> Unit,
    onOpenImages: (List<String>, Int) -> Unit,
    onExpandSub: (Comment, Boolean) -> Unit,
    onDelete: (Comment) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val root = floor.root
    val replies = remember(floor.replies, sub.replies) { (floor.replies + sub.replies).distinctBy { it.id } }
    val remaining = (root.childNum - replies.size).coerceAtLeast(0)
    // 未展开时：服务端预览回复少于总数（或标记还有更多）才显示「展开更多回复」；
    // 已展开后按接口返回的 has_more 决定是否显示「加载更多回复」
    val showExpand = if (sub.expanded) sub.hasMore else (remaining > 0 || root.hasMore)
    val showBox = replies.isNotEmpty() || showExpand || sub.loading || sub.error != null
    Column(Modifier.fillMaxWidth()) {
        CommentRow(
            comment = root,
            avatarSize = 34.dp,
            supported = supported(root),
            onLike = { onLike(root) },
            onReply = { onReply(root, root) },
            onLongClick = { onLongClick(root) },
            onUserClick = { onUserClick(root) },
            showOwnerBadge = root.isLinkOwner,
            canDelete = canDelete(root),
            onDelete = { onDelete(root) },
            onOpenImages = onOpenImages,
        )
        if (showBox) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerHigh)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                replies.forEach { reply ->
                    CommentRow(
                        comment = reply,
                        avatarSize = 24.dp,
                        supported = supported(reply),
                        onLike = { onLike(reply) },
                        onReply = { onReply(root, reply) },
                        onLongClick = { onLongClick(reply) },
                        onUserClick = { onUserClick(reply) },
                        showOwnerBadge = reply.isLinkOwner,
                        compact = true,
                        canDelete = canDelete(reply),
                        onDelete = { onDelete(reply) },
                        onOpenImages = onOpenImages,
                    )
                }
                when {
                    sub.loading -> Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator(size = 18.dp, color = colors.primary)
                    }
                    sub.error != null -> Text(
                        text = "楼中楼加载失败，点击重试",
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onExpandSub(root, sub.expanded) }
                            .padding(vertical = 2.dp),
                    )
                    showExpand -> Text(
                        text = if (sub.expanded) {
                            "加载更多回复" + if (remaining > 0) "（还有 $remaining 条）" else ""
                        } else {
                            val total = maxOf(root.childNum, replies.size)
                            "展开更多回复" + if (total > 0) "（共 $total 条）" else ""
                        },
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onExpandSub(root, sub.expanded) }
                            .padding(vertical = 2.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: Comment,
    avatarSize: Dp,
    supported: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onLongClick: () -> Unit,
    onUserClick: () -> Unit,
    showOwnerBadge: Boolean,
    compact: Boolean = false,
    canDelete: Boolean = false,
    onDelete: (() -> Unit)? = null,
    onOpenImages: (List<String>, Int) -> Unit = { _, _ -> },
) {
    val colors = MiuixTheme.colorScheme
    Row(Modifier.fillMaxWidth()) {
        Avatar(
            url = comment.user.avatar,
            size = avatarSize,
            modifier = Modifier.clickable(onClick = onUserClick),
            contentDescription = "${comment.user.displayName} 的头像",
        )
        Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
        // 点击评论内容区域直接回复，长按弹出操作菜单（复制 / 举报）：带手势的区域覆盖用户名、正文、图片与时间，
        // 点赞 / 回复 / 删除按钮子项自身可点击，会优先消费点击事件，不会误触发。
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    onClick = onReply,
                    onClickLabel = "回复评论",
                    onLongClickLabel = "评论操作",
                    onLongClick = onLongClick,
                ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = comment.user.displayName,
                    style = if (compact) MiuixTheme.textStyles.footnote1 else MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(5.dp))
                LevelBadge(comment.user.level)
                if (comment.isTop) {
                    Spacer(Modifier.width(5.dp))
                    Badge(text = "置顶")
                }
                if (showOwnerBadge) {
                    Spacer(Modifier.width(5.dp))
                    Badge(text = "楼主")
                }
            }
            Spacer(Modifier.height(4.dp))
            EmojiText(
                text = commentDisplayText(comment),
                style = if (compact) MiuixTheme.textStyles.body2 else MiuixTheme.textStyles.body1,
                color = colors.onSurface,
            )
            CommentImages(images = comment.imgs, onImageClick = { index -> onOpenImages(comment.imgs, index) })
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                val meta = listOf(formatTime(comment.createAt, comment.timeDesc), comment.ipLocation)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    text = meta,
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onSurfaceVariantActions,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                val likeTint = if (supported) colors.primary else colors.onSurfaceVariantActions
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onLike)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixIcon(MiuixIcons.Symbol.LikeFill, "点赞", Modifier.size(15.dp), likeTint)
                    val up = comment.up + (if (supported) 1 else 0) - (if (comment.supported) 1 else 0)
                    if (up > 0) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = formatCount(up),
                            style = MiuixTheme.textStyles.footnote2,
                            color = likeTint,
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onReply)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                ) {
                    MiuixIcon(MiuixIcons.Symbol.ReplyAll, "回复", Modifier.size(16.dp), colors.onSurfaceVariantActions)
                }
                if (canDelete && onDelete != null) {
                    Spacer(Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onDelete)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiuixIcon(MiuixIcons.Symbol.Delete, "删除", Modifier.size(15.dp), colors.onSurfaceVariantActions)
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "删除",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onSurfaceVariantActions,
                        )
                    }
                }
            }
        }
    }
}

/** 评论展示文本：楼中楼回复带「回复 @xxx：」前缀；复制评论时写入剪贴板的也是它。 */
internal fun commentDisplayText(comment: Comment): String = buildString {
    val replyTo = comment.replyToName.trim()
    if (replyTo.isNotBlank()) append("回复 @").append(replyTo).append("：")
    append(comment.text.trim())
}

/** 可复制的评论文本：只有图片没有文字的评论返回空串，由界面提示不可复制。 */
internal fun commentCopyText(comment: Comment): String =
    if (comment.text.isBlank()) "" else commentDisplayText(comment)

/** 评论长按菜单：展示评论摘要，提供「复制评论内容」「举报评论」操作。 */
@Composable
internal fun CommentActionDialog(
    comment: Comment,
    onReport: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val toast = rememberToaster()
    val colors = MiuixTheme.colorScheme
    val preview = commentDisplayText(comment)
    val copyText = commentCopyText(comment)

    fun copyToClipboard() {
        val ok = runCatching {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            manager.setPrimaryClip(ClipData.newPlainText("评论", copyText))
        }.isSuccess
        toast(if (ok) "评论已复制" else "复制失败，请稍后重试")
        if (ok) onDismiss()
    }

    OverlayDialog(
        show = true,
        title = "评论操作",
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (preview.isNotBlank()) {
                Text(
                    text = "${comment.user.displayName}：$preview",
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onBackgroundVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            if (copyText.isNotEmpty()) {
                CommentActionRow(
                    symbol = MiuixIcons.Symbol.Copy,
                    title = "复制评论内容",
                    summary = "把这条评论的文字复制到剪贴板",
                    onClick = { copyToClipboard() },
                )
            } else {
                Text(
                    text = "这条评论只有图片，没有可复制的文字",
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onBackgroundVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
            if (onReport != null) {
                CommentActionRow(
                    symbol = MiuixIcons.Symbol.Report,
                    title = "举报评论",
                    summary = "该评论存在违规内容，提交给管理员处理",
                    onClick = onReport,
                )
            }
            ActionTextButton(
                text = "取消",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** 评论长按菜单里的操作行：图标 + 标题 + 说明。 */
@Composable
private fun CommentActionRow(
    symbol: VariableSymbol,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainerHigh)
            .clickable(onClick = onClick)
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

/** 小徽标：楼主 / 置顶。 */
@Composable
private fun Badge(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MiuixTheme.colorScheme.tertiaryContainer)
            .padding(horizontal = 5.dp, vertical = 1.dp),
        style = MiuixTheme.textStyles.footnote2,
        color = MiuixTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
    )
}

/** 楼层列表页脚：加载更多 / 加载中 / 到底。 */
@Composable
internal fun FloorsFooter(loadingMore: Boolean, hasMore: Boolean, error: String?, onLoadMore: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        when {
            loadingMore -> InfiniteProgressIndicator(size = 24.dp, color = MiuixTheme.colorScheme.primary)
            error != null -> ActionTextButton(text = "加载失败，点击重试", onClick = onLoadMore, primary = true)
            hasMore -> ActionTextButton(text = "加载更多评论", onClick = onLoadMore)
            else -> Text(
                text = "— 已经到底啦 —",
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onBackgroundVariant,
            )
        }
    }
}
