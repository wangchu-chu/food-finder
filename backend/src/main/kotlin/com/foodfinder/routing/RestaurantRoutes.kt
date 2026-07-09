package com.foodfinder.routing

import com.foodfinder.data.GroupDealDao
import com.foodfinder.data.RestaurantDao
import com.foodfinder.model.RestaurantDetail
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.registerRestaurantRoutes() {
    routing {
        get("/api/restaurant/{id}") {
            val id = call.parameters["id"] ?: throw IllegalArgumentException("Missing restaurant id")
            val restaurant = RestaurantDao.findByAmapId(id)

            if (restaurant == null) {
                call.respond(mapOf("error" to "not found"))
                return@get
            }

            val deals = GroupDealDao.findByRestaurantId(id)

            call.respond(
                RestaurantDetail(
                    id = restaurant.amapId,
                    name = restaurant.name,
                    category = restaurant.category,
                    avgPrice = restaurant.avgPrice,
                    rating = restaurant.rating,
                    photoUrl = restaurant.photoUrl,
                    allPhotos = restaurant.allPhotos,
                    lat = restaurant.lat,
                    lng = restaurant.lng,
                    address = restaurant.address,
                    phone = restaurant.phone,
                    openHours = restaurant.openHours,
                    groupDeals = deals
                )
            )
        }
    }
}
