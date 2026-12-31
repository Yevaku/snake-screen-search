package com.snakescreensearch.overlay.ui

import android.graphics.Rect
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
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
import com.snakescreensearch.overlay.SnapshotState
import com.snakescreensearch.ui.theme.rememberReducedMotion
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Modo captura de SSS, inspirado en Circle to Search.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    val reducedMotion = rememberReducedMotion()
    var query by remember { mutableStateOf("") }

    val visibilityState = remember { MutableTransitionState(false) }
    var pendingExitAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(Unit) {
        visibilityState.targetState = true
    }
    LaunchedEffect(visibilityState.isIdle, visibilityState.currentState, pendingExitAction) {
        if (visibilityState.isIdle && !visibilityState.currentState) {
            pendingExitAction?.invoke()
            pendingExitAction = null
        }
    }

    fun requestExit(action: () -> Unit) {
        if (reducedMotion) {
            action()
        } else {
            pendingExitAction = action
            visibilityState.targetState = false
        }
    }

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

    val defaultEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val defaultSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val defaultSpatialInt = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = if (reducedMotion) {
            EnterTransition.None
        } else {
            fadeIn(defaultEffects) + scaleIn(defaultSpatial, initialScale = 0.94f)
        },
        exit = if (reducedMotion) {
            ExitTransition.None
        } else {
            fadeOut(defaultEffects) + scaleOut(defaultSpatial, targetScale = 0.94f)
        },
    ) {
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
                onClick = { requestExit(onClose) },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 40.dp),
            )
            CornerButton(
                icon = Icons.Rounded.Settings,
                description = "Ajustes de SSS",
                onClick = { requestExit(onOpenSettings) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp, top = 40.dp),
            )

            // 4. Cápsula flotante de selección (texto o imagen) con HorizontalFloatingToolbar
            val activeBounds = selection?.bounds ?: imageSelection?.rect
            val toolbarWidthDp = when {
                selection != null -> 156
                imageSelection != null && imageSelection.ocrText.isNotBlank() -> 156
                else -> 112
            }
            AnimatedVisibility(
                visible = activeBounds != null,
                enter = if (reducedMotion) {
                    EnterTransition.None
                } else {
                    scaleIn(fastSpatial, initialScale = 0.85f) + fadeIn(fastEffects)
                },
                exit = if (reducedMotion) {
                    ExitTransition.None
                } else {
                    scaleOut(fastSpatial, targetScale = 0.85f) + fadeOut(fastEffects)
                },
            ) {
                if (activeBounds != null) {
                    FloatingSelectionToolbar(
                        rectPx = activeBounds,
                        screenW = screenW,
                        screenH = screenH,
                        widthDp = toolbarWidthDp,
                    ) {
                        if (selection != null) {
                            ToolbarButton(Icons.Rounded.ContentCopy, "Copiar") {
                                onCopy(selection.text)
                            }
                            ToolbarButton(Icons.Rounded.Search, "Buscar") {
                                onSearch(selection.text)
                            }
                            ToolbarButton(Icons.Rounded.Translate, "Traducir") {
                                snapshot.translateSelection(onTranslate)
                                snapshot.clearSelection()
                                query = ""
                            }
                        } else if (imageSelection != null) {
                            if (imageSelection.ocrText.isNotBlank()) {
                                ToolbarButton(Icons.Rounded.ContentCopy, "Copiar texto de la zona") {
                                    onCopy(imageSelection.ocrText)
                                }
                            }
                            ToolbarButton(Icons.Rounded.Search, "Buscar imagen") {
                                if (imageSelection.ocrText.isBlank()) {
                                    Toast.makeText(
                                        context,
                                        "No se detectó texto en la zona; comparte el recorte para buscar por imagen",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                } else {
                                    onSearchImage(imageSelection.ocrText)
                                }
                            }
                            ToolbarButton(Icons.Rounded.Share, "Compartir recorte", onShareImage)
                        }
                    }
                }
            }

            // 5. Cápsula base: (proveedor) (barra de búsqueda) (traducir) con slideIn desde CapsulePosition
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
            val capsuleEnter = if (reducedMotion) {
                EnterTransition.None
            } else {
                fadeIn(defaultEffects) + when (position) {
                    CapsulePosition.RIGHT -> slideInHorizontally(defaultSpatialInt) { it }
                    CapsulePosition.LEFT -> slideInHorizontally(defaultSpatialInt) { -it }
                    CapsulePosition.TOP -> slideInVertically(defaultSpatialInt) { -it }
                    CapsulePosition.BOTTOM -> slideInVertically(defaultSpatialInt) { it }
                }
            }
            val capsuleExit = if (reducedMotion) {
                ExitTransition.None
            } else {
                fadeOut(defaultEffects) + when (position) {
                    CapsulePosition.RIGHT -> slideOutHorizontally(defaultSpatialInt) { it }
                    CapsulePosition.LEFT -> slideOutHorizontally(defaultSpatialInt) { -it }
                    CapsulePosition.TOP -> slideOutVertically(defaultSpatialInt) { -it }
                    CapsulePosition.BOTTOM -> slideOutVertically(defaultSpatialInt) { it }
                }
            }
            AnimatedVisibility(
                visible = visibilityState.targetState,
                enter = capsuleEnter,
                exit = capsuleExit,
                modifier = Modifier
                    .align(capsuleAlign)
                    .padding(capsulePadding),
            ) {
                BaseSearchCapsule(
                    query = query,
                    onQueryChange = { query = it },
                    ocrRunning = snapshot.ocrRunning,
                    reducedMotion = reducedMotion,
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
                    modifier = Modifier.width(300.dp),
                )
            }
        }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingSelectionToolbar(
    rectPx: Rect,
    screenW: Int,
    screenH: Int,
    widthDp: Int,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val toolbarW = widthDp.dp
    val toolbarH = 56.dp
    val tw = with(density) { toolbarW.roundToPx() }
    val th = with(density) { toolbarH.roundToPx() }
    val gap = with(density) { 10.dp.roundToPx() }
    val x = (rectPx.left - tw / 2).coerceIn(0, (screenW - tw).coerceAtLeast(0))
    val above = rectPx.top - th - gap
    val y = if (above >= 0) above else (rectPx.bottom + gap).coerceAtMost((screenH - th).coerceAtLeast(0))

    HorizontalFloatingToolbar(
        expanded = true,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        modifier = Modifier.offset { IntOffset(x, y) },
    ) {
        content()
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
            modifier = Modifier.size(20.dp),
        )
    }
}

/** Cápsula base: proveedor + barra de búsqueda + traducir. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BaseSearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    ocrRunning: Boolean,
    reducedMotion: Boolean,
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
                    if (reducedMotion) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = "Detectando texto",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        LoadingIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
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
