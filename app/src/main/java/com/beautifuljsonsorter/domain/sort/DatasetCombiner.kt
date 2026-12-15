package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.ParsedDataset
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import com.beautifuljsonsorter.domain.json.JsonValueUtils.isNullOrBlankElement
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class MergeJoinMode(val label: String, val description: String) {
    MATCHED_ONLY(
        label = "Matched Only",
        description = "Only include records whose selected primary keys match in both datasets"
    ),
    LEFT_ENRICH(
        label = "All Primary + Matches",
        description = "Keep every Dataset A record and merge Dataset B fields where keys match"
    ),
    FULL_OUTER(
        label = "All Combined",
        description = "Keep all records from both datasets, merging wherever primary keys match"
    )
}

enum class MultiMatchStrategy(val label: String, val description: String) {
    EXPAND_PAIRS(
        label = "Keep All Matches",
        description = "One merged entry per matching pair (ideal for multiple semesters per student)"
    ),
    ONE_PER_KEY(
        label = "One Row Per Key",
        description = "Fold multiple matches into a single consolidated row per primary key"
    )
}

data class MergeConfig(
    val primaryKeyField: String,
    val secondaryKeyField: String,
    val secondaryConflictPrefix: String = "b",
    val joinMode: MergeJoinMode = MergeJoinMode.MATCHED_ONLY,
    val multiMatchStrategy: MultiMatchStrategy = MultiMatchStrategy.EXPAND_PAIRS,
    val ignoreCaseAndSpaces: Boolean = true,
    val normalizeLeadingZerosNumeric: Boolean = false
)

data class MergePreviewStats(
    val primaryMatchedRecords: Int,
    val secondaryMatchedRecords: Int,
    val distinctMatchingKeys: Int,
    val estimatedOutputCount: Int
)

data class MergeResult(
    val mergedJson: String,
    val outputRecordCount: Int,
    val matchedKeyCount: Int
)

object DatasetCombiner {

    private val compactJson = Json {
        prettyPrint = false
        encodeDefaults = true
    }
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val PREFIX_SANITIZE_REGEX = Regex("[^a-z0-9]+")

    fun canonicalJoinKey(
        record: JsonRecord,
        fieldPath: String,
        ignoreCaseAndSpaces: Boolean,
        normalizeLeadingZerosNumeric: Boolean
    ): String? {
        val raw = if (fieldPath == "_key") {
            record.recordKey?.trim()
        } else {
            record.flatValues[fieldPath]?.asRawString()?.trim()
        }
        if (raw.isNullOrEmpty() || raw.equals("null", ignoreCase = true)) {
            return null
        }

        var normalized = if (ignoreCaseAndSpaces) {
            raw.replace(MULTI_SPACE_REGEX, " ").lowercase()
        } else {
            raw
        }

        if (normalizeLeadingZerosNumeric && normalized.all { it.isDigit() }) {
            normalized = normalized.trimStart('0').ifEmpty { "0" }
        }
        return normalized
    }

    fun suggestPrimaryKeyPair(
        primary: ParsedDataset,
        secondary: ParsedDataset
    ): Pair<String?, String?> {
        val pKey = pickBestIdField(primary)
        val sKey = pickBestIdField(secondary, preferredPartner = pKey)
        return pKey to sKey
    }

    private fun pickBestIdField(
        dataset: ParsedDataset,
        preferredPartner: String? = null
    ): String? {
        val candidates = dataset.fields.filter { !it.isNested }
        if (candidates.isEmpty()) return null

        val priorityTerms = listOf(
            "student_id", "id_no", "roll_no", "lblrollno", "roll",
            "_key", "changing_no", "admission", "uid", "id"
        )

        return candidates.maxByOrNull { field ->
            val pathLower = field.path.lowercase()
            val leafLower = field.path.substringAfterLast('.').lowercase()
            val partnerBonus = if (preferredPartner != null &&
                preferredPartner.substringAfterLast('.').equals(leafLower, ignoreCase = true)
            ) 50.0 else 0.0

            val nameScore = when {
                priorityTerms.any { leafLower == it } -> 40.0
                priorityTerms.any { pathLower.contains(it) } -> 25.0
                else -> 0.0
            }
            val uniqueRatio = if (field.nonNullCount > 0) {
                field.uniqueCount.toDouble() / field.nonNullCount.toDouble()
            } else 0.0
            val coverage = field.coverageFraction.toDouble()

            partnerBonus + nameScore + (uniqueRatio * 20.0) + (coverage * 10.0)
        }?.path
    }

