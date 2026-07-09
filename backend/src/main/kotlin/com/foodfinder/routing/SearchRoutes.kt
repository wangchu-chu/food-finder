package com.foodfinder.routing

import com.foodfinder.data.GroupDealDao
import com.foodfinder.data.RestaurantDao
import com.foodfinder.model.RestaurantResult
import com.foodfinder.model.SearchRequest
import com.foodfinder.model.SearchResponse
import com.foodfinder.service.AmapService
import com.foodfinder.service.RankingService
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun Application.registerSearchRoutes() {
    routing {
        post("/api/search") {
            val request = call.receive<SearchRequest>()

            if (request.lat < -90 || request.lat > 90 || request.lng < -180 || request.lng > 180) {
                call.respondText("{\"error\":\"invalid coordinates\"}", ContentType.Application.Json, HttpStatusCode.BadRequest)
                return@post
            }
            if (request.budget <= 0 || request.budget > 100000) {
                call.respondText("{\"error\":\"invalid budget\"}", ContentType.Application.Json, HttpStatusCode.BadRequest)
                return@post
            }
            if (request.radius <= 0 || request.radius > 50000) {
                call.respondText("{\"error\":\"invalid radius, must be 1-50000\"}", ContentType.Application.Json, HttpStatusCode.BadRequest)
                return@post
            }

            val restaurants = try {
                withContext(Dispatchers.IO) {
                    val results = AmapService.searchNearby(request.lat, request.lng, request.radius, request.category)

                    if (results.isNotEmpty()) {
                        RestaurantDao.insertBatch(results)
                    }

                    return@withContext results
                }
            } catch (e: Exception) {
                withContext(Dispatchers.IO) {
                    RestaurantDao.search(request.lat, request.lng, request.radius, request.category)
                }
            }

            if (restaurants.isEmpty()) {
                call.respond(SearchResponse(emptyList(), 0, expandedBudget = false))
                return@post
            }

            var ranked = withContext(Dispatchers.IO) {
                RankingService.rank(restaurants, request.budget, request.lat, request.lng)
            }
            var didExpand = false

            if (ranked.isEmpty() || ranked.all { it.score < 30 }) {
                val expandedBudget = request.budget * 1.3
                val upRanked = withContext(Dispatchers.IO) {
                    RankingService.rank(restaurants, expandedBudget, request.lat, request.lng)
                }
                if (upRanked.isEmpty() || upRanked.all { it.score < 30 }) {
                    val downBudget = request.budget * 0.7
                    val downRanked = withContext(Dispatchers.IO) {
                        RankingService.rank(restaurants, downBudget, request.lat, request.lng)
                    }
                    ranked = if (downRanked.size >= upRanked.size) downRanked else upRanked
                } else {
                    ranked = upRanked
                }
                didExpand = true
            }

            val results = ranked.map { rr ->
                val deals = rr.deals
                RestaurantResult(
                    id = rr.restaurant.amapId,
                    name = rr.restaurant.name,
                    category = rr.restaurant.category,
                    avgPrice = rr.restaurant.avgPrice,
                    distance = rr.distance,
                    rating = rr.restaurant.rating,
                    lat = rr.restaurant.lat,
                    lng = rr.restaurant.lng,
                    address = rr.restaurant.address,
                    photoUrl = rr.restaurant.photoUrl,
                    hasGroupDeal = deals.isNotEmpty(),
                    lowestDealPrice = deals.minOfOrNull { it.price },
                    dealPlatform = deals.firstOrNull()?.platform
                )
            }

            call.respond(SearchResponse(results, results.size, expandedBudget = didExpand))
        }
    }
}
