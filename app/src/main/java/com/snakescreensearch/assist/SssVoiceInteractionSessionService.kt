package com.snakescreensearch.assist

import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService

/** Crea la sesión de asistente de SSS cuando el sistema invoca Inicio/gestos. */
class SssVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession =
        SssVoiceInteractionSession(this)
}
