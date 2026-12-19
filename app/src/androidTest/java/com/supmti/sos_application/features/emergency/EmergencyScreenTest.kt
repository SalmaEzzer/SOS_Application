package com.supmti.sos_application.features.emergency

import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import org.junit.After
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.platform.app.InstrumentationRegistry
import com.supmti.sos_application.core.ui.theme.SOSTheme
import java.io.File
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class EmergencyScreenTest {
    private var scenario: ActivityScenario<ComponentActivity>? = null

    @After fun close() { scenario?.close() }
    private val instrumentation: Instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val region = RegionDto("R", "TEST", "Région de test")
    private val service = ServiceDto("S", "TEST", "Service de test")
    private val city = CityDto("C", "TEST", "Ville de test", region)
    private val fake = object : EmergencyApi {
        override suspend fun regions(locale: String) = listOf(
            if (locale == "ar-MA") region.copy(name = "جهة اختبار") else region,
        )
        override suspend fun cities(regionId: String, locale: String, page: Int, size: Int) =
            EmergencyPage(listOf(city), PageInfo(0, size, 1, 1, false))
        override suspend fun services(locale: String) = listOf(
            if (locale == "ar-MA") service.copy(name = "خدمة اختبار") else service,
        )
        override suspend fun contacts(regionId: String, cityId: String?, serviceId: String?, locale: String,
                                      page: Int, size: Int): EmergencyPage<ContactDto> {
            val rows = if (locale == "ar-MA") emptyList() else listOf(
                ContactDto("T", service, region, city, "NON-DIALABLE", "PUBLISHED", "VERIFIED",
                    "2025-01-01T00:00:00Z", "2099-01-01T00:00:00Z", SourceDto("Source de test", "Test")),
            )
            return EmergencyPage(rows, PageInfo(0, size, rows.size.toLong(), 1, false))
        }
        override suspend fun contact(contactId: String, locale: String): ContactDto = error("No dialable contact")
    }

    private fun render(arabic: Boolean) {
        val config = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(if (arabic) "ar-MA" else "fr-MA"))
        }
        val translated = context.createConfigurationContext(config)
        scenario = ActivityScenario.launch(ComponentActivity::class.java)
        scenario!!.onActivity { activity -> activity.setContent {
            CompositionLocalProvider(
                LocalConfiguration provides config,
                LocalContext provides translated,
                LocalLayoutDirection provides if (arabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
                androidx.compose.ui.platform.LocalResources provides translated.resources,
            ) { SOSTheme { EmergencyRoute(fake) } }
        } }
    }

    private fun await(condition: () -> Boolean) {
        repeat(100) {
            if (condition()) return
            Thread.sleep(100)
        }
        error("Timed out waiting for Android UI")
    }

    private fun find(root: AccessibilityNodeInfo?, text: String): AccessibilityNodeInfo? {
        if (root == null) return null
        if (root.isVisibleToUser && root.text?.contains(text) == true) return root
        for (i in 0 until root.childCount) find(root.getChild(i), text)?.let { return it }
        return null
    }

    private fun node(text: String): AccessibilityNodeInfo {
        var match: AccessibilityNodeInfo? = null
        try {
            await {
                val root = instrumentation.uiAutomation.rootInActiveWindow
                match = find(root, text)
                match != null
            }
        } catch (ex: IllegalStateException) {
            error("Missing UI text: " + text)
        }
        return checkNotNull(match)
    }

    private fun button(text: String): AccessibilityNodeInfo {
        var target = node(text)
        while (!target.isClickable && target.parent != null) target = target.parent
        return target
    }

    private fun click(text: String) {
        assertTrue(text, button(text).performAction(AccessibilityNodeInfo.ACTION_CLICK))
        instrumentation.waitForIdleSync()
        Thread.sleep(350)
    }

    private fun capture(name: String) {
        instrumentation.waitForIdleSync()
        Thread.sleep(500)
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(context.cacheDir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun guestFrenchWithDisabledDial() {
        render(false)
        click("Choisir une région")
        click("Région de test")
        click("Toute la région")
        click("Ville de test")
        click("Service de test")
        node("Source de test")
        assertFalse(button("Numéro indisponible").isEnabled)
        capture("sos-fr.png")
    }

    @Test fun arabicEmpty() {
        render(true)
        click("اختر جهة")
        click("جهة اختبار")
        node("لا توجد جهة اتصال موثَّقة")
        capture("sos-ar.png")
    }

    @Test fun openEmptyDialerOnly() {
        val intent = dialIntent(null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        assertEquals(Intent.ACTION_DIAL, intent.action)
        assertNull(intent.data)
        val telecom = context.getSystemService(android.telecom.TelecomManager::class.java)
        val expected = telecom.defaultDialerPackage
        assertNotNull(expected)
        context.startActivity(intent)
        try {
            await {
                instrumentation.uiAutomation.rootInActiveWindow?.packageName?.toString() == expected
            }
        } finally {
            instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        }
    }
}
