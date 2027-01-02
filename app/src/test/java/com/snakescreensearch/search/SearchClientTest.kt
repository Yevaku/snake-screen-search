package com.snakescreensearch.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchClientTest {

    private val fixture = """
        <html><body>
          <div class="w-gl__result-article">
            <a data-testid="gl-title-link" href="https://example.com/one">Example One</a>
          </div>
          <div class="w-gl__result-article">
            <a class="result-link" href="https://example.com/two">Example Two</a>
          </div>
          <div class="w-gl__result-article">
            <a data-testid="gl-title-link" href="https://www.startpage.com/sp/search?query=example">Startpage Result</a>
          </div>
          <div class="w-gl__result-article">
            <a data-testid="gl-title-link" href="https://example.com/three">Short</a>
          </div>
          <div class="w-gl__result-article">
            <a data-testid="gl-title-link" href="https://example.com/one">Example One Duplicate</a>
          </div>
        </body></html>
    """.trimIndent()

    @Test
    fun `parses recognized startpage result links and filters noise`() {
        val results = SearchClient.parseStartpageResults(fixture)

        assertEquals(2, results.size)
        assertEquals("Example One", results[0].title)
        assertEquals("https://example.com/one", results[0].url)
        assertEquals("Example Two", results[1].title)
        assertEquals("https://example.com/two", results[1].url)
        assertTrue(results.none { it.url.contains("startpage.com") })
    }

    @Test
    fun `does not fall back to unrelated anchors`() {
        val html = """
            <html><body>
              <a href="https://example.com/nav">Navigation</a>
              <a href="https://example.com/other">Other link</a>
            </body></html>
        """.trimIndent()

        assertTrue(SearchClient.parseStartpageResults(html).isEmpty())
    }
}