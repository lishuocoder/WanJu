package com.littleblackbox.app.data

import java.io.File
import java.security.MessageDigest

/**
 * GET 接口响应缓存：以「路径 + 业务参数 + 当前账号」的摘要为文件名，把成功响应的 JSON 原文写入磁盘。
 * 网络不可用时由 [XhhClient] 回退读取最近一次缓存（默认 7 天内有效），让首页、话题、搜索结果等在断网时仍能看到上次内容。
 * 仅缓存只读 GET 接口的成功响应；登录失效、风控验证码等业务错误不会写入也不会回退到缓存。
 */
class ResponseCache(
    private val dir: File,
    private val maxAgeMs: Long = DEFAULT_MAX_AGE_MS,
    private val maxFiles: Int = DEFAULT_MAX_FILES,
) {
    private val lock = Any()

    /** 计算缓存 key：业务参数按名称排序，保证同一请求的参数顺序不同也能命中同一份缓存。 */
    fun key(path: String, params: Map<String, Any?>, uid: String): String {
        val normalized = params.entries
            .filter { it.value != null }
            .sortedBy { it.key }
            .joinToString("&") { "${it.key}=${it.value}" }
        val raw = "$path\n$normalized\n$uid"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** 写入成功响应原文（临时文件 + 重命名，避免写一半被读到）。 */
    fun write(key: String, body: String) {
        synchronized(lock) {
            runCatching {
                if (!dir.exists()) dir.mkdirs()
                val target = File(dir, key)
                val temp = File(dir, "$key.tmp")
                temp.writeText(body, Charsets.UTF_8)
                if (!temp.renameTo(target)) {
                    target.writeText(body, Charsets.UTF_8)
                    temp.delete()
                }
                prune(keepKey = key)
            }
        }
    }

    /** 读取缓存；不存在、已过期或已损坏时返回 null。 */
    fun read(key: String): String? = synchronized(lock) {
        runCatching {
            val file = File(dir, key)
            if (!file.isFile) return@runCatching null
            if (System.currentTimeMillis() - file.lastModified() > maxAgeMs) {
                file.delete()
                return@runCatching null
            }
            file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /** 缓存文件数量超过上限时，删除最久未更新的文件（保留刚写入的那份）。 */
    private fun prune(keepKey: String) {
        val files = dir.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") } ?: return
        if (files.size <= maxFiles) return
        files.filter { it.name != keepKey }
            .sortedBy { it.lastModified() }
            .take(files.size - maxFiles)
            .forEach { it.delete() }
    }

    companion object {
        const val DEFAULT_MAX_AGE_MS: Long = 7L * 24 * 60 * 60 * 1000
        const val DEFAULT_MAX_FILES: Int = 300
    }
}
