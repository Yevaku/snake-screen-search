package com.snakescreensearch.assist

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings

/**
 * Integración con el asistente digital del sistema.
 *
 * Al declarar SSS como app de asistente, Android lo invoca al mantener pulsado
 * el botón de inicio (navegación por botones) o al usar el gesto de asistente
 * (deslizar desde la esquina inferior en navegación por gestos).
 */
object AssistantRole {

    /** True si SSS es la app de asistente digital predeterminada del sistema. */
    fun isDefaultAssistant(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null) {
                val held = runCatching { roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT) }
                    .getOrDefault(false)
                if (held) return true
            }
        }
        val resolver = context.contentResolver
        val configured = listOf(
            Settings.Secure.getString(resolver, "assistant"),
            Settings.Secure.getString(resolver, "voice_interaction_service"),
        )
        return configured.any { value ->
            !value.isNullOrBlank() && value.contains(context.packageName)
        }
    }

    /**
     * Intent para que el usuario elija SSS como asistente predeterminado.
     * En Android 10+ usa el diálogo de roles del sistema; en versiones anteriores
     * abre los ajustes de entrada de voz.
     */
    fun requestIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT)
            }
        }
        return Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    }

    /** Ajustes alternativos por si el diálogo de rol no está disponible en el fabricante. */
    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
}
