package com.campuslostfound.app.ui.splash;

import android.app.Activity;
import androidx.core.splashscreen.SplashScreen;

public final class SplashScreenHelper {
    private SplashScreenHelper() {
    }

    public static SplashScreen installSplashScreen(Activity activity) {
        return SplashScreen.installSplashScreen(activity);
    }
}
