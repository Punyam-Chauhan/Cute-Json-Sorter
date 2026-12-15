package com.beautifuljsonsorter.domain.image

import com.beautifuljsonsorter.data.model.CardRoleConfig
import com.beautifuljsonsorter.data.model.ImageSourceMode
import com.beautifuljsonsorter.data.model.JsonRecord
import com.beautifuljsonsorter.data.model.PrivateImageServerConfig
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ImageUrlResolverTest {

    private fun sampleStudentRecord(): JsonRecord {
        val url = "https://github.com/Punyam-Chauhan/ccfimages/blob/main/images/63685.jpeg"
        return JsonRecord(
            internalId = "1",
            originalIndex = 0,
            recordKey = "63685",
            rawObject = JsonObject(
                mapOf(
                    "id_no" to JsonPrimitive("63684"),
                    "image_url" to JsonPrimitive(url)
                )
            ),
            flatValues = mapOf(
                "_key" to JsonPrimitive("63685"),
                "id_no" to JsonPrimitive("63684"),
                "image_url" to JsonPrimitive(url)
            ),
            isEmptySkeleton = false
        )
    }

    @Test
    fun blocksWhenImagesDisabled() {
        val resolved = ImageUrlResolver.resolve(
            record = sampleStudentRecord(),
            roles = CardRoleConfig(imageField = "image_url"),
            config = PrivateImageServerConfig(imagesEnabled = false)
        )
        assertNull(resolved.url)
        assertNotNull(resolved.blockReason)
    }

    @Test
    fun rewritesGithubBlobToRawInDirectMode() {
        val resolved = ImageUrlResolver.resolve(
            record = sampleStudentRecord(),
            roles = CardRoleConfig(imageField = "image_url"),
            config = PrivateImageServerConfig(
                imagesEnabled = true,
                sourceMode = ImageSourceMode.JSON_URL_DIRECT,
                rewriteGithubBlobToRaw = true
            )
        )
        assertEquals(
            "https://raw.githubusercontent.com/Punyam-Chauhan/ccfimages/main/images/63685.jpeg",
            resolved.url
        )
    }

    @Test
    fun overridesBaseUrlAndSupportsTemplateForReceiptsWithoutImageUrl() {
        val studentResolved = ImageUrlResolver.resolve(
            record = sampleStudentRecord(),
            roles = CardRoleConfig(imageField = "image_url"),
            config = PrivateImageServerConfig(
                imagesEnabled = true,
                sourceMode = ImageSourceMode.BASE_URL_OVERRIDE,
                baseUrl = "https://private.example.com/photos/"
            )
        )
        assertEquals("https://private.example.com/photos/63685.jpeg", studentResolved.url)

        val receiptRecord = JsonRecord(
            internalId = "r1",
            originalIndex = 0,
            recordKey = null,
            rawObject = JsonObject(mapOf("student_id" to JsonPrimitive("55694"))),
            flatValues = mapOf("student_id" to JsonPrimitive("55694")),
            isEmptySkeleton = false
        )
        val receiptResolved = ImageUrlResolver.resolve(
            record = receiptRecord,
            roles = CardRoleConfig(imageField = null),
            config = PrivateImageServerConfig(
                imagesEnabled = true,
                sourceMode = ImageSourceMode.URL_TEMPLATE,
                baseUrl = "http://192.168.1.10:8080/images",
                urlTemplate = "{baseUrl}/{student_id}.{ext}",
                defaultExtension = "jpeg",
                allowCleartextHttp = true
            )
        )
        assertEquals("http://192.168.1.10:8080/images/55694.jpeg", receiptResolved.url)
    }

    @Test
    fun blocksCleartextHttpWhenDisabled() {
        val resolved = ImageUrlResolver.resolve(
            record = sampleStudentRecord(),
            roles = CardRoleConfig(imageField = "image_url"),
            config = PrivateImageServerConfig(
                imagesEnabled = true,
                sourceMode = ImageSourceMode.BASE_URL_OVERRIDE,
                baseUrl = "http://192.168.1.10:8080/images",
                allowCleartextHttp = false
            )
        )
        assertNull(resolved.url)
        assertNotNull(resolved.blockReason)
    }
}
