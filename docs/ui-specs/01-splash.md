## PART 2 - SPLASH SCREEN (the actual UI task, android-app only)

Reference: all dp values are for a 360dp-wide screen (design was measured on a 564x1280 px image, about 817dp tall). Colors and font sizes are visually estimated, a tolerance of about +-1sp / +-4dp is fine. Prefer constraint-based layout so it adapts to other screen heights.

---- 2.1 Colors (res/values/colors.xml) ----
background          #FBF8FF   screen background, flat, no gradient (very light lavender-white)
navy_dark           #0A1F6E
navy_light          #1B3A8C
teal_badge          #0B6A9A
chip_bg             #F1EEF9
verified_blue       #1769A8
text_title          #14161F
text_subtitle       #1A2A6C
text_body           #4A4F5C
text_secondary      #3F4553
text_footer         #7A7F8C
lock_gray           #6B7280
version_gray        #C4C6CE
green_dot           #34C759
progress_track      #E6E3F0
white               #FFFFFF

---- 2.2 Strings (res/values/strings.xml) ----
app_name                    مفقودات المعهد
splash_chip                 المنظومة الجامعية المعتمدة
splash_safe_campus          حرم آمن
splash_title                مفقودات المعهد
splash_subtitle             معهد مصر العالي للتجارة والحاسبات
splash_description          المنصة الرسمية الموحدة لحفظ وتتبع الأمانات والمقتنيات المفقودة داخل الحرم الجامعي
splash_welcome              مرحباً بك في الحرم الجامعي
splash_footer               نظام موثق بالتنسيق مع رعاية الشباب وشؤون الطلاب
splash_version_format       الإصدار %1$s
(placeholder screens): onboarding_placeholder = شاشة التعريف بالتطبيق ; login_placeholder = شاشة تسجيل الدخول ; home_placeholder = الصفحة الرئيسية

---- 2.3 Font ----
Do NOT download or bundle any font. Use the default system font (it renders Arabic via Noto). Define one style/attribute set so the font family can be changed later in a single place (a "TextAppearance.App" style family in themes/styles). Bold = textStyle bold; "Medium" = fontFamily sans-serif-medium.

---- 2.4 Icons (vector drawables, 24dp viewport, res/drawable) ----
Create ic_verified, ic_school, ic_zoom_in, ic_lock as VectorDrawables (24x24 viewport, fill color white or #000, tinted from layout/code).
- Preferred source: Google's material-design-icons repository, the "materialiconsoutlined/24px.xml" variants of: verified, school, zoom_in, lock (download the raw XML with Invoke-WebRequest from raw.githubusercontent.com/google/material-design-icons and convert/clean them if needed).
- If download fails, write them by hand as close Material-style equivalents:
  * ic_school (fallback path): M5,13.18v4L12,21l7,-3.82v-4L12,17l-7,-3.82zM12,3L1,9l11,6 9,-4.91V17h2V9L12,3z
  * ic_lock (fallback path): M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10c0,-1.1 -0.9,-2 -2,-2zM12,17c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2zM15.1,8H8.9V6c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2z
  * ic_verified: a circle-like scalloped badge with a check mark inside; ic_zoom_in: a magnifier with a plus inside.
The cap icon must look like a graduation cap (mortarboard: a flat diamond on top, a curved cap base below, a tassel hanging on the right side), drawn with an outline/line style.

Also create the launcher icon as an adaptive icon (mipmap-anydpi-v26/ic_launcher.xml and ic_launcher_round.xml): background = solid navy_dark, foreground = ic_school in white, scaled to fit the safe zone (inset about 30%).

---- 2.5 Themes ----
- Theme.CampusLostFound: parent Theme.Material3.Light.NoActionBar, windowBackground = @color/background, status bar and navigation bar transparent, light system bars (dark icons): windowLightStatusBar = true, windowLightNavigationBar = true.
- Theme.App.Starting: parent Theme.SplashScreen (androidx core-splashscreen), windowSplashScreenBackground = @color/background, windowSplashScreenAnimatedIcon = the launcher foreground drawable, postSplashScreenTheme = @style/Theme.CampusLostFound. Apply Theme.App.Starting to SplashActivity only (manifest), call installSplashScreen() before super.onCreate in SplashActivity.
- The whole app theme: Theme.CampusLostFound. Manifest: android:supportsRtl="true", app label @string/app_name, SplashActivity is the only LAUNCHER activity (exported="true"), the other three placeholder activities exported="false".

---- 2.6 Layout: res/layout/activity_splash.xml ----
Root: ConstraintLayout, match_parent, background @color/background, layoutDirection rtl. Draw edge-to-edge (WindowCompat.setDecorFitsSystemWindows(window,false)) and apply system bar insets in code: top inset as extra top margin for the chip, bottom inset as extra bottom margin for the bottom group. All child views are centered horizontally.

Children, top to bottom:

(a) CHIP  id=chipBadge
- Horizontal LinearLayout, gravity center_vertical, pill background (drawable bg_chip: solid chip_bg, corner radius 13dp), height 26dp, width wrap_content, horizontal padding 12dp.
- Constraint: top to parent top with margin = status bar inset + 16dp; centered horizontally.
- Children in this order (RTL puts the first child on the RIGHT): 1) ImageView ic_verified 16x16dp, tint verified_blue; 2) 6dp gap; 3) TextView @string/splash_chip, 12sp, bold, color text_secondary, maxLines 1.

