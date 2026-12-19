package com.campuslostfound.backend.plugins

import com.campuslostfound.backend.routes.authRoutes
import com.campuslostfound.backend.routes.healthRoutes
import com.campuslostfound.backend.routes.itemRoutes
import com.campuslostfound.backend.routes.passwordResetPageRoutes
import com.campuslostfound.backend.services.AuthService
import com.campuslostfound.backend.services.ImageStorageService
import com.campuslostfound.backend.services.ItemService
import com.campuslostfound.backend.services.SessionService
import io.ktor.server.application.*
import io.ktor.server.routing.*

fun Application.configureRouting(
    authService: AuthService,
    sessionService: SessionService,
    itemService: ItemService,
    imageStorageService: ImageStorageService
) {
    routing {
        healthRoutes()
        authRoutes(authService, sessionService)
        itemRoutes(itemService, sessionService, imageStorageService)
        passwordResetPageRoutes()
    }
}
