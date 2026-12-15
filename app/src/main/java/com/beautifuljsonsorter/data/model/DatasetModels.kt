package com.beautifuljsonsorter.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
enum class DatasetShape(val label: String) {
    ARRAY_OF_OBJECTS("Array of Objects"),
    KEYED_OBJECT_MAP("Keyed Object Map"),
    WRAPPED_COLLECTION("Wrapped Collection"),
    NDJSON("JSON Lines (NDJSON)"),
    SINGLE_OBJECT("Single Object"),
    PRIMITIVES_LIST("Primitives List")
}

@Serializable
enum class FieldType(val label: String) {
    TEXT("Text"),
    NUMBER("Number"),
    DATE_TIME("Date / Time"),
    IMAGE_URL("Image URL"),
    EMAIL("Email"),
    PHONE("Phone"),
    WEB_URL("URL"),
    BOOLEAN("Boolean"),
    NESTED_OBJECT("Object"),
    NESTED_ARRAY("List")
}

data class FieldSchema(
    val path: String,
    val displayName: String,
    val inferredType: FieldType,
    val nonNullCount: Int,
    val totalCount: Int,
    val uniqueCount: Int,
    val isNested: Boolean,
    val isSyntheticKey: Boolean = false,
    val sampleValues: List<String> = emptyList()
) {
    val coverageFraction: Float
        get() = if (totalCount <= 0) 0f else nonNullCount.toFloat() / totalCount.toFloat()
}

@Serializable
data class CardRoleConfig(
    val titleField: String? = null,
    val subtitleField: String? = null,
    val badgeField: String? = null,
    val highlightField: String? = null,
    val imageField: String? = null,
    val previewFields: List<String> = emptyList()
)

data class JsonRecord(
    val internalId: String,
    val originalIndex: Int,
    val recordKey: String?,
    val rawObject: JsonObject,
    val flatValues: Map<String, JsonElement>,
    val isEmptySkeleton: Boolean
)

data class ParsedDataset(
    val id: String,
    val fileName: String,
    val importedAtEpochMs: Long,
    val sizeBytes: Long,
    val shape: DatasetShape,
    val wrappedRootKey: String? = null,
    val records: List<JsonRecord>,
    val fields: List<FieldSchema>,
    val defaultRoles: CardRoleConfig,
    val emptyRecordCount: Int,
    val schemaFingerprint: String
)

@Serializable
data class DatasetSummary(
    val id: String,
    val fileName: String,
    val importedAtEpochMs: Long,
    val sizeBytes: Long,
    val shape: DatasetShape,
    val recordCount: Int,
    val emptyRecordCount: Int,
    val fieldCount: Int,
    val schemaFingerprint: String
)

@Serializable
enum class SortDirection(val label: String) {
    ASCENDING("Ascending"),
    DESCENDING("Descending")
}

@Serializable
enum class SortStrategy(val label: String) {
    AUTO("Smart Auto"),
    NUMERIC("Numeric"),
    NATURAL_TEXT("Natural Text"),
    DATE_TIME("Date / Time"),
    LENGTH("Text Length")
}

@Serializable
data class SortRule(
    val fieldPath: String,
    val direction: SortDirection = SortDirection.ASCENDING,
    val strategy: SortStrategy = SortStrategy.AUTO
)

@Serializable
enum class FilterOperator(val label: String) {
    IN_VALUES("Matches Values"),
    CONTAINS("Contains Text"),
    NUMERIC_RANGE("Numeric Range"),
    NON_NULL_ONLY("Has Value"),
    NULL_ONLY("Is Empty / Null")
}

@Serializable
data class FieldFilter(
    val fieldPath: String,
    val operator: FilterOperator,
    val selectedValues: Set<String> = emptySet(),
    val queryText: String = "",
    val minNumeric: Double? = null,
    val maxNumeric: Double? = null,
    val caseInsensitive: Boolean = true
) {
    /** Concise human-readable label for filter chips across sheets and Explore. */
    fun shortDescription(): String {
        val label = fieldPath.substringAfterLast('.')
        return when (operator) {
            FilterOperator.IN_VALUES -> {
                if (selectedValues.size <= 2) "$label: ${selectedValues.joinToString(", ")}"
                else "$label (${selectedValues.size})"
            }
            FilterOperator.CONTAINS -> "$label ~ \"$queryText\""
            FilterOperator.NUMERIC_RANGE -> "$label [${minNumeric ?: "*"}..${maxNumeric ?: "*"}]"
            FilterOperator.NON_NULL_ONLY -> "$label != null"
            FilterOperator.NULL_ONLY -> "$label == empty"
        }
    }
}

@Serializable
enum class ViewLayoutMode(val label: String) {
    CARDS("Cards"),
    COMPACT("Compact"),
    GALLERY("Photo Grid")
}

@Serializable
data class QuerySpec(
    val searchQuery: String = "",
    val hideEmptyRecords: Boolean = true,
    val onlyWithImages: Boolean = false,
    val sortRules: List<SortRule> = emptyList(),
    val nullsFirst: Boolean = false,
    val fieldFilters: List<FieldFilter> = emptyList(),
    val groupByField: String? = null,
    val caseInsensitiveGrouping: Boolean = true
)

data class RecordGroup(
    val groupKey: String,
    val records: List<JsonRecord>,
    val numericSum: Double? = null,
    val numericFieldLabel: String? = null
)

@Serializable
data class SavedDatasetState(
    val cardRoles: CardRoleConfig? = null,
    val querySpec: QuerySpec = QuerySpec()
)
