package com.littleblackbox.app.ui.components

import androidx.compose.ui.geometry.Rect
import com.littleblackbox.app.ui.Screen
import com.littleblackbox.app.ui.cardTransitionKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 列表卡片缩放转场控制器 [CardTransitionController] 的来源矩形登记与一次性取用测试。 */
class CardTransitionTest {

    private val cardRect = Rect(left = 20f, top = 300f, right = 1060f, bottom = 900f)

    @Test
    fun recordOrigin_thenTakeOrigin_returnsRectOnlyOnce() {
        val controller = CardTransitionController()
        controller.recordOrigin("post:42", cardRect)

        assertEquals(cardRect, controller.takeOrigin("post:42"))
        assertNull("同一次点击只能消费一次来源矩形", controller.takeOrigin("post:42"))
    }

    @Test
    fun takeOrigin_unknownKey_returnsNull() {
        val controller = CardTransitionController()
        assertNull(controller.takeOrigin("post:7"))
    }

    @Test
    fun recordOrigin_ignoresZeroSizedRect() {
        val controller = CardTransitionController()
        controller.recordOrigin("post:1", Rect.Zero)
        controller.recordOrigin("post:2", Rect(0f, 0f, 100f, 0f))
        controller.recordOrigin("post:3", Rect(0f, 0f, 0f, 100f))

        assertNull(controller.takeOrigin("post:1"))
        assertNull(controller.takeOrigin("post:2"))
        assertNull(controller.takeOrigin("post:3"))
    }

    @Test
    fun recordOrigin_sameKeyTwice_keepsLatestRect() {
        val controller = CardTransitionController()
        val updated = Rect(0f, 120f, 1080f, 640f)
        controller.recordOrigin("post:5", cardRect)
        controller.recordOrigin("post:5", updated)

        assertEquals(updated, controller.takeOrigin("post:5"))
    }

    @Test
    fun clear_discardsAllPendingOrigins() {
        val controller = CardTransitionController()
        controller.recordOrigin("post:1", cardRect)
        controller.recordOrigin("topic:2", cardRect)

        controller.clear()

        assertNull(controller.takeOrigin("post:1"))
        assertNull(controller.takeOrigin("topic:2"))
    }

    @Test
    fun originsForDifferentKeys_areIndependent() {
        val controller = CardTransitionController()
        val other = Rect(30f, 950f, 1070f, 1400f)
        controller.recordOrigin("post:1", cardRect)
        controller.recordOrigin("post:2", other)

        assertEquals(other, controller.takeOrigin("post:2"))
        assertEquals(cardRect, controller.takeOrigin("post:1"))
    }

    @Test
    fun openFromCard_recordsOriginAndInvokesClick() {
        val controller = CardTransitionController()
        val bounds = CardBounds().apply { rect = cardRect }
        var clicked = false

        controller.openFromCard(Screen.Post(9L), bounds) { clicked = true }

        assertEquals(true, clicked)
        assertEquals(cardRect, controller.takeOrigin("post:9"))
    }

    @Test
    fun openFromCard_withoutController_justInvokesClick() {
        val controller: CardTransitionController? = null
        val bounds = CardBounds().apply { rect = cardRect }
        var clicked = false

        controller.openFromCard(Screen.User("u1"), bounds) { clicked = true }

        assertEquals(true, clicked)
    }

    @Test
    fun openFromCard_forScreenWithoutTransitionKey_onlyInvokesClick() {
        val controller = CardTransitionController()
        val bounds = CardBounds().apply { rect = cardRect }
        var clicked = false

        controller.openFromCard(Screen.Web("https://example.com", "网页"), bounds) { clicked = true }

        assertEquals(true, clicked)
        assertNull(controller.takeOrigin("web:https://example.com"))
    }

    @Test
    fun cardTransitionKey_distinguishesScreenTypes() {
        assertEquals("post:12", cardTransitionKey(Screen.Post(12L)))
        assertEquals("topic:12", cardTransitionKey(Screen.Topic(12L, "话题")))
        assertEquals("user:u12", cardTransitionKey(Screen.User("u12", "昵称")))
        assertEquals("game:pc:12", cardTransitionKey(Screen.Game(12L, "游戏", "pc")))
        assertEquals("favfolder:7", cardTransitionKey(Screen.FavFolderLinks("7", "收藏夹")))
        // 不同类型的相同 id 不会互相串用
        assertNotEquals(cardTransitionKey(Screen.Post(12L)), cardTransitionKey(Screen.Topic(12L)))
        assertNotEquals(
            cardTransitionKey(Screen.Game(12L, "游戏", "pc")),
            cardTransitionKey(Screen.Game(12L, "游戏", "mobile")),
        )
        // 没有卡片转场的页面返回 null
        assertNull(cardTransitionKey(Screen.Settings))
        assertNull(cardTransitionKey(Screen.Web("https://example.com")))
        assertNull(cardTransitionKey(Screen.Following))
    }
}
