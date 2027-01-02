package com.snakescreensearch.search

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.CountDownLatch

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

    suspend fun searchText(
        provider: SearchProvider,
        query: String,
        page: Int = 0,
    ): List<SearchResultItem> = withContext(Dispatchers.IO) {
        when (provider) {
            SearchProvider.GOOGLE -> searchGoogle(query, page)
            SearchProvider.WIKIPEDIA -> searchWikipedia(query, page)
            SearchProvider.DUCKDUCKGO -> searchDuckDuckGo(query, page)
            SearchProvider.BING -> searchBing(query, page)
            SearchProvider.YANDEX -> if (page == 0) searchYandexText(query) else emptyList()
            SearchProvider.BRAVE -> searchBrave(query, page)
            SearchProvider.MOJEEK -> searchMojeek(query, page)
            SearchProvider.STARTPAGE -> searchStartpage(query, page)
        }
    }

    suspend fun searchImages(
        provider: ImageProvider,
        query: String,
        crop: Bitmap? = null,
        page: Int = 0,
    ): List<ImageResultItem> = withContext(Dispatchers.IO) {
        if (crop != null && provider == ImageProvider.GOOGLE) {
            val reverse = runCatching { searchGoogleByImage(crop, query) }.getOrNull().orEmpty()
            if (reverse.isNotEmpty()) return@withContext reverse
            // Sin resultados de Google: no usar Yandex ni ningún otro proveedor.
            return@withContext emptyList()
        }
        if (crop != null && provider == ImageProvider.YANDEX) {
            val reverse = runCatching { searchYandexByImage(crop) }.getOrNull().orEmpty()
            if (reverse.isNotEmpty()) return@withContext reverse
            return@withContext emptyList()
        }
        if (query.isBlank()) return@withContext emptyList()
        when (provider) {
            ImageProvider.GOOGLE -> searchGoogleImages(query, page)
            ImageProvider.DUCKDUCKGO -> searchDuckDuckGoImages(query, page)
            ImageProvider.BING -> searchBingImages(query, page)
            ImageProvider.YANDEX -> if (page == 0) searchYandexImages(query) else emptyList()
            ImageProvider.OPENVERSE -> searchOpenverseImages(query, page)
            ImageProvider.WIKIMEDIA -> searchWikimediaImages(query, page)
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

    private fun searchWikipedia(query: String, page: Int): List<SearchResultItem> {
        val lang = if (Locale.getDefault().language == "en") "en" else "es"
        val base = "https://$lang.wikipedia.org"
        val url = "$base/w/api.php?action=query&list=search" +
            "&srsearch=${Uri.encode(query)}&format=json&utf8=1&srlimit=8&sroffset=${page * 8}"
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

    private fun searchGoogle(query: String, page: Int): List<SearchResultItem> {
        val web = runCatching { searchGoogleWebWebview(query, page) }.getOrNull().orEmpty()
        if (web.isNotEmpty()) return web
        if (page > 0) return emptyList()
        val news = runCatching { searchGoogleNewsRss(query) }.getOrNull().orEmpty()
        if (news.isNotEmpty()) return news
        val books = runCatching { searchGoogleBooks(query) }.getOrNull().orEmpty()
        if (books.isNotEmpty()) return books
        // Sin resultados de Google: no contactar a ningún otro proveedor.
        return emptyList()
    }

    private fun searchGoogleWebWebview(query: String, page: Int): List<SearchResultItem> {
        val lang = Locale.getDefault().language
        val hl = if (lang == "es") "es" else "en"
        val gl = if (lang == "es") "ES" else "US"
        val url = "https://www.google.com/search?q=${Uri.encode(query)}&num=10&hl=$hl&gl=$gl&udm=14&start=${page * 10}"
        val raw = googleWebLoad(url, GOOGLE_WEB_EXTRACT_JS) ?: return emptyList()
        return parseGoogleWebResults(raw)
    }

    // ----------------------------------------------------------- Google con WebView

    // Google exige JavaScript para su página web. Este WebView headless se ejecuta
    // en un hilo propio y solo se usa cuando el usuario elige Google: nunca
    // contacta a otros proveedores.
    private val googleWebThread = Thread({
        Looper.prepare()
        val handler = Handler(Looper.myLooper()!!)
        val webView = WebView(appContext)
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.loadsImagesAutomatically = true
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.userAgentString = USER_AGENT
        webView.setWebViewClient(object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                googleWebPageLatch.get()?.countDown()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                googleWebPageLatch.get()?.countDown()
            }
        })
        googleWebView = webView
        googleWebHandler = handler
        googleWebReady.countDown()
        webView.loadUrl("about:blank")
        Looper.loop()
    }, "snake-google-webview").apply { isDaemon = true }

    private val googleWebReady = CountDownLatch(1)
    private val googleWebCalls = Executors.newSingleThreadExecutor { r -> Thread(r, "snake-google-web-call") }
    @Volatile private var googleWebView: WebView? = null
    @Volatile private var googleWebHandler: Handler? = null
    private val googleWebPageLatch = AtomicReference<CountDownLatch?>()
    private val googleWebEvalLatch = AtomicReference<CountDownLatch?>()
    private val googleWebEvalResult = AtomicReference<String?>()
    private lateinit var appContext: Context
    private var webViewStarted = false

    fun init(context: Context) {
        appContext = context.applicationContext
        startWebView()
    }

    @Synchronized
    private fun startWebView() {
        if (webViewStarted) return
        webViewStarted = true
        googleWebThread.start()
    }

    private fun googleWebLoadScrolled(url: String, script: String, rounds: Int = 4): String? {
        if (!::appContext.isInitialized) return null
        startWebView()
        if (!googleWebReady.await(5, TimeUnit.SECONDS)) return null
        val future = googleWebCalls.submit<String?> {
            val pageLatch = CountDownLatch(1)
            googleWebPageLatch.set(pageLatch)
            val handler = googleWebHandler ?: return@submit null
            handler.post {
                try {
                    googleWebView?.loadUrl(url)
                } catch (_: Throwable) {
                    pageLatch.countDown()
                }
            }
            if (!pageLatch.await(25, TimeUnit.SECONDS)) return@submit null
            Thread.sleep(1500)
            repeat(rounds) {
                val scrollLatch = CountDownLatch(1)
                googleWebEvalLatch.set(scrollLatch)
                handler.post {
                    try {
                        googleWebView?.evaluateJavascript(SCROLL_IMAGES_JS) { scrollLatch.countDown() }
                    } catch (_: Throwable) {
                        scrollLatch.countDown()
                    }
                }
                if (!scrollLatch.await(10, TimeUnit.SECONDS)) return@submit null
                Thread.sleep(1200)
            }
            var raw: String? = null
            repeat(3) { attempt ->
                val evalLatch = CountDownLatch(1)
                googleWebEvalLatch.set(evalLatch)
                handler.post {
                    try {
                        googleWebView?.evaluateJavascript(script) { value ->
                            googleWebEvalResult.set(value)
                            evalLatch.countDown()
                        }
                    } catch (_: Throwable) {
                        evalLatch.countDown()
                    }
                }
                if (!evalLatch.await(15, TimeUnit.SECONDS)) return@submit null
                raw = googleWebEvalResult.get()
                val hasResults = runCatching { JSONArray(raw).length() > 0 }.getOrDefault(false)
                if (hasResults) return@submit raw
                Thread.sleep(1500)
            }
            raw
        }
        return try {
            future.get(60, TimeUnit.SECONDS)
        } catch (_: Exception) {
            null
        }
    }

    private fun googleWebLoad(url: String, script: String): String? {
        if (!::appContext.isInitialized) return null
        startWebView()
        if (!googleWebReady.await(5, TimeUnit.SECONDS)) return null
        val future = googleWebCalls.submit<String?> {
            val pageLatch = CountDownLatch(1)
            val evalLatch = CountDownLatch(1)
            googleWebPageLatch.set(pageLatch)
            googleWebEvalLatch.set(evalLatch)
            googleWebEvalResult.set(null)
            val handler = googleWebHandler ?: return@submit null
            handler.post {
                try {
                    googleWebView?.loadUrl(url)
                } catch (_: Throwable) {
                    pageLatch.countDown()
                }
            }
            if (!pageLatch.await(25, TimeUnit.SECONDS)) return@submit null
            Thread.sleep(2000)
            var raw: String? = null
            repeat(3) { attempt ->
                val evalLatch = CountDownLatch(1)
                googleWebEvalLatch.set(evalLatch)
                handler.post {
                    try {
                        googleWebView?.evaluateJavascript(script) { value ->
                            googleWebEvalResult.set(value)
                            evalLatch.countDown()
                        }
                    } catch (_: Throwable) {
                        evalLatch.countDown()
                    }
                }
                if (!evalLatch.await(15, TimeUnit.SECONDS)) return@submit null
                raw = googleWebEvalResult.get()
                val hasResults = runCatching { JSONArray(raw).length() > 0 }.getOrDefault(false)
                if (hasResults) return@submit raw
                Thread.sleep(2000)
            }
            raw
        }
        return try {
            future.get(45, TimeUnit.SECONDS)
        } catch (_: Exception) {
            null
        }
    }

    private fun parseGoogleWebResults(raw: String?): List<SearchResultItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = ArrayList<SearchResultItem>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val title = item.optString("title").trim()
                val snippet = item.optString("snippet").trim()
                val goto = item.optString("goto").trim()
                val ping = item.optString("ping").trim()
                val fallback = item.optString("fallback").trim()
                val url = resolveGoogleRedirect(goto)
                    ?: resolveGoogleRedirect(ping)
                    ?: fallback
                if (!url.startsWith("http")) continue
                out.add(SearchResultItem(title.take(120), snippet.take(300), url))
                if (out.size >= 8) break
                Thread.sleep(120)
            }
            out
        }.getOrNull().orEmpty()
    }

    private fun resolveGoogleRedirect(goto: String): String? {
        if (goto.isBlank()) return null
        val target = runCatching {
            if (goto.startsWith("http://") || goto.startsWith("https://")) goto
            else "https://www.google.com$goto"
        }.getOrNull() ?: return null
        repeat(2) { attempt ->
            val resolved = resolveGoogleRedirectOnce(target)
            if (resolved != null) return resolved
            if (attempt == 0) Thread.sleep(700)
        }
        return null
    }

    private fun resolveGoogleRedirectOnce(target: String): String? {
        return runCatching {
            val conn = URL(target).openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.requestMethod = "GET"
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", USER_AGENT)
                conn.setRequestProperty(
                    "Accept-Language",
                    if (Locale.getDefault().language == "es") "es-ES,es;q=0.9" else "en-US,en;q=0.9",
                )
                val code = conn.responseCode
                val location = conn.getHeaderField("Location")
                when {
                    code in 300..399 && !location.isNullOrBlank() ->
                        if (location.startsWith("http")) location else java.net.URI.create(target).resolve(location).toString()
                    else -> null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private val GOOGLE_WEB_EXTRACT_JS = """
        (function () {
          var consent = document.querySelector('#L2AGLb');
          if (consent) {
            consent.click();
            var end = Date.now() + 1200;
            while (Date.now() < end) {}
          }
          var out = [];
          var seen = {};
          var boxes = document.querySelectorAll('div.MjjYud');
          boxes.forEach(function (box) {
            if (out.length >= 8) return;
            var a = box.querySelector('a.UBFage');
            if (!a) return;
            var href = a.href || '';
            if (!href || href.indexOf('google.com/goto') < 0) return;
            var lines = (a.innerText || '').split('\n')
              .map(function (s) { return s.trim(); })
              .filter(function (s) { return s.length > 0; });
            var urlIdx = -1;
            for (var i = 0; i < lines.length; i++) {
              if (lines[i].indexOf('http') === 0) { urlIdx = i; break; }
            }
            var title = '';
            var snippet = '';
            var fallback = '';
            if (urlIdx >= 0) {
              fallback = lines[urlIdx];
              title = lines[urlIdx + 1] || '';
              snippet = lines.slice(urlIdx + 2).join(' ').replace(/\s+/g, ' ').trim();
            } else {
              title = lines[0] || '';
              snippet = lines.slice(1).join(' ').replace(/\s+/g, ' ').trim();
            }
            title = title.replace(/\s+/g, ' ').slice(0, 160);
            snippet = snippet.slice(0, 300);
            if (title.length < 3) return;
            if (seen[href]) return;
            seen[href] = true;
            out.push({
                title: title,
                snippet: snippet,
                goto: href,
                ping: a.getAttribute('ping') || '',
                fallback: fallback
            });
          });
          return out;
        })()
    """.trimIndent()

    private val GOOGLE_IMAGES_EXTRACT_JS = """
    (function () {
      var maxTiles = 32;
      function isHttp(v) { return typeof v === 'string' && v.indexOf('http') === 0; }
      function abs(v) { try { return new URL(v, location.href).href; } catch (e) { return ''; } }
      function unescapeUrls(v) {
        return v.replace(/\u003d/gi, '=').replace(/\u0026/gi, '&')
          .replace(/\u003a/gi, ':').replace(/\u002f/gi, '/');
      }
      function isGoogleHost(v) { return /\.(google|gstatic)\.com\//i.test(v) || v.indexOf('google.com/') === 0; }
      function isImageUrl(v) { return /\.(jpe?g|png|webp|gif|svg)(\?|$)/i.test(v); }
      function isThumbUrl(v) { return isHttp(v) && v.indexOf('google.com/logos') < 0; }
      function isRealThumb(v) {
        if (!isThumbUrl(v)) return false;
        if (v === location.href) return false;
        if (v.indexOf(location.href) === 0) return false;
        var pageBase = location.href.split('#')[0];
        if (v === pageBase || v.indexOf(pageBase) === 0) return false;
        if (v.indexOf('google.com/search') === 0 && !isImageUrl(v)) return false;
        return true;
      }
      function thumbOf(img) {
        var attrs = [
          img.getAttribute('data-jslayout-progressive-load'),
          img.getAttribute('data-src'),
          img.getAttribute('data-lazy-src'),
          img.currentSrc || img.src
        ];
        for (var i = 0; i < attrs.length; i++) {
          var v = abs(attrs[i] || '');
          if (isRealThumb(v)) return v;
        }
        var sets = [img.getAttribute('srcset'), img.getAttribute('data-srcset')];
        for (var j = 0; j < sets.length; j++) {
          var set = sets[j];
          if (!set) continue;
          var first = set.split(',')[0].trim().split(' ')[0];
          var a = abs(first);
          if (isRealThumb(a)) return a;
        }
        return '';
      }
      function inTile(img) {
        return !!img.closest('div.DeNS1c, div.RmwKgd, div.bFtXbb, div[jsname="G3m5s"]');
      }
      var fullUrls = [];
      var scripts = Array.prototype.slice.call(document.scripts);
      var urlRe = /https?:\/\/[^"'`\s<>\\]{5,600}?\.(?:jpe?g|png|webp|gif|svg)(?:\?[^"'`\s<>]*)?/gi;
      scripts.forEach(function (sc) {
        var t = sc.textContent || '';
        urlRe.lastIndex = 0;
        var m;
        while ((m = urlRe.exec(t)) && fullUrls.length < 100) {
          var v = unescapeUrls(m[0]);
          if (!isHttp(v) || isGoogleHost(v) || !isImageUrl(v)) continue;
          if (fullUrls.indexOf(v) < 0) fullUrls.push(v);
        }
      });
      var tiles = [];
      var seenThumb = {};
      Array.prototype.slice.call(document.images).forEach(function (img) {
        if (tiles.length >= maxTiles) return;
        if (!inTile(img)) return;
        var alt = (img.alt || '').trim();
        if (alt.length < 4) return;
        if (img.naturalWidth === 0) return;
        var thumb = thumbOf(img);
        if (!thumb || seenThumb[thumb]) return;
        seenThumb[thumb] = true;
        var link = img.closest ? img.closest('a') : null;
        var page = link && link.href ? link.href : '';
        if (!page || page.indexOf('google.com/search') === 0) page = location.href;
        tiles.push({title: alt.slice(0, 160), thumb: thumb, page: page});
      });
      var anchors = Array.prototype.slice.call(document.querySelectorAll(
        'a[href*="imgurl"],a[href*="imgrefurl"],a[href*="/imgres"]'
      ));
      anchors.forEach(function (a) {
        if (tiles.length >= maxTiles) return;
        var u;
        try { u = new URL(a.href, location.href); } catch (e) { return; }
        var full = u.searchParams.get('imgurl') || '';
        var page = u.searchParams.get('imgrefurl') || '';
        if (!isHttp(full) || !isImageUrl(full)) return;
        var img = a.querySelector('img');
        var thumb = img ? thumbOf(img) : '';
        if (!thumb) thumb = full;
        if (seenThumb[thumb]) return;
        seenThumb[thumb] = true;
        tiles.push({
          title: ((img && img.alt ? img.alt : '') || page || 'Imagen').slice(0, 160),
          thumb: thumb,
          page: page || location.href
        });
      });
      if (fullUrls.length > tiles.length) fullUrls = fullUrls.slice(0, tiles.length);
      var out = [];
      var useFull = fullUrls.length >= 2 && tiles.length >= 2 &&
        fullUrls.length >= tiles.length - 2;
      if (useFull) {
        for (var i = 0; i < tiles.length; i++) {
          out.push({
            title: tiles[i].title,
            thumb: tiles[i].thumb,
            image: i < fullUrls.length ? fullUrls[i] : tiles[i].thumb,
            page: tiles[i].page,
            source: 'Google'
          });
        }
      } else {
        for (var j = 0; j < tiles.length; j++) {
          out.push({
            title: tiles[j].title,
            thumb: tiles[j].thumb,
            image: tiles[j].thumb,
            page: tiles[j].page,
            source: 'Google'
          });
        }
      }
      return out.slice(0, 24);
    })()
""".trimIndent()

    private fun parseGoogleImageResults(raw: String?, query: String): List<ImageResultItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = ArrayList<ImageResultItem>()
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val thumb = item.optString("thumb").trim()
                if (!thumb.startsWith("http") || !seen.add(thumb)) continue
                val image = item.optString("image").trim().ifBlank { thumb }
                val page = item.optString("page").trim()
                out.add(
                    ImageResultItem(
                        title = item.optString("title").trim().ifBlank { query },
                        thumbnailUrl = thumb,
                        imageUrl = image,
                        pageUrl = page.ifBlank { "https://www.google.com/search?tbm=isch&q=${Uri.encode(query)}" },
                        source = "Google",
                    )
                )
                if (out.size >= 24) break
            }
            out
        }.getOrNull().orEmpty()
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
            fetchText(
                "https://yandex.com/search/?text=${Uri.encode(query)}&lr=10000",
                referer = "https://yandex.com/",
            )
        }.getOrNull() ?: return emptyList()
        val out = ArrayList<SearchResultItem>()
        val seen = HashSet<String>()
        val linkRegex = Regex(
            "<a[^>]+href=\"([^\"]+)\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        fun resolveTarget(rawHref: String): String? {
            var href = decodeHtmlEntities(rawHref).trim()
            if (href.startsWith("//")) href = "https:$href"
            if (href.startsWith("/")) return null
            if (!href.startsWith("http")) return null
            val uri = runCatching { Uri.parse(href) }.getOrNull() ?: return null
            val host = uri.host.orEmpty().lowercase()
            if (!host.contains("yandex") && !host.endsWith("ya.ru")) return href
            for (key in listOf("url", "to", "text", "redir")) {
                val target = uri.getQueryParameter(key)?.trim().orEmpty()
                if (target.startsWith("http://") || target.startsWith("https://")) {
                    val innerHost = runCatching { Uri.parse(target).host.orEmpty() }.getOrDefault("")
                    if (!innerHost.contains("yandex") && !innerHost.endsWith("ya.ru")) return target
                }
            }
            return null
        }
        for (match in linkRegex.findAll(html)) {
            val url = resolveTarget(match.groupValues[1]) ?: continue
            if (!seen.add(url)) continue
            val title = stripHtml(match.groupValues[2])
            if (title.length < 8) continue
            out.add(SearchResultItem(title.take(120), "", url))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchBing(query: String, page: Int): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://www.bing.com/search?q=${Uri.encode(query)}&first=${1 + page * 10}")
        }.getOrNull() ?: return emptyList()
        return parseBingHtml(html)
    }

    private fun parseBingHtml(html: String): List<SearchResultItem> {
        val blockRegex = Regex(
            "<li class=\"b_algo\"[^>]*>(.*?)</li>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val linkRegex = Regex(
            "<a[^>]+href=\"([^\"]+)\"[^>]*>(.*?)</a>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
        val headingRegex = Regex("<h2[^>]*>(.*?)</h2>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val snippetRegex = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val out = ArrayList<SearchResultItem>()
        val seen = HashSet<String>()
        for (block in blockRegex.findAll(html)) {
            val body = block.groupValues[1]
            val heading = headingRegex.find(body)?.groupValues?.getOrNull(1)?.let(::stripHtml).orEmpty()
            val linkMatch = linkRegex.findAll(body).firstOrNull { candidate ->
                val candidateUrl = decodeHtmlEntities(candidate.groupValues[1]).trim()
                candidateUrl.startsWith("http") &&
                    !candidateUrl.contains("bing.com") &&
                    !candidateUrl.contains("microsoft.com") &&
                    !candidateUrl.contains("bing.net")
            } ?: continue
            val url = decodeHtmlEntities(linkMatch.groupValues[1]).trim()
            val title = if (heading.isNotEmpty()) heading.take(120) else stripHtml(linkMatch.groupValues[2]).take(120)
            if (title.isEmpty()) continue
            val snippet = snippetRegex.findAll(body)
                .map { stripHtml(it.groupValues[1]) }
                .firstOrNull { it.length >= 20 }
                .orEmpty()
            if (!seen.add(url)) continue
            out.add(SearchResultItem(title, snippet, url))
            if (out.size >= 8) break
        }
        return out
    }

    private fun searchBrave(query: String, page: Int): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://search.brave.com/search?q=${Uri.encode(query)}&source=web&offset=${page * 10}")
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

    private fun searchMojeek(query: String, page: Int): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://www.mojeek.com/search?q=${Uri.encode(query)}&s=${page * 10}")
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

    private fun searchDuckDuckGo(query: String, page: Int): List<SearchResultItem> {
        val html = runCatching {
            fetchText("https://html.duckduckgo.com/html/?q=${Uri.encode(query)}&s=${page * 10}")
        }.getOrNull()
        if (html != null) {
            val parsed = parseDuckDuckGoHtml(html)
            if (parsed.isNotEmpty()) return parsed.take(8)
        }
        if (page > 0) return emptyList()
        return searchDuckDuckGoInstant(query).take(8)
    }

    private suspend fun searchStartpage(query: String, page: Int): List<SearchResultItem> {
        val html = runCatching {
            fetchText(
                "https://www.startpage.com/sp/search?query=${Uri.encode(query)}&page=${page + 1}",
                referer = "https://www.startpage.com/",
            )
        }.getOrNull() ?: return emptyList()
        return parseStartpageResults(html)
    }

    /**
     * Conservative Startpage parser: only recognized result-title links are used.
     * There is intentionally no broad anchor fallback, so a changed layout yields
     * the specific empty state instead of unrelated navigation links.
     */
    internal fun parseStartpageResults(html: String): List<SearchResultItem> {
        val document = Jsoup.parse(html, "https://www.startpage.com/")
        val selectors = listOf(
            "a[data-testid=\"gl-title-link\"]",
            "a.result-link",
            "a.w-gl__result-title",
            "div.w-gl__result-title a[href]",
        )
        val out = ArrayList<SearchResultItem>()
        val seen = HashSet<String>()
        for (selector in selectors) {
            for (element in document.select(selector)) {
                if (out.size >= 8) break
                val url = element.absUrl("href").trim()
                val title = element.text().trim()
                if (url.contains("startpage.com") || !url.startsWith("http") || title.length < 8) continue
                if (!seen.add(url)) continue
                out.add(SearchResultItem(title.take(120), "", url))
            }
            if (out.size >= 8) break
        }
        return out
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

    private fun searchDuckDuckGoImages(query: String, page: Int): List<ImageResultItem> {
        val html = fetchText(
            "https://duckduckgo.com/?q=${Uri.encode(query)}&iax=images&ia=images",
        )
        val vqd = Regex("vqd=[\"']?([\\d-]+)").find(html)?.groupValues?.getOrNull(1)
            ?: return emptyList()
        val json = fetchText(
            "https://duckduckgo.com/i.js?l=wt-wt&o=json&q=${Uri.encode(query)}" +
                "&vqd=$vqd&f=,,,&p=${page + 1}",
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

    private fun searchBingImages(query: String, page: Int): List<ImageResultItem> {
        val html = fetchText(
            "https://www.bing.com/images/async?q=${Uri.encode(query)}" +
                "&first=${1 + page * 20}&count=20&scenario=ImageBasicHover&datsrc=N_I&layout=RowBased&mmasync=1",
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

    private fun searchGoogleImages(query: String, page: Int): List<ImageResultItem> {
        val lang = Locale.getDefault().language
        val hl = if (lang == "es") "es" else "en"
        val gl = if (lang == "es") "ES" else "US"
        val url = "https://www.google.com/search?tbm=isch&q=${Uri.encode(query)}&hl=$hl&gl=$gl&start=${page * 20}"
        val raw = googleWebLoadScrolled(url, GOOGLE_IMAGES_EXTRACT_JS, 5)
        val parsed = raw?.let { parseGoogleImageResults(it, query) }.orEmpty()
        if (parsed.isNotEmpty()) return parsed
        val html = runCatching { fetchText(url, referer = "https://www.google.com/") }.getOrNull()
        return if (html != null) parseGoogleImageHtml(html, query) else emptyList()
    }

    private val SCROLL_IMAGES_JS = """
        (function () {
          window.scrollTo(0, document.body.scrollHeight);
          var els = document.querySelectorAll('div, section, li, ul');
          for (var i = 0; i < els.length; i++) {
            var e = els[i];
            if (e.scrollHeight > e.clientHeight + 500 && e.clientHeight > 400) {
              try { e.scrollTop = e.scrollHeight; } catch (err) {}
            }
          }
          return 'ok';
        })()
    """.trimIndent()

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

    private fun searchGoogleByImage(bitmap: Bitmap, query: String): List<ImageResultItem> {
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
                out.add(ImageResultItem(query, url, url, lensUrl, hostOf(url)))
                if (out.size >= 24) break
            }
            return out
        } finally {
            conn.disconnect()
        }
    }

    private fun searchOpenverseImages(query: String, page: Int): List<ImageResultItem> {
        val url = "https://api.openverse.org/v1/images/?q=${Uri.encode(query)}" +
            "&page_size=24&mature=false&page=${page + 1}"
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

    private fun searchWikimediaImages(query: String, page: Int): List<ImageResultItem> {
        val url = "https://commons.wikimedia.org/w/api.php?action=query" +
            "&generator=search&gsrsearch=${Uri.encode(query)}&gsrnamespace=6&gsrlimit=24" +
            "&gsroffset=${page * 24}" +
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
        val rawItems = ArrayList<JSONObject>()
        fun collect(node: JSONObject) {
            val hasOrig = node.optString("origUrl").startsWith("http")
            val snippet = node.optJSONObject("snippet")
            val page = snippet?.optString("url").orEmpty().trim().ifBlank { node.optString("origUrl").trim() }
            val image = node.optString("origUrl").trim()
                .ifBlank { node.optString("image").trim() }
                .ifBlank { snippet?.optString("thumb", "").orEmpty().trim() }
            if (page.startsWith("http") && image.startsWith("http")) {
                if (hasOrig || snippet != null) rawItems.add(node)
            }
        }
        fun findItems(node: Any?, depth: Int = 0) {
            if (depth > 18) return
            when (node) {
                is JSONObject -> {
                    collect(node)
                    val keys = node.keys()
                    while (keys.hasNext()) findItems(node.opt(keys.next()), depth + 1)
                }
                is JSONArray -> {
                    for (i in 0 until node.length()) findItems(node.opt(i), depth + 1)
                }
            }
        }
        val stateRegex = Regex("data-state=\"([^\"]*)\"")
        for (match in stateRegex.findAll(html)) {
            val decoded = decodeHtmlEntities(match.groupValues[1])
            if (!decoded.contains("serpList") && !decoded.contains("origUrl")) continue
            val root = runCatching { JSONObject(decoded) }.getOrNull() ?: continue
            findItems(root)
        }
        // Algunas respuestas incrustan el JSON en scripts sin data-state.
        if (rawItems.isEmpty()) {
            val scriptRegex = Regex("(?:window\\.__INITIAL_STATE__|initialState)\\s*=\\s*(\\{.*?\\});", RegexOption.DOT_MATCHES_ALL)
            scriptRegex.find(html)?.groupValues?.getOrNull(1)?.let { raw ->
                runCatching { JSONObject(raw) }.getOrNull()?.let { findItems(it) }
            }
        }
        val out = ArrayList<ImageResultItem>()
        val seen = HashSet<String>()
        rawItems.sortedBy { it.optInt("pos", Int.MAX_VALUE) }.forEach { item ->
            val snippet = item.optJSONObject("snippet")
            val page = snippet?.optString("url").orEmpty().trim()
                .ifBlank { item.optString("origUrl").trim() }
            val title = stripHtml(
                snippet?.optString("title").orEmpty().ifBlank { item.optString("alt") },
            ).ifBlank { query }
            val rawThumb = item.optString("image").trim()
            var thumb = if (rawThumb.startsWith("//")) "https:$rawThumb" else rawThumb
            if (thumb.isBlank()) thumb = item.optString("origUrl").trim()
            val image = item.optString("origUrl").trim().ifBlank { thumb }
            if (thumb.isEmpty() || page.isEmpty() || !seen.add(page)) return@forEach
            val source = snippet?.optString("domain").orEmpty().trim().ifBlank { hostOf(page) }
            out.add(ImageResultItem(title, thumb, image, page, source))
            if (out.size >= 24) return out
        }
        return out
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
