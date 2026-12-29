package com.instantdocs.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.instantdocs.app.scanner.NormalizedQuad
import com.instantdocs.app.scanner.OpenCvEngine
import com.instantdocs.app.scanner.PdfBundler
import com.instantdocs.app.scanner.ScanFilter
import com.instantdocs.app.scanner.approxEquals
import com.instantdocs.app.scanner.clampCornerMove
import com.instantdocs.app.scanner.clampEdgeMove
import com.instantdocs.app.scanner.computeFitRect
import com.instantdocs.app.scanner.decodeOrientedBitmap
import com.instantdocs.app.scanner.distanceToSegment
import com.instantdocs.app.scanner.lerpQuad
import com.instantdocs.app.scanner.rotateBitmapQuarterTurns
import com.instantdocs.app.ui.components.AppleActivityIndicator
import com.instantdocs.app.ui.components.AppleHairlineDivider
import com.instantdocs.app.ui.components.AppleNavTextButton
import com.instantdocs.app.ui.components.appleImmediatePress
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleRadii
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.roundToInt

data class ScannedPage(
    val id: String,
    val rawFile: File,
    val quad: NormalizedQuad = NormalizedQuad.DefaultInset,
    val detectedQuad: NormalizedQuad? = null,
    val rotationQuarterTurns: Int = 0,
    val filter: ScanFilter = ScanFilter.MagicEnhance,
    val autoDetectedOnce: Boolean = false,
)

private enum class ScanEditorStage {
    Crop,
    Review,
}

/**
 * Apple HIG Document Scanner workspace with two stages:
 * 1. Interactive 4-point "line crop" perspective editor with mandatory auto-corner
 *    detection and a circular magnifying loupe while dragging handles.
 * 2. Non-destructive filter preview and multi-page PDF bundling review.
 */
