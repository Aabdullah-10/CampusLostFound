package com.campuslostfound.backend.models

import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val userId: Long,
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val createdAt: String,
    val role: String = "student"
)

data class UserAuthRecord(
    val user: UserDto,
    val passwordHash: String
)