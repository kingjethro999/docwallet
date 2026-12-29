package com.instantdocs.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.instantdocs.app.Categories
import com.instantdocs.app.DocItem
import com.instantdocs.app.DocStore
import com.instantdocs.app.openDocumentExternally
import com.instantdocs.app.preview.DocumentFormatResolver
import com.instantdocs.app.preview.DocumentKind
import com.instantdocs.app.scanner.PdfBundler
import com.instantdocs.app.search.OcrWordBox
import com.instantdocs.app.shareDocument
import com.instantdocs.app.ui.components.AppleActionSheet
import com.instantdocs.app.ui.components.AppleActivityIndicator
import com.instantdocs.app.ui.components.AppleAlertAction
import com.instantdocs.app.ui.components.AppleAlertDialog
import com.instantdocs.app.ui.components.AppleCategoryBadge
import com.instantdocs.app.ui.components.AppleHairlineDivider
import com.instantdocs.app.ui.components.AppleInlineBanner
import com.instantdocs.app.ui.components.AppleInsetGroupedSection
import com.instantdocs.app.ui.components.AppleListRow
import com.instantdocs.app.ui.components.AppleNavBackButton
import com.instantdocs.app.ui.components.AppleNavIconButton
import com.instantdocs.app.ui.components.AppleNavTextButton
import com.instantdocs.app.ui.components.AppleNavigationBar
import com.instantdocs.app.ui.components.AppleSheetAction
import com.instantdocs.app.ui.components.AppleSheetContainer
import com.instantdocs.app.ui.components.appleImmediatePress
import com.instantdocs.app.ui.components.categoryColor
import com.instantdocs.app.ui.components.categorySymbol
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Unified zero-WebView Apple HIG Document Previewer shell dispatching by
 * MIME type / file extension to native Image, PDF, DOCX, Plain Text, or
 * ContentUnavailableView renderers.
 */
@Composable
fun ViewerScreen(
    doc: DocItem,
    store: DocStore,
    onBack: () -> Unit,
    onShown: (DocItem) -> Unit,
    onRenamed: (String, String, String) -> Unit,
    onDeleted: () -> Unit,
    onCropImage: (DocItem, File) -> Unit = { _, _ -> },
    initialPage: Int = 1,
    highlightQuery: String? = null,
    highlightBoxes: List<OcrWordBox> = emptyList(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(doc.id, doc.fileName) { store.fileFor(doc) }
    val fileSize = remember(doc.id, doc.fileName) { store.fileSizeBytes(doc) }
    val kind = remember(doc.mime, doc.fileName) { DocumentFormatResolver.resolve(doc.mime, doc.fileName) }
    var monospace by remember(doc.id) {
        mutableStateOf(DocumentFormatResolver.isCodeLikeText(doc.mime, doc.fileName))
    }
    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    LaunchedEffect(doc.id) { onShown(doc) }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(2200L)
            statusBanner = null
        }
    }

    fun exportToDownloads() {
        scope.launch {
            val ext = DocumentFormatResolver.extensionFromName(doc.fileName).ifBlank { "bin" }
            val exportName =
                if (doc.title.endsWith(".$ext", ignoreCase = true)) {
                    doc.title
                } else {
                    "${doc.title}.$ext"
                }
            val ok =
                withContext(Dispatchers.IO) {
                    PdfBundler.exportFileToDownloads(context, file, exportName, doc.mime)
                }
            statusBanner =
                if (ok) {
                    "Saved to Downloads" to false
                } else {
                    "Unable to save file" to true
                }
        }
    }

    DocumentViewerShell(
        doc = doc,
        kind = kind,
        fileSizeBytes = fileSize,
        monospace = monospace,
        statusBanner = statusBanner,
        onToggleMonospace = { monospace = !monospace },
        onBack = onBack,
        onShare = { shareDocument(context, store, doc) },
        onExport = { exportToDownloads() },
        onOpenExternally = { openDocumentExternally(context, store, doc) },
        onCrop = { onCropImage(doc, file) },
        onRenamed = onRenamed,
        onDeleted = onDeleted,
    ) { topPad, bottomPad, onScrolledChange, onToggleChrome ->
        when (kind) {
            DocumentKind.Image ->
                ImageDocumentRenderer(
                    file = file,
                    contentDescription = doc.title,
                    onToggleChrome = onToggleChrome,
                    highlightBoxes = highlightBoxes,
                )
            DocumentKind.Pdf ->
                PdfDocumentRenderer(
                    file = file,
                    title = doc.title,
                    topBarInsetPadding = topPad,
                    bottomBarInsetPadding = bottomPad,
                    onScrolledChange = onScrolledChange,
                    onToggleChrome = onToggleChrome,
                    initialPage = initialPage,
                    highlightBoxes = highlightBoxes,
                )
            DocumentKind.Docx ->
                DocxDocumentRenderer(
                    file = file,
                    topBarInsetPadding = topPad,
                    bottomBarInsetPadding = bottomPad,
                    onScrolledChange = onScrolledChange,
                    onOpenExternally = { openDocumentExternally(context, store, doc) },
                    highlightQuery = highlightQuery,
                )
            DocumentKind.PlainText ->
                PlainTextDocumentRenderer(
                    file = file,
                    monospace = monospace,
                    topBarInsetPadding = topPad,
                    bottomBarInsetPadding = bottomPad,
                    onScrolledChange = onScrolledChange,
                    highlightQuery = highlightQuery,
                )
            DocumentKind.Unsupported ->
                UnsupportedDocumentRenderer(
                    doc = doc,
                    fileSizeBytes = fileSize,
                    onOpenExternally = { openDocumentExternally(context, store, doc) },
                )
        }
    }
}

