package com.littleblackbox.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * 本地会话存储：Cookie（登录凭据）、当前账号资料、设备标识与主题设置。
 * - Cookie 使用 [SecretBox]（Android Keystore AES-GCM）加密后保存在本机 SharedPreferences，旧版明文会在启动时自动迁移为密文；
 * - 所有数据仅保存在本机，不会上传到任何第三方服务器。
 */
class SessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("xhh_session", Context.MODE_PRIVATE)
    private val lock = Any()
    private val cookies = LinkedHashMap<String, String>()

    var themeMode by mutableIntStateOf(prefs.getInt(KEY_THEME, 0))
        private set

    var profile by mutableStateOf(loadProfile())
        private set

    init {
        val editor = prefs.edit()
        var dirty = false
        prefs.all.forEach { (k, v) ->
            if (!k.startsWith(COOKIE_PREFIX) || v !is String || v.isBlank()) return@forEach
            val name = k.removePrefix(COOKIE_PREFIX)
            if (SecretBox.isEncrypted(v)) {
                val plain = SecretBox.decrypt(v)
                if (plain == null) {
                    // 密钥丢失或密文损坏：丢弃这条无法还原的旧凭据
                    editor.remove(k)
                    dirty = true
                } else {
                    cookies[name] = plain
                }
            } else {
                // 旧版本明文凭据：读出后立即加密迁移
                cookies[name] = v
                val encrypted = SecretBox.encrypt(v)
                if (encrypted != null) {
                    editor.putString(k, encrypted)
                    dirty = true
                }
            }
        }
        if (dirty) editor.apply()
        if (cookies["x_xhh_tokenid"].isNullOrBlank()) {
            val token = generateTokenId()
            cookies["x_xhh_tokenid"] = token
            prefs.edit().also { putCookiePref(it, "x_xhh_tokenid", token) }.apply()
        }
    }

    val deviceId: String
        get() {
            val saved = prefs.getString(KEY_DEVICE, null)
            if (!saved.isNullOrBlank() && saved.length == 32) return saved
            val id = XhhSigner.newDeviceId()
            prefs.edit().putString(KEY_DEVICE, id).apply()
            return id
        }

    /** 请求公共参数中携带的 heybox_id。 */
    val heyboxId: String
        get() = profile?.userId?.ifBlank { null } ?: cookies["user_heybox_id"].orEmpty()

    /** UI 判断登录态：以已恢复的账号资料为准。 */
    val isLoggedIn: Boolean get() = profile != null

    fun cookieHeader(): String = synchronized(lock) {
        cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun hasCookie(name: String): Boolean = synchronized(lock) { !cookies[name].isNullOrBlank() }

    /** 处理响应中的 Set-Cookie。 */
    fun applySetCookies(setCookies: List<String>) {
        if (setCookies.isEmpty()) return
        synchronized(lock) {
            val editor = prefs.edit()
            for (raw in setCookies) {
                val parts = raw.split(';')
                val first = parts.firstOrNull()?.trim().orEmpty()
                val eq = first.indexOf('=')
                if (eq <= 0) continue
                val name = first.substring(0, eq).trim()
                val value = first.substring(eq + 1).trim()
                if (name.isBlank()) continue
                val expired = parts.drop(1).any { attr ->
                    val a = attr.trim()
                    a.equals("Max-Age=0", true) || a.startsWith("Max-Age=-", true)
                }
                if (value.isEmpty() || value.equals("deleted", true) || value.equals("null", true) || expired) {
                    cookies.remove(name)
                    editor.remove(COOKIE_PREFIX + name)
                } else {
                    cookies[name] = value
                    putCookiePref(editor, name, value)
                }
            }
            editor.apply()
        }
    }

    /** 直接写入单个 Cookie（验证码登录接口返回 pkey 等凭据时使用）。 */
    fun setCookie(name: String, value: String) {
        if (name.isBlank() || value.isBlank()) return
        synchronized(lock) {
            cookies[name] = value
            prefs.edit().also { putCookiePref(it, name, value) }.apply()
        }
    }

    fun setProfile(value: SessionProfile?): SessionProfile? {
        profile = value
        val editor = prefs.edit()
        if (value == null) {
            editor.remove(KEY_UID).remove(KEY_NAME).remove(KEY_AVATAR).remove(KEY_LOGGED)
        } else {
            editor.putString(KEY_UID, value.userId)
                .putString(KEY_NAME, value.username)
                .putString(KEY_AVATAR, value.avatar)
                .putBoolean(KEY_LOGGED, true)
        }
        editor.apply()
        return value
    }

    private fun loadProfile(): SessionProfile? {
        if (!prefs.getBoolean(KEY_LOGGED, false)) return null
        val uid = prefs.getString(KEY_UID, "").orEmpty()
        if (uid.isBlank() && !prefs.getString(KEY_NAME, "").orEmpty().isNotBlank()) return null
        return SessionProfile(uid, prefs.getString(KEY_NAME, "").orEmpty(), prefs.getString(KEY_AVATAR, "").orEmpty())
    }

    /** 清除服务端会话与本地登录态（保留设备 ID、主题与 tokenid 重新生成）。 */
    fun logoutLocal() {
        synchronized(lock) {
            val editor = prefs.edit()
            cookies.keys.forEach { name ->
                if (name != "x_xhh_tokenid") editor.remove(COOKIE_PREFIX + name)
            }
            cookies.keys.retainAll(setOf("x_xhh_tokenid"))
            val token = generateTokenId()
            cookies["x_xhh_tokenid"] = token
            putCookiePref(editor, "x_xhh_tokenid", token)
            editor.apply()
        }
        setProfile(null)
    }

    fun updateThemeMode(mode: Int) {
        themeMode = mode.coerceIn(0, 2)
        prefs.edit().putInt(KEY_THEME, themeMode).apply()
    }

    /** 写入 Cookie 偏好：优先加密，Keystore 不可用时降级明文（保证功能仍可用）。 */
    private fun putCookiePref(editor: SharedPreferences.Editor, name: String, value: String) {
        val stored = SecretBox.encrypt(value) ?: value
        editor.putString(COOKIE_PREFIX + name, stored)
    }

    /** 本地生成 x_xhh_tokenid：4 段随机 MD5 原始字节 + 0x00，共 65 字节的 Base64。 */
    private fun generateTokenId(): String {
        val md = MessageDigest.getInstance("MD5")
        val random = SecureRandom()
        val bytes = ByteArray(65)
        for (i in 0 until 4) {
            val seed = ByteArray(16)
            random.nextBytes(seed)
            val digest = md.digest(seed)
            System.arraycopy(digest, 0, bytes, i * 16, 16)
        }
        bytes[64] = 0
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_DEVICE = "device_id"
        private const val KEY_UID = "profile_uid"
        private const val KEY_NAME = "profile_name"
        private const val KEY_AVATAR = "profile_avatar"
        private const val KEY_LOGGED = "profile_logged"
        private const val COOKIE_PREFIX = "cookie_"
    }
}
