package com.snakescreensearch.overlay.ui

import android.graphics.Rect
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.overlay.SnapshotState
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Modo captura de SSS, inspirado en Circle to Search.
 *
 * - La captura se muestra a pantalla completa y congela la app de fondo.
 * - Se añade solo una viñeta negra suave en los bordes (sin velos blancos).
 * - Tocar una palabra la selecciona (como en un navegador) y muestra una
 *   cápsula flotante independiente con Copiar · Buscar · Traducir.
 * - El resaltado es un relleno ajustado a la palabra, no un cuadro del bloque.
 * - Traducir reemplaza el texto en su sitio sobre la captura.
 * - Cápsula base: (proveedor) (barra de búsqueda) (traducir).
 * - Ajustes arriba a la derecha y X arriba a la izquierda, como botones aparte.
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
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    var query by remember { mutableStateOf("") }

    val selection = snapshot.selection
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    LaunchedEffect(selection) {
        selection?.let { query = it.word }
    }

    val noSelection = {
        Toast.makeText(context, "Toca una palabra para seleccionarla", Toast.LENGTH_SHORT).show()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        val screenW = constraints.maxWidth
        val screenH = constraints.maxHeight

        // 1. Captura congelada a pantalla completa
        val bmp = snapshot.bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Captura de pantalla",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 2. Capa interactiva: viñeta + traducciones en su sitio + resaltado
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val hit = snapshot.selectAt(offset.x, offset.y, 36.dp.toPx())
                        if (!hit) {
                            snapshot.clearSelection()
                            query = ""
                        }
                    }
                },
        ) {
            // Viñeta negra simple alrededor de los bordes
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.58f),
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = max(size.width, size.height) * 0.72f,
                ),
            )

            // Traducciones: reemplazan el texto original en su mismo rectángulo
            snapshot.patches.forEach { patch ->
                val r = patch.rect
                val topLeft = Offset(r.left.toFloat(), r.top.toFloat())
                val patchSize = Size(r.width().toFloat(), r.height().toFloat())
                drawRoundRect(
                    color = Color(patch.background),
                    topLeft = topLeft,
                    size = patchSize,
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
                // Estima un tamaño de letra coherente con el bloque original
                // (evita texto gigante cuando el nodo agrupa varias líneas o padding).
                val textLen = patch.text.length.coerceAtLeast(1)
                val estByArea = sqrt(
                    r.width().toFloat() * r.height().toFloat() / (0.75f * textLen),
                )
                val fontSizePx = min(r.height() * 0.72f, estByArea).coerceIn(10f, 72f)
                val style = TextStyle(
                    color = Color(patch.foreground),
                    fontSize = fontSizePx.toSp(),
                    fontWeight = FontWeight.Medium,
                )
                val maxLines = (r.height() / (fontSizePx * 1.15f)).toInt().coerceAtLeast(1)
                clipRect(
                    left = r.left.toFloat(),
                    top = r.top.toFloat(),
                    right = r.right.toFloat(),
                    bottom = r.bottom.toFloat(),
                ) {
                    drawText(
                        textMeasurer = textMeasurer,
                        text = patch.text,
                        topLeft = Offset(r.left.toFloat() + 4.dp.toPx(), r.top.toFloat()),
                        style = style,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = maxLines,
                        size = Size(
                            (r.width() - 8.dp.toPx()).coerceAtLeast(1f),
                            r.height().toFloat(),
                        ),
                    )
                }
            }

            // Resaltado de la palabra seleccionada: relleno ajustado, sin contorno
            snapshot.selection?.let { sel ->
                val r = sel.rect
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                    size = Size(r.width().toFloat(), r.height().toFloat()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
        }

        // 3. X (esquina superior izquierda) y Ajustes (esquina superior derecha)
        CornerButton(
            icon = Icons.Rounded.Close,
            description = "Cerrar",
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 40.dp),
        )
        CornerButton(
            icon = Icons.Rounded.Settings,
            description = "Ajustes de SSS",
            onClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 12.dp, top = 40.dp),
        )

        // 4. Cápsula flotante de selección (independiente de la cápsula base)
        selection?.let { sel ->
            SelectionToolbar(
                rectPx = sel.rect,
                screenW = screenW,
                screenH = screenH,
                onCopy = { onCopy(sel.word) },
                onSearch = { onSearch(sel.word) },
                onTranslate = {
                    snapshot.translateSelection(onTranslate)
                    snapshot.clearSelection()
                    query = ""
                },
            )
        }

        // 5. Cápsula base: (proveedor) (barra de búsqueda) (traducir)
        val capsuleAlign = when (position) {
            CapsulePosition.RIGHT -> Alignment.CenterEnd
            CapsulePosition.LEFT -> Alignment.CenterStart
            CapsulePosition.TOP -> Alignment.TopCenter
            CapsulePosition.BOTTOM -> Alignment.BottomCenter
        }
        val imeBottomPx = WindowInsets.ime.getBottom(density)
        val imeBottomDp = with(density) { imeBottomPx.toDp() }
        val capsulePadding = when (position) {
            CapsulePosition.RIGHT -> PaddingValues(end = 8.dp)
            CapsulePosition.LEFT -> PaddingValues(start = 8.dp)
            CapsulePosition.TOP -> PaddingValues(top = 64.dp)
            CapsulePosition.BOTTOM -> PaddingValues(bottom = 32.dp + imeBottomDp)
        }
        BaseSearchCapsule(
            query = query,
            onQueryChange = { query = it },
            onSubmit = {
                val q = query.trim().ifBlank { snapshot.selectedText }.trim()
                if (q.isEmpty()) {
                    Toast.makeText(context, "Escribe o selecciona algo para buscar", Toast.LENGTH_SHORT).show()
                } else {
                    onSearch(q)
                }
            },
            onTranslate = {
                if (snapshot.selection != null) {
                    snapshot.translateSelection(onTranslate)
                    snapshot.clearSelection()
                    query = ""
                } else {
                    snapshot.translateAll(onTranslate)
                }
            },
            modifier = Modifier
                .align(capsuleAlign)
                .padding(capsulePadding)
                .width(300.dp),
        )
    }
}

