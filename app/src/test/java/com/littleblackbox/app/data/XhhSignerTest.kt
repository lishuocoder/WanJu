package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 请求签名回归测试：向量与网页端抓包签名结果保持一致。
 * 若 hkey / _rnd 算错，所有接口都会返回签名错误，因此单独锁定。
 */
class XhhSignerTest {

    @Test
    fun hkey_matchesReferenceVectors() {
        assertEquals(
            "WU7P260",
            XhhSigner.hkey("/bbs/app/feeds", 1780887796L, "77A06EB1B1EE4C0F6AC5BB1B7A1F0B1A"),
        )
        assertEquals(
            "DU10W93",
            XhhSigner.hkey("/bbs/app/api/link/post", 1780888011L, "56D46802FCA89EE3B8D9CC54ACB7CD82"),
        )
    }

    @Test
    fun hkey_normalizesSlashes() {
        assertEquals(
            "WU7P260",
            XhhSigner.hkey("/bbs/app/feeds/", 1780887796L, "77A06EB1B1EE4C0F6AC5BB1B7A1F0B1A"),
        )
        assertEquals(
            "WU7P260",
            XhhSigner.hkey("bbs/app/feeds", 1780887796L, "77A06EB1B1EE4C0F6AC5BB1B7A1F0B1A"),
        )
    }

    @Test
    fun hkey_isAlwaysSevenChars() {
        val paths = listOf(
            "/bbs/app/feeds", "/bbs/app/topic/categories", "/bbs/app/topic/feeds",
            "/bbs/app/topic/feeds/news", "/bbs/app/api/general/search/v1",
            "/bbs/app/link/tree", "/bbs/app/comment/create",
        )
        for (p in paths) {
            for (t in 1700000000L..1700000003L) {
                val h = XhhSigner.hkey(p, t, "77A06EB1B1EE4C0F6AC5BB1B7A1F0B1A")
                assertEquals("bad hkey=$h for $p", 7, h.length)
                assertTrue(h.all { it.isLetterOrDigit() })
                assertTrue(h.takeLast(2).all { it.isDigit() })
            }
        }
    }

    @Test
    fun rndValue_matchesReferenceVector() {
        assertEquals(
            "15:25a4357d4d6f0eaf444b23039b3388767d7ab8e8eb977a9e66b64954bedf8ee7",
            XhhSigner.rndValue(1780888011L, "56D46802FCA89EE3B8D9CC54ACB7CD82"),
        )
    }

    @Test
    fun rndValueV16_isDecryptableAesGcmWithPathSuffix() {
        val key = java.util.Base64.getDecoder().decode("HFFSTsqmvG3uGxPNXDQW+1VARfqgG4nT6LS1PX7F8NQ=")
        val iv = ByteArray(12) { it.toByte() }
        val value = XhhSigner.rndValueV16(1780888011L, "56D46802FCA89EE3B8D9CC54ACB7CD82", "/bbs/app/comment/create", iv)
        assertTrue(value.startsWith("16:"))
        val b64 = value.removePrefix("16:")
        assertTrue(b64.none { it == '+' || it == '/' || it == '=' })
        val raw = java.util.Base64.getUrlDecoder().decode(b64)
        assertTrue(raw.size > 12 + 16)
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            javax.crypto.Cipher.DECRYPT_MODE,
            javax.crypto.spec.SecretKeySpec(key, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, raw.copyOfRange(0, 12)),
        )
        cipher.updateAAD("heybox-rnd:v16".toByteArray(Charsets.UTF_8))
        val plain = String(cipher.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8)
        assertEquals("[\"1780888011\",\"56D46802FCA89EE3B8D9CC54ACB7CD82\",\"/bbs/app/comment/create/\"]", plain)
        // 每次调用随机 IV，结果不应相同
        val again = XhhSigner.rndValueV16(1780888011L, "56D46802FCA89EE3B8D9CC54ACB7CD82", "/bbs/app/comment/create/")
        assertTrue(again != value)
    }

    @Test
    fun nonceAndDeviceId_formats() {
        val nonce = XhhSigner.randomNonce(1780888011L)
        assertEquals(32, nonce.length)
        assertTrue(nonce.all { it in '0'..'9' || it in 'A'..'F' })

        val device = XhhSigner.newDeviceId()
        assertEquals(32, device.length)
        assertTrue(device.all { it in '0'..'9' || it in 'a'..'f' })
        assertTrue(device != XhhSigner.newDeviceId())
    }
}
