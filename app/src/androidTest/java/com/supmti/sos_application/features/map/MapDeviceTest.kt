package com.supmti.sos_application.features.map

import android.content.res.Configuration
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.view.descendants
import org.maplibre.android.maps.MapView
import org.maplibre.android.geometry.LatLng
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.ui.theme.SOSTheme
import com.supmti.sos_application.features.emergency.EmergencyApi
import com.supmti.sos_application.features.emergency.EmergencyScreen
import com.supmti.sos_application.features.emergency.EmergencyViewModel
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import retrofit2.HttpException

/** Explicit emulator scenarios only. No account, user data, or production fixtures. */
class MapDeviceTest {
    private val args = InstrumentationRegistry.getArguments()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SOSApplication

    @Test fun guestBackend() {
        assumeTrue(args.getString("scenario") == "guest")
        val api = app.apiClient.createService(EmergencyApi::class.java)
        runBlocking {
            val region = api.regions("fr-MA").single { it.code == "PHASE9" }
            assertEquals("Test R", region.name)
            assertEquals("منطقة اختبار", api.regions("ar-MA").single { it.id == region.id }.name)
            val city = api.cities(region.id, "fr-MA", 0).content.single { it.code == "PHASE9" }
            val service = api.services("fr-MA").single { it.code == "PHASE9" }
            assertTrue(api.contacts(region.id, city.id, service.id, "fr-MA", 0).content.isEmpty())
            try {
                api.contact(UUID.randomUUID().toString(), "fr-MA")
                fail("Unknown contacts must not be returned")
            } catch (e: HttpException) {
                assertEquals(404, e.code())
            }
        }
    }

    @Test fun guestSosScreen() {
        assumeTrue(args.getString("scenario") == "sos")
        ActivityScenario.launch(ComponentActivity::class.java).use { activity ->
            activity.onActivity { host -> host.setContent { SOSTheme { EmergencyScreen() } } }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            lateinit var model: EmergencyViewModel
            activity.onActivity { host ->
                val locale = if (host.resources.configuration.locales[0].language == "ar") "ar-MA" else "fr-MA"
                model = androidx.lifecycle.ViewModelProvider(host)["emergency-$locale", EmergencyViewModel::class.java]
            }
            fun awaitData() {
                for (i in 1..100) {
                    if (!model.state.value.loading) break
                    Thread.sleep(150)
                }
                assertFalse(model.state.value.loading)
                assertNull(model.state.value.issue)
            }
            awaitData()
            assertTrue(model.state.value.services.any { it.code == "PHASE9" })
            activity.onActivity { model.selectRegion(model.state.value.regions.single { it.code == "PHASE9" }) }
            awaitData()
            assertTrue(model.state.value.cities.any { it.code == "PHASE9" })
            assertTrue(model.state.value.contacts.isEmpty())
        }
    }

    @Test fun permissionScenario() {
        val expected = args.getString("scenario")
        assumeTrue(expected in listOf("NONE", "PRECISE", "APPROXIMATE", "DISABLED"))
        assertEquals(foregroundPermissions.toList(), app.declaredLocationPermissions().toList())
        val source = AndroidPositionSource(app)
        val grant = app.locationGrant()
        if (expected == "DISABLED") {
            assertFalse(source.enabled())
            return
        }
        assertEquals(expected, grant.name)
        if (grant == LocationAccess.NONE) {
            assertThrows(SecurityException::class.java) { runBlocking { source.current(grant) } }
        } else {
            val fix = ActivityScenario.launch(ComponentActivity::class.java).use {
                Thread.sleep(1000)
                runBlocking { withTimeoutOrNull(18000) { source.current(grant) } }
            }
            assertTrue("No usable emulator position", fix?.valid() == true)
            assertEquals(34.02, fix!!.latitude, 0.1)
            assertEquals(-6.83, fix.longitude, 0.1)
        }
    }

    @Test fun externalPreview() {
        assumeTrue(args.getString("scenario") == "destination")
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        ActivityScenario.launch(ComponentActivity::class.java).use { activity ->
            activity.onActivity {
                assertEquals(DestinationResult.OPEN_REQUESTED,
                    ExternalDirectionsLauncher(it).openDestination(MapConfig.initialCenter))
            }
            try {
                for (i in 1..40) {
                    if (ui.rootInActiveWindow?.packageName == "com.google.android.apps.maps") return
                    Thread.sleep(500)
                }
                fail("Expected the emulator's external map activity")
            } finally {
                ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            }
        }
    }

