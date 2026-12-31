package com.littleblackbox.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** 视频播放器辅助函数测试：时间格式化、倍速循环与标签。 */
class VideoPlayerTest {

    @Test
    fun formatVideoTime_formatsMinutesAndHours() {
        assertEquals("0:00", formatVideoTime(0))
        assertEquals("0:00", formatVideoTime(-5000))
        assertEquals("0:05", formatVideoTime(5_000))
        assertEquals("0:59", formatVideoTime(59_999))
        assertEquals("1:00", formatVideoTime(60_000))
        assertEquals("59:59", formatVideoTime(3_599_000))
        assertEquals("1:00:00", formatVideoTime(3_600_000))
        assertEquals("1:02:03", formatVideoTime(3_723_000))
    }

    @Test
    fun nextVideoSpeed_cyclesThroughSupportedSpeeds() {
        assertEquals(1.25f, nextVideoSpeed(1.0f), 0.0001f)
        assertEquals(1.5f, nextVideoSpeed(1.25f), 0.0001f)
        assertEquals(2.0f, nextVideoSpeed(1.5f), 0.0001f)
        assertEquals(0.75f, nextVideoSpeed(2.0f), 0.0001f)
        assertEquals(1.0f, nextVideoSpeed(0.75f), 0.0001f)
        // 不认识的值回到默认 1.0x
        assertEquals(1.0f, nextVideoSpeed(3.0f), 0.0001f)
    }

    @Test
    fun videoSpeedLabel_formatsSupportedSpeeds() {
        assertEquals("0.75x", videoSpeedLabel(0.75f))
        assertEquals("1.0x", videoSpeedLabel(1.0f))
        assertEquals("1.25x", videoSpeedLabel(1.25f))
        assertEquals("1.5x", videoSpeedLabel(1.5f))
        assertEquals("2.0x", videoSpeedLabel(2.0f))
    }
}
