@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.snakescreensearch.overlay.ui

import android.graphics.Bitmap
import android.graphics.Rect
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.snakescreensearch.ui.LocalAppStrings
import com.snakescreensearch.ui.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.snakescreensearch.i18n.appLocale
import com.snakescreensearch.i18n.languageLabel
import com.snakescreensearch.ocr.OcrLanguage
import com.snakescreensearch.overlay.CapsulePosition
import com.snakescreensearch.overlay.ImageSelection
import com.snakescreensearch.overlay.ResizeHandle
import com.snakescreensearch.overlay.SnapshotState
import com.snakescreensearch.overlay.TextSelection
import com.snakescreensearch.overlay.TranslationPatch
import com.snakescreensearch.search.ImageProvider
import com.snakescreensearch.search.ImageResultItem
import com.snakescreensearch.search.SearchClient
import com.snakescreensearch.search.SearchProvider
import com.snakescreensearch.search.SearchResultItem
import com.snakescreensearch.translation.LocalTranslator
import com.snakescreensearch.translation.TranslationSource
import com.snakescreensearch.translation.TranslationTarget
import com.snakescreensearch.ui.theme.rememberReducedMotion
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.max
import kotlin.math.roundToInt

private enum class SearchMode { TEXT, IMAGE }

private enum class ResultTab(val label: String) {
    ALL("Todo"),
    IMAGES("Imágenes"),
}

private sealed interface SearchRequest {
    val query: String
    data class Text(override val query: String, val provider: SearchProvider) : SearchRequest
    data class Image(
        override val query: String,
        val provider: ImageProvider,
        val textProvider: SearchProvider,
        val crop: Bitmap? = null,
    ) : SearchRequest
}

private data class SearchResultsUi(
    val request: SearchRequest,
    val loading: Boolean,
    val textResults: List<SearchResultItem> = emptyList(),
    val imageResults: List<ImageResultItem> = emptyList(),
    val imagesLoading: Boolean = false,
    val imagesLoaded: Boolean = false,
    val textPage: Int = 0,
    val imagesPage: Int = 0,
    val textHasMore: Boolean = false,
    val imagesHasMore: Boolean = false,
    val textMoreLoading: Boolean = false,
    val imagesMoreLoading: Boolean = false,
)

private data class RenderedPatch(
    val patch: TranslationPatch,
    val layout: TextLayoutResult,
    val topLeft: Offset,
)

private sealed interface PointerMode {
    data class Lasso(val start: Offset) : PointerMode
    data class DragStartHandle(val start: Offset) : PointerMode
    data class DragEndHandle(val start: Offset) : PointerMode
    data class ResizeImage(val handle: ResizeHandle, val start: Offset) : PointerMode
}