    private fun findButton(node: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.text?.toString() == label || node.viewIdResourceName?.endsWith("/$label") == true) {
            var item: AccessibilityNodeInfo? = node
            while (item != null && !item.isClickable) item = item.parent
            return item
        }
        for (index in 0 until node.childCount) findButton(node.getChild(index), label)?.let { return it }
        return null
    }

    private fun click(vararg labels: String) {
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        ui.serviceInfo = ui.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        repeat(40) {
            val root = ui.rootInActiveWindow
            val button = labels.firstNotNullOfOrNull { findButton(root, it) }
            if (button != null && button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return
            Thread.sleep(250)
        }
        fail("Missing action ${labels.first()}")
    }

    private fun awaitTestRegion(states: StateFlow<MapUiState>, timeoutMs: Long = 35_000) {
        val state = runBlocking {
            withTimeoutOrNull(timeoutMs) { states.first { !it.loading } }
        } ?: throw AssertionError("Regions still loading after $timeoutMs ms")
        when (state.directoryFailure) {
            DirectoryFailure.NETWORK -> fail("Network failure while loading regions")
            DirectoryFailure.OTHER -> fail("Region directory failed (HTTP, decoding or other error)")
            null -> assertTrue("Directory loaded but test region PHASE9 is missing",
                state.regions.any { it.code == "PHASE9" })
        }
    }

    @Test fun regionDiagnostics() {
        fun diagnostic(state: MapUiState): String? {
            val states = kotlinx.coroutines.flow.MutableStateFlow(state)
            return assertThrows(AssertionError::class.java) { awaitTestRegion(states, 250) }.message
        }
        assertEquals("Regions still loading after 250 ms", diagnostic(MapUiState(loading = true)))
        assertEquals("Network failure while loading regions",
            diagnostic(MapUiState(directoryFailure = DirectoryFailure.NETWORK)))
        assertEquals("Region directory failed (HTTP, decoding or other error)",
            diagnostic(MapUiState(directoryFailure = DirectoryFailure.OTHER)))
        assertEquals("Directory loaded but test region PHASE9 is missing", diagnostic(MapUiState()))
    }

    @Test fun mapScenario() {
        val scenario = args.getString("scenario")
        assumeTrue(scenario in listOf("fr", "ar", "offline", "screen", "denial", "markers"))
        val fullScreen = scenario == "screen" || scenario == "denial"
        val arabic = scenario == "ar"
        val config = Configuration(app.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(if (arabic) "ar-MA" else "fr-MA"))
        }
        ActivityScenario.launch(ComponentActivity::class.java).use { activity ->
            lateinit var model: MapViewModel
            activity.onActivity { host ->
                if (!fullScreen) model = MapViewModel(AndroidPositionSource(app))
                host.setContent {
                    CompositionLocalProvider(
                        LocalConfiguration provides config,
                        LocalContext provides (if (fullScreen) host else host.createConfigurationContext(config)),
                        LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
                    ) {
                        SOSTheme {
                            if (fullScreen) MapScreen()
                            else {
                                val state = model.state.collectAsState()
                                androidx.compose.foundation.layout.Column { LibertyMap(model, state.value) }
                            }
                        }
                    }
                }
            }
            val expected = if (scenario == "offline") MapAvailability.OFFLINE else MapAvailability.READY
            if (fullScreen) {
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                activity.onActivity { host ->
                    model = androidx.lifecycle.ViewModelProvider(host)["map-fr-MA", MapViewModel::class.java]
                }
            }
            for (i in 1..85) {
                if (model.state.value.overlay.availability == expected) break
                Thread.sleep(500)
            }
            assertEquals(expected, model.state.value.overlay.availability)
            assertEquals(PositionState.Idle, model.state.value.position)
            if (scenario == "denial") {
                assertEquals(LocationAccess.NONE, app.locationGrant())
                for (target in listOf(PositionState.Denied, PositionState.SettingsRequired)) {
                    click("Utiliser ma position et rechercher")
                    click("permission_deny_button", "permission_deny_and_dont_ask_again_button",
                        "Don’t allow", "Don't allow", "Ne pas autoriser")
                    for (i in 1..30) {
                        if (model.state.value.position == target) break
                        Thread.sleep(200)
                    }
                    assertEquals(target, model.state.value.position)
                }
                assertEquals(MapAvailability.READY, model.state.value.overlay.availability)
                return
            }
            if (scenario == "markers") {
                val category = UUID.randomUUID()
                val marker = MapMarker(UUID.randomUUID(), MapConfig.initialCenter, "Test", setOf(category), 1.0)
                val other = MapMarker(UUID.randomUUID(), Coordinates(34.25, -6.7), "Excluded")
                model.updateOverlay { replace(listOf(other, marker)).filter(MapFilters(category)).select(marker.resourceId) }
                assertEquals(listOf(marker), model.state.value.overlay.visible)
                val rendered = java.util.concurrent.CountDownLatch(1)
                for (i in 1..30) {
                    activity.onActivity { host ->
                        val root = host.window.decorView as android.view.ViewGroup
                        root.descendants.filterIsInstance<MapView>().single().getMapAsync { map ->
                            val destination = marker.destination
                            val pixel = map.projection.toScreenLocation(LatLng(destination.latitude, destination.longitude))
                            val hits = map.queryRenderedFeatures(pixel, "sos-resources")
                            if (hits.any { it.getStringProperty("resourceId") == marker.resourceId.toString() }) {
                                rendered.countDown()
                            }
                        }
                    }
                    if (rendered.await(400, java.util.concurrent.TimeUnit.MILLISECONDS)) break
                }
                assertEquals(0L, rendered.count)
            }
            if (scenario == "screen") awaitTestRegion(model.state)
            else Thread.sleep(if (scenario == "offline") 1000 else 12000)
            val screenshot = checkNotNull(InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            app.openFileOutput("map-$scenario.png", 0).use {
                screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
