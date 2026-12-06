# HisWord — Autonomous Multi-Platform E2E & Real-Time Screen Capture Guide

> **Platforms Covered:** Web (Laravel 12 + React 19/Inertia), Desktop (NativePHP `nativephp/desktop ^2.6` Electron), Android (KMP Compose Multiplatform), and iOS (KMP Compose Multiplatform + SwiftUI `iosApp`).  
> **Companion Tracker:** [`AUTONOMOUS_TESTING_TRACKER.md`](./AUTONOMOUS_TESTING_TRACKER.md)  
> **Companion Scripts:** [`scripts/compare_screenshots.py`](./scripts/compare_screenshots.py), [`scripts/run_android_visual_qa.ps1`](./scripts/run_android_visual_qa.ps1), [`scripts/run_ios_visual_qa.sh`](./scripts/run_ios_visual_qa.sh), and [`backend/tests/e2e/autonomous_visual_qa.spec.ts`](../../backend/tests/e2e/autonomous_visual_qa.spec.ts)

This guide combines real-time emulator/simulator/browser screen capture with an exhaustive autonomous E2E testing framework tailored specifically for **HisWord** (`com.adventdigital.hisword`). Agents can execute every phase end-to-end without manual human intervention, capturing deterministic screenshots, verifying functional & edge-case assertions, inspecting multi-window/foldable/tablet layouts, and validating zero regressions against baselines.

---

## Table of Contents

