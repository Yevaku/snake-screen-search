package com.snakescreensearch.accessibility

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import com.snakescreensearch.overlay.GestureBarTouchView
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
    private var homeLongPressed = false
    private var homeRunnable: Runnable? = null
    private val handler = Handler(Looper.getMainLooper())

    private var gestureBar: GestureBarTouchView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        addGestureBar()
    }

    private fun isGestureNavigation(): Boolean {
        val resId = resources.getIdentifier("config_navBarInteractionMode", "integer", "android")
        val resMode = if (resId > 0) runCatching { resources.getInteger(resId) }.getOrDefault(-1) else -1
        val secureMode = runCatching {
            android.provider.Settings.Secure.getInt(contentResolver, "navigation_mode", -1)
        }.getOrDefault(-1)
        val sysMode = runCatching {
            android.provider.Settings.System.getInt(contentResolver, "navigation_mode", -1)
        }.getOrDefault(-1)
        return resMode == 2 || secureMode == 2 || sysMode == 2
    }

    private fun addGestureBar() {
        if (gestureBar != null) return
        if (!isGestureNavigation()) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = resources.displayMetrics.density
        val navId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        val navH = if (navId > 0) resources.getDimensionPixelSize(navId) else (24 * density).toInt()
        val params = WindowManager.LayoutParams(
            (240 * density).toInt(),
            navH + (20 * density).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = 0
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        val view = GestureBarTouchView(
            context = this,
            holdTimeMs = { SssPreferences(this).holdTimeMs },
            onLongPress = { OverlayService.requestSnapshot(this) },
            onHome = { performGlobalAction(GLOBAL_ACTION_HOME) },
            onRecents = { performGlobalAction(GLOBAL_ACTION_RECENTS) },
        )
        gestureBar = view
        runCatching { wm.addView(view, params) }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        removeGestureBar()
        addGestureBar()
    }

    private fun removeGestureBar() {
        gestureBar?.release()
        gestureBar?.let { view ->
            runCatching {
                (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeViewImmediate(view)
            }
        }
        gestureBar = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        removeGestureBar()
        if (instance === this) instance = null
        super.onDestroy()
    }

    /**
     * Si el sistema entrega el botón Assist (KEYCODE_ASSIST), mantenerlo pulsado
     * durante el tiempo configurado abre SSS. (En la mayoría de dispositivos el
     * gesto de asistente llega por AssistActivity, no por aquí.)
     */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_HOME) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) {
                        homeLongPressed = false
                        val hold = SssPreferences(this).holdTimeMs.toLong().coerceAtLeast(150L)
                        val runnable = Runnable {
                            if (!homeLongPressed) {
                                homeLongPressed = true
                                OverlayService.requestSnapshot(this)
                            }
                        }
                        homeRunnable = runnable
                        handler.postDelayed(runnable, hold)
                    }
                    return true
                }

                KeyEvent.ACTION_UP -> {
                    homeRunnable?.let { handler.removeCallbacks(it) }
                    homeRunnable = null
                    if (!homeLongPressed) performGlobalAction(GLOBAL_ACTION_HOME)
                    homeLongPressed = false
                    return true
                }

            }
        }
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
        if (label.isNotEmpty() && label.length <= 180) {
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            val maxHeight = resources.displayMetrics.density * 96f
            if (!bounds.isEmpty && bounds.width() > 2 && bounds.height() > 2 &&
                bounds.height() <= maxHeight
            ) {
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
