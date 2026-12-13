package com.campuslostfound.app.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.campuslostfound.app.data.local.SessionDataStore
import com.campuslostfound.app.data.local.SessionDataStore.clearToken
import com.campuslostfound.app.data.local.SessionDataStore.dataStore
import com.campuslostfound.app.data.local.SessionDataStore.saveToken
import com.campuslostfound.app.data.local.SessionDataStore.setOnboardingSeen
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SessionRepository(private val context: Context) {
    private val ds: DataStore<Preferences> = context.dataStore

    val hasSeenOnboarding: Flow<Boolean> = ds.data.map { preferences ->
        preferences[SessionDataStore.hasSeenOnboardingKey] ?: false
    }

    val authToken: Flow<String?> = ds.data.map { preferences ->
        preferences[SessionDataStore.authTokenKey]
    }

    suspend fun setOnboardingSeen() = context.setOnboardingSeen(true)

    suspend fun saveToken(token: String?) = context.saveToken(token)

    suspend fun clearToken() = context.clearToken()
}
