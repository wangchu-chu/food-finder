package com.foodfinder.routing

import com.foodfinder.config.AppConfig
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.registerCategoryRoutes() {
    routing {
        get("/api/categories") {
            call.respond(AppConfig.CATEGORIES)
        }
    }
}
