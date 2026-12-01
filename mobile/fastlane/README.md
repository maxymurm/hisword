# Fastlane Automation — HisWord

Fastlane release lanes for **HisWord** (`com.adventdigital.hisword`) on Android (Google Play) and iOS (App Store / TestFlight).

## Android Lanes
- `fastlane android test` — Runs `:composeApp:testDebugUnitTest`.
- `fastlane android build_release` — Builds signed release AAB (requires `mobile/keystore.properties`).
- `fastlane android internal` — Uploads AAB and `metadata/android/en-US/` to Google Play Internal Track.

## iOS Lanes (macOS required)
- `fastlane ios beta` — Builds archive with `iosApp/ExportOptions.plist` and uploads to TestFlight.
