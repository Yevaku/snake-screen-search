@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.snakescreensearch.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text as RawText
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snakescreensearch.BuildConfig
import com.snakescreensearch.assist.AssistantRole
import com.snakescreensearch.i18n.LANGUAGE_CATALOG
import com.snakescreensearch.i18n.appLocale
import com.snakescreensearch.i18n.languageLabel
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.overlay.OverlayService
import com.snakescreensearch.prefs.HistoryEntry
import com.snakescreensearch.prefs.SssPreferences
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.translation.TranslationTarget
import com.snakescreensearch.ui.theme.ThemeMode
import com.snakescreensearch.ui.theme.rememberReducedMotion
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

enum class SettingsCategory(val title: String, val description: String) {
    ACTIVATION("Activación y cápsula", "Cápsula, permisos y atajos"),
    SEARCH("Búsqueda", "Proveedores de texto e imágenes"),
    LANGUAGES("Idiomas", "OCR, translation and app language"),
    APPEARANCE("Apariencia", "Tema de la app"),
    HISTORY("Historial local", "Búsquedas guardadas"),
    ABOUT("Acerca de SSS", "Versión e introducción"),
}

private data class CategoryVisuals(
    val icon: ImageVector,
    val polygon: RoundedPolygon,
)

@Composable
private fun visualsFor(category: SettingsCategory): CategoryVisuals = when (category) {
    SettingsCategory.ACTIVATION -> CategoryVisuals(Icons.Rounded.TouchApp, MaterialShapes.Cookie9Sided)
    SettingsCategory.SEARCH -> CategoryVisuals(Icons.AutoMirrored.Rounded.ManageSearch, MaterialShapes.Sunny)
    SettingsCategory.LANGUAGES -> CategoryVisuals(Icons.Rounded.Translate, MaterialShapes.Clover4Leaf)
    SettingsCategory.APPEARANCE -> CategoryVisuals(Icons.Rounded.Palette, MaterialShapes.Flower)
    SettingsCategory.HISTORY -> CategoryVisuals(Icons.Rounded.History, MaterialShapes.Cookie4Sided)
    SettingsCategory.ABOUT -> CategoryVisuals(Icons.Rounded.Info, MaterialShapes.PuffyDiamond)
}

