package com.snakescreensearch.overlay.ui

import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.snakescreensearch.overlay.CapsuleState
import kotlinx.coroutines.launch

/**
 * Cápsula flotante de SSS.
 *
 * - Colapsada: burbuja en el borde. Mantener pulsado (tiempo configurable) la expande.
 * - Expandida: [X] [Traducir] [Buscar] [Copiar] [Ajustes], en vertical u horizontal
 *   según la posición configurada.
 */
@Composable
fun CapsuleOverlay(
    state: CapsuleState,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val notYet = { label: String ->
        Toast.makeText(context, "«$label» llegará en la fase 2", Toast.LENGTH_SHORT).show()
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        if (state.expanded) {
            ExpandedCapsule(
                vertical = state.position.isVertical,
                onClose = onClose,
                onTranslate = { notYet("Traducir") },
                onSearch = { notYet("Buscar") },
                onCopy = { notYet("Copiar") },
                onSettings = onOpenSettings,
            )
        } else {
            CollapsedCapsule(state)
        }
    }
}

@Composable
private fun CollapsedCapsule(state: CapsuleState) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val progress = remember { Animatable(0f) }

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
                            state.expanded = true
                            progress.snapTo(0f)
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

@Composable
private fun ExpandedCapsule(
    vertical: Boolean,
    onClose: () -> Unit,
    onTranslate: () -> Unit,
    onSearch: () -> Unit,
    onCopy: () -> Unit,
    onSettings: () -> Unit,
) {
    if (vertical) {
        Column(
            modifier = Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CapsuleIcon(Icons.Rounded.Close, "Cerrar", onClose)
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 10.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            CapsuleIcon(Icons.Rounded.Translate, "Traducir", onTranslate)
            CapsuleIcon(Icons.Rounded.Search, "Buscar", onSearch)
            CapsuleIcon(Icons.Rounded.ContentCopy, "Copiar", onCopy)
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 10.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            CapsuleIcon(Icons.Rounded.Settings, "Ajustes de SSS", onSettings)
        }
    } else {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CapsuleIcon(Icons.Rounded.Close, "Cerrar", onClose)
            VerticalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            CapsuleIcon(Icons.Rounded.Translate, "Traducir", onTranslate)
            CapsuleIcon(Icons.Rounded.Search, "Buscar", onSearch)
            CapsuleIcon(Icons.Rounded.ContentCopy, "Copiar", onCopy)
            VerticalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            CapsuleIcon(Icons.Rounded.Settings, "Ajustes de SSS", onSettings)
        }
    }
}

@Composable
private fun CapsuleIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(22.dp),
        )
    }
}
