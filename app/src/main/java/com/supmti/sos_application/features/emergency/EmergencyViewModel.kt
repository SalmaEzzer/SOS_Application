package com.supmti.sos_application.features.emergency

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.core.network.NetworkResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SosIssue { DIRECTORY, CITIES, CONTACTS, CHECK, DIALER }

data class EmergencyUiState(
    val regions: List<RegionDto> = emptyList(),
    val cities: List<CityDto> = emptyList(),
    val services: List<ServiceDto> = emptyList(),
    val region: RegionDto? = null,
    val city: CityDto? = null,
    val service: ServiceDto? = null,
    val contacts: List<ContactDto> = emptyList(),
    val loading: Boolean = true,
    val issue: SosIssue? = null,
    val nextPage: Int? = null,
    val checking: String? = null,
)

class EmergencyViewModel(
    private val repository: EmergencyRepository,
    private val locale: String,
    private val now: () -> Long = System::currentTimeMillis,
    private val scope: CoroutineScope? = null,
    initialRegion: RegionDto? = null,
    initialCity: CityDto? = null,
) : ViewModel() {
    private val mutable = MutableStateFlow(EmergencyUiState(region = initialRegion, city = initialCity))
    val state = mutable.asStateFlow()
    private var current: EmergencyUiState
        get() = mutable.value
        set(value) { mutable.value = value }
    private var load: Job? = null
    private var generation = 0L

    init { directory() }

    private fun start(selection: EmergencyUiState, block: suspend () -> Unit) {
        generation++
        load?.cancel()
        current = selection.copy(loading = true, issue = null, checking = null)
        load = (scope ?: viewModelScope).launch { block() }
    }

    private fun directory() = start(current) {
        val result = repository.directory(locale)
        currentCoroutineContext().ensureActive()
        current = when (result) {
            is NetworkResult.Success -> {
                val regions = result.value.first
                val services = result.value.second
                val targetRegion = current.region ?: regions.firstOrNull { it.code == "RSK" } ?: regions.firstOrNull()
                current.copy(regions = regions, services = services, region = targetRegion, loading = false)
            }
            is NetworkResult.Failure -> current.copy(loading = false, issue = SosIssue.DIRECTORY)
        }
        val currentRegion = current.region
        if (currentRegion != null) {
            val cities = repository.cities(currentRegion.id, locale)
            currentCoroutineContext().ensureActive()
            when (cities) {
                is NetworkResult.Success -> {
                    val matchingCity = current.city?.let { c -> cities.value.find { it.id == c.id } }
                    current = current.copy(cities = cities.value, city = matchingCity)
                }
                is NetworkResult.Failure -> current = current.copy(issue = SosIssue.CITIES)
            }
            fetch(0)
        }
    }

    fun selectRegion(region: RegionDto) {
        start(current.copy(region = region, city = null, cities = emptyList(), contacts = emptyList(), nextPage = null)) {
            val cities = repository.cities(region.id, locale)
            currentCoroutineContext().ensureActive()
            when (cities) {
                is NetworkResult.Success -> current = current.copy(cities = cities.value)
                is NetworkResult.Failure -> current = current.copy(issue = SosIssue.CITIES)
            }
            fetch(0)
        }
    }

    fun selectCity(city: CityDto?) {
        if (city != null && city.region.id != current.region?.id) return
        refresh(current.copy(city = city))
    }

    fun selectService(service: ServiceDto?) = refresh(current.copy(service = service))

    private fun refresh(selection: EmergencyUiState) {
        if (selection.region == null) return
        start(selection.copy(contacts = emptyList(), nextPage = null)) { fetch(0) }
    }

    fun more() {
        val page = current.nextPage ?: return
        if (!current.loading) start(current) { fetch(page) }
    }

    private suspend fun fetch(page: Int) {
        val selection = current
        val region = selection.region ?: return
        val result = repository.contacts(region.id, selection.city?.id, selection.service?.id, locale, page)
        currentCoroutineContext().ensureActive()
        current = when (result) {
            is NetworkResult.Success -> current.copy(
                contacts = (current.contacts + result.value.content).distinctBy { it.id }.filter { it.isCurrent(now()) },
                nextPage = if (result.value.page.hasNext) page + 1 else null,
                loading = false,
            )
            is NetworkResult.Failure -> current.copy(
                loading = false, issue = SosIssue.CONTACTS, contacts = emptyList(), nextPage = null,
            )
        }
    }

    fun retry() {
        val region = current.region
        if (region == null) directory()
        else if (current.issue == SosIssue.CITIES) selectRegion(region)
        else refresh(current)
    }

    fun expire() {
        current = current.copy(contacts = current.contacts.filter { it.isCurrent(now()) })
    }

    suspend fun checkAndDial(contact: ContactDto, openDialer: (String) -> Boolean) {
        if (current.loading || current.checking != null || contact !in current.contacts ||
            contact.dialable(now()) == null) return
        val version = generation
        current = current.copy(checking = contact.id)
        try {
            val result = repository.confirm(contact, locale, now)
            currentCoroutineContext().ensureActive()
            if (generation != version || contact !in current.contacts) return
            val number = (result as? NetworkResult.Success)?.value
            if (number == null || contact.dialable(now()) != number) {
                current = current.copy(contacts = current.contacts - contact, issue = SosIssue.CHECK)
            } else if (!openDialer(number)) {
                current = current.copy(issue = SosIssue.DIALER)
            }
        } finally {
            if (generation == version) current = current.copy(checking = null)
        }
    }
}
