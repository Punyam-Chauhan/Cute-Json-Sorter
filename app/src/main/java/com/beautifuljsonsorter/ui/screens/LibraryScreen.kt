package com.beautifuljsonsorter.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.beautifuljsonsorter.data.model.DatasetSummary
import com.beautifuljsonsorter.ui.SampleDatasetType
import com.beautifuljsonsorter.ui.components.ScrollChromeState
import com.beautifuljsonsorter.ui.components.formatDatasetTitle
import com.beautifuljsonsorter.ui.components.layoutTranslationY
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    summaries: List<DatasetSummary>,
    activeDatasetId: String?,
    openDatasetIds: List<String>,
    scrollChromeState: ScrollChromeState,
    listBottomClearance: Dp,
    systemBottomInset: Dp,
    navBarContentHeightPx: Float,
    onUploadFile: () -> Unit,
    onOpenPasteDialog: () -> Unit,
    onOpenUrlDialog: () -> Unit,
    onImportSample: (SampleDatasetType) -> Unit,
    onSelectDataset: (DatasetSummary) -> Unit,
    onOpenMultipleDatasets: (List<String>) -> Unit,
    onCombineDatasets: (firstId: String, secondId: String) -> Unit,
    onDeleteDatasets: (Set<String>) -> Unit
) {
    var pendingDeleteTargets by remember { mutableStateOf<List<DatasetSummary>>(emptyList()) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember(summaries) {
        mutableStateOf(
            summaries.map { it.id }.toSet().let { valid ->
                openDatasetIds.filter { it in valid }.toSet()
            }
        )
    }

    val dateFormatter = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
    val listState = rememberLazyListState()
    val density = LocalDensity.current

    LaunchedEffect(Unit) {
        scrollChromeState.canScrollBackwardProvider = { listState.canScrollBackward }
        snapshotFlow { listState.canScrollBackward }
            .distinctUntilChanged()
            .collect { canGoBack ->
                if (!canGoBack) {
                    scrollChromeState.animateToOpen()
                }
            }
    }

    LaunchedEffect(multiSelectMode) {
        if (multiSelectMode) {
            scrollChromeState.animateToOpen()
        }
    }

    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val fallbackTopHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 64.dp
    val topBarHeightDp = with(density) {
        if (topBarHeightPx > 0) topBarHeightPx.toDp() else fallbackTopHeight
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .clipToBounds()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = topBarHeightDp + 10.dp,
                bottom = listBottomClearance + if (multiSelectMode) 96.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Import New Dataset(s)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Pick one or multiple JSON files, JSONL streams, pasted snippets, or URLs. Each dataset stays cleanly isolated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onUploadFile,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Choose JSON Files (1 or more)")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenPasteDialog,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Paste JSON")
                                }
                                FilledTonalButton(
                                    onClick = onOpenUrlDialog,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("From URL")
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Your Datasets (${summaries.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (multiSelectMode && summaries.isNotEmpty()) {
                            val allSelected = selectedIds.size == summaries.size
                            TextButton(onClick = {
                                selectedIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    summaries.map { it.id }.toSet()
                                }
                            }) {
                                Text(if (allSelected) "Clear All" else "Select All")
                            }
                        } else if (summaries.size > 1) {
                            FilledTonalButton(
                                onClick = {
                                    val seed = openDatasetIds.ifEmpty { listOfNotNull(activeDatasetId) }
                                    selectedIds = seed.filter { id -> summaries.any { it.id == id } }.toSet()
                                    multiSelectMode = true
                                }
                            ) {
                                Icon(Icons.Rounded.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Choose Multiple")
                            }
                        }
                    }
                }

                if (summaries.isEmpty()) {
                    item {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Text(
                                text = "No uploaded datasets yet. Choose one or more JSON files above or try the sample templates below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(summaries, key = { it.id }) { item ->
                        val isActive = item.id == activeDatasetId
                        val isOpenTab = item.id in openDatasetIds
                        val isChecked = item.id in selectedIds
                        val toggleSelection = {
                            selectedIds = if (isChecked) {
                                selectedIds - item.id
                            } else {
                                selectedIds + item.id
                            }
                        }

                        ElevatedCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (multiSelectMode) {
                                            toggleSelection()
                                        } else {
                                            onSelectDataset(item)
                                        }
                                    },
                                    onLongClick = {
                                        if (!multiSelectMode) {
                                            multiSelectMode = true
                                            selectedIds = setOf(item.id)
                                        } else {
                                            toggleSelection()
                                        }
                                    }
                                ),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = when {
                                    multiSelectMode && isChecked -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                                    isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (multiSelectMode) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { toggleSelection() }
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formatDatasetTitle(item.fileName),
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isActive) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        } else if (isOpenTab && openDatasetIds.size > 1) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = "Tab",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${item.fileName} · ${item.shape.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${item.recordCount} records (${item.emptyRecordCount} empty) · ${item.fieldCount} fields · ${formatBytes(item.sizeBytes)} · ${dateFormatter.format(Date(item.importedAtEpochMs))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!multiSelectMode) {
                                    IconButton(onClick = { pendingDeleteTargets = listOf(item) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete dataset",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Sample Templates",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(SampleDatasetType.entries) { sample ->
                    ElevatedCard(
                        onClick = { onImportSample(sample) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(sample.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                sample.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .zIndex(2f)
                .onSizeChanged {
                    if (it.height > 0) {
                        topBarHeightPx = it.height
                        scrollChromeState.updateTopHeight(it.height)
                    }
                }
                .layoutTranslationY { scrollChromeState.topOffsetPx.roundToInt() }
        ) {
            Column {
                TopAppBar(
                    windowInsets = WindowInsets.statusBars,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent
                    ),
                    title = {
                        Column {
                            Text("Dataset Library", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = if (multiSelectMode) {
                                    "${selectedIds.size} of ${summaries.size} selected · open as separate tabs"
                                } else {
                                    "Upload, organize & open one or multiple datasets"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (!multiSelectMode && summaries.size >= 2) {
                            val first = activeDatasetId ?: summaries[0].id
                            val second = summaries.firstOrNull { it.id != first }?.id ?: summaries[1].id
                            TextButton(onClick = { onCombineDatasets(first, second) }) {
                                Text("Combine")
                            }
                        }
                        if (summaries.isNotEmpty()) {
                            TextButton(onClick = {
                                if (multiSelectMode) {
                                    multiSelectMode = false
                                } else {
                                    val seed = openDatasetIds.ifEmpty { listOfNotNull(activeDatasetId) }
                                    selectedIds = seed.filter { id -> summaries.any { it.id == id } }.toSet()
                                    multiSelectMode = true
                                }
                            }) {
                                Text(if (multiSelectMode) "Done" else "Multi-Select")
                            }
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            }
        }

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .align(Alignment.TopCenter)
                .zIndex(1f)
                .graphicsLayer {
                    alpha = (scrollChromeState.topCollapseFraction * 1.6f).coerceIn(0f, 0.92f)
                }
                .background(MaterialTheme.colorScheme.surface)
        )

        AnimatedVisibility(
            visible = multiSelectMode && selectedIds.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(2f)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .padding(bottom = systemBottomInset)
                .layoutTranslationY {
                    -((1f - scrollChromeState.bottomFraction) * navBarContentHeightPx).roundToInt()
                }
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            pendingDeleteTargets = summaries.filter { it.id in selectedIds }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete selected datasets",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    if (selectedIds.size >= 2) {
                        FilledTonalButton(
                            onClick = {
                                val ordered = summaries.map { it.id }.filter { it in selectedIds }
                                multiSelectMode = false
                                onOpenMultipleDatasets(ordered)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "Open ${selectedIds.size} Tabs",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                val ordered = summaries.map { it.id }.filter { it in selectedIds }
                                multiSelectMode = false
                                onCombineDatasets(ordered[0], ordered[1])
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Combine", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Button(
                            onClick = {
                                val ordered = summaries.map { it.id }.filter { it in selectedIds }
                                multiSelectMode = false
                                onOpenMultipleDatasets(ordered)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Open Selected", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (pendingDeleteTargets.isNotEmpty()) {
        val count = pendingDeleteTargets.size
        AlertDialog(
            onDismissRequest = { pendingDeleteTargets = emptyList() },
            title = { Text(if (count == 1) "Delete Dataset?" else "Delete $count Datasets?") },
            text = {
                Text(
                    if (count == 1) {
                        "Remove \"${pendingDeleteTargets.first().fileName}\" from saved app storage?"
                    } else {
                        "Remove $count selected datasets from saved app storage?"
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    val deleteIds = pendingDeleteTargets.map { it.id }.toSet()
                    pendingDeleteTargets = emptyList()
                    selectedIds = selectedIds - deleteIds
                    if (selectedIds.isEmpty()) multiSelectMode = false
                    onDeleteDatasets(deleteIds)
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTargets = emptyList() }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