@Composable
fun SnapshotOverlay(
    snapshot: SnapshotState,
    position: CapsulePosition,
    onClose: () -> Unit,
    onCopy: (String) -> Unit,
    onTranslate: suspend (String, TranslationSource, TranslationTarget) -> String,
    onOpenTextSearch: (String, SearchProvider) -> Unit,
    onOpenImageSearch: (String, ImageProvider) -> Unit,
    onOpenResultUrl: (String) -> Unit,
    onOpenQrContent: (String) -> Unit,
    onRecordHistory: (String, String, Bitmap?) -> Unit,
    onShareImage: () -> Unit,
    onTextProviderChange: (SearchProvider) -> Unit,
    onImageProviderChange: (ImageProvider) -> Unit,
    onOcrLanguageChange: (OcrLanguage) -> Unit,
    onTranslationSourceChange: (TranslationSource) -> Unit,
    onTranslationTargetChange: (TranslationTarget) -> Unit,
    onOpenSettings: () -> Unit,
    floatingButtonCenterPx: Offset?,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val textMeasurer = rememberTextMeasurer()
    val reducedMotion = rememberReducedMotion()
    val translator = remember { LocalTranslator() }
    val scope = rememberCoroutineScope()
    val appStrings = LocalAppStrings.current

    var query by remember { mutableStateOf("") }
    var translationLoading by remember { mutableStateOf(false) }
    var translationToken by remember { mutableIntStateOf(0) }
    var translationJob by remember { mutableStateOf<Job?>(null) }
    var searchMode by remember { mutableStateOf(SearchMode.TEXT) }
    var activeRequest by remember { mutableStateOf<SearchRequest?>(null) }
    var searchNonce by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<SearchResultsUi?>(null) }
    var resultsVisible by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(ResultTab.ALL) }

    fun hideResults() {
        activeRequest = null
        resultsVisible = false
    }

    fun startSearch(request: SearchRequest) {
        val clean = request.query.trim()
        val normalized = when (request) {
            is SearchRequest.Text -> {
                if (clean.isEmpty()) return
                request.copy(query = clean)
            }
            is SearchRequest.Image -> {
                if (clean.isEmpty() && request.crop == null) {
                    Toast.makeText(
                        context,
                        appStrings.translate("Escribe o dibuja una zona"),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return
                }
                if (clean.isEmpty() && !request.provider.supportsImageUpload) {
                    Toast.makeText(
                        context,
                        appStrings.translate("This provider does not support image search with crop. Use Google or Yandex."),
                        Toast.LENGTH_LONG,
                    ).show()
                    return
                }
                request.copy(query = clean)
            }
        }
        searchMode = if (normalized is SearchRequest.Image) SearchMode.IMAGE else SearchMode.TEXT
        val historyType = when (normalized) {
            is SearchRequest.Text -> normalized.provider.label
            is SearchRequest.Image -> "${appStrings.translate("Imágenes")} · ${normalized.provider.label}"
        }
        onRecordHistory(
            historyType,
            normalized.query.ifBlank { "imagen" },
            (normalized as? SearchRequest.Image)?.crop,
        )
        val imageProvider = when (normalized) {
            is SearchRequest.Image -> normalized.provider
            is SearchRequest.Text -> snapshot.imageProvider
        }
        val textProvider = when (normalized) {
            is SearchRequest.Image -> normalized.textProvider
            is SearchRequest.Text -> normalized.provider
        }
        val hasCrop = (normalized as? SearchRequest.Image)?.crop != null
        val hasTextQuery = normalized.query.isNotBlank()
        activeRequest = normalized
        searchNonce += 1
        selectedTab = ResultTab.ALL
        results = SearchResultsUi(
            request = normalized,
            loading = hasTextQuery,
            imagesLoading = true,
            textHasMore = hasTextQuery && textProvider.supportsPagination,
            imagesHasMore = imageProvider.supportsPagination && !hasCrop,
        )
        resultsVisible = true
    }

    LaunchedEffect(activeRequest, searchNonce) {
        val req = activeRequest ?: return@LaunchedEffect
        val queryText = req.query
        val imageProvider = when (req) {
            is SearchRequest.Image -> req.provider
            is SearchRequest.Text -> snapshot.imageProvider
        }
        val textProvider = when (req) {
            is SearchRequest.Image -> req.textProvider
            is SearchRequest.Text -> req.provider
        }
        val crop = (req as? SearchRequest.Image)?.crop
        val imageAsync = async {
            try {
                SearchClient.searchImages(imageProvider, queryText, crop, 0)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (queryText.isNotBlank()) {
            val textResults = try {
                SearchClient.searchText(textProvider, queryText, 0)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (activeRequest == req) {
                val current = results ?: SearchResultsUi(req, loading = false)
                results = current.copy(
                    loading = false,
                    textResults = textResults,
                    textHasMore = current.textHasMore && textResults.isNotEmpty(),
                )
            }
        }
        val imageResults = imageAsync.await()
        if (activeRequest == req) {
            val latest = results ?: return@LaunchedEffect
            results = latest.copy(
                imageResults = imageResults,
                imagesLoading = false,
                imagesLoaded = true,
                imagesHasMore = latest.imagesHasMore && imageResults.isNotEmpty(),
            )
        }
    }

    fun loadMoreText() {
        val req = activeRequest ?: return
        val current = results ?: return
        if (req.query.isBlank() || current.textMoreLoading || current.loading || !current.textHasMore) return
        val textProvider = when (req) {
            is SearchRequest.Text -> req.provider
            is SearchRequest.Image -> req.textProvider
        }
        val nextPage = current.textPage + 1
        results = current.copy(textMoreLoading = true)
        scope.launch {
            val more = try {
                SearchClient.searchText(textProvider, req.query, nextPage)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (activeRequest == req) {
                val latest = results ?: return@launch
                val seen = latest.textResults.map { it.url }.toHashSet()
                val fresh = more.filter { seen.add(it.url) }
                results = latest.copy(
                    textResults = latest.textResults + fresh,
                    textPage = nextPage,
                    textMoreLoading = false,
                    textHasMore = more.isNotEmpty() && fresh.isNotEmpty(),
                )
            }
        }
    }

    fun loadMoreImages() {
        val req = activeRequest ?: return
        val current = results ?: return
        if (current.imagesMoreLoading || current.imagesLoading || !current.imagesHasMore) return
        val provider = when (req) {
            is SearchRequest.Image -> req.provider
            is SearchRequest.Text -> snapshot.imageProvider
        }
        val crop = (req as? SearchRequest.Image)?.crop
        val nextPage = current.imagesPage + 1
        results = current.copy(imagesMoreLoading = true)
        scope.launch {
            val more = try {
                SearchClient.searchImages(provider, req.query, crop, nextPage)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            if (activeRequest == req) {
                val latest = results ?: return@launch
                val seen = latest.imageResults.map { it.thumbnailUrl }.toHashSet()
                val fresh = more.filter { seen.add(it.thumbnailUrl) }
                results = latest.copy(
                    imageResults = latest.imageResults + fresh,
                    imagesPage = nextPage,
                    imagesMoreLoading = false,
                    imagesHasMore = more.isNotEmpty() && fresh.isNotEmpty(),
                )
            }
        }
    }

    val visibilityState = remember { MutableTransitionState(false) }
    var pendingExitAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val introRise = remember { Animatable(0f) }
    val introExpand = remember { Animatable(0f) }
    val introRiseSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val introExpandSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    var captureRevealed by remember { mutableStateOf(false) }
    val captureAlpha by animateFloatAsState(
        targetValue = if (captureRevealed) 1f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 180),
        label = "capture_alpha",
    )

    var qrContent by remember { mutableStateOf<String?>(null) }
    val snapshotBitmap = snapshot.bitmap
    LaunchedEffect(snapshotBitmap) {
        qrContent = if (snapshotBitmap == null) null else withContext(Dispatchers.Default) {
            detectQrContent(snapshotBitmap)
        }
    }

    LaunchedEffect(Unit) {
        visibilityState.targetState = true
        if (reducedMotion) {
            introRise.snapTo(1f)
            introExpand.snapTo(1f)
            captureRevealed = true
        } else {
            // 1) la cápsula asciende como círculo desde debajo de la pantalla;
            // 2) se expande hasta la cápsula normal;
            // 3) solo entonces se revela la captura congelada.
            introRise.animateTo(1f, animationSpec = introRiseSpec)
            introExpand.animateTo(1f, animationSpec = introExpandSpec)
            captureRevealed = true
        }
    }
    LaunchedEffect(visibilityState.isIdle, visibilityState.currentState, pendingExitAction) {
        if (visibilityState.isIdle && !visibilityState.currentState) {
            pendingExitAction?.invoke()
            pendingExitAction = null
        }
    }
    fun requestExit(action: () -> Unit) {
        if (reducedMotion) action() else {
            pendingExitAction = action
            visibilityState.targetState = false
        }
    }

    val selection = snapshot.selection
    val imageSelection = snapshot.imageSelection
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
    val lassoColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)
    val lassoFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    val handleColor = MaterialTheme.colorScheme.primary

    LaunchedEffect(selection) { selection?.let { query = it.text } }
    LaunchedEffect(imageSelection) { imageSelection?.let { query = it.ocrText } }

    val defaultEffects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val defaultSpatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val defaultSpatialInt = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val fastEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val fastSpatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val fastSpatialInt = MaterialTheme.motionScheme.fastSpatialSpec<IntOffset>()

    val renderedPatches = remember(snapshot.patches, textMeasurer, density) {
        snapshot.patches.map { patch -> layoutPatch(patch, textMeasurer, density) }
    }

    val handleStemPx = with(density) { 14.dp.toPx() }
    val handleHitPx = with(density) { 30.dp.toPx() }
    val imageHandleHitPx = with(density) { 34.dp.toPx() }

    fun hitImageHandle(position: Offset): ResizeHandle? {
        val rect = snapshot.imageSelection?.rect ?: return null
        val handles = imageHandlePositions(rect)
        return handles.entries.minByOrNull { (it.value - position).getDistance() }
            ?.takeIf { (it.value - position).getDistance() <= imageHandleHitPx }
            ?.key
    }

    fun hitSelectionHandle(position: Offset): Boolean? {
        val sel = snapshot.selection ?: return null
        val (start, end) = selectionHandlePositions(sel, handleStemPx)
        val ds = (start - position).getDistance()
        val de = (end - position).getDistance()
        return when {
            ds <= handleHitPx && ds <= de -> true
            de <= handleHitPx -> false
            else -> null
        }
    }

    fun cancelTranslation() {
        translationToken += 1
        translationJob?.cancel()
        translationJob = null
        translationLoading = false
    }

    fun launchTranslation(units: List<Pair<Rect, String>>) {
        translationJob?.cancel()
        val token = translationToken + 1
        translationToken = token
        snapshot.clearPatches()
        if (units.isEmpty()) {
            translationLoading = false
            return
        }
        translationLoading = true
        val source = snapshot.translationSource
        val target = snapshot.translationTarget
        translationJob = scope.launch {
            val limit = Semaphore(4)
            val translated = coroutineScope {
                units.map { (rect, text) ->
                    async { limit.withPermit { rect to onTranslate(text, source, target) } }
                }.awaitAll()
            }
            if (token == translationToken && snapshot.active) {
                snapshot.applyTranslations(translated)
                translationLoading = false
            }
        }
    }

    fun retranslateAll() {
        launchTranslation(snapshot.allTranslationUnits())
    }

    fun enterTranslationMode(selectionOnly: Boolean) {
        snapshot.translationActive = true
        hideResults()
        val sel = snapshot.selection
        if (selectionOnly && sel != null) {
            val units = snapshot.selectionTranslationUnits()
            snapshot.clearSelection()
            query = ""
            launchTranslation(units)
        } else {
            launchTranslation(snapshot.allTranslationUnits())
        }
    }

    fun exitTranslationMode() {
        cancelTranslation()
        snapshot.translationActive = false
        snapshot.clearPatches()
        snapshot.clearSelection()
    }

    LaunchedEffect(snapshot.nodesVersion) {
        if (snapshot.translationActive && !snapshot.ocrRunning) {
            launchTranslation(snapshot.allTranslationUnits())
        }
    }

    AnimatedVisibility(
        visibleState = visibilityState,
        enter = EnterTransition.None,
        exit = if (reducedMotion) ExitTransition.None else {
            fadeOut(defaultEffects) + scaleOut(
                animationSpec = defaultSpatial,
                targetScale = 0.94f,
                transformOrigin = capsuleTransformOrigin(position),
            )
        },
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize(),
        ) {
            val screenW = constraints.maxWidth
            val screenH = constraints.maxHeight
            val maxPanelHeight = (maxHeight * 0.72f).coerceIn(280.dp, 680.dp)
            val capsuleAlign = when (position) {
                CapsulePosition.RIGHT -> Alignment.CenterEnd
                CapsulePosition.LEFT -> Alignment.CenterStart
                CapsulePosition.TOP -> Alignment.TopCenter
                CapsulePosition.BOTTOM -> Alignment.BottomCenter
            }
            val imeBottomDp = with(density) { WindowInsets.ime.getBottom(density).toDp() }
            val capsulePadding = when (position) {
                CapsulePosition.RIGHT -> PaddingValues(end = 8.dp)
                CapsulePosition.LEFT -> PaddingValues(start = 8.dp)
                CapsulePosition.TOP -> PaddingValues(top = 64.dp)
                CapsulePosition.BOTTOM -> PaddingValues(bottom = 28.dp + imeBottomDp)
            }

            val bmp = snapshot.bitmap
            if (bmp != null) {
                val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = appStrings.translate("Captura de pantalla"),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = captureAlpha },
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = captureAlpha }
                    .then(
                        if (captureRevealed) {
                            Modifier.pointerInput(snapshot) {
                        val slop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val start = down.position
                            var mode: PointerMode? = null

                            val imageHandle = hitImageHandle(start)
                            val selectionHandle = if (imageHandle == null) hitSelectionHandle(start) else null
                            mode = when {
                                imageHandle != null -> PointerMode.ResizeImage(imageHandle, start)
                                selectionHandle == true -> PointerMode.DragStartHandle(start)
                                selectionHandle == false -> PointerMode.DragEndHandle(start)
                                else -> null
                            }

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val pos = change.position
                                when (val current = mode) {
                                    is PointerMode.ResizeImage -> {
                                        snapshot.resizeImageSelection(current.handle, pos.x, pos.y)
                                        change.consume()
                                    }
                                    is PointerMode.DragStartHandle -> {
                                        snapshot.dragSelectionHandle(true, pos.x, pos.y)
                                        change.consume()
                                    }
                                    is PointerMode.DragEndHandle -> {
                                        snapshot.dragSelectionHandle(false, pos.x, pos.y)
                                        change.consume()
                                    }
                                    is PointerMode.Lasso -> {
                                        snapshot.addLassoPoint(pos)
                                        change.consume()
                                    }
                                    null -> {
                                        if ((pos - start).getDistance() > slop) {
                                            snapshot.beginLasso(start)
                                            snapshot.addLassoPoint(pos)
                                            mode = PointerMode.Lasso(start)
                                            hideResults()
                                            change.consume()
                                        }
                                    }
                                }
                            }

                            when (val finalMode = mode) {
                                is PointerMode.Lasso -> {
                                    snapshot.finishLasso(closeThresholdPx = 36.dp.toPx())
                                    snapshot.selection?.let {
                                        query = it.text
                                        searchMode = SearchMode.TEXT
                                    }
                                    snapshot.imageSelection?.let {
                                        query = it.ocrText
                                        searchMode = SearchMode.IMAGE
                                    }
                                }
                                is PointerMode.ResizeImage -> {
                                    searchMode = SearchMode.IMAGE
                                    snapshot.imageSelection?.let { query = it.ocrText }
                                }
                                is PointerMode.DragStartHandle,
                                is PointerMode.DragEndHandle -> {
                                    searchMode = SearchMode.TEXT
                                    snapshot.selection?.let { query = it.text }
                                }
                                null -> {
                                    val insideImage = snapshot.imageSelection?.rect?.contains(
                                        start.x.roundToInt(),
                                        start.y.roundToInt(),
                                    ) == true
                                    if (!insideImage) {
                                        val hit = snapshot.selectAt(start.x, start.y, 26.dp.toPx())
                                        if (hit) {
                                            snapshot.selection?.let { query = it.text }
                                            searchMode = SearchMode.TEXT
                                        } else {
                                            snapshot.clearAllSelections()
                                            query = ""
                                            searchMode = SearchMode.TEXT
                                        }
                                        hideResults()
                                    }
                                }
                            }
                        }
                    }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.42f),
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = max(size.width, size.height) * 0.74f,
                    ),
                )

                // Traducción in situ: fondo muestreado + texto ajustado al rectángulo original.
                renderedPatches.forEach { rendered ->
                    val patch = rendered.patch
                    val r = patch.rect
                    drawRoundRect(
                        color = Color(patch.background),
                        topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                        size = Size(r.width().toFloat(), r.height().toFloat()),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    )
                    clipRect(
                        left = r.left.toFloat(),
                        top = r.top.toFloat(),
                        right = r.right.toFloat(),
                        bottom = r.bottom.toFloat(),
                    ) {
                        drawText(
                            textLayoutResult = rendered.layout,
                            topLeft = rendered.topLeft,
                        )
                    }
                }

                // Recuadro de búsqueda de imagen con asas de redimensionado.
                snapshot.imageSelection?.let { img ->
                    val r = img.rect
                    val l = r.left.toFloat()
                    val t = r.top.toFloat()
                    val rr = r.right.toFloat()
                    val b = r.bottom.toFloat()
                    val scrim = Color.Black.copy(alpha = 0.46f)
                    drawRect(scrim, Offset(0f, 0f), Size(size.width, t.coerceAtLeast(0f)))
                    drawRect(scrim, Offset(0f, b), Size(size.width, (size.height - b).coerceAtLeast(0f)))
                    drawRect(scrim, Offset(0f, t), Size(l.coerceAtLeast(0f), (b - t).coerceAtLeast(0f)))
                    drawRect(scrim, Offset(rr, t), Size((size.width - rr).coerceAtLeast(0f), (b - t).coerceAtLeast(0f)))
                    drawRoundRect(
                        color = lassoFill,
                        topLeft = Offset(l, t),
                        size = Size(r.width().toFloat(), r.height().toFloat()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                    drawRoundRect(
                        color = lassoColor,
                        topLeft = Offset(l, t),
                        size = Size(r.width().toFloat(), r.height().toFloat()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(l, t),
                        size = Size(r.width().toFloat(), r.height().toFloat()),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    imageHandlePositions(r).values.forEach { center ->
                        drawCircle(Color.White, radius = 8.dp.toPx(), center = center)
                        drawCircle(
                            handleColor,
                            radius = 8.dp.toPx(),
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                        drawCircle(handleColor, radius = 3.dp.toPx(), center = center)
                    }
                }

                // Lazo mientras se dibuja.
                if (snapshot.lasso.size >= 2) {
                    val path = buildPath(snapshot.lasso)
                    drawPath(path = path, color = lassoFill)
                    drawPath(
                        path = path,
                        color = lassoColor,
                        style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = path,
                        color = Color.White,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                // Selección de texto: resaltado + asas estilo selección nativa de Android.
                snapshot.selection?.let { sel ->
                    sel.rects.forEach { r ->
                        drawRoundRect(
                            color = highlightColor,
                            topLeft = Offset(r.left.toFloat(), r.top.toFloat()),
                            size = Size(r.width().toFloat(), r.height().toFloat()),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                    }
                    val (startHandle, endHandle) = selectionHandlePositions(sel, 14.dp.toPx())
                    val first = sel.rects.first()
                    val last = sel.rects.last()
                    drawSelectionHandle(
                        textAnchor = Offset(first.left.toFloat(), first.bottom.toFloat()),
                        center = startHandle,
                        color = handleColor,
                    )
                    drawSelectionHandle(
                        textAnchor = Offset(last.right.toFloat(), last.bottom.toFloat()),
                        center = endHandle,
                        color = handleColor,
                    )
                }
            }

            if (captureRevealed) {
                CornerButton(
                    icon = Icons.Rounded.Close,
                    description = "Cerrar",
                    onClick = { requestExit(onClose) },
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 12.dp, top = 40.dp),
                )
                CornerButton(
                    icon = Icons.Rounded.Settings,
                    description = "Ajustes de SSS",
                    onClick = { requestExit(onOpenSettings) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp, top = 40.dp),
                )
            }

            val qr = qrContent
            if (captureRevealed && qr != null) {
                val isLink = isHttpUrl(qr)
                Surface(
                    onClick = {
                        if (isLink) onOpenResultUrl(qr.trim()) else onOpenQrContent(qr)
                    },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 96.dp, start = 16.dp, end = 16.dp)
                        .widthIn(max = 300.dp),
                ) {
                    Text(
                        text = if (isLink) qr.trim() else LocalAppStrings.current.translate("Abrir"),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }

            // Toolbar flotante de selección.
            val activeBounds = selection?.bounds ?: imageSelection?.rect
            val toolbarWidthDp = when {
                selection != null -> 156
                imageSelection != null && imageSelection.ocrText.isNotBlank() -> 172
                else -> 112
            }
            AnimatedVisibility(
                visible = captureRevealed && activeBounds != null,
                enter = if (reducedMotion) EnterTransition.None else {
                    scaleIn(fastSpatial, initialScale = 0.85f) + fadeIn(fastEffects)
                },
                exit = if (reducedMotion) ExitTransition.None else {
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
                                enterTranslationMode(selectionOnly = true)
                            }
                        } else if (imageSelection != null) {
                            if (imageSelection.ocrText.isNotBlank()) {
                                ToolbarButton(Icons.Rounded.ContentCopy, "Copiar texto") {
                                    onCopy(imageSelection.ocrText)
                                }
                            }
                            ToolbarButton(Icons.Rounded.ImageSearch, "Buscar imagen") {
                                val provider = snapshot.imageProvider
                                val q = imageSelection.ocrText.trim().ifBlank { query.trim() }
                                if (q.isEmpty() && !provider.supportsImageUpload) {
                                    Toast.makeText(
                                        context,
                                        appStrings.translate("This provider does not support image search. Use Google or Yandex."),
                                        Toast.LENGTH_LONG,
                                    ).show()
                                } else {
                                    query = q
                                    focusManager.clearFocus()
                                    val crop = snapshot.cropImageSelection()
                                    hideResults()
                                    startSearch(
                                        SearchRequest.Image(
                                            query = q,
                                            provider = provider,
                                            textProvider = snapshot.provider,
                                            crop = crop,
                                        ),
                                    )
                                }
                            }
                            ToolbarButton(Icons.Rounded.Share, "Compartir") { onShareImage() }
                        }
                    }
                }
            }

            // Cápsula base / cápsula de traducción.
            val capsuleEnter = if (reducedMotion) EnterTransition.None else {
                fadeIn(defaultEffects) + when (position) {
                    CapsulePosition.RIGHT -> slideInHorizontally(defaultSpatialInt) { it }
                    CapsulePosition.LEFT -> slideInHorizontally(defaultSpatialInt) { -it }
                    CapsulePosition.TOP -> slideInVertically(defaultSpatialInt) { -it }
                    CapsulePosition.BOTTOM -> slideInVertically(defaultSpatialInt) { it }
                }
            }
            val capsuleExit = if (reducedMotion) ExitTransition.None else {
                fadeOut(defaultEffects) + when (position) {
                    CapsulePosition.RIGHT -> slideOutHorizontally(defaultSpatialInt) { it }
                    CapsulePosition.LEFT -> slideOutHorizontally(defaultSpatialInt) { -it }
                    CapsulePosition.TOP -> slideOutVertically(defaultSpatialInt) { -it }
                    CapsulePosition.BOTTOM -> slideOutVertically(defaultSpatialInt) { it }
                }
            }
            val finalCapsuleCenter = when (position) {
                CapsulePosition.BOTTOM -> Offset(
                    screenW / 2f,
                    screenH - with(density) { (28.dp + imeBottomDp + 27.dp).toPx() },
                )
                CapsulePosition.TOP -> Offset(
                    screenW / 2f,
                    with(density) { (64.dp + 27.dp).toPx() },
                )
                CapsulePosition.LEFT -> Offset(
                    with(density) { (8.dp + 168.dp).toPx() },
                    screenH / 2f,
                )
                CapsulePosition.RIGHT -> Offset(
                    screenW - with(density) { (8.dp + 168.dp).toPx() },
                    screenH / 2f,
                )
            }
            val introStartCenter = floatingButtonCenterPx
                ?: Offset(
                    finalCapsuleCenter.x,
                    screenH + with(density) { 27.dp.toPx() },
                )
            if (!captureRevealed) {
                IntroCapsule(
                    riseProgress = introRise.value,
                    expandProgress = introExpand.value,
                    startCenterPx = introStartCenter,
                    finalCenterPx = finalCapsuleCenter,
                    modifier = Modifier.align(capsuleAlign).padding(capsulePadding),
                )
            }
            AnimatedVisibility(
                visible = visibilityState.targetState && captureRevealed,
                enter = fadeIn(fastEffects),
                exit = capsuleExit,
                modifier = Modifier
                    .align(capsuleAlign)
                    .padding(capsulePadding)
                    .zIndex(2f),
            ) {
                AnimatedContent(
                    targetState = snapshot.translationActive,
                    transitionSpec = {
                        if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None else {
                            (fadeIn(fastEffects) + slideInHorizontally(fastSpatialInt) { if (targetState) it / 4 else -it / 4 })
                                .togetherWith(
                                    fadeOut(fastEffects) + slideOutHorizontally(fastSpatialInt) { if (targetState) -it / 4 else it / 4 },
                                )
                        }
                    },
                    label = "capsule_mode",
                ) { translating ->
                    if (translating) {
                        TranslationCapsule(
                            source = snapshot.translationSource,
                            target = snapshot.translationTarget,
                            detectedLabel = detectedLanguageLabel(translator, snapshot, selection),
                            onSourceChange = { source ->
                                onTranslationSourceChange(source)
                                retranslateAll()
                            },
                            onTargetChange = { target ->
                                onTranslationTargetChange(target)
                                retranslateAll()
                            },
                            loading = translationLoading,
                            reducedMotion = reducedMotion,
                            expandUp = position != CapsulePosition.TOP,
                            onExit = { exitTranslationMode() },
                            modifier = Modifier.width(336.dp),
                        )
                    } else {
                        SearchCapsule(
                            query = query,
                            onQueryChange = { query = it },
                            ocrRunning = snapshot.ocrRunning,
                            reducedMotion = reducedMotion,
                            searchMode = searchMode,
                            textProvider = snapshot.provider,
                            imageProvider = snapshot.imageProvider,
                            onTextProviderSelected = { provider ->
                                onTextProviderChange(provider)
                                snapshot.provider = provider
                                val matchedImage = ImageProvider.matching(provider)
                                if (matchedImage != null) {
                                    onImageProviderChange(matchedImage)
                                    snapshot.imageProvider = matchedImage
                                }
                                val current = activeRequest
                                if (resultsVisible && current != null) {
                                    when (current) {
                                        is SearchRequest.Text -> startSearch(
                                            SearchRequest.Text(current.query, provider),
                                        )
                                        is SearchRequest.Image -> startSearch(
                                            current.copy(
                                                provider = matchedImage ?: current.provider,
                                                textProvider = provider,
                                            ),
                                        )
                                    }
                                }
                            },
                            onImageProviderSelected = { provider ->
                                onImageProviderChange(provider)
                                snapshot.imageProvider = provider
                                provider.toSearchProvider()?.let { matched ->
                                    if (matched != snapshot.provider) {
                                        onTextProviderChange(matched)
                                        snapshot.provider = matched
                                    }
                                }
                                val current = activeRequest
                                if (resultsVisible && current != null) {
                                    when (current) {
                                        is SearchRequest.Image -> startSearch(
                                            current.copy(
                                                provider = provider,
                                                textProvider = snapshot.provider,
                                            ),
                                        )
                                        is SearchRequest.Text -> startSearch(
                                            current.copy(provider = snapshot.provider),
                                        )
                                    }
                                }
                            },
                            onSubmit = {
                                val q = query.trim().ifBlank { snapshot.selection?.text.orEmpty() }.trim()
                                if (searchMode == SearchMode.IMAGE) {
                                    val crop = snapshot.imageSelection?.let { snapshot.cropImageSelection() }
                                    if (q.isEmpty() && crop == null) {
                                        Toast.makeText(
                                            context,
                                            appStrings.translate("Escribe o dibuja una zona"),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    } else if (q.isEmpty() && crop != null && !snapshot.imageProvider.supportsImageUpload) {
                                        Toast.makeText(
                                            context,
                                            appStrings.translate("This provider does not support image search with crop. Use Google or Yandex."),
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    } else {
                                        val provider = snapshot.imageProvider
                                        query = q
                                        focusManager.clearFocus()
                                        startSearch(
                                            SearchRequest.Image(
                                                query = q,
                                                provider = provider,
                                                textProvider = snapshot.provider,
                                                crop = crop,
                                            ),
                                        )
                                    }
                                } else if (q.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        appStrings.translate("Escribe o selecciona algo"),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    query = q
                                    focusManager.clearFocus()
                                    startSearch(SearchRequest.Text(q, snapshot.provider))
                                }
                            },
                            onTranslate = {
                                if (snapshot.translationActive) exitTranslationMode()
                                else enterTranslationMode(selectionOnly = snapshot.selection != null)
                            },
                            expandUp = position != CapsulePosition.TOP,
                            modifier = Modifier.width(336.dp),
                        )
                    }
                }
            }

            // Panel de resultados grande con pestañas.
            val currentResults = results
            val panelEnter = if (reducedMotion) EnterTransition.None else {
                scaleIn(fastSpatial, initialScale = 0.92f) + fadeIn(fastEffects) +
                    if (position == CapsulePosition.TOP) slideInVertically(defaultSpatialInt) { -it / 5 }
                    else slideInVertically(defaultSpatialInt) { it / 5 }
            }
            val panelExit = if (reducedMotion) ExitTransition.None else {
                scaleOut(fastSpatial, targetScale = 0.92f) + fadeOut(fastEffects)
            }
            val panelAlign = if (position == CapsulePosition.TOP) Alignment.TopCenter else Alignment.BottomCenter
            val panelPadding = when (position) {
                CapsulePosition.TOP -> PaddingValues(top = 64.dp + 52.dp + 8.dp)
                CapsulePosition.BOTTOM -> PaddingValues(bottom = 28.dp + imeBottomDp + 52.dp + 8.dp)
                CapsulePosition.LEFT, CapsulePosition.RIGHT -> PaddingValues(bottom = 24.dp + imeBottomDp)
            }
            AnimatedVisibility(
                visible = captureRevealed && resultsVisible && currentResults != null,
                enter = panelEnter,
                exit = panelExit,
                modifier = Modifier.align(panelAlign).padding(panelPadding).padding(horizontal = 10.dp),
            ) {
                if (currentResults != null) {
                    SearchResultsPanel(
                        state = currentResults,
                        selectedTab = selectedTab,
                        onTabSelected = { selectedTab = it },
                        reducedMotion = reducedMotion,
                        maxHeight = maxPanelHeight,
                        onClose = { hideResults() },
                        onOpenUrl = { url -> onOpenResultUrl(url) },
                        onOpenInBrowser = {
                            when (val req = currentResults.request) {
                                is SearchRequest.Text -> onOpenTextSearch(req.query, req.provider)
                                is SearchRequest.Image -> onOpenImageSearch(req.query.ifBlank { "imagen" }, req.provider)
                            }
                        },
                        imageProvider = snapshot.imageProvider,
                        onOpenImageInBrowser = {
                            val imageProvider = when (val req = currentResults.request) {
                                is SearchRequest.Image -> req.provider
                                is SearchRequest.Text -> snapshot.imageProvider
                            }
                            onOpenImageSearch(currentResults.request.query.ifBlank { "imagen" }, imageProvider)
                        },
                        onLoadMoreText = { loadMoreText() },
                        onLoadMoreImages = { loadMoreImages() },
                        onSeeMoreImages = { selectedTab = ResultTab.IMAGES },
                    )
                }
            }
        }
    }
}

private fun isHttpUrl(text: String): Boolean =
    text.trim().startsWith("http://", ignoreCase = true) ||
        text.trim().startsWith("https://", ignoreCase = true)

private fun detectQrContent(bitmap: Bitmap): String? {
    return runCatching {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val binary = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.CHARACTER_SET to "UTF-8",
        )
        val result = MultiFormatReader().apply { setHints(hints) }.decodeWithState(binary)
        result.text?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()
}

private fun capsuleTransformOrigin(position: CapsulePosition) = when (position) {
    CapsulePosition.BOTTOM -> androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
    CapsulePosition.TOP -> androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
    CapsulePosition.LEFT -> androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
    CapsulePosition.RIGHT -> androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
}

private fun selectionHandlePositions(sel: TextSelection, stemPx: Float): Pair<Offset, Offset> {
    val first = sel.rects.firstOrNull() ?: return Offset.Zero to Offset.Zero
    val last = sel.rects.lastOrNull() ?: first
    return Offset(first.left.toFloat(), first.bottom + stemPx) to
        Offset(last.right.toFloat(), last.bottom + stemPx)
}

private fun imageHandlePositions(rect: Rect): Map<ResizeHandle, Offset> = mapOf(
    ResizeHandle.TOP_LEFT to Offset(rect.left.toFloat(), rect.top.toFloat()),
    ResizeHandle.TOP_RIGHT to Offset(rect.right.toFloat(), rect.top.toFloat()),
    ResizeHandle.BOTTOM_LEFT to Offset(rect.left.toFloat(), rect.bottom.toFloat()),
    ResizeHandle.BOTTOM_RIGHT to Offset(rect.right.toFloat(), rect.bottom.toFloat()),
)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSelectionHandle(
    textAnchor: Offset,
    center: Offset,
    color: Color,
) {
    drawLine(
        color = color,
        start = textAnchor,
        end = center,
        strokeWidth = 2.5.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawCircle(color = color, radius = 8.dp.toPx(), center = center)
    drawCircle(
        color = Color.White.copy(alpha = 0.9f),
        radius = 2.4.dp.toPx(),
        center = center,
    )
}

private fun detectedLanguageLabel(
    translator: LocalTranslator,
    snapshot: SnapshotState,
    selection: TextSelection?,
): String {
    val sample = selection?.text?.takeIf { it.isNotBlank() }
        ?: snapshot.orderedNodes().take(24).joinToString(" ") { it.text }
    return when (translator.detectLanguage(sample)) {
        "es" -> "Español"
        "en" -> "Inglés"
        else -> ""
    }
}

private fun layoutPatch(
    patch: TranslationPatch,
    measurer: androidx.compose.ui.text.TextMeasurer,
    density: Density,
): RenderedPatch {
    val r = patch.rect
    val padH = with(density) { 2.dp.toPx() }
    val padV = with(density) { 1.dp.toPx() }
    val maxW = (r.width() - padH * 2).coerceAtLeast(1f)
    val maxH = (r.height() - padV * 2).coerceAtLeast(1f)
    val maxFont = (maxH * 0.88f).coerceAtLeast(1f)
    val minFont = with(density) { 7.sp.toPx() }
    var fontPx = maxFont
    var best: TextLayoutResult? = null
    var attempts = 0
    while (attempts < 12 && fontPx >= minFont) {
        val style = TextStyle(
            color = Color(patch.foreground),
            fontSize = with(density) { fontPx.toSp() },
            lineHeight = with(density) { (fontPx * 1.06f).toSp() },
            fontWeight = FontWeight.Medium,
        )
        val layout = measurer.measure(
            text = AnnotatedString(patch.text),
            style = style,
            overflow = TextOverflow.Ellipsis,
            maxLines = 6,
            constraints = Constraints(
                maxWidth = maxW.roundToInt().coerceAtLeast(1),
                maxHeight = maxH.roundToInt().coerceAtLeast(1),
            ),
        )
        best = layout
        if (!layout.hasVisualOverflow && layout.size.width <= maxW + 0.5f &&
            layout.size.height <= maxH + 0.5f
        ) {
            break
        }
        fontPx *= 0.84f
        attempts++
    }
    val layout = best ?: measurer.measure(
        text = AnnotatedString(patch.text),
        style = TextStyle(
            color = Color(patch.foreground),
            fontSize = with(density) { minFont.toSp() },
            fontWeight = FontWeight.Medium,
        ),
        overflow = TextOverflow.Clip,
        maxLines = 4,
        constraints = Constraints(maxWidth = maxW.roundToInt().coerceAtLeast(1)),
    )
    val x = r.left + padH
    val y = r.top + ((r.height() - layout.size.height) / 2f).coerceAtLeast(0f)
    return RenderedPatch(patch, layout, Offset(x, y))
}

private fun buildPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    for (i in 1 until points.size) path.lineTo(points[i].x, points[i].y)
    return path
}

@Composable
private fun IntroCapsule(
    riseProgress: Float,
    expandProgress: Float,
    startCenterPx: Offset,
    finalCenterPx: Offset,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val startWidth = 52.dp
    val endWidth = 336.dp
    val width = with(density) {
        (startWidth.toPx() + (endWidth.toPx() - startWidth.toPx()) * expandProgress.coerceIn(0f, 1f))
            .toDp()
    }
    val remaining = 1f - riseProgress.coerceIn(0f, 1f)
    val dx = (startCenterPx.x - finalCenterPx.x) * remaining
    val dy = (startCenterPx.y - finalCenterPx.y) * remaining
    val bg by animateColorAsState(
        targetValue = lerp(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            expandProgress.coerceIn(0f, 1f),
        ),
        label = "intro_capsule_bg",
    )
    val fg by animateColorAsState(
        targetValue = lerp(
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.onSurface,
            expandProgress.coerceIn(0f, 1f),
        ),
        label = "intro_capsule_fg",
    )
    Box(
        modifier = modifier.width(endWidth).height(54.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .width(width)
                .height(54.dp)
                .graphicsLayer {
                    translationX = dx
                    translationY = dy
                },
            shape = RoundedCornerShape(50),
            color = bg,
            contentColor = fg,
            tonalElevation = 4.dp,
            shadowElevation = 10.dp,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            alpha = (1f - expandProgress * 1.15f).coerceIn(0f, 1f)
                            scaleX = 1f + expandProgress * 0.25f
                            scaleY = 1f + expandProgress * 0.25f
                        },
                )
            }
        }
    }
}

@Composable
private fun CornerButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = LocalAppStrings.current.translate(description)
    Surface(
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.45f),
    ) {
        IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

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
    val label = LocalAppStrings.current.translate(description)
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
    }
}

