package com.supmti.sos_application.features.favorites

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.network.SessionState
import com.supmti.sos_application.features.resources.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.http.*

internal interface FavoriteApi {
    @GET("favorites") suspend fun list(@Query("page") page: Int): PageResponseDto<ResourceSummaryDto>
    @PUT("favorites/{id}") suspend fun add(@Path("id") id: String)
    @DELETE("favorites/{id}") suspend fun remove(@Path("id") id: String)
}

@Composable
internal fun FavoriteActions(id: String, report: () -> Unit, login: () -> Unit) {
    val client = (LocalContext.current.applicationContext as SOSApplication).apiClient
    val session by client.sessionManager.state.collectAsState()
    val ar = LocalConfiguration.current.locales[0].language == "ar"
    val scope = rememberCoroutineScope()
    var status by remember(id, session) { mutableIntStateOf(0) }
    Row {
        TextButton(enabled = status != 1 && status != 2, onClick = {
            if (session != SessionState.Authenticated) login()
            else scope.launch {
                status = 1
                try {
                    client.createService(FavoriteApi::class.java).add(id)
                    status = 2
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { status = 3 }
            }
        }) {
            Text(when (status) {
                1 -> "…"
                2 -> if (ar) "تمت الإضافة" else "Ajouté aux favoris"
                3 -> if (ar) "إعادة المحاولة" else "Réessayer"
                else -> if (ar) "إضافة إلى المفضلة" else "Ajouter aux favoris"
            })
        }
        TextButton(onClick = report) { Text(if (ar) "إبلاغ" else "Signaler") }
    }
}

@Composable
internal fun FavoriteList(open: (String) -> Unit, empty: @Composable () -> Unit) {
    val client = (LocalContext.current.applicationContext as SOSApplication).apiClient
    val api = remember { client.createService(FavoriteApi::class.java) }
    val ar = LocalConfiguration.current.locales[0].language == "ar"
    val scope = rememberCoroutineScope()
    var page by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<PageResponseDto<ResourceSummaryDto>?>(null) }
    LaunchedEffect(page, reload, ar) {
        result = null
        error = false
        try {
            val response = api.list(page)
            if (page > 0 && response.content.isEmpty()) page-- else result = response
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { error = true }
    }
    val data = result
    when {
        error -> TextButton(onClick = { reload++ }) { Text(if (ar) "إعادة المحاولة" else "Réessayer") }
        data == null -> CircularProgressIndicator()
        data.content.isEmpty() -> empty()
        else -> LazyColumn {
            items(data.content, key = { it.id }) { item ->
                Row(Modifier.fillMaxWidth()) {
                    TextButton(modifier = Modifier.weight(1f), onClick = { open(item.id) }) { Text(item.name) }
                    TextButton(onClick = {
                        scope.launch {
                            try { api.remove(item.id); reload++ }
                            catch (e: CancellationException) { throw e }
                            catch (_: Exception) { error = true }
                        }
                    }) { Text(if (ar) "إزالة" else "Retirer") }
                }
            }
            item {
                if (page > 0) TextButton(onClick = { page-- }) { Text(if (ar) "السابق" else "Précédent") }
                if (data.page.hasNext) TextButton(onClick = { page++ }) { Text(if (ar) "التالي" else "Suivant") }
            }
        }
    }
}
