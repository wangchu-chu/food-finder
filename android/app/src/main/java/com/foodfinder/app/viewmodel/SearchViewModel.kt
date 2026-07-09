package com.foodfinder.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodfinder.app.data.api.ApiClient
import com.foodfinder.app.util.LocationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val budget: String = "",
    val radiusKm: String = "3",
    val category: String? = null,
    val currentLat: Double? = null,
    val currentLng: Double? = null,
    val locationText: String = "正在获取位置...",
    val locationError: String? = null,
    val addressInput: String = "",
    val mapUrl: String? = null
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        fetchLocation()
    }

    fun fetchLocation() {
        viewModelScope.launch {
            val loc = try {
                LocationHelper.getCurrentLocation(getApplication())
            } catch (e: Exception) {
                null
            }
            if (loc != null) {
                _uiState.value = _uiState.value.copy(
                    currentLat = loc.first,
                    currentLng = loc.second,
                    locationText = "已定位 (${"%.4f".format(loc.first)}, ${"%.4f".format(loc.second)})",
                    locationError = null
                )
                fetchMapUrl(loc.first, loc.second)
            } else {
                _uiState.value = _uiState.value.copy(
                    locationError = "无法获取位置，请检查定位权限"
                )
            }
        }
    }

    private suspend fun fetchMapUrl(lat: Double, lng: Double) {
        try {
            val result = ApiClient.requireApi().getMapUrl(lat, lng)
            _uiState.value = _uiState.value.copy(mapUrl = result["url"])
        } catch (_: Exception) { }
    }

    fun setAddress(address: String) {
        _uiState.value = _uiState.value.copy(addressInput = address)
    }

    fun searchByAddress() {
        val address = _uiState.value.addressInput.trim()
        if (address.isBlank()) return
        viewModelScope.launch {
            try {
                val result = ApiClient.requireApi().geocode(mapOf("address" to address))
                val lat = result["lat"]?.toDoubleOrNull()
                val lng = result["lng"]?.toDoubleOrNull()
                if (lat != null && lng != null) {
                    _uiState.value = _uiState.value.copy(
                        currentLat = lat,
                        currentLng = lng,
                        locationText = "$address (${"%.4f".format(lat)}, ${"%.4f".format(lng)})",
                        locationError = null
                    )
                    fetchMapUrl(lat, lng)
                } else {
                    _uiState.value = _uiState.value.copy(
                        locationError = "未找到该地址"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    locationError = "地址查询失败"
                )
            }
        }
    }

    fun setBudget(budget: String) {
        _uiState.value = _uiState.value.copy(budget = budget)
    }

    fun setRadius(km: String) {
        _uiState.value = _uiState.value.copy(radiusKm = km)
    }

    fun setCategory(category: String?) {
        _uiState.value = _uiState.value.copy(category = category)
    }

    fun canSearch(): Boolean {
        val state = _uiState.value
        return state.currentLat != null && state.currentLng != null &&
               state.budget.isNotBlank() && state.budget.toDoubleOrNull()?.let { it > 0 } == true
    }
}
