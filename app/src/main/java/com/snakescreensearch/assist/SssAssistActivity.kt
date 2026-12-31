package com.snakescreensearch.assist

import android.app.Activity
import android.os.Bundle
import com.snakescreensearch.overlay.OverlayService

/**
 * Punto de entrada legacy de Asistencia (ACTION_ASSIST) y puente en primer plano
 * para activar SSS cuando el asistente se invoca desde Inicio o gestos.
 */
class SssAssistActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        OverlayService.requestSnapshot(this, allowActivityFallback = false)
        finish()
    }
}