1. [Project Identifiers & Test Environment](#1-project-identifiers--test-environment)
2. [Pre-Test Planning & Deterministic Seed Data](#2-pre-test-planning--deterministic-seed-data)
3. [Web & NativePHP Desktop Autonomous Testing (Playwright + PHPUnit)](#3-web--nativephp-desktop-autonomous-testing-playwright--phpunit)
4. [Android Autonomous Testing (ADB, UIAutomator, Multi-Window, Foldables & Tablets)](#4-android-autonomous-testing-adb-uiautomator-multi-window-foldables--tablets)
5. [iOS Autonomous Testing (xcrun simctl, XCUITest, iPad Split View & CI)](#5-ios-autonomous-testing-xcrun-simctl-xcuitest-ipad-split-view--ci)
6. [NativePHP Desktop Runtime Testing (Windows / macOS / Linux)](#6-nativephp-desktop-runtime-testing-windows--macos--linux)
7. [Screenshot Assertion, Validation & Pixel-Diff Regression Pipeline](#7-screenshot-assertion-validation--pixel-diff-regression-pipeline)
8. [Failure Handling, Crash Recovery & Retry Logic](#8-failure-handling-crash-recovery--retry-logic)
9. [Window Sizes, Foldables, Tablets & Responsive Matrix](#9-window-sizes-foldables-tablets--responsive-matrix)
10. [Quick Reference Command Matrix](#10-quick-reference-command-matrix)

---

## 1. Project Identifiers & Test Environment

| Property | Value |
|---|---|
| **App Name** | HisWord |
| **Android / iOS / Desktop App ID** | `com.adventdigital.hisword` |
| **Android Main Activity** | `com.adventdigital.hisword/.MainActivity` |
| **Android ContentProvider URI** | `content://com.adventdigital.hisword.provider/bible/versions` |
| **Custom Deep-Link Schemes** | `hisword://`, `sword://`, `bible://`, `andbible://` |
| **Local QA Web Server URL** | `http://127.0.0.1:8000` (SQLite QA DB: `$env:TEMP\hisword_qa.sqlite`) |
| **Bundled Offline SWORD Modules** | `KJV.zip`, `MHCC.zip`, `Robinson.zip`, `strongsrealgreek.zip`, `strongsrealhebrew.zip` |
| **Bundled SIL Fonts** | `CharisSILR.ttf`, `GentiumPlus-R.ttf`, `SILEOT.ttf`, `Padauk.ttf` |
| **Local Windows AVDs** | `Medium_Phone_API_36.1`, `Foldable_API_36.1`, `Tablet_10_API_36.1` |
| **Screenshots Directory** | `docs/screenshots/{web,desktop,android,ios}/` (baselines under `baseline/`) |
| **Windows 8.3 Path Note** | Because `المستندات` is non-ASCII and OneDrive locks Gradle intermediates, invoke PHP `-S` and Gradle from the 8.3 short path (`C:\Users\maxmm\OneDrive\AD0F~1\Copilot\hisword\...`) with a temp Gradle build dir init script. |

> **Secrets Rule:** Never paste credentials, Firebase JSON/plist tokens, or signing keys into committed docs or scripts. All sensitive credentials live strictly in gitignored `credentials.md`, `mobile/composeApp/google-services.json`, and `mobile/iosApp/iosApp/GoogleService-Info.plist`.

---

## 2. Pre-Test Planning & Deterministic Seed Data

### Module & Screen Scope Matrix

| Area | Web / Desktop Routes | Android / iOS Screens |
|---|---|---|
| **Core Bible Reader** | `/read`, `/reader`, `/read/KJV/John/3` | `BibleReaderScreen`, `GotoScreen`, `ReaderThemeScreen` |
| **Parallel & Compare** | 2–4 column parallel, Verse Compare modal, Detached Parallel (`BroadcastChannel`) | `SplitReaderScreen`, `CompareScreen`, `ParallelPassagesScreen` |
| **Xiphos & BibleTime Studio** | `⚡ Studio` 8-tab drawer (Mag/Shift-Lock, Verse List, `Ctrl+R` Export/LaTeX, Prayer TreeKey, Personal Com, Multi-Work Search Analysis, Display Templates/MDI, Shortcuts & `F2` HowTo) + Auto-Scroll | `XiphosBibleTimeStudioScreen` (6 tabs inside `StudyHubScreen`) |
| **Bishop & Ezra Study+** | `📜 Study+` drawer (VerseStudy, Witnesses, VariantGraph, Eusebian Canons, Tag Distribution) | `StudyHubScreen`, `EzraStudyScreen`, `BishopVerseStudyScreen` |
| **Search & Concordance** | `/search` (FTS5 Boolean, Wildcard, Strong's, Regex, Attribute, Scope) | `EngineSearchScreen`, `WordStudyScreen` |
| **Annotations & Notes** | `/bookmarks`, `/highlights`, `/notes`, `/pins`, `/tags`, `/study-pad`, `/my-documents` | `BookmarksScreen`, `NoteEditorSheet`, `LabelManagerScreen`, `PinsScreen`, `StudyPadScreen` |
| **Modules & CrossWire** | `/modules` (6-mode Bookshelf Grouping, Index Maintenance, ZIP upload, URL install, CipherKey, Archive `.zip`), `/module-wizard` | `VersionsScreen`, `ModuleCatalogScreen` |
| **Supplemental Study** | `/devotionals`, `/plans`, `/dictionaries`, `/books` (GenBooks), `/songs`, `/parallel-passages`, `/cross-references`, `/memorize`, `/statistics`, `/about` | `DevotionsScreen`, `ReadingPlanScreen`, `DictionaryScreen`, `GenBookScreen`, `SongsScreen`, `CrossReferenceScreen`, `MemorizeScreen` |
| **Data Transfer & Export** | `/export` (MD, HTML, `.docx`, PDF), `/data-transfer` (JSON + CrossWire `<SwordBookmarks>` XML `.xml`/`.btb`) | `SettingsScreen` backup/export/import, `VerseImageCardDialog` |
| **Settings & Localization** | `/settings` (40 locales, `ar`/`fa`/`he` RTL, independent Book-Name Language, Startup Tips, Themes) | `SettingsScreen` (43 locales, Themes, Discrete/Stealth Mode, TTS) |
| **NativePHP Desktop** | `/desktop/tray`, `/desktop/status`, `/desktop/window/parallel`, `/desktop/dialog/import-sword`, `/desktop/dialog/import-bookmarks` | N/A (Electron Desktop shell) |
| **Auth & Sync** | `/login`, `/register`, `/forgot-password`, `/profile`, `/history` | Firebase Auth, Offline-First Gating, Paid Cloud Sync Paywall |

### Deterministic Local SQLite QA Seed (Backend/Web/Desktop)

```powershell
$env:DB_CONNECTION='sqlite'
$env:DB_DATABASE="$env:TEMP\hisword_qa.sqlite"
$env:SESSION_DRIVER='file'
$env:CACHE_STORE='array'
New-Item -ItemType File -Path $env:DB_DATABASE -Force | Out-Null
cd C:\Users\maxmm\OneDrive\AD0F~1\Copilot\hisword\backend
php artisan migrate --force
php artisan sword:install-bundled
php artisan db:seed --class=HymnalSeeder --force
php artisan db:seed --class=ReadingPlanSeeder --force
```

---

## 3. Web & NativePHP Desktop Autonomous Testing (Playwright + PHPUnit)

### Step 1: Full Backend Unit, API, SWORD & Desktop PHPUnit Suite

```powershell
cd C:\Users\maxmm\OneDrive\AD0F~1\Copilot\hisword\backend
php vendor\bin\phpunit
```

Verifies all **646+ tests** (SWORD binary readers `ZText`/`RawText`/`ZCom`/`RawCom`/`RawFiles`/`ZLD`/`RawLD4`/`RawGenBook`, Sapphire II cipher, 18 versifications + 12 mappings, FTS5 search, 40-locale JSON schemas, Multi-Device Sync, PocketSword/AndroidBible/AndBible/Ezra/Bishop/JSword/Xiphos/BibleTime APIs, and `NativePhpDesktopTest`).

### Step 2: TypeScript Typecheck & Vite Production Bundle

```powershell
cd C:\Users\maxmm\OneDrive\AD0F~1\Copilot\hisword\backend
npx tsc --noEmit
npm run build
```

### Step 3: Autonomous Headless Visual + Functional E2E Suite (Playwright)

`backend/tests/e2e/autonomous_visual_qa.spec.ts` runs completely autonomously without requiring manual Chrome debugging:
- Launches Chromium across **Desktop (`1440×900`)**, **Tablet (`768×1024`)**, **Mobile (`393×851`)**, and **Desktop Tray (`360×440`)**.
- Asserts **zero `pageerror`** and **zero HTTP 5xx** responses on every single route.
- Tests **Happy Paths** (Home, Auth register/login/profile/protected routes, KJV Reader rendering, Quick Jump `jn 3:16`, Red-Letter/Footnotes/Settings drawer, `⚡ Studio` all 8 tabs, `📜 Study+` drawer, Search query, Modules 6-mode Bookshelf Grouping, Bookmarks/Highlights/Notes/Pins/Tags/StudyPad, Export/DataTransfer `<SwordBookmarks>` XML, Settings 40 locales + RTL `ar`/`fa`/`he` + Book-Name Language, all supplemental routes, `/desktop/tray`, `/desktop/status`, `/desktop/window/parallel`).
- Tests **Edge Cases** (invalid login error feedback, unauthenticated redirect on `/history`, invalid quick-jump resilience, 404/non-desktop `400` guard on `/desktop/dialog/import-sword` & `import-bookmarks`, empty search query).
- Captures deterministic PNGs into `docs/screenshots/web/` and `docs/screenshots/desktop/`.

```powershell
$env:DB_CONNECTION='sqlite'
$env:DB_DATABASE="$env:TEMP\hisword_qa.sqlite"
$env:SESSION_DRIVER='file'
$env:CACHE_STORE='array'
cd C:\Users\maxmm\OneDrive\AD0F~1\Copilot\hisword\backend
npx playwright test --project=chromium --workers=1 --reporter=list
```

### Real-Time Interactive Browser Remote Control (Optional Live Viewing)

If real-time shared Chrome observation is desired:
1. Open Google Chrome and navigate to `chrome://inspect/#remote-debugging` → toggle Remote Debugging ON.
2. Start the local server outside the sandbox (`php -S 127.0.0.1:8000 -t public ...`).
3. Delegate interactive browsing/screenshots to the Antigravity `browser` subagent.

---

## 4. Android Autonomous Testing (ADB, UIAutomator, Multi-Window, Foldables & Tablets)

### Step 1: Mobile Unit Tests, Debug APK & Release R8 APK

```powershell
cd C:\Users\maxmm\OneDrive\AD0F~1\Copilot\hisword\mobile
java "-Dorg.gradle.appname=gradlew" -classpath "gradle\wrapper\gradle-wrapper.jar" `
  org.gradle.wrapper.GradleWrapperMain `
  --init-script "<scratch>/build_dir.gradle" `
  :composeApp:testDebugUnitTest :composeApp:assembleDebug :composeApp:assembleRelease
```

### Step 2: Launch Emulator & Deploy Debug APK

```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$adb = "$sdk\platform-tools\adb.exe"
$emu = "$sdk\emulator\emulator.exe"

# Boot Phone AVD (or Foldable_API_36.1 / Tablet_10_API_36.1)
Start-Process $emu -ArgumentList "-avd","Medium_Phone_API_36.1","-no-snapshot-save"
& $adb wait-for-device
& $adb install -r "$env:TEMP\hisword-mobile-build\composeApp\outputs\apk\debug\composeApp-debug.apk"
```

### Step 3: Autonomous UI Flow + Screenshot + Logcat Capture

Use **`docs/testing/scripts/run_android_visual_qa.ps1`** (or individual `adb` commands below). On Windows PowerShell 5.1, ALWAYS write PNGs on-device first (`adb shell screencap -p /sdcard/out.png`) and then `adb pull` (never pipe binary stdout through PowerShell `Set-Content`):

```powershell
# Clear logcat & launch fresh
adb logcat -c
adb shell am force-stop com.adventdigital.hisword
adb shell monkey -p com.adventdigital.hisword -c android.intent.category.LAUNCHER 1
Start-Sleep -Seconds 4

# Capture screenshot + verify focused Activity + zero FATAL exceptions
adb shell screencap -p /sdcard/hisword_screen.png
adb pull /sdcard/hisword_screen.png docs/screenshots/android/01_home.png
adb shell dumpsys window | Select-String "mCurrentFocus|mFocusedApp"
adb logcat -d -s AndroidRuntime:E

# Inspect exact clickable UI bounds via uiautomator (never guess coordinates!)
adb shell uiautomator dump /sdcard/ui.xml
adb pull /sdcard/ui.xml "$env:TEMP\ui.xml"

# Deep Links (sword://, bible://, hisword://)
adb shell am start -a android.intent.action.VIEW -d "sword://KJV/John.3.16"
adb shell am start -a android.intent.action.VIEW -d "bible://Ps.23.1"

# AndroidBible ContentProvider verification (AB.13)
adb shell content query --uri content://com.adventdigital.hisword.provider/bible/versions
```

### Step 4: Multi-Window, Foldable, Tablet & Density Pass (`wm size` / `wm density` / `adb emu`)

Every Android QA pass MUST exercise all form factors and verify **zero crash**, **clean layout adaptation**, and **state preservation** (same book/chapter/scroll after resize):

```powershell
# Phone Landscape
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
Start-Sleep -Seconds 2
adb shell screencap -p /sdcard/phone_land.png
adb pull /sdcard/phone_land.png docs/screenshots/android/phone_landscape.png
adb shell settings put system user_rotation 0

# Tablet Landscape stand-in (1280 x 800 dp)
adb shell wm size 2560x1600
adb shell wm density 320
Start-Sleep -Seconds 2
adb shell screencap -p /sdcard/tablet_land.png
adb pull /sdcard/tablet_land.png docs/screenshots/android/tablet_landscape.png

# Unfolded Foldable stand-in (841 x 701 dp)
adb shell wm size 2208x1840
adb shell wm density 420
Start-Sleep -Seconds 2
adb shell screencap -p /sdcard/fold_unfolded.png
adb pull /sdcard/fold_unfolded.png docs/screenshots/android/foldable_unfolded.png

# Density-only scaling check (verifies layout adapts to density changes)
adb shell wm size reset
adb shell wm density 280
Start-Sleep -Seconds 2
adb shell screencap -p /sdcard/density_wide.png
adb pull /sdcard/density_wide.png docs/screenshots/android/density_scaled.png

# Reset back to native phone resolution & density
adb shell wm size reset
adb shell wm density reset

# On Foldable_API_36.1 AVD (true hinge states):
adb emu fold
adb emu unfold
adb emu posture 2   # Half-open book posture
adb shell cmd device_state state
```

### Step 5: Edge Cases & Offline Recovery (Android)

```powershell
# Offline Airplane Mode verification (SWORD must remain 100% functional offline)
adb shell cmd connectivity airplane-mode enable
adb shell am start -a android.intent.action.VIEW -d "sword://KJV/Rom.8.28"
Start-Sleep -Seconds 3
adb shell screencap -p /sdcard/offline_reader.png
adb pull /sdcard/offline_reader.png docs/screenshots/android/edge_offline_reader.png
adb shell cmd connectivity airplane-mode disable
```

---

## 5. iOS Autonomous Testing (`xcrun simctl`, XCUITest, iPad Split View & CI)

> **Windows Host Note:** Kotlin/Native iOS compilation (`iosArm64`, `iosSimulatorArm64`) and `xcrun simctl` require macOS + Xcode. On this Windows workstation, iOS Kotlin compilation is verified automatically on `macos-14` via `.github/workflows/ci.yml` (`mobile-ios-compile`), while full Simulator visual QA executes via [`scripts/run_ios_visual_qa.sh`](./scripts/run_ios_visual_qa.sh) on macOS.

### Full macOS Autonomous Workflow

```bash
# 1. Discover booted or available iPhone & iPad simulators
xcrun simctl list devices available

# 2. Build ComposeApp iOS framework + iosApp.xcodeproj
cd hisword/mobile
./gradlew :composeApp:compileKotlinIosSimulatorArm64
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination "platform=iOS Simulator,id=$SIM_ID" \
  -configuration Debug build

# 3. Clean install, launch, wait & capture screenshot
xcrun simctl uninstall "$SIM_ID" com.adventdigital.hisword 2>/dev/null || true
xcrun simctl install "$SIM_ID" "$APP_PATH"
xcrun simctl terminate "$SIM_ID" com.adventdigital.hisword 2>/dev/null || true
xcrun simctl launch "$SIM_ID" com.adventdigital.hisword
sleep 5
xcrun simctl io "$SIM_ID" screenshot docs/screenshots/ios/01_launch.png

# 4. Deep links (hisword://, sword://, bible://) via simctl openurl
xcrun simctl openurl "$SIM_ID" "sword://KJV/John.3.16"
sleep 3
xcrun simctl io "$SIM_ID" screenshot docs/screenshots/ios/02_reader_john316.png

# 5. iPad portrait, landscape & Split View (boot iPad Pro simulator and repeat)
# 6. Console crash check
xcrun simctl launch --console "$SIM_ID" com.adventdigital.hisword 2>&1 | head -60
```

---

## 6. NativePHP Desktop Runtime Testing (Windows / macOS / Linux)

HisWord Desktop wraps `hisword/backend/` directly with `nativephp/desktop ^2.6`.

### Automated Verification (Headless & CI-Safe)

1. **PHPUnit Desktop IPC Suite:** `tests/Feature/Desktop/NativePhpDesktopTest.php` verifies `config/nativephp.php`, `NativeAppServiceProvider::boot()` (OS menus, `CmdOrCtrl+Shift+B` & `CmdOrCtrl+Shift+P` global shortcuts, MenuBar tray, `1360×860` main window), `phpIni()` (`512M` memory), `DesktopBootstrapService::parseDeepLink()`, `HandleDesktopDeepLink`, `HandleDesktopEvents`, `/desktop/tray`, `/desktop/status`, `/desktop/window/parallel`, and native file dialog guards.
2. **Artisan Runtime Diagnostics:**
   ```powershell
   cd C:\Users\maxmm\OneDrive\AD0F~1\Copilot\hisword\backend
   php artisan list native
   php vendor\bin\phpunit tests/Feature/Desktop/NativePhpDesktopTest.php
   ```
3. **Playwright Visual Tray & Parallel Window Check:** Captures `desktop_tray_360x440.png` and verifies `/desktop/status` JSON + Quick Jump + Verse of the Day.
4. **Native Electron Launch & Installer Build:**
   ```powershell
   composer run native:install   # Installs Electron runtime
   composer run native:dev       # Boots real OS desktop window + system tray
   composer run native:build     # Packages .exe (Win) / .dmg (macOS) / .AppImage (Linux)
   ```
   Cross-platform installers also build automatically in `.github/workflows/desktop.yml`.

---

## 7. Screenshot Assertion, Validation & Pixel-Diff Regression Pipeline

All screenshots are stored under `docs/screenshots/{web,desktop,android,ios}/` with gold baselines in `baseline/`.

### Running the Regression Validator (`docs/testing/scripts/compare_screenshots.py`)

```powershell
# Initialize baselines on first verified green run:
python docs/testing/scripts/compare_screenshots.py --init-baselines --dir docs/screenshots/web
python docs/testing/scripts/compare_screenshots.py --init-baselines --dir docs/screenshots/desktop
python docs/testing/scripts/compare_screenshots.py --init-baselines --dir docs/screenshots/android

# Validate all captured screenshots against baselines (default 1.5% threshold + blank-screen check):
python docs/testing/scripts/compare_screenshots.py --verify-dir docs/screenshots/web --threshold 0.015
python docs/testing/scripts/compare_screenshots.py --verify-dir docs/screenshots/desktop --threshold 0.015
python docs/testing/scripts/compare_screenshots.py --verify-dir docs/screenshots/android --threshold 0.015
```

**What `compare_screenshots.py` enforces on every PNG:**
1. Non-zero valid PNG dimensions matching baseline.
2. **Blank/White/Black Screen Guard:** Fails automatically if the image has `< 12` distinct colors (catches JS boot crashes, white screens, or unmounted Compose/SwiftUI black screens!).
3. **Pixel Diff Percentage:** Computes mean normalized RGB channel delta; saves `*_DIFF.png` alongside any failing image for immediate visual inspection.

---

## 8. Failure Handling, Crash Recovery & Retry Logic

| Failure Mode | Detection | Autonomous Recovery |
|---|---|---|
| **Web white screen / JS crash** | Playwright `pageerror` listener or `< 12` colors in screenshot | Inspect console trace, fix JS error, rebuild Vite (`npm run build`), re-run spec |
| **Android `FATAL EXCEPTION`** | `adb logcat -d -s AndroidRuntime:E` non-empty or `mCurrentFocus` leaves `com.adventdigital.hisword` | Pull full stack trace, fix Kotlin/manifest bug, rebuild `:composeApp:assembleDebug`, reinstall (`adb install -r`), relaunch |
| **ADB transient disconnect** | `adb` exit code != 0 | Exponential backoff retry (1s → 2s → 4s), `adb wait-for-device` |
| **iOS black screen on launch** | `xcrun simctl io screenshot` blank or console crash | Check `xcrun simctl launch --console`, verify no main-thread blocking init |
| **Playwright server port conflict / Unicode path** | `php artisan serve` fails under Arabic OneDrive path | Launch `php -S 127.0.0.1:8000 -t public` from 8.3 short path (`AD0F~1`) with SQLite QA DB |

---

## 9. Window Sizes, Foldables, Tablets & Responsive Matrix

| Form Factor | Target Dimensions | Expected Behavior |
|---|---|---|
| **Web Desktop** | `1440 × 900` | Full top navbar, inline Quick-Jump, 2–4 column parallel reader, slide-over Studio drawer |
| **Web Tablet** | `768 × 1024` | Clean responsive grid, zero horizontal overflow, touchable toolbar |
| **Web Mobile** | `393 × 851` | Wrapping toolbar (`flex-wrap`), bottom mobile nav bar, zero overlapping buttons |
| **Desktop Tray Popover** | `360 × 440` | Compact Verse of the Day, Quick Jump, 2×3 quick-action grid, zero scroll clipping |
| **Android Phone Portrait** | `1080 × 2400` (`420 dpi`) | Bottom 5-tab nav, clean Reader TopAppBar (`← Book Ch [kjv] 🔍 Aa ⋮`), zero overlap |
| **Android Phone Landscape** | `2400 × 1080` | Compact height, content clear of cutouts, state preserved |
| **Android Tablet Landscape** | `2560 × 1600` (`320 dpi`, `1280×800 dp`) | Wide readable layout, no crash or reload, state preserved |
| **Android Unfolded Foldable** | `2208 × 1840` (`420 dpi`, `841×701 dp`) | Clean wide layout, fold ↔ unfold preserves current chapter & verse |
| **Android Density Change** | `wm density 280` → `reset` | Layout scales cleanly and returns to baseline without restarting |
| **iOS iPhone / iPad** | iPhone 15 (`1170×2532`), iPad Pro Split View 1/3 & 1/2 | Adaptive Compose Multiplatform + SwiftUI layout (executed on macOS via `run_ios_visual_qa.sh`) |

---

## 10. Quick Reference Command Matrix

| Platform | Action | Command |
|---|---|---|
| **Backend** | Full PHPUnit (646+ tests) | `cd backend; php vendor\bin\phpunit` |
| **Web** | Typecheck + Build | `cd backend; npx tsc --noEmit; npm run build` |
| **Web** | All Playwright E2E + Visuals | `cd backend; npx playwright test --project=chromium --workers=1` |
| **Desktop** | Run NativePHP IPC test suite | `cd backend; php vendor\bin\phpunit tests/Feature/Desktop/NativePhpDesktopTest.php` |
| **Desktop** | Launch NativePHP Desktop | `cd backend; composer run native:dev` |
| **Android** | Unit tests + Debug + Release APK | `cd mobile; ./gradlew :composeApp:testDebugUnitTest :composeApp:assembleDebug :composeApp:assembleRelease` |
| **Android** | Autonomous Visual QA script | `powershell -File docs/testing/scripts/run_android_visual_qa.ps1` |
| **Android** | Screenshot | `adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png out.png` |
| **Android** | Crash logcheck | `adb logcat -d -s AndroidRuntime:E` |
| **iOS** | Autonomous Visual QA (macOS) | `bash docs/testing/scripts/run_ios_visual_qa.sh` |
| **Diff** | Verify screenshot baselines | `python docs/testing/scripts/compare_screenshots.py --verify-dir docs/screenshots/web` |
