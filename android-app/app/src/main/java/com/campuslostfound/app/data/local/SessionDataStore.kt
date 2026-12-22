package com.campuslostfound.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

data class SessionUser(
    val fullName: String,
    val email: String,
    val phoneNumber: String,
    val role: String = "student"
)

object SessionDataStore {
    private const val DATASTORE_NAME = "session"

    val hasSeenOnboardingKey = booleanPreferencesKey("has_seen_onboarding")
    val authTokenKey = stringPreferencesKey("auth_token")
    val userFullNameKey = stringPreferencesKey("user_full_name")
    val userEmailKey = stringPreferencesKey("user_email")
    val userPhoneNumberKey = stringPreferencesKey("user_phone_number")
    val userRoleKey = stringPreferencesKey("user_role")

    val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = DATASTORE_NAME)

    suspend fun Context.setOnboardingSeen(seen: Boolean) {
        dataStore.edit { preferences ->
            preferences[hasSeenOnboardingKey] = seen
        }
    }

    suspend fun Context.saveToken(token: String?) {
        dataStore.edit { preferences ->
            if (token == null) {
                preferences.remove(authTokenKey)
            } else {
                preferences[authTokenKey] = token
            }
        }
    }

    suspend fun Context.clearToken() {
        saveToken(null)
    }

    suspend fun Context.saveUser(user: SessionUser) {
        dataStore.edit { preferences ->
            preferences[userFullNameKey] = user.fullName
            preferences[userEmailKey] = user.email
            preferences[userPhoneNumberKey] = user.phoneNumber
            preferences[userRoleKey] = user.role
        }
    }

    suspend fun Context.clearUser() {
        dataStore.edit { preferences ->
            preferences.remove(userFullNameKey)
            preferences.remove(userEmailKey)
            preferences.remove(userPhoneNumberKey)
            preferences.remove(userRoleKey)
        }
    }

    suspend fun Context.readUser(): SessionUser? =
        dataStore.data.map { preferences ->
            val fullName = preferences[userFullNameKey]
            val email = preferences[userEmailKey]
            val phoneNumber = preferences[userPhoneNumberKey]
            val role = preferences[userRoleKey]
            if (fullName != null || email != null || phoneNumber != null || role != null) {
                SessionUser(
                    fullName = fullName.orEmpty(),
                    email = email.orEmpty(),
                    phoneNumber = phoneNumber.orEmpty(),
                    role = role.orEmpty().ifBlank { "student" }
                )
            } else {
                null
            }
        }.first()

    suspend fun Context.readHasSeenOnboarding(): Boolean =
        dataStore.data.map { preferences ->
            preferences[hasSeenOnboardingKey] ?: false
        }.first()

    suspend fun Context.readAuthToken(): String? =
        dataStore.data.map { preferences ->
            preferences[authTokenKey]
        }.first()
}
