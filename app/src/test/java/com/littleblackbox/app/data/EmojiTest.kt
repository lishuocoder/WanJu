package com.littleblackbox.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 小黑盒表情解析 / 查表 / 文本切分回归测试。
 * 接口结构依据 /bbs/app/api/emojis/list 实测：result.emoji_groups[].emojis[]，
 * 文本 token 形如 [cube_流口水]、[bigemoji_比心]，img 为 imgheybox.max-c.com 或 cdn.max-c.com 图片。
 */
class EmojiTest {

    private fun json(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    private val sample = json(
        """
        {
          "emoji_version": 20250101,
          "emoji_groups": [
            {
              "group_code": "cube",
              "group_name": "cube",
              "type": 1,
              "emojis": [
                { "code": "流口水", "name": "流口水", "img": "https://imgheybox.max-c.com/heybox/emoji/cube_194.png", "type": 1 },
                { "code": "鬼斩客", "name": "鬼斩客", "img": "https://imgheybox.max-c.com/heybox/emoji/cube_193.png", "type": 1 },
                { "code": "坏表情", "name": "坏表情", "img": "", "type": 1 }
              ]
            },
            {
              "group_code": "grandemoji",
              "group_name": "大表情",
              "type": 2,
              "emojis": [
                { "code": "做个好梦", "name": "做个好梦", "img": "https://cdn.max-c.com/stickers/heyboxgirl/20.png" }
              ]
            },
            {
              "group_name": "heygirl",
              "emojis": [
                { "code": "heygirl_惊", "img": "https://imgheybox.max-c.com/heybox/emoji/heygirl_44.png", "type": 3 }
              ]
            }
          ]
        }
        """.trimIndent(),
    )

    @Test
    fun parseEmojiGroups_readsGroupsAndSkipsEmojiWithoutImage() {
        val groups = parseEmojiGroups(sample)
        assertEquals(3, groups.size)

        val cube = groups[0]
        assertEquals("cube", cube.groupCode)
        assertEquals(1, cube.type)
        assertEquals(2, cube.emojis.size)
        assertEquals("流口水", cube.emojis[0].code)
        assertEquals("https://imgheybox.max-c.com/heybox/emoji/cube_194.png", cube.emojis[0].img)
        assertEquals(1, cube.emojis[0].type)

        val grandemoji = groups[1]
        assertEquals("grandemoji", grandemoji.groupCode)
        assertEquals("大表情", grandemoji.groupName)
        // 单个表情未带 type 时回退到分组 type
        assertEquals(2, grandemoji.emojis.single().type)

        // group_code 缺失时回退到 group_name
        val heygirl = groups[2]
        assertEquals("heygirl", heygirl.groupCode)
        assertEquals(3, heygirl.emojis.single().type)
    }

    @Test
    fun parseEmojiGroups_emptyWhenMissing() {
        assertTrue(parseEmojiGroups(json("""{"emoji_version": 1}""")).isEmpty())
        assertTrue(parseEmojiGroups(json("""{"emoji_groups": []}""")).isEmpty())
    }

    @Test
    fun emojiImageKey_extractsLastPathSegmentWithoutExtension() {
        assertEquals("cube_194", emojiImageKey("https://imgheybox.max-c.com/heybox/emoji/cube_194.png"))
        assertEquals("20", emojiImageKey("https://cdn.max-c.com/stickers/heyboxgirl/20.png?imageView2/2/w/100"))
        assertEquals("abc", emojiImageKey("https://cdn.max-c.com/stickers/abc"))
    }

    @Test
    fun buildEmojiLookup_registersAllKeyVariants() {
        val lookup = buildEmojiLookup(parseEmojiGroups(sample))

        val cube = lookup["cube_流口水"]
        assertNotNull(cube)
        assertEquals("https://imgheybox.max-c.com/heybox/emoji/cube_194.png", cube!!.img)
        assertEquals("cube_流口水", cube.token)
        assertEquals("流口水", cube.code)
        assertEquals(1, cube.type)

        // 去 cube_ 前缀 / 原始 code / 图片名 / 分组_图片名 / 分组_原始code
        assertEquals(cube, lookup["流口水"])
        assertEquals(cube, lookup["cube_194"])
        assertEquals(cube, lookup["cube_流口水"])
        // 分组_图片名 键命中同一张图，token 记为 分组_图片名
        val cubeByGroupImage = lookup["cube_cube_194"]
        assertNotNull(cubeByGroupImage)
        assertEquals(cube.img, cubeByGroupImage!!.img)
        assertEquals(cube.code, cubeByGroupImage.code)
        assertEquals(cube.type, cubeByGroupImage.type)
        assertEquals("cube_cube_194", cubeByGroupImage.token)

        val big = lookup["grandemoji_做个好梦"]
        assertNotNull(big)
        assertEquals(2, big!!.type)
        assertEquals("20", emojiImageKey(big.img))
        assertEquals(big, lookup["20"])
        // 图片名映射里的 token 记为 分组_图片名
        assertEquals("grandemoji_20", lookup["grandemoji_20"]?.token)

        val heygirl = lookup["heygirl_惊"]
        assertNotNull(heygirl)
        assertEquals(3, heygirl!!.type)
        // 图片名 / 分组_图片名 别名键都指向同一张图（原始 code 与分组拼接后为 heygirl_heygirl_惊）
        assertEquals(heygirl.img, lookup["heygirl_44"]?.img)
        assertEquals("heygirl_heygirl_惊", lookup["heygirl_44"]?.token)
        assertEquals("heygirl_heygirl_44", lookup["heygirl_heygirl_44"]?.token)
        assertNull(lookup["坏表情"])
    }

    @Test
    fun buildEmojiLookup_firstEntryWinsOnDuplicateKey() {
        val groups = listOf(
            XhhEmojiGroup(
                groupCode = "cube",
                emojis = listOf(XhhEmoji(code = "滑稽", img = "https://imgheybox.max-c.com/heybox/emoji/cube_1.png", type = 1)),
            ),
            XhhEmojiGroup(
                groupCode = "bigemoji",
                emojis = listOf(XhhEmoji(code = "滑稽", img = "https://cdn.max-c.com/stickers/heyboxgirl/3.png", type = 2)),
            ),
        )
        val lookup = buildEmojiLookup(groups)
        assertEquals("cube_1.png", lookup["滑稽"]!!.img.substringAfterLast('/'))
        assertEquals(1, lookup["滑稽"]!!.type)
        // 不同分组前缀互不冲突
        assertEquals("3.png", lookup["bigemoji_滑稽"]!!.img.substringAfterLast('/'))
        assertEquals(2, lookup["bigemoji_滑稽"]!!.type)
    }

    @Test
    fun splitEmojiSegments_replacesKnownTokensAndKeepsSurroundingText() {
        val lookup = buildEmojiLookup(parseEmojiGroups(sample))
        val segments = splitEmojiSegments("今天[cube_流口水]了[流口水]", lookup)
        assertEquals(4, segments.size)
        assertEquals(EmojiSegment.Text("今天"), segments[0])
        val first = segments[1] as EmojiSegment.Image
        assertEquals("https://imgheybox.max-c.com/heybox/emoji/cube_194.png", first.entry.img)
        assertEquals(EmojiSegment.Text("了"), segments[2])
        assertEquals(first, segments[3])
    }

    @Test
    fun splitEmojiSegments_unknownCubeTokenFallsBackToNormalizedText() {
        val lookup = buildEmojiLookup(parseEmojiGroups(sample))
        val segments = splitEmojiSegments("a[cube_不存在]b[cube_鬼斩客]", lookup)
        assertEquals(2, segments.size)
        assertEquals(EmojiSegment.Text("a[不存在]b"), segments[0])
        assertTrue(segments[1] is EmojiSegment.Image)
    }

    @Test
    fun splitEmojiSegments_normalizesTextWhenLookupEmpty() {
        assertEquals(
            listOf(EmojiSegment.Text("看[流口水]和[别的]")),
            splitEmojiSegments("看[cube_流口水]和[别的]", emptyMap()),
        )
        assertEquals(emptyList<EmojiSegment>(), splitEmojiSegments("", emptyMap()))
    }

    @Test
    fun splitEmojiSegments_plainTextWithoutEmoji() {
        val lookup = buildEmojiLookup(parseEmojiGroups(sample))
        assertEquals(listOf(EmojiSegment.Text("普通文本")), splitEmojiSegments("普通文本", lookup))
    }

    @Test
    fun normalizeCommentText_stripsCubePrefixOnly() {
        assertEquals("[流口水]和[abc]", normalizeCommentText("[cube_流口水]和[cube_abc]"))
        assertEquals("[普通]文本", normalizeCommentText("[普通]文本"))
    }

    @Test
    fun normalizeEmojiToken_stripsLeadingPrefix() {
        assertEquals("流口水", normalizeEmojiToken("cube_流口水"))
        assertEquals("流口水", normalizeEmojiToken("流口水"))
        assertEquals("a_cube_b", normalizeEmojiToken("a_cube_b"))
    }

    @Test
    fun emojiInsertToken_buildsGroupPrefixedToken() {
        val cube = parseEmojiGroups(sample)[0]
        assertEquals("[cube_流口水]", emojiInsertToken(cube, cube.emojis[0]))
        // 原始 code 已带 cube_ 前缀时不重复拼接
        assertEquals("[cube_流口水]", emojiInsertToken(cube, cube.emojis[0].copy(code = "cube_流口水")))
        val big = parseEmojiGroups(sample)[1]
        assertEquals("[grandemoji_做个好梦]", emojiInsertToken(big, big.emojis.single()))
    }

    @Test
    fun emojiInsertToken_fallsBackWhenGroupOrCodeMissing() {
        val noGroup = XhhEmojiGroup(
            groupCode = "",
            emojis = listOf(XhhEmoji(code = "heygirl_惊", img = "https://imgheybox.max-c.com/heybox/emoji/heygirl_44.png")),
        )
        assertEquals("[heygirl_惊]", emojiInsertToken(noGroup, noGroup.emojis.single()))

        val noCode = XhhEmojiGroup(
            groupCode = "cube",
            emojis = listOf(XhhEmoji(code = "", img = "https://imgheybox.max-c.com/heybox/emoji/cube_194.png")),
        )
        assertEquals("[cube_194]", emojiInsertToken(noCode, noCode.emojis.single()))

        val bare = XhhEmojiGroup(
            groupCode = "",
            emojis = listOf(XhhEmoji(code = "  ", img = "https://cdn.max-c.com/stickers/heyboxgirl/20.png")),
        )
        assertEquals("[20]", emojiInsertToken(bare, bare.emojis.single()))
    }

    @Test
    fun emojiInsertToken_alwaysResolvesInLookupForSampleGroups() {
        val groups = parseEmojiGroups(sample)
        val lookup = buildEmojiLookup(groups)
        groups.flatMap { group -> group.emojis.map { group to it } }.forEach { (group, emoji) ->
            val token = emojiInsertToken(group, emoji)
            val image = splitEmojiSegments("前${token}后", lookup)
                .filterIsInstance<EmojiSegment.Image>()
                .singleOrNull()
            assertNotNull("表情 ${group.groupCode}/${emoji.code} 插入 token $token 应命中查表", image)
            assertEquals(emoji.img, image!!.entry.img)
        }
    }
}
