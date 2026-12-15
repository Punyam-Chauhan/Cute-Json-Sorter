package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.domain.json.JsonValueUtils
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import java.util.Locale
import kotlin.math.min

data class ValueCluster(
    val canonicalKey: String,
    val displayLabel: String,
    val totalCount: Int,
    val memberDisplayVariants: Set<String>
)

class FieldValueClusterIndex internal constructor(
    val clusters: List<ValueCluster>,
    private val keyByNormalizedInput: Map<String, String>,
    private val clusterByKey: Map<String, ValueCluster>,
    private val autoClubObvious: Boolean
) {
    fun keyForValue(rawDisplayValue: String?): String {
        val text = rawDisplayValue?.trim()?.takeIf { it.isNotEmpty() } ?: return EMPTY_BUCKET_KEY
        if (text == "(Empty)") return EMPTY_BUCKET_KEY
        val lower = text.lowercase(Locale.ROOT)
        keyByNormalizedInput[lower]?.let { return it }
        val sig = FieldValueNormalizer.canonicalSignature(text, autoClubObvious = autoClubObvious)
        return keyByNormalizedInput[sig] ?: sig.ifEmpty { lower }
    }

    fun labelForValue(rawDisplayValue: String?): String {
        val text = rawDisplayValue?.trim()?.takeIf { it.isNotEmpty() } ?: return "(Empty)"
        if (text == "(Empty)") return "(Empty)"
        val key = keyForValue(text)
        return clusterByKey[key]?.displayLabel ?: JsonValueUtils.toTitleCase(text)
    }

    fun matchesSelectedValues(rawDisplayValue: String?, selectedLabels: Set<String>): Boolean {
        if (selectedLabels.isEmpty()) return true
        val recordKey = keyForValue(rawDisplayValue)
        for (selected in selectedLabels) {
            if (keyForValue(selected) == recordKey) return true
        }
        return false
    }

    companion object {
        const val EMPTY_BUCKET_KEY = "__empty__"
    }
}

object FieldValueNormalizer {

    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
    private val DOTTED_INITIALISM_REGEX = Regex("\\b(?:[a-z]\\.){2,}[a-z]?\\.?")
    private val DOT_OR_QUOTE_REGEX = Regex("[.']")
    private val HONORIFIC_PERIOD_REGEX = Regex("\\b(dr|prof|mr|mrs|ms)\\.", RegexOption.IGNORE_CASE)
    private val TRAILING_NOISE_SUFFIX_REGEX = Regex("\\s+(mam|ma'am|maam|madam)$", RegexOption.IGNORE_CASE)

    private val HONORIFIC_PREFIXES = setOf(
        "dr", "prof", "professor", "mr", "mrs", "ms", "shri", "smt", "er", "rev", "capt"
    )
    private val STOP_WORDS = setOf("and", "of", "in", "the", "for", "n")
    private val TRAILING_NOISE_WORDS = setOf("mam", "maam", "madam")

    private val KNOWN_MISSPELLINGS = setOf(
        "enginnering", "enginering", "enginerring", "engineeering",
        "comunication", "communicaton", "scince", "managment", "mangement",
        "techonology", "technlogy", "universty", "departmnt"
    )

    private val TOKEN_CANONICAL_MAP = mapOf(
        "eng" to "engineering",
        "engg" to "engineering",
        "engin" to "engineering",
        "engnr" to "engineering",
        "enginering" to "engineering",
        "enginnering" to "engineering",
        "enginerring" to "engineering",
        "engineeering" to "engineering",
        "comm" to "communication",
        "commn" to "communication",
        "commun" to "communication",
        "comunication" to "communication",
        "communicaton" to "communication",
        "comp" to "computer",
        "computr" to "computer",
        "electro" to "electronics",
        "elec" to "electrical",
        "elect" to "electrical",
        "tech" to "technology",
        "techno" to "technology",
        "technol" to "technology",
        "techonology" to "technology",
        "technlogy" to "technology",
        "dept" to "department",
        "depart" to "department",
        "departmnt" to "department",
        "mgmt" to "management",
        "mgt" to "management",
        "managment" to "management",
        "mangement" to "management",
        "agri" to "agricultural",
        "agric" to "agricultural",
        "univ" to "university",
        "universty" to "university",
        "admin" to "administration",
        "info" to "information",
        "sci" to "science",
        "scince" to "science",
        "ist" to "1st",
        "iind" to "2nd",
        "iiird" to "3rd",
        "sem" to "semester",
        "yr" to "year"
    )

