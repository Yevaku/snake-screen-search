package com.snakescreensearch.prefs

import android.content.Context
import com.snakescreensearch.overlay.CapsulePosition

/**
 * Preferencias locales de SSS. Todo se guarda en el dispositivo; nada se envía fuera.
 */
class SssPreferences(context: Context) {

    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var overlayEnabled: Boolean
        get() = prefs.getBoolean(KEY_OVERLAY_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERLAY_ENABLED, value).apply()

    var capsulePosition: CapsulePosition
        get() {
            val name = prefs.getString(KEY_POSITION, null) ?: return CapsulePosition.RIGHT
            return runCatching { CapsulePosition.valueOf(name) }.getOrDefault(CapsulePosition.RIGHT)
        }
        set(value) = prefs.edit().putString(KEY_POSITION, value.name).apply()

    var holdTimeMs: Int
        get() = prefs.getInt(KEY_HOLD_TIME, DEFAULT_HOLD_TIME_MS)
        set(value) = prefs.edit().putInt(KEY_HOLD_TIME, value.coerceIn(MIN_HOLD_TIME_MS, MAX_HOLD_TIME_MS)).apply()

    companion object {
        private const val PREFS_NAME = "sss_prefs"
        private const val KEY_OVERLAY_ENABLED = "overlay_enabled"
        private const val KEY_POSITION = "capsule_position"
        private const val KEY_HOLD_TIME = "hold_time_ms"

        const val DEFAULT_HOLD_TIME_MS = 500
        const val MIN_HOLD_TIME_MS = 300
        const val MAX_HOLD_TIME_MS = 2000
    }
}
