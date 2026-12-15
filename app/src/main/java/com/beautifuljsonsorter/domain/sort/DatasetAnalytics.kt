package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.FieldSchema
import com.beautifuljsonsorter.data.model.FieldType
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.domain.json.JsonValueUtils
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asBigDecimal
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import kotlinx.serialization.json.JsonObject
import java.util.Locale

data class CategoryBreakdownItem(
    val value: String,
    val recordCount: Int,
    val uniqueIdentityCount: Int?,
    val numericSum: Double?
)

data class FieldBreakdown(
    val fieldPath: String,
    val fieldLabel: String,
    val uniqueValueCount: Int,
    val items: List<CategoryBreakdownItem>
)

data class IdentitySummary(
    val identityFieldPath: String,
    val identityValue: String,
    val displayName: String?,
    val recordCount: Int,
    val distinctContextLabels: List<String>,
    val numericTotal: Double?
)

data class DatasetInsights(
    val totalRecordCount: Int,
    val nonEmptyRecordCount: Int,
    val emptyRecordCount: Int,
    val identityFieldPath: String?,
    val identityFieldLabel: String?,
    val uniqueIdentityCount: Int?,
    val repeatedIdentityCount: Int,
    val numericFieldPath: String?,
    val numericFieldLabel: String?,
    val numericTotal: Double?,
    val numericAverage: Double?,
    val numericCount: Int,
    val breakdowns: List<FieldBreakdown>,
    val topRepeatedIdentities: List<IdentitySummary>
)

data class IdentityHistory(
    val identityFieldPath: String,
    val identityFieldLabel: String,
    val identityValue: String,
    val displayName: String?,
    val records: List<JsonRecord>,
    val numericFieldLabel: String?,
    val numericTotal: Double?,
    val nestedItemTotals: List<Pair<String, Double>>
)

data class RoommateCandidate(
    val record: JsonRecord,
    val displayName: String,
    val studentId: String?,
    val subtitle: String?,
    val roles: CardRoleConfig,
    val hostelRoomNote: String? = null
)

data class RoommateMatchResult(
    val hostelLabel: String,
    val roomLabel: String,
    val batchLabel: String?,
    val yearOrSemLabel: String?,
    val roommates: List<RoommateCandidate>
)

object DatasetAnalytics {

    private val ENTITY_IDENTITY_PRIORITY = listOf(
        "student_id", "roll_no", "rollno", "id_no", "admission_no",
        "enrolment_no", "enrollment_no", "member_id", "employee_id",
        "person_id", "user_id"
    )

    private val NON_ENTITY_ID_FIELDS = setOf(
        "transaction_id", "txn_id", "receipt_no", "lblreceiptno",
        "changing_no", "lblchangingno", "order_id", "payment_id",
        "invoice_id", "request_id"
    )

    private val NON_SUMMARY_NUMERIC_FIELDS = setOf(
        "lblreceiptno", "receipt_no", "changing_no", "lblchangingno",
        "student_id", "id_no", "roll_no", "batch", "session",
        "mobile_no", "phone", "zip", "pincode", "pin_code", "_key"
    )

    private val BREAKDOWN_PRIORITY = listOf(
        "programme", "degree_programme", "program", "course",
        "department", "branch", "batch", "session",
        "sem_year", "semester", "year_of_study",
        "hostel", "college", "status", "category", "type"
    )

    private val EXCLUDED_BREAKDOWN_NAMES = setOf(
        "full_name", "student_name", "name", "display_name", "advisor_name",
        "transaction_id", "receipt_no", "lblreceiptno", "changing_no",
        "transaction_date", "room_no", "email", "mobile_no", "image_url"
    )

    private val SEMESTER_FIELD_HINTS = listOf("sem_year", "semester", "sem", "year_of_study")

    private val HOSTEL_FIELD_HINTS = listOf("hostel", "hostel_name", "bhawan", "hall", "dorm", "residence")
    private val ROOM_FIELD_HINTS = listOf("room_no", "room_number", "roomno", "room", "bed_no")
    private val BATCH_FIELD_HINTS = listOf("batch", "session", "admission_batch", "admission_year")
    private val YEAR_SEM_FIELD_HINTS = listOf("year_of_study", "sem_year", "semester", "study_year", "year", "sem")
    private val INVALID_HOSTEL_SIGS = setOf("", "na", "n a", "none", "null", "nil", "no", "day scholar", "dayscholar", "no hostel", "outside")
    private val INVALID_ROOM_KEYS = setOf("", "na", "none", "null", "nil", "no", "0")