    fun preview(
        primary: ParsedDataset,
        secondary: ParsedDataset,
        config: MergeConfig
    ): MergePreviewStats {
        if (config.primaryKeyField.isBlank() || config.secondaryKeyField.isBlank()) {
            return MergePreviewStats(0, 0, 0, 0)
        }

        val secondaryByKey = LinkedHashMap<String, Int>()
        for (rec in secondary.records) {
            val k = canonicalJoinKey(
                record = rec,
                fieldPath = config.secondaryKeyField,
                ignoreCaseAndSpaces = config.ignoreCaseAndSpaces,
                normalizeLeadingZerosNumeric = config.normalizeLeadingZerosNumeric
            ) ?: continue
            secondaryByKey[k] = (secondaryByKey[k] ?: 0) + 1
        }

        val matchedKeys = HashSet<String>()
        var primaryMatchedRows = 0
        var matchedPairsOutput = 0
        var unmatchedPrimaryRows = 0

        val seenPrimaryOnePerKey = if (config.multiMatchStrategy == MultiMatchStrategy.ONE_PER_KEY) {
            HashSet<String>()
        } else null

        for (rec in primary.records) {
            val k = canonicalJoinKey(
                record = rec,
                fieldPath = config.primaryKeyField,
                ignoreCaseAndSpaces = config.ignoreCaseAndSpaces,
                normalizeLeadingZerosNumeric = config.normalizeLeadingZerosNumeric
            )
            val secMatchCount = if (k != null) secondaryByKey[k] ?: 0 else 0
            if (k != null && secMatchCount > 0) {
                matchedKeys.add(k)
                primaryMatchedRows += 1
                if (seenPrimaryOnePerKey == null) {
                    matchedPairsOutput += secMatchCount
                } else if (seenPrimaryOnePerKey.add(k)) {
                    matchedPairsOutput += 1
                }
            } else {
                unmatchedPrimaryRows += 1
            }
        }

        val secondaryMatchedRows = matchedKeys.sumOf { secondaryByKey[it] ?: 0 }
        val unmatchedSecondaryRows = secondary.records.size - secondaryMatchedRows

        val outputCount = when (config.joinMode) {
            MergeJoinMode.MATCHED_ONLY -> matchedPairsOutput
            MergeJoinMode.LEFT_ENRICH -> matchedPairsOutput + unmatchedPrimaryRows
            MergeJoinMode.FULL_OUTER -> matchedPairsOutput + unmatchedPrimaryRows + unmatchedSecondaryRows
        }

        return MergePreviewStats(
            primaryMatchedRecords = primaryMatchedRows,
            secondaryMatchedRecords = secondaryMatchedRows,
            distinctMatchingKeys = matchedKeys.size,
            estimatedOutputCount = outputCount
        )
    }

