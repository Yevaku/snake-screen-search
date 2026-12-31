package com.snakescreensearch.assist

import android.service.voice.VoiceInteractionService

/**
 * Servicio de asistente de SSS. No escucha voz ni mantiene servicios pesados:
 * solo existe para que Android pueda elegir SSS como app de asistente y lanzar
 * la sesión que activa el modo captura (botón Inicio / gesto de asistente).
 */
class SssVoiceInteractionService : VoiceInteractionService()
