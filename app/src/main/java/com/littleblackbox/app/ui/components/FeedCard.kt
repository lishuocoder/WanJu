package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.unit.Dp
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
 * 信息流帖子卡片（miuix Card 风格）：
 * 作者行 → 标题 / 摘要 → 图片九宫格或视频封面 → 话题标签与互动数据。
 * [onImageClick] 不为空时，点击九宫格里的图片直接全屏查看（参数为帖子图片列表与点击的那一张下标）；
 * 视频封面不在此列，点击仍进入帖子播放。
 */
@Composable
fun FeedCard(
    link: LinkItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onUserClick: (() -> Unit)? = null,
    onTopicClick: ((Topic) -> Unit)? = null,
    onImageClick: ((List<String>, Int) -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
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
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    url = link.user.avatar,
                    size = 34.dp,
                    modifier = if (openUser != null) Modifier.clickable(onClick = openUser) else Modifier,
                    contentDescription = "${link.user.displayName} 的头像",
                )
                Spacer(Modifier.width(9.dp))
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
                    val meta = listOf(formatTime(link.createAt, link.timeDesc), link.ipLocation)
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
                val topic = link.topics.firstOrNull()
                if (topic != null) {
                    Spacer(Modifier.width(8.dp))
                    TopicChip(
                        name = topic.name,
                        modifier = if (openTopic != null) Modifier.clickable { openTopic(topic) } else Modifier,
                    )
                }
            }

            if (link.title.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                EmojiText(
                    text = link.title,
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val showDescription = link.description.isNotBlank() && !(link.title.isBlank() && link.imgs.isNotEmpty())
            if (showDescription) {
                Spacer(Modifier.height(6.dp))
                EmojiText(
                    text = link.description,
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (link.hasVideo && link.cover.isNotBlank() && link.imgs.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp)
                        .clip(RoundedCornerShape(12.dp)),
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
                        MiuixIcon(MiuixIcons.Symbol.Play, "视频", Modifier.size(24.dp), Color.White)
                    }
                    if (link.kindLabel.isNotBlank()) {
                        Text(
                            text = link.kindLabel,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            color = Color.White,
                            style = MiuixTheme.textStyles.footnote2,
                        )
                    }
                }
            } else if (link.imgs.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                ImageGrid(
                    images = link.imgs,
                    onOpen = openPost,
                    onImageClick = onImageClick?.let { open -> { index -> open(link.imgs, index) } },
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f)) {
                    link.hashtags.take(2).forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                MiuixIcon(MiuixIcons.Symbol.Messages, null, Modifier.size(15.dp), colors.onSurfaceVariantActions)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = formatCount(link.commentNum),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onSurfaceVariantActions,
                )
                Spacer(Modifier.width(14.dp))
                MiuixIcon(MiuixIcons.Symbol.LikeFill, null, Modifier.size(15.dp), colors.onSurfaceVariantActions)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = formatCount(link.awardNum),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onSurfaceVariantActions,
                )
            }
        }
    }
}

/**
 * 图片网格：单图为大图，多图为三列九宫格。
 * - [onImageClick]：点击第 index 张图片（index 基于过滤后的展示列表），用于全屏预览；
 * - [onOpen]：没有 [onImageClick] 时的整块回退点击（信息流卡片里点击图片进入帖子）。
 */
@Composable
fun ImageGrid(
    images: List<String>,
    modifier: Modifier = Modifier,
    onOpen: (() -> Unit)? = null,
    cornerRadius: Dp = 12.dp,
    onImageClick: ((Int) -> Unit)? = null,
) {
    val shown = images.filter { it.isNotBlank() }.take(9)
    if (shown.isEmpty()) return
    val clickModifier: (Int) -> Modifier = { index ->
        when {
            onImageClick != null -> Modifier.clickable { onImageClick(index) }
            onOpen != null -> Modifier.clickable(onClick = onOpen)
            else -> Modifier
        }
    }
    if (shown.size == 1) {
        XImage(
            url = shown[0],
            modifier = modifier
                .fillMaxWidth()
                .height(196.dp)
                .then(clickModifier(0)),
            cornerRadius = cornerRadius,
            contentDescription = "帖子图片 1",
        )
        return
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        shown.chunked(3).forEachIndexed { rowIndex, rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowItems.forEachIndexed { columnIndex, url ->
                    XImage(
                        url = url,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .then(clickModifier(rowIndex * 3 + columnIndex)),
                        cornerRadius = 8.dp,
                        contentDescription = "帖子图片 ${rowIndex * 3 + columnIndex + 1}",
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 评论图片（尺寸较小，最大 3 列）；[onImageClick] 不为空时点击可全屏预览。 */
@Composable
fun CommentImages(images: List<String>, modifier: Modifier = Modifier, onImageClick: ((Int) -> Unit)? = null) {
    val shown = images.filter { it.isNotBlank() }.take(6)
    if (shown.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.chunked(3).forEachIndexed { rowIndex, rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                rowItems.forEachIndexed { columnIndex, url ->
                    val index = rowIndex * 3 + columnIndex
                    XImage(
                        url = url,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .then(
                                if (onImageClick != null) {
                                    Modifier.clickable { onImageClick(index) }
                                } else {
                                    Modifier
                                },
                            ),
                        cornerRadius = 8.dp,
                        contentDescription = "评论图片 ${index + 1}",
                    )
                }
                repeat(3 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** 卡片内容内边距常量，供外层容器对齐。 */
val CardContentPadding = PaddingValues(14.dp)
