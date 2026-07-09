package com.foodfinder.app.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class RestaurantDetailDto(
    val id: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val rating: Double?,
    val photoUrl: String?,
    val allPhotos: List<String>,
    val lat: Double,
    val lng: Double,
    val address: String,
    val phone: String?,
    val openHours: String?,
    val groupDeals: List<GroupDealDto>
)

@Serializable
data class GroupDealDto(
    val title: String,
    val price: Double,
    val originalPrice: Double?,
    val platform: String
)