(b) CONTENT GROUP  id=contentGroup
- Vertical LinearLayout, gravity center_horizontal, width 0dp constrained start/end to parent with 40dp horizontal padding, wrap_content height.
- Its top is constrained to a horizontal Guideline at 33% of the screen height (the logo card top is about 269dp on an 817dp screen).
- Children:

  (b1) LOGO FRAME  id=logoFrame - FrameLayout, 88dp wide, 97dp high, clipChildren=false, clipToPadding=false, centered.
     - LOGO CARD  id=logoCard: 88dp x 88dp at the top of the frame. Background drawable bg_logo_card: rounded rectangle, corner radius 24dp, linear gradient from navy_light at the top-right corner to navy_dark at the bottom-left corner. Add a soft bluish glow: elevation 16dp with outlineAmbientShadowColor and outlineSpotShadowColor = navy_light at about 40% alpha (works on API 28+; on 26-27 a normal soft shadow is acceptable). The parents must have clipChildren=false so the glow is visible. It should look like a diffuse halo around the card, not a hard drop shadow.
        * ICON  id=ivSchool: ImageView ic_school, 44x44dp, centered in the card, tint white.
        * SEARCH BADGE  id=searchBadge: FrameLayout, 26x26dp circle (bg_teal_circle: oval, solid teal_badge, optional 1.5dp stroke navy_dark). Use PHYSICAL positioning: layout_gravity="left|top", layout_marginLeft=14dp, layout_marginTop=44dp (so it sits at the lower-left of the card, partly overlapping the cap). Inside it, centered, ImageView ic_zoom_in 14x14dp, tint white.
     - SAFE PILL  id=safePill: horizontal LinearLayout, layout_gravity="bottom|center_horizontal" of the frame, height 18dp, wrap_content width, horizontal padding 8dp, gravity center_vertical, background drawable bg_pill_white (solid white, fully rounded corners 9dp), elevation 2dp. Its vertical center lies exactly on the bottom edge of the logo card (half overlaps the card, half sticks out below it; that is why the frame is 97dp high).
        Children in this order (RTL: first child on the right): 1) a 6x6dp circle View (oval, solid green_dot); 2) 4dp gap; 3) TextView @string/splash_safe_campus, 10sp, sans-serif-medium, color text_subtitle.

  (b2) TITLE  id=tvTitle: @string/splash_title, centered, 22sp, bold, color text_title, marginTop 18dp (from the bottom of logoFrame).
  (b3) SUBTITLE  id=tvSubtitle: @string/splash_subtitle, centered, 14sp, regular, color text_subtitle, marginTop 4dp.
  (b4) DESCRIPTION  id=tvDescription: @string/splash_description, centered, 12sp, regular, color text_body, lineHeight 18dp, marginTop 14dp. With the 40dp side padding it must wrap into exactly two lines on a 360dp screen: the second line contains only the word "الجامعي".

