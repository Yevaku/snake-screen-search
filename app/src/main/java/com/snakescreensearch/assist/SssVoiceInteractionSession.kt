package com.snakescreensearch.assist

import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import com.snakescreensearch.overlay.OverlayService

/**
 * Sesión mínima del asistente: no muestra interfaz propia; simplemente pide a
 * [OverlayService] que congele la pantalla y abra el modo captura de SSS.
 */
class SssVoiceInteractionSession(context: android.content.Context) :
    VoiceInteractionSession(context) {

    override fun onCreate() {
        super.onCreate()
        setUiEnabled(false)
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val ctx = context
        if (OverlayService.isRunning) {
            OverlayService.requestSnapshot(ctx)
        } else {
            // Si el servicio aún no está activo, arrancamos una activity translúcida
            // para poder iniciar el servicio en primer plano sin restricciones de fondo.
            val intent = android.content.Intent(ctx, SssAssistActivity::class.java).apply {
                addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION or
                        android.content.Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                )
            }
            runCatching { startAssistantActivity(intent) }
                .onFailure { OverlayService.requestSnapshot(ctx) }
        }
        hide()
        finish()
    }
}
