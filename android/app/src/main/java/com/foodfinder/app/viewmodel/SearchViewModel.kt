package com.foodfinder.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodfinder.app.util.LocationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val budget: String = "",
    val radius: Int = 1000,
    val category: String? = null,
    val currentLat: Double? = null,
    val currentLng: Double? = null,
    val locationText: String = "正在获取位置...",
    val locationError: String? = null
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
            } else {
                _uiState.value = _uiState.value.copy(
                    locationError = "无法获取位置，请检查定位权限"
                )
            }
        }
    }

    fun setBudget(budget: String) {
        _uiState.value = _uiState.value.copy(budget = budget)
    }

    fun setRadius(radius: Int) {
        _uiState.value = _uiState.value.copy(radius = radius)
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
