package com.littleblackbox.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** 统一业务异常。 */
class XhhException(val kind: Kind, message: String) : Exception(message) {
    enum class Kind { LOGIN_REQUIRED, CAPTCHA, API, NETWORK }
}

/** 未解包的原始响应（保留 status / msg / result 与完整顶层 JSON），用于登录流程等需要判断状态码的场景。 */
data class XhhResponse(
    val status: String,
    val msg: String,
    val result: JsonObject?,
    val root: JsonObject,
)

/**
 * 小黑盒网页端 API 客户端：
 * - 自动附加公共查询参数与 hkey 签名（失败时按 ±1 秒偏移重试一次）
 * - 自动维护 Cookie（登录态）
 * - 统一解析 {status, msg, result} 响应信封；部分接口数据直接在顶层，可用 [getRoot] 读取
 */
class XhhClient(private val session: SessionStore, private val cache: ResponseCache? = null) {
    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private data class Envelope(val status: String, val msg: String, val result: JsonObject?, val root: JsonObject)

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun buildQuery(
        path: String,
        params: Map<String, Any?>,
        offset: Long,
        includeHeyboxId: Boolean,
        rnd: Boolean,
    ): String {
        val time = System.currentTimeMillis() / 1000
        val nonce = XhhSigner.randomNonce(time)
        val pairs = ArrayList<Pair<String, String>>(24)
        fun add(k: String, v: String) {
            pairs.add(k to v)
        }
        if (rnd) {
            // 网页写接口（评论创建）专用参数集，严格对齐官网平台参数 + v16 _rnd：
            // app=heybox、x_client_type=web、x_app=heybox_website、web_version=3.0，并携带
            // device_id（网页指纹 visitorId，32 位十六进制）；hkey 使用 ts+1，
            // 而 _rnd 明文时间取 _time 原值（ts），路径自动补尾斜杠。
            add("app", "heybox")
            if (includeHeyboxId) {
                val uid = session.heyboxId
                if (uid.isNotBlank()) add("heybox_id", uid)
            }
            add("os_type", "web")
            add("x_app", "heybox_website")
            add("x_client_type", "web")
            add("x_os_type", "Windows")
            add("web_version", "3.0")
            add("device_id", session.deviceId)
            add("client_type", "web")
            add("version", "999.0.4")
            add("hkey", XhhSigner.hkey(path, time + offset, nonce))
            add("_time", time.toString())
            add("nonce", nonce)
            add("_rnd", XhhSigner.rndValueV16(time, nonce, path))
            params.forEach { (k, v) ->
                if (v != null) add(k, v.toString())
            }
            return pairs.joinToString("&") { "${encode(it.first)}=${encode(it.second)}" }
        }
        add("os_type", "web")
        add("app", "web")
        add("client_type", "web")
        add("version", "999.0.4")
        add("web_version", "2.5")
        add("x_client_type", "web")
        add("x_app", "heybox_website")
        add("x_os_type", "Windows")
        add("device_info", "Chrome")
        add("device_id", session.deviceId)
        add("hkey", XhhSigner.hkey(path, time + offset, nonce))
        add("_time", time.toString())
        add("nonce", nonce)
        add("_notip", "true")
        if (includeHeyboxId) {
            val uid = session.heyboxId
            if (uid.isNotBlank()) add("heybox_id", uid)
        }
        params.forEach { (k, v) ->
            if (v != null) add(k, v.toString())
        }
        return pairs.joinToString("&") { "${encode(it.first)}=${encode(it.second)}" }
    }

