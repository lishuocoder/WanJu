package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.ImageViewer
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.PrimaryButton
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.TopicChip
import com.littleblackbox.app.ui.components.VideoPlayerOverlay
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatCount
import com.littleblackbox.app.ui.components.needsLogin
import com.littleblackbox.app.ui.components.rememberToaster
import com.littleblackbox.app.ui.components.userMessage
import com.littleblackbox.app.ui.rememberLoad
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 游戏详情页（入口：帖子关联社区带 app_id、搜索热榜里的游戏条目、云端浏览历史的游戏记录）：
 * 展示封面图标、名称、评分、关注数与关注按钮、标签、发行信息、奖项、简介、截图 / 视频、
 * 相似游戏推荐与关联社区入口；关注 / 取消关注需要登录。
 */
@Composable
fun GameDetailPage(appId: Long, fallbackName: String = "", gameType: String = "pc", navigator: AppNavigator) {
    val repo = Graph.repo
    val session = Graph.session
    val scope = rememberCoroutineScope()
    val toast = rememberToaster()
    val type = gameType.ifBlank { "pc" }

    val load = rememberLoad(appId to type) { repo.gameDetail(appId, type) }
    val state = load.state
    val detail = (state as? LoadState.Ready)?.data

    var followedOverride by remember(appId, type) { mutableStateOf<Boolean?>(null) }
    var followBusy by remember(appId, type) { mutableStateOf(false) }
    var preview by remember(appId, type) { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var videoUrl by remember(appId, type) { mutableStateOf<String?>(null) }

    val followed = followedOverride ?: (detail?.followed == true)

    fun toggleFollow() {
        val d = detail ?: return
        if (followBusy) return
        if (!session.isLoggedIn) {
            toast("请先登录小黑盒账号")
            navigator.push(Screen.Login)
            return
        }
        val next = !followed
        scope.launch {
            followBusy = true
            try {
                repo.followGame(d.steamAppId.takeIf { it > 0L } ?: d.appId, next)
                followedOverride = next
                toast(if (next) "已关注" else "已取消关注")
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
                followBusy = false
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        SubPageScaffold(
            title = detail?.name?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "游戏详情" },
            onBack = { navigator.pop() },
            actions = {
                IconButton(onClick = { load.retry() }, minWidth = 44.dp, minHeight = 44.dp) {
                    MiuixIcon(MiuixIcons.Symbol.Refresh, "刷新", Modifier.size(21.dp))
                }
            },
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(inner)) {
                when (state) {
                    is LoadState.Loading -> LoadingView()
                    is LoadState.Error -> ErrorView(message = state.message, onRetry = { load.retry() })
                    is LoadState.Ready -> {
                        val data = state.data
                        GameDetailContent(
                            detail = data,
                            followed = followed,
                            followBusy = followBusy,
                            onToggleFollow = { toggleFollow() },
                            onOpenGame = { brief -> navigator.push(Screen.Game(brief.appId, brief.name, brief.gameType)) },
                            onOpenTopic = { id, name -> navigator.push(Screen.Topic(id, name)) },
                            onOpenImages = { images, index -> preview = images to index },
                            onOpenVideo = { url -> videoUrl = url },
                        )
                    }
                }
            }
        }
        preview?.let { (images, index) ->
            ImageViewer(images = images, initialIndex = index, onDismiss = { preview = null })
        }
        videoUrl?.let { url ->
            VideoPlayerOverlay(url = url, onDismiss = { videoUrl = null })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameDetailContent(
    detail: com.littleblackbox.app.data.GameDetail,
    followed: Boolean,
    followBusy: Boolean,
    onToggleFollow: () -> Unit,
    onOpenGame: (com.littleblackbox.app.data.GameBrief) -> Unit,
    onOpenTopic: (Long, String) -> Unit,
    onOpenImages: (List<String>, Int) -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    val bottomInset = LocalBottomContentInset.current
    var descExpanded by remember(detail.appId, detail.name) { mutableStateOf(false) }
    val imageUrls = remember(detail.media) { detail.media.filter { !it.isVideo }.map { it.url } }
    val followText = detail.followNumStr.ifBlank { formatCount(detail.followNum) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 24.dp + bottomInset),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "game_header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                XImage(
                    url = detail.icon,
                    modifier = Modifier.size(68.dp),
                    cornerRadius = 14.dp,
                    contentDescription = "${detail.name} 图标",
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = detail.name.ifBlank { "游戏 #${detail.appId}" },
                        style = MiuixTheme.textStyles.title2,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (detail.nameEn.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = detail.nameEn,
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (detail.score.isNotBlank() || detail.scoreDesc.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            if (detail.score.isNotBlank()) {
                                Text(
                                    text = detail.score,
                                    style = MiuixTheme.textStyles.title2,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = " 分",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.primary,
                                    modifier = Modifier.padding(bottom = 2.dp),
                                )
                            }
                            if (detail.scoreDesc.isNotBlank()) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = detail.scoreDesc,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onBackgroundVariant,
                                    maxLines = 1,
                                    modifier = Modifier.padding(bottom = 2.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PrimaryButton(
                        text = when {
                            followBusy -> "处理中…"
                            followed -> "已关注"
                            else -> "关注"
                        },
                        onClick = onToggleFollow,
                        enabled = !followBusy,
                        minHeight = 36.dp,
                    )
                    if (followText.isNotBlank() && followText != "0") {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$followText 人关注",
                            style = MiuixTheme.textStyles.footnote2,
                            color = colors.onBackgroundVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (detail.awards.isNotEmpty()) {
            item(key = "game_awards") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    detail.awards.forEach { award ->
                        Text(
                            text = award,
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onTertiaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.tertiaryContainer)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        if (detail.tags.isNotEmpty()) {
            item(key = "game_tags") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    detail.tags.forEach { tag -> TopicChip(name = tag) }
                }
            }
        }

        val infoRows = buildList {
            if (detail.releaseDate.isNotBlank()) add("发行时间" to detail.releaseDate)
            if (detail.developer.isNotBlank()) add("开发商" to detail.developer)
            if (detail.publisher.isNotBlank()) add("发行商" to detail.publisher)
            if (detail.isFree) add("价格" to "免费")
        }
        if (infoRows.isNotEmpty()) {
            item(key = "game_info") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                        infoRows.forEachIndexed { index, (label, value) ->
                            if (index > 0) {
                                Spacer(Modifier.height(8.dp))
                            }
                            Row(Modifier.fillMaxWidth()) {
                                Text(
                                    text = label,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = colors.onBackgroundVariant,
                                    modifier = Modifier.width(64.dp),
                                )
                                Text(
                                    text = value,
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = colors.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (detail.description.isNotBlank()) {
            item(key = "game_description") {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = "游戏简介",
                        style = MiuixTheme.textStyles.title3,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    EmojiText(
                        text = detail.description,
                        style = MiuixTheme.textStyles.body2,
                        color = colors.onSurface,
                        maxLines = if (descExpanded) Int.MAX_VALUE else 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (detail.description.length > 150) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (descExpanded) "收起" else "展开全部",
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { descExpanded = !descExpanded }
                                .padding(vertical = 3.dp),
                        )
                    }
                }
            }
        }

        if (detail.media.isNotEmpty()) {
            item(key = "game_media") {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = "截图与视频",
                        style = MiuixTheme.textStyles.title3,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(detail.media, key = { index, media -> "media_${index}_${media.url}" }) { index, media ->
                            Box(
                                modifier = Modifier
                                    .width(200.dp)
                                    .height(112.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (media.isVideo) {
                                            onOpenVideo(media.url)
                                        } else {
                                            val idx = imageUrls.indexOf(media.url)
                                            onOpenImages(imageUrls, if (idx >= 0) idx else 0)
                                        }
                                    },
                            ) {
                                XImage(
                                    url = media.thumbnail,
                                    modifier = Modifier.fillMaxSize(),
                                    cornerRadius = 10.dp,
                                    contentDescription = "游戏截图 ${index + 1}",
                                )
                                if (media.isVideo) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MiuixIcon(MiuixIcons.Symbol.Play, "播放视频", Modifier.size(20.dp), Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (detail.moreLike.isNotEmpty()) {
            item(key = "game_morelike") {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        text = "相似游戏",
                        style = MiuixTheme.textStyles.title3,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(detail.moreLike, key = { "more_${it.appId}_${it.gameType}" }) { game ->
                            Column(
                                modifier = Modifier
                                    .width(104.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenGame(game) },
                            ) {
                                XImage(
                                    url = game.image,
                                    modifier = Modifier.width(104.dp).height(138.dp),
                                    cornerRadius = 10.dp,
                                    contentDescription = game.name.ifBlank { "相似游戏" },
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text = game.name,
                                    style = MiuixTheme.textStyles.footnote1,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (detail.topicId > 0L) {
            item(key = "game_topic") {
                Card(modifier = Modifier.fillMaxWidth(), onClick = { onOpenTopic(detail.topicId, detail.topicName) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiuixIcon(MiuixIcons.Symbol.Messages, null, Modifier.size(20.dp), colors.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "进入游戏社区",
                                style = MiuixTheme.textStyles.subtitle,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (detail.topicName.isNotBlank()) {
                                Text(
                                    text = detail.topicName,
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = colors.onBackgroundVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        MiuixIcon(MiuixIcons.Symbol.ChevronForward, null, Modifier.size(18.dp), colors.onBackgroundVariant)
                    }
                }
            }
        }

        item(key = "game_footer") {
            Text(
                text = "游戏数据来自小黑盒 · AppID ${detail.steamAppId.takeIf { it > 0L } ?: detail.appId}",
                style = MiuixTheme.textStyles.footnote2,
                color = colors.onBackgroundVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            )
        }
    }
}
