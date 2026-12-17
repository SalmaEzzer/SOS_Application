package com.supmti.sos_application

import android.app.Application
import com.supmti.sos_application.core.network.ApiClient
import com.supmti.sos_application.core.network.EncryptedTokenStore

class SOSApplication : Application() {
    val apiClient: ApiClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ApiClient.create(EncryptedTokenStore(this))
    }
}
