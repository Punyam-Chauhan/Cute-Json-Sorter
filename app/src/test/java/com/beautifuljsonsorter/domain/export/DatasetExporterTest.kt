package com.beautifuljsonsorter.domain.export

import com.beautifuljsonsorter.domain.json.JsonDatasetParser
import org.junit.Assert.assertTrue
import org.junit.Test

class DatasetExporterTest {

    private val parser = JsonDatasetParser()

    @Test
    fun exportsKeyedMapAndCsvCorrectly() {
        val raw = """
            {
              "1001": {"name": "Alice, Jr.", "score": 95},
              "1002": {"name": "Bob", "score": 80}
            }
        """.trimIndent()
        val ds = parser.parse(raw, "map.json")

        val jsonOut = DatasetExporter.export(ds.records, ds.shape, ds.fields, ExportFormat.JSON_PRETTY)
        assertTrue(jsonOut.trimStart().startsWith("{"))
        assertTrue(jsonOut.contains("\"1001\""))

        val csvOut = DatasetExporter.export(ds.records, ds.shape, ds.fields, ExportFormat.CSV)
        assertTrue(csvOut.contains("\"Alice, Jr.\""))
    }
}