    fun merge(
        primary: ParsedDataset,
        secondary: ParsedDataset,
        config: MergeConfig
    ): MergeResult {
        val cleanPrefix = sanitizePrefix(config.secondaryConflictPrefix)

        val secondaryGroups = LinkedHashMap<String, MutableList<JsonRecord>>()
        val secondaryUnkeyed = mutableListOf<JsonRecord>()
        for (rec in secondary.records) {
            val k = canonicalJoinKey(
                record = rec,
                fieldPath = config.secondaryKeyField,
                ignoreCaseAndSpaces = config.ignoreCaseAndSpaces,
                normalizeLeadingZerosNumeric = config.normalizeLeadingZerosNumeric
            )
            if (k == null) {
                secondaryUnkeyed.add(rec)
            } else {
                secondaryGroups.getOrPut(k) { mutableListOf() }.add(rec)
            }
        }

        val matchedKeys = HashSet<String>()
        val outputObjects = ArrayList<JsonObject>(primary.records.size)

        if (config.multiMatchStrategy == MultiMatchStrategy.ONE_PER_KEY) {
            val primaryByKey = LinkedHashMap<String, MutableList<JsonRecord>>()
            val primaryUnkeyed = mutableListOf<JsonRecord>()
            for (rec in primary.records) {
                val k = canonicalJoinKey(
                    record = rec,
                    fieldPath = config.primaryKeyField,
                    ignoreCaseAndSpaces = config.ignoreCaseAndSpaces,
                    normalizeLeadingZerosNumeric = config.normalizeLeadingZerosNumeric
                )
                if (k == null) {
                    primaryUnkeyed.add(rec)
                } else {
                    primaryByKey.getOrPut(k) { mutableListOf() }.add(rec)
                }
            }

            for ((key, pList) in primaryByKey) {
                val baseObj = foldSameKeyObjects(pList, includeSyntheticKey = config.primaryKeyField == "_key", conflictPrefix = "extra")
                val sList = secondaryGroups[key]
                if (!sList.isNullOrEmpty()) {
                    matchedKeys.add(key)
                    var combined = baseObj
                    sList.forEachIndexed { idx, sRec ->
                        val stepPrefix = if (idx == 0) cleanPrefix else "${cleanPrefix}_${idx + 1}"
                        combined = mergeRecordObjects(
                            base = combined,
                            addition = ensureSyntheticKey(sRec, config.secondaryKeyField),
                            conflictPrefix = stepPrefix
                        )
                    }
                    outputObjects.add(combined)
                } else if (config.joinMode != MergeJoinMode.MATCHED_ONLY) {
                    outputObjects.add(baseObj)
                }
            }

            if (config.joinMode != MergeJoinMode.MATCHED_ONLY) {
                for (pRec in primaryUnkeyed) {
                    outputObjects.add(ensureSyntheticKey(pRec, config.primaryKeyField))
                }
            }

            if (config.joinMode == MergeJoinMode.FULL_OUTER) {
                for ((key, sList) in secondaryGroups) {
                    if (key !in matchedKeys) {
                        outputObjects.add(
                            foldSameKeyObjects(
                                records = sList,
                                includeSyntheticKey = config.secondaryKeyField == "_key",
                                conflictPrefix = cleanPrefix
                            )
                        )
                    }
                }
                for (sRec in secondaryUnkeyed) {
                    outputObjects.add(ensureSyntheticKey(sRec, config.secondaryKeyField))
                }
            }
        } else {
            for (pRec in primary.records) {
                val key = canonicalJoinKey(
                    record = pRec,
                    fieldPath = config.primaryKeyField,
                    ignoreCaseAndSpaces = config.ignoreCaseAndSpaces,
                    normalizeLeadingZerosNumeric = config.normalizeLeadingZerosNumeric
                )
                val pObj = ensureSyntheticKey(pRec, config.primaryKeyField)
                val matches = if (key != null) secondaryGroups[key] else null
                if (!matches.isNullOrEmpty()) {
                    matchedKeys.add(key!!)
                    for (sRec in matches) {
                        val sObj = ensureSyntheticKey(sRec, config.secondaryKeyField)
                        outputObjects.add(mergeRecordObjects(base = pObj, addition = sObj, conflictPrefix = cleanPrefix))
                    }
                } else if (config.joinMode != MergeJoinMode.MATCHED_ONLY) {
                    outputObjects.add(pObj)
                }
            }

            if (config.joinMode == MergeJoinMode.FULL_OUTER) {
                for ((key, sList) in secondaryGroups) {
                    if (key !in matchedKeys) {
                        for (sRec in sList) {
                            outputObjects.add(ensureSyntheticKey(sRec, config.secondaryKeyField))
                        }
                    }
                }
                for (sRec in secondaryUnkeyed) {
                    outputObjects.add(ensureSyntheticKey(sRec, config.secondaryKeyField))
                }
            }
        }

        val jsonText = compactJson.encodeToString(JsonArray.serializer(), JsonArray(outputObjects))
        return MergeResult(
            mergedJson = jsonText,
            outputRecordCount = outputObjects.size,
            matchedKeyCount = matchedKeys.size
        )
    }

