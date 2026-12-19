package com.supmti.sos_application.features.emergency

import com.supmti.sos_application.core.network.NetworkResult
import java.io.IOException
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class EmergencyViewModelTest {
    private val first = RegionDto("r", "R", "Région test")
    private val second = RegionDto("other", "S", "Autre région")
    private val city = CityDto("c", "C", "Ville test", first)
    private val service = ServiceDto("s", "S", "Service test")
    private val item = ContactDto("test", service, first, city, "NON-DIALABLE",
        "PUBLISHED", "VERIFIED", "2026-01-01T00:00:00Z", "2026-01-02T00:00:00Z",
        SourceDto("Test", "Test"))
    private val instant = epoch("2026-01-01T12:00:00Z")!!
    private var time = instant
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private var fail = false
    private var wait: CompletableDeferred<Unit>? = null
    private var lastQuery: List<String?> = emptyList()
    private var lang = ""
    private var details = 0
    private var rows = listOf(item)

    private val api = object : EmergencyApi {
        override suspend fun regions(locale: String): List<RegionDto> {
            if (fail) throw IOException()
            lang = locale
            return listOf(first, second)
        }
        override suspend fun services(locale: String) = listOf(service)
        override suspend fun cities(regionId: String, locale: String, page: Int, size: Int): EmergencyPage<CityDto> {
            val result = if (regionId == first.id) listOf(city) else emptyList()
            return EmergencyPage(result, PageInfo(page, size, result.size.toLong(), 1, false))
        }
        override suspend fun contacts(regionId: String, cityId: String?, serviceId: String?, locale: String,
                                      page: Int, size: Int): EmergencyPage<ContactDto> {
            lastQuery = listOf(regionId, cityId, serviceId, locale)
            if (regionId == first.id) withContext(NonCancellable) { wait?.await() }
            if (fail) throw IOException()
            return EmergencyPage(rows, PageInfo(page, size, rows.size.toLong(), 1, false))
        }
        override suspend fun contact(contactId: String, locale: String): ContactDto {
            details++
            if (fail) throw IOException()
            return item
        }
    }
    private val repository = EmergencyRepository(api)
    private fun model(locale: String = "fr-MA") = EmergencyViewModel(repository, locale, { time }, scope)

    @Test fun guestDirectoryAndFilters() {
        val vm = model()
        assertEquals(listOf(first, second), vm.state.value.regions)
        assertEquals(listOf(service), vm.state.value.services)
        vm.selectRegion(first)
        assertEquals(listOf(city), vm.state.value.cities)
        vm.selectCity(city)
        vm.selectService(service)
        assertEquals(listOf("r", "c", "s", "fr-MA"), lastQuery)
        assertEquals(listOf(item), vm.state.value.contacts)
        vm.selectCity(null)
        assertNull(lastQuery[1])
    }

    @Test fun arabicAndEmptyList() {
        rows = emptyList()
        val vm = model("ar-MA")
        vm.selectRegion(first)
        assertEquals("ar-MA", lang)
        assertEquals(lang, lastQuery.last())
        assertTrue(vm.state.value.contacts.isEmpty())
        assertNull(vm.state.value.issue)
    }

    @Test fun offlineRetryAndClearOldContacts() {
        fail = true
        val vm = model()
        assertEquals(SosIssue.DIRECTORY, vm.state.value.issue)
        fail = false
        vm.retry()
        vm.selectRegion(first)
        assertEquals(1, vm.state.value.contacts.size)
        fail = true
        vm.selectCity(city)
        assertTrue(vm.state.value.contacts.isEmpty())
        assertEquals(SosIssue.CONTACTS, vm.state.value.issue)
        fail = false
        vm.retry()
        assertEquals(1, vm.state.value.contacts.size)
    }

    @Test fun oldResponseCannotReplaceNewRegion() {
        wait = CompletableDeferred()
        val vm = model()
        vm.selectRegion(first)
        assertTrue(vm.state.value.loading)
        vm.selectRegion(second)
        wait!!.complete(Unit)
        assertEquals(second, vm.state.value.region)
        assertTrue(vm.state.value.cities.isEmpty())
        assertTrue(vm.state.value.contacts.isEmpty())
        assertFalse(vm.state.value.loading)
    }

    @Test fun expiryAlsoRemovesDisplayedContacts() {
        val vm = model()
        vm.selectRegion(first)
        time = epoch(item.validUntil)!!
        vm.expire()
        assertTrue(vm.state.value.contacts.isEmpty())
        assertFalse(item.isCurrent(time))
        vm.retry()
        assertTrue(vm.state.value.contacts.isEmpty())
    }

    @Test fun invalidVerificationAndSourceFailClosed() {
        assertTrue(item.isCurrent(instant))
        for (bad in listOf(item.copy(source = null), item.copy(verificationStatus = "PENDING"),
            item.copy(publicationStatus = "DRAFT"), item.copy(validUntil = "not-a-date"),
            item.copy(verifiedAt = "2030-01-01T00:00:00Z"))) assertFalse(bad.isCurrent(instant))
        assertFalse(item.sameTarget(item.copy(phoneNumber = "CHANGED")))
        assertFalse(item.sameTarget(item.copy(source = null)))
    }

    @Test fun noIntentForAbsentOrInvalidNumber() = runBlocking {
        val vm = model()
        for (phone in listOf(null, "", "NON-DIALABLE", "*#", "tel:invalid", "++", "A;B")) {
            val bad = item.copy(phoneNumber = phone)
            rows = listOf(bad)
            vm.selectRegion(first)
            vm.checkAndDial(bad) { error("Unexpected dial") }
        }
        assertEquals(0, details)
    }

    @Test fun failedDetailIsNeverReplacedWithCachedValue() = runBlocking {
        assertNull((repository.confirm(item, "fr-MA") { instant } as NetworkResult.Success).value)
        fail = true
        assertTrue(repository.confirm(item, "fr-MA") { instant } is NetworkResult.Failure)
        assertEquals(2, details)
    }

    @Test fun parseApiTimestamps() {
        assertEquals(instant, epoch("2026-01-01T13:00:00.000000+01:00"))
        assertEquals(instant + 123, epoch("2026-01-01T12:00:00.123456789Z"))
        assertNull(epoch("2026-02-30T00:00:00Z"))
    }

    @Test fun regionalContactsAccessibleWhenCitySelected() = runBlocking {
        val regionContact = item.copy(id = "reg", city = null)
        val cityContact = item.copy(id = "cit", city = city)
        val otherCity = CityDto("other-c", "OC", "Autre ville", first)
        val otherCityContact = item.copy(id = "other-cit", city = otherCity)
        rows = listOf(regionContact, cityContact, otherCityContact)

        val vm = model()
        vm.selectRegion(first)
        vm.selectCity(city)

        val currentContacts = vm.state.value.contacts
        assertTrue(currentContacts.any { it.id == "reg" })
        assertTrue(currentContacts.any { it.id == "cit" })
        assertFalse(currentContacts.any { it.id == "other-cit" })
    }
}