@Composable
fun ScanEditorScreen(
    pages: List<ScannedPage>,
    allowAddPage: Boolean,
    onPagesChange: (List<ScannedPage>) -> Unit,
    onAddPageClick: () -> Unit,
    onCancel: () -> Unit,
    onCompleted: (outputFile: File, mime: String, pageCount: Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val reduceMotion = AppleTheme.reduceMotion

    var currentIndex by remember(pages.size) {
        mutableIntStateOf((pages.size - 1).coerceAtLeast(0))
    }
    var stage by remember { mutableStateOf(ScanEditorStage.Crop) }
    var exporting by remember { mutableStateOf(false) }

    val activePage = pages.getOrNull(currentIndex) ?: return

    // Load a fast <= 1200px proxy so the photo shows immediately at 60fps.
    val baseProxyBitmap by produceState<Bitmap?>(null, activePage.rawFile.absolutePath) {
        value = withContext(Dispatchers.IO) { decodeOrientedBitmap(activePage.rawFile, maxDim = 1200) }
    }

    val rotatedProxyBitmap =
        remember(baseProxyBitmap, activePage.rotationQuarterTurns) {
            baseProxyBitmap?.let { rotateBitmapQuarterTurns(it, activePage.rotationQuarterTurns) }
        }

    // Spring-snap quad animation for smooth reveal after auto-corner detection.
    var quadSnapStart by remember(activePage.id) { mutableStateOf(activePage.quad) }
    var quadSnapEnd by remember(activePage.id) { mutableStateOf(activePage.quad) }
    val snapAnim = remember(activePage.id) { Animatable(1f) }
    var displayQuad by remember(activePage.id) { mutableStateOf(activePage.quad) }

    LaunchedEffect(activePage.quad) {
        if (snapAnim.value >= 1f) {
            displayQuad = activePage.quad
        }
    }

    fun updateActivePage(transform: (ScannedPage) -> ScannedPage) {
        val next =
            pages.mapIndexed { idx, item ->
                if (idx == currentIndex) transform(item) else item
            }
        onPagesChange(next)
    }

    suspend fun animateQuadTo(target: NormalizedQuad) {
        quadSnapStart = displayQuad
        quadSnapEnd = target
        if (reduceMotion) {
            displayQuad = target
            snapAnim.snapTo(1f)
            return
        }
        snapAnim.snapTo(0f)
        snapAnim.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium),
        ) {
            displayQuad = lerpQuad(quadSnapStart, quadSnapEnd, value)
        }
    }

    // Mandatory automatic corner detection runs on every newly entered page.
    LaunchedEffect(activePage.id, rotatedProxyBitmap) {
        val bmp = rotatedProxyBitmap ?: return@LaunchedEffect
        if (!activePage.autoDetectedOnce) {
            val result = OpenCvEngine.detectCorners(bmp)
            updateActivePage {
                it.copy(
                    quad = result.quad,
                    detectedQuad = result.quad,
                    autoDetectedOnce = true,
                )
            }
            animateQuadTo(result.quad)
        }
    }

    // Preview warped & filtered proxy for Review stage.
    val reviewPreviewBitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = stage,
        key2 = activePage.id,
        key3 = "${activePage.quad.hashCode()}_${activePage.rotationQuarterTurns}_${activePage.filter}",
    ) {
        if (stage != ScanEditorStage.Review) return@produceState
        val bmp = baseProxyBitmap ?: return@produceState
        value =
            withContext(Dispatchers.Default) {
                val warped =
                    OpenCvEngine.warpPerspective(
                        bitmap = bmp,
                        quad = activePage.quad,
                        rotationQuarterTurns = activePage.rotationQuarterTurns,
                        maxOutputDim = 1200,
                    )
                OpenCvEngine.applyFilter(warped, activePage.filter)
            }
    }

    BackHandler(enabled = !exporting) {
        if (stage == ScanEditorStage.Review) {
            stage = ScanEditorStage.Crop
        } else {
            onCancel()
        }
    }

    fun exportAllPages() {
        if (exporting) return
        exporting = true
        scope.launch {
            val capturesDir = File(context.cacheDir, "captures").apply { mkdirs() }
            val result =
                withContext(Dispatchers.Default) {
                    val tempPageFiles = mutableListOf<File>()
                    try {
                        pages.forEachIndexed { idx, page ->
                            val full = decodeOrientedBitmap(page.rawFile, maxDim = 3200) ?: return@forEachIndexed
                            val warped =
                                OpenCvEngine.warpPerspective(
                                    bitmap = full,
                                    quad = page.quad,
                                    rotationQuarterTurns = page.rotationQuarterTurns,
                                    maxOutputDim = 3200,
                                )
                            if (warped !== full) full.recycle()
                            val filtered = OpenCvEngine.applyFilter(warped, page.filter)
                            if (filtered !== warped) warped.recycle()

                            val outJpg = File(capturesDir, "processed_${System.currentTimeMillis()}_$idx.jpg")
                            FileOutputStream(outJpg).use { out ->
                                filtered.compress(Bitmap.CompressFormat.JPEG, 92, out)
                            }
                            filtered.recycle()
                            tempPageFiles.add(outJpg)
                        }

                        when {
                            tempPageFiles.isEmpty() -> null
                            tempPageFiles.size == 1 -> Triple(tempPageFiles.first(), "image/jpeg", 1)
                            else -> {
                                val outPdf = File(capturesDir, "scan_bundle_${System.currentTimeMillis()}.pdf")
                                val ok = PdfBundler.exportImageFilesToPdf(tempPageFiles, outPdf, maxPageDim = 2000)
                                tempPageFiles.forEach { runCatching { it.delete() } }
                                if (ok) Triple(outPdf, "application/pdf", tempPageFiles.size) else null
                            }
                        }
                    } catch (_: Throwable) {
                        tempPageFiles.forEach { runCatching { it.delete() } }
                        null
                    }
                }
            exporting = false
            if (result != null) {
                onCompleted(result.first, result.second, result.third)
            }
        }
    }

    when (stage) {
        ScanEditorStage.Crop -> {
            val isFull = displayQuad.approxEquals(NormalizedQuad.FullImage)
            ScanCropStageContent(
                bitmap = rotatedProxyBitmap,
                quad = displayQuad,
                title = if (pages.size > 1) "Page ${currentIndex + 1} of ${pages.size}" else "Adjust Corners",
                isFullImage = isFull,
                onQuadDrag = { next ->
                    if (snapAnim.isRunning) {
                        scope.launch { snapAnim.snapTo(1f) }
                    }
                    displayQuad = next
                    updateActivePage { it.copy(quad = next) }
                },
                onCancel = onCancel,
                onApply = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    stage = ScanEditorStage.Review
                },
                onRotate = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val rotatedQuad = displayQuad.rotated90Clockwise()
                    val nextTurns = (activePage.rotationQuarterTurns + 1) % 4
                    updateActivePage {
                        it.copy(
                            rotationQuarterTurns = nextTurns,
                            quad = rotatedQuad,
                            detectedQuad = it.detectedQuad?.rotated90Clockwise(),
                        )
                    }
                    displayQuad = rotatedQuad
                },
                onAutoDetect = {
                    val bmp = rotatedProxyBitmap ?: return@ScanCropStageContent
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scope.launch {
                        val res = OpenCvEngine.detectCorners(bmp)
                        updateActivePage { it.copy(quad = res.quad, detectedQuad = res.quad) }
                        animateQuadTo(res.quad)
                    }
                },
                onToggleFullImage = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val target =
                        if (isFull) {
                            activePage.detectedQuad ?: NormalizedQuad.DefaultInset
                        } else {
                            NormalizedQuad.FullImage
                        }
                    updateActivePage { it.copy(quad = target) }
                    scope.launch { animateQuadTo(target) }
                },
            )
        }
        ScanEditorStage.Review -> {
            ScanReviewStageContent(
                previewBitmap = reviewPreviewBitmap,
                pages = pages,
                currentIndex = currentIndex,
                selectedFilter = activePage.filter,
                allowAddPage = allowAddPage,
                exporting = exporting,
                onSelectPage = { index ->
                    currentIndex = index.coerceIn(0, pages.lastIndex)
                },
                onRemovePage = { index ->
                    if (pages.size <= 1) return@ScanReviewStageContent
                    val updated = pages.filterIndexed { i, _ -> i != index }
                    currentIndex = currentIndex.coerceAtMost(updated.lastIndex)
                    onPagesChange(updated)
                },
                onSelectFilter = { filter ->
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    updateActivePage { it.copy(filter = filter) }
                },
                onEditCrop = { stage = ScanEditorStage.Crop },
                onRotate = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    updateActivePage {
                        it.copy(
                            rotationQuarterTurns = (it.rotationQuarterTurns + 1) % 4,
                            quad = it.quad.rotated90Clockwise(),
                            detectedQuad = it.detectedQuad?.rotated90Clockwise(),
                        )
                    }
                },
                onAddPage = onAddPageClick,
                onSave = { exportAllPages() },
            )
        }
    }
}

