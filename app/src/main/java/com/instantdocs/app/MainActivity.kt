package com.instantdocs.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.instantdocs.app.search.OcrWordBox
import com.instantdocs.app.search.SearchHit
import com.instantdocs.app.search.SearchRuntime
import com.instantdocs.app.ui.screens.AddDocumentSheet
import com.instantdocs.app.ui.screens.AddLaunchMode
import com.instantdocs.app.ui.screens.CameraCaptureScreen
import com.instantdocs.app.ui.screens.HomeScreen
import com.instantdocs.app.ui.screens.OnboardingSheet
import com.instantdocs.app.ui.screens.PreloadedDocument
import com.instantdocs.app.ui.screens.ScanEditorScreen
import com.instantdocs.app.ui.screens.ScannedPage
import com.instantdocs.app.ui.screens.SettingsSheet
import com.instantdocs.app.ui.screens.SplashScreen
import com.instantdocs.app.ui.screens.ViewerScreen
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface Screen {
    data object Home : Screen

    data class Viewer(
        val docId: String,
        val initialPage: Int = 1,
        val highlightQuery: String? = null,
        val highlightBoxes: List<OcrWordBox> = emptyList(),
    ) : Screen
}

private data class ScanEditorSession(
    val pages: List<ScannedPage>,
    val source: String,
    val replaceDocId: String? = null,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InstantDocsTheme {
                App()
            }
        }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { DocStore(context.applicationContext) }
    val onboardingPrefs = remember { OnboardingPrefs(context.applicationContext) }
    var docs by remember { mutableStateOf(store.loadAll()) }
    var query by remember { mutableStateOf("") }
    var searchHits by remember { mutableStateOf<List<SearchHit>?>(null) }
    var suggestedCorrection by remember { mutableStateOf<String?>(null) }
    var searchSeq by remember { mutableLongStateOf(0L) }
    val indexingProgress by SearchRuntime.progressFlow.collectAsState()
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var addSheetMode by remember { mutableStateOf<AddLaunchMode?>(null) }
    var preloadedDoc by remember { mutableStateOf<PreloadedDocument?>(null) }
    var onboardingData by remember { mutableStateOf(onboardingPrefs.load()) }
    var showSplash by remember { mutableStateOf(true) }
    var showOnboarding by remember { mutableStateOf(false) }
    var autoOnboardingTriggered by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var tourStepIndex by remember { mutableStateOf<Int?>(null) }

    // Full-screen scanner overlays (OpenCV initializes lazily only when opened).
    var showCameraCapture by remember { mutableStateOf(false) }
    var pendingCapturePages by remember { mutableStateOf<List<ScannedPage>>(emptyList()) }
    var scanEditorSession by remember { mutableStateOf<ScanEditorSession?>(null) }

    val showAddSheet = addSheetMode != null
    val hasModalSheet = showAddSheet || showSettings || showOnboarding
    val reduceMotion = AppleTheme.reduceMotion

    LaunchedEffect(Unit) {
        delay(if (reduceMotion) 450L else 1050L)
        showSplash = false
    }

    // Warm SQLite FTS5 index off the main thread and backfill any unindexed vault files.
    LaunchedEffect(Unit) {
        SearchRuntime.syncAndBackfill(context, docs)
    }

    // Live offline FTS5 search with tiny 50ms debounce and sequence guard to drop stale replies.
    LaunchedEffect(query, docs.size, indexingProgress.ready) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            searchHits = null
            suggestedCorrection = null
            return@LaunchedEffect
        }
        val mySeq = ++searchSeq
        delay(50L)
        val response =
            withContext(Dispatchers.IO) {
                runCatching { SearchRuntime.getIndex(context).search(trimmed, limit = 60) }.getOrNull()
            }
        if (mySeq == searchSeq) {
            if (response != null) {
                searchHits = response.hits
                suggestedCorrection = response.suggestedCorrection
            } else {
                searchHits = null
                suggestedCorrection = null
            }
        }
    }

    LaunchedEffect(showSplash, onboardingData.onboardingCompleted) {
        if (!showSplash && !onboardingData.onboardingCompleted && !autoOnboardingTriggered) {
            autoOnboardingTriggered = true
            showOnboarding = true
        }
    }

    val bgScale by animateFloatAsState(
        targetValue = if (hasModalSheet && !reduceMotion) 0.97f else 1f,
        animationSpec = AppleMotion.standardSpring(),
        label = "sheetBgScale",
    )
    val bgCorner by animateDpAsState(
        targetValue = if (hasModalSheet && !reduceMotion) 14.dp else 0.dp,
        animationSpec = AppleMotion.standardSpring(),
        label = "sheetBgCorner",
    )
    val bgBlur by animateDpAsState(
        targetValue = if (hasModalSheet) 14.dp else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 220),
        label = "sheetBgBlur",
    )

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = bgScale
                        scaleY = bgScale
                    }.clip(RoundedCornerShape(bgCorner.coerceAtLeast(0.dp)))
                    .blur(bgBlur.coerceAtLeast(0.dp))
                    .background(AppleTheme.colors.systemGroupedBackground),
        ) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(tween(AppleMotion.REDUCED_FADE_MS)) togetherWith
                            fadeOut(tween(AppleMotion.REDUCED_FADE_MS))
                    } else if (targetState is Screen.Viewer) {
                        (slideInHorizontally(AppleMotion.standardSpring()) { it } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(AppleMotion.standardSpring()) { -it / 4 } + fadeOut(tween(180)))
                    } else {
                        (
                            slideInHorizontally(
                                AppleMotion.standardSpring(),
                            ) { -it / 4 } + fadeIn(tween(180))
                        ) togetherWith
                            (slideOutHorizontally(AppleMotion.standardSpring()) { it } + fadeOut(tween(180)))
                    }
                },
                label = "screenTransition",
            ) { current ->
                when (current) {
                    Screen.Home ->
                        HomeScreen(
                            docs = docs,
                            store = store,
                            query = query,
                            onQueryChange = { query = it },
                            onAdd = {
                                preloadedDoc = null
                                addSheetMode = AddLaunchMode.Picker
                            },
                            onQuickScan = {
                                preloadedDoc = null
                                addSheetMode = AddLaunchMode.Scan
                            },
                            onQuickUpload = {
                                preloadedDoc = null
                                addSheetMode = AddLaunchMode.Upload
                            },
                            onOpenSettings = { showSettings = true },
                            tourStepIndex = tourStepIndex,
                            onTourNext = {
                                val next = tourStepIndex?.let { nextTourIndex(it) }
                                tourStepIndex = next
                                if (next == null) {
                                    val updated = onboardingData.copy(tourCompleted = true)
                                    onboardingData = updated
                                    onboardingPrefs.save(updated)
                                }
                            },
                            onTourPrevious = {
                                tourStepIndex = tourStepIndex?.let { previousTourIndex(it) }
                            },
                            onTourSkip = {
                                tourStepIndex = null
                                val updated = onboardingData.copy(tourCompleted = true)
                                onboardingData = updated
                                onboardingPrefs.save(updated)
                            },
                            onDeleteDoc = { doc ->
                                docs = store.delete(docs, doc.id)
                                scope.launch(Dispatchers.IO) {
                                    runCatching { SearchRuntime.getIndex(context).removeDocument(doc.id) }
                                    SearchRuntime.refreshProgress(context)
                                }
                            },
                            searchHits = searchHits,
                            suggestedCorrection = suggestedCorrection,
                            indexingProgress = indexingProgress,
                            onApplySuggestion = { correction -> query = correction },
                            onRetryFailed = {
                                scope.launch { SearchRuntime.retryFailed(context) }
                            },
                            onOpen = { doc, hit ->
                                screen =
                                    Screen.Viewer(
                                        docId = doc.id,
                                        initialPage = hit?.bestPageNo ?: 1,
                                        highlightQuery = query.takeIf { it.isNotBlank() && hit != null },
                                        highlightBoxes = hit?.matchBoxes.orEmpty(),
                                    )
                            },
                        )

                    is Screen.Viewer -> {
                        val doc = docs.firstOrNull { it.id == current.docId }
                        if (doc == null) {
                            screen = Screen.Home
                        } else {
                            ViewerScreen(
                                doc = doc,
                                store = store,
                                initialPage = current.initialPage,
                                highlightQuery = current.highlightQuery,
                                highlightBoxes = current.highlightBoxes,
                                onBack = { screen = Screen.Home },
                                onShown = { shown ->
                                    val shownAt = System.currentTimeMillis()
                                    val nextCount = shown.showCount + 1
                                    store.markShown(docs, shown.id)
                                    docs =
                                        docs.map {
                                            if (it.id == shown.id) {
                                                it.copy(
                                                    lastShownAt = shownAt,
                                                    showCount = nextCount,
                                                )
                                            } else {
                                                it
                                            }
                                        }
                                    scope.launch(Dispatchers.IO) {
                                        runCatching {
                                            SearchRuntime.getIndex(context).updateShown(shown.id, shownAt, nextCount)
                                        }
                                    }
                                },
                                onRenamed = { newTitle, newCategory, newNote ->
                                    docs = store.rename(docs, doc.id, newTitle, newCategory, newNote)
                                    scope.launch(Dispatchers.IO) {
                                        runCatching {
                                            SearchRuntime.getIndex(context).updateTitleAndCategory(
                                                docUid = doc.id,
                                                newTitle = newTitle,
                                                newCategory = newCategory,
                                                newNote = newNote,
                                            )
                                        }
                                    }
                                },
                                onDeleted = {
                                    docs = store.delete(docs, doc.id)
                                    scope.launch(Dispatchers.IO) {
                                        runCatching { SearchRuntime.getIndex(context).removeDocument(doc.id) }
                                        SearchRuntime.refreshProgress(context)
                                    }
                                    screen = Screen.Home
                                },
                                onCropImage = { targetDoc, file ->
                                    if (file.exists()) {
                                        scanEditorSession =
                                            ScanEditorSession(
                                                pages =
                                                    listOf(
                                                        ScannedPage(
                                                            id = UUID.randomUUID().toString(),
                                                            rawFile = file,
                                                        ),
                                                    ),
                                                source = targetDoc.source,
                                                replaceDocId = targetDoc.id,
                                            )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // Dimming scrim behind modal sheets
        AnimatedVisibility(
            visible = hasModalSheet,
            enter = fadeIn(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 220)),
            exit = fadeOut(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 180)),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(AppleTheme.colors.scrim)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                when {
                                    showAddSheet -> {
                                        addSheetMode = null
                                        preloadedDoc = null
                                    }
                                    showSettings -> showSettings = false
                                    showOnboarding -> {
                                        showOnboarding = false
                                        val updated =
                                            onboardingData.copy(
                                                onboardingCompleted = true,
                                                tourCompleted = true,
                                            )
                                        onboardingData = updated
                                        onboardingPrefs.save(updated)
                                    }
                                }
                            },
                        ),
            )
        }

        // Compact bottom-anchored iOS modal sheet
        AnimatedVisibility(
            visible = showAddSheet,
            enter =
                if (reduceMotion) {
                    fadeIn(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    slideInVertically(AppleMotion.sheetSpring()) { it }
                },
            exit =
                if (reduceMotion) {
                    fadeOut(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    slideOutVertically(AppleMotion.standardSpring()) { it }
                },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 24.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AddDocumentSheet(
                    docs = docs,
                    store = store,
                    initialMode = addSheetMode ?: AddLaunchMode.Picker,
                    preloaded = preloadedDoc,
                    onRequestScan = {
                        addSheetMode = null
                        preloadedDoc = null
                        pendingCapturePages = emptyList()
                        showCameraCapture = true
                    },
                    onRequestCropImage = { imageFile, source ->
                        addSheetMode = null
                        preloadedDoc = null
                        scanEditorSession =
                            ScanEditorSession(
                                pages =
                                    listOf(
                                        ScannedPage(
                                            id = UUID.randomUUID().toString(),
                                            rawFile = imageFile,
                                        ),
                                    ),
                                source = source,
                            )
                    },
                    onDismiss = {
                        addSheetMode = null
                        preloadedDoc = null
                    },
                    onSaved = { saved, newDocs ->
                        docs = newDocs
                        query = saved.title
                        addSheetMode = null
                        preloadedDoc = null
                        scope.launch { SearchRuntime.registerNewDocument(context, saved) }
                    },
                )
            }
        }

        // Compact bottom-anchored Settings sheet
        AnimatedVisibility(
            visible = showSettings,
            enter =
                if (reduceMotion) {
                    fadeIn(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    slideInVertically(AppleMotion.sheetSpring()) { it }
                },
            exit =
                if (reduceMotion) {
                    fadeOut(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    slideOutVertically(AppleMotion.standardSpring()) { it }
                },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 24.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                SettingsSheet(
                    onDismiss = { showSettings = false },
                    onReplayTour = {
                        showSettings = false
                        screen = Screen.Home
                        tourStepIndex = 0
                    },
                    onReplayOnboarding = {
                        showSettings = false
                        screen = Screen.Home
                        tourStepIndex = null
                        showOnboarding = true
                    },
                )
            }
        }

        // First-time Welcome & Survey sheet
        AnimatedVisibility(
            visible = showOnboarding,
            enter =
                if (reduceMotion) {
                    fadeIn(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    slideInVertically(AppleMotion.sheetSpring()) { it }
                },
            exit =
                if (reduceMotion) {
                    fadeOut(tween(AppleMotion.REDUCED_FADE_MS))
                } else {
                    slideOutVertically(AppleMotion.standardSpring()) { it }
                },
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 20.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                OnboardingSheet(
                    initialData = onboardingData,
                    onComplete = { categories, input, startTour ->
                        val updated =
                            onboardingData.copy(
                                onboardingCompleted = true,
                                tourCompleted = !startTour,
                                preferredCategories = categories,
                                preferredInput = input,
                            )
                        onboardingData = updated
                        onboardingPrefs.save(updated)
                        showOnboarding = false
                        screen = Screen.Home
                        tourStepIndex = if (startTour) 0 else null
                    },
                    onSkip = {
                        val updated =
                            onboardingData.copy(
                                onboardingCompleted = true,
                                tourCompleted = true,
                            )
                        onboardingData = updated
                        onboardingPrefs.save(updated)
                        showOnboarding = false
                    },
                )
            }
        }

        // Full-screen CameraX live scanner capture
        AnimatedVisibility(
            visible = showCameraCapture,
            enter = fadeIn(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 180)),
            exit = fadeOut(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 140)),
        ) {
            CameraCaptureScreen(
                existingPageCount = pendingCapturePages.size,
                onCaptured = { file ->
                    val nextPages =
                        pendingCapturePages +
                            ScannedPage(
                                id = UUID.randomUUID().toString(),
                                rawFile = file,
                            )
                    showCameraCapture = false
                    pendingCapturePages = emptyList()
                    scanEditorSession =
                        ScanEditorSession(
                            pages = nextPages,
                            source = "scan",
                        )
                },
                onDoneMultiPage = {
                    val existing = pendingCapturePages
                    showCameraCapture = false
                    pendingCapturePages = emptyList()
                    if (existing.isNotEmpty()) {
                        scanEditorSession = ScanEditorSession(pages = existing, source = "scan")
                    }
                },
                onCancel = {
                    val existing = pendingCapturePages
                    showCameraCapture = false
                    pendingCapturePages = emptyList()
                    if (existing.isNotEmpty()) {
                        scanEditorSession = ScanEditorSession(pages = existing, source = "scan")
                    }
                },
            )
        }

        // Full-screen 4-point Perspective Crop & Filter Editor
        val activeEditor = scanEditorSession
        AnimatedVisibility(
            visible = activeEditor != null,
            enter = fadeIn(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 180)),
            exit = fadeOut(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 140)),
        ) {
            if (activeEditor != null) {
                ScanEditorScreen(
                    pages = activeEditor.pages,
                    allowAddPage = activeEditor.replaceDocId == null,
                    onPagesChange = { updatedPages ->
                        scanEditorSession = activeEditor.copy(pages = updatedPages)
                    },
                    onAddPageClick = {
                        pendingCapturePages = activeEditor.pages
                        scanEditorSession = null
                        showCameraCapture = true
                    },
                    onCancel = { scanEditorSession = null },
                    onCompleted = { outputFile: File, mime: String, _ ->
                        val replaceId = activeEditor.replaceDocId
                        scanEditorSession = null
                        if (replaceId != null) {
                            scope.launch {
                                val updatedDocs =
                                    withContext(Dispatchers.IO) {
                                        val isPdf = mime == "application/pdf"
                                        val bmp = previewBitmap(outputFile, isPdf, 1600)
                                        val extracted = if (bmp != null) ocrText(bmp) else ""
                                        val ext = if (isPdf) "pdf" else "jpg"
                                        store.replaceFile(
                                            docs = docs,
                                            docId = replaceId,
                                            bytes = outputFile.readBytes(),
                                            ext = ext,
                                            mime = mime,
                                            ocrText = extracted,
                                        )
                                    }
                                docs = updatedDocs
                                scope.launch(Dispatchers.IO) {
                                    runCatching {
                                        SearchRuntime.getIndex(context).clearContentPagesForReindex(replaceId)
                                    }
                                    SearchRuntime.enqueueIndexing(context, priorityDocUid = replaceId)
                                }
                            }
                        } else {
                            preloadedDoc =
                                PreloadedDocument(
                                    file = outputFile,
                                    mime = mime,
                                    source = activeEditor.source,
                                )
                            addSheetMode = AddLaunchMode.Picker
                        }
                    },
                )
            }
        }

        // Branded boot splash screen fading out smoothly
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(tween(if (reduceMotion) AppleMotion.REDUCED_FADE_MS else 260)),
        ) {
            SplashScreen()
        }
    }
}
