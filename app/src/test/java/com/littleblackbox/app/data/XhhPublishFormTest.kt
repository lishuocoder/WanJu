package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 图文帖发布表单（buildLinkPostForm）与站内转载链接解析（extractIntrasiteLinkId）回归测试。
 * 字段依据小黑盒网页端发帖逻辑：
 * - 默认：link_tag=27、view_limit=1、post_type=1、original=1、declaration=0、schedule_ts=0、hashtags=[]（正式发布不带 draft）；
 * - post_type=2 才附带 post_plan 与 thumb；extra_declaration 可空（非空时含 0）；
 * - original=0（转载）必须带来源：站外写 source，站内写 intrasite_source_link_id，两者互斥；原创不带任何来源键；
 * - hashtags 提交为纯话题名的 JSON 字符串数组（无 # 前缀、去重）；
 * - draft=1 保存草稿（正式发布不带 draft，与网页端 reduce 过滤一致）；编辑追加 edit=1 与 link_id。
 */
class XhhPublishFormTest {

    private fun jsonArray(raw: String): JsonArray = Json.parseToJsonElement(raw) as JsonArray

    private fun textSegments(form: Map<String, String>): List<JsonObject> =
        jsonArray(form["text"] ?: "[]").filterIsInstance<JsonObject>()

    private fun hashtagNames(form: Map<String, String>): List<String> =
        jsonArray(form["hashtags"] ?: "[]").map { (it as JsonPrimitive).content }

    @Test
    fun buildLinkPostForm_defaultsMatchWebPublishBaseline() {
        val form = buildLinkPostForm(
            title = "标题",
            content = "正文",
            images = emptyList(),
            topicIds = listOf(11L, 22L),
        )
        assertEquals(
            setOf(
                "link_tag", "text", "title", "desc", "words_count", "topic_ids", "hashtags",
                "schedule_ts", "view_limit", "post_type", "original", "declaration",
            ),
            form.keys,
        )
        assertEquals("27", form["link_tag"])
        assertEquals("标题", form["title"])
        assertEquals("正文", form["desc"])
        assertEquals("11,22", form["topic_ids"])
        assertEquals("[]", form["hashtags"])
        assertEquals("0", form["schedule_ts"])
        assertEquals("1", form["view_limit"])
        assertEquals("1", form["post_type"])
        assertEquals("1", form["original"])
        assertEquals("0", form["declaration"])
        // 正式发布不带 draft（网页端仅在保存草稿时追加 draft:1）
        assertFalse(form.containsKey("draft"))
        // 未参加创作计划 / 未选其他声明 / 原创不带来源 / 非编辑不带 edit
        listOf("post_plan", "thumb", "extra_declaration", "source", "intrasite_source_link_id", "edit", "link_id")
            .forEach { assertFalse("不应出现字段 $it", form.containsKey(it)) }
    }

    @Test
    fun buildLinkPostForm_serializesTextBeforeImagesWithDimensions() {
        val form = buildLinkPostForm(
            title = "带图",
            content = "第一段\n第二段",
            images = listOf(
                UploadedImage("https://cdn.max-c.com/a.png", 800, 600),
                UploadedImage("https://cdn.max-c.com/b.png", 1080, 1440),
            ),
            topicIds = listOf(7L),
        )
        val segments = textSegments(form)
        assertEquals(3, segments.size)
        assertEquals("text", segments[0].str("type"))
        assertEquals("第一段\n第二段", segments[0].str("text"))
        assertEquals("img", segments[1].str("type"))
        assertEquals("https://cdn.max-c.com/a.png", segments[1].str("url"))
        assertEquals(800, segments[1].int("width"))
        assertEquals(600, segments[1].int("height"))
        assertEquals("img", segments[2].str("type"))
        assertEquals("https://cdn.max-c.com/b.png", segments[2].str("url"))
        assertEquals(1080, segments[2].int("width"))
        assertEquals(1440, segments[2].int("height"))
        assertEquals("第一段\n第二段".length.toString(), form["words_count"])
    }

