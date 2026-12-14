package com.campuslostfound.app.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campuslostfound.app.repository.SessionRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

class SplashViewModel(private val repository: SessionRepository) : ViewModel() {
    private val _destination = MutableStateFlow<SplashDestination?>(null)
    val destination: StateFlow<SplashDestination?> = _destination

    private val _animationFinished = MutableStateFlow<Boolean>(false)
    val animationFinished: StateFlow<Boolean> = _animationFinished

    val navigateTo: Flow<SplashDestination?> = combine(destination, animationFinished) { d, done ->
        if (done) d else null
    }

    private var navigated = false

    init {
        viewModelScope.launch {
            val result = coroutineScope {
                val seen = async { repository.hasSeenOnboarding.first() }
                val token = async { repository.authToken.first() }
                Pair(seen.await(), token.await())
            }
            val hasSeenOnboarding: Boolean = result.first
            val authToken: String? = result.second
            _destination.value = when {
                !hasSeenOnboarding -> SplashDestination.Onboarding
                authToken != null -> SplashDestination.Home
                else -> SplashDestination.Login
            }
        }
    }

    fun onProgressAnimationFinished() {
        _animationFinished.value = true
    }

    fun tryNavigate(destination: SplashDestination): Boolean {
        if (navigated) return false
        navigated = true
        return true
    }
}
