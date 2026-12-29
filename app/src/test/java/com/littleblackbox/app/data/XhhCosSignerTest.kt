package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** 腾讯云 COS 签名（v5 / sha1 / 仅签 host）参考向量回归测试。 */
class XhhCosSignerTest {

    @Test
    fun authorization_matchesReferenceVector() {
        val auth = XhhCosSigner.authorization(
            secretId = "AKIDtest",
            secretKey = "secretKeyTest",
            method = "PUT",
            pathname = "/web/bbs/2026/10/28/a.png",
            host = "imgheybox-1251007209.cos.ap-shanghai.myqcloud.com",
            signTime = "1700000000;1700000600",
        )
        val expected = "q-sign-algorithm=sha1" +
            "&q-ak=AKIDtest" +
            "&q-key-time=1700000000;1700000600" +
            "&q-header-list=host" +
            "&q-url-param-list=" +
            "&q-sign-time=1700000000;1700000600" +
            "&q-signature=1b0efdcd3722f0290a7d83d2220faf039494d859"
        assertEquals(expected, auth)
    }
}
