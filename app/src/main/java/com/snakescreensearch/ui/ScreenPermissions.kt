package com.snakescreensearch.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.view.accessibility.AccessibilityManager
import com.snakescreensearch.accessibility.SssAccessibilityService

/** True si el servicio de accesibilidad de SSS está activado en el sistema. */
internal fun isAccessibilityEnabled(context: Context): Boolean {
    val manager = context.getSystemService(AccessibilityManager::class.java) ?: return false
    val expected = "${context.packageName}/${SssAccessibilityService::class.java.name}"
    @Suppress("DEPRECATION")
    val services = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
    return services?.any { service ->
        service.id.equals(expected, ignoreCase = true)
    } == true
}
