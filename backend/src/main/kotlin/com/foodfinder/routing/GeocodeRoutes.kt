package com.foodfinder.routing

import com.foodfinder.service.AmapService
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

fun Application.registerGeocodeRoutes() {
    routing {
        post("/api/geocode") {
            val body = call.receiveText()
            val json = Json.parseToJsonElement(body)
            val address = json.jsonObject["address"]?.jsonPrimitive?.content ?: ""
            if (address.isBlank()) {
                call.respond(mapOf("error" to "empty address"))
                return@post
            }
            val coords = AmapService.geocode(address)
            if (coords != null) {
                call.respond(mapOf("lat" to coords.first.toString(), "lng" to coords.second.toString()))
            } else {
                call.respond(mapOf("error" to "address not found"))
            }
        }
    }
}
