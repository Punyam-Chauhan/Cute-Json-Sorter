package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.FilterOperator
import com.beautifuljsonsorter.data.model.QuerySpec
import com.beautifuljsonsorter.data.model.SortDirection
import com.beautifuljsonsorter.data.model.SortRule
import com.beautifuljsonsorter.data.model.SortStrategy
import com.beautifuljsonsorter.domain.json.JsonDatasetParser
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import org.junit.Assert.assertEquals
import org.junit.Test

class RecordSorterAndFilterTest {

    private val parser = JsonDatasetParser()

    @Test
    fun sortsCommaNumbersNaturallyAndChronologically() {
        val raw = """
            [
              {"id": "1", "room": "T-21", "date": "03-10-2020 06:29:28 AM", "amount": "9,735.00", "dept": "CE"},
              {"id": "2", "room": "T-2", "date": "02-09-2020 12:00:00 AM", "amount": "67,105.00", "dept": "CSE"},
              {"id": "3", "room": "T-10", "date": "01-10-2020 01:28:05 PM", "amount": "19,664.00", "dept": "CE"}
            ]
        """.trimIndent()

        val ds = parser.parse(raw, "test.json")

        val byAmountAsc = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(
                hideEmptyRecords = false,
                sortRules = listOf(SortRule("amount", SortDirection.ASCENDING, SortStrategy.AUTO))
            ),
            imageField = null,
            highlightField = "amount"
        )
        assertEquals(listOf("1", "3", "2"), byAmountAsc.visibleRecords.map { it.flatValues["id"].asRawString() })

        val byRoomAsc = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(
                hideEmptyRecords = false,
                sortRules = listOf(SortRule("room", SortDirection.ASCENDING, SortStrategy.NATURAL_TEXT))
            ),
            imageField = null,
            highlightField = "amount"
        )
        assertEquals(listOf("2", "3", "1"), byRoomAsc.visibleRecords.map { it.flatValues["id"].asRawString() })

        val byDateAsc = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(
                hideEmptyRecords = false,
                sortRules = listOf(SortRule("date", SortDirection.ASCENDING, SortStrategy.DATE_TIME))
            ),
            imageField = null,
            highlightField = "amount"
        )
        assertEquals(listOf("2", "3", "1"), byDateAsc.visibleRecords.map { it.flatValues["id"].asRawString() })
    }

    @Test
    fun filtersNumericRangeAndComputesGroupSums() {
        val raw = """
            [
              {"id": "1", "dept": "CSE", "amount": "10,000.00"},
              {"id": "2", "dept": "CSE", "amount": "20,000.00"},
              {"id": "3", "dept": "ECE", "amount": "5,000.00"}
            ]
        """.trimIndent()
        val ds = parser.parse(raw, "test.json")

        val grouped = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(
                hideEmptyRecords = false,
                groupByField = "dept"
            ),
            imageField = null,
            highlightField = "amount"
        )
        assertEquals(2, grouped.groups.size)
        val cseGroup = grouped.groups.first { it.groupKey == "Cse" }
        assertEquals(30000.0, cseGroup.numericSum ?: 0.0, 0.01)

        val filtered = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(
                hideEmptyRecords = false,
                fieldFilters = listOf(
                    FieldFilter(
                        fieldPath = "amount",
                        operator = FilterOperator.NUMERIC_RANGE,
                        minNumeric = 15000.0
                    )
                )
            ),
            imageField = null,
            highlightField = "amount"
        )
        assertEquals(listOf("2"), filtered.visibleRecords.map { it.flatValues["id"].asRawString() })
    }

    @Test
    fun searchesValuesWithoutMatchingKeyNamesOrUrlOwnerPaths() {
        val raw = """
            {
              "10001": {
                "full_name": "Punyam Example",
                "advisor_name": "Dr. Rao",
                "image_url": "https://github.com/Punyam-Chauhan/ccfimages/blob/main/images/10001.jpeg"
              },
              "10002": {
                "full_name": "Meera Nair",
                "advisor_name": "Dr. Punyam Advisor",
                "image_url": "https://github.com/Punyam-Chauhan/ccfimages/blob/main/images/10002.jpeg"
              },
              "10003": {
                "full_name": "Aarav Verma",
                "advisor_name": "Dr. Mehta",
                "image_url": "https://github.com/Punyam-Chauhan/ccfimages/blob/main/images/10003.jpeg"
              }
            }
        """.trimIndent()
        val ds = parser.parse(raw, "students.json")

        val byPersonName = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(hideEmptyRecords = true, searchQuery = "Punyam"),
            imageField = ds.defaultRoles.imageField,
            highlightField = ds.defaultRoles.highlightField,
            titleField = ds.defaultRoles.titleField
        )
        // Must match 10001 (full_name) first and 10002 (advisor_name), NOT 10003 (only URL owner path)
        assertEquals(listOf("10001", "10002"), byPersonName.visibleRecords.map { it.recordKey })

        val byFieldKeyName = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(hideEmptyRecords = true, searchQuery = "full_name"),
            imageField = ds.defaultRoles.imageField,
            highlightField = ds.defaultRoles.highlightField,
            titleField = ds.defaultRoles.titleField
        )
        assertEquals(emptyList<String>(), byFieldKeyName.visibleRecords.map { it.recordKey })

        val byImageFileName = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = QuerySpec(hideEmptyRecords = true, searchQuery = "10003.jpeg"),
            imageField = ds.defaultRoles.imageField,
            highlightField = ds.defaultRoles.highlightField,
            titleField = ds.defaultRoles.titleField
        )
        assertEquals(listOf("10003"), byImageFileName.visibleRecords.map { it.recordKey })
    }
}
