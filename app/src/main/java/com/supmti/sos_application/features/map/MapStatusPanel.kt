package com.supmti.sos_application.features.map

import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import com.supmti.sos_application.R
import com.supmti.sos_application.core.ui.components.SOSLoadingState
import com.supmti.sos_application.core.ui.components.SOSSecondaryButton

@Composable
internal fun MapStatusPanel(overlay: MapOverlay) {
    when (overlay.availability) {
        MapAvailability.NOT_INTEGRATED -> Text(stringResource(R.string.sos_map_info))
        MapAvailability.LOADING -> SOSLoadingState(stringResource(R.string.sos_map_style_loading))
        MapAvailability.OFFLINE -> Text(stringResource(R.string.sos_map_offline))
        MapAvailability.FAILED -> Text(stringResource(R.string.sos_map_failed))
        MapAvailability.READY -> Text(buildAnnotatedString {
            MapConfig.attribution.forEachIndexed { index, (name, url) ->
                if (index > 0) append(" · ")
                withLink(LinkAnnotation.Url(url)) { append(name) }
            }
        })
    }

    val marker = overlay.selected ?: return
    val context = LocalContext.current
    var result by remember(marker) { mutableStateOf<DestinationResult?>(null) }
    Text(marker.title)
    marker.distanceKm?.let { Text(stringResource(R.string.sos_map_direct_distance, it)) }
    SOSSecondaryButton(stringResource(R.string.sos_map_show_destination), {
        result = ExternalDirectionsLauncher(context).openDestination(marker.destination)
    })
    when (result) {
        DestinationResult.NO_APP -> Text(stringResource(R.string.sos_map_no_app))
        DestinationResult.BLOCKED -> Text(stringResource(R.string.sos_map_external_blocked))
        DestinationResult.INVALID -> Text(stringResource(R.string.sos_map_bad_destination))
        else -> Unit
    }
}
