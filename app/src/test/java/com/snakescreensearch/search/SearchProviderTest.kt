package com.snakescreensearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchProviderTest {

    @Test
    fun `defaults are duck duck go`() {
        assertEquals(SearchProvider.DUCKDUCKGO, SearchProvider.fromName(null))
        assertEquals(ImageProvider.DUCKDUCKGO, ImageProvider.fromName(null))
    }

    @Test
    fun `only yandex disables text pagination`() {
        assertTrue(SearchProvider.GOOGLE.supportsPagination)
        assertTrue(SearchProvider.DUCKDUCKGO.supportsPagination)
        assertTrue(SearchProvider.BING.supportsPagination)
        assertTrue(SearchProvider.STARTPAGE.supportsPagination)
        assertFalse(SearchProvider.YANDEX.supportsPagination)
    }

    @Test
    fun `image providers follow the same pagination and mapping rules`() {
        assertTrue(ImageProvider.GOOGLE.supportsPagination)
        assertTrue(ImageProvider.DUCKDUCKGO.supportsPagination)
        assertTrue(ImageProvider.BING.supportsPagination)
        assertFalse(ImageProvider.YANDEX.supportsPagination)

        assertEquals(SearchProvider.GOOGLE, ImageProvider.GOOGLE.toSearchProvider())
        assertEquals(SearchProvider.DUCKDUCKGO, ImageProvider.DUCKDUCKGO.toSearchProvider())
        assertEquals(SearchProvider.BING, ImageProvider.BING.toSearchProvider())
        assertEquals(SearchProvider.YANDEX, ImageProvider.YANDEX.toSearchProvider())

        assertEquals(ImageProvider.GOOGLE, ImageProvider.matching(SearchProvider.GOOGLE))
        assertEquals(ImageProvider.DUCKDUCKGO, ImageProvider.matching(SearchProvider.DUCKDUCKGO))
        assertEquals(ImageProvider.BING, ImageProvider.matching(SearchProvider.BING))
        assertEquals(ImageProvider.YANDEX, ImageProvider.matching(SearchProvider.YANDEX))
        assertNull(ImageProvider.matching(SearchProvider.WIKIPEDIA))
        assertNull(ImageProvider.matching(SearchProvider.BRAVE))
        assertNull(ImageProvider.matching(SearchProvider.MOJEEK))
        assertNull(ImageProvider.matching(SearchProvider.STARTPAGE))
    }

    @Test
    fun `openverse and wikimedia remain image only`() {
        assertNull(ImageProvider.OPENVERSE.toSearchProvider())
        assertNull(ImageProvider.WIKIMEDIA.toSearchProvider())
    }
}