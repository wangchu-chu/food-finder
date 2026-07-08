package com.foodfinder.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foodfinder.app.FoodFinderApp
import com.foodfinder.app.data.api.dto.RestaurantResultDto
import com.foodfinder.app.data.repository.RestaurantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ResultListUiState(
    val restaurants: List<RestaurantResultDto> = emptyList(),
    val selectedCategory: String? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val expandedBudget: Boolean = false
)

class ResultListViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = RestaurantRepository(
        (application as FoodFinderApp).database.searchCacheDao()
    )
    private val _uiState = MutableStateFlow(ResultListUiState())
    val uiState: StateFlow<ResultListUiState> = _uiState.asStateFlow()

    fun search(lat: Double, lng: Double, budget: Double, radius: Int, initialCategory: String?) {
        _uiState.value = _uiState.value.copy(
            isLoading = true,
            error = null,
            selectedCategory = initialCategory
        )
        viewModelScope.launch {
            try {
                val response = repository.search(lat, lng, budget, radius, initialCategory)
                _uiState.value = _uiState.value.copy(
                    restaurants = response.restaurants,
                    isLoading = false,
                    expandedBudget = response.expandedBudget
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "搜索失败，请检查网络连接"
                )
            }
        }
    }

    fun setCategory(category: String?) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
    }

    fun filteredRestaurants(): List<RestaurantResultDto> {
        val state = _uiState.value
        return if (state.selectedCategory == null) {
            state.restaurants
        } else {
            state.restaurants.filter { it.category == state.selectedCategory }
        }
    }
}
