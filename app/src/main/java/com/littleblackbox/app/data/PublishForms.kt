package com.littleblackbox.app.data

import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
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
 * 图文帖发布设置（枚举对齐网页端发帖页 getPostParams）：
 * - viewLimit：所有人可见=1 / 仅粉丝可见=2 / 仅自己可见=3；
 * - postType：无=1 / web投稿=2（=2 时才附带 postPlan 与 thumb）；
 * - original：转载=0 / 原创=1；declaration：原创为「转载权限」(0/1/2)，转载为「转载声明」(0/1/2)；
 * - original=0 时必须提供转载来源：普通来源填 [source]，站内来源填 [intrasiteSourceLinkId]；
 * - extraDeclaration：其他声明，取 topic/index 的 extra_declaration_choice[].key，可空；
 * - hashtags：关联话题名（纯名称，提交为 JSON 字符串数组，无 # 前缀）；
 * - scheduleTs：定时发布时间戳（秒），0 表示立即发布。
 */
data class LinkPostSettings(
    val hashtags: List<String> = emptyList(),
    val viewLimit: Int = 1,
    val postType: Int = 1,
    val postPlan: String = "",
    val thumb: String = "",
    val original: Int = 1,
    val declaration: Int = 0,
    val source: String = "",
    val transInSite: Boolean = false,
    val intrasiteSourceLinkId: String = "",
    val extraDeclaration: Int? = null,
    val scheduleTs: Long = 0L,
)

/**
 * 图文帖提交表单，字段依据网页端发帖逻辑（editor chunk 的 getPostParams + reduce 过滤空值）：
 * - text 为内容段 JSON 数组（正文段在前，图片段在后，图片带 url / width / height）；
 *   **无文字且无图片时网页端 text 为空串并被过滤，不发送该字段**（发 "[]" 会被服务端判「缺失参数」）；
 * - title / desc 为空时同样不发送（网页端 `Q != null && Q !== ""` 才保留）；
 * - 未选社区时网页端回退默认社区「新动态分区」（topic_ids=58144），此 link_tag 为 28（新动态分区），
 *   否则普通图文帖 link_tag=27；
 * - draft=true 时追加 draft=1 保存草稿；正式发布时不带 draft（与网页端 `...k?{draft:1}:{}` 一致）；
 * - 编辑模式（editLinkId 非空）追加 edit=1 与 link_id，复用同一个提交接口（草稿发布/继续编辑同一路径）。
 * - 注意：该接口为写接口，必须带网页端 v16 `_rnd` 签名（XhhClient rnd=true），否则服务端返回「缺失参数」。
 */
internal fun buildLinkPostForm(
    title: String,
    content: String,
    images: List<UploadedImage>,
    topicIds: List<Long>,
    editLinkId: Long? = null,
    settings: LinkPostSettings = LinkPostSettings(),
    draft: Boolean = false,
): Map<String, String> {
    val segments = buildJsonArray {
        if (content.isNotBlank()) {
            add(
                buildJsonObject {
                    put("type", "text")
                    put("text", content)
                },
            )
        }
        images.forEach { image ->
            add(
                buildJsonObject {
                    put("type", "img")
                    put("url", image.url)
                    put("width", image.width)
                    put("height", image.height)
                },
            )
        }
    }
    val hashtags = buildJsonArray {
        settings.hashtags.map { it.trim().trimStart('#').trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .forEach { add(it) }
    }
    val effectiveTopicIds = topicIds.joinToString(",").ifBlank { NEW_DYNAMIC_TOPIC_ID }
    val linkTag = if (effectiveTopicIds == NEW_DYNAMIC_TOPIC_ID) "28" else "27"
    return linkedMapOf(
        "link_tag" to linkTag,
        "words_count" to content.length.toString(),
        "topic_ids" to effectiveTopicIds,
        "hashtags" to hashtags.toString(),
        "schedule_ts" to settings.scheduleTs.coerceAtLeast(0L).toString(),
        "view_limit" to settings.viewLimit.toString(),
        "post_type" to settings.postType.toString(),
        "original" to settings.original.toString(),
        "declaration" to settings.declaration.toString(),
    ).apply {
        if (draft) put("draft", "1")
        if (content.isNotBlank() || images.isNotEmpty()) put("text", segments.toString())
        if (title.isNotBlank()) put("title", title)
        val desc = content.take(100)
        if (desc.isNotBlank()) put("desc", desc)
        if (settings.postType == 2) {
            if (settings.postPlan.isNotBlank()) put("post_plan", settings.postPlan)
            if (settings.thumb.isNotBlank()) put("thumb", settings.thumb)
        }
        settings.extraDeclaration?.let { put("extra_declaration", it.toString()) }
        if (settings.original == 0) {
            if (settings.transInSite) {
                val linkId = settings.intrasiteSourceLinkId.trim()
                if (linkId.isNotEmpty()) put("intrasite_source_link_id", linkId)
            } else {
                val source = settings.source.trim()
                if (source.isNotEmpty()) put("source", source)
            }
        }
        if (editLinkId != null && editLinkId > 0L) {
            put("edit", "1")
            put("link_id", editLinkId.toString())
        }
    }
}

/** 网页端未选社区时图文帖的默认社区：新动态分区（topic_ids=58144，link_tag=28）。 */
internal const val NEW_DYNAMIC_TOPIC_ID = "58144"

private val INTRASITE_LINK_PATH_REGEX = Regex("""/app/bbs/link/([^?]+)""")
private val INTRASITE_LINK_ID_REGEX = Regex("""link_id=([^&]+)""")

/**
 * 从站内内容链接提取 link_id（对齐网页端校验规则）：
 * 支持 `https://www.xiaoheihe.cn/app/bbs/link/123456` 路径形式与 `...?link_id=123456` 查询形式。
 * 无法识别时返回 null（网页端会提示「请输入正确的站内内容链接」）。
 */
fun extractIntrasiteLinkId(raw: String): String? {
    val input = raw.trim()
    if (input.isEmpty()) return null
    val match = INTRASITE_LINK_PATH_REGEX.find(input) ?: INTRASITE_LINK_ID_REGEX.find(input) ?: return null
    val id = match.groupValues[1].substringBefore('&').substringBefore('?').trim()
    return id.takeIf { it.isNotEmpty() }
}
