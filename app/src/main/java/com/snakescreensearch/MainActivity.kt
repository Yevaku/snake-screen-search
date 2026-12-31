package com.snakescreensearch

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snakescreensearch.accessibility.SssAccessibilityService
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.overlay.OverlayService
import com.snakescreensearch.prefs.HistoryEntry
import com.snakescreensearch.prefs.SssPreferences
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.translation.TranslationTarget
import com.snakescreensearch.ui.theme.SssTheme
import com.snakescreensearch.ui.theme.ThemeMode
import com.snakescreensearch.ui.theme.rememberReducedMotion
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val context = LocalContext.current
            val prefs = remember { SssPreferences(context) }
            var themeMode by remember { mutableStateOf(prefs.themeMode) }
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
            SssTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MainScreen(
                        prefs = prefs,
                        themeMode = themeMode,
                        onThemeModeChange = {
                            themeMode = it
                            prefs.themeMode = it
                        },
                    )
                }
            }
        }
    }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val expected = "${context.packageName}/${SssAccessibilityService::class.java.name}"
    return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
}

@Composable
private fun MainScreen(
    prefs: SssPreferences,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    var onboardingDone by remember { mutableStateOf(prefs.onboardingDone) }

    if (!onboardingDone) {
        OnboardingScreen(
            prefs = prefs,
            onFinish = {
                prefs.onboardingDone = true
                onboardingDone = true
            },
        )
    } else {
        SettingsScreen(
            prefs = prefs,
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            onReplayOnboarding = {
                prefs.onboardingDone = false
                onboardingDone = false
            },
        )
    }
}

