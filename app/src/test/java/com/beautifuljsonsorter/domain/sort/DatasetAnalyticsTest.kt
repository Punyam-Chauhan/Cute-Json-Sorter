package com.beautifuljsonsorter.domain.sort

import com.beautifuljsonsorter.data.model.FieldFilter
import com.beautifuljsonsorter.data.model.FilterOperator
import com.beautifuljsonsorter.data.model.QuerySpec
import com.beautifuljsonsorter.domain.json.JsonDatasetParser
import com.beautifuljsonsorter.domain.json.JsonValueUtils.asRawString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DatasetAnalyticsTest {

    private val parser = JsonDatasetParser()

    private val sampleReceiptsJson = """
        [
          {
            "lblReceiptNo": 10,
            "receipt_no": "10",
            "student_id": "10001",
            "batch": "2021",
            "programme": "Dance",
            "student_name": "Student One",
            "sem_year": "III SEMESTER",
            "transaction_date": "01-08-2022 10:00:00 AM",
            "fields": {
              "Particulars": "Amount",
              "Tuition Fee": "10,000.00",
              "Hostel Fee": "2,000.00"
            },
            "final_value": "12,000.00"
          },
          {
            "lblReceiptNo": 11,
            "receipt_no": null,
            "student_id": null,
            "batch": null,
            "programme": null,
            "student_name": null,
            "sem_year": null,
            "transaction_date": null,
            "fields": {
              "Particulars": "Amount"
            },
            "final_value": "0.00"
          },
          {
            "lblReceiptNo": 1,
            "receipt_no": "1",
            "student_id": "10001",
            "batch": "2021",
            "programme": "Dance",
            "student_name": "Student One",
            "sem_year": "I SEMESTER",
            "transaction_date": "01-08-2021 09:00:00 AM",
            "fields": {
              "Particulars": "Amount",
              "Tuition Fee": "9,500.00",
              "Library Fee": "500.00"
            },
            "final_value": "10,000.00"
          },
          {
            "lblReceiptNo": 5,
            "receipt_no": "5",
            "student_id": "10001",
            "batch": "2021",
            "programme": "Dance",
            "student_name": "Student One",
            "sem_year": "II SEMESTER",
            "transaction_date": "10-01-2022 11:00:00 AM",
            "fields": {
              "Particulars": "Amount",
              "Tuition Fee": "10,000.00",
              "Hostel Fee": "1,500.00"
            },
            "final_value": "11,500.00"
          },
          {
            "lblReceiptNo": 7,
            "receipt_no": "7",
            "student_id": "10002",
            "batch": "2021",
            "programme": "Dance",
            "student_name": "Student Two",
            "sem_year": "II SEMESTER",
            "transaction_date": "12-01-2022 01:00:00 PM",
            "fields": {
              "Particulars": "Amount",
              "Tuition Fee": "10,000.00"
            },
            "final_value": "10,000.00"
          },
          {
            "lblReceiptNo": 8,
            "receipt_no": "8",
            "student_id": "10003",
            "batch": "2022",
            "programme": "Music",
            "student_name": "Student Three",
            "sem_year": "II SEMESTER",
            "transaction_date": "15-01-2022 02:00:00 PM",
            "fields": {
              "Particulars": "Amount",
              "Tuition Fee": "8,000.00"
            },
            "final_value": "8,000.00"
          }
        ]
    """.trimIndent()

    @Test
    fun computesConsolidatedInsightsWithBreakdownOrdering() {
        val ds = parser.parse(sampleReceiptsJson, "data.json")
        val insights = DatasetAnalytics.computeInsights(
            records = ds.records,
            fields = ds.fields,
            roles = ds.defaultRoles,
            totalDatasetCount = ds.records.size,
            emptyDatasetCount = ds.emptyRecordCount
        )

        assertEquals(6, insights.totalRecordCount)
        assertEquals(5, insights.nonEmptyRecordCount)
        assertEquals(1, insights.emptyRecordCount)
        assertEquals("student_id", insights.identityFieldPath)
        assertEquals(3, insights.uniqueIdentityCount)
        assertEquals(1, insights.repeatedIdentityCount)
        assertEquals("final_value", insights.numericFieldPath)
        assertEquals(51500.0, insights.numericTotal ?: 0.0, 0.01)

        val topRepeated = insights.topRepeatedIdentities.first()
        assertEquals("10001", topRepeated.identityValue)
        assertEquals(3, topRepeated.recordCount)
        assertEquals(33500.0, topRepeated.numericTotal ?: 0.0, 0.01)
        assertEquals(listOf("I Semester", "II Semester", "III Semester"), topRepeated.distinctContextLabels)

        val semBreakdown = insights.breakdowns.firstOrNull { it.fieldPath == "sem_year" }
        assertNotNull(semBreakdown)
        assertEquals(
            listOf("I Semester", "II Semester", "III Semester"),
            semBreakdown!!.items.map { it.value }
        )

        val progBreakdown = insights.breakdowns.firstOrNull { it.fieldPath == "programme" }
        assertNotNull(progBreakdown)
        val danceItem = progBreakdown!!.items.first { it.value == "Dance" }
        assertEquals(4, danceItem.recordCount)
        assertEquals(2, danceItem.uniqueIdentityCount)
        assertEquals(43500.0, danceItem.numericSum ?: 0.0, 0.01)
    }

    @Test
    fun buildsChronologicalIdentityHistoryAndCumulativeItems() {
        val ds = parser.parse(sampleReceiptsJson, "data.json")
        val history = DatasetAnalytics.buildIdentityHistory(
            allRecords = ds.records,
            fields = ds.fields,
            roles = ds.defaultRoles,
            identityValue = "10001"
        )

        assertNotNull(history)
        assertEquals("Student One", history!!.displayName)
        assertEquals(listOf("I SEMESTER", "II SEMESTER", "III SEMESTER"), history.records.map { it.flatValues["sem_year"].asRawString() })
        assertEquals(33500.0, history.numericTotal ?: 0.0, 0.01)

        val totalsMap = history.nestedItemTotals.toMap()
        assertEquals(29500.0, totalsMap["Tuition Fee"] ?: 0.0, 0.01)
        assertEquals(3500.0, totalsMap["Hostel Fee"] ?: 0.0, 0.01)
        assertEquals(500.0, totalsMap["Library Fee"] ?: 0.0, 0.01)
        assertFalse(totalsMap.containsKey("Particulars"))
    }

    @Test
    fun supportsMultiFieldFilterProgrammeBatchAndSemesterTogether() {
        val ds = parser.parse(sampleReceiptsJson, "data.json")
        val query = QuerySpec(
            hideEmptyRecords = true,
            fieldFilters = listOf(
                FieldFilter("programme", FilterOperator.IN_VALUES, setOf("Dance")),
                FieldFilter("batch", FilterOperator.IN_VALUES, setOf("2021")),
                FieldFilter("sem_year", FilterOperator.IN_VALUES, setOf("II SEMESTER"))
            )
        )

        val processed = RecordSorterAndFilter.process(
            records = ds.records,
            fields = ds.fields,
            query = query,
            imageField = ds.defaultRoles.imageField,
            highlightField = ds.defaultRoles.highlightField
        )

        assertEquals(
            listOf("10001", "10002"),
            processed.visibleRecords.map { it.flatValues["student_id"].asRawString() }
        )
        assertTrue(query.fieldFilters[0].shortDescription().contains("Dance"))
    }

    @Test
    fun identifiesRoommatesRequiringMatchingHostelRoomBatchAndYear() {
        val hostelJson = """
            {
              "10001": {
                "full_name": "Student One",
                "id_no": "10001",
                "hostel": "saraswati bhawan",
                "room_no": "12",
                "batch": "2025",
                "year_of_study": "I st - Year"
              },
              "10002": {
                "full_name": "Roomie Match",
                "id_no": "10002",
                "hostel": "Saraswati Bhawan",
                "room_no": "012",
                "batch": "2025",
                "year_of_study": "1st Year"
              },
              "10003": {
                "full_name": "Different Batch",
                "id_no": "10003",
                "hostel": "Saraswati Bhawan",
                "room_no": "12",
                "batch": "2024",
                "year_of_study": "1st Year"
              },
              "10004": {
                "full_name": "Different Year",
                "id_no": "10004",
                "hostel": "Saraswati Bhawan",
                "room_no": "12",
                "batch": "2025",
                "year_of_study": "2nd Year"
              },
              "10005": {
                "full_name": "Day Scholar A",
                "id_no": "10005",
                "hostel": "Day Scholar",
                "room_no": "NA",
                "batch": "2025",
                "year_of_study": "1st Year"
              }
            }
        """.trimIndent()

        val ds = parser.parse(hostelJson, "students.json")
        val target = ds.records.first { it.recordKey == "10001" }
        val result = DatasetAnalytics.findRoommates(
            targetRecord = target,
            targetRoles = ds.defaultRoles,
            activeRecords = ds.records,
            activeFields = ds.fields
        )

        assertNotNull(result)
        assertEquals("Saraswati Bhawan", result!!.hostelLabel)
        assertEquals("12", result.roomLabel)
        assertEquals(listOf("10002"), result.roommates.map { it.studentId })

        val dayScholar = ds.records.first { it.recordKey == "10005" }
        assertNull(
            DatasetAnalytics.findRoommates(
                targetRecord = dayScholar,
                targetRoles = ds.defaultRoles,
                activeRecords = ds.records,
                activeFields = ds.fields
            )
        )

        // Receipts dataset without hostel/room stays isolated and does not query companion datasets
        val receiptsDs = parser.parse(sampleReceiptsJson, "data.json")
        val receiptTarget = receiptsDs.records.first { it.flatValues["student_id"].asRawString() == "10001" }
        assertNull(
            DatasetAnalytics.findRoommates(
                targetRecord = receiptTarget,
                targetRoles = receiptsDs.defaultRoles,
                activeRecords = receiptsDs.records,
                activeFields = receiptsDs.fields
            )
        )
    }

    @Test
    fun matchesBipinRawatTRoomsWithTagoreRoomsOnlyWhenBipinHasT() {
        val bipinTagoreJson = """
            {
              "1": {"full_name": "Bipin T User", "id_no": "1", "hostel": "Bipin Rawat Bhawan", "room_no": "T12", "batch": "2025", "year_of_study": "1st Year"},
              "2": {"full_name": "Tagore Plain User", "id_no": "2", "hostel": "Tagore Bhawan", "room_no": "12", "batch": "2025", "year_of_study": "1st Year"},
              "3": {"full_name": "Tagore T User", "id_no": "3", "hostel": "Tagore Bhawan", "room_no": "T-12", "batch": "2025", "year_of_study": "1st Year"},
              "4": {"full_name": "Bipin NonT User", "id_no": "4", "hostel": "Bipin Rawat Bhawan", "room_no": "12", "batch": "2025", "year_of_study": "1st Year"},
              "5": {"full_name": "Bipin NonT Roomie", "id_no": "5", "hostel": "Bipin Rawat Bhawan", "room_no": "12", "batch": "2025", "year_of_study": "1st Year"},
              "6": {"full_name": "Tagore Different Year", "id_no": "6", "hostel": "Tagore Bhawan", "room_no": "12", "batch": "2025", "year_of_study": "2nd Year"}
            }
        """.trimIndent()

        val ds = parser.parse(bipinTagoreJson, "students.json")

        // Bipin T12 matches Tagore 12 & Tagore T-12 (NOT Bipin plain 12, NOT Tagore 2nd Year)
        val bipinT = ds.records.first { it.recordKey == "1" }
        val bipinTMatch = DatasetAnalytics.findRoommates(bipinT, ds.defaultRoles, ds.records, ds.fields)!!
        assertEquals(listOf("2", "3"), bipinTMatch.roommates.mapNotNull { it.studentId }.sorted())

        // Tagore 12 matches Bipin T12 & Tagore T-12 (NOT Bipin plain 12)
        val tagorePlain = ds.records.first { it.recordKey == "2" }
        val tagoreMatch = DatasetAnalytics.findRoommates(tagorePlain, ds.defaultRoles, ds.records, ds.fields)!!
        assertEquals(listOf("1", "3"), tagoreMatch.roommates.mapNotNull { it.studentId }.sorted())

        // Bipin non-T room 12 ONLY matches Bipin non-T room 12 (NOT Tagore 12 or T-12 or Bipin T12)
        val bipinPlain = ds.records.first { it.recordKey == "4" }
        val bipinPlainMatch = DatasetAnalytics.findRoommates(bipinPlain, ds.defaultRoles, ds.records, ds.fields)!!
        assertEquals(listOf("5"), bipinPlainMatch.roommates.mapNotNull { it.studentId })
    }
}
