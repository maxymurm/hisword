# HisWord — Autonomous End-to-End Testing Tracker

> **Methodology:** [`HISWORD_AUTONOMOUS_TESTING_GUIDE.md`](./HISWORD_AUTONOMOUS_TESTING_GUIDE.md)  
> **Last Executed:** 2026-12-06  
> **Mode:** 100% Autonomous Agent Execution (Functional + Edge Cases + Visual Screenshots + Pixel-Diff Baselines + Multi-Window/Foldable/Tablet Matrix)  
> **Legend:** `[x]` Verified Green Autonomously | `[ ]` Requires macOS/Xcode Host

---

## Executive Dashboard (Verified 2026-12-06)

| Platform | Automated Unit / API Suite | E2E & Visual Screenshots | Multi-Window / Responsive | Pixel-Diff Baselines | Status |
|---|---|---|---|---|---|
| **Backend (Laravel 12 / PHP 8.4)** | **646 / 646 PHPUnit** (0 failures) | Full SWORD + 40 Locales + Desktop IPC | N/A | N/A | **PASS** |
| **Web (React 19 / Inertia / Vite)** | `tsc --noEmit` + **865 Vite modules** | **32 / 32 Playwright E2E** (0 JS errors) + **21 / 21 PNGs** | Desktop (`1440×900`), Tablet (`768×1024`), Mobile (`393×851`) | **21 / 21 PASS** (`docs/screenshots/web/baseline/`) | **PASS** |
| **Desktop (NativePHP v2.6 Electron)** | `NativePhpDesktopTest` **5 / 5 (50 assertions)** | Tray `360×440`, Parallel `960×780`, Main `1360×860`, Status & Dialog Guards | `1360×860` + `960×780` + `360×440` | **3 / 3 PASS** (`docs/screenshots/desktop/baseline/`) | **PASS** |
| **Android (KMP Compose)** | **350 / 350 unit** + Debug & R8 Release APK (`20.41 MB`) | **14 / 14 Live Emulator PNGs**, ContentProvider, Airplane Mode, **0 Crashes** | Phone Portrait/Landscape, Tablet `2560×1600`, Foldable `2208×1840`, Density `280` | **14 / 14 PASS** (`docs/screenshots/android/baseline/`) | **PASS** |
| **iOS (KMP Compose + SwiftUI)** | Shared `commonTest` **350 / 350** + macOS CI `mobile-ios-compile` | Scripted ([`run_ios_visual_qa.sh`](./scripts/run_ios_visual_qa.sh)) | iPhone + iPad Split View (macOS host) | Ready (`docs/screenshots/ios/`) | **CI-Verified (Sim macOS-only)** |

---

## 1. Backend & SWORD Engine Tests (`T-API.*`)

- [x] **T-API.1 — Full Laravel PHPUnit Regression Suite:** All **646 / 646** unit, feature, SWORD, sync, and localization tests pass (`0 failures`).
- [x] **T-API.2 — SWORD Binary Engine Parity (`JS.1`–`JS.10`):** `ZText`, `ZText4`, `RawText`, `ZCom`, `ZCom4`, `RawCom`, `RawFiles` writable commentary, `ZLD` (4-file), `RawLD`/`RawLD4` + `@LINK`, `RawGenBook` (3-file TreeKey), Sapphire II cipher, LZSS/CP1252, all 18 versifications + 12 mapping tables.
- [x] **T-API.3 — Ecosystem API Parity Suites:** PocketSword, AndroidBible, AndBible, Ezra, Bishop, Xiphos (`PrayerJournalService`, `SwordBookmarkXmlService`, `PassageExportService` incl. LaTeX, `XiphosParityController`), and BibleTime endpoints green.
- [x] **T-API.4 — 40-Locale JSON Schema & RTL Validation:** `LocalizationTest` 18/18 (5,962 assertions) across all 40 locales (`ar`, `fa`, `he` RTL).
- [x] **T-API.5 — NativePHP Desktop Provider, IPC & Deep-Link Tests:** `NativePhpDesktopTest` 5/5 (50 assertions) + `php artisan native:debug`.

---

## 2. Web Platform Autonomous Visual & Functional E2E (`T-WEB.*`)