    private val ROMAN_MAP = mapOf(
        "I" to 1, "II" to 2, "III" to 3, "IV" to 4, "V" to 5,
        "VI" to 6, "VII" to 7, "VIII" to 8, "IX" to 9, "X" to 10
    )

    fun detectIdentityField(fields: List<FieldSchema>, records: List<JsonRecord>): String? {
        val topFields = fields.filter { !it.isNested && it.nonNullCount > 0 }
        if (topFields.isEmpty()) return null

        for (candidate in ENTITY_IDENTITY_PRIORITY) {
            val match = topFields.firstOrNull { it.path.equals(candidate, ignoreCase = true) }
            if (match != null) return match.path
        }

        val partialMatch = topFields.firstOrNull { schema ->
            val lower = schema.path.lowercase(Locale.ROOT)
            lower !in NON_ENTITY_ID_FIELDS &&
                !lower.contains("date") &&
                (lower.endsWith("_id") || lower.contains("student") || lower.contains("roll"))
        }
        if (partialMatch != null) return partialMatch.path

        val nonEmptyCount = records.count { !it.isEmptySkeleton }
        if (nonEmptyCount >= 2) {
            val repeatedText = topFields.firstOrNull { schema ->
                val lower = schema.path.lowercase(Locale.ROOT)
                lower !in NON_ENTITY_ID_FIELDS &&
                    schema.inferredType == FieldType.TEXT &&
                    schema.uniqueCount in 1 until nonEmptyCount &&
                    (lower.contains("id") || lower.contains("no") || lower.contains("code"))
            }
            if (repeatedText != null) return repeatedText.path
        }

        return topFields.firstOrNull { it.path == "_key" }?.path
    }

    fun detectNumericSummaryField(fields: List<FieldSchema>, highlightField: String?): String? {
        val fieldMap = fields.associateBy { it.path }
        if (highlightField != null) {
            val hf = fieldMap[highlightField]
            if (hf != null &&
                hf.inferredType == FieldType.NUMBER &&
                hf.path.lowercase(Locale.ROOT) !in NON_SUMMARY_NUMERIC_FIELDS
            ) {
                return hf.path
            }
        }

        val candidates = fields.filter { schema ->
            schema.inferredType == FieldType.NUMBER &&
                schema.nonNullCount > 0 &&
                !schema.isSyntheticKey &&
                schema.path.lowercase(Locale.ROOT) !in NON_SUMMARY_NUMERIC_FIELDS
        }
        val preferredNames = listOf("final_value", "final", "total", "amount", "fee", "price", "balance", "score")
        for (name in preferredNames) {
            val hit = candidates.firstOrNull {
                it.path.lowercase(Locale.ROOT).contains(name)
            }
            if (hit != null) return hit.path
        }
        return candidates.firstOrNull()?.path
    }

    fun detectBreakdownFields(
        fields: List<FieldSchema>,
        identityField: String?,
        numericField: String?,
        titleField: String?,
        maxFields: Int = 5
    ): List<FieldSchema> {
        val eligible = fields.filter { schema ->
            if (schema.isNested || schema.isSyntheticKey || schema.nonNullCount == 0) return@filter false
            if (schema.path == identityField || schema.path == numericField || schema.path == titleField) return@filter false
            val lower = schema.path.lowercase(Locale.ROOT)
            if (lower in EXCLUDED_BREAKDOWN_NAMES) return@filter false
            when (schema.inferredType) {
                FieldType.IMAGE_URL, FieldType.EMAIL, FieldType.PHONE,
                FieldType.WEB_URL, FieldType.DATE_TIME, FieldType.NESTED_OBJECT,
                FieldType.NESTED_ARRAY -> false
                FieldType.NUMBER -> lower in BREAKDOWN_PRIORITY
                FieldType.TEXT, FieldType.BOOLEAN -> schema.uniqueCount in 1..60
            }
        }

        val ordered = mutableListOf<FieldSchema>()
        for (priority in BREAKDOWN_PRIORITY) {
            val match = eligible.firstOrNull { it.path.equals(priority, ignoreCase = true) }
                ?: eligible.firstOrNull { it.path.lowercase(Locale.ROOT).contains(priority) }
            if (match != null && match !in ordered) {
                ordered += match
            }
        }
        eligible
            .filter { it !in ordered && it.uniqueCount in 2..25 }
            .sortedByDescending { it.coverageFraction }
            .forEach { if (ordered.size < maxFields) ordered += it }

        return ordered.take(maxFields)
    }

