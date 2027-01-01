package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 关注列表 / 用户动态解析回归测试。
 * 结构依据 api.xiaoheihe.cn 实测返回：
 * - /bbs/app/profile/following/list：数据直接在顶层（follow_list / follow_cnt），没有 result 包装；
 * - /bbs/app/profile/events：result.moments[] 自带嵌套 user，result.user 仅有 post_article_count。
 */
class XhhParsersTest {

    private fun json(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    @Test
    fun parseFollowing_readsTopLevelWithoutResultWrapper() {
        val root = json(
            """
            {
              "status": "ok",
              "msg": "",
              "follow_cnt": { "follow_num": 223 },
              "follow_list": [
                {
                  "userid": "19162052",
                  "username": "君遥",
                  "avatar": "https://imgheybox1.max-c.com/avatar/1.jpeg",
                  "follow_at": 1720000000,
                  "last_event_at": 1791603958,
                  "level_info": { "level": 25, "status": 1 }
                },
                {
                  "userid": "59506913",
                  "username": "第二位",
                  "avartar": "https://imgheybox1.max-c.com/avatar/2.jpeg",
                  "follow_at": 0,
                  "last_event_at": 0,
                  "level_info": { "level": 12 }
                }
              ]
            }
            """.trimIndent(),
        )

        val result = parseFollowing(root)

        assertEquals(223, result.followNum)
        assertEquals(2, result.users.size)
        val first = result.users[0]
        assertEquals("19162052", first.user.userId)
        assertEquals("君遥", first.user.username)
        assertEquals("https://imgheybox1.max-c.com/avatar/1.jpeg", first.user.avatar)
        assertEquals(25, first.user.level)
        assertEquals(1791603958L, first.lastEventAt)
        assertEquals(1720000000L, first.followAt)
        val second = result.users[1]
        assertEquals("https://imgheybox1.max-c.com/avatar/2.jpeg", second.user.avatar)
    }

    @Test
    fun parseFollowing_fallsBackToSizeAndSkipsBlankUsers() {
        val root = json(
            """
            {
              "status": "ok",
              "follow_list": [
                { "userid": "1", "username": "甲" },
                { "userid": "", "username": "" },
                { "userid": "2", "username": "乙" }
              ]
            }
            """.trimIndent(),
        )

        val result = parseFollowing(root)

        assertEquals(2, result.users.size)
        assertEquals(2, result.followNum)
    }

    @Test
    fun parseFollowing_handlesMissingList() {
        val result = parseFollowing(json("""{"status":"failed","msg":"错误"}"""))
        assertTrue(result.users.isEmpty())
        assertEquals(0, result.followNum)
    }

    @Test
    fun parseUserEvents_usesNestedMomentUserAndLastval() {
        val root = json(
            """
            {
              "status": "ok",
              "result": {
                "lastval": "1796838342.447",
                "user": { "post_article_count": 3 },
                "moments": [
                  {
                    "linkid": 201432289,
                    "userid": "19162052",
                    "title": "标题一",
                    "description": "描述",
                    "create_at": 1791603958,
                    "comment_num": 12,
                    "link_award_num": 5,
                    "link_tag": 0,
                    "imgs": ["https://cdn.max-c.com/a.jpg"],
                    "user": {
                      "userid": "19162052",
                      "username": "君遥",
                      "avatar": "https://imgheybox1.max-c.com/avatar/1.jpeg",
                      "level_info": { "level": 25 }
                    }
                  },
                  {
                    "linkid": 201432290,
                    "userid": "19162052",
                    "title": "标题二",
                    "create_at": 1791603000,
                    "user": {
                      "userid": "19162052",
                      "username": "君遥",
                      "avartar": "https://imgheybox1.max-c.com/avatar/2.jpeg",
                      "level_info": { "level": 25 }
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val page = parseUserEvents(root.obj("result")!!)

        assertEquals("1796838342.447", page.lastval)
        assertEquals(2, page.links.size)
        val first = page.links[0]
        assertEquals(201432289L, first.linkId)
        assertEquals("标题一", first.title)
        assertEquals("君遥", first.user.username)
        assertEquals("19162052", first.user.userId)
        assertEquals("https://imgheybox1.max-c.com/avatar/1.jpeg", first.user.avatar)
        assertEquals(25, first.user.level)
        assertEquals(12, first.commentNum)
        assertEquals(5, first.awardNum)
        assertEquals(1791603958L, first.createAt)
        assertEquals("", first.timeDesc)
        assertEquals(1, first.imgs.size)
        // 第二条只给了拼写错误的 avartar 字段，也应当被读取
        assertEquals("https://imgheybox1.max-c.com/avatar/2.jpeg", page.links[1].user.avatar)
    }

    @Test
    fun parseUserEvents_ownerFallbackIsBlankWhenOnlyPostArticleCount() {
        val root = json(
            """
            {
              "status": "ok",
              "result": {
                "lastval": "1796838342.447",
                "user": { "post_article_count": 3 },
                "moments": [
                  { "linkid": 1, "title": "无作者信息", "create_at": 1791603000 }
                ]
              }
            }
            """.trimIndent(),
        )

        val page = parseUserEvents(root.obj("result")!!)

        assertEquals(1, page.links.size)
        // result.user 不含资料，缺 user 时兜底仍是空白，由 FollowingPage 用关注列表补齐
        assertEquals("", page.links[0].user.userId)
        assertEquals("", page.links[0].user.username)
    }

    @Test
    fun parseUserEvents_keepsStringAndNumberIds() {
        val root = json(
            """
            {
              "result": {
                "lastval": "",
                "moments": [
                  { "linkid": "10086", "title": "字符串 id", "user": { "userid": 42, "username": 7 } },
                  { "linkid": 0, "title": "无效条目" }
                ]
              }
            }
            """.trimIndent(),
        )

        val page = parseUserEvents(root.obj("result")!!)

        assertEquals(1, page.links.size)
        assertEquals(10086L, page.links[0].linkId)
        assertEquals("42", page.links[0].user.userId)
    }

    @Test
    fun parseFavFolders_readsFoldersAndFiltersInvalid() {
        val result = json(
            """
            {
              "folders": [
                { "id": 100, "name": "默认收藏夹", "count": 12 },
                { "folder_id": "200", "folder_name": "游戏攻略", "link_num": 3 },
                { "id": 0, "name": "" }
              ]
            }
            """.trimIndent(),
        )

        val folders = parseFavFolders(result)

        assertEquals(2, folders.size)
        assertEquals(FavFolder("100", "默认收藏夹", 12), folders[0])
        assertEquals(FavFolder("200", "游戏攻略", 3), folders[1])
    }

    @Test
    fun parseFavFolders_supportsFolderListAndEmpty() {
        assertEquals(1, parseFavFolders(json("""{"folder_list":[{"folder_id":"1","name":"A"}]}""")).size)
        assertTrue(parseFavFolders(json("""{"list":[]}""")).isEmpty())
        assertTrue(parseFavFolders(json("""{}""")).isEmpty())
    }

    @Test
    fun parseFavLinks_readsNestedLinkObject() {
        // 开源实现记录：收藏列表条目为 { link: {...}, ... }，直接 parseLink(item) 会得到 linkId=0 被过滤
        val result = json(
            """
            {
              "links": [
                {
                  "link": {
                    "linkid": 201432289,
                    "title": "收藏的帖子",
                    "description": "摘要",
                    "create_at": 1791603958,
                    "link_tag": 27,
                    "imgs": ["https://cdn.max-c.com/a.jpg"],
                    "user": { "userid": "19162052", "username": "君遥", "level_info": { "level": 25 } }
                  }
                },
                { "linkid": 201432290, "title": "扁平结构", "user": { "userid": "2", "username": "乙" } },
                { "link": { "linkid": 0 } }
              ],
              "no_more": true
            }
            """.trimIndent(),
        )

        val page = parseFavLinks(result)

        assertTrue(page.noMore)
        assertEquals(2, page.links.size)
        assertEquals(201432289L, page.links[0].linkId)
        assertEquals("收藏的帖子", page.links[0].title)
        assertEquals("君遥", page.links[0].user.username)
        assertEquals("https://cdn.max-c.com/a.jpg", page.links[0].imgs.single())
        assertEquals(201432290L, page.links[1].linkId)
    }

    @Test
    fun parseFavLinks_acceptsContainerVariantsAndHasMoreFlag() {
        val nested = json(
            """
            {
              "link_infos": [
                { "link": { "link_id": "33", "title": "下划线 id" }, "user": { "userid": "9", "username": "外层用户" } }
              ],
              "has_more": 0
            }
            """.trimIndent(),
        )
        val page = parseFavLinks(nested)
        assertEquals(33L, page.links.single().linkId)
        assertEquals("外层用户", page.links.single().user.username)
        assertTrue(page.noMore)

        val items = json("""{"items":[{"linkId":44,"title":"驼峰 id"}],"has_more":1}""")
        val page2 = parseFavLinks(items)
        assertEquals(44L, page2.links.single().linkId)
        assertTrue(!page2.noMore)

        val empty = parseFavLinks(json("""{}"""))
        assertTrue(empty.links.isEmpty())
        assertTrue(!empty.noMore)
    }

    @Test
    fun parseEditorTopics_readsSearchAndIndex() {
        val search = json(
            """
            {
              "search_result": [
                { "topic_id": 1001, "name": "盒友杂谈", "pic_url": "//cdn.max-c.com/t.png" },
                { "topic": { "topic_id": "1002", "name": "数码硬件" } },
                { "topic_id": 0, "name": "无效" }
              ]
            }
            """.trimIndent(),
        )
        val topics = parseEditorTopics(search)
        assertEquals(2, topics.size)
        assertEquals(1001L, topics[0].topicId)
        assertEquals("https://cdn.max-c.com/t.png", topics[0].picUrl)
        assertEquals(1002L, topics[1].topicId)

        val index = parseEditorTopics(json("""{"topic_list":[{"topic_id":5,"name":"汽车"}]}"""))
        assertEquals(5L, index.single().topicId)
        assertTrue(parseEditorTopics(json("""{}""")).isEmpty())
    }

    @Test
    fun buildLinkPostForm_matchesWebPublishFields() {
        val form = buildLinkPostForm(
            title = "标题",
            content = "正文内容",
            images = listOf(UploadedImage("https://img.example.com/a.png", 800, 600)),
            topicIds = listOf(11L, 22L),
        )
        assertEquals("27", form["link_tag"])
        assertEquals("标题", form["title"])
        assertEquals("正文内容", form["desc"])
        assertEquals("4", form["words_count"])
        assertEquals("11,22", form["topic_ids"])
        assertEquals("[]", form["hashtags"])
        assertEquals("1", form["post_type"])
        val text = Json.parseToJsonElement(form["text"]!!).toString()
        assertTrue(text.contains("\"type\":\"text\""))
        assertTrue(text.contains("\"type\":\"img\""))
        assertTrue(text.contains("\"url\":\"https://img.example.com/a.png\""))
        assertTrue(text.contains("\"width\":800"))
        assertTrue(text.contains("\"height\":600"))
        assertTrue(!form.containsKey("edit"))
        assertTrue(!form.containsKey("link_id"))
    }

    @Test
    fun buildLinkPostForm_editModeAppendsEditAndLinkId() {
        val form = buildLinkPostForm(
            title = "新标题",
            content = "新正文",
            images = emptyList(),
            topicIds = listOf(7L),
            editLinkId = 998877L,
        )
        assertEquals("1", form["edit"])
        assertEquals("998877", form["link_id"])
        assertEquals("27", form["link_tag"])
        assertEquals("新标题", form["title"])
    }

    @Test
    fun parseHotTopics_sortsByRawHotValueAndSkipsInvalid() {
        val result = json(
            """
            {
              "latest_hot_topics": {
                "name": "热门",
                "children": [
                  { "topic_id": 1, "name": "冷门", "hot": { "raw_hot_value": 100, "desc": "100", "level": 1 }, "small_pic_url": "//cdn.max-c.com/1.png" },
                  { "topic_id": 2, "name": "爆款", "hot": { "raw_hot_value": 900, "desc": "900", "level": 3 } },
                  { "topic_id": 3, "name": "无热度" },
                  { "topic_id": 2, "name": "重复" },
                  { "topic_id": 0, "name": "无效" }
                ]
              }
            }
            """.trimIndent(),
        )
        val topics = parseHotTopics(result)
        assertEquals(listOf("爆款", "冷门", "无热度"), topics.map { it.topic.name })
        assertEquals(900L, topics[0].hotValue)
        assertEquals(3, topics[0].level)
        assertEquals(0L, topics[2].hotValue)
        assertEquals("https://cdn.max-c.com/1.png", topics[1].topic.picUrl)
        assertTrue(parseHotTopics(json("""{}""")).isEmpty())
    }

    @Test
    fun parseSubComments_readsListAndFlags() {
        val result = json(
            """
            {
              "comments": [
                { "commentid": 11, "text": "第一条回复", "up": 9, "is_support": 1, "user": { "userid": "5", "username": "甲" }, "replyuser": { "username": "楼主" }, "create_at": 1720000100 },
                { "comment_id": "12", "text": "第二条回复", "user": { "userid": "6", "username": "乙" } },
                { "commentid": 0, "text": "无效" }
              ],
              "has_more": 1,
              "lastval": "12"
            }
            """.trimIndent(),
        )
        val page = parseSubComments(result)
        assertTrue(page.hasMore)
        assertEquals("12", page.lastval)
        assertEquals(listOf(11L, 12L), page.comments.map { it.id })
        assertEquals("楼主", page.comments[0].replyToName)
        assertTrue(page.comments[0].supported)
        assertEquals(9, page.comments[0].up)

        // 失败响应 result 为空对象时返回空页
        val empty = parseSubComments(json("""{}"""))
        assertTrue(empty.comments.isEmpty())
        assertTrue(!empty.hasMore)
        assertEquals("", empty.lastval)
    }

    @Test
    fun parseMessagePage_readsReplyAndFollowMessages() {
        val result = json(
            """
            {
              "messages": [
                {
                  "message_id": "m1",
                  "timestamp": 1720000200,
                  "message_type": 3,
                  "list_type": 0,
                  "user_a": { "userid": "21", "username": "回复者", "avartar": "//cdn.max-c.com/a.png" },
                  "user_b": { "username": "我" },
                  "comment_a_text": "回复<b>内容</b>",
                  "comment_b_text": "原评论",
                  "link_title": "帖子标题",
                  "link_desc": "帖子摘要",
                  "link_img": "//cdn.max-c.com/cover.png",
                  "linkid": "123456",
                  "root_comment_id": 88,
                  "comment_id": 99
                },
                { "message_id": "m2", "text": "关注了你", "timestamp": 1720000300, "message_type": 4, "user_a": { "userid": "22", "username": "新粉丝" } }
              ],
              "has_more": false
            }
            """.trimIndent(),
        )
        val page = parseMessagePage(result, limit = 20)
        assertTrue(!page.hasMore)
        assertEquals(2, page.messages.size)
        val first = page.messages[0]
        assertEquals("m1", first.messageId)
        assertEquals("回复者", first.user.username)
        assertEquals("https://cdn.max-c.com/a.png", first.user.avatar)
        assertEquals("我", first.targetName)
        assertEquals("回复内容", first.text)
        assertEquals("原评论", first.quote)
        assertEquals(123456L, first.linkId)
        assertEquals("帖子标题", first.linkTitle)
        assertEquals("https://cdn.max-c.com/cover.png", first.linkImg)
        assertEquals(88L, first.rootCommentId)
        assertEquals(99L, first.commentId)
        assertEquals(1720000200L, first.timestamp)
        val second = page.messages[1]
        assertEquals("关注了你", second.text)
        assertEquals("新粉丝", second.user.username)

        // 没有显式 has_more 字段时，按本页条数是否达到 limit 判断
        val full = json("""{"messages":[{"id":"a"},{"id":"b"}]}""")
        assertTrue(parseMessagePage(full, limit = 2).hasMore)
        assertTrue(!parseMessagePage(full, limit = 5).hasMore)
    }

    @Test
    fun parseEditInfo_readsJsonSegmentsAndTopics() {
        val result = json(
            """
            {
              "link": {
                "link_id": 555,
                "title": "编辑测试",
                "link_tag": 27,
                "text": "[{\"type\":\"text\",\"text\":\"第一段\"},{\"type\":\"img\",\"url\":\"//cdn.max-c.com/1.png\",\"width\":800,\"height\":600},{\"type\":\"text\",\"text\":\"第二段\"}]",
                "topics": [{ "topic_id": 11, "name": "盒友杂谈" }, { "topic_id": 12, "name": "数码" }]
              }
            }
            """.trimIndent(),
        )
        val info = parseEditInfo(result)
        assertEquals("编辑测试", info.title)
        assertEquals("第一段\n\n第二段", info.content)
        val img = info.images.single()
        assertEquals("https://cdn.max-c.com/1.png", img.url)
        assertEquals(800, img.width)
        assertEquals(600, img.height)
        assertEquals(listOf(11L, 12L), info.topics.map { it.topicId })
        assertEquals(27, info.linkTag)

        // HTML 正文 + imgs 字段兜底
        val html = json(
            """
            {
              "title": "HTML 标题",
              "text": "<p>你好</p><p><img data-original=\"https://cdn.max-c.com/2.png\"></p>",
              "imgs": ["https://cdn.max-c.com/3.png"]
            }
            """.trimIndent(),
        )
        val info2 = parseEditInfo(html)
        assertEquals("HTML 标题", info2.title)
        assertTrue(info2.content.contains("你好"))
        assertEquals("https://cdn.max-c.com/2.png", info2.images.single().url)
        assertEquals(27, info2.linkTag)
    }

    @Test
    fun parsePostBody_extractsLazyLoadInlineImage() {
        val body = parsePostBody("""[{"type":"text","text":"<p>看图</p><img data-original=\"//cdn.max-c.com/lazy.png\" src=\"\">"}]""")
        assertEquals("看图", body?.paragraphs?.single())
        assertEquals("https://cdn.max-c.com/lazy.png", body?.images?.single())
    }

    @Test
    fun parsePostBody_keepsInlineImagesInOrderWithCaptions() {
        val raw = """[{"type":"html","text":"<p>开头文字</p><p><img src=\"/loading.gif\" data-original=\"//cdn.max-c.com/a.png\" data-description=\"图一说明\" data-width=\"800\" data-height=\"600\"></p><p>中间文字</p><p><img data-src=\"https://cdn.max-c.com/b.jpg\" alt=\"图二说明\"></p><p><img src=\"https://cdn.max-c.com/c.png\" alt=\"图片\"></p><p>结尾文字</p>"}]"""
        val body = parsePostBody(raw)
        val blocks = body?.blocks.orEmpty()
        assertEquals(
            listOf(
                PostBlock.Paragraph("开头文字"),
                PostBlock.Image("https://cdn.max-c.com/a.png", "图一说明", 800, 600),
                PostBlock.Paragraph("中间文字"),
                PostBlock.Image("https://cdn.max-c.com/b.jpg", "图二说明"),
                PostBlock.Image("https://cdn.max-c.com/c.png"),
                PostBlock.Paragraph("结尾文字"),
            ),
            blocks,
        )
        // 图片说明不混入正文段落（分享摘要 / 编辑回填用）
        assertEquals(listOf("开头文字", "中间文字", "结尾文字"), body?.paragraphs)
        assertEquals(
            listOf("https://cdn.max-c.com/a.png", "https://cdn.max-c.com/b.jpg", "https://cdn.max-c.com/c.png"),
            body?.images,
        )
    }

    @Test
    fun parsePostBody_dedupesDuplicateImageBlocksWithInlineImages() {
        val raw = """[{"type":"html","text":"<p>正文</p><img data-original=\"//cdn.max-c.com/a.png\" data-description=\"说明\">"},{"type":"img","url":"//cdn.max-c.com/a.png"}]"""
        val body = parsePostBody(raw)
        assertEquals(
            listOf(
                PostBlock.Paragraph("正文"),
                PostBlock.Image("https://cdn.max-c.com/a.png", "说明"),
            ),
            body?.blocks,
        )
        assertEquals(listOf("https://cdn.max-c.com/a.png"), body?.images)
        assertEquals(listOf("正文"), body?.paragraphs)
    }

    @Test
    fun parsePostBody_parsesGameCardJsonBlock() {
        val raw = """[{"type":"game_card","appid":730,"game_type":"pc","name":"反恐精英 2"},{"type":"text","text":"<p>正文</p>"}]"""
        val body = parsePostBody(raw)
        assertEquals(
            listOf(
                PostBlock.GameCard(730L, "pc", "反恐精英 2", ""),
                PostBlock.Paragraph("正文"),
            ),
            body?.blocks,
        )
        // 游戏卡片名称不混入正文纯文字段落
        assertEquals(listOf("正文"), body?.paragraphs)
        assertTrue(body?.images.isNullOrEmpty())
    }

    @Test
    fun parsePostBody_parsesHtmlGameCardImage() {
        val raw = """[{"type":"html","text":"<p>推荐</p><img data-type=\"game_card\" data-gameid=\"1091500\" data-name=\"赛博朋克 2077\" src=\"//cdn.max-c.com/game.png\"><p>结尾</p>"}]"""
        val body = parsePostBody(raw)
        assertEquals(
            listOf(
                PostBlock.Paragraph("推荐"),
                PostBlock.GameCard(appId = 1091500L, gameType = "pc", name = "赛博朋克 2077", image = ""),
                PostBlock.Paragraph("结尾"),
            ),
            body?.blocks,
        )
        // 游戏卡片不当作普通图片收进图集
        assertTrue(body?.images.isNullOrEmpty())
        assertEquals(listOf("推荐", "结尾"), body?.paragraphs)
    }

    @Test
    fun parsePostBody_distinguishesMentionGameFromNormalImage() {
        val mention = parsePostBody("""<p>看</p><img class="mention-game" data-appid="12345" alt="某游戏" src="//cdn.max-c.com/c.png">""")
        assertEquals(
            listOf(PostBlock.Paragraph("看"), PostBlock.GameCard(12345L, "pc", "", "")),
            mention?.blocks,
        )

        val normal = parsePostBody("""<p>看</p><img class="normal" src="//cdn.max-c.com/a.png">""")
        assertEquals(
            listOf<PostBlock>(PostBlock.Paragraph("看"), PostBlock.Image("https://cdn.max-c.com/a.png")),
            normal?.blocks,
        )
        assertEquals(listOf("https://cdn.max-c.com/a.png"), normal?.images)
    }

    @Test
    fun parsePostBody_parsesHtmlBlockFromArticle() {
        // 实测文章（link_tag=11）的 text：单个 type=html 的块，HTML 里带 Unicode 转义（\u003c 等）
        val raw = "[{\"text\":\"\\u003cblockquote\\u003e\\u003cp\\u003e首先看下一年有多少送礼的日子\\u003c/p\\u003e\\u003c/blockquote\\u003e" +
            "\\u003ch3\\u003e\\u003c/h3\\u003e\\u003ch3\\u003e下面是清单（个人向）\\u003c/h3\\u003e\\u003cp\\u003e1、sk2神仙水套装\\u003c/p\\u003e" +
            "\\u003cp\\u003e\\u003c/p\\u003e\\u003cp\\u003e\\u003cb\\u003e一定要鲜花+礼物相搭配！\\u003c/b\\u003e\\u003c/p\\u003e\",\"type\":\"html\"}]"
        val body = parsePostBody(raw)
        val blocks = body?.blocks.orEmpty()
        assertEquals(4, blocks.size)
        assertEquals(PostBlock.Quote("首先看下一年有多少送礼的日子"), blocks[0])
        assertEquals(PostBlock.Heading("下面是清单（个人向）", 3), blocks[1])
        assertEquals(PostBlock.Paragraph("1、sk2神仙水套装"), blocks[2])
        assertEquals(PostBlock.Paragraph("一定要鲜花+礼物相搭配！", bold = true), blocks[3])
        assertEquals(listOf("首先看下一年有多少送礼的日子", "下面是清单（个人向）", "1、sk2神仙水套装", "一定要鲜花+礼物相搭配！"), body?.paragraphs)
    }

    @Test
    fun parsePostBody_decodesDoubleEscapedHtml() {
        // 二次转义：块文本里仍是字面量 \u003c，需要先还原再按 HTML 解析
        val raw = "[{\"text\":\"\\\\u003cblockquote\\\\u003e\\\\u003cp\\\\u003e引用\\\\u003c/p\\\\u003e\\\\u003c/blockquote\\\\u003e\",\"type\":\"html\"}]"
        val body = parsePostBody(raw)
        assertEquals(listOf<PostBlock>(PostBlock.Quote("引用")), body?.blocks)
    }

    @Test
    fun parsePostBody_parsesListsAndBlocksWithoutType() {
        val raw = """[{"text":"<h3>标题</h3><ol><li><p>第一条</p></li><li><p>第二条</p></li></ol><ul><li>要点</li></ul>"},{"type":"img","url":"//cdn.max-c.com/a.png"}]"""
        val body = parsePostBody(raw)
        assertEquals(
            listOf(
                PostBlock.Heading("标题", 3),
                PostBlock.Paragraph("1、第一条"),
                PostBlock.Paragraph("2、第二条"),
                PostBlock.Paragraph("• 要点"),
            ),
            body?.blocks,
        )
        assertEquals("https://cdn.max-c.com/a.png", body?.images?.single())
    }

    @Test
    fun parsePostBody_handlesPlainHtmlAndNonJsonBracketText() {
        val html = parsePostBody("<blockquote><p>引用</p></blockquote><p>正文</p>")
        assertEquals(listOf<PostBlock>(PostBlock.Quote("引用"), PostBlock.Paragraph("正文")), html?.blocks)

        // 以 [ 开头但不是 JSON 的普通文本不能丢
        val text = parsePostBody("[活动] 大家好")
        assertEquals(listOf<PostBlock>(PostBlock.Paragraph("[活动] 大家好")), text?.blocks)
    }

    @Test
    fun parseSearchWelcome_readsListsAndHotWords() {
        val result = json(
            """
            {
              "ads_banner": [],
              "default_q": "热搜一",
              "Lists": [
                { "head_text": "", "items": [{ "text": "热搜一" }, { "text": "热搜二" }, { "text": "热搜一" }] },
                { "head_text": "热门游戏", "items": [{ "text": "黑神话悟空" }, { "text": "" }] }
              ]
            }
            """.trimIndent(),
        )
        val welcome = parseSearchWelcome(result)
        assertEquals("热搜一", welcome.defaultQuery)
        assertEquals(listOf("热搜一", "热搜二"), welcome.hotWords)
        assertEquals(2, welcome.lists.size)
        assertEquals("", welcome.lists[0].title)
        assertEquals("热门游戏", welcome.lists[1].title)
        assertEquals(listOf("黑神话悟空"), welcome.lists[1].items)

        val empty = parseSearchWelcome(json("""{}"""))
        assertTrue(empty.hotWords.isEmpty())
        assertTrue(empty.lists.isEmpty())
    }

    @Test
    fun parseSearchSuggestions_readsTextAndDeduplicates() {
        val result = json(
            """
            {
              "suggestions": [
                { "type": "text", "text": "黑神话悟空", "desc": "" },
                { "type": "text", "text": "黑神话钟馗", "desc": "" },
                { "type": "text", "text": "黑神话悟空", "desc": "" },
                { "type": "text", "text": "", "desc": "黑神话存档" }
              ]
            }
            """.trimIndent(),
        )
        assertEquals(listOf("黑神话悟空", "黑神话钟馗", "黑神话存档"), parseSearchSuggestions(result))
        assertTrue(parseSearchSuggestions(json("""{}""")).isEmpty())
    }

    @Test
    fun parseSearchWelcome_readsFoundItemsWithImagesTagsAndColors() {
        val result = json(
            """
            {
              "default_q": ["双人成行"],
              "Lists": [
                {
                  "head_text": "",
                  "tab_type": "fusion",
                  "is_hot": true,
                  "items": [
                    {
                      "text": "纪念碑谷3",
                      "image": { "style": 0, "image": "http://img.example/a.jpg" },
                      "index_color": { "start_color": "#52B7FF", "end_color": "#1A91FE" }
                    },
                    {
                      "text": "胡闹厨房",
                      "image": { "style": 0, "image": "{\"light\":\"https://img.example/light.jpg\",\"dark\":\"https://img.example/dark.jpg\"}" },
                      "right_tag": { "text": "史低", "background_color": { "start_color": "#FA6EFF", "end_color": "#CB33FF" } },
                      "index_color": { "start_color": "#52B7BE", "end_color": "#1A91FE" }
                    },
                    { "text": "纪念碑谷3", "image": { "style": 0, "image": "https://img.example/dup.jpg" } },
                    { "text": "  " }
                  ]
                },
                {
                  "head_text": "小程序",
                  "tab_type": "miniapp",
                  "items": [
                    {
                      "text": "小黑盒抽奖",
                      "desc": "每日抽奖",
                      "image": { "style": 1, "image": "https://img.example/icon.png" },
                      "report": { "type": "miniapp", "id": 123 }
                    }
                  ]
                },
                { "head_text": "空分组", "items": [] }
              ]
            }
            """.trimIndent(),
        )
        val welcome = parseSearchWelcome(result)
        assertEquals("双人成行", welcome.defaultQuery)
        // 空分组被丢弃，只剩两个有效分组
        assertEquals(2, welcome.lists.size)

        val hot = welcome.lists[0]
        assertTrue(hot.isHot)
        assertEquals("fusion", hot.tabType)
        assertEquals("", hot.title)
        // 去重后保留首条，hotWords 仍为纯文字列表
        assertEquals(listOf("纪念碑谷3", "胡闹厨房"), hot.items)
        assertEquals(listOf("双人成行", "纪念碑谷3", "胡闹厨房"), welcome.hotWords)

        val first = hot.foundItems[0]
        // http 图片地址会被规整为 https
        assertEquals("https://img.example/a.jpg", first.image)
        assertEquals("", first.imageDark)
        assertEquals("#52B7FF", first.indexStartColor)
        assertEquals("#1A91FE", first.indexEndColor)
        assertEquals("", first.tag)

        val second = hot.foundItems[1]
        // JSON 字符串形式的图片拆成浅色 / 深色两张
        assertEquals("https://img.example/light.jpg", second.image)
        assertEquals("https://img.example/dark.jpg", second.imageDark)
        assertEquals("史低", second.tag)
        assertEquals("#FA6EFF", second.tagStartColor)
        assertEquals("#CB33FF", second.tagEndColor)
        assertEquals("#52B7BE", second.indexStartColor)

        val mini = welcome.lists[1]
        assertEquals("小程序", mini.title)
        assertEquals("miniapp", mini.tabType)
        assertTrue(!mini.isHot)
        val app = mini.foundItems[0]
        assertTrue(app.icon)
        assertEquals("每日抽奖", app.desc)
        assertEquals("miniapp", app.reportType)
        assertEquals(123L, app.reportId)
    }

    @Test
    fun parseSearchFoundWords_readsNameIconAndType() {
        val result = json(
            """
            {
              "search_found": {
                "name": "搜索发现",
                "list": [
                  { "name": "胡闹飞机", "icon_url": "", "report_extra": { "welcome_page_item_type": "search_word" } },
                  { "name": "黑盒工具箱", "icon_url": "http://img.example/tool.png", "report_extra": { "welcome_page_item_type": "tool" } },
                  { "name": "胡闹飞机" },
                  { "name": "" }
                ]
              }
            }
            """.trimIndent(),
        )
        val words = parseSearchFoundWords(result)
        assertEquals(listOf("胡闹飞机", "黑盒工具箱"), words.map { it.name })
        assertEquals("search_word", words[0].itemType)
        assertEquals("", words[0].iconUrl)
        assertEquals("https://img.example/tool.png", words[1].iconUrl)
        assertEquals("tool", words[1].itemType)
        // 旧接口（纯文字列表）与空数据容错
        assertEquals(
            listOf("胡闹飞机"),
            parseSearchFound(json("""{"search_found":{"list":[{"name":"胡闹飞机"}]}}""")),
        )
        assertTrue(parseSearchFoundWords(json("""{}""")).isEmpty())
        assertTrue(parseSearchFoundWords(json("""{"search_found":{"list":[]}}""")).isEmpty())
    }

    @Test
    fun parseFavTotalCount_prefersTopLevelAndIgnoresMissing() {
        assertEquals(25, parseFavTotalCount(json("""{"total": 25, "folders": []}""")))
        assertEquals(7, parseFavTotalCount(json("""{"fav_num": "7"}""")))
        assertNull(parseFavTotalCount(json("""{"status": "ok"}""")))
        assertNull(parseFavTotalCount(json("""{"total": -1}""")))
    }

    @Test
    fun sumFavFolderCounts_skipsAllPseudoFolderAndNegatives() {
        val folders = listOf(
            FavFolder("all", "全部", 100),
            FavFolder("1", "游戏", 3),
            FavFolder("2", "动漫", -2),
            FavFolder("3", "默认收藏夹", 4),
            FavFolder("4", "全部收藏夹", 50),
        )
        assertEquals(7, sumFavFolderCounts(folders))
        assertEquals(0, sumFavFolderCounts(emptyList()))
    }

    @Test
    fun parseUserLinksPage_readsNestedLinksAndFlags() {
        val result = json(
            """
            {
              "links": [
                {
                  "link": { "link_id": "111", "title": "置顶帖", "description": "简介" },
                  "user": { "userid": "9", "username": "作者" }
                },
                { "link_id": "222", "title": "第二帖" },
                { "link_id": "111", "title": "重复帖" }
              ]
            }
            """.trimIndent(),
        )
        val (links, more) = parseUserLinksPage(result, limit = 20)
        assertEquals(listOf(111L, 222L), links.map { it.linkId })
        assertEquals("置顶帖", links[0].title)
        assertEquals("9", links[0].user.userId)
        assertEquals("作者", links[0].user.username)
        assertTrue(!more)

        // 未返回 no_more / has_more 时，以本页条数是否达到 limit 判断
        val (few, hasMoreByCount) = parseUserLinksPage(
            json("""{ "link_infos": [{ "link_id": "1" }, { "link_id": "2" }] }"""),
            limit = 2,
        )
        assertEquals(2, few.size)
        assertTrue(hasMoreByCount)

        val (_, noMore) = parseUserLinksPage(
            json("""{ "items": [{ "link_id": "1" }], "no_more": true }"""),
            limit = 1,
        )
        assertTrue(!noMore)

        val (_, hasMoreFlag) = parseUserLinksPage(
            json("""{ "list": [{ "link_id": "1" }], "has_more": true }"""),
            limit = 20,
        )
        assertTrue(hasMoreFlag)

        val (empty, emptyMore) = parseUserLinksPage(json("""{}"""), limit = 20)
        assertTrue(empty.isEmpty())
        assertTrue(!emptyMore)
    }

    @Test
    fun parseUserProfile_readsFavNumFromBeFavouredNum() {
        val result = json(
            """
            {
              "account_detail": {
                "userid": "123",
                "username": "盒友",
                "bbs_info": {
                  "follow_num": 457,
                  "fan_num": 526,
                  "awd_num": 4204,
                  "be_favoured_num": 6813,
                  "post_link_num": 6
                }
              }
            }
            """.trimIndent(),
        )
        val profile = parseUserProfile(result)
        assertEquals(6813, profile.favNum)
        assertEquals(4204, profile.awdNum)
        assertEquals(457, profile.followNum)
        assertEquals(0, parseUserProfile(json("""{"userid":"1"}""")).favNum)
    }

    @Test
    fun parseFavTotalCount_prefersCyFavNumAndSkipsZeroKeys() {
        // 新版收藏夹接口顶层 cy_fav_num 才是真实收藏总数；旧字段为 0 时不能被它抢先返回 0
        assertEquals(18, parseFavTotalCount(json("""{"cy_fav_num": 18, "total": 0}""")))
        assertEquals(18, parseFavTotalCount(json("""{"cy_fav_num": "18", "fav_num": 3}""")))
        // 排在前面的 key 为 0 时继续往后找正数
        assertEquals(9, parseFavTotalCount(json("""{"cy_fav_num": 0, "fav_num": 9}""")))
        // 全部为 0 时保留 0（用于区分「确实为 0」与「字段缺失」）
        assertEquals(0, parseFavTotalCount(json("""{"cy_fav_num": 0}""")))
        assertEquals(0, parseFavTotalCount(json("""{"total": "0"}""")))
        // 只有负数 / 缺失字段时视为未知
        assertNull(parseFavTotalCount(json("""{"cy_fav_num": -1}""")))
        assertNull(parseFavTotalCount(json("""{}""")))
    }

    @Test
    fun resolveFavTotalCount_prefersExplicitThenFolderSum() {
        val folders = listOf(FavFolder("1", "默认收藏夹", 4), FavFolder("2", "游戏", 3))
        // 顶层显式总数 > 0 时直接采用
        assertEquals(12, resolveFavTotalCount(json("""{"cy_fav_num": 12}"""), folders))
        // 顶层为 0 时回退到收藏夹数量求和
        assertEquals(7, resolveFavTotalCount(json("""{"cy_fav_num": 0}"""), folders))
        // 顶层缺失时同样回退求和
        assertEquals(7, resolveFavTotalCount(json("""{}"""), folders))
        // 顶层与收藏夹都没有数据时为 0
        assertEquals(0, resolveFavTotalCount(json("""{"cy_fav_num": 0}"""), emptyList()))
        assertEquals(0, resolveFavTotalCount(json("""{}"""), emptyList()))
    }

    @Test
    fun parseFavLinks_readsV2HasNextPagingFlag() {
        // 新版收藏夹帖子接口（fav/folder/v2/links）用 has_next 表示还有下一页
        val more = parseFavLinks(json("""{"links":[{"linkid":1}],"has_next":"1"}"""))
        assertEquals(1, more.links.size)
        assertTrue(!more.noMore)

        val last = parseFavLinks(json("""{"links":[{"linkid":1}],"has_next":0}"""))
        assertTrue(last.noMore)

        // has_next 优先于旧字段 has_more / no_more
        val priority = parseFavLinks(json("""{"links":[{"linkid":1}],"has_next":1,"has_more":0,"no_more":true}"""))
        assertTrue(!priority.noMore)

        val boolFlag = parseFavLinks(json("""{"links":[],"has_next":true}"""))
        assertTrue(!boolFlag.noMore)
    }

    @Test
    fun imageSaver_detectsFormatByMagicBytes() {
        assertEquals("jpg" to "image/jpeg", ImageSaver.detectFormat(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())))
        assertEquals("png" to "image/png", ImageSaver.detectFormat(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D)))
        assertEquals("gif" to "image/gif", ImageSaver.detectFormat("GIF89a".toByteArray()))
        val webp = byteArrayOf(0x52, 0x49, 0x46, 0x46, 0x00, 0x00, 0x00, 0x00, 0x57, 0x45, 0x42, 0x50)
        assertEquals("webp" to "image/webp", ImageSaver.detectFormat(webp))
        assertEquals("jpg" to "image/jpeg", ImageSaver.detectFormat(ByteArray(0)))
    }

    // ---------------- 本轮新增：分类图标 / 粉丝列表 / 插眼列表 ----------------

    /**
     * 分类图标：实测部分社区（校园生活、动漫、影视等）的 pic_url 是横向纯色纹理底图，
     * 真正的方形图标在 small_pic_url；iconUrl 必须优先取 small_pic_url，缺失时回退 pic_url。
     */
    @Test
    fun parseTopic_prefersSmallPicAsIconAndFallsBackToPic() {
        val withSmall = parseTopic(
            json("""{"topic_id":101,"name":"校园生活","pic_url":"https://x.com/banner.png","small_pic_url":"https://x.com/icon.png"}""")
        )
        assertEquals("https://x.com/icon.png", withSmall.iconUrl)
        assertEquals("https://x.com/banner.png", withSmall.picUrl)

        val noSmall = parseTopic(json("""{"topic_id":102,"name":"Wallpaper Engine","pic_url":"https://x.com/only.png"}"""))
        assertEquals("https://x.com/only.png", noSmall.iconUrl)

        val nothing = parseTopic(json("""{"id":103,"title":"无名图"}"""))
        assertEquals("", nothing.iconUrl)
        assertEquals(103L, nothing.topicId)
    }

    @Test
    fun parseFollowers_acceptsContainerAndTotalVariants() {
        val official = parseFollowers(
            json(
                """
                {
                  "status": "ok",
                  "follower_cnt": { "fan_num": 12 },
                  "follower_list": [
                    { "userid": "1", "username": "甲", "avatar": "https://x.com/a.png", "level": 3, "follow_at": 1700000000 },
                    { "userid": "2", "username": "乙", "avatar": "https://x.com/b.png", "level": 1 }
                  ]
                }
                """.trimIndent()
            )
        )
        assertEquals(2, official.users.size)
        assertEquals(12, official.fanNum)
        assertEquals("1", official.users[0].user.userId)
        assertEquals(1700000000L, official.users[0].followAt)
        assertEquals(0L, official.users[1].followAt)

        val altContainer = parseFollowers(
            json("""{"fan_num": 3, "fans_list": [{"userid": "9", "username": "丙"}]}""")
        )
        assertEquals(1, altContainer.users.size)
        assertEquals(3, altContainer.fanNum)
        assertEquals("丙", altContainer.users[0].user.username)

        val empty = parseFollowers(json("""{"status":"ok"}"""))
        assertTrue(empty.users.isEmpty())
        assertEquals(0, empty.fanNum)
    }

    /**
     * 插眼列表：GET /bbs/app/profile/bbs/comment/list?only_cy=1 的数据在顶层 result[]，
     * 每项是评论结构，被插眼的帖子在 link 里；只保留 is_cy=1 且 link.id 有效的条目并按帖子去重。
     */
    @Test
    fun parseCyFavLinks_readsTopLevelResultAndLastval() {
        val page = parseCyFavLinks(
            json(
                """
                {
                  "status": "ok",
                  "lastval": "1795770321.57",
                  "total_page": 1,
                  "result": [
                    {
                      "comment_id": 1038392370,
                      "text": "CY",
                      "create_at": 1798536659.88,
                      "is_cy": 1,
                      "root_comment_id": 1038392370,
                      "link": {
                        "id": 201345536,
                        "title": "微信支付摇一摇怎么不早告诉我有这种福利",
                        "link_tag": 27,
                        "topic_id": 7214,
                        "user": { "username": "能不能别创我" },
                        "thumbs": ["https://x.com/t.jpeg"]
                      }
                    },
                    {
                      "comment_id": 1011320153,
                      "text": "",
                      "create_at": 1795770321.57,
                      "is_cy": 1,
                      "link": { "id": 201345536, "title": "重复帖子应去重" }
                    },
                    { "comment_id": 5, "text": "普通评论", "is_cy": 0, "link": { "id": 99 } },
                    { "comment_id": 6, "text": "无帖子", "is_cy": 1 }
                  ]
                }
                """.trimIndent()
            )
        )
        assertEquals(1, page.items.size)
        assertEquals("1795770321.57", page.lastval)
        val item = page.items[0]
        assertEquals(201345536L, item.link.linkId)
        assertEquals("微信支付摇一摇怎么不早告诉我有这种福利", item.link.title)
        assertEquals("CY", item.text)
        assertEquals(1798536659L, item.cyAt)
        assertEquals("能不能别创我", item.link.user.username)

        val last = parseCyFavLinks(json("""{"status":"ok","result":[],"lastval":""}"""))
        assertTrue(last.items.isEmpty())
        assertEquals("", last.lastval)
    }

    @Test
    fun parsePostBody_keepsAnchorLinksAsText() {
        val html = """<p>看这个 <a href="https://www.bilibili.com/video/BV1xx">视频</a> 吧</p>""" +
            """<p><a href="https://example.com/a?b=1&amp;c=2">https://example.com/a?b=1&amp;c=2</a></p>""" +
            """<p><a href="javascript:alert(1)">点我</a></p>"""
        val body = parsePostBody(html)
        assertEquals(
            listOf(
                PostBlock.Paragraph("看这个 视频 (https://www.bilibili.com/video/BV1xx) 吧"),
                PostBlock.Paragraph("https://example.com/a?b=1&c=2"),
                PostBlock.Paragraph("点我"),
            ),
            body?.blocks,
        )
    }

    @Test
    fun parsePostBody_anchorWithoutTextShowsHref() {
        val body = parsePostBody("""<p>踩<a href='//example.com/x'></a>这里</p>""")
        assertEquals(
            listOf<PostBlock>(PostBlock.Paragraph("踩https://example.com/x这里")),
            body?.blocks,
        )
    }

    @Test
    fun parseLink_linkTagOneWithoutVideoIsNotVideo() {
        // 实测：部分图文帖（网页来源，is_web=1）也返回 link_tag=1，但 has_video=0 且没有 video_url，
        // 只有 has_video=1 或带视频地址的才是真视频
        val imageText = parseLink(
            json(
                """
                {
                  "linkid": 201175216,
                  "title": "89岁院士王德民回应“中国最帅院士”称号",
                  "link_tag": 1,
                  "has_video": 0,
                  "is_web": 1,
                  "imgs": ["https://cdn.max-c.com/a.jpg", "https://cdn.max-c.com/b.jpg"]
                }
                """.trimIndent(),
            ),
        )
        assertFalse(imageText.hasVideo)
        assertEquals("图文", imageText.kindLabel)
        assertEquals(2, imageText.imgs.size)

        val video = parseLink(
            json(
                """
                {
                  "linkid": 201623996,
                  "title": "发现个弱智多人游戏",
                  "link_tag": 1,
                  "has_video": 1,
                  "video_url": "https://videoheybox.max-c.com/video/2026/12/30/x.mp4?auth=1",
                  "video_thumb": "https://imgheybox1.max-c.com/bbs/2026/12/30/t.jpg"
                }
                """.trimIndent(),
            ),
        )
        assertTrue(video.hasVideo)
        assertEquals("视频", video.kindLabel)
        assertEquals("https://videoheybox.max-c.com/video/2026/12/30/x.mp4?auth=1", video.videoUrl)

        // link_tag 不是 1，但带真实视频地址时同样按视频处理
        val videoWithoutTag = parseLink(
            json("""{"linkid": 1, "link_tag": 27, "video_url": "https://videoheybox.max-c.com/v.mp4"}"""),
        )
        assertTrue(videoWithoutTag.hasVideo)
        assertEquals("视频", videoWithoutTag.kindLabel)
    }
}
