package com.supmti.sos_application.features.map

import com.supmti.sos_application.core.network.ApiClient
import com.supmti.sos_application.core.network.SessionTokens
import com.supmti.sos_application.core.network.TokenStore
import com.supmti.sos_application.features.resources.ResourceApi
import java.util.UUID
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

class NearbyRepositoryTest {
    private val server = MockWebServer()
    private lateinit var client: ApiClient
    private lateinit var repository: NearbyRepository
    private val id = UUID.randomUUID()
    private val category = UUID.randomUUID()

    @Before fun setup() {
        server.start()
        val guest = object : TokenStore {
            override fun read(): SessionTokens? = null
            override fun write(tokens: SessionTokens) = error("Unexpected login")
            override fun clear() = Unit
        }
        client = ApiClient.createWithBaseUrl(guest, server.url("/api/v1/").toString())
        repository = NearbyRepository(client.createService(NearbyApi::class.java))
    }

    @After fun close() = server.close()

    private fun enqueue(content: String) {
        server.enqueue(MockResponse.Builder().body(
            """{"content":[$content],"page":{"page":0,"size":50,"totalElements":1,"totalPages":1,"hasNext":false}}"""
        ).build())
    }

    @Test fun guestRequestAndMarkerSelection() = runBlocking {
        enqueue("""{"id":"$id","name":"اختبار","coordinates":{"latitude":0,"longitude":1},
            "region":null,"city":null,"categories":[{"id":"$category"}],"distanceKm":0.45}""")
        val marker = repository.nearest(Coordinates(0.0, 1.0)).single()
        assertEquals(id, marker.resourceId)
        assertEquals("اختبار", marker.title)
        assertEquals(setOf(category), marker.categoryIds)
        assertEquals(0.45, marker.distanceKm!!, 0.0)
        val request = server.takeRequest()
        assertEquals("/api/v1/locations/nearby", request.url.encodedPath)
        assertEquals("distanceKm,asc", request.url.queryParameter("sort"))
        assertEquals("5.0", request.url.queryParameter("radiusKm"))
        assertEquals("1.0", request.url.queryParameter("longitude"))
        assertEquals("0.0", request.url.queryParameter("latitude"))
        assertEquals("fr-MA", request.headers["Accept-Language"])
        assertNull(request.headers["Authorization"])
        assertNull(request.url.queryParameter("locale"))
        assertEquals(id, MapOverlay().replace(listOf(marker)).select(id).selected?.resourceId)
    }

    @Test fun skipsMissingOrInvalidCoordinatesAndInvalidIds() = runBlocking {
        enqueue("""{"id":"$id","name":"A","coordinates":null},
            {"id":"bad","name":"B","coordinates":{"latitude":0,"longitude":0}},
            {"id":"$id","name":"C","coordinates":{"latitude":91,"longitude":0}}""")
        assertTrue(repository.nearest(Coordinates(0.0, 0.0)).isEmpty())
    }

    @Test fun nullableDistanceAndFilter() = runBlocking {
        enqueue("""{"id":"$id","name":"A","coordinates":{"latitude":0,"longitude":0},"distanceKm":null}""")
        val result = repository.nearest(Coordinates(0.0, 0.0), MapFilters(category, 2.0))
        assertNull(result.single().distanceKm)
        val url = server.takeRequest().url
        assertEquals(category.toString(), url.queryParameter("categoryId"))
        assertEquals("2.0", url.queryParameter("radiusKm"))
    }

    @Test fun noResultsAndFailureAreDistinct() = runBlocking {
        enqueue("")
        assertTrue(repository.nearest(Coordinates(0.0, 0.0)).isEmpty())
        server.enqueue(MockResponse.Builder().code(503).build())
        val failure = runCatching { repository.nearest(Coordinates(0.0, 0.0)) }.exceptionOrNull()
        assertEquals(503, (failure as HttpException).code())
    }

    @Test fun detailUsesTheSameIdentifier() = runBlocking {
        server.enqueue(MockResponse.Builder().body("""{"id":"$id","name":"Test","coordinates":null}""").build())
        val detail = client.createService(ResourceApi::class.java).getResourceDetail(id.toString())
        assertEquals(id.toString(), detail.id)
        assertEquals("/api/v1/resources/$id", server.takeRequest().url.encodedPath)
    }
}
