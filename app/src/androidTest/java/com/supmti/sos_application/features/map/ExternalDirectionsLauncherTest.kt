package com.supmti.sos_application.features.map

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import org.junit.Assert.*
import org.junit.Test

class ExternalDirectionsLauncherTest {
    // No base context: any lookup of permissions, location or account data would fail.
    @Test fun implicitViewContainsOnlyDestination() {
        var captured: Intent? = null
        val context = object : ContextWrapper(null) {
            override fun startActivity(intent: Intent) { captured = intent }
        }
        val launcher = ExternalDirectionsLauncher(context)
        assertNull(captured)
        assertEquals(DestinationResult.OPEN_REQUESTED, launcher.openDestination(Coordinates(0.0, -0.5)))
        val intent = checkNotNull(captured)
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("geo:0,-0.5?q=0,-0.5", intent.dataString)
        assertNull(intent.component)
        assertNull(intent.`package`)
        assertNull(intent.extras)
        assertNull(intent.clipData)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, intent.flags)
    }

    @Test fun missingHandlerIsReported() {
        val context = object : ContextWrapper(null) {
            override fun startActivity(intent: Intent) { throw ActivityNotFoundException() }
        }
        assertEquals(DestinationResult.NO_APP,
            ExternalDirectionsLauncher(context).openDestination(Coordinates(0.0, 0.0)))
    }
}
