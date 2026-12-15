package com.beautifuljsonsorter.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import com.beautifuljsonsorter.domain.image.ImageUrlResolver
import com.beautifuljsonsorter.domain.json.JsonValueUtils
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import com.beautifuljsonsorter.domain.sort.IdentityHistory
import com.beautifuljsonsorter.domain.sort.RoommateCandidate
import com.beautifuljsonsorter.domain.sort.RoommateMatchResult
import com.beautifuljsonsorter.ui.theme.MonospaceSmallStyle
import com.beautifuljsonsorter.ui.theme.TabularNumberStyle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.text.NumberFormat
import java.util.Locale

private val prettyJsonFormat = Json { prettyPrint = true }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecordDetailSheet(
    record: JsonRecord,
    roles: CardRoleConfig,
    imageConfig: PrivateImageServerConfig,
    identityHistory: IdentityHistory? = null,
    roommateMatch: RoommateMatchResult? = null,
    onSelectRoommate: ((RoommateCandidate) -> Unit)? = null,
    onOpenIdentityHistory: ((IdentityHistory) -> Unit)? = null,
    onFilterToIdentity: ((fieldPath: String, value: String) -> Unit)? = null,
    onOpenImageServerSettings: () -> Unit,
    onOpenZoomableImage: (url: String, cacheKey: String?, title: String, subtitle: String?) -> Unit,
    onCopyMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRawJson by remember { mutableStateOf(false) }

    val prettyJson = remember(record.rawObject) {
        prettyJsonFormat.encodeToString(JsonObject.serializer(), record.rawObject)
    }

    val title = roles.titleField?.let { record.flatValues[it].asDisplayString() }
        ?: record.recordKey
        ?: "Record #${record.originalIndex + 1}"
    val subtitle = roles.subtitleField?.let { record.flatValues[it].asDisplayString() }
    val badge = roles.badgeField?.let { record.flatValues[it].asDisplayString() } ?: record.recordKey
    val highlight = roles.highlightField?.let { record.flatValues[it].asDisplayString() }

    val resolvedImage = remember(record, roles, imageConfig) {
        ImageUrlResolver.resolve(record, roles, imageConfig)
    }
    val numberFmt = remember {
        NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }
    }

    val emailValue = remember(record) {
        record.flatValues.entries.firstOrNull { (k, v) ->
            val raw = v.asRawString() ?: return@firstOrNull false
            k.contains("email", ignoreCase = true) || JsonValueUtils.isEmail(raw)
        }?.value?.asRawString()
    }
    val phoneValue = remember(record) {
        record.flatValues.entries.firstOrNull { (k, v) ->
            val raw = v.asRawString() ?: return@firstOrNull false
            JsonValueUtils.isLikelyPhone(k, raw)
        }?.value?.asRawString()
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
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RecordAvatar(
                    displayName = title,
                    resolvedTarget = resolvedImage,
                    size = 84.dp,
                    shape = RoundedCornerShape(22.dp),
                    onImageClick = { url ->
                        onOpenZoomableImage(url, resolvedImage.cacheKey, title, subtitle)
                    },
                    onBlockedClick = onOpenImageServerSettings
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!badge.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!highlight.isNullOrBlank()) {
                        Text(
                            text = "${JsonValueUtils.prettifyFieldName(roles.highlightField ?: "")}: $highlight",
                            style = TabularNumberStyle,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (resolvedImage.blockReason != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenImageServerSettings() }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = resolvedImage.blockReason,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = "Tap to configure your private image server & allow images",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (identityHistory != null && identityHistory.records.size > 1) {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${identityHistory.identityFieldLabel}: ${identityHistory.identityValue}",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        val historyMeta = buildString {
                            append("${identityHistory.records.size} ${if (identityHistory.records.size == 1) "record" else "records"} in this dataset")
                            identityHistory.numericTotal?.let { total ->
                                append(" · Total ${numberFmt.format(total)}")
                            }
                        }
                        Text(
                            text = historyMeta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (onOpenIdentityHistory != null) {
                                FilledTonalButton(
                                    onClick = { onOpenIdentityHistory(identityHistory) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("View All (${identityHistory.records.size})")
                                }
                            }
                            if (onFilterToIdentity != null) {
                                OutlinedButton(
                                    onClick = {
                                        onFilterToIdentity(identityHistory.identityFieldPath, identityHistory.identityValue)
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Filter List")
                                }
                            }
                        }
                    }
                }
            }

            if (roommateMatch != null) {
                RoommatesCard(
                    match = roommateMatch,
                    imageConfig = imageConfig,
                    onSelectRoommate = onSelectRoommate,
                    onOpenImageServerSettings = onOpenImageServerSettings
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = {
                        copyText(context, "JSON Record", prettyJson)
                        onCopyMessage("Copied record JSON")
                    },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Copy JSON") }
                )
                if (resolvedImage.url != null) {
                    AssistChip(
                        onClick = {
                            onOpenZoomableImage(resolvedImage.url, resolvedImage.cacheKey, title, subtitle)
                        },
                        leadingIcon = { Icon(Icons.Rounded.OpenInFull, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("View Image") }
                    )
                }
                if (!emailValue.isNullOrBlank()) {
                    AssistChip(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$emailValue")))
                            }.onFailure {
                                copyText(context, "Email", emailValue)
                                onCopyMessage("Copied email: $emailValue")
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Email") }
                    )
                }
                if (!phoneValue.isNullOrBlank()) {
                    AssistChip(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneValue")))
                            }.onFailure {
                                copyText(context, "Phone", phoneValue)
                                onCopyMessage("Copied number: $phoneValue")
                            }
                        },
                        leadingIcon = { Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Call") }
                    )
                }
                AssistChip(
                    onClick = { showRawJson = !showRawJson },
                    leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (showRawJson) "Formatted View" else "Raw JSON") }
                )
            }

            if (showRawJson) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = prettyJson,
                        style = MonospaceSmallStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                // Scalar top-level properties
                val scalarEntries = buildList {
                    record.recordKey?.let { add("_key" to JsonPrimitive(it)) }
                    record.rawObject.entries.forEach { (k, v) ->
                        if (v is JsonPrimitive || v is JsonNull) {
                            add(k to v)
                        }
                    }
                }
                if (scalarEntries.isNotEmpty()) {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            scalarEntries.forEachIndexed { idx, (key, element) ->
                                val display = element.asDisplayString() ?: "null"
                                val isNull = element is JsonNull || element.asDisplayString() == null
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (!isNull) {
                                                copyText(context, key, display)
                                                onCopyMessage("Copied $key")
                                            }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = JsonValueUtils.prettifyFieldName(key),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(0.42f)
                                    )
                                    Text(
                                        text = display,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isNull) FontWeight.Normal else FontWeight.Medium,
                                        color = if (isNull) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.58f)
                                    )
                                }
                                if (idx < scalarEntries.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Nested objects and arrays (e.g. receipt "fields" breakdown)
                record.rawObject.entries.forEach { (key, value) ->
                    when (value) {
                        is JsonObject -> {
                            NestedObjectCard(
                                title = JsonValueUtils.prettifyFieldName(key),
                                obj = value,
                                onCopyField = { fieldKey, fieldVal ->
                                    copyText(context, fieldKey, fieldVal)
                                    onCopyMessage("Copied $fieldKey")
                                }
                            )
                        }
                        is JsonArray -> {
                            NestedArrayCard(
                                title = JsonValueUtils.prettifyFieldName(key),
                                array = value
                            )
                        }
                        else -> Unit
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

@Composable
private fun NestedObjectCard(
    title: String,
    obj: JsonObject,
    onCopyField: (String, String) -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${obj.size} entries",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()
            obj.entries.forEachIndexed { idx, (k, v) ->
                val valueStr = v.asDisplayString() ?: "null"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCopyField(k, valueStr) }
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = k,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.6f).padding(end = 8.dp)
                    )
                    Text(
                        text = valueStr,
                        style = TabularNumberStyle,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.4f)
                    )
                }
                if (idx < obj.size - 1) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                }
            }
        }
    }
}

