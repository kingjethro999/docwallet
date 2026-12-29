package com.instantdocs.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.instantdocs.app.DocItem
import com.instantdocs.app.preview.DocumentFormatResolver
import com.instantdocs.app.preview.DocxBlock
import com.instantdocs.app.preview.DocxParser
import com.instantdocs.app.preview.DocxTextRun
import com.instantdocs.app.preview.PdfPageCache
import com.instantdocs.app.preview.PlainTextReader
import com.instantdocs.app.scanner.computeFitRect
import com.instantdocs.app.search.OcrWordBox
import com.instantdocs.app.search.SearchNormalizer
import com.instantdocs.app.ui.components.AppleActivityIndicator
import com.instantdocs.app.ui.components.AppleContentUnavailable
import com.instantdocs.app.ui.components.AppleHairlineDivider
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleRadii
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local-file Image renderer backed by Coil 3 (no network artifact) with
 * pinch-to-zoom, double-tap zoom, rubber-band pan bounds, and optional OCR
 * match highlight boxes.
 */
@Composable
fun ImageDocumentRenderer(
    file: File,
    contentDescription: String,
    onToggleChrome: () -> Unit,
    modifier: Modifier = Modifier,
    highlightBoxes: List<OcrWordBox> = emptyList(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reduceMotion = AppleTheme.reduceMotion
    val accent = AppleTheme.colors.accent

    val scale = remember(file.absolutePath) { Animatable(1f) }
    val offsetX = remember(file.absolutePath) { Animatable(0f) }
    val offsetY = remember(file.absolutePath) { Animatable(0f) }
    var imageDims by remember(file.absolutePath) { mutableStateOf<Pair<Int, Int>?>(null) }

    val imageRequest =
        remember(file.absolutePath, file.lastModified()) {
            ImageRequest
                .Builder(context)
                .data(file)
                .listener(
                    onSuccess = { _, result ->
                        val img = result.image
                        if (img.width > 0 && img.height > 0) {
                            imageDims = img.width to img.height
                        }
                    },
                ).build()
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .pointerInput(file.absolutePath) {
                    detectTapGestures(
                        onTap = { onToggleChrome() },
                        onDoubleTap = {
                            scope.launch {
                                if (scale.value > 1.05f) {
                                    if (reduceMotion) {
                                        scale.snapTo(1f)
                                        offsetX.snapTo(0f)
                                        offsetY.snapTo(0f)
                                    } else {
                                        launch { scale.animateTo(1f, AppleMotion.standardSpring()) }
                                        launch { offsetX.animateTo(0f, AppleMotion.standardSpring()) }
                                        launch { offsetY.animateTo(0f, AppleMotion.standardSpring()) }
                                    }
                                } else {
                                    if (reduceMotion) {
                                        scale.snapTo(2.5f)
                                    } else {
                                        scale.animateTo(2.5f, AppleMotion.sheetSpring())
                                    }
                                }
                            }
                        },
                    )
                }.pointerInput(file.absolutePath) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale.value * zoom).coerceIn(0.92f, 5f)
                        val maxX = ((size.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                        val maxY = ((size.height * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                        val rawX = offsetX.value + pan.x
                        val rawY = offsetY.value + pan.y
                        val rubberX = rubberBand(rawX, maxX)
                        val rubberY = rubberBand(rawY, maxY)
                        scope.launch {
                            scale.snapTo(nextScale)
                            if (nextScale <= 1.01f) {
                                offsetX.snapTo(0f)
                                offsetY.snapTo(0f)
                            } else {
                                offsetX.snapTo(rubberX)
                                offsetY.snapTo(rubberY)
                            }
                        }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        LaunchedEffect(scale.isRunning) {
            if (!scale.isRunning && scale.value < 1f) {
                scale.animateTo(1f, AppleMotion.sheetSpring())
            }
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        translationX = offsetX.value
                        translationY = offsetY.value
                    },
        ) {
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            val dims = imageDims
            if (highlightBoxes.isNotEmpty() && dims != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val fit = computeFitRect(size.width, size.height, dims.first, dims.second)
                    drawHighlightBoxes(highlightBoxes, fit.left, fit.top, fit.width, fit.height, accent)
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHighlightBoxes(
    boxes: List<OcrWordBox>,
    originX: Float,
    originY: Float,
    areaW: Float,
    areaH: Float,
    accent: Color,
) {
    for (b in boxes) {
        val x = originX + b.left * areaW
        val y = originY + b.top * areaH
        val w = ((b.right - b.left) * areaW).coerceAtLeast(4f)
        val h = ((b.bottom - b.top) * areaH).coerceAtLeast(4f)
        drawRoundRect(
            color = accent.copy(alpha = 0.24f),
            topLeft = Offset(x, y),
            size = Size(w, h),
            cornerRadius = CornerRadius(4f, 4f),
        )
        drawRoundRect(
            color = accent,
            topLeft = Offset(x, y),
            size = Size(w, h),
            cornerRadius = CornerRadius(4f, 4f),
            style = Stroke(width = 2.5f),
        )
    }
}

private fun rubberBand(
    value: Float,
    maxAbs: Float,
): Float =
    when {
        value > maxAbs -> maxAbs + (value - maxAbs) * 0.25f
        value < -maxAbs -> -maxAbs + (value + maxAbs) * 0.25f
        else -> value
    }

/**
 * Zero-wait native PDF renderer using PdfPageCache (PdfRenderer + LruCache + mutex).
 * Renders Page 1 (or [initialPage]) immediately, prefetches currentPage +/- 1,
 * draws optional search highlight boxes, and fades the page pill when idle.
 */
@Composable
fun PdfDocumentRenderer(
    file: File,
    title: String,
    topBarInsetPadding: Dp,
    bottomBarInsetPadding: Dp,
    onScrolledChange: (Boolean) -> Unit,
    onToggleChrome: () -> Unit,
    modifier: Modifier = Modifier,
    initialPage: Int = 1,
    highlightBoxes: List<OcrWordBox> = emptyList(),
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val pageCache = remember(file.absolutePath, file.lastModified()) { PdfPageCache(file) }
    DisposableEffect(pageCache) {
        onDispose { pageCache.close() }
    }

    if (!pageCache.isOpen) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppleContentUnavailable(
                icon = AppleSymbols.DocText,
                title = "Cannot Display PDF",
                description = "This PDF could not be rendered on this device.",
            )
        }
        return
    }

    val startIndex = (initialPage - 1).coerceIn(0, (pageCache.pageCount - 1).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val scrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12
        }
    }
    LaunchedEffect(scrolled) { onScrolledChange(scrolled) }

    val currentPage by remember {
        derivedStateOf { listState.firstVisibleItemIndex.coerceIn(0, (pageCache.pageCount - 1).coerceAtLeast(0)) }
    }
    var showPagePill by remember { mutableStateOf(pageCache.pageCount > 1) }

    LaunchedEffect(currentPage, listState.isScrollInProgress) {
        if (pageCache.pageCount > 1) {
            showPagePill = true
            if (!listState.isScrollInProgress) {
                delay(1800L)
                showPagePill = false
            }
        }
    }

    var zoomScale by remember(file.absolutePath) { mutableFloatStateOf(1f) }
    var zoomOffsetX by remember(file.absolutePath) { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.systemGroupedBackground)
                .pointerInput(file.absolutePath) {
                    detectTapGestures(
                        onTap = { onToggleChrome() },
                        onDoubleTap = {
                            if (zoomScale > 1.05f) {
                                zoomScale = 1f
                                zoomOffsetX = 0f
                            } else {
                                zoomScale = 2f
                            }
                        },
                    )
                }.pointerInput(file.absolutePath) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (zoomScale * zoom).coerceIn(1f, 3.5f)
                        zoomScale = next
                        zoomOffsetX =
                            if (next <= 1.02f) {
                                0f
                            } else {
                                val maxShift = (size.width * (next - 1f)) / 2f
                                (zoomOffsetX + pan.x).coerceIn(-maxShift, maxShift)
                            }
                    }
                },
    ) {
        val horizontalMargin = 12.dp
        val targetWidthPx =
            with(density) {
                (maxWidth - horizontalMargin * 2).toPx().toInt().coerceIn(360, 1800)
            }

        LaunchedEffect(currentPage, targetWidthPx) {
            pageCache.prefetchAround(scope, currentPage, targetWidthPx)
        }

        LazyColumn(
            state = listState,
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoomScale
                        scaleY = zoomScale
                        translationX = zoomOffsetX
                    },
            contentPadding =
                PaddingValues(
                    start = horizontalMargin,
                    end = horizontalMargin,
                    top = topBarInsetPadding + 12.dp,
                    bottom = bottomBarInsetPadding + 20.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(pageCache.pageCount, key = { it }) { pageIndex ->
                val aspect by produceState(initialValue = 0.72f, pageCache, pageIndex) {
                    value = pageCache.pageAspectRatio(pageIndex)
                }
                val bmp by produceState<Bitmap?>(
                    initialValue = pageCache.getCachedPage(pageIndex),
                    pageCache,
                    pageIndex,
                    targetWidthPx,
                ) {
                    value = pageCache.renderPage(pageIndex, targetWidthPx)
                }

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect.coerceIn(0.45f, 2.2f))
                            .shadow(elevation = 3.dp, shape = RoundedCornerShape(6.dp), clip = false)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White),
                    contentAlignment = Alignment.Center,
                ) {
                    val pageBmp = bmp
                    if (pageBmp != null && !pageBmp.isRecycled) {
                        Image(
                            bitmap = pageBmp.asImageBitmap(),
                            contentDescription = "$title, page ${pageIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (pageIndex == startIndex && highlightBoxes.isNotEmpty()) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawHighlightBoxes(highlightBoxes, 0f, 0f, size.width, size.height, colors.accent)
                            }
                        }
                    } else {
                        AppleActivityIndicator(color = Color(0xFF8E8E93), size = 22.dp)
                    }
                }
            }
        }

        // Floating translucent Apple page counter pill
        if (pageCache.pageCount > 1) {
            AnimatedVisibility(
                visible = showPagePill,
                enter = fadeIn(tween(if (reduceMotion) 0 else 160)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 280)),
                modifier =
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp, top = topBarInsetPadding + 12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .clip(AppleRadii.pill)
                            .background(colors.barChrome)
                            .border(AppleSpacing.hairline, colors.separator, AppleRadii.pill)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${currentPage + 1} of ${pageCache.pageCount}",
                        style = typography.caption1.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.label,
                    )
                }
            }
        }
    }
}

