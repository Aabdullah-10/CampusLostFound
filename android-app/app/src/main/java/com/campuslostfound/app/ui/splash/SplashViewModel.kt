package com.campuslostfound.app.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campuslostfound.app.repository.SessionRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

class SplashViewModel(private val repository: SessionRepository) : ViewModel() {
    private val _destination = MutableStateFlow<SplashDestination?>(null)
    val destination: StateFlow<SplashDestination?> = _destination

    init {
        viewModelScope.launch {
            val start = System.currentTimeMillis()
            val result = coroutineScope {
                val seen = async { repository.hasSeenOnboarding.first() }
                val token = async { repository.authToken.first() }
                Pair(seen.await(), token.await())
            }
            val hasSeenOnboarding: Boolean = result.first
            val authToken: String? = result.second
            val elapsed = System.currentTimeMillis() - start
            delay((3000 - elapsed).coerceAtLeast(0))
            _destination.value = when {
                !hasSeenOnboarding -> SplashDestination.Onboarding
                authToken != null -> SplashDestination.Home
                else -> SplashDestination.Login
            }
        }
    }
}
