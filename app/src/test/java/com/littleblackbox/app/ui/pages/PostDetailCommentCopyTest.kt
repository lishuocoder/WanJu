package com.littleblackbox.app.ui.pages

import com.littleblackbox.app.data.Comment
import com.littleblackbox.app.data.UserBrief
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 评论长按复制的文本规则：
 * - 主评论复制纯文字；
 * - 楼中楼回复与评论区展示一致，带「回复 @xxx：」前缀；
 * - 只有图片没有文字的评论没有可复制文本（返回空串）。
 */
class PostDetailCommentCopyTest {

    private fun comment(
        text: String,
        replyToName: String = "",
        imgs: List<String> = emptyList(),
    ) = Comment(
        id = 1L,
        user = UserBrief("u1", "盒友", ""),
        text = text,
        imgs = imgs,
        replyToName = replyToName,
    )

    @Test
    fun commentCopyText_plainCommentKeepsText() {
        assertEquals("这游戏真不错", commentCopyText(comment("这游戏真不错")))
        assertEquals("这游戏真不错", commentCopyText(comment("  这游戏真不错  ")))
    }

    @Test
    fun commentCopyText_replyKeepsReplyToPrefix() {
        val reply = comment(text = "确实如此", replyToName = "楼主")
        assertEquals("回复 @楼主：确实如此", commentCopyText(reply))
        assertEquals("回复 @楼主：确实如此", commentDisplayText(reply))
    }

    @Test
    fun commentCopyText_imageOnlyCommentReturnsEmpty() {
        val imageOnly = comment(text = "   ", imgs = listOf("https://img/1.png"))
        assertEquals("", commentCopyText(imageOnly))
        assertEquals("", commentCopyText(comment(text = "", replyToName = "楼主")))
    }
}