### Happy Path Screens & Interactions (Desktop `1440×900`)
- [x] **T-WEB.1 — Home & Navigation:** `/` renders hero, Verse of the Day, navigation links, dark mode toggle, zero JS errors (`01_web_home_desktop.png`).
- [x] **T-WEB.2 — Auth Full Lifecycle (Register, Login, Profile, Protected Routes):** Registered new user, verified login, accessed `/bookmarks`, `/highlights`, `/notes`, `/pins`, `/tags`, `/study-pad`, `/history`, `/data-transfer`, `/export` (`02_web_auth_login.png`, `03_web_bookmarks_authed.png`).
- [x] **T-WEB.3 — Core Bible Reader (KJV Seeded):** `/read` & `/reader` redirect render real KJV verses, Strong's numbers, Footnotes `[*]`, italics, SIL fonts, appearance `Aa` (`04_web_reader_kjv.png`).
- [x] **T-WEB.4 — Quick-Jump Parser:** Typed `jn 3:16` in Reader Quick-Jump input and navigated to John 3 (`05_web_reader_john3.png`).
- [x] **T-WEB.5 — Xiphos & BibleTime `⚡ Studio` 8-Tab Drawer:** Opened `⚡ Studio` and verified all 8 tabs (`Mag / Previewer`, `Verse List`, `Export / Ctrl+R` LaTeX, `Prayer & Journals`, `Personal Com`, `Search Analysis`, `Display & MDI`, `Shortcuts & HowTo`) (`06_web_studio_drawer.png`, `07_web_studio_export_latex.png`, `08_web_studio_prayer.png`).
- [x] **T-WEB.6 — Bishop & Ezra `📜 Study+` Drawer:** Opened `📜 Study+` in Reader and verified Verse Study / Witnesses / Variants / Eusebian tabs (`09_web_study_plus_drawer.png`).
- [x] **T-WEB.7 — Offline FTS5 Search:** `/search` query `"grace"` returned matching KJV verses (`10_web_search_results.png`).
- [x] **T-WEB.8 — CrossWire Module Library & BibleTime Bookshelf Grouping:** `/modules` displayed seeded CrossWire catalog (2,141 modules) + 6-mode Bookshelf Grouping dropdown + Index Maintenance (`11_web_modules_catalog.png`).
- [x] **T-WEB.9 — Settings, 40 Locales, RTL & Independent Book-Name Language:** `/settings` rendered 40 locales, Book-Name Language selector, Startup Tips toggle; `/read?lang=ar` verified `Content-Language: ar` (`12_web_settings_locales.png`, `13_web_reader_rtl_arabic.png`).
- [x] **T-WEB.10 — Supplemental Study Pages (Zero JS Errors):** `/devotionals`, `/plans`, `/dictionaries`, `/books` (GenBooks), `/songs`, `/parallel-passages`, `/cross-references`, `/memorize`, `/statistics`, `/about` all HTTP 200 with zero console/page errors (`14_web_devotionals.png`, `15_web_songs.png`, `16_web_parallel_passages.png`).
- [x] **T-WEB.11 — Data Transfer (`<SwordBookmarks>` XML) & Export (MD/HTML/DOCX/PDF):** `/data-transfer` & `/export` verified cleanly for authenticated user (`17_web_data_transfer.png`, `18_web_export.png`).

### Web Edge Cases
- [x] **T-WEB.12 — Invalid Login Error Handling:** Wrong password displays validation error cleanly without crash.
- [x] **T-WEB.13 — Unauthenticated Protected Route Guard:** Guest visiting `/history` redirects cleanly to `/login`.
- [x] **T-WEB.14 — Invalid Quick-Jump Input Resilience:** Garbage input `"xyz999invalid"` in Quick-Jump handled cleanly.
- [x] **T-WEB.15 — Empty / No-Match Search Resilience:** Nonsense query `"zzzzqqqq9999"` renders clean empty state.

### Web Responsive / Window Sizes
- [x] **T-WEB.16 — Tablet Viewport (`768×1024`):** Reader renders cleanly with zero horizontal overflow (`19_web_reader_tablet.png`).
- [x] **T-WEB.17 — Mobile Phone Viewport (`393×851`):** Wrapping toolbar (`flex-wrap`), clickable `⚡ Studio` drawer, clean Home mobile layout (`20_web_reader_mobile.png`, `21_web_home_mobile.png`).

---

## 3. NativePHP Desktop Platform Tests (`T-DESK.*`)

