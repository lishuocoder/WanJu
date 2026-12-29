package com.littleblackbox.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 输入框中 @ 用户片段的识别规则：
 * 仅当 '@' 位于开头或空白之后、且与光标之间没有空白、关键词不超过 20 字时视为正在输入 @用户。
 */
class AtMentionTest {

    @Test
    fun findAtMention_matchesKeywordAtStartOrAfterWhitespace() {
        assertEquals(AtMentionQuery(0, 4, "abc"), findAtMention("@abc"))
        assertEquals(AtMentionQuery(3, 6, "君遥"), findAtMention("你好 @君遥"))
        assertEquals(AtMentionQuery(3, 6, "ab"), findAtMention("hi @ab"))
        assertEquals(AtMentionQuery(3, 5, "u"), findAtMention("hi\t@u"))
        assertEquals(AtMentionQuery(2, 3, ""), findAtMention("a @"))
    }

    @Test
    fun findAtMention_respectsCursorInsideText() {
        // "你好" + 空格 + "@ab" 后的空格："你好 @ab 再见"
        assertEquals(AtMentionQuery(3, 6, "ab"), findAtMention("你好 @ab 再见", cursor = 6))
        // 光标停在 "@" 后
        assertEquals(AtMentionQuery(3, 4, ""), findAtMention("你好 @ab 再见", cursor = 4))
    }

    @Test
    fun findAtMention_ignoresEmailsAndClosedSegments() {
        // 邮箱等 '@' 前紧跟非空白字符的情形不是 @ 提醒
        assertNull(findAtMention("abc@def"))
        assertNull(findAtMention("a@b"))
        // '@' 与光标之间已有空白，视为已结束的片段
        assertNull(findAtMention("@abc def"))
        assertNull(findAtMention("@abc\ndef"))
        assertNull(findAtMention("普通文本"))
        assertNull(findAtMention(""))
    }

    @Test
    fun findAtMention_rejectsOverlongKeywordAndInvalidCursor() {
        assertNull(findAtMention("@" + "a".repeat(21)))
        // 恰好 20 个字符仍有效
        val max = "a".repeat(20)
        assertEquals(AtMentionQuery(0, 21, max), findAtMention("@$max"))
        assertNull(findAtMention("@abc", cursor = 0))
        assertNull(findAtMention("@abc", cursor = 99))
    }
}
