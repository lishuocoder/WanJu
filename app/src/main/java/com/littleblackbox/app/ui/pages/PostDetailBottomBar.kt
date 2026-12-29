package com.littleblackbox.app.ui.pages

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.littleblackbox.app.data.XhhEmoji
import com.littleblackbox.app.data.XhhEmojiGroup
import com.littleblackbox.app.ui.components.AtMentionPanel
import com.littleblackbox.app.ui.components.EmojiPickerPanel
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.insertAtCursor
import com.littleblackbox.app.ui.components.maxLinesInput
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.LikeSelected
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 底部操作栏：未输入时显示「说点什么」、点赞、收藏；输入时切换为评论编辑区。
 * 编辑区支持表情面板、待发送图片缩略图（可移除/继续添加）与「插眼」（CY 评论）。
 */
@Composable
internal fun PostBottomBar(
    showComposer: Boolean,
    onShowComposer: () -> Unit,
    onCancelComposer: () -> Unit,
    draftState: TextFieldState,
    replyTargetName: String?,
    onCancelReply: () -> Unit,
    onSend: () -> Unit,
    sending: Boolean,
    liked: Boolean,
    likeCount: Int,
    onLike: () -> Unit,
    favoured: Boolean,
    favourCount: Int,
    onFavour: () -> Unit,
    focusRequester: FocusRequester,
    emojiGroups: List<XhhEmojiGroup> = emptyList(),
    emojiLoading: Boolean = false,
    onPickEmoji: (XhhEmojiGroup, XhhEmoji) -> Unit = { _, _ -> },
    pendingImages: List<Uri> = emptyList(),
    pickingImage: Boolean = false,
    onAddImage: (() -> Unit)? = null,
    onRemoveImage: (Int) -> Unit = {},
    onSendCy: (() -> Unit)? = null,
    cySending: Boolean = false,
) {
    val colors = MiuixTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    // 每次切换编辑态时收起表情面板
    var showEmoji by remember(showComposer) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.dividerLine)
        if (!showComposer) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(colors.surfaceContainerHigh)
                        .clickable(onClick = onShowComposer)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MiuixIcon(MiuixIcons.Symbol.Edit, null, Modifier.size(16.dp), colors.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "说点什么…",
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                ActionCountButton(
                    symbol = MiuixIcons.Symbol.LikeSelected,
                    contentDescription = "点赞",
                    active = liked,
                    count = likeCount,
                    onClick = onLike,
                )
                Spacer(Modifier.width(6.dp))
                ActionCountButton(
                    symbol = MiuixIcons.Symbol.Starred,
                    contentDescription = "收藏",
                    active = favoured,
                    count = favourCount,
                    onClick = onFavour,
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (replyTargetName != null) "回复 @$replyTargetName" else if (pendingImages.isNotEmpty()) "发表带图评论" else "发表评论",
                            style = MiuixTheme.textStyles.footnote2,
                            color = if (replyTargetName != null) colors.primary else colors.onBackgroundVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (replyTargetName != null) {
                            Text(
                                text = "取消回复",
                                style = MiuixTheme.textStyles.footnote2,
                                color = colors.onBackgroundVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onCancelReply)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "收起",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onCancelComposer)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    // 待发送图片缩略图（最多 9 张，本地选择后尚未上传）
                    if (pendingImages.isNotEmpty() || pickingImage) {
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(pendingImages.size) { index ->
                                Box(Modifier.size(56.dp)) {
                                    AsyncImage(
                                        model = pendingImages[index],
                                        contentDescription = "待发送图片 ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surfaceContainerHigh),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.6f))
                                            .clickable { onRemoveImage(index) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MiuixIcon(
                                            MiuixIcons.Symbol.Close1,
                                            "移除图片 ${index + 1}",
                                            Modifier.size(11.dp),
                                            Color.White,
                                        )
                                    }
                                }
                            }
                            if (pickingImage) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        InfiniteProgressIndicator(size = 18.dp, color = colors.primary)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            state = draftState,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                // 用户点输入框唤起键盘时收起表情面板
                                .onFocusChanged { if (it.isFocused && showEmoji) showEmoji = false },
                            label = if (replyTargetName != null) "回复 @$replyTargetName…" else "说点什么…",
                            useLabelAsPlaceholder = true,
                            lineLimits = maxLinesInput(4),
                        )
                        Spacer(Modifier.width(8.dp))
                        PrimaryButton(
                            text = if (sending) "发送中" else "发送",
                            onClick = onSend,
                            enabled = !sending && !cySending && (draftState.text.isNotBlank() || pendingImages.isNotEmpty()),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ComposerToolButton(
                            symbol = MiuixIcons.Symbol.Smile,
                            label = "表情",
                            active = showEmoji,
                            onClick = {
                                showEmoji = !showEmoji
                                if (showEmoji) keyboard?.hide()
                            },
                        )
                        ComposerToolButton(
                            symbol = null,
                            label = "@",
                            enabled = !sending && !cySending,
                            onClick = {
                                showEmoji = false
                                draftState.insertAtCursor("@")
                            },
                        )
                        if (onAddImage != null) {
                            ComposerToolButton(
                                symbol = MiuixIcons.Symbol.Photos,
                                label = if (pendingImages.isEmpty()) "图片" else "图片 ${pendingImages.size}/9",
                                enabled = !pickingImage && !sending,
                                onClick = {
                                    showEmoji = false
                                    onAddImage()
                                },
                            )
                        }
                        if (onSendCy != null) {
                            ComposerToolButton(
                                symbol = null,
                                label = if (cySending) "插眼中…" else "插眼",
                                enabled = !sending && !cySending && !pickingImage,
                                onClick = {
                                    showEmoji = false
                                    onSendCy()
                                },
                            )
                        }
                    }
                }
                AtMentionPanel(draftState = draftState)
                if (showEmoji) {
                    EmojiPickerPanel(
                        groups = emojiGroups,
                        loading = emojiLoading,
                        onPick = onPickEmoji,
                    )
                }
            }
        }
    }
}

/** 评论编辑区底部工具按钮（表情 / 图片 / 插眼）：胶囊底 + 可选图标 + 文案。 */
@Composable
private fun ComposerToolButton(
    symbol: VariableSymbol?,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val tint = when {
        !enabled -> colors.onBackgroundVariant.copy(alpha = 0.4f)
        active -> colors.primary
        else -> colors.onBackgroundVariant
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (active) colors.tertiaryContainer else colors.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (symbol != null) {
            MiuixIcon(symbol, null, Modifier.size(16.dp), tint)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote2,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun ActionCountButton(
    symbol: VariableSymbol,
    contentDescription: String,
    active: Boolean,
    count: Int,
    onClick: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val tint = if (active) colors.primary else colors.onBackgroundVariant
    val background = if (active) colors.tertiaryContainer else colors.surfaceContainerHigh
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixIcon(symbol, contentDescription, Modifier.size(20.dp), tint)
        if (count > 0) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = formatCount(count),
                style = MiuixTheme.textStyles.footnote1,
                color = tint,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}
