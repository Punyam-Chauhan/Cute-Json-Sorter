package com.beautifuljsonsorter.domain.json

import com.beautifuljsonsorter.data.model.DatasetShape
import com.beautifuljsonsorter.data.model.FieldType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonDatasetParserTest {

    private val parser = JsonDatasetParser()

    @Test
    fun parsesKeyedObjectMapAndDetectsEmptySkeletons() {
        val raw = """
            {
              "10001": {
                "full_name": "Aarav Verma",
                "id_no": "10001",
                "department": "Computer Engineering",
                "email": "aarav@example.invalid",
                "image_url": "https://github.com/example/repo/blob/main/images/10001.jpeg"
              },
              "10002": {
                "full_name": null,
                "id_no": null,
                "department": null,
                "email": null,
                "image_url": null
              }
            }
        """.trimIndent()

        val ds = parser.parse(raw, "students.json")
        assertEquals(DatasetShape.KEYED_OBJECT_MAP, ds.shape)
        assertEquals(2, ds.records.size)
        assertEquals(1, ds.emptyRecordCount)
        assertEquals("10001", ds.records[0].recordKey)
        assertFalse(ds.records[0].isEmptySkeleton)
        assertTrue(ds.records[1].isEmptySkeleton)
        assertEquals("full_name", ds.defaultRoles.titleField)
        assertEquals("_key", ds.defaultRoles.badgeField)
        assertEquals("image_url", ds.defaultRoles.imageField)

        val imageField = ds.fields.first { it.path == "image_url" }
        assertEquals(FieldType.IMAGE_URL, imageField.inferredType)
    }

    @Test
    fun parsesArrayWithNestedFieldsAndZeroShellReceipts() {
        val raw = """
            [
              {
                "lblReceiptNo": 1,
                "receipt_no": "1",
                "student_id": "55694",
                "student_name": "ANSHIKA SAMPLE",
                "transaction_date": "02-09-2020 12:00:00 AM",
                "fields": {
                  "Particulars": "Amount",
                  "Tuition Fee": "7399.00"
                },
                "final_value": "19,664.00"
              },
              {
                "lblReceiptNo": 80,
                "receipt_no": null,
                "student_id": null,
                "student_name": null,
                "transaction_date": null,
                "fields": {
                  "Particulars": "Amount"
                },
                "final_value": "0.00"
              }
            ]
        """.trimIndent()

        val ds = parser.parse(raw, "receipts.json")
        assertEquals(DatasetShape.ARRAY_OF_OBJECTS, ds.shape)
        assertEquals(2, ds.records.size)
        assertEquals(1, ds.emptyRecordCount)
        assertTrue(ds.records[1].isEmptySkeleton)
        assertEquals("student_name", ds.defaultRoles.titleField)
        assertEquals("final_value", ds.defaultRoles.highlightField)
        assertTrue(ds.fields.any { it.path == "fields.Tuition Fee" })
        assertEquals(FieldType.DATE_TIME, ds.fields.first { it.path == "transaction_date" }.inferredType)
    }

    @Test
    fun parsesWrappedCollectionAndNdjson() {
        val wrapped = """
            {
              "status": "ok",
              "count": 2,
              "records": [
                {"id": "1", "name": "Alpha"},
                {"id": "2", "name": "Beta"}
              ]
            }
        """.trimIndent()
        val dsWrapped = parser.parse(wrapped, "wrapped.json")
        assertEquals(DatasetShape.WRAPPED_COLLECTION, dsWrapped.shape)
        assertEquals("records", dsWrapped.wrappedRootKey)
        assertEquals(2, dsWrapped.records.size)

        val ndjson = """
            {"id": 10, "name": "Line One"}
            {"id": 20, "name": "Line Two"}
        """.trimIndent()
        val dsNdjson = parser.parse(ndjson, "data.jsonl")
        assertEquals(DatasetShape.NDJSON, dsNdjson.shape)
        assertEquals(2, dsNdjson.records.size)
    }
}
