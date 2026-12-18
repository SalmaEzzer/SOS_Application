package com.supmti.sos_application.features.map

import java.util.UUID

enum class MapAvailability { NOT_INTEGRATED, LOADING, READY, OFFLINE, FAILED }

/** Presentation only. Coordinates and distance belong to a public resource, never to the device. */
class MapMarker(
    val resourceId: UUID,
    val destination: Coordinates,
    val title: String,
    val categoryIds: Set<UUID> = emptySet(),
    val distanceKm: Double? = null,
) {
    companion object {
        fun fromNullable(resourceId: UUID, latitude: Double?, longitude: Double?, title: String?,
                         categoryIds: Set<UUID>, distanceKm: Double?): MapMarker? {
            val point = Coordinates(latitude ?: return null, longitude ?: return null)
            if (!point.valid() || title.isNullOrBlank()) return null
            if (distanceKm != null && (!distanceKm.isFinite() || distanceKm < 0)) return null
            return MapMarker(resourceId, point, title, categoryIds, distanceKm)
        }
    }
    init {
        require(destination.valid())
        require(title.isNotBlank())
        require(distanceKm == null || (distanceKm.isFinite() && distanceKm >= 0))
    }
}

data class MapFilters(val categoryId: UUID? = null, val radiusKm: Double? = null) {
    init { require(radiusKm == null || radiusKm in 0.1..100.0) }

    fun accepts(marker: MapMarker): Boolean =
        (categoryId == null || categoryId in marker.categoryIds) &&
            (radiusKm == null || (marker.distanceKm != null && marker.distanceKm <= radiusKm))
}

/** Rendering and resource availability are independent of location permissions and SOS. */
class MapOverlay private constructor(
    val availability: MapAvailability,
    private val markers: List<MapMarker>,
    val filters: MapFilters,
    selection: UUID?,
) {
    constructor() : this(MapAvailability.NOT_INTEGRATED, emptyList(), MapFilters(), null)

    val visible = markers.filter(filters::accepts)
    val selected = visible.firstOrNull { it.resourceId == selection }

    fun status(value: MapAvailability) = MapOverlay(value, markers, filters, selected?.resourceId)

    fun replace(resources: List<MapMarker>) =
        MapOverlay(availability, resources.distinctBy { it.resourceId }, filters, selected?.resourceId)

    fun filter(value: MapFilters) = MapOverlay(availability, markers, value, selected?.resourceId)

    fun select(resourceId: UUID?) = MapOverlay(availability, markers, filters, resourceId)
}
