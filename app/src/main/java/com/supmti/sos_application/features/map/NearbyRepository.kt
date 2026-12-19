package com.supmti.sos_application.features.map

import java.util.UUID

/** The shared ApiClient supplies Accept-Language. No device coordinates are retained. */
internal class NearbyRepository(private val api: NearbyApi) {
    suspend fun nearest(point: Coordinates, filters: MapFilters = MapFilters()): List<MapMarker> {
        require(point.valid())
        val page = api.search(point.latitude, point.longitude, filters.radiusKm ?: 5.0,
            filters.categoryId?.toString())
        return page.content.mapNotNull { row ->
            val id = row.id?.asUuid() ?: return@mapNotNull null
            val coordinates = row.coordinates ?: return@mapNotNull null
            MapMarker.fromNullable(id, coordinates.latitude, coordinates.longitude, row.name,
                row.categories.orEmpty().mapNotNull { it.id?.asUuid() }.toSet(), row.distanceKm)
        }.distinctBy { it.resourceId }
    }

    private fun String.asUuid() = runCatching { UUID.fromString(this) }.getOrNull()
        ?.takeIf { it.toString().equals(this, ignoreCase = true) }
}
