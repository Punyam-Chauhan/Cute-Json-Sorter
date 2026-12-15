package com.beautifuljsonsorter.domain.image

import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.ImageSourceMode
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import java.net.URI
import java.util.Locale

data class ResolvedImageTarget(
    val url: String?,
    val cacheKey: String?,
    val blockReason: String? = null
)

object ImageUrlResolver {

    private val GITHUB_BLOB_REGEX = Regex(
        "^https?://github\\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val PLACEHOLDER_REGEX = Regex("\\{([A-Za-z0-9_.-]+)\\}")
    private val MULTI_SLASH_REGEX = Regex("/+")
    private val FALLBACK_IMAGE_KEYS = listOf("image_url", "image", "photo_url", "photo", "avatar", "avatar_url", "img")
    private val CANDIDATE_ID_KEYS = listOf("student_id", "id_no", "id", "user_id", "receipt_no")

    fun resolve(
        record: JsonRecord,
        roles: CardRoleConfig,
        config: PrivateImageServerConfig
    ): ResolvedImageTarget {
        if (!config.imagesEnabled) {
            return ResolvedImageTarget(
                url = null,
                cacheKey = null,
                blockReason = "Images disabled in Settings"
            )
        }
        if (record.isEmptySkeleton) {
            return ResolvedImageTarget(url = null, cacheKey = null, blockReason = null)
        }

        val rawImageValue = extractRawImageValue(record, roles)
        val normalizedDirectUrl = rawImageValue?.let { maybeRewriteGithub(it, config.rewriteGithubBlobToRaw) }
        val filename = extractFilename(rawImageValue)
        val recordId = extractRecordId(record, config.idFieldOverride)
        val ext = config.defaultExtension.trim().trimStart('.').ifEmpty { "jpeg" }

        val candidateUrl: String? = when (config.sourceMode) {
            ImageSourceMode.JSON_URL_DIRECT -> normalizedDirectUrl
            ImageSourceMode.BASE_URL_OVERRIDE -> buildBaseUrlTarget(config.baseUrl, filename, recordId, ext)
            ImageSourceMode.URL_TEMPLATE -> evaluateTemplate(
                template = config.urlTemplate,
                baseUrl = config.baseUrl,
                record = record,
                recordId = recordId,
                filename = filename,
                ext = ext
            )
            ImageSourceMode.AUTO_SMART -> {
                val base = config.baseUrl.trim()
                if (base.isNotEmpty()) {
                    buildBaseUrlTarget(base, filename, recordId, ext)
                } else {
                    normalizedDirectUrl
                }
            }
        }

        if (candidateUrl.isNullOrBlank()) {
            return ResolvedImageTarget(url = null, cacheKey = null, blockReason = null)
        }

        val finalUrl = candidateUrl.trim()
        if (finalUrl.startsWith("http://", ignoreCase = true) && !config.allowCleartextHttp) {
            return ResolvedImageTarget(
                url = null,
                cacheKey = null,
                blockReason = "HTTP cleartext blocked by Settings"
            )
        }

        return ResolvedImageTarget(
            url = finalUrl,
            cacheKey = "v${config.configVersion}:$finalUrl",
            blockReason = null
        )
    }

    fun resolveTestInput(
        testInput: String,
        config: PrivateImageServerConfig
    ): ResolvedImageTarget {
        val trimmed = testInput.trim()
        if (trimmed.isEmpty()) {
            return ResolvedImageTarget(null, null, "Enter an ID or image URL to test")
        }

        val isUrl = trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)
        val syntheticRecord = JsonRecord(
            internalId = "test",
            originalIndex = 0,
            recordKey = if (isUrl) null else trimmed,
            rawObject = kotlinx.serialization.json.JsonObject(
                buildMap {
                    if (isUrl) {
                        put("image_url", kotlinx.serialization.json.JsonPrimitive(trimmed))
                    } else {
                        put("id", kotlinx.serialization.json.JsonPrimitive(trimmed))
                    }
                }
            ),
            flatValues = buildMap {
                if (isUrl) {
                    put("image_url", kotlinx.serialization.json.JsonPrimitive(trimmed))
                } else {
                    put("_key", kotlinx.serialization.json.JsonPrimitive(trimmed))
                    put("id", kotlinx.serialization.json.JsonPrimitive(trimmed))
                    put("id_no", kotlinx.serialization.json.JsonPrimitive(trimmed))
                    put("student_id", kotlinx.serialization.json.JsonPrimitive(trimmed))
                }
            },
            isEmptySkeleton = false
        )
        val testRoles = CardRoleConfig(imageField = if (isUrl) "image_url" else null)
        return resolve(
            record = syntheticRecord,
            roles = testRoles,
            config = config.copy(imagesEnabled = true)
        )
    }

