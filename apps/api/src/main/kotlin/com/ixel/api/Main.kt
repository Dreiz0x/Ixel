package com.ixel.api

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*

fun main() {
    val port = System.getenv("IXEL_PORT")?.toIntOrNull() ?: 8080
    val dbPath = System.getenv("IXEL_DB_PATH") ?: "ixel.db"

    embeddedServer(Netty, port = port) {
        configurePlugins()
        configureRoutes(dbPath)
    }.start(wait = true)
}

fun Application.configurePlugins() {
    configureSerialization()
    configureStatusPages()
    configureCallLogging()
}
