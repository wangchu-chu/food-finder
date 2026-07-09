package com.foodfinder.app.data.api

import com.foodfinder.app.data.api.dto.RestaurantDetailDto
import com.foodfinder.app.data.api.dto.SearchRequestDto
import com.foodfinder.app.data.api.dto.SearchResponseDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface FoodFinderApi {

    @POST("api/search")
    suspend fun search(@Body request: SearchRequestDto): SearchResponseDto

    @GET("api/restaurant/{id}")
    suspend fun getRestaurant(@Path("id") id: String): RestaurantDetailDto

    @GET("api/categories")
    suspend fun getCategories(): Map<String, String>

    @POST("api/geocode")
    suspend fun geocode(@Body body: Map<String, String>): Map<String, String>

    @GET("api/map")
    suspend fun getMapUrl(@Query("lat") lat: Double, @Query("lng") lng: Double): Map<String, String>
}
