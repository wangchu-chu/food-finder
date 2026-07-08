package com.foodfinder.scheduler

import com.foodfinder.data.GroupDealDao
import com.foodfinder.data.RestaurantDao
import com.foodfinder.service.PriceScraperService
import kotlinx.coroutines.*
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

object PriceUpdateScheduler {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val targetTime = LocalTime.of(2, 0)

    fun start() {
        scope.launch {
            while (isActive) {
                val now = LocalDateTime.now()
                val nextRun = if (now.toLocalTime().isAfter(targetTime)) {
                    now.toLocalDate().plusDays(1).atTime(targetTime)
                } else {
                    now.toLocalDate().atTime(targetTime)
                }
                val delayMs = Duration.between(now, nextRun).toMillis()
                delay(delayMs.coerceAtLeast(1000))

                runUpdate()
            }
        }
    }

    private suspend fun runUpdate() {
        try {
            GroupDealDao.clearAll()
            val restaurants = RestaurantDao.search(0.0, 0.0, Int.MAX_VALUE, null)
            for (restaurant in restaurants) {
                val deals = PriceScraperService.scrapePrices(restaurant)
                for (deal in deals) {
                    GroupDealDao.insert(deal, restaurant.amapId)
                }
            }
        } catch (e: Exception) {
            println("PriceUpdateScheduler error: ${e.message}")
        }
    }
}