    @Test
    fun buildLinkPostForm_skipsBlankTextSegment() {
        val onlyImage = buildLinkPostForm(
            title = "只有图",
            content = "   ",
            images = listOf(UploadedImage("https://cdn.max-c.com/a.png", 100, 200)),
            topicIds = listOf(1L),
        )
        val segments = textSegments(onlyImage)
        assertEquals(1, segments.size)
        assertEquals("img", segments[0].str("type"))

        val empty = buildLinkPostForm(title = "", content = "", images = emptyList(), topicIds = emptyList())
        // 对齐网页端 reduce 过滤空值：无文字且无图片不发 text（"[]" 会被服务端判「缺失参数」），
        // 空标题 / 空摘要也不发送
        assertFalse(empty.containsKey("text"))
        assertFalse(empty.containsKey("title"))
        assertFalse(empty.containsKey("desc"))
        assertEquals("0", empty["words_count"])
    }

    @Test
    fun buildLinkPostForm_blankDraftFallsBackToNewDynamicTopic() {
        val draft = buildLinkPostForm(
            title = "",
            content = "",
            images = emptyList(),
            topicIds = emptyList(),
            draft = true,
        )
        // 未选社区时网页端 topic_ids 回退「新动态分区 58144」且 link_tag=28
        assertEquals("58144", draft["topic_ids"])
        assertEquals("28", draft["link_tag"])
        assertEquals("1", draft["draft"])
        assertEquals("27", buildLinkPostForm("t", "c", emptyList(), listOf(11L))["link_tag"])
    }

    @Test
    fun buildLinkPostForm_imageOnlyOmitsDescAndKeepsImgText() {
        val form = buildLinkPostForm(
            title = "只有图",
            content = "",
            images = listOf(UploadedImage("https://cdn.max-c.com/a.png", 100, 200)),
            topicIds = listOf(1L),
        )
        assertTrue(form.containsKey("text"))
        assertEquals(1, textSegments(form).size)
        assertEquals("img", textSegments(form)[0].str("type"))
        // 无文字时 desc 为空串，网页端会过滤掉
        assertFalse(form.containsKey("desc"))
        assertEquals("0", form["words_count"])
    }

    @Test
    fun buildLinkPostForm_cleansHashtagsToPlainNames() {
        val form = buildLinkPostForm(
            title = "话题",
            content = "正文",
            images = emptyList(),
            topicIds = listOf(1L),
            settings = LinkPostSettings(
                hashtags = listOf(" #原神 ", "#星穹铁道", "原神", " 星穹铁道 ", "", "  ", "#"),
            ),
        )
        assertEquals(listOf("原神", "星穹铁道"), hashtagNames(form))
    }

    @Test
    fun buildLinkPostForm_draftFlagAndEditLinkId() {
        val draft = buildLinkPostForm(
            title = "",
            content = "",
            images = emptyList(),
            topicIds = emptyList(),
            draft = true,
        )
        assertEquals("1", draft["draft"])
        assertFalse(draft.containsKey("title"))
        assertFalse(draft.containsKey("text"))

        // editLinkId <= 0 视为新建，不追加 edit / link_id
        val zeroEdit = buildLinkPostForm(
            title = "t",
            content = "c",
            images = emptyList(),
            topicIds = listOf(1L),
            editLinkId = 0L,
            draft = true,
        )
        assertFalse(zeroEdit.containsKey("edit"))
        assertFalse(zeroEdit.containsKey("link_id"))

        val draftEdit = buildLinkPostForm(
            title = "草稿",
            content = "内容",
            images = emptyList(),
            topicIds = listOf(1L),
            editLinkId = 4321L,
            draft = true,
        )
        assertEquals("1", draftEdit["edit"])
        assertEquals("4321", draftEdit["link_id"])
        assertEquals("1", draftEdit["draft"])

        val publishEdit = buildLinkPostForm(
            title = "发布",
            content = "内容",
            images = emptyList(),
            topicIds = listOf(1L),
            editLinkId = 4321L,
            draft = false,
        )
        assertEquals("1", publishEdit["edit"])
        assertEquals("4321", publishEdit["link_id"])
        assertFalse(publishEdit.containsKey("draft"))
    }

