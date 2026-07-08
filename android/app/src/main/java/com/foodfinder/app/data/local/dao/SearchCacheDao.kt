package com.foodfinder.app.data.local.dao

import androidx.room.*
import com.foodfinder.app.data.local.entity.CachedRestaurantEntity

@Dao
interface SearchCacheDao {

    @Query("""
        SELECT * FROM cached_restaurants
        WHERE searchLat BETWEEN :lat - 0.01 AND :lat + 0.01
        AND searchLng BETWEEN :lng - 0.01 AND :lng + 0.01
        AND searchBudget BETWEEN :budget * 0.7 AND :budget * 1.3
        AND searchRadius = :radius
        AND cachedAt > :since
        ORDER BY distance ASC
    """)
    suspend fun getCachedResults(lat: Double, lng: Double, budget: Double, radius: Int, since: Long): List<CachedRestaurantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(restaurants: List<CachedRestaurantEntity>)

    @Query("DELETE FROM cached_restaurants WHERE cachedAt < :before")
    suspend fun deleteOlderThan(before: Long)
}
