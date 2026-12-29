package com.snakescreensearch.overlay.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.snakescreensearch.overlay.CapsuleState
import kotlinx.coroutines.launch

/**
 * Burbuja flotante de SSS.
 *
 * Mantener pulsado durante [CapsuleState.holdTimeMs] (con anillo de progreso)
 * invoca [onActivate], que congela la pantalla y abre el modo captura.
 */
@Composable
fun CapsuleBubble(
    state: CapsuleState,
    onActivate: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }

    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(4.dp)
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .pointerInput(state.holdTimeMs) {
                    detectTapGestures(
                        onPress = {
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
                                onActivate()
                            }
                            tryAwaitRelease()
                            if (job.isActive) {
                                job.cancel()
                                scope.launch { progress.animateTo(0f, tween(150)) }
                            }
                        },
                    )
                },
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "SSS: mantener pulsado para abrir",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(26.dp),
            )
            if (progress.value > 0f) {
                CircularProgressIndicator(
                    progress = { progress.value },
                    modifier = Modifier.matchParentSize(),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.Transparent,
                )
            }
        }
    }
}
