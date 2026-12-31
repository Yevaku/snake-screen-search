@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.snakescreensearch.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Assistant
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.snakescreensearch.assist.AssistantRole
import com.snakescreensearch.overlay.OverlayService
import com.snakescreensearch.prefs.SssPreferences
import com.snakescreensearch.ui.theme.rememberReducedMotion

private const val ONBOARDING_STEPS = 5
private const val LAST_STEP = ONBOARDING_STEPS - 1

@Composable
fun OnboardingScreen(
    prefs: SssPreferences,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotion()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var overlayOk by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var accessibilityOk by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var assistantOk by remember { mutableStateOf(AssistantRole.isDefaultAssistant(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayOk = Settings.canDrawOverlays(context)
                accessibilityOk = isAccessibilityEnabled(context)
                assistantOk = AssistantRole.isDefaultAssistant(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val assistantLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        assistantOk = AssistantRole.isDefaultAssistant(context)
        if (!assistantOk) {
            // Algunos fabricantes no permiten solicitar ROLE_ASSISTANT desde la app;
            // abrimos el selector de asistente digital del sistema.
            runCatching { context.startActivity(AssistantRole.settingsIntent()) }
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

    fun configureAssistant() {
        runCatching { assistantLauncher.launch(AssistantRole.requestIntent(context)) }
            .onFailure {
                runCatching { context.startActivity(AssistantRole.settingsIntent()) }
            }
    }

    fun finishAndActivate() {
        if (Settings.canDrawOverlays(context)) {
            OverlayService.start(context)
            prefs.overlayEnabled = true
        }
        onFinish()
    }

    val canContinue = when (step) {
        1 -> overlayOk
        2 -> accessibilityOk
        LAST_STEP -> overlayOk && accessibilityOk
        else -> true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
    ) {
        // Cabecera fija
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShapeIconBadge(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                polygon = MaterialShapes.Cookie9Sided,
                badgeSize = 40.dp,
                iconSize = 20.dp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Snake Screen Search",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            AnimatedVisibility(visible = step < LAST_STEP) {
                TextButton(onClick = onFinish) { Text("Saltar") }
            }
        }

        val spatialSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = step,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val forward = targetState > initialState
                    (slideInHorizontally(spatialSpec) { if (forward) it / 3 else -it / 3 } +
                        fadeIn(effectsSpec))
                        .togetherWith(
                            slideOutHorizontally(spatialSpec) {
                                if (forward) -it / 3 else it / 3
                            } + fadeOut(effectsSpec),
                        )
                }
            },
            label = "onboarding_step",
        ) { currentStep ->
            OnboardingStepPage(
                step = currentStep,
                overlayOk = overlayOk,
                accessibilityOk = accessibilityOk,
                assistantOk = assistantOk,
                reducedMotion = reducedMotion,
                onGrantOverlay = ::openOverlaySettings,
                onGrantAccessibility = ::openAccessibilitySettings,
                onConfigureAssistant = ::configureAssistant,
            )
        }

        // Pie fijo con navegación Atrás / Siguiente
        Surface(
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepProgressDots(
                    current = step,
                    total = ONBOARDING_STEPS,
                    reducedMotion = reducedMotion,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FilledTonalButton(
                        onClick = { if (step > 0) step -= 1 },
                        enabled = step > 0,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Atrás")
                    }
                    Button(
                        onClick = {
                            if (step < LAST_STEP) step += 1 else finishAndActivate()
                        },
                        enabled = canContinue,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp),
                    ) {
                        Text(if (step == LAST_STEP) "Activar SSS" else "Siguiente")
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (step == LAST_STEP) {
                                Icons.Rounded.Check
                            } else {
                                Icons.AutoMirrored.Rounded.ArrowForward
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    text = "Sin telemetría · Tus datos no salen del dispositivo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun OnboardingStepPage(
    step: Int,
    overlayOk: Boolean,
    accessibilityOk: Boolean,
    assistantOk: Boolean,
    reducedMotion: Boolean,
    onGrantOverlay: () -> Unit,
    onGrantAccessibility: () -> Unit,
    onConfigureAssistant: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        OnboardingArt(step = step, reducedMotion = reducedMotion)

        SssCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(
                text = "PASO ${step + 1} DE $ONBOARDING_STEPS",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            when (step) {
                0 -> {
                    Text(
                        text = "Busca, traduce y copia sin salir de la app",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "SSS congela la pantalla cuando tú lo pides, detecta el texto " +
                            "con OCR local y te deja buscar, traducir o copiar al instante. " +
                            "Todo ocurre en tu dispositivo.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FeatureChip(Icons.Rounded.AutoAwesome, "OCR local")
                        FeatureChip(Icons.Rounded.OfflineBolt, "7 idiomas")
                        FeatureChip(Icons.Rounded.Lock, "Sin telemetría")
                    }
                }

                1 -> {
                    Text(
                        text = "Cápsula flotante sobre otras apps",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (overlayOk) {
                            "Permiso concedido. La cápsula ya puede aparecer en el borde " +
                                "de la pantalla que elijas."
                        } else {
                            "Activa el permiso de superposición para mostrar la cápsula " +
                                "flotante y el modo captura sobre otras apps."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(
                        text = if (overlayOk) "Permiso concedido" else "Permiso pendiente",
                        ok = overlayOk,
                    )
                    if (!overlayOk) {
                        Button(
                            onClick = onGrantOverlay,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Conceder superposición")
                        }
                    }
                }

                2 -> {
                    Text(
                        text = "Captura y OCR en tu dispositivo",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (accessibilityOk) {
                            "Servicio de accesibilidad activo. SSS solo lo usa cuando tú " +
                                "activas la captura; el OCR se ejecuta localmente con Tesseract."
                        } else {
                            "Activa «Lectura de pantalla de SSS» en Accesibilidad para " +
                                "congelar la pantalla y reconocer el texto."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(
                        text = if (accessibilityOk) "Accesibilidad activa" else "Accesibilidad pendiente",
                        ok = accessibilityOk,
                    )
                    if (!accessibilityOk) {
                        Button(
                            onClick = onGrantAccessibility,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AccessibilityNew,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Abrir Accesibilidad")
                        }
                    }
                }

                3 -> {
                    Text(
                        text = "Actívalo con Inicio o el gesto de asistente",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Elige SSS como app de asistente digital y usa la pulsación " +
                            "larga del botón de inicio o el gesto de asistente. También " +
                            "puedes mantener pulsada la cápsula o el botón Assist.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(
                        text = if (assistantOk) "Asistente digital configurado" else "Paso opcional",
                        ok = assistantOk,
                    )
                    if (!assistantOk) {
                        FilledTonalButton(
                            onClick = onConfigureAssistant,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        ) {
                            Icon(Icons.Rounded.Assistant, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Configurar asistente")
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistHintRow(Icons.Rounded.Home, "Botón de inicio", "Mantén pulsado Inicio con navegación por botones")
                        AssistHintRow(Icons.Rounded.Gesture, "Gesto de asistente", "Desliza desde la esquina inferior con navegación por gestos")
                    }
                }

                else -> {
                    Text(
                        text = "Todo listo para buscar",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "La cápsula aparecerá en el borde que elijas. Mantenla pulsada " +
                            "para congelar la pantalla, toca una palabra o dibuja un lazo " +
                            "sobre texto o una imagen.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChecklistRow(Icons.Rounded.Layers, "Superposición", overlayOk)
                        ChecklistRow(Icons.Rounded.DocumentScanner, "Captura y OCR", accessibilityOk)
                        ChecklistRow(Icons.Rounded.Assistant, "Inicio / gestos (opcional)", assistantOk)
                    }
                    Text(
                        text = "Puedes cambiar todos los ajustes después desde Ajustes, " +
                            "organizados por categorías.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistHintRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
private fun ChecklistRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    done: Boolean,
) {
    val container by animateColorAsState(
        targetValue = if (done) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        label = "check_bg",
    )
    val content by animateColorAsState(
        targetValue = if (done) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "check_fg",
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = container,
        contentColor = content,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.CropFree,
                contentDescription = if (done) "Listo" else "Opcional",
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun StepProgressDots(
    current: Int,
    total: Int,
    reducedMotion: Boolean,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(total) { index ->
            val active = index == current
            val width by animateDpAsState(
                targetValue = if (active) 28.dp else 10.dp,
                animationSpec = if (reducedMotion) {
                    snap()
                } else {
                    MaterialTheme.motionScheme.fastSpatialSpec<Dp>()
                },
                label = "dot_width",
            )
            val color by animateColorAsState(
                targetValue = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                animationSpec = if (reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec<Color>(),
                label = "dot_color",
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = 10.dp)
                    .background(color, RoundedCornerShape(50)),
            )
        }
    }
}

// --------------------------------------------------------------- ilustraciones

@Composable
private fun OnboardingArt(
    step: Int,
    reducedMotion: Boolean,
) {
    val infinite = rememberInfiniteTransition(label = "onboarding_art")
    val floatValue by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "art_float",
    )
    val rotateValue by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "art_rotate",
    )
    val drift = if (reducedMotion) 0f else floatValue
    val rotate = if (reducedMotion) 0f else rotateValue

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(238.dp),
        contentAlignment = Alignment.Center,
    ) {
        when (step) {
            0 -> WelcomeArt(drift, rotate)
            1 -> OverlayArt(drift, rotate)
            2 -> OcrArt(drift, rotate)
            3 -> AssistArt(drift, rotate)
            else -> ReadyArt(drift, rotate)
        }
    }
}

@Composable
private fun WelcomeArt(drift: Float, rotate: Float) {
    val mainShape = MaterialShapes.Cookie9Sided.toShape()
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(172.dp)
                .graphicsLayer {
                    rotationZ = rotate * 0.5f
                    translationY = drift * 5.dp.toPx()
                }
                .background(MaterialTheme.colorScheme.primaryContainer, mainShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(78.dp),
            )
        }
        ShapeIconBadge(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            polygon = MaterialShapes.Sunny,
            badgeSize = 56.dp,
            iconSize = 26.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 16.dp, y = (-6 + drift * 5).dp),
        )
        ShapeIconBadge(
            imageVector = Icons.Rounded.Translate,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            polygon = MaterialShapes.Clover4Leaf,
            badgeSize = 54.dp,
            iconSize = 25.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-18).dp, y = (2 - drift * 4).dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 36.dp, y = (-14).dp)
                .size(width = 46.dp, height = 18.dp)
                .graphicsLayer { rotationZ = -18f }
                .background(MaterialTheme.colorScheme.secondary, RoundedCornerShape(50)),
        )
    }
}

@Composable
private fun OverlayArt(drift: Float, rotate: Float) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(182.dp)
                .graphicsLayer { rotationZ = -rotate * 0.4f }
                .background(
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                    MaterialShapes.SoftBurst.toShape(),
                ),
        )
        Box(
            modifier = Modifier
                .size(width = 148.dp, height = 196.dp)
                .graphicsLayer {
                    rotationZ = rotate * 0.45f
                    translationY = drift * 4.dp.toPx()
                }
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(28.dp),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(50)),
                )
                repeat(3) { index ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(if (index == 1) 0.72f else 1f)
                            .height(9.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                RoundedCornerShape(50),
                            ),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .height(9.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            RoundedCornerShape(50),
                        ),
                )
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 34.dp)
                    .size(54.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 8.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
        ShapeIconBadge(
            imageVector = Icons.Rounded.Layers,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            polygon = MaterialShapes.Cookie4Sided,
            badgeSize = 52.dp,
            iconSize = 25.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 30.dp, y = (10 + drift * 3).dp),
        )
    }
}

@Composable
private fun OcrArt(drift: Float, rotate: Float) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(188.dp)
                .graphicsLayer { rotationZ = rotate * 0.35f }
                .background(
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    MaterialShapes.Sunny.toShape(),
                ),
        )
        Box(
            modifier = Modifier
                .size(width = 152.dp, height = 196.dp)
                .graphicsLayer {
                    rotationZ = rotate * 0.35f
                    translationY = drift * 4.dp.toPx()
                }
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(26.dp),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(9.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50)),
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = "OCR local",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .height(9.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .height(9.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(9.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(50)),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .offset(y = (190 + drift * 45).dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)),
            )
        }
        ShapeIconBadge(
            imageVector = Icons.Rounded.CropFree,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            polygon = MaterialShapes.Cookie9Sided,
            badgeSize = 50.dp,
            iconSize = 25.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-34).dp, y = 12.dp),
        )
        ShapeIconBadge(
            imageVector = Icons.Rounded.DocumentScanner,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            polygon = MaterialShapes.Clover4Leaf,
            badgeSize = 58.dp,
            iconSize = 28.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 36.dp, y = (-10 - drift * 3).dp),
        )
    }
}

