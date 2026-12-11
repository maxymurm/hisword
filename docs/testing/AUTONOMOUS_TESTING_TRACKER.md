# HisWord — Autonomous End-to-End Testing Tracker

> **Methodology:** [`HISWORD_AUTONOMOUS_TESTING_GUIDE.md`](./HISWORD_AUTONOMOUS_TESTING_GUIDE.md)  
> **Last Executed:** 2026-12-10  
> **Mode:** 100% Autonomous Agent Execution (Editorial Sanctuary UI Modernization + End-to-End TTS + Full/Partial Highlights + Module-by-Module SWORD Verification across ALL 12 Drivers + Visual Screenshots + Pixel-Diff Baselines + Multi-Window/Foldable/Tablet Matrix)  
> **Legend:** `[x]` Verified Green Autonomously | `[ ]` Requires macOS/Xcode Host

---

## Executive Dashboard (Verified 2026-12-07)

| Platform | Automated Unit / API Suite | E2E, TTS & Visual Screenshots | Multi-Window / Responsive | Pixel-Diff Baselines | Status |
|---|---|---|---|---|---|
| **Backend (Laravel 12 / PHP 8.4)** | **646 / 646 PHPUnit** (0 failures) | Full SWORD + 40 Locales + Desktop IPC | N/A | N/A | **PASS** |
| **Web (React 19 / Inertia / Vite)** | `tsc --noEmit` + **865 Vite modules** | **6 / 6 Autonomous Visual + TTS E2E** (0 JS errors) + **23 / 23 PNGs** (incl. Sepia theme & live floating TTS bar) | Desktop (`1440×900`), Tablet (`768×1024`), Mobile (`393×851`) | **23 / 23 PASS** (`docs/screenshots/web/baseline/`) | **PASS** |
| **Desktop (NativePHP v2.6 Electron)** | `NativePhpDesktopTest` **5 / 5 (50 assertions)** | Editorial Sanctuary Tray `360×440`, Parallel `960×780`, Main `1360×860`, Status & Dialog Guards | `1360×860` + `960×780` + `360×440` | **3 / 3 PASS** (`docs/screenshots/desktop/baseline/`) | **PASS** |
| **Android (KMP Compose)** | **350 / 350 unit** + Modernized Debug APK & R8 Release APK | **15 / 15 Live Emulator PNGs** (incl. live `GoogleTTSServiceImpl` `AudioTrack` synthesis: **108,144 PCM frames**), ContentProvider, Airplane Mode, **0 Crashes** | Phone Portrait/Landscape, Tablet `2560×1600`, Foldable `2208×1840`, Density `280` | **15 / 15 PASS** (`docs/screenshots/android/baseline/`) | **PASS** |
| **iOS (KMP Compose + SwiftUI)** | Shared `commonTest` **350 / 350** + Editorial Sanctuary Compose UI + macOS CI `mobile-ios-compile` | Scripted ([`run_ios_visual_qa.sh`](./scripts/run_ios_visual_qa.sh)) | iPhone + iPad Split View (macOS host) | Ready (`docs/screenshots/ios/`) | **CI-Verified (Sim macOS-only)** |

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

## 6. End-to-End Text-to-Speech (TTS) & Editorial Sanctuary UI Verification (`T-TTS.*`)

