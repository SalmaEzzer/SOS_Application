package com.supmti.sos_application.features.map

import com.supmti.sos_application.features.emergency.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class MapViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private var enabled = true
    private var called: LocationAccess? = null
    private var result: suspend () -> Coordinates? = { Coordinates(0.0, 0.0) }
    private val source = object : PositionSource {
        override fun enabled() = enabled
        override suspend fun current(access: LocationAccess): Coordinates? {
            called = access
            return result()
        }
    }
    private fun model(timeout: Long = 15000) = MapViewModel(source, timeoutMillis = timeout, testScope = scope)

    @Test fun guestHasNoAutomaticLocationRequest() {
        val vm = model()
        assertEquals(PositionState.Idle, vm.state.value.position)
        assertNull(called)
        vm.locate(LocationAccess.NONE, declared = false)
        assertEquals(PositionState.NotDeclared, vm.state.value.position)
        assertNull(called)
    }

    @Test fun preciseGrantAfterUserAction() {
        val vm = model()
        vm.locate(LocationAccess.NONE, true)
        assertEquals(PositionState.RequestPermission, vm.state.value.position)
        assertNull(called)
        vm.permissionResult(locationAccess(coarse = true, fine = true), false)
        val position = vm.state.value.position as PositionState.Located
        assertEquals(LocationAccess.PRECISE, position.access)
        assertTrue(position.coordinates.valid())
    }

    @Test fun coarseOnlyDoesNotRequireFine() {
        val vm = model()
        vm.locate(locationAccess(coarse = true, fine = false), true)
        assertEquals(LocationAccess.APPROXIMATE, called)
        assertEquals(LocationAccess.APPROXIMATE, (vm.state.value.position as PositionState.Located).access)
    }

    @Test fun denialLeavesManualModeAvailable() {
        val vm = model()
        vm.locate(LocationAccess.NONE, true)
        vm.permissionResult(LocationAccess.NONE, true)
        assertEquals(PositionState.Denied, vm.state.value.position)
        vm.useText(" Zone test ", " Ville test ")
        assertEquals(ManualArea("Zone test", "Ville test"), vm.state.value.area)
        assertNull(called)
    }

    @Test fun permanentDenialOffersSettings() {
        val vm = model()
        vm.locate(LocationAccess.NONE, true)
        vm.permissionResult(LocationAccess.NONE, false)
        assertEquals(PositionState.SettingsRequired, vm.state.value.position)
        assertNull(called)
    }

    @Test fun disabledLocationSkipsProviders() {
        enabled = false
        val vm = model()
        vm.locate(LocationAccess.PRECISE, true)
        assertEquals(PositionState.Disabled, vm.state.value.position)
        assertNull(called)
    }

    @Test fun disabledDuringSearchDiscardsFix() {
        result = { enabled = false; Coordinates(0.0, 0.0) }
        val vm = model()
        vm.locate(LocationAccess.PRECISE, true)
        assertEquals(PositionState.Disabled, vm.state.value.position)
    }

    @Test fun unavailable() {
        result = { null }
        val vm = model()
        vm.locate(LocationAccess.APPROXIMATE, true)
        assertEquals(PositionState.Unavailable, vm.state.value.position)
    }

    @Test fun revokedDuringSearch() {
        result = { throw SecurityException() }
        val vm = model()
        vm.locate(LocationAccess.PRECISE, true)
        assertEquals(PositionState.Denied, vm.state.value.position)
    }

    @Test fun wgs84BoundariesAndNonFiniteValues() {
        assertTrue(Coordinates(-90.0, 180.0).valid())
        assertTrue(Coordinates(90.0, -180.0).valid())
        val vm = model()
        for (point in listOf(Coordinates(90.01, 0.0), Coordinates(-91.0, 0.0), Coordinates(0.0, -180.1),
            Coordinates(0.0, 181.0), Coordinates(Double.NaN, 0.0), Coordinates(0.0, Double.POSITIVE_INFINITY))) {
            result = { point }
            vm.locate(LocationAccess.PRECISE, true)
            assertEquals(PositionState.Invalid, vm.state.value.position)
        }
    }

    @Test fun cancellationStopsPendingProvider() {
        var cancelled = false
        result = { try { awaitCancellation() } finally { cancelled = true } }
        val vm = model()
        vm.locate(LocationAccess.APPROXIMATE, true)
        assertEquals(PositionState.Searching, vm.state.value.position)
        vm.cancel()
        assertTrue(cancelled)
        assertEquals(PositionState.Cancelled, vm.state.value.position)
    }

    @Test fun timeoutReleasesProvider() = runBlocking {
        var cancelled = false
        result = { try { awaitCancellation() } finally { cancelled = true } }
        val vm = model(50)
        vm.locate(LocationAccess.PRECISE, true)
        withTimeout(2500) { vm.state.first { it.position == PositionState.TimedOut } }
        assertTrue(cancelled)
    }

    @Test fun leavingScreenForgetsCoordinatesAndCancelsPendingFix() {
        val vm = model()
        vm.locate(LocationAccess.PRECISE, true)
        vm.leaveForeground()
        assertEquals(PositionState.Idle, vm.state.value.position)
        result = { awaitCancellation() }
        vm.locate(LocationAccess.PRECISE, true)
        vm.leaveForeground()
        assertEquals(PositionState.Idle, vm.state.value.position)
    }

    @Test fun lateFixCannotReplaceManualArea() {
        val wait = CompletableDeferred<Coordinates>()
        result = { withContext(NonCancellable) { wait.await() } }
        val vm = model()
        vm.locate(LocationAccess.PRECISE, true)
        vm.useText("Zone test", "")
        wait.complete(Coordinates(0.0, 0.0))
        assertEquals(PositionState.Idle, vm.state.value.position)
        assertEquals(ManualArea("Zone test", null), vm.state.value.area)
    }

    @Test fun guestCanSelectCityFromPaginatedDirectoryWithoutGps() {
        val region = RegionDto("R", "TEST", "منطقة اختبار")
        val other = RegionDto("B", "OTHER", "منطقة أخرى")
        val city = CityDto("C", "TEST", "مدينة اختبار", region)
        val api = object : EmergencyApi {
            override suspend fun regions(locale: String): List<RegionDto> {
                assertEquals("ar-MA", locale)
                return listOf(region, other)
            }
            override suspend fun cities(regionId: String, locale: String, page: Int, size: Int): EmergencyPage<CityDto> {
                val row = if (page == 0) city.copy(id = "X") else city
                return EmergencyPage(listOf(row), PageInfo(page, 1, 2, 2, page == 0))
            }
            override suspend fun services(locale: String): List<ServiceDto> = error("Not part of Map")
            override suspend fun contacts(regionId: String, cityId: String?, serviceId: String?,
                                          locale: String, page: Int, size: Int): EmergencyPage<ContactDto> = error("Not part of Map")
            override suspend fun contact(contactId: String, locale: String): ContactDto = error("Not part of Map")
        }
        val vm = MapViewModel(source, api, "ar-MA", testScope = scope)
        vm.selectRegion(region)
        assertEquals(2, vm.state.value.cities.size)
        vm.selectCity(city)
        assertEquals(ManualArea(region.name, city.name, region.id, city.id), vm.state.value.area)
        vm.selectRegion(other)
        vm.selectCity(city)
        assertNull(vm.state.value.area?.cityId)
        assertTrue(vm.state.value.cities.isEmpty())
        assertNull(called)
    }
}
