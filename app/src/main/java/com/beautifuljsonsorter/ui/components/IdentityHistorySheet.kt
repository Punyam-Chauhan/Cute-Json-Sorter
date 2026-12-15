package com.beautifuljsonsorter.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import com.beautifuljsonsorter.domain.image.ImageUrlResolver
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import com.beautifuljsonsorter.domain.sort.IdentityHistory
import com.beautifuljsonsorter.ui.theme.TabularNumberStyle
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun IdentityHistorySheet(
    history: IdentityHistory,
    roles: CardRoleConfig,
    imageConfig: PrivateImageServerConfig,
    onSelectRecord: (JsonRecord) -> Unit,
    onFilterExploreToIdentity: (fieldPath: String, value: String) -> Unit,
    onOpenImageServerSettings: () -> Unit,
    onOpenZoomableImage: (url: String, cacheKey: String?, title: String, subtitle: String?) -> Unit,
    onCopyMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val numberFmt = remember {
        NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }
    }

    val sampleRecord = history.records.first()
    val displayTitle = history.displayName ?: "${history.identityFieldLabel} ${history.identityValue}"
    val resolvedImage = remember(sampleRecord, roles, imageConfig) {
        ImageUrlResolver.resolve(sampleRecord, roles, imageConfig)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RecordAvatar(
                    displayName = displayTitle,
                    resolvedTarget = resolvedImage,
                    size = 74.dp,
                    shape = RoundedCornerShape(20.dp),
                    onImageClick = { url ->
                        onOpenZoomableImage(url, resolvedImage.cacheKey, displayTitle, history.identityValue)
                    },
                    onBlockedClick = onOpenImageServerSettings
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${history.identityFieldLabel}: ${history.identityValue}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val summaryLine = buildString {
                        append("${history.records.size} ${if (history.records.size == 1) "record" else "records"} consolidated")
                        history.numericTotal?.let { sum ->
                            append(" · Total ${numberFmt.format(sum)}")
                        }
                    }
                    Text(
                        text = summaryLine,
                        style = TabularNumberStyle,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = {
                        onFilterExploreToIdentity(history.identityFieldPath, history.identityValue)
                        onDismiss()
                    },
                    leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Filter List to ID") }
                )
                if (resolvedImage.url != null) {
                    AssistChip(
                        onClick = {
                            onOpenZoomableImage(resolvedImage.url, resolvedImage.cacheKey, displayTitle, history.identityValue)
                        },
                        leadingIcon = { Icon(Icons.Rounded.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("View Photo") }
                    )
                }
                AssistChip(
                    onClick = {
                        val summaryText = buildIdentitySummaryText(history, numberFmt)
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Student Summary", summaryText))
                        onCopyMessage("Copied consolidated summary")
                    },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Copy Summary") }
                )
            }

            // Cumulative nested item totals across all semesters (e.g. fee categories)
            if (history.nestedItemTotals.isNotEmpty()) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Cumulative Itemized Totals",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            history.numericTotal?.let { total ->
                                Text(
                                    text = numberFmt.format(total),
                                    style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        HorizontalDivider()
                        history.nestedItemTotals.forEach { (itemLabel, itemTotal) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = itemLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = numberFmt.format(itemTotal),
                                    style = TabularNumberStyle,
                                    textAlign = TextAlign.End
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "All Records (${history.records.size}) · Tap to inspect",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            history.records.forEachIndexed { idx, rec ->
                val semesterLabel = listOf("sem_year", "semester", "year_of_study", "batch")
                    .mapNotNull { rec.flatValues[it].asDisplayString() }
                    .distinct()
                    .joinToString(" · ")
                    .ifBlank { roles.subtitleField?.let { rec.flatValues[it].asDisplayString() } ?: "Entry #${idx + 1}" }
                val secondaryMeta = listOf("programme", "degree_programme", "receipt_no", "transaction_date", "changing_no")
                    .mapNotNull { f ->
                        val v = rec.flatValues[f].asDisplayString() ?: return@mapNotNull null
                        if (f == "receipt_no") "#$v" else v
                    }
                    .joinToString(" · ")
                val highlight = roles.highlightField?.let { rec.flatValues[it].asDisplayString() }

                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRecord(rec) },
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = TabularNumberStyle,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = semesterLabel,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (secondaryMeta.isNotBlank()) {
                                Text(
                                    text = secondaryMeta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (!highlight.isNullOrBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = highlight,
                                    style = TabularNumberStyle,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            FilledTonalButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun buildIdentitySummaryText(
    history: IdentityHistory,
    numberFmt: NumberFormat
): String = buildString {
    appendLine("${history.displayName ?: history.identityValue} (${history.identityFieldLabel}: ${history.identityValue})")
    appendLine("Records: ${history.records.size}")
    history.numericTotal?.let { total ->
        appendLine("Total ${history.numericFieldLabel ?: "Value"}: ${numberFmt.format(total)}")
    }
    if (history.nestedItemTotals.isNotEmpty()) {
        appendLine("--- Cumulative Items ---")
        history.nestedItemTotals.forEach { (k, v) ->
            appendLine("$k: ${numberFmt.format(v)}")
        }
    }
    appendLine("--- Entries ---")
    history.records.forEachIndexed { idx, rec ->
        val sem = listOf("sem_year", "batch", "programme", "receipt_no", "final_value")
            .mapNotNull { rec.flatValues[it].asDisplayString() }
            .joinToString(" | ")
        appendLine("${idx + 1}. $sem")
    }
}
