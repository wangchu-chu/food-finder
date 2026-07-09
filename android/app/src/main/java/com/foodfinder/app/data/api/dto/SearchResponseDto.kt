package com.foodfinder.app.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class SearchResponseDto(
    val restaurants: List<RestaurantResultDto>,
    val total: Int,
    val expandedBudget: Boolean
)

@Serializable
data class RestaurantResultDto(
    val id: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val distance: Double,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val photoUrl: String?,
    val hasGroupDeal: Boolean,
    val lowestDealPrice: Double?,
    val dealPlatform: String?
)
