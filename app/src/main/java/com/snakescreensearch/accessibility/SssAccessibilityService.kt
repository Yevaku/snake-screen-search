package com.snakescreensearch.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.snakescreensearch.overlay.OverlayService
import com.snakescreensearch.prefs.SssPreferences

/**
 * Servicio de accesibilidad de SSS.
 *
 * Se usa SOLO bajo demanda (cuando el usuario activa la captura):
 *  - lee el texto visible de la ventana en primer plano;
 *  - toma una captura de pantalla (API 30+) para congelar el contenido.
 * No envía nada fuera del dispositivo.
 */
class SssAccessibilityService : AccessibilityService() {

    private var assistDownAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    /**
     * Si el sistema entrega el botón Assist (KEYCODE_ASSIST), mantenerlo pulsado
     * durante el tiempo configurado abre SSS. (En la mayoría de dispositivos el
     * gesto de asistente llega por AssistActivity, no por aquí.)
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_ASSIST) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (assistDownAt == 0L) assistDownAt = SystemClock.uptimeMillis()
                    return true
                }

                KeyEvent.ACTION_UP -> {
                    val held = SystemClock.uptimeMillis() - assistDownAt
                    assistDownAt = 0L
                    if (held >= SssPreferences(this).holdTimeMs) {
                        OverlayService.requestSnapshot(this)
                    }
                    return true
                }
            }
        }
        return super.onKeyEvent(event)
    }

    /**
     * Devuelve los nodos de texto de la ventana en primer plano que NO pertenece a SSS.
     * Se usa la lista de ventanas para poder leer la app de fondo aunque AssistActivity
     * esté en primer plano translúcida.
     */
    fun readScreenText(): List<ScreenNode> {
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val top = windows
                .mapNotNull { it.root }
                .filter { it.packageName?.toString() != packageName && it.isVisibleToUser }
            candidates += top
        }
        if (candidates.isEmpty()) {
            rootInActiveWindow?.let { candidates += it }
        }
        val result = mutableListOf<ScreenNode>()
        val seen = HashSet<String>()
        candidates.forEach { collect(it, result, seen) }
        return result
    }

    private fun collect(
        node: AccessibilityNodeInfo,
        out: MutableList<ScreenNode>,
        seen: MutableSet<String>,
    ) {
        if (!node.isVisibleToUser) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val label = text.ifEmpty { desc }
        if (label.isNotEmpty()) {
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            if (!bounds.isEmpty && bounds.width() > 2 && bounds.height() > 2) {
                val key = "$label@${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}"
                if (seen.add(key)) {
                    out += ScreenNode(text = label, bounds = bounds)
                }
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collect(child, out, seen)
        }
    }

    /**
     * Captura la pantalla actual (API 30+). Devuelve null si no está disponible.
     * La captura se hace bajo demanda, solo cuando el usuario activa SSS.
     */
    fun captureScreenshot(onResult: (Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onResult(null)
            return
        }
        try {
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(screenshot: ScreenshotResult) {
                        val hb = screenshot.hardwareBuffer
                        val bmp = try {
                            Bitmap.wrapHardwareBuffer(hb, screenshot.colorSpace)
                                ?.copy(Bitmap.Config.ARGB_8888, false)
                        } catch (e: Throwable) {
                            null
                        } finally {
                            hb.close()
                        }
                        onResult(bmp)
                    }

                    override fun onFailure(errorCode: Int) {
                        onResult(null)
                    }
                },
            )
        } catch (e: Throwable) {
            onResult(null)
        }
    }

    companion object {
        /** Instancia viva del servicio, o null si el usuario no lo ha activado. */
        @Volatile
        var instance: SssAccessibilityService? = null
            private set
    }
}