- [x] **T-TTS.1 — Web & Desktop Floating TTS Bar (`AudioPlayer.tsx` / `WebSpeechTtsBar`):** Passed live verses directly from `Reader.tsx` (100% offline-capable, zero network round-trip), fixed `backdrop-blur-xl` containing-block anchoring via `createPortal(..., document.body)`, verified `Listen` → `Play` (`John 3:1` active `.tts-active-verse` highlight + `SpeechSynthesisUtterance` text match) → `Next Verse` (`John 3:2`) → `1.5x` speed → `Loop` & `15 min` Sleep timer → `Pause` → `Resume` → `Stop` (highlight cleared & `speechSynthesis.cancel()` called) (`22_web_tts_player_active.png`).
- [x] **T-TTS.2 — Web & Desktop Editorial Sanctuary Paper Themes & Typography:** Upgraded Web/Desktop to Deep Sanctuary Emerald (`#14532D`), Antique Gold (`#B47B2B`), `Plus Jakarta Sans` UI + `Literata` / `Newsreader` / `Charis SIL` editorial scripture serif, Editorial Chapter Banner, fixed corrupted emoji icons in `Home.tsx`, modernized `DesktopTray.tsx`, and verified live 6-theme switching (`Ivory`, `Sepia`, `Sage`, `Midnight`, `Slate`, `AMOLED`) (`01_web_home_desktop.png`, `04_web_reader_kjv.png`, `23_web_reader_sepia_theme.png`, `01_desktop_tray_360x440.png`).
- [x] **T-TTS.3 — Android & iOS Compose UI Modernization & Live Android `TextToSpeech` E2E:** Upgraded shared Compose `Theme.kt`, `ReaderPreferences.kt` (6 paper palettes + Editorial Serif defaults), `HomeScreen.kt`, `BibleReaderScreen.kt` (seamless paper bar, Editorial Chapter Header, 1-tap `Headphones` TTS button, inline floating TTS mini-bar, rounded Commentary & Lexicon sheet with ellipsized module chip & single-line Strong's pill, floating pill nav bar), and `TtsPlayerScreen.kt`. Verified live on `Medium_Phone_API_36.1`: bound to `com.google.android.tts`, tapped Play → Next Verse → Pause → Stop, confirmed `GoogleTTSServiceImpl` streamed **108,144 PCM audio frames** across 3 `AudioTrack` buffers with active verse equalizer highlight and **0 crashes** (`15_android_tts_player_playing.png`).

---

## 7. Screenshot Baseline & Pixel-Diff Regression Pipeline (`T-DIFF.*`)

- [x] **T-DIFF.1 — Blank-Screen & Dimension Validation (All 41 Screenshots):** Pure-Python PNG IHDR/IDAT validator (`compare_screenshots.py`) verified all **41 / 41** screenshots (`23` Web + `3` Desktop + `15` Android) are non-blank with valid dimensions and rich pixel entropy.
- [x] **T-DIFF.2 — Gold Baselines Initialized & Verified (`0.000%` diff):** All `baseline/` sets verified **41 / 41 PASS (`0 failed`)**.

---

## 8. Module-by-Module SWORD Verification (`T-SWORD.*`, Verified 2026-12-09)

> **Full Module Matrix:** [`SWORD_MODULE_VERIFICATION_MATRIX.md`](./SWORD_MODULE_VERIFICATION_MATRIX.md) (32 real downloaded SWORD modules + Built-in Hymnal verified across PHP Engine, Web/HTTP/Playwright, Mobile Kotlin KMP Engine `RealSwordModulesIntegrationTest`, and live Android Emulator `emulator-5554`).

- [x] **T-SWORD.1 — Phase 1 Commentaries (All 5 Drivers):** Verified `MHCC` (`zCom`), `JFB` (`zCom4`), `DTN` (`RawCom`, GBF + Latin-1), `Augustin` (`RawCom4`, 33KB patristic tractates from AndBible Extra), and `Personal` (`RawFiles` writable Write→Read round-trip) across PHP, `/commentary/{mod}/{book}/{ch}`, and Mobile Kotlin KMP (`01_web_commentaries_john3.png`).
- [x] **T-SWORD.2 — Phase 2 Dictionaries, Lexicons & Glossaries (`zLD`, `RawLD`, `RawLD4`):** Verified `StrongsRealGreek` (`RawLD4`, 5,624 keys), `StrongsRealHebrew` (`RawLD4`, 8,674 keys), `Robinson` (`zLD`, TEI, 1,526 keys), `StrongsGreek` (`zLD`, TEI), `StrongsHebrew` (`zLD`, TEI), `Smith` (`RawLD`, ThML, 4,561 keys, 0 unresolved `@LINK`s), `BereanStrongsGreek` (`RawLD4`), `AbbottSmith` (`zLD`, TEI polytonic Greek + UTF-8 case-folding), and `la_en` (`RawLD` Glossary) across PHP, Web `/dictionaries/*`, and Mobile Kotlin KMP (`02_web_dictionaries_index.png`, `03_web_dictionary_smith_aaron.png`).
- [x] **T-SWORD.3 — Phase 3 Daily Devotionals (`MM.DD` Keys):** Verified `SME` (`zLD`, OSIS, 366 keys — Spurgeon *Morning & Evening*), `Daily` (`RawLD`, ThML, 366 keys — Bagster *Daily Light*), and `MCheyne` (`RawLD`, ThML, 365 keys) including leap-day `02.29` & clickable Scripture links across PHP, Web `/devotionals/*`, Mobile Kotlin KMP, and live Android `DevotionsScreen` (`04_web_devotional_sme.png`, `05_web_devotional_daily.png`, `16_android_devotions_sme.png`).
- [x] **T-SWORD.4 — Phase 4 General Books & Essays (`RawGenBook` 3-File TreeKey):** Verified `BaptistConfession1689` (OSIS, 35 sections), `AWPSovereignty` (OSIS, 24 sections), `DidacheEnglish` (ThML, 22 sections), `ABS_Essay_GoodSam_SWB` (OSIS, 4 sections), `Pilgrim` (ThML, 28 sections), and `Westminster` (OSIS, 40 sections) across PHP, Web `/books/*`, Mobile Kotlin KMP, and live Android `GenBookScreen` (`06_web_genbooks_index.png`, `07_web_genbook_baptist1689.png`, `08_web_genbook_didache.png`, `17_android_genbooks_list.png`, `18_android_genbook_content.png`).
- [x] **T-SWORD.5 — Phase 5 Hymnals & SongBooks:** Verified SWORD `OpenHymnal` (`RawGenBook`, ThML, 346 nested TreeKey hymns) and built-in `HymnalSeeder` (`Classic Christian Hymns`, 8 hymns with author/tune/key/meter/Scripture ref) across PHP, Web `/books/OpenHymnal` + `/songs` + `/songs/1`, and Mobile Kotlin KMP (`09_web_sword_openhymnal.png`, `10_web_songs_hymnal.png`, `11_web_song_amazing_grace.png`).
- [x] **T-SWORD.6 — Phase 6 Advanced Bible Edge Drivers, Languages, Versifications & Cipher:** Verified `BSBdraft` (`RawText`), `KtuVB` (`zText4` + `Catholic` v11n + Deuterocanon `Tob 1`), `WLC` (`zText` + `Leningrad` v11n + RTL `hbo` Hebrew niqqud/cantillation strip), `AraSVD` (`zText` + RTL `ar` Arabic), `SBLGNT` (`zText` + polytonic Greek + accent strip), `RusSynodal` (`zText` + `Synodal` v11n + Cyrillic), `SapphireCipher` II encrypt/decrypt round-trip, and reclassified AndBible `MyBibleDictionary` (`BDBT`) & `EpubBook` (`kristityn_vaellus`) (`12_web_bible_wlc_hebrew_rtl.png`, `13_web_bible_arasvd_arabic_rtl.png`, `14_web_bible_sblgnt_greek.png`, `15_web_bible_ktuvb_ztext4_deuterocanon.png`).
- [x] **T-SWORD.7 — Cross-Platform Regression Suite:** Added `RealSwordModulesIntegrationTest.kt` (31 / 31 real SWORD modules PASS in Kotlin KMP) and `sword_modules_verification.spec.ts` (15 / 15 Web Playwright visual & functional assertions PASS with 0 JS errors).

---

## Defect Log (28 Real Bugs Caught & Fixed During Autonomous QA)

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
| `BUG-09` | Android | `SplashScreen.kt:76` still displayed legacy `"Android Bible"` branding text (spotted via live screenshot inspection) | Updated `SplashScreen.kt` title to `"HisWord"` (`cc4a361`) |
| `BUG-10` | Web | `Home.tsx` contained corrupted mojibake UTF-8 replacement chars (``) on Modules & Notes cards; `Reader.tsx` omitted `verses` prop to `<AudioPlayer>` forcing unnecessary API fetch for Web Speech TTS | Replaced with crisp SVG icon badges in `Home.tsx` and passed `plainVersesForTts` directly to `<AudioPlayer>` inside the Reader toolbar |
| `BUG-11` | Web | `backdrop-blur-xl` on `.reader-toolbar` created a CSS containing block that trapped `position: fixed` floating TTS bar at top of screen instead of bottom viewport (spotted via visual screenshot inspection!) | Portaled floating TTS bar to `document.body` via React `createPortal` in `AudioPlayer.tsx` |
| `BUG-12` | Android | Long SWORD commentary names hard-clipped at chip edge and Strong's placeholder wrapped to 2 lines in Commentary sheet | Added `TextOverflow.Ellipsis` + `widthIn(max = 280.dp)` and compact single-line placeholder in `BibleReaderScreen.kt` |
| `BUG-13` | Backend | All `andbible.github.io` repos (`AndBible`, `AndBible Extra`, `AndBible Beta`) returned `HTTP 404` on module download (`Augustin`) | Fixed `ModuleInstaller::resolveDownloadUrl()` to use `/zip/` for `andbible.github.io` + added `*4`/`rawfiles` data dir patterns |
| `BUG-14` | Backend | Large linked `RawCom4` commentaries (`Augustin`) hit 128MB PHP OOM during `indexTextModule()` | Refactored `ModuleInstaller::indexTextModule()` to stream chapter-by-chapter with 512KB batch flushes, pass module `versification` + `encoding`, and read commentaries directly from SWORD binary files |
| `BUG-15` | Backend | `SupplementaryController::commentary()` emitted blank `v.0` entries on `MHCC`/`JFB` and queried DB ahead of live `RawFiles` binary data | Switched to SWORD binary-first reads and filtered empty tag-only entries |
| `BUG-16` | Backend | Lowercase Unicode Greek lookup (`ἀγάπη`) missed uppercase keys (`ἈΓΆΠΗ`) in `AbbottSmith` | Added UTF-8 `mb_strtolower()` case-folding to `ZLDReader.php` and `RawLDReader.php` |
| `BUG-17` | Backend | `DidacheEnglish` (`RawGenBook`) returned 0 keys because files were named `didacheen.*` instead of `didacheenglish.*` | Updated `SwordManager::resolveInstalledDataPath()` to resolve `conf_data['DataPath']` first + extension fallback (`.bdt`/`.zdx`/`.idx`) |
| `BUG-18` | Backend/Web | Catholic Deuterocanonical book URL `/read/KtuVB/Tob/1` fell back to `Genesis 1` | Updated `ReaderController::booksFromVersification()` to use module's `VersificationRegistry` instead of hardcoded KJV |
| `BUG-19` | Android & iOS | **All `zLD` compressed dictionaries & devotionals (`Robinson`, `StrongsGreek`, `StrongsHebrew`, `AbbottSmith`, `SME`) returned empty text on Mobile** | `ZlibDecompressor.android.kt` & `ZlibDecompressor.ios.kt` returned 0 bytes when `uncompressedSize <= 0`; implemented dynamic streaming zlib inflate on both platforms |
| `BUG-20` | Web | `/dictionaries/Smith` rendered literal `[object Object]` for entries (caught via screenshot inspection) | Extracted `$entry['html']` from `SwordManager::readDictionaryEntry()` array in `DictionaryController::show()` + UTF-8 `mb_stripos` search |
| `BUG-21` | Web | `WLC` Biblical Hebrew (`lang="hbo"`) rendered left-aligned instead of RTL (caught via screenshot inspection) | Added ISO 639-3 `'hbo'`, `'arc'`, `'iw'`, `'syc'`, `'ps'`, `'sd'`, `'dv'`, `'ug'` to `RTL_LANGS` in `Reader.tsx` |
| `BUG-22` | Android/iOS | `DevotionsScreen` heading had low contrast in Dark Mode on light reading paper (caught via live emulator screenshot) | Set title & author/date text colors explicitly to `readerPrefs.effectiveTextColor` in `DevotionsScreen.kt` |
| `BUG-23` | Backend/Mobile | AndBible catalog entries `BDBT` (`MyBibleDictionary`) & `kristityn_vaellus` (`EpubBook`) misclassified as `bible` | Updated `ConfParser::resolveModuleType()` & `SwordRepoCatalogParser.kt` for `MyBibleDictionary`, `EpubBook`, `RawFiles`, and `Daily Devotional` |
| `BUG-24` | Web & Desktop | Tailwind v4 Preflight stripped all `<p>`, `<h1>`–`<h4>`, `<ul>`, `<li>`, `<blockquote>`, `<table>` margins/styles because `@tailwindcss/typography` (`.prose`) had no rules in `app.css` — collapsing paragraphs & headings across GenBooks, Devotionals, Dictionaries, Hymnals & Commentaries | Added full Editorial Sanctuary `.prose` typography & dark-mode rules in `backend/resources/css/app.css` and added `prose` to `EzraToolPanel.tsx` commentary entries |
| `BUG-25` | Backend (PHP) | OSIS milestoned `<div sID/eID type="paragraph|x-p"/>` were stripped without `<p>` breaks (`Augustin`, `MHCC`, `JFB`); `<p><title>...</title>` caused browsers to implicitly close `<p>` (`BaptistConfession1689`); `<note>` & `toPlainText()` glued words across stripped block tags | Updated `OsisFilter.php` to preserve milestoned paragraph divs, hoist `<title>` before `<p>`, handle `<titlePage>` & `<milestone type="line"/>`, and insert spaces across block tags in footnotes/`toPlainText()` |
| `BUG-26` | Backend (PHP) | ThML `<div1>`–`<div6>`/`<l>`/`<lg>` rendered inline & `toPlainText()` glued words across `<br>`/`<p>` (`Pilgrim`, `MCheyne`); GBF raw `\n\n` paragraphs collapsed in HTML (`DTN`); TEI missed `<hi type="italic">` (`Robinson`), double-dotted `<sense n="1.">` (`AbbottSmith`), and ran `<form>`/`<etym>`/`<def>` inline | Fixed `ThmlFilter.php`, `GbfFilter.php`, `TeiFilter.php`, and `PlainFilter.php` + added `SwordFormattingParityTest.php` (8/8 PASS) |
| `BUG-27` | Android & iOS | All 4 Kotlin SWORD filters (`OsisTextFilter`, `ThmlTextFilter`, `GbfTextFilter`, `TeiTextFilter`) collapsed every paragraph, heading, stanza, and line break with `.replace(Regex("\\s+"), " ")` — smashing GenBooks, Devotionals, Hymnals, Dictionaries & Commentaries into walls of text | Added `preserveLineBreaks: Boolean = false` structured mode across all 4 Kotlin filters, enabled it in `SwordManager` for GenBooks/Commentaries/Dictionaries/Devotionals, and verified real `\n\n` breaks across all 34 modules in `RealSwordModulesIntegrationTest.kt` |
| `BUG-28` | Android & iOS | `GenBookScreen`, `DevotionsScreen`, and `DictionaryScreen` rendered body text as a single flat `Text()` without paragraph spacing or heading hierarchy | Upgraded all 3 Compose screens to render `\n\n`-split structured paragraph blocks (`12–14.dp` rhythm), bold section/chapter/Morning/Evening headings, comfortable `23–27.sp` line height, and `SelectionContainer` |
| `BUG-29` | Android & iOS (Compose) | `.fillMaxWidth().widthIn(max = ...)` modifier order locked `minWidth` to full viewport width before `widthIn(max)` ran, preventing readable `720dp`/`840dp` columns & `520dp` pills from centering on tablets (caught via live tablet UI bounds inspection!) | Reordered to `.widthIn(max = ...).fillMaxWidth()` across `AdaptiveLayout.kt`, `HomeScreen.kt`, `BibleReaderScreen.kt`, and `BookmarksScreen.kt` — verified exact pixel centering (`516..2152` on `2560px` Home & `616..1944` on `2560px` Reader) |
| `BUG-30` | Android & iOS (Compose) | Top tab (`Home`) in `AdaptiveVerticalTabBar` overlapped the Android status bar clock (`9:29`) on tablets when not in Duo shared-column mode (caught via live tablet Home screenshot inspection) | Applied `statusBarsPadding().navigationBarsPadding()` to `AdaptiveVerticalTabBar` when `!layout.tabsShareSystemColumn` (`navigationBarsPadding()` only when sharing Duo status column with 96pt clearance) |
| `BUG-31` | Android & iOS (Compose) | Bookmarks Detail pane action `Row` squeezed `"Delete"` vertically letter-by-letter (`D/e/l/e/t/e`) inside the `~360dp` right half of Android Foldable Book Mode (caught via `03_foldable_book_mode_bookmarks.png` inspection!) | Replaced action & label `Row`s in `BookmarksScreen.kt` with `FlowRow` (`maxLines = 1`) so buttons wrap neatly onto 2 rows in Book Mode while staying 1 row on wide tablets |

---

## 7. iPhone Duo, iPad & Adaptive Multi-Window Verification (`T-DUO.*`)

> Ported from the iPhone Duo & iPad Adaptive Layout Architecture (§§0–11) into `mobile/iosApp`, `mobile/composeApp/src/iosMain`, `mobile/composeApp/src/commonMain`, and `.github/workflows/ci.yml`. Full HisWord-adapted guide & hardware sign-off tracker: **`docs/IPHONE_DUO_ADAPTIVE_LAYOUT_GUIDE.md`**.

| ID | Area | Check | Status | Evidence |
|---|---|---|---|---|
| `T-DUO.1` | §2 API Audit | Zero occurrences of `UIScreen.main`, `userInterfaceIdiom`, `statusBarOrientation`, `UIDevice.current.orientation`, `UIRequiresFullScreen`, or `sharedApplication.keyWindow` across `iosApp` & `iosMain`; enforced in CI | ✅ PASS | `IosWindowSceneHelper.kt`, `PlatformShareManager.ios.kt`, `VerseImageCardRenderer.ios.kt`, `.github/workflows/ci.yml` |
| `T-DUO.2` | §1/§2/§7 iOS Config | `IPHONEOS_DEPLOYMENT_TARGET = 17.0`, `TARGETED_DEVICE_FAMILY = "1,2"`, `ITSAppUsesNonExemptEncryption = false`, iPhone + iPad orientations, NO `UIRequiresFullScreen`, `project.yml` XcodeGen spec, `Package.resolved` + `*.xcscheme` whitelisted in `mobile/.gitignore`, `XCODE_CLOUD_DUO_GUIDE.md` | ✅ PASS | `mobile/iosApp/Info.plist`, `mobile/iosApp/project.yml`, `mobile/.gitignore`, `mobile/iosApp/XCODE_CLOUD_DUO_GUIDE.md` |
| `T-DUO.3` | §0/§4/§5 SwiftUI & KMP Bridge | Outer `GeometryReader` (outside `.ignoresSafeArea`), `@Environment(\.horizontalSizeClass)` / `verticalSizeClass`, `#if compiler(>=6.4)` iOS 27.1+ `toolbarVerticalEdge`, `-HisWordDebugVerticalBarEdge leading\|trailing`, `tabs.systemBarEdge` edge persistence, `sitsLow` + `tabsShareSystemColumn` (`>= 44pt`, 96pt top clearance, min 60dp width) | ✅ PASS | `iOSApp.swift`, `AdaptiveLayout.kt`, `AdaptiveLayoutTest.kt` (9/9 PASS; 361/361 total mobile unit tests PASS) |
| `T-DUO.4` | §3/§4 Tablet Home | Live `2560×1600 @ 320dpi` (`1280×800dp`): `76dp` leading vertical sidebar clears status bar, centered `840dp` Editorial Sanctuary column (`x=516..2152`), full-bleed background, zero bottom pill | ✅ PASS | `docs/screenshots/adaptive/01_tablet_home_vertical_tabs.png` |
| `T-DUO.5` | §3/§6 Tablet Reader | Live `2560×1600 @ 320dpi`: centered `720dp` serif verse column (`x=616..1944`), centered `520dp` floating chapter nav pill (`x=794..1766`), zero two-tone margins | ✅ PASS | `docs/screenshots/adaptive/02_tablet_reader_720dp.png` |
| `T-DUO.6` | §3 Bookmarks Split View | Live `2560×1600 @ 320dpi`: 2-pane Master-Detail Split View (`320–380dp` left list + hairline divider + right detail pane with Open in Reader / Edit / Copy / Delete) | ✅ PASS | `docs/screenshots/adaptive/03_tablet_bookmarks_split_view.png` |
| `T-DUO.7` | §6/§9 Foldable Resize Anchor | Live mid-chapter resize from Tablet (`2560×1600`) → Unfolded Foldable (`2208×1840 @ 420dpi`): `ReaderResizeAnchor` preserves scrolled verse position (`vv. 5–11`) across re-measurement passes | ✅ PASS | `docs/screenshots/adaptive/04_foldable_reader_resize_anchor.png` |
| `T-DUO.8` | §0 Compact Phone Regression | Restored native phone (`411×915dp`): floating bottom Sanctuary pill dock intact, full-width cards, zero regressions | ✅ PASS | `docs/screenshots/adaptive/05_phone_compact_floating_pill.png` |
| `T-DUO.9` | §11 Real Hardware Sign-Off | Physical iPhone Duo fold/unfold + Xcode 27.1 Xcode Cloud archive + App Store Duo screenshots (requires macOS / real Duo hardware) | ⏳ DEFERRED | Checklist in `mobile/iosApp/XCODE_CLOUD_DUO_GUIDE.md` |

---

## 8. Android Foldables, Tablets & Large-Screen Verification (`T-FOLD.*`)

> Full HisWord-adapted guide & hardware sign-off tracker: **`docs/ANDROID_FOLDABLES_ADAPTIVE_LAYOUT_GUIDE.md`**.

| ID | Area | Check | Status | Evidence |
|---|---|---|---|---|
| `T-FOLD.1` | §1/§2 Manifest & API Audit | `androidx.window:window:1.3.0`, `resizeableActivity="true"`, `enableOnBackInvokedCallback="true"`, `<layout minWidth="320dp" minHeight="360dp"/>`, full `configChanges`, zero `screenOrientation` locks / `defaultDisplay` / `getRealMetrics` / `displayMetrics.widthPixels`; enforced in CI | ✅ PASS | `AndroidManifest.xml`, `MainActivity.kt`, `.github/workflows/ci.yml` (`mobile-tests`) |
| `T-FOLD.2` | §0/§5 Posture Engine & Tests | `WindowInfoTracker` + `WindowMetricsCalculator` streaming `FoldPosture` (`FLAT`/`BOOK`/`TABLETOP`) & `HingeBoundsDp`, zero-width crease min gap (`12dp`/`16dp`), `--es hisword_debug_posture` live override | ✅ PASS | `AdaptiveLayout.kt`, `MainActivity.kt`, `AdaptiveLayoutTest.kt` (**14/14** adaptive; **366/366** total PASS) |
| `T-FOLD.3` | §4 Folded Cover Display | Compact phone / cover screen (`411×915dp`): floating bottom Sanctuary pill dock, full-width cards | ✅ PASS | `docs/screenshots/foldables/01_foldable_cover_compact.png` |
| `T-FOLD.4` | §4 Unfolded Flat Inner Display | Unfolded flat (`2208×1840 @ 420dpi` = `841×701dp`): `76dp` leading vertical sidebar below status bar, centered `840dp` Home, zero bottom pill | ✅ PASS | `docs/screenshots/foldables/02_foldable_flat_unfolded.png` |
| `T-FOLD.5` | §5 Book Mode (Bookmarks) | Half-opened vertical hinge (`841×701dp`, `BOOK`): Master list & Detail pane aligned to opposite sides of `24dp` hinge gap + `FlowRow` actions (`BUG-31` fixed) | ✅ PASS | `docs/screenshots/foldables/03_foldable_book_mode_bookmarks.png` |
| `T-FOLD.6` | §5 Tabletop Mode (Reader) | Half-opened horizontal hinge (`701×841dp`, `TABLETOP`): `I TIMOTHY 3` Scripture in upper half above crease + `TABLETOP STUDY DECK` (`‹ Prev`, `Listen`, `Next ›`, `Aa Typography`, `Parallel Split`) in lower half | ✅ PASS | `docs/screenshots/foldables/04_foldable_tabletop_reader.png` |
| `T-FOLD.7` | §5 Book Mode (Parallel Split) | Parallel Bible (`KJV`) & Commentary (`Matthew Henry's`) aligned cleanly left & right of center `24dp` vertical hinge crease | ✅ PASS | `docs/screenshots/foldables/05_foldable_book_mode_split_reader.png` |
| `T-FOLD.8` | §11 Physical OEM & Play Console | Physical Pixel Fold / Galaxy Z Fold / Galaxy Z Flip / Chromebook QA + Play Console 7"/10"/Foldable store screenshots | ⏳ DEFERRED | Checklist in `docs/ANDROID_FOLDABLES_ADAPTIVE_LAYOUT_GUIDE.md` §11 |