@Composable
private fun CornerButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.5f),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Cápsula pequeña tipo navegador junto a la palabra seleccionada. */
@Composable
private fun SelectionToolbar(
    rectPx: Rect,
    screenW: Int,
    screenH: Int,
    onCopy: () -> Unit,
    onSearch: () -> Unit,
    onTranslate: () -> Unit,
) {
    val density = LocalDensity.current
    val toolbarW = 132.dp
    val toolbarH = 44.dp
    val tw = with(density) { toolbarW.roundToPx() }
    val th = with(density) { toolbarH.roundToPx() }
    val gap = with(density) { 10.dp.roundToPx() }
    val x = (rectPx.left - tw / 2).coerceIn(0, (screenW - tw).coerceAtLeast(0))
    val above = rectPx.top - th - gap
    val y = if (above >= 0) above else (rectPx.bottom + gap).coerceAtMost((screenH - th).coerceAtLeast(0))

    Surface(
        modifier = Modifier
            .offset { IntOffset(x, y) }
            .width(toolbarW)
            .height(toolbarH),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ToolbarButton(Icons.Rounded.ContentCopy, "Copiar", onCopy)
            ToolbarButton(Icons.Rounded.Search, "Buscar", onSearch)
            ToolbarButton(Icons.Rounded.Translate, "Traducir", onTranslate)
        }
    }
}

@Composable
private fun ToolbarButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Cápsula base: proveedor + barra de búsqueda + traducir. */
@Composable
private fun BaseSearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onTranslate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Proveedor (DuckDuckGo)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "D",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            // Barra de búsqueda
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Buscar en DuckDuckGo",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        inner()
                    }
                },
            )

            // Traducir
            IconButton(onClick = onTranslate, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = "Traducir",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
