package com.supmti.sos_application.features.map

enum class LocationAccess { NONE, APPROXIMATE, PRECISE }

fun locationAccess(coarse: Boolean, fine: Boolean): LocationAccess = when {
    fine -> LocationAccess.PRECISE
    coarse -> LocationAccess.APPROXIMATE
    else -> LocationAccess.NONE
}

class Coordinates(val latitude: Double, val longitude: Double) {
    fun valid() = latitude.isFinite() && longitude.isFinite() &&
        latitude in -90.0..90.0 && longitude in -180.0..180.0
}

interface PositionSource {
    fun enabled(): Boolean
    suspend fun current(access: LocationAccess): Coordinates?
}

sealed interface PositionState {
    data object Idle : PositionState
    data object NotDeclared : PositionState
    data object RequestPermission : PositionState
    data object Denied : PositionState
    data object SettingsRequired : PositionState
    data object Disabled : PositionState
    data object Searching : PositionState
    data object Unavailable : PositionState
    data object Invalid : PositionState
    data object TimedOut : PositionState
    data object Cancelled : PositionState
    class Located(val coordinates: Coordinates, val access: LocationAccess) : PositionState
}
