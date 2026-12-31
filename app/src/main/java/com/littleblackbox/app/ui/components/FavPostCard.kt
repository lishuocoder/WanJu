package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.LikeFill
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 收藏页日期（MM-dd，跨年时带年份）。 */
fun formatDayDate(createAt: Long): String {
    if (createAt <= 0L) return ""
    val date = Date(createAt * 1000)
    val sameYear = Calendar.getInstance().get(Calendar.YEAR) == Calendar.getInstance().apply { time = date }.get(Calendar.YEAR)
    return SimpleDateFormat(if (sameYear) "MM-dd" else "yyyy-MM-dd", Locale.CHINA).format(date)
}

/**
 * 收藏页帖子卡片（大卡片样式）：
 * 作者行（头像 / 昵称 / 等级 / 更多）→ 标题 → 三行摘要 → 图片拼图（右下角「共 N 张」）
 * → 底部行（话题胶囊 + 日期 + 评论数 + 点赞数）。
 */
@Composable
fun FavPostCard(
    link: LinkItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onUserClick: (() -> Unit)? = null,
    onTopicClick: ((Topic) -> Unit)? = null,
    onMoreClick: (() -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    // 卡片缩放转场：布局时记录卡片矩形，点击卡片 / 头像 / 话题时把当前位置上报给转场控制器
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
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(
                        url = link.user.avatar,
                        size = 40.dp,
                        modifier = if (openUser != null) {
                            Modifier.clip(CircleShape).clickable(onClick = openUser)
                        } else {
                            Modifier
                        },
                        contentDescription = "${link.user.displayName} 的头像",
                        // 插眼列表等接口的 link.user 只有 username、没有 avatar，用首字占位避免空圆
                        name = link.user.displayName,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = link.user.displayName,
                        style = MiuixTheme.textStyles.subtitle,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (link.user.level > 0) {
                        Spacer(Modifier.width(6.dp))
                        LevelBadge(link.user.level)
                    }
                }
                if (onMoreClick != null) {
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onMoreClick, minWidth = 34.dp, minHeight = 34.dp) {
                        MiuixIcon(
                            MiuixIcons.Symbol.More,
                            "更多操作",
                            Modifier.size(20.dp),
                            colors.onSurfaceVariantActions,
                        )
                    }
                }
            }

            if (link.title.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                EmojiText(
                    text = link.title,
                    style = MiuixTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (link.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                EmojiText(
                    text = link.description,
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onSurfaceVariantSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            val imgs = link.imgs.filter { it.isNotBlank() }
            if (imgs.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                FavImageCollage(images = imgs)
            } else if (link.hasVideo && link.cover.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp))) {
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
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val topic = link.topics.firstOrNull()
                if (topic != null) {
                    Text(
                        text = topic.name,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceContainerHighest)
                            .then(
                                if (openTopic != null) Modifier.clickable { openTopic(topic) } else Modifier,
                            )
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                }
                val date = formatDayDate(link.createAt)
                if (date.isNotBlank()) {
                    Text(
                        text = date,
                        style = MiuixTheme.textStyles.footnote2,
                        color = colors.onBackgroundVariant,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.weight(1f))
                MiuixIcon(MiuixIcons.Symbol.Messages, null, Modifier.size(16.dp), colors.onSurfaceVariantActions)
                Spacer(Modifier.width(4.dp))
                Text(
                    text = formatCount(link.commentNum),
                    style = MiuixTheme.textStyles.footnote1,
                    color = colors.onSurfaceVariantActions,
                )
                Spacer(Modifier.width(14.dp))
                MiuixIcon(MiuixIcons.Symbol.LikeFill, null, Modifier.size(16.dp), colors.onSurfaceVariantActions)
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
 * 收藏图片拼图：
 * - 1 张：单张大图；
 * - 2 张：左右等分；
 * - 3 张及以上：左侧大图（2/3 宽）+ 右侧两张上下叠放（1/3 宽），右下角叠加「共 N 张」角标。
 */
@Composable
private fun FavImageCollage(images: List<String>, modifier: Modifier = Modifier) {
    if (images.size == 1) {
        XImage(
            url = images[0],
            modifier = modifier.fillMaxWidth().height(188.dp),
            cornerRadius = 12.dp,
            contentDescription = "收藏图片 1",
        )
        return
    }
    if (images.size == 2) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            images.forEachIndexed { index, url ->
                XImage(
                    url = url,
                    modifier = Modifier.weight(1f).aspectRatio(1.2f),
                    cornerRadius = 12.dp,
                    contentDescription = "收藏图片 ${index + 1}",
                )
            }
        }
        return
    }
    val total = images.size
    Row(
        modifier = modifier.fillMaxWidth().height(176.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        XImage(
            url = images[0],
            modifier = Modifier.weight(1.35f).fillMaxHeight(),
            cornerRadius = 12.dp,
            contentDescription = "收藏图片 1",
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            XImage(
                url = images[1],
                modifier = Modifier.weight(1f).fillMaxWidth(),
                cornerRadius = 12.dp,
                contentDescription = "收藏图片 2",
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                XImage(
                    url = images[2],
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 12.dp,
                    contentDescription = "收藏图片 3",
                )
                Text(
                    text = "共${total}张",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    color = Color.White,
                    style = MiuixTheme.textStyles.footnote2,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}