- [x] **T-DESK.1 — NativePHP Provider, Menus, Shortcuts & PHP INI:** `NativePhpDesktopTest` verified `com.adventdigital.hisword`, `hisword://` scheme, `512M` memory limit, OS menus, `CmdOrCtrl+Shift+B` & `CmdOrCtrl+Shift+P` global shortcuts, MenuBar tray, and main `1360×860` window.
- [x] **T-DESK.2 — System Tray / MenuBar Popover (`360×440`):** `/desktop/tray` visually verified at exact `360×440` with Verse of the Day, Quick Jump, module counts, and 2×3 quick-launch tiles (`01_desktop_tray_360x440.png`).
- [x] **T-DESK.3 — Desktop Runtime Status & Parallel Window Endpoint:** `/desktop/status` verified JSON; `POST /desktop/window/parallel` verified both web fallback and NativePHP native window mode.
- [x] **T-DESK.4 — Native File Dialog Edge Guards:** `POST /desktop/dialog/import-sword` & `/desktop/dialog/import-bookmarks` verified HTTP `400` guard outside Electron.
- [x] **T-DESK.5 — Detached Parallel Reader View (`960×780`):** `/read?detached=1&module=KJV&book=John&chapter=3` verified cleanly (`02_desktop_parallel_960x780.png`).
- [x] **T-DESK.6 — Main Desktop Window View (`1360×860`):** `/read` verified at primary NativePHP window dimensions (`03_desktop_main_1360x860.png`).
- [x] **T-DESK.7 — Electron Desktop CI Workflow:** `.github/workflows/desktop.yml` committed for Windows (`.exe`), macOS (`.dmg`), and Linux (`.AppImage`).

---

## 4. Android Platform Autonomous E2E & Multi-Window QA (`T-AND.*`)

### Core Functional & Visual Flows (Live Emulator `Medium_Phone_API_36.1`)
- [x] **T-AND.1 — Unit Tests, Debug APK & Release R8 APK:** 350/350 tests (37 suites) + Debug APK + R8 Release APK (`20.41 MB`, `lintVitalRelease` clean).
- [x] **T-AND.2 — Clean Launch, Bundled SWORD Extraction & Home Screen:** Fresh boot with zero crashes (`AndroidRuntime:E` empty), 5 offline SWORD modules auto-extracted, Home screen renders Verse of the Day, Reading Streak (`Most read: John (3) · Romans (1) · Psalms (1)`), Quick Access cards, 5-tab bottom bar (`01_android_home.png`).
- [x] **T-AND.3 — Bible Reader (Offline KJV, Red-Letter, Italics, Footnotes):** Reader displays John 3 `[kjv]`, clean `← John 3 [kjv] 🔍 Aa ⋮` TopAppBar, red-letter text, italics, footnote chips (`02_android_reader_john3.png`).
- [x] **T-AND.4 — Reader Overflow Menu (`⋮`) & Offline MHCC Commentary:** Opened `⋮` menu, tapped Commentary via UIAutomator, verified Matthew Henry's Concise Commentary Chapter Intro & Verse 1 offline (`03_android_reader_menu.png`, `04_android_reader_commentary.png`).
- [x] **T-AND.5 — Deep Links (`sword://` & `bible://`):** `sword://KJV/John.3.16` and `bible://Ps.23.1` jumped directly to target chapter/verse (`05_android_deeplink_ps23.png`).
- [x] **T-AND.6 — Offline Full-Text Search:** Search tab verified with scope chips (`All`, `Old Testament`, `New Testament`, `Current Book`) (`06_android_search.png`).
- [x] **T-AND.7 — Bookmarks, Settings & Study Hub:** Verified Bookmarks, Settings, and Study Hub navigation cleanly (`07_android_bookmarks.png`, `08_android_settings.png`, `09_android_study_hub.png`).
- [x] **T-AND.8 — AndroidBible ContentProvider (`AB.13`):** `adb shell content query --uri content://com.adventdigital.hisword.provider/bible/versions` returned live row `_id=1, key=kjv, name=KJV, language=en`.

### Android Edge Cases
- [x] **T-AND.9 — 100% Offline Airplane Mode Test:** Enabled airplane mode (`✈️` confirmed in status bar), launched `sword://KJV/Rom.8.28`, verified instant offline KJV Romans 8:28 highlight + italics with zero errors (`10_android_edge_offline_rom8.png`).
- [x] **T-AND.10 — Zero Logcat Crashes Across Full Run:** `adb logcat -d -s AndroidRuntime:E` verified **0 fatal exceptions** across all 14 screens & form-factor transitions.

