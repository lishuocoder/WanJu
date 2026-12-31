package com.littleblackbox.app.ui.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.Topic
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.LoadState
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.CardBounds
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.ErrorView
import com.littleblackbox.app.ui.components.LoadingView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.LocalCardTransitionController
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.TopicIconTile
import com.littleblackbox.app.ui.components.openFromCard
import com.littleblackbox.app.ui.components.recordCardBounds
import com.littleblackbox.app.ui.rememberLoad
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 全部分类（由首页分类行右侧的「全部」按钮进入）：按分组展示全部社区（话题）入口。 */
@Composable
fun AllCategoriesPage(navigator: AppNavigator) {
    val repo = Graph.repo
    val bottomInset = LocalBottomContentInset.current
    val handle = rememberLoad(Unit) { repo.topicCategories() }

    SubPageScaffold(title = "全部分类", onBack = { navigator.pop() }) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (val state = handle.state) {
                LoadState.Loading -> LoadingView()
                is LoadState.Error -> ErrorView(state.message, onRetry = { handle.retry() })
                is LoadState.Ready -> {
                    val categories = state.data
                    if (categories.isEmpty()) {
                        EmptyView("暂时没有分类数据")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                end = 12.dp,
                                top = 4.dp,
                                bottom = 24.dp + bottomInset,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            categories.forEach { category ->
                                item(key = "title_${category.key}") {
                                    SmallTitle(
                                        text = category.name,
                                        insideMargin = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                    )
                                }
                                item(key = "card_${category.key}") {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            category.topics.chunked(3).forEach { rowTopics ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    rowTopics.forEach { topic ->
                                                        TopicGridItem(
                                                            topic = topic,
                                                            modifier = Modifier.weight(1f),
                                                            target = Screen.Topic(topic.topicId, topic.name),
                                                            onClick = { navigator.push(Screen.Topic(topic.topicId, topic.name)) },
                                                        )
                                                    }
                                                    repeat(3 - rowTopics.size) { Spacer(Modifier.weight(1f)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "community_footer") {
                                Text(
                                    text = "— 更多社区请前往小黑盒 App 探索 —",
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onBackgroundVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicGridItem(
    topic: Topic,
    modifier: Modifier = Modifier,
    target: Screen? = null,
    onClick: () -> Unit,
) {
    val transition = LocalCardTransitionController.current
    val cardBounds = remember { CardBounds() }
    Column(
        modifier = modifier
            .recordCardBounds(cardBounds)
            .clip(RoundedCornerShape(12.dp))
            .clickable { transition.openFromCard(target, cardBounds, onClick) }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopicIconTile(url = topic.iconUrl, name = topic.name, size = 46.dp, cornerRadius = 13.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = topic.name,
            style = MiuixTheme.textStyles.footnote1,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
