# Campus Lost & Found / مفقودات المعهد

Campus Lost & Found (Arabic: مفقودات المعهد) is a university lost-and-found platform for the Egyptian Higher Institute of Commerce & Computers (معهد مصر العالي للتجارة والحاسبات).

## Stack
- **Android app**: Kotlin + XML + ViewBinding (no Jetpack Compose), ViewModel (StateFlow), Preferences DataStore, core-splashscreen.
- **Backend**: Kotlin + Ktor (Netty), kotlinx.serialization JSON.
- **Database**: Microsoft SQL Server (planned; app never talks to it directly — only via the Ktor REST API).

## How to build each part

Android app:
```
cd android-app
.\gradlew.bat assembleDebug
```

Backend:
```
cd backend
.\gradlew.bat build
.\gradlew.bat run
```

## How to run

Backend (listens on http://0.0.0.0:8080):
```
cd backend
.\gradlew.bat run
```

Android emulator (installs + launches the splash activity):
```
cd android-app
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.campuslostfound.app/.ui.splash.SplashActivity
```

The Android emulator reaches the host machine at http://10.0.2.2:8080.
