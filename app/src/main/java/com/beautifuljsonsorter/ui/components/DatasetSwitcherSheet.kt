package com.beautifuljsonsorter.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.beautifuljsonsorter.data.model.DatasetSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatasetSwitcherSheet(
    allSummaries: List<DatasetSummary>,
    openDatasetIds: List<String>,
    activeDatasetId: String?,
    onSwitchActive: (DatasetSummary) -> Unit,
    onApplyOpenSelection: (List<String>) -> Unit,
    onUploadMoreFiles: () -> Unit,
    onOpenCombine: () -> Unit,
    onManageInLibrary: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedIds by remember(openDatasetIds, activeDatasetId) {
        val seed = openDatasetIds.ifEmpty { listOfNotNull(activeDatasetId) }
        mutableStateOf(seed.toSet())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SheetHeader(
                    icon = Icons.Rounded.FolderCopy,
                    title = "Choose Datasets",
                    subtitle = "Check one or many to keep open as separate workspace tabs (never merged)",
                    trailingAction = {
                        TextButton(onClick = {
                            onDismiss()
                            onManageInLibrary()
                        }) {
                            Text("Library")
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selectedIds.size} of ${allSummaries.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (allSummaries.size >= 2) {
                            FilledTonalButton(onClick = {
                                onDismiss()
                                onOpenCombine()
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.MergeType, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Combine")
                            }
                        }
                        if (allSummaries.size > 1) {
                            val allSelected = selectedIds.size == allSummaries.size
                            TextButton(onClick = {
                                selectedIds = if (allSelected) {
                                    setOfNotNull(activeDatasetId ?: allSummaries.firstOrNull()?.id)
                                } else {
                                    allSummaries.map { it.id }.toSet()
                                }
                            }) {
                                Text(if (allSelected) "Keep 1" else "All")
                            }
                        }
                        FilledTonalButton(onClick = {
                            onDismiss()
                            onUploadMoreFiles()
                        }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Upload")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(allSummaries, key = { it.id }) { summary ->
                    val isChecked = summary.id in selectedIds
                    val isCurrentActive = summary.id == activeDatasetId
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = when {
                            isCurrentActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            isChecked -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                onSwitchActive(summary)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (isCurrentActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = formatDatasetTitle(summary.fileName),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (isCurrentActive) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isCurrentActive) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Text(
                                                text = "Viewing",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${summary.fileName} · ${summary.recordCount} rows · ${summary.fieldCount} fields",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) {
                                        selectedIds + summary.id
                                    } else if (selectedIds.size > 1) {
                                        selectedIds - summary.id
                                    } else {
                                        selectedIds
                                    }
                                }
                            )
                        }
                    }
                }
            }

            SheetFooterActions(
                secondaryLabel = "Cancel",
                onSecondaryClick = onDismiss,
                primaryLabel = if (selectedIds.size > 1) {
                    "Open ${selectedIds.size} Tabs"
                } else {
                    "Apply Selection"
                },
                onPrimaryClick = {
                    val ordered = allSummaries.map { it.id }.filter { it in selectedIds }
                    onApplyOpenSelection(ordered)
                    onDismiss()
                },
                primaryEnabled = selectedIds.isNotEmpty()
            )
        }
    }
}