/**
 * 100% native streaming OOXML (.docx) renderer with zero WebView usage.
 * Appends parsed block batches progressively via Flow so initial text shows fast.
 */
@Composable
fun DocxDocumentRenderer(
    file: File,
    topBarInsetPadding: Dp,
    bottomBarInsetPadding: Dp,
    onScrolledChange: (Boolean) -> Unit,
    onOpenExternally: () -> Unit,
    modifier: Modifier = Modifier,
    highlightQuery: String? = null,
) {
    val blocks = remember(file.absolutePath, file.lastModified()) { mutableStateListOf<DocxBlock>() }
    var loading by remember(file.absolutePath, file.lastModified()) { mutableStateOf(true) }
    var failed by remember(file.absolutePath, file.lastModified()) { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath, file.lastModified()) {
        blocks.clear()
        loading = true
        failed = false
        try {
            DocxParser.streamBlocks(file, batchSize = 12).collect { batch ->
                blocks.addAll(batch)
                loading = false
            }
            loading = false
        } catch (_: Exception) {
            loading = false
            failed = blocks.isEmpty()
        }
    }

    when {
        failed || (!loading && blocks.isEmpty()) -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppleContentUnavailable(
                    icon = AppleSymbols.DocText,
                    title = "Preview Unavailable",
                    description = "This Word document could not be parsed offline. Open it in another app.",
                    actionLabel = "Open With...",
                    onAction = onOpenExternally,
                )
            }
        }
        loading && blocks.isEmpty() -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                AppleActivityIndicator(color = AppleTheme.colors.secondaryLabel, size = 26.dp)
            }
        }
        else -> {
            DocxBlocksView(
                blocks = blocks,
                topBarInsetPadding = topBarInsetPadding,
                bottomBarInsetPadding = bottomBarInsetPadding,
                onScrolledChange = onScrolledChange,
                highlightQuery = highlightQuery,
                modifier = modifier,
            )
        }
    }
}

