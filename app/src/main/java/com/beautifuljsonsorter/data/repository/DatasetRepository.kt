package com.beautifuljsonsorter.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.beautifuljsonsorter.data.model.DatasetSummary
import com.beautifuljsonsorter.data.model.ParsedDataset
import com.beautifuljsonsorter.domain.json.JsonDatasetParser
import com.beautifuljsonsorter.network.PrivateImageNetworkClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

class DatasetRepository(
    private val context: Context,
    private val parser: JsonDatasetParser,
    private val networkClient: PrivateImageNetworkClient
) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val datasetsDir: File by lazy {
        File(context.filesDir, "datasets").apply { mkdirs() }
    }

    private val indexFile: File by lazy {
        File(context.filesDir, "datasets_index.json")
    }

    private val _summaries = MutableStateFlow<List<DatasetSummary>>(emptyList())
    val summaries: StateFlow<List<DatasetSummary>> = _summaries.asStateFlow()

    suspend fun refreshIndex(): List<DatasetSummary> = withContext(Dispatchers.IO) {
        val loaded = readIndexFromDisk()
        _summaries.value = loaded
        loaded
    }

    suspend fun importFromUri(uri: Uri): Result<ParsedDataset> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = resolveFileName(uri) ?: "uploaded_${System.currentTimeMillis()}.json"
            val rawText = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Could not read the selected file.")
            saveAndParse(rawText = rawText, fileName = fileName)
        }
    }

    suspend fun importFromText(rawText: String, fileName: String): Result<ParsedDataset> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = fileName.trim().ifEmpty { "pasted_${System.currentTimeMillis()}.json" }
            saveAndParse(rawText = rawText, fileName = safeName)
        }
    }

    suspend fun importFromUrl(url: String, usePrivateAuth: Boolean): Result<ParsedDataset> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            require(trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                "URL must start with http:// or https://"
            }
            val text = networkClient.fetchTextFromUrl(trimmed, usePrivateAuth).getOrThrow()
            val guessedName = trimmed.toUri().lastPathSegment?.takeIf { it.isNotBlank() } ?: "remote_data.json"
            saveAndParse(rawText = text, fileName = guessedName)
        }
    }

    suspend fun importFromAsset(assetPath: String, displayName: String): Result<ParsedDataset> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = context.assets.open(assetPath).use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
            saveAndParse(rawText = rawText, fileName = displayName)
        }
    }

    suspend fun loadDataset(summary: DatasetSummary): Result<ParsedDataset> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(datasetsDir, "${summary.id}.json")
            require(file.exists()) { "Dataset file missing on device." }
            val rawText = file.readText(Charsets.UTF_8)
            parser.parse(
                rawText = rawText,
                fileName = summary.fileName,
                datasetId = summary.id,
                importedAtEpochMs = summary.importedAtEpochMs,
                sizeBytes = summary.sizeBytes
            )
        }
    }

    suspend fun deleteDataset(datasetId: String) = withContext(Dispatchers.IO) {
        val file = File(datasetsDir, "$datasetId.json")
        if (file.exists()) file.delete()
        val updated = readIndexFromDisk().filterNot { it.id == datasetId }
        writeIndexToDisk(updated)
        _summaries.value = updated
    }

    private fun saveAndParse(rawText: String, fileName: String): ParsedDataset {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val bytes = rawText.toByteArray(Charsets.UTF_8)
        val parsed = parser.parse(
            rawText = rawText,
            fileName = fileName,
            datasetId = id,
            importedAtEpochMs = now,
            sizeBytes = bytes.size.toLong()
        )

        File(datasetsDir, "$id.json").writeBytes(bytes)
        val summary = DatasetSummary(
            id = parsed.id,
            fileName = parsed.fileName,
            importedAtEpochMs = parsed.importedAtEpochMs,
            sizeBytes = parsed.sizeBytes,
            shape = parsed.shape,
            recordCount = parsed.records.size,
            emptyRecordCount = parsed.emptyRecordCount,
            fieldCount = parsed.fields.size,
            schemaFingerprint = parsed.schemaFingerprint
        )

        val current = readIndexFromDisk().filterNot { it.id == summary.id }
        val updated = listOf(summary) + current
        writeIndexToDisk(updated)
        _summaries.value = updated
        return parsed
    }

    private fun readIndexFromDisk(): List<DatasetSummary> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val text = indexFile.readText(Charsets.UTF_8)
            json.decodeFromString(ListSerializer(DatasetSummary.serializer()), text)
                .filter { File(datasetsDir, "${it.id}.json").exists() }
        }.getOrDefault(emptyList())
    }

    private fun writeIndexToDisk(list: List<DatasetSummary>) {
        val serialized = json.encodeToString(ListSerializer(DatasetSummary.serializer()), list)
        indexFile.writeText(serialized, Charsets.UTF_8)
    }

    private fun resolveFileName(uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        return cursor.getString(idx)
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }
}
