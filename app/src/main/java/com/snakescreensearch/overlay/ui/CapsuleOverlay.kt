package com.snakescreensearch.overlay.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.snakescreensearch.overlay.CapsuleState
import com.snakescreensearch.ui.LocalAppStrings
import com.snakescreensearch.ui.theme.rememberReducedMotion
import kotlinx.coroutines.launch

/**
 * Burbuja flotante de SSS.
 *
 * Mantener pulsado durante [CapsuleState.holdTimeMs] (con indicador expresivo)
 * invoca [onActivate], que congela la pantalla y abre el modo captura.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleBubble(
    state: CapsuleState,
    onActivate: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val progress = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }

    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        modifier = Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(4.dp)
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pointerInput(state.holdTimeMs, reducedMotion) {
                    detectTapGestures(
                        onPress = {
                            scope.launch {
                                scale.animateTo(
                                    targetValue = 0.9f,
                                    animationSpec = if (reducedMotion) snap() else fastSpatial,
                                )
                            }
                            val job = scope.launch {
                                progress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = state.holdTimeMs,
                                        easing = LinearEasing,
                                    ),
                                )
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                progress.snapTo(0f)
                                if (!reducedMotion) {
                                    scale.animateTo(1.06f, fastSpatial)
                                    scale.animateTo(1f, fastSpatial)
                                } else {
                                    scale.snapTo(1f)
                                }
                                onActivate()
                            }
                            tryAwaitRelease()
                            if (job.isActive) {
                                job.cancel()
                                scope.launch {
                                    progress.animateTo(0f, if (reducedMotion) snap() else tween(150))
                                }
                                scope.launch {
                                    if (!reducedMotion) {
                                        scale.animateTo(1.06f, fastSpatial)
                                        scale.animateTo(1f, fastSpatial)
                                    } else {
                                        scale.snapTo(1f)
                                    }
                                }
                            }
                        },
                    )
                },
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = LocalAppStrings.current.translate("SSS: mantener pulsado para abrir"),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
            )
            if (progress.value > 0f) {
                LoadingIndicator(
                    progress = { progress.value },
                    modifier = Modifier.matchParentSize(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingCapsule(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.padding(4.dp).size(52.dp),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator(
                modifier = Modifier.size(30.dp),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
