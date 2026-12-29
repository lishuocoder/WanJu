package com.littleblackbox.app.ui.pages

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 分享链接生成规则：
 * - 接口 share_url（api.xiaoheihe.cn 域名）里的 hash link_id 要提取出来拼成官方网页链接；
 * - share_url 为空或没有 link_id 时退回数字 linkId。
 */
class PostShareUrlTest {

    @Test
    fun buildWebShareUrl_extractsHashLinkIdFromApiShareUrl() {
        val raw = "https://api.xiaoheihe.cn/v3/bbs/app/api/web/share?h_camp=link&h_src=YXBwX3NoYXJl&link_id=73497315ea04&new_post_share_style_v2=0"
        assertEquals(
            "https://www.xiaoheihe.cn/app/bbs/link/73497315ea04",
            buildWebShareUrl(201340711L, raw),
        )
    }

    @Test
    fun buildWebShareUrl_fallsBackToNumericLinkId() {
        assertEquals(
            "https://www.xiaoheihe.cn/app/bbs/link/201340711",
            buildWebShareUrl(201340711L, ""),
        )
        assertEquals(
            "https://www.xiaoheihe.cn/app/bbs/link/201340711",
            buildWebShareUrl(201340711L, "https://api.xiaoheihe.cn/v3/bbs/app/api/web/share?h_camp=link"),
        )
    }
}
