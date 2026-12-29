package com.instantdocs.app.ui.previews

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.instantdocs.app.DocItem
import com.instantdocs.app.OnboardingStep
import com.instantdocs.app.preview.DocxBlock
import com.instantdocs.app.preview.DocxTextRun
import com.instantdocs.app.scanner.NormalizedQuad
import com.instantdocs.app.search.SearchHit
import com.instantdocs.app.search.SearchMatchKind
import com.instantdocs.app.ui.components.AppleAlertAction
import com.instantdocs.app.ui.components.AppleAlertDialog
import com.instantdocs.app.ui.screens.AddDocumentSheetContent
import com.instantdocs.app.ui.screens.DocxBlocksView
import com.instantdocs.app.ui.screens.HomeScreenContent
import com.instantdocs.app.ui.screens.OnboardingSheetContent
import com.instantdocs.app.ui.screens.PlainTextLinesView
import com.instantdocs.app.ui.screens.ScanCropStageContent
import com.instantdocs.app.ui.screens.SettingsSheetContent
import com.instantdocs.app.ui.screens.SplashScreen
import com.instantdocs.app.ui.screens.UnsupportedDocumentRenderer
import com.instantdocs.app.ui.screens.ViewerScreenContent
import com.instantdocs.app.ui.theme.AppleTheme

private const val SAMPLE_NOW = 1_798_496_522_000L
private const val DAY_MS = 24L * 60L * 60L * 1000L

@Composable
private fun rememberSampleDocumentBitmap(): Bitmap =
    remember {
        val width = 600
        val height = 780
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            val canvas = Canvas(this)
            canvas.drawColor(android.graphics.Color.WHITE)

            val accent =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor("#C93B00")
                }
            val dark =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor("#1C1C1E")
                }
            val line =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor("#D1D1D6")
                }
            val soft =
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor("#F2F2F7")
                }

            // Header bar and seal
            canvas.drawRoundRect(RectF(48f, 54f, 152f, 68f), 7f, 7f, accent)
            canvas.drawRoundRect(RectF(48f, 94f, 410f, 118f), 6f, 6f, dark)
            canvas.drawRoundRect(RectF(48f, 134f, 300f, 150f), 6f, 6f, line)
            canvas.drawRect(48f, 184f, 552f, 187f, line)

            // Body paragraphs
            val rows = listOf(224f, 254f, 284f, 314f, 370f, 400f, 430f, 460f, 490f)
            rows.forEachIndexed { i, y ->
                val endX = if (i == 3 || i == 8) 380f else 552f
                canvas.drawRoundRect(RectF(48f, y, endX, y + 14f), 5f, 5f, line)
            }

            // Footer card and signature
            canvas.drawRoundRect(RectF(48f, 560f, 552f, 692f), 14f, 14f, soft)
            canvas.drawRoundRect(RectF(76f, 594f, 260f, 610f), 5f, 5f, dark)
            canvas.drawRoundRect(RectF(76f, 628f, 360f, 640f), 5f, 5f, line)
            canvas.drawRoundRect(RectF(76f, 654f, 290f, 666f), 5f, 5f, line)
            canvas.drawRoundRect(RectF(460f, 592f, 524f, 656f), 12f, 12f, accent)
        }
    }

private val sampleDocs =
    listOf(
        DocItem(
            id = "1",
            title = "Graduation Certificate",
            category = "Education",
            fileName = "graduation.pdf",
            mime = "application/pdf",
            source = "scan",
            createdAt = SAMPLE_NOW - 12 * DAY_MS,
            lastShownAt = SAMPLE_NOW - 3_600_000L,
            showCount = 6,
            ocrText = "Bachelor of Science graduation diploma university",
        ),
        DocItem(
            id = "2",
            title = "Employment Contract",
            category = "Work",
            fileName = "contract.pdf",
            mime = "application/pdf",
            source = "upload",
            createdAt = SAMPLE_NOW - 30 * DAY_MS,
            lastShownAt = SAMPLE_NOW - 2 * DAY_MS,
            showCount = 3,
            ocrText = "Offer of employment agreement and compensation terms",
        ),
        DocItem(
            id = "3",
            title = "Passport Copy",
            category = "Identity",
            fileName = "passport.jpg",
            mime = "image/jpeg",
            source = "scan",
            createdAt = SAMPLE_NOW - 90 * DAY_MS,
            lastShownAt = SAMPLE_NOW - 14 * DAY_MS,
            showCount = 1,
            ocrText = "International passport identity travel document",
        ),
        DocItem(
            id = "4",
            title = "Tuition Fee Receipt",
            category = "Receipts",
            fileName = "receipt.pdf",
            mime = "application/pdf",
            source = "upload",
            createdAt = SAMPLE_NOW - 4 * DAY_MS,
            ocrText = "Payment receipt tuition total paid 2400",
        ),
    )

