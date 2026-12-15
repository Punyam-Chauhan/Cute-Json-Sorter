package com.beautifuljsonsorter.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MergeType
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.beautifuljsonsorter.data.model.FieldSchema
import com.beautifuljsonsorter.data.model.ParsedDataset
import com.beautifuljsonsorter.domain.sort.DatasetCombiner
import com.beautifuljsonsorter.domain.sort.MergeConfig
import com.beautifuljsonsorter.domain.sort.MergeJoinMode
import com.beautifuljsonsorter.domain.sort.MergePreviewStats
import com.beautifuljsonsorter.domain.sort.MultiMatchStrategy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CombineDatasetsSheet(
    summaries: List<DatasetSummary>,
    initialPrimaryId: String?,
    initialSecondaryId: String?,
    onLoadDataset: suspend (DatasetSummary) -> Result<ParsedDataset>,
    onConfirmCombine: (
        primary: ParsedDataset,
        secondary: ParsedDataset,
        config: MergeConfig,
        outputFileName: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var primaryId by remember(summaries, initialPrimaryId) {
        val valid = summaries.firstOrNull { it.id == initialPrimaryId }?.id ?: summaries.firstOrNull()?.id
        mutableStateOf(valid)
    }
    var secondaryId by remember(summaries, initialSecondaryId, primaryId) {
        val valid = summaries.firstOrNull { it.id == initialSecondaryId && it.id != primaryId }?.id
            ?: summaries.firstOrNull { it.id != primaryId }?.id
            ?: summaries.firstOrNull()?.id
        mutableStateOf(valid)
    }

    var primaryDataset by remember { mutableStateOf<ParsedDataset?>(null) }
    var secondaryDataset by remember { mutableStateOf<ParsedDataset?>(null) }
    var isLoadingPair by remember { mutableStateOf(false) }

    var primaryKeyField by remember { mutableStateOf("") }
    var secondaryKeyField by remember { mutableStateOf("") }
    var joinMode by remember { mutableStateOf(MergeJoinMode.MATCHED_ONLY) }
    var multiMatchStrategy by remember { mutableStateOf(MultiMatchStrategy.EXPAND_PAIRS) }
    var ignoreCaseAndSpaces by remember { mutableStateOf(true) }
    var normalizeLeadingZeros by remember { mutableStateOf(true) }
    var outputFileName by remember { mutableStateOf("") }
    var previewStats by remember { mutableStateOf<MergePreviewStats?>(null) }

    LaunchedEffect(primaryId, secondaryId) {
        val pSum = summaries.firstOrNull { it.id == primaryId } ?: return@LaunchedEffect
        val sSum = summaries.firstOrNull { it.id == secondaryId } ?: return@LaunchedEffect
        isLoadingPair = true
        val (pRes, sRes) = withContext(Dispatchers.Default) {
            onLoadDataset(pSum) to onLoadDataset(sSum)
        }
        val pLoaded = pRes.getOrNull()
        val sLoaded = sRes.getOrNull()
        primaryDataset = pLoaded
        secondaryDataset = sLoaded
        if (pLoaded != null && sLoaded != null) {
            val (suggestedP, suggestedS) = DatasetCombiner.suggestPrimaryKeyPair(pLoaded, sLoaded)
            if (primaryKeyField.isBlank() || pLoaded.fields.none { it.path == primaryKeyField }) {
                primaryKeyField = suggestedP ?: pLoaded.fields.firstOrNull()?.path.orEmpty()
            }
            if (secondaryKeyField.isBlank() || sLoaded.fields.none { it.path == secondaryKeyField }) {
                secondaryKeyField = suggestedS ?: sLoaded.fields.firstOrNull()?.path.orEmpty()
            }
            outputFileName = DatasetCombiner.defaultMergedFileName(pLoaded.fileName, sLoaded.fileName)
        }
        isLoadingPair = false
    }

    val currentConfig = remember(
        primaryKeyField,
        secondaryKeyField,
        secondaryDataset?.fileName,
        joinMode,
        multiMatchStrategy,
        ignoreCaseAndSpaces,
        normalizeLeadingZeros
    ) {
        MergeConfig(
            primaryKeyField = primaryKeyField,
            secondaryKeyField = secondaryKeyField,
            secondaryConflictPrefix = secondaryDataset?.fileName?.substringBeforeLast('.') ?: "b",
            joinMode = joinMode,
            multiMatchStrategy = multiMatchStrategy,
            ignoreCaseAndSpaces = ignoreCaseAndSpaces,
            normalizeLeadingZerosNumeric = normalizeLeadingZeros
        )
    }

    LaunchedEffect(primaryDataset, secondaryDataset, currentConfig) {
        val p = primaryDataset
        val s = secondaryDataset
        if (p == null || s == null || currentConfig.primaryKeyField.isBlank() || currentConfig.secondaryKeyField.isBlank()) {
            previewStats = null
            return@LaunchedEffect
        }
        previewStats = withContext(Dispatchers.Default) {
            DatasetCombiner.preview(p, s, currentConfig)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SheetHeader(
                    icon = Icons.AutoMirrored.Rounded.MergeType,
                    title = "Combine Datasets",
                    subtitle = "Merge fields from two datasets into a new combined dataset whenever your chosen primary keys match"
                )

                if (isLoadingPair) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Dataset A & B Picker with Swap button
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DatasetDropdownSelector(
                                label = "Dataset A (Base)",
                                summaries = summaries,
                                selectedId = primaryId,
                                onSelect = { chosen ->
                                    if (chosen.id == secondaryId && summaries.size >= 2) {
                                        secondaryId = primaryId
                                        secondaryKeyField = primaryKeyField
                                    }
                                    primaryId = chosen.id
                                    primaryKeyField = ""
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val oldP = primaryId
                                    val oldPK = primaryKeyField
                                    primaryId = secondaryId
                                    secondaryId = oldP
                                    primaryKeyField = secondaryKeyField
                                    secondaryKeyField = oldPK
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Swap A and B",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            DatasetDropdownSelector(
                                label = "Dataset B (Join)",
                                summaries = summaries,
                                selectedId = secondaryId,
                                onSelect = { chosen ->
                                    if (chosen.id == primaryId && summaries.size >= 2) {
                                        primaryId = secondaryId
                                        primaryKeyField = secondaryKeyField
                                    }
                                    secondaryId = chosen.id
                                    secondaryKeyField = ""
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        primaryDataset?.let { p ->
                            FieldKeyDropdownSelector(
                                label = "Primary Key in Dataset A (${formatDatasetTitle(p.fileName)})",
                                fields = p.fields.filter { !it.isNested },
                                selectedPath = primaryKeyField,
                                onSelect = { primaryKeyField = it }
                            )
                        }
                        secondaryDataset?.let { s ->
                            FieldKeyDropdownSelector(
                                label = "Primary Key in Dataset B (${formatDatasetTitle(s.fileName)})",
                                fields = s.fields.filter { !it.isNested },
                                selectedPath = secondaryKeyField,
                                onSelect = { secondaryKeyField = it }
                            )
                        }
                    }
                }

                // Join mode selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("When Keys Match", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MergeJoinMode.entries.forEach { mode ->
                            FilterChip(
                                selected = joinMode == mode,
                                onClick = { joinMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Text(
                        text = joinMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Multi-match handling + normalization
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Duplicate Keys & Matching Rules", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MultiMatchStrategy.entries.forEach { strat ->
                                FilterChip(
                                    selected = multiMatchStrategy == strat,
                                    onClick = { multiMatchStrategy = strat },
                                    label = { Text(strat.label) }
                                )
                            }
                        }
                        Text(
                            text = multiMatchStrategy.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Ignore case & extra spaces", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Matches \"AB-12\" with \"ab-12 \"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = ignoreCaseAndSpaces,
                                onCheckedChange = { ignoreCaseAndSpaces = it }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("Match numeric IDs ignoring zeros", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Treats \"064750\" and \"64750\" as the same key",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = normalizeLeadingZeros,
                                onCheckedChange = { normalizeLeadingZeros = it }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = outputFileName,
                    onValueChange = { outputFileName = it },
                    label = { Text("Combined Dataset Filename") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Live preview card
                previewStats?.let { stats ->
                    val hasOutput = stats.estimatedOutputCount > 0
                    val hasMatches = stats.distinctMatchingKeys > 0
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (hasMatches) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hasMatches) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (hasMatches) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (hasMatches) {
                                        "${stats.distinctMatchingKeys} matching key(s) → ${stats.estimatedOutputCount} combined rows"
                                    } else if (hasOutput) {
                                        "0 matching keys (keeping ${stats.estimatedOutputCount} unmerged rows)"
                                    } else {
                                        "No matching keys found between selected fields"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasMatches) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                                Text(
                                    text = "Dataset A hits: ${stats.primaryMatchedRecords} · Dataset B hits: ${stats.secondaryMatchedRecords}. Originals remain separate in Library.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasMatches) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            val canMerge = primaryDataset != null &&
                secondaryDataset != null &&
                primaryKeyField.isNotBlank() &&
                secondaryKeyField.isNotBlank() &&
                (previewStats?.estimatedOutputCount ?: 0) > 0

            SheetFooterActions(
                secondaryLabel = "Cancel",
                onSecondaryClick = onDismiss,
                primaryLabel = previewStats?.estimatedOutputCount?.takeIf { it > 0 }?.let {
                    "Combine ($it rows)"
                } ?: "Combine Datasets",
                onPrimaryClick = {
                    val p = primaryDataset ?: return@SheetFooterActions
                    val s = secondaryDataset ?: return@SheetFooterActions
                    onConfirmCombine(p, s, currentConfig, outputFileName)
                },
                primaryEnabled = canMerge
            )
        }
    }
}

@Composable
private fun DatasetDropdownSelector(
    label: String,
    summaries: List<DatasetSummary>,
    selectedId: String?,
    onSelect: (DatasetSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = summaries.firstOrNull { it.id == selectedId }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = selected?.let { formatDatasetTitle(it.fileName) } ?: "Choose...",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    selected?.let {
                        Text(
                            text = "${it.recordCount} rows",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            summaries.forEach { summary ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(formatDatasetTitle(summary.fileName), fontWeight = FontWeight.Medium)
                            Text(
                                "${summary.fileName} · ${summary.recordCount} rows",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(summary)
                    }
                )
            }
        }
    }
}

@Composable
private fun FieldKeyDropdownSelector(
    label: String,
    fields: List<FieldSchema>,
    selectedPath: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedField = fields.firstOrNull { it.path == selectedPath }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = selectedField?.let { "${it.displayName} (${it.path})" }
                            ?: selectedPath.ifBlank { "Select primary key field..." },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    selectedField?.sampleValues?.firstOrNull()?.let { sample ->
                        Text(
                            text = "${selectedField.uniqueCount} unique · e.g. $sample",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp)
        ) {
            fields.forEach { field ->
                val samplePreview = field.sampleValues.take(2).joinToString(", ")
                DropdownMenuItem(
                    text = {
                        Column {
                            Text("${field.displayName} (${field.path})", fontWeight = FontWeight.Medium)
                            Text(
                                text = "${field.uniqueCount} unique / ${field.nonNullCount} non-null" +
                                    if (samplePreview.isNotBlank()) " · e.g. $samplePreview" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(field.path)
                    }
                )
            }
        }
    }
}
