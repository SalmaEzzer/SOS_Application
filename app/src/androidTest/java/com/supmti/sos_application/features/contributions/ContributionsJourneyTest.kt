package com.supmti.sos_application.features.contributions

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.supmti.sos_application.BuildConfig
import com.supmti.sos_application.MainActivity
import com.supmti.sos_application.R
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.Language
import com.supmti.sos_application.core.network.SessionState
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class ContributionsJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun guestReturnsToFormAndCanReadBothHistories() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("isolatedM4") == "true" &&
            BuildConfig.API_BASE_URL == "http://10.0.2.2:18090/api/v1/")
        val resourceId = UUID.fromString(requireNotNull(args.getString("resourceId")))
        val activity = compose.activity
        val app = activity.application as SOSApplication
        val client = app.apiClient
        assertEquals(SessionState.Guest, client.sessionManager.state.value)
        fun text(id: Int) = activity.getString(id)
        fun waitFor(label: String) = compose.waitUntil(30000) {
            compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
        }
        fun click(id: Int) {
            waitFor(text(id))
            compose.onNode(hasText(text(id)) and hasClickAction()).performScrollTo().performClick()
        }
        fun fields() = compose.onAllNodes(hasSetTextAction())
        fun profile() {
            compose.onNodeWithContentDescription(text(R.string.profile_title)).performClick()
            waitFor(text(R.string.profile_edit))
        }
        fun home() = compose.onNodeWithText(text(R.string.nav_home)).performClick()
        val password = UUID.randomUUID().toString()
        try {
            click(R.string.proposal_form_title)
            click(R.string.auth_register)
            fields()[1].performTextInput(UUID.randomUUID().toString() + "@example.test")
            fields()[2].performTextInput(password)
            fields()[3].performTextInput(password)
            fields()[3].performImeAction()
            waitFor(text(R.string.proposal_submit))
            fields()[0].performTextReplacement("""{"name":"Test M4"}""")
            Espresso.closeSoftKeyboard()
            click(R.string.proposal_submit)
            val submitted = activity.getString(R.string.proposal_list_item_title,
                text(R.string.proposal_operation_create), text(R.string.proposal_status_submitted))
            waitFor(submitted)
            compose.onNodeWithText(submitted).performClick()
            waitFor(text(R.string.proposal_withdraw_action))
            compose.onNodeWithText(text(R.string.proposal_withdraw_action)).performClick()
            compose.onNodeWithText(text(R.string.proposal_withdraw_confirm)).performClick()
            waitFor(text(R.string.proposal_withdraw_success))
            home()
            profile()
            click(R.string.proposal_list_title)
            waitFor(activity.getString(R.string.proposal_list_item_title,
                text(R.string.proposal_operation_create), text(R.string.proposal_status_withdrawn)))
            Espresso.pressBack()
            click(R.string.report_list_title)
            waitFor(text(R.string.report_list_empty_title))
            compose.onNodeWithText(text(R.string.report_list_new)).performClick()
            waitFor(text(R.string.report_submit))
            fields()[0].performTextReplacement(resourceId.toString())
            Espresso.closeSoftKeyboard()
            click(R.string.report_submit)
            val opened = activity.getString(R.string.report_list_item_title,
                text(R.string.report_type_other), text(R.string.report_status_open))
            waitFor(opened)
            compose.onNodeWithText(opened).performClick()
            waitFor(text(R.string.report_detail_title))
            Espresso.pressBack()
            compose.runOnIdle { app.languages.select(Language.Arabic) }
            val config = android.content.res.Configuration(activity.resources.configuration)
            config.setLocale(java.util.Locale.forLanguageTag("ar-MA"))
            waitFor(activity.createConfigurationContext(config).getString(R.string.report_list_title))
        } finally {
            compose.runOnIdle { app.languages.select(Language.French) }
            runBlocking { client.authRepository.logout() }
        }
    }
}
