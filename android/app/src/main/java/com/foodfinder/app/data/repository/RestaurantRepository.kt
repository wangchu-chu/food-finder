package com.foodfinder.app.data.repository

import com.foodfinder.app.data.api.ApiClient
import com.foodfinder.app.data.api.dto.RestaurantDetailDto
import com.foodfinder.app.data.api.dto.SearchRequestDto
import com.foodfinder.app.data.api.dto.SearchResponseDto
import com.foodfinder.app.data.local.dao.SearchCacheDao
import com.foodfinder.app.data.local.entity.CachedRestaurantEntity

class RestaurantRepository(private val cacheDao: SearchCacheDao) {

    suspend fun search(lat: Double, lng: Double, budget: Double, radius: Int, category: String?): SearchResponseDto {
        val request = SearchRequestDto(lat, lng, budget, radius, category)
        return try {
            val response = ApiClient.requireApi().search(request)
            cacheResults(response, lat, lng, budget, radius)
            response
        } catch (e: Exception) {
            val cached = getCached(lat, lng, budget, radius)
            if (cached.isNotEmpty()) {
                SearchResponseDto(
                    restaurants = cached.map { it.toResultDto() },
                    total = cached.size,
                    expandedBudget = false
                )
            } else throw e
        }
    }

    suspend fun getRestaurant(id: String): RestaurantDetailDto {
        return ApiClient.requireApi().getRestaurant(id)
    }

    suspend fun getCategories(): Map<String, String> {
        return ApiClient.requireApi().getCategories()
    }

    private suspend fun cacheResults(response: SearchResponseDto, lat: Double, lng: Double, budget: Double, radius: Int) {
        cacheDao.deleteOlderThan(System.currentTimeMillis() - 3600_000)
        val entities = response.restaurants.map { r ->
            CachedRestaurantEntity(
                id = r.id, name = r.name, category = r.category,
                avgPrice = r.avgPrice, distance = r.distance, rating = r.rating,
                lat = r.lat, lng = r.lng, address = r.address, photoUrl = r.photoUrl,
                hasGroupDeal = r.hasGroupDeal, lowestDealPrice = r.lowestDealPrice,
                dealPlatform = r.dealPlatform,
                searchLat = lat, searchLng = lng, searchBudget = budget, searchRadius = radius
            )
        }
        cacheDao.insertAll(entities)
    }

    private suspend fun getCached(lat: Double, lng: Double, budget: Double, radius: Int): List<CachedRestaurantEntity> {
        val since = System.currentTimeMillis() - 3600_000
        return cacheDao.getCachedResults(lat, lng, budget, radius, since)
    }

    private fun CachedRestaurantEntity.toResultDto() = com.foodfinder.app.data.api.dto.RestaurantResultDto(
        id = id, name = name, category = category, avgPrice = avgPrice,
        distance = distance, rating = rating, lat = lat, lng = lng, address = address,
        photoUrl = photoUrl,
        hasGroupDeal = hasGroupDeal, lowestDealPrice = lowestDealPrice, dealPlatform = dealPlatform
    )
}