@Composable
fun SettingsRoot(
    prefs: SssPreferences,
    themeMode: ThemeMode,
    appLanguage: String,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAppLanguageChange: (String) -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()

    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = selectedCategoryName?.let { name ->
        runCatching { SettingsCategory.valueOf(name) }.getOrNull()
    }

    var overlayEnabled by remember { mutableStateOf(prefs.overlayEnabled) }
    var autostart by remember { mutableStateOf(prefs.autostart) }
    var floatingVisible by remember { mutableStateOf(prefs.floatingCapsuleVisible) }
    var position by remember { mutableStateOf(prefs.capsulePosition) }
    var holdTimeMs by remember { mutableIntStateOf(prefs.holdTimeMs) }
    var provider by remember { mutableStateOf(prefs.searchProvider) }
    var imageProvider by remember { mutableStateOf(prefs.imageProvider) }
    var ocrLanguage by remember { mutableStateOf(prefs.ocrLanguage) }
    var translationTarget by remember { mutableStateOf(prefs.translationTarget) }
    var history by remember { mutableStateOf(prefs.historyEntries()) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasAccessibility by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var isAssistant by remember { mutableStateOf(AssistantRole.isDefaultAssistant(context)) }
    var showAccessibilityNotice by remember { mutableStateOf(false) }

    fun refreshUpdateNotice() {
        val currentVersion = BuildConfig.VERSION_CODE
        val lastVersion = prefs.lastVersionCode
        val enabledNow = isAccessibilityEnabled(context)
        val upgradedWithoutVersion = lastVersion == 0 && prefs.onboardingDone
        val versionChanged = lastVersion != currentVersion
        if ((versionChanged || upgradedWithoutVersion) &&
            (prefs.accessibilityWasEnabled || upgradedWithoutVersion) &&
            !enabledNow &&
            prefs.accessibilityNoticeDismissedVersion != currentVersion
        ) {
            showAccessibilityNotice = true
        }
        if (enabledNow) showAccessibilityNotice = false
        if (lastVersion != currentVersion) prefs.lastVersionCode = currentVersion
        prefs.accessibilityWasEnabled = enabledNow
    }

    LaunchedEffect(Unit) { refreshUpdateNotice() }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlayPermission = Settings.canDrawOverlays(context)
                hasAccessibility = isAccessibilityEnabled(context)
                isAssistant = AssistantRole.isDefaultAssistant(context)
                history = prefs.historyEntries()
                overlayEnabled = prefs.overlayEnabled
                autostart = prefs.autostart
                floatingVisible = prefs.floatingCapsuleVisible
                position = prefs.capsulePosition
                holdTimeMs = prefs.holdTimeMs
                provider = prefs.searchProvider
                imageProvider = prefs.imageProvider
                ocrLanguage = prefs.ocrLanguage
                translationTarget = prefs.translationTarget
                refreshUpdateNotice()
                if (prefs.overlayEnabled && hasOverlayPermission && !OverlayService.isRunning) {
                    OverlayService.start(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = selectedCategory != null) {
        selectedCategoryName = null
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* la notificación del servicio es opcional */ }

    fun setOverlayEnabled(enabled: Boolean) {
        if (enabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            OverlayService.start(context)
            prefs.overlayEnabled = true
            overlayEnabled = true
        } else {
            OverlayService.stop(context)
            prefs.overlayEnabled = false
            overlayEnabled = false
        }
    }

    fun openOverlaySettings() {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }

    fun openAccessibilitySettings() {
        runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }

    val assistantLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        isAssistant = AssistantRole.isDefaultAssistant(context)
        if (!isAssistant) {
            // Algunos fabricantes no permiten solicitar ROLE_ASSISTANT desde la app;
            // abrimos el selector de asistente digital del sistema.
            runCatching { context.startActivity(AssistantRole.settingsIntent()) }
        }
    }

    fun configureAssistant() {
        runCatching { assistantLauncher.launch(AssistantRole.requestIntent(context)) }
            .onFailure {
                runCatching { context.startActivity(AssistantRole.settingsIntent()) }
            }
    }

    val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = selectedCategory,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val forward = targetState != null
                (slideInHorizontally(spatialSpec) { if (forward) it / 4 else -it / 4 } +
                    fadeIn(effectsSpec))
                    .togetherWith(
                        slideOutHorizontally(spatialSpec) {
                            if (forward) -it / 4 else it / 4
                        } + fadeOut(effectsSpec),
                    )
            }
        },
        label = "settings_navigation",
    ) { category ->
        if (category == null) {
            SettingsHome(
                overlayEnabled = overlayEnabled,
                autostart = autostart,
                floatingVisible = floatingVisible,
                hasOverlayPermission = hasOverlayPermission,
                hasAccessibility = hasAccessibility,
                isAssistant = isAssistant,
                position = position,
                holdTimeMs = holdTimeMs,
                provider = provider,
                imageProvider = imageProvider,
                ocrLanguage = ocrLanguage,
                translationTarget = translationTarget,
                themeMode = themeMode,
                appLanguage = appLanguage,
                history = history,
                showAccessibilityNotice = showAccessibilityNotice,
                onDismissAccessibilityNotice = {
                    prefs.accessibilityNoticeDismissedVersion = BuildConfig.VERSION_CODE
                    showAccessibilityNotice = false
                },
                onOpenAccessibility = ::openAccessibilitySettings,
                onOverlayToggle = ::setOverlayEnabled,
                onFloatingToggle = { visible ->
                    floatingVisible = visible
                    prefs.floatingCapsuleVisible = visible
                    if (OverlayService.isRunning) OverlayService.refresh(context)
                },
                onGrantOverlay = ::openOverlaySettings,
                onOpenCategory = { selectedCategoryName = it.name },
            )
        } else {
            CategoryDetailScreen(
                category = category,
                onBack = { selectedCategoryName = null },
                overlayEnabled = overlayEnabled,
                autostart = autostart,
                floatingVisible = floatingVisible,
                hasOverlayPermission = hasOverlayPermission,
                hasAccessibility = hasAccessibility,
                isAssistant = isAssistant,
                onOverlayToggle = ::setOverlayEnabled,
                onAutostartChange = { enabled ->
                    autostart = enabled
                    prefs.autostart = enabled
                },
                onFloatingToggle = { visible ->
                    floatingVisible = visible
                    prefs.floatingCapsuleVisible = visible
                    if (OverlayService.isRunning) OverlayService.refresh(context)
                },
                onGrantOverlay = ::openOverlaySettings,
                onOpenAccessibility = ::openAccessibilitySettings,
                onConfigureAssistant = ::configureAssistant,
                position = position,
                onPositionChange = { option ->
                    position = option
                    prefs.capsulePosition = option
                    if (overlayEnabled) OverlayService.refresh(context)
                },
                holdTimeMs = holdTimeMs,
                onHoldTimeChange = { ms ->
                    val snapped = (((ms + 25) / 50) * 50)
                        .coerceIn(SssPreferences.MIN_HOLD_TIME_MS, SssPreferences.MAX_HOLD_TIME_MS)
                    holdTimeMs = snapped
                    prefs.holdTimeMs = snapped
                    if (overlayEnabled) OverlayService.refresh(context)
                },
                provider = provider,
                onProviderChange = { option ->
                    provider = option
                    prefs.searchProvider = option
                    ImageProvider.matching(option)?.let { matched ->
                        imageProvider = matched
                        prefs.imageProvider = matched
                        if (OverlayService.isRunning) OverlayService.refresh(context)
                    }
                },
                imageProvider = imageProvider,
                onImageProviderChange = { option ->
                    imageProvider = option
                    prefs.imageProvider = option
                    option.toSearchProvider()?.let { matched ->
                        provider = matched
                        prefs.searchProvider = matched
                        if (OverlayService.isRunning) OverlayService.refresh(context)
                    }
                },
                ocrLanguage = ocrLanguage,
                onOcrLanguageChange = { language ->
                    ocrLanguage = language
                    prefs.ocrLanguage = language
                    if (OverlayService.isRunning) OverlayService.refresh(context)
                },
                translationTarget = translationTarget,
                onTranslationTargetChange = { target ->
                    translationTarget = target
                    prefs.translationTarget = target
                },
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                appLanguage = appLanguage,
                onAppLanguageChange = onAppLanguageChange,
                history = history,
                onClearHistory = {
                    prefs.clearHistory()
                    history = emptyList()
                },
                onReplayOnboarding = onReplayOnboarding,
            )
        }
    }
}

