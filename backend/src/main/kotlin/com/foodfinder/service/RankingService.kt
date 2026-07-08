package com.foodfinder.service

import com.foodfinder.data.GroupDealDao
import com.foodfinder.model.GroupDeal
import com.foodfinder.model.Restaurant
import kotlin.math.abs
import kotlin.math.exp

object RankingService {
    private const val RADIUS_EARTH = 6371000.0

    fun rank(
        restaurants: List<Restaurant>,
        budget: Double,
        userLat: Double,
        userLng: Double
    ): List<RankedRestaurant> {
        return restaurants
            .map { restaurant ->
                val distance = haversineDistance(userLat, userLng, restaurant.lat, restaurant.lng)
                val deals = GroupDealDao.findByRestaurantId(restaurant.amapId)
                val score = score(restaurant, deals, budget, distance)
                RankedRestaurant(restaurant, score, distance, deals)
            }
            .sortedByDescending { it.score }
            .take(50)
    }

    fun score(restaurant: Restaurant, deals: List<GroupDeal>, budget: Double, distance: Double): Double {
        var totalScore = 0.0

        val avgPrice = restaurant.avgPrice
        if (avgPrice != null && avgPrice > 0) {
            val priceDiff = abs(avgPrice - budget) / budget.coerceAtLeast(1.0)
            val priceScore = 100.0 * exp(-priceDiff)
            totalScore += priceScore * 0.4
        } else {
            totalScore += 50.0 * 0.4
        }

        val distanceKm = distance / 1000.0
        val distanceScore = 100.0 * exp(-distanceKm / 2.0)
        totalScore += distanceScore * 0.3

        if (deals.isNotEmpty()) {
            val lowestDeal = deals.minOf { it.price }
            val discount = if (lowestDeal > 0 && avgPrice != null && avgPrice > 0) {
                (1.0 - lowestDeal / avgPrice).coerceIn(0.0, 1.0)
            } else 0.3
            totalScore += discount * 100.0 * 0.2
        }

        val rating = restaurant.rating ?: 3.0
        val ratingScore = (rating / 5.0) * 100.0
        totalScore += ratingScore * 0.1

        return totalScore
    }

    private fun haversineDistance(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                Math.sin(dLng / 2) * Math.sin(dLng / 2)
        val c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
        return RADIUS_EARTH * c
    }
}

data class RankedRestaurant(
    val restaurant: Restaurant,
    val score: Double,
    val distance: Double,
    val deals: List<GroupDeal>
)