    private val UNAMBIGUOUS_ACRONYMS = mapOf(
        "ece" to "electronics communication engineering",
        "cse" to "computer science engineering",
        "eee" to "electrical electronics engineering",
        "aiml" to "artificial intelligence machine learning",
        "aids" to "artificial intelligence data science",
        "bba" to "bachelor business administration",
        "bca" to "bachelor computer applications",
        "mca" to "master computer applications",
        "btech" to "bachelor technology",
        "mtech" to "master technology",
        "phd" to "doctor philosophy"
    )

    fun canonicalSignature(raw: String, autoClubObvious: Boolean = true): String {
        val baseLower = raw.trim().lowercase(Locale.ROOT)
        if (baseLower.isEmpty()) return ""
        if (!autoClubObvious) return baseLower

        // Collapse dotted abbreviations (e.g. "e.c.e." -> "ece", "ph.d." -> "phd") before turning dots into spaces ("dr.jalaj" -> "dr jalaj")
        val collapsedDotted = DOTTED_INITIALISM_REGEX.replace(baseLower) { mr ->
            mr.value.replace(".", "")
        }
        val cleaned = collapsedDotted
            .replace(DOT_OR_QUOTE_REGEX, " ")
            .replace("&", " and ")
            .replace(NON_ALNUM_REGEX, " ")
            .trim()
        if (cleaned.isEmpty()) return ""

        val rawTokens = cleaned.split(' ').filter { it.isNotEmpty() }
        val mapped = ArrayList<String>(rawTokens.size)
        var i = 0
        while (i < rawTokens.size) {
            val tok = rawTokens[i]
            if (tok == "i" && i + 1 < rawTokens.size && rawTokens[i + 1] == "st") {
                mapped.add("1st")
                i += 2
                continue
            }
            mapped.add(TOKEN_CANONICAL_MAP[tok] ?: tok)
            i++
        }

        // Strip leading honorific prefixes (e.g. "dr.jalaj" / "dr jalaj" / "prof sharma" -> "jalaj" / "sharma")
        while (mapped.size >= 2 && mapped.first() in HONORIFIC_PREFIXES) {
            mapped.removeAt(0)
        }

        // Drop trailing courtesy suffix ("mam" / "maam") on multi-word names
        while (mapped.size >= 2 && mapped.last() in TRAILING_NOISE_WORDS) {
            mapped.removeAt(mapped.lastIndex)
        }

        val contentTokens = mapped.filterNot { it in STOP_WORDS }.ifEmpty { mapped }
        val joined = contentTokens.joinToString(" ")
        return UNAMBIGUOUS_ACRONYMS[joined] ?: joined
    }

    fun buildClusterIndex(
        records: List<JsonRecord>,
        fieldPath: String,
        hideEmptyRecords: Boolean = true,
        autoClubObvious: Boolean = true,
        customRules: List<CustomClubRule> = emptyList()
    ): FieldValueClusterIndex {
        val variantCounts = LinkedHashMap<String, Int>()
        for (record in records) {
            if (hideEmptyRecords && record.isEmptySkeleton) continue
            val display = record.flatValues[fieldPath].asDisplayString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: "(Empty)"
            variantCounts[display] = (variantCounts[display] ?: 0) + 1
        }
        return buildClusterIndexFromCounts(
            variantCounts = variantCounts,
            autoClubObvious = autoClubObvious,
            customRules = customRules
        )
    }

