package com.foodfinder.service

import com.foodfinder.data.Database
import com.foodfinder.model.GroupDeal
import com.foodfinder.model.Restaurant
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

class RankingServiceTest {

    init {
        Database.init()
    }

    private val sampleRestaurant = Restaurant(
        amapId = "test_1",
        name = "Test Restaurant",
        category = "hotpot",
        avgPrice = 50.0,
        rating = 4.5,
        lat = 39.9050,
        lng = 116.4075,
        address = "Test Address",
        phone = null,
        openHours = null
    )

    @Test
    fun `rank returns higher score for restaurant with matching price`() {
        val exactlyMatching = sampleRestaurant.copy(amapId = "exact")
        val farOff = sampleRestaurant.copy(amapId = "far", avgPrice = 200.0)

        val deals = listOf(GroupDeal("套餐A", 45.0, 80.0, "meituan"))
        val results = RankingService.rank(
            listOf(exactlyMatching, farOff),
            budget = 50.0,
            userLat = 39.9042,
            userLng = 116.4074
        )
        assertTrue(results.isNotEmpty())
        assertTrue(results[0].restaurant.amapId == "exact")
    }

    @Test
    fun `score returns 0 to 100 range`() {
        val deals = emptyList<GroupDeal>()
        val score = RankingService.score(sampleRestaurant, deals, budget = 50.0, distance = 500.0)
        assertTrue(score in 0.0..100.0)
    }

    @Test
    fun `score is higher when group deal exists`() {
        val noDeal = emptyList<GroupDeal>()
        val withDeal = listOf(GroupDeal("套餐A", 30.0, 60.0, "meituan"))

        val scoreNoDeal = RankingService.score(sampleRestaurant, noDeal, budget = 50.0, distance = 500.0)
        val scoreWithDeal = RankingService.score(sampleRestaurant, withDeal, budget = 50.0, distance = 500.0)
        assertTrue(scoreWithDeal > scoreNoDeal)
    }
}