    fun computeInsights(
        records: List<JsonRecord>,
        fields: List<FieldSchema>,
        roles: CardRoleConfig,
        totalDatasetCount: Int = records.size,
        emptyDatasetCount: Int = records.count { it.isEmptySkeleton },
        autoClubObvious: Boolean = true,
        customClubRules: List<CustomClubRule> = emptyList()
    ): DatasetInsights {
        val activeRecords = records.filterNot { it.isEmptySkeleton }
        val effectiveRecords = activeRecords.ifEmpty { records }

        val identityField = detectIdentityField(fields, records)
        val numericField = detectNumericSummaryField(fields, roles.highlightField)
        val breakdownSchemas = detectBreakdownFields(fields, identityField, numericField, roles.titleField)

        val identityBuckets = if (identityField != null) {
            LinkedHashMap<String, MutableList<JsonRecord>>()
        } else {
            null
        }
        val identityCanonical = HashMap<String, String>()

        var numericSumTotal = 0.0
        var numericCount = 0

        for (record in effectiveRecords) {
            if (identityField != null && identityBuckets != null) {
                val idRaw = record.flatValues[identityField].asDisplayString()?.trim()
                if (!idRaw.isNullOrEmpty()) {
                    val key = idRaw.lowercase(Locale.ROOT)
                    identityCanonical.putIfAbsent(key, idRaw)
                    identityBuckets.getOrPut(key) { mutableListOf() }.add(record)
                }
            }
            if (numericField != null) {
                val num = record.flatValues[numericField]?.asBigDecimal()?.toDouble()
                if (num != null) {
                    numericSumTotal += num
                    numericCount++
                }
            }
        }

        val breakdowns = breakdownSchemas.map { schema ->
            buildFieldBreakdown(
                schema = schema,
                records = effectiveRecords,
                identityField = identityField,
                numericField = numericField,
                autoClubObvious = autoClubObvious,
                customClubRules = customClubRules
            )
        }

        val semesterField = findSemesterField(fields)
        val repeatedIdentities = if (identityField != null && identityBuckets != null) {
            identityBuckets.entries
                .filter { it.value.size >= 2 }
                .map { (key, bucketRecords) ->
                    val displayName = roles.titleField?.let { tf ->
                        bucketRecords.firstNotNullOfOrNull { it.flatValues[tf].asDisplayString()?.trim() }
                    }
                    val sum = if (numericField != null) {
                        var s = 0.0
                        var any = false
                        for (rec in bucketRecords) {
                            val n = rec.flatValues[numericField]?.asBigDecimal()?.toDouble()
                            if (n != null) {
                                s += n
                                any = true
                            }
                        }
                        if (any) s else null
                    } else null

                    val contexts = if (semesterField != null) {
                        bucketRecords
                            .mapNotNull { it.flatValues[semesterField].asDisplayString()?.trim() }
                            .distinct()
                            .sortedWith(::compareSemesterOrNatural)
                    } else emptyList()

                    IdentitySummary(
                        identityFieldPath = identityField,
                        identityValue = identityCanonical[key] ?: key,
                        displayName = displayName,
                        recordCount = bucketRecords.size,
                        distinctContextLabels = contexts,
                        numericTotal = sum
                    )
                }
                .sortedWith(
                    compareByDescending<IdentitySummary> { it.recordCount }
                        .thenByDescending { it.numericTotal ?: Double.NEGATIVE_INFINITY }
                        .thenComparator { a, b -> RecordSorterAndFilter.naturalCompare(a.identityValue, b.identityValue) }
                )
        } else {
            emptyList()
        }

        return DatasetInsights(
            totalRecordCount = totalDatasetCount,
            nonEmptyRecordCount = activeRecords.size,
            emptyRecordCount = emptyDatasetCount,
            identityFieldPath = identityField,
            identityFieldLabel = identityField?.let { labelFor(fields, it) },
            uniqueIdentityCount = identityBuckets?.size,
            repeatedIdentityCount = repeatedIdentities.size,
            numericFieldPath = numericField,
            numericFieldLabel = numericField?.let { labelFor(fields, it) },
            numericTotal = if (numericCount > 0) numericSumTotal else null,
            numericAverage = if (numericCount > 0) numericSumTotal / numericCount else null,
            numericCount = numericCount,
            breakdowns = breakdowns,
            topRepeatedIdentities = repeatedIdentities.take(30)
        )
    }

