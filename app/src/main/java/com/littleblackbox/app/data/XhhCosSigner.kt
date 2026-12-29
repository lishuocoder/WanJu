package com.littleblackbox.app.data

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 腾讯云 COS 请求签名（v5，sha1，仅签 host 头）。
 * 算法与网页端 upload.ts 完全一致：
 * signKey = HMAC-SHA1(secretKey, signTime) 的十六进制字符串
 * httpString = "${method.lowercase()}\n$pathname\n\nhost=$host\n"
 * stringToSign = "sha1\n$signTime\n${sha1Hex(httpString)}\n"
 * signature = HMAC-SHA1(signKey, stringToSign) 的十六进制字符串
 */
internal object XhhCosSigner {

    fun authorization(
        secretId: String,
        secretKey: String,
        method: String,
        pathname: String,
        host: String,
        signTime: String,
    ): String {
        val signKey = hmacSha1Hex(secretKey, signTime)
        val httpString = "${method.lowercase()}\n$pathname\n\nhost=$host\n"
        val stringToSign = "sha1\n$signTime\n${sha1Hex(httpString)}\n"
        val signature = hmacSha1Hex(signKey, stringToSign)
        return "q-sign-algorithm=sha1&q-ak=$secretId" +
            "&q-key-time=$signTime&q-header-list=host&q-url-param-list=" +
            "&q-sign-time=$signTime&q-signature=$signature"
    }

    private fun sha1Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun hmacSha1Hex(key: String, value: String): String {
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA1"))
        val bytes = mac.doFinal(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