@Composable
fun DocxBlocksView(
    blocks: List<DocxBlock>,
    modifier: Modifier = Modifier,
    topBarInsetPadding: Dp = 0.dp,
    bottomBarInsetPadding: Dp = 0.dp,
    onScrolledChange: (Boolean) -> Unit = {},
    highlightQuery: String? = null,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val listState = rememberLazyListState()
    val highlightTerms =
        remember(highlightQuery) {
            highlightQuery
                ?.takeIf { it.isNotBlank() }
                ?.let { SearchNormalizer.parseQuery(it).rawHighlightTerms }
                .orEmpty()
        }
    val scrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12
        }
    }
    LaunchedEffect(scrolled) { onScrolledChange(scrolled) }

    SelectionContainer(modifier = modifier.fillMaxSize().background(colors.systemBackground)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = topBarInsetPadding + 16.dp,
                    bottom = bottomBarInsetPadding + 32.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(blocks, key = { idx, _ -> idx }) { _, block ->
                when (block) {
                    is DocxBlock.HeadingBlock -> {
                        val style =
                            when (block.level) {
                                1 -> typography.title1
                                2 -> typography.title2
                                3 -> typography.title3
                                else -> typography.headline
                            }
                        Text(
                            text = buildStyledText(block.runs, highlightTerms, colors.accent, colors.accentSoft),
                            style = style,
                            color = colors.label,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                        )
                    }
                    is DocxBlock.ParagraphBlock -> {
                        if (block.listPrefix != null) {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(start = (block.indentLevel * 16).dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    text = block.listPrefix,
                                    style = typography.body,
                                    color = colors.accent,
                                    modifier = Modifier.width(22.dp),
                                )
                                Text(
                                    text =
                                        buildStyledText(
                                            block.runs,
                                            highlightTerms,
                                            colors.accent,
                                            colors.accentSoft,
                                        ),
                                    style = typography.body,
                                    color = colors.label,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        } else {
                            Text(
                                text = buildStyledText(block.runs, highlightTerms, colors.accent, colors.accentSoft),
                                style = typography.body,
                                color = colors.label,
                            )
                        }
                    }
                    is DocxBlock.TableBlock -> {
                        DocxTableView(
                            block = block,
                            highlightTerms = highlightTerms,
                            highlightColor = colors.accent,
                            highlightBg = colors.accentSoft,
                        )
                    }
                    is DocxBlock.ImageBlock -> {
                        DocxEmbeddedImageView(block = block)
                    }
                }
            }
        }
    }
}

