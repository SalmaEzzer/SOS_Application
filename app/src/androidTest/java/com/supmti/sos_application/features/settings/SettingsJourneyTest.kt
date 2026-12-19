package com.supmti.sos_application.features.settings

import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.platform.app.InstrumentationRegistry
import com.supmti.sos_application.BuildConfig
import com.supmti.sos_application.MainActivity
import com.supmti.sos_application.R
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.Language
import com.supmti.sos_application.core.network.*
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.Assume.assumeTrue

class SettingsJourneyTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ui.activity.application as SOSApplication
    private val client get() = app.apiClient
    private val auth get() = client.authRepository

    @Before fun isolatedOnly() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("isolatedSettings") == "true")
        check(BuildConfig.API_BASE_URL == "http://10.0.2.2:18086/api/v1/")
        check(client.sessionManager.state.value == SessionState.Guest)
    }

    private fun waitText(text: String) {
        ui.waitUntil(30000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun click(text: String) {
        ui.onNode(hasText(text) and hasClickAction()).performScrollTo().assertIsEnabled().performClick()
    }

    private fun shot(name: String) {
        if (InstrumentationRegistry.getArguments().getString("screenshots") != "true") return
        ui.waitForIdle()
        Thread.sleep(1000)
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        ui.activity.openFileOutput("phase7-$name.png", 0).use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun chooseArabic() {
        app.languages.select(Language.French)
        ui.onNodeWithContentDescription("Paramètres").performClick()
        click("العربية")
        waitText("الإعدادات")
        assertEquals(LayoutDirection.Rtl, ui.onNodeWithText("الإعدادات").fetchSemanticsNode().layoutInfo.layoutDirection)
        assertEquals(SessionState.Guest, client.sessionManager.state.value)
    }

    @Test fun afterRestart() {
        assertEquals(Language.Arabic, app.languages.language.value)
        ui.onNodeWithText("الرئيسية").assertIsSelected()
        ui.onNodeWithContentDescription("الإعدادات").performClick()
        click("Français")
        waitText("Paramètres")
    }

    @Test fun securityJourney() {
        app.languages.select(Language.French)
        val address = "phase7-" + UUID.randomUUID() + "@example.test"
        val old = UUID.randomUUID().toString()
        val replacement = UUID.randomUUID().toString()
        fun login(password: String) = runBlocking { auth.login(LoginRequest(address, password)) }
        fun denied(password: String) {
            val rejected = login(password)
            assertTrue(rejected is NetworkResult.Failure && rejected.error == NetworkError.InvalidCredentials)
        }
        fun checkProfile(locale: String) {
            val result = runBlocking { auth.currentProfile() }
            assertTrue(result is NetworkResult.Success && result.value.email == address && result.value.preferredLocale == locale)
        }
        fun input(index: Int, value: String) = ui.onAllNodes(hasSetTextAction())[index].performTextReplacement(value)
        try {
            assertTrue(runBlocking { auth.register(RegisterRequest(address, old, "Demo SOS")) } is NetworkResult.Success)
            assertTrue(runBlocking { auth.logout() } is NetworkResult.Success)
            assertTrue(login(old) is NetworkResult.Success)
            checkProfile("fr-MA")
            ui.onNodeWithContentDescription("Mon profil").performClick()
            waitText("Modifier mon profil")
            click("Modifier mon profil")
            ui.onAllNodes(hasSetTextAction())[1].performClick()
            shot("phone")
            click("Annuler")
            ui.onNodeWithContentDescription("Paramètres").performClick()
            waitText("Modifier le mot de passe")
            shot("fr")
            click("العربية")
            waitText("تم تحديث لغة الحساب.")
            checkProfile("ar-MA")
            shot("ar")
            click("Français")
            waitText("Langue du compte mise à jour.")
            checkProfile("fr-MA")
            click("Modifier le mot de passe")
            waitText("Mot de passe actuel")
            shot("password")
            input(0, UUID.randomUUID().toString())
            input(1, replacement)
            input(2, replacement)
            click("Enregistrer")
            waitText("Le mot de passe actuel est incorrect.")
            checkProfile("fr-MA")
            input(0, old)
            ui.waitForIdle()
            ui.onNodeWithText("Le mot de passe actuel est incorrect.").assertDoesNotExist()
            click("Enregistrer")
            ui.waitUntil(30000) {
                val failures = listOf(R.string.wrong_current, R.string.auth_failure, R.string.auth_server,
                    R.string.auth_offline, R.string.security_retry, R.string.auth_mismatch)
                failures.forEach { id ->
                    if (ui.onAllNodesWithText(ui.activity.getString(id)).fetchSemanticsNodes().isNotEmpty()) {
                        error("Security error " + ui.activity.resources.getResourceEntryName(id))
                    }
                }
                ui.onAllNodesWithText("Se connecter").fetchSemanticsNodes().isNotEmpty()
            }
            assertNull(client.sessionManager.currentTokens())
            denied(old)
            assertTrue(login(replacement) is NetworkResult.Success)
            checkProfile("fr-MA")
            waitText("Modifier mon profil")
            ui.onNodeWithContentDescription("Paramètres").performClick()
            click("Supprimer mon compte")
            click("Annuler")
            checkProfile("fr-MA")
            click("Supprimer mon compte")
            input(0, replacement)
            ui.onNodeWithText("Je comprends que cette suppression est irréversible.").performScrollTo().performClick()
            click("Supprimer mon compte")
            waitText("Supprimer définitivement ce compte ?")
            shot("delete")
            ui.onNode(hasText("Annuler") and hasAnyAncestor(isDialog())).performClick()
            checkProfile("fr-MA")
            click("Supprimer mon compte")
            ui.onNodeWithText("Supprimer définitivement").performClick()
            waitText("Comment pouvons-nous vous aider ?")
            assertNull(client.sessionManager.currentTokens())
            denied(replacement)
            ui.onNodeWithContentDescription("SOS, contacts d’urgence").performClick()
            waitText(ui.activity.getString(com.supmti.sos_application.R.string.sos_em_title))
        } finally {
            if (client.sessionManager.state.value == SessionState.Authenticated) runBlocking { auth.logout() }
            app.languages.select(Language.French)
        }
    }
}
