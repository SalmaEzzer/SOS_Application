package com.supmti.sos_application.features.resources

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ResourceDtoTest {
    @Test
    fun testResourceSummaryDtoNullability() {
        val json = """
            {
                "id": "123e4567-e89b-12d3-a456-426614174000",
                "name": "Test Resource",
                "description": null,
                "categories": [],
                "city": null,
                "region": null,
                "coordinates": null,
                "distanceKm": null,
                "publicationStatus": "PUBLISHED",
                "verificationStatus": "VERIFIED",
                "feeStatus": "FREE",
                "contacts": [],
                "openingHours": [],
                "updatedAt": "2026-12-18T00:00:00Z"
            }
        """.trimIndent()

        val gson = Gson()
        val dto = gson.fromJson(json, ResourceSummaryDto::class.java)

        assertEquals("123e4567-e89b-12d3-a456-426614174000", dto.id)
        assertEquals("Test Resource", dto.name)
        assertNull(dto.city)
        assertNull(dto.region)
        assertNull(dto.coordinates)
        assertNull(dto.distanceKm)
    }
}