    fun maybeRewriteGithub(url: String, enabled: Boolean): String {
        val trimmed = url.trim()
        if (!enabled) return trimmed
        val match = GITHUB_BLOB_REGEX.matchEntire(trimmed) ?: return trimmed
        val owner = match.groupValues[1]
        val repo = match.groupValues[2]
        val branch = match.groupValues[3]
        val path = match.groupValues[4]
        return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
    }

    private fun extractRawImageValue(record: JsonRecord, roles: CardRoleConfig): String? {
        roles.imageField?.let { field ->
            val v = record.flatValues[field].asRawString()?.trim()
            if (!v.isNullOrEmpty()) return v
        }
        for (key in FALLBACK_IMAGE_KEYS) {
            val v = record.flatValues[key].asRawString()?.trim()
            if (!v.isNullOrEmpty()) return v
        }
        return null
    }

    private fun extractFilename(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        val pathPart = runCatching { URI(trimmed).path }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: trimmed.substringBefore('?')
        val lastSegment = pathPart.substringAfterLast('/').substringAfterLast('\\').trim()
        return lastSegment.takeIf { it.isNotEmpty() }
    }

    private fun extractRecordId(record: JsonRecord, idFieldOverride: String): String? {
        if (idFieldOverride.isNotBlank()) {
            val custom = record.flatValues[idFieldOverride.trim()].asRawString()?.trim()
            if (!custom.isNullOrEmpty()) return custom
        }
        // Prefer recordKey (_key) when present (e.g. students.json has 63685 matching 63685.jpeg even when id_no is 63684)
        record.recordKey?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }

        for (candidate in CANDIDATE_ID_KEYS) {
            val value = record.flatValues[candidate].asRawString()?.trim()
            if (!value.isNullOrEmpty()) return value
        }
        return null
    }

    private fun buildBaseUrlTarget(
        baseUrl: String,
        filename: String?,
        recordId: String?,
        ext: String
    ): String? {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty()) return null
        val leaf = filename ?: recordId?.let { "$it.$ext" } ?: return null
        return "$cleanBase/${leaf.trimStart('/')}"
    }

    private fun evaluateTemplate(
        template: String,
        baseUrl: String,
        record: JsonRecord,
        recordId: String?,
        filename: String?,
        ext: String
    ): String? {
        val cleanTemplate = template.trim()
        if (cleanTemplate.isEmpty()) return null
        val cleanBase = baseUrl.trim().trimEnd('/')
        var unresolvedRequiredPlaceholder = false

        val result = PLACEHOLDER_REGEX.replace(cleanTemplate) { match ->
            val token = match.groupValues[1]
            val resolved: String? = when (token.lowercase(Locale.ROOT)) {
                "baseurl" -> cleanBase.takeIf { it.isNotEmpty() }
                "id" -> recordId
                "_key", "key" -> record.recordKey?.trim()?.takeIf { it.isNotEmpty() }
                "ext" -> ext
                "filename" -> filename ?: recordId?.let { "$it.$ext" }
                else -> record.flatValues[token].asRawString()?.trim()?.takeIf { it.isNotEmpty() }
            }
            if (resolved == null) {
                unresolvedRequiredPlaceholder = true
                ""
            } else {
                resolved
            }
        }

        if (unresolvedRequiredPlaceholder) return null
        val schemeIdx = result.indexOf("://")
        return if (schemeIdx >= 0) {
            val schemePart = result.substring(0, schemeIdx + 3)
            val rest = result.substring(schemeIdx + 3).replace(MULTI_SLASH_REGEX, "/")
            schemePart + rest
        } else {
            result.replace(MULTI_SLASH_REGEX, "/")
        }
    }
}
