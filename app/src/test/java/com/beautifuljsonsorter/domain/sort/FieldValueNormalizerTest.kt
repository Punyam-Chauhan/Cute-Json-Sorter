package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.data.model.CustomClubRule
import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.FilterOperator
import com.beautifuljsonsorter.data.model.QuerySpec
import com.beautifuljsonsorter.domain.json.JsonDatasetParser
import com.beautifuljsonsorter.domain.json.JsonValueUtils
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asDisplayString
import org.junit.Assert.assertEquals
import org.junit.Test

class FieldValueNormalizerTest {

    private val parser = JsonDatasetParser()

    @Test
    fun formatsFieldsAndLabelsInConsistentTitleCase() {
        assertEquals("Anshika Sharma", JsonValueUtils.toTitleCase("ANSHIKA SHARMA"))
        assertEquals("Aditya Mehta", JsonValueUtils.toTitleCase("aditya mehta"))
        assertEquals("Dr. Jalaj", JsonValueUtils.toTitleCase("dr.jalaj"))
        assertEquals("Dr. Jalaj", JsonValueUtils.toTitleCase("dr. jalaj"))
        assertEquals("III Semester", JsonValueUtils.toTitleCase("III SEMESTER"))
        assertEquals("aarav@example.invalid", JsonValueUtils.toTitleCase("aarav@example.invalid"))
        assertEquals("https://example.com/A/b.jpeg", JsonValueUtils.toTitleCase("https://example.com/A/b.jpeg"))

        assertEquals("Receipt No", JsonValueUtils.prettifyFieldName("lblReceiptNo"))
        assertEquals("Sem Year", JsonValueUtils.prettifyFieldName("lblSemYear"))
        assertEquals("Student Id", JsonValueUtils.prettifyFieldName("student_id"))
    }

    @Test
    fun clubsAdvisorPunctuationVariantsAndDepartmentAbbreviations() {
        val raw = """
            [
              {"id": "1", "full_name": "ALICE ONE", "advisor": "dr jalaj", "department": "ECE"},
              {"id": "2", "full_name": "bob two", "advisor": "Dr. Jalaj", "department": "electronics and communication enginnering"},
              {"id": "3", "full_name": "CHARLIE THREE", "advisor": "DR.  JALAJ", "department": "Electronics & Communication Engineering"},
              {"id": "4", "full_name": "diana four", "advisor": "Dr. Aastha Verma mam", "department": "CE"},
              {"id": "5", "full_name": "ethan five", "advisor": "dr aastha verma", "department": "Civil Engineering"}
            ]
        """.trimIndent()

        val ds = parser.parse(raw, "students.json")

        // All card display titles in Title Case
        assertEquals(
            listOf("Alice One", "Bob Two", "Charlie Three", "Diana Four", "Ethan Five"),
            ds.records.map { it.flatValues["full_name"].asDisplayString() }
        )

        // Advisor clubbing: 3x Dr. Jalaj + 2x Dr. Aastha Verma
        val advisorFacets = RecordSorterAndFilter.computeFacetCounts(ds.records, "advisor")
        assertEquals(2, advisorFacets.size)
        assertEquals("Dr. Jalaj" to 3, advisorFacets[0])
        assertEquals("Dr. Aastha Verma" to 2, advisorFacets[1])

        // Department clubbing: ECE + enginnering typo + full form -> 1 cluster; CE + Civil Engineering -> 1 cluster
        val deptFacets = RecordSorterAndFilter.computeFacetCounts(ds.records, "department")
        assertEquals(2, deptFacets.size)
        assertEquals("Electronics & Communication Engineering" to 3, deptFacets[0])
        assertEquals("Civil Engineering" to 2, deptFacets[1])

        // Filtering by canonical label matches all raw/typo/abbreviation rows
        val filtered = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(
                hideEmptyRecords = false,
                fieldFilters = listOf(
                    FieldFilter("department", FilterOperator.IN_VALUES, setOf("Electronics & Communication Engineering"))
                ),
                groupByField = "advisor"
            ),
            imageField = null,
            highlightField = null
        )
        assertEquals(3, filtered.visibleRecords.size)
        assertEquals(1, filtered.groups.size)
        assertEquals("Dr. Jalaj", filtered.groups[0].groupKey)
    }

    @Test
    fun clubsNoSpaceDotHonorificBareNameAndUserCustomRules() {
        val raw = """
            [
              {"id": "1", "advisor": "dr.jalaj", "name": "cn"},
              {"id": "2", "advisor": "jalaj", "name": "Chetan Negi"},
              {"id": "3", "advisor": "Dr. Jalaj", "name": "c. negi"},
              {"id": "4", "advisor": "Dr. Rao", "name": "Someone Else"}
            ]
        """.trimIndent()

        val ds = parser.parse(raw, "students.json")

        // "dr.jalaj", "jalaj", and "Dr. Jalaj" must all club into "Dr. Jalaj" automatically
        val advisorFacets = RecordSorterAndFilter.computeFacetCounts(ds.records, "advisor")
        assertEquals(listOf("Dr. Jalaj" to 3, "Dr. Rao" to 1), advisorFacets)

        // Without custom rule, "Cn", "C. Negi", and "Chetan Negi" remain separate
        val withoutRule = RecordSorterAndFilter.computeFacetCounts(ds.records, "name")
        assertEquals(4, withoutRule.size)

        // Adding custom rule "cn, c. negi -> Chetan Negi" clubs them together in facets, groups, and search
        val rules = listOf(CustomClubRule(id = "r1", targetLabel = "Chetan Negi", aliases = listOf("cn", "c. negi")))
        val withRuleFacets = RecordSorterAndFilter.computeFacetCounts(
            records = ds.records,
            fieldPath = "name",
            customClubRules = rules
        )
        assertEquals(listOf("Chetan Negi" to 3, "Someone Else" to 1), withRuleFacets)

        val searchByCn = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(hideEmptyRecords = false, searchQuery = "cn"),
            imageField = null,
            highlightField = null,
            customClubRules = rules
        )
        assertEquals(listOf("1", "2", "3"), searchByCn.visibleRecords.map { it.flatValues["id"].asDisplayString() })
    }
}
