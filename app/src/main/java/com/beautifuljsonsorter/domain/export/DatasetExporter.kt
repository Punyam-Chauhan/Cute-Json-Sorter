package com.beautifuljsonsorter.domain.export

import com.beautifuljsonsorter.data.model.DatasetShape
import com.beautifuljsonsorter.data.model.FieldSchema
import com.beautifuljsonsorter.data.model.FieldType
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

enum class ExportFormat(val label: String, val extension: String, val mimeType: String) {
    JSON_PRETTY("Formatted JSON", "json", "application/json"),
    JSON_COMPACT("Compact JSON", "json", "application/json"),
    NDJSON("JSON Lines (NDJSON)", "jsonl", "application/x-ndjson"),
    CSV("CSV Spreadsheet", "csv", "text/csv")
}

object DatasetExporter {

    private val prettyJson = Json { prettyPrint = true }
    private val compactJson = Json { prettyPrint = false }

    fun export(
        records: List<JsonRecord>,
        shape: DatasetShape,
        fields: List<FieldSchema>,
        format: ExportFormat
    ): String {
        return when (format) {
            ExportFormat.JSON_PRETTY -> exportJson(records, shape, pretty = true)
            ExportFormat.JSON_COMPACT -> exportJson(records, shape, pretty = false)
            ExportFormat.NDJSON -> records.joinToString("\n") { rec ->
                compactJson.encodeToString(JsonObject.serializer(), rec.rawObject)
            }
            ExportFormat.CSV -> exportCsv(records, fields)
        }
    }

    private fun exportJson(records: List<JsonRecord>, shape: DatasetShape, pretty: Boolean): String {
        val serializer = if (pretty) prettyJson else compactJson
        val useKeyedObject = (shape == DatasetShape.KEYED_OBJECT_MAP || shape == DatasetShape.WRAPPED_COLLECTION) &&
            records.isNotEmpty() &&
            records.all { it.recordKey != null }

        return if (useKeyedObject) {
            val map = LinkedHashMap<String, JsonObject>(records.size)
            for (record in records) {
                val baseKey = record.recordKey ?: record.internalId
                var uniqueKey = baseKey
                var suffix = 2
                while (map.containsKey(uniqueKey)) {
                    uniqueKey = "${baseKey}_$suffix"
                    suffix++
                }
                map[uniqueKey] = record.rawObject
            }
            val rootObj = JsonObject(map)
            serializer.encodeToString(JsonObject.serializer(), rootObj)
        } else {
            val array = JsonArray(records.map { it.rawObject })
            serializer.encodeToString(JsonArray.serializer(), array)
        }
    }

    private fun exportCsv(records: List<JsonRecord>, fields: List<FieldSchema>): String {
        val columns = fields.filter { it.inferredType != FieldType.NESTED_OBJECT && it.inferredType != FieldType.NESTED_ARRAY }
            .ifEmpty { fields }
        if (columns.isEmpty()) return ""

        val sb = StringBuilder()
        sb.append(columns.joinToString(",") { escapeCsv(it.path) }).append('\n')
        for (record in records) {
            sb.append(
                columns.joinToString(",") { field ->
                    val value = record.flatValues[field.path].asDisplayString() ?: ""
                    escapeCsv(value)
                }
            ).append('\n')
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