    internal fun buildClusterIndexFromCounts(
        variantCounts: Map<String, Int>,
        autoClubObvious: Boolean = true,
        customRules: List<CustomClubRule> = emptyList()
    ): FieldValueClusterIndex {
        data class MutableBucket(
            var key: String,
            var forcedDisplayLabel: String? = null,
            val variants: LinkedHashMap<String, Int> = LinkedHashMap()
        )

        // Pre-index user's custom club rules (e.g. "cn" -> "Chetan Negi")
        val customLookup = HashMap<String, Pair<String, String>>() // normalized alias -> (customBucketKey, formattedTargetLabel)
        for (rule in customRules) {
            if (!rule.enabled) continue
            val targetTrimmed = rule.targetLabel.trim()
            if (targetTrimmed.isEmpty()) continue
            val formattedTarget = JsonValueUtils.toTitleCase(targetTrimmed)
            val ruleSig = canonicalSignature(targetTrimmed, autoClubObvious = autoClubObvious)
                .ifEmpty { targetTrimmed.lowercase(Locale.ROOT) }
            val customKey = "custom:$ruleSig"
            val allForms = listOf(targetTrimmed) + rule.aliases
            for (form in allForms) {
                val cleanForm = form.trim()
                if (cleanForm.isEmpty()) continue
                val lower = cleanForm.lowercase(Locale.ROOT)
                customLookup[lower] = customKey to formattedTarget
                customLookup[lower.replace(NON_ALNUM_REGEX, "")] = customKey to formattedTarget
                val sig = canonicalSignature(cleanForm, autoClubObvious = autoClubObvious)
                if (sig.isNotEmpty()) {
                    customLookup[sig] = customKey to formattedTarget
                }
            }
        }

        val buckets = LinkedHashMap<String, MutableBucket>()
        var emptyCount = 0

        for ((label, count) in variantCounts) {
            if (label == "(Empty)" || label.isBlank()) {
                emptyCount += count
                continue
            }
            val lower = label.trim().lowercase(Locale.ROOT)
            val compactLower = lower.replace(NON_ALNUM_REGEX, "")
            val sig = canonicalSignature(label, autoClubObvious = autoClubObvious).ifEmpty { lower }

            val customMatch = customLookup[lower] ?: customLookup[compactLower] ?: customLookup[sig]
            val bucketKey = customMatch?.first ?: sig
            val bucket = buckets.getOrPut(bucketKey) {
                MutableBucket(key = bucketKey, forcedDisplayLabel = customMatch?.second)
            }
            if (customMatch != null && bucket.forcedDisplayLabel == null) {
                bucket.forcedDisplayLabel = customMatch.second
            }
            bucket.variants[label] = (bucket.variants[label] ?: 0) + count
        }

        if (autoClubObvious) {
            // 1. Contextual initialism matching within non-custom field clusters (e.g., "ce" <-> "civil engineering")
            val initialismOwners = HashMap<String, MutableList<String>>()
            for (sig in buckets.keys) {
                if (sig.startsWith("custom:")) continue
                val words = sig.split(' ').filter { it.isNotEmpty() }
                if (words.size >= 2) {
                    val init = words.joinToString("") { it.first().toString() }
                    initialismOwners.getOrPut(init) { mutableListOf() }.add(sig)
                }
            }
            val toMerge = mutableListOf<Pair<String, String>>()
            for (sig in buckets.keys.toList()) {
                if (sig.startsWith("custom:")) continue
                if (' ' !in sig && sig.length in 2..6) {
                    val owners = initialismOwners[sig]
                    if (owners != null && owners.size == 1) {
                        val target = owners.first()
                        if (target != sig) {
                            toMerge += sig to target
                        }
                    }
                }
            }
            for ((fromKey, intoKey) in toMerge) {
                val src = buckets.remove(fromKey) ?: continue
                val dst = buckets[intoKey] ?: continue
                src.variants.forEach { (k, v) -> dst.variants[k] = (dst.variants[k] ?: 0) + v }
            }

            // 2. Contextual multi-word typo merging (grouped by word count & bounded to avoid O(N^2) on large ID/name sets)
            val nonCustomKeys = buckets.keys.filterNot { it.startsWith("custom:") }
            if (nonCustomKeys.size in 2..400) {
                val parent = nonCustomKeys.associateWith { it }.toMutableMap()
                fun findRoot(x: String): String {
                    var cur = x
                    while (parent[cur] != cur) {
                        parent[cur] = parent[parent[cur]]!!
                        cur = parent[cur]!!
                    }
                    return cur
                }

                val multiWordByCount = LinkedHashMap<Int, MutableList<Pair<String, List<String>>>>()
                for (key in nonCustomKeys) {
                    val words = key.split(' ')
                    if (words.size >= 2) {
                        multiWordByCount.getOrPut(words.size) { mutableListOf() }.add(key to words)
                    }
                }
                for (group in multiWordByCount.values) {
                    for (i in group.indices) {
                        val (keyA, wordsA) = group[i]
                        for (j in i + 1 until group.size) {
                            val (keyB, wordsB) = group[j]
                            if (areNearTypoPhrase(wordsA, wordsB)) {
                                val rA = findRoot(keyA)
                                val rB = findRoot(keyB)
                                if (rA != rB) {
                                    val scoreA = buckets[rA]?.variants?.values?.sum() ?: 0
                                    val scoreB = buckets[rB]?.variants?.values?.sum() ?: 0
                                    if (scoreA >= scoreB) parent[rB] = rA else parent[rA] = rB
                                }
                            }
                        }
                    }
                }

                val mergedBuckets = LinkedHashMap<String, MutableBucket>()
                for ((k, b) in buckets) {
                    if (k.startsWith("custom:")) {
                        mergedBuckets[k] = b
                    } else {
                        val root = findRoot(k)
                        val dst = mergedBuckets.getOrPut(root) { MutableBucket(key = root) }
                        b.variants.forEach { (vk, vv) -> dst.variants[vk] = (dst.variants[vk] ?: 0) + vv }
                    }
                }
                buckets.clear()
                buckets.putAll(mergedBuckets)
            }
        }

        val finalClusters = mutableListOf<ValueCluster>()
        val keyByNorm = HashMap<String, String>()
        val clusterByKey = HashMap<String, ValueCluster>()

        // Register custom aliases directly into keyByNorm too so label/key lookups match even if an alias wasn't in a filtered subset
        customLookup.forEach { (normAlias, pair) ->
            keyByNorm[normAlias] = pair.first
        }

        for ((canonicalKey, bucket) in buckets) {
            val bestLabel = bucket.forcedDisplayLabel ?: chooseRepresentativeLabel(bucket.variants)
            val total = bucket.variants.values.sum()
            val memberSet = buildSet {
                bucket.variants.keys.forEach { variant ->
                    val vLower = variant.lowercase(Locale.ROOT)
                    add(vLower)
                    keyByNorm[vLower] = canonicalKey
                    keyByNorm[canonicalSignature(variant, autoClubObvious = autoClubObvious)] = canonicalKey
                }
                keyByNorm[canonicalKey] = canonicalKey
                keyByNorm[canonicalSignature(bestLabel, autoClubObvious = autoClubObvious)] = canonicalKey
                keyByNorm[bestLabel.lowercase(Locale.ROOT)] = canonicalKey
            }
            val cluster = ValueCluster(
                canonicalKey = canonicalKey,
                displayLabel = bestLabel,
                totalCount = total,
                memberDisplayVariants = memberSet
            )
            finalClusters += cluster
            clusterByKey[canonicalKey] = cluster
        }

        if (emptyCount > 0) {
            val emptyCluster = ValueCluster(
                canonicalKey = FieldValueClusterIndex.EMPTY_BUCKET_KEY,
                displayLabel = "(Empty)",
                totalCount = emptyCount,
                memberDisplayVariants = setOf("(empty)")
            )
            finalClusters += emptyCluster
            clusterByKey[FieldValueClusterIndex.EMPTY_BUCKET_KEY] = emptyCluster
            keyByNorm["(empty)"] = FieldValueClusterIndex.EMPTY_BUCKET_KEY
        }

        return FieldValueClusterIndex(
            clusters = finalClusters,
            keyByNormalizedInput = keyByNorm,
            clusterByKey = clusterByKey,
            autoClubObvious = autoClubObvious
        )
    }

