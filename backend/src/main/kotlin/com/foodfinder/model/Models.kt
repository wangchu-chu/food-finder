package com.foodfinder.model

import kotlinx.serialization.Serializable

@Serializable
data class SearchRequest(
    val lat: Double,
    val lng: Double,
    val budget: Double,
    val radius: Int,
    val category: String? = null
)

@Serializable
data class SearchResponse(
    val restaurants: List<RestaurantResult>,
    val total: Int,
    val expandedBudget: Boolean
)

@Serializable
data class RestaurantResult(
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

@Serializable
data class RestaurantDetail(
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
    val groupDeals: List<GroupDeal>
)

@Serializable
data class GroupDeal(
    val title: String,
    val price: Double,
    val originalPrice: Double?,
    val platform: String
)

data class Restaurant(
    val amapId: String,
    val name: String,
    val category: String,
    val avgPrice: Double?,
    val rating: Double?,
    val lat: Double,
    val lng: Double,
    val address: String,
    val photoUrl: String? = null,
    val allPhotos: List<String> = emptyList(),
    val phone: String?,
    val openHours: String?
)
