package com.supmti.sos_application.features.emergency

import com.supmti.sos_application.core.network.ApiErrorMapper
import com.supmti.sos_application.core.network.NetworkResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

class EmergencyRepository(private val api: EmergencyApi) {
    private suspend fun <T> request(block: suspend () -> T): NetworkResult<T> = try {
        NetworkResult.Success(block())
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        NetworkResult.Failure(ApiErrorMapper.fromThrowable(error))
    }

    suspend fun directory(locale: String) = request {
        api.regions(locale) to api.services(locale)
    }

    suspend fun cities(region: String, locale: String) = request {
        val cities = mutableListOf<CityDto>()
        var page = 0
        while (true) {
            coroutineContext.ensureActive()
            val response = api.cities(region, locale, page)
            require(response.page.page == page)
            cities += response.content.filter { it.region.id == region }
            if (!response.page.hasNext) break
            require(response.content.isNotEmpty() && ++page < response.page.totalPages)
        }
        cities.distinctBy { it.id }
    }

    suspend fun contacts(region: String, city: String?, service: String?, locale: String, page: Int) =
        request {
            if (city != null) {
                val regionWide = api.contacts(region, null, service, locale, 0)
                val citySpecific = api.contacts(region, city, service, locale, page)
                val combined = (regionWide.content + citySpecific.content).filter {
                    it.region.id == region && (service == null || it.service.id == service)
                }
                val unique = combined.distinctBy { listOf(it.id, it.phoneNumber, it.city?.id) }
                EmergencyPage(unique, PageInfo(page, citySpecific.page.size, unique.size.toLong(), 1, false))
            } else {
                val response = api.contacts(region, null, service, locale, page)
                require(response.page.page == page)
                val filtered = response.content.filter {
                    it.region.id == region && (service == null || it.service.id == service)
                }
                val unique = filtered.distinctBy { listOf(it.id, it.phoneNumber, it.city?.id) }
                response.copy(content = unique)
            }
        }

    suspend fun confirm(listed: ContactDto, locale: String, now: () -> Long) = request {
        val latest = api.contact(listed.id, locale)
        val time = now()
        latest.dialable(time)?.takeIf { listed.dialable(time) == it && latest.sameTarget(listed) }
    }
}
