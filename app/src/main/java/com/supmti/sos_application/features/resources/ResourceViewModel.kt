package com.supmti.sos_application.features.resources

import androidx.lifecycle.ViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.supmti.sos_application.core.network.NetworkResult
import com.supmti.sos_application.core.network.UiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ResourceViewModel(
    private val repository: ResourceRepository,
) : ViewModel() {

    private val _resourcesState = MutableStateFlow<UiState<List<ResourceSummaryDto>>>(UiState.Loading)
    val resourcesState: StateFlow<UiState<List<ResourceSummaryDto>>> = _resourcesState.asStateFlow()

    private val _detailState = MutableStateFlow<UiState<ResourceDetailDto>>(UiState.Loading)
    val detailState: StateFlow<UiState<ResourceDetailDto>> = _detailState.asStateFlow()

    private val _categoriesState = MutableStateFlow<UiState<List<CategoryViewDto>>>(UiState.Loading)
    val categoriesState: StateFlow<UiState<List<CategoryViewDto>>> = _categoriesState.asStateFlow()

    var region by androidx.compose.runtime.mutableStateOf<com.supmti.sos_application.features.emergency.RegionDto?>(null)
    var city by androidx.compose.runtime.mutableStateOf<com.supmti.sos_application.features.emergency.CityDto?>(null)
    var areaLanguage: String? = null
    var page by androidx.compose.runtime.mutableIntStateOf(0)
    var hasNext by androidx.compose.runtime.mutableStateOf(false)
    var onlyFree by androidx.compose.runtime.mutableStateOf(false)
    var onlyVerified by androidx.compose.runtime.mutableStateOf(false)
    var pendingCategory: String? = null
    var pendingQuery = ""
    private var searchVersion = 0L

    fun loadHomeData() {
        viewModelScope.launch {
            loadCategories()
            searchResources(feeStatus = null, verified = null)
        }
    }

    fun loadCategories() {
        viewModelScope.launch {
            _categoriesState.value = UiState.Loading
            when (val result = repository.listCategories()) {
                is NetworkResult.Success -> {
                    _categoriesState.value = UiState.Success(result.value.content)
                }
                is NetworkResult.Failure -> {
                    _categoriesState.value = UiState.Error(result.error)
                }
            }
        }
    }

    fun searchResources(
        q: String? = null,
        categoryId: String? = null,
        cityId: String? = city?.id,
        requestedPage: Int = 0,
        verified: Boolean? = true.takeIf { onlyVerified },
        feeStatus: String? = if (onlyFree) "FREE" else null,
    ) {
        val version = ++searchVersion
        viewModelScope.launch {
            if (version != searchVersion) return@launch
            _resourcesState.value = UiState.Loading
            val result = repository.searchResources(q = q?.trim()?.takeIf { it.isNotEmpty() }, categoryId = categoryId, cityId = cityId, regionId = region?.id, page = requestedPage, verified = verified, feeStatus = feeStatus)
            if (version != searchVersion) return@launch
            when (result) {
                is NetworkResult.Success -> {
                    page = result.value.page.page
                    hasNext = result.value.page.hasNext
                    _resourcesState.value = UiState.Success(result.value.content)
                }
                is NetworkResult.Failure -> {
                    _resourcesState.value = UiState.Error(result.error)
                }
            }
        }
    }

    fun loadResourceDetail(resourceId: String) {
        viewModelScope.launch {
            _detailState.value = UiState.Loading
            when (val result = repository.getResourceDetail(resourceId)) {
                is NetworkResult.Success -> {
                    _detailState.value = UiState.Success(result.value)
                }
                is NetworkResult.Failure -> {
                    _detailState.value = UiState.Error(result.error)
                }
            }
        }
    }
}
