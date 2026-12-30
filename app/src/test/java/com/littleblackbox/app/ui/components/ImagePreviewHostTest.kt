package com.littleblackbox.app.ui.components

import com.littleblackbox.app.data.LinkItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImagePreviewHostTest {
    @Test
    fun showFiltersBlankImagesAndKeepsRequestedIndex() {
        val host = ImagePreviewHost()
        host.show(listOf("", "https://a.jpg", "  ", "https://b.jpg"), 1)
        val request = host.request
        assertNotNull(request)
        assertEquals(listOf("https://a.jpg", "https://b.jpg"), request!!.images)
        assertEquals(1, request.initialIndex)
    }

    @Test
    fun showClampsIndexIntoValidRange() {
        val host = ImagePreviewHost()
        host.show(listOf("https://a.jpg", "https://b.jpg"), 9)
        assertEquals(1, host.request!!.initialIndex)
        host.show(listOf("https://a.jpg", "https://b.jpg"), -3)
        assertEquals(0, host.request!!.initialIndex)
    }

    @Test
    fun showIgnoresListsWithoutValidImages() {
        val host = ImagePreviewHost()
        host.show(emptyList(), 0)
        assertNull(host.request)
        host.show(listOf("", "   "), 0)
        assertNull(host.request)
    }

    @Test
    fun dismissClearsCurrentRequest() {
        val host = ImagePreviewHost()
        host.show(listOf("https://a.jpg"))
        assertNotNull(host.request)
        host.dismiss()
        assertNull(host.request)
    }

    @Test
    fun waterfallCoverOpensPreviewOnlyForImagePosts() {
        val imagePost = LinkItem(linkId = 1L, imgs = listOf("https://a.jpg", "https://b.jpg"))
        val videoPost = LinkItem(
            linkId = 2L,
            imgs = listOf("https://a.jpg"),
            videoThumb = "https://thumb.jpg",
            hasVideo = true,
        )
        val textPost = LinkItem(linkId = 3L)
        assertTrue(waterfallCoverOpensPreview(imagePost))
        assertFalse(waterfallCoverOpensPreview(videoPost))
        assertFalse(waterfallCoverOpensPreview(textPost))
    }
}
