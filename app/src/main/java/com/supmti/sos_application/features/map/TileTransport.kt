package com.supmti.sos_application.features.map

import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** Separate, anonymous transport for MapLibre. Never derived from SOSApplication.apiClient. */
internal object TileTransport {
    internal fun anonymous(request: Request): Boolean =
        request.isHttps && request.header("Authorization") == null && request.header("Cookie") == null &&
            request.url.username.isEmpty() && request.url.password.isEmpty()

    val client by lazy {
        OkHttpClient.Builder()
            .cookieJar(CookieJar.NO_COOKIES)
            .addNetworkInterceptor { chain ->
                val request = chain.request()
                if (!anonymous(request)) throw IOException("Unsafe map request")
                chain.proceed(request)
            }
            .build()
    }
}