    /** Returns equivalent query variants (target label + aliases) from enabled custom rules for search expansion. */
    fun expandSearchVariantsForToken(
        token: String,
        customRules: List<CustomClubRule>
    ): List<String> {
        val clean = token.trim().lowercase(Locale.ROOT)
        if (clean.isEmpty() || customRules.isEmpty()) return listOf(token)
        val compact = clean.replace(NON_ALNUM_REGEX, "")
        val extras = LinkedHashSet<String>()
        extras += token
        for (rule in customRules) {
            if (!rule.enabled) continue
            val allTerms = listOf(rule.targetLabel) + rule.aliases
            val matchedRule = allTerms.any { term ->
                val tLow = term.trim().lowercase(Locale.ROOT)
                tLow == clean || tLow.replace(NON_ALNUM_REGEX, "") == compact
            }
            if (matchedRule) {
                allTerms.forEach { t ->
                    val trimmed = t.trim()
                    if (trimmed.isNotEmpty()) extras += trimmed
                }
            }
        }
        return extras.toList()
    }

    private fun chooseRepresentativeLabel(variants: Map<String, Int>): String {
        val hasCleanWithoutNoise = variants.keys.any { label ->
            val lastTok = label.lowercase(Locale.ROOT).split(NON_ALNUM_REGEX).lastOrNull { it.isNotEmpty() }
            lastTok !in TRAILING_NOISE_WORDS
        }
        val chosen = variants.entries.maxByOrNull { (label, freq) ->
            val lower = label.lowercase(Locale.ROOT)
            val tokens = lower.split(NON_ALNUM_REGEX).filter { it.isNotEmpty() }
            val contentCount = tokens.count { it !in TRAILING_NOISE_WORDS && it !in STOP_WORDS }
            var score = contentCount * 200
            if (tokens.none { it in KNOWN_MISSPELLINGS }) score += 50
            if (HONORIFIC_PERIOD_REGEX.containsMatchIn(label)) score += 30
            if (tokens.lastOrNull() !in TRAILING_NOISE_WORDS) score += 20
            score += min(freq, 100)
            score * 100 + label.trim().length.coerceAtMost(99)
        }?.key ?: return ""
        val cleaned = if (hasCleanWithoutNoise) {
            chosen.trim().replace(TRAILING_NOISE_SUFFIX_REGEX, "")
        } else {
            chosen
        }
        return JsonValueUtils.toTitleCase(cleaned)
    }

    private fun areNearTypoPhrase(wordsA: List<String>, wordsB: List<String>): Boolean {
        var differingWords = 0
        for (idx in wordsA.indices) {
            val a = wordsA[idx]
            val b = wordsB[idx]
            if (a == b) continue
            differingWords++
            if (differingWords > 1) return false
            if (a.length < 7 || b.length < 7) return false
            if (levenshteinDistance(a, b) > 2) return false
        }
        return differingWords == 1
    }

    private fun levenshteinDistance(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val cur = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = cur
            }
        }
        return dp[b.length]
    }
}