### Android Window Sizes, Foldables, Tablets & Density Matrix (`T-AND-WIN.*`)
- [x] **T-AND-WIN.1 — Phone Landscape (`user_rotation 1`):** Clean landscape rendering, zero overlap/crash (`11_android_phone_landscape.png`).
- [x] **T-AND-WIN.2 — Tablet Landscape (`2560×1600`, `320 dpi` = `1280×800 dp`):** Clean wide tablet layout showing Romans 8:28–39 with state preserved (`12_android_tablet_landscape.png`).
- [x] **T-AND-WIN.3 — Unfolded Foldable (`2208×1840`, `420 dpi` = `841×701 dp`):** Clean unfolded foldable layout with state preserved (`13_android_foldable_unfolded.png`).
- [x] **T-AND-WIN.4 — Density-Only Scaling (`wm density 280` → `reset`):** Layout scaled smoothly and restored to native `1080×2400` without losing chapter (`14_android_density_scaled.png`).

---

## 5. iOS Platform Verification (`T-IOS.*`)

- [x] **T-IOS.1 — Shared KMP Common Logic & SWORD Engine Tests:** All 350/350 `commonTest` unit tests (shared verbatim by iOS `iosArm64`/`iosSimulatorArm64`) pass.
- [x] **T-IOS.2 — iOS Project, Deep Links, PKZIP, WidgetKit & StoreKit 2 Wiring:** `Info.plist` (`bible://`/`sword://`/`hisword://`, `BGTaskScheduler`), `SwordModuleInitializer.ios.kt`, `VotdWidget.swift`, `StoreKit2Bridge.swift`, and macOS `mobile-ios-compile` GitHub Actions job configured.
- [ ] **T-IOS.3 — macOS Xcode Build & Live Simulator Visual QA (`run_ios_visual_qa.sh`):** *Requires macOS + Xcode host (`xcrun simctl` unavailable on Windows).* Run `bash docs/testing/scripts/run_ios_visual_qa.sh` on macOS.

---

## 6. Screenshot Baseline & Pixel-Diff Regression Pipeline (`T-DIFF.*`)

- [x] **T-DIFF.1 — Blank-Screen & Dimension Validation (All 38 Screenshots):** Pure-Python PNG IHDR/IDAT validator (`compare_screenshots.py`) verified all **38 / 38** screenshots (`21` Web + `3` Desktop + `14` Android) are non-blank with valid dimensions and rich pixel entropy.
- [x] **T-DIFF.2 — Gold Baselines Initialized & Verified (`0.000%` diff):** All `baseline/` sets verified **38 / 38 PASS (`0 failed`)**.

---

## Defect Log (9 Real Bugs Caught & Fixed During Autonomous QA)

| ID | Platform | Defect Found | Fix & Commit |
|---|---|---|---|
| `BUG-01` | Web | `echo.ts` threw `"Options object must provide a cluster"` synchronously on boot when Reverb unconfigured (blank white screen) | Guarded `window.Echo` init + `cluster: 'mt1'` fallback (`3a8c8e0`) |
| `BUG-02` | Backend | 39 non-English locale JSON files missing required translation sections (`LocalizationTest` 3 failures) | Synced all 39 locale JSONs to full `en.json` schema (`3a8c8e0`) |
| `BUG-03` | Web | `XiphosBibleTimeStudio` gated behind `currentBook &&`, wouldn't open before module install; Reader toolbar overflowed on 393px phones | Removed gate, added `flex-wrap`, `<main>`, `role="combobox"`, `/reader` redirect (`3a8c8e0`) |
| `BUG-04` | Web | `Login.tsx` / `Register.tsx` missing HTML `name` attributes | Added `name` attributes + semantic `"Sign in"` heading (`3a8c8e0`) |
| `BUG-05` | Android | `SentryInitProvider` crashed app on launch with empty DSN before `Application.onCreate()` | Added `io.sentry.auto-init=false` in `AndroidManifest.xml` (`3f93a8c`) |
| `BUG-06` | Android | Circular Koin singleton DI (`HttpClient` → `AuthRepository` → `ApiService` → `HttpClient`) caused `StackOverflowError` | Read token directly from `TokenStorage` in `AppModule.kt` (`3f93a8c`) |
| `BUG-07` | Android | `ReaderTopBar` crammed 8 TextButtons causing overlap on 411dp phones & truncated `"King J"` chip | Grouped secondary tools into `⋮` overflow menu + `moduleKey` chip (`3f93a8c`) |
| `BUG-08` | Android | `BibleReaderViewModel` init race showed restored header (`John 3`) with `Genesis 1` verses | Called `restoreLastPosition()` before `loadModules()` + stale-chapter guard (`3f93a8c`) |
| `BUG-09` | Android | `SplashScreen.kt:76` still displayed legacy `"Android Bible"` branding text (spotted via live screenshot inspection) | Updated `SplashScreen.kt` title to `"HisWord"` (committed in this pass) |
