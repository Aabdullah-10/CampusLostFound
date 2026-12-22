package com.campuslostfound.app.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.campuslostfound.app.data.remote.ApiException
import com.campuslostfound.app.repository.AuthRepository
import com.campuslostfound.app.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class SplashViewModel(
    private val sessionRepository: SessionRepository,
    private val authRepository: AuthRepository
) : ViewModel() {
    private val _destination = MutableStateFlow<SplashDestination?>(null)
    val destination: StateFlow<SplashDestination?> = _destination

    private val _animationFinished = MutableStateFlow(false)
    val animationFinished: StateFlow<Boolean> = _animationFinished

    private val _errorMessageRes = MutableStateFlow<Int?>(null)
    val errorMessageRes: StateFlow<Int?> = _errorMessageRes

    private val _checkingSession = MutableStateFlow(false)
    val checkingSession: StateFlow<Boolean> = _checkingSession

    val navigateTo: Flow<SplashDestination?> = combine(destination, animationFinished) { d, done ->
        if (done) d else null
    }

    private var navigated = false
    private var validationStarted = false

    init {
        validateSession()
    }

    fun onProgressAnimationFinished() {
        _animationFinished.value = true
    }

    fun tryNavigate(destination: SplashDestination): Boolean {
        if (navigated) return false
        navigated = true
        return true
    }

    fun retry() {
        if (_checkingSession.value) return
        navigated = false
        _errorMessageRes.value = null
        _destination.value = null
        validationStarted = false
        validateSession()
    }

    private fun validateSession() {
        if (validationStarted) return
        validationStarted = true
        viewModelScope.launch {
            _checkingSession.value = true
            val token = sessionRepository.authToken.first()
            val role = sessionRepository.userRole.first()
            if (token.isNullOrBlank()) {
                _checkingSession.value = false
                _destination.value = SplashDestination.SignUp
                return@launch
            }

            val result = authRepository.validateSession(token)
            _checkingSession.value = false
            result.fold(
                onSuccess = { authenticated ->
                    if (authenticated) {
                        _destination.value = if (role.equals("admin", ignoreCase = true)) {
                            SplashDestination.Admin
                        } else {
                            SplashDestination.Home
                        }
                    } else {
                        sessionRepository.logout()
                        _destination.value = SplashDestination.SignUp
                    }
                },
                onFailure = { error ->
                    when (error) {
                        is ApiException -> {
                            if (error.code == 401) {
                                sessionRepository.logout()
                                _destination.value = SplashDestination.SignUp
                            } else {
                                _errorMessageRes.value = com.campuslostfound.app.R.string.error_server_unavailable
                                _destination.value = SplashDestination.Retry
                            }
                        }
                        is UnknownHostException -> {
                            _errorMessageRes.value = com.campuslostfound.app.R.string.error_no_internet
                            _destination.value = SplashDestination.Retry
                        }
                        is SocketTimeoutException, is IOException -> {
                            _errorMessageRes.value = com.campuslostfound.app.R.string.error_server_unavailable
                            _destination.value = SplashDestination.Retry
                        }
                        else -> {
                            _errorMessageRes.value = com.campuslostfound.app.R.string.error_generic
                            _destination.value = SplashDestination.Retry
                        }
                    }
                }
            )
        }
    }

    class Factory(
        private val sessionRepository: SessionRepository,
        private val authRepository: AuthRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SplashViewModel(sessionRepository, authRepository) as T
        }
    }
}
