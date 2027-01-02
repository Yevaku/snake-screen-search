package com.snakescreensearch.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.snakescreensearch.overlay.OverlayService
import com.snakescreensearch.prefs.SssPreferences

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val prefs = SssPreferences(context)
        if (!prefs.autostart || !prefs.overlayEnabled || !Settings.canDrawOverlays(context)) return
        runCatching { OverlayService.start(context) }
    }
}
