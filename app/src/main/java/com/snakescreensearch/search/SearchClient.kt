package com.snakescreensearch.search

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Resultado de búsqueda de texto (título, extracto y URL para abrir en el navegador). */
data class SearchResultItem(
    val title: String,
    val snippet: String,
    val url: String,
)

/** Resultado de búsqueda de imágenes (miniatura, imagen completa y página de origen). */
data class ImageResultItem(
    val title: String,
    val thumbnailUrl: String,
    val imageUrl: String,
    val pageUrl: String,
    val source: String = "",
)

/**
 * Consultas de resultados en red que solo se ejecutan cuando el usuario pulsa
 * Buscar o Buscar imagen. No hay telemetría ni peticiones en segundo plano.
 */
object SearchClient {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

    // Wikimedia pide un User-Agent identificable para clientes de su API.
    private const val WIKI_USER_AGENT =
        "SnakeScreenSearch/0.1 (FOSS Android app; explicit user search)"

    suspend fun searchText(provider: SearchProvider, query: String): List<SearchResultItem> =
        withContext(Dispatchers.IO) {
            when (provider) {
                SearchProvider.WIKIPEDIA -> searchWikipedia(query)
                SearchProvider.DUCKDUCKGO -> searchDuckDuckGo(query)
            }
        }

    suspend fun searchImages(provider: ImageProvider, query: String): List<ImageResultItem> =
        withContext(Dispatchers.IO) {
            when (provider) {
                ImageProvider.DUCKDUCKGO -> searchDuckDuckGoImages(query)
                ImageProvider.BING -> searchBingImages(query)
                ImageProvider.YANDEX -> searchYandexImages(query)
            }
        }

