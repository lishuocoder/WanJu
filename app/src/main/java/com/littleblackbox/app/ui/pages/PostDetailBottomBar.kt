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
import androidx.compose.ui.draw.shadow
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
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import com.littleblackbox.app.data.XhhEmoji
import com.littleblackbox.app.data.XhhEmojiGroup
import com.littleblackbox.app.ui.components.AtMentionPanel
import com.littleblackbox.app.ui.components.EmojiPickerPanel
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.insertAtCursor
import com.littleblackbox.app.ui.components.liquid.rememberLiquidGlassCapsuleModifier
import com.littleblackbox.app.ui.components.maxLinesInput
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.LikeFill
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Photos
import top.yukonga.miuix.kmp.icon.symbol.Smile
import top.yukonga.miuix.kmp.icon.symbol.StarFill
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 底部悬浮评论栏（收起态）：参照小黑盒客户端的磨砂底栏，分成左右两段悬浮胶囊
 * （大圆角 + surfaceContainer 底色 + 柔和投影 + Haze 磨砂模糊，视觉对齐主界面悬浮导航栏与 AppTabRow），
 * 浮在页面底部上方、正文 / 评论内容从胶囊下方滚过（页面底部另有一层渐变遮罩柔和淡出）。
 * 左段「说点什么…」输入入口；右段依次为点赞、收藏、转到评论区（显示评论数，点击由调用方滚动到评论区）。
 * [hazeInput] / [blurStyle] 由调用方提供（页面内容层需标记为模糊源），两个胶囊共用同一套磨砂样式。
 * 当设置里的底栏样式为「液体玻璃」时（[liquidGlass] 为 true），两段胶囊同步切换为与主底栏一致的
 * 液态玻璃材质（[liquidBackdrop] 为内容层录制的 miuix 图层；不支持 RuntimeShader 时自动降级为纯色描边胶囊）。
 */
@Composable
internal fun PostFloatingBar(
    commentCount: Int,
    onShowComposer: () -> Unit,
    onJumpToComments: () -> Unit,
    liked: Boolean,
    likeCount: Int,
    onLike: () -> Unit,
    favoured: Boolean,
    favourCount: Int,
    onFavour: () -> Unit,
    hazeInput: HazeInput,
    blurStyle: HazeBlurStyle,
    modifier: Modifier = Modifier,
    liquidGlass: Boolean = false,
    liquidBackdrop: Backdrop? = null,
    isInLightTheme: Boolean = true,
) {
    val colors = MiuixTheme.colorScheme
    val capsule = RoundedCornerShape(percent = 50)
    val capsuleMaterial = if (liquidGlass) {
        // 液态玻璃：半透明容器色 + 折射 / 活力 / 重力边缘高光（与主底栏 LiquidGlassBottomBarHost 一致）
        rememberLiquidGlassCapsuleModifier(
            shape = capsule,
            backdrop = liquidBackdrop,
            containerColor = if (liquidBackdrop != null) {
                colors.surfaceContainer.copy(alpha = 0.32f)
            } else {
                colors.surfaceContainer
            },
            isInLightTheme = isInLightTheme,
        )
    } else {
        Modifier
            .shadow(elevation = 4.dp, shape = capsule, clip = false)
            .clip(capsule)
            .background(colors.surfaceContainer)
            // 磨砂层画在胶囊底色之上、内容之下（与首页悬浮导航栏的层次一致）
            .hazeBlur(input = hazeInput, style = blurStyle)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 左段：评论输入入口
        Row(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .then(capsuleMaterial)
                .clickable(onClick = onShowComposer)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixIcon(MiuixIcons.Symbol.Edit, null, Modifier.size(18.dp), colors.onBackgroundVariant)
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
        // 右段：点赞 / 收藏 / 转到评论区
        Row(
            modifier = Modifier
                .height(56.dp)
                .then(capsuleMaterial)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionCountButton(
                symbol = MiuixIcons.Symbol.LikeFill,
                contentDescription = "点赞",
                active = liked,
                count = likeCount,
                onClick = onLike,
            )
            ActionCountButton(
                symbol = MiuixIcons.Symbol.StarFill,
                contentDescription = "收藏",
                active = favoured,
                count = favourCount,
                onClick = onFavour,
            )
            ActionCountButton(
                symbol = MiuixIcons.Symbol.Messages,
                contentDescription = "转到评论区",
                active = false,
                count = commentCount,
                onClick = onJumpToComments,
            )
        }
    }
}

/**
 * 评论编辑区（展开态）：点击悬浮栏的「说点什么…」后从底部弹出的输入面板。
 * 支持表情面板、@ 联想、待发送图片缩略图（可移除 / 继续添加）与「插眼」（CY 评论）。
 */
@Composable
internal fun PostComposerSheet(
    onCancelComposer: () -> Unit,
    draftState: TextFieldState,
    replyTargetName: String?,
    onCancelReply: () -> Unit,
    onSend: () -> Unit,
    sending: Boolean,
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
    // 每次弹出编辑区时收起表情面板（编辑区每次进入组合都是新实例，remember 即随收起重置）
    var showEmoji by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.dividerLine)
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
                                        MiuixIcons.Symbol.Close,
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

/** 悬浮栏右段操作按钮：图标在上、数字在下（与小黑盒底栏一致）；已激活时图标与数字高亮为主题色。 */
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
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MiuixIcon(symbol, contentDescription, Modifier.size(22.dp), tint)
        if (count > 0) {
            Spacer(Modifier.height(1.dp))
            Text(
                text = formatCount(count),
                style = MiuixTheme.textStyles.footnote2,
                color = tint,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
            )
        }
    }
}
