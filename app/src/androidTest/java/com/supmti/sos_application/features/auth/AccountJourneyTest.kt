package com.supmti.sos_application.features.auth

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.espresso.Espresso.pressBack
import androidx.test.platform.app.InstrumentationRegistry
import com.supmti.sos_application.MainActivity
import com.supmti.sos_application.R
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.SessionState
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class AccountJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestRegisterAndLogin() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("localAuth") == "true")
        val activity = compose.activity
        val client = (activity.application as SOSApplication).apiClient
        assertTrue(client.sessionManager.state.value == SessionState.Guest)
        assertTrue(runBlocking { client.authRepository.health() } is NetworkResult.Success)

        fun button(id: Int) = compose.onNode(hasText(activity.getString(id)) and hasClickAction())
        fun fields() = compose.onAllNodes(hasSetTextAction())
        fun capture(name: String) {
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            activity.openFileOutput(name, 0).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        fun expectFavorites() {
            compose.waitUntil(30000) {
                compose.onAllNodesWithText("Mes favoris").fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(client.sessionManager.state.value == SessionState.Authenticated)
        }
        val address = UUID.randomUUID().toString() + "@example.test"
        val secret = UUID.randomUUID().toString()
        compose.onNodeWithText("Favoris").performClick()
        button(R.string.auth_guest).performScrollTo().performClick()
        compose.onNodeWithText("Accueil").assertIsSelected()
        assertTrue(client.sessionManager.state.value == SessionState.Guest)
        button(R.string.auth_guest).assertDoesNotExist()
        compose.onNodeWithText("Favoris").performClick()
        fields().assertCountEquals(2)
        capture("sos-login.png")
        compose.onNodeWithContentDescription("SOS, contacts d’urgence").performClick()
        compose.onNodeWithText(activity.getString(R.string.sos_em_title)).assertIsDisplayed()
        compose.onNodeWithText("Favoris").performClick()
        button(R.string.auth_register).performScrollTo().performClick()
        compose.waitForIdle()
        pressBack()
        fields().assertCountEquals(2)
        button(R.string.auth_register).performScrollTo().performClick()
        fields().assertCountEquals(4)
        capture("sos-register.png")
        try {
            fields()[1].performTextInput(address)
            fields()[2].performTextInput(secret)
            fields()[3].performTextInput(secret)
            fields()[3].performImeAction()
            expectFavorites()
            assertTrue(runBlocking { client.authRepository.logout() } is NetworkResult.Success)
            client.sessionManager.expire()
            compose.waitForIdle()
            compose.onNodeWithText(activity.getString(R.string.auth_expired)).assertExists()
            fields().assertCountEquals(2)
            fields()[0].performTextInput(address)
            fields()[1].performTextInput(secret)
            fields()[1].performImeAction()
            expectFavorites()
        } finally {
            if (client.sessionManager.state.value == SessionState.Authenticated) {
                runBlocking { client.authRepository.logout() }
            }
        }
    }
}
