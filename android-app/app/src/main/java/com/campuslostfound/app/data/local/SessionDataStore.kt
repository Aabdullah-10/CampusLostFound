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

object SessionDataStore {
    private const val DATASTORE_NAME = "session"

    val hasSeenOnboardingKey = booleanPreferencesKey("has_seen_onboarding")
    val authTokenKey = stringPreferencesKey("auth_token")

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

    suspend fun Context.readHasSeenOnboarding(): Boolean =
        dataStore.data.map { preferences ->
            preferences[hasSeenOnboardingKey] ?: false
        }.first()

    suspend fun Context.readAuthToken(): String? =
        dataStore.data.map { preferences ->
            preferences[authTokenKey]
        }.first()
}
