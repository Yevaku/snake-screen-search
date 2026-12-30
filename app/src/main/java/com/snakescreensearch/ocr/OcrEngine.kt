package com.snakescreensearch.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import com.snakescreensearch.accessibility.ScreenNode
import java.io.File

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
    private var api: TessBaseAPI? = null
    private var initialized = false
    private var initFailed = false

    /** True si el motor ya está listo (para no repetir el coste de inicialización). */
    val isReady: Boolean get() = initialized && !initFailed

    private fun ensureInit(): TessBaseAPI? {
        if (initialized) return if (initFailed) null else api
        synchronized(lock) {
            if (initialized) return if (initFailed) null else api
            initialized = true
            try {
                val dataDir = File(appContext.filesDir, "tessdata")
                if (!dataDir.exists()) dataDir.mkdirs()
                val assetManager = appContext.assets
                val assetFiles = assetManager.list("tessdata").orEmpty()
                for (name in assetFiles) {
                    val dest = File(dataDir, name)
                    // Copia si no existe o si cambió el tamaño (actualización de assets)
                    val expected = assetSize(assetManager, "tessdata/$name")
                    if (!dest.exists() || (expected > 0 && dest.length() != expected)) {
                        assetManager.open("tessdata/$name").use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
                val engine = TessBaseAPI()
                engine.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT)
                val ok = engine.init(
                    appContext.filesDir.absolutePath,
                    LANGUAGES,
                    TessBaseAPI.OEM_LSTM_ONLY,
                )
                if (ok) {
                    engine.setVariable("preserve_interword_spaces", "1")
                    // DPI típico de pantallas Android; ayuda a Tesseract a estimar tamaños.
                    engine.setVariable("user_defined_dpi", "420")
                    api = engine
                } else {
                    initFailed = true
                }
            } catch (t: Throwable) {
                initFailed = true
            }
            return if (initFailed) null else api
        }
    }

    private fun assetSize(assetManager: android.content.res.AssetManager, path: String): Long =
        try {
            assetManager.openFd(path).use { it.length }
        } catch (t: Throwable) {
            -1L
        }

    /**
     * Reconoce el texto de la captura y devuelve las palabras detectadas en orden
     * de lectura, con coordenadas de pantalla (la captura es de pantalla completa).
     */
    fun recognize(bitmap: Bitmap): List<ScreenNode> {
        val engine = ensureInit() ?: return emptyList()
        synchronized(lock) {
            return try {
                engine.setImage(bitmap)
                // Dispara el reconocimiento (sin esto el iterador aún no tiene resultados).
                engine.getHOCRText(0)
                val iterator = engine.resultIterator ?: return emptyList()
                val out = ArrayList<ScreenNode>()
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
                        val rect = iterator.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                        if (rect.width() >= 2 && rect.height() >= 2) {
                            // Pequeño margen para que el toque sea cómodo en palabras cortas.
                            out += ScreenNode(text = text, bounds = rect)
                        }
                    } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
                } finally {
                    iterator.delete()
                }
                out
            } catch (t: Throwable) {
                emptyList()
            } finally {
                runCatching { engine.clear() }
            }
        }
    }

    fun release() {
        synchronized(lock) {
            runCatching { api?.recycle() }
            api = null
            initialized = false
        }
    }

    private companion object {
        const val LANGUAGES = "spa+eng"
        const val MIN_CONFIDENCE = 35f
    }
}