@Composable
private fun AssistArt(drift: Float, rotate: Float) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(184.dp)
                .graphicsLayer { rotationZ = rotate * 0.3f }
                .background(
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    MaterialShapes.Cookie9Sided.toShape(),
                ),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistOptionCard(
                icon = Icons.Rounded.Home,
                label = "Inicio",
                container = MaterialTheme.colorScheme.surfaceContainerLowest,
                content = MaterialTheme.colorScheme.primary,
                modifier = Modifier.graphicsLayer { translationY = drift * 4.dp.toPx() },
            )
            AssistOptionCard(
                icon = Icons.Rounded.Gesture,
                label = "Gestos",
                container = MaterialTheme.colorScheme.surfaceContainerLowest,
                content = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.graphicsLayer { translationY = -drift * 4.dp.toPx() },
            )
        }
        ShapeIconBadge(
            imageVector = Icons.Rounded.Assistant,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            polygon = MaterialShapes.Burst,
            badgeSize = 58.dp,
            iconSize = 28.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 2.dp),
        )
    }
}

@Composable
private fun AssistOptionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(108.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(container)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReadyArt(drift: Float, rotate: Float) {
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(176.dp)
                .graphicsLayer {
                    rotationZ = rotate * 0.4f
                    translationY = drift * 4.dp.toPx()
                }
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Burst.toShape()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.TaskAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(76.dp),
            )
        }
        ShapeIconBadge(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            polygon = MaterialShapes.Cookie4Sided,
            badgeSize = 52.dp,
            iconSize = 25.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-46).dp, y = 14.dp),
        )
        ShapeIconBadge(
            imageVector = Icons.Rounded.Translate,
            contentDescription = null,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            polygon = MaterialShapes.Flower,
            badgeSize = 54.dp,
            iconSize = 25.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 38.dp, y = (-12 - drift * 3).dp),
        )
    }
}
