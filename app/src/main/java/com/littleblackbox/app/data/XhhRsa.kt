package com.littleblackbox.app.data

import android.util.Base64
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher

/**
 * 小黑盒网页登录页使用的 RSA 公钥加密。
 * 与前端 JSEncrypt 行为一致：RSA/ECB/PKCS1Padding，输出无换行的 Base64。
 * 公钥来自登录页公开脚本，用于加密手机号等敏感参数。
 */
object XhhRsa {
    private const val PUBLIC_KEY_BASE64 =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDZgjVwAiKTjZ55nG+mW6r3TSU4" +
            "ECvNYqDMIS/bhCj2QaH5GI/KZb2TBp+CBvUj9SLFnmJQ0kzHzHoGZCQ88VevCffF7" +
            "JePGF9cmKQqotlfTKbV4oxV5iLz7JSG6b/Vg7AXtrTolNtWsa8HiB0tI0YClYaQl" +
            "OXm4UxLeSxQwSFETwIDAQAB"

    private val publicKey: PublicKey by lazy {
        val bytes = Base64.decode(PUBLIC_KEY_BASE64, Base64.DEFAULT)
        KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(bytes))
    }

    /** 加密并返回 Base64 字符串；失败返回 null（例如系统缺少 RSA 实现）。 */
    fun encrypt(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }.getOrNull()
}
