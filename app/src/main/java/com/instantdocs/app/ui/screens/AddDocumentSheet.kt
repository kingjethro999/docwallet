package com.instantdocs.app.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.instantdocs.app.Categories
import com.instantdocs.app.DocItem
import com.instantdocs.app.DocStore
import com.instantdocs.app.PermissionStatus
import com.instantdocs.app.ocrText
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

@Composable
fun AddDocumentSheet(
    docs: List<DocItem>,
    store: DocStore,
    onDismiss: () -> Unit,
    onSaved: (DocItem, List<DocItem>) -> Unit,
    initialMode: AddLaunchMode = AddLaunchMode.Picker,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingMime by remember { mutableStateOf("image/jpeg") }
    var pendingSource by remember { mutableStateOf("scan") }
    var pendingIsPdf by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Other") }
    var ocrReading by remember { mutableStateOf(false) }
    var ocrTextState by remember { mutableStateOf("") }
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
    ) {
        pendingFile = file
        pendingMime = mime
        pendingSource = source
        pendingIsPdf = mime == "application/pdf"
        title = ""
        category = "Other"
        ocrTextState = ""
        error = null
        scope.launch {
            ocrReading = true
            val text =
                withContext(Dispatchers.IO) {
                    val bmp = previewBitmap(file, mime == "application/pdf", 1600)
                    if (bmp != null) ocrText(bmp) else ""
                }
            ocrTextState = text
            if (text.isNotBlank()) {
                if (title.isBlank()) title = suggestTitle(text, "Scanned document")
                category = Categories.classify(text)
            } else if (title.isBlank()) {
                title = suggestTitle("", if (source == "scan") "Scanned document" else "Uploaded document")
            }
            ocrReading = false
        }
    }

    val cameraLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val f = pendingFile
            if (success && f != null && f.exists() && f.length() > 0) {
                processPending(f, "image/jpeg", "scan")
            } else if (initialMode == AddLaunchMode.Scan) {
                pendingFile = null
                onDismiss()
            }
        }

    fun launchCameraInternal() {
        try {
            showSettingsAction = false
            pendingScanAfterSettings = false
            error = null
            val f = File(capturesDir, "capture_${System.currentTimeMillis()}.jpg")
            pendingFile = f
            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            pendingFile = null
            error = "Unable to open camera on this device."
        }
    }

    val docLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    try {
                        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                        val ext =
                            when (mime) {
                                "application/pdf" -> "pdf"
                                "image/png" -> "png"
                                else -> "jpg"
                            }
                        val f =
                            withContext(Dispatchers.IO) {
                                val dest = File(capturesDir, "upload_${System.currentTimeMillis()}.$ext")
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    dest.outputStream().use { input.copyTo(it) }
                                }
                                dest
                            }
                        if (f.exists() && f.length() > 0) {
                            processPending(f, mime, "upload")
                        } else {
                            error = "Could not read that file."
                        }
                    } catch (_: Exception) {
                        error = "Could not read that file."
                    }
                }
            } else if (initialMode == AddLaunchMode.Upload) {
                onDismiss()
            }
        }

    val permissions =
        rememberAppPermissionsController(
            onCameraResult = { granted, status ->
                if (granted) {
                    launchCameraInternal()
                } else {
                    showSettingsAction = true
                    error =
                        if (status == PermissionStatus.PermanentlyDenied) {
                            "Camera access is turned off in Android Settings. " +
                                "Open Settings to allow scanning, or import a photo or PDF."
                        } else {
                            "Camera permission is needed to scan documents. " +
                                "Allow it or import a photo or PDF."
                        }
                }
            },
            onFilesResult = { _, _ ->
                if (pendingUploadAfterPermission) {
                    pendingUploadAfterPermission = false
                    docLauncher.launch(arrayOf("image/*", "application/pdf"))
                }
            },
            onReturnedFromSettings = { cameraGranted, _ ->
                if (cameraGranted) {
                    error = null
                    showSettingsAction = false
                    if (pendingScanAfterSettings) {
                        pendingScanAfterSettings = false
                        launchCameraInternal()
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
            PermissionStatus.Granted -> launchCameraInternal()
            PermissionStatus.PermanentlyDenied -> {
                showSettingsAction = true
                error =
                    "Camera access is turned off in Android Settings. " +
                    "Open Settings to allow scanning, or import a photo or PDF."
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
            docLauncher.launch(arrayOf("image/*", "application/pdf"))
        }
    }

    LaunchedEffect(initialMode) {
        if (!autoLaunched) {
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

    val previewBmp by produceState<Bitmap?>(null, pendingFile?.absolutePath, pendingIsPdf) {
        val file = pendingFile
        value =
            if (file != null && file.exists() && file.length() > 0) {
                withContext(Dispatchers.IO) { previewBitmap(file, pendingIsPdf, 1200) }
            } else {
                null
            }
    }

    BackHandler(enabled = !saving) { onDismiss() }

    val hasReadyFile = pendingFile?.let { it.exists() && it.length() > 0 } == true

    AddDocumentSheetContent(
        hasDocument = hasReadyFile,
        previewBitmap = previewBmp,
        title = title,
        category = category,
        ocrReading = ocrReading,
        ocrComplete = !ocrReading && ocrTextState.isNotBlank(),
        saving = saving,
        error = error,
        showSettingsAction = showSettingsAction,
        onOpenSettings = {
            pendingScanAfterSettings = true
            permissions.openSettings()
        },
        onTitleChange = { title = it },
        onCategoryChange = { category = it },
        onScanClick = { launchCamera() },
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
                        val ext =
                            when (pendingMime) {
                                "application/pdf" -> "pdf"
                                "image/png" -> "png"
                                else -> "jpg"
                            }
                        store.save(
                            existing = docs,
                            bytes = file.readBytes(),
                            ext = ext,
                            mime = pendingMime,
                            title = title.trim(),
                            category = category,
                            source = pendingSource,
                            ocrText = ocrTextState,
                        )
                    }
                saving = false
                onSaved(saved, listOf(saved) + docs)
            }
        },
    )
}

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
                    footer = "Text is indexed offline on this device so you can find documents by what they say.",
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
                            text = "Camera capture for IDs, letters, or receipts",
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
                            text = "Choose Photo or PDF",
                            style = typography.headline,
                            color = colors.label,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Import from library or files",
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
                                .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Document preview",
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                contentScale = ContentScale.Fit,
                            )
                        } else {
                            Icon(
                                painter = painterResource(AppleSymbols.DocText),
                                contentDescription = "Document preview",
                                tint = colors.accent,
                                modifier = Modifier.size(44.dp),
                            )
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
                        text = "Reading text offline…",
                        loading = true,
                        modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
                    )
                    Spacer(Modifier.height(16.dp))
                } else if (ocrComplete) {
                    AppleInlineBanner(
                        text = "Text indexed offline",
                        icon = AppleSymbols.TextViewfinder,
                        tint = colors.accent,
                        modifier = Modifier.padding(horizontal = AppleSpacing.screenMargin),
                    )
                    Spacer(Modifier.height(16.dp))
                }

                AppleInsetGroupedSection(header = "Details") {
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
