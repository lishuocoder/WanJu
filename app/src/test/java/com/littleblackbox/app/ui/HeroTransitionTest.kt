package com.littleblackbox.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 一镜到底转场透明度曲线测试：正文与容器在不同进度下的淡入 / 淡出时机。 */
class HeroTransitionTest {

    @Test
    fun heroContentAlpha_enter_staysHiddenUntilContainerStartsExpanding() {
        assertEquals(0f, heroContentAlpha(0f, exiting = false), 0f)
        assertEquals(0f, heroContentAlpha(0.18f, exiting = false), 0.0001f)
        // 展开到一半左右时正文已经部分可见
        val mid = heroContentAlpha(0.4f, exiting = false)
        assertTrue("中途正文应已开始淡入", mid > 0f && mid < 1f)
        assertEquals(1f, heroContentAlpha(0.65f, exiting = false), 0.0001f)
        assertEquals(1f, heroContentAlpha(1f, exiting = false), 0f)
    }

    @Test
    fun heroContentAlpha_exit_fadesOutEarlyThenStaysHidden() {
        // 退场一开始正文完全可见，与入场结束时的状态衔接
        assertEquals(1f, heroContentAlpha(1f, exiting = true), 0f)
        // 剩余收缩进度超过 45% 后正文已完全淡出，剩下空容器继续收缩
        assertEquals(0f, heroContentAlpha(0.5f, exiting = true), 0f)
        assertEquals(0f, heroContentAlpha(0f, exiting = true), 0f)
        // 中途处于淡出过程中
        val mid = heroContentAlpha(0.8f, exiting = true)
        assertTrue("中途正文应处于淡出过程中", mid > 0f && mid < 1f)
    }

    @Test
    fun heroContentAlpha_isMonotonic() {
        var prevEnter = -1f
        for (i in 0..100) {
            val v = heroContentAlpha(i / 100f, exiting = false)
            assertTrue("入场正文透明度应单调不减", v >= prevEnter)
            prevEnter = v
        }
        var prevExit = 2f
        for (i in 100 downTo 0) {
            val v = heroContentAlpha(i / 100f, exiting = true)
            assertTrue("退场正文透明度应随进度回退单调不增", v <= prevExit)
            prevExit = v
        }
    }

    @Test
    fun heroContainerAlpha_crossfadesOnlyAtStartAndEnd() {
        // 入场：最开始透明（露出底层卡片），很快完全不透明
        assertEquals(0f, heroContainerAlpha(0f, exiting = false), 0f)
        assertEquals(1f, heroContainerAlpha(0.14f, exiting = false), 0.0001f)
        assertEquals(1f, heroContainerAlpha(0.5f, exiting = false), 0f)
        assertEquals(1f, heroContainerAlpha(1f, exiting = false), 0f)
        // 退场：大部分时间不透明，最后淡出交还卡片
        assertEquals(1f, heroContainerAlpha(1f, exiting = true), 0f)
        assertEquals(1f, heroContainerAlpha(0.16f, exiting = true), 0.0001f)
        assertEquals(0f, heroContainerAlpha(0f, exiting = true), 0f)
        val mid = heroContainerAlpha(0.08f, exiting = true)
        assertTrue("结尾应处于淡出过程中", mid > 0f && mid < 1f)
    }
}
