package com.snakescreensearch.translation

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Traductor explícito (solo al pulsar Traducir): usa un servicio HTTPS sin clave
 * y cae al diccionario local ES<->EN si no hay red o el servicio falla.
 */
object TranslationClient {

    private val local = LocalTranslator()
    private val cache = ConcurrentHashMap<String, String>()

    suspend fun translate(
        text: String,
        source: TranslationSource,
        target: TranslationTarget,
    ): String {
        val input = text.trim()
        if (input.isEmpty() || input.none { it.isLetterOrDigit() }) return text
        val sourceCode = source.code ?: local.detectLanguage(input) ?: run {
            when (target) {
                TranslationTarget.SPANISH -> "en"
                TranslationTarget.ENGLISH -> "es"
                TranslationTarget.AUTO -> "en"
            }
        }
        val dest = when (target) {
            TranslationTarget.AUTO -> if (sourceCode == "es") "en" else "es"
            TranslationTarget.SPANISH -> "es"
            TranslationTarget.ENGLISH -> "en"
        }
        if (sourceCode == dest) return input

        val key = "$sourceCode|$dest|$input"
        cache[key]?.let { return it }
        val sourceEnum = if (sourceCode == "es") TranslationSource.SPANISH else TranslationSource.ENGLISH
        val online = withContext(Dispatchers.IO) {
            runCatching { translateOnline(input, sourceCode, dest) }.getOrNull()
        }
        val result = online?.takeIf { it.isNotBlank() }
            ?: local.translate(input, sourceEnum, target)
        if (result.isNotBlank()) cache[key] = result
        return result
    }

    private fun translateOnline(text: String, source: String, target: String): String? {
        val chunks = splitChunks(text, 360)
        if (chunks.isEmpty()) return null
        val out = ArrayList<String>(chunks.size)
        for (chunk in chunks) {
            val url = "https://api.mymemory.translated.net/get?q=${Uri.encode(chunk)}" +
                "&langpair=${Uri.encode("$source|$target")}"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 8000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SnakeScreenSearch/0.1 (FOSS Android app)")
                setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag())
            }
            val body = try {
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
            if (json.optInt("responseStatus", 0) != 200) return null
            val translated = json.optJSONObject("responseData")
                ?.optString("translatedText")
                .orEmpty()
                .trim()
            if (translated.isBlank() || translated.contains("MYMEMORY WARNING", ignoreCase = true)) {
                return null
            }
            out.add(translated)
        }
        return out.joinToString(" ")
    }

    private fun splitChunks(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val result = ArrayList<String>()
        var rest = text.trim()
        while (rest.isNotEmpty()) {
            if (rest.length <= maxChars) {
                result.add(rest)
                break
            }
            var cut = rest.lastIndexOf(' ', maxChars).takeIf { it > maxChars / 3 } ?: maxChars
            result.add(rest.substring(0, cut).trim())
            rest = rest.substring(cut).trim()
        }
        return result.filter { it.isNotEmpty() }
    }
}
