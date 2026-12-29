package com.instantdocs.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.instantdocs.app.Categories
import com.instantdocs.app.DocItem
import com.instantdocs.app.DocStore
import com.instantdocs.app.PermissionStatus
import com.instantdocs.app.ocrBitmapWithBoxes
import com.instantdocs.app.preview.DocumentFormatResolver
import com.instantdocs.app.preview.DocumentKind
import com.instantdocs.app.preview.DocxParser
import com.instantdocs.app.preview.PlainTextReader
import com.instantdocs.app.previewBitmap
import com.instantdocs.app.rememberAppPermissionsController
import com.instantdocs.app.suggestTitle
import com.instantdocs.app.ui.components.AppleActivityIndicator
import com.instantdocs.app.ui.components.AppleCategoryBadge
import com.instantdocs.app.ui.components.AppleHairlineDivider
import com.instantdocs.app.ui.components.AppleInlineBanner
import com.instantdocs.app.ui.components.AppleInsetGroupedSection
import com.instantdocs.app.ui.components.AppleListRow
import com.instantdocs.app.ui.components.AppleNavTextButton
import com.instantdocs.app.ui.components.AppleSecondaryButton
import com.instantdocs.app.ui.components.AppleSheetContainer
import com.instantdocs.app.ui.components.appleImmediatePress
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleRadii
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class AddLaunchMode {
    Picker,
    Scan,
    Upload,
}

data class PreloadedDocument(
    val file: File,
    val mime: String,
    val source: String,
    val suggestedName: String = "",
)

