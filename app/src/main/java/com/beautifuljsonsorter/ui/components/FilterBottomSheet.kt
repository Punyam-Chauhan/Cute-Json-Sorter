package com.beautifuljsonsorter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.FieldSchema
import com.beautifuljsonsorter.data.model.FieldType
import com.beautifuljsonsorter.data.model.FilterOperator
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.QuerySpec
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asBigDecimal
import com.beautifuljsonsorter.domain.json.JsonValueUtils.isNullOrBlankElement
import com.beautifuljsonsorter.domain.sort.RecordSorterAndFilter
import com.beautifuljsonsorter.ui.theme.TabularNumberStyle
import java.text.NumberFormat
import java.util.Locale

private val PRIORITY_FILTER_FIELDS = listOf(
    "programme", "degree_programme", "department", "batch", "session",
    "sem_year", "semester", "year_of_study", "hostel", "college",
    "final_value", "student_id", "id_no"
)

private enum class FilterModeTab(val label: String) {
    VALUES("Values"),
    TEXT("Text"),
    RANGE("Range"),
    PRESENCE("Filled")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterBottomSheet(
    fields: List<FieldSchema>,
    records: List<JsonRecord>,
    currentQuery: QuerySpec,
    imageField: String?,
    highlightField: String?,
    titleField: String?,
    autoClubObvious: Boolean = true,
    customClubRules: List<CustomClubRule> = emptyList(),
    onApplyFilters: (List<FieldFilter>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val numberFmt = remember {
        NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }
    }

    // Maintain staged filters across multiple fields inside one filter session.
    val draftFilters = remember(currentQuery.fieldFilters) {
        mutableStateMapOf<String, FieldFilter>().apply {
            currentQuery.fieldFilters.forEach { put(it.fieldPath, it) }
        }
    }

    val filterableFields = remember(fields) {
        fields.filter {
            it.inferredType != FieldType.NESTED_OBJECT &&
                it.inferredType != FieldType.NESTED_ARRAY &&
                !it.isSyntheticKey
        }.ifEmpty { fields }.sortedWith(
            compareBy<FieldSchema> { schema ->
                val idx = PRIORITY_FILTER_FIELDS.indexOfFirst { it.equals(schema.path, ignoreCase = true) }
                if (idx >= 0) idx else PRIORITY_FILTER_FIELDS.size + 1
            }.thenByDescending { it.coverageFraction }
        )
    }

    var selectedFieldPath by remember(filterableFields) {
        mutableStateOf(
            currentQuery.fieldFilters.firstOrNull()?.fieldPath
                ?: filterableFields.firstOrNull()?.path
                ?: ""
        )
    }
    var showAllFieldsMenu by remember { mutableStateOf(false) }

    val selectedFieldSchema = filterableFields.firstOrNull { it.path == selectedFieldPath }
    val currentFieldFilter = draftFilters[selectedFieldPath]

    var selectedTab by remember(selectedFieldPath) {
        val existingOp = currentFieldFilter?.operator
        val defaultTab = when (existingOp) {
            FilterOperator.IN_VALUES -> FilterModeTab.VALUES
            FilterOperator.CONTAINS -> FilterModeTab.TEXT
            FilterOperator.NUMERIC_RANGE -> FilterModeTab.RANGE
            FilterOperator.NON_NULL_ONLY, FilterOperator.NULL_ONLY -> FilterModeTab.PRESENCE
            null -> if (selectedFieldSchema?.inferredType == FieldType.NUMBER) FilterModeTab.RANGE else FilterModeTab.VALUES
        }
        mutableStateOf(defaultTab)
    }

    var facetSearch by remember(selectedFieldPath) { mutableStateOf("") }

    val facetValues = remember(selectedFieldPath, records, currentQuery.hideEmptyRecords, autoClubObvious, customClubRules) {
        if (selectedFieldPath.isBlank()) emptyList()
        else RecordSorterAndFilter.computeFacetCounts(
            records = records,
            fieldPath = selectedFieldPath,
            caseInsensitive = true,
            hideEmptyRecords = currentQuery.hideEmptyRecords,
            autoClubObvious = autoClubObvious,
            customClubRules = customClubRules
        )
    }

    val numericStats = remember(selectedFieldPath, records, currentQuery.hideEmptyRecords) {
        var minVal = Double.POSITIVE_INFINITY
        var maxVal = Double.NEGATIVE_INFINITY
        var sum = 0.0
        var count = 0
        for (rec in records) {
            if (currentQuery.hideEmptyRecords && rec.isEmptySkeleton) continue
            val n = rec.flatValues[selectedFieldPath]?.asBigDecimal()?.toDouble() ?: continue
            if (n < minVal) minVal = n
            if (n > maxVal) maxVal = n
            sum += n
            count++
        }
        if (count > 0) Triple(minVal, maxVal, sum / count) else null
    }

    val presenceCounts = remember(selectedFieldPath, records, currentQuery.hideEmptyRecords) {
        var filled = 0
        var empty = 0
        for (rec in records) {
            if (currentQuery.hideEmptyRecords && rec.isEmptySkeleton) continue
            if (rec.flatValues[selectedFieldPath].isNullOrBlankElement()) empty++ else filled++
        }
        filled to empty
    }

    val stagedList = draftFilters.values.toList()
    val liveMatchCount = remember(stagedList, records, currentQuery, imageField, highlightField, titleField, autoClubObvious, customClubRules) {
        RecordSorterAndFilter.process(
            records = records,
            fields = fields,
            query = currentQuery.copy(fieldFilters = stagedList),
            imageField = imageField,
            highlightField = highlightField,
            titleField = titleField,
            autoClubObvious = autoClubObvious,
            customClubRules = customClubRules
        ).visibleRecords.size
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Clean Top Header
            SheetHeader(
                icon = Icons.Rounded.FilterList,
                title = "Filter Records",
                subtitle = if (stagedList.isEmpty()) {
                    "Pick any fields below to narrow down results"
                } else {
                    "${stagedList.size} ${if (stagedList.size == 1) "rule" else "rules"} active · ${numberFmt.format(liveMatchCount)} matches"
                },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                trailingAction = if (stagedList.isNotEmpty()) {
                    {
                        TextButton(onClick = { draftFilters.clear() }) {
                            Text("Clear All")
                        }
                    }
                } else null
            )

            // 2. Active Staged Filter Chips Summary
            if (stagedList.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(stagedList, key = { it.fieldPath }) { filter ->
                        InputChip(
                            selected = filter.fieldPath == selectedFieldPath,
                            onClick = { selectedFieldPath = filter.fieldPath },
                            label = { Text(filter.shortDescription()) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove ${filter.fieldPath}",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { draftFilters.remove(filter.fieldPath) }
                                )
                            }
                        )
                    }
                }
            }

