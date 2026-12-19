package com.supmti.sos_application.features.profile

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.supmti.sos_application.MainActivity
import com.supmti.sos_application.R
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.SessionState
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ProfileJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun guestToProfileAndBack() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("localAuth") == "true")
        val activity = compose.activity
        val client = (activity.application as SOSApplication).apiClient
        val auth = client.authRepository
        assertTrue(client.sessionManager.state.value == SessionState.Guest)
        fun label(id: Int) = activity.getString(id)
        fun button(id: Int) = compose.onNode(hasText(label(id)) and hasClickAction())
        fun fields() = compose.onAllNodes(hasSetTextAction())
        fun openProfile() = compose.onNodeWithContentDescription(label(R.string.profile_title)).performClick()
        fun waitText(text: String) = compose.waitUntil(30000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        val address = UUID.randomUUID().toString() + "@example.test"
        val password = UUID.randomUUID().toString()
        val name = "Test Profil"
        val phone = "0000000000"
        try {
            openProfile()
            fields().assertCountEquals(2)
            button(R.string.auth_register).performScrollTo().performClick()
            fields()[1].performTextInput(address)
            fields()[2].performTextInput(password)
            fields()[3].performTextInput(password)
            fields()[3].performImeAction()
            waitText(label(R.string.profile_edit))
            compose.onNodeWithText(address).assertExists()
            button(R.string.profile_edit).performScrollTo().performClick()
            fields().assertCountEquals(2)
            fields()[0].performTextReplacement(name)
            fields()[1].performTextReplacement(phone)
            button(R.string.profile_save).performScrollTo().performClick()
            waitText(label(R.string.profile_saved))
            compose.onNodeWithText(name).assertExists()
            compose.onNodeWithText(phone).assertExists()
            val server = runBlocking { auth.currentProfile() }
            assertTrue(server is NetworkResult.Success && server.value.displayName == name &&
                server.value.phone == phone && server.value.email == address)
            button(R.string.profile_logout).performScrollTo().performClick()
            compose.onNode(hasText(label(R.string.profile_logout)) and hasClickAction() and
                hasAnyAncestor(isDialog())).performClick()
            compose.waitUntil(30000) { client.sessionManager.state.value == SessionState.Guest }
            assertNull(client.sessionManager.currentTokens())
            compose.onNodeWithText("Accueil").assertIsSelected()
            compose.onNodeWithText(address).assertDoesNotExist()
            compose.onNodeWithContentDescription("SOS, contacts d’urgence").performClick()
            compose.onNodeWithText(activity.getString(R.string.sos_em_title)).assertIsDisplayed()
            compose.onNodeWithText("Accueil").performClick()
            openProfile()
            fields().assertCountEquals(2)
            compose.onNodeWithText(name).assertDoesNotExist()
            compose.onNodeWithText(address).assertDoesNotExist()
            compose.onNodeWithText(phone).assertDoesNotExist()
            button(R.string.auth_guest).performScrollTo().performClick()
        } finally {
            if (client.sessionManager.state.value == SessionState.Authenticated) {
                runBlocking { auth.logout() }
            }
        }
    }
}
