package com.docwallet.app.ui.previews

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.docwallet.app.DocItem
import com.docwallet.app.ui.components.AppleAlertAction
import com.docwallet.app.ui.components.AppleAlertDialog
import com.docwallet.app.ui.screens.AddDocumentSheetContent
import com.docwallet.app.ui.screens.HomeScreenContent
import com.docwallet.app.ui.screens.ViewerScreenContent
import com.docwallet.app.ui.theme.AppleTheme

private const val SAMPLE_NOW = 1_798_496_522_000L
private const val DAY_MS = 24L * 60L * 60L * 1000L

private val sampleDocs =
    listOf(
        DocItem(
            id = "1",
            title = "Admission Letter — Computer Science",
            category = "School",
            fileName = "admission.pdf",
            mime = "application/pdf",
            source = "scan",
            createdAt = SAMPLE_NOW - 12 * DAY_MS,
            lastShownAt = SAMPLE_NOW - 3_600_000L,
            showCount = 6,
            ocrText = "University of Lagos offer of provisional admission B.Sc Computer Science",
        ),
        DocItem(
            id = "2",
            title = "NIN Slip",
            category = "Identity",
            fileName = "nin.jpg",
            mime = "image/jpeg",
            source = "scan",
            createdAt = SAMPLE_NOW - 30 * DAY_MS,
            lastShownAt = SAMPLE_NOW - 2 * DAY_MS,
            showCount = 3,
            ocrText = "National Identity Management Commission NIN slip",
        ),
        DocItem(
            id = "3",
            title = "Driver’s License",
            category = "Identity",
            fileName = "license.jpg",
            mime = "image/jpeg",
            source = "upload",
            createdAt = SAMPLE_NOW - 90 * DAY_MS,
            lastShownAt = SAMPLE_NOW - 14 * DAY_MS,
            showCount = 1,
            ocrText = "Federal Republic driving licence class B",
        ),
        DocItem(
            id = "4",
            title = "School Fees Receipt — 2026",
            category = "Receipt",
            fileName = "receipt.pdf",
            mime = "application/pdf",
            source = "upload",
            createdAt = SAMPLE_NOW - 4 * DAY_MS,
            ocrText = "Payment receipt tuition total paid ₦145,000",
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

@Preview(name = "Add Initial Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun AddInitialLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(AppleTheme.colors.scrim)
                    .padding(top = 28.dp),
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

@Preview(name = "Add Initial Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AddInitialDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(AppleTheme.colors.scrim)
                    .padding(top = 28.dp),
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

@Preview(name = "Add Loaded Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun AddLoadedLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(AppleTheme.colors.scrim)
                    .padding(top = 28.dp),
        ) {
            AddDocumentSheetContent(
                hasDocument = true,
                previewBitmap = null,
                title = "NIN Slip",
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

@Preview(name = "Add Loaded Dark", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun AddLoadedDarkPreview() {
    AppleTheme(darkTheme = true, reduceMotion = true) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(AppleTheme.colors.scrim)
                    .padding(top = 28.dp),
        ) {
            AddDocumentSheetContent(
                hasDocument = true,
                previewBitmap = null,
                title = "NIN Slip",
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

@Preview(name = "Viewer Light", widthDp = 393, heightDp = 852, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun ViewerLightPreview() {
    AppleTheme(darkTheme = false, reduceMotion = true) {
        ViewerScreenContent(
            doc = sampleDocs.first(),
            bitmap = null,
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
    AppleTheme(darkTheme = true, reduceMotion = true) {
        ViewerScreenContent(
            doc = sampleDocs.first(),
            bitmap = null,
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
            message = "\"NIN Slip\" will be permanently removed from this device.",
            actions =
                listOf(
                    AppleAlertAction(label = "Cancel", isPreferred = true, onClick = {}),
                    AppleAlertAction(label = "Delete", isDestructive = true, onClick = {}),
                ),
            onDismissRequest = {},
        )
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
            message = "\"NIN Slip\" will be permanently removed from this device.",
            actions =
                listOf(
                    AppleAlertAction(label = "Cancel", isPreferred = true, onClick = {}),
                    AppleAlertAction(label = "Delete", isDestructive = true, onClick = {}),
                ),
            onDismissRequest = {},
        )
    }
}
