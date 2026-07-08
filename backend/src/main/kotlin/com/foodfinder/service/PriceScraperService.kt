package com.foodfinder.service

import com.foodfinder.model.GroupDeal
import com.foodfinder.model.Restaurant
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*

object PriceScraperService {
    private val client = HttpClient(CIO)

    suspend fun scrapePrices(restaurant: Restaurant): List<GroupDeal> {
        val deals = mutableListOf<GroupDeal>()
        try {
            val meituanDeals = scrapeMeituan(restaurant.name, restaurant.lat, restaurant.lng)
            deals.addAll(meituanDeals)
        } catch (_: Exception) { }

        try {
            val douyinDeals = scrapeDouyin(restaurant.name, restaurant.lat, restaurant.lng)
            deals.addAll(douyinDeals)
        } catch (_: Exception) { }

        return deals
    }

    private suspend fun scrapeMeituan(name: String, lat: Double, lng: Double): List<GroupDeal> {
        val encodedName = java.net.URLEncoder.encode(name, "UTF-8")
        val url = "https://i.meituan.com/s/%E7%BE%8E%E9%A3%9F?q=$encodedName"
        client.get(url)
        return emptyList()
    }

    private suspend fun scrapeDouyin(name: String, lat: Double, lng: Double): List<GroupDeal> {
        val encodedName = java.net.URLEncoder.encode(name, "UTF-8")
        val url = "https://www.douyin.com/search/$encodedName?type=general"
        client.get(url)
        return emptyList()
    }
}
