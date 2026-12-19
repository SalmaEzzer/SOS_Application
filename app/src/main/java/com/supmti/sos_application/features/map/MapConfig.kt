package com.supmti.sos_application.features.map

/** Public style for the future SDK's own transport. Never use the SOS Retrofit client. */
internal object MapConfig {
    const val LIBERTY_STYLE = "https://tiles.openfreemap.org/styles/liberty"

    // Regional overview of Rabat-Salé-Kénitra, never a device location or a search origin.
    val initialCenter = Coordinates(34.25, -6.4)
    const val INITIAL_ZOOM = 7.0

    val attribution = listOf(
        "OpenFreeMap" to "https://openfreemap.org/",
        "© OpenMapTiles" to "https://www.openmaptiles.org/",
        "© OpenStreetMap" to "https://www.openstreetmap.org/copyright",
    )
}
