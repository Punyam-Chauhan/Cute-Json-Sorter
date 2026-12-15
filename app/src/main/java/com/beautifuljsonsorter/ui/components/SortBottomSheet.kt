package com.beautifuljsonsorter.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.beautifuljsonsorter.data.model.FieldSchema
import com.beautifuljsonsorter.data.model.FieldType
import com.beautifuljsonsorter.data.model.SortDirection
import com.beautifuljsonsorter.data.model.SortRule
import com.beautifuljsonsorter.data.model.SortStrategy

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SortBottomSheet(
    fields: List<FieldSchema>,
    currentRules: List<SortRule>,
    currentNullsFirst: Boolean,
    onApply: (List<SortRule>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sortableFields = remember(fields) {
        fields.filter { it.inferredType != FieldType.NESTED_OBJECT && it.inferredType != FieldType.NESTED_ARRAY }
            .ifEmpty { fields }
    }
    val draftRules = remember(currentRules) {
        mutableStateListOf<SortRule>().apply { addAll(currentRules) }
    }
    var nullsFirst by remember(currentNullsFirst) { mutableStateOf(currentNullsFirst) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(
                icon = Icons.AutoMirrored.Rounded.Sort,
                title = "Sort Order",
                subtitle = "Stack fields cleanly — numbers, commas & dates auto-detected",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                trailingAction = if (draftRules.isNotEmpty()) {
                    {
                        TextButton(onClick = { draftRules.clear() }) {
                            Text("Reset")
                        }
                    }
                } else null
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (draftRules.isEmpty()) {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Text(
                            text = "Showing records in original JSON order. Add a rule below to sort by any field.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    draftRules.forEachIndexed { index, rule ->
                        SortRuleCard(
                            index = index,
                            total = draftRules.size,
                            rule = rule,
                            fields = sortableFields,
                            onUpdate = { updated -> draftRules[index] = updated },
                            onMoveUp = {
                                if (index > 0) {
                                    val item = draftRules.removeAt(index)
                                    draftRules.add(index - 1, item)
                                }
                            },
                            onMoveDown = {
                                if (index < draftRules.lastIndex) {
                                    val item = draftRules.removeAt(index)
                                    draftRules.add(index + 1, item)
                                }
                            },
                            onRemove = { draftRules.removeAt(index) }
                        )
                    }
                }

                if (sortableFields.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            val unused = sortableFields.firstOrNull { f ->
                                draftRules.none { it.fieldPath == f.path }
                            } ?: sortableFields.first()
                            draftRules.add(SortRule(fieldPath = unused.path))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(if (draftRules.isEmpty()) "Add Sort Rule" else "Add Tie-Breaker Rule")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Place empty values first", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Off keeps blank or null entries at the bottom",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = nullsFirst, onCheckedChange = { nullsFirst = it })
                    }
                }
            }

            SheetFooterActions(
                secondaryLabel = "Cancel",
                onSecondaryClick = onDismiss,
                primaryLabel = if (draftRules.isEmpty()) "Use Original Order" else "Apply Sort (${draftRules.size})",
                onPrimaryClick = {
                    onApply(draftRules.toList(), nullsFirst)
                    onDismiss()
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SortRuleCard(
    index: Int,
    total: Int,
    rule: SortRule,
    fields: List<FieldSchema>,
    onUpdate: (SortRule) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    var fieldDropdownExpanded by remember { mutableStateOf(false) }
    val selectedField = fields.firstOrNull { it.path == rule.fieldPath }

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
                    text = if (index == 0) "Primary Sort" else "Then By (#${index + 1})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row {
                    if (index > 0) {
                        IconButton(onClick = onMoveUp, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Move up")
                        }
                    }
                    if (index < total - 1) {
                        IconButton(onClick = onMoveDown, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Move down")
                        }
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove rule",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = fieldDropdownExpanded,
                onExpandedChange = { fieldDropdownExpanded = it }
            ) {
                OutlinedTextField(
                    value = selectedField?.let { "${it.displayName} (${it.path})" } ?: rule.fieldPath,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Field") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fieldDropdownExpanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = fieldDropdownExpanded,
                    onDismissRequest = { fieldDropdownExpanded = false }
                ) {
                    fields.forEach { field ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(field.displayName, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${field.path} · ${field.inferredType.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = {
                                onUpdate(rule.copy(fieldPath = field.path))
                                fieldDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val directions = SortDirection.entries
                directions.forEachIndexed { idx, dir ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = directions.size),
                        selected = rule.direction == dir,
                        onClick = { onUpdate(rule.copy(direction = dir)) },
                        icon = {
                            Icon(
                                imageVector = if (dir == SortDirection.ASCENDING) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    ) {
                        Text(dir.label)
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SortStrategy.entries.forEach { strategy ->
                    FilterChip(
                        selected = rule.strategy == strategy,
                        onClick = { onUpdate(rule.copy(strategy = strategy)) },
                        label = { Text(strategy.label) }
                    )
                }
            }
        }
    }
}
