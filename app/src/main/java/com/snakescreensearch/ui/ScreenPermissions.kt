package com.snakescreensearch.ui

import android.content.Context
import android.provider.Settings
import com.snakescreensearch.accessibility.SssAccessibilityService

/** True si el servicio de accesibilidad de SSS está activado en el sistema. */
internal fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val expected = "${context.packageName}/${SssAccessibilityService::class.java.name}"
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
}