/** Preview-friendly wrapper for static bitmap viewer previews. */
@Composable
fun ViewerScreenContent(
    doc: DocItem,
    bitmap: Bitmap?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRenamed: (String, String) -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    onShare: () -> Unit = {},
) {
    val colors = AppleTheme.colors
    var scale by remember(doc.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(doc.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(doc.id) { mutableFloatStateOf(0f) }
    val transformState =
        rememberTransformableState { zoomChange, offsetChange, _ ->
            val newScale = (scale * zoomChange).coerceIn(1f, 5f)
            scale = newScale
            if (newScale == 1f) {
                offsetX = 0f
                offsetY = 0f
            } else {
                offsetX += offsetChange.x
                offsetY += offsetChange.y
            }
        }

    DocumentViewerShell(
        doc = doc,
        kind = DocumentFormatResolver.resolve(doc.mime, doc.fileName),
        fileSizeBytes = 0L,
        monospace = false,
        statusBanner = null,
        onToggleMonospace = {},
        onBack = onBack,
        onShare = onShare,
        onExport = {},
        onOpenExternally = {},
        onCrop = {},
        onRenamed = { newTitle, newCategory, _ -> onRenamed(newTitle, newCategory) },
        onDeleted = onDeleted,
        modifier = modifier,
    ) { _, _, _, onToggleChrome ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(doc.id) {
                        detectTapGestures(
                            onTap = { onToggleChrome() },
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.5f
                                }
                            },
                        )
                    },
            contentAlignment = Alignment.Center,
        ) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = doc.title,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX
                                    translationY = offsetY
                                }.transformable(transformState),
                        contentScale = ContentScale.Fit,
                    )
                }
                isLoading -> {
                    AppleActivityIndicator(color = colors.secondaryLabel, size = 26.dp)
                }
                else -> {
                    Icon(
                        painter = painterResource(categorySymbol(doc.category)),
                        contentDescription = doc.title,
                        tint = categoryColor(doc.category),
                        modifier = Modifier.size(64.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentViewerShell(
    doc: DocItem,
    kind: DocumentKind,
    fileSizeBytes: Long,
    monospace: Boolean,
    statusBanner: Pair<String, Boolean>?,
    onToggleMonospace: () -> Unit,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onOpenExternally: () -> Unit,
    onCrop: () -> Unit,
    onRenamed: (String, String, String) -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (
        topBarInsetPadding: androidx.compose.ui.unit.Dp,
        bottomBarInsetPadding: androidx.compose.ui.unit.Dp,
        onScrolledChange: (Boolean) -> Unit,
        onToggleChrome: () -> Unit,
    ) -> Unit,
) {
    val colors = AppleTheme.colors
    val reduceMotion = AppleTheme.reduceMotion

    var showChrome by remember { mutableStateOf(true) }
    var contentScrolled by remember(doc.id) { mutableStateOf(false) }
    var showActionSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showDeleteDialog -> showDeleteDialog = false
            showActionSheet -> showActionSheet = false
            showInfoSheet -> showInfoSheet = false
            showEditSheet -> showEditSheet = false
            else -> onBack()
        }
    }

    val typeLabel =
        remember(doc.mime, doc.fileName) { DocumentFormatResolver.friendlyTypeLabel(doc.mime, doc.fileName) }
    val sourceLabel = if (doc.source == "scan") "Scanned" else "Uploaded"
    val viewerBg =
        when {
            !showChrome && kind == DocumentKind.Image -> Color.Black
            kind == DocumentKind.Image -> colors.systemBackground
            else -> colors.systemGroupedBackground
        }
    val hasOverlaySheet = showInfoSheet || showEditSheet
    val viewerBlur by animateDpAsState(
        targetValue = if (hasOverlaySheet) 14.dp else 0.dp,
        animationSpec = tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 180),
        label = "viewerBlur",
    )
    val topBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 52.dp
    val bottomBarInset =
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + AppleSpacing.toolbarHeight

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(viewerBg),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .blur(viewerBlur),
        ) {
            content(
                topBarInset,
                bottomBarInset,
                { contentScrolled = it },
                { showChrome = !showChrome },
            )

            // Top translucent navigation bar
            AnimatedVisibility(
                visible = showChrome || kind != DocumentKind.Image,
                enter = fadeIn(tweenOrZero(reduceMotion)),
                exit = fadeOut(tweenOrZero(reduceMotion)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                AppleNavigationBar(
                    title = doc.title,
                    subtitle = "${doc.category} · $typeLabel",
                    scrolled = contentScrolled || kind == DocumentKind.Image,
                    transparentWhenTop = false,
                    leadingContent = {
                        AppleNavBackButton(label = "Back", onClick = onBack)
                    },
                    trailingContent = {
                        if (kind == DocumentKind.PlainText) {
                            AppleNavIconButton(
                                icon = AppleSymbols.Code,
                                contentDescription = if (monospace) "Proportional font" else "Monospace font",
                                tint = if (monospace) colors.accent else colors.secondaryLabel,
                                onClick = onToggleMonospace,
                            )
                        }
                        AppleNavIconButton(
                            icon = AppleSymbols.EllipsisCircle,
                            contentDescription = "Document actions",
                            onClick = { showActionSheet = true },
                        )
                    },
                )
            }

            // Transient export confirmation banner
            AnimatedVisibility(
                visible = statusBanner != null,
                enter = fadeIn(tweenOrZero(reduceMotion)),
                exit = fadeOut(tweenOrZero(reduceMotion)),
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = bottomBarInset + 12.dp),
            ) {
                statusBanner?.let { (message, isError) ->
                    AppleInlineBanner(
                        text = message,
                        icon = if (isError) AppleSymbols.ExclamationTriangle else AppleSymbols.Checkmark,
                        isError = isError,
                        tint = if (isError) colors.destructiveText else colors.accent,
                    )
                }
            }

            // Bottom translucent iOS Quick Look toolbar
            AnimatedVisibility(
                visible = showChrome || kind != DocumentKind.Image,
                enter = fadeIn(tweenOrZero(reduceMotion)),
                exit = fadeOut(tweenOrZero(reduceMotion)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(colors.barChrome),
                ) {
                    AppleHairlineDivider()
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .height(AppleSpacing.toolbarHeight)
                                .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppleNavIconButton(
                            icon = AppleSymbols.Share,
                            contentDescription = "Share document",
                            onClick = onShare,
                        )
                        AppleNavIconButton(
                            icon = AppleSymbols.Export,
                            contentDescription = "Save to Downloads",
                            onClick = onExport,
                        )
                        if (kind == DocumentKind.Image) {
                            AppleNavIconButton(
                                icon = AppleSymbols.Crop,
                                contentDescription = "Crop and enhance",
                                onClick = onCrop,
                            )
                        } else {
                            AppleNavIconButton(
                                icon = AppleSymbols.Pencil,
                                contentDescription = "Edit details",
                                onClick = { showEditSheet = true },
                            )
                        }
                        AppleNavIconButton(
                            icon = AppleSymbols.InfoCircle,
                            contentDescription = "Document info",
                            onClick = { showInfoSheet = true },
                        )
                        AppleNavIconButton(
                            icon = AppleSymbols.Trash,
                            contentDescription = "Delete document",
                            tint = colors.destructiveText,
                            onClick = { showDeleteDialog = true },
                        )
                    }
                }
            }
        }

        // Dimming scrim behind Info / Edit sheets
        AnimatedVisibility(
            visible = hasOverlaySheet,
            enter = fadeIn(tweenOrZero(reduceMotion)),
            exit = fadeOut(tweenOrZero(reduceMotion)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(colors.scrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                showInfoSheet = false
                                showEditSheet = false
                            },
                        ),
            )
        }

        // Info sheet overlay
        AnimatedVisibility(
            visible = showInfoSheet,
            enter = if (reduceMotion) fadeIn() else slideInVertically(AppleMotion.sheetSpring()) { it },
            exit = if (reduceMotion) fadeOut() else slideOutVertically(AppleMotion.standardSpring()) { it },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 24.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                DocumentInfoSheet(
                    doc = doc,
                    typeLabel = typeLabel,
                    fileSizeBytes = fileSizeBytes,
                    sourceLabel = sourceLabel,
                    onDismiss = { showInfoSheet = false },
                )
            }
        }

        // Edit details sheet overlay
        AnimatedVisibility(
            visible = showEditSheet,
            enter = if (reduceMotion) fadeIn() else slideInVertically(AppleMotion.sheetSpring()) { it },
            exit = if (reduceMotion) fadeOut() else slideOutVertically(AppleMotion.standardSpring()) { it },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 24.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                EditDetailsSheet(
                    doc = doc,
                    onDismiss = { showEditSheet = false },
                    onSave = { newTitle, newCategory, newNote ->
                        onRenamed(newTitle, newCategory, newNote)
                        showEditSheet = false
                    },
                )
            }
        }
    }

    if (showActionSheet) {
        val actions =
            buildList {
                add(
                    AppleSheetAction("Share Document", onClick = {
                        showActionSheet = false
                        onShare()
                    }),
                )
                add(
                    AppleSheetAction("Save to Downloads", onClick = {
                        showActionSheet = false
                        onExport()
                    }),
                )
                if (kind == DocumentKind.Image) {
                    add(
                        AppleSheetAction("Crop & Enhance", onClick = {
                            showActionSheet = false
                            onCrop()
                        }),
                    )
                }
                add(
                    AppleSheetAction("Edit Details", onClick = {
                        showActionSheet = false
                        showEditSheet = true
                    }),
                )
                add(
                    AppleSheetAction("Open With...", onClick = {
                        showActionSheet = false
                        onOpenExternally()
                    }),
                )
                add(
                    AppleSheetAction("Document Info", onClick = {
                        showActionSheet = false
                        showInfoSheet = true
                    }),
                )
                add(
                    AppleSheetAction("Delete Document", isDestructive = true, onClick = {
                        showActionSheet = false
                        showDeleteDialog = true
                    }),
                )
            }
        AppleActionSheet(
            title = doc.title,
            actions = actions,
            onDismissRequest = { showActionSheet = false },
        )
    }

    if (showDeleteDialog) {
        AppleAlertDialog(
            title = "Delete Document?",
            message = "\"${doc.title}\" will be permanently removed from this device.",
            actions =
                listOf(
                    AppleAlertAction(
                        label = "Cancel",
                        isPreferred = true,
                        onClick = { showDeleteDialog = false },
                    ),
                    AppleAlertAction(
                        label = "Delete Document",
                        isDestructive = true,
                        onClick = {
                            showDeleteDialog = false
                            onDeleted()
                        },
                    ),
                ),
            onDismissRequest = { showDeleteDialog = false },
        )
    }
}

