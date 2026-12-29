package com.docwallet.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.docwallet.app.Categories
import com.docwallet.app.DocItem
import com.docwallet.app.DocStore
import com.docwallet.app.SearchEngine
import com.docwallet.app.previewBitmap
import com.docwallet.app.ui.components.AppleContentUnavailable
import com.docwallet.app.ui.components.AppleHairlineDivider
import com.docwallet.app.ui.components.AppleInsetGroupedSection
import com.docwallet.app.ui.components.AppleListRow
import com.docwallet.app.ui.components.AppleNavIconButton
import com.docwallet.app.ui.components.AppleNavigationBar
import com.docwallet.app.ui.components.AppleSearchBar
import com.docwallet.app.ui.components.AppleSegmentedControl
import com.docwallet.app.ui.components.DocThumbnail
import com.docwallet.app.ui.icons.AppleSymbols
import com.docwallet.app.ui.theme.AppleRadii
import com.docwallet.app.ui.theme.AppleSpacing
import com.docwallet.app.ui.theme.AppleTheme
import kotlinx.coroutines.Dispatchers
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
    onOpen: (DocItem) -> Unit,
) {
    var selectedCategory by remember { mutableStateOf("All") }

    HomeScreenContent(
        docs = docs,
        query = query,
        selectedCategory = selectedCategory,
        onQueryChange = onQueryChange,
        onCategoryChange = { selectedCategory = it },
        onAdd = onAdd,
        onOpen = onOpen,
        thumbnailContent = { doc ->
            val bmp by produceState<Bitmap?>(null, doc.id) {
                value =
                    withContext(Dispatchers.IO) {
                        previewBitmap(store.fileFor(doc), doc.mime == "application/pdf", 400)
                    }
            }
            DocThumbnail(doc = doc, bitmap = bmp)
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
    thumbnailContent: @Composable (DocItem) -> Unit = { doc -> DocThumbnail(doc = doc, bitmap = null) },
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    val reduceMotion = AppleTheme.reduceMotion
    val fontScale = LocalDensity.current.fontScale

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

    val results =
        remember(docs, query, selectedCategory) {
            val searched = SearchEngine.search(docs, query)
            if (selectedCategory == "All") {
                searched
            } else {
                searched.filter { it.category == selectedCategory }
            }
        }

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
                .background(colors.systemGroupedBackground),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppleNavigationBar(
                title = "Documents",
                scrolled = scrolled,
                titleVisible = scrolled,
                trailingContent = {
                    AppleNavIconButton(
                        icon = AppleSymbols.Plus,
                        contentDescription = "Add document",
                        onClick = onAdd,
                    )
                },
            )

            LazyColumn(
                state = listState,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item(key = "header") {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppleSpacing.screenMargin),
                    ) {
                        Text(
                            text = "Documents",
                            style = typography.largeTitle,
                            color = colors.label,
                            modifier =
                                Modifier
                                    .padding(top = 0.dp, bottom = 10.dp)
                                    .alpha(largeTitleAlpha)
                                    .semantics { heading() },
                        )

                        if (docs.isNotEmpty()) {
                            AppleSearchBar(
                                query = query,
                                onQueryChange = onQueryChange,
                                placeholder = "Search documents",
                            )
                            Spacer(Modifier.height(12.dp))
                            val selectedIndex = FILTER_OPTIONS.indexOf(selectedCategory).coerceAtLeast(0)
                            if (fontScale > 1.3f) {
                                AccessibleCategoryFilterRow(
                                    options = FILTER_OPTIONS,
                                    selectedIndex = selectedIndex,
                                    onSelected = { onCategoryChange(FILTER_OPTIONS[it]) },
                                )
                            } else {
                                AppleSegmentedControl(
                                    options = FILTER_OPTIONS,
                                    selectedIndex = selectedIndex,
                                    onSelected = { onCategoryChange(FILTER_OPTIONS[it]) },
                                )
                            }
                            Spacer(Modifier.height(AppleSpacing.sectionGap))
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
                                        "Scan or import IDs, admission letters, and receipts. " +
                                            "Everything stays offline on this device.",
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
                                    if (query.isNotBlank()) {
                                        "No documents matched \"$query\". Try fewer words or a document type."
                                    } else {
                                        "No documents saved in $selectedCategory yet."
                                    }
                                AppleContentUnavailable(
                                    icon = AppleSymbols.DocTextMagnifyingGlass,
                                    title = "No Results",
                                    description = description,
                                    actionLabel = if (query.isNotBlank()) "Clear Search" else "Show All",
                                    onAction = {
                                        if (query.isNotBlank()) onQueryChange("") else onCategoryChange("All")
                                    },
                                )
                            }
                        }
                    }

                    else -> {
                        item(key = "results_section") {
                            AppleInsetGroupedSection(header = sectionHeader) {
                                results.forEachIndexed { index, doc ->
                                    AppleListRow(
                                        onClick = { onOpen(doc) },
                                        showChevron = true,
                                        verticalPadding = 10.dp,
                                        leading = { thumbnailContent(doc) },
                                    ) {
                                        Text(
                                            text = doc.title,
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
                                                append(" · ")
                                                append(sourceLabel)
                                                if (doc.showCount > 0) {
                                                    append(" · ${doc.showCount}×")
                                                }
                                            }
                                        Text(
                                            text = meta,
                                            style = typography.footnote,
                                            color = colors.secondaryLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (index < results.lastIndex) {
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
        }
    }
}

@Composable
private fun AccessibleCategoryFilterRow(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
) {
    val colors = AppleTheme.colors
    val typography = AppleTheme.typography
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { index, title ->
            val isSelected = index == selectedIndex
            Box(
                modifier =
                    Modifier
                        .clip(AppleRadii.pill)
                        .background(if (isSelected) colors.accentFill else colors.tertiarySystemFill)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelected(index) },
                        ).semantics { selected = isSelected }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
