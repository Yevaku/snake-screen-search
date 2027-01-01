package com.snakescreensearch.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import com.googlecode.tesseract.android.TessBaseAPI
import com.snakescreensearch.accessibility.ScreenNode
import java.io.File
import kotlin.math.roundToInt

/**
 * Reconocimiento óptico de caracteres 100% local con Tesseract (FOSS, Apache 2.0).
 *
 * Devuelve palabras individuales con su rectángulo exacto en píxeles de la captura,
 * lo que permite seleccionar texto con precisión y resaltar solo la palabra/línea.
 * No usa red ni servicios de Google.
 */
class OcrEngine(context: Context) {

    private val appContext = context.applicationContext
    private val lock = Any()
    @Volatile private var api: TessBaseAPI? = null
    @Volatile private var currentLanguage: String? = null
    @Volatile private var failedLanguage: String? = null

    /**
     * Copia solo los modelos Tesseract de los idiomas indicados (p. ej. "spa+eng").
     * Evita duplicar los ~39 MB de assets/tessdata en el primer arranque.
     */
    private fun copyAssetsFor(language: String) {
        val dataDir = File(appContext.filesDir, "tessdata")
        if (!dataDir.exists()) dataDir.mkdirs()
        val assetManager = appContext.assets
        for (lang in language.split('+').map { it.trim() }.filter { it.isNotEmpty() }) {
            val name = "$lang.traineddata"
            val dest = File(dataDir, name)
            // Copia si no existe o si cambió el tamaño (actualización de assets)
            val expected = assetSize(assetManager, "tessdata/$name")
            if (!dest.exists() || dest.length() == 0L || (expected > 0 && dest.length() != expected)) {
                assetManager.open("tessdata/$name").use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }

    private fun ensureInit(language: String): TessBaseAPI? {
        if (api != null && currentLanguage == language) return api
        if (failedLanguage == language) return null
        synchronized(lock) {
            if (api != null && currentLanguage == language) return api
            if (failedLanguage == language) return null
            try {
                copyAssetsFor(language)
                runCatching { api?.recycle() }
                api = null
                currentLanguage = null
                val engine = TessBaseAPI()
                engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT)
                val ok = engine.init(
                    appContext.filesDir.absolutePath,
                    language,
                    TessBaseAPI.OEM_LSTM_ONLY,
                )
                if (ok) {
                    engine.setVariable("preserve_interword_spaces", "1")
                    // DPI típico de pantallas Android; ayuda a Tesseract a estimar tamaños.
                    engine.setVariable("user_defined_dpi", "420")
                    api = engine
                    currentLanguage = language
                    failedLanguage = null
                } else {
                    runCatching { engine.recycle() }
                    failedLanguage = language
                }
            } catch (t: Throwable) {
                failedLanguage = language
            }
            return if (failedLanguage == language) null else api
        }
    }

    private fun assetSize(assetManager: android.content.res.AssetManager, path: String): Long =
        try {
            assetManager.openFd(path).use { it.length }
        } catch (t: Throwable) {
            -1L
        }

    /**
     * Reconoce el texto de la captura con los idiomas Tesseract indicados (p. ej.
     * "spa+eng") y devuelve las palabras detectadas en orden de lectura, con
     * coordenadas de pantalla (la captura es de pantalla completa).
     *
     * Preprocesa la captura a escala de grises, invierte fondos oscuros (Tesseract
     * está entrenado con texto oscuro sobre fondo claro) y la escala ligeramente
     * para mejorar la lectura de tipografías pequeñas de móvil.
     */
    fun recognize(bitmap: Bitmap, language: String = "spa+eng"): List<ScreenNode> {
        val engine = ensureInit(language) ?: return emptyList()
        val prepared = try {
            prepareBitmap(bitmap)
        } catch (_: Throwable) {
            Prepared(bitmap, 1f)
        }
        synchronized(lock) {
            return try {
                val dpi = (appContext.resources.displayMetrics.densityDpi * prepared.scale)
                    .roundToInt().coerceIn(120, 1000)
                engine.setVariable("user_defined_dpi", dpi.toString())
                engine.setVariable("preserve_interword_spaces", "1")
                engine.setImage(prepared.bitmap)
                // Dispara el reconocimiento (sin esto el iterador aún no tiene resultados).
                engine.getHOCRText(0)
                val iterator = engine.resultIterator ?: return emptyList()
                val out = ArrayList<ScreenNode>()
                val maxW = bitmap.width
                val maxH = bitmap.height
                try {
                    do {
                        val text = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                            ?.trim()
                            ?.replace('\n', ' ')
                            .orEmpty()
                        if (text.isEmpty()) continue
                        if (text.none { it.isLetterOrDigit() }) continue
                        val conf = iterator.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                        if (conf < MIN_CONFIDENCE) continue
                        val raw = iterator.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                        if (raw.width() < 3 || raw.height() < 3) continue
                        if (raw.width() > prepared.bitmap.width * 0.95f) continue
                        if (raw.width().toFloat() / raw.height().coerceAtLeast(1) > 35f) continue
                        val rect = Rect(
                            (raw.left / prepared.scale).roundToInt().coerceIn(0, maxW - 1),
                            (raw.top / prepared.scale).roundToInt().coerceIn(0, maxH - 1),
                            (raw.right / prepared.scale).roundToInt().coerceIn(1, maxW),
                            (raw.bottom / prepared.scale).roundToInt().coerceIn(1, maxH),
                        )
                        if (rect.width() < 8 || rect.height() < 11) continue
                        if (rect.width().toLong() * rect.height() < 110L) continue
                        if (text.length > 64 && text.none { it.isWhitespace() }) continue
                        out += ScreenNode(text = text, bounds = rect)
                    } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
                } finally {
                    iterator.delete()
                }
                out
            } catch (t: Throwable) {
                emptyList()
            } finally {
                runCatching { engine.clear() }
                if (prepared.bitmap !== bitmap) runCatching { prepared.bitmap.recycle() }
            }
        }
    }

    private data class Prepared(val bitmap: Bitmap, val scale: Float)

    /** Escala, pasa a gris e invierte si la captura es de tema oscuro. */
    private fun prepareBitmap(source: Bitmap): Prepared {
        val baseScale = when {
            source.width < 1300 -> 1.35f
            source.width < 1700 -> 1.2f
            else -> 1f
        }
        // Mantiene la escala actual en pantallas de hasta 1080p y limita el ancho
        // de trabajo en resoluciones mayores para acotar tiempo y memoria de OCR.
        val scale = minOf(baseScale, MAX_OCR_WIDTH / source.width.toFloat())
        val w = (source.width * scale).roundToInt().coerceAtLeast(1)
        val h = (source.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = if (scale == 1f) {
            source.copy(Bitmap.Config.ARGB_8888, true)
        } else {
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { dst ->
                val canvas = Canvas(dst)
                canvas.drawBitmap(
                    source,
                    null,
                    android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat()),
                    Paint(Paint.FILTER_BITMAP_FLAG),
                )
            }
        }
        val stripRows = minOf(64, h)
        val buffer = IntArray(w * stripRows)
        // Primera pasada por franjas: luminancia media para decidir inversión.
        var sum = 0L
        var count = 0
        var y = 0
        while (y < h) {
            val rows = minOf(stripRows, h - y)
            scaled.getPixels(buffer, 0, w, 0, y, w, rows)
            for (row in 0 until rows) {
                val base = row * w
                var x = 0
                while (x < w) {
                    val c = buffer[base + x]
                    sum += ((c shr 16 and 0xFF) * 77 + (c shr 8 and 0xFF) * 150 + (c and 0xFF) * 29) shr 8
                    count++
                    x += 7
                }
            }
            y += rows
        }
        val avg = if (count > 0) sum / count else 128L
        val invert = avg < 118L
        // Segunda pasada por franjas: gris + inversión in situ (sin IntArray full-screen).
        y = 0
        while (y < h) {
            val rows = minOf(stripRows, h - y)
            scaled.getPixels(buffer, 0, w, 0, y, w, rows)
            val total = rows * w
            for (idx in 0 until total) {
                val c = buffer[idx]
                val lum = ((c shr 16 and 0xFF) * 77 + (c shr 8 and 0xFF) * 150 + (c and 0xFF) * 29) shr 8
                val g = if (invert) 255 - lum else lum
                buffer[idx] = (0xFF shl 24) or (g shl 16) or (g shl 8) or g
            }
            scaled.setPixels(buffer, 0, w, 0, y, w, rows)
            y += rows
        }
        return Prepared(scaled, scale)
    }

    fun release() {
        synchronized(lock) {
            runCatching { api?.recycle() }
            api = null
            currentLanguage = null
            failedLanguage = null
        }
    }

    private companion object {
        const val MIN_CONFIDENCE = 55f
        const val MAX_OCR_WIDTH = 1600f
    }
}
