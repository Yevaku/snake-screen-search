package com.snakescreensearch.search

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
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
                SearchProvider.GOOGLE -> searchGoogle(query)
                SearchProvider.WIKIPEDIA -> searchWikipedia(query)
                SearchProvider.DUCKDUCKGO -> searchDuckDuckGo(query)
                SearchProvider.BING -> searchBing(query)
                SearchProvider.YANDEX -> searchYandexText(query)
                SearchProvider.BRAVE -> searchBrave(query)
                SearchProvider.MOJEEK -> searchMojeek(query)
            }
        }

    suspend fun searchImages(
        provider: ImageProvider,
        query: String,
        crop: Bitmap? = null,
    ): List<ImageResultItem> = withContext(Dispatchers.IO) {
        if (crop != null && provider == ImageProvider.GOOGLE) {
            val reverse = runCatching { searchGoogleByImage(crop) }.getOrNull().orEmpty()
            if (reverse.isNotEmpty()) return@withContext reverse
            // Google Lens suele responder con una página que exige JS; se usa la
            // búsqueda inversa de Yandex como respaldo para que buscar el recorte
            // funcione sin escribir texto.
            val yandexReverse = runCatching { searchYandexByImage(crop) }.getOrNull().orEmpty()
            if (yandexReverse.isNotEmpty()) return@withContext yandexReverse
        }
        if (crop != null && provider == ImageProvider.YANDEX) {
            val reverse = runCatching { searchYandexByImage(crop) }.getOrNull().orEmpty()
            if (reverse.isNotEmpty()) return@withContext reverse
        }
        // Cualquier proveedor sin subida de imagen puede buscar el recorte sin texto
        // mediante la búsqueda inversa de Yandex.
        if (crop != null && query.isBlank() && provider != ImageProvider.GOOGLE) {
            val reverse = runCatching { searchYandexByImage(crop) }.getOrNull().orEmpty()
            if (reverse.isNotEmpty()) return@withContext reverse
        }
        if (query.isBlank()) return@withContext emptyList()
        when (provider) {
            ImageProvider.GOOGLE -> searchGoogleImages(query)
            ImageProvider.DUCKDUCKGO -> searchDuckDuckGoImages(query)
            ImageProvider.BING -> searchBingImages(query)
            ImageProvider.YANDEX -> searchYandexImages(query)
            ImageProvider.OPENVERSE -> searchOpenverseImages(query)
            ImageProvider.WIKIMEDIA -> searchWikimediaImages(query)
        }
    }

    // Caché breve en memoria para no volver a descargar/decodificar miniaturas visibles.
    private val thumbnailCache = object : LruCache<String, ImageBitmap>(16) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = 1
    }

    suspend fun loadThumbnail(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        thumbnailCache.get(url)?.let { return@withContext it }
        runCatching {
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
        }.getOrNull()?.also { thumbnailCache.put(url, it) }
    }

    // ------------------------------------------------------------ texto

    private fun searchWikipedia(query: String): List<SearchResultItem> {
        val lang = if (Locale.getDefault().language == "en") "en" else "es"
        val base = "https://$lang.wikipedia.org"
        val url = "$base/w/api.php?action=query&list=search" +
            "&srsearch=${Uri.encode(query)}&format=json&utf8=1&srlimit=8"
        val root = JSONObject(fetchText(url, userAgent = WIKI_USER_AGENT))
        val search = root.optJSONObject("query")?.optJSONArray("search") ?: return emptyList()
        val out = ArrayList<SearchResultItem>()
        for (i in 0 until search.length()) {
            val item = search.optJSONObject(i) ?: continue
            val title = item.optString("title").trim()
            if (title.isEmpty()) continue
            val snippet = stripHtml(item.optString("snippet"))
            val pageUrl = "$base/wiki/" + Uri.encode(title.replace(' ', '_'))
            out.add(SearchResultItem(title, snippet, pageUrl))
        }
        return out
    }

    private fun searchGoogle(query: String): List<SearchResultItem> {
        val direct = runCatching { searchGoogleWebHtml(query) }.getOrNull().orEmpty()
        if (direct.isNotEmpty()) return direct
        val news = runCatching { searchGoogleNewsRss(query) }.getOrNull().orEmpty()
        if (news.isNotEmpty()) return news
        val books = runCatching { searchGoogleBooks(query) }.getOrNull().orEmpty()
        if (books.isNotEmpty()) return books
        // Último respaldo si todos los endpoints de Google están bloqueados por red.
        return runCatching { searchBing(query) }.getOrNull().orEmpty()
    }

    private fun searchGoogleWebHtml(query: String): List<SearchResultItem> {
        val lang = Locale.getDefault().language
        val html = fetchText(
            "https://www.google.com/search?q=${Uri.encode(query)}&num=10&hl=$lang&gbv=1",
            referer = "https://www.google.com/",
        )
        val out = ArrayList<SearchResultItem>()
        val seen = HashSet<String>()
        val linkRegex = Regex(
            "<a[^>]+href=\"(/url\\?q=|https?://)([^\"&]+)[^\"]*\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        for (match in linkRegex.findAll(html)) {
            val rawUrl = match.groupValues[2].let { decodeHtmlEntities(it) }
            val url = if (match.groupValues[1] == "/url?q=") {
                runCatching { Uri.decode(rawUrl) }.getOrDefault(rawUrl)
            } else "https://$rawUrl"
            if (url.contains("google.com") || !url.startsWith("http")) continue
            val title = stripHtml(match.groupValues[3])
            if (title.length < 6 || !seen.add(url)) continue
            out.add(SearchResultItem(title.take(120), "", url))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchGoogleBooks(query: String): List<SearchResultItem> {
        val xml = fetchText(
            "https://www.google.com/books/feeds/volumes?q=${Uri.encode(query)}&max-results=8",
            referer = "https://books.google.com/",
        )
        val entryRegex = Regex("<entry>(.*?)</entry>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val titleRegex = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val descRegex = Regex("<dc:description>(.*?)</dc:description>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val linkTagRegex = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE)
        val hrefRegex = Regex("href=['\"]([^'\"]+)['\"]", RegexOption.IGNORE_CASE)
        val out = ArrayList<SearchResultItem>()
        for (match in entryRegex.findAll(xml)) {
            val body = match.groupValues[1]
            val title = titleRegex.find(body)?.groupValues?.getOrNull(1)?.let { stripHtml(it) }.orEmpty()
            if (title.isEmpty()) continue
            val linkTag = linkTagRegex.findAll(body).firstOrNull { tag ->
                val v = tag.value
                v.contains("rel='alternate'") || v.contains("rel=\"alternate\"")
            }?.value.orEmpty()
            val href = hrefRegex.find(linkTag)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(it) }
                ?.replaceFirst("http://books.google.", "https://books.google.")
                .orEmpty()
            if (!href.startsWith("http")) continue
            val desc = descRegex.find(body)?.groupValues?.getOrNull(1)
                ?.let { stripHtml(it) }.orEmpty()
            out.add(SearchResultItem(title.take(120), desc.take(240), href))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchGoogleNewsRss(query: String): List<SearchResultItem> {
        val lang = Locale.getDefault().language
        val hl = if (lang == "es") "es" else "en"
        val gl = if (lang == "es") "ES" else "US"
        val ceid = "$gl:$hl"
        val xml = runCatching {
            fetchText(
                "https://news.google.com/rss/search?q=${Uri.encode(query)}&hl=$hl-$gl&gl=$gl&ceid=$ceid",
                referer = "https://news.google.com/",
            )
        }.getOrNull() ?: return emptyList()
        val itemRegex = Regex("<item>(.*?)</item>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val out = ArrayList<SearchResultItem>()
        for (match in itemRegex.findAll(xml)) {
            val body = match.groupValues[1]
            val title = Regex("<title>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(body)?.groupValues?.getOrNull(1)?.let { stripHtml(it) }.orEmpty()
            val link = Regex("<link>(.*?)</link>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(body)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val desc = Regex("<description>(.*?)</description>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
                .find(body)?.groupValues?.getOrNull(1)?.let { stripHtml(it) }.orEmpty()
            if (title.isNotEmpty() && link.startsWith("http")) {
                out.add(SearchResultItem(title, desc.take(240), link))
                if (out.size >= 8) break
            }
        }
        return out
    }

    private fun searchYandexText(query: String): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://yandex.com/search/?text=${Uri.encode(query)}", referer = "https://yandex.com/")
        }.getOrNull() ?: return emptyList()
        val out = ArrayList<SearchResultItem>()
        val seen = HashSet<String>()
        val linkRegex = Regex(
            "<a[^>]+href=\"(https?://[^\"]+)\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        for (match in linkRegex.findAll(html)) {
            val url = decodeHtmlEntities(match.groupValues[1]).trim()
            if (url.contains("yandex.") || !url.startsWith("http") || !seen.add(url)) continue
            val title = stripHtml(match.groupValues[2])
            if (title.length < 8) continue
            out.add(SearchResultItem(title.take(120), "", url))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchBing(query: String): List<SearchResultItem> {
        val html = fetchText("https://www.bing.com/search?q=${Uri.encode(query)}")
        val blockRegex = Regex(
            "<li class=\"b_algo\"[^>]*>(.*?)</li>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val linkRegex = Regex(
            "<h2[^>]*>\\s*<a[^>]+href=\"([^\"]+)\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val snippetRegex = Regex(
            "<p[^>]*>(.*?)</p>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val out = ArrayList<SearchResultItem>()
        for (block in blockRegex.findAll(html)) {
            val body = block.groupValues[1]
            val link = linkRegex.find(body) ?: continue
            val url = decodeHtmlEntities(link.groupValues[1]).trim()
            val title = stripHtml(link.groupValues[2])
            if (!url.startsWith("http") || title.isEmpty()) continue
            val snippet = stripHtml(snippetRegex.find(body)?.groupValues?.getOrNull(1).orEmpty())
            out.add(SearchResultItem(title, snippet, url))
            if (out.size >= 8) break
        }
        return out.distinctBy { it.url }
    }

    private fun searchBrave(query: String): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://search.brave.com/search?q=${Uri.encode(query)}&source=web")
        }.getOrNull() ?: return emptyList()
        if (html.trimStart().startsWith("{")) return emptyList()
        val linkRegex = Regex(
            "<a[^>]+href=\"(https?://[^\"]+)\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val out = ArrayList<SearchResultItem>()
        val seen = HashSet<String>()
        for (match in linkRegex.findAll(html)) {
            val url = decodeHtmlEntities(match.groupValues[1]).trim()
            if (url.contains("brave.com") || url.contains("search.brave")) continue
            val title = stripHtml(match.groupValues[2])
            if (title.length < 8 || !seen.add(url)) continue
            out.add(SearchResultItem(title.take(120), "", url))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchMojeek(query: String): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://www.mojeek.com/search?q=${Uri.encode(query)}")
        }.getOrNull() ?: return emptyList()
        if (html.contains("403 - Forbidden")) return emptyList()
        val blockRegex = Regex(
            "<li[^>]*class=\"[^\"]*result[^\"]*\"[^>]*>(.*?)</li>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val linkRegex = Regex(
            "<a[^>]+href=\"(https?://[^\"]+)\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val snippetRegex = Regex(
            "<p[^>]*>(.*?)</p>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val out = ArrayList<SearchResultItem>()
        for (block in blockRegex.findAll(html)) {
            val body = block.groupValues[1]
            val link = linkRegex.find(body) ?: continue
            val url = decodeHtmlEntities(link.groupValues[1]).trim()
            val title = stripHtml(link.groupValues[2])
            if (!url.startsWith("http") || title.isEmpty()) continue
            val snippet = stripHtml(snippetRegex.find(body)?.groupValues?.getOrNull(1).orEmpty())
            out.add(SearchResultItem(title, snippet, url))
            if (out.size >= 8) break
        }
        return out.distinctBy { it.url }
    }

    private fun searchDuckDuckGo(query: String): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://html.duckduckgo.com/html/?q=${Uri.encode(query)}")
        }.getOrNull()
        if (html != null) {
            val parsed = parseDuckDuckGoHtml(html)
            if (parsed.isNotEmpty()) return parsed.take(8)
        }
        return searchDuckDuckGoInstant(query).take(8)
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
            if (out.size >= 24) break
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
            if (out.size >= 24) break
        }
        return out
    }

    private fun searchGoogleImages(query: String): List<ImageResultItem> {
        val html = runCatching {
            fetchText(
                "https://www.google.com/search?tbm=isch&q=${Uri.encode(query)}&hl=${Locale.getDefault().language}",
                referer = "https://www.google.com/",
            )
        }.getOrNull()
        val parsed = if (html != null) parseGoogleImageHtml(html, query) else emptyList()
        if (parsed.isNotEmpty()) return parsed
        // Google suele devolver una página con JavaScript obligatorio ("enablejs").
        // Se usa Bing Images como respaldo cuando su HTML/JSON no es utilizable.
        val bing = runCatching { searchBingImages(query) }.getOrNull().orEmpty()
        if (bing.isNotEmpty()) return bing
        return runCatching { searchYandexImages(query) }.getOrNull().orEmpty()
    }

    private fun parseGoogleImageHtml(html: String, query: String): List<ImageResultItem> {
        val out = ArrayList<ImageResultItem>()
        val seen = HashSet<String>()
        val urlRegex = Regex(
            """https?://[^"\\\s<>]+?\.(?:jpg|jpeg|png|webp)(?:\?[^"\\\s<>]*)?""",
            RegexOption.IGNORE_CASE,
        )
        for (match in urlRegex.findAll(html)) {
            val url = decodeHtmlEntities(match.value)
            if (url.contains("google") || url.contains("gstatic")) continue
            if (!seen.add(url)) continue
            out.add(ImageResultItem(query, url, url, url, hostOf(url)))
            if (out.size >= 24) break
        }
        return out
    }

    private fun searchGoogleByImage(bitmap: Bitmap): List<ImageResultItem> {
        val scaled = scaleForUpload(bitmap, 1200)
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
        if (scaled !== bitmap) scaled.recycle()
        if (bytes.isEmpty()) return emptyList()
        val boundary = "----SssGoogle" + System.nanoTime()
        val uploadUrl = "https://www.google.com/searchbyimage/upload"
        val conn = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            instanceFollowRedirects = false
            connectTimeout = 9000
            readTimeout = 15000
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        try {
            conn.outputStream.use { out ->
                val head = "--$boundary\r\n" +
                    "Content-Disposition: form-data; name=\"encoded_image\"; filename=\"blob\"\r\n" +
                    "Content-Type: image/jpeg\r\n\r\n"
                out.write(head.toByteArray(Charsets.UTF_8))
                out.write(bytes)
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
            }
            val location = conn.getHeaderField("Location")
            if (location.isNullOrBlank()) return emptyList()
            val lensUrl = if (location.startsWith("http")) location else "https://www.google.com$location"
            val html = runCatching { fetchText(lensUrl, referer = "https://www.google.com/") }.getOrNull()
                ?: return emptyList()
            val out = ArrayList<ImageResultItem>()
            val seen = HashSet<String>()
            val urlRegex = Regex(
                """https?://[^"\\\s<>]+?\.(?:jpg|jpeg|png|webp)(?:\?[^"\\\s<>]*)?""",
                RegexOption.IGNORE_CASE,
            )
            for (match in urlRegex.findAll(html)) {
                val url = decodeHtmlEntities(match.value)
                if (url.contains("google") || url.contains("gstatic") || !seen.add(url)) continue
                out.add(ImageResultItem("Resultado visual", url, url, lensUrl, hostOf(url)))
                if (out.size >= 24) break
            }
            return out
        } finally {
            conn.disconnect()
        }
    }

    private fun searchOpenverseImages(query: String): List<ImageResultItem> {
        val url = "https://api.openverse.org/v1/images/?q=${Uri.encode(query)}" +
            "&page_size=24&mature=false"
        val root = runCatching {
            JSONObject(fetchText(url, userAgent = WIKI_USER_AGENT))
        }.getOrNull() ?: return emptyList()
        val results = root.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<ImageResultItem>()
        for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val thumb = item.optString("thumbnail").ifBlank { item.optString("url") }
            val image = item.optString("url").ifBlank { thumb }
            val page = item.optString("foreign_landing_url").trim()
            val title = item.optString("title").ifBlank { query }
            if (thumb.isEmpty() || page.isEmpty()) continue
            val source = item.optString("source").ifBlank { item.optString("provider") }
            out.add(ImageResultItem(title, thumb, image, page, source))
            if (out.size >= 24) break
        }
        return out
    }

    private fun searchWikimediaImages(query: String): List<ImageResultItem> {
        val url = "https://commons.wikimedia.org/w/api.php?action=query" +
            "&generator=search&gsrsearch=${Uri.encode(query)}&gsrnamespace=6&gsrlimit=24" +
            "&prop=imageinfo&iiprop=url&iiurlwidth=480&format=json"
        val root = runCatching {
            JSONObject(fetchText(url, userAgent = WIKI_USER_AGENT))
        }.getOrNull() ?: return emptyList()
        val pages = root.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val out = ArrayList<ImageResultItem>()
        val keys = pages.keys()
        val ordered = ArrayList<JSONObject>()
        while (keys.hasNext()) {
            pages.optJSONObject(keys.next())?.let { ordered.add(it) }
        }
        ordered.sortBy { it.optInt("index", Int.MAX_VALUE) }
        for (page in ordered) {
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val thumb = info.optString("thumburl").ifBlank { info.optString("url") }
            val image = info.optString("url").ifBlank { thumb }
            val pageUrl = info.optString("descriptionurl").trim()
            val title = page.optString("title").removePrefix("File:").ifBlank { query }
            if (thumb.isEmpty() || pageUrl.isEmpty()) continue
            out.add(ImageResultItem(title, thumb, image, pageUrl, "Wikimedia Commons"))
            if (out.size >= 24) break
        }
        return out
    }

    // --------------------------------------------------- búsqueda por imagen

    private fun searchYandexByImage(bitmap: Bitmap): List<ImageResultItem> {
        val scaled = scaleForUpload(bitmap, 1200)
        val bytes = ByteArrayOutputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
        if (scaled !== bitmap) scaled.recycle()
        if (bytes.isEmpty()) return emptyList()
        val boundary = "----SssBoundary" + System.nanoTime()
        val uploadUrl = "https://yandex.com/images/search?rpt=imageview&format=json" +
            "&request=%7B%22blocks%22%3A%5B%7B%22block%22%3A%22b-page_type_search-by-image__link%22%7D%5D%7D"
        val response = postMultipart(
            url = uploadUrl,
            fieldName = "upfile",
            fileName = "blob",
            contentType = "image/jpeg",
            data = bytes,
            boundary = boundary,
            referer = "https://yandex.com/images/",
        )
        val root = JSONObject(response)
        val block = root.optJSONArray("blocks")?.optJSONObject(0)
        val params = block?.optJSONObject("params")
        val cbirId = params?.optString("cbirId").orEmpty().trim()
        if (cbirId.isEmpty()) return emptyList()
        val resultUrl = "https://yandex.com/images/search?rpt=imageview" +
            "&cbir_id=${Uri.encode(cbirId)}&cbir_page=similar"
        val html = fetchText(resultUrl, referer = "https://yandex.com/images/")
        return parseYandexHtml(html, "")
    }

    private fun scaleForUpload(source: Bitmap, maxSide: Int): Bitmap {
        val w = source.width
        val h = source.height
        val maxDim = maxOf(w, h)
        if (maxDim <= maxSide) return source
        val ratio = maxSide.toFloat() / maxDim
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, nw, nh, true)
    }

    private fun postMultipart(
        url: String,
        fieldName: String,
        fileName: String,
        contentType: String,
        data: ByteArray,
        boundary: String,
        referer: String? = null,
    ): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 9000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag())
            if (referer != null) setRequestProperty("Referer", referer)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        try {
            conn.outputStream.use { out ->
                val head = "--$boundary\r\n" +
                    "Content-Disposition: form-data; name=\"$fieldName\"; filename=\"$fileName\"\r\n" +
                    "Content-Type: $contentType\r\n\r\n"
                out.write(head.toByteArray(Charsets.UTF_8))
                out.write(data)
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
            }
            val code = conn.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun searchYandexImages(query: String): List<ImageResultItem> {
        val html = fetchText("https://yandex.com/images/search?text=${Uri.encode(query)}")
        return parseYandexHtml(html, query)
    }

    private fun parseYandexHtml(html: String, query: String): List<ImageResultItem> {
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
                if (out.size >= 24) break
            }
            if (out.isNotEmpty()) return out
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
        val decoded = decodeHtmlEntities(input)
        val noTags = decoded.replace(Regex("<[^>]*>"), " ")
        return decodeHtmlEntities(noTags).replace(Regex("\\s+"), " ").trim()
    }

    private fun hostOf(url: String): String =
        runCatching { Uri.parse(url).host?.removePrefix("www.").orEmpty() }.getOrDefault("")
}
