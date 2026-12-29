package com.littleblackbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.littleblackbox.app.data.Graph
import com.littleblackbox.app.data.UserBrief
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** 输入框里正在输入的 @ 片段：start 为 '@' 的位置，end 为光标位置（片段结束），keyword 为 '@' 之后的关键词。 */
internal data class AtMentionQuery(val start: Int, val end: Int, val keyword: String)

/**
 * 从 [cursor] 往前找当前正在输入的 @ 用户片段：
 * 仅在 '@' 位于开头或空白之后、且 '@' 与光标之间没有空白字符时成立（避免把邮箱等误判成 @ 提醒）。
 */
internal fun findAtMention(text: CharSequence, cursor: Int = text.length): AtMentionQuery? {
    if (cursor <= 0 || cursor > text.length) return null
    var i = cursor - 1
    while (i >= 0) {
        val c = text[i]
        if (c == '@') {
            if (i > 0 && !text[i - 1].isWhitespace()) return null
            val keyword = text.substring(i + 1, cursor)
            if (keyword.any { it.isWhitespace() } || keyword.length > 20) return null
            return AtMentionQuery(i, cursor, keyword)
        }
        if (c.isWhitespace()) return null
        i--
    }
    return null
}

/** 把 [start, end) 区间替换为 [replacement] 并把光标移到替换内容之后。 */
internal fun TextFieldState.replaceTextRange(start: Int, end: Int, replacement: String) {
    val len = text.length
    if (start < 0 || end < start || end > len) return
    edit {
        replace(start, end, replacement)
        selection = TextRange(start + replacement.length)
    }
}

/**
 * @用户候选面板（评论输入框与发帖正文共用）：
 * 监听输入框里正在输入的 `@关键词`，300ms 防抖后请求候选用户，点击候选把片段替换为 `@昵称 `；
 * 没有正在输入的 @ 片段、关键词为空或没有候选时不占空间。
 */
@Composable
internal fun AtMentionPanel(
    draftState: TextFieldState,
    modifier: Modifier = Modifier,
    onPick: ((UserBrief) -> Unit)? = null,
) {
    val colors = MiuixTheme.colorScheme
    val query by remember(draftState) {
        derivedStateOf { findAtMention(draftState.text, draftState.selection.max) }
    }
    var users by remember { mutableStateOf<List<UserBrief>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }

    val keyword = query?.keyword.orEmpty()
    LaunchedEffect(query?.start, query?.end, keyword) {
        if (query == null || keyword.isBlank()) {
            users = emptyList()
            loading = false
            return@LaunchedEffect
        }
        loading = true
        delay(300)
        val result = Graph.repo.atSearch(keyword)
        users = result
        loading = false
    }

    if (query == null || keyword.isBlank()) return
    if (users.isEmpty() && !loading) return

    Column(modifier = modifier.fillMaxWidth().background(colors.surface)) {
        HorizontalDivider(color = colors.dividerLine)
        Text(
            text = if (loading) "正在搜索用户…" else "@ 用户（${users.size}）",
            style = MiuixTheme.textStyles.footnote2,
            color = colors.onBackgroundVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        )
        LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 168.dp)) {
            items(users, key = { it.userId.ifBlank { it.username } }) { user ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val q = query ?: return@clickable
                            val name = user.username.ifBlank { user.displayName }
                            onPick?.invoke(user)
                            draftState.replaceTextRange(q.start, q.end, "@$name ")
                            users = emptyList()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(
                        url = user.avatar,
                        size = 28.dp,
                        name = user.displayName,
                        contentDescription = "${user.displayName} 的头像",
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = user.displayName,
                        style = MiuixTheme.textStyles.body2,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (user.level > 0) {
                        Spacer(Modifier.width(6.dp))
                        LevelBadge(user.level)
                    }
                }
            }
        }
    }
}
