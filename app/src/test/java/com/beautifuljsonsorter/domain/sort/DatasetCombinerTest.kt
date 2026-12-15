package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.domain.json.JsonDatasetParser
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DatasetCombinerTest {

    private val parser = JsonDatasetParser()

    @Test
    fun mergesMatchedPrimaryKeysAndPreservesConflictsWithPrefix() {
        val profilesJson = """
            {
              "1001": {
                "id_no": "01001",
                "full_name": "Aarav Sharma",
                "hostel": "Tagore Bhawan",
                "room_no": "12",
                "image_url": "https://private.local/1001.jpg"
              },
              "1002": {
                "id_no": "01002",
                "full_name": "Riya Verma",
                "hostel": "Saraswati Bhawan",
                "room_no": "18"
              }
            }
        """.trimIndent()

        val receiptsJson = """
            [
              {"changing_no": 64001, "student_id": "1001", "sem_year": "Sem 1", "total_fee": 42000, "full_name": "Aarav S"},
              {"changing_no": 64250, "student_id": "1001", "sem_year": "Sem 2", "total_fee": 45000, "full_name": "Aarav Sharma"},
              {"changing_no": 64999, "student_id": "9999", "sem_year": "Sem 1", "total_fee": 38000, "full_name": "Unmatched Student"}
            ]
        """.trimIndent()

        val profiles = parser.parse(profilesJson, "students.json")
        val receipts = parser.parse(receiptsJson, "receipts.json")

        val config = MergeConfig(
            primaryKeyField = "id_no",
            secondaryKeyField = "student_id",
            secondaryConflictPrefix = "receipt",
            joinMode = MergeJoinMode.MATCHED_ONLY,
            multiMatchStrategy = MultiMatchStrategy.EXPAND_PAIRS,
            ignoreCaseAndSpaces = true,
            normalizeLeadingZerosNumeric = true
        )

        val preview = DatasetCombiner.preview(profiles, receipts, config)
        assertEquals(1, preview.distinctMatchingKeys)
        assertEquals(2, preview.estimatedOutputCount)

        val result = DatasetCombiner.merge(profiles, receipts, config)
        assertEquals(2, result.outputRecordCount)
        val mergedDataset = parser.parse(result.mergedJson, "students_merged_receipts.json")
        assertEquals(2, mergedDataset.records.size)

        val sem1Row = mergedDataset.records.first { it.flatValues["sem_year"]?.asRawString() == "Sem 1" }
        assertEquals("Aarav Sharma", sem1Row.flatValues["full_name"]?.asRawString())
        assertEquals("Aarav S", sem1Row.flatValues["receipt_full_name"]?.asRawString())
        assertEquals("Tagore Bhawan", sem1Row.flatValues["hostel"]?.asRawString())
        assertEquals("https://private.local/1001.jpg", sem1Row.flatValues["image_url"]?.asRawString())
    }

    @Test
    fun respectsLeftAndFullOuterModesAndOneRowPerKeyFolding() {
        val primaryJson = """
            [
              {"id": "1", "name": "One", "city": ""},
              {"id": "2", "name": "Two", "city": "Shimla"}
            ]
        """.trimIndent()
        val secondaryJson = """
            [
              {"student_id": "1", "city": "Manali", "sem": "Sem 1"},
              {"student_id": "1", "city": "Manali", "sem": "Sem 2"},
              {"student_id": "3", "city": "Delhi", "sem": "Sem 1"}
            ]
        """.trimIndent()

        val p = parser.parse(primaryJson, "a.json")
        val s = parser.parse(secondaryJson, "b.json")

        val leftOnePerKey = DatasetCombiner.merge(
            p,
            s,
            MergeConfig(
                primaryKeyField = "id",
                secondaryKeyField = "student_id",
                secondaryConflictPrefix = "b",
                joinMode = MergeJoinMode.LEFT_ENRICH,
                multiMatchStrategy = MultiMatchStrategy.ONE_PER_KEY
            )
        )
        val leftParsed = parser.parse(leftOnePerKey.mergedJson, "left.json")
        assertEquals(2, leftParsed.records.size)
        val row1 = leftParsed.records.first { it.flatValues["id"]?.asRawString() == "1" }
        // Blank city in primary gets filled cleanly by matching secondary
        assertEquals("Manali", row1.flatValues["city"]?.asRawString())
        assertEquals("Sem 1", row1.flatValues["sem"]?.asRawString())
        assertEquals("Sem 2", row1.flatValues["b_2_sem"]?.asRawString())

        val outerExpanded = DatasetCombiner.merge(
            p,
            s,
            MergeConfig(
                primaryKeyField = "id",
                secondaryKeyField = "student_id",
                joinMode = MergeJoinMode.FULL_OUTER,
                multiMatchStrategy = MultiMatchStrategy.EXPAND_PAIRS
            )
        )
        val outerParsed = parser.parse(outerExpanded.mergedJson, "outer.json")
        assertEquals(4, outerParsed.records.size)
        assertTrue(outerParsed.records.any { it.flatValues["student_id"]?.asRawString() == "3" })
    }
}