@Composable
fun ScanCropStageContent(
    bitmap: Bitmap?,
    quad: NormalizedQuad,
    title: String,
    isFullImage: Boolean,
    onQuadDrag: (NormalizedQuad) -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    onRotate: () -> Unit,
    onAutoDetect: () -> Unit,
    onToggleFullImage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current

    var activeCorner by remember { mutableStateOf<Int?>(null) }
    var activeEdge by remember { mutableStateOf<Int?>(null) }
    var dragFingerPos by remember { mutableStateOf(Offset.Zero) }
    val latestQuad by rememberUpdatedState(quad)
    val latestOnQuadDrag by rememberUpdatedState(onQuadDrag)
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        // Top translucent bar
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xE61C1C1E))
                    .statusBarsPadding()
                    .heightIn(min = AppleSpacing.navBarHeight)
                    .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppleNavTextButton(label = "Cancel", onClick = onCancel, tint = Color.White)
            Text(
                text = title,
                style = typography.headline,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AppleNavTextButton(
                label = "Apply",
                onClick = onApply,
                emphasized = true,
                tint = colors.accent,
            )
        }
        AppleHairlineDivider(color = Color.White.copy(alpha = 0.14f))

        // Interactive 4-point perspective crop canvas
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null && imageBitmap != null) {
                Canvas(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .pointerInput(bitmap.width, bitmap.height) {
                                val cornerRadiusPx = with(density) { 56.dp.toPx() }
                                val edgeRadiusPx = with(density) { 36.dp.toPx() }
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val fit =
                                        computeFitRect(
                                            containerW = size.width.toFloat(),
                                            containerH = size.height.toFloat(),
                                            imageW = bitmap.width,
                                            imageH = bitmap.height,
                                        )
                                    val startQuad = latestQuad
                                    val startPts =
                                        startQuad.asList().map { p ->
                                            fit.toCanvas(p).let { Offset(it.first, it.second) }
                                        }

                                    var pickedCorner: Int? = null
                                    var bestCornerDist = cornerRadiusPx
                                    startPts.forEachIndexed { idx, pt ->
                                        val d = hypot(down.position.x - pt.x, down.position.y - pt.y)
                                        if (d <= bestCornerDist) {
                                            bestCornerDist = d
                                            pickedCorner = idx
                                        }
                                    }

                                    var pickedEdge: Int? = null
                                    if (pickedCorner == null) {
                                        var bestEdgeDist = edgeRadiusPx
                                        for (i in 0 until 4) {
                                            val a = startPts[i]
                                            val b = startPts[(i + 1) % 4]
                                            val d =
                                                distanceToSegment(
                                                    down.position.x,
                                                    down.position.y,
                                                    a.x,
                                                    a.y,
                                                    b.x,
                                                    b.y,
                                                )
                                            if (d <= bestEdgeDist) {
                                                bestEdgeDist = d
                                                pickedEdge = i
                                            }
                                        }
                                    }

                                    if (pickedCorner == null && pickedEdge == null) {
                                        return@awaitEachGesture
                                    }

                                    down.consume()
                                    activeCorner = pickedCorner
                                    activeEdge = pickedEdge
                                    dragFingerPos = down.position
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                                    val startNorm = fit.toNormalized(down.position.x, down.position.y)
                                    var workingQuad = startQuad
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            change.consume()
                                            dragFingerPos = change.position
                                            val curNorm = fit.toNormalized(change.position.x, change.position.y)
                                            if (pickedCorner != null) {
                                                val clamped = clampCornerMove(workingQuad, pickedCorner, curNorm)
                                                if (clamped != workingQuad) {
                                                    workingQuad = clamped
                                                    latestOnQuadDrag(clamped)
                                                }
                                            } else if (pickedEdge != null) {
                                                val clamped =
                                                    clampEdgeMove(
                                                        startQuad,
                                                        pickedEdge,
                                                        curNorm.x - startNorm.x,
                                                        curNorm.y - startNorm.y,
                                                    )
                                                if (clamped != workingQuad) {
                                                    workingQuad = clamped
                                                    latestOnQuadDrag(clamped)
                                                }
                                            }
                                        }
                                    } finally {
                                        activeCorner = null
                                        activeEdge = null
                                    }
                                }
                            },
                ) {
                    val fit =
                        computeFitRect(
                            containerW = size.width,
                            containerH = size.height,
                            imageW = bitmap.width,
                            imageH = bitmap.height,
                        )
                    drawImage(
                        image = imageBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bitmap.width, bitmap.height),
                        dstOffset = IntOffset(fit.left.roundToInt(), fit.top.roundToInt()),
                        dstSize =
                            IntSize(
                                fit.width.roundToInt().coerceAtLeast(1),
                                fit.height.roundToInt().coerceAtLeast(1),
                            ),
                    )

                    val pts = quad.asList().map { p -> fit.toCanvas(p).let { Offset(it.first, it.second) } }
                    val quadPath =
                        Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            lineTo(pts[1].x, pts[1].y)
                            lineTo(pts[2].x, pts[2].y)
                            lineTo(pts[3].x, pts[3].y)
                            close()
                        }

                    // Dim outside region using even-odd fill.
                    val maskPath =
                        Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(fit.left, fit.top, fit.left + fit.width, fit.top + fit.height))
                            addPath(quadPath)
                        }
                    drawPath(maskPath, Color.Black.copy(alpha = 0.48f))

                    // Connecting lines with crisp halo.
                    val lineStroke = with(density) { 2.5.dp.toPx() }
                    drawPath(
                        path = quadPath,
                        color = Color.White.copy(alpha = 0.85f),
                        style = Stroke(width = lineStroke + 2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = quadPath,
                        color = colors.accent,
                        style = Stroke(width = lineStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )

                    // Highlight active edge and draw midpoint edge grab pills.
                    val edgePillHalf = with(density) { 11.dp.toPx() }
                    val edgePillOuter = with(density) { 6.dp.toPx() }
                    val edgePillInner = with(density) { 3.5.dp.toPx() }
                    for (edgeIdx in 0 until 4) {
                        val a = pts[edgeIdx]
                        val b = pts[(edgeIdx + 1) % 4]
                        val isEdgeActive = activeEdge == edgeIdx
                        if (isEdgeActive) {
                            drawLine(
                                color = colors.accent,
                                start = a,
                                end = b,
                                strokeWidth = with(density) { 4.dp.toPx() },
                                cap = StrokeCap.Round,
                            )
                        }
                        val dx = b.x - a.x
                        val dy = b.y - a.y
                        val len = hypot(dx, dy)
                        if (len > edgePillHalf * 3f) {
                            val ux = dx / len
                            val uy = dy / len
                            val mx = (a.x + b.x) * 0.5f
                            val my = (a.y + b.y) * 0.5f
                            val pStart = Offset(mx - ux * edgePillHalf, my - uy * edgePillHalf)
                            val pEnd = Offset(mx + ux * edgePillHalf, my + uy * edgePillHalf)
                            drawLine(
                                color = Color.Black.copy(alpha = 0.35f),
                                start = pStart,
                                end = pEnd,
                                strokeWidth = edgePillOuter + 2.5f,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = Color.White,
                                start = pStart,
                                end = pEnd,
                                strokeWidth = edgePillOuter,
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                color = colors.accent,
                                start = pStart,
                                end = pEnd,
                                strokeWidth = if (isEdgeActive) edgePillOuter - 1f else edgePillInner,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Circular corner handles.
                    val handleR = with(density) { 11.dp.toPx() }
                    val activeR = with(density) { 14.dp.toPx() }
                    pts.forEachIndexed { idx, center ->
                        val isActive = activeCorner == idx
                        val r = if (isActive) activeR else handleR
                        drawCircle(Color.Black.copy(alpha = 0.35f), r + 3f, center)
                        drawCircle(Color.White, r, center)
                        drawCircle(
                            color = colors.accent,
                            radius = r,
                            center = center,
                            style = Stroke(width = with(density) { 2.5.dp.toPx() }),
                        )
                        if (isActive) {
                            drawCircle(colors.accent, r * 0.36f, center)
                        }
                    }

                    // Circular magnifying loupe offset above finger while dragging a corner.
                    val draggingIdx = activeCorner
                    if (draggingIdx != null) {
                        val cornerNorm = quad.asList()[draggingIdx]
                        val loupeRadius = with(density) { 56.dp.toPx() }
                        val offsetAbove = with(density) { 92.dp.toPx() }
                        val margin = with(density) { 12.dp.toPx() }
                        val loupeX = dragFingerPos.x.coerceIn(loupeRadius + margin, size.width - loupeRadius - margin)
                        val candidateY = dragFingerPos.y - offsetAbove
                        val loupeY =
                            if (candidateY - loupeRadius < margin) {
                                (dragFingerPos.y + offsetAbove).coerceAtMost(size.height - loupeRadius - margin)
                            } else {
                                candidateY
                            }
                        val loupeCenter = Offset(loupeX, loupeY)
                        val loupeCircle =
                            Path().apply {
                                addOval(
                                    Rect(
                                        loupeCenter.x - loupeRadius,
                                        loupeCenter.y - loupeRadius,
                                        loupeCenter.x + loupeRadius,
                                        loupeCenter.y + loupeRadius,
                                    ),
                                )
                            }

                        // Zoomed region sampled directly from proxy bitmap (zero per-frame allocation).
                        val zoomFactor = 2.4f
                        val sampleHalfW = (bitmap.width / (zoomFactor * 2.6f)).roundToInt().coerceAtLeast(16)
                        val sampleHalfH = sampleHalfW
                        val focusX = (cornerNorm.x * bitmap.width).roundToInt()
                        val focusY = (cornerNorm.y * bitmap.height).roundToInt()
                        val srcLeft = (focusX - sampleHalfW).coerceIn(0, (bitmap.width - 1).coerceAtLeast(0))
                        val srcTop = (focusY - sampleHalfH).coerceIn(0, (bitmap.height - 1).coerceAtLeast(0))
                        val srcRight = (focusX + sampleHalfW).coerceIn(srcLeft + 1, bitmap.width)
                        val srcBottom = (focusY + sampleHalfH).coerceIn(srcTop + 1, bitmap.height)

                        drawCircle(Color.Black.copy(alpha = 0.55f), loupeRadius + 4f, loupeCenter)
                        clipPath(loupeCircle) {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(loupeCenter.x - loupeRadius, loupeCenter.y - loupeRadius),
                                size =
                                    androidx.compose.ui.geometry
                                        .Size(loupeRadius * 2f, loupeRadius * 2f),
                            )
                            drawImage(
                                image = imageBitmap,
                                srcOffset = IntOffset(srcLeft, srcTop),
                                srcSize =
                                    IntSize(
                                        (srcRight - srcLeft).coerceAtLeast(1),
                                        (srcBottom - srcTop).coerceAtLeast(1),
                                    ),
                                dstOffset =
                                    IntOffset(
                                        (loupeCenter.x - loupeRadius).roundToInt(),
                                        (loupeCenter.y - loupeRadius).roundToInt(),
                                    ),
                                dstSize =
                                    IntSize(
                                        (loupeRadius * 2f).roundToInt().coerceAtLeast(1),
                                        (loupeRadius * 2f).roundToInt().coerceAtLeast(1),
                                    ),
                            )
                            // Center precision crosshair.
                            val crossLen = with(density) { 10.dp.toPx() }
                            val crossStroke = with(density) { 1.5.dp.toPx() }
                            drawLine(
                                color = colors.accent,
                                start = Offset(loupeCenter.x - crossLen, loupeCenter.y),
                                end = Offset(loupeCenter.x + crossLen, loupeCenter.y),
                                strokeWidth = crossStroke,
                            )
                            drawLine(
                                color = colors.accent,
                                start = Offset(loupeCenter.x, loupeCenter.y - crossLen),
                                end = Offset(loupeCenter.x, loupeCenter.y + crossLen),
                                strokeWidth = crossStroke,
                            )
                        }
                        drawCircle(
                            color = Color.White,
                            radius = loupeRadius,
                            center = loupeCenter,
                            style = Stroke(width = with(density) { 2.5.dp.toPx() }),
                        )
                    }
                }
            } else {
                AppleActivityIndicator(color = Color.White, size = 26.dp)
            }
        }

        // Bottom translucent Apple toolbar
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xE61C1C1E))
                    .navigationBarsPadding(),
        ) {
            AppleHairlineDivider(color = Color.White.copy(alpha = 0.14f))
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScannerToolbarButton(
                    icon = AppleSymbols.RotateRight,
                    label = "Rotate",
                    onClick = onRotate,
                )
                ScannerToolbarButton(
                    icon = AppleSymbols.Scanner,
                    label = "Auto",
                    onClick = onAutoDetect,
                )
                ScannerToolbarButton(
                    icon = if (isFullImage) AppleSymbols.Crop else AppleSymbols.Maximize,
                    label = if (isFullImage) "Reset" else "Full Image",
                    onClick = onToggleFullImage,
                )
            }
        }
    }
}