    private fun foldSameKeyObjects(
        records: List<JsonRecord>,
        includeSyntheticKey: Boolean,
        conflictPrefix: String
    ): JsonObject {
        var acc = ensureSyntheticKey(records.first(), if (includeSyntheticKey) "_key" else "")
        for (i in 1 until records.size) {
            val suffix = if (i == 1) conflictPrefix else "${conflictPrefix}_${i + 1}"
            acc = mergeRecordObjects(
                base = acc,
                addition = ensureSyntheticKey(records[i], if (includeSyntheticKey) "_key" else ""),
                conflictPrefix = suffix
            )
        }
        return acc
    }

    private fun ensureSyntheticKey(record: JsonRecord, keyField: String): JsonObject {
        val raw = record.rawObject
        if (keyField != "_key" || record.recordKey.isNullOrBlank()) return raw
        if (raw.containsKey("key") || raw.containsKey("id") || raw.containsKey("record_key")) return raw
        val updated = LinkedHashMap<String, JsonElement>(raw.size + 1)
        updated["record_key"] = JsonPrimitive(record.recordKey)
        updated.putAll(raw)
        return JsonObject(updated)
    }

    private fun mergeRecordObjects(
        base: JsonObject,
        addition: JsonObject,
        conflictPrefix: String
    ): JsonObject {
        val merged = LinkedHashMap<String, JsonElement>(base.size + addition.size)
        merged.putAll(base)

        for ((k, v) in addition) {
            val existing = merged[k]
            when {
                existing == null -> {
                    merged[k] = v
                }
                existing.isBlankOrNullLiteral() && !v.isBlankOrNullLiteral() -> {
                    merged[k] = v
                }
                v.isBlankOrNullLiteral() -> {
                    // Preserve existing non-blank value instead of clobbering with null/empty
                }
                existing is JsonObject && v is JsonObject -> {
                    merged[k] = mergeRecordObjects(existing, v, conflictPrefix)
                }
                sameComparableValue(existing, v) -> {
                    // Already identical across both datasets; avoid duplicate column
                }
                else -> {
                    var targetKey = "${conflictPrefix}_$k"
                    var suffix = 2
                    while (targetKey in merged) {
                        targetKey = "${conflictPrefix}_${suffix}_$k"
                        suffix += 1
                    }
                    merged[targetKey] = v
                }
            }
        }
        return JsonObject(merged)
    }

    private fun JsonElement?.isBlankOrNullLiteral(): Boolean {
        if (this.isNullOrBlankElement()) return true
        if (this is JsonPrimitive && isString) {
            return content.trim().equals("null", ignoreCase = true)
        }
        return false
    }

    private fun sameComparableValue(a: JsonElement, b: JsonElement): Boolean {
        if (a == b) return true
        if (a is JsonPrimitive && b is JsonPrimitive) {
            return a.content.trim().equals(b.content.trim(), ignoreCase = true)
        }
        return false
    }

    private fun sanitizePrefix(raw: String): String {
        val cleaned = raw.trim()
            .substringBeforeLast('.')
            .lowercase()
            .replace(PREFIX_SANITIZE_REGEX, "_")
            .trim('_')
            .take(16)
        return cleaned.ifEmpty { "b" }
    }

    fun defaultMergedFileName(primaryFileName: String, secondaryFileName: String): String {
        val a = primaryFileName.substringBeforeLast('.').take(24)
        val b = secondaryFileName.substringBeforeLast('.').take(24)
        return "${a}_merged_${b}.json"
    }
}
