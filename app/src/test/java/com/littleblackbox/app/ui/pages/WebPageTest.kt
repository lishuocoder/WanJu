package com.littleblackbox.app.ui.pages

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 应用内网页页的 JS 弹窗过滤规则测试。 */
class WebPageTest {

    @Test
    fun isAppSchemeInvocation_detectsClientSchemes() {
        assertTrue(isAppSchemeInvocation("heybox://%7B%22protocol_type%22%3A2%7D"))
        assertTrue(isAppSchemeInvocation("  weixin://dl/business?appid=1"))
        assertTrue(isAppSchemeInvocation("HEYBOX://open"))
        // 官方页面把协议地址放在 prompt 默认值里，空消息也要识别
        assertTrue(isAppSchemeInvocation("", "heybox://%7B%22protocol_type%22%3A2%7D"))
        assertTrue(isAppSchemeInvocation(null, "heybox://open"))
    }

    @Test
    fun isAppSchemeInvocation_keepsNormalDialogsAndHttpLinks() {
        assertFalse(isAppSchemeInvocation(null))
        assertFalse(isAppSchemeInvocation(""))
        assertFalse(isAppSchemeInvocation("确定要离开此页面吗？"))
        assertFalse(isAppSchemeInvocation("https://example.com/a"))
        assertFalse(isAppSchemeInvocation("http://example.com"))
    }
}
