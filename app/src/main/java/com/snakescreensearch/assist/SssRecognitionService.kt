package com.snakescreensearch.assist

import android.content.Intent
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/**
 * Servicio de reconocimiento de voz mínimo requerido por el framework para que
 * el asistente sea válido. SSS no graba ni reconoce voz: cualquier petición
 * devuelve error de cliente para que otras apps usen su reconocedor habitual.
 */
class SssRecognitionService : RecognitionService() {
    override fun onStartListening(intent: Intent?, listener: Callback?) {
        runCatching { listener?.error(SpeechRecognizer.ERROR_CLIENT) }
    }

    override fun onStopListening(listener: Callback?) = Unit

    override fun onCancel(listener: Callback?) = Unit
}
