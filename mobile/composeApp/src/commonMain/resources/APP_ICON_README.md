# App Icon & Splash Screen Configuration

## App Icon

The app icon is a golden/amber cross (✞) on a dark blue background.

### Android (Adaptive Icon)
- Foreground: Cross symbol, vector drawable
- Background: Solid dark blue (#1B2838)
- Round icon variant auto-generated

Place icon resources in:
- `androidApp/src/main/res/mipmap-*/ic_launcher.webp`
- `androidApp/src/main/res/mipmap-*/ic_launcher_round.webp`
- `androidApp/src/main/res/drawable/ic_launcher_foreground.xml`

### iOS
- 1024x1024 App Store icon
- Place in `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/`

### Icon Color Scheme
- Primary: #D4A843 (gold/amber for the cross)
- Background: #1B2838 (dark blue)
- Accent: #FFFFFF (white highlights)

## Splash Screen

Implemented as a Compose screen (`SplashScreen.kt`) with a pulsing cross animation.
Duration: 1.5 seconds before navigating to Onboarding or Home.

### Android Native Splash (API 31+)
Add to `themes.xml`:
```xml
<style name="Theme.AndroidBible.Splash" parent="Theme.SplashScreen">
    <item name="windowSplashScreenBackground">#1B2838</item>
    <item name="windowSplashScreenAnimatedIcon">@drawable/ic_launcher_foreground</item>
    <item name="postSplashScreenTheme">@style/Theme.AndroidBible</item>
</style>
```

### iOS Launch Screen
Configure in `iosApp/iosApp/LaunchScreen.storyboard` or via Info.plist.
