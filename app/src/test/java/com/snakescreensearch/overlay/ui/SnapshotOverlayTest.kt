package com.snakescreensearch.overlay.ui

import com.snakescreensearch.search.ImageResultItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotOverlayTest {

    private fun image(index: Int): ImageResultItem = ImageResultItem(
        title = "Image $index",
        thumbnailUrl = "https://example.com/thumb/$index.jpg",
        imageUrl = "https://example.com/image/$index.jpg",
        pageUrl = "https://example.com/page/$index",
    )

    @Test
    fun `all tab shows up to eight images without see more`() {
        val preview = allImagesPreview((1..7).map(::image))

        assertEquals(7, preview.items.size)
        assertFalse(preview.showSeeMore)
    }

    @Test
    fun `all tab shows eight images and see more at the cap`() {
        val preview = allImagesPreview((1..8).map(::image))

        assertEquals(8, preview.items.size)
        assertTrue(preview.showSeeMore)
    }

    @Test
    fun `all tab caps the row at eight and keeps see more`() {
        val preview = allImagesPreview((1..9).map(::image))

        assertEquals(8, preview.items.size)
        assertTrue(preview.showSeeMore)
        assertEquals("Image 8", preview.items.last().title)
        assertEquals("https://example.com/page/8", preview.items.last().pageUrl)
        assertTrue(preview.items.none { it.pageUrl.endsWith("/9") })
    }
}