            // 3. Field Switcher Pills + "All Fields" Picker
            if (filterableFields.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        contentPadding = PaddingValues(start = 20.dp, end = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filterableFields, key = { it.path }) { field ->
                            val isCurrent = field.path == selectedFieldPath
                            val hasDraft = draftFilters.containsKey(field.path)
                            FilterChip(
                                selected = isCurrent,
                                onClick = { selectedFieldPath = field.path },
                                leadingIcon = if (hasDraft) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                label = {
                                    Text(
                                        text = field.displayName,
                                        fontWeight = if (isCurrent || hasDraft) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            )
                        }
                    }
                    if (filterableFields.size > 4) {
                        Box(modifier = Modifier.padding(end = 14.dp)) {
                            AssistChip(
                                onClick = { showAllFieldsMenu = true },
                                label = { Text("Fields") },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Browse all fields",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                            DropdownMenu(
                                expanded = showAllFieldsMenu,
                                onDismissRequest = { showAllFieldsMenu = false }
                            ) {
                                filterableFields.forEach { field ->
                                    val filtered = draftFilters.containsKey(field.path)
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(field.displayName, fontWeight = if (filtered) FontWeight.Bold else FontWeight.Normal)
                                                Text(
                                                    "${field.uniqueCount} unique · ${field.inferredType.label}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        trailingIcon = if (filtered) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                        } else null,
                                        onClick = {
                                            selectedFieldPath = field.path
                                            showAllFieldsMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Main Field Editor Card
            if (selectedFieldSchema == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No filterable fields available in this dataset.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Selected Field Metadata Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedFieldSchema.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${selectedFieldSchema.uniqueCount} unique values · ${selectedFieldSchema.inferredType.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (currentFieldFilter != null) {
                                TextButton(onClick = { draftFilters.remove(selectedFieldPath) }) {
                                    Text("Reset")
                                }
                            }
                        }

                        // Compact Segmented Mode Switcher
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val tabs = FilterModeTab.entries
                            tabs.forEachIndexed { idx, tab ->
                                SegmentedButton(
                                    shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                                    selected = selectedTab == tab,
                                    onClick = { selectedTab = tab }
                                ) {
                                    Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        when (selectedTab) {
                            FilterModeTab.VALUES -> {
                                ValuesFilterPane(
                                    facetValues = facetValues,
                                    facetSearch = facetSearch,
                                    onFacetSearchChange = { facetSearch = it },
                                    selectedValues = if (currentFieldFilter?.operator == FilterOperator.IN_VALUES) {
                                        currentFieldFilter.selectedValues
                                    } else emptySet(),
                                    numberFmt = numberFmt,
                                    onUpdateSelected = { nextValues ->
                                        if (nextValues.isEmpty()) {
                                            draftFilters.remove(selectedFieldPath)
                                        } else {
                                            draftFilters[selectedFieldPath] = FieldFilter(
                                                fieldPath = selectedFieldPath,
                                                operator = FilterOperator.IN_VALUES,
                                                selectedValues = nextValues
                                            )
                                        }
                                    }
                                )
                            }

                            FilterModeTab.TEXT -> {
                                TextContainsFilterPane(
                                    queryText = if (currentFieldFilter?.operator == FilterOperator.CONTAINS) {
                                        currentFieldFilter.queryText
                                    } else "",
                                    caseInsensitive = currentFieldFilter?.caseInsensitive ?: true,
                                    fieldLabel = selectedFieldSchema.displayName,
                                    onUpdate = { text, caseInsensitive ->
                                        if (text.isBlank()) {
                                            draftFilters.remove(selectedFieldPath)
                                        } else {
                                            draftFilters[selectedFieldPath] = FieldFilter(
                                                fieldPath = selectedFieldPath,
                                                operator = FilterOperator.CONTAINS,
                                                queryText = text,
                                                caseInsensitive = caseInsensitive
                                            )
                                        }
                                    }
                                )
                            }

                            FilterModeTab.RANGE -> {
                                NumericRangeFilterPane(
                                    minNumeric = if (currentFieldFilter?.operator == FilterOperator.NUMERIC_RANGE) {
                                        currentFieldFilter.minNumeric
                                    } else null,
                                    maxNumeric = if (currentFieldFilter?.operator == FilterOperator.NUMERIC_RANGE) {
                                        currentFieldFilter.maxNumeric
                                    } else null,
                                    stats = numericStats,
                                    numberFmt = numberFmt,
                                    onUpdate = { minVal, maxVal ->
                                        if (minVal == null && maxVal == null) {
                                            draftFilters.remove(selectedFieldPath)
                                        } else {
                                            draftFilters[selectedFieldPath] = FieldFilter(
                                                fieldPath = selectedFieldPath,
                                                operator = FilterOperator.NUMERIC_RANGE,
                                                minNumeric = minVal,
                                                maxNumeric = maxVal
                                            )
                                        }
                                    }
                                )
                            }

                            FilterModeTab.PRESENCE -> {
                                PresenceFilterPane(
                                    currentOperator = currentFieldFilter?.operator,
                                    filledCount = presenceCounts.first,
                                    emptyCount = presenceCounts.second,
                                    numberFmt = numberFmt,
                                    onSelectOperator = { op ->
                                        if (currentFieldFilter?.operator == op) {
                                            draftFilters.remove(selectedFieldPath)
                                        } else {
                                            draftFilters[selectedFieldPath] = FieldFilter(
                                                fieldPath = selectedFieldPath,
                                                operator = op
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 5. Sticky Bottom Bar with Live Result Preview
            SheetFooterActions(
                secondaryLabel = "Cancel",
                onSecondaryClick = onDismiss,
                primaryLabel = if (stagedList.isEmpty()) {
                    "Show All (${numberFmt.format(liveMatchCount)})"
                } else {
                    "Show ${numberFmt.format(liveMatchCount)} Matching"
                },
                onPrimaryClick = {
                    onApplyFilters(stagedList)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun ValuesFilterPane(
    facetValues: List<Pair<String, Int>>,
    facetSearch: String,
    onFacetSearchChange: (String) -> Unit,
    selectedValues: Set<String>,
    numberFmt: NumberFormat,
    onUpdateSelected: (Set<String>) -> Unit
) {
    val visibleFacets = remember(facetValues, facetSearch) {
        val q = facetSearch.trim()
        val list = if (q.isEmpty()) facetValues else facetValues.filter {
            it.first.contains(q, ignoreCase = true)
        }
        list.take(200)
    }
    val maxCount = remember(facetValues) {
        (facetValues.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = facetSearch,
            onValueChange = onFacetSearchChange,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = if (facetSearch.isNotEmpty()) {
                {
                    IconButton(onClick = { onFacetSearchChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                }
            } else null,
            placeholder = { Text("Search ${facetValues.size} values...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (visibleFacets.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedValues.isEmpty()) {
                        "Tap values to include"
                    } else {
                        "${selectedValues.size} selected"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (selectedValues.isNotEmpty()) {
                        TextButton(onClick = { onUpdateSelected(emptySet()) }) {
                            Text("Clear")
                        }
                    }
                    if (visibleFacets.size <= 25) {
                        TextButton(onClick = {
                            onUpdateSelected(visibleFacets.map { it.first }.toSet())
                        }) {
                            Text("Select Shown")
                        }
                    }
                }
            }
        }

        if (visibleFacets.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching values found",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(visibleFacets, key = { it.first }) { (valueLabel, count) ->
                    val isChecked = selectedValues.any { it.equals(valueLabel, ignoreCase = true) }
                    val fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0.04f, 1f)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isChecked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val next = if (isChecked) {
                                    selectedValues.filterNot { it.equals(valueLabel, ignoreCase = true) }.toSet()
                                } else {
                                    selectedValues + valueLabel
                                }
                                onUpdateSelected(next)
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = valueLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isChecked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = if (isChecked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                ) {
                                    Text(
                                        text = numberFmt.format(count),
                                        style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                        color = if (isChecked) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(
                                            if (isChecked) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                        )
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
private fun TextContainsFilterPane(
    queryText: String,
    caseInsensitive: Boolean,
    fieldLabel: String,
    onUpdate: (text: String, caseInsensitive: Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = queryText,
            onValueChange = { onUpdate(it, caseInsensitive) },
            label = { Text("$fieldLabel contains") },
            placeholder = { Text("Enter substring to match...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            trailingIcon = if (queryText.isNotEmpty()) {
                {
                    IconButton(onClick = { onUpdate("", caseInsensitive) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth()
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Ignore uppercase / lowercase", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Matches \"Dance\" and \"dance\" identically",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = caseInsensitive,
                    onCheckedChange = { onUpdate(queryText, it) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NumericRangeFilterPane(
    minNumeric: Double?,
    maxNumeric: Double?,
    stats: Triple<Double, Double, Double>?,
    numberFmt: NumberFormat,
    onUpdate: (min: Double?, max: Double?) -> Unit
) {
    var minText by remember(minNumeric) { mutableStateOf(minNumeric?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "") }
    var maxText by remember(maxNumeric) { mutableStateOf(maxNumeric?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (stats != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Available range: ${numberFmt.format(stats.first)} to ${numberFmt.format(stats.second)} (Avg ${numberFmt.format(stats.third)})",
                    style = TabularNumberStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = minText,
                onValueChange = { next ->
                    minText = next
                    onUpdate(next.trim().replace(",", "").toDoubleOrNull(), maxText.trim().replace(",", "").toDoubleOrNull())
                },
                label = { Text("Minimum") },
                placeholder = { Text(stats?.let { numberFmt.format(it.first) } ?: "0") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = maxText,
                onValueChange = { next ->
                    maxText = next
                    onUpdate(minText.trim().replace(",", "").toDoubleOrNull(), next.trim().replace(",", "").toDoubleOrNull())
                },
                label = { Text("Maximum") },
                placeholder = { Text(stats?.let { numberFmt.format(it.second) } ?: "Any") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }

        if (stats != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = { onUpdate(0.01, null) },
                    label = { Text("> 0") }
                )
                AssistChip(
                    onClick = { onUpdate(stats.third, null) },
                    label = { Text(">= Average") }
                )
                AssistChip(
                    onClick = { onUpdate(null, stats.third) },
                    label = { Text("<= Average") }
                )
            }
        }
    }
}

@Composable
private fun PresenceFilterPane(
    currentOperator: FilterOperator?,
    filledCount: Int,
    emptyCount: Int,
    numberFmt: NumberFormat,
    onSelectOperator: (FilterOperator) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(FilterOperator.NON_NULL_ONLY, "Has a value", "${numberFmt.format(filledCount)} rows filled"),
            Triple(FilterOperator.NULL_ONLY, "Empty or null only", "${numberFmt.format(emptyCount)} rows blank")
        ).forEach { (op, title, desc) ->
            val selected = currentOperator == op
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectOperator(op) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
