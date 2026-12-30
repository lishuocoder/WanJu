package com.littleblackbox.app.data

import com.littleblackbox.app.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 更新日志解析（CHANGELOG.md 分块与行内标记）以及 assets 同步校验。 */
class ChangelogTest {

    @Test
    fun parseChangelog_parsesVersionsSectionsAndBullets() {
        val markdown = """
            # 更新日志

            ## [1.2.0] - 2027-01-01

            ### 新增功能

            - **第一项**：说明
            - 第二项

            ### 修复

            - 修了一个问题

            ## [1.1.3] - 2026-12-30

            ### 调整

            - 改了样式
        """.trimIndent()

        val blocks = parseChangelog(markdown)
        assertEquals(
            listOf(
                ChangelogBlock.Version("1.2.0", "2027-01-01"),
                ChangelogBlock.Section("新增功能"),
                ChangelogBlock.Bullet("**第一项**：说明"),
                ChangelogBlock.Bullet("第二项"),
                ChangelogBlock.Section("修复"),
                ChangelogBlock.Bullet("修了一个问题"),
                ChangelogBlock.Version("1.1.3", "2026-12-30"),
                ChangelogBlock.Section("调整"),
                ChangelogBlock.Bullet("改了样式"),
            ),
            blocks,
        )
    }

    @Test
    fun parseChangelog_handlesNestedBulletsAndQuotes() {
        val markdown = """
            ## [1.0.0] - 2026-12-29

            ### 新增功能

            - **评论增强**
              - 支持上传图片
              - 支持表情面板
            - 其它

            > 本版本针对风控做了修正。

            - 后续条目
        """.trimIndent()

        val blocks = parseChangelog(markdown)
        assertEquals(ChangelogBlock.Bullet("**评论增强**", depth = 0), blocks[2])
        assertEquals(
            ChangelogBlock.Bullet("支持上传图片", depth = 1),
            blocks[3],
        )
        assertEquals(ChangelogBlock.Bullet("支持表情面板", depth = 1), blocks[4])
        assertEquals(ChangelogBlock.Bullet("其它", depth = 0), blocks[5])
        assertTrue(blocks.any { it is ChangelogBlock.Paragraph && it.quote && it.text == "本版本针对风控做了修正。" })
        assertEquals(ChangelogBlock.Bullet("后续条目"), blocks.last())
    }

    @Test
    fun parseChangelog_joinsContinuationLinesAndConsecutiveQuotes() {
        val markdown = """
            ## [1.0.0] - 2026-12-29

            > 第一行
            > 第二行

            - 列表第一行
              续行
            独立段落
        """.trimIndent()

        val blocks = parseChangelog(markdown)
        assertEquals(ChangelogBlock.Paragraph("第一行\n第二行", quote = true), blocks[1])
        assertEquals(ChangelogBlock.Bullet("列表第一行\n续行"), blocks[2])
        assertEquals(ChangelogBlock.Paragraph("独立段落"), blocks[3])
    }

    @Test
    fun parseChangelog_ignoresTitleBlankLinesAndMalformedHeadings() {
        val markdown = """
            # 更新日志

            ## 不是版本标题

            ## [1.0.0]

            正文第一段

        """.trimIndent()

        val blocks = parseChangelog(markdown)
        assertEquals(
            listOf(
                ChangelogBlock.Version("1.0.0", ""),
                ChangelogBlock.Paragraph("正文第一段"),
            ),
            blocks,
        )
    }

    @Test
    fun parseChangelogSpans_handlesBoldCodeAndLinks() {
        val spans = parseChangelogSpans("**加粗**与 `code`，详见 [README](README.md)！")
        assertEquals(
            listOf(
                ChangelogSpan("加粗", ChangelogSpanStyle.Bold),
                ChangelogSpan("与 ", ChangelogSpanStyle.Plain),
                ChangelogSpan("code", ChangelogSpanStyle.Code),
                ChangelogSpan("，详见 ", ChangelogSpanStyle.Plain),
                ChangelogSpan("README", ChangelogSpanStyle.Link),
                ChangelogSpan("！", ChangelogSpanStyle.Plain),
            ),
            spans,
        )
    }

    @Test
    fun parseChangelogSpans_boldContainingInlineCode() {
        val spans = parseChangelogSpans("正式发布与网页端一致**不带 `draft` 字段**（仅保存草稿追加 `draft=1`）")
        assertEquals(
            listOf(
                ChangelogSpan("正式发布与网页端一致", ChangelogSpanStyle.Plain),
                ChangelogSpan("不带 ", ChangelogSpanStyle.Bold),
                ChangelogSpan("draft", ChangelogSpanStyle.Code),
                ChangelogSpan(" 字段", ChangelogSpanStyle.Bold),
                ChangelogSpan("（仅保存草稿追加 ", ChangelogSpanStyle.Plain),
                ChangelogSpan("draft=1", ChangelogSpanStyle.Code),
                ChangelogSpan("）", ChangelogSpanStyle.Plain),
            ),
            spans,
        )
    }

    @Test
    fun parseChangelogSpans_unclosedMarkersStayPlain() {
        val spans = parseChangelogSpans("未闭合 **加粗 和 `代码 和 [链接(地址")
        assertEquals(listOf(ChangelogSpan("未闭合 **加粗 和 `代码 和 [链接(地址")), spans)
    }

    @Test
    fun parseChangelogSpans_plainTextWithoutMarkers() {
        assertEquals(
            listOf(ChangelogSpan("普通文字，没有标记")),
            parseChangelogSpans("普通文字，没有标记"),
        )
    }

    @Test
    fun bundledAsset_matchesRootChangelog() {
        val asset = locateFile("src/main/assets/CHANGELOG.md", "app/src/main/assets/CHANGELOG.md")
        val root = locateRepoRootChangelog()
        val assetText = asset.readText(Charsets.UTF_8).replace("\r\n", "\n").trim()
        val rootText = root.readText(Charsets.UTF_8).replace("\r\n", "\n").trim()
        assertFalse("assets/CHANGELOG.md 为空", assetText.isEmpty())
        assertEquals("assets/CHANGELOG.md 与根目录 CHANGELOG.md 不一致，请重新构建以同步", rootText, assetText)
    }

    @Test
    fun bundledChangelog_startsWithCurrentVersion() {
        val asset = locateFile("src/main/assets/CHANGELOG.md", "app/src/main/assets/CHANGELOG.md")
        val blocks = parseChangelog(asset.readText(Charsets.UTF_8))
        // 跳过尚未发版的「未发布」段落，已发布的最新版本应与当前安装版本一致
        val latest = blocks.filterIsInstance<ChangelogBlock.Version>().firstOrNull { it.version != "未发布" }
        assertEquals("更新日志最新版本应与 BuildConfig.VERSION_NAME 一致", BuildConfig.VERSION_NAME, latest?.version)
    }

    private fun locateFile(vararg candidates: String): File {
        val cwd = File(".").absolutePath
        return candidates.map(::File).firstOrNull { it.isFile }
            ?: error("找不到文件 $candidates（当前目录：$cwd）")
    }

    private fun locateRepoRootChangelog(): File {
        // 单元测试工作目录可能是模块目录（app/）或仓库根目录
        val candidates = listOf(File("../CHANGELOG.md"), File("CHANGELOG.md"))
        return candidates.firstOrNull { it.isFile && !it.absolutePath.replace('\\', '/').contains("/assets/") }
            ?: error("找不到根目录 CHANGELOG.md（当前目录：${File(".").absolutePath}）")
    }
}
