package com.foodfinder.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_restaurants")
data class CachedRestaurantEntity(
    @PrimaryKey val id: String,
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
    val dealPlatform: String?,
    val searchLat: Double,
    val searchLng: Double,
    val searchBudget: Double,
    val searchRadius: Int,
    val cachedAt: Long = System.currentTimeMillis()
)
