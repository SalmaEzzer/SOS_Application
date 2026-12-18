package com.supmti.sos_application

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.supmti.sos_application.core.navigation.SOSNavigation
import com.supmti.sos_application.core.LocalizedContent
import com.supmti.sos_application.core.ui.theme.SOSTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val permission = "android.permission.ACCESS_LOCAL_NETWORK"
        val request = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { showSos() }
        if (BuildConfig.DEBUG && android.os.Build.VERSION.SDK_INT >= 37 &&
            android.net.Uri.parse(BuildConfig.API_BASE_URL).host == "10.0.2.2" &&
            checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            request.launch(permission)
        } else showSos()
    }

    private fun showSos() {
        setContent {
            LocalizedContent((application as SOSApplication).languages) {
                SOSTheme { SOSNavigation() }
            }
        }
    }
}
