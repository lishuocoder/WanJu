package com.littleblackbox.app.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 小黑盒网页端请求签名实现。
 *
 * - hkey：主签名，对「规范化路径 + 秒级时间戳 + nonce」做字符替换 → 交错取值 → MD5 → GF(2^8) 加权求和。
 * - _rnd：网页端写接口风控签名。v16 将 [时间, nonce, 规范化路径] 用 AES-256-GCM（AAD = heybox-rnd:v16）加密后输出 "16:" + base64url。
 *
 * 仅用于第三方客户端的接口对接学习，所有算法均来自公开前端代码的分析与验证。
 */
object XhhSigner {
    private const val ALPHABET = "AB45STUVWZEFGJ6CH01D237IXYPQRKLMN89"
    private const val RND_KEY = "Z7mFG4tQp9Ws2LxB8H"
    private val FACTORS = intArrayOf(17, 20, 6, 3)
    private val HEX = "0123456789abcdef".toCharArray()
    private val random = SecureRandom()

    private fun md5Hex(input: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
        val out = CharArray(digest.size * 2)
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            out[i * 2] = HEX[v ushr 4]
            out[i * 2 + 1] = HEX[v and 0x0F]
        }
        return String(out)
    }

    /** 生成 32 位大写十六进制 nonce。 */
    fun randomNonce(timeSeconds: Long): String {
        return md5Hex(timeSeconds.toString() + random.nextLong().toString()).uppercase()
    }

    /** 生成持久化的设备标识（32 位小写十六进制）。 */
    fun newDeviceId(): String {
        return md5Hex(random.nextLong().toString() + random.nextLong().toString() + random.nextLong().toString())
    }

    private fun substitute(s: String, length: Int): CharArray {
        val bytes = s.toByteArray(Charsets.UTF_8)
        return CharArray(bytes.size) { i -> ALPHABET[(bytes[i].toInt() and 0xFF) % length] }
    }

    private fun gfMultiply(value: Int, factor: Int): Int {
        var b = value and 0xFF
        var f = factor
        var out = 0
        while (f != 0) {
            if (f and 1 == 1) out = out xor b
            b = ((b shl 1) and 0xFF) xor (if (b and 0x80 != 0) 0x1B else 0)
            f = f ushr 1
        }
        return out
    }

    /** 计算请求路径对应的 hkey（7 位）。 */
    fun hkey(path: String, timeSeconds: Long, nonce: String): String {
        val segments = path.split('/').filter { it.isNotEmpty() }
        val canonical = "/" + segments.joinToString("/") + "/"
        val parts = arrayOf(
            substitute(timeSeconds.toString(), 33),
            substitute(canonical, 35),
            substitute(nonce, 35),
        )
        val mixed = StringBuilder(24)
        val longest = parts.maxOf { it.size }
        var i = 0
        while (i < longest && mixed.length < 20) {
            for (p in parts) {
                if (i < p.size && mixed.length < 20) mixed.append(p[i])
            }
            i++
        }
        val digest = md5Hex(mixed.toString())
        val tail = IntArray(6) { digest[26 + it].code }
        var total = 0
        for (row in 0 until 4) {
            var acc = 0
            for (col in 0 until 4) {
                acc = acc xor gfMultiply(tail[col], FACTORS[(col + 4 - row) % 4])
            }
            total += acc
        }
        total += tail[4] + tail[5]
        val prefix = String(substitute(digest.substring(0, 5), 31))
        return prefix + (total % 100).toString().padStart(2, '0')
    }

    // 网页写接口 v16 签名密钥（Base64: HFFSTsqmvG3uGxPNXDQW+1VARfqgG4nT6LS1PX7F8NQ= 解码后的 32 字节）
    private val RND16_KEY = byteArrayOf(
        28, 81, 82, 78, -54, -90, -68, 109, -18, 27, 19, -51, 92, 52, 22, -5,
        85, 64, 69, -6, -96, 27, -119, -45, -24, -76, -75, 61, 126, -59, -16, -44,
    )
    private const val RND16_AAD = "heybox-rnd:v16"
    private const val B64URL = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private fun base64UrlNoPad(bytes: ByteArray): String {
        val sb = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else -1
            sb.append(B64URL[b0 ushr 2])
            sb.append(B64URL[((b0 and 0x03) shl 4) or (if (b1 >= 0) b1 ushr 4 else 0)])
            if (b1 >= 0) sb.append(B64URL[((b1 and 0x0F) shl 2) or (if (b2 >= 0) b2 ushr 6 else 0)])
            if (b2 >= 0) sb.append(B64URL[b2 and 0x3F])
            i += 3
        }
        return sb.toString()
    }

    /**
     * 网页写接口 v16 版 _rnd 签名：AES-256-GCM 加密 `[time, nonce, "/path/"]` 的 JSON。
     * 输出 `16:` + base64url(12 字节随机 IV + 密文 + 16 字节 tag)，无填充。
     */
    fun rndValueV16(timeSeconds: Long, nonce: String, path: String): String {
        val iv = ByteArray(12).also { random.nextBytes(it) }
        return rndValueV16(timeSeconds, nonce, path, iv)
    }

    /** 可注入 IV 的重载，便于单元测试校验密文结构。 */
    internal fun rndValueV16(timeSeconds: Long, nonce: String, path: String, iv: ByteArray): String {
        val normalized = if (path.endsWith("/")) path else "$path/"
        val payload = "[\"$timeSeconds\",\"$nonce\",\"$normalized\"]"
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            javax.crypto.Cipher.ENCRYPT_MODE,
            SecretKeySpec(RND16_KEY, "AES"),
            javax.crypto.spec.GCMParameterSpec(128, iv),
        )
        cipher.updateAAD(RND16_AAD.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(payload.toByteArray(Charsets.UTF_8))
        val out = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(encrypted, 0, out, iv.size, encrypted.size)
        return "16:" + base64UrlNoPad(out)
    }

    /** 旧版 _rnd 参数（HMAC-SHA256），形如 "15:<64位小写hex>"；新版网页已改用 16 版。 */
    fun rndValue(timeSeconds: Long, nonce: String): String {
        val message = RND_KEY + nonce + timeSeconds.toString() + ":" + nonce
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(RND_KEY.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val raw = mac.doFinal(message.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(raw.size * 2)
        for (b in raw) {
            val v = b.toInt() and 0xFF
            sb.append(HEX[v ushr 4]).append(HEX[v and 0x0F])
        }
        return "15:" + sb.toString()
    }
}