/** Cápsula base: proveedor (lista vertical conectada) + barra de búsqueda + traducir. */
@Composable
private fun SearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    ocrRunning: Boolean,
    reducedMotion: Boolean,
    searchMode: SearchMode,
    textProvider: SearchProvider,
    imageProvider: ImageProvider,
    onTextProviderSelected: (SearchProvider) -> Unit,
    onImageProviderSelected: (ImageProvider) -> Unit,
    onSubmit: () -> Unit,
    onTranslate: () -> Unit,
    expandUp: Boolean,
    modifier: Modifier = Modifier,
) {
    var providerMenuOpen by remember { mutableStateOf(false) }
    val isImage = searchMode == SearchMode.IMAGE
    val badge = if (isImage) imageProvider.badge else textProvider.badge
    val providerLabel = if (isImage) imageProvider.label else textProvider.label
    val menuEnter = if (reducedMotion) EnterTransition.None else {
        expandVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            expandFrom = if (expandUp) Alignment.Bottom else Alignment.Top,
        ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec())
    }
    val menuExit = if (reducedMotion) ExitTransition.None else {
        shrinkVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            shrinkTowards = if (expandUp) Alignment.Bottom else Alignment.Top,
        ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
    }
    val shapeRadius by animateDpAsState(
        targetValue = if (providerMenuOpen) 28.dp else 27.dp,
        label = "provider_shape",
    )
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(shapeRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            AnimatedVisibility(
                visible = providerMenuOpen && expandUp,
                enter = menuEnter,
                exit = menuExit,
            ) {
                CapsuleOptionsList(
                    if (isImage) {
                        ImageProvider.entries.map { option ->
                            CapsuleOption(
                                label = option.label,
                                selected = option == imageProvider,
                                badge = option.badge,
                                selectedColor = MaterialTheme.colorScheme.tertiary,
                                onClick = {
                                    onImageProviderSelected(option)
                                    providerMenuOpen = false
                                },
                            )
                        }
                    } else {
                        SearchProvider.entries.map { option ->
                            CapsuleOption(
                                label = option.label,
                                selected = option == textProvider,
                                badge = option.badge,
                                selectedColor = MaterialTheme.colorScheme.primary,
                                onClick = {
                                    onTextProviderSelected(option)
                                    providerMenuOpen = false
                                },
                            )
                        }
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isImage) MaterialTheme.colorScheme.tertiaryContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                        )
                        .clickable { providerMenuOpen = !providerMenuOpen },
                    contentAlignment = Alignment.Center,
                ) {
                    if (ocrRunning && !isImage) {
                        if (reducedMotion) {
                            Icon(
                                Icons.Rounded.HourglassTop,
                                contentDescription = LocalAppStrings.current.translate("Detectando texto"),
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
                            text = badge,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isImage) MaterialTheme.colorScheme.onTertiaryContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                        )
                    }
                }

                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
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
                                val appStrings = LocalAppStrings.current
                                Text(
                                    text = when {
                                        ocrRunning && !isImage -> appStrings.translate("Detectando texto…")
                                        isImage -> appStrings.translate("Buscar imagen") + " · $providerLabel"
                                        else -> appStrings.translate("Buscar") + " · $providerLabel"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            inner()
                        }
                    },
                )

                IconButton(onClick = onTranslate, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = LocalAppStrings.current.translate("Traducir"),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = providerMenuOpen && !expandUp,
                enter = menuEnter,
                exit = menuExit,
            ) {
                CapsuleOptionsList(
                    if (isImage) {
                        ImageProvider.entries.map { option ->
                            CapsuleOption(
                                label = option.label,
                                selected = option == imageProvider,
                                badge = option.badge,
                                selectedColor = MaterialTheme.colorScheme.tertiary,
                                onClick = {
                                    onImageProviderSelected(option)
                                    providerMenuOpen = false
                                },
                            )
                        }
                    } else {
                        SearchProvider.entries.map { option ->
                            CapsuleOption(
                                label = option.label,
                                selected = option == textProvider,
                                badge = option.badge,
                                selectedColor = MaterialTheme.colorScheme.primary,
                                onClick = {
                                    onTextProviderSelected(option)
                                    providerMenuOpen = false
                                },
                            )
                        }
                    },
                )
            }
        }
    }
}