private fun tweenOrZero(reduceMotion: Boolean) =
    tween<Float>(
        durationMillis = if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 180,
    )

@Composable
private fun DocumentInfoSheet(
    doc: DocItem,
    typeLabel: String,
    fileSizeBytes: Long,
    sourceLabel: String,
    onDismiss: () -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    AppleSheetContainer(
        title = "Document Info",
        onDismiss = onDismiss,
        leadingContent = {},
        trailingContent = {
            AppleNavTextButton(label = "Done", emphasized = true, onClick = onDismiss)
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(top = 16.dp, bottom = 24.dp),
        ) {
            AppleInsetGroupedSection(header = "Summary") {
                InfoRow("Title", doc.title)
                AppleHairlineDivider(startIndent = 16.dp)
                InfoRow("Category", doc.category)
                AppleHairlineDivider(startIndent = 16.dp)
                InfoRow("Format", typeLabel)
                if (fileSizeBytes > 0L) {
                    AppleHairlineDivider(startIndent = 16.dp)
                    InfoRow("Size", DocumentFormatResolver.formatFileSize(fileSizeBytes))
                }
                AppleHairlineDivider(startIndent = 16.dp)
                InfoRow("Source", sourceLabel)
                AppleHairlineDivider(startIndent = 16.dp)
                InfoRow("Saved", formatDocDate(doc.createdAt))
                AppleHairlineDivider(startIndent = 16.dp)
                InfoRow("Times Shown", doc.showCount.toString())
            }

            if (doc.note.isNotBlank()) {
                Spacer(Modifier.height(AppleSpacing.sectionGap))
                AppleInsetGroupedSection(
                    header = "Note",
                    footer = "Indexed at title weight so you can always find this document.",
                ) {
                    Text(
                        text = doc.note,
                        style = typography.body,
                        color = colors.label,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            if (doc.ocrText.isNotBlank()) {
                Spacer(Modifier.height(AppleSpacing.sectionGap))
                AppleInsetGroupedSection(
                    header = "Indexed Text",
                    footer = "Extracted offline on this device for instant search.",
                ) {
                    Text(
                        text = doc.ocrText,
                        style = typography.footnote,
                        color = colors.label,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = AppleSpacing.minTouchTarget)
                .padding(horizontal = 16.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, style = typography.body, color = colors.label)
        Spacer(Modifier.width(16.dp))
        Text(text = value, style = typography.body, color = colors.secondaryLabel)
    }
}

@Composable
private fun EditDetailsSheet(
    doc: DocItem,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    var title by remember(doc.id) { mutableStateOf(doc.title) }
    var category by remember(doc.id) { mutableStateOf(doc.category) }
    var note by remember(doc.id) { mutableStateOf(doc.note) }

    AppleSheetContainer(
        title = "Edit Details",
        onDismiss = onDismiss,
        leadingContent = { AppleNavTextButton(label = "Cancel", onClick = onDismiss) },
        trailingContent = {
            AppleNavTextButton(
                label = "Save",
                emphasized = true,
                enabled = title.isNotBlank(),
                onClick = { onSave(title.trim(), category, note.trim()) },
            )
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(top = 16.dp, bottom = 24.dp),
        ) {
            AppleInsetGroupedSection(header = "Title") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppleSpacing.minTouchTarget)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = typography.body.copy(color = colors.label),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions =
                            KeyboardOptions(
                                capitalization = KeyboardCapitalization.Words,
                                imeAction = ImeAction.Done,
                            ),
                        modifier =
                            Modifier
                                .weight(1f)
                                .semantics { contentDescription = "Document title" },
                    )
                    if (title.isNotEmpty()) {
                        val clearInteraction = remember { MutableInteractionSource() }
                        val clearPressed by clearInteraction.collectIsPressedAsState()
                        var clearImmediate by remember { mutableStateOf(false) }
                        val clearActive = clearPressed || clearImmediate
                        Box(
                            modifier =
                                Modifier
                                    .size(AppleSpacing.minTouchTarget)
                                    .appleImmediatePress(enabled = true) { clearImmediate = it }
                                    .clickable(
                                        interactionSource = clearInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = { title = "" },
                                    ).alpha(if (clearActive) 0.25f else 1f)
                                    .semantics { contentDescription = "Clear title" },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(AppleSymbols.XmarkCircleFill),
                                contentDescription = null,
                                tint = colors.secondaryLabel,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(AppleSpacing.sectionGap))

            AppleInsetGroupedSection(header = "Category") {
                Categories.ALL.forEachIndexed { index, cat ->
                    val isSelected = category == cat
                    AppleListRow(
                        onClick = { category = cat },
                        verticalPadding = 10.dp,
                        leading = { AppleCategoryBadge(category = cat, size = 28.dp) },
                        trailing = {
                            if (isSelected) {
                                Icon(
                                    painter = painterResource(AppleSymbols.Checkmark),
                                    contentDescription = "Selected",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        modifier = Modifier.semantics { selected = isSelected },
                    ) {
                        Text(text = cat, style = typography.body, color = colors.label)
                    }
                    if (index < Categories.ALL.lastIndex) {
                        AppleHairlineDivider(startIndent = 56.dp)
                    }
                }
            }

            Spacer(Modifier.height(AppleSpacing.sectionGap))

            AppleInsetGroupedSection(
                header = "Note",
                footer = "Add context like a payee or school name to boost search.",
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = AppleSpacing.minTouchTarget)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (note.isEmpty()) {
                        Text(
                            text = "Add a note to help find this later",
                            style = typography.body,
                            color = colors.tertiaryLabel,
                        )
                    }
                    BasicTextField(
                        value = note,
                        onValueChange = { note = it },
                        textStyle = typography.body.copy(color = colors.label),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions =
                            KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done,
                            ),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Document note" },
                    )
                }
            }
        }
    }
}
