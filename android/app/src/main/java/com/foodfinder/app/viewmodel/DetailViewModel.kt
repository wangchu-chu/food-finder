package com.foodfinder.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodfinder.app.FoodFinderApp
import com.foodfinder.app.data.api.dto.RestaurantDetailDto
import com.foodfinder.app.data.repository.RestaurantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailUiState(
    val restaurant: RestaurantDetailDto? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

class DetailViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RestaurantRepository(
        (application as FoodFinderApp).database.searchCacheDao()
    )
    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    fun loadRestaurant(id: String) {
        _uiState.value = DetailUiState(isLoading = true)
        viewModelScope.launch {
            try {
                val detail = repository.getRestaurant(id)
                _uiState.value = DetailUiState(restaurant = detail)
            } catch (e: Exception) {
                _uiState.value = DetailUiState(error = "加载失败")
            }
        }
    }
}
