package com.snakescreensearch.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.snakescreensearch.MainActivity
import com.snakescreensearch.R
import com.snakescreensearch.accessibility.SssAccessibilityService
import com.snakescreensearch.ocr.OcrEngine
import com.snakescreensearch.overlay.ui.CapsuleBubble
import com.snakescreensearch.overlay.ui.LoadingCapsule
import com.snakescreensearch.overlay.ui.SnapshotOverlay
import com.snakescreensearch.prefs.SssPreferences
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.ui.appStrings
import com.snakescreensearch.translation.LocalTranslator
import com.snakescreensearch.ui.theme.SssTheme
import com.snakescreensearch.ui.LocalAppStrings
import com.snakescreensearch.ui.rememberAppStrings
import androidx.compose.runtime.CompositionLocalProvider
import java.io.File
import java.util.concurrent.Executors

/**
 * Servicio de superposición de SSS.
 *
 * - Dibuja la cápsula flotante en el borde configurado.
 * - Al mantenerla pulsada (o al invocar el gesto de asistente) congela la
 *   pantalla: captura una imagen y la muestra a pantalla completa, de modo que
 *   el usuario ya no controla la app de fondo mientras trabaja sobre la captura.
 */
class OverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: SssPreferences
    private lateinit var lifecycleOwner: OverlayLifecycleOwner
    private lateinit var capsuleState: CapsuleState
    private val snapshotState = SnapshotState()
    private val ocrEngine by lazy { OcrEngine(this) }
    private val translator by lazy { LocalTranslator(applicationContext) }
    private val ocrExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "sss-ocr").apply { isDaemon = true }
    }

    private var capsuleView: ComposeView? = null
    private var capsuleParams: WindowManager.LayoutParams? = null
    private var snapshotView: FrameLayout? = null
    private var loadingView: ComposeView? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefs = SssPreferences(this)
        capsuleState = CapsuleState(prefs.capsulePosition, prefs.holdTimeMs)

        createNotificationChannel()
        startOverlayForeground()

        lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }
        addCapsuleWindow()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH -> refreshFromPreferences()
            ACTION_SNAPSHOT -> enterSnapshotMode()
            ACTION_CLOSE_SNAPSHOT -> exitSnapshotMode()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        snapshotActive = false
        removeLoadingCapsule()
        removeSnapshotWindow()
        removeCapsuleWindow()
        if (::lifecycleOwner.isInitialized) lifecycleOwner.onDestroy()
        runCatching { ocrExecutor.shutdownNow() }
        runCatching { ocrEngine.release() }
        super.onDestroy()
    }

    // ---------------------------------------------------------------- cápsula

    private fun addCapsuleWindow() {
        if (!prefs.floatingCapsuleVisible || selfUiVisible) return
        if (capsuleView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        )
        applyPositionToParams(capsuleState.position, params)
        capsuleParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent {
                val appStrings = rememberAppStrings(prefs.appLanguage)
                CompositionLocalProvider(LocalAppStrings provides appStrings) {
                    SssTheme {
                        CapsuleBubble(
                            state = capsuleState,
                            onActivate = { enterSnapshotMode() },
                        )
                    }
                }
            }
        }
        capsuleView = view
        windowManager.addView(view, params)
    }

    private fun refreshFromPreferences() {
        capsuleState.position = prefs.capsulePosition
        capsuleState.holdTimeMs = prefs.holdTimeMs
        if (prefs.floatingCapsuleVisible && !selfUiVisible) {
            if (capsuleView == null && !snapshotState.active) addCapsuleWindow()
        } else {
            removeCapsuleWindow()
        }
        updateNotification()
        val view = capsuleView ?: return
        val params = capsuleParams ?: return
        applyPositionToParams(capsuleState.position, params)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun applyPositionToParams(position: CapsulePosition, params: WindowManager.LayoutParams) {
        val density = resources.displayMetrics.density
        val margin = (12 * density).toInt()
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
                params.y = margin + systemBarHeight("status_bar_height", 24 * density)
            }

            CapsulePosition.BOTTOM -> {
                params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                params.x = 0
                params.y = margin + systemBarHeight("navigation_bar_height", 24 * density)
            }
        }
    }

    private fun systemBarHeight(resourceName: String, fallback: Float): Int {
        val res = resources
        val id = res.getIdentifier(resourceName, "dimen", "android")
        return if (id > 0) res.getDimensionPixelSize(id) else fallback.toInt()
    }

    // ---------------------------------------------------------------- snapshot

    /**
     * Congela lo que hay en pantalla en este instante:
     *  1. lee los nodos de texto de la ventana en primer plano (app de fondo);
     *  2. oculta la burbuja y captura la pantalla;
     *  3. muestra la captura a pantalla completa (bloquea la app de fondo).
     */
    private fun enterSnapshotMode() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                appStrings(this, prefs.appLanguage).translate("Concede el permiso de superposición a SSS"),
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        if (snapshotState.active) return

        val acc = SssAccessibilityService.instance
        // Solo se usa el OCR local para las cajas de texto; los nodos de accesibilidad
        // tienen límites imprecisos y provocaban resaltados/traducciones erróneas.
        snapshotState.prepare(emptyList())
        snapshotActive = true
        snapshotState.provider = prefs.searchProvider
        snapshotState.imageProvider = prefs.imageProvider
        snapshotState.ocrLanguage = prefs.ocrLanguage
        snapshotState.translationSource = prefs.translationSource
        snapshotState.translationTarget = prefs.translationTarget
        capsuleState.expanded = true
        val floatingCenter = if (prefs.floatingCapsuleVisible) floatingButtonCenterPx() else null
        // Retiramos la ventana de la cápsula (no basta con GONE: el compositor puede
        // conservar su último fotograma y colarlo en la captura).
        removeCapsuleWindow()
        showLoadingCapsule()

        if (acc == null) {
            removeLoadingCapsule()
            Toast.makeText(
                this,
                appStrings(this, prefs.appLanguage).translate("Activa «Lectura de pantalla de SSS» en Accesibilidad"),
                Toast.LENGTH_LONG,
            ).show()
            showSnapshotWindow(floatingCenter)
            return
        }

        mainHandler.postDelayed({
            if (!snapshotState.active) return@postDelayed
            acc.captureScreenshot { bitmap ->
                mainHandler.post {
                    if (snapshotState.active) {
                        snapshotState.bitmap = bitmap
                        showSnapshotWindow(floatingCenter)
                        if (bitmap != null) {
                            // La ventana de captura tapa la cápsula de carga: la recolocamos
                            // encima y la mantenemos hasta que termine el OCR.
                            removeLoadingCapsule()
                            showLoadingCapsule()
                            startOcr(bitmap)
                        } else {
                            removeLoadingCapsule()
                        }
                    }
                }
            }
        }, 150)
    }

    /** Centro en pantalla del botón flotante, o su posición prevista si está oculto temporalmente. */
    private fun floatingButtonCenterPx(): Offset? {
        val view = capsuleView
        if (view != null && view.width > 0 && view.height > 0) {
            val loc = IntArray(2)
            view.getLocationOnScreen(loc)
            return Offset(loc[0] + view.width / 2f, loc[1] + view.height / 2f)
        }
        val density = resources.displayMetrics.density
        val margin = 12f * density
        val halfSize = 30f * density
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels.toFloat()
        val screenH = metrics.heightPixels.toFloat()
        return when (prefs.capsulePosition) {
            CapsulePosition.LEFT -> Offset(margin + halfSize, screenH / 2f)
            CapsulePosition.RIGHT -> Offset(screenW - margin - halfSize, screenH / 2f)
            CapsulePosition.TOP -> Offset(
                screenW / 2f,
                margin + systemBarHeight("status_bar_height", 24 * density) + halfSize,
            )
            CapsulePosition.BOTTOM -> Offset(
                screenW / 2f,
                screenH - margin - systemBarHeight("navigation_bar_height", 24 * density) - halfSize,
            )
        }
    }

    /**
     * Lanza el OCR local en segundo plano. Mientras tanto se muestran los nodos de
     * accesibilidad como respaldo; al terminar, las palabras del OCR (con rectángulos
     * exactos) sustituyen a los nodos aproximados.
     */
    private fun startOcr(bitmap: android.graphics.Bitmap) {
        val token = snapshotState.beginOcr()
        val languages = prefs.ocrLanguage.tessLanguages
        ocrExecutor.execute {
            val words = runCatching { ocrEngine.recognize(bitmap, languages) }.getOrElse { emptyList() }
            mainHandler.post {
                if (snapshotState.active) {
                    snapshotState.finishOcr(token, words)
                    removeLoadingCapsule()
                } else {
                    snapshotState.failOcr(token)
                }
            }
        }
    }

    private fun showSnapshotWindow(floatingButtonCenterPx: Offset?) {
        if (snapshotView != null) return
        // En Android 11+ las barras del sistema se ocultan con WindowInsetsController;
        // FLAG_FULLSCREEN se mantiene como respaldo en versiones anteriores.
        @Suppress("DEPRECATION")
        val fullscreenFlag = WindowManager.LayoutParams.FLAG_FULLSCREEN
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
            fullscreenFlag
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        )
        params.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        // Bloquea la orientación en la posición original de la captura para que
        // el overlay y las coordenadas OCR no se deformen al girar el dispositivo.
        params.screenOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.fitInsetsTypes = 0
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent {
                val appStrings = rememberAppStrings(prefs.appLanguage)
                CompositionLocalProvider(LocalAppStrings provides appStrings) {
                SssTheme(darkTheme = true) {
                    SnapshotOverlay(
                        snapshot = snapshotState,
                        position = capsuleState.position,
                        onClose = { exitSnapshotMode() },
                        onCopy = { text -> copyToClipboard(text) },
                        onTranslate = { text, source, target ->
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                translator.translate(text, source, target)
                            }
                        },
                        onOpenTextSearch = { text, provider -> searchOnWeb(text, provider) },
                        onOpenImageSearch = { text, provider -> searchImageOnWeb(text, provider) },
                        onOpenResultUrl = { url -> openUrl(url) },
                        onOpenQrContent = { content -> openQrContent(content) },
                        onRecordHistory = { type, query, crop ->
                            val imageFile = crop?.let { prefs.saveHistoryImage(it) }
                            prefs.addHistory(type, query, imageFile)
                        },
                        onShareImage = { shareImageSelection() },
                        onTextProviderChange = { provider ->
                            snapshotState.provider = provider
                            prefs.searchProvider = provider
                        },
                        onImageProviderChange = { provider ->
                            snapshotState.imageProvider = provider
                            prefs.imageProvider = provider
                        },
                        onOcrLanguageChange = { language ->
                            snapshotState.ocrLanguage = language
                            prefs.ocrLanguage = language
                        },
                        onTranslationSourceChange = { source ->
                            snapshotState.translationSource = source
                            prefs.translationSource = source
                        },
                        onTranslationTargetChange = { target ->
                            snapshotState.translationTarget = target
                            prefs.translationTarget = target
                        },
                        onOpenSettings = {
                            exitSnapshotMode()
                            openSettings()
                        },
                        floatingButtonCenterPx = floatingButtonCenterPx,
                    )
                }
                }
            }
        }
        val view = BackInterceptingFrameLayout(this) { exitSnapshotMode() }.apply {
            isFocusable = true
            isFocusableInTouchMode = true
            // El contenedor necesita el mismo owner que el ComposeView para que
            // Compose resuelva el recompositor del padre antes de adjuntarse.
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        snapshotView = view
        windowManager.addView(view, params)
        view.requestFocus()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            view.post {
                runCatching {
                    view.windowInsetsController?.apply {
                        systemBarsBehavior =
                            WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        hide(WindowInsets.Type.statusBars())
                    }
                }
            }
        }
    }

    private fun removeCapsuleWindow() {
        capsuleView?.let { view ->
            view.visibility = View.GONE
            runCatching { windowManager.removeViewImmediate(view) }
        }
        capsuleView = null
        capsuleParams = null
    }

    private fun showLoadingCapsule() {
        if (loadingView != null) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT,
        )
        applyPositionToParams(capsuleState.position, params)
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent {
                SssTheme {
                    LoadingCapsule()
                }
            }
        }
        loadingView = view
        runCatching { windowManager.addView(view, params) }.onFailure { loadingView = null }
    }

    private fun removeLoadingCapsule() {
        loadingView?.let { view ->
            view.visibility = View.GONE
            runCatching { windowManager.removeViewImmediate(view) }
        }
        loadingView = null
    }

    private fun removeSnapshotWindow() {
        snapshotView?.let { view ->
            view.visibility = View.GONE
            runCatching { windowManager.removeViewImmediate(view) }
        }
        snapshotView = null
    }

    private fun exitSnapshotMode() {
        snapshotActive = false
        removeLoadingCapsule()
        removeSnapshotWindow()
        snapshotState.reset()
        capsuleState.expanded = false
        if (prefs.floatingCapsuleVisible && !selfUiVisible) {
            addCapsuleWindow()
        } else {
            removeCapsuleWindow()
        }
        // Si SSS se activó solo con el atajo de asistente (sin dejarlo activado en Ajustes),
        // cerramos el servicio para no mantener la notificación en segundo plano.
        if (!prefs.overlayEnabled) {
            stopSelf()
        }
    }

    // --------------------------------------------------------------- acciones

    private fun copyToClipboard(text: String) {
        val cm = getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("SSS", text))
        Toast.makeText(
            this,
            appStrings(this, prefs.appLanguage).translate("Texto copiado"),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun searchOnWeb(text: String, provider: SearchProvider) {
        // Único punto que usa internet, y solo cuando el usuario pulsa Buscar.
        val url = provider.textSearchUrl(text)
        prefs.addHistory(provider.label, text)
        openUrl(url)
    }

    private fun searchImageOnWeb(text: String, provider: ImageProvider) {
        val clean = text.trim()
        prefs.addHistory("Imágenes · ${provider.label}", clean.ifBlank { "imagen" })
        openUrl(provider.imageSearchUrl(clean))
    }

    private fun openQrContent(content: String) {
        val trimmed = content.trim()
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            openUrl(trimmed)
            return
        }
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
        val opened = uri != null && runCatching {
            startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
        if (opened) {
            exitSnapshotMode()
        } else {
            copyToClipboard(trimmed)
        }
    }

    private fun openUrl(url: String) {
        exitSnapshotMode()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(
                this,
                appStrings(this, prefs.appLanguage).translate("No browser available"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    /** Guarda el recorte seleccionado en caché y lo comparte con otra app. */
    private fun shareImageSelection() {
        val crop = snapshotState.cropImageSelection()
        if (crop == null) {
            Toast.makeText(
                this,
                appStrings(this, prefs.appLanguage).translate("No hay recorte para compartir"),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        val dir = File(cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, "sss_crop.png")
        val saved = runCatching {
            file.outputStream().use { out -> crop.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out) }
        }.getOrDefault(false)
        if (!saved) {
            Toast.makeText(
                this,
                appStrings(this, prefs.appLanguage).translate("No se pudo preparar la imagen"),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        val uri = runCatching {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        }.getOrNull()
        exitSnapshotMode()
        if (uri == null) {
            Toast.makeText(
                this,
                appStrings(this, prefs.appLanguage).translate("No se pudo compartir la imagen"),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            val title = appStrings(this, prefs.appLanguage).translate("Compartir recorte")
            startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            Toast.makeText(
                this,
                appStrings(this, prefs.appLanguage).translate("No hay apps para compartir"),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun openSettings() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    // ----------------------------------------------------------- notificación

    private fun createNotificationChannel() {
        val strings = appStrings(this, prefs.appLanguage)
        val channel = NotificationChannel(
            CHANNEL_ID,
            strings.translate("Superposición SSS"),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = strings.translate("Mantiene activa la cápsula flotante de SSS")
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
        val notification = buildNotification(contentIntent)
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

    private fun buildNotification(contentIntent: PendingIntent) =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sss)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(
                appStrings(this, prefs.appLanguage).translate(
                    if (prefs.floatingCapsuleVisible) {
                        "La cápsula flotante está activa"
                    } else {
                        "Atajo de asistente activo · botón flotante oculto"
                    },
                ),
            )
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()

    private fun updateNotification() {
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        runCatching {
            getSystemService(NotificationManager::class.java).notify(
                NOTIFICATION_ID,
                buildNotification(contentIntent),
            )
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.snakescreensearch.overlay.ACTION_REFRESH"
        const val ACTION_SNAPSHOT = "com.snakescreensearch.overlay.ACTION_SNAPSHOT"
        const val ACTION_CLOSE_SNAPSHOT = "com.snakescreensearch.overlay.ACTION_CLOSE_SNAPSHOT"
        private const val CHANNEL_ID = "sss_overlay"
        private const val NOTIFICATION_ID = 1001

        /** True mientras el servicio esté vivo en este proceso. */
        @Volatile
        var isRunning: Boolean = false
            private set

        /** True mientras el modo captura esté abierto. */
        @Volatile
        var snapshotActive: Boolean = false
            private set

        /** Oculta la cápsula mientras la propia interfaz de SSS está en primer plano. */
        @Volatile
        private var selfUiVisible: Boolean = false

        fun setSelfUiVisible(context: Context, visible: Boolean) {
            if (selfUiVisible == visible) return
            selfUiVisible = visible
            if (isRunning) refresh(context)
        }

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }

        fun requestCloseSnapshot(context: Context) {
            if (!snapshotActive) return
            runCatching {
                context.startService(
                    Intent(context, OverlayService::class.java).setAction(ACTION_CLOSE_SNAPSHOT),
                )
            }
        }

        /** Relee las preferencias (posición, tiempo de pulsación) en el servicio activo. */
        fun refresh(context: Context) {
            context.startService(
                Intent(context, OverlayService::class.java).setAction(ACTION_REFRESH),
            )
        }

        /** Pide abrir el modo captura (usado por la cápsula y por el botón Inicio/gestos). */
        fun requestSnapshot(context: Context, allowActivityFallback: Boolean = true) {
            val intent = Intent(context, OverlayService::class.java).setAction(ACTION_SNAPSHOT)
            runCatching {
                if (isRunning) {
                    context.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context, intent)
                }
            }.onFailure {
                if (!allowActivityFallback) return
                // En segundo plano Android puede impedir iniciar un servicio en primer plano.
                // La activity translúcida de asistencia lo arranca desde primer plano.
                val assist = Intent(context, com.snakescreensearch.assist.SssAssistActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS,
                    )
                }
                runCatching { context.startActivity(assist) }
            }
        }
    }
}

private class BackInterceptingFrameLayout(
    context: Context,
    private val onBack: () -> Unit,
) : FrameLayout(context) {
    private var backCallback: OnBackInvokedCallback? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback { onBack() }
            backCallback = callback
            runCatching {
                findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                    callback,
                )
            }
        }
    }

    override fun onDetachedFromWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backCallback?.let { callback ->
                runCatching {
                    findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(callback)
                }
            }
        }
        backCallback = null
        super.onDetachedFromWindow()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) onBack()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
