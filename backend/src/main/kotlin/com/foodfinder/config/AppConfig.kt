package com.foodfinder.config

object AppConfig {
    const val AMAP_API_KEY = "c648163f763f3155beb59cc0b53ca118"
    const val DB_PATH = "foodfinder.db"
    const val SERVER_PORT = 8080
    const val AMAP_BASE_URL = "https://restapi.amap.com/v3"

    val CATEGORIES = mapOf(
        "hotpot" to "火锅",
        "bbq" to "烧烤",
        "japanese" to "日料",
        "fast_food" to "快餐",
        "dessert" to "甜品",
        "drinks" to "饮品",
        "chinese" to "中餐",
        "noodles" to "面食"
    )
}
