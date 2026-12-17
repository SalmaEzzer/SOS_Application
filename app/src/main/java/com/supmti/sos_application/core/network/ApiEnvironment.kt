package com.supmti.sos_application.core.network

import com.supmti.sos_application.BuildConfig
import java.net.URI

object ApiEnvironment {
    fun baseUrl(): String {
        val url = BuildConfig.API_BASE_URL.trim()
        require(url.isNotEmpty()) {
            "Configurez SOS_API_BASE_URL_RELEASE en HTTPS pour utiliser le backend en release."
        }
        require(url.endsWith("/")) { "L'URL de l'API doit se terminer par /." }
        val uri = URI(url)
        val isHttps = uri.scheme.equals("https", ignoreCase = true)
        val isDebugHttp = BuildConfig.DEBUG && uri.scheme.equals("http", ignoreCase = true) && isLocalHost(uri.host)
        require(isHttps || isDebugHttp) {
            "HTTPS est obligatoire hors debug; HTTP est réservé aux hôtes locaux en debug."
        }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "L'URL du backend ne doit contenir ni identifiants, ni paramètres, ni fragment."
        }
        require(uri.path.endsWith("/api/v1/")) { "L'URL doit inclure /api/v1/." }
        return url
    }

    private fun isLocalHost(host: String?): Boolean {
        val value = host?.lowercase() ?: return false
        if (value == "localhost" || value == "10.0.2.2") return true
        val parts = value.split(".").mapNotNull(String::toIntOrNull)
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        return parts[0] == 10 ||
            (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 172 && parts[1] in 16..31)
    }
}
