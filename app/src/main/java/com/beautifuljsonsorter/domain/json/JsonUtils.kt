package com.beautifuljsonsorter.domain.json

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object JsonValueUtils {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val IMAGE_EXT_REGEX = Regex(".*\\.(jpe?g|png|webp|gif|bmp|avif|svg)(\\?.*)?$", RegexOption.IGNORE_CASE)
    private val CURRENCY_PREFIX_REGEX = Regex("^[₹$€£¥]\\s*")
    private val ROMAN_NUMERALS = setOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
    private val ORDINAL_SUFFIX_REGEX = Regex("^\\d+(st|nd|rd|th)$", RegexOption.IGNORE_CASE)
    private val CODE_WITH_MANY_DIGITS_REGEX = Regex("^[A-Za-z]{1,6}\\d{3,}$")
    private val SEM_YEAR_CONTEXT_REGEX = Regex("\\b(sem|semester|year|yr|part)\\b", RegexOption.IGNORE_CASE)
    private val HONORIFIC_DOT_SPACING_REGEX = Regex("\\b(dr|prof|mr|mrs|ms)\\.(?=[A-Za-z])", RegexOption.IGNORE_CASE)
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val CAMEL_BOUNDARY_REGEX = Regex("([a-z])([A-Z])")
    private const val MAX_FORMAT_CACHE_SIZE = 4096
    private val titleCaseCache = ConcurrentHashMap<String, String>(512)
    private val fieldLabelCache = ConcurrentHashMap<String, String>(256)

    private val DATE_TIME_FORMATTERS: List<DateTimeFormatter> = listOf(
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MM-yyyy hh:mm:ss a").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MM-yyyy HH:mm:ss").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd/MM/yyyy hh:mm:ss a").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd/MM/yyyy HH:mm:ss").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("yyyy-MM-dd HH:mm:ss").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MM-dd-yyyy hh:mm:ss a").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("yyyy-MM-dd'T'HH:mm:ss").toFormatter(Locale.ENGLISH)
    )

    private val DATE_ONLY_FORMATTERS: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MM-yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd/MM/yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MM/dd/yyyy").toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd MMM yyyy").toFormatter(Locale.ENGLISH)
    )

    fun JsonElement?.isNullOrBlankElement(): Boolean {
        return when (this) {
            null, is JsonNull -> true
            is JsonPrimitive -> isString && content.isBlank()
            is JsonObject -> isEmpty()
            is JsonArray -> isEmpty()
        }
    }

    fun JsonElement?.asDisplayString(): String? {
        return when (this) {
            null, is JsonNull -> null
            is JsonPrimitive -> {
                val text = content.trim()
                if (isString && text.isEmpty()) null
                else if (isString) toTitleCase(text)
                else content
            }
            is JsonObject -> "{${size} fields}"
            is JsonArray -> "[${size} items]"
        }
    }

    /** Formats human text into clean Title Case while leaving emails, URLs, numbers, and dates intact. */
    fun toTitleCase(raw: String): String {
        if (raw.length <= 160) {
            titleCaseCache[raw]?.let { return it }
        }
        val trimmed = raw.trim()
            .replace(HONORIFIC_DOT_SPACING_REGEX, "$1. ")
            .replace(MULTI_SPACE_REGEX, " ")
        if (trimmed.isEmpty()) return trimmed
        if (isEmail(trimmed) || isWebUrl(trimmed)) return cacheTitleCase(raw, trimmed)
        if (IMAGE_EXT_REGEX.matches(trimmed) && (trimmed.contains('/') || trimmed.contains('\\'))) {
            return cacheTitleCase(raw, trimmed)
        }
        if (parseNumeric(trimmed) != null || parseEpochMillis(trimmed) != null) {
            return cacheTitleCase(raw, trimmed)
        }

        val hasSemContext = SEM_YEAR_CONTEXT_REGEX.containsMatchIn(trimmed)
        val out = StringBuilder(trimmed.length)
        var i = 0
        while (i < trimmed.length) {
            val ch = trimmed[i]
            if (ch.isLetterOrDigit()) {
                val start = i
                while (i < trimmed.length && trimmed[i].isLetterOrDigit()) i++
                val token = trimmed.substring(start, i)
                val upper = token.uppercase(Locale.ROOT)
                val formatted = when {
                    token.all { it.isDigit() } -> token
                    ORDINAL_SUFFIX_REGEX.matches(token) -> token.lowercase(Locale.ROOT)
                    CODE_WITH_MANY_DIGITS_REGEX.matches(token) -> token.replaceFirstChar { it.titlecase(Locale.getDefault()) }
                    hasSemContext && upper in ROMAN_NUMERALS -> upper
                    else -> token.lowercase(Locale.ROOT).replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                    }
                }
                out.append(formatted)
            } else {
                out.append(ch)
                i++
            }
        }
        return cacheTitleCase(raw, out.toString())
    }

    private fun cacheTitleCase(raw: String, formatted: String): String {
        if (raw.length <= 160) {
            if (titleCaseCache.size >= MAX_FORMAT_CACHE_SIZE) {
                titleCaseCache.clear()
            }
            titleCaseCache.putIfAbsent(raw, formatted)
        }
        return formatted
    }

    fun JsonElement?.asRawString(): String? {
        return when (this) {
            null, is JsonNull -> null
            is JsonPrimitive -> content
            else -> null
        }
    }

    fun parseNumeric(raw: String?): BigDecimal? {
        if (raw == null) return null
        val cleaned = raw.trim()
            .replace(CURRENCY_PREFIX_REGEX, "")
            .replace(",", "")
            .trim()
        if (cleaned.isEmpty()) return null
        // Reject phone-like strings with spaces/dashes in the middle or leading zeros with >1 digit unless decimal like 0.00
        if (cleaned.length > 1 && cleaned.startsWith("0") && !cleaned.startsWith("0.")) {
            return null
        }
        return cleaned.toBigDecimalOrNull()
    }

    fun JsonElement?.asBigDecimal(): BigDecimal? {
        if (this !is JsonPrimitive) return null
        if (!isString) {
            return content.toBigDecimalOrNull()
        }
        return parseNumeric(content)
    }

    fun parseEpochMillis(raw: String?): Long? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        // Fast structural bail-out: avoids throwing 12 DateTimeParseExceptions on plain names/labels
        if (text.length < 8 || !text[0].isDigit()) return null
        if (!text.contains('-') && !text.contains('/')) return null

        // Try ISO Instant / OffsetDateTime first
        runCatching { return Instant.parse(text).toEpochMilli() }
        runCatching { return OffsetDateTime.parse(text).toInstant().toEpochMilli() }
        runCatching { return LocalDateTime.parse(text).toInstant(ZoneOffset.UTC).toEpochMilli() }

        for (formatter in DATE_TIME_FORMATTERS) {
            runCatching {
                val ldt = LocalDateTime.parse(text, formatter)
                return ldt.toInstant(ZoneOffset.UTC).toEpochMilli()
            }
        }
        for (formatter in DATE_ONLY_FORMATTERS) {
            runCatching {
                val ld = LocalDate.parse(text, formatter)
                return ld.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun isEmail(value: String): Boolean = EMAIL_REGEX.matches(value.trim())

    fun isWebUrl(value: String): Boolean {
        val lower = value.trim().lowercase(Locale.ROOT)
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    fun isImageUrl(fieldName: String, value: String): Boolean {
        val trimmed = value.trim()
        if (isWebUrl(trimmed) && (IMAGE_EXT_REGEX.matches(trimmed) || fieldName.contains("image", ignoreCase = true) || fieldName.contains("photo", ignoreCase = true) || fieldName.contains("avatar", ignoreCase = true))) {
            return true
        }
        return IMAGE_EXT_REGEX.matches(trimmed) && (trimmed.contains("/") || trimmed.contains("\\"))
    }

    fun isLikelyPhone(fieldName: String, value: String): Boolean {
        val digits = value.filter { it.isDigit() }
        val keyLower = fieldName.lowercase(Locale.ROOT)
        val phoneNamed = keyLower.contains("phone") || keyLower.contains("mobile") || keyLower.contains("contact") || keyLower.contains("tel")
        return phoneNamed && digits.length in 7..15
    }

    fun prettifyFieldName(path: String): String {
        fieldLabelCache[path]?.let { return it }
        if (path == "_key") return "Record Key"
        if (path == "_index") return "Row Number"
        var segment = path.substringAfterLast(".")
        if (segment.startsWith("lbl") && segment.length > 3 && segment[3].isUpperCase()) {
            segment = segment.removePrefix("lbl")
        }
        val spaced = segment
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(CAMEL_BOUNDARY_REGEX, "$1 $2")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        val label = spaced.split(' ').joinToString(" ") { word ->
            word.lowercase(Locale.ROOT).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
        }
        if (fieldLabelCache.size >= MAX_FORMAT_CACHE_SIZE) {
            fieldLabelCache.clear()
        }
        fieldLabelCache.putIfAbsent(path, label)
        return label
    }
}