    private fun buildFieldBreakdown(
        schema: FieldSchema,
        records: List<JsonRecord>,
        identityField: String?,
        numericField: String?,
        autoClubObvious: Boolean,
        customClubRules: List<CustomClubRule>
    ): FieldBreakdown {
        data class MutableBucket(
            var label: String,
            var count: Int = 0,
            val uniqueIds: HashSet<String> = HashSet(),
            var numericSum: Double = 0.0,
            var hasNumeric: Boolean = false
        )

        val buckets = LinkedHashMap<String, MutableBucket>()
        val clusterIndex = FieldValueNormalizer.buildClusterIndex(
            records = records,
            fieldPath = schema.path,
            hideEmptyRecords = false,
            autoClubObvious = autoClubObvious,
            customRules = customClubRules
        )
        for (record in records) {
            val raw = record.flatValues[schema.path].asDisplayString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: "(Empty)"
            val key = clusterIndex.keyForValue(raw)
            val label = clusterIndex.labelForValue(raw)
            val bucket = buckets.getOrPut(key) { MutableBucket(label = label) }
            bucket.count++
            if (identityField != null) {
                val idVal = record.flatValues[identityField].asDisplayString()?.trim()
                if (!idVal.isNullOrEmpty()) {
                    bucket.uniqueIds.add(idVal.lowercase(Locale.ROOT))
                }
            }
            if (numericField != null) {
                val num = record.flatValues[numericField]?.asBigDecimal()?.toDouble()
                if (num != null) {
                    bucket.numericSum += num
                    bucket.hasNumeric = true
                }
            }
        }

        val items = buckets.values.map { bucket ->
            CategoryBreakdownItem(
                value = bucket.label,
                recordCount = bucket.count,
                uniqueIdentityCount = if (identityField != null) bucket.uniqueIds.size else null,
                numericSum = if (bucket.hasNumeric) bucket.numericSum else null
            )
        }

        val lowerPath = schema.path.lowercase(Locale.ROOT)
        val sortedItems = when {
            SEMESTER_FIELD_HINTS.any { lowerPath.contains(it) } ->
                items.sortedWith { a, b -> compareSemesterOrNatural(a.value, b.value) }
            lowerPath.contains("batch") || lowerPath.contains("session") ->
                items.sortedWith { a, b ->
                    if (a.value == "(Empty)") 1 else if (b.value == "(Empty)") -1
                    else RecordSorterAndFilter.naturalCompare(b.value, a.value)
                }
            else ->
                items.sortedWith(
                    compareBy<CategoryBreakdownItem> { it.value == "(Empty)" }
                        .thenByDescending { it.recordCount }
                        .thenComparator { a, b -> RecordSorterAndFilter.naturalCompare(a.value, b.value) }
                )
        }

        return FieldBreakdown(
            fieldPath = schema.path,
            fieldLabel = schema.displayName,
            uniqueValueCount = sortedItems.size,
            items = sortedItems.take(20)
        )
    }

