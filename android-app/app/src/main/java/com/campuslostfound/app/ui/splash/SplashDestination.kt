package com.campuslostfound.app.ui.splash

sealed interface SplashDestination {
    object Onboarding : SplashDestination
    object Login : SplashDestination
    object Home : SplashDestination
}
