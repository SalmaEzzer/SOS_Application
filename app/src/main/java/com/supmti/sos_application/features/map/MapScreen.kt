package com.supmti.sos_application.features.map

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.supmti.sos_application.R
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.ui.components.*
import com.supmti.sos_application.core.ui.theme.SOSColors
import com.supmti.sos_application.core.ui.theme.SOSSpacing
import com.supmti.sos_application.features.emergency.EmergencyApi

@Composable
fun MapScreen(modifier: Modifier = Modifier, openDetail: (String) -> Unit = {}) {
    // LocalizedContent supplies a configuration context, which need not wrap the Activity.
    val host = LocalActivity.current as? ComponentActivity
        ?: generateSequence(LocalView.current.context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<ComponentActivity>().firstOrNull()
    if (host == null) {
        MapContent(modifier, null, openDetail)
    } else {
        CompositionLocalProvider(LocalActivityResultRegistryOwner provides host) {
            MapContent(modifier, host, openDetail)
        }
    }
}

@Composable
private fun MapContent(modifier: Modifier, activity: ComponentActivity?, openDetail: (String) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as SOSApplication
    val arabic = LocalConfiguration.current.locales[0].language == "ar"
    val locale = if (arabic) "ar-MA" else "fr-MA"
    val api = remember(app) { app.apiClient.createService(EmergencyApi::class.java) }
    val model = viewModel<MapViewModel>(key = "map-" + locale) {
        val resources = app.apiClient.createService(com.supmti.sos_application.features.resources.ResourceApi::class.java)
        MapViewModel(AndroidPositionSource(app), api, locale, loadMarkers = { point, lang ->
            val markers = mutableListOf<MapMarker>()
            var pageIndex = 0
            while (true) {
                val page = resources.searchResources(locale = lang, page = pageIndex)
                for (item in page.content) {
                    val coords = item.coordinates ?: continue
                    val meters = FloatArray(1)
                    android.location.Location.distanceBetween(point.latitude, point.longitude,
                        coords.latitude, coords.longitude, meters)
                    val km = meters[0].toDouble() / 1000
                    if (km <= 25) MapMarker.fromNullable(java.util.UUID.fromString(item.id),
                        coords.latitude, coords.longitude, item.name,
                        item.categories.map { java.util.UUID.fromString(it.id) }.toSet(), km)?.let { markers.add(it) }
                }
                if (!page.page.hasNext || page.content.isEmpty()) break
                pageIndex++
            }
            markers.sortedBy { it.distanceKm }.take(50)
        })
    }
    val state by model.state.collectAsState()
    val permissions = remember(app) { app.declaredLocationPermissions() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val launcher = if (activity == null) null else rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val retry = ActivityCompat.shouldShowRequestPermissionRationale(
            activity, android.Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        model.permissionResult(context.locationGrant(), retry)
    }
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) model.leaveForeground()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            model.leaveForeground()
        }
    }

    Column(
        modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = SOSSpacing.ScreenHorizontal, vertical = SOSSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(SOSSpacing.Default),
    ) {
        SOSTopBar(stringResource(R.string.sos_map_title))
        LibertyMap(model, state)
        state.overlay.visible.take(5).forEach { marker -> SOSSecondaryButton(marker.title, { openDetail(marker.resourceId.toString()) }) }
        when (state.nearby) {
            NearbyStatus.LOADING -> SOSLoadingState(stringResource(R.string.sos_nearby_loading))
            NearbyStatus.ERROR -> SOSErrorState(stringResource(R.string.sos_nearby_error), model::refreshMarkers)
            NearbyStatus.EMPTY, NearbyStatus.READY -> {
                if (state.nearby == NearbyStatus.EMPTY) Text(stringResource(R.string.sos_nearby_empty))
                SOSSecondaryButton(stringResource(R.string.sos_nearby_refresh), model::refreshMarkers)
            }
            NearbyStatus.IDLE -> Unit
        }
        Surface(color = SOSColors.LightGreen, shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(SOSSpacing.Default), verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                Text(stringResource(R.string.sos_map_auto), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.sos_map_privacy), style = MaterialTheme.typography.bodyMedium)
                val position = state.position
                if (position == PositionState.Searching) {
                    SOSLoadingState(stringResource(R.string.sos_map_loading))
                    SOSSecondaryButton(stringResource(R.string.sos_map_cancel), model::cancel, Modifier.fillMaxWidth())
                } else {
                    position.message()?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
                    if (position is PositionState.Located) {
                        SOSSecondaryButton(stringResource(R.string.sos_map_clear), model::leaveForeground)
                    }
                    if (position == PositionState.Disabled || position == PositionState.SettingsRequired) {
                        val settings = if (position == PositionState.Disabled) Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))
                        SOSSecondaryButton(stringResource(R.string.sos_map_settings), {
                            try {
                                (activity ?: context).startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: android.content.ActivityNotFoundException) {
                                model.cancel()
                            }
                        }, Modifier.fillMaxWidth())
                    }
                    SOSPrimaryButton(
                        stringResource(R.string.sos_map_locate),
                        {
                            val declared = android.Manifest.permission.ACCESS_COARSE_LOCATION in permissions
                            model.locate(context.locationGrant(), declared)
                            if (model.state.value.position == PositionState.RequestPermission) launcher?.launch(permissions)
                        },
                        Modifier.fillMaxWidth(),
                        enabled = launcher != null && position != PositionState.RequestPermission && position != PositionState.NotDeclared,
                        icon = Icons.Outlined.LocationOn,
                    )
                }
            }
        }
        ManualSelection(model, state, arabic)
    }
}

