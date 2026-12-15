package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.FieldSchema
import com.beautifuljsonsorter.data.model.FieldType
import com.beautifuljsonsorter.data.model.FilterOperator
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.QuerySpec
import com.beautifuljsonsorter.data.model.RecordGroup
import com.beautifuljsonsorter.data.model.SortDirection
import com.beautifuljsonsorter.data.model.SortRule
import com.beautifuljsonsorter.data.model.SortStrategy
import com.beautifuljsonsorter.domain.json.JsonValueUtils
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asBigDecimal
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import com.beautifuljsonsorter.domain.json.JsonValueUtils.isNullOrBlankElement
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.util.Locale

data class ProcessedRecords(
    val visibleRecords: List<JsonRecord>,
    val groups: List<RecordGroup>,
    val totalCount: Int,
    val emptySkeletonCount: Int
)

object RecordSorterAndFilter {

    fun process(
        records: List<JsonRecord>,
        fields: List<FieldSchema>,
        query: QuerySpec,
        imageField: String?,
        highlightField: String?,
        titleField: String? = null,
        autoClubObvious: Boolean = true,
        customClubRules: List<CustomClubRule> = emptyList()
    ): ProcessedRecords {
        val fieldSchemaMap = fields.associateBy { it.path }
        val urlFields = fields
            .filter { it.inferredType == FieldType.IMAGE_URL || it.inferredType == FieldType.WEB_URL }
            .mapTo(HashSet()) { it.path }
        val trimmedQuery = query.searchQuery.trim()
        val searchTokens = if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            trimmedQuery.split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        }
        val filterClusterMap = query.fieldFilters
            .filter { it.operator == FilterOperator.IN_VALUES && it.caseInsensitive }
            .associate { filter ->
                filter.fieldPath to FieldValueNormalizer.buildClusterIndex(
                    records = records,
                    fieldPath = filter.fieldPath,
                    hideEmptyRecords = false,
                    autoClubObvious = autoClubObvious,
                    customRules = customClubRules
                )
            }

        val filtered = records.filter { record ->
            if (query.hideEmptyRecords && record.isEmptySkeleton) return@filter false

            if (query.onlyWithImages) {
                val imgValue = imageField?.let { record.flatValues[it] }
                if (imgValue.isNullOrBlankElement()) return@filter false
            }

            if (searchTokens.isNotEmpty()) {
                if (!matchesSearch(record, searchTokens, urlFields, customClubRules)) return@filter false
            }

            for (filter in query.fieldFilters) {
                if (!matchesFieldFilter(record, filter, filterClusterMap[filter.fieldPath])) return@filter false
            }
            true
        }

        val sorted = if (query.sortRules.isNotEmpty()) {
            filtered.sortedWith { a, b ->
                compareByRules(a, b, query.sortRules, query.nullsFirst, fieldSchemaMap)
            }
        } else if (searchTokens.isNotEmpty()) {
            filtered.sortedByDescending { record ->
                computeSearchRelevanceScore(record, trimmedQuery, searchTokens, titleField)
            }
        } else {
            filtered
        }

        val groups = buildGroups(
            sortedRecords = sorted,
            groupByField = query.groupByField,
            caseInsensitive = query.caseInsensitiveGrouping,
            numericAggregateField = findNumericAggregateField(query, highlightField, fieldSchemaMap),
            fieldSchemaMap = fieldSchemaMap,
            autoClubObvious = autoClubObvious,
            customClubRules = customClubRules
        )