// -------------------------------------------------------------------- inicio

@Composable
private fun SettingsHome(
    overlayEnabled: Boolean,
    autostart: Boolean,
    floatingVisible: Boolean,
    hasOverlayPermission: Boolean,
    hasAccessibility: Boolean,
    isAssistant: Boolean,
    position: CapsulePosition,
    holdTimeMs: Int,
    provider: SearchProvider,
    imageProvider: ImageProvider,
    ocrLanguage: OcrLanguage,
    translationTarget: TranslationTarget,
    themeMode: ThemeMode,
    appLanguage: String,
    history: List<HistoryEntry>,
    showAccessibilityNotice: Boolean,
    onDismissAccessibilityNotice: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOverlayToggle: (Boolean) -> Unit,
    onFloatingToggle: (Boolean) -> Unit,
    onGrantOverlay: () -> Unit,
    onOpenCategory: (SettingsCategory) -> Unit,
) {
    val active = overlayEnabled && hasOverlayPermission
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
        ) {
            AppIconBadge(size = 56.dp)
            Column {
                Text(
                    text = "Snake Screen Search",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = strings.translate("OCR y búsqueda local"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (showAccessibilityNotice) {
            SssCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.translate(
                                "Accessibility was turned off after updating the app. Turn it back on to keep capturing the screen.",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        TextButton(onClick = onOpenAccessibility) {
                            Text(strings.translate("Abrir Accesibilidad"))
                        }
                    }
                    IconButton(onClick = onDismissAccessibilityNotice, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.translate("Cerrar"),
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        // Tarjeta principal de activación
        SssCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (active) strings.translate("SSS está activo") else strings.translate("Activa SSS"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = if (active) {
                            if (floatingVisible) strings.translate("Cápsula + Inicio / gestos") else strings.translate("Solo atajo de inicio / gestos")
                        } else {
                            strings.translate("Cápsula, atajo de asistente y OCR local")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                ShapeIconBadge(
                    imageVector = if (active) Icons.Rounded.Assistant else Icons.Rounded.TouchApp,
                    contentDescription = null,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    polygon = MaterialShapes.Sunny,
                    badgeSize = 64.dp,
                    iconSize = 30.dp,
                )
            }

            if (!hasOverlayPermission) {
                Button(
                    onClick = onGrantOverlay,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.translate("Conceder superposición"))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (overlayEnabled) strings.translate("SSS activado") else strings.translate("SSS desactivado"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (overlayEnabled) {
                                "${LocalAppStrings.current.translate("Posición")} ${LocalAppStrings.current.translate(position.label).lowercase()} · ${holdTimeMs} ms"
                            } else {
                                strings.translate("Activa la cápsula o usa el atajo")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Switch(
                        checked = overlayEnabled,
                        onCheckedChange = onOverlayToggle,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.translate("Botón flotante"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = if (floatingVisible) {
                                strings.translate("Visible en el borde de la pantalla")
                            } else {
                                strings.translate("Oculto · solo atajo de inicio / gestos")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Switch(
                        checked = floatingVisible,
                        onCheckedChange = onFloatingToggle,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusPill(text = strings.translate("Superposición"), ok = hasOverlayPermission)
                StatusPill(text = "OCR", ok = hasAccessibility)
                StatusPill(text = strings.translate("Inicio / gestos"), ok = isAssistant)
            }
        }

        SectionLabel(strings.translate("Configuración por categorías"))

        SettingsCategory.entries.forEach { category ->
            val summary = when (category) {
                SettingsCategory.ACTIVATION -> buildString {
                    append(strings.translate(position.label))
                    append(" · ")
                    append(holdTimeMs)
                    append(" ms")
                    if (!floatingVisible) append(" · ").append(strings.translate("Botón flotante oculto"))
                    if (isAssistant) append(" · ").append(strings.translate("Inicio / gestos"))
                }

                SettingsCategory.SEARCH -> "${provider.label} · ${imageProvider.label} · ${strings.translate("Imágenes")}"
                SettingsCategory.LANGUAGES -> {
                    val locale = appLocale(appLanguage)
                    val languagePref = if (appLanguage == "system") {
                        strings.translate("Sistema")
                    } else {
                        languageLabel(appLanguage, locale)
                    }
                    "OCR ${ocrLanguage.shortLabel} · ${strings.translate("Traducir hacia")} ${languageLabelFor(translationTarget, locale, strings.translate("Sistema"))} · ${strings.translate("Idioma de la app")}: $languagePref"
                }
                SettingsCategory.APPEARANCE -> "${strings.translate("Tema de la app")}: ${strings.translate(themeMode.label)}"
                SettingsCategory.HISTORY -> if (history.isEmpty()) {
                    strings.translate("Sin búsquedas todavía")
                } else {
                    "${history.size} · ${strings.translate("Historial local")}"
                }

                SettingsCategory.ABOUT -> appVersionLine(strings)
            }
            CategoryCard(
                category = category,
                summary = summary,
                onClick = { onOpenCategory(category) },
            )
        }

        Text(
            text = strings.translate("Sin telemetría · 100 % local"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 12.dp),
        )
    }
}

@Composable
private fun CategoryCard(
    category: SettingsCategory,
    summary: String,
    onClick: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val visuals = visualsFor(category)
    val (container, content) = when (category) {
        SettingsCategory.ACTIVATION -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        SettingsCategory.SEARCH -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        SettingsCategory.LANGUAGES -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        SettingsCategory.APPEARANCE -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        SettingsCategory.HISTORY -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        SettingsCategory.ABOUT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
    }
    SssCard(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ShapeIconBadge(
                imageVector = visuals.icon,
                contentDescription = null,
                containerColor = container,
                contentColor = content,
                polygon = visuals.polygon,
                badgeSize = 50.dp,
                iconSize = 24.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.translate(category.title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = LocalAppStrings.current.translate("Abrir") + " ${LocalAppStrings.current.translate(category.title)}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ------------------------------------------------------------------ detalle

@Composable
private fun CategoryDetailScreen(
    category: SettingsCategory,
    onBack: () -> Unit,
    overlayEnabled: Boolean,
    autostart: Boolean,
    floatingVisible: Boolean,
    hasOverlayPermission: Boolean,
    hasAccessibility: Boolean,
    isAssistant: Boolean,
    onOverlayToggle: (Boolean) -> Unit,
    onAutostartChange: (Boolean) -> Unit,
    onFloatingToggle: (Boolean) -> Unit,
    onGrantOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onConfigureAssistant: () -> Unit,
    position: CapsulePosition,
    onPositionChange: (CapsulePosition) -> Unit,
    holdTimeMs: Int,
    onHoldTimeChange: (Int) -> Unit,
    provider: SearchProvider,
    onProviderChange: (SearchProvider) -> Unit,
    imageProvider: ImageProvider,
    onImageProviderChange: (ImageProvider) -> Unit,
    ocrLanguage: OcrLanguage,
    onOcrLanguageChange: (OcrLanguage) -> Unit,
    translationTarget: TranslationTarget,
    onTranslationTargetChange: (TranslationTarget) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    appLanguage: String,
    onAppLanguageChange: (String) -> Unit,
    history: List<HistoryEntry>,
    onClearHistory: () -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledTonalIconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = LocalAppStrings.current.translate("Volver"),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = strings.translate(category.description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (category) {
                SettingsCategory.ACTIVATION -> ActivationDetail(
                    overlayEnabled = overlayEnabled,
                    autostart = autostart,
                    floatingVisible = floatingVisible,
                    hasOverlayPermission = hasOverlayPermission,
                    hasAccessibility = hasAccessibility,
                    isAssistant = isAssistant,
                    onOverlayToggle = onOverlayToggle,
                    onAutostartChange = onAutostartChange,
                    onFloatingToggle = onFloatingToggle,
                    onGrantOverlay = onGrantOverlay,
                    onOpenAccessibility = onOpenAccessibility,
                    onConfigureAssistant = onConfigureAssistant,
                    position = position,
                    onPositionChange = onPositionChange,
                    holdTimeMs = holdTimeMs,
                    onHoldTimeChange = onHoldTimeChange,
                )

                SettingsCategory.SEARCH -> SearchDetail(
                    provider = provider,
                    onProviderChange = onProviderChange,
                    imageProvider = imageProvider,
                    onImageProviderChange = onImageProviderChange,
                )

                SettingsCategory.LANGUAGES -> LanguagesDetail(
                    ocrLanguage = ocrLanguage,
                    onOcrLanguageChange = onOcrLanguageChange,
                    translationTarget = translationTarget,
                    onTranslationTargetChange = onTranslationTargetChange,
                    appLanguage = appLanguage,
                    onAppLanguageChange = onAppLanguageChange,
                )

                SettingsCategory.APPEARANCE -> AppearanceDetail(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                )

                SettingsCategory.HISTORY -> HistoryDetail(
                    history = history,
                    onClearHistory = onClearHistory,
                )

                SettingsCategory.ABOUT -> AboutDetail(
                    onReplayOnboarding = onReplayOnboarding,
                )
            }
        }
    }
}

@Composable
private fun ActivationDetail(
    overlayEnabled: Boolean,
    autostart: Boolean,
    floatingVisible: Boolean,
    hasOverlayPermission: Boolean,
    hasAccessibility: Boolean,
    isAssistant: Boolean,
    onOverlayToggle: (Boolean) -> Unit,
    onAutostartChange: (Boolean) -> Unit,
    onFloatingToggle: (Boolean) -> Unit,
    onGrantOverlay: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onConfigureAssistant: () -> Unit,
    position: CapsulePosition,
    onPositionChange: (CapsulePosition) -> Unit,
    holdTimeMs: Int,
    onHoldTimeChange: (Int) -> Unit,
) {
    val strings = LocalAppStrings.current
    SettingCard(
        icon = Icons.Rounded.TouchApp,
        title = strings.translate("Activar SSS"),
        subtitle = strings.translate("Cápsula flotante y atajos de captura"),
        polygon = MaterialShapes.Cookie9Sided,
        accentContainer = MaterialTheme.colorScheme.primaryContainer,
        accentContent = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        if (!hasOverlayPermission) {
            Text(
                text = strings.translate("Concede el permiso de superposición para mostrar la cápsula sobre otras apps."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onGrantOverlay,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.translate("Conceder permiso"))
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (overlayEnabled) strings.translate("SSS activado") else strings.translate("SSS desactivado"),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = if (overlayEnabled) {
                            LocalAppStrings.current
                                .translate("Mantén pulsada la cápsula {0} ms")
                                .replace("{0}", holdTimeMs.toString())
                        } else {
                            strings.translate("Activa la cápsula")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = overlayEnabled,
                    onCheckedChange = onOverlayToggle,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.translate("Start with system"),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = strings.translate(
                            "Start SSS automatically when the device boots",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = autostart,
                    onCheckedChange = onAutostartChange,
                )
            }
        }
    }

    SettingCard(
        icon = Icons.Rounded.Layers,
        title = strings.translate("Botón flotante"),
        subtitle = strings.translate("Cápsula flotante sobre otras apps"),
        polygon = MaterialShapes.Cookie4Sided,
        accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
        accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (floatingVisible) strings.translate("Botón flotante visible") else strings.translate("Botón flotante oculto"),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = if (floatingVisible) {
                        strings.translate("Puedes mantenerlo pulsado para congelar la pantalla")
                    } else {
                        strings.translate("Solo queda el atajo de inicio / gestos y Assist")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = floatingVisible,
                onCheckedChange = onFloatingToggle,
            )
        }
        if (!floatingVisible) {
            StatusPill(
                text = if (isAssistant) strings.translate("Atajo de asistente listo") else strings.translate("Configura el asistente para activar SSS"),
                ok = isAssistant,
            )
            if (!isAssistant) {
                FilledTonalButton(
                    onClick = onConfigureAssistant,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Assistant, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.translate("Configurar asistente"))
                }
            }
        }
    }

    SettingCard(
        icon = Icons.Rounded.TouchApp,
        title = strings.translate("Posición de la cápsula"),
        subtitle = strings.translate("Elige el borde de la pantalla"),
        polygon = MaterialShapes.Cookie4Sided,
        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
        accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        ExpressiveChoiceGroup(
            options = CapsulePosition.entries,
            selected = position,
            label = { strings.translate(it.label) },
            onSelected = onPositionChange,
            modifier = Modifier.fillMaxWidth(),
            softWrap = false,
        )
    }

    SettingCard(
        icon = Icons.Rounded.TouchApp,
        title = strings.translate("Tiempo de pulsación"),
        subtitle = strings.translate("Cuánto hay que mantener pulsada la cápsula"),
        polygon = MaterialShapes.Sunny,
        accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
        accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        var pendingHold by remember { mutableIntStateOf(holdTimeMs) }
        val sliderState = remember {
            SliderState(
                value = holdTimeMs.toFloat(),
                valueRange = SssPreferences.MIN_HOLD_TIME_MS.toFloat()..
                    SssPreferences.MAX_HOLD_TIME_MS.toFloat(),
                onValueChangeFinished = {
                    val snapped = (((pendingHold + 25) / 50) * 50)
                        .coerceIn(
                            SssPreferences.MIN_HOLD_TIME_MS,
                            SssPreferences.MAX_HOLD_TIME_MS,
                        )
                    pendingHold = snapped
                    onHoldTimeChange(snapped)
                },
            )
        }
        val displayMs = sliderState.value.roundToInt()
        if (displayMs != pendingHold) pendingHold = displayMs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = strings.translate("Duración"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Text(
                    text = "$pendingHold ms",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        Slider(state = sliderState)
    }

    SettingCard(
        icon = Icons.Rounded.Assistant,
        title = strings.translate("Botón de inicio o gestos"),
        subtitle = strings.translate("Activa SSS como asistente digital del sistema"),
        polygon = MaterialShapes.SoftBurst,
        accentContainer = MaterialTheme.colorScheme.primaryContainer,
        accentContent = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        StatusPill(
            text = if (isAssistant) strings.translate("Asistente digital configurado") else strings.translate("Asistente no configurado"),
            ok = isAssistant,
        )
        if (!isAssistant) {
            Button(
                onClick = onConfigureAssistant,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Icon(Icons.Rounded.Assistant, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.translate("Configurar asistente"))
            }
        }
        AssistHintRowLocal(Icons.Rounded.Home, strings.translate("Botón de inicio"), strings.translate("Mantén pulsado Inicio"))
        AssistHintRowLocal(Icons.Rounded.Gesture, strings.translate("Barra de gestos"), strings.translate("Mantén pulsada la barra"))
        AssistHintRowLocal(Icons.Rounded.Gesture, strings.translate("Gesto de asistente"), strings.translate("Desliza desde la esquina inferior"))
    }

    SettingCard(
        icon = Icons.Rounded.Shield,
        title = strings.translate("Permisos"),
        subtitle = strings.translate("Solo se usan cuando tú activas SSS"),
        polygon = MaterialShapes.Clover4Leaf,
        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
        accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        PermissionRow(
            title = strings.translate("Superposición"),
            description = if (hasOverlayPermission) {
                strings.translate("Concedido")
            } else {
                strings.translate("Necesario para la cápsula flotante")
            },
            ok = hasOverlayPermission,
            actionLabel = if (hasOverlayPermission) null else strings.translate("Conceder"),
            onAction = onGrantOverlay,
        )
        PermissionRow(
            title = strings.translate("Accesibilidad (captura + OCR)"),
            description = if (hasAccessibility) {
                strings.translate("Activo")
            } else {
                strings.translate("Necesario para congelar la pantalla")
            },
            ok = hasAccessibility,
            actionLabel = if (hasAccessibility) null else strings.translate("Abrir"),
            onAction = onOpenAccessibility,
        )
    }
}

@Composable
private fun AssistHintRowLocal(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(8.dp).size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    ok: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null) {
            FilledTonalButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                shape = RoundedCornerShape(50),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun SearchDetail(
    provider: SearchProvider,
    onProviderChange: (SearchProvider) -> Unit,
    imageProvider: ImageProvider,
    onImageProviderChange: (ImageProvider) -> Unit,
) {
    val strings = LocalAppStrings.current
    SettingCard(
        icon = Icons.AutoMirrored.Rounded.ManageSearch,
        title = strings.translate("Búsqueda de texto"),
        subtitle = strings.translate("Proveedor para el texto seleccionado"),
        polygon = MaterialShapes.Cookie9Sided,
        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
        accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        ExpressiveChoiceGroup(
            options = SearchProvider.entries,
            selected = provider,
            label = { it.label },
            onSelected = onProviderChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    SettingCard(
        icon = Icons.Rounded.ImageSearch,
        title = strings.translate("Búsqueda de imágenes"),
        subtitle = strings.translate("Proveedor para recortes y lazos"),
        polygon = MaterialShapes.Clover4Leaf,
        accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
        accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        ExpressiveChoiceGroup(
            options = ImageProvider.entries,
            selected = imageProvider,
            label = { it.label },
            onSelected = onImageProviderChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    Text(
        text = strings.translate(
            "Online searches send your query only to the selected provider. " +
                "There is no telemetry or analytics. The default provider is DuckDuckGo.",
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun LanguagesDetail(
    ocrLanguage: OcrLanguage,
    onOcrLanguageChange: (OcrLanguage) -> Unit,
    translationTarget: TranslationTarget,
    onTranslationTargetChange: (TranslationTarget) -> Unit,
    appLanguage: String,
    onAppLanguageChange: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    var appLanguageDialogOpen by remember { mutableStateOf(false) }
    val locale = appLocale(appLanguage)
    val currentLanguageLabel = if (appLanguage == "system") {
        LocalAppStrings.current.translate("Sistema")
    } else {
        languageLabel(appLanguage, locale)
    }
    SettingCard(
        icon = Icons.Rounded.Translate,
        title = strings.translate("Idioma de la app"),
        subtitle = currentLanguageLabel,
        polygon = MaterialShapes.Clover4Leaf,
        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
        accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Button(
            onClick = { appLanguageDialogOpen = true },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(strings.translate("Cambiar idioma"))
        }
    }
    if (appLanguageDialogOpen) {
        val options = listOf("system" to LocalAppStrings.current.translate("Sistema")) +
            LANGUAGE_CATALOG.map { item -> item.code to languageLabel(item.code, locale) }
        LanguagePickerDialog(
            title = strings.translate("Idioma de la app"),
            options = options,
            selectedCode = appLanguage,
            onSelect = { code ->
                appLanguageDialogOpen = false
                onAppLanguageChange(code)
            },
            onDismiss = { appLanguageDialogOpen = false },
        )
    }

    SettingCard(
        icon = Icons.Rounded.Translate,
        title = strings.translate("Idioma del sistema detectado"),
        subtitle = strings.translate(OcrLanguage.systemLanguageLabel()),
        polygon = MaterialShapes.Sunny,
        accentContainer = MaterialTheme.colorScheme.primaryContainer,
        accentContent = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
    }

    SettingCard(
        icon = Icons.Rounded.TextFields,
        title = strings.translate("OCR en el dispositivo"),
        subtitle = strings.translate("Detección de texto local con Tesseract"),
        polygon = MaterialShapes.Clover4Leaf,
        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
        accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OcrLanguage.entries.forEach { option ->
                ExpressiveFilterChip(
                    selected = ocrLanguage == option,
                    onClick = { onOcrLanguageChange(option) },
                    label = strings.translate(option.label),
                )
            }
        }
    }

    var targetDialogOpen by remember { mutableStateOf(false) }
    SettingCard(
        icon = Icons.Rounded.Translate,
        title = strings.translate("Traducir hacia"),
        subtitle = strings.translate("Idioma destino de la traducción in situ"),
        polygon = MaterialShapes.Cookie4Sided,
        accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
        accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Button(
            onClick = { targetDialogOpen = true },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(strings.translate("Cambiar idioma"))
        }
    }
    if (targetDialogOpen) {
        val options = TranslationTarget.entries.map { target ->
            (target.code ?: "auto") to languageLabelFor(
                target,
                locale,
                LocalAppStrings.current.translate("Sistema"),
            )
        }
        LanguagePickerDialog(
            title = strings.translate("Traducir hacia"),
            options = options,
            selectedCode = translationTarget.code ?: "auto",
            onSelect = { code ->
                targetDialogOpen = false
                TranslationTarget.byCode(if (code == "auto") null else code)?.let(onTranslationTargetChange)
            },
            onDismiss = { targetDialogOpen = false },
        )
    }
}

@Composable
private fun AppearanceDetail(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val strings = LocalAppStrings.current
    SettingCard(
        icon = Icons.Rounded.Palette,
        title = strings.translate("Tema de la app"),
        subtitle = strings.translate("Colores dinámicos de Material You en Android 12+"),
        polygon = MaterialShapes.Flower,
        accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
        accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        ExpressiveChoiceGroup(
            options = ThemeMode.entries,
            selected = themeMode,
            label = { strings.translate(it.label) },
            onSelected = onThemeModeChange,
            modifier = Modifier.fillMaxWidth(),
        )
    }

}

@Composable
private fun HistoryDetail(
    history: List<HistoryEntry>,
    onClearHistory: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    if (history.isEmpty()) {
        SettingCard(
            icon = Icons.Rounded.History,
            title = strings.translate("Sin búsquedas todavía"),
            subtitle = strings.translate("Solo se guardan en este dispositivo"),
            polygon = MaterialShapes.Cookie4Sided,
            accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
            accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
        ) {
            Text(
                text = strings.translate("Aún no hay búsquedas."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        SssCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShapeIconBadge(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    polygon = MaterialShapes.Cookie4Sided,
                    badgeSize = 46.dp,
                    iconSize = 23.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.translate("Historial local"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (history.size == 1) {
                            LocalAppStrings.current.translate("{0} search · never leaves the device")
                                .replace("{0}", history.size.toString())
                        } else {
                            LocalAppStrings.current.translate("{0} searches · never leaves the device")
                                .replace("{0}", history.size.toString())
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onClearHistory) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.translate("Borrar"))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                history.forEachIndexed { index, entry ->
                    val topRadius = if (index == 0) 18.dp else 4.dp
                    val bottomRadius = if (index == history.lastIndex) 18.dp else 4.dp
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = topRadius,
                            topEnd = topRadius,
                            bottomStart = bottomRadius,
                            bottomEnd = bottomRadius,
                        ),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        val imageFile = entry.imageFile?.let { name ->
                            File(File(context.filesDir, "history"), File(name).name)
                        }
                        ListItem(
                            colors = ListItemDefaults.colors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            ),
                            leadingContent = if (imageFile != null) {
                                {
                                    HistoryThumbnail(imageFile)
                                }
                            } else {
                                null
                            },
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

@Composable
private fun HistoryThumbnail(file: File) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = file.absolutePath, key2 = file.lastModified()) {
        value = if (file.exists()) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            }
        } else {
            null
        }
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = LocalAppStrings.current.translate("Recorte de la búsqueda"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.ImageSearch,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun LanguagePickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                options.forEach { (code, label) ->
                    val selected = code == selectedCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surface,
                            )
                            .clickable { onSelect(code) }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RawText(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(LocalAppStrings.current.translate("Cerrar")) }
        },
    )
}

@Composable
private fun AboutDetail(
    onReplayOnboarding: () -> Unit,
) {
    val strings = LocalAppStrings.current
    SssCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppIconBadge(size = 68.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Snake Screen Search",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = appVersionLine(strings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    SettingCard(
        icon = Icons.Rounded.Shield,
        title = strings.translate("Privacidad"),
        subtitle = strings.translate("OCR y traducción sin conexión"),
        polygon = MaterialShapes.Sunny,
        accentContainer = MaterialTheme.colorScheme.secondaryContainer,
        accentContent = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FeatureChip(Icons.Rounded.Lock, strings.translate("Sin telemetría"))
            FeatureChip(Icons.Rounded.DocumentScanner, strings.translate("OCR local"))
            FeatureChip(Icons.Rounded.CheckCircle, strings.translate("Red solo al buscar"))
        }
        Text(
            text = strings.translate(
                "Online searches send your query only to the provider you select. " +
                    "Google uses an internal WebView to run its JavaScript; it only contacts Google. " +
                    "There is no telemetry or analytics. OCR and translation are local. " +
                    "When opening thumbnails, the app downloads the image returned by the provider.",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    SettingCard(
        icon = Icons.Rounded.Info,
        title = strings.translate("Tecnología"),
        subtitle = strings.translate("Componentes libres usados por SSS"),
        polygon = MaterialShapes.Clover4Leaf,
        accentContainer = MaterialTheme.colorScheme.tertiaryContainer,
        accentContent = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Text(
            text = strings.translate("Tesseract4Android (Apache 2.0) · Jetpack Compose · Material 3 Expressive"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    val context = LocalContext.current
    SettingCard(
        icon = Icons.Rounded.Code,
        title = strings.translate("Project repository"),
        subtitle = strings.translate("Source code and issues"),
        polygon = MaterialShapes.Cookie9Sided,
        accentContainer = MaterialTheme.colorScheme.primaryContainer,
        accentContent = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = "github.com/Yevaku/snake-screen-search",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Yevaku/snake-screen-search"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }.onFailure {
                    android.widget.Toast.makeText(
                        context,
                        strings.translate("No browser available"),
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text(strings.translate("Abrir"))
        }
    }

    OutlinedButton(
        onClick = onReplayOnboarding,
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(strings.translate("Ver introducción de nuevo"))
    }
}

private fun languageLabelFor(target: TranslationTarget, locale: Locale, systemLabel: String): String =
    if (target.code == null) systemLabel else languageLabel(target.code, locale)

private fun appVersionLine(strings: AppStrings): String =
    "${strings.translate("Version")} ${BuildConfig.VERSION_NAME} · ${strings.translate("Free software (MIT)")}"
