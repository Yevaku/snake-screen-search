package com.snakescreensearch.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.snakescreensearch.MainActivity
import com.snakescreensearch.R
import com.snakescreensearch.overlay.ui.CapsuleOverlay
import com.snakescreensearch.prefs.SssPreferences
import com.snakescreensearch.ui.theme.SssTheme

/**
 * Servicio de superposición que dibuja la cápsula flotante de SSS sobre el resto de apps.
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: SssPreferences
    private lateinit var lifecycleOwner: OverlayLifecycleOwner
    private lateinit var capsuleState: CapsuleState
    private var capsuleView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = SssPreferences(this)
        capsuleState = CapsuleState(prefs.capsulePosition, prefs.holdTimeMs)

        createNotificationChannel()
        startOverlayForeground()

        lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }
        addCapsuleWindow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH) refreshFromPreferences()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        capsuleView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        capsuleView = null
        layoutParams = null
        if (::lifecycleOwner.isInitialized) lifecycleOwner.onDestroy()
        super.onDestroy()
    }

    private fun refreshFromPreferences() {
        capsuleState.position = prefs.capsulePosition
        capsuleState.holdTimeMs = prefs.holdTimeMs
        capsuleState.expanded = false
        updateCapsuleLayout()
    }

    private fun addCapsuleWindow() {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        )
        applyPositionToParams(capsuleState.position, params)
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent {
                SssTheme {
                    CapsuleOverlay(
                        state = capsuleState,
                        onOpenSettings = { openSettings() },
                        onClose = { capsuleState.expanded = false },
                    )
                }
            }
        }
        capsuleView = view
        windowManager.addView(view, params)
    }

    private fun updateCapsuleLayout() {
        val view = capsuleView ?: return
        val params = layoutParams ?: return
        applyPositionToParams(capsuleState.position, params)
        windowManager.updateViewLayout(view, params)
    }

    private fun applyPositionToParams(position: CapsulePosition, params: WindowManager.LayoutParams) {
        val margin = (12 * resources.displayMetrics.density).toInt()
        when (position) {
            CapsulePosition.RIGHT -> {
                params.gravity = Gravity.END or Gravity.CENTER_VERTICAL
                params.x = margin
                params.y = 0
            }

            CapsulePosition.LEFT -> {
                params.gravity = Gravity.START or Gravity.CENTER_VERTICAL
                params.x = margin
                params.y = 0
            }

            CapsulePosition.TOP -> {
                params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                params.x = 0
                params.y = margin
            }

            CapsulePosition.BOTTOM -> {
                params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                params.x = 0
                params.y = margin
            }
        }
    }

    private fun openSettings() {
        capsuleState.expanded = false
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Superposición SSS",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Mantiene activa la cápsula flotante de SSS"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun startOverlayForeground() {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sss)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("La cápsula flotante está activa")
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.snakescreensearch.overlay.ACTION_REFRESH"
        private const val CHANNEL_ID = "sss_overlay"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }

        /** Relee las preferencias (posición, tiempo de pulsación) en el servicio activo. */
        fun refresh(context: Context) {
            context.startService(
                Intent(context, OverlayService::class.java).setAction(ACTION_REFRESH),
            )
        }
    }
}