@Composable
private fun DocxTableView(
    block: DocxBlock.TableBlock,
    highlightTerms: List<String>,
    highlightColor: Color,
    highlightBg: Color,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val maxCols = block.rows.maxOfOrNull { it.size } ?: 1
    val scrollNeeded = maxCols > 3

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(AppleRadii.grouped)
                .border(AppleSpacing.hairline, colors.separator, AppleRadii.grouped)
                .background(colors.secondarySystemGroupedBackground)
                .then(if (scrollNeeded) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
    ) {
        block.rows.forEachIndexed { rowIdx, row ->
            Row(
                modifier =
                    Modifier
                        .then(if (scrollNeeded) Modifier else Modifier.fillMaxWidth())
                        .background(
                            if (rowIdx == 0) colors.tertiarySystemFill else Color.Transparent,
                        ),
            ) {
                row.forEachIndexed { colIdx, cellRuns ->
                    val cellModifier =
                        if (scrollNeeded) {
                            Modifier.width(128.dp)
                        } else {
                            Modifier.weight(1f)
                        }
                    Box(
                        modifier =
                            cellModifier
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = buildStyledText(cellRuns, highlightTerms, highlightColor, highlightBg),
                            style =
                                if (rowIdx == 0) {
                                    typography.footnote.copy(fontWeight = FontWeight.SemiBold)
                                } else {
                                    typography.footnote
                                },
                            color = colors.label,
                        )
                    }
                    if (colIdx < row.lastIndex) {
                        Box(
                            modifier =
                                Modifier
                                    .width(AppleSpacing.hairline)
                                    .height(34.dp)
                                    .background(colors.separator),
                        )
                    }
                }
            }
            if (rowIdx < block.rows.lastIndex) {
                AppleHairlineDivider()
            }
        }
    }
}

@Composable
private fun DocxEmbeddedImageView(block: DocxBlock.ImageBlock) {
    val bitmap by produceState<Bitmap?>(null, block.mediaPath) {
        value =
            withContext(Dispatchers.IO) {
                try {
                    BitmapFactory.decodeByteArray(block.bytes, 0, block.bytes.size)
                } catch (_: OutOfMemoryError) {
                    null
                }
            }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = block.contentDescription,
            contentScale = ContentScale.Fit,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(AppleRadii.grouped)
                    .border(AppleSpacing.hairline, AppleTheme.colors.separator, AppleRadii.grouped),
        )
    }
}

