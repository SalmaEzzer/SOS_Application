package com.supmti.sos_application.core.network

import android.security.NetworkSecurityPolicy
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NetworkSecurityPolicyTest {

    @Test
    fun testCleartextTrafficPolicyForHosts() {
        val policy = NetworkSecurityPolicy.getInstance()

        assertTrue("Cleartext traffic should be permitted for 10.0.2.2 in debug",
            policy.isCleartextTrafficPermitted("10.0.2.2"))

        assertFalse("Cleartext traffic should be forbidden for example.com",
            policy.isCleartextTrafficPermitted("example.com"))
    }
}