(c) BOTTOM GROUP  id=bottomGroup
- Vertical LinearLayout, gravity center_horizontal, wrap_content, constrained to the parent bottom with margin = 40dp + navigation bar inset, centered horizontally.
- Children, top to bottom:

  (c1) PROGRESS BAR  id=progressBar: com.google.android.material.progressindicator.LinearProgressIndicator, width 185dp, height 6dp (trackThickness 6dp), trackCornerRadius 3dp, indicatorColor navy_dark, trackColor progress_track, determinate, max 100, trackStopIndicatorSize 0dp, indicatorTrackGapSize 0dp. The design shows it 100% filled.

  (c2) WELCOME ROW  id=welcomeRow: horizontal LinearLayout, gravity center_vertical, marginTop 10dp. Children in this order (RTL: first child on the RIGHT):
        1) DOTS container  id=dotsContainer: horizontal LinearLayout holding 3 views, each a 6x6dp oval in navy_dark, with 5dp between them (so centers are 11dp apart);
        2) 10dp gap;
        3) TextView @string/splash_welcome, 11sp, sans-serif-medium, color text_secondary.
     Result: the three dots are to the RIGHT of the text, and the whole row is centered on the screen.

  (c3) FOOTER LINE  id=footerRow: horizontal LinearLayout, gravity center_vertical, marginTop 24dp. Children in this order (RTL: first child on the right): 1) ImageView ic_lock 14x14dp, tint lock_gray; 2) 6dp gap; 3) TextView @string/splash_footer, 11sp, regular, color text_footer, maxLines 1.

  (c4) VERSION  id=tvVersion: TextView, centered, marginTop 4dp, 11sp, fontFamily monospace, letterSpacing 0.15, color version_gray (very faint). Text = getString(R.string.splash_version_format, BuildConfig.VERSION_NAME) -> "الإصدار 1.0.0".

---- 2.7 Behavior ----
- Animation 1: progressBar goes from 0 to 100 over 2500 ms (ObjectAnimator on "progress", DecelerateInterpolator or LinearInterpolator), started in onCreate.
- Animation 2 (my suggestion, keep it subtle): the 3 dots loop a fade between 30% and 100% alpha, 600 ms per dot cycle, each dot delayed by 150 ms after the previous one. Cancel the animators in onDestroy.
- SplashViewModel:
    sealed interface SplashDestination { Onboarding, Login, Home }
    exposes val destination: StateFlow<SplashDestination?> (null while loading).
    On init, launch in viewModelScope: read from SessionRepository in parallel with delay(3000); then emit exactly one destination:
      - hasSeenOnboarding == false -> Onboarding
      - else if authToken != null -> Home
      - else -> Login
    (3000 ms total, measured from creation. If the repository read takes longer than 3000 ms, wait for it.)
- SplashActivity collects the StateFlow with repeatOnLifecycle(STARTED); when destination is non-null, start the matching activity and finish() the splash. Use a fade transition (overridePendingTransition or ActivityOptions, a 200 ms fade) and make sure the navigation happens only once, even after rotation. Lock nothing; portrait is the target but do not force orientation.
- SessionDataStore (data/local): Preferences DataStore named "session" with keys has_seen_onboarding (Boolean, default false) and auth_token (String?, default null). SessionRepository (repository/) exposes hasSeenOnboarding: Flow<Boolean>, authToken: Flow<String?>, and suspend setters setOnboardingSeen() and saveToken(token) / clearToken(). Create the repository manually in the ViewModel via a simple ViewModelProvider.Factory (no Hilt/Koin).
- Placeholder activities (OnboardingActivity, LoginActivity, HomeActivity): each has a simple layout with one centered TextView (22sp, bold, color text_title, on @color/background) showing its placeholder string. They exist only so navigation works; add a TODO comment in each.
