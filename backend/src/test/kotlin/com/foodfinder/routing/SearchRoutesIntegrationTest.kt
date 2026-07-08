package com.foodfinder.routing

import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchRoutesIntegrationTest {

    @Test
    fun `search with invalid coordinates returns error`() = testApplication {
        application {
            install(ContentNegotiation) {
                json()
            }
            registerSearchRoutes()
        }
        val response = client.post("/api/search") {
            contentType(ContentType.Application.Json)
            setBody("""{"lat":999,"lng":0,"budget":50,"radius":1000}""")
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertTrue(response.bodyAsText().contains("error"))
    }

    @Test
    fun `search with invalid budget returns error`() = testApplication {
        application {
            install(ContentNegotiation) {
                json()
            }
            registerSearchRoutes()
        }
        val response = client.post("/api/search") {
            contentType(ContentType.Application.Json)
            setBody("""{"lat":39.9,"lng":116.4,"budget":-1,"radius":1000}""")
        }
        assertTrue(response.bodyAsText().contains("error"))
    }

    @Test
    fun `categories endpoint returns map`() = testApplication {
        application {
            install(ContentNegotiation) {
                json()
            }
            registerCategoryRoutes()
        }
        val response = client.get("/api/categories")
        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.bodyAsText().contains("hotpot"))
    }
}
