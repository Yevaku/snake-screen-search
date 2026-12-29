package com.snakescreensearch.overlay.ui

import android.graphics.Rect
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.overlay.SnapshotState

/**
 * Modo captura de SSS: muestra la pantalla congelada al momento de activar.
 *
 * - El usuario NO controla la app de fondo: esta ventana a pantalla completa
 *   recibe todos los toques.
 * - No se resalta nada automáticamente.
 * - Al arrastrar el dedo se selecciona un área; SOLO entonces los bloques de
 *   texto seleccionados se destacan con un relleno (no con contorno).
 * - El panel (X · Traducir · Buscar · Copiar · Ajustes) está anclado en la
 *   posición configurada de la cápsula.
 */
@Composable
fun SnapshotOverlay(
    snapshot: SnapshotState,
    position: CapsulePosition,
    onClose: () -> Unit,
    onCopy: (String) -> Unit,
    onTranslate: (String) -> String,
    onSearch: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
    val selectionFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    val selectionStroke = MaterialTheme.colorScheme.primary
    var translated by remember { mutableStateOf<String?>(null) }

    val noSelection = {
        Toast.makeText(context, "Arrastra el dedo para seleccionar texto", Toast.LENGTH_SHORT).show()
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Imagen congelada de la pantalla
        val bmp = snapshot.bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Captura de pantalla",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Respaldo sin captura (p. ej. sin permiso de captura): velo oscuro
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        }

        // Capa de selección + destacado
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    var start = Offset.Zero
                    detectDragGestures(
                        onDragStart = { offset ->
                            start = offset
                            translated = null
                            snapshot.clearSelection()
                            snapshot.updateSelection(
                                Rect(offset.x.toInt(), offset.y.toInt(), offset.x.toInt(), offset.y.toInt()),
                            )
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val p = change.position
                            snapshot.updateSelection(
                                Rect(
                                    minOf(start.x, p.x).toInt(),
                                    minOf(start.y, p.y).toInt(),
                                    maxOf(start.x, p.x).toInt(),
                                    maxOf(start.y, p.y).toInt(),
                                ),
                            )
                        },
                        onDragEnd = { snapshot.commitSelection() },
                        onDragCancel = { snapshot.clearSelection() },
                    )
                },
        ) {
            // Destacado (relleno, sin contorno) de los bloques de texto seleccionados
            snapshot.selectedNodes.forEach { node ->
                val b = node.bounds
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(b.left.toFloat(), b.top.toFloat()),
                    size = Size(b.width().toFloat(), b.height().toFloat()),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )
            }
            // Indicador del área que se está arrastrando
            snapshot.selection?.let { r ->
                val topLeft = Offset(r.left.toFloat(), r.top.toFloat())
                val size = Size(r.width().toFloat(), r.height().toFloat())
                drawRect(color = selectionFill, topLeft = topLeft, size = size)
                drawRect(color = selectionStroke, topLeft = topLeft, size = size, style = Stroke(width = 2.dp.toPx()))
            }
        }

        // Ayuda cuando aún no hay selección
        if (snapshot.selectedText.isEmpty() && translated == null) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 56.dp),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
            ) {
                Text(
                    text = "Arrastra para seleccionar texto",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // Resultado de la traducción local
        translated?.let { text ->
            Surface(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Traducción", style = MaterialTheme.typography.titleMedium)
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "Traducción local · sin conexión",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Panel anclado a la posición configurada
        val alignment = when (position) {
            CapsulePosition.RIGHT -> Alignment.CenterEnd
            CapsulePosition.LEFT -> Alignment.CenterStart
            CapsulePosition.TOP -> Alignment.TopCenter
            CapsulePosition.BOTTOM -> Alignment.BottomCenter
        }
        val verticalPadding =
            if (position == CapsulePosition.TOP || position == CapsulePosition.BOTTOM) 44.dp else 12.dp

        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = verticalPadding),
            contentAlignment = alignment,
        ) {
            SnapshotPanel(
                vertical = position.isVertical,
                onClose = onClose,
                onTranslate = {
                    val text = snapshot.selectedText
                    if (text.isEmpty()) noSelection() else translated = onTranslate(text)
                },
                onSearch = {
                    val text = snapshot.selectedText
                    if (text.isEmpty()) noSelection() else onSearch(text)
                },
                onCopy = {
                    val text = snapshot.selectedText
                    if (text.isEmpty()) noSelection() else onCopy(text)
                },
                onSettings = onOpenSettings,
            )
        }
    }
}

@Composable
private fun SnapshotPanel(
    vertical: Boolean,
    onClose: () -> Unit,
    onTranslate: () -> Unit,
    onSearch: () -> Unit,
    onCopy: () -> Unit,
    onSettings: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        if (vertical) {
            Column(
                modifier = Modifier.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PanelButton(Icons.Rounded.Close, "Cerrar", onClose)
                HorizontalDivider(
                    modifier = Modifier.width(24.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                PanelButton(Icons.Rounded.Translate, "Traducir", onTranslate)
                PanelButton(Icons.Rounded.Search, "Buscar", onSearch)
                PanelButton(Icons.Rounded.ContentCopy, "Copiar", onCopy)
                HorizontalDivider(
                    modifier = Modifier.width(24.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                PanelButton(Icons.Rounded.Settings, "Ajustes de SSS", onSettings)
            }
        } else {
            Row(
                modifier = Modifier.padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PanelButton(Icons.Rounded.Close, "Cerrar", onClose)
                VerticalDivider(
                    modifier = Modifier.height(24.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                PanelButton(Icons.Rounded.Translate, "Traducir", onTranslate)
                PanelButton(Icons.Rounded.Search, "Buscar", onSearch)
                PanelButton(Icons.Rounded.ContentCopy, "Copiar", onCopy)
                VerticalDivider(
                    modifier = Modifier.height(24.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                PanelButton(Icons.Rounded.Settings, "Ajustes de SSS", onSettings)
            }
        }
    }
}

@Composable
private fun PanelButton(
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
