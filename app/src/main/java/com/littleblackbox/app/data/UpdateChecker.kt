package com.littleblackbox.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** GitHub 最新正式版 Release 信息。 */
data class AppRelease(
    val versionName: String,
    val htmlUrl: String,
    val notes: String,
)

/** 检查 GitHub Releases 是否有比当前安装版本更新的正式版。 */
object UpdateChecker {
    const val REPOSITORY_URL = "https://github.com/lishuocoder/WanJu"
    const val RELEASES_URL = "$REPOSITORY_URL/releases"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/lishuocoder/WanJu/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun latestRelease(): AppRelease? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "WanJu-Android-UpdateChecker")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                if (response.code == 404) return@withContext null
                throw IOException("检查更新失败（HTTP ${response.code}）")
            }
            val body = response.body.string()
            parseLatestRelease(body)
        }
    }

    internal fun parseLatestRelease(body: String): AppRelease? {
        val root = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        if (root.str("draft").toBooleanStrictOrNull() == true) return null
        if (root.str("prerelease").toBooleanStrictOrNull() == true) return null
        val tag = root.str("tag_name").trim().removePrefix("v").removePrefix("V")
        if (tag.isBlank()) return null
        val url = root.str("html_url").ifBlank { RELEASES_URL }
        return AppRelease(
            versionName = tag,
            htmlUrl = url,
            notes = root.str("body"),
        )
    }

    private fun JsonObject.str(name: String): String =
        runCatching { this[name]?.jsonPrimitive?.content.orEmpty() }.getOrDefault("")
}

/**
 * 比较语义化版本号。支持 v 前缀、省略补丁号与预发布后缀；无法识别时按字符串比较。
 * 返回值遵循 Comparator：负数表示 [current] 较旧，0 表示相同，正数表示 [current] 较新。
 */
internal fun compareVersions(current: String, remote: String): Int {
    val left = parseVersion(current)
    val right = parseVersion(remote)
    if (left == null || right == null) {
        return current.trim().removePrefix("v").removePrefix("V")
            .compareTo(remote.trim().removePrefix("v").removePrefix("V"), ignoreCase = true)
    }
    val coreLength = maxOf(left.core.size, right.core.size)
    for (index in 0 until coreLength) {
        val compared = (left.core.getOrElse(index) { 0 })
            .compareTo(right.core.getOrElse(index) { 0 })
        if (compared != 0) return compared
    }
    if (left.preRelease.isEmpty() != right.preRelease.isEmpty()) {
        return if (left.preRelease.isEmpty()) 1 else -1
    }
    for (index in 0 until maxOf(left.preRelease.size, right.preRelease.size)) {
        val a = left.preRelease.getOrNull(index)
        val b = right.preRelease.getOrNull(index)
        if (a == null) return -1
        if (b == null) return 1
        val aNumber = a.toIntOrNull()
        val bNumber = b.toIntOrNull()
        val compared = when {
            aNumber != null && bNumber != null -> aNumber.compareTo(bNumber)
            aNumber != null -> -1
            bNumber != null -> 1
            else -> a.compareTo(b, ignoreCase = true)
        }
        if (compared != 0) return compared
    }
    return 0
}

private val VERSION_PATTERN = Regex(
    """^[vV]?(\d+(?:\.\d+)*)(?:-([0-9A-Za-z.-]+))?(?:\+[0-9A-Za-z.-]+)?$""",
)

private data class ParsedVersion(
    val core: List<Int>,
    val preRelease: List<String>,
)

private fun parseVersion(value: String): ParsedVersion? {
    val match = VERSION_PATTERN.matchEntire(value.trim()) ?: return null
    val core = match.groupValues[1].split('.').map { it.toInt() }
    val preRelease = match.groupValues[2]
        .takeIf { it.isNotBlank() }
        ?.split('.')
        .orEmpty()
    return ParsedVersion(core, preRelease)
}
