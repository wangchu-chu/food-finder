package com.foodfinder.app.data.api.dto

import kotlinx.serialization.Serializable

@Serializable
data class SearchRequestDto(
    val lat: Double,
    val lng: Double,
    val budget: Double,
    val radius: Int,
    val category: String? = null
)