@Composable
private fun NestedArrayCard(
    title: String,
    array: JsonArray
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "$title (${array.size} items)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider()
            array.take(30).forEachIndexed { index, elem ->
                Text(
                    text = "${index + 1}. ${elem.asDisplayString() ?: elem.toString()}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (array.size > 30) {
                Text(
                    text = "... and ${array.size - 30} more (view Raw JSON for full array)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoommatesCard(
    match: RoommateMatchResult,
    imageConfig: PrivateImageServerConfig,
    onSelectRoommate: ((RoommateCandidate) -> Unit)?,
    onOpenImageServerSettings: () -> Unit
) {
    val criteriaParts = listOfNotNull(
        match.hostelLabel,
        "Room ${match.roomLabel}",
        match.batchLabel?.let { "Batch $it" },
        match.yearOrSemLabel
    ).joinToString(" · ")

    if (match.roommates.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Hotel,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "No Roommates Found (Same Batch & Year/Sem)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = criteriaParts,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Roommates (${match.roommates.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = criteriaParts,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            match.roommates.forEachIndexed { idx, roomie ->
                val resolved = remember(roomie, imageConfig) {
                    ImageUrlResolver.resolve(roomie.record, roomie.roles, imageConfig)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = onSelectRoommate != null) {
                            onSelectRoommate?.invoke(roomie)
                        }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RecordAvatar(
                        displayName = roomie.displayName,
                        resolvedTarget = resolved,
                        size = 42.dp,
                        shape = RoundedCornerShape(12.dp),
                        onBlockedClick = onOpenImageServerSettings
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = roomie.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            roomie.studentId?.let { "#$it" },
                            roomie.hostelRoomNote,
                            roomie.subtitle
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (onSelectRoommate != null) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Inspect roommate",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (idx < match.roommates.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
            }
        }
    }
}

private fun copyText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
