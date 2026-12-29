package com.littleblackbox.app.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * 保存图片到系统相册：
 * - Android 10+ 走 MediaStore（写入 Pictures/玩聚，无需存储权限）；
 * - Android 9 及以下写入公共 Pictures/玩聚 目录并通知媒体库扫描，需要 WRITE_EXTERNAL_STORAGE 权限（由调用方申请）。
 */
object ImageSaver {
    private const val ALBUM_NAME = "玩聚"

    /** 根据文件头魔数识别图片格式，返回 (扩展名, MIME)；无法识别时按 jpg 处理。 */
    fun detectFormat(bytes: ByteArray): Pair<String, String> {
        fun startsWith(vararg prefix: Int): Boolean {
            if (bytes.size < prefix.size) return false
            return prefix.indices.all { (bytes[it].toInt() and 0xFF) == prefix[it] }
        }
        return when {
            startsWith(0x89, 0x50, 0x4E, 0x47) -> "png" to "image/png"
            startsWith(0x47, 0x49, 0x46, 0x38) -> "gif" to "image/gif"
            startsWith(0x52, 0x49, 0x46, 0x46) && bytes.size >= 12 &&
                bytes[8].toInt() == 'W'.code && bytes[9].toInt() == 'E'.code &&
                bytes[10].toInt() == 'B'.code && bytes[11].toInt() == 'P'.code -> "webp" to "image/webp"
            else -> "jpg" to "image/jpeg"
        }
    }

    /**
     * 保存图片字节到相册，成功返回生成的文件名；失败抛出 [IOException]。
     * 调用方需保证已具备所需权限（Android 9 及以下的存储权限）。
     */
    suspend fun saveToGallery(
        context: Context,
        bytes: ByteArray,
        fileNamePrefix: String = "wanju",
    ): String = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) throw IOException("图片内容为空")
        val (ext, mime) = detectFormat(bytes)
        val name = "${fileNamePrefix}_${System.currentTimeMillis()}.$ext"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM_NAME")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法创建相册文件")
            try {
                val out = resolver.openOutputStream(uri) ?: throw IOException("无法写入相册文件")
                out.use {
                    it.write(bytes)
                    it.flush()
                }
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            } catch (e: Exception) {
                // 写入失败时尽量清理半成品记录，清理失败不影响向上抛出的原始异常
                try {
                    resolver.delete(uri, null, null)
                } catch (_: Exception) {
                }
                throw if (e is IOException) e else IOException(e.message ?: "保存图片失败", e)
            }
            name
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), ALBUM_NAME)
            if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建相册目录")
            val file = File(dir, name)
            file.writeBytes(bytes)
            MediaScannerConnection.scanFile(context.applicationContext, arrayOf(file.absolutePath), arrayOf(mime), null)
            name
        }
    }
}
