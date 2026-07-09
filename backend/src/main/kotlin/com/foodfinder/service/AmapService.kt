package com.foodfinder.service

import com.foodfinder.config.AppConfig
import com.foodfinder.model.Restaurant
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.serialization.json.*

object AmapService {
    private val client = HttpClient(CIO)
    private val categoryMapping = mapOf(
        "hotpot" to "火锅",
        "bbq" to "烧烤",
        "japanese" to "日本料理",
        "fast_food" to "快餐",
        "dessert" to "甜品|面包甜点",
        "drinks" to "饮品|茶饮|咖啡",
        "chinese" to "中餐",
        "noodles" to "面食|小吃"
    )

    suspend fun searchNearby(
        lat: Double,
        lng: Double,
        radius: Int,
        category: String?,
        page: Int = 1
    ): List<Restaurant> {
        val location = "$lng,$lat"
        val keywords = category?.let { categoryMapping[it] } ?: ""

        val allResults = mutableListOf<Restaurant>()
        for (p in 1..3) {
            val response: HttpResponse = client.get("${AppConfig.AMAP_BASE_URL}/place/around") {
                parameter("key", AppConfig.AMAP_API_KEY)
                parameter("location", location)
                parameter("radius", radius)
                if (keywords.isNotEmpty()) parameter("keywords", keywords)
                parameter("types", "050000")
                parameter("offset", 25)
                parameter("page", p)
                parameter("extensions", "all")
            }

            val body = response.bodyAsText()
            val json = Json.parseToJsonElement(body)
            val pois = json.jsonObject["pois"]?.jsonArray ?: continue

            pois.forEach { poi ->
                try {
                    val obj = poi.jsonObject
                    val bizExt = (obj["biz_ext"] as? JsonObject)
                    val deepInfo = (obj["deep_info"] as? JsonObject)
                    val photos = obj["photos"] as? JsonArray
                    val photoUrl = photos?.firstOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
                    val allPhotoUrls = photos?.mapNotNull { it.jsonObject["url"]?.jsonPrimitive?.contentOrNull } ?: emptyList()
                    allResults.add(Restaurant(
                        amapId = (obj["id"] as? JsonPrimitive)?.content ?: "",
                        name = (obj["name"] as? JsonPrimitive)?.content ?: "",
                        category = (obj["type"] as? JsonPrimitive)?.content?.let { mapAmapType(it) } ?: "other",
                        avgPrice = bizExt?.get("cost")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull(),
                        rating = bizExt?.get("rating")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull(),
                        lat = parseCoord((obj["location"] as? JsonPrimitive)?.content, 1),
                        lng = parseCoord((obj["location"] as? JsonPrimitive)?.content, 0),
                        address = (obj["address"] as? JsonPrimitive)?.content ?: "",
                        photoUrl = photoUrl,
                        allPhotos = allPhotoUrls,
                        phone = deepInfo?.get("tel")?.jsonPrimitive?.contentOrNull,
                        openHours = deepInfo?.get("opentime")?.jsonPrimitive?.contentOrNull
                    ))
                } catch (_: Exception) { }
            }
        }
        return allResults
    }

    suspend fun geocode(address: String): Pair<Double, Double>? {
        val response: HttpResponse = client.get("${AppConfig.AMAP_BASE_URL}/geocode/geo") {
            parameter("key", AppConfig.AMAP_API_KEY)
            parameter("address", address)
        }
        val body = response.bodyAsText()
        val json = Json.parseToJsonElement(body)
        val geocodes = json.jsonObject["geocodes"]?.jsonArray ?: return null
        if (geocodes.isEmpty()) return null
        val location = geocodes[0].jsonObject["location"]?.jsonPrimitive?.content ?: return null
        val parts = location.split(",")
        return Pair(parts[1].toDouble(), parts[0].toDouble())
    }

    private fun parseCoord(location: String?, index: Int): Double {
        if (location == null) return 0.0
        val parts = location.split(",")
        return parts.getOrElse(index) { "0.0" }.toDouble()
    }

    private fun mapAmapType(type: String): String {
        return when {
            type.contains("火锅") -> "hotpot"
            type.contains("烧烤") || type.contains("烤肉") -> "bbq"
            type.contains("日本") || type.contains("日料") -> "japanese"
            type.contains("快餐") -> "fast_food"
            type.contains("甜品") || type.contains("面包") || type.contains("蛋糕") -> "dessert"
            type.contains("饮品") || type.contains("茶饮") || type.contains("咖啡") || type.contains("奶茶") -> "drinks"
            type.contains("中餐") || type.contains("餐厅") -> "chinese"
            type.contains("面食") || type.contains("小吃") -> "noodles"
            else -> "other"
        }
    }
}
