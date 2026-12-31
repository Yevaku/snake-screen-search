package com.snakescreensearch.overlay.ui

import android.graphics.Rect
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.overlay.SnapshotState
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.ImageResultItem
import com.snakescreensearch.search.SearchClient
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.search.SearchResultItem
import com.snakescreensearch.translation.TranslationTarget
import com.snakescreensearch.ui.theme.rememberReducedMotion
import kotlinx.coroutines.CancellationException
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
    onOpenTextSearch: (String) -> Unit,
    onOpenImageSearch: (String) -> Unit,
    onOpenResultUrl: (String) -> Unit,
    onRecordHistory: (String, String) -> Unit,
    onShareImage: () -> Unit,
    onCycleProvider: () -> Unit,
    onOcrLanguageChange: (OcrLanguage) -> Unit,
    onTranslationTargetChange: (TranslationTarget) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val textMeasurer = rememberTextMeasurer()
    val reducedMotion = rememberReducedMotion()
    var query by remember { mutableStateOf("") }

    // Búsqueda en la cápsula expandida: la red solo se consulta al pulsar Buscar.
    var activeRequest by remember { mutableStateOf<SearchRequest?>(null) }
    var searchNonce by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<SearchResultsUi?>(null) }
    var resultsVisible by remember { mutableStateOf(false) }
    var panelHeightPx by remember { mutableIntStateOf(0) }

    fun hideResults() {
        activeRequest = null
        resultsVisible = false
    }

    fun startSearch(request: SearchRequest) {
        val clean = request.query.trim()
        if (clean.isEmpty()) return
        val normalized = when (request) {
            is SearchRequest.Text -> request.copy(query = clean)
            is SearchRequest.Image -> request.copy(query = clean)
        }
        val historyType = when (normalized) {
            is SearchRequest.Text -> normalized.provider.label
            is SearchRequest.Image -> "Imágenes · ${normalized.provider.label}"
        }
        onRecordHistory(historyType, clean)
        activeRequest = normalized
        searchNonce += 1
        results = SearchResultsUi(normalized, loading = true)
        resultsVisible = true
    }

    LaunchedEffect(activeRequest, searchNonce) {
        val req = activeRequest ?: return@LaunchedEffect
        val ui = try {
            when (req) {
                is SearchRequest.Text -> SearchResultsUi(
                    request = req,
                    loading = false,
                    textResults = SearchClient.searchText(req.provider, req.query),
                )
                is SearchRequest.Image -> SearchResultsUi(
                    request = req,
                    loading = false,
                    imageResults = SearchClient.searchImages(req.provider, req.query),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SearchResultsUi(
                request = req,
                loading = false,
                error = "No se pudieron cargar los resultados. Comprueba tu conexión.",
            )
        }
        if (activeRequest == req) results = ui
    }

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
                            hideResults()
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
                                val q = selection.text.trim()
                                query = q
                                focusManager.clearFocus()
                                startSearch(SearchRequest.Text(q, snapshot.provider))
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
                                    val q = imageSelection.ocrText.trim()
                                    query = q
                                    focusManager.clearFocus()
                                    startSearch(SearchRequest.Image(q, snapshot.imageProvider))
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
                    onProviderClick = {
                        val next = snapshot.provider.next()
                        onCycleProvider()
                        val current = activeRequest
                        if (resultsVisible && current is SearchRequest.Text) {
                            startSearch(SearchRequest.Text(current.query, next))
                        }
                    },
                    ocrLanguage = snapshot.ocrLanguage,
                    translationTarget = snapshot.translationTarget,
                    onOcrLanguageChange = onOcrLanguageChange,
                    onTranslationTargetChange = onTranslationTargetChange,
                    onSubmit = {
                        val q = query.trim().ifBlank { snapshot.selection?.text.orEmpty() }.trim()
                        if (q.isEmpty()) {
                            Toast.makeText(context, "Escribe o selecciona algo para buscar", Toast.LENGTH_SHORT).show()
                        } else {
                            query = q
                            focusManager.clearFocus()
                            startSearch(SearchRequest.Text(q, snapshot.provider))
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

            // 6. Cápsula expandida con resultados (crece hacia arriba o hacia abajo)
            val currentResults = results
            val panelEnter = if (reducedMotion) {
                EnterTransition.None
            } else {
                expandVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    expandFrom = if (position == CapsulePosition.TOP) Alignment.Top else Alignment.Bottom,
                ) + fadeIn(defaultEffects)
            }
            val panelExit = if (reducedMotion) {
                ExitTransition.None
            } else {
                shrinkVertically(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    shrinkTowards = if (position == CapsulePosition.TOP) Alignment.Top else Alignment.Bottom,
                ) + fadeOut(defaultEffects)
            }
            val panelAlign = when (position) {
                CapsulePosition.TOP -> Alignment.TopCenter
                CapsulePosition.BOTTOM -> Alignment.BottomCenter
                CapsulePosition.RIGHT -> Alignment.CenterEnd
                CapsulePosition.LEFT -> Alignment.CenterStart
            }
            val panelPadding = when (position) {
                CapsulePosition.TOP -> PaddingValues(top = 64.dp + 52.dp + 8.dp)
                CapsulePosition.BOTTOM -> PaddingValues(bottom = 32.dp + imeBottomDp + 52.dp + 8.dp)
                CapsulePosition.RIGHT -> PaddingValues(end = 8.dp)
                CapsulePosition.LEFT -> PaddingValues(start = 8.dp)
            }
            val sideOffsetPx = with(density) { (26.dp + 8.dp).roundToPx() }
            AnimatedVisibility(
                visible = resultsVisible && currentResults != null,
                enter = panelEnter,
                exit = panelExit,
                modifier = Modifier
                    .align(panelAlign)
                    .padding(panelPadding)
                    .offset {
                        if (position.isVertical) {
                            IntOffset(0, -(panelHeightPx / 2 + sideOffsetPx))
                        } else {
                            IntOffset.Zero
                        }
                    },
            ) {
                if (currentResults != null) {
                    SearchResultsPanel(
                        state = currentResults,
                        reducedMotion = reducedMotion,
                        onClose = { hideResults() },
                        onOpenUrl = { url -> onOpenResultUrl(url) },
                        onOpenInBrowser = {
                            val req = currentResults.request
                            if (req is SearchRequest.Image) {
                                onOpenImageSearch(req.query)
                            } else {
                                onOpenTextSearch(req.query)
                            }
                        },
                        onHeightChanged = { panelHeightPx = it },
                        modifier = Modifier.width(300.dp),
                    )
                }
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

/** Cápsula base: proveedor + barra de búsqueda + idiomas + traducir. */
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
    ocrLanguage: OcrLanguage,
    translationTarget: TranslationTarget,
    onOcrLanguageChange: (OcrLanguage) -> Unit,
    onTranslationTargetChange: (TranslationTarget) -> Unit,
    onSubmit: () -> Unit,
    onTranslate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var languageMenuOpen by remember { mutableStateOf(false) }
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

            // Selector de idiomas (OCR y destino de traducción)
            Box {
                IconButton(
                    onClick = { languageMenuOpen = true },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = "Idiomas: OCR ${ocrLanguage.label}, traducir a ${translationTarget.label}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                DropdownMenu(
                    expanded = languageMenuOpen,
                    onDismissRequest = { languageMenuOpen = false },
                ) {
                    Text(
                        text = "Texto (OCR)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    OcrLanguage.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            leadingIcon = if (option == ocrLanguage) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                onOcrLanguageChange(option)
                                languageMenuOpen = false
                            },
                        )
                    }
                    HorizontalDivider()
                    Text(
                        text = "Traducir hacia",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    TranslationTarget.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            leadingIcon = if (option == translationTarget) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = {
                                onTranslationTargetChange(option)
                                languageMenuOpen = false
                            },
                        )
                    }
                }
            }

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

private sealed interface SearchRequest {
    val query: String
    data class Text(override val query: String, val provider: SearchProvider) : SearchRequest
    data class Image(override val query: String, val provider: ImageProvider) : SearchRequest
}

private data class SearchResultsUi(
    val request: SearchRequest,
    val loading: Boolean,
    val textResults: List<SearchResultItem> = emptyList(),
    val imageResults: List<ImageResultItem> = emptyList(),
    val error: String? = null,
)

/** Panel de resultados que se despliega pegado a la cápsula base. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchResultsPanel(
    state: SearchResultsUi,
    reducedMotion: Boolean,
    onClose: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenInBrowser: () -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val providerLabel = when (val req = state.request) {
        is SearchRequest.Text -> req.provider.label
        is SearchRequest.Image -> req.provider.label
    }
    val query = state.request.query
    Surface(
        modifier = modifier.onSizeChanged { onHeightChanged(it.height) },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Resultados · $providerLabel",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar resultados",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            when {
                state.loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (reducedMotion) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = "Buscando",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        LoadingIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = "Buscando «$query» en $providerLabel…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                state.error != null -> {
                    Text(
                        text = state.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onOpenInBrowser, modifier = Modifier.fillMaxWidth()) {
                        Text("Abrir en $providerLabel")
                    }
                }

                state.request is SearchRequest.Text -> {
                    if (state.textResults.isEmpty()) {
                        Text(
                            text = "Sin resultados para «$query».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.textResults.take(4).forEach { item ->
                            TextResultCard(item = item, onClick = { onOpenUrl(item.url) })
                        }
                    }
                    TextButton(onClick = onOpenInBrowser, modifier = Modifier.fillMaxWidth()) {
                        Text("Ver todos en $providerLabel")
                    }
                }

                state.request is SearchRequest.Image -> {
                    if (state.imageResults.isEmpty()) {
                        Text(
                            text = "Sin resultados de imágenes para «$query».",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.imageResults.take(8).forEach { item ->
                                ImageResultCard(
                                    item = item,
                                    onClick = {
                                        onOpenUrl(item.pageUrl.ifBlank { item.imageUrl })
                                    },
                                )
                            }
                        }
                    }
                    TextButton(onClick = onOpenInBrowser, modifier = Modifier.fillMaxWidth()) {
                        Text("Abrir en $providerLabel")
                    }
                }
            }
        }
    }
}

@Composable
private fun TextResultCard(
    item: SearchResultItem,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.snippet.isNotBlank()) {
            Text(
                text = item.snippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = item.url,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ImageResultCard(
    item: ImageResultItem,
    onClick: () -> Unit,
) {
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, key1 = item.thumbnailUrl) {
        value = SearchClient.loadThumbnail(item.thumbnailUrl)
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .width(104.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            val bitmap = thumbnail
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Text(
            text = item.title.ifBlank { item.source.ifBlank { "Imagen" } },
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.source.isNotBlank()) {
            Text(
                text = item.source,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
