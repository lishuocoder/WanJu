package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * 评论发表 / 评论点赞表单回归测试。
 * 依据小黑盒网页端前端实现与线上接口实测：
 * - /bbs/app/comment/create：无图时不能带 imgs 字段（带空串会被服务端判「错误的图片链接」），多图用 ; 连接；
 * - /bbs/app/comment/support：必须传 comment_id 与 support_type（1 点赞 / 2 取消），缺少 support_type 会报参数缺失。
 */
class XhhCommentFormTest {

    @Test
    fun buildCommentCreateForm_omitsImgsWhenNoImages() {
        val form = buildCommentCreateForm(linkId = 201432289L, text = "纯文字评论")
        assertEquals(201432289L, form["link_id"])
        assertEquals("纯文字评论", form["text"])
        assertEquals(-1L, form["reply_id"])
        assertEquals(-1L, form["root_id"])
        assertEquals(0, form["is_cy"])
        // 关键回归点：无图评论不能出现 imgs 键
        assertFalse(form.containsKey("imgs"))
    }

    @Test
    fun buildCommentCreateForm_trimsAndJoinsImagesWithSemicolon() {
        val form = buildCommentCreateForm(
            linkId = 123L,
            text = "带图评论",
            replyId = 456L,
            rootId = 789L,
            isCy = 1,
            imgs = listOf(" https://img.example.com/a.jpg ", "https://img.example.com/b.png", "   ", ""),
        )
        assertEquals("https://img.example.com/a.jpg;https://img.example.com/b.png", form["imgs"])
        assertEquals(123L, form["link_id"])
        assertEquals("带图评论", form["text"])
        assertEquals(456L, form["reply_id"])
        assertEquals(789L, form["root_id"])
        assertEquals(1, form["is_cy"])
    }

    @Test
    fun buildCommentCreateForm_ignoresAllBlankImages() {
        val form = buildCommentCreateForm(linkId = 1L, text = "空图列表", imgs = listOf("", "  "))
        assertFalse(form.containsKey("imgs"))
    }

    @Test
    fun buildCommentSupportForm_likeSendsSupportType1() {
        val form = buildCommentSupportForm(998877L, like = true)
        assertEquals(mapOf<String, Any?>("comment_id" to 998877L, "support_type" to 1), form)
    }

    @Test
    fun buildCommentSupportForm_unlikeSendsSupportType2() {
        val form = buildCommentSupportForm(998877L, like = false)
        assertEquals(mapOf<String, Any?>("comment_id" to 998877L, "support_type" to 2), form)
    }
}
