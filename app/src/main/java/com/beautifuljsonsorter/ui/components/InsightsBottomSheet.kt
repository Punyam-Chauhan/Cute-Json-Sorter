package com.beautifuljsonsorter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.FilterOperator
import com.beautifuljsonsorter.domain.sort.CategoryBreakdownItem
import com.beautifuljsonsorter.domain.sort.DatasetInsights
import com.beautifuljsonsorter.domain.sort.FieldBreakdown
import com.beautifuljsonsorter.domain.sort.IdentitySummary
import com.beautifuljsonsorter.ui.theme.TabularNumberStyle
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InsightsBottomSheet(
    fullInsights: DatasetInsights,
    filteredInsights: DatasetInsights?,
    activeFilters: List<FieldFilter>,
    hasActiveFilterOrSearch: Boolean,
    onToggleBreakdownValue: (fieldPath: String, value: String) -> Unit,
    onRemoveFilter: (String) -> Unit,
    onClearAllFilters: () -> Unit,
    onLookupIdentity: (fieldPath: String, value: String) -> Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var useFilteredScope by remember(hasActiveFilterOrSearch) { mutableStateOf(hasActiveFilterOrSearch) }
    val insights = if (useFilteredScope && filteredInsights != null && hasActiveFilterOrSearch) {
        filteredInsights
    } else {
        fullInsights
    }

    val numberFmt = remember {
        NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }
    }

    var idLookupQuery by remember { mutableStateOf("") }
    var lookupNotFound by remember { mutableStateOf<String?>(null) }

    val triggerLookup: () -> Unit = {
        val fieldPath = fullInsights.identityFieldPath
        val trimmed = idLookupQuery.trim()
        if (fieldPath != null && trimmed.isNotEmpty()) {
            val found = onLookupIdentity(fieldPath, trimmed)
            lookupNotFound = if (found) null else "No active record found for \"$trimmed\""
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SheetHeader(
                icon = Icons.Rounded.Analytics,
                title = "Dataset Insights",
                subtitle = "Summary totals, category breakdowns & ID lookup",
                trailingAction = if (activeFilters.isNotEmpty()) {
                    {
                        TextButton(onClick = onClearAllFilters) {
                            Text("Clear (${activeFilters.size})")
                        }
                    }
                } else null
            )

            if (hasActiveFilterOrSearch && filteredInsights != null) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = useFilteredScope,
                        onClick = { useFilteredScope = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) {
                        Text("Filtered (${filteredInsights.nonEmptyRecordCount})")
                    }
                    SegmentedButton(
                        selected = !useFilteredScope,
                        onClick = { useFilteredScope = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) {
                        Text("All Active (${fullInsights.nonEmptyRecordCount})")
                    }
                }
            }

            if (activeFilters.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeFilters.forEach { filter ->
                        InputChip(
                            selected = true,
                            onClick = { onRemoveFilter(filter.fieldPath) },
                            label = { Text(filter.shortDescription()) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove filter",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            // Hero Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InsightStatTile(
                    label = if (useFilteredScope && hasActiveFilterOrSearch) "Matched Rows" else "Active Records",
                    value = numberFmt.format(insights.nonEmptyRecordCount),
                    supporting = if (!useFilteredScope && insights.emptyRecordCount > 0) {
                        "${insights.emptyRecordCount} empty skipped"
                    } else null,
                    modifier = Modifier.weight(1f)
                )
                if (insights.uniqueIdentityCount != null && insights.identityFieldLabel != null) {
                    InsightStatTile(
                        label = "Unique ${insights.identityFieldLabel}",
                        value = numberFmt.format(insights.uniqueIdentityCount),
                        supporting = if (insights.repeatedIdentityCount > 0) {
                            "${insights.repeatedIdentityCount} with 2+ records"
                        } else null,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (insights.numericTotal != null && insights.numericFieldLabel != null) {
                    InsightStatTile(
                        label = "Total ${insights.numericFieldLabel}",
                        value = numberFmt.format(insights.numericTotal),
                        supporting = insights.numericAverage?.let { "Avg ${numberFmt.format(it)}" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Student / Entity ID Lookup Card
            if (fullInsights.identityFieldPath != null && fullInsights.identityFieldLabel != null) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonSearch,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Consolidate by ${fullInsights.identityFieldLabel}",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = "Enter an ID to view all matching records (e.g. every semester/receipt) and cumulative totals together.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = idLookupQuery,
                                onValueChange = {
                                    idLookupQuery = it
                                    lookupNotFound = null
                                },
                                singleLine = true,
                                label = { Text("Enter ${fullInsights.identityFieldLabel}") },
                                placeholder = {
                                    Text(
                                        insights.topRepeatedIdentities.firstOrNull()?.identityValue ?: "e.g. 10001"
                                    )
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { triggerLookup() }),
                                modifier = Modifier.weight(1f)
                            )
                            FilledTonalButton(
                                onClick = triggerLookup,
                                enabled = idLookupQuery.isNotBlank()
                            ) {
                                Text("View All")
                            }
                        }
                        lookupNotFound?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Repeated Students / Entities
            if (insights.topRepeatedIdentities.isNotEmpty()) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Badge,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Multi-Record ${insights.identityFieldLabel ?: "Entities"}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                text = "${insights.repeatedIdentityCount} found",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        insights.topRepeatedIdentities.take(10).forEachIndexed { idx, summary ->
                            RepeatedIdentityRow(
                                summary = summary,
                                numberFmt = numberFmt,
                                onClick = {
                                    onLookupIdentity(summary.identityFieldPath, summary.identityValue)
                                }
                            )
                            if (idx < insights.topRepeatedIdentities.take(10).lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                    }
                }
            }

            // Visual Breakdown Cards
            if (insights.breakdowns.isNotEmpty()) {
                Text(
                    text = "Breakdowns · Tap any bar to filter",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                insights.breakdowns.forEach { breakdown ->
                    BreakdownCard(
                        breakdown = breakdown,
                        activeFilter = activeFilters.firstOrNull { it.fieldPath == breakdown.fieldPath },
                        numberFmt = numberFmt,
                        showUniqueIds = insights.repeatedIdentityCount > 0,
                        onToggleValue = { value ->
                            onToggleBreakdownValue(breakdown.fieldPath, value)
                        }
                    )
                }
            }

            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun InsightStatTile(
    label: String,
    value: String,
    supporting: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = TabularNumberStyle.copy(
                    fontSize = MaterialTheme.typography.titleMedium.fontSize,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!supporting.isNullOrBlank()) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RepeatedIdentityRow(
    summary: IdentitySummary,
    numberFmt: NumberFormat,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = summary.recordCount.toString(),
                style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = summary.displayName ?: summary.identityValue,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val contextText = buildString {
                append("#${summary.identityValue}")
                if (summary.distinctContextLabels.isNotEmpty()) {
                    append(" · ")
                    append(summary.distinctContextLabels.joinToString(", "))
                }
            }
            Text(
                text = contextText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        summary.numericTotal?.let { total ->
            Text(
                text = numberFmt.format(total),
                style = TabularNumberStyle,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun BreakdownCard(
    breakdown: FieldBreakdown,
    activeFilter: FieldFilter?,
    numberFmt: NumberFormat,
    showUniqueIds: Boolean,
    onToggleValue: (String) -> Unit
) {
    val maxCount = remember(breakdown) {
        (breakdown.items.maxOfOrNull { it.recordCount } ?: 1).coerceAtLeast(1)
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = breakdown.fieldLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${breakdown.uniqueValueCount} distinct",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()
            breakdown.items.forEach { item ->
                val isSelected = isBreakdownValueSelected(activeFilter, item.value)
                BreakdownBarRow(
                    item = item,
                    maxCount = maxCount,
                    isSelected = isSelected,
                    showUniqueIds = showUniqueIds,
                    numberFmt = numberFmt,
                    onClick = { onToggleValue(item.value) }
                )
            }
        }
    }
}

@Composable
private fun BreakdownBarRow(
    item: CategoryBreakdownItem,
    maxCount: Int,
    isSelected: Boolean,
    showUniqueIds: Boolean,
    numberFmt: NumberFormat,
    onClick: () -> Unit
) {
    val fraction = (item.recordCount.toFloat() / maxCount.toFloat()).coerceIn(0.03f, 1f)
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                val meta = buildString {
                    append(item.recordCount)
                    if (showUniqueIds && item.uniqueIdentityCount != null && item.uniqueIdentityCount != item.recordCount) {
                        append(" · ${item.uniqueIdentityCount} IDs")
                    }
                    item.numericSum?.let { sum ->
                        append(" · ${numberFmt.format(sum)}")
                    }
                }
                Text(
                    text = meta,
                    style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary
                        )
                )
            }
        }
    }
}

private fun isBreakdownValueSelected(filter: FieldFilter?, value: String): Boolean {
    if (filter == null) return false
    return when (filter.operator) {
        FilterOperator.NULL_ONLY -> value == "(Empty)"
        FilterOperator.IN_VALUES -> filter.selectedValues.any { it.equals(value, ignoreCase = true) }
        else -> false
    }
}
