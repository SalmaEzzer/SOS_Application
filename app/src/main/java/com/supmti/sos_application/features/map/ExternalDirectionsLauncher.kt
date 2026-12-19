package com.supmti.sos_application.features.map

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.math.BigDecimal

internal enum class DestinationResult { OPEN_REQUESTED, INVALID, NO_APP, BLOCKED }

/** Only a user-initiated destination preview. The external app handles routing. */
internal class ExternalDirectionsLauncher(private val open: (String) -> Unit) {
    constructor(context: Context) : this({ uri ->
        // Implicit resolution respects Android defaults and package visibility restrictions.
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    })

    fun openDestination(destination: Coordinates): DestinationResult {
        if (!destination.valid()) return DestinationResult.INVALID
        val lat = BigDecimal.valueOf(destination.latitude).stripTrailingZeros().toPlainString()
        val lon = BigDecimal.valueOf(destination.longitude).stripTrailingZeros().toPlainString()
        val point = "$lat,$lon"
        return try {
            open("geo:$point?q=$point")
            DestinationResult.OPEN_REQUESTED
        } catch (_: ActivityNotFoundException) {
            DestinationResult.NO_APP
        } catch (_: SecurityException) {
            DestinationResult.BLOCKED
        }
    }
}
