package com.littleblackbox.app.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

internal fun JsonObject.str(key: String, def: String = ""): String = when (val v = this[key]) {
    null, is JsonNull -> def
    is JsonPrimitive -> v.content
    else -> def
}

internal fun JsonObject.long(key: String, def: Long = 0L): Long = when (val v = this[key]) {
    null, is JsonNull -> def
    is JsonPrimitive -> v.content.toLongOrNull() ?: v.content.toDoubleOrNull()?.toLong() ?: def
    else -> def
}

internal fun JsonObject.int(key: String, def: Int = 0): Int = long(key, def.toLong()).toInt()

internal fun JsonObject.bool(key: String, def: Boolean = false): Boolean = when (val v = this[key]) {
    null, is JsonNull -> def
    is JsonPrimitive -> {
        val c = v.content.trim()
        when {
            c.equals("true", true) -> true
            c.equals("false", true) -> false
            else -> c.toDoubleOrNull()?.let { it != 0.0 } ?: def
        }
    }
    else -> def
}

internal fun JsonArray.objects(): List<JsonObject> = filterIsInstance<JsonObject>()

/** 把 JSON 数组按字符串读取（兼容数字/字符串混排）。 */
internal fun JsonArray.strings(): List<String> = mapNotNull { el ->
    (el as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
}
