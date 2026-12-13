package com.campuslostfound.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(val status: String, val service: String)
