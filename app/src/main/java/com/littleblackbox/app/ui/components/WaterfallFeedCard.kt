package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.LinkItem
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.ui.Screen
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.LikeFill
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 瀑布流帖子卡片：窄卡，封面按帖子 id 稳定分配不同宽高比以形成错落效果，
 * 其余交互（打开帖子 / 作者 / 话题）与列表卡片一致。
 * [onImageClick] 不为空时，纯图片帖的封面点击直接全屏查看该帖图片（多图可左右滑动）；
 * 视频帖封面仍进入帖子播放，不在此列。
 */
@Composable
fun WaterfallFeedCard(
    link: LinkItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onUserClick: (() -> Unit)? = null,
    onTopicClick: ((Topic) -> Unit)? = null,
    onImageClick: ((List<String>, Int) -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val cover = link.cover
    val hasCover = cover.isNotBlank()
    val coverRatio = waterfallCoverAspectRatio(link.linkId)
    // 封面本身是图片的帖子：点击封面直接全屏预览（从第一张开始），不再先进帖子
    val openPreviewOnCoverClick = onImageClick != null && waterfallCoverOpensPreview(link)
    // 卡片缩放转场：布局时记录卡片矩形，点击卡片 / 卡片里的头像与话题时把当前位置上报给转场控制器
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    val openPost = { transition.openFromCard(Screen.Post(link.linkId), cardBounds, onClick) }
    val openUser: (() -> Unit)? = onUserClick?.let { click ->
        { transition.openFromCard(Screen.User(link.user.userId, link.user.displayName), cardBounds, click) }
    }
    val openTopic: ((Topic) -> Unit)? = onTopicClick?.let { click ->
        { topic -> transition.openFromCard(Screen.Topic(topic.topicId, topic.name), cardBounds) { click(topic) } }
    }
    Card(modifier = modifier.fillMaxWidth().recordCardBounds(cardBounds), onClick = openPost) {
        Column(Modifier.fillMaxWidth()) {
            if (hasCover) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp)
                        .aspectRatio(coverRatio)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            if (openPreviewOnCoverClick) {
                                Modifier.clickable { onImageClick?.invoke(link.imgs, 0) }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    XImage(
                        url = cover,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 10.dp,
                        contentDescription = link.title.ifBlank { "帖子封面" },
                    )
                    if (link.hasVideo) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            MiuixIcon(MiuixIcons.Symbol.Play, "视频", Modifier.size(18.dp), Color.White)
                        }
                    }
                    val badge = when {
                        link.hasVideo && link.kindLabel.isNotBlank() -> link.kindLabel
                        link.imgs.size > 1 -> "${link.imgs.size}图"
                        else -> ""
                    }
                    if (badge.isNotBlank()) {
                        Text(
                            text = badge,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            color = Color.White,
                            style = MiuixTheme.textStyles.footnote2,
                        )
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
                val title = link.title.ifBlank { link.description }
                if (title.isNotBlank()) {
                    EmojiText(
                        text = title,
                        style = MiuixTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = if (hasCover) 2 else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val topic = link.topics.firstOrNull()
                if (topic != null) {
                    Spacer(Modifier.height(6.dp))
                    TopicChip(
                        name = topic.name,
                        modifier = if (openTopic != null) Modifier.clickable { openTopic(topic) } else Modifier,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(
                        url = link.user.avatar,
                        size = 20.dp,
                        name = link.user.displayName,
                        modifier = if (openUser != null) Modifier.clickable(onClick = openUser) else Modifier,
                        contentDescription = "${link.user.displayName} 的头像",
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = link.user.displayName,
                        style = MiuixTheme.textStyles.footnote1,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = formatTime(link.createAt, link.timeDesc),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    MiuixIcon(MiuixIcons.Symbol.Messages, null, Modifier.size(13.dp), colors.onSurfaceVariantActions)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = formatCount(link.commentNum),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurfaceVariantActions,
                    )
                    Spacer(Modifier.width(8.dp))
                    MiuixIcon(MiuixIcons.Symbol.LikeFill, null, Modifier.size(13.dp), colors.onSurfaceVariantActions)
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = formatCount(link.awardNum),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurfaceVariantActions,
                    )
                }
            }
        }
    }
}

/**
 * 瀑布流封面的宽高比（宽 / 高）：按 linkId 稳定映射到 5 档，保证同一帖子在刷新 / 滚动时高度不变，
 * 同时让两列卡片自然错落；纯文字帖没有封面，卡片更短，进一步形成瀑布流节奏。
 */
internal fun waterfallCoverAspectRatio(linkId: Long): Float {
    return when ((linkId and 0x7FFF_FFFF_FFFF_FFFFL) % 5L) {
        0L -> 0.78f
        1L -> 1.24f
        2L -> 0.92f
        3L -> 1.42f
        else -> 0.84f
    }
}

/**
 * 瀑布流封面点击是否直接打开图片预览：
 * 纯图片帖（非视频且带图）的封面就是帖子图片，点击直接全屏查看；
 * 视频帖（封面是视频缩略图，要先看视频）和纯文字帖（没有封面）不走预览。
 */
internal fun waterfallCoverOpensPreview(link: LinkItem): Boolean =
    !link.hasVideo && link.imgs.isNotEmpty()
