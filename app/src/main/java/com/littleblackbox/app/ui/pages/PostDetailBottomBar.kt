package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.maxLinesInput
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.LikeSelected
import top.yukonga.miuix.kmp.icon.symbol.Starred
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 底部操作栏：未输入时显示「说点什么」、点赞、收藏；输入时切换为评论编辑区。 */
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
) {
    val colors = MiuixTheme.colorScheme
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
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (replyTargetName != null) "回复 @$replyTargetName" else "发表评论",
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
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextField(
                        state = draftState,
                        modifier = Modifier.weight(1f).focusRequester(focusRequester),
                        label = if (replyTargetName != null) "回复 @$replyTargetName…" else "说点什么…",
                        useLabelAsPlaceholder = true,
                        lineLimits = maxLinesInput(4),
                    )
                    Spacer(Modifier.width(8.dp))
                    PrimaryButton(
                        text = if (sending) "发送中" else "发送",
                        onClick = onSend,
                        enabled = !sending && draftState.text.isNotBlank(),
                    )
                }
            }
        }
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