@Preview(name = "Home Empty Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun HomeEmptyLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = emptyList(),
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Home Empty Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeEmptyDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = emptyList(),
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Home Populated Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun HomePopulatedLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Home Populated Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomePopulatedDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Home Search Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun HomeSearchLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "admission letter",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Home Search Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeSearchDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "passport",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Home FAB Menu Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun HomeFabMenuLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
            initialFabExpanded = false,
            initialFabMenuOpen = true,
        )
    }
}

@Preview(name = "Home FAB Menu Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HomeFabMenuDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
            initialFabExpanded = false,
            initialFabMenuOpen = true,
        )
    }
}

@Preview(name = "Add Initial Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun AddInitialLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().blur(14.dp)) {
                HomeScreenContent(
                    docs = sampleDocs,
                    query = "",
                    selectedCategory = "All",
                    onQueryChange = {},
                    onCategoryChange = {},
                    onAdd = {},
                    onOpen = {},
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(AppleTheme.colors.scrim),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AddDocumentSheetContent(
                    hasDocument = false,
                    previewBitmap = null,
                    title = "",
                    category = "Other",
                    ocrReading = false,
                    ocrComplete = false,
                    saving = false,
                    error = null,
                    onTitleChange = {},
                    onCategoryChange = {},
                    onScanClick = {},
                    onUploadClick = {},
                    onReplaceClick = {},
                    onCancel = {},
                    onSave = {},
                )
            }
        }
    }
}

@Preview(name = "Add Initial Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AddInitialDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().blur(14.dp)) {
                HomeScreenContent(
                    docs = sampleDocs,
                    query = "",
                    selectedCategory = "All",
                    onQueryChange = {},
                    onCategoryChange = {},
                    onAdd = {},
                    onOpen = {},
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(AppleTheme.colors.scrim),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AddDocumentSheetContent(
                    hasDocument = false,
                    previewBitmap = null,
                    title = "",
                    category = "Other",
                    ocrReading = false,
                    ocrComplete = false,
                    saving = false,
                    error = null,
                    onTitleChange = {},
                    onCategoryChange = {},
                    onScanClick = {},
                    onUploadClick = {},
                    onReplaceClick = {},
                    onCancel = {},
                    onSave = {},
                )
            }
        }
    }
}

@Preview(name = "Add Loaded Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun AddLoadedLightPreview() {
    val mockDoc = rememberSampleDocumentBitmap()
    AppleTheme(darkTheme = false, reduceMotion = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().blur(14.dp)) {
                HomeScreenContent(
                    docs = sampleDocs,
                    query = "",
                    selectedCategory = "All",
                    onQueryChange = {},
                    onCategoryChange = {},
                    onAdd = {},
                    onOpen = {},
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(AppleTheme.colors.scrim),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AddDocumentSheetContent(
                    hasDocument = true,
                    previewBitmap = mockDoc,
                    title = "Passport Copy",
                    category = "Identity",
                    ocrReading = false,
                    ocrComplete = true,
                    saving = false,
                    error = null,
                    onTitleChange = {},
                    onCategoryChange = {},
                    onScanClick = {},
                    onUploadClick = {},
                    onReplaceClick = {},
                    onCancel = {},
                    onSave = {},
                )
            }
        }
    }
}

@Preview(name = "Add Loaded Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AddLoadedDarkPreview() {
    val mockDoc = rememberSampleDocumentBitmap()
    AppleTheme(darkTheme = true, reduceMotion = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().blur(14.dp)) {
                HomeScreenContent(
                    docs = sampleDocs,
                    query = "",
                    selectedCategory = "All",
                    onQueryChange = {},
                    onCategoryChange = {},
                    onAdd = {},
                    onOpen = {},
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(AppleTheme.colors.scrim),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AddDocumentSheetContent(
                    hasDocument = true,
                    previewBitmap = mockDoc,
                    title = "Passport Copy",
                    category = "Identity",
                    ocrReading = false,
                    ocrComplete = true,
                    saving = false,
                    error = null,
                    onTitleChange = {},
                    onCategoryChange = {},
                    onScanClick = {},
                    onUploadClick = {},
                    onReplaceClick = {},
                    onCancel = {},
                    onSave = {},
                )
            }
        }
    }
}

@Preview(name = "Viewer Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun ViewerLightPreview() {
    val mockDoc = rememberSampleDocumentBitmap()
    AppleTheme(darkTheme = false, reduceMotion = true) {
        ViewerScreenContent(
            doc = sampleDocs.first(),
            bitmap = mockDoc,
            isLoading = false,
            onBack = {},
            onRenamed = { _, _ -> },
            onDeleted = {},
        )
    }
}