@Composable
private fun ScanReviewStageContent(
    previewBitmap: Bitmap?,
    pages: List<ScannedPage>,
    currentIndex: Int,
    selectedFilter: ScanFilter,
    allowAddPage: Boolean,
    exporting: Boolean,
    onSelectPage: (Int) -> Unit,
    onRemovePage: (Int) -> Unit,
    onSelectFilter: (ScanFilter) -> Unit,
    onEditCrop: () -> Unit,
    onRotate: () -> Unit,
    onAddPage: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        // Top translucent bar
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xE61C1C1E))
                    .statusBarsPadding()
                    .heightIn(min = AppleSpacing.navBarHeight)
                    .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AppleNavTextButton(label = "Crop", onClick = onEditCrop, enabled = !exporting, tint = Color.White)
            Text(
                text = if (pages.size > 1) "Page ${currentIndex + 1} of ${pages.size}" else "Review Scan",
                style = typography.headline,
                color = Color.White,
                maxLines = 1,
            )
            if (exporting) {
                Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                    AppleActivityIndicator(color = colors.accent, size = 18.dp)
                }
            } else {
                AppleNavTextButton(label = "Save", onClick = onSave, emphasized = true, tint = colors.accent)
            }
        }
        AppleHairlineDivider(color = Color.White.copy(alpha = 0.14f))

        // Main preview canvas
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "Straightened scan preview",
                    contentScale = ContentScale.Fit,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp)),
                )
            } else {
                AppleActivityIndicator(color = Color.White, size = 26.dp)
            }
        }

        // Multi-page strip (only shown when 2+ pages exist)
        if (pages.size > 1) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pages.forEachIndexed { index, page ->
                    val isCurrent = index == currentIndex
                    val chipInteraction = remember { MutableInteractionSource() }
                    val chipPressed by chipInteraction.collectIsPressedAsState()
                    var chipImmediate by remember { mutableStateOf(false) }
                    Row(
                        modifier =
                            Modifier
                                .heightIn(min = 38.dp)
                                .clip(AppleRadii.pill)
                                .background(
                                    if (isCurrent) colors.accentFill else Color.White.copy(alpha = 0.14f),
                                ).border(
                                    width = if (isCurrent) 0.dp else AppleSpacing.hairline,
                                    color = Color.White.copy(alpha = 0.24f),
                                    shape = AppleRadii.pill,
                                ).appleImmediatePress(enabled = !exporting) { chipImmediate = it }
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = null,
                                    enabled = !exporting,
                                    role = Role.Tab,
                                    onClick = { onSelectPage(index) },
                                ).alpha(if (chipPressed || chipImmediate) 0.65f else 1f)
                                .padding(start = 12.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Page ${index + 1}",
                            style = typography.caption1.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier =
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        enabled = !exporting,
                                        role = Role.Button,
                                        onClick = { onRemovePage(index) },
                                    ).semantics { contentDescription = "Remove page ${index + 1}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(AppleSymbols.XmarkCircleFill),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // Bottom filter selector + action toolbar
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(Color(0xE61C1C1E))
                    .navigationBarsPadding(),
        ) {
            AppleHairlineDivider(color = Color.White.copy(alpha = 0.14f))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ScanFilter.entries.forEach { filter ->
                    val isSelected = selectedFilter == filter
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    var immediate by remember { mutableStateOf(false) }
                    val active = !exporting && (pressed || immediate)
                    val scale by animateFloatAsState(
                        targetValue = if (active && !reduceMotion) 0.96f else 1f,
                        animationSpec = if (reduceMotion) tween(0) else AppleMotion.pressSpring(),
                        label = "filterScale_${filter.name}",
                    )
                    Row(
                        modifier =
                            Modifier
                                .heightIn(min = 38.dp)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }.clip(AppleRadii.pill)
                                .background(
                                    if (isSelected) colors.accentFill else Color.White.copy(alpha = 0.14f),
                                ).appleImmediatePress(enabled = !exporting) { immediate = it }
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    enabled = !exporting,
                                    role = Role.Tab,
                                    onClick = { onSelectFilter(filter) },
                                ).alpha(if (active) 0.72f else 1f)
                                .semantics { selected = isSelected }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (filter == ScanFilter.MagicEnhance) {
                            Icon(
                                painter = painterResource(AppleSymbols.MagicStar),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = filter.label,
                            style =
                                typography.footnote.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                            color = Color.White,
                            maxLines = 1,
                        )
                    }
                }
            }

            AppleHairlineDivider(color = Color.White.copy(alpha = 0.12f))

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (allowAddPage) {
                    ScannerToolbarButton(
                        icon = AppleSymbols.Plus,
                        label = "Add Page",
                        enabled = !exporting,
                        onClick = onAddPage,
                    )
                }
                ScannerToolbarButton(
                    icon = AppleSymbols.Crop,
                    label = "Crop",
                    enabled = !exporting,
                    onClick = onEditCrop,
                )
                ScannerToolbarButton(
                    icon = AppleSymbols.RotateRight,
                    label = "Rotate",
                    enabled = !exporting,
                    onClick = onRotate,
                )
            }
        }
    }
}

@Composable
private fun ScannerToolbarButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var immediate by remember { mutableStateOf(false) }
    val active = enabled && (pressed || immediate)
    Column(
        modifier =
            Modifier
                .heightIn(min = AppleSpacing.minTouchTarget)
                .width(80.dp)
                .appleImmediatePress(enabled = enabled) { immediate = it }
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).alpha(
                    when {
                        !enabled -> 0.35f
                        active -> 0.25f
                        else -> 1f
                    },
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = AppleTheme.typography.caption2,
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
        )
    }
}