@Composable
fun AddDocumentSheet(
    docs: List<DocItem>,
    store: DocStore,
    onDismiss: () -> Unit,
    onSaved: (DocItem, List<DocItem>) -> Unit,
    initialMode: AddLaunchMode = AddLaunchMode.Picker,
    preloaded: PreloadedDocument? = null,
    onRequestScan: () -> Unit = {},
    onRequestCropImage: (File, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingMime by remember { mutableStateOf("image/jpeg") }
    var pendingSource by remember { mutableStateOf("scan") }
    var pendingExt by remember { mutableStateOf("jpg") }
    var pendingKind by remember { mutableStateOf(DocumentKind.Image) }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Other") }
    var ocrReading by remember { mutableStateOf(false) }
    var ocrTextState by remember { mutableStateOf("") }
    var indexedLabel by remember { mutableStateOf("Text indexed offline") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showSettingsAction by remember { mutableStateOf(false) }
    var pendingScanAfterSettings by remember { mutableStateOf(false) }
    var pendingUploadAfterPermission by remember { mutableStateOf(false) }
    var autoLaunched by remember(initialMode) { mutableStateOf(false) }

    val capturesDir = remember { File(context.cacheDir, "captures").apply { mkdirs() } }

    fun processPending(
        file: File,
        mime: String,
        source: String,
        suggestedName: String = "",
    ) {
        val ext = DocumentFormatResolver.extensionForImport(mime, suggestedName.ifBlank { file.name })
        val resolvedMime = DocumentFormatResolver.mimeForExtension(ext, mime)
        val kind = DocumentFormatResolver.resolve(resolvedMime, suggestedName.ifBlank { file.name })

        pendingFile = file
        pendingMime = resolvedMime
        pendingSource = source
        pendingExt = ext
        pendingKind = kind
        val cleanBaseTitle =
            suggestedName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .replace('-', ' ')
                .trim()
        title = ""
        note = ""
        category = "Other"
        ocrTextState = ""
        error = null

        scope.launch {
            ocrReading = true
            val (extracted, ocrConfidence) =
                withContext(Dispatchers.IO) {
                    when (kind) {
                        DocumentKind.Image -> {
                            val bmp = previewBitmap(file, isPdf = false, maxDim = 1600)
                            if (bmp != null) {
                                val res = ocrBitmapWithBoxes(bmp)
                                res.text to res.confidence
                            } else {
                                "" to 0f
                            }
                        }
                        DocumentKind.Pdf -> {
                            val bmp = previewBitmap(file, isPdf = true, maxDim = 1600)
                            if (bmp != null) {
                                val res = ocrBitmapWithBoxes(bmp)
                                res.text to res.confidence
                            } else {
                                "" to 0f
                            }
                        }
                        DocumentKind.Docx -> DocxParser.extractPlainText(file, maxChars = 8000) to 1f
                        DocumentKind.PlainText -> PlainTextReader.extractPreviewText(file, maxChars = 8000) to 1f
                        DocumentKind.Unsupported -> "" to 0f
                    }
                }
            ocrTextState = extracted
            indexedLabel =
                when (kind) {
                    DocumentKind.Docx, DocumentKind.PlainText -> "Text extracted offline"
                    else -> "Text indexed offline"
                }
            val fallback =
                cleanBaseTitle.ifBlank {
                    if (source == "scan") "Scanned Document" else "Uploaded Document"
                }
            if (extracted.isNotBlank()) {
                val detectedCategory = Categories.classify("$cleanBaseTitle\n$extracted")
                category = detectedCategory
                if (title.isBlank()) {
                    title =
                        if (cleanBaseTitle.length >= 3) {
                            cleanBaseTitle
                        } else {
                            suggestTitle(
                                ocr = extracted,
                                fallback = fallback,
                                category = detectedCategory,
                                confidence = ocrConfidence,
                            )
                        }
                }
            } else if (title.isBlank()) {
                if (cleanBaseTitle.isNotBlank()) {
                    category = Categories.classify(cleanBaseTitle)
                }
                title = fallback
            }
            ocrReading = false
        }
    }

    LaunchedEffect(preloaded?.file?.absolutePath) {
        if (preloaded != null && preloaded.file.exists() && preloaded.file.length() > 0L) {
            processPending(
                file = preloaded.file,
                mime = preloaded.mime,
                source = preloaded.source,
                suggestedName = preloaded.suggestedName,
            )
        }
    }

    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    val normalized = copyAndNormalizeUri(context, uri, capturesDir)
                    if (normalized != null) {
                        onRequestCropImage(normalized, "upload")
                    } else {
                        error = "Could not read that photo."
                    }
                }
            }
        }

    val docLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val displayName = queryDisplayName(context.contentResolver, uri)
                        val rawMime = context.contentResolver.getType(uri)
                        val ext = DocumentFormatResolver.extensionForImport(rawMime, displayName)
                        val resolvedMime = DocumentFormatResolver.mimeForExtension(ext, rawMime)
                        val kind = DocumentFormatResolver.resolve(resolvedMime, displayName.ifBlank { "file.$ext" })

                        if (kind == DocumentKind.Image) {
                            val normalized = copyAndNormalizeUri(context, uri, capturesDir)
                            if (normalized != null) {
                                onRequestCropImage(normalized, "upload")
                            } else {
                                error = "Could not read that image."
                            }
                            return@launch
                        }

                        val destFile =
                            withContext(Dispatchers.IO) {
                                val dest = File(capturesDir, "upload_${System.currentTimeMillis()}.$ext")
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    dest.outputStream().use { input.copyTo(it) }
                                }
                                dest
                            }
                        if (destFile.exists() && destFile.length() > 0) {
                            processPending(destFile, resolvedMime, "upload", displayName)
                        } else {
                            error = "Could not read that file."
                        }
                    } catch (_: Exception) {
                        error = "Could not read that file."
                    }
                }
            } else if (initialMode == AddLaunchMode.Upload && preloaded == null) {
                onDismiss()
            }
        }

    val permissions =
        rememberAppPermissionsController(
            onCameraResult = { granted, status ->
                if (granted) {
                    onRequestScan()
                } else {
                    showSettingsAction = true
                    error =
                        if (status == PermissionStatus.PermanentlyDenied) {
                            "Camera access is turned off in Android Settings. " +
                                "Open Settings to allow scanning, or import a file."
                        } else {
                            "Camera permission is needed to scan documents. " +
                                "Allow it or import a file."
                        }
                }
            },
            onFilesResult = { _, _ ->
                if (pendingUploadAfterPermission) {
                    pendingUploadAfterPermission = false
                    docLauncher.launch(arrayOf("*/*"))
                }
            },
            onReturnedFromSettings = { cameraGranted, _ ->
                if (cameraGranted) {
                    error = null
                    showSettingsAction = false
                    if (pendingScanAfterSettings) {
                        pendingScanAfterSettings = false
                        onRequestScan()
                    }
                }
            },
        )

    LaunchedEffect(permissions.isCameraGranted) {
        if (permissions.isCameraGranted && showSettingsAction) {
            error = null
            showSettingsAction = false
        }
    }

    fun launchCamera() {
        when (permissions.refreshCamera()) {
            PermissionStatus.Granted -> onRequestScan()
            PermissionStatus.PermanentlyDenied -> {
                showSettingsAction = true
                error =
                    "Camera access is turned off in Android Settings. " +
                    "Open Settings to allow scanning, or import a file."
            }
            PermissionStatus.Limited,
            PermissionStatus.CanRequest,
            -> permissions.requestCamera()
        }
    }

    fun launchDocumentPicker() {
        val currentFiles = permissions.refreshFiles()
        if (currentFiles == PermissionStatus.CanRequest) {
            pendingUploadAfterPermission = true
            permissions.requestFiles()
        } else {
            docLauncher.launch(arrayOf("*/*"))
        }
    }

    LaunchedEffect(initialMode, preloaded) {
        if (!autoLaunched && preloaded == null) {
            when (initialMode) {
                AddLaunchMode.Scan -> {
                    autoLaunched = true
                    launchCamera()
                }
                AddLaunchMode.Upload -> {
                    autoLaunched = true
                    launchDocumentPicker()
                }
                AddLaunchMode.Picker -> Unit
            }
        }
    }

    val canRenderBitmapPreview = pendingKind == DocumentKind.Image || pendingKind == DocumentKind.Pdf
    val previewBmp by produceState<Bitmap?>(null, pendingFile?.absolutePath, pendingKind) {
        val file = pendingFile
        value =
            if (canRenderBitmapPreview && file != null && file.exists() && file.length() > 0) {
                withContext(Dispatchers.IO) { previewBitmap(file, pendingKind == DocumentKind.Pdf, 1200) }
            } else {
                null
            }
    }

    BackHandler(enabled = !saving) { onDismiss() }

    val hasReadyFile = pendingFile?.let { it.exists() && it.length() > 0 } == true
    val fileBadge =
        if (!canRenderBitmapPreview && hasReadyFile) {
            DocumentFormatResolver.shortBadgeLabel(pendingMime, pendingFile?.name ?: "file.$pendingExt")
        } else {
            null
        }
    val fileSubtitle =
        if (!canRenderBitmapPreview && hasReadyFile) {
            val typeLabel = DocumentFormatResolver.friendlyTypeLabel(pendingMime, "file.$pendingExt")
            val sizeLabel = DocumentFormatResolver.formatFileSize(pendingFile?.length() ?: 0L)
            "$typeLabel · $sizeLabel"
        } else {
            null
        }

    AddDocumentSheetContent(
        hasDocument = hasReadyFile,
        previewBitmap = previewBmp,
        fileBadge = fileBadge,
        fileSubtitle = fileSubtitle,
        textSnippet =
            if (pendingKind == DocumentKind.PlainText ||
                pendingKind == DocumentKind.Docx
            ) {
                ocrTextState.take(280)
            } else {
                null
            },
        title = title,
        note = note,
        category = category,
        ocrReading = ocrReading,
        ocrComplete = !ocrReading && ocrTextState.isNotBlank(),
        indexedLabel = indexedLabel,
        saving = saving,
        error = error,
        showSettingsAction = showSettingsAction,
        onOpenSettings = {
            pendingScanAfterSettings = true
            permissions.openSettings()
        },
        onTitleChange = { title = it },
        onNoteChange = { note = it },
        onCategoryChange = { category = it },
        onScanClick = { launchCamera() },
        onChoosePhotoClick = {
            photoPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onUploadClick = { launchDocumentPicker() },
        onReplaceClick = {
            pendingFile = null
            ocrTextState = ""
            error = null
            showSettingsAction = false
        },
        onCancel = onDismiss,
        onSave = {
            val file = pendingFile ?: return@AddDocumentSheetContent
            saving = true
            scope.launch {
                val saved =
                    withContext(Dispatchers.IO) {
                        store.save(
                            existing = docs,
                            bytes = file.readBytes(),
                            ext = pendingExt,
                            mime = pendingMime,
                            title = title.trim(),
                            category = category,
                            source = pendingSource,
                            ocrText = ocrTextState,
                            note = note.trim(),
                        )
                    }
                saving = false
                onSaved(saved, listOf(saved) + docs)
            }
        },
    )
}