    fun buildIdentityHistory(
        allRecords: List<JsonRecord>,
        fields: List<FieldSchema>,
        roles: CardRoleConfig,
        identityValue: String,
        explicitIdentityField: String? = null
    ): IdentityHistory? {
        val cleanedTarget = identityValue.trim()
        if (cleanedTarget.isEmpty()) return null

        val identityField = explicitIdentityField ?: detectIdentityField(fields, allRecords) ?: return null
        val numericField = detectNumericSummaryField(fields, roles.highlightField)
        val semesterField = findSemesterField(fields)
        val batchField = fields.firstOrNull {
            val l = it.path.lowercase(Locale.ROOT)
            !it.isNested && (l == "batch" || l == "session")
        }?.path
        val dateField = fields.firstOrNull { !it.isNested && it.inferredType == FieldType.DATE_TIME }?.path

        val matches = allRecords.filter { rec ->
            if (rec.isEmptySkeleton) return@filter false
            val v = rec.flatValues[identityField].asDisplayString()?.trim() ?: return@filter false
            v.equals(cleanedTarget, ignoreCase = true)
        }
        if (matches.isEmpty()) return null

        val sorted = matches.sortedWith { a, b ->
            if (batchField != null) {
                val ba = a.flatValues[batchField].asDisplayString()?.trim().orEmpty()
                val bb = b.flatValues[batchField].asDisplayString()?.trim().orEmpty()
                val cmp = RecordSorterAndFilter.naturalCompare(ba, bb)
                if (cmp != 0) return@sortedWith cmp
            }
            if (semesterField != null) {
                val sa = a.flatValues[semesterField].asDisplayString()?.trim().orEmpty()
                val sb = b.flatValues[semesterField].asDisplayString()?.trim().orEmpty()
                val cmp = compareSemesterOrNatural(sa, sb)
                if (cmp != 0) return@sortedWith cmp
            }
            if (dateField != null) {
                val da = JsonValueUtils.parseEpochMillis(a.flatValues[dateField].asDisplayString())
                val db = JsonValueUtils.parseEpochMillis(b.flatValues[dateField].asDisplayString())
                if (da != null && db != null && da != db) {
                    return@sortedWith da.compareTo(db)
                }
            }
            a.originalIndex.compareTo(b.originalIndex)
        }

        val displayName = roles.titleField?.let { tf ->
            sorted.firstNotNullOfOrNull { it.flatValues[tf].asDisplayString()?.trim() }
        }
        val canonicalIdentity = sorted.first().flatValues[identityField].asDisplayString()?.trim() ?: cleanedTarget

        var numericTotal = 0.0
        var hasNumeric = false
        val nestedTotals = LinkedHashMap<String, Double>()

        for (rec in sorted) {
            if (numericField != null) {
                val n = rec.flatValues[numericField]?.asBigDecimal()?.toDouble()
                if (n != null) {
                    numericTotal += n
                    hasNumeric = true
                }
            }
            rec.rawObject.entries.forEach { (_, elem) ->
                if (elem is JsonObject) {
                    elem.entries.forEach { (itemKey, itemVal) ->
                        val itemNum = itemVal.asBigDecimal()?.toDouble()
                        if (itemNum != null) {
                            nestedTotals[itemKey] = (nestedTotals[itemKey] ?: 0.0) + itemNum
                        }
                    }
                }
            }
        }

        val nestedList = nestedTotals.entries
            .map { it.key to it.value }
            .sortedByDescending { it.second }

        return IdentityHistory(
            identityFieldPath = identityField,
            identityFieldLabel = labelFor(fields, identityField),
            identityValue = canonicalIdentity,
            displayName = displayName,
            records = sorted,
            numericFieldLabel = numericField?.let { labelFor(fields, it) },
            numericTotal = if (hasNumeric) numericTotal else null,
            nestedItemTotals = nestedList
        )
    }

    private fun findSemesterField(fields: List<FieldSchema>): String? {
        val topFields = fields.filter { !it.isNested && it.nonNullCount > 0 }
        for (hint in SEMESTER_FIELD_HINTS) {
            val exact = topFields.firstOrNull { it.path.equals(hint, ignoreCase = true) }
            if (exact != null) return exact.path
        }
        for (hint in SEMESTER_FIELD_HINTS) {
            val partial = topFields.firstOrNull { it.path.lowercase(Locale.ROOT).contains(hint) }
            if (partial != null) return partial.path
        }
        return null
    }

    private fun compareSemesterOrNatural(a: String, b: String): Int {
        if (a == "(Empty)" && b != "(Empty)") return 1
        if (b == "(Empty)" && a != "(Empty)") return -1
        val ra = parseLeadingRoman(a)
        val rb = parseLeadingRoman(b)
        if (ra != null && rb != null && ra != rb) {
            return ra.compareTo(rb)
        }
        return RecordSorterAndFilter.naturalCompare(a, b)
    }

    private fun parseLeadingRoman(value: String): Int? {
        val token = value.trim().uppercase(Locale.ROOT)
            .split(Regex("[\\s\\-_]+"))
            .firstOrNull() ?: return null
        return ROMAN_MAP[token]
    }