@Preview(name = "Viewer Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ViewerDarkPreview() {
    val mockDoc = rememberSampleDocumentBitmap()
    AppleTheme(darkTheme = true, reduceMotion = true) {
        ViewerScreenContent(
            doc = sampleDocs.first(),
            bitmap = mockDoc,
            isLoading = false,
            onBack = {},
            onRenamed = { _, _ -> },
            onDeleted = {},
        )
    }
}

@Preview(name = "Alert Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun AlertAndSheetLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
        AppleAlertDialog(
            title = "Delete Document?",
            message = "\"Passport Copy\" will be permanently removed from this device.",
            actions =
                listOf(
                    AppleAlertAction(label = "Cancel", isPreferred = true, onClick = {}),
                    AppleAlertAction(label = "Delete", isDestructive = true, onClick = {}),
                ),
            onDismissRequest = {},
        )
    }
}

@Preview(name = "Splash Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun SplashLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        SplashScreen(animateEntrance = false)
    }
}

@Preview(name = "Splash Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SplashDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        SplashScreen(animateEntrance = false)
    }
}

@Preview(name = "Onboarding Welcome Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun OnboardingWelcomeLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().blur(14.dp)) {
                HomeScreenContent(
                    docs = emptyList(),
                    query = "",
                    selectedCategory = "All",
                    onQueryChange = {},
                    onCategoryChange = {},
                    onAdd = {},
                    onOpen = {},
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(AppleTheme.colors.scrim),
                contentAlignment = Alignment.BottomCenter,
            ) {
                OnboardingSheetContent(
                    step = OnboardingStep.Welcome,
                    selectedCategories = emptySet(),
                    preferredInput = "both",
                    cameraGranted = false,
                    cameraDeniedHint = false,
                    wantTour = true,
                    onToggleCategory = {},
                    onSelectInput = {},
                    onToggleCamera = {},
                    onOpenSettings = {},
                    onToggleTour = {},
                    onBack = {},
                    onNext = {},
                    onSkip = {},
                )
            }
        }
    }
}

@Preview(name = "Onboarding Survey Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun OnboardingSurveyDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().blur(14.dp)) {
                HomeScreenContent(
                    docs = emptyList(),
                    query = "",
                    selectedCategory = "All",
                    onQueryChange = {},
                    onCategoryChange = {},
                    onAdd = {},
                    onOpen = {},
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(AppleTheme.colors.scrim),
                contentAlignment = Alignment.BottomCenter,
            ) {
                OnboardingSheetContent(
                    step = OnboardingStep.SurveyCategories,
                    selectedCategories = setOf("Identity", "Education"),
                    preferredInput = "both",
                    cameraGranted = false,
                    cameraDeniedHint = false,
                    wantTour = true,
                    onToggleCategory = {},
                    onSelectInput = {},
                    onToggleCamera = {},
                    onOpenSettings = {},
                    onToggleTour = {},
                    onBack = {},
                    onNext = {},
                    onSkip = {},
                )
            }
        }
    }
}

@Preview(name = "Tour Step 1 Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun TourStep1LightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
            tourStepIndex = 0,
        )
    }
}

@Preview(name = "Tour Step 2 Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun TourStep2DarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
            tourStepIndex = 1,
        )
    }
}

@Preview(name = "Settings Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SettingsDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxSize().blur(14.dp)) {
                HomeScreenContent(
                    docs = sampleDocs,
                    query = "",
                    selectedCategory = "All",
                    onQueryChange = {},
                    onCategoryChange = {},
                    onAdd = {},
                    onOpen = {},
                )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(AppleTheme.colors.scrim),
                contentAlignment = Alignment.BottomCenter,
            ) {
                SettingsSheetContent(
                    cameraGranted = true,
                    onCameraClick = {},
                    onReplayTour = {},
                    onReplayOnboarding = {},
                    onDismiss = {},
                )
            }
        }
    }
}

@Preview(name = "Alert Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AlertAndSheetDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
        AppleAlertDialog(
            title = "Delete Document?",
            message = "\"Passport Copy\" will be permanently removed from this device.",
            actions =
                listOf(
                    AppleAlertAction(label = "Cancel", isPreferred = true, onClick = {}),
                    AppleAlertAction(label = "Delete", isDestructive = true, onClick = {}),
                ),
            onDismissRequest = {},
        )
    }
}

