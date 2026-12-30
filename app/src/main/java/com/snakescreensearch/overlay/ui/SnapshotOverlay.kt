package com.snakescreensearch.overlay.ui

import android.graphics.Rect
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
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
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.snakescreensearch.overlay.ImageSelection
import com.snakescreensearch.overlay.SnapshotState
import com.snakescreensearch.overlay.TextSelection
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Modo captura de SSS, inspirado en Circle to Search.
 *
 * - La captura se muestra a pantalla completa con una viñeta negra simple.
 * - El OCR local detecta palabras con su rectángulo exacto.
 * - Tocar una palabra la selecciona; dibujar un lazo alrededor de texto selecciona
 *   esas palabras; dibujar un lazo sobre una imagen crea un recorte para buscarlo
 *   o compartirlo.
 * - Cápsula flotante independiente junto a la selección (Copiar · Buscar · Traducir
 *   o Buscar imagen · Compartir).
 * - Cápsula base: (proveedor) (barra de búsqueda) (traducir).
 * - Ajustes arriba a la derecha y X arriba a la izquierda.
 */
@Composable
fun SnapshotOverlay(
    snapshot: SnapshotState,
    position: CapsulePosition,
    onClose: () -> Unit,
    onCopy: (String) -> Unit,
    onTranslate: (String) -> String,
    onSearch: (String) -> Unit,
    onSearchImage: (String) -> Unit,
    onShareImage: () -> Unit,
    onCycleProvider: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    var query by remember { mutableStateOf("") }

    val selection = snapshot.selection
    val imageSelection = snapshot.imageSelection
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    val lassoColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
    val lassoFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)

    LaunchedEffect(selection) {
        selection?.let { query = it.text }
    }
    LaunchedEffect(imageSelection) {
        imageSelection?.let { query = it.ocrText }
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

        // 2. Capa interactiva: viñeta + traducciones + lazo + resaltado
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val start = down.position
                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val pos = change.position
                            if (!dragging && (pos - start).getDistance() > slop) {
                                dragging = true
                                snapshot.beginLasso(start)
                                snapshot.addLassoPoint(pos)
                                change.consume()
                            } else if (dragging) {
                                snapshot.addLassoPoint(pos)
                                change.consume()
                            }
                        }
                        if (dragging) {
                            snapshot.finishLasso()
                            snapshot.selection?.let { query = it.text }
                            snapshot.imageSelection?.let { query = it.ocrText }
                        } else {
                            val hit = snapshot.selectAt(start.x, start.y, 28.dp.toPx())
                            if (hit) {
                                snapshot.selection?.let { query = it.text }
                            } else {
                                snapshot.clearAllSelections()
                                query = ""
                            }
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
                val padH = 2.dp.toPx()
                val padV = ((r.height() - fontSizePx * 1.2f) / 2f).coerceAtLeast(0f)
                clipRect(
                    left = r.left.toFloat(),
                    top = r.top.toFloat(),
                    right = r.right.toFloat(),
                    bottom = r.bottom.toFloat(),
                ) {
                    drawText(
                        textMeasurer = textMeasurer,
                        text = patch.text,
                        topLeft = Offset(r.left.toFloat() + padH, r.top.toFloat() + padV),
                        style = style,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = maxLines,
                        size = Size(
                            (r.width() - padH * 2).coerceAtLeast(1f),
                            r.height().toFloat(),
                        ),
                    )
                }
            }

            // Lazo de selección de imagen ya consolidado
            snapshot.imageSelection?.let { img ->
                val path = buildPath(img.path)
                drawPath(path = path, color = lassoFill)
                drawPath(
                    path = path,
                    color = lassoColor,
                    style = Stroke(
                        width = 9.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                drawPath(
                    path = path,
                    color = Color.White,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            // Lazo mientras se está dibujando (estela)
            if (snapshot.lasso.size >= 2) {
                val path = buildPath(snapshot.lasso)
                drawPath(
                    path = path,
                    color = lassoColor,
                    style = Stroke(
                        width = 9.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                drawPath(
                    path = path,
                    color = Color.White,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            // Resaltado de las palabras seleccionadas: relleno ajustado, sin contorno
            snapshot.selection?.let { sel ->
                sel.rects.forEach { r ->
                    drawRoundRect(
                        color = highlightColor,
                        topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                        size = Size(r.width().toFloat(), r.height().toFloat()),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                }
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

        // 4. Cápsula flotante de selección de texto (independiente de la base)
        selection?.let { sel ->
            SelectionToolbar(
                rectPx = sel.bounds,
                screenW = screenW,
                screenH = screenH,
                onCopy = { onCopy(sel.text) },
                onSearch = { onSearch(sel.text) },
                onTranslate = {
                    snapshot.translateSelection(onTranslate)
                    snapshot.clearSelection()
                    query = ""
                },
            )
        }

        // 4b. Cápsula flotante de selección de imagen (lazo)
        imageSelection?.let { img ->
            ImageToolbar(
                rectPx = img.rect,
                screenW = screenW,
                screenH = screenH,
                hasText = img.ocrText.isNotBlank(),
                onCopyText = { onCopy(img.ocrText) },
                onSearch = {
                    if (img.ocrText.isBlank()) {
                        Toast.makeText(
                            context,
                            "No se detectó texto en la zona; comparte el recorte para buscar por imagen",
                            Toast.LENGTH_LONG,
                        ).show()
                    } else {
                        onSearchImage(img.ocrText)
                    }
                },
                onShare = onShareImage,
            )
        }

        // 5. Cápsula base: (proveedor) (barra de búsqueda) (traducir)
        val capsuleAlign = when (position) {
            CapsulePosition.RIGHT -> Alignment.CenterEnd
            CapsulePosition.LEFT -> Alignment.CenterStart
            CapsulePosition.TOP -> Alignment.TopCenter
            CapsulePosition.BOTTOM -> Alignment.BottomCenter
        }
        val imeBottomDp = with(density) {
            WindowInsets.ime.getBottom(density).toDp()
        }
        val capsulePadding = when (position) {
            CapsulePosition.RIGHT -> PaddingValues(end = 8.dp)
            CapsulePosition.LEFT -> PaddingValues(start = 8.dp)
            CapsulePosition.TOP -> PaddingValues(top = 64.dp)
            CapsulePosition.BOTTOM -> PaddingValues(bottom = 32.dp + imeBottomDp)
        }
        BaseSearchCapsule(
            query = query,
            onQueryChange = { query = it },
            ocrRunning = snapshot.ocrRunning,
            providerBadge = snapshot.provider.badge,
            providerLabel = snapshot.provider.label,
            onProviderClick = onCycleProvider,
            onSubmit = {
                val q = query.trim().ifBlank { snapshot.selection?.text.orEmpty() }.trim()
                if (q.isEmpty()) {
                    Toast.makeText(context, "Escribe o selecciona algo para buscar", Toast.LENGTH_SHORT).show()
                } else {
                    onSearch(q)
                }
            },
            onTranslate = {
                val sel = snapshot.selection
                if (sel != null) {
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

private fun buildPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) {
        path.lineTo(points[i].x, points[i].y)
    }
    return path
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

/** Cápsula pequeña tipo navegador junto a las palabras seleccionadas. */
@Composable
private fun SelectionToolbar(
    rectPx: Rect,
    screenW: Int,
    screenH: Int,
    onCopy: () -> Unit,
    onSearch: () -> Unit,
    onTranslate: () -> Unit,
) {
    FloatingToolbar(rectPx, screenW, screenH, widthDp = 132) {
        ToolbarButton(Icons.Rounded.ContentCopy, "Copiar", onCopy)
        ToolbarButton(Icons.Rounded.Search, "Buscar", onSearch)
        ToolbarButton(Icons.Rounded.Translate, "Traducir", onTranslate)
    }
}

/** Cápsula pequeña junto al recorte de imagen (lazo). */
@Composable
private fun ImageToolbar(
    rectPx: Rect,
    screenW: Int,
    screenH: Int,
    hasText: Boolean,
    onCopyText: () -> Unit,
    onSearch: () -> Unit,
    onShare: () -> Unit,
) {
    FloatingToolbar(rectPx, screenW, screenH, widthDp = if (hasText) 132 else 88) {
        if (hasText) {
            ToolbarButton(Icons.Rounded.ContentCopy, "Copiar texto de la zona", onCopyText)
        }
        ToolbarButton(Icons.Rounded.Search, "Buscar imagen", onSearch)
        ToolbarButton(Icons.Rounded.Share, "Compartir recorte", onShare)
    }
}

@Composable
private fun FloatingToolbar(
    rectPx: Rect,
    screenW: Int,
    screenH: Int,
    widthDp: Int,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val toolbarW = widthDp.dp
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
            content()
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
    ocrRunning: Boolean,
    providerBadge: String,
    providerLabel: String,
    onProviderClick: () -> Unit,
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
            // Proveedor (tocar para cambiar) o indicador de OCR en curso
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onProviderClick),
                contentAlignment = Alignment.Center,
            ) {
                if (ocrRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    Text(
                        text = providerBadge,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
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
                                text = if (ocrRunning) "Detectando texto…" else "Buscar en $providerLabel",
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
