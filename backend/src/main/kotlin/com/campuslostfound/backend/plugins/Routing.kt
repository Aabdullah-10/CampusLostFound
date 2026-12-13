package com.campuslostfound.backend.plugins

import com.campuslostfound.backend.routes.healthRoutes
import io.ktor.server.application.*
import io.ktor.server.routing.*

fun Application.configureRouting() {
    routing {
        healthRoutes()
    }
}
