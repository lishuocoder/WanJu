package com.littleblackbox.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 读取用户选中的图片：完整字节用于上传，宽高由 BitmapFactory 解析（失败回退 600x400），
 * MIME 优先取 ContentResolver，其次按文件名推断。
 */
suspend fun readImagePayload(context: Context, uri: Uri): ImagePayload? = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        ?: return@withContext null
    if (bytes.isEmpty()) return@withContext null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds) }
    val width = bounds.outWidth.takeIf { it > 0 } ?: 600
    val height = bounds.outHeight.takeIf { it > 0 } ?: 400

    var displayName = ""
    runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) displayName = cursor.getString(index).orEmpty()
            }
        }
    }
    val resolvedMime = resolver.getType(uri)
        ?.takeIf { it.startsWith("image/") }
        ?: mimeFromName(displayName)
    val mime = resolvedMime
    val extension = when (mime) {
        "image/jpeg" -> "jpg"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        else -> "png"
    }
    val fileName = when {
        displayName.isBlank() -> "image_${System.currentTimeMillis()}.$extension"
        !displayName.contains('.') -> "$displayName.$extension"
        else -> displayName
    }
    ImagePayload(bytes = bytes, fileName = fileName, mime = mime, width = width, height = height)
}

private fun mimeFromName(name: String): String {
    val lower = name.lowercase()
    return when {
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
        lower.endsWith(".gif") -> "image/gif"
        lower.endsWith(".webp") -> "image/webp"
        else -> "image/png"
    }
}
