package com.littleblackbox.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 文本链接识别与地址规范化测试。 */
class TextLinksTest {

    @Test
    fun findTextLinks_recognizesHttpAndWwwLinksInChineseText() {
        val text = "看这个视频 https://www.bilibili.com/video/BV1xx 还有 www.xiaoheihe.cn/app 不错"
        val links = findTextLinks(text)
        assertEquals(2, links.size)
        assertEquals("https://www.bilibili.com/video/BV1xx", links[0].display)
        assertEquals("https://www.bilibili.com/video/BV1xx", links[0].url)
        assertEquals("www.xiaoheihe.cn/app", links[1].display)
        assertEquals("https://www.xiaoheihe.cn/app", links[1].url)
        // 下标能准确切回原文
        assertEquals(links[0].display, text.substring(links[0].start, links[0].end))
        assertEquals(links[1].display, text.substring(links[1].start, links[1].end))
    }

    @Test
    fun findTextLinks_trimsTrailingSentencePunctuation() {
        val links = findTextLinks("链接：https://example.com/a?b=1&c=2，后面还有(https://example.org/x).")
        assertEquals(2, links.size)
        assertEquals("https://example.com/a?b=1&c=2", links[0].url)
        assertEquals("https://example.org/x", links[1].url)
    }

    @Test
    fun findTextLinks_keepsBalancedParenthesesInUrl() {
        val links = findTextLinks("见 https://en.wikipedia.org/wiki/Foo_(bar) 页面")
        assertEquals("https://en.wikipedia.org/wiki/Foo_(bar)", links.single().url)
    }

    @Test
    fun findTextLinks_returnsEmptyWhenNoLink() {
        assertTrue(findTextLinks("普通文本，没有链接").isEmpty())
        assertTrue(findTextLinks("").isEmpty())
        assertTrue(findTextLinks("http:// 后面没有地址").isEmpty())
    }

    @Test
    fun normalizeWebUrl_handlesSchemesAndRejectsUnsafeInput() {
        assertEquals("https://example.com/a", normalizeWebUrl("https://example.com/a"))
        assertEquals("https://example.com/a", normalizeWebUrl("http://example.com/a"))
        assertEquals("https://cdn.example.com/a.png", normalizeWebUrl("//cdn.example.com/a.png"))
        assertEquals("https://www.bilibili.com", normalizeWebUrl("www.bilibili.com"))
        assertEquals("https://example.com", normalizeWebUrl("  example.com  "))
        assertEquals("", normalizeWebUrl(""))
        assertEquals("", normalizeWebUrl("javascript:alert(1)"))
        assertEquals("", normalizeWebUrl("mailto:a@b.com"))
        assertEquals("", normalizeWebUrl("ftp://example.com/a"))
        assertEquals("", normalizeWebUrl("https://"))
    }
}
