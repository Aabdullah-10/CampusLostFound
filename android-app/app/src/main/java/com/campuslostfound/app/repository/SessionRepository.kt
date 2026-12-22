package com.campuslostfound.app.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.campuslostfound.app.data.local.SessionDataStore
import com.campuslostfound.app.data.local.SessionDataStore.clearToken
import com.campuslostfound.app.data.local.SessionDataStore.clearUser
import com.campuslostfound.app.data.local.SessionDataStore.dataStore
import com.campuslostfound.app.data.local.SessionDataStore.readUser
import com.campuslostfound.app.data.local.SessionDataStore.saveToken
import com.campuslostfound.app.data.local.SessionDataStore.saveUser
import com.campuslostfound.app.data.local.SessionDataStore.setOnboardingSeen
import com.campuslostfound.app.data.local.SessionUser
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

    val userRole: Flow<String?> = ds.data.map { preferences ->
        preferences[SessionDataStore.userRoleKey]
    }

    suspend fun setOnboardingSeen() = context.setOnboardingSeen(true)

    suspend fun saveToken(token: String?) = context.saveToken(token)

    suspend fun clearToken() {
        context.clearToken()
        context.clearUser()
    }

    suspend fun saveUser(fullName: String, email: String, phoneNumber: String, role: String = "student") {
        context.saveUser(SessionUser(fullName, email, phoneNumber, role))
    }

    suspend fun readUser(): SessionUser? = context.readUser()

    suspend fun logout() {
        clearToken()
    }

    fun saveProfilePhotoPath(accountKey: String, path: String?) {
        val prefs = context.getSharedPreferences(PROFILE_PREFS_NAME, Context.MODE_PRIVATE)
        val key = profileKey(accountKey)
        if (path.isNullOrBlank()) {
            prefs.edit().remove(key).apply()
        } else {
            prefs.edit().putString(key, path).apply()
        }
    }

    fun getProfilePhotoPath(accountKey: String): String? {
        val prefs = context.getSharedPreferences(PROFILE_PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(profileKey(accountKey), null)
    }

    fun clearProfilePhotoPath(accountKey: String) {
        val prefs = context.getSharedPreferences(PROFILE_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(profileKey(accountKey)).apply()
    }

    fun profileKey(accountKey: String): String {
        val normalized = accountKey.trim().lowercase()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "profile_photo_$hex"
    }

    companion object {
        private const val PROFILE_PREFS_NAME = "profile_photo_prefs"
    }
}
