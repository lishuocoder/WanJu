package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun `parses latest release metadata`() {
        val release = UpdateChecker.parseLatestRelease(
            """
            {
              "tag_name": "v1.2.0",
              "html_url": "https://github.com/lishuocoder/WanJu/releases/tag/v1.2.0",
              "body": "更新说明",
              "draft": false,
              "prerelease": false
            }
            """.trimIndent(),
        )

        assertEquals("1.2.0", release?.versionName)
        assertEquals("更新说明", release?.notes)
        assertEquals(
            "https://github.com/lishuocoder/WanJu/releases/tag/v1.2.0",
            release?.htmlUrl,
        )
    }

    @Test
    fun `ignores draft and prerelease`() {
        assertNull(
            UpdateChecker.parseLatestRelease(
                """{"tag_name":"v9.0.0","draft":true,"prerelease":false}""",
            ),
        )
        assertNull(
            UpdateChecker.parseLatestRelease(
                """{"tag_name":"v9.0.0","draft":false,"prerelease":true}""",
            ),
        )
    }

    @Test
    fun `compares semantic versions`() {
        assertTrue(compareVersions("1.1.0", "v1.2.0") < 0)
        assertTrue(compareVersions("1.10.0", "1.9.9") > 0)
        assertEquals(0, compareVersions("v1.1", "1.1.0"))
        assertTrue(compareVersions("1.1.0-beta", "1.1.0") < 0)
        assertTrue(compareVersions("1.1.0-rc.2", "1.1.0-rc.10") < 0)
    }

    @Test
    fun `release notes summary strips markdown and version heading`() {
        val summary = releaseNotesSummary(
            """
            # 玩聚 v1.1.3

            ## [1.1.3] - 2026-12-30

            ### 新增功能

            - **举报帖子**：详情页新增举报按钮，读取 `/bbs/app/api/get/forbid_reason`

            ---
            """.trimIndent(),
        )

        assertEquals(
            "新增功能\n· 举报帖子：详情页新增举报按钮，读取 /bbs/app/api/get/forbid_reason",
            summary,
        )
    }

    @Test
    fun `release notes summary truncates long text`() {
        val summary = releaseNotesSummary("- " + "测".repeat(300), maxLength = 20)
        assertEquals(21, summary.length)
        assertTrue(summary.endsWith("…"))
    }

    @Test
    fun `release notes summary handles blank body`() {
        assertEquals("", releaseNotesSummary("   \n\n"))
    }
}
