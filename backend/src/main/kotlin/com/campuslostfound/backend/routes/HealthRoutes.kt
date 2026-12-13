package com.campuslostfound.backend.routes

import com.campuslostfound.backend.models.HealthResponse
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Routing.healthRoutes() {
    get("/health") {
        call.respond(HttpStatusCode.OK, HealthResponse("ok", "campus-lost-found-backend"))
    }
}