    suspend fun loadThumbnail(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (url.isBlank()) return@runCatching null
            val bytes = fetchBytes(url, maxBytes = 2_500_000) ?: return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (bounds.outWidth / sample > 320 || bounds.outHeight / sample > 320) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
        }.getOrNull()
    }

    // ------------------------------------------------------------ texto

    private fun searchWikipedia(query: String): List<SearchResultItem> {
        val url = "https://es.wikipedia.org/w/api.php?action=query&list=search" +
            "&srsearch=${Uri.encode(query)}&format=json&utf8=1&srlimit=4"
        val root = JSONObject(fetchText(url, userAgent = WIKI_USER_AGENT))
        val search = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
        val out = ArrayList<SearchResultItem>()
        for (i in 0 until search.length()) {
            val item = search.optJSONObject(i) ?: continue
            val title = item.optString("title").trim()
            if (title.isEmpty()) continue
            val snippet = stripHtml(item.optString("snippet"))
            val pageUrl = "https://es.wikipedia.org/wiki/" + Uri.encode(title.replace(' ', '_'))
            out.add(SearchResultItem(title, snippet, pageUrl))
        }
        return out
    }

    private fun searchDuckDuckGo(query: String): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://html.duckduckgo.com/html/?q=${Uri.encode(query)}")
        }.getOrNull()
        if (html != null) {
            val parsed = parseDuckDuckGoHtml(html)
            if (parsed.isNotEmpty()) return parsed.take(4)
        }
        return searchDuckDuckGoInstant(query).take(4)
    }

    private fun parseDuckDuckGoHtml(html: String): List<SearchResultItem> {
        val titleRegex = Regex(
            "<a\\b([^>]*class=\"[^\"]*result__a[^\"]*\"[^>]*)>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val snippetRegex = Regex(
            "<[a-zA-Z]+\\b[^>]*class=\"[^\"]*result__snippet[^\"]*\"[^>]*>(.*?)</(?:a|div)>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val hrefRegex = Regex("href=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        val snippets = snippetRegex.findAll(html).map { stripHtml(it.groupValues[1]) }.toList()
        val out = ArrayList<SearchResultItem>()
        titleRegex.findAll(html).forEachIndexed { index, match ->
            val attrs = match.groupValues[1]
            val href = hrefRegex.find(attrs)?.groupValues?.getOrNull(1)?.let(::decodeHtmlEntities)
                ?: return@forEachIndexed
            val title = stripHtml(match.groupValues[2])
            if (title.isEmpty()) return@forEachIndexed
            val url = resolveDuckDuckGoUrl(href)
            val snippet = snippets.getOrElse(index) { "" }
            out.add(SearchResultItem(title, snippet, url))
        }
        return out.distinctBy { it.url }
    }

    private fun resolveDuckDuckGoUrl(href: String): String {
        var url = href
        if (url.startsWith("//")) url = "https:$url"
        if (url.contains("duckduckgo.com/l/")) {
            runCatching { Uri.parse(url).getQueryParameter("uddg") }
                .getOrNull()
                ?.let { if (it.isNotBlank()) return it }
        }
        return url
    }

    private fun searchDuckDuckGoInstant(query: String): List<SearchResultItem> {
        val url = "https://api.duckduckgo.com/?q=${Uri.encode(query)}" +
            "&format=json&no_html=1&skip_disambig=1&t=sss"
        val root = JSONObject(fetchText(url))
        val out = ArrayList<SearchResultItem>()
        val abstractText = stripHtml(root.optString("AbstractText"))
        val abstractUrl = root.optString("AbstractURL").trim()
        val heading = stripHtml(root.optString("Heading"))
        if (abstractText.isNotEmpty() && abstractUrl.isNotEmpty()) {
            out.add(SearchResultItem(heading.ifBlank { abstractText.take(60) }, abstractText, abstractUrl))
        }
        fun addTopics(array: JSONArray?) {
            if (array == null) return
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val nested = item.optJSONArray("Topics")
                if (nested != null) {
                    addTopics(nested)
                    continue
                }
                val text = stripHtml(item.optString("Text"))
                val firstUrl = item.optString("FirstURL").trim()
                if (text.isNotEmpty() && firstUrl.isNotEmpty()) {
                    val split = text.indexOf(" - ")
                    val title = if (split > 0) text.substring(0, split) else text.take(60)
                    val snippet = if (split > 0) text.substring(split + 3) else text
                    out.add(SearchResultItem(title, snippet, firstUrl))
                }
            }
        }
        addTopics(root.optJSONArray("RelatedTopics"))
        val results = root.optJSONArray("Results")
        if (results != null) {
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val text = stripHtml(item.optString("Text"))
                val firstUrl = item.optString("FirstURL").trim()
                if (text.isNotEmpty() && firstUrl.isNotEmpty()) {
                    out.add(SearchResultItem(text.take(60), text, firstUrl))
                }
            }
        }
        return out.distinctBy { it.url }
    }

    // ----------------------------------------------------------- imágenes

    private fun searchDuckDuckGoImages(query: String): List<ImageResultItem> {
        val html = fetchText(
            "https://duckduckgo.com/?q=${Uri.encode(query)}&iax=images&ia=images",
        )
        val vqd = Regex("vqd=[\"']?([\\d-]+)").find(html)?.groupValues?.getOrNull(1)
            ?: return emptyList()
        val json = fetchText(
            "https://duckduckgo.com/i.js?l=wt-wt&o=json&q=${Uri.encode(query)}" +
                "&vqd=$vqd&f=,,,&p=1",
            referer = "https://duckduckgo.com/",
        )
        val results = JSONObject(json).optJSONArray("results") ?: return emptyList()
        val out = ArrayList<ImageResultItem>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val thumb = item.optString("thumbnail").ifBlank { item.optString("image") }
            val image = item.optString("image").ifBlank { thumb }
            val page = item.optString("url").trim()
            val title = stripHtml(item.optString("title")).ifBlank { query }
            if (thumb.isEmpty() || page.isEmpty()) continue
            out.add(ImageResultItem(title, thumb, image, page, hostOf(page)))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchBingImages(query: String): List<ImageResultItem> {
        val html = fetchText(
            "https://www.bing.com/images/async?q=${Uri.encode(query)}" +
                "&first=1&count=20&scenario=ImageBasicHover&datsrc=N_I&layout=RowBased&mmasync=1",
        )
        val itemRegex = Regex("m=\"(\\{[^\"]+\\})\"")
        val out = ArrayList<ImageResultItem>()
        val seen = HashSet<String>()
        for (match in itemRegex.findAll(html)) {
            val decoded = decodeHtmlEntities(match.groupValues[1])
            val item = runCatching { JSONObject(decoded) }.getOrNull() ?: continue
            val thumb = item.optString("turl").ifBlank { item.optString("murl") }
            val image = item.optString("murl").ifBlank { thumb }
            val page = item.optString("purl").trim()
            val title = stripHtml(item.optString("t")).ifBlank { query }
            if (thumb.isEmpty() || page.isEmpty() || !seen.add(page)) continue
            out.add(ImageResultItem(title, thumb, image, page, hostOf(page)))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchYandexImages(query: String): List<ImageResultItem> {
        val html = fetchText("https://yandex.com/images/search?text=${Uri.encode(query)}")
        val stateRegex = Regex("data-state=\"([^\"]*)\"")
        for (match in stateRegex.findAll(html)) {
            val decoded = decodeHtmlEntities(match.groupValues[1])
            if (!decoded.contains("\"serpList\"")) continue
            val root = runCatching { JSONObject(decoded) }.getOrNull() ?: continue
            val entities = root.optJSONObject("initialState")
                ?.optJSONObject("serpList")
                ?.optJSONObject("items")
                ?.optJSONObject("entities") ?: continue
            val rawItems = ArrayList<JSONObject>()
            val keys = entities.keys()
            while (keys.hasNext()) {
                entities.optJSONObject(keys.next())?.let { rawItems.add(it) }
            }
            rawItems.sortBy { it.optInt("pos", Int.MAX_VALUE) }
            val out = ArrayList<ImageResultItem>()
            val seen = HashSet<String>()
            for (item in rawItems) {
                val snippet = item.optJSONObject("snippet")
                val page = snippet?.optString("url").orEmpty().trim()
                    .ifBlank { item.optString("origUrl").trim() }
                val title = stripHtml(
                    snippet?.optString("title").orEmpty().ifBlank { item.optString("alt") },
                ).ifBlank { query }
                val rawThumb = item.optString("image").trim()
                val thumb = (if (rawThumb.startsWith("//")) "https:$rawThumb" else rawThumb)
                    .ifBlank { item.optString("origUrl").trim() }
                val image = item.optString("origUrl").trim().ifBlank { thumb }
                if (thumb.isEmpty() || page.isEmpty() || !seen.add(page)) continue
                val source = snippet?.optString("domain").orEmpty().trim()
                    .ifBlank { hostOf(page) }
                out.add(ImageResultItem(title, thumb, image, page, source))
                if (out.size >= 8) break
            }
            return out
        }
        return emptyList()
    }

    // --------------------------------------------------------------- red

    private fun openConnection(
        url: String,
        referer: String? = null,
        userAgent: String = USER_AGENT,
    ): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000
            readTimeout = 9000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag())
            if (referer != null) setRequestProperty("Referer", referer)
        }

    private fun fetchText(
        url: String,
        referer: String? = null,
        userAgent: String = USER_AGENT,
    ): String {
        val conn = openConnection(url, referer, userAgent)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchBytes(url: String, maxBytes: Int): ByteArray? {
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection(url)
            if (conn.responseCode !in 200..299) return null
            val out = ByteArrayOutputStream()
            conn.inputStream.use { input ->
                val buffer = ByteArray(8192)
                var total = 0
                while (total < maxBytes) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    val take = minOf(read, maxBytes - total)
                    out.write(buffer, 0, take)
                    total += take
                    if (take < read) break
                }
            }
            return out.toByteArray()
        } catch (_: Exception) {
            return null
        } finally {
            conn?.disconnect()
        }
    }

    // -------------------------------------------------------------- html

    private fun decodeHtmlEntities(input: String): String {
        if ('&' !in input) return input
        var s = input
            .replace("&quot;", "\"")
            .replace("&#34;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
        s = Regex("&#x([0-9a-fA-F]+);").replace(s) { match ->
            val code = match.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
        }
        s = Regex("&#(\\d+);").replace(s) { match ->
            val code = match.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) String(Character.toChars(code)) else match.value
        }
        return s.replace("&amp;", "&")
    }

    private fun stripHtml(input: String): String {
        if (input.isBlank()) return ""
        val noTags = input.replace(Regex("<[^>]*>"), " ")
        return decodeHtmlEntities(noTags).replace(Regex("\\s+"), " ").trim()
    }

    private fun hostOf(url: String): String =
        runCatching { Uri.parse(url).host?.removePrefix("www.").orEmpty() }.getOrDefault("")
}