    /**
     * 发起请求：
     * - GET：业务参数 [queryParams] 拼到查询串；
     * - POST：业务参数 [bodyParams] 放入表单体，[queryParams] 以查询串传递（如验证码登录接口的 code）。
     */
    private suspend fun execute(
        method: String,
        path: String,
        queryParams: Map<String, Any?>,
        bodyParams: Map<String, Any?>,
        offset: Long,
        includeHeyboxId: Boolean,
        rnd: Boolean,
    ): Envelope = withContext(Dispatchers.IO) {
        val query = buildQuery(path, queryParams, offset, includeHeyboxId, rnd)
        val url = "$BASE_URL$path?$query"
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.xiaoheihe.cn/")
            .header("Origin", "https://www.xiaoheihe.cn")
            .header("Accept", "application/json, text/plain, */*")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            // 与 UA（Chrome/131, Windows）保持一致的浏览器指纹头：真实网页 XHR 必带 sec-ch-ua / sec-fetch-*，
            // 缺了它们会形成「UA 说是 Chrome、头却不像 Chrome」的低仿特征，容易被风控标记
            .header("sec-ch-ua", "\"Chromium\";v=\"131\", \"Not_A Brand\";v=\"24\", \"Google Chrome\";v=\"131\"")
            .header("sec-ch-ua-mobile", "?0")
            .header("sec-ch-ua-platform", "\"Windows\"")
            .header("sec-fetch-dest", "empty")
            .header("sec-fetch-mode", "cors")
            .header("sec-fetch-site", "same-site")
        val cookie = session.cookieHeader()
        if (cookie.isNotBlank()) builder.header("Cookie", cookie)
        if (method == "POST") {
            val form = FormBody.Builder()
            bodyParams.forEach { (k, v) ->
                if (v != null) form.add(k, v.toString())
            }
            builder.post(form.build())
        } else {
            builder.get()
        }
        // 只读 GET 且带账号维度的请求才走响应缓存（扫码轮询等接口不缓存）
        val cacheKey = if (cache != null && method == "GET" && includeHeyboxId) {
            cache.key(path, queryParams, session.heyboxId)
        } else {
            null
        }
        try {
            http.newCall(builder.build()).execute().use { response ->
                val bodyText = response.body.string()
                session.applySetCookies(response.headers("Set-Cookie"))
                val root = runCatching {
                    json.parseToJsonElement(bodyText) as? JsonObject
                }.getOrNull()
                    ?: throw XhhException(XhhException.Kind.API, "服务器返回了无法解析的内容（HTTP ${response.code}）")
                // 仅缓存业务成功的响应；登录失效 / 风控验证码等错误不写入缓存
                if (cacheKey != null && root.str("status") == "ok") {
                    cache?.write(cacheKey, bodyText)
                }
                Envelope(
                    status = root.str("status"),
                    msg = root.str("msg"),
                    result = root.obj("result"),
                    root = root,
                )
            }
        } catch (e: XhhException) {
            throw e
        } catch (e: Exception) {
            // 网络异常（断网 / 超时等）时回退到最近一次成功的响应缓存，让离线时仍能看到上次内容
            if (cacheKey != null) {
                val cachedBody = cache?.read(cacheKey)
                if (cachedBody != null) {
                    val root = runCatching {
                        json.parseToJsonElement(cachedBody) as? JsonObject
                    }.getOrNull()
                    if (root != null) {
                        return@withContext Envelope(
                            status = root.str("status"),
                            msg = root.str("msg"),
                            result = root.obj("result"),
                            root = root,
                        )
                    }
                }
            }
            throw XhhException(XhhException.Kind.NETWORK, "网络异常，请检查网络后重试（${e.message ?: e.javaClass.simpleName}）")
        }
    }

    private fun looksLikeSignError(msg: String): Boolean {
        val m = msg.lowercase()
        return m.contains("hkey") || m.contains("签名") || m.contains("sign") ||
            m.contains("time") || m.contains("nonce") || m.contains("过期")
    }

    private suspend fun request(
        method: String,
        path: String,
        queryParams: Map<String, Any?>,
        bodyParams: Map<String, Any?>,
        offset: Long,
        includeHeyboxId: Boolean,
        rnd: Boolean,
    ): Envelope {
        val first = execute(method, path, queryParams, bodyParams, offset, includeHeyboxId, rnd)
        if (first.status == "failed" && looksLikeSignError(first.msg)) {
            // 服务端容忍 ±1 秒签名时间戳偏差，失败时换一个偏移重试一次
            return execute(method, path, queryParams, bodyParams, 1L - offset, includeHeyboxId, rnd)
        }
        return first
    }

    private fun unwrap(env: Envelope): JsonObject = when (env.status) {
        "ok" -> env.result ?: env.root
        "login", "lack_token" -> throw XhhException(XhhException.Kind.LOGIN_REQUIRED, "请先登录小黑盒账号")
        // show_captcha 既可能出现在匿名读取（帖子详情等），也可能出现在已登录的写操作（评论 / 点赞等）。
        // 这里不预设场景，由上层按 Kind.CAPTCHA 决定文案；默认只透出服务端原话。
        "show_captcha" -> throw XhhException(
            XhhException.Kind.CAPTCHA,
            env.msg.ifBlank { "操作需要完成人机验证" },
        )
        else -> throw XhhException(XhhException.Kind.API, env.msg.ifBlank { "请求失败：${env.status.ifBlank { "unknown" }}" })
    }

