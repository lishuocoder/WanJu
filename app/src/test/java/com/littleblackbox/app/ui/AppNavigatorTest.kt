package com.littleblackbox.app.ui

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 回退栈导航器 [AppNavigator] 的入栈 / 出栈 / 替换行为与切换动画状态测试。 */
class AppNavigatorTest {

    private fun newStack(): SnapshotStateList<Screen> = mutableStateListOf()

    @Test
    fun push_appendsToTopAndPopRemovesTop() {
        val stack = newStack()
        val navigator = AppNavigator(stack)

        navigator.push(Screen.Post(1L))
        navigator.push(Screen.Topic(2L, "话题"))
        assertEquals(listOf(Screen.Post(1L), Screen.Topic(2L, "话题")), stack.toList())

        navigator.pop()
        assertEquals(listOf(Screen.Post(1L)), stack.toList())
        navigator.pop()
        assertTrue(stack.isEmpty())
    }

    @Test
    fun pop_onEmptyStack_doesNothing() {
        val stack = newStack()
        val navigator = AppNavigator(stack)

        navigator.pop()

        assertTrue(stack.isEmpty())
    }

    @Test
    fun clearStackOnPush_replacesPreviousHierarchyWithNewScreen() {
        val stack = newStack()
        // 平行窗口模式下左侧列表使用的导航器：每次点击新内容都从干净的栈开始
        val listNavigator = AppNavigator(stack, clearStackOnPush = true)

        listNavigator.push(Screen.Post(1L))
        listNavigator.push(Screen.Topic(2L, "话题"))
        listNavigator.push(Screen.Post(3L))

        assertEquals(listOf(Screen.Post(3L)), stack.toList())
    }

    @Test
    fun defaultNavigator_keepsHierarchyOnPush() {
        val stack = newStack()
        val navigator = AppNavigator(stack)

        navigator.push(Screen.Topic(2L, "话题"))
        navigator.push(Screen.Post(3L))

        assertEquals(listOf(Screen.Topic(2L, "话题"), Screen.Post(3L)), stack.toList())
    }

    @Test
    fun replace_overwritesTopOrAddsWhenEmpty() {
        val stack = newStack()
        val navigator = AppNavigator(stack)

        navigator.replace(Screen.Login)
        assertEquals(listOf(Screen.Login), stack.toList())

        navigator.push(Screen.Settings)
        navigator.replace(Screen.Messages)
        assertEquals(listOf(Screen.Login, Screen.Messages), stack.toList())
    }

    @Test
    fun clearStackOnPush_stillSupportsPopToEmpty() {
        val stack = newStack()
        val navigator = AppNavigator(stack, clearStackOnPush = true)

        navigator.push(Screen.Post(1L))
        navigator.push(Screen.Post(2L))
        navigator.pop()

        assertTrue(stack.isEmpty())
    }

    // ---- 切换动画状态（NavTransitions）----

    @Test
    fun push_incrementsPushCountAndClearsPendingExit() {
        val stack = newStack()
        val navigator = AppNavigator(stack)

        assertEquals(0L, navigator.pushCount)
        navigator.push(Screen.Post(1L))
        navigator.push(Screen.Post(2L))
        assertEquals(2L, navigator.pushCount)

        navigator.pop()
        assertEquals(Screen.Post(2L), navigator.exiting?.screen)
        navigator.push(Screen.Topic(3L, "话题"))
        assertNull("重新入栈时丢弃还没播完的退出动画", navigator.exiting)
        assertEquals(3L, navigator.pushCount)
    }

    @Test
    fun pop_recordsExitingScreenWithUniqueId() {
        val stack = newStack()
        val navigator = AppNavigator(stack)
        navigator.push(Screen.Post(1L))
        navigator.push(Screen.Post(2L))

        navigator.pop()
        val first = requireNotNull(navigator.exiting)
        assertEquals(Screen.Post(2L), first.screen)

        navigator.pop()
        val second = requireNotNull(navigator.exiting)
        assertEquals(Screen.Post(1L), second.screen)
        assertTrue("每次 pop 的退出动画 id 应不同，避免误清后一次动画", first.id != second.id)
    }

    @Test
    fun pop_onEmptyStack_leavesExitingNull() {
        val navigator = AppNavigator(newStack())

        navigator.pop()

        assertNull(navigator.exiting)
    }

    @Test
    fun clearExiting_onlyClearsMatchingId() {
        val stack = newStack()
        val navigator = AppNavigator(stack)
        navigator.push(Screen.Post(1L))
        navigator.pop()
        val first = requireNotNull(navigator.exiting)
        navigator.push(Screen.Post(2L))
        navigator.pop()
        val second = requireNotNull(navigator.exiting)

        navigator.clearExiting(first.id)
        assertEquals("旧的退出动画结束时不能清掉新的", second, navigator.exiting)

        navigator.clearExiting(second.id)
        assertNull(navigator.exiting)
    }

    @Test
    fun replace_countsAsEnterAndClearsPendingExit() {
        val navigator = AppNavigator(newStack())
        navigator.push(Screen.Post(1L))
        navigator.pop()
        navigator.replace(Screen.Login)

        assertNull(navigator.exiting)
        assertEquals(2L, navigator.pushCount)
    }

    @Test
    fun sharedTransitions_pushFromListNavigatorVisibleToDetailNavigator() {
        val stack = newStack()
        val transitions = NavTransitions()
        val detailNavigator = AppNavigator(stack, transitions = transitions)
        val listNavigator = AppNavigator(stack, clearStackOnPush = true, transitions = transitions)

        // 平行窗口：先在右侧打开文章，再点左侧列表里的新内容（listNavigator 清空旧栈并追加新页面）
        detailNavigator.push(Screen.Post(1L))
        listNavigator.push(Screen.Post(2L))

        assertEquals(listOf(Screen.Post(2L)), stack.toList())
        // 右侧详情区通过 detailNavigator 观察到的入栈计数同步递增，才会播放滑入动画
        assertEquals(2L, detailNavigator.pushCount)
        assertEquals(2L, transitions.pushCount)
        // 共享同一份退出状态：任一导航器 pop 出的页面，右侧详情区都能读到
        detailNavigator.pop()
        assertEquals(Screen.Post(2L), listNavigator.exiting?.screen)
    }

    @Test
    fun beginEnterAnimation_playsOncePerPush() {
        val navigator = AppNavigator(newStack())

        assertFalse("尚未 push 时不播放", navigator.transitions.beginEnterAnimation())

        navigator.push(Screen.Post(1L))
        assertTrue(navigator.transitions.beginEnterAnimation())
        // 同一次 push 后又重建的页面（例如折叠 / 展开切换布局）不重复播放
        assertFalse(navigator.transitions.beginEnterAnimation())

        navigator.push(Screen.Post(2L))
        assertTrue(navigator.transitions.beginEnterAnimation())
    }
}
