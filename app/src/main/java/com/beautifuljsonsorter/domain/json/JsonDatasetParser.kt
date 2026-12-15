package com.beautifuljsonsorter.domain.json

import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.DatasetShape
import com.beautifuljsonsorter.data.model.FieldSchema
import com.beautifuljsonsorter.data.model.FieldType
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.ParsedDataset
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asBigDecimal
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import com.beautifuljsonsorter.domain.json.JsonValueUtils.isNullOrBlankElement
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

class JsonDatasetParser {

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
        allowTrailingComma = true
    }

    fun parse(
        rawText: String,
        fileName: String,
        datasetId: String = UUID.randomUUID().toString(),
        importedAtEpochMs: Long = System.currentTimeMillis(),
        sizeBytes: Long = rawText.toByteArray(Charsets.UTF_8).size.toLong()
    ): ParsedDataset {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        require(cleaned.isNotEmpty()) { "The uploaded JSON file is empty." }

        val parsedResult = tryParseStandardJson(cleaned)
            ?: tryParseNdjson(cleaned)
            ?: throw IllegalArgumentException("Could not parse file as JSON array, keyed object map, wrapped object, or JSON Lines.")

        val records = parsedResult.records
        val fields = inferFieldSchemas(records)
        val defaultRoles = inferDefaultRoles(fields, parsedResult.shape)
        val emptyCount = records.count { it.isEmptySkeleton }
        val fingerprint = computeSchemaFingerprint(fields)

        return ParsedDataset(
            id = datasetId,
            fileName = fileName,
            importedAtEpochMs = importedAtEpochMs,
            sizeBytes = sizeBytes,
            shape = parsedResult.shape,
            wrappedRootKey = parsedResult.wrappedRootKey,
            records = records,
            fields = fields,
            defaultRoles = defaultRoles,
            emptyRecordCount = emptyCount,
            schemaFingerprint = fingerprint
        )
    }

    private data class ExtractedCollection(
        val shape: DatasetShape,
        val wrappedRootKey: String?,
        val records: List<JsonRecord>
    )

    private fun tryParseStandardJson(text: String): ExtractedCollection? {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return null
        return when (root) {
            is JsonArray -> extractFromArray(root, DatasetShape.ARRAY_OF_OBJECTS, null)
            is JsonObject -> extractFromObject(root)
            is JsonPrimitive -> ExtractedCollection(
                shape = DatasetShape.PRIMITIVES_LIST,
                wrappedRootKey = null,
                records = listOf(
                    buildRecord(
                        index = 0,
                        recordKey = null,
                        obj = JsonObject(mapOf("value" to root))
                    )
                )
            )
        }
    }

    private fun tryParseNdjson(text: String): ExtractedCollection? {
        val lines = text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) return null

        val items = mutableListOf<JsonRecord>()
        lines.forEachIndexed { index, line ->
            val elem = runCatching { json.parseToJsonElement(line) }.getOrNull() ?: return null
            val obj = when (elem) {
                is JsonObject -> elem
                else -> JsonObject(mapOf("value" to elem))
            }
            items += buildRecord(index = index, recordKey = null, obj = obj)
        }
        return ExtractedCollection(
            shape = DatasetShape.NDJSON,
            wrappedRootKey = null,
            records = items
        )
    }

    private fun extractFromArray(
        array: JsonArray,
        shape: DatasetShape,
        wrappedRootKey: String?
    ): ExtractedCollection {
        val objectCount = array.count { it is JsonObject }
        val effectiveShape = if (shape == DatasetShape.ARRAY_OF_OBJECTS && objectCount == 0 && array.isNotEmpty()) {
            DatasetShape.PRIMITIVES_LIST
        } else {
            shape
        }
        val records = array.mapIndexed { index, element ->
            val obj = when (element) {
                is JsonObject -> element
                else -> JsonObject(mapOf("value" to element))
            }
            buildRecord(index = index, recordKey = null, obj = obj)
        }
        return ExtractedCollection(effectiveShape, wrappedRootKey, records)
    }

    private fun extractFromObject(root: JsonObject): ExtractedCollection {
        if (root.isEmpty()) {
            return ExtractedCollection(DatasetShape.SINGLE_OBJECT, null, emptyList())
        }

        // 1. Check if top-level is a keyed map of record objects (e.g. students.json)
        val entries = root.entries.toList()
        val objectEntries = entries.filter { it.value is JsonObject }
        val arrayEntries = entries.filter { it.value is JsonArray }
        val scalarEntries = entries.filter { it.value is JsonPrimitive || it.value is JsonNull }

        // If >= 2 entries are JsonObjects and there are no scalar metadata fields alongside a dominant JsonArray,
        // treat top-level as Keyed Object Map when most entries are objects.
        val arrayOfObjectsCandidates = arrayEntries
            .map { it.key to (it.value as JsonArray) }
            .filter { (_, arr) -> arr.any { it is JsonObject } || arr.size > 1 }
            .sortedByDescending { (_, arr) -> arr.size }

        if (objectEntries.size >= 2 &&
            arrayOfObjectsCandidates.isEmpty() &&
            objectEntries.size.toDouble() / entries.size >= 0.6
        ) {
            val records = entries.mapIndexed { index, (key, value) ->
                val obj = (value as? JsonObject) ?: JsonObject(mapOf("value" to value))
                buildRecord(index = index, recordKey = key, obj = obj)
            }
            return ExtractedCollection(DatasetShape.KEYED_OBJECT_MAP, null, records)
        }

        // 2. Check wrapped collection with an array (e.g. {"data": [...], "meta": {...}})
        if (arrayOfObjectsCandidates.isNotEmpty()) {
            val (bestKey, bestArray) = arrayOfObjectsCandidates.first()
            return extractFromArray(bestArray, DatasetShape.WRAPPED_COLLECTION, bestKey)
        }

        // 3. Check wrapped keyed map inside a single wrapper object (e.g. {"students": {"101": {...}, "102": {...}}})
        val nestedKeyedMapCandidate = objectEntries.firstOrNull { (_, nested) ->
            val nestedObj = nested as JsonObject
            nestedObj.size >= 2 && nestedObj.values.count { it is JsonObject } >= (nestedObj.size * 0.6)
        }
        if (nestedKeyedMapCandidate != null && (scalarEntries.isNotEmpty() || objectEntries.size == 1)) {
            val innerObj = nestedKeyedMapCandidate.value as JsonObject
            val records = innerObj.entries.mapIndexed { index, (key, value) ->
                val obj = (value as? JsonObject) ?: JsonObject(mapOf("value" to value))
                buildRecord(index = index, recordKey = key, obj = obj)
            }
            return ExtractedCollection(DatasetShape.WRAPPED_COLLECTION, nestedKeyedMapCandidate.key, records)
        }

        // 4. Fallback: if all entries are objects (even size 1), or single flat object
        if (objectEntries.size == 1 && entries.size == 1) {
            val (key, value) = objectEntries.first()
            val obj = value as JsonObject
            return ExtractedCollection(
                shape = DatasetShape.KEYED_OBJECT_MAP,
                wrappedRootKey = null,
                records = listOf(buildRecord(index = 0, recordKey = key, obj = obj))
            )
        }

        return ExtractedCollection(
            shape = DatasetShape.SINGLE_OBJECT,
            wrappedRootKey = null,
            records = listOf(buildRecord(index = 0, recordKey = null, obj = root))
        )
    }

    private fun buildRecord(index: Int, recordKey: String?, obj: JsonObject): JsonRecord {
        val flat = LinkedHashMap<String, JsonElement>()
        if (recordKey != null) {
            flat["_key"] = JsonPrimitive(recordKey)
        }
        flattenJsonObject(prefix = "", obj = obj, output = flat, maxDepth = 4)

        val isEmpty = detectEmptySkeleton(obj)
        val internalId = recordKey?.let { "k_${index}_$it" } ?: "idx_$index"

        return JsonRecord(
            internalId = internalId,
            originalIndex = index,
            recordKey = recordKey,
            rawObject = obj,
            flatValues = flat,
            isEmptySkeleton = isEmpty
        )
    }

    private fun flattenJsonObject(
        prefix: String,
        obj: JsonObject,
        output: MutableMap<String, JsonElement>,
        maxDepth: Int
    ) {
        for ((key, value) in obj) {
            val fullPath = if (prefix.isEmpty()) key else "$prefix.$key"
            output[fullPath] = value
            if (value is JsonObject && maxDepth > 1) {
                flattenJsonObject(fullPath, value, output, maxDepth - 1)
            }
        }
    }

    private fun detectEmptySkeleton(obj: JsonObject): Boolean {
        if (obj.isEmpty()) return true
        val entries = obj.entries
        var nonNullCount = 0
        var substantiveCount = 0

        for ((key, value) in entries) {
            if (value.isNullOrBlankElement()) continue
            nonNullCount++

            val keyLower = key.lowercase(Locale.ROOT)
            val isRowCounter = keyLower == "lblreceiptno" || keyLower == "row" || keyLower == "index"
            when (value) {
                is JsonPrimitive -> {
                    val text = value.content.trim()
                    val isZeroFinal = (keyLower.contains("final") || keyLower.contains("total") || keyLower.contains("amount")) &&
                        (text == "0" || text == "0.0" || text == "0.00")
                    if (!isRowCounter && !isZeroFinal) {
                        substantiveCount++
                    }
                }
                is JsonObject -> {
                    // e.g. {"Particulars": "Amount ₹"} header-only nested object
                    val hasNumericOrMulti = value.size > 1 || value.values.any { it.asBigDecimal() != null }
                    if (hasNumericOrMulti) {
                        substantiveCount++
                    }
                }
                is JsonArray -> {
                    if (value.isNotEmpty()) substantiveCount++
                }
                is JsonNull -> Unit
            }
        }

        if (nonNullCount == 0) return true
        if (entries.size >= 5 && substantiveCount == 0) return true
        return false
    }

    private class FieldAccumulator(val path: String) {
        var nonNullCount = 0
        var objCount = 0
        var arrCount = 0
        val uniqueDisplay = HashSet<String>()
        val samples = mutableListOf<String>()
        val primitiveSamples = mutableListOf<JsonPrimitive>()

        fun add(elem: JsonElement) {
            nonNullCount++
            when (elem) {
                is JsonObject -> objCount++
                is JsonArray -> arrCount++
                is JsonPrimitive -> {
                    if (primitiveSamples.size < 150) {
                        primitiveSamples += elem
                    }
                }
            }
            val disp = elem.asDisplayString()
            if (disp != null) {
                uniqueDisplay += disp
                if (samples.size < 4 && disp !in samples) {
                    samples += disp
                }
            }
        }
    }

    private fun inferFieldSchemas(records: List<JsonRecord>): List<FieldSchema> {
        if (records.isEmpty()) return emptyList()
        val total = records.size
        val accumulators = LinkedHashMap<String, FieldAccumulator>()

        for (record in records) {
            for ((path, elem) in record.flatValues) {
                val acc = accumulators.getOrPut(path) { FieldAccumulator(path) }
                if (!elem.isNullOrBlankElement()) {
                    acc.add(elem)
                }
            }
        }

        return accumulators.values.map { acc ->
            val inferredType = inferFieldType(acc)
            FieldSchema(
                path = acc.path,
                displayName = JsonValueUtils.prettifyFieldName(acc.path),
                inferredType = inferredType,
                nonNullCount = acc.nonNullCount,
                totalCount = total,
                uniqueCount = acc.uniqueDisplay.size,
                isNested = acc.path.contains('.'),
                isSyntheticKey = acc.path == "_key",
                sampleValues = acc.samples
            )
        }
    }

    private fun inferFieldType(acc: FieldAccumulator): FieldType {
        val path = acc.path
        if (acc.nonNullCount == 0) {
            val lower = path.lowercase(Locale.ROOT)
            return when {
                lower.contains("image") || lower.contains("photo") || lower.contains("avatar") -> FieldType.IMAGE_URL
                lower.contains("email") -> FieldType.EMAIL
                lower.contains("date") || lower.contains("time") -> FieldType.DATE_TIME
                lower.contains("phone") || lower.contains("mobile") -> FieldType.PHONE
                lower.contains("url") || lower.contains("link") -> FieldType.WEB_URL
                else -> FieldType.TEXT
            }
        }

        if (acc.objCount >= acc.nonNullCount * 0.6) return FieldType.NESTED_OBJECT
        if (acc.arrCount >= acc.nonNullCount * 0.6) return FieldType.NESTED_ARRAY

        val sample = acc.primitiveSamples
        if (sample.isEmpty()) return FieldType.TEXT

        val boolCount = sample.count { !it.isString && (it.content == "true" || it.content == "false") }
        if (boolCount >= sample.size * 0.8) return FieldType.BOOLEAN

        val imageCount = sample.count { JsonValueUtils.isImageUrl(path, it.content) }
        if (imageCount >= sample.size * 0.5) return FieldType.IMAGE_URL

        val emailCount = sample.count { JsonValueUtils.isEmail(it.content) }
        if (emailCount >= sample.size * 0.6) return FieldType.EMAIL

        val urlCount = sample.count { JsonValueUtils.isWebUrl(it.content) }
        if (urlCount >= sample.size * 0.6) return FieldType.WEB_URL

        val dateCount = sample.count { JsonValueUtils.parseEpochMillis(it.content) != null }
        if (dateCount >= sample.size * 0.6) return FieldType.DATE_TIME

        val phoneCount = sample.count { JsonValueUtils.isLikelyPhone(path, it.content) }
        if (phoneCount >= sample.size * 0.6) return FieldType.PHONE

        val keyLower = path.lowercase(Locale.ROOT)
        val looksLikeIdentifier = keyLower == "_key" ||
            keyLower.endsWith("_id") ||
            keyLower == "id" ||
            keyLower == "id_no" ||
            keyLower == "receipt_no" ||
            keyLower == "batch"

        val numCount = sample.count { it.asBigDecimal() != null }
        if (!looksLikeIdentifier && numCount >= sample.size * 0.75) {
            return FieldType.NUMBER
        }
        // Even if identifier-like, if it's pure unquoted JSON numbers (like lblReceiptNo), still classify as NUMBER
        if (sample.all { !it.isString } && numCount == sample.size) {
            return FieldType.NUMBER
        }

        return FieldType.TEXT
    }

    private fun inferDefaultRoles(fields: List<FieldSchema>, shape: DatasetShape): CardRoleConfig {
        val topFields = fields.filter { !it.isNested }

        val titleField = pickFirstMatching(
            topFields,
            listOf("full_name", "student_name", "name", "title", "display_name", "user_name", "username")
        ) ?: topFields.firstOrNull {
            !it.isSyntheticKey && it.inferredType == FieldType.TEXT && it.nonNullCount > 0
        }?.path ?: topFields.firstOrNull()?.path

        val subtitleField = pickFirstMatching(
            topFields.filter { it.path != titleField },
            listOf("department", "programme", "program", "course", "role", "category", "college", "email", "subtitle")
        ) ?: topFields.firstOrNull {
            it.path != titleField && !it.isSyntheticKey && it.inferredType == FieldType.TEXT && it.nonNullCount > 0
        }?.path

        val badgeField = if (shape == DatasetShape.KEYED_OBJECT_MAP) {
            "_key"
        } else {
            pickFirstMatching(
                topFields,
                listOf("receipt_no", "id_no", "student_id", "id", "_key", "lblReceiptNo", "code")
            )
        }

        val highlightField = pickFirstMatching(
            topFields.filter { it.path != titleField && it.path != subtitleField },
            listOf("final_value", "total", "amount", "price", "score", "batch", "year_of_study", "hostel", "status")
        ) ?: topFields.firstOrNull {
            it.path != titleField && it.path != subtitleField && it.inferredType == FieldType.NUMBER
        }?.path

        val imageField = topFields.firstOrNull { it.inferredType == FieldType.IMAGE_URL }?.path
            ?: pickFirstMatching(
                topFields,
                listOf("image_url", "image", "photo_url", "photo", "avatar", "avatar_url", "picture", "thumbnail")
            )

        val excluded = setOfNotNull(titleField, subtitleField, badgeField, highlightField, imageField)
        val previewFields = topFields
            .filter {
                it.path !in excluded &&
                    it.inferredType != FieldType.NESTED_OBJECT &&
                    it.inferredType != FieldType.NESTED_ARRAY &&
                    it.nonNullCount > 0
            }
            .sortedByDescending { it.coverageFraction }
            .take(4)
            .map { it.path }

        return CardRoleConfig(
            titleField = titleField,
            subtitleField = subtitleField,
            badgeField = badgeField,
            highlightField = highlightField,
            imageField = imageField,
            previewFields = previewFields
        )
    }

    private fun pickFirstMatching(fields: List<FieldSchema>, priorityNames: List<String>): String? {
        for (candidate in priorityNames) {
            val exact = fields.firstOrNull { it.path.equals(candidate, ignoreCase = true) && it.nonNullCount > 0 }
            if (exact != null) return exact.path
        }
        for (candidate in priorityNames) {
            val partial = fields.firstOrNull {
                it.path.lowercase(Locale.ROOT).contains(candidate.lowercase(Locale.ROOT)) && it.nonNullCount > 0
            }
            if (partial != null) return partial.path
        }
        return null
    }

    private fun computeSchemaFingerprint(fields: List<FieldSchema>): String {
        val signature = fields
            .filter { !it.isNested }
            .joinToString("|") { "${it.path}:${it.inferredType.name}" }
        val digest = MessageDigest.getInstance("SHA-256").digest(signature.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
