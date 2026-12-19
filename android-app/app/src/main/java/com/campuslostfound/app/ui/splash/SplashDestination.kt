package com.campuslostfound.app.ui.splash

sealed interface SplashDestination {
    data object SignUp : SplashDestination
    data object Home : SplashDestination
}