private fun PositionState.message(): Int? = when (this) {
    PositionState.Idle, PositionState.Searching -> null
    PositionState.RequestPermission -> R.string.sos_map_request
    PositionState.NotDeclared -> R.string.sos_map_missing
    PositionState.Denied -> R.string.sos_map_denied
    PositionState.SettingsRequired -> R.string.sos_map_blocked
    PositionState.Disabled -> R.string.sos_map_disabled
    PositionState.Unavailable -> R.string.sos_map_unavailable
    PositionState.Invalid -> R.string.sos_map_invalid
    PositionState.TimedOut -> R.string.sos_map_timeout
    PositionState.Cancelled -> R.string.sos_map_cancelled
    is PositionState.Located -> if (access == LocationAccess.PRECISE) R.string.sos_map_precise else R.string.sos_map_approx
}

@Composable
private fun ManualSelection(model: MapViewModel, state: MapUiState, arabic: Boolean) {
    var region by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    Text(stringResource(R.string.sos_map_manual), style = MaterialTheme.typography.titleMedium)
    if (state.loading) SOSLoadingState(stringResource(R.string.sos_map_directory))
    if (state.directoryError) {
        val retry = {
            val selected = state.regions.firstOrNull { it.id == state.area?.regionId }
            if (selected == null) model.loadRegions() else model.selectRegion(selected)
        }
        if (arabic) {
            Text(stringResource(R.string.sos_map_error))
            SOSSecondaryButton(stringResource(R.string.sos_map_retry), retry)
        } else SOSErrorState(stringResource(R.string.sos_map_error), retry)
    }
    if (state.regions.isNotEmpty()) {
        Picker(state.area?.takeIf { it.regionId != null }?.region ?: stringResource(R.string.sos_map_choose),
            state.regions.map { it.name }) { model.selectRegion(state.regions[it]) }
        if (state.area?.regionId != null && state.cities.isNotEmpty()) {
            val all = stringResource(R.string.sos_map_all)
            Picker(state.area.city ?: all, listOf(all) + state.cities.map { it.name }, city = !arabic) {
                model.selectCity(state.cities.getOrNull(it - 1))
            }
        }
        SOSFilterChip(stringResource(R.string.sos_map_text), typing, { typing = !typing })
    } else if (!state.loading && !state.directoryError) Text(stringResource(R.string.sos_map_empty))
    if (typing || state.regions.isEmpty() || state.directoryError) {
        OutlinedTextField(region, {
            region = it.take(160)
            city = ""
        }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.sos_map_region)) }, singleLine = true)
        OutlinedTextField(city, { city = it.take(160) }, Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.sos_map_city)) }, singleLine = true, enabled = region.isNotBlank())
        SOSSecondaryButton(stringResource(R.string.sos_map_apply), { model.useText(region, city) },
            Modifier.fillMaxWidth(), enabled = region.isNotBlank())
    }
    state.area?.let { area ->
        Surface(color = SOSColors.LightBlue, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(SOSSpacing.Default), verticalArrangement = Arrangement.spacedBy(SOSSpacing.Small)) {
                Text(stringResource(R.string.sos_map_selected), style = MaterialTheme.typography.labelLarge)
                Text(listOfNotNull(area.region, area.city).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
                if (area.regionId == null) Text(stringResource(R.string.sos_map_local), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Picker(label: String, options: List<String>, city: Boolean = false, select: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    if (city) SOSCitySelector(label, { open = true }, Modifier.fillMaxWidth())
    else SOSSecondaryButton(label, { open = true }, Modifier.fillMaxWidth())
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(label) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(options.size) { index ->
                    TextButton({ open = false; select(index) }, Modifier.fillMaxWidth()) { Text(options[index]) }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text(stringResource(R.string.sos_map_cancel)) } },
    )
}
