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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.instantdocs.app.ui.screens.AddDocumentSheet
import com.instantdocs.app.ui.screens.AddLaunchMode
import com.instantdocs.app.ui.screens.HomeScreen
import com.instantdocs.app.ui.screens.ViewerScreen
import com.instantdocs.app.ui.theme.AppleMotion
import com.instantdocs.app.ui.theme.AppleTheme

sealed interface Screen {
    data object Home : Screen

    data class Viewer(
        val docId: String,
    ) : Screen
}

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
    val store = remember { DocStore(context.applicationContext) }
    var docs by remember { mutableStateOf(store.loadAll()) }
    var query by remember { mutableStateOf("") }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var addSheetMode by remember { mutableStateOf<AddLaunchMode?>(null) }
    val showAddSheet = addSheetMode != null

    val reduceMotion = AppleTheme.reduceMotion
    val bgScale by animateFloatAsState(
        targetValue = if (showAddSheet && !reduceMotion) 0.97f else 1f,
        animationSpec = AppleMotion.standardSpring(),
        label = "sheetBgScale",
    )
    val bgCorner by animateDpAsState(
        targetValue = if (showAddSheet && !reduceMotion) 14.dp else 0.dp,
        animationSpec = AppleMotion.standardSpring(),
        label = "sheetBgCorner",
    )
    val bgBlur by animateDpAsState(
        targetValue = if (showAddSheet) 14.dp else 0.dp,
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
                            onAdd = { addSheetMode = AddLaunchMode.Picker },
                            onQuickScan = { addSheetMode = AddLaunchMode.Scan },
                            onQuickUpload = { addSheetMode = AddLaunchMode.Upload },
                            onOpen = { screen = Screen.Viewer(it.id) },
                        )

                    is Screen.Viewer -> {
                        val doc = docs.firstOrNull { it.id == current.docId }
                        if (doc == null) {
                            screen = Screen.Home
                        } else {
                            ViewerScreen(
                                doc = doc,
                                store = store,
                                onBack = { screen = Screen.Home },
                                onShown = { shown ->
                                    store.markShown(docs, shown.id)
                                    docs =
                                        docs.map {
                                            if (it.id == shown.id) {
                                                it.copy(
                                                    lastShownAt = System.currentTimeMillis(),
                                                    showCount = it.showCount + 1,
                                                )
                                            } else {
                                                it
                                            }
                                        }
                                },
                                onRenamed = { newTitle, newCategory ->
                                    docs = store.rename(docs, doc.id, newTitle, newCategory)
                                },
                                onDeleted = {
                                    docs = store.delete(docs, doc.id)
                                    screen = Screen.Home
                                },
                            )
                        }
                    }
                }
            }
        }

        // Dimming scrim behind modal Add Document sheet
        AnimatedVisibility(
            visible = showAddSheet,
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
                            onClick = { addSheetMode = null },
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
                    onDismiss = { addSheetMode = null },
                    onSaved = { saved, newDocs ->
                        docs = newDocs
                        query = saved.title
                        addSheetMode = null
                    },
                )
            }
        }
    }
}
