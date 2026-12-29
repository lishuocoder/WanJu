package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.littleblackbox.app.data.XhhEmoji
import com.littleblackbox.app.data.XhhEmojiGroup
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 在当前光标 / 选区位置插入文本（表情 token 等），并把光标移到插入内容之后。
 * 无选区时等价于在光标处插入；有选区时替换选中文本。
 */
internal fun TextFieldState.insertAtCursor(text: String) {
    if (text.isEmpty()) return
    edit {
        val start = selection.min
        val end = selection.max
        replace(start, end, text)
        selection = TextRange(start + text.length)
    }
}

/**
 * 小黑盒表情选择面板（评论与发帖共用）：顶部横向分组标签，下方网格展示当前分组表情。
 * 点击表情回调 (分组, 表情)，由调用方用 `emojiInsertToken` 生成 `[cube_xxx]` 文本插入输入框。
 * 分组为空时按 [loading] 显示加载中或暂无表情。
 */
@Composable
internal fun EmojiPickerPanel(
    groups: List<XhhEmojiGroup>,
    loading: Boolean,
    onPick: (XhhEmojiGroup, XhhEmoji) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MiuixTheme.colorScheme
    val usable = remember(groups) { groups.filter { it.emojis.isNotEmpty() } }
    var selectedIndex by remember(usable) { mutableIntStateOf(0) }
    val selected = usable.getOrNull(selectedIndex.coerceIn(0, (usable.size - 1).coerceAtLeast(0)))

    Column(modifier = modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.dividerLine)
        if (usable.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = if (loading) "表情加载中…" else "暂无可用表情",
                    style = MiuixTheme.textStyles.body2,
                    color = colors.onBackgroundVariant,
                )
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(usable.size) { index ->
                    val group = usable[index]
                    val active = index == selectedIndex
                    Text(
                        text = group.groupName.ifBlank { group.groupCode.ifBlank { "表情" } },
                        style = MiuixTheme.textStyles.footnote1,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) colors.onPrimary else colors.onBackgroundVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) colors.primary else colors.surfaceContainerHigh)
                            .clickable { selectedIndex = index }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        maxLines = 1,
                    )
                }
            }
            if (selected != null) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 44.dp),
                    modifier = Modifier.fillMaxWidth().height(196.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(selected.emojis) { emoji ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onPick(selected, emoji) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = emoji.img,
                                contentDescription = emoji.name.ifBlank { emoji.code },
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
