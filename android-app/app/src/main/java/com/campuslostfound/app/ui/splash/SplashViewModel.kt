package com.campuslostfound.app.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.campuslostfound.app.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SplashViewModel(private val sessionRepository: SessionRepository) : ViewModel() {
    private val _destination = MutableStateFlow<SplashDestination?>(null)
    val destination: StateFlow<SplashDestination?> = _destination

    private val _animationFinished = MutableStateFlow(false)
    val animationFinished: StateFlow<Boolean> = _animationFinished

    val navigateTo: Flow<SplashDestination?> = combine(destination, animationFinished) { d, done ->
        if (done) d else null
    }

    private var navigated = false

    init {
        viewModelScope.launch {
            val token = sessionRepository.authToken.first()
            _destination.value = if (!token.isNullOrBlank()) SplashDestination.Home else SplashDestination.SignUp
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

    class Factory(private val sessionRepository: SessionRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SplashViewModel(sessionRepository) as T
        }
    }
}
