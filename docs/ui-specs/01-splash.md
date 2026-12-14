## PART 2 - SPLASH SCREEN (the actual UI task, android-app only)

Reference: all dp values are for a 360dp-wide screen (design was measured on a 564x1280 px image, about 817dp tall). Colors and font sizes are visually estimated, a tolerance of about +-1sp / +-4dp is fine. Prefer constraint-based layout so it adapts to other screen heights.

---- 2.1 Colors (res/values/colors.xml) ----
background          #FBF8FF   screen background, flat, no gradient (very light lavender-white)
navy_dark           #0A1F6E
navy_light          #1B3A8C
teal_badge          #0B6A9A
text_title          #14161F
text_subtitle       #1A2A6C
text_body           #4A4F5C
text_secondary      #3F4553
text_footer         #7A7F8C
lock_gray           #6B7280
version_gray        #C4C6CE
version_light       #B4B7C2   version text at bottom (faint but readable)
green_dot           #34C759
progress_track      #E6E3F0
white               #FFFFFF

---- 2.2 Strings (res/values/strings.xml) ----
app_name                    مفقودات المعهد
splash_safe_campus          حرم آمن
splash_title                مفقودات المعهد
splash_subtitle             معهد مصر العالي للتجارة والحاسبات
splash_description          المنصة الموحدة لحفظ وتتبع الأمانات والمقتنيات المفقودة داخل الحرم الجامعي
splash_welcome              مرحباً بك في الحرم الجامعي
splash_version_format       الإصدار %1$s
(placeholder screens): onboarding_placeholder = شاشة التعريف بالتطبيق ; login_placeholder = شاشة تسجيل الدخول ; home_placeholder = الصفحة الرئيسية

(Removed: splash_chip, splash_footer)

---- 2.3 Font ----
Do NOT download or bundle any font. Use the default system font (it renders Arabic via Noto). Define one style/attribute set so the font family can be changed later in a single place (a "TextAppearance.App" style family in themes/styles). Bold = textStyle bold; "Medium" = fontFamily sans-serif-medium.

---- 2.4 Icons (vector drawables, 24dp viewport, res/drawable) ----
Create ic_school and ic_zoom_in as VectorDrawables (24x24 viewport, fill color white, tinted from layout/code).
- ic_school: outlined graduation cap (mortarboard: flat diamond on top, cap body below, tassel bar on the right). Fill #FFFFFF, fillType evenOdd.
- ic_zoom_in: magnifier with a plus. Fill #FFFFFF.

Usage:
- ivSchool: 44dp x 44dp, centered in the logo card, tint white, upright.
- searchBadge: 26dp x 26dp teal circle (bg_teal_circle: oval, solid teal_badge, optional 1.5dp navy_dark ring), PHYSICAL positioning layout_gravity="left|top", marginLeft 14dp, marginTop 44dp. Inside it, centered, ic_zoom_in 14dp, tint white.
- Launcher icon (mipmap-anydpi-v26): background = solid navy_dark, foreground = ic_school wrapped in ic_school_inset (30% inset for adaptive-icon safe zone).

---- 2.5 Themes ----
- Theme.CampusLostFound: parent Theme.Material3.Light.NoActionBar, windowBackground = @color/background, status bar and navigation bar transparent, light system bars: windowLightStatusBar = true, windowLightNavigationBar = true.
- Theme.App.Starting: parent Theme.SplashScreen, windowSplashScreenBackground = @color/background, windowSplashScreenAnimatedIcon = @drawable/ic_school_inset, postSplashScreenTheme = @style/Theme.CampusLostFound. installSplashScreen() before super.onCreate in SplashActivity.
- Manifest: android:supportsRtl="true", app label @string/app_name, SplashActivity is the only LAUNCHER activity (exported="true"), placeholder activities exported="false".

---- 2.6 Layout: res/layout/activity_splash.xml ----
Root: ConstraintLayout, match_parent, background @color/background, layoutDirection rtl, clipChildren=false, clipToPadding=false. Edge-to-edge (WindowCompat.setDecorFitsSystemWindows(window,false)); system bar insets applied in code: bottom inset as extra bottom margin for the bottom group.

Children, top to bottom:

