package com.snakescreensearch.ui

import android.content.Context
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as Material3Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import org.json.JSONObject
import java.util.Locale

@Immutable
data class AppStrings(
    val languageCode: String,
    private val translations: Map<String, String>,
) {
    fun translate(text: String): String = translations[text] ?: text
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings("es", emptyMap()) }

private object AppStringsStore {
    private val loadedLanguages = HashMap<String, Map<String, String>>()

    @Synchronized
    fun forLanguage(context: Context, languageCode: String): Map<String, String> {
        val code = resolveCode(languageCode)
        loadedLanguages[code]?.let { return it }
        var map = loadLanguage(context, code)
        if (map == null) {
            val base = code.substringBefore('-')
            if (base != code) map = loadLanguage(context, base)
        }
        val finalMap = map.orEmpty()
        loadedLanguages[code] = finalMap
        return finalMap
    }

    private fun loadLanguage(context: Context, code: String): Map<String, String>? {
        return runCatching {
            val raw = context.assets.open("i18n/$code.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val obj = JSONObject(raw)
            val map = HashMap<String, String>(obj.length())
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                map[key] = obj.optString(key)
            }
            map
        }.getOrNull()
    }

    private fun resolveCode(pref: String): String {
        if (pref.isNotBlank() && pref != "system") {
            if (pref.startsWith("zh", ignoreCase = true)) {
                return if (pref.contains("TW") || pref.contains("HK") || pref.contains("Hant")) "zh-TW" else "zh-CN"
            }
            return pref
        }
        val locale = Locale.getDefault()
        val tag = locale.toLanguageTag()
        if (tag.startsWith("zh", ignoreCase = true)) {
            return if (tag.contains("TW") || tag.contains("HK") || tag.contains("Hant")) "zh-TW" else "zh-CN"
        }
        return locale.language.ifBlank { "en" }
    }
}

@Composable
fun rememberAppStrings(languageCode: String): AppStrings {
    val context = LocalContext.current
    return remember(languageCode, context) {
        AppStrings(languageCode, AppStringsStore.forLanguage(context, languageCode))
    }
}

fun appStrings(context: Context, languageCode: String): AppStrings =
    AppStrings(languageCode, AppStringsStore.forLanguage(context, languageCode))

/** Texto localizado según el idioma de la app elegido en Ajustes. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    Material3Text(
        text = LocalAppStrings.current.translate(text),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}
