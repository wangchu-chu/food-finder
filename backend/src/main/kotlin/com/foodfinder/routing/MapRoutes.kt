package com.foodfinder.routing

import com.foodfinder.config.AppConfig
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.net.URLEncoder

fun Application.registerMapRoutes() {
    routing {
        get("/api/map") {
            val lat = call.request.queryParameters["lat"] ?: "39.9042"
            val lng = call.request.queryParameters["lng"] ?: "116.4074"
            val url = "${AppConfig.AMAP_BASE_URL}/staticmap?key=${AppConfig.AMAP_API_KEY}" +
                "&location=$lng,$lat&zoom=15&size=600*300&markers=mid,,A:$lng,$lat"
            call.respond(mapOf("url" to url))
        }
    }
}