        return ProcessedRecords(
            visibleRecords = sorted,
            groups = groups,
            totalCount = records.size,
            emptySkeletonCount = records.count { it.isEmptySkeleton }
        )
    }

    private fun findNumericAggregateField(
        query: QuerySpec,
        highlightField: String?,
        fieldSchemaMap: Map<String, FieldSchema>
    ): String? {
        val sortNumeric = query.sortRules
            .firstOrNull { rule ->
                rule.strategy == SortStrategy.NUMERIC ||
                    fieldSchemaMap[rule.fieldPath]?.inferredType == FieldType.NUMBER
            }?.fieldPath
        if (sortNumeric != null) return sortNumeric

        if (highlightField != null && fieldSchemaMap[highlightField]?.inferredType == FieldType.NUMBER) {
            return highlightField
        }
        return null
    }

    private fun buildGroups(
        sortedRecords: List<JsonRecord>,
        groupByField: String?,
        caseInsensitive: Boolean,
        numericAggregateField: String?,
        fieldSchemaMap: Map<String, FieldSchema>,
        autoClubObvious: Boolean,
        customClubRules: List<CustomClubRule>
    ): List<RecordGroup> {
        if (groupByField.isNullOrBlank()) return emptyList()

        val grouped = LinkedHashMap<String, MutableList<JsonRecord>>()
        val canonicalLabels = HashMap<String, String>()
        val clusterIndex = if (caseInsensitive) {
            FieldValueNormalizer.buildClusterIndex(
                records = sortedRecords,
                fieldPath = groupByField,
                hideEmptyRecords = false,
                autoClubObvious = autoClubObvious,
                customRules = customClubRules
            )
        } else null

        for (record in sortedRecords) {
            val rawLabel = record.flatValues[groupByField].asDisplayString()?.trim()?.takeIf { it.isNotEmpty() }
            val bucketKey: String
            val groupDisplay: String
            if (rawLabel == null) {
                bucketKey = FieldValueClusterIndex.EMPTY_BUCKET_KEY
                groupDisplay = "(Empty / Null)"
            } else if (clusterIndex != null) {
                bucketKey = clusterIndex.keyForValue(rawLabel)
                groupDisplay = clusterIndex.labelForValue(rawLabel)
            } else {
                bucketKey = rawLabel
                groupDisplay = rawLabel
            }
            if (!canonicalLabels.containsKey(bucketKey)) {
                canonicalLabels[bucketKey] = groupDisplay
            }
            grouped.getOrPut(bucketKey) { mutableListOf() }.add(record)
        }

        val fieldLabel = numericAggregateField?.let { fieldSchemaMap[it]?.displayName ?: JsonValueUtils.prettifyFieldName(it) }

        return grouped.entries.map { (bucketKey, items) ->
            val sum = if (numericAggregateField != null) {
                var running = 0.0
                var hasAny = false
                for (item in items) {
                    val num = item.flatValues[numericAggregateField]?.asBigDecimal()?.toDouble()
                    if (num != null) {
                        running += num
                        hasAny = true
                    }
                }
                if (hasAny) running else null
            } else {
                null
            }
            RecordGroup(
                groupKey = canonicalLabels[bucketKey] ?: bucketKey,
                records = items,
                numericSum = sum,
                numericFieldLabel = fieldLabel
            )
        }.sortedWith { g1, g2 ->
            if (g1.groupKey == "(Empty / Null)" && g2.groupKey != "(Empty / Null)") 1
            else if (g2.groupKey == "(Empty / Null)" && g1.groupKey != "(Empty / Null)") -1
            else naturalCompare(g1.groupKey, g2.groupKey)
        }
    }

    private val WHITESPACE_REGEX = Regex("\\s+")

    private fun matchesSearch(
        record: JsonRecord,
        tokens: List<String>,
        urlFields: Set<String>,
        customClubRules: List<CustomClubRule>
    ): Boolean {
        return tokens.all { token ->
            val variants = FieldValueNormalizer.expandSearchVariantsForToken(token, customClubRules)
            variants.any { variant ->
                if (record.recordKey?.contains(variant, ignoreCase = true) == true) return@any true
                val isUrlQuery = variant.contains("://") || variant.contains('/')
                record.flatValues.any { (fieldPath, element) ->
                    if (element !is JsonPrimitive) return@any false
                    val text = element.content.trim()
                    if (text.isEmpty()) return@any false
                    if (fieldPath in urlFields && !isUrlQuery) {
                        val filePart = text.substringAfterLast('/').substringBefore('?')
                        filePart.contains(variant, ignoreCase = true)
                    } else {
                        text.contains(variant, ignoreCase = true)
                    }
                }
            }
        }
    }

    private fun computeSearchRelevanceScore(
        record: JsonRecord,
        fullQuery: String,
        tokens: List<String>,
        titleField: String?
    ): Int {
        val titleText = titleField?.let { (record.flatValues[it] as? JsonPrimitive)?.content?.trim() }
        var score = 0
        if (!titleText.isNullOrEmpty()) {
            if (titleText.equals(fullQuery, ignoreCase = true)) score += 100
            else if (titleText.startsWith(fullQuery, ignoreCase = true)) score += 60
            else if (titleText.contains(fullQuery, ignoreCase = true)) score += 40
            else if (tokens.all { titleText.contains(it, ignoreCase = true) }) score += 25
        }
        val key = record.recordKey?.trim()
        if (!key.isNullOrEmpty() && key.contains(fullQuery, ignoreCase = true)) {
            score += 30
        }
        return score
    }

    private fun matchesFieldFilter(
        record: JsonRecord,
        filter: FieldFilter,
        clusterIndex: FieldValueClusterIndex? = null
    ): Boolean {
        val elem = record.flatValues[filter.fieldPath]
        return when (filter.operator) {
            FilterOperator.NON_NULL_ONLY -> !elem.isNullOrBlankElement()
            FilterOperator.NULL_ONLY -> elem.isNullOrBlankElement()
            FilterOperator.CONTAINS -> {
                val text = elem.asDisplayString() ?: return false
                text.contains(filter.queryText, ignoreCase = filter.caseInsensitive)
            }
            FilterOperator.IN_VALUES -> {
                if (filter.selectedValues.isEmpty()) return true
                val text = elem.asDisplayString()?.trim()?.takeIf { it.isNotEmpty() }
                if (clusterIndex != null && filter.caseInsensitive) {
                    clusterIndex.matchesSelectedValues(text, filter.selectedValues)
                } else {
                    if (text == null) return "(Empty)" in filter.selectedValues
                    if (filter.caseInsensitive) {
                        filter.selectedValues.any { it.equals(text, ignoreCase = true) }
                    } else {
                        text in filter.selectedValues
                    }
                }
            }
            FilterOperator.NUMERIC_RANGE -> {
                val num = elem?.asBigDecimal()?.toDouble() ?: return false
                val minOk = filter.minNumeric?.let { num >= it } ?: true
                val maxOk = filter.maxNumeric?.let { num <= it } ?: true
                minOk && maxOk
            }
        }
    }

    private fun compareByRules(
        a: JsonRecord,
        b: JsonRecord,
        rules: List<SortRule>,
        nullsFirst: Boolean,
        fieldSchemaMap: Map<String, FieldSchema>
    ): Int {
        for (rule in rules) {
            val valA = a.flatValues[rule.fieldPath]
            val valB = b.flatValues[rule.fieldPath]
            val schemaType = fieldSchemaMap[rule.fieldPath]?.inferredType

            val cmp = compareElements(valA, valB, rule.strategy, schemaType, nullsFirst, rule.direction)
            if (cmp != 0) return cmp
        }
        return a.originalIndex.compareTo(b.originalIndex)
    }

    fun compareElements(
        a: JsonElement?,
        b: JsonElement?,
        strategy: SortStrategy,
        schemaType: FieldType?,
        nullsFirst: Boolean,
        direction: SortDirection
    ): Int {
        val aNull = a.isNullOrBlankElement()
        val bNull = b.isNullOrBlankElement()
        if (aNull && bNull) return 0
        if (aNull) return if (nullsFirst) -1 else 1
        if (bNull) return if (nullsFirst) 1 else -1

        val textA = a.asDisplayString() ?: ""
        val textB = b.asDisplayString() ?: ""

        val effectiveStrategy = when (strategy) {
            SortStrategy.AUTO -> when (schemaType) {
                FieldType.NUMBER -> SortStrategy.NUMERIC
                FieldType.DATE_TIME -> SortStrategy.DATE_TIME
                else -> SortStrategy.AUTO
            }
            else -> strategy
        }

        val rawComparison = when (effectiveStrategy) {
            SortStrategy.NUMERIC -> compareNumericOrFallback(a, b, textA, textB)
            SortStrategy.DATE_TIME -> compareDatesOrFallback(textA, textB)
            SortStrategy.LENGTH -> textA.length.compareTo(textB.length).let {
                if (it != 0) it else naturalCompare(textA, textB)
            }
            SortStrategy.NATURAL_TEXT -> naturalCompare(textA, textB)
            SortStrategy.AUTO -> {
                val numA = a?.asBigDecimal()
                val numB = b?.asBigDecimal()
                if (numA != null && numB != null) {
                    numA.compareTo(numB)
                } else {
                    val dateA = JsonValueUtils.parseEpochMillis(textA)
                    val dateB = JsonValueUtils.parseEpochMillis(textB)
                    if (dateA != null && dateB != null) {
                        dateA.compareTo(dateB)
                    } else {
                        naturalCompare(textA, textB)
                    }
                }
            }
        }

        return if (direction == SortDirection.ASCENDING) rawComparison else -rawComparison
    }

    private fun compareNumericOrFallback(
        a: JsonElement?,
        b: JsonElement?,
        textA: String,
        textB: String
    ): Int {
        val numA: BigDecimal? = a?.asBigDecimal() ?: JsonValueUtils.parseNumeric(textA)
        val numB: BigDecimal? = b?.asBigDecimal() ?: JsonValueUtils.parseNumeric(textB)
        return when {
            numA != null && numB != null -> numA.compareTo(numB)
            numA != null -> -1
            numB != null -> 1
            else -> naturalCompare(textA, textB)
        }
    }

    private fun compareDatesOrFallback(textA: String, textB: String): Int {
        val dateA = JsonValueUtils.parseEpochMillis(textA)
        val dateB = JsonValueUtils.parseEpochMillis(textB)
        return when {
            dateA != null && dateB != null -> dateA.compareTo(dateB)
            dateA != null -> -1
            dateB != null -> 1
            else -> naturalCompare(textA, textB)
        }
    }

    fun naturalCompare(a: String, b: String): Int {
        var i = 0
        var j = 0
        val lenA = a.length
        val lenB = b.length

        while (i < lenA && j < lenB) {
            val charA = a[i]
            val charB = b[j]

            if (charA.isDigit() && charB.isDigit()) {
                val startA = i
                while (i < lenA && a[i].isDigit()) i++
                val startB = j
                while (j < lenB && b[j].isDigit()) j++

                val numStrA = a.substring(startA, i).trimStart('0')
                val numStrB = b.substring(startB, j).trimStart('0')

                if (numStrA.length != numStrB.length) {
                    return numStrA.length.compareTo(numStrB.length)
                }
                val numCmp = numStrA.compareTo(numStrB)
                if (numCmp != 0) return numCmp
                // Tie-break equal numeric value by leading zero length so sort is deterministic
                val rawLenCmp = (i - startA).compareTo(j - startB)
                if (rawLenCmp != 0) return rawLenCmp
            } else {
                val lowerA = charA.lowercaseChar()
                val lowerB = charB.lowercaseChar()
                if (lowerA != lowerB) return lowerA.compareTo(lowerB)
                i++
                j++
            }
        }
        return (lenA - i).compareTo(lenB - j)
    }

    fun computeFacetCounts(
        records: List<JsonRecord>,
        fieldPath: String,
        caseInsensitive: Boolean = true,
        hideEmptyRecords: Boolean = true,
        autoClubObvious: Boolean = true,
        customClubRules: List<CustomClubRule> = emptyList()
    ): List<Pair<String, Int>> {
        if (caseInsensitive) {
            return FieldValueNormalizer
                .buildClusterIndex(
                    records = records,
                    fieldPath = fieldPath,
                    hideEmptyRecords = hideEmptyRecords,
                    autoClubObvious = autoClubObvious,
                    customRules = customClubRules
                )
                .clusters
                .map { it.displayLabel to it.totalCount }
                .sortedWith(
                    compareBy<Pair<String, Int>> { it.first == "(Empty)" }
                        .thenByDescending { it.second }
                        .thenBy { it.first.lowercase(Locale.ROOT) }
                )
        }

        val counts = LinkedHashMap<String, Int>()
        val labels = HashMap<String, String>()

        for (record in records) {
            if (hideEmptyRecords && record.isEmptySkeleton) continue
            val raw = record.flatValues[fieldPath].asDisplayString()?.trim()?.takeIf { it.isNotEmpty() } ?: "(Empty)"
            if (!labels.containsKey(raw)) labels[raw] = raw
            counts[raw] = (counts[raw] ?: 0) + 1
        }

        return counts.entries
            .map { (key, count) -> (labels[key] ?: key) to count }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase(Locale.ROOT) })
    }
}