private fun buildStyledText(
    runs: List<DocxTextRun>,
    highlightTerms: List<String> = emptyList(),
    highlightColor: Color = Color.Unspecified,
    highlightBg: Color = Color.Unspecified,
): AnnotatedString =
    buildAnnotatedString {
        runs.forEach { run ->
            val start = length
            append(run.text)
            val end = length
            if (run.bold || run.italic || run.underline) {
                addStyle(
                    style =
                        SpanStyle(
                            fontWeight = if (run.bold) FontWeight.Bold else null,
                            fontStyle = if (run.italic) FontStyle.Italic else null,
                            textDecoration = if (run.underline) TextDecoration.Underline else null,
                        ),
                    start = start,
                    end = end,
                )
            }
        }
        if (highlightTerms.isNotEmpty() && highlightColor != Color.Unspecified) {
            val fullText = toString()
            for (r in SearchNormalizer.findHighlightRanges(fullText, highlightTerms)) {
                addStyle(
                    style =
                        SpanStyle(
                            color = highlightColor,
                            background = highlightBg,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    start = r.first,
                    end = (r.last + 1).coerceAtMost(fullText.length),
                )
            }
        }
    }

/** Progressive plain-text & code renderer with Dynamic Type, monospace toggle, and search highlights. */
@Composable
fun PlainTextDocumentRenderer(
    file: File,
    monospace: Boolean,
    topBarInsetPadding: Dp,
    bottomBarInsetPadding: Dp,
    onScrolledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    highlightQuery: String? = null,
) {
    val lines = remember(file.absolutePath, file.lastModified()) { mutableStateListOf<String>() }
    var loading by remember(file.absolutePath, file.lastModified()) { mutableStateOf(true) }

    LaunchedEffect(file.absolutePath, file.lastModified()) {
        lines.clear()
        loading = true
        runCatching {
            PlainTextReader.streamLines(file, batchSize = 60).collect { batch ->
                lines.addAll(batch)
                loading = false
            }
        }
        loading = false
    }

    if (loading && lines.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppleActivityIndicator(color = AppleTheme.colors.secondaryLabel, size = 26.dp)
        }
    } else if (lines.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppleContentUnavailable(
                icon = AppleSymbols.DocText,
                title = "Empty File",
                description = "This text file has no content to display.",
            )
        }
    } else {
        PlainTextLinesView(
            lines = lines,
            monospace = monospace,
            topBarInsetPadding = topBarInsetPadding,
            bottomBarInsetPadding = bottomBarInsetPadding,
            onScrolledChange = onScrolledChange,
            highlightQuery = highlightQuery,
            modifier = modifier,
        )
    }
}

@Composable
fun PlainTextLinesView(
    lines: List<String>,
    monospace: Boolean,
    modifier: Modifier = Modifier,
    topBarInsetPadding: Dp = 0.dp,
    bottomBarInsetPadding: Dp = 0.dp,
    onScrolledChange: (Boolean) -> Unit = {},
    highlightQuery: String? = null,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val listState = rememberLazyListState()
    val highlightTerms =
        remember(highlightQuery) {
            highlightQuery
                ?.takeIf { it.isNotBlank() }
                ?.let { SearchNormalizer.parseQuery(it).rawHighlightTerms }
                .orEmpty()
        }
    val scrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 12
        }
    }
    LaunchedEffect(scrolled) { onScrolledChange(scrolled) }

    val baseStyle =
        if (monospace) {
            typography.footnote.copy(fontFamily = FontFamily.Monospace)
        } else {
            typography.body
        }

    SelectionContainer(modifier = modifier.fillMaxSize().background(colors.systemBackground)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topBarInsetPadding + 16.dp,
                    bottom = bottomBarInsetPadding + 32.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (monospace) 2.dp else 4.dp),
        ) {
            itemsIndexed(lines, key = { idx, _ -> idx }) { _, line ->
                val textContent = line.ifEmpty { " " }
                val annotated =
                    if (highlightTerms.isNotEmpty()) {
                        buildAnnotatedString {
                            append(textContent)
                            for (r in SearchNormalizer.findHighlightRanges(textContent, highlightTerms)) {
                                addStyle(
                                    SpanStyle(
                                        color = colors.accent,
                                        background = colors.accentSoft,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    start = r.first,
                                    end = (r.last + 1).coerceAtMost(textContent.length),
                                )
                            }
                        }
                    } else {
                        AnnotatedString(textContent)
                    }
                Text(
                    text = annotated,
                    style = baseStyle,
                    color = colors.label,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Apple HIG ContentUnavailableView fallback for unsupported binary formats. */
@Composable
fun UnsupportedDocumentRenderer(
    doc: DocItem,
    fileSizeBytes: Long,
    onOpenExternally: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typeLabel = DocumentFormatResolver.friendlyTypeLabel(doc.mime, doc.fileName)
    val sizeLabel = DocumentFormatResolver.formatFileSize(fileSizeBytes)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(AppleTheme.colors.systemGroupedBackground),
        contentAlignment = Alignment.Center,
    ) {
        AppleContentUnavailable(
            icon = AppleSymbols.DocText,
            title = doc.title,
            description = "$typeLabel · $sizeLabel\nThis format cannot be previewed inside Docs.",
            actionLabel = "Open With...",
            onAction = onOpenExternally,
        )
    }
}