    private fun labelFor(fields: List<FieldSchema>, path: String): String {
        return fields.firstOrNull { it.path == path }?.displayName ?: JsonValueUtils.prettifyFieldName(path)
    }

    /**
     * Identifies roommates matching the opened student's hostel and room number
     * strictly within the active dataset, requiring exact matching batch and year/semester.
     */
    fun findRoommates(
        targetRecord: JsonRecord,
        targetRoles: CardRoleConfig,
        activeRecords: List<JsonRecord>,
        activeFields: List<FieldSchema>
    ): RoommateMatchResult? {
        val hostelField = findHintField(activeFields, HOSTEL_FIELD_HINTS) ?: return null
        val roomField = findHintField(activeFields, ROOM_FIELD_HINTS) ?: return null
        val batchField = findHintField(activeFields, BATCH_FIELD_HINTS)
        val yearSemField = findHintField(activeFields, YEAR_SEM_FIELD_HINTS)
        val identityField = detectIdentityField(activeFields, activeRecords)

        val targetHostelRaw = targetRecord.flatValues[hostelField].asDisplayString()?.trim() ?: return null
        val targetRoomRaw = targetRecord.flatValues[roomField].asDisplayString()?.trim() ?: return null
        val targetHostelSig = FieldValueNormalizer.canonicalSignature(targetHostelRaw)
        val targetRoomKey = normalizeRoomNumber(targetRoomRaw)
        if (targetHostelSig in INVALID_HOSTEL_SIGS || targetRoomKey in INVALID_ROOM_KEYS) {
            return null
        }
        val targetRoommateKey = canonicalHostelRoomKey(targetHostelSig, targetRoomRaw)

        val targetBatchRaw = batchField?.let { targetRecord.flatValues[it].asDisplayString()?.trim() }?.takeIf { it.isNotEmpty() }
        val targetBatchKey = targetBatchRaw?.let(FieldValueNormalizer::canonicalSignature)?.takeIf { it.isNotEmpty() }
        val targetYearSemRaw = yearSemField?.let { targetRecord.flatValues[it].asDisplayString()?.trim() }?.takeIf { it.isNotEmpty() }
        val targetYearSemKey = targetYearSemRaw?.let(::normalizeYearOrSem)?.takeIf { it.isNotEmpty() }
        val targetIdentity = extractCandidateIdentity(targetRecord, identityField)

        val seenKeys = HashSet<String>()
        val candidates = mutableListOf<RoommateCandidate>()

        for (cand in activeRecords) {
            if (cand.isEmptySkeleton) continue
            if (cand.internalId == targetRecord.internalId) continue

            val candId = extractCandidateIdentity(cand, identityField)
            if (targetIdentity != null && candId != null && candId.equals(targetIdentity, ignoreCase = true)) {
                continue
            }

            val candHostel = cand.flatValues[hostelField].asDisplayString()?.trim() ?: continue
            val candRoom = cand.flatValues[roomField].asDisplayString()?.trim() ?: continue
            val candHostelSig = FieldValueNormalizer.canonicalSignature(candHostel)
            if (canonicalHostelRoomKey(candHostelSig, candRoom) != targetRoommateKey) continue

            if (batchField != null) {
                val candBatch = cand.flatValues[batchField].asDisplayString()?.trim()
                    ?.let(FieldValueNormalizer::canonicalSignature)
                    ?.takeIf { it.isNotEmpty() }
                if (candBatch != targetBatchKey) continue
            }

            if (yearSemField != null) {
                val candYearSem = cand.flatValues[yearSemField].asDisplayString()?.trim()
                    ?.let(::normalizeYearOrSem)
                    ?.takeIf { it.isNotEmpty() }
                if (candYearSem != targetYearSemKey) continue
            }

            val name = targetRoles.titleField?.let { cand.flatValues[it].asDisplayString() }
                ?: candId
                ?: cand.recordKey
                ?: "Record #${cand.originalIndex + 1}"
            val dedupKey = (candId ?: "${name}_${cand.internalId}").lowercase(Locale.ROOT)
            if (!seenKeys.add(dedupKey)) continue

            val sub = targetRoles.subtitleField?.let { cand.flatValues[it].asDisplayString() }
            val diffLocation = if (candHostelSig != targetHostelSig || normalizeRoomNumber(candRoom) != targetRoomKey) {
                "$candHostel · Room $candRoom"
            } else null

            candidates += RoommateCandidate(
                record = cand,
                displayName = name,
                studentId = candId,
                subtitle = sub,
                roles = targetRoles,
                hostelRoomNote = diffLocation
            )
        }

        val sortedRoommates = candidates.sortedWith { a, b ->
            RecordSorterAndFilter.naturalCompare(a.displayName, b.displayName)
        }

        return RoommateMatchResult(
            hostelLabel = targetHostelRaw,
            roomLabel = targetRoomRaw,
            batchLabel = targetBatchRaw,
            yearOrSemLabel = targetYearSemRaw,
            roommates = sortedRoommates
        )
    }

