package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ResponseCacheTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun cache(maxAgeMs: Long = ResponseCache.DEFAULT_MAX_AGE_MS, maxFiles: Int = ResponseCache.DEFAULT_MAX_FILES) =
        ResponseCache(temp.root, maxAgeMs = maxAgeMs, maxFiles = maxFiles)

    @Test
    fun writeThenRead_returnsSameBody() {
        val c = cache()
        val key = c.key("/bbs/app/feeds", mapOf("offset" to 0, "limit" to 20), "1001")
        c.write(key, """{"status":"ok","result":{"ok":true}}""")
        assertEquals("""{"status":"ok","result":{"ok":true}}""", c.read(key))
    }

    @Test
    fun read_missingOrExpiredReturnsNull() {
        val c = cache(maxAgeMs = 1_000)
        assertNull(c.read("missing-key"))

        val key = c.key("/bbs/app/feeds", emptyMap(), "1001")
        c.write(key, """{"status":"ok"}""")
        assertEquals("""{"status":"ok"}""", c.read(key))

        // 把文件时间改成 10 秒前，超过 1 秒有效期
        val file = java.io.File(temp.root, key)
        assertTrue(file.setLastModified(System.currentTimeMillis() - 10_000))
        assertNull(c.read(key))
        assertTrue(!file.exists())
    }

    @Test
    fun key_ignoresParamOrderButSeparatesPathParamsAndAccount() {
        val c = cache()
        val a = c.key("/path", mapOf("a" to 1, "b" to "x"), "u1")
        val b = c.key("/path", mapOf("b" to "x", "a" to 1), "u1")
        assertEquals(a, b)
        assertNotEquals(a, c.key("/path2", mapOf("a" to 1, "b" to "x"), "u1"))
        assertNotEquals(a, c.key("/path", mapOf("a" to 2, "b" to "x"), "u1"))
        assertNotEquals(a, c.key("/path", mapOf("a" to 1, "b" to "x"), "u2"))
        // null 参数与缺省参数等价
        assertEquals(a, c.key("/path", mapOf("a" to 1, "b" to "x", "c" to null), "u1"))
    }

    @Test
    fun write_prunesOldFilesAndKeepsLatest() {
        val c = cache(maxFiles = 3)
        val keys = (1..6).map { c.key("/path", mapOf("page" to it), "u1") }
        keys.forEachIndexed { index, key ->
            c.write(key, """{"status":"ok","page":$index}""")
        }
        val files = temp.root.listFiles { f -> f.isFile && !f.name.endsWith(".tmp") }!!
        assertTrue("expected <= 3 files, got ${files.size}", files.size <= 3)
        // 最后一次写入的一定保留
        assertTrue(c.read(keys.last()) != null)
    }
}
