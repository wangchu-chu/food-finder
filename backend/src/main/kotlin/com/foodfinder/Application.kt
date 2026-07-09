package com.foodfinder

import com.foodfinder.config.AppConfig
import com.foodfinder.data.Database
import com.foodfinder.routing.registerGeocodeRoutes
import com.foodfinder.routing.registerSearchRoutes
import com.foodfinder.routing.registerMapRoutes
import com.foodfinder.routing.registerRestaurantRoutes
import com.foodfinder.routing.registerCategoryRoutes
import com.foodfinder.scheduler.PriceUpdateScheduler
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*

fun main() {
    Database.init()
    PriceUpdateScheduler.start()

    embeddedServer(Netty, port = AppConfig.SERVER_PORT) {
        install(ContentNegotiation) {
            json()
        }
        registerCategoryRoutes()
        registerSearchRoutes()
        registerRestaurantRoutes()
        registerGeocodeRoutes()
        registerMapRoutes()
    }.start(wait = true)
}
