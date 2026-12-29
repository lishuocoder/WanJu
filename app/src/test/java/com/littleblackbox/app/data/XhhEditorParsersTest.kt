package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 发帖页编辑器相关解析回归测试：
 * - topic_selection/search 的 search_result 社区 / 话题标签混排拆分；
 * - edit/info 发布设置回填（original_info、declaration、source、trans_in_site、intrasite_source_link_id、
 *   extra_declaration、view_limit、post_type、plan_tags/post_plan、schedule_ts、hashtags）；
 * - topic/index 发布设置能力（extra_declaration_choice、post_pic_link_plan、post_plan_apply、allow_schedule）；
 * - link/drafts 草稿箱条目字段与分页（total_page 优先，兼容 has_more / no_more，空页停止）。
 */
class XhhEditorParsersTest {

    private fun json(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    private val mixedSearch = json(
        """
        {
          "search_result": [
            { "search_type": "topic", "topic_id": 1001, "name": "盒友杂谈", "pic_url": "//cdn.max-c.com/t.png" },
            { "search_type": "hashtag", "name": "原神", "id": 5, "description": "55.0万讨论 23.9万人参与", "is_act_hashtag": 1, "sub_title": "活动" },
            { "topic_id": 1002, "name": "无类型社区" },
            { "search_type": "topic", "topic": { "topic_id": 1003, "name": "嵌套社区" } },
            { "topic_info": { "topic_id": 1004, "name": "topic_info 嵌套" } },
            { "search_type": "topic", "topic_id": 1001, "name": "重复社区" }
          ]
        }
        """.trimIndent(),
    )

    @Test
    fun parseEditorTopics_keepsOnlyTopicEntriesAndDeduplicates() {
        val topics = parseEditorTopics(mixedSearch)
        assertEquals(listOf(1001L, 1002L, 1003L, 1004L), topics.map { it.topicId })
        assertEquals(listOf("盒友杂谈", "无类型社区", "嵌套社区", "topic_info 嵌套"), topics.map { it.name })
        assertEquals("https://cdn.max-c.com/t.png", topics[0].picUrl)
    }

    @Test
    fun parseEditorHashtags_readsOnlyHashtagEntriesFromMixedSearch() {
        val tag = parseEditorHashtags(mixedSearch).single()
        assertEquals("原神", tag.name)
        assertEquals(5L, tag.id)
        assertEquals("55.0万讨论 23.9万人参与", tag.description)
        assertTrue(tag.isActivity)
        assertEquals("活动", tag.subTitle)
        assertEquals("活动", tag.subtitle)
    }

    @Test
    fun parseEditorHashtags_cleansNamesAndReadsHashtagListFallback() {
        val search = json(
            """
            {
              "search_result": [
                { "search_type": "hashtag", "name": " #星穹铁道 ", "hashtag_id": 88, "description": "10万讨论" },
                { "search_type": "hashtag", "name": "原神", "id": 9 },
                { "search_type": "hashtag", "name": "#原神", "id": 10 },
                { "search_type": "hashtag", "name": "#", "id": 11 },
                { "search_type": "topic", "name": "盒友杂谈", "topic_id": 1001 }
              ]
            }
            """.trimIndent(),
        )
        val tags = parseEditorHashtags(search)
        assertEquals(listOf("星穹铁道", "原神"), tags.map { it.name })
        assertEquals(88L, tags[0].id)
        assertEquals("10万讨论", tags[0].description)
        assertFalse(tags[0].isActivity)
        assertEquals("10万讨论", tags[0].subtitle)
        assertEquals(9L, tags[1].id)
        assertEquals("", tags[1].subtitle)

        val index = parseEditorHashtags(json("""{"hashtag_list":[{"name":"#战地","id":3,"is_act_hashtag":0}]}"""))
        assertEquals("战地", index.single().name)
        assertEquals(3L, index.single().id)
        assertFalse(index.single().isActivity)
        assertEquals("活动", EditorHashtag(name = "活动话题", isActivity = true).subtitle)
        assertTrue(parseEditorHashtags(json("""{"hashtag_list":[]}""")).isEmpty())
        assertTrue(parseEditorHashtags(json("""{}""")).isEmpty())
    }

    @Test
    fun parseEditInfo_readsPublishSettingsFromOriginalInfoAndPlanTags() {
        val info = parseEditInfo(
            json(
                """
                {
                  "link": {
                    "link_id": 555,
                    "title": "转载测试",
                    "link_tag": 27,
                    "text": "[{\"type\":\"text\",\"text\":\"正文\"}]",
                    "topics": [{ "topic_id": 11, "name": "盒友杂谈" }],
                    "hashtags": [{ "name": "#原神" }, " 星穹铁道 ", "#原神", ""],
                    "original_info": { "original": 0, "intrasite_source_link_id": "123456" },
                    "original": 1,
                    "declaration": 2,
                    "source": " 某媒体 ",
                    "trans_in_site": 1,
                    "extra_declaration": "4",
                    "view_limit": 3,
                    "post_type": 2,
                    "plan_tags": [{ "key": "pic_plan_a" }],
                    "post_plan": "pic_plan_b",
                    "schedule_ts": 1767225600
                  }
                }
                """.trimIndent(),
            ),
        )
        assertEquals("转载测试", info.title)
        assertEquals(listOf(11L), info.topics.map { it.topicId })
        assertEquals(listOf("原神", "星穹铁道"), info.hashtags)
        // original_info.original 优先于平铺 original
        assertEquals(0, info.original)
        assertEquals(2, info.declaration)
        assertEquals("某媒体", info.source)
        assertTrue(info.transInSite)
        assertEquals("123456", info.intrasiteSourceLinkId)
        assertEquals(4, info.extraDeclaration)
        assertEquals(3, info.viewLimit)
        assertEquals(2, info.postType)
        // plan_tags[0].key 优先于 post_plan
        assertEquals("pic_plan_a", info.planKey)
        assertEquals(1767225600L, info.scheduleTs)
    }

    @Test
    fun parseEditInfo_fallsBackToFlatOriginalAndSanitizesInvalidSettings() {
        val info = parseEditInfo(
            json(
                """
                {
                  "original": 0,
                  "source": " 外部来源 ",
                  "trans_in_site": 0,
                  "intrasite_source_link_id": " 777 ",
                  "post_plan": "plan_x",
                  "view_limit": 9,
                  "post_type": 4,
                  "declaration": 7,
                  "extra_declaration": "",
                  "schedule_ts": -5,
                  "hashtags": ["#话题A", "话题B", "话题A"]
                }
                """.trimIndent(),
            ),
        )
        assertEquals(0, info.original)
        assertEquals("外部来源", info.source)
        assertFalse(info.transInSite)
        assertEquals("777", info.intrasiteSourceLinkId)
        assertEquals("plan_x", info.planKey)
        assertEquals(1, info.viewLimit)
        assertEquals(4, info.postType)
        assertEquals(2, info.declaration)
        assertNull(info.extraDeclaration)
        assertEquals(0L, info.scheduleTs)
        assertEquals(listOf("话题A", "话题B"), info.hashtags)
    }

    @Test
    fun parseEditInfo_defaultsAndNestedSourceFallback() {
        val empty = parseEditInfo(json("""{}"""))
        assertEquals("", empty.title)
        assertEquals("", empty.content)
        assertTrue(empty.images.isEmpty())
        assertTrue(empty.topics.isEmpty())
        assertTrue(empty.hashtags.isEmpty())
        assertEquals(27, empty.linkTag)
        assertEquals(1, empty.original)
        assertEquals(0, empty.declaration)
        assertEquals("", empty.source)
        assertFalse(empty.transInSite)
        assertEquals("", empty.intrasiteSourceLinkId)
        assertNull(empty.extraDeclaration)
        assertEquals(1, empty.viewLimit)
        assertEquals(1, empty.postType)
        assertEquals("", empty.planKey)
        assertEquals(0L, empty.scheduleTs)

        // original_info 缺站内 link id 时回退到 link 平铺字段
        val fallback = parseEditInfo(
            json("""{"original_info":{"original":0},"original":2,"intrasite_source_link_id":" 321 ","extra_declaration":"2"}"""),
        )
        assertEquals(0, fallback.original)
        assertEquals("321", fallback.intrasiteSourceLinkId)
        assertEquals(2, fallback.extraDeclaration)
        // 非法 original 值回退为原创
        assertEquals(1, parseEditInfo(json("""{"original":2}""")).original)
    }

    @Test
    fun parsePublishOptions_readsExtraDeclarationsPlansAndFlags() {
        val options = parsePublishOptions(
            json(
                """
                {
                  "extra_declaration_choice": [
                    { "key": 1, "name": "含AI生成内容" },
                    { "key": "2", "name": " 虚构演绎 " },
                    { "key": "x", "name": "非法键" },
                    { "key": 1, "name": "重复键" },
                    { "key": 3, "name": " " }
                  ],
                  "post_pic_link_plan": [
                    { "key": "plan_a", "name": "图文创作计划" },
                    { "plan_key": "plan_b", "title": "第二计划" },
                    { "id": 123, "name": "按 id 计划" },
                    "字符串计划",
                    { "key": "plan_a", "name": "重复计划" },
                    { "key": "", "name": "无键计划" },
                    { "key": "k3" }
                  ],
                  "post_plan_apply": 1,
                  "allow_schedule": "1"
                }
                """.trimIndent(),
            ),
        )
        assertEquals(
            listOf(1 to "含AI生成内容", 2 to "虚构演绎"),
            options.extraDeclarations.map { it.key to it.name },
        )
        assertEquals(
            listOf("plan_a" to "图文创作计划", "plan_b" to "第二计划", "123" to "按 id 计划", "字符串计划" to "字符串计划"),
            options.plans.map { it.key to it.name },
        )
        assertTrue(options.planApply)
        assertTrue(options.allowSchedule)
    }

    @Test
    fun parsePublishOptions_defaultsWhenAnonymousOrMissing() {
        val empty = parsePublishOptions(json("""{}"""))
        assertTrue(empty.extraDeclarations.isEmpty())
        assertTrue(empty.plans.isEmpty())
        assertFalse(empty.planApply)
        assertFalse(empty.allowSchedule)

        // 匿名接口只返回少量字段；post_article_plan 作为备选计划字段
        val anon = parsePublishOptions(
            json("""{"post_article_alert":"提示","post_article_plan":[{"key":"article_plan","name":"文章计划"}],"post_plan_apply":0,"allow_schedule":0}"""),
        )
        assertEquals(listOf("article_plan" to "文章计划"), anon.plans.map { it.key to it.name })
        assertFalse(anon.planApply)
        assertFalse(anon.allowSchedule)
    }

    @Test
    fun parseDrafts_readsItemsAndDisplayFields() {
        val page = parseDrafts(
            json(
                """
                {
                  "links": [
                    { "linkid": 111, "has_video": 0, "link_tag": 27, "title": "<b>草稿一</b>", "description": "摘要一", "thumbs": ["//cdn.max-c.com/a.jpg"], "modify_at": 1767225600 },
                    { "link_id": 222, "link_tag": 26, "title": "", "description": "<p>只有摘要</p>", "imgs": [{"url": "https://cdn.max-c.com/b.jpg"}], "create_at": 1700000000 },
                    { "linkid": 333, "has_video": 1, "link_tag": 1, "title": "视频草稿", "create_at": 1700000001 },
                    { "linkid": 444, "link_tag": 0, "title": "文章草稿" },
                    { "linkid": 555, "link_tag": 28 },
                    { "linkid": 0, "link_id": 0, "title": "无 ID 应跳过" }
                  ],
                  "total_page": 2
                }
                """.trimIndent(),
            ),
            offset = 0,
            limit = 40,
        )
        assertEquals(listOf(111L, 222L, 333L, 444L, 555L), page.drafts.map { it.linkId })
        assertTrue(page.hasMore)

        val imageText = page.drafts[0]
        assertEquals("草稿一", imageText.title)
        assertEquals("摘要一", imageText.description)
        assertEquals("草稿一", imageText.displayTitle)
        assertEquals(listOf("https://cdn.max-c.com/a.jpg"), imageText.thumbs)
        assertEquals(27, imageText.linkTag)
        assertFalse(imageText.hasVideo)
        assertTrue(imageText.isImageText)
        assertEquals(1767225600L, imageText.modifyAt)

        val summaryOnly = page.drafts[1]
        assertEquals(222L, summaryOnly.linkId)
        assertEquals("", summaryOnly.title)
        assertEquals("只有摘要", summaryOnly.description)
        assertEquals("只有摘要", summaryOnly.displayTitle)
        assertEquals(listOf("https://cdn.max-c.com/b.jpg"), summaryOnly.thumbs)
        assertEquals(1700000000L, summaryOnly.modifyAt)
        assertTrue(summaryOnly.isImageText)

        val video = page.drafts[2]
        assertTrue(video.hasVideo)
        assertTrue(video.isImageText)
        assertEquals("视频草稿", video.displayTitle)
        assertEquals(1700000001L, video.modifyAt)

        val article = page.drafts[3]
        assertEquals(0, article.linkTag)
        assertFalse(article.hasVideo)
        assertFalse(article.isImageText)
        assertEquals(0L, article.modifyAt)

        val blank = page.drafts[4]
        assertEquals("未填写内容", blank.displayTitle)
        assertTrue(blank.isImageText)
    }

    @Test
    fun parseDrafts_paginationUsesTotalPageAndFallsBackToFlags() {
        val raw = json("""{"links":[{"linkid":1},{"linkid":2}],"total_page":3}""")
        assertTrue(parseDrafts(raw, offset = 0, limit = 2).hasMore)
        assertTrue(parseDrafts(raw, offset = 40, limit = 40).hasMore)
        assertFalse(parseDrafts(raw, offset = 80, limit = 40).hasMore)
        // 空页即使 total_page 仍有剩余也停止翻页
        assertFalse(parseDrafts(json("""{"links":[],"total_page":3}"""), offset = 0, limit = 40).hasMore)
        // total_page 缺失时兼容 has_more / no_more / 满页兜底
        assertTrue(parseDrafts(json("""{"links":[{"linkid":1}],"has_more":1}"""), limit = 40).hasMore)
        assertFalse(parseDrafts(json("""{"links":[{"linkid":1}],"has_more":0}"""), limit = 40).hasMore)
        assertTrue(parseDrafts(json("""{"links":[{"linkid":1}],"no_more":0}"""), limit = 40).hasMore)
        assertFalse(parseDrafts(json("""{"links":[{"linkid":1}],"no_more":1}"""), limit = 40).hasMore)
        assertFalse(parseDrafts(json("""{"links":[],"no_more":0}"""), limit = 40).hasMore)
        assertTrue(parseDrafts(json("""{"links":[{"linkid":1}]}"""), limit = 1).hasMore)
        assertFalse(parseDrafts(json("""{"links":[{"linkid":1}]}"""), limit = 40).hasMore)
    }

    @Test
    fun parseDrafts_acceptsContainerVariants() {
        assertEquals(listOf(9L), parseDrafts(json("""{"list":[{"link_id":9}]}""")).drafts.map { it.linkId })
        assertEquals(listOf(10L), parseDrafts(json("""{"drafts":[{"linkid":10}]}""")).drafts.map { it.linkId })
        assertTrue(parseDrafts(json("""{}""")).drafts.isEmpty())
        assertTrue(parseDrafts(json("""{"links":null}""")).drafts.isEmpty())
    }
}