private fun queryDisplayName(
    contentResolver: android.content.ContentResolver,
    uri: Uri,
): String =
    runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }.getOrNull().orEmpty()

@Composable
fun AddDocumentSheetContent(
    hasDocument: Boolean,
    previewBitmap: Bitmap?,
    title: String,
    category: String,
    ocrReading: Boolean,
    ocrComplete: Boolean,
    saving: Boolean,
    error: String?,
    onTitleChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onScanClick: () -> Unit,
    onUploadClick: () -> Unit,
    onReplaceClick: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    note: String = "",
    onNoteChange: (String) -> Unit = {},
    onChoosePhotoClick: () -> Unit = onUploadClick,
    fileBadge: String? = null,
    fileSubtitle: String? = null,
    textSnippet: String? = null,
    indexedLabel: String = "Text indexed offline",
    showSettingsAction: Boolean = false,
    onOpenSettings: () -> Unit = {},
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography

    AppleSheetContainer(
        title = "Add Document",
        modifier = modifier,
        onDismiss = onCancel,
        dismissEnabled = !saving,
        leadingContent = {
            AppleNavTextButton(
                label = "Cancel",
                onClick = onCancel,
                enabled = !saving,
            )
        },
        trailingContent = {
            if (saving) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppleActivityIndicator(color = colors.accent, size = 18.dp)
                }
            } else {
                AppleNavTextButton(
                    label = "Save",
                    onClick = onSave,
                    enabled = hasDocument,
                    emphasized = true,
                )
            }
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
            if (!hasDocument) {
                AppleInsetGroupedSection(
                    header = "Capture",
                    footer =
                        "Scans use automatic corner detection and perspective alignment. " +
                            "Text is indexed offline on this device.",
                ) {
                    AppleListRow(
                        onClick = onScanClick,
                        showChevron = true,
                        verticalPadding = 12.dp,
                        leading = {
                            AppleCategoryBadge(
                                category = "Scan",
                                size = 34.dp,
                                prominent = true,
                                iconOverride = AppleSymbols.Scanner,
                            )
                        },
                    ) {
                        Text(
                            text = "Scan Document",
                            style = typography.headline,
                            color = colors.label,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Live camera with auto-crop and multi-page PDF",
                            style = typography.footnote,
                            color = colors.secondaryLabel,
                        )
                    }

                    AppleHairlineDivider(startIndent = 62.dp)

                    AppleListRow(
                        onClick = onChoosePhotoClick,
                        showChevron = true,
                        verticalPadding = 12.dp,
                        leading = {
                            AppleCategoryBadge(
                                category = "Photo",
                                size = 34.dp,
                                prominent = true,
                                iconOverride = AppleSymbols.PhotoOnRectangle,
                            )
                        },
                    ) {
                        Text(
                            text = "Choose Photo",
                            style = typography.headline,
                            color = colors.label,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Crop and straighten an image from your library",
                            style = typography.footnote,
                            color = colors.secondaryLabel,
                        )
                    }

                    AppleHairlineDivider(startIndent = 62.dp)

                    AppleListRow(
                        onClick = onUploadClick,
                        showChevron = true,
                        verticalPadding = 12.dp,
                        leading = {
                            AppleCategoryBadge(
                                category = "Upload",
                                size = 34.dp,
                                prominent = true,
                                iconOverride = AppleSymbols.DocumentUpload,
                            )
                        },
                    ) {
                        Text(
                            text = "Import File",
                            style = typography.headline,
                            color = colors.label,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "PDF, DOCX, TXT, Markdown, CSV, JSON, or images",
                            style = typography.footnote,
                            color = colors.secondaryLabel,
                        )
                    }
                }

                Spacer(Modifier.height(AppleSpacing.sectionGap))

                AppleInsetGroupedSection(header = "Supported Documents") {
                    val supported =
                        listOf(
                            "Identity" to "Passports, driver's licenses, national IDs, visas",
                            "Education" to "Diplomas, degrees, transcripts, course registrations",
                            "Work" to "Contracts, offer letters, agreements, certificates",
                            "Receipts" to "Invoices, tuition and exam fees, payment proofs",
                        )
                    supported.forEachIndexed { index, (cat, desc) ->
                        AppleListRow(
                            verticalPadding = 10.dp,
                            leading = { AppleCategoryBadge(category = cat, size = 28.dp) },
                        ) {
                            Text(text = cat, style = typography.subheadline, color = colors.label)
                            Text(text = desc, style = typography.caption1, color = colors.secondaryLabel)
                        }
                        if (index < supported.lastIndex) {
                            AppleHairlineDivider(startIndent = 56.dp)
                        }
                    }
                }
            } else {
                // Preview card with integrated Replace Document action
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppleSpacing.screenMargin)
                            .clip(AppleRadii.grouped)
                            .background(colors.secondarySystemGroupedBackground)
                            .border(AppleSpacing.hairline, colors.separator, AppleRadii.grouped),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(if (previewBitmap != null) 220.dp else 148.dp)
                                .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            previewBitmap != null -> {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "Document preview",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit,
                                )
                            }
                            !textSnippet.isNullOrBlank() -> {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.Start,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            painter = painterResource(AppleSymbols.DocText),
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = fileSubtitle ?: fileBadge.orEmpty(),
                                            style = typography.caption1.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.secondaryLabel,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = textSnippet,
                                        style = typography.footnote,
                                        color = colors.label,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            else -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        painter = painterResource(AppleSymbols.DocText),
                                        contentDescription = "Document preview",
                                        tint = colors.accent,
                                        modifier = Modifier.size(40.dp),
                                    )
                                    if (!fileBadge.isNullOrBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = fileSubtitle ?: fileBadge,
                                            style = typography.footnote.copy(fontWeight = FontWeight.Medium),
                                            color = colors.secondaryLabel,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    AppleHairlineDivider()
                    val replaceInteraction = remember { MutableInteractionSource() }
                    val replacePressed by replaceInteraction.collectIsPressedAsState()
                    var replaceImmediate by remember { mutableStateOf(false) }
                    val replaceActive = !saving && (replacePressed || replaceImmediate)
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppleSpacing.minTouchTarget)
                                .background(
                                    if (replaceActive) colors.systemFill else Color.Transparent,
                                ).appleImmediatePress(enabled = !saving) { replaceImmediate = it }
                                .clickable(
                                    interactionSource = replaceInteraction,
                                    indication = null,
                                    enabled = !saving,
                                    role = Role.Button,
                                    onClick = onReplaceClick,
                                ).alpha(if (replaceActive) 0.35f else 1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Replace Document",
                            style = typography.body,
                            color = if (saving) colors.tertiaryLabel else colors.accent,
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                if (ocrReading) {
                    AppleInlineBanner(
                        text = "Reading text offline...",
                        loading = true,
                        modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
                    )
                    Spacer(Modifier.height(16.dp))
                } else if (ocrComplete) {
                    AppleInlineBanner(
                        text = indexedLabel,
                        icon = AppleSymbols.TextViewfinder,
                        tint = colors.accent,
                        modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
                    )
                    Spacer(Modifier.height(16.dp))
                }

                AppleInsetGroupedSection(
                    header = "Details",
                    footer = "Optional note is indexed at title weight for instant search.",
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppleSpacing.minTouchTarget)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Title",
                            style = typography.body,
                            color = colors.label,
                            modifier = Modifier.width(56.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (title.isEmpty()) {
                                Text(
                                    text = "Document title",
                                    style = typography.body,
                                    color = colors.tertiaryLabel,
                                )
                            }
                            BasicTextField(
                                value = title,
                                onValueChange = onTitleChange,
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
                                        .fillMaxWidth()
                                        .semantics { contentDescription = "Document title" },
                            )
                        }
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
                                            onClick = { onTitleChange("") },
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
                    AppleHairlineDivider(startIndent = 16.dp)
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppleSpacing.minTouchTarget)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Note",
                            style = typography.body,
                            color = colors.label,
                            modifier = Modifier.width(56.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (note.isEmpty()) {
                                Text(
                                    text = "Add context (optional)",
                                    style = typography.body,
                                    color = colors.tertiaryLabel,
                                )
                            }
                            BasicTextField(
                                value = note,
                                onValueChange = onNoteChange,
                                singleLine = true,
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

                Spacer(Modifier.height(AppleSpacing.sectionGap))

                AppleInsetGroupedSection(header = "Category") {
                    Categories.ALL.forEachIndexed { index, cat ->
                        val isSelected = category == cat
                        AppleListRow(
                            onClick = { onCategoryChange(cat) },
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
                            Text(
                                text = cat,
                                style = typography.body,
                                color = colors.label,
                            )
                        }
                        if (index < Categories.ALL.lastIndex) {
                            AppleHairlineDivider(startIndent = 56.dp)
                        }
                    }
                }
            }

            if (!error.isNullOrBlank()) {
                Spacer(Modifier.height(16.dp))
                AppleInlineBanner(
                    text = error,
                    icon = AppleSymbols.ExclamationTriangle,
                    isError = true,
                    modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
                )
                if (showSettingsAction) {
                    Spacer(Modifier.height(12.dp))
                    AppleSecondaryButton(
                        label = "Open Settings",
                        onClick = onOpenSettings,
                        modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
                    )
                }
            }
        }
    }
}
