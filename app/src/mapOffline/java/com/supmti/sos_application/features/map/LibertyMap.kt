package com.supmti.sos_application.features.map

import androidx.compose.runtime.Composable
import androidx.compose.material3.Text

@Composable
internal fun LibertyMap(model: MapViewModel, state: MapUiState) {
    Text("Carte indisponible hors ligne / GPS et liste de proximité (25 km)")
}