(b) CONTENT GROUP  id=contentGroup
- Vertical LinearLayout, gravity center_horizontal, width 0dp constrained start/end to parent with 40dp horizontal padding, wrap_content height, clipChildren=false, clipToPadding=false.
- Top constrained to a horizontal Guideline at 33% of screen height.
- Children:

  (b1) LOGO FRAME  id=logoFrame - FrameLayout, 88dp wide, 97dp high, clipChildren=false, clipToPadding=false, centered.
     - LOGO GLOW  id=logoGlow: View 150dp x 150dp, layout_gravity="top|center_horizontal", layout_marginTop="-31dp" (center = card center), background @drawable/bg_logo_glow (radial oval gradient, startColor #801B3A8C at center, endColor #001B3A8C transparent at edge, gradientRadius 75dp). Declared FIRST so it draws behind everything.
     - LOGO CARD  id=logoCard: 88dp x 88dp at top of frame. Background @drawable/bg_logo_card (rounded rect, corner radius 24dp, linear gradient navy_light top-right to navy_dark bottom-left). elevation 0dp (NO elevation, NO outlineAmbientShadowColor, NO outlineSpotShadowColor).
        * ICON  id=ivSchool: ic_school, 44x44dp, centered, tint white.
        * SEARCH BADGE  id=searchBadge: teal circle 26x26dp, layout_gravity="left|top", marginLeft 14dp, marginTop 44dp. Inside: ic_zoom_in 14x14dp, centered, tint white.
     - SAFE PILL  id=safePill: horizontal LinearLayout, layout_gravity="bottom|center_horizontal", height 18dp, wrap_content width, paddingHorizontal 8dp, gravity center_vertical, background @drawable/bg_pill_white (solid white, corner radius 9dp), elevation 4dp (drawn AFTER card so it appears on top). Vertical center on card's bottom edge (half overlaps card, half below).
        Children (RTL: first child on RIGHT): 1) 6x6dp green_dot circle; 2) 4dp gap; 3) @string/splash_safe_campus, 10sp, sans-serif-medium, text_subtitle.

  (b2) TITLE  id=tvTitle: @string/splash_title, centered, 22sp, bold, text_title, marginTop 18dp.
  (b3) SUBTITLE  id=tvSubtitle: @string/splash_subtitle, centered, 14sp, regular, text_subtitle, marginTop 4dp.
  (b4) DESCRIPTION  id=tvDescription: @string/splash_description, centered, 12sp, regular, text_body, lineHeight 18dp, marginTop 14dp.

(c) BOTTOM GROUP  id=bottomGroup
- Vertical LinearLayout, gravity center_horizontal, wrap_content, constrained to parent bottom with margin = 40dp + navigation bar inset, centered horizontally.
- Children:

  (c1) PROGRESS BAR  id=progressBar: LinearProgressIndicator, 185dp wide, 6dp high, trackThickness 6dp, trackCornerRadius 3dp, indicatorColor navy_dark, trackColor progress_track, determinate, max 100, trackStopIndicatorSize 0dp, indicatorTrackGapSize 0dp. Animated 0->100 over 3000 ms; stays at 100% until next activity covers it.

  (c2) WELCOME ROW  id=welcomeRow: horizontal LinearLayout, gravity center_vertical, marginTop 10dp. Dots container (3x 6dp navy_dark circles, 5dp apart) then 10dp gap then text @string/splash_welcome, 11sp, sans-serif-medium, text_secondary.

  (c4) VERSION  id=tvVersion: centered, marginTop 24dp below welcome row, 11sp, fontFamily monospace, letterSpacing 0.15, color version_light (#B4B7C2), includeFontPadding false. Text = getString(R.string.splash_version_format, BuildConfig.VERSION_NAME) -> "الإصدار 1.0.0".

(Removed: top chip chipBadge, footer row footerRow with lock icon)

---- 2.7 Behavior ----
- Progress animation: progressBar goes from 0 to 100 over exactly 3000 ms (ObjectAnimator.ofInt on "progress", LinearInterpolator), started in onCreate. On animation end, viewModel.onProgressAnimationFinished() is called.
- Dots animation: 3 dots loop fade 30% <-> 100% alpha, 600 ms cycle, 150 ms stagger. Cancelled in onDestroy.
- SplashViewModel:
    sealed interface SplashDestination { Onboarding, Login, Home }
    Reads session (hasSeenOnboarding, authToken) immediately on creation, computes destination immediately (no artificial delay): not seen -> Onboarding; else token != null -> Home; else -> Login.
    Keeps animationFinished: MutableStateFlow<Boolean>(false), set true by onProgressAnimationFinished().
    Exposes navigateTo: Flow<SplashDestination?> = combine(destination, animationFinished) { d, done -> if (done) d else null }. Navigation only when animation finished AND destination known.
    One-time navigated guard prevents double navigation.
- SplashActivity collects navigateTo with repeatOnLifecycle(STARTED); when non-null and not yet navigated, starts destination activity with 200 ms fade and finish()es itself.
- Config change: if animationFinished already true, progress set to 100 immediately without animating; otherwise animation starts.
- Cancel animators in onDestroy.
