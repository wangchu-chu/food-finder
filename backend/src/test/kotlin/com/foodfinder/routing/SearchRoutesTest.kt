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

class SearchRoutesTest {

    @Test
    fun `search endpoint returns 200 with valid request`() = testApplication {
        application {
            install(ContentNegotiation) {
                json()
            }
            registerSearchRoutes()
        }
        val response = client.post("/api/search") {
            contentType(ContentType.Application.Json)
            setBody("""{"lat":39.9042,"lng":116.4074,"budget":50,"radius":1000}""")
        }
        assertEquals(HttpStatusCode.OK, response.status)
    }
}
