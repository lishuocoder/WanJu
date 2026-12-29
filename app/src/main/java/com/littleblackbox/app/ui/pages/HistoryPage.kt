package com.littleblackbox.app.ui.pages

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.BrowseHistoryItem
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.ui.AppNavigator
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.components.ActionTextButton
import com.littleblackbox.app.ui.components.EmojiText
import com.littleblackbox.app.ui.components.EmptyView
import com.littleblackbox.app.ui.components.LocalBottomContentInset
import com.littleblackbox.app.ui.components.MiuixIcon
import com.littleblackbox.app.ui.components.SubPageScaffold
import com.littleblackbox.app.ui.components.XImage
import com.littleblackbox.app.ui.components.formatTime
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 浏览历史页：
 * 接口不提供浏览历史，这里展示本机保存的最近 30 条看过的帖子（去重置顶）；
 * 点击条目重新打开帖子，单条可删除，右上角可一键清空。
 */
@Composable
fun HistoryPage(navigator: AppNavigator) {
    val store = Graph.browseHistory
    val items = store.items
    val bottomInset = LocalBottomContentInset.current
    var confirmClear by remember { mutableStateOf(false) }
    val listPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 20.dp + bottomInset)

    SubPageScaffold(
        title = "浏览历史",
        onBack = { navigator.pop() },
        actions = {
            if (items.isNotEmpty()) {
                IconButton(
                    onClick = { confirmClear = true },
                    minWidth = 44.dp,
                    minHeight = 44.dp,
                ) {
                    MiuixIcon(MiuixIcons.Symbol.Delete, "清空浏览历史", Modifier.size(21.dp))
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            if (items.isEmpty()) {
                EmptyView("还没有浏览记录\n看过的帖子会按时间保存在这里，最多保留 ${com.littleblackbox.app.data.BrowseHistoryStore.MAX_ITEMS} 条")
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = listPadding,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.linkId }) { item ->
                        HistoryRow(
                            item = item,
                            onClick = { navigator.push(Screen.Post(item.linkId)) },
                            onRemove = { store.remove(item.linkId) },
                        )
                    }
                }
            }

            // 清空确认弹窗（位于 SubPageScaffold 内容作用域内，渲染到根 Scaffold 的弹窗宿主）
            if (confirmClear) {
                OverlayDialog(
                    show = true,
                    title = "清空浏览历史",
                    summary = "确定要清空本机保存的 ${items.size} 条浏览记录吗？此操作不可恢复。",
                    onDismissRequest = { confirmClear = false },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActionTextButton(
                            text = "取消",
                            onClick = { confirmClear = false },
                            modifier = Modifier.weight(1f),
                        )
                        ActionTextButton(
                            text = "清空",
                            onClick = {
                                store.clear()
                                confirmClear = false
                            },
                            modifier = Modifier.weight(1f),
                            primary = true,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    item: BrowseHistoryItem,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MiuixTheme.colorScheme
    Card(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XImage(
                url = item.cover,
                modifier = Modifier.width(84.dp).height(60.dp),
                cornerRadius = 10.dp,
                contentDescription = "帖子封面",
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                EmojiText(
                    text = item.title.ifBlank { "帖子 #${item.linkId}" },
                    style = MiuixTheme.textStyles.subtitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                val meta = buildList {
                    if (item.author.isNotBlank()) add(item.author)
                    val time = formatTime(item.viewedAt)
                    if (time.isNotBlank()) add(time)
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MiuixTheme.textStyles.footnote2,
                    color = colors.onBackgroundVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onRemove,
                minWidth = 34.dp,
                minHeight = 34.dp,
            ) {
                MiuixIcon(
                    MiuixIcons.Symbol.Close1,
                    "删除这条浏览记录",
                    Modifier.size(16.dp),
                    colors.onSurfaceVariantActions,
                )
            }
        }
    }
}