    /** GET 请求，成功返回 result 对象；失败抛出 [XhhException]。 */
    suspend fun get(
        path: String,
        params: Map<String, Any?> = emptyMap(),
        offset: Long = 0,
        includeHeyboxId: Boolean = true,
        rnd: Boolean = false,
    ): JsonObject {
        val env = request("GET", path, params, emptyMap(), offset, includeHeyboxId, rnd)
        return unwrap(env)
    }

    /** GET 请求，成功返回完整顶层 JSON（适用于数据不在 result 里的接口，如关注列表）。 */
    suspend fun getRoot(
        path: String,
        params: Map<String, Any?> = emptyMap(),
        offset: Long = 0,
        includeHeyboxId: Boolean = true,
        rnd: Boolean = false,
    ): JsonObject {
        val env = request("GET", path, params, emptyMap(), offset, includeHeyboxId, rnd)
        return unwrap(env)
    }

    /** POST 请求（表单体），业务参数放在表单体中。 */
    suspend fun post(
        path: String,
        params: Map<String, Any?> = emptyMap(),
        offset: Long = 0,
        rnd: Boolean = false,
    ): JsonObject {
        val env = request("POST", path, emptyMap(), params, offset, true, rnd)
        return unwrap(env)
    }

    /**
     * POST 请求并返回原始响应（不解包），同时支持查询串参数与表单体参数。
     * 用于 /account/get_login_code/、/account/login_code/ 等需要读取 status / msg 的接口。
     */
    suspend fun postForResponse(
        path: String,
        query: Map<String, Any?> = emptyMap(),
        body: Map<String, Any?> = emptyMap(),
        offset: Long = 0,
        includeHeyboxId: Boolean = true,
        rnd: Boolean = false,
    ): XhhResponse {
        val env = request("POST", path, query, body, offset, includeHeyboxId, rnd)
        return XhhResponse(env.status, env.msg, env.result, env.root)
    }

    /**
     * 直接向对象存储（腾讯云 COS）发起 PUT 请求上传原始字节。
     * 注意：不带小黑盒公共查询参数、签名与 Cookie，也不做 JSON 解包；仅返回 HTTP 状态码。
     */
    suspend fun putBytes(
        url: String,
        body: ByteArray,
        contentType: String,
        headers: Map<String, String> = emptyMap(),
    ): Int = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .put(body.toRequestBody(contentType.toMediaTypeOrNull()))
        headers.forEach { (k, v) -> builder.header(k, v) }
        try {
            http.newCall(builder.build()).execute().use { it.code }
        } catch (e: XhhException) {
            throw e
        } catch (e: Exception) {
            throw XhhException(XhhException.Kind.NETWORK, "图片上传失败，请检查网络后重试（${e.message ?: e.javaClass.simpleName}）")
        }
    }

    /**
     * 下载图片等二进制资源：不附加小黑盒公共参数、签名与 Cookie，直接按原 URL 拉取字节。
     * 失败时抛出 [XhhException]（网络异常为 NETWORK，HTTP 非 2xx 为 API）。
     */
    suspend fun getBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://www.xiaoheihe.cn/")
            .header("Accept", "image/*,*/*;q=0.8")
            .get()
        try {
            http.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    throw XhhException(XhhException.Kind.API, "图片下载失败（HTTP ${response.code}）")
                }
                response.body.bytes()
            }
        } catch (e: XhhException) {
            throw e
        } catch (e: Exception) {
            throw XhhException(XhhException.Kind.NETWORK, "图片下载失败，请检查网络后重试（${e.message ?: e.javaClass.simpleName}）")
        }
    }

    /** 轮询扫码状态。扫码成功的标志是服务端下发 user_pkey Cookie。 */
    suspend fun pollQrState(qrParams: Map<String, String>): QrPollResult {
        val env = request("GET", QR_STATE_PATH, qrParams, emptyMap(), 0, false, false)
        val loggedIn = session.hasCookie("user_pkey")
        val result = env.result
        val err = result?.str("error").orEmpty()
        val errMsg = result?.str("error_msg").orEmpty()
        return QrPollResult(
            error = err.ifBlank { if (loggedIn) "ok" else env.status },
            errorMsg = errMsg.ifBlank { env.msg },
            loggedIn = loggedIn,
        )
    }

    companion object {
        const val BASE_URL = "https://api.xiaoheihe.cn"
        const val QR_STATE_PATH = "/account/qr_state/"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
