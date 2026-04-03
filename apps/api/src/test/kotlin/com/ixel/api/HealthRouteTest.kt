package com.ixel.api

import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import org.junit.jupiter.api.Test
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class HealthRouteTest {

    @Test
    fun `GET health returns 200 with ok status`() = testApplication {
        application {
            configurePlugins()
            configureRoutes(":memory:")
        }
        val response = client.get("/health")
        response.status shouldBe HttpStatusCode.OK
        response.bodyAsText() shouldContain "ok"
    }

    @Test
    fun `GET unknown route returns 404`() = testApplication {
        application {
            configurePlugins()
            configureRoutes(":memory:")
        }
        val response = client.get("/nonexistent")
        response.status shouldBe HttpStatusCode.NotFound
    }

    @Test
    fun `GET projects returns empty list initially`() = testApplication {
        application {
            configurePlugins()
            configureRoutes(":memory:")
        }
        val response = client.get("/projects")
        response.status shouldBe HttpStatusCode.OK
        response.bodyAsText() shouldContain "[]"
    }
}
