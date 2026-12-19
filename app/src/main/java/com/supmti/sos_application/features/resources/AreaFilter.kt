package com.supmti.sos_application.features.resources

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import com.supmti.sos_application.SOSApplication
import com.supmti.sos_application.core.ui.components.SOSCitySelector
import com.supmti.sos_application.features.emergency.*
import kotlinx.coroutines.CancellationException

@Composable
fun AreaFilter(model: ResourceViewModel, changed: () -> Unit) {
    val app = LocalContext.current.applicationContext as SOSApplication
    val api = remember { app.apiClient.createService(EmergencyApi::class.java) }
    val ar = LocalConfiguration.current.locales[0].language == "ar"
    val lang = if (ar) "ar-MA" else "fr-MA"
    var open by remember { mutableStateOf(false) }
    var parent by remember { mutableStateOf<RegionDto?>(null) }
    val all = if (ar) "كل المناطق" else "Toutes les régions"
    suspend fun citiesFor(region: RegionDto): List<CityDto> = buildList {
        var page = 0
        do {
            val result = api.cities(region.id, lang, page++)
            addAll(result.content)
        } while (result.page.hasNext && result.content.isNotEmpty())
    }
    LaunchedEffect(lang, model.region?.id, model.city?.id) {
        val original = model.region ?: return@LaunchedEffect
        if (model.areaLanguage == lang) return@LaunchedEffect
        val city = model.city
        try {
            val translated = api.regions(lang).firstOrNull { it.id == original.id } ?: return@LaunchedEffect
            val translatedCity = city?.let { selected ->
                citiesFor(translated).firstOrNull { it.id == selected.id } ?: return@LaunchedEffect
            }
            if (model.region == original && model.city == city) {
                model.region = translated
                model.city = translatedCity
                model.areaLanguage = lang
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Keep the last known label and filter while offline. */ }
    }
    Box {
        SOSCitySelector(model.city?.name ?: model.region?.name ?: all, { parent = null; open = true })
        if (open) key(parent, lang) {
            var regions by remember { mutableStateOf(emptyList<RegionDto>()) }
            var cities by remember { mutableStateOf(emptyList<CityDto>()) }
            var state by remember { mutableIntStateOf(0) }
            LaunchedEffect(state) {
                if (state == 0) try {
                    val region = parent
                    if (region == null) regions = api.regions(lang) else cities = citiesFor(region)
                    state = 1
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { state = 2 }
            }
            fun select(region: RegionDto?, city: CityDto?) {
                model.areaLanguage = lang
                model.region = region
                model.city = city
                open = false
                changed()
            }
            DropdownMenu(expanded = true, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text(parent?.name ?: all) }, onClick = { select(parent, null) })
                when (state) {
                    0 -> CircularProgressIndicator()
                    2 -> DropdownMenuItem(text = { Text(if (ar) "إعادة المحاولة" else "Réessayer") }, onClick = { state = 0 })
                    else -> {
                        if (regions.isEmpty() && cities.isEmpty()) Text(if (ar) "لا توجد نتائج" else "Aucun résultat")
                        regions.forEach { r -> DropdownMenuItem(text = { Text(r.name) }, onClick = { parent = r }) }
                        cities.forEach { c -> DropdownMenuItem(text = { Text(c.name) }, onClick = { select(parent, c) }) }
                    }
                }
            }
        }
    }
}
