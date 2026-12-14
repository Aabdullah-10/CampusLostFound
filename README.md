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

Android device (installs + launches the splash activity):
```
cd android-app
.\gradlew.bat installDebug
adb -s RKGL4011X9L shell am start -n com.campuslostfound.app/.ui.splash.SplashActivity
```

The Android device reaches the host machine at http://10.0.2.2:8080.

Screenshots are captured with `adb shell screencap -p /sdcard/sN.png` followed by `adb pull /sdcard/sN.png` and kept in `docs/`.

## Known TODOs

- android-app/app/src/main/java/com/campuslostfound/app/ui/auth/LoginActivity.kt: temporary placeholder button — login screen not implemented (`// TODO: implement login screen`)
- android-app/app/src/main/java/com/campuslostfound/app/ui/home/HomeActivity.kt: temporary placeholder button — home screen not implemented (`// TODO: implement home screen`)
- android-app/app/src/main/java/com/campuslostfound/app/ui/onboarding/OnboardingActivity.kt: temporary placeholder button — onboarding screen not implemented (`// TODO: implement onboarding screen`)
- android-app/app/src/main/res/xml/data_extraction_rules.xml: backup include/exclude rules not configured (`<!-- TODO: Use <include> and <exclude> to control what is backed up. -->`)
