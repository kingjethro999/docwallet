package com.instantdocs.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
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
import com.instantdocs.app.previewBitmap
import com.instantdocs.app.shareDocument
import com.instantdocs.app.ui.components.AppleActionSheet
import com.instantdocs.app.ui.components.AppleActivityIndicator
import com.instantdocs.app.ui.components.AppleAlertAction
import com.instantdocs.app.ui.components.AppleAlertDialog
import com.instantdocs.app.ui.components.AppleCategoryBadge
import com.instantdocs.app.ui.components.AppleHairlineDivider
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
import kotlinx.coroutines.withContext

@Composable
fun ViewerScreen(
    doc: DocItem,
    store: DocStore,
    onBack: () -> Unit,
    onShown: (DocItem) -> Unit,
    onRenamed: (String, String) -> Unit,
    onDeleted: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(doc.id) { onShown(doc) }

    val bmp by produceState<Bitmap?>(null, doc.id) {
        value =
            withContext(Dispatchers.IO) {
                previewBitmap(store.fileFor(doc), doc.mime == "application/pdf", 2048)
            }
    }

    ViewerScreenContent(
        doc = doc,
        bitmap = bmp,
        isLoading = bmp == null,
        onBack = onBack,
        onShare = { shareDocument(context, store, doc) },
        onRenamed = onRenamed,
        onDeleted = onDeleted,
    )
}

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
    val reduceMotion = AppleTheme.reduceMotion

    var showChrome by remember { mutableStateOf(true) }
    var showActionSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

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

    BackHandler {
        when {
            showDeleteDialog -> showDeleteDialog = false
            showActionSheet -> showActionSheet = false
            showInfoSheet -> showInfoSheet = false
            showEditSheet -> showEditSheet = false
            else -> onBack()
        }
    }

    val sourceLabel = if (doc.source == "scan") "Scanned" else "Uploaded"
    val viewerBg = if (showChrome) colors.systemBackground else Color.Black
    val hasOverlaySheet = showInfoSheet || showEditSheet
    val viewerBlur by animateDpAsState(
        targetValue = if (hasOverlaySheet) 14.dp else 0.dp,
        animationSpec =
            tweenOrZero(reduceMotion).let {
                androidx.compose.animation.core
                    .tween(it.durationMillis)
            },
        label = "viewerBlur",
    )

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
                    .blur(viewerBlur)
                    .pointerInput(doc.id) {
                        detectTapGestures(
                            onTap = { showChrome = !showChrome },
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
        ) {
            // Document canvas
            Box(
                modifier = Modifier.fillMaxSize(),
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
                        AppleActivityIndicator(
                            color = if (showChrome) colors.secondaryLabel else Color.White,
                            size = 26.dp,
                        )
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

            // Top translucent navigation bar
            AnimatedVisibility(
                visible = showChrome,
                enter = fadeIn(tweenOrZero(reduceMotion)),
                exit = fadeOut(tweenOrZero(reduceMotion)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                AppleNavigationBar(
                    title = doc.title,
                    subtitle = "${doc.category} · ${formatDocDate(doc.createdAt)}",
                    scrolled = true,
                    transparentWhenTop = false,
                    leadingContent = {
                        AppleNavBackButton(label = "Back", onClick = onBack)
                    },
                    trailingContent = {
                        AppleNavIconButton(
                            icon = AppleSymbols.EllipsisCircle,
                            contentDescription = "Document actions",
                            onClick = { showActionSheet = true },
                        )
                    },
                )
            }

            // Bottom translucent iOS Quick Look toolbar
            AnimatedVisibility(
                visible = showChrome,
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
                                .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppleNavIconButton(
                            icon = AppleSymbols.Share,
                            contentDescription = "Share document",
                            onClick = onShare,
                        )
                        AppleNavIconButton(
                            icon = AppleSymbols.InfoCircle,
                            contentDescription = "Document info",
                            onClick = { showInfoSheet = true },
                        )
                        AppleNavIconButton(
                            icon = AppleSymbols.Pencil,
                            contentDescription = "Edit details",
                            onClick = { showEditSheet = true },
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
                    onSave = { newTitle, newCategory ->
                        onRenamed(newTitle, newCategory)
                        showEditSheet = false
                    },
                )
            }
        }
    }

    if (showActionSheet) {
        AppleActionSheet(
            title = doc.title,
            actions =
                listOf(
                    AppleSheetAction("Share Document", onClick = {
                        showActionSheet = false
                        onShare()
                    }),
                    AppleSheetAction("Edit Details", onClick = {
                        showActionSheet = false
                        showEditSheet = true
                    }),
                    AppleSheetAction("Document Info", onClick = {
                        showActionSheet = false
                        showInfoSheet = true
                    }),
                    AppleSheetAction("Delete Document", isDestructive = true, onClick = {
                        showActionSheet = false
                        showDeleteDialog = true
                    }),
                ),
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
    androidx.compose.animation.core.tween<Float>(
        durationMillis = if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 180,
    )

@Composable
private fun DocumentInfoSheet(
    doc: DocItem,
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
                InfoRow("Source", sourceLabel)
                AppleHairlineDivider(startIndent = 16.dp)
                InfoRow("Saved", formatDocDate(doc.createdAt))
                AppleHairlineDivider(startIndent = 16.dp)
                InfoRow("Times Shown", doc.showCount.toString())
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
    onSave: (String, String) -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    var title by remember(doc.id) { mutableStateOf(doc.title) }
    var category by remember(doc.id) { mutableStateOf(doc.category) }

    AppleSheetContainer(
        title = "Edit Details",
        onDismiss = onDismiss,
        leadingContent = { AppleNavTextButton(label = "Cancel", onClick = onDismiss) },
        trailingContent = {
            AppleNavTextButton(
                label = "Save",
                emphasized = true,
                enabled = title.isNotBlank(),
                onClick = { onSave(title.trim(), category) },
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
        }
    }
}
