package com.snakescreensearch.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

/**
 * Zona táctil transparente sobre la barra de gestos (navegación por gestos).
 *
 * - Pulsación larga: activa SSS (modo captura).
 * - Deslizar hacia arriba: reenvía Inicio o Recientes para no bloquear la navegación.
 */
@SuppressLint("ViewConstructor")
class GestureBarTouchView(
    context: Context,
    private val holdTimeMs: () -> Int,
    private val onLongPress: () -> Unit,
    private val onHome: () -> Unit,
    private val onRecents: () -> Unit,
) : View(context) {

    private val handler = Handler(Looper.getMainLooper())
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var tracking = false
    private var moved = false
    private var longPressed = false

    private val longPressRunnable = Runnable {
        if (tracking && !moved) {
            longPressed = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            onLongPress()
        }
    }

    init {
        isClickable = true
        isFocusable = false
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                tracking = true
                moved = false
                longPressed = false
                downX = event.x
                downY = event.y
                handler.removeCallbacks(longPressRunnable)
                handler.postDelayed(longPressRunnable, holdTimeMs().toLong().coerceAtLeast(150L))
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (tracking && !moved) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (dx * dx + dy * dy > touchSlop * touchSlop) {
                        moved = true
                        handler.removeCallbacks(longPressRunnable)
                    }
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                if (tracking && !longPressed && moved) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (dy < -touchSlop && kotlin.math.abs(dy) > kotlin.math.abs(dx)) {
                        val screenH = resources.displayMetrics.heightPixels
                        if (dy < -screenH * 0.22f) onRecents() else onHome()
                    }
                }
                tracking = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                tracking = false
                handler.removeCallbacks(longPressRunnable)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    fun release() {
        handler.removeCallbacks(longPressRunnable)
        tracking = false
    }
}
