package com.littleblackbox.app.ui.components

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 列表卡片「一镜到底」转场控制器 [CardTransitionController] 的来源矩形登记与一次性取用测试。 */
class CardTransitionTest {

    private val cardRect = Rect(left = 20f, top = 300f, right = 1060f, bottom = 900f)

    @Test
    fun recordOrigin_thenTakeOrigin_returnsRectOnlyOnce() {
        val controller = CardTransitionController()
        controller.recordOrigin(42L, cardRect)

        assertEquals(cardRect, controller.takeOrigin(42L))
        assertNull("同一次点击只能消费一次来源矩形", controller.takeOrigin(42L))
    }

    @Test
    fun takeOrigin_unknownLink_returnsNull() {
        val controller = CardTransitionController()
        assertNull(controller.takeOrigin(7L))
    }

    @Test
    fun recordOrigin_ignoresZeroSizedRect() {
        val controller = CardTransitionController()
        controller.recordOrigin(1L, Rect.Zero)
        controller.recordOrigin(2L, Rect(0f, 0f, 100f, 0f))
        controller.recordOrigin(3L, Rect(0f, 0f, 0f, 100f))

        assertNull(controller.takeOrigin(1L))
        assertNull(controller.takeOrigin(2L))
        assertNull(controller.takeOrigin(3L))
    }

    @Test
    fun recordOrigin_sameLinkTwice_keepsLatestRect() {
        val controller = CardTransitionController()
        val updated = Rect(0f, 120f, 1080f, 640f)
        controller.recordOrigin(5L, cardRect)
        controller.recordOrigin(5L, updated)

        assertEquals(updated, controller.takeOrigin(5L))
    }

    @Test
    fun clear_discardsAllPendingOrigins() {
        val controller = CardTransitionController()
        controller.recordOrigin(1L, cardRect)
        controller.recordOrigin(2L, cardRect)

        controller.clear()

        assertNull(controller.takeOrigin(1L))
        assertNull(controller.takeOrigin(2L))
    }

    @Test
    fun originsForDifferentLinks_areIndependent() {
        val controller = CardTransitionController()
        val other = Rect(30f, 950f, 1070f, 1400f)
        controller.recordOrigin(1L, cardRect)
        controller.recordOrigin(2L, other)

        assertEquals(other, controller.takeOrigin(2L))
        assertEquals(cardRect, controller.takeOrigin(1L))
    }
}