private data class CapsuleOption(
    val label: String,
    val selected: Boolean,
    val badge: String,
    val selectedColor: Color,
    val onClick: () -> Unit,
)

@Composable
private fun CapsuleOptionsList(options: List<CapsuleOption>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 300.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(options) { option ->
            CapsuleOptionRow(
                label = option.label,
                selected = option.selected,
                badge = option.badge,
                selectedColor = option.selectedColor,
                onClick = option.onClick,
            )
        }
    }
}

@Composable
private fun CapsuleOptionRow(
    label: String,
    selected: Boolean,
    badge: String,
    selectedColor: Color,
    onClick: () -> Unit,
) {
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val contentColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (selected) selectedColor else MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = LocalAppStrings.current.translate("Seleccionado"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Cápsula en modo traducción: origen -> destino + botón para salir. */
private enum class LanguageMenu { SOURCE, TARGET }

@Composable
private fun TranslationCapsule(
    source: TranslationSource,
    target: TranslationTarget,
    detectedLabel: String,
    loading: Boolean,
    reducedMotion: Boolean,
    expandUp: Boolean,
    onSourceChange: (TranslationSource) -> Unit,
    onTargetChange: (TranslationTarget) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var openMenu by remember { mutableStateOf<LanguageMenu?>(null) }
    var lastMenu by remember { mutableStateOf(LanguageMenu.SOURCE) }
    val appStrings = LocalAppStrings.current
    val locale = appLocale(appStrings.languageCode)
    val detectedTranslated = if (detectedLabel.isBlank()) "" else appStrings.translate(detectedLabel)
    val sourceLabel = when (source.code) {
        null -> if (detectedTranslated.isBlank()) appStrings.translate("Auto") else "${appStrings.translate("Auto")} · $detectedTranslated"
        else -> languageLabel(source.code, locale)
    }
    val targetLabel = target.code?.let { languageLabel(it, locale) } ?: appStrings.translate("Sistema")
    val shapeRadius by animateDpAsState(
        targetValue = if (openMenu != null) 28.dp else 27.dp,
        label = "translation_shape",
    )
    val menuEnter = if (reducedMotion) EnterTransition.None else {
        expandVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            expandFrom = if (expandUp) Alignment.Bottom else Alignment.Top,
        ) + fadeIn(MaterialTheme.motionScheme.fastEffectsSpec())
    }
    val menuExit = if (reducedMotion) ExitTransition.None else {
        shrinkVertically(
            animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            shrinkTowards = if (expandUp) Alignment.Bottom else Alignment.Top,
        ) + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
    }
    fun open(menu: LanguageMenu) {
        lastMenu = menu
        openMenu = if (openMenu == menu) null else menu
    }
    @Composable
    fun MenuContent(menu: LanguageMenu) {
        when (menu) {
            LanguageMenu.SOURCE -> CapsuleOptionsList(
                TranslationSource.entries.map { option ->
                    val label = when {
                        option.code == null && detectedTranslated.isNotBlank() ->
                            "${appStrings.translate("Auto")} · $detectedTranslated"
                        option.code == null -> appStrings.translate("Auto")
                        else -> languageLabel(option.code, locale)
                    }
                    CapsuleOption(
                        label = label,
                        selected = option == source,
                        badge = option.code?.take(2)?.uppercase() ?: "A",
                        selectedColor = MaterialTheme.colorScheme.primary,
                        onClick = {
                            openMenu = null
                            if (option != source) onSourceChange(option)
                        },
                    )
                },
            )
            LanguageMenu.TARGET -> CapsuleOptionsList(
                TranslationTarget.entries.map { option ->
                    CapsuleOption(
                        label = option.code?.let { languageLabel(it, locale) }
                            ?: appStrings.translate("Sistema"),
                        selected = option == target,
                        badge = option.code?.take(2)?.uppercase() ?: "S",
                        selectedColor = MaterialTheme.colorScheme.tertiary,
                        onClick = {
                            openMenu = null
                            if (option != target) onTargetChange(option)
                        },
                    )
                },
            )
        }
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(shapeRadius),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (expandUp) {
                AnimatedVisibility(
                    visible = openMenu != null,
                    enter = menuEnter,
                    exit = menuExit,
                ) {
                    MenuContent(openMenu ?: lastMenu)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    onClick = { open(LanguageMenu.SOURCE) },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(Icons.Rounded.ArrowDropDown, null, Modifier.size(18.dp))
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )

                Surface(
                    onClick = { open(LanguageMenu.TARGET) },
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = targetLabel,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(Icons.Rounded.ArrowDropDown, null, Modifier.size(18.dp))
                    }
                }

                IconButton(onClick = onExit, modifier = Modifier.size(40.dp)) {
                    if (loading) {
                        LoadingIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = appStrings.translate("Salir de traducción"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            if (!expandUp) {
                AnimatedVisibility(
                    visible = openMenu != null,
                    enter = menuEnter,
                    exit = menuExit,
                ) {
                    MenuContent(openMenu ?: lastMenu)
                }
            }
        }
    }
}

/** Panel de resultados grande con pestañas Todo / Imágenes / Web. */
@Composable
private fun SearchResultsPanel(
    state: SearchResultsUi,
    selectedTab: ResultTab,
    onTabSelected: (ResultTab) -> Unit,
    reducedMotion: Boolean,
    maxHeight: Dp,
    onClose: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenInBrowser: () -> Unit,
    imageProvider: ImageProvider,
    onOpenImageInBrowser: () -> Unit,
    onLoadMoreText: () -> Unit,
    onLoadMoreImages: () -> Unit,
    onSeeMoreImages: () -> Unit,
) {
    val density = LocalDensity.current
    val appStrings = LocalAppStrings.current
    var dragY by remember { mutableFloatStateOf(0f) }
    val animatedDragY by animateFloatAsState(dragY, label = "results_drag")
    var panelHeightPx by remember { mutableIntStateOf(0) }
    val closeThreshold = with(density) { 72.dp.toPx() }
    val requestTextProvider = when (val req = state.request) {
        is SearchRequest.Text -> req.provider
        is SearchRequest.Image -> req.textProvider
    }
    val requestImageProvider = when (val req = state.request) {
        is SearchRequest.Text -> imageProvider
        is SearchRequest.Image -> req.provider
    }
    val requestProviderLabel = when (val req = state.request) {
        is SearchRequest.Text -> req.provider.label
        is SearchRequest.Image -> req.provider.label
    }
    val activeProviderLabel = if (selectedTab == ResultTab.IMAGES) requestImageProvider.label else requestProviderLabel
    val activePaginationSupported = if (selectedTab == ResultTab.IMAGES) {
        requestImageProvider.supportsPagination
    } else {
        requestTextProvider.supportsPagination
    }
    fun emptyMessage(providerLabel: String, providerName: String): String {
        val detail = when (providerName) {
            SearchProvider.GOOGLE.label, SearchProvider.YANDEX.label ->
                appStrings.translate("No results; it may be a verification/captcha page or a block. Try another provider.")
            SearchProvider.STARTPAGE.label ->
                appStrings.translate("No results; it may have blocked the request. Try another provider.")
            SearchProvider.MOJEEK.label ->
                appStrings.translate("No results; automated requests may be blocked. Try another provider.")
            else -> appStrings.translate("No results. Try another provider.")
        }
        return "$providerLabel: $detail"
    }
    val isGoogleText = requestTextProvider == SearchProvider.GOOGLE
    val googleNotice = isGoogleText && state.textResults.isNotEmpty() && state.textResults.all {
        it.url.contains("news.google.com", ignoreCase = true) ||
            it.url.contains("books.google.com", ignoreCase = true)
    }
    val query = state.request.query
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight)
            .onSizeChanged { panelHeightPx = it.height }
            .graphicsLayer { translationY = animatedDragY },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 12.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val maxDrag = (panelHeightPx * 0.5f).coerceAtLeast(1f)
                                dragY = (dragY + dragAmount).coerceIn(0f, maxDrag)
                            },
                            onDragEnd = {
                                if (dragY > closeThreshold) onClose()
                                dragY = 0f
                            },
                            onDragCancel = {
                                dragY = 0f
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            RoundedCornerShape(50),
                        ),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = query.ifBlank { appStrings.translate("Búsqueda de imagen") },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = activeProviderLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (googleNotice) {
                        Text(
                            text = appStrings.translate("Results are from Google News/Books. Use Open to open Google web in the browser."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = appStrings.translate("Cerrar resultados"), modifier = Modifier.size(20.dp))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ResultTab.entries.forEach { tab ->
                    val selected = tab == selectedTab
                    val bg by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        label = "tab_bg",
                    )
                    val fg by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "tab_fg",
                    )
                    Surface(
                        onClick = { onTabSelected(tab) },
                        shape = RoundedCornerShape(50),
                        color = bg,
                        contentColor = fg,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = appStrings.translate(tab.label),
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 9.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (selectedTab == ResultTab.ALL) {
                    val imageTitle = "${appStrings.translate("Imágenes")} · ${requestImageProvider.label}"
                    SectionTitle(imageTitle)
                    when {
                        state.imagesLoading -> LoadingRow(reducedMotion)
                        state.imagesLoaded && state.imageResults.isNotEmpty() -> {
                            val preview = allImagesPreview(state.imageResults)
                            ImageResultsRow(
                                items = preview.items,
                                onOpenUrl = onOpenUrl,
                                showSeeMore = preview.showSeeMore,
                                onSeeMore = onSeeMoreImages,
                            )
                        }
                        state.imagesLoaded && state.imageResults.isEmpty() -> Text(
                            text = emptyMessage(requestImageProvider.label, requestImageProvider.label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    if (state.request.query.isNotBlank()) {
                        if (state.loading) {
                            LoadingRow(reducedMotion)
                        } else if (state.textResults.isEmpty()) {
                            Text(
                                text = emptyMessage(requestTextProvider.label, requestTextProvider.label),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        } else {
                            state.textResults.forEach { item ->
                                TextResultCard(item = item, onClick = { onOpenUrl(item.url) })
                            }
                            when {
                                state.textMoreLoading -> LoadingRow(reducedMotion)
                                !activePaginationSupported -> Text(
                                    text = appStrings.translate("This provider does not support pagination."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                state.textHasMore -> TextButton(
                                    onClick = onLoadMoreText,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(appStrings.translate("Load more"))
                                }
                            }
                        }
                    }
                } else {
                    if (state.imagesLoading) {
                        LoadingRow(reducedMotion)
                    } else if (state.imagesLoaded && state.imageResults.isNotEmpty()) {
                        ImageResultsGrid(
                            items = state.imageResults,
                            onOpenUrl = onOpenUrl,
                        )
                        when {
                            state.imagesMoreLoading -> LoadingRow(reducedMotion, Modifier.fillMaxWidth())
                            !activePaginationSupported -> Text(
                                text = appStrings.translate("This provider does not support pagination."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            state.imagesHasMore -> TextButton(
                                onClick = onLoadMoreImages,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(appStrings.translate("Load more"))
                            }
                        }
                    } else if (state.imagesLoaded && state.imageResults.isEmpty()) {
                        Text(
                            text = emptyMessage(requestImageProvider.label, requestImageProvider.label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }

                if (state.textResults.isNotEmpty() || state.imagesLoaded) {
                    TextButton(
                        onClick = {
                            if (selectedTab == ResultTab.IMAGES) onOpenImageInBrowser() else onOpenInBrowser()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(appStrings.translate("Abrir") + " · $activeProviderLabel")
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingRow(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.padding(vertical = 8.dp),
    ) {
        if (reducedMotion) {
            Icon(Icons.Rounded.HourglassTop, null, tint = MaterialTheme.colorScheme.primary)
        } else {
            LoadingIndicator(modifier = Modifier.size(28.dp), color = MaterialTheme.colorScheme.primary)
        }
        Text(
            text = LocalAppStrings.current.translate("Buscando…"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private const val ALL_IMAGES_MAX = 8

internal data class AllImagesPreview(
    val items: List<ImageResultItem>,
    val showSeeMore: Boolean,
)

internal fun allImagesPreview(images: List<ImageResultItem>): AllImagesPreview {
    val visible = images.take(ALL_IMAGES_MAX)
    return AllImagesPreview(visible, images.size >= ALL_IMAGES_MAX)
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ImageResultsGrid(
    items: List<ImageResultItem>,
    onOpenUrl: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { item ->
                    ImageResultCard(
                        item = item,
                        onClick = { onOpenUrl(item.pageUrl.ifBlank { item.imageUrl }) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ImageResultsRow(
    items: List<ImageResultItem>,
    onOpenUrl: (String) -> Unit,
    showSeeMore: Boolean,
    onSeeMore: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            ImageResultCard(
                item = item,
                onClick = { onOpenUrl(item.pageUrl.ifBlank { item.imageUrl }) },
                modifier = Modifier.width(136.dp),
                compact = true,
            )
        }
        if (showSeeMore) {
            Surface(
                onClick = onSeeMore,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = LocalAppStrings.current.translate("See more"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        modifier = Modifier.padding(6.dp),
                    )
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
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.snippet.isNotBlank()) {
            Text(
                text = item.snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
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
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, key1 = item.thumbnailUrl) {
        value = SearchClient.loadThumbnail(item.thumbnailUrl)
    }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 96.dp else 148.dp)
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
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title.ifBlank { item.source.ifBlank { LocalAppStrings.current.translate("Imagen") } },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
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
}