private val sampleDocxBlocks =
    listOf(
        DocxBlock.HeadingBlock(1, listOf(DocxTextRun("Employment Agreement"))),
        DocxBlock.ParagraphBlock(
            listOf(
                DocxTextRun("This agreement confirms "),
                DocxTextRun("full-time employment", bold = true),
                DocxTextRun(" starting on "),
                DocxTextRun("January 15", italic = true),
                DocxTextRun("."),
            ),
        ),
        DocxBlock.ParagraphBlock(
            runs = listOf(DocxTextRun("Annual leave and health coverage included")),
            listPrefix = "•",
        ),
        DocxBlock.TableBlock(
            rows =
                listOf(
                    listOf(listOf(DocxTextRun("Term")), listOf(DocxTextRun("Details"))),
                    listOf(listOf(DocxTextRun("Role")), listOf(DocxTextRun("Software Engineer"))),
                    listOf(listOf(DocxTextRun("Location")), listOf(DocxTextRun("Hybrid"))),
                ),
        ),
    )

@Preview(name = "Scan Crop Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun ScanEditorCropLightPreview() {
    val mockDoc = rememberSampleDocumentBitmap()
    AppleTheme(darkTheme = false, reduceMotion = true) {
        ScanCropStageContent(
            bitmap = mockDoc,
            quad = NormalizedQuad.DefaultInset,
            title = "Adjust Corners",
            isFullImage = false,
            onQuadDrag = {},
            onCancel = {},
            onApply = {},
            onRotate = {},
            onAutoDetect = {},
            onToggleFullImage = {},
        )
    }
}

@Preview(name = "Scan Crop Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ScanEditorCropDarkPreview() {
    val mockDoc = rememberSampleDocumentBitmap()
    AppleTheme(darkTheme = true, reduceMotion = true) {
        ScanCropStageContent(
            bitmap = mockDoc,
            quad = NormalizedQuad.DefaultInset,
            title = "Adjust Corners",
            isFullImage = false,
            onQuadDrag = {},
            onCancel = {},
            onApply = {},
            onRotate = {},
            onAutoDetect = {},
            onToggleFullImage = {},
        )
    }
}

@Preview(name = "Viewer DOCX Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun ViewerDocxLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        DocxBlocksView(blocks = sampleDocxBlocks)
    }
}

@Preview(name = "Viewer DOCX Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ViewerDocxDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        DocxBlocksView(blocks = sampleDocxBlocks)
    }
}

@Preview(name = "Viewer Text Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ViewerPlainTextDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        PlainTextLinesView(
            lines =
                listOf(
                    "{",
                    "  \"document\": \"Instant Docs\",",
                    "  \"offline\": true,",
                    "  \"webview\": false",
                    "}",
                ),
            monospace = true,
        )
    }
}

@Preview(name = "Viewer Unsupported Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun ViewerUnsupportedLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        UnsupportedDocumentRenderer(
            doc =
                sampleDocs.first().copy(
                    title = "Annual Budget",
                    fileName = "budget.xlsx",
                    mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                ),
            fileSizeBytes = 248_320L,
            onOpenExternally = {},
        )
    }
}

@Preview(name = "Header Small 320dp Light", widthDp = 320, heightDp = 640, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun HeaderSmallLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Header Large 412dp Dark", widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun HeaderLargeDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(
    name = "Header FontScale 1.5x Dark",
    widthDp = 360,
    heightDp = 780,
    fontScale = 1.5f,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun HeaderFontScaleDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
        )
    }
}

@Preview(name = "Search Snippet Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun SearchSnippetLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "tuition 30k",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
            searchHits =
                listOf(
                    SearchHit(
                        docUid = "4",
                        bestPageNo = 2,
                        score = 720.0,
                        snippet = "...application fee paid to Lincoln College for ₦30,000.00...",
                        highlightRanges = listOf(45..53),
                        titleHighlightRanges = listOf(0..6),
                        matchedAmount = "₦30,000",
                        matchKinds = setOf(SearchMatchKind.Exact, SearchMatchKind.Amount),
                        matchBoxes = emptyList(),
                    ),
                ),
        )
    }
}

@Preview(name = "Search Snippet Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SearchSnippetDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        HomeScreenContent(
            docs = sampleDocs,
            query = "tuition 30k",
            selectedCategory = "All",
            onQueryChange = {},
            onCategoryChange = {},
            onAdd = {},
            onOpen = {},
            searchHits =
                listOf(
                    SearchHit(
                        docUid = "4",
                        bestPageNo = 2,
                        score = 720.0,
                        snippet = "...application fee paid to Lincoln College for ₦30,000.00...",
                        highlightRanges = listOf(45..53),
                        titleHighlightRanges = listOf(0..6),
                        matchedAmount = "₦30,000",
                        matchKinds = setOf(SearchMatchKind.Exact, SearchMatchKind.Amount),
                        matchBoxes = emptyList(),
                    ),
                ),
        )
    }
}
