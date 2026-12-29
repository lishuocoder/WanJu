package com.littleblackbox.app.data

import kotlinx.serialization.json.put

/** 已上传到小黑盒图床的图片（URL 与原始宽高，发帖时写入 text 段）。 */
data class UploadedImage(val url: String, val width: Int, val height: Int)

/** 待上传图片的原始字节与元信息。 */
data class ImagePayload(
    val bytes: ByteArray,
    val fileName: String,
    val mime: String,
    val width: Int,
    val height: Int,
)

/**
 * 图文帖（link_tag=27）提交表单，字段依据网页端发帖逻辑：
 * text 为内容段 JSON 数组（正文段在前，图片段在后，图片带 url / width / height）。
 * 编辑模式（editLinkId 非空）追加 edit=1 与 link_id，复用同一个提交接口。
 */
internal fun buildLinkPostForm(
    title: String,
    content: String,
    images: List<UploadedImage>,
    topicIds: List<Long>,
    editLinkId: Long? = null,
): Map<String, String> {
    val segments = kotlinx.serialization.json.buildJsonArray {
        if (content.isNotBlank()) {
            add(
                kotlinx.serialization.json.buildJsonObject {
                    put("type", "text")
                    put("text", content)
                },
            )
        }
        images.forEach { image ->
            add(
                kotlinx.serialization.json.buildJsonObject {
                    put("type", "img")
                    put("url", image.url)
                    put("width", image.width)
                    put("height", image.height)
                },
            )
        }
    }
    return linkedMapOf(
        "link_tag" to "27",
        "text" to segments.toString(),
        "title" to title,
        "desc" to content.take(100),
        "words_count" to content.length.toString(),
        "topic_ids" to topicIds.joinToString(","),
        "hashtags" to "[]",
        "schedule_ts" to "0",
        "view_limit" to "1",
        "post_type" to "1",
        "original" to "1",
        "declaration" to "0",
    ).apply {
        if (editLinkId != null && editLinkId > 0L) {
            put("edit", "1")
            put("link_id", editLinkId.toString())
        }
    }
}
