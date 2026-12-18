package com.supmti.sos_application.features.resources

import androidx.lifecycle.ViewModel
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

    var pendingCategory: String? = null
    var pendingQuery = ""
    private var searchVersion = 0L

    fun loadHomeData() {
        viewModelScope.launch {
            loadCategories()
            searchResources()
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
        cityId: String? = null,
        feeStatus: String? = null,
    ) {
        val version = ++searchVersion
        viewModelScope.launch {
            if (version != searchVersion) return@launch
            _resourcesState.value = UiState.Loading
            val result = repository.searchResources(q = q?.trim()?.takeIf { it.isNotEmpty() }, categoryId = categoryId, cityId = cityId, feeStatus = feeStatus)
            if (version != searchVersion) return@launch
            when (result) {
                is NetworkResult.Success -> {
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
