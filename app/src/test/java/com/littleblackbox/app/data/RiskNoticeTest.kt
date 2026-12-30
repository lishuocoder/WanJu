package com.littleblackbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskNoticeTest {
    @Test
    fun `shows on fresh install`() {
        assertTrue(RiskNoticeStore.shouldShow(null, "1.1.3#5", 0L, 1_700_000_000_000L))
    }

    @Test
    fun `shows after upgrade to a new version`() {
        assertTrue(RiskNoticeStore.shouldShow("1.1.3#5", "1.1.4#6", 1_700_000_000_000L, 1_700_000_100_000L))
    }

    @Test
    fun `shows after only version code changed`() {
        assertTrue(RiskNoticeStore.shouldShow("1.1.3#5", "1.1.3#6", 1_700_000_000_000L, 1_700_000_000_000L))
    }

    @Test
    fun `hides after confirmed for the same installation`() {
        assertFalse(RiskNoticeStore.shouldShow("1.1.3#5", "1.1.3#5", 1_700_000_000_000L, 1_700_000_000_000L))
    }

    @Test
    fun `shows again after reinstalling the same version`() {
        assertTrue(RiskNoticeStore.shouldShow("1.1.3#5", "1.1.3#5", 1_700_000_000_000L, 1_700_000_999_000L))
    }

    @Test
    fun `shows when previous record has no install time`() {
        // 旧版只记录了版本号、没有安装时间：同版本也要再弹一次，之后补记安装时间
        assertTrue(RiskNoticeStore.shouldShow("1.1.3#5", "1.1.3#5", 0L, 1_700_000_000_000L))
    }

    @Test
    fun `does not show when version key is blank`() {
        assertFalse(RiskNoticeStore.shouldShow(null, "", 0L, 1L))
        assertFalse(RiskNoticeStore.shouldShow("1.1.3#5", " ", 1L, 1L))
    }

    @Test
    fun `builds version key from name and code`() {
        assertEquals("1.1.3#5", RiskNoticeStore.versionKey("1.1.3", 5L))
        assertEquals("1.1.3#5", RiskNoticeStore.versionKey(" 1.1.3 ", 5L))
        assertEquals("", RiskNoticeStore.versionKey(" ", 5L))
    }
}