    private fun findHintField(fields: List<FieldSchema>, hints: List<String>): String? {
        val topFields = fields.filter { !it.isNested && it.nonNullCount > 0 }
        for (hint in hints) {
            val exact = topFields.firstOrNull { it.path.equals(hint, ignoreCase = true) }
            if (exact != null) return exact.path
        }
        for (hint in hints) {
            val partial = topFields.firstOrNull { it.path.lowercase(Locale.ROOT).contains(hint) }
            if (partial != null) return partial.path
        }
        return null
    }

    private fun extractCandidateIdentity(record: JsonRecord, identityField: String?): String? {
        if (identityField != null) {
            val valStr = record.flatValues[identityField].asRawString()?.trim()
            if (!valStr.isNullOrEmpty()) return valStr
        }
        return record.recordKey?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Bipin Rawat rooms with 'T' (e.g. T12 / T-12) match Tagore rooms with or without 'T'
     * (e.g. Tagore 12 or Tagore T12). Non-T rooms in Bipin Rawat remain isolated to Bipin Rawat.
     */
    private fun canonicalHostelRoomKey(hostelSig: String, roomRaw: String): Pair<String, String> {
        val cleaned = normalizeRoomNumber(roomRaw)
        val tMatch = Regex("^t-?(\\d+)$").matchEntire(cleaned)
        if (tMatch != null) {
            val num = tMatch.groupValues[1].trimStart('0').ifEmpty { "0" }
            return if (hostelSig.contains("bipin") || hostelSig.contains("tagore")) {
                "__bipin_t_tagore__" to num
            } else {
                hostelSig to "t-$num"
            }
        }
        if (cleaned.all { it.isDigit() } && cleaned.isNotEmpty() && hostelSig.contains("tagore")) {
            return "__bipin_t_tagore__" to cleaned
        }
        return hostelSig to cleaned
    }

    private fun normalizeRoomNumber(raw: String): String {
        var cleaned = raw.trim().lowercase(Locale.ROOT)
            .replace(Regex("^(room|rm|no)\\.?\\s*[-:]?\\s*"), "")
            .replace(Regex("\\s*-\\s*"), "-")
            .replace(Regex("\\s+"), "")
        if (cleaned.all { it.isDigit() } && cleaned.isNotEmpty()) {
            cleaned = cleaned.trimStart('0').ifEmpty { "0" }
        }
        return cleaned
    }

    private fun normalizeYearOrSem(raw: String): String {
        var sig = FieldValueNormalizer.canonicalSignature(raw)
        sig = sig
            .replace(Regex("^i\\s+st\\b"), "1st")
            .replace(Regex("^ii\\s+nd\\b"), "2nd")
            .replace(Regex("^iii\\s+rd\\b"), "3rd")
            .replace(Regex("^iv\\s+th\\b"), "4th")
            .replace(Regex("\\bfirst\\b"), "1st")
            .replace(Regex("\\bsecond\\b"), "2nd")
            .replace(Regex("\\bthird\\b"), "3rd")
            .replace(Regex("\\bfourth\\b"), "4th")
            .replace(Regex("^i\\b"), "1st")
            .replace(Regex("^ii\\b"), "2nd")
            .replace(Regex("^iii\\b"), "3rd")
            .replace(Regex("^iv\\b"), "4th")
            .replace(Regex("^v\\b"), "5th")
            .replace(Regex("^vi\\b"), "6th")
            .replace(Regex("^1$"), "1st")
            .replace(Regex("^2$"), "2nd")
            .replace(Regex("^3$"), "3rd")
            .replace(Regex("^4$"), "4th")
        return sig.trim()
    }
}
