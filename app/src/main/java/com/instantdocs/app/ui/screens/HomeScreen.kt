package com.instantdocs.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.instantdocs.app.AppTour
import com.instantdocs.app.Categories
import com.instantdocs.app.DocItem
import com.instantdocs.app.DocStore
import com.instantdocs.app.SearchEngine
import com.instantdocs.app.TourTarget
import com.instantdocs.app.preview.DocumentFormatResolver
import com.instantdocs.app.preview.DocumentKind
import com.instantdocs.app.previewBitmap
import com.instantdocs.app.search.IndexingProgress
import com.instantdocs.app.search.SearchHit
import com.instantdocs.app.shareDocument
import com.instantdocs.app.ui.components.AppleActionSheet
import com.instantdocs.app.ui.components.AppleAlertAction
import com.instantdocs.app.ui.components.AppleAlertDialog
import com.instantdocs.app.ui.components.AppleContentUnavailable
import com.instantdocs.app.ui.components.AppleExpandingFab
import com.instantdocs.app.ui.components.AppleFabAction
import com.instantdocs.app.ui.components.AppleFabActionMenu
import com.instantdocs.app.ui.components.AppleHairlineDivider
import com.instantdocs.app.ui.components.AppleInlineBanner
import com.instantdocs.app.ui.components.AppleInsetGroupedSection
import com.instantdocs.app.ui.components.AppleListRow
import com.instantdocs.app.ui.components.AppleNavIconButton
import com.instantdocs.app.ui.components.AppleNavigationBar
import com.instantdocs.app.ui.components.AppleSearchBar
import com.instantdocs.app.ui.components.AppleSheetAction
import com.instantdocs.app.ui.components.AppleTourOverlay
import com.instantdocs.app.ui.components.DocThumbnail
import com.instantdocs.app.ui.components.appleImmediatePress
import com.instantdocs.app.ui.icons.AppleSymbols
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleRadii
import com.instantdocs.app.ui.theme.AppleSpacing
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val displayDateFormat = SimpleDateFormat("d MMM yyyy", Locale.getDefault())

fun formatDocDate(epochMs: Long): String = displayDateFormat.format(Date(epochMs))

private val FILTER_OPTIONS = listOf("All") + Categories.ALL

@Composable
fun HomeScreen(
    docs: List<DocItem>,
    store: DocStore,
    query: String,
    onQueryChange: (String) -> Unit,
    onAdd: () -> Unit,
    onQuickScan: () -> Unit = {},
    onQuickUpload: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    tourStepIndex: Int? = null,
    onTourNext: () -> Unit = {},
    onTourPrevious: () -> Unit = {},
    onTourSkip: () -> Unit = {},
    onDeleteDoc: (DocItem) -> Unit = {},
    searchHits: List<SearchHit>? = null,
    suggestedCorrection: String? = null,
    indexingProgress: IndexingProgress = IndexingProgress(),
    onApplySuggestion: (String) -> Unit = {},
    onRetryFailed: () -> Unit = {},
    onOpen: (DocItem, SearchHit?) -> Unit,
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf("All") }

    HomeScreenContent(
        docs = docs,
        query = query,
        selectedCategory = selectedCategory,
        onQueryChange = onQueryChange,
        onCategoryChange = { selectedCategory = it },
        onAdd = onAdd,
        onQuickScan = onQuickScan,
        onQuickUpload = onQuickUpload,
        onOpenSettings = onOpenSettings,
        tourStepIndex = tourStepIndex,
        onTourNext = onTourNext,
        onTourPrevious = onTourPrevious,
        onTourSkip = onTourSkip,
        onShareDoc = { shareDocument(context, store, it) },
        onDeleteDoc = onDeleteDoc,
        searchHits = searchHits,
        suggestedCorrection = suggestedCorrection,
        indexingProgress = indexingProgress,
        onApplySuggestion = onApplySuggestion,
        onRetryFailed = onRetryFailed,
        onOpen = { onOpen(it, null) },
        onOpenHit = onOpen,
        thumbnailContent = { doc ->
            val kind = remember(doc.mime, doc.fileName) { DocumentFormatResolver.resolve(doc.mime, doc.fileName) }
            val hasVisualPreview = kind == DocumentKind.Image || kind == DocumentKind.Pdf
            val bmp by produceState<Bitmap?>(null, doc.id, doc.fileName, hasVisualPreview) {
                value =
                    if (hasVisualPreview) {
                        withContext(Dispatchers.IO) {
                            previewBitmap(store.fileFor(doc), kind == DocumentKind.Pdf, 400)
                        }
                    } else {
                        null
                    }
            }
            val badge =
                if (!hasVisualPreview) {
                    DocumentFormatResolver.shortBadgeLabel(doc.mime, doc.fileName)
                } else {
                    null
                }
            DocThumbnail(doc = doc, bitmap = bmp, formatBadge = badge)
        },
    )
}

