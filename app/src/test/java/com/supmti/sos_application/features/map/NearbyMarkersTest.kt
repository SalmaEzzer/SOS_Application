package com.supmti.sos_application.features.map

import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class NearbyMarkersTest {
    private val marker = MapMarker(UUID.randomUUID(), Coordinates(0.0, 0.0), "Test", distanceKm = 0.1)
    private val source = object : PositionSource {
        override fun enabled() = true
        override suspend fun current(access: LocationAccess) = Coordinates(1.0, 2.0)
    }

    private fun model(load: suspend (Coordinates, String, Int) -> List<MapMarker>) =
        MapViewModel(source, locale = "ar-MA", testScope = CoroutineScope(Dispatchers.Unconfined), loadMarkers = load)

    @Test fun onlyAfterPermissionAndFix() {
        var calls = 0
        val vm = model { point, language, radius ->
            assertEquals(5, radius)
            assertEquals("ar-MA", language)
            assertEquals(1.0, point.latitude, 0.0)
            calls++
            listOf(marker)
        }
        vm.refreshMarkers()
        vm.locate(LocationAccess.NONE, true)
        vm.permissionResult(LocationAccess.NONE, false)
        assertEquals(0, calls)
        vm.locate(LocationAccess.APPROXIMATE, true)
        assertEquals(1, calls)
        assertEquals(NearbyStatus.READY, vm.state.value.nearby)
        vm.updateOverlay { select(marker.resourceId) }
        assertSame(marker, vm.state.value.overlay.selected)
        vm.updateOverlay { select(null) }
        assertNull(vm.state.value.overlay.selected)
        vm.leaveForeground()
        vm.refreshMarkers()
        assertTrue(vm.state.value.overlay.visible.isEmpty())
        assertEquals(1, calls)
    }

    @Test fun errorThenEmpty() {
        var failed = false
        val vm = model { _, _, _ ->
            if (!failed) {
                failed = true
                throw IOException()
            }
            emptyList()
        }
        vm.locate(LocationAccess.PRECISE, true)
        assertEquals(NearbyStatus.ERROR, vm.state.value.nearby)
        vm.refreshMarkers()
        assertEquals(NearbyStatus.EMPTY, vm.state.value.nearby)
    }

    @Test fun staleResponseCannotReplaceNewResults() {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val vm = model { _, _, _ ->
            if (++calls == 1) {
                withContext(NonCancellable) { gate.await() }
                listOf(marker)
            } else emptyList()
        }
        vm.locate(LocationAccess.PRECISE, true)
        assertEquals(NearbyStatus.LOADING, vm.state.value.nearby)
        vm.refreshMarkers()
        gate.complete(Unit)
        assertEquals(NearbyStatus.EMPTY, vm.state.value.nearby)
        assertTrue(vm.state.value.overlay.visible.isEmpty())
    }

    @Test fun manualSelectionCancelsPendingResults() {
        val gate = CompletableDeferred<Unit>()
        val vm = model { _, _, _ ->
            withContext(NonCancellable) { gate.await() }
            listOf(marker)
        }
        vm.locate(LocationAccess.PRECISE, true)
        vm.useText("Test", "")
        gate.complete(Unit)
        assertEquals(NearbyStatus.IDLE, vm.state.value.nearby)
        assertTrue(vm.state.value.overlay.visible.isEmpty())
    }

    @Test fun nullableCoordinatesAreNeverReplacedByZero() {
        fun create(lat: Double?, lon: Double?, km: Double?) =
            MapMarker.fromNullable(marker.resourceId, lat, lon, marker.title, emptySet(), km)
        assertNull(create(null, 0.0, 1.0))
        assertNull(create(0.0, null, 1.0))
        assertNull(create(Double.NaN, 0.0, 1.0))
        assertNull(create(0.0, 0.0, -1.0))
        assertNull(create(0.0, 0.0, Double.POSITIVE_INFINITY))
        assertNull(create(0.0, 0.0, Double.NaN))
        assertNull(create(90.001, 0.0, 0.0))
        assertNull(create(0.0, -180.001, 0.0))
        assertNotNull(create(-90.0, 180.0, 0.0))
        assertNotNull(create(0.0, 0.0, null))
    }

    @Test fun lostForegroundDiscardsLateMarkersAndSelection() {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val vm = model { _, _, _ ->
            if (++calls > 1) withContext(NonCancellable) { gate.await() }
            listOf(marker, marker)
        }
        vm.locate(LocationAccess.APPROXIMATE, true)
        assertEquals(1, vm.state.value.overlay.visible.size)
        vm.updateOverlay { select(marker.resourceId) }
        vm.refreshMarkers()
        vm.leaveForeground()
        gate.complete(Unit)
        assertEquals(NearbyStatus.IDLE, vm.state.value.nearby)
        assertNull(vm.state.value.overlay.selected)
        assertTrue(vm.state.value.overlay.visible.isEmpty())
        assertEquals(PositionState.Idle, vm.state.value.position)
    }
}
