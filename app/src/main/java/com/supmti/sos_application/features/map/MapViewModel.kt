package com.supmti.sos_application.features.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.features.emergency.CityDto
import com.supmti.sos_application.features.emergency.EmergencyApi
import com.supmti.sos_application.features.emergency.RegionDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class ManualArea(val region: String, val city: String?, val regionId: String? = null, val cityId: String? = null)

data class MapUiState(
    val overlay: MapOverlay = MapOverlay(),
    val position: PositionState = PositionState.Idle,
    val area: ManualArea? = null,
    val regions: List<RegionDto> = emptyList(),
    val cities: List<CityDto> = emptyList(),
    val loading: Boolean = false,
    val directoryError: Boolean = false,
)

class MapViewModel(
    private val source: PositionSource,
    private val api: EmergencyApi? = null,
    private val locale: String = "fr-MA",
    private val timeoutMillis: Long = 15_000L,
    private val testScope: CoroutineScope? = null,
) : ViewModel() {
    private val scope get() = testScope ?: viewModelScope
    private val mutable = MutableStateFlow(MapUiState())
    val state = mutable.asStateFlow()
    private var search: Job? = null
    private var directory: Job? = null

    internal fun updateOverlay(change: MapOverlay.() -> MapOverlay) {
        mutable.update { it.copy(overlay = it.overlay.change()) }
    }

    init { if (api != null) loadRegions() }

    private fun position(value: PositionState) {
        mutable.update { it.copy(position = value) }
    }

    fun locate(access: LocationAccess, declared: Boolean) {
        search?.cancel()
        when {
            !declared -> position(PositionState.NotDeclared)
            access == LocationAccess.NONE -> position(PositionState.RequestPermission)
            else -> start(access)
        }
    }

    fun permissionResult(access: LocationAccess, canAskAgain: Boolean) {
        if (state.value.position != PositionState.RequestPermission) return
        when {
            access != LocationAccess.NONE -> start(access)
            canAskAgain -> position(PositionState.Denied)
            else -> position(PositionState.SettingsRequired)
        }
    }

    private fun start(access: LocationAccess) {
        position(PositionState.Searching)
        search = scope.launch {
            val outcome = try {
                if (!source.enabled()) PositionState.Disabled
                else withTimeoutOrNull(timeoutMillis) {
                    val fix = source.current(access)
                    when {
                        !source.enabled() -> PositionState.Disabled
                        fix == null -> PositionState.Unavailable
                        !fix.valid() -> PositionState.Invalid
                        else -> PositionState.Located(fix, access)
                    }
                } ?: PositionState.TimedOut
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                PositionState.Denied
            } catch (_: RuntimeException) {
                PositionState.Unavailable
            }
            currentCoroutineContext().ensureActive()
            mutable.update {
                if (outcome is PositionState.Located) {
                    it.copy(position = outcome, area = null, overlay = it.overlay.replace(emptyList()))
                } else it.copy(position = outcome)
            }
        }
    }

    fun cancel() {
        search?.cancel()
        position(PositionState.Cancelled)
    }

    fun leaveForeground() {
        search?.cancel()
        if (state.value.position is PositionState.Located || state.value.position == PositionState.Searching) {
            position(PositionState.Idle)
        }
    }

    private fun load(block: suspend () -> Unit) {
        directory?.cancel()
        mutable.update { it.copy(loading = true, directoryError = false) }
        directory = scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                mutable.update { it.copy(loading = false, directoryError = true) }
            }
        }
    }

    fun loadRegions() {
        val client = api ?: return
        load {
            val regions = client.regions(locale)
            currentCoroutineContext().ensureActive()
            mutable.update { it.copy(regions = regions, loading = false) }
        }
    }

    fun selectRegion(region: RegionDto) {
        val client = api ?: return
        if (region !in state.value.regions) return
        search?.cancel()
        mutable.update { it.copy(position = PositionState.Idle, cities = emptyList(), overlay = it.overlay.replace(emptyList()),
            area = ManualArea(region.name, null, region.id)) }
        load {
            val cities = mutableListOf<CityDto>()
            var page = 0
            while (true) {
                val result = client.cities(region.id, locale, page)
                currentCoroutineContext().ensureActive()
                require(result.page.page == page)
                cities += result.content.filter { it.region.id == region.id }
                if (!result.page.hasNext) break
                page++
                require(result.content.isNotEmpty() && page < result.page.totalPages)
            }
            mutable.update { it.copy(cities = cities.distinctBy { city -> city.id }, loading = false) }
        }
    }

    fun selectCity(city: CityDto?) {
        val current = state.value
        val regionId = current.area?.regionId ?: return
        if (city != null && (city !in current.cities || city.region.id != regionId)) return
        search?.cancel()
        mutable.update { it.copy(position = PositionState.Idle, overlay = it.overlay.replace(emptyList()),
            area = it.area?.copy(city = city?.name, cityId = city?.id)) }
    }

    // Free text is a local preference, never a backend ID or a geocoded position.
    fun useText(region: String, city: String) {
        if (region.isBlank() || region.length > 160 || city.length > 160) return
        search?.cancel()
        directory?.cancel()
        mutable.update { it.copy(position = PositionState.Idle, area = ManualArea(region.trim(), city.trim().ifBlank { null }),
            cities = emptyList(), loading = false, directoryError = false, overlay = it.overlay.replace(emptyList())) }
    }
}