@Composable
fun HomeScreenContent(
    docs: List<DocItem>,
    query: String,
    selectedCategory: String,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onAdd: () -> Unit,
    onOpen: (DocItem) -> Unit,
    modifier: Modifier = Modifier,
    onQuickScan: () -> Unit = {},
    onQuickUpload: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    tourStepIndex: Int? = null,
    onTourNext: () -> Unit = {},
    onTourPrevious: () -> Unit = {},
    onTourSkip: () -> Unit = {},
    onShareDoc: (DocItem) -> Unit = {},
    onDeleteDoc: (DocItem) -> Unit = {},
    searchHits: List<SearchHit>? = null,
    suggestedCorrection: String? = null,
    indexingProgress: IndexingProgress = IndexingProgress(),
    onApplySuggestion: (String) -> Unit = {},
    onRetryFailed: () -> Unit = {},
    onOpenHit: (DocItem, SearchHit?) -> Unit = { doc, _ -> onOpen(doc) },
    initialFabExpanded: Boolean = true,
    initialFabMenuOpen: Boolean = false,
    thumbnailContent: @Composable (DocItem) -> Unit = { doc -> DocThumbnail(doc = doc, bitmap = null) },
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion

    var contextDoc by remember { mutableStateOf<DocItem?>(null) }
    var deleteConfirmDoc by remember { mutableStateOf<DocItem?>(null) }

    val listState = rememberLazyListState()
    val scrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 36
        }
    }
    val largeTitleAlpha by animateFloatAsState(
        targetValue = if (scrolled) 0f else 1f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 140),
        label = "largeTitleAlpha",
    )

    var fabExpanded by remember { mutableStateOf(initialFabExpanded) }
    var fabMenuOpen by remember { mutableStateOf(initialFabMenuOpen) }
    var interactionTick by remember { mutableLongStateOf(0L) }
    var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
    val targetBounds = remember { mutableStateMapOf<TourTarget, Rect>() }
    val tourActive = tourStepIndex != null && tourStepIndex in AppTour.steps.indices

    LaunchedEffect(tourStepIndex) {
        val step = tourStepIndex?.let { AppTour.steps.getOrNull(it) } ?: return@LaunchedEffect
        when (step.target) {
            TourTarget.Fab -> {
                fabExpanded = true
                fabMenuOpen = false
            }
            TourTarget.SearchBar, TourTarget.CategoryFilter, TourTarget.SettingsButton -> {
                listState.animateScrollToItem(0)
            }
        }
    }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            fabExpanded = false
            interactionTick++
        }
    }

    LaunchedEffect(query) {
        if (query.isNotEmpty()) {
            fabExpanded = false
        }
    }

    LaunchedEffect(interactionTick, listState.isScrollInProgress, fabMenuOpen, query) {
        if (!listState.isScrollInProgress && !fabMenuOpen && query.isEmpty() && !fabExpanded) {
            delay(2500L)
            fabExpanded = true
        }
    }

    val menuBlur by animateDpAsState(
        targetValue = if (fabMenuOpen) 12.dp else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 200),
        label = "fabMenuBlur",
    )

    BackHandler(enabled = fabMenuOpen) { fabMenuOpen = false }

    val docsById = remember(docs) { docs.associateBy { it.id } }
    val resultEntries: List<Pair<DocItem, SearchHit?>> =
        remember(docs, docsById, query, selectedCategory, searchHits) {
            val raw: List<Pair<DocItem, SearchHit?>> =
                if (query.isNotBlank() && searchHits != null) {
                    searchHits.mapNotNull { hit -> docsById[hit.docUid]?.let { it to hit } }
                } else {
                    SearchEngine.search(docs, query).map { it to null }
                }
            if (selectedCategory == "All") {
                raw
            } else {
                raw.filter { it.first.category == selectedCategory }
            }
        }
    val results = remember(resultEntries) { resultEntries.map { it.first } }

    val sectionHeader =
        when {
            query.isNotBlank() || selectedCategory != "All" -> {
                val count = results.size
                if (count == 1) "1 Result" else "$count Results"
            }
            else -> "Ready to Show"
        }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.systemGroupedBackground)
                .onGloballyPositioned { rootOriginInWindow = it.positionInWindow() },
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .blur(menuBlur)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.type == PointerEventType.Press) {
                                    fabExpanded = false
                                    interactionTick++
                                }
                            }
                        }
                    },
        ) {
            LazyColumn(
                state = listState,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 104.dp),
            ) {
                item(key = "header") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        // Large Title + Settings icon share one horizontal row and vertical center line.
                        // 48dp touch target around 24dp glyph leaves 12dp inner inset; 4dp end padding
                        // aligns the icon glyph optically flush with the 16dp content margin.
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = AppleSpacing.screenMargin, end = 4.dp, top = 8.dp, bottom = 6.dp)
                                    .alpha(largeTitleAlpha),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Documents",
                                style = typography.largeTitle,
                                color = colors.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .semantics { heading() },
                            )
                            AppleNavIconButton(
                                icon = AppleSymbols.Settings,
                                contentDescription = "Settings",
                                onClick = onOpenSettings,
                                iconSize = 24.dp,
                                touchSize = 48.dp,
                                modifier =
                                    Modifier.onGloballyPositioned { coords ->
                                        if (!scrolled) {
                                            val topLeft = coords.positionInWindow() - rootOriginInWindow
                                            targetBounds[TourTarget.SettingsButton] =
                                                Rect(
                                                    topLeft,
                                                    Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                                                )
                                        }
                                    },
                            )
                        }

                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppleSpacing.screenMargin),
                        ) {
                            if (docs.isNotEmpty() || tourActive) {
                                AppleSearchBar(
                                    query = query,
                                    onQueryChange = onQueryChange,
                                    placeholder = "Search documents",
                                    modifier =
                                        Modifier.onGloballyPositioned { coords ->
                                            val topLeft = coords.positionInWindow() - rootOriginInWindow
                                            targetBounds[TourTarget.SearchBar] =
                                                Rect(
                                                    topLeft,
                                                    Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                                                )
                                        },
                                )
                                Spacer(Modifier.height(12.dp))
                                val selectedIndex = FILTER_OPTIONS.indexOf(selectedCategory).coerceAtLeast(0)
                                Box(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .onGloballyPositioned { coords ->
                                                val topLeft = coords.positionInWindow() - rootOriginInWindow
                                                targetBounds[TourTarget.CategoryFilter] =
                                                    Rect(
                                                        topLeft,
                                                        Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                                                    )
                                            },
                                ) {
                                    CategoryFilterBar(
                                        options = FILTER_OPTIONS,
                                        selectedIndex = selectedIndex,
                                        onSelected = { onCategoryChange(FILTER_OPTIONS[it]) },
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                if (indexingProgress.isActive) {
                                    val done = (indexingProgress.total - indexingProgress.activeCount).coerceAtLeast(0)
                                    AppleInlineBanner(
                                        text =
                                            "Reading $done of ${indexingProgress.total} documents. " +
                                                "Some results may be missing.",
                                        loading = true,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                } else if (indexingProgress.failed > 0 && docs.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AppleInlineBanner(
                                            text = "${indexingProgress.failed} file(s) could not be indexed",
                                            icon = AppleSymbols.ExclamationTriangle,
                                            isError = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Retry",
                                            style = typography.footnote.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.accent,
                                            modifier =
                                                Modifier
                                                    .clip(AppleRadii.pill)
                                                    .clickable { onRetryFailed() }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(12.dp))
                                }
                                Spacer(Modifier.height(AppleSpacing.sectionGap - 12.dp))
                            }
                        }
                    }
                }

                when {
                    docs.isEmpty() -> {
                        item(key = "empty_vault") {
                            Box(
                                modifier =
                                    Modifier
                                        .fillParentMaxHeight(0.68f)
                                        .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppleContentUnavailable(
                                    icon = AppleSymbols.DocText,
                                    title = "No Documents",
                                    description =
                                        "Scan or import IDs, certificates, contracts, and receipts " +
                                            "so they stay organized and ready offline.",
                                    actionLabel = "Add Document",
                                    onAction = onAdd,
                                )
                            }
                        }
                    }

                    results.isEmpty() -> {
                        item(key = "empty_search") {
                            Box(
                                modifier =
                                    Modifier
                                        .fillParentMaxHeight(0.58f)
                                        .fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                val description =
                                    when {
                                        query.isNotBlank() && !suggestedCorrection.isNullOrBlank() ->
                                            "No exact matches for \"$query\". Did you mean \"$suggestedCorrection\"?"
                                        query.isNotBlank() ->
                                            "No documents matched \"$query\". Try fewer words or a document type."
                                        else ->
                                            "No documents saved in $selectedCategory yet."
                                    }
                                val actionLabel =
                                    when {
                                        query.isNotBlank() && !suggestedCorrection.isNullOrBlank() ->
                                            "Search \"$suggestedCorrection\""
                                        query.isNotBlank() -> "Clear Search"
                                        else -> "Show All"
                                    }
                                AppleContentUnavailable(
                                    icon = AppleSymbols.DocTextMagnifyingGlass,
                                    title = "No Results",
                                    description = description,
                                    actionLabel = actionLabel,
                                    onAction = {
                                        when {
                                            query.isNotBlank() && !suggestedCorrection.isNullOrBlank() ->
                                                onApplySuggestion(suggestedCorrection)
                                            query.isNotBlank() -> onQueryChange("")
                                            else -> onCategoryChange("All")
                                        }
                                    },
                                )
                            }
                        }
                    }

                    else -> {
                        item(key = "results_section") {
                            AppleInsetGroupedSection(header = sectionHeader) {
                                resultEntries.forEachIndexed { index, (doc, hit) ->
                                    AppleListRow(
                                        onClick = { onOpenHit(doc, hit) },
                                        onLongClick = { contextDoc = doc },
                                        showChevron = true,
                                        verticalPadding = 10.dp,
                                        leading = { thumbnailContent(doc) },
                                    ) {
                                        val titleText =
                                            if (hit != null && hit.titleHighlightRanges.isNotEmpty()) {
                                                buildHighlightedText(
                                                    text = doc.title,
                                                    ranges = hit.titleHighlightRanges,
                                                    highlightColor = colors.accent,
                                                )
                                            } else {
                                                AnnotatedString(doc.title)
                                            }
                                        Text(
                                            text = titleText,
                                            style = typography.headline,
                                            color = colors.label,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        val sourceLabel = if (doc.source == "scan") "Scan" else "Upload"
                                        val meta =
                                            buildString {
                                                append(doc.category)
                                                append(" · ")
                                                append(formatDocDate(doc.createdAt))
                                                if (hit != null && hit.bestPageNo > 1) {
                                                    append(" · Page ${hit.bestPageNo}")
                                                } else {
                                                    append(" · ")
                                                    append(sourceLabel)
                                                }
                                                if (doc.showCount > 0 && hit == null) {
                                                    append(" · ${doc.showCount}×")
                                                }
                                            }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = meta,
                                                style = typography.footnote,
                                                color = colors.secondaryLabel,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            if (hit?.matchedAmount != null) {
                                                Spacer(Modifier.width(6.dp))
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .clip(AppleRadii.pill)
                                                            .background(colors.accentSoft)
                                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                                ) {
                                                    Text(
                                                        text = hit.matchedAmount,
                                                        style =
                                                            typography.caption2.copy(
                                                                fontWeight = FontWeight.SemiBold,
                                                            ),
                                                        color = colors.accent,
                                                        maxLines = 1,
                                                    )
                                                }
                                            }
                                        }
                                        if (hit != null && hit.snippet.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text =
                                                    buildHighlightedText(
                                                        text = hit.snippet,
                                                        ranges = hit.highlightRanges,
                                                        highlightColor = colors.accent,
                                                    ),
                                                style = typography.footnote,
                                                color = colors.secondaryLabel,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    if (index < resultEntries.lastIndex) {
                                        AppleHairlineDivider(startIndent = 70.dp)
                                    }
                                }
                            }
                        }

                        if (query.isBlank() && selectedCategory == "All") {
                            item(key = "vault_footer") {
                                val totalLabel = if (docs.size == 1) "1 Document" else "${docs.size} Documents"
                                Text(
                                    text = "$totalLabel · Stored on This Device",
                                    style = typography.footnote,
                                    color = colors.secondaryLabel,
                                    textAlign = TextAlign.Center,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(top = 20.dp, start = 16.dp, end = 16.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Pinned translucent inline bar fades in when scrolling past the Large Title.
            AnimatedVisibility(
                visible = scrolled,
                enter = fadeIn(tween(if (reduceMotion) 0 else 160)),
                exit = fadeOut(tween(if (reduceMotion) 0 else 140)),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                AppleNavigationBar(
                    title = "Documents",
                    scrolled = true,
                    titleVisible = true,
                    transparentWhenTop = false,
                    trailingContent = {
                        AppleNavIconButton(
                            icon = AppleSymbols.Settings,
                            contentDescription = "Settings",
                            onClick = onOpenSettings,
                            iconSize = 24.dp,
                            touchSize = 48.dp,
                            modifier =
                                Modifier.onGloballyPositioned { coords ->
                                    if (scrolled) {
                                        val topLeft = coords.positionInWindow() - rootOriginInWindow
                                        targetBounds[TourTarget.SettingsButton] =
                                            Rect(
                                                topLeft,
                                                Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                                            )
                                    }
                                },
                        )
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = fabMenuOpen,
            enter = fadeIn(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 180)),
            exit = fadeOut(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 140)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(colors.scrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { fabMenuOpen = false },
                        ),
            )
        }

        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = AppleSpacing.screenMargin, bottom = AppleSpacing.screenMargin),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppleFabActionMenu(
                visible = fabMenuOpen,
                actions =
                    listOf(
                        AppleFabAction(
                            label = "Scan",
                            icon = AppleSymbols.Scanner,
                            onClick = {
                                fabMenuOpen = false
                                onQuickScan()
                            },
                        ),
                        AppleFabAction(
                            label = "Upload",
                            icon = AppleSymbols.DocumentUpload,
                            onClick = {
                                fabMenuOpen = false
                                onQuickUpload()
                            },
                        ),
                    ),
            )
            AppleExpandingFab(
                expanded = fabExpanded,
                menuOpen = fabMenuOpen,
                modifier =
                    Modifier.onGloballyPositioned { coords ->
                        val topLeft = coords.positionInWindow() - rootOriginInWindow
                        targetBounds[TourTarget.Fab] =
                            Rect(
                                topLeft,
                                Size(coords.size.width.toFloat(), coords.size.height.toFloat()),
                            )
                    },
                onClick = {
                    if (fabMenuOpen) {
                        fabMenuOpen = false
                    } else {
                        onAdd()
                    }
                },
                onLongClick = {
                    fabExpanded = false
                    fabMenuOpen = true
                },
            )
        }

        tourStepIndex?.takeIf { it in AppTour.steps.indices }?.let { activeIndex ->
            AppleTourOverlay(
                steps = AppTour.steps,
                currentStepIndex = activeIndex,
                targetBounds = targetBounds,
                onNext = onTourNext,
                onPrevious = onTourPrevious,
                onSkip = onTourSkip,
            )
        }
    }

    contextDoc?.let { doc ->
        AppleActionSheet(
            title = doc.title,
            actions =
                listOf(
                    AppleSheetAction("Open Document", onClick = {
                        contextDoc = null
                        onOpen(doc)
                    }),
                    AppleSheetAction("Share Document", onClick = {
                        contextDoc = null
                        onShareDoc(doc)
                    }),
                    AppleSheetAction("Delete Document", isDestructive = true, onClick = {
                        contextDoc = null
                        deleteConfirmDoc = doc
                    }),
                ),
            onDismissRequest = { contextDoc = null },
        )
    }

    deleteConfirmDoc?.let { doc ->
        AppleAlertDialog(
            title = "Delete Document?",
            message = "\"${doc.title}\" will be permanently removed from this device.",
            actions =
                listOf(
                    AppleAlertAction(
                        label = "Cancel",
                        isPreferred = true,
                        onClick = { deleteConfirmDoc = null },
                    ),
                    AppleAlertAction(
                        label = "Delete Document",
                        isDestructive = true,
                        onClick = {
                            deleteConfirmDoc = null
                            onDeleteDoc(doc)
                        },
                    ),
                ),
            onDismissRequest = { deleteConfirmDoc = null },
        )
    }
}

private fun buildHighlightedText(
    text: String,
    ranges: List<IntRange>,
    highlightColor: androidx.compose.ui.graphics.Color,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        for (range in ranges) {
            val start = range.first.coerceIn(0, text.length)
            val end = (range.last + 1).coerceIn(start, text.length)
            if (end > start) {
                addStyle(
                    style = SpanStyle(color = highlightColor, fontWeight = FontWeight.SemiBold),
                    start = start,
                    end = end,
                )
            }
        }
    }

@Composable
private fun CategoryFilterBar(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion
    val haptics = LocalHapticFeedback.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { index, title ->
            val isSelected = index == selectedIndex
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            var immediatePressed by remember { mutableStateOf(false) }
            val active = pressed || immediatePressed
            val pillScale by animateFloatAsState(
                targetValue = if (active && !reduceMotion) 0.96f else 1f,
                animationSpec = if (reduceMotion) tween(0) else AppleMotion.pressSpring(),
                label = "filterPillScale_$index",
            )
            val pillAlpha by animateFloatAsState(
                targetValue = if (active) 0.72f else 1f,
                animationSpec = if (active) tween(0) else tween(140),
                label = "filterPillAlpha_$index",
            )
            Box(
                modifier =
                    Modifier
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                        }.clip(AppleRadii.pill)
                        .background(if (isSelected) colors.accentFill else colors.tertiarySystemFill)
                        .appleImmediatePress(enabled = true) { immediatePressed = it }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                if (!isSelected) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onSelected(index)
                            },
                        ).alpha(pillAlpha)
                        .semantics { selected = isSelected }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    style =
                        typography.footnote.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                    color = if (isSelected) colors.onAccent else colors.label,
                    maxLines = 1,
                )
            }
        }
    }
}