    @Test
    fun buildLinkPostForm_appliesAllPublishSettings() {
        val form = buildLinkPostForm(
            title = "转载帖",
            content = "正文",
            images = listOf(UploadedImage("https://cdn.max-c.com/a.png", 800, 600)),
            topicIds = listOf(11L),
            settings = LinkPostSettings(
                hashtags = listOf("原神"),
                viewLimit = 2,
                postType = 2,
                postPlan = "pic_plan_1",
                thumb = "https://cdn.max-c.com/a.png",
                original = 0,
                declaration = 2,
                source = " 某作者 ",
                transInSite = false,
                intrasiteSourceLinkId = "123456",
                extraDeclaration = 3,
                scheduleTs = 1767225600L,
            ),
        )
        assertEquals("2", form["view_limit"])
        assertEquals("2", form["post_type"])
        assertEquals("pic_plan_1", form["post_plan"])
        assertEquals("https://cdn.max-c.com/a.png", form["thumb"])
        assertEquals("0", form["original"])
        assertEquals("2", form["declaration"])
        assertEquals("3", form["extra_declaration"])
        assertEquals("1767225600", form["schedule_ts"])
        // 站外转载：只带 source，不带站内 link id
        assertEquals("某作者", form["source"])
        assertFalse(form.containsKey("intrasite_source_link_id"))
        assertEquals(listOf("原神"), hashtagNames(form))
    }

    @Test
    fun buildLinkPostForm_sourceKeysDependOnOriginalAndTransInSite() {
        val inSite = buildLinkPostForm(
            title = "站内转载",
            content = "正文",
            images = emptyList(),
            topicIds = listOf(1L),
            settings = LinkPostSettings(
                original = 0,
                transInSite = true,
                source = "被忽略的站外来源",
                intrasiteSourceLinkId = " 998877 ",
            ),
        )
        assertEquals("998877", inSite["intrasite_source_link_id"])
        assertFalse(inSite.containsKey("source"))

        val originalPost = buildLinkPostForm(
            title = "原创",
            content = "正文",
            images = emptyList(),
            topicIds = listOf(1L),
            settings = LinkPostSettings(
                original = 1,
                declaration = 1,
                source = "不应提交",
                transInSite = true,
                intrasiteSourceLinkId = "998877",
            ),
        )
        assertEquals("1", originalPost["original"])
        assertEquals("1", originalPost["declaration"])
        assertFalse(originalPost.containsKey("source"))
        assertFalse(originalPost.containsKey("intrasite_source_link_id"))
    }

    @Test
    fun buildLinkPostForm_planFieldsOnlyForPostType2AndZeroExtraDeclarationKept() {
        val noPlan = buildLinkPostForm(
            title = "不参加计划",
            content = "正文",
            images = emptyList(),
            topicIds = listOf(1L),
            settings = LinkPostSettings(postType = 1, postPlan = "pic_plan_1", thumb = "https://cdn.max-c.com/a.png"),
        )
        assertFalse(noPlan.containsKey("post_plan"))
        assertFalse(noPlan.containsKey("thumb"))
        assertFalse(noPlan.containsKey("extra_declaration"))

        val zeroExtra = buildLinkPostForm(
            title = "其他声明",
            content = "正文",
            images = emptyList(),
            topicIds = listOf(1L),
            settings = LinkPostSettings(extraDeclaration = 0),
        )
        assertEquals("0", zeroExtra["extra_declaration"])
    }

    @Test
    fun extractIntrasiteLinkId_parsesPathAndQueryForms() {
        assertEquals("123456", extractIntrasiteLinkId("https://www.xiaoheihe.cn/app/bbs/link/123456"))
        assertEquals("123456", extractIntrasiteLinkId(" https://www.xiaoheihe.cn/app/bbs/link/123456?foo=bar "))
        assertEquals("123456", extractIntrasiteLinkId("https://www.xiaoheihe.cn/app/bbs/link/123456?link_id=999"))
        assertEquals("abc", extractIntrasiteLinkId("/app/bbs/link/abc"))
        assertEquals("998877", extractIntrasiteLinkId("https://www.xiaoheihe.cn/x?link_id=998877&y=1"))
        assertEquals("998877", extractIntrasiteLinkId("link_id=998877"))
    }

    @Test
    fun extractIntrasiteLinkId_returnsNullForInvalidInput() {
        assertNull(extractIntrasiteLinkId(""))
        assertNull(extractIntrasiteLinkId("   "))
        assertNull(extractIntrasiteLinkId("https://example.com/a"))
        assertNull(extractIntrasiteLinkId("https://www.xiaoheihe.cn/app/bbs/link/"))
        assertNull(extractIntrasiteLinkId("https://www.xiaoheihe.cn/x?link_id="))
    }
}