// ------------------------------------------------------------------ onboarding

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingScreen(
    prefs: SssPreferences,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    var step by remember { mutableIntStateOf(0) }
    var overlayOk by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var accessibilityOk by remember { mutableStateOf(isAccessibilityEnabled(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayOk = Settings.canDrawOverlays(context)
                accessibilityOk = isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Snake Screen Search",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onFinish) { Text("Saltar") }
        }

        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val forward = targetState > initialState
                    (slideInHorizontally(spatialSpec) { if (forward) it / 3 else -it / 3 } + fadeIn(effectsSpec))
                        .togetherWith(
                            slideOutHorizontally(spatialSpec) { if (forward) -it / 3 else it / 3 } + fadeOut(effectsSpec),
                        )
                }
            },
            label = "onboarding_step",
        ) { currentStep ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (currentStep) {
            0 -> {
                Text("Bienvenido", style = MaterialTheme.typography.titleLarge)
                Text(
                    "SSS busca, traduce y copia texto de cualquier pantalla sin salir de la app. " +
                        "Todo el procesamiento (OCR y traducción) ocurre en tu dispositivo: " +
                        "sin telemetría y sin conexión obligatoria.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Button(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth()) {
                    Text("Empezar")
                }
            }

            1 -> {
                Text("Permiso de superposición", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (overlayOk) {
                        "Concedido. SSS puede mostrar la cápsula sobre otras apps."
                    } else {
                        "Necesario para mostrar la cápsula flotante y el modo captura sobre otras apps."
                    },
                )
                if (!overlayOk) {
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Conceder permiso") }
                }
                Button(
                    onClick = { step = 2 },
                    enabled = overlayOk,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Siguiente") }
            }

            2 -> {
                Text("Captura y OCR", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (accessibilityOk) {
                        "Servicio de accesibilidad activo. SSS puede capturar la pantalla cuando lo pides."
                    } else {
                        "Activa «Lectura de pantalla de SSS» en Accesibilidad para poder capturar la pantalla. " +
                            "Solo se usa cuando tú activas SSS."
                    },
                )
                if (!accessibilityOk) {
                    Button(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Abrir Accesibilidad") }
                }
                Button(
                    onClick = { step = 3 },
                    enabled = accessibilityOk,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Siguiente") }
            }

            else -> {
                Text("Todo listo", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Activa SSS y mantén pulsada la cápsula flotante (o el botón Assist) para congelar la pantalla. " +
                        "Toca una palabra o dibuja un círculo alrededor de texto o de una imagen.",
                )
                if (!overlayOk) {
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Conceder superposición") }
                }
                Button(
                    onClick = {
                        if (Settings.canDrawOverlays(context)) {
                            OverlayService.start(context)
                            prefs.overlayEnabled = true
                        }
                        onFinish()
                    },
                    enabled = overlayOk && accessibilityOk,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Activar SSS") }
            }
                }
            }
        }

        Text(
            "Sin telemetría · Tus datos no salen del dispositivo",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// -------------------------------------------------------------------- ajustes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsScreen(
    prefs: SssPreferences,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val context = LocalContext.current

    var overlayEnabled by remember { mutableStateOf(prefs.overlayEnabled) }
    var position by remember { mutableStateOf(prefs.capsulePosition) }
    var holdTimeMs by remember { mutableIntStateOf(prefs.holdTimeMs) }
    var provider by remember { mutableStateOf(prefs.searchProvider) }
    var imageProvider by remember { mutableStateOf(prefs.imageProvider) }
    var ocrLanguage by remember { mutableStateOf(prefs.ocrLanguage) }
    var translationTarget by remember { mutableStateOf(prefs.translationTarget) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasAccessibility by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var history by remember { mutableStateOf(prefs.historyEntries()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasAccessibility = isAccessibilityEnabled(context)
                history = prefs.historyEntries()
                overlayEnabled = prefs.overlayEnabled
                position = prefs.capsulePosition
                holdTimeMs = prefs.holdTimeMs
                provider = prefs.searchProvider
                imageProvider = prefs.imageProvider
                ocrLanguage = prefs.ocrLanguage
                translationTarget = prefs.translationTarget
                // Si la cápsula estaba activada (p. ej. tras reiniciar o actualizar la app),
                // vuelve a arrancar el servicio al abrir SSS.
                if (prefs.overlayEnabled && hasOverlayPermission && !OverlayService.isRunning) {
                    OverlayService.start(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* la notificación del servicio es opcional */ }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Snake Screen Search",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "100% local y privado · sin telemetría",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Permiso de superposición
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Permiso de superposición", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (hasOverlayPermission) {
                        "Concedido: SSS puede dibujar la cápsula sobre otras apps."
                    } else {
                        "SSS necesita dibujar sobre otras apps para mostrar la cápsula."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!hasOverlayPermission) {
                    Button(
                        onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}"),
                                ),
                            )
                        },
                    ) { Text("Conceder permiso") }
                }
            }
        }

        // Servicio de accesibilidad (captura de pantalla + OCR)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Captura de pantalla (Accesibilidad)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (hasAccessibility) {
                        "Activo: SSS puede capturar la pantalla solo cuando tú lo activas."
                    } else {
                        "Actívalo para que SSS pueda congelar la pantalla y aplicar OCR local."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!hasAccessibility) {
                    OutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                    ) { Text("Abrir Accesibilidad") }
                }
            }
        }

        // Activar / desactivar overlay
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Activar SSS", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Mantén pulsada la cápsula durante $holdTimeMs ms para abrirla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = overlayEnabled && hasOverlayPermission,
                enabled = hasOverlayPermission,
                onCheckedChange = { checked ->
                    if (checked) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS,
                            )
                        }
                        OverlayService.start(context)
                        prefs.overlayEnabled = true
                        overlayEnabled = true
                    } else {
                        OverlayService.stop(context)
                        prefs.overlayEnabled = false
                        overlayEnabled = false
                    }
                },
            )
        }

        // Posición de la cápsula
        Text("Posición de la cápsula", style = MaterialTheme.typography.titleMedium)
        ExpressiveChoiceGroup(
            options = CapsulePosition.entries,
            selected = position,
            label = { it.label },
            onSelected = { option ->
                position = option
                prefs.capsulePosition = option
                if (overlayEnabled) OverlayService.refresh(context)
            },
            modifier = Modifier.fillMaxWidth(),
            softWrap = false,
        )

        // Tiempo de pulsación
        val holdSliderState = remember {
            SliderState(
                value = holdTimeMs.toFloat(),
                valueRange = SssPreferences.MIN_HOLD_TIME_MS.toFloat()..SssPreferences.MAX_HOLD_TIME_MS.toFloat(),
                onValueChangeFinished = {
                    val snapped = (holdTimeMs / 50) * 50
                    holdTimeMs = snapped
                    prefs.holdTimeMs = snapped
                    if (overlayEnabled) OverlayService.refresh(context)
                },
            )
        }
        val displayHoldTimeMs = holdSliderState.value.roundToInt()
        if (displayHoldTimeMs != holdTimeMs) {
            holdTimeMs = displayHoldTimeMs
        }
        Text(
            text = "Tiempo de pulsación: $holdTimeMs ms",
            style = MaterialTheme.typography.titleMedium,
        )
        Slider(state = holdSliderState)
        Text(
            text = "Suelta el deslizador para aplicar el cambio en la cápsula.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Proveedor de búsqueda de texto
        Text("Proveedor de búsqueda", style = MaterialTheme.typography.titleMedium)
        ExpressiveChoiceGroup(
            options = SearchProvider.entries,
            selected = provider,
            label = { it.label },
            onSelected = { option ->
                provider = option
                prefs.searchProvider = option
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "También puedes cambiar el proveedor tocando la insignia de la cápsula base.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Proveedor de búsqueda de imágenes
        Text("Proveedor de imágenes", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ImageProvider.entries.forEach { option ->
                ExpressiveFilterChip(
                    selected = imageProvider == option,
                    onClick = {
                        imageProvider = option
                        prefs.imageProvider = option
                    },
                    label = option.label,
                )
            }
        }
        Text(
            text = "La búsqueda de imágenes se abre en el navegador, sin SDK propietario.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Idiomas
        Text("Idiomas", style = MaterialTheme.typography.titleMedium)
        Text("OCR en el dispositivo", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OcrLanguage.entries.forEach { option ->
                ExpressiveFilterChip(
                    selected = ocrLanguage == option,
                    onClick = {
                        ocrLanguage = option
                        prefs.ocrLanguage = option
                        if (OverlayService.isRunning) OverlayService.refresh(context)
                    },
                    label = option.label,
                )
            }
        }
        Text(
            text = "Detección de texto local con Tesseract; se aplica a la próxima captura.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Traducir hacia", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TranslationTarget.entries.forEach { option ->
                ExpressiveFilterChip(
                    selected = translationTarget == option,
                    onClick = {
                        translationTarget = option
                        prefs.translationTarget = option
                    },
                    label = option.label,
                )
            }
        }
        Text(
            text = "Traducción local offline (ES↔EN). «Automático» invierte el sentido según el idioma detectado; " +
                "«Español» o «Inglés» fijan el idioma de destino.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Apariencia de la app
        Text("Apariencia de la app", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { option ->
                ExpressiveFilterChip(
                    selected = themeMode == option,
                    onClick = { onThemeModeChange(option) },
                    label = option.label,
                )
            }
        }
        Text(
            text = "El modo captura usa siempre fondo oscuro para no alterar la pantalla.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // Historial local
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Historial local",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                prefs.clearHistory()
                                history = emptyList()
                            },
                        ) { Text("Borrar") }
                    }
                }
                if (history.isEmpty()) {
                    Text(
                        text = "Aún no hay búsquedas. Solo se guardan en este dispositivo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val items = history.take(8)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items.forEachIndexed { index, entry: HistoryEntry ->
                            val topRadius = if (index == 0) 16.dp else 4.dp
                            val bottomRadius = if (index == items.lastIndex) 16.dp else 4.dp
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = topRadius,
                                    topEnd = topRadius,
                                    bottomStart = bottomRadius,
                                    bottomEnd = bottomRadius,
                                ),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                ListItem(
                                    colors = ListItemDefaults.colors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    ),
                                    supportingContent = {
                                        Text(
                                            text = entry.type,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    headlineContent = {
                                        Text(
                                            text = entry.query,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Acerca de
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("Acerca de SSS", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Versión 0.1.0 · Software libre (MIT)",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = "OCR: Tesseract4Android + tessdata_fast (Apache 2.0, 7 idiomas) · " +
                        "Sin telemetría · Sin servicios de Google",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        TextButton(
            onClick = onReplayOnboarding,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Ver introducción de nuevo")
        }

        Spacer(modifier = Modifier.padding(4.dp))
    }
}

/**
 * Grupo de opciones exclusivas con [ButtonGroup] expresivo: los botones se comprimen al
 * pulsar y las opciones que no caben pasan a un menú desbordable.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> ExpressiveChoiceGroup(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    softWrap: Boolean = true,
) {
    ButtonGroup(
        overflowIndicator = { menuState ->
            IconButton(
                onClick = { menuState.show() },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Más opciones",
                )
            }
        },
        modifier = modifier,
    ) {
        val groupScope = this
        options.forEach { option ->
            customItem(
                buttonGroupContent = {
                    val interactionSource = remember { MutableInteractionSource() }
                    with(groupScope) {
                        ToggleButton(
                            checked = selected == option,
                            onCheckedChange = { onSelected(option) },
                            shapes = ToggleButtonDefaults.shapes(),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                            interactionSource = interactionSource,
                            modifier = Modifier
                                .weight(1f)
                                .animateWidth(interactionSource),
                        ) {
                            Text(label(option), maxLines = 1, softWrap = softWrap)
                        }
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        text = { Text(label(option)) },
                        onClick = {
                            onSelected(option)
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun ExpressiveFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            }
        } else {
            null
        },
        label = { Text(label) },
    )
}
