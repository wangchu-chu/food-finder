package com.foodfinder.service

import com.foodfinder.model.Restaurant
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class AmapServiceTest {

    @Test
    fun `searchNearby returns restaurant list for known location`() = runBlocking {
        val results = AmapService.searchNearby(
            lat = 39.9042,
            lng = 116.4074,
            radius = 1000,
            category = null,
            page = 1
        )
        assertNotNull(results)
        if (results.isNotEmpty()) {
            val first = results[0]
            assertTrue(first.name.isNotBlank())
            assertTrue(first.address.isNotBlank())
        }
    }

    @Test
    fun `searchNearby returns empty list when no restaurants nearby`() = runBlocking {
        val results = AmapService.searchNearby(
            lat = 0.0,
            lng = 0.0,
            radius = 100,
            category = null,
            page = 1
        )
        assertTrue(results.isEmpty())
    }
}
