package com.supmti.sos_application.features.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

internal val foregroundPermissions = arrayOf(
    Manifest.permission.ACCESS_COARSE_LOCATION,
    Manifest.permission.ACCESS_FINE_LOCATION,
)

internal fun Context.locationGrant(): LocationAccess {
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    return locationAccess(granted(Manifest.permission.ACCESS_COARSE_LOCATION), granted(Manifest.permission.ACCESS_FINE_LOCATION))
}

@Suppress("DEPRECATION")
internal fun Context.declaredLocationPermissions(): Array<String> {
    val declared = packageManager.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        .requestedPermissions.orEmpty()
    return foregroundPermissions.filter { it in declared }.toTypedArray()
}

internal class AndroidPositionSource(context: Context) : PositionSource {
    private val app = context.applicationContext
    private val manager = app.getSystemService(LocationManager::class.java)

    override fun enabled(): Boolean = manager?.let { LocationManagerCompat.isLocationEnabled(it) } == true

    override suspend fun current(access: LocationAccess): Coordinates? = coroutineScope {
        val system = manager ?: return@coroutineScope null
        if (access == LocationAccess.NONE || access != app.locationGrant()) throw SecurityException()
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (access == LocationAccess.PRECISE) add(LocationManager.GPS_PROVIDER)
        }.filter { it in system.allProviders && system.isProviderEnabled(it) }
        if (providers.isEmpty()) return@coroutineScope null

        // A disabled or unavailable provider must not mask another provider's fix.
        val results = Channel<Coordinates?>(providers.size)
        val requests = providers.map { provider ->
            launch { results.send(oneFix(system, provider)) }
        }
        try {
            var invalid: Coordinates? = null
            repeat(providers.size) {
                val fix = results.receive()
                if (fix != null && fix.valid()) {
                    if (app.locationGrant() != access) throw SecurityException()
                    return@coroutineScope fix
                }
                if (fix != null) invalid = fix
            }
            invalid
        } finally {
            requests.forEach { it.cancel() }
        }
    }

    // Guarded by locationGrant above. A concurrent revocation is handled by the ViewModel.
    @SuppressLint("MissingPermission")
    private suspend fun oneFix(system: LocationManager, provider: String): Coordinates? =
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(system, provider, signal, ContextCompat.getMainExecutor(app)) { fix ->
                    if (continuation.isActive) continuation.resume(fix?.let { Coordinates(it.latitude, it.longitude) })
                }
            } catch (_: IllegalArgumentException) {
                if (continuation.isActive) continuation.resume(null)
            }
        }
}
