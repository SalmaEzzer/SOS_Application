package com.supmti.sos_application.features.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.supmti.sos_application.R
import com.supmti.sos_application.core.ui.components.SOSSecondaryButton
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import java.util.UUID

private fun Context.online(): Boolean {
    val network = getSystemService(ConnectivityManager::class.java)
    return network.getNetworkCapabilities(network.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

@Composable
internal fun LibertyMap(model: MapViewModel, state: MapUiState) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var attempt by remember { mutableIntStateOf(0) }
    var widget by remember { mutableStateOf<LibertyWidget?>(null) }
    val status = state.overlay.availability
    val failed = status == MapAvailability.FAILED || status == MapAvailability.OFFLINE
    fun update(value: MapAvailability) = model.updateOverlay { status(value) }

    key(attempt, owner) {
        LaunchedEffect(Unit) {
            update(if (context.online()) MapAvailability.LOADING else MapAvailability.OFFLINE)
        }
        LaunchedEffect(status) {
            if (status == MapAvailability.LOADING) {
                delay(35_000)
                if (model.state.value.overlay.availability == MapAvailability.LOADING) {
                    update(if (context.online()) MapAvailability.FAILED else MapAvailability.OFFLINE)
                }
            }
        }
        if (!failed && status != MapAvailability.NOT_INTEGRATED) {
            AndroidView(
                modifier = Modifier.fillMaxWidth().height(320.dp),
                factory = { ctx ->
                    LibertyWidget(ctx, owner, ::update) { id ->
                        model.updateOverlay { select(id) }
                    }.also { widget = it }
                },
                onRelease = { it.release(); if (widget === it) widget = null },
                update = { it.display(state.overlay, state.position as? PositionState.Located) },
            )
        }
    }
    MapStatusPanel(state.overlay)
    if (failed) SOSSecondaryButton(stringResource(R.string.sos_map_retry), { attempt++ })
    if (status == MapAvailability.READY) {
        SOSSecondaryButton(stringResource(R.string.sos_map_recenter), { widget?.recenter() })
    }
}

private const val RESOURCES = "sos-resources"
private const val POSITION = "sos-position"

private fun Coordinates.point() = Point.fromLngLat(longitude, latitude)
private fun Coordinates.latLng() = LatLng(latitude, longitude)

private class LibertyWidget(
    context: Context,
    private val owner: LifecycleOwner,
    private val status: (MapAvailability) -> Unit,
    private val select: (UUID?) -> Unit,
) : FrameLayout(context), DefaultLifecycleObserver {
    private val view: MapView
    private var map: MapLibreMap? = null
    private var activeStyle: Style? = null
    private var released = false
    private var overlay = MapOverlay()
    private var fix: PositionState.Located? = null

    init {
        MapLibre.getInstance(context.applicationContext)
        HttpRequestUtil.setOkHttpClient(TileTransport.client)
        view = MapView(context)
        addView(view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        view.onCreate(null)
        view.addOnDidFailLoadingMapListener {
            if (!released) status(if (context.online()) MapAvailability.FAILED else MapAvailability.OFFLINE)
        }
        view.getMapAsync { controller ->
            if (released) return@getMapAsync
            map = controller
            recenter()
            controller.addOnMapClickListener { location ->
                val hit = controller.queryRenderedFeatures(controller.projection.toScreenLocation(location), RESOURCES)
                    .firstOrNull()?.getStringProperty("resourceId")
                select(hit?.let(UUID::fromString))
                hit != null
            }
            controller.setStyle(Style.Builder().fromUri(MapConfig.LIBERTY_STYLE)) { style ->
                if (released) return@setStyle
                activeStyle = style
                for (id in listOf(RESOURCES, POSITION)) {
                    style.addSource(GeoJsonSource(id, FeatureCollection.fromFeatures(emptyArray<Feature>())))
                    style.addLayer(CircleLayer(id, id).withProperties(
                        circleRadius(8f), circleStrokeWidth(2f), circleStrokeColor("#ffffff"),
                        circleColor(if (id == POSITION) "#1565c0" else "#00765b"),
                    ))
                }
                render()
                status(MapAvailability.READY)
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(event.actionMasked != MotionEvent.ACTION_UP &&
            event.actionMasked != MotionEvent.ACTION_CANCEL)
        return super.dispatchTouchEvent(event)
    }

    fun recenter() {
        val center = fix?.coordinates ?: MapConfig.initialCenter
        map?.moveCamera(CameraUpdateFactory.newLatLngZoom(center.latLng(),
            if (fix == null) MapConfig.INITIAL_ZOOM else 12.0))
    }

    fun display(next: MapOverlay, located: PositionState.Located?) {
        val allowed = located?.takeIf { it.access != LocationAccess.NONE && it.access == context.locationGrant() }
        if (next === overlay && allowed === fix) return
        val move = allowed !== fix
        fix = allowed
        overlay = next
        render()
        if (move) recenter()
    }

    private fun render() {
        val style = activeStyle ?: return
        val markers = overlay.visible.map {
            Feature.fromGeometry(it.destination.point()).apply { addStringProperty("resourceId", it.resourceId.toString()) }
        }
        style.getSourceAs<GeoJsonSource>(RESOURCES)?.setGeoJson(FeatureCollection.fromFeatures(markers))
        val position = listOfNotNull(fix?.let { Feature.fromGeometry(it.coordinates.point()) })
        style.getSourceAs<GeoJsonSource>(POSITION)?.setGeoJson(FeatureCollection.fromFeatures(position))
    }

    private val network = context.getSystemService(ConnectivityManager::class.java)
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLost(lost: android.net.Network) {
            post { if (!released && !context.online()) status(MapAvailability.OFFLINE) }
        }
    }

    init { owner.lifecycle.addObserver(this) }

    override fun onStart(owner: LifecycleOwner) {
        view.onStart()
        network.registerDefaultNetworkCallback(callback)
        if (!context.online()) status(MapAvailability.OFFLINE)
    }
    override fun onResume(owner: LifecycleOwner) = view.onResume()
    override fun onPause(owner: LifecycleOwner) = view.onPause()
    override fun onStop(owner: LifecycleOwner) {
        network.unregisterNetworkCallback(callback)
        view.onStop()
    }
    override fun onDestroy(owner: LifecycleOwner) = release()

    fun release() {
        if (released) return
        released = true
        owner.lifecycle.removeObserver(this)
        if (owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) view.onPause()
        if (owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) onStop(owner)
        activeStyle = null
        map = null
        fix = null
        view.onDestroy()
    }
}
