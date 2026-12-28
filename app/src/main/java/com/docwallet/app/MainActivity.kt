package com.docwallet.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

sealed interface Screen {
    data object Home : Screen
    data object Add : Screen
    data class Viewer(val docId: String) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DocWalletTheme {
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

    when (val s = screen) {
        Screen.Home -> HomeScreen(
            docs = docs,
            store = store,
            query = query,
            onQueryChange = { query = it },
            onAdd = { screen = Screen.Add },
            onOpen = { screen = Screen.Viewer(it.id) }
        )

        Screen.Add -> AddScreen(
            docs = docs,
            store = store,
            onBack = { screen = Screen.Home },
            onSaved = { saved, newDocs ->
                docs = newDocs
                // Land on home with the saved document already found:
                // instant proof of the find-it-in-seconds promise.
                query = saved.title
                screen = Screen.Home
            }
        )

        is Screen.Viewer -> {
            val doc = docs.firstOrNull { it.id == s.docId }
            if (doc == null) {
                screen = Screen.Home
            } else {
                ViewerScreen(
                    doc = doc,
                    store = store,
                    onBack = { screen = Screen.Home },
                    onShown = { shown ->
                        // Persist first (from the pre-show list), then reflect in memory.
                        store.markShown(docs, shown.id)
                        docs = docs.map {
                            if (it.id == shown.id) {
                                it.copy(lastShownAt = System.currentTimeMillis(), showCount = it.showCount + 1)
                            } else it
                        }
                    },
                    onDeleted = {
                        docs = store.delete(docs, doc.id)
                        screen = Screen.Home
                    }
                )
            }
        }
    }
}
