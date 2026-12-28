package com.docwallet.app

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val dateFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
fun fmtDate(ms: Long): String = dateFmt.format(Date(ms))

@Composable
fun DocThumbnail(doc: DocItem, store: DocStore, modifier: Modifier = Modifier) {
    val bmp by produceState<Bitmap?>(null, doc.id) {
        value = withContext(Dispatchers.IO) {
            previewBitmap(store.fileFor(doc), doc.mime == "application/pdf", 400)
        }
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val b = bmp
        if (b != null) {
            Image(b.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Text(
                doc.category.firstOrNull()?.toString() ?: "?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    docs: List<DocItem>,
    store: DocStore,
    query: String,
    onQueryChange: (String) -> Unit,
    onAdd: () -> Unit,
    onOpen: (DocItem) -> Unit
) {
    // Filtering happens during composition on every keystroke — no debounce,
    // no loading state. The index is already in memory.
    val results = remember(docs, query) { SearchEngine.search(docs, query) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("DocWallet", fontWeight = FontWeight.SemiBold) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add document")
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Search your documents", maxLines = 1) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp)
            )

            if (docs.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("No documents yet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Scan or upload your admission letter, ID card, NIN slip or a receipt. " +
                            "Next time someone asks, it is here — findable in seconds.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = onAdd) { Text("Add your first document") }
                }
            } else if (results.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Nothing found", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "No document matches \"$query\". Try fewer words, or the type of document.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                if (query.isBlank()) {
                    Text(
                        "Ready to show",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)
                ) {
                    items(results, key = { it.id }) { doc ->
                        Card(onClick = { onOpen(doc) }, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DocThumbnail(doc, store, Modifier.size(56.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.fillMaxWidth()) {
                                    Text(
                                        doc.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "${doc.category} • ${fmtDate(doc.createdAt)} • ${doc.source}" +
                                            if (doc.showCount > 0) " • shown ${doc.showCount}×" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScreen(
    docs: List<DocItem>,
    store: DocStore,
    onBack: () -> Unit,
    onSaved: (DocItem, List<DocItem>) -> Unit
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

    val capturesDir = remember { File(context.cacheDir, "captures").apply { mkdirs() } }

    fun processPending(file: File, mime: String, source: String) {
        pendingFile = file
        pendingMime = mime
        pendingSource = source
        pendingIsPdf = mime == "application/pdf"
        title = ""
        category = "Other"
        ocrTextState = ""
        scope.launch {
            ocrReading = true
            val text = withContext(Dispatchers.IO) {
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

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val f = pendingFile
        if (success && f != null && f.exists() && f.length() > 0) {
            processPending(f, "image/jpeg", "scan")
        }
    }

    fun launchCamera() {
        val f = File(capturesDir, "capture_${System.currentTimeMillis()}.jpg")
        pendingFile = f
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        cameraLauncher.launch(uri)
    }

    val docLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val ext = when (mime) {
                        "application/pdf" -> "pdf"
                        "image/png" -> "png"
                        else -> "jpg"
                    }
                    val f = withContext(Dispatchers.IO) {
                        val dest = File(capturesDir, "upload_${System.currentTimeMillis()}.$ext")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            dest.outputStream().use { input.copyTo(it) }
                        }
                        dest
                    }
                    if (f.exists() && f.length() > 0) processPending(f, mime, "upload")
                    else error = "Could not read that file."
                } catch (e: Exception) {
                    error = "Could not read that file."
                }
            }
        }
    }

    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add document") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val file = pendingFile
            if (file == null) {
                Text(
                    "Save it now, find it in seconds later — at the gate, on the road, anywhere.",
                    style = MaterialTheme.typography.bodyLarge
                )
                Button(onClick = { launchCamera() }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text("Scan with camera")
                }
                OutlinedButton(
                    onClick = { docLauncher.launch(arrayOf("image/*", "application/pdf")) },
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Text("Upload photo or PDF")
                }
                Text(
                    "Works for: driver's license, NIN slip, national ID, admission letter, receipts, and anything else important.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val bmp by produceState<Bitmap?>(null, file.absolutePath) {
                    value = withContext(Dispatchers.IO) { previewBitmap(file, pendingIsPdf, 1200) }
                }
                val b = bmp
                if (b != null) {
                    Image(
                        b.asImageBitmap(),
                        contentDescription = "Document preview",
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        contentScale = ContentScale.Fit
                    )
                }
                if (ocrReading) {
                    Text("Reading document… you can still type a title and save.", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Categories.ALL.forEach { c ->
                        FilterChip(
                            selected = category == c,
                            onClick = { category = c },
                            label = { Text(c) }
                        )
                    }
                }
                Button(
                    onClick = {
                        saving = true
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                val ext = when (pendingMime) {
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
                                    ocrText = ocrTextState
                                )
                            }
                            saving = false
                            onSaved(saved, listOf(saved) + docs)
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Text(if (saving) "Saving…" else "Save document")
                }
                TextButton(onClick = { pendingFile = null; error = null }) {
                    Text("Use a different document")
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(
    doc: DocItem,
    store: DocStore,
    onBack: () -> Unit,
    onShown: (DocItem) -> Unit,
    onDeleted: () -> Unit
) {
    var showDelete by remember { mutableStateOf(false) }
    BackHandler { onBack() }

    LaunchedEffect(doc.id) { onShown(doc) }

    val bmp by produceState<Bitmap?>(null, doc.id) {
        value = withContext(Dispatchers.IO) {
            previewBitmap(store.fileFor(doc), doc.mime == "application/pdf", 2048)
        }
    }

    var scale by remember(doc.id) { mutableFloatStateOf(1f) }
    var offsetX by remember(doc.id) { mutableFloatStateOf(0f) }
    var offsetY by remember(doc.id) { mutableFloatStateOf(0f) }
    val transformState = rememberTransformableState { zoomChange, offsetChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 5f)
        scale = newScale
        if (newScale == 1f) {
            offsetX = 0f; offsetY = 0f
        } else {
            offsetX += offsetChange.x
            offsetY += offsetChange.y
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(doc.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete document")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(
                Modifier.fillMaxWidth().weight(1f).background(Color(0xFF101418)),
                contentAlignment = Alignment.Center
            ) {
                val b = bmp
                if (b != null) {
                    Image(
                        b.asImageBitmap(),
                        contentDescription = doc.title,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale; scaleY = scale
                                translationX = offsetX; translationY = offsetY
                            }
                            .transformable(transformState),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Text("Loading document…", color = Color.White)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${doc.category} • saved ${fmtDate(doc.createdAt)} (${doc.source})", style = MaterialTheme.typography.bodyMedium)
                Text("Pinch to zoom", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete this document?") },
            text = { Text("\"${doc.title}\" will be permanently removed from this phone.") },
            confirmButton = {
                TextButton(onClick = { showDelete = false; onDeleted() }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("Keep it") }
            }
        )
    }
}
