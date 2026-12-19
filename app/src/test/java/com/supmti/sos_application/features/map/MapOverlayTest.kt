package com.supmti.sos_application.features.map

import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class MapOverlayTest {
    @Test fun mapTransportRejectsAccountHeadersAndCleartext() {
        val style = okhttp3.Request.Builder().url(MapConfig.LIBERTY_STYLE).build()
        assertSame(okhttp3.CookieJar.NO_COOKIES, TileTransport.client.cookieJar)
        assertTrue(TileTransport.anonymous(style))
        for (header in listOf("Authorization", "cookie")) {
            assertFalse(TileTransport.anonymous(style.newBuilder().header(header, "test").build()))
        }
        assertFalse(TileTransport.anonymous(style.newBuilder().url("http://example.invalid/").build()))
    }

    private val category = UUID.randomUUID()
    private val point = Coordinates(0.0, 0.0)
    private val a = MapMarker(UUID.randomUUID(), point, "A", setOf(category), 0.1)
    private val b = MapMarker(UUID.randomUUID(), point, "B")
    private val overlay = MapOverlay().replace(listOf(a, a, b))

    @Test fun overviewIsNotUserPosition() {
        val state = MapUiState()
        assertEquals(PositionState.Idle, state.position)
        assertNull(state.area)
        assertTrue(MapConfig.initialCenter.valid())
        assertEquals(MapAvailability.NOT_INTEGRATED, state.overlay.availability)
        assertTrue(state.overlay.visible.isEmpty())
    }

    @Test fun publicStyleHasNoQueryOrCredentials() {
        val url = java.net.URI(MapConfig.LIBERTY_STYLE)
        assertEquals("https", url.scheme)
        assertEquals("tiles.openfreemap.org", url.host)
        assertEquals("/styles/liberty", url.path)
        assertNull(url.userInfo)
        assertNull(url.query)
        assertEquals(3, MapConfig.attribution.size)
    }

    @Test fun loadingOfflineFailureAndRecoveryKeepManualArea() {
        val area = ManualArea("Test", null)
        var state = MapUiState(area = area, position = PositionState.Denied)
        for (status in listOf(MapAvailability.LOADING, MapAvailability.OFFLINE, MapAvailability.FAILED,
            MapAvailability.LOADING, MapAvailability.READY)) {
            state = state.copy(overlay = state.overlay.status(status))
            assertEquals(status, state.overlay.availability)
            assertSame(area, state.area)
            assertEquals(PositionState.Denied, state.position)
        }
    }

    @Test fun onlyVisibleMarkersCanBeSelected() {
        assertEquals(listOf(a, b), overlay.visible)
        assertSame(a, overlay.select(a.resourceId).selected)
        assertNull(overlay.select(UUID.randomUUID()).selected)
        assertNull(overlay.select(a.resourceId).select(null).selected)
        assertNull(overlay.select(a.resourceId).replace(listOf(b)).selected)
    }

    @Test fun categoryAndInclusiveRadiusClearHiddenSelection() {
        val filtered = overlay.select(b.resourceId).filter(MapFilters(category, 0.1))
        assertEquals(listOf(a), filtered.visible)
        assertNull(filtered.selected)
        assertNull(filtered.select(b.resourceId).selected)
        assertTrue(overlay.filter(MapFilters(UUID.randomUUID())).visible.isEmpty())
        assertEquals(listOf(a), overlay.filter(MapFilters(radiusKm = 100.0)).visible)
        assertTrue(overlay.replace(listOf(MapMarker(UUID.randomUUID(), point, "C", distanceKm = 1.1)))
            .filter(MapFilters(radiusKm = 1.0)).visible.isEmpty())
    }

    @Test fun rejectInvalidFiltersAndMarkers() {
        for (r in listOf(0.09, 100.01, Double.NaN)) {
            assertThrows(IllegalArgumentException::class.java) { MapFilters(radiusKm = r) }
        }
        assertThrows(IllegalArgumentException::class.java) { MapMarker(a.resourceId, point, "A", distanceKm = -1.0) }
        assertThrows(IllegalArgumentException::class.java) { MapMarker(a.resourceId, Coordinates(91.0, 1.0), "A") }
    }

    @Test fun destinationOnlyWithoutGpsOrAccount() {
        val requests = mutableListOf<String>()
        val launcher = ExternalDirectionsLauncher { requests.add(it) }
        assertTrue(requests.isEmpty())
        assertEquals(DestinationResult.OPEN_REQUESTED, launcher.openDestination(Coordinates(1e-6, -180.0)))
        assertEquals(listOf("geo:0.000001,-180?q=0.000001,-180"), requests)
        assertEquals(DestinationResult.OPEN_REQUESTED, launcher.openDestination(Coordinates(-90.0, 180.0)))
        assertEquals(DestinationResult.OPEN_REQUESTED, launcher.openDestination(Coordinates(90.0, 0.0)))
    }

    @Test fun invalidDestinationsNeverLeaveApp() {
        val launcher = ExternalDirectionsLauncher { fail("No intent expected") }
        for (bad in listOf(Coordinates(Double.NaN, 0.0), Coordinates(0.0, Double.NEGATIVE_INFINITY),
            Coordinates(-90.01, 0.0), Coordinates(0.0, 180.01))) {
            assertEquals(DestinationResult.INVALID, launcher.openDestination(bad))
        }
    }

    @Test fun blockedLaunchDoesNotRetry() {
        var calls = 0
        val launcher = ExternalDirectionsLauncher { calls++; throw SecurityException() }
        assertEquals(DestinationResult.BLOCKED, launcher.openDestination(point))
        assertEquals(1, calls)
    }

    @Test fun manualAreaChangeClearsOldDestinationsWithoutLocationAccess() {
        val model = MapViewModel(object : PositionSource {
            override fun enabled(): Boolean = error("Unexpected GPS check")
            override suspend fun current(access: LocationAccess): Coordinates = error("Unexpected location request")
        })
        model.updateOverlay { replace(listOf(a)).select(a.resourceId).status(MapAvailability.OFFLINE) }
        assertSame(a, model.state.value.overlay.selected)
        model.useText("Test", "")
        val state = model.state.value
        assertEquals(MapAvailability.OFFLINE, state.overlay.availability)
        assertTrue(state.overlay.visible.isEmpty())
        assertNull(state.overlay.selected)
        assertEquals("Test", state.area?.region)
    }
}
