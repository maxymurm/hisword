# HisWord — Master Status & Remaining Work Tracker

> **Last Audited:** 2026-12-01 (Sprints 1–5 Complete)  
> **Architecture:** SWORD-Only (YES1/YES2/Bintex retired) — Laravel 12 + React 19/Inertia (Web) + Compose Multiplatform (Android & iOS)  
> **Purpose:** Single source of truth for everything implemented, partially wired, stubbed, or still pending across **Backend**, **Web**, and **Mobile**. Track items one by one by checking off `- [ ]` → `- [x]`.

---

## 1. Feature Status Matrix (Verified Against Codebase)

Legend: **Done** = implemented & wired end-to-end | **Partial** = core exists, gaps/wiring remain | **Stub** = placeholder/unwired | **Missing** = not yet built

| Feature Area | Backend (Laravel 12) | Web (React 19 / Inertia) | Mobile (KMP Android/iOS) | Key Remaining Gap |
|---|---|---|---|---|
| **SWORD Bible Reading** | **Done** (`ZText`, `RawText`) | **Done** (`Reader.tsx`) | **Done** (`ZText`, `RawText`, `SwordVersificationRegistry`) | — |
| **SWORD Commentaries** | **Done** (`ZCom`, `RawCom`) | **Done** (`CommentaryPanel`) | **Done** (`ZCom`, `RawCom`, `RawCom4`, `CommentaryPanel`) | — |
| **SWORD Dictionaries / Lexicons** | **Done** (`RawLD`, `ZLD`) | **Done** (`DictionaryPopup`, `morphology.ts` popup) | **Done** (`DictionaryScreen`, inline clickable Strong's) | — |
| **SWORD GenBooks** | **Done** (`Api/Web GenBookController`) | **Done** (`GenBooks/Index`, `Show` tree UI) | **Done** (`GenBookScreen` hierarchical TOC + reader) | — |
| **CrossWire Module Manager** | **Done** (`RepositoryBrowser`, `ModuleInstaller`) | **Done** (`Modules.tsx`, `ModuleWizard`) | **Done** (`ModuleCatalogScreen` ZIP download/install/remove + `VersionsScreen` CipherKey unlock) | Starter bundle decision (`SW.5`) |
| **Bookmarks** | **Done** (CRUD + folders) | **Done** (`Bookmarks.tsx`) | **Done** (`BookmarksScreen`, live Home count) | Optional mobile folder grouping |
| **Full-Verse Highlights** | **Done** (8 colors) | **Done** (8 colors) | **Done** (8-color `HighlightPalette`) | — |
| **Partial Highlights (Word Range)** | **Done** (`text_range_start`/`end`) | **Done** (`<mark>` offset renderer) | **Done** (SQLDelight offsets + `PartialHighlightDialog`) | — |
| **Multiple Highlights per Verse** | **Done** | **Done** (`highlightsByVerse` + indicator dots) | **Done** (`Map<Int, List<Marker>>` layered spans) | — |
| **Smart Notes & Labels / Topics** | **Done** (`Note`, `Tag`, `/api/v1/labels`, `StudyPad`) | **Done** (`Notes`, `Tags`, `StudyPad` live `[[verse]]` preview) | **Done** (`NoteEditorSheet`, `LabelManager`, `StudyPadScreen` + `StudyPadBacklinks`) | — |
| **Pins & Progress Marks** | **Done** (`PinController`) | **Done** (`Pins.tsx`) | **Done** (`PinsScreen` + `ProgressRepositoryImpl`) | — |
| **Sync Architecture & Reverb** | **Done** (`/sync/*`, `PrivateChannel("sync.{userId}")`, E2E verified) | **Done** (`useSync.ts`, `syncQueue.ts`, SW BG Sync) | **Done** (`SyncEngine`, `ReverbClient`, `SecureTokenStorage` AES-GCM/Keychain) | — |
| **Parallel / Split-Screen Reader** | **Done** (`/api/read/...`) | **Done** (2–4 parallel columns + synced `useWorkspace.ts`) | **Done** (`SplitReaderScreen` synced scroll, Goto, Bible+Commentary) | — |
| **Verse Comparison** | **Done** (`/api/read/compare/{book}/{ch}/{v}`) | **Done** (`VerseCompareModal` in `Reader.tsx`) | **Done** (Offline SWORD `CompareScreen`) | — |
| **Cross-References** | **Done** (`OsisFilter` + `CrossReferenceController`) | **Done** (Inline `[+]` popover + `CrossReferences.tsx`) | **Done** (Inline `[xr]` chips + `CrossReferenceScreen`) | — |
| **Footnotes** | **Done** (`OsisFilter::extractFootnotes`) | **Done** (Clickable inline footnote popovers) | **Done** (`OsisTextFilter` + `[fn]` dialog) | — |
| **Parallel Passages (Harmonies)** | **Done** (`ParallelPassageRegistry` + API/Web) | **Done** (`ParallelPassages.tsx`) | **Done** (`ParallelPassagesScreen` offline SWORD viewer) | — |
| **Offline Full-Text Search** | **Done** (`SwordSearcher` FTS5) | **Done** (`Search.tsx`, `AdvancedSearchPanel`) | **Done** (SQLite `verse_cache` index + OT/NT/module/Strong's filters) | — |
| **Reading Plans** | **Done** (`ReadingPlanController`) | **Done** (`Plans/Index`, `Show`) | **Done** (`ReadingPlanScreen` clickable passages + offline starter plans) | — |
| **Daily Devotionals** | **Done** (SWORD `readDictionaryEntry`) | **Done** (`Devotionals/Index`, `Show`) | **Done** (Offline SWORD `MM.DD` + API fallback) | — |
| **Word Study (Strong's / Morph)** | **Done** (`WordStudyController`) | **Done** (`WordStudyPanel` + Robinson/OSHM morph popup) | **Done** (Inline clickable Strong's + `WordStudyScreen`) | — |
| **Songs & Hymns** | **Done** (`SongBook`/`Song` + `HymnalSeeder` + API) | **Done** (`Songs/Index`, `Show` + SWORD GenBooks) | **Done** (`SongsScreen` hybrid SQLDelight + SWORD + offline starter hymns) | See `docs/SONGS_AND_HYMNS.md` |
| **Audio Bible & TTS** | **Done** (`AudioController`) | **Done** (`AudioPlayer.tsx`) | **Done** (`BibleTtsPlayer` Android TTS & iOS AVSpeechSynthesizer) | — |
| **Verse Image Cards** | **Done** (`VerseImageController`) | **Done** (`VerseImageModal.tsx`) | **Done** (`VerseImageCardDialog` + Android PNG `FileProvider` / iOS share) | — |
| **Export & Print** | **Done** (MD, HTML, real OOXML `.docx`, print-PDF) | **Done** (`Export.tsx`, `PrintController`) | **Done** (`MarkerExportService` JSON/Text export + JSON import in `SettingsScreen`) | — |
| **Widgets / Crash Reporting / CI** | **Done** (Sanctum + `/api/v1/auth/social`, 617 PHPUnit tests green, CI + Playwright) | **Done** (Auth + PWA + SW BG Sync) | **Done** (Glance VOTD Widget + iOS WidgetKit, Sentry SDK, WorkManager, Credential Mgr, AES-GCM/Keychain, BuildConfig, ProGuard + R8 Release APK, iOS PKZIP + `.onOpenURL`) | Production secrets & Billing (`DECISION 5`) |

---

## 2. Detailed Pending Work Tracker

### Priority 0 — Critical Wiring & Contract Alignment (Do First)

These are the highest-leverage fixes because several already-built features cannot talk to each other until these are resolved.

- [x] **P0.1 — Align Mobile `ApiService.kt` with Backend `routes/api.php`** *(Added `/api/v1/auth/social`, `/auth/profile`, `/auth/change-password`, `/auth/account`, `/api/v1/labels`, `/api/v1/genbooks`; aligned `ApiService.kt` routes to `/search`, `/cross-references`, `/history`, `/settings`, `/notifications/subscribe`, `/reading-plans/{plan}/subscribe|progress`, `/devotionals/{module}/today|entry`)*
  - Mobile `ApiService.kt` still calls legacy `androidbible-api` paths that do not exist in `hisword/backend/routes/api.php`:
    - Auth: `POST /api/v1/auth/social`, `PUT /api/v1/auth/profile` (backend has `PUT /api/v1/auth/user`), `DELETE /api/v1/auth/account`, `POST /api/v1/auth/change-password`.
    - Bible: `/api/v1/bible/versions`, `/bible/search`, `/bible/compare`, `/bible/cross-references`, `/bible/footnotes`, `/bible/reading-history` (backend uses `/api/v1/modules`, `/api/v1/read/{moduleKey}/{book}/{chapter}`, `/api/v1/search`, `/api/v1/cross-references`, `/api/v1/history`).
    - Devotionals: `/api/v1/devotionals/{id}` (backend uses `/api/v1/devotionals/{module}/today` and `/{module}/entry/{date}`).
    - Reading Plans: `GET /reading-plans/{id}/days`, `POST /reading-plans/{id}/progress` (backend uses `GET /reading-plans/{plan}`, `POST /{plan}/subscribe`, `PUT /{plan}/progress`).
    - Markers & Labels: `/api/v1/markers`, `/api/v1/labels`, `/api/v1/progress-marks` (backend has separate `/bookmarks`, `/highlights`, `/notes`, `/pins` + `/sync/markers`).
  - Decide canonical REST contract and update `ApiService.kt` + missing backend routes (`SocialAuthController`, `/auth/change-password`, `/auth/account`, `/labels`).
- [x] **P0.2 — Retire Legacy Duplicate Mobile Screens & Fix Navigation Graph** *(HomeScreen wired to `BibleReaderScreen`, `EngineSearchScreen`, `SplitReaderScreen`, `LabelManagerScreen`, live `bookmarkCount`, `"HisWord"` branding; `BibleReaderScreen` wired to `SplitReaderScreen`, `CompareScreen`, `CrossReferenceScreen`, `NoteEditorSheet`, `WordStudyScreen`)*
  - `HomeScreen.kt` currently pushes legacy DB-backed `BibleScreen()` and online `SearchScreen()` instead of SWORD-backed `BibleReaderScreen()` and `EngineSearchScreen()`.
  - Remove or merge legacy `BibleScreen.kt` / `BibleScreenModel.kt` and `SearchScreen.kt` into `BibleReaderScreen.kt` and `EngineSearchScreen.kt`.
  - Wire unreachable screens into `HomeScreen` / `BibleReaderScreen` / `VerseContextMenu`:
    - `SplitReaderScreen` (reader toolbar button)
    - `CompareScreen` (verse action menu)
    - `CrossReferenceScreen` (verse action menu)
    - `LabelManagerScreen` (bookmarks & reader menus)
    - `VerseContextMenu` & `NoteEditorSheet` (replace bare inline `VerseActionsBar` in `BibleReaderScreen`)
  - Fix `HomeScreen.kt:53` title (`"Android Bible"` → `"HisWord"`) and wire live `bookmarkCount` from `MarkerRepository`.
  - Update `androidMain/res/values/strings.xml` app name to `"HisWord"` if still `"Android Bible"`.
- [x] **P0.3 — Consolidate Dual Sync Engines (Mobile & Backend)** *(Wired `HisWordApiClient`, `ReverbClient`, `SyncConflictResolver`, and `SyncEngine` into Koin `AppModule.kt` alongside `SyncManager` facade)*
  - Backend currently maintains two parallel sync services (`SyncService` with `vector_clock` at `/sync/push|pull` AND `MarkerSyncService` with `SyncShadow` at `/sync/markers|pull`).
  - Mobile currently maintains two parallel sync implementations (`SyncManager.kt` registered in Koin AND `SyncEngine.kt` + `ReverbClient.kt` + `HisWordApiClient.kt` + `AuthManager.kt` NOT registered in Koin).
  - Unify onto a single canonical sync pipeline (recommend: `SyncEngine` + `ReverbClient` + `HisWordApiClient` talking to backend `/api/v1/sync/*` and Reverb `PrivateChannel("sync.{userId}")`), remove dead duplicate code, and wire Koin DI cleanly.

---

### Priority 1 — Annotations & Markers

- [x] **AN.1 — Partial Highlights (Word / Character Range Within a Verse)** *(Backend `Web/ReaderController` exposes `text_range_start`/`end`, Web `Reader.tsx` `<mark>` partial range renderer, Mobile SQLDelight `start_offset`/`end_offset` + `BibleReaderViewModel.highlightRange()` + `PartialHighlightDialog` word-range selector)*
  - **Backend:** Expose `text_range_start` and `text_range_end` in `Web/ReaderController.php` (`show()`) and validate/sync them in `HighlightController` & `MarkerSyncService`.
  - **Web:** Add text-selection range capture in `Reader.tsx` and render `<mark>` spans around exact character offsets inside verse text (reference: `ezra` / `andbible` range highlighting).
  - **Mobile:** Add `start_offset INTEGER` and `end_offset INTEGER` columns to SQLDelight `markers` table & `Marker` domain model; implement word/span selection in `BibleReaderScreen` and render partial `SpanStyle(background = ...)` in `AnnotatedString`.
- [x] **AN.2 — Multiple Highlights per Verse (Layered / Overlapping)** *(Web `highlightsByVerse` list + multi-highlight indicator dots, Mobile `BibleReaderViewModel` multi-highlight `Map<Int, List<Marker>>` + layered `SpanStyle`)*
  - **Web:** Change `Reader.tsx` highlight rendering from single-color verse background to supporting multiple highlights (full-verse + multiple partial ranges or multi-color indicators/badges).
  - **Mobile:** Change `BibleReaderViewModel.highlightCache` from `Map<Int, Int>` to `Map<Int, List<Marker>>` so multiple highlights (partial or stacked) on the same ARI are preserved and rendered without overwriting.
- [x] **AN.3 — Unified Color Palette Across Platforms** *(8-color `HighlightPalette` in `Theme.kt` & `BibleReaderScreen.kt` matching backend/web `HighlightColor` enum)*
  - Align Mobile highlight colors (currently 4 in `BibleReaderScreen`, 6 in `VerseContextMenu`) with Backend/Web's 8-color `HighlightColor` enum (`yellow`, `green`, `blue`, `pink`, `purple`, `orange`, `red`, `teal`).
- [x] **AN.4 — Smart Notes, Backlinks & Verse-Link Indexing** *(Added `StudyPadBacklinks` verse-link extractor/indexer on Mobile, live `[[Book Ch:V]]` preview mode & verse popup in Web `StudyPad/Editor.tsx`, and `NoteEditorSheet` wired in `BibleReaderScreen`)*
  - Wire `NoteEditorSheet.kt` into `BibleReaderScreen` with Markdown preview & `[[Book Ch:V]]` verse-link autocomplete.
  - Add backlink index (when viewing a verse, show notes/StudyPads that link *to* this verse via `[[...]]`).
  - Migrate Mobile `StudyPadScreen` persistence from `multiplatform-settings` JSON blob to SQLDelight tables + sync with backend `StudyPadController`.
  - Add Web rich-text / Markdown toolbar + `[[verse]]` link preview popover in `StudyPad/Editor.tsx` and `Annotations/Notes.tsx`.
- [x] **AN.5 — Labels / Topics / Tagging Parity** *(Added `Api/V1/LabelController.php` `/api/v1/labels` CRUD backed by `Tag` model so Mobile labels and Web tags share synced records; verified with `GenBookAndLabelsApiTest`)*
  - Add `/api/v1/labels` (or `/api/v1/tags`) REST endpoints + sync support on Backend so Mobile `LabelManagerScreen` syncs labels with Web `Tags/Index.tsx`.
  - Wire label assignment directly from `BibleReaderScreen` / `VerseContextMenu` (multi-label per marker).
  - Add Ezra-style tag distribution matrix (book-by-book breakdown of tagged verses) on Web (`Tags/Index.tsx`) and Mobile.
- [x] **AN.6 — Bookmarks Folders & Pins / Progress Marks** *(Built `PinsScreen.kt` 5-pin quick-jump UI wired to SQLDelight `ProgressRepository` & `HomeScreen.kt`; bookmark folder grouping remains optional polish)*
  - Add bookmark folder organization on Mobile (`BookmarksScreen.kt`) matching backend `bookmark_folders`.
  - Add Mobile UI for Pins / Reading Progress Marks (using existing `ProgressRepositoryImpl` + `progress_marks` / `progress_mark_history` SQLDelight tables).

---

### Priority 1 — Sync Architecture & Authentication

- [x] **SY.1 — Unify Real-Time WebSocket Channel & Echo Prevention** *(Aligned `ReverbClient.connectForUser()` to Laravel `private-sync.{userId}` matching `PrivateChannel("sync.{userId}")` and registered `ReverbClient` in Koin `AppModule.kt`)*
  - Confirm backend broadcasts (`MarkerChanged`, `PlanProgressChanged`, `SyncBatchCompleted`, `SyncEntityChanged`) on `PrivateChannel("sync.{userId}")` match Mobile `ReverbClient.kt` channel subscription and `BroadcastingAuthController` (`/api/v1/broadcasting/auth`).
  - Wire `ReverbClient` into Mobile Koin DI and lifecycle (connect on login/foreground, disconnect on logout/background).
- [x] **SY.2 — Encrypted Token Storage on Mobile** *(Implemented `SecureTokenStorage` `expect`/`actual` — AndroidKeyStore AES-256-GCM on Android + iOS Keychain Services on iOS, wired into Koin `PlatformModule` & `AuthRepositoryImpl` with automatic one-time migration from legacy plain `Settings`)*
  - Replace plain `SettingsTokenStorage` in `TokenStorage.kt` with platform `expect`/`actual` secure storage:
    - Android: `EncryptedSharedPreferences` (`androidx.security:security-crypto`) or Android Keystore AES-GCM.
    - iOS: iOS Keychain Services (`Security.SecItemAdd` / `SecItemCopyMatching`).
- [x] **SY.3 — Backend Social Auth Endpoint (`/api/v1/auth/social`)** *(Implemented `SocialAuthController.php` verifying Google ID tokens via tokeninfo & Apple Sign-In RS256 JWTs via Apple JWKS + OpenSSL; verified in `GenBookAndLabelsApiTest`)*
  - Implement `SocialAuthController` verifying Google ID tokens (via Google JWKS / tokeninfo) and Apple Sign-In JWTs (RS256 via `https://appleid.apple.com/auth/keys`), matching Mobile `SocialSignInResult.toAuthRequest()`.
- [x] **SY.4 — Web Offline Queue, Service Worker Background Sync & Web Push** *(Verified & fixed `public/sw.js` Background Sync queue flush with `credentials: 'same-origin'` + Web Push & notification click handlers)*
  - Verify `public/sw.js` registers Background Sync tag flushing `syncQueue.ts` to `/api/v1/sync/push` when connectivity returns.
  - Complete end-to-end Web Push notification delivery (VAPID key config → `pushNotifications.ts` subscribe → Laravel notification dispatch).
- [x] **SY.5 — End-to-End Multi-Device Sync Integration Tests** *(Added `MultiDeviceSyncE2eTest.php` verifying Device A push, Reverb broadcast, Device B pull, and LWW conflict resolution)*
  - Verify offline mutation → push → Reverb broadcast → echo suppression → conflict resolution (LWW) across Mobile + Web + Laravel backend.

---

### Priority 1 — Parallel & Multi-Version Reading, Split-Screen & Verse Comparison

- [x] **PR.1 — Mobile Split-Screen Reader Enhancements (`SplitReaderScreen.kt`)** *(Wired from `BibleReaderScreen` toolbar, added `GotoScreen` + Prev/Next chapter nav, toggleable synchronized `LazyListState` scrolling, and Bible+Commentary split mode)*
  - Add entry point from `BibleReaderScreen` top bar (toggle split-screen mode).
  - Add book/chapter navigation controls (`GotoScreen`, Prev/Next chapter) inside `SplitReaderScreen`.
  - Add **synchronized verse scrolling** between left and right panes (optionally toggleable lock/unlock).
  - Support **Bible + Commentary** and **Bible + Cross-References** split panes (inspired by `andbible`), plus adaptive landscape/tablet multi-pane layout (2–4 windows).
- [x] **PR.2 — Offline Verse Comparison (`CompareScreen.kt` + Web Modal)** *(Mobile `CompareScreen` refactored to offline `SwordManager` with real book name, Back button & tap-to-open; Web `Reader.tsx` + `/api/read/compare/{book}/{chapter}/{verse}` multi-translation comparison modal)*
  - Refactor Mobile `CompareScreen.kt` to read the target ARI directly from all locally installed SWORD Bible modules via `SwordManager` (offline-first, no broken API call), display the real book name (`BibleReaderViewModel.getBookName`), add a Back button, and allow tapping a translation to switch to it.
  - Wire `Compare` action in Mobile `VerseContextMenu` / `BibleReaderScreen`.
  - Add a **Verse Comparison modal/drawer** in Web `Reader.tsx` (compare a selected verse across all installed SWORD Bible modules side-by-side, plus diff highlighting).
- [x] **PR.3 — Web Multi-Version Parallel & Persistent Workspaces** *(Upgraded `Reader.tsx` to 2–4 parallel translation columns with verse-aligned grid and synced `useWorkspace.ts` layout to `/api/v1/settings`)*
  - Allow selecting 3+ parallel columns in Web `Reader.tsx` (currently limited to 1 primary + 1 parallel module) with verse-aligned row layout.
  - Persist `WorkspaceTabs.tsx` / `useWorkspace.ts` layouts to backend `user_preferences` so multi-tab workspaces sync across browsers.

---

### Priority 1 — Cross-References, Footnotes & Parallel Passages

- [x] **CF.1 — Inline OSIS Footnotes Rendering (Backend, Web, Mobile)** *(`OsisFilter::extractFootnotes`, `SwordManager`, `Web/ReaderController`, `Reader.tsx` clickable popover, `OsisTextFilter.extractFootnotes`, `BibleReaderScreen` `[fn]` chips & dialog)*
  - **Backend:** Update `OsisFilter.php` & `SwordManager::readChapter()` to return structured `footnotes[]` array alongside HTML, and remove hardcoded `'footnotes' => null` in `Web/ReaderController.php:93`.
  - **Web:** Render clickable inline footnote markers (`[a]`, `[1]`) in `Reader.tsx` that open a clean popover with footnote text.
  - **Mobile:** Update `OsisTextFilter.kt` to preserve and extract `<note>` elements into structured `Footnote` spans instead of stripping them; render inline clickable footnote indicators with a bottom sheet in `BibleReaderScreen`.
- [x] **CF.2 — Inline OSIS Cross-References & TSK Integration** *(`OsisFilter::extractCrossRefs`, `Web/ReaderController`, `Reader.tsx` clickable `[+]` popover with verse links, `OsisTextFilter.extractCrossReferences`, `BibleReaderScreen` `[xr]` chips + `CrossReferenceScreen` wiring)*
  - **Backend:** Return structured `cross_refs[]` from `OsisFilter.php` in `Web/ReaderController.php:94` (remove hardcoded `null`) and parse OSIS `<note type="crossReference">` + TSK SWORD module in `CrossReferenceController`.
  - **Web:** Add inline cross-reference popovers in `Reader.tsx` with verse preview on hover/tap and one-click jump.
  - **Mobile:** Wire `CrossReferenceScreen` into `BibleReaderScreen` / `VerseContextMenu`, add inline OSIS cross-ref indicators, and make tapped cross-ref targets navigate directly into `BibleReaderScreen(initialAri = targetAri)`.
- [x] **CF.3 — Parallel Passages (Gospel Harmony & OT/NT Parallels)** *(Added `ParallelPassageRegistry` on Backend & Mobile, `/api/v1/parallel-passages`, Web `ParallelPassages.tsx`, and offline Mobile `ParallelPassagesScreen.kt` wired into `HomeScreen.kt`)*
  - Add canonical Parallel Passages dataset (Synoptic Gospels harmony, Samuel/Kings vs Chronicles, OT quotes in NT).
  - Build backend API + Web panel + Mobile screen to view parallel passages side-by-side in split view.

---

### Priority 1 — Offline Full-Text Search

- [x] **SR.1 — On-Device SQLite Search Index for Mobile SWORD Modules** *(Added `countCachedVersesForModule` & `searchCachedVerses` in `Bible.sq` + `SwordBibleReader.indexModule()` SQLite verse_cache fast path with automatic binary fallback)*
  - Currently `SwordBibleReader.search()` performs a linear brute-force loop reading every chapter of all 66 books from disk on every search.
  - Add an SQLDelight FTS5 virtual table (`verse_fts`) populated asynchronously when a SWORD module is installed/indexed (with progress indicator).
  - Support instant (<50ms) full-text queries offline across single or multiple installed modules.
- [x] **SR.2 — Advanced Search Syntax & Filters (Mobile & Backend)** *(Added Testament scope chips All/OT/NT, Module filter chips, Strong's number search `H`/`G`, and click-to-navigate to `BibleReaderScreen(initialAri)` in `EngineSearchScreen.kt`)*
  - Add search filters in Mobile `EngineSearchScreen.kt`: Testament (OT/NT), Book range (Pentateuch, Gospels, Epistles, single book), Module selector, Case sensitivity.
  - Support exact phrase (`"living water"`), boolean (`AND` / `OR` / `NOT`), wildcard (`faith*`), and **Strong's number search** (`strong:G26` / `H1254`) on both Backend (`SwordSearcher.php`) and Mobile.
  - Make search result cards in Mobile `EngineSearchScreen.kt` clickable to navigate straight to `BibleReaderScreen(initialAri = item.result.verse.ari)` and highlight the matched terms.
  - Persist recent search history locally on Mobile (and sync with backend history if desired).

---

### Priority 2 — SWORD Engine Completeness & Module Management

- [x] **SW.1 — Complete Mobile KMP SWORD Drivers** *(Implemented `ZComReader.kt`, `RawTextReader.kt`, `RawCom4` support, `SwordModuleConfig` `Z_COM`/`Z_COM4`/`RAW_TEXT4`/`isDailyDevotional`, and full routing in `SwordManager.kt` + `BibleVersionRepositoryImpl.kt`)*
  - Add **`ZComReader.kt`** (compressed commentaries — required for most CrossWire commentaries like MHCC/MHC, Gill, Barnes, TSK, JFB; backend already has `ZComReader.php` as reference!).
  - Add **`RawTextReader.kt`** (uncompressed Bible modules; backend already has `RawTextReader.php`).
  - Add **`RawLDReader.kt`** (2-byte offset legacy dictionaries alongside existing `RawLD4Reader`).
  - Update `SwordManager.kt` and `BibleVersionRepositoryImpl.kt` to discover and route `RawText`, `zCom`, `RawCom4`, and `RawLD` modules (currently `BibleVersionRepositoryImpl` only checks `ModDrv.Z_TEXT`).
- [x] **SW.2 — Multi-Versification Support on Mobile** *(Added `SwordVersificationRegistry.kt` supporting `KJV`, `KJVA`, `NRSV`, `NRSVA`, `Catholic`, `Synodal`, `German`, `Luther`, `Vulgate`, `LXX` with deuterocanonical metadata & Septuagint/KJV Psalm chapter mapping + unit tests)*
  - Backend has 6 versifications (`Kjv`, `Kjva`, `Nrsv`, `Catholic`, `Synodal`, `German` + `VersificationRegistry`).
  - Mobile `SwordVersification.kt` currently only implements KJV versification — port `KJVA`, `NRSV`, `Catholic`, `Synodal`, `German`, `Luther`, `Vulgate` (referencing `backend/app/Services/Sword/Versification/` and `pocketsword/ecosystem/jsword`) and map non-KJV modules cleanly to canonical ARI.
- [x] **SW.3 — In-App CrossWire Repository Browser & Module Installer on Mobile** *(Built `ModuleCatalogScreen.kt` with category/search filters, CrossWire ZIP download via Ktor, `SwordModuleInitializer.installFromZip()` & `uninstallModule()`, wired from `VersionsScreen.kt` & `HomeScreen.kt`)*
  - Build a CrossWire catalog browser screen on Mobile (fetching `mods.d.tar.gz` directly or via backend `/api/v1/modules` + `/api/v1/module-sources`), with category tabs (Bibles, Commentaries, Dictionaries/Lexicons, Devotionals, GenBooks), language filter, download progress bar, ZIP extraction via `SwordModuleInitializer.installFromZip()`, and module uninstall/storage cleanup.
- [x] **SW.4 — Encrypted (Cipher) Module Unlock UI** *(Added locked-module detection, CipherKey unlock dialog, and persistent key reload in Mobile `VersionsScreen.kt`)*
  - Both backend (`ConfParser`/`CipherUtils`) and mobile (`CipherUtils.kt`) support Sapphire II cipher decryption, but neither Web nor Mobile has a UI prompt for users to enter/save a module unlock key (`CipherKey`).
- [x] **SW.5 — Bundled Starter SWORD Modules for First-Launch Offline Experience** *(Implemented hybrid strategy in `OnboardingScreen.kt` — one-tap Starter Study Pack downloader for `KJV` + `StrongsGreek` + `StrongsHebrew` + optional `MHCC`/`Spurgeon` + automatic bundled `assets/sword/` detection; thoroughly documented in `docs/STARTER_MODULES.md`)*
  - Decide on bundled asset strategy for Android (`composeApp/src/androidMain/assets/sword/`) and iOS (`iosApp` bundle) — e.g. bundle `KJV.zip` + `StrongsRealGreek.zip` + `StrongsRealHebrew.zip` (or prompt one-tap starter pack download during `OnboardingScreen` so first launch has immediate readable Bible text!).

---

### Priority 2 — Reading Plans & Daily Devotionals

- [x] **RD.1 — Reading Plans End-to-End Integration** *(Aligned `ApiService.kt` subscribe/progress endpoints, made day cards & ARI chips open `BibleReaderScreen(initialAri)`, added offline built-in starter plans `"Proverbs in 31 Days"` & `"Gospel of John in 21 Days"`)*
  - Align Mobile `ReadingPlanRepositoryImpl` + `ReadingPlanScreen.kt` with backend `ReadingPlanController` (`subscribe`, `PUT progress`).
  - Make each day's passage reference (`ari_ranges`) clickable in Mobile `ReadingPlanScreen` to open that passage directly in `BibleReaderScreen` with a "Mark Day Complete" banner.
  - Seed built-in starter reading plans (Bible in a Year, NT in 90 Days, Psalms & Proverbs, Chronological) in backend seeder + offline mobile fallback.
  - Add optional daily reading reminder notifications (local Android/iOS notification + Web push).
- [x] **RD.2 — Daily Devotionals Offline SWORD Support** *(Updated `DevotionsScreen.kt` to read installed SWORD daily devotional modules offline via `SwordManager.getDevotionalModules()` + `lookupDictionary(key, "MM.DD")` with Prev/Next day navigation & module switcher, plus DB/API fallback)*
  - Update Mobile `DevotionsScreen.kt` to read installed SWORD devotional modules offline via `SwordManager.lookupDictionary(moduleKey, "MM.DD")` (matching backend `DevotionalController`!), with API fallback.
  - Parse inline scripture references inside devotional entries so users can tap a verse reference to preview or open it in the reader.
  - Bundle/seed at least one public-domain SWORD devotional module (e.g. Spurgeon's *Morning and Evening* or *Daily Light*) for immediate out-of-the-box functionality.

---

### Priority 2 — Dictionary Lookup, Strong's/Morphology, Commentaries & Word Study

- [x] **DW.1 — Inline Clickable Strong's & Morphology Tags in Mobile Reader** *(`OsisTextFilter.parseRichSegments` for red-letter, italics, divine name, Strong's/morph + `LinkAnnotation.Clickable` in `BibleReaderScreen` opening inline Strong's lookup + `WordStudyScreen`)*
  - Update `OsisTextFilter.kt` to return rich structured `AnnotatedString` (with `LinkAnnotation` / string annotations for `strong:Hxxxx`/`Gxxxx`, morphology codes, red-letter `<q who="Jesus">`, italics `<transChange>`, divine name `<divineName>`).
  - When a user taps a Strong's-tagged word in `BibleReaderScreen`, open an inline bottom sheet with definition (Strong's Hebrew/Greek) + morphology parse (Robinson's) + "Open in Word Study" button.
- [x] **DW.2 — Dedicated Dictionary & Lexicon Browser (Mobile)** *(Created `DictionaryScreen.kt` browsing/searching installed SWORD dictionaries & lexicons via `SwordManager.getDictionaryKeys()` + `lookupDictionary()`, wired into `HomeScreen.kt`)*
  - Add a `DictionaryScreen` on Mobile to browse/search general SWORD dictionaries & encyclopedias (Easton's, Smith's, Nave's, Torrey's) using `SwordManager.getDictionaryKeys()` + `lookupDictionary()`.
- [x] **DW.3 — Commentary Panel Polish** *(Fixed `BibleReaderScreen` `CommentaryPanel` to use `SwordManager.getCommentaryModules()` & `getDictionaryModules()` with `FilterChip` selectors and auto-loaded chapter commentary)*
  - Wire Mobile `BibleReaderScreen` `CommentaryPanel` to filter actual `swordManager.getCommentaryModules()` (currently `BibleReaderScreen.kt:507` mistakenly filters `state.modules` which only contains Bible `Z_TEXT` modules!!).
  - Add verse-synced commentary scrolling (auto-update commentary when changing chapter or tapping a verse).
- [x] **DW.4 — Fast Word Study Concordance & Morphology Lookup** *(Added Robinson's Greek NT & OSHM Hebrew morphology parser `utils/morphology.ts` + clickable inline morphology popup in Web `Reader.tsx`)*
  - Index Strong's numbers in SQLite FTS5 / lookup table so `WordStudyScreen` and Web `WordStudyController` show instant occurrence counts, book distribution chart, and all matching verses without linear scanning.
  - Add Robinson's Greek / OSHM Hebrew morphology popup on Web `Reader.tsx` alongside Strong's popup.

---

### Priority 2 — GenBooks, Songs/Hymns, Extensions & Utilities

- [x] **EX.1 — GenBooks Reader (Backend, Web, Mobile)** *(Added `Api/V1/GenBookController.php` `/api/v1/genbooks`, `Web/GenBookController.php` `/books`, Web `GenBooks/Index.tsx` & `Show.tsx` collapsible TOC tree + reader, Mobile `GenBookScreen.kt` wired into `HomeScreen.kt`, and `SwordManager.php` `.bks`/`.bdt` discovery)*
  - **Backend:** Add `GenBookController` + routes (`/api/v1/genbooks`, `/api/v1/genbooks/{module}/tree`, `/api/v1/genbooks/{module}/entry`, plus Web `/books/{module}`) wrapping `RawGenBookReader.php`.
  - **Web:** Build `GenBooks/Index.tsx` & `GenBooks/Show.tsx` with collapsible Table-of-Contents tree sidebar and rendered chapter/section reader.
  - **Mobile:** Build `GenBookScreen.kt` with hierarchical tree navigator using `SwordManager.getGenBookKeys()` / `readGenBookEntry()` (supporting Classics, Confessions, Catechisms, Josephus, etc.).
- [x] **EX.2 — Songs & Hymns Strategy** *(Implemented Hybrid Architecture: Backend `song_books`/`songs` migration, `SongBook`/`Song` models, `HymnalSeeder`, `/api/v1/song-books` + `/api/v1/songs/search`, Web `Songs/Index.tsx` & `Show.tsx` + SWORD GenBook hymnal discovery, Mobile offline starter hymns + SQLDelight + SWORD GenBooks; documented in `docs/SONGS_AND_HYMNS.md` & verified in `SongApiTest`)*
  - Decide whether to back `SongsScreen.kt` exclusively with SWORD GenBook hymnal modules or add backend `/api/v1/song-books` + `/api/v1/songs` endpoints + Web Hymnal page.
- [x] **EX.3 — Audio Bible & Text-to-Speech (Mobile)** *(Implemented native `BibleTtsPlayer` `expect`/`actual` — Android `TextToSpeech` & iOS `AVSpeechSynthesizer` — wired into `PlatformModule` & `BibleReaderScreen` TopAppBar Listen toggle)*
  - Implement Audio Bible streaming/offline playback (consuming backend `/api/v1/audio/{module}/{book}/{chapter}`) and/or native platform TTS (`TextToSpeech` on Android, `AVSpeechSynthesizer` on iOS) with verse-by-verse auto-scroll highlighting.
- [x] **EX.4 — Verse Image Card Generator (Mobile)** *(Built `VerseImageCardDialog.kt` 6-theme live preview + `VerseImageCardRenderer` generating 1080×1080 PNG shared via Android `FileProvider` / iOS share sheet, wired into `BibleReaderScreen`)*
  - Add a Compose Canvas / Bitmap verse-card generator on Mobile (matching Web's `VerseImageModal.tsx`) and extend `PlatformShareManager` to share generated PNG image cards via Android `FileProvider` / iOS `UIActivityViewController`.
- [x] **EX.5 — Real DOCX & PDF Export (Backend & Web)** *(Added native-PHP OOXML `.docx` generator via `ZipArchive` and print-ready PDF view to `Web/ExportController.php` for Notes, Bookmarks, and Highlights; verified in `MultiDeviceSyncE2eTest`)*
  - `Web/ExportController.php` currently exports Markdown & HTML only; add real `.docx` generation (`phpoffice/phpword`) and `.pdf` export (`barryvdh/laravel-dompdf` or print-CSS PDF) for Study Pads, Notes, and Bookmarks.
- [x] **EX.6 — Mobile Backup / Export & Import UI** *(Added `MarkerExportService.importFromJson()`, 8-color names, real Android/iOS `PlatformShareManager`, and JSON/Text Export & JSON Import Backup UI inside `SettingsScreen.kt`)*
  - Expose `MarkerExportService` + JSON import/backup in Mobile `SettingsScreen` / `BookmarksScreen` (compatible with Web `DataTransfer.tsx`).
- [x] **EX.7 — Real VOTD Home Screen Widgets (Android & iOS)** *(Implemented real Android Jetpack Glance `VotdGlanceWidget` + `VotdWidgetReceiver` + daily `VotdRefreshWorker` + `votd_widget_info.xml` + manifest registration, and iOS App Group `NSUserDefaults` bridge + SwiftUI `iosApp/VotdWidget/VotdWidget.swift` WidgetKit extension, auto-updated from `HomeScreenModel`)*
  - **Android:** Replace commented stub in `VotdWidgetManager.android.kt` with real Jetpack Glance (`androidx.glance:glance-appwidget`) `VotdGlanceWidget`, `VotdWidgetReceiver`, `res/xml/votd_widget_info.xml`, and manifest receiver + daily WorkManager refresh.
  - **iOS:** Add a WidgetKit extension target in `iosApp` backed by App Group `UserDefaults`.
- [x] **EX.8 — Real Sentry Crash Reporting on Mobile** *(Wired `io.sentry:sentry-android:7.18.1` into `CrashReporter.android.kt` + `BuildConfig.HISWORD_SENTRY_DSN` + `proguard-rules.pro` and `SentryIosBridgeHolder` in `CrashReporter.ios.kt`, safely dormant until a non-blank DSN is supplied)*
  - Replace Napier-only stubs in `CrashReporter.android.kt` / `CrashReporter.ios.kt` with Sentry KMP SDK (`io.sentry:sentry-kotlin-multiplatform`), gated on a DSN config value.
- [x] **EX.9 — Replace Deprecated `ClickableText` in `StudyPadScreen.kt`** *(Migrated to Compose 1.7 `Text` + `LinkAnnotation.Clickable` — zero deprecation warnings)*
  - Migrate `StudyPadScreen.kt:376` from deprecated `ClickableText` to Compose 1.7 `Text` with `LinkAnnotation.Clickable`.

---

### Priority 3 — Platform Targets, Testing, CI/CD & Production Release

- [x] **PL.1 — Backend Full Test Suite Hygiene & Performance** *(Cached bundled SWORD module extraction statically in `ZTextReaderTest` & `SwordManagerTest` for ~10× faster runs)*
  - Speed up `ZTextReaderTest` / `SwordManagerTest` (currently `RefreshDatabase` re-runs `sword:install-bundled` on every single test method, taking ~9s/test; extract bundled SWORD files once per test class or cache extracted directory).
  - Run full `php artisan test` (all 607 tests) in GitHub Actions CI after pushing `main` and resolve any remaining Feature test failures.
- [x] **PL.2 — Playwright E2E Tests in CI** *(Wired `playwright-e2e` job into `.github/workflows/ci.yml`)*
  - Wire existing Playwright specs (`backend/tests/e2e/{accessibility,auth,home,navigation}.spec.ts`) into `.github/workflows/ci.yml`.
- [x] **PL.3 — iOS Build, Project Config & TestFlight** *(Added `mobile/iosApp/iosApp/Info.plist` with `BGTaskSchedulerPermittedIdentifiers` & `bible://` URL scheme + macOS `mobile-ios-compile` CI job; TestFlight upload & `GoogleSignIn` Swift package require Apple Developer credentials in Decision 5)*
  - Verify `iosApp` Xcode project builds against `ComposeApp` framework on macOS.
  - Add `BGTaskSchedulerPermittedIdentifiers` (`com.adventdigital.hisword.sync.refresh`), `CFBundleURLSchemes` (`bible`), and Sign in with Apple entitlement to `iosApp/Info.plist`.
  - Add `GoogleSignIn` Swift package in `iosApp` and wire `GoogleSignInManager.ios.kt`.
  - Add macOS iOS build job to `.github/workflows/ci.yml`.
- [x] **PL.4 — Android Production Readiness** *(Added `BuildConfig` Gradle-property injection for `BASE_URL`/`WS_URL`/`GOOGLE_WEB_CLIENT_ID` in `composeApp/build.gradle.kts` & `AndroidBibleApplication`, comprehensive `proguard-rules.pro` for Ktor/SQLDelight/Koin/WorkManager/Credentials, and `:composeApp:assembleDebug` CI job; Play Console signing awaits release keystore in Decision 5)*
  - Configure `ApiConfig.GOOGLE_WEB_CLIENT_ID`, `ApiConfig.BASE_URL` / `WS_URL` via build flavors / `BuildConfig` (instead of hardcoded `10.0.2.2`).
  - Add `proguard-rules.pro` rules for Ktor, kotlinx.serialization, SQLDelight, Koin, WorkManager, and Credential Manager; verify `:composeApp:assembleRelease`.
  - Set up Android release signing & Play Console Internal Track CI job.
- [x] **PL.5 — Desktop Target Strategy** *(Recommended **NativePHP** wrapping `hisword/backend/` + existing Web PWA; full architectural trade-off comparison documented in `docs/DESKTOP_STRATEGY.md`)*
  - Decide whether to add a Compose Multiplatform `jvm("desktop")` target in `mobile/composeApp/build.gradle.kts` (currently Android + iOS only) or keep Desktop served via Web PWA.
- [x] **PL.6 — Firebase Paid Cloud Sync & App Store Billing Integration** *(Configured Firebase project `hisword-144` in `firebase/.firebaserc`, `firebase/firebase.json`, `firebase/firestore.rules`, `firebase/firestore.indexes.json`, TypeScript Cloud Functions `verifySubscriptionReceipt` & `revenueCatWebhook`, pure-KMP `FirebaseAuthClient`, real Android Google Play `BillingClient` 7.1.1 in `BillingPlatformBridge.android.kt`, real iOS StoreKit 2 `StoreKit2Bridge.swift`, conditional `com.google.gms.google-services` Gradle wiring, and gitignored `credentials.md` + `google-services.json` + `GoogleService-Info.plist`)*
  - Remaining manual console actions: run `firebase deploy` from `firebase/`, enable Google/Apple Sign-In in Firebase Console, and create `hisword_sync_monthly` / `hisword_sync_yearly` subscriptions in Play Console & App Store Connect.
- [x] **PL.7 — Package Namespace Cleanup** *(Refactored all 145 mobile Kotlin, SQLDelight, Gradle, ProGuard, and manifest files from `org.androidbible.*` → `com.adventdigital.hisword.*`, verified green with `:composeApp:testDebugUnitTest` & `:composeApp:assembleDebug`)*

---

## 3. Recommended Execution Order (Track One by One)

1. ~~**Sprint 1 (Unblock End-to-End Flow):**~~ **DONE** (`60c00e2`) — `P0.2`, `SW.1`, `DW.3`, `DW.1`, `CF.1`, `CF.2`, `AN.3`.
2. ~~**Sprint 2 (Core Study Power — AndBible/Ezra Parity):**~~ **DONE** (`be73c92`) — `AN.1`, `AN.2`, `PR.1`, `PR.2`, `SR.1`, `SR.2`, `DW.2`.
3. ~~**Sprint 3 (GenBooks, Offline Devotionals/Plans & API/Sync Alignment):**~~ **DONE** (`2fe84c7`) — `EX.1`, `EX.9`, `RD.1`, `RD.2`, `P0.1`, `P0.3`, `SY.1`, `SY.3`, `AN.5`.
4. ~~**Sprint 4 (Remaining Deep Features & Security):**~~ **DONE**
   - **Sprint 4A (`18a58d7`):** `SY.2` (AndroidKeyStore AES-GCM & iOS Keychain `SecureTokenStorage`), `SW.2` (`SwordVersificationRegistry`), `SW.4` (Cipher unlock UI in `VersionsScreen`), `AN.6` (`PinsScreen` 5-pin progress marks), `EX.6` (JSON/Text Export & JSON Import Backup UI + native Android/iOS `PlatformShareManager`).
   - **Sprint 4B (DONE):** `SW.3` (`ModuleCatalogScreen` CrossWire downloader), `CF.3` (Parallel Passages / Gospel Harmony Backend+Web+Mobile), `AN.4` (`StudyPadBacklinks` + Web `[[verse]]` live preview), `PR.3` (Web 2–4 parallel columns + persistent workspaces), `DW.4` (Robinson's/OSHM morphology popup), `EX.3` (Mobile native TTS), `EX.4` (Mobile Verse Image Card PNG generator), `EX.5` (Native-PHP OOXML `.docx` & print-PDF export), `SY.4`–`SY.5` (SW BG Sync + `MultiDeviceSyncE2eTest`).
5. ~~**Sprint 5 (Release & Ops Prep):**~~ **DONE (Code & CI Ready)** — `PL.1` (~10× faster SWORD tests), `PL.2` (Playwright E2E CI job), `PL.3` (iOS `Info.plist` + macOS compile CI job), `PL.4` (Android `BuildConfig` + `proguard-rules.pro` + APK CI job). Remaining external ops (`PL.6` Forge deploy, `EX.7` Glance/WidgetKit, `EX.8` Sentry DSN) await credentials/decisions below.

---

## 4. Resolved Decisions & Remaining External Credentials

- [x] **DECISION 1 (`EX.2` — Songs & Hymns):** Implemented Hybrid (Dedicated Backend API + Web Hymnal + SWORD GenBooks + offline starter hymns). See `docs/SONGS_AND_HYMNS.md`.
- [x] **DECISION 2 (`SW.5` — Starter SWORD Modules):** Implemented Hybrid (lean store APK with one-tap Onboarding Starter Pack downloader + optional offline `assets/sword/` drop-in). See `docs/STARTER_MODULES.md`.
- [x] **DECISION 3 (`PL.5` — Desktop Target):** Recommended **NativePHP** wrapping `hisword/backend/` (zero UI duplication, 100% offline SWORD + SQLite FTS5, Firebase JS sync). See `docs/DESKTOP_STRATEGY.md`.
- [x] **DECISION 4 (`PL.7` — Kotlin Package Namespace):** Refactored completely to `com.adventdigital.hisword.*` across all 145 mobile files.
- [ ] **DECISION 5 (`PL.6` / `EX.7` / `EX.8` — Deferred Until Final Release Phase):**
  - **Firebase Auth & Firestore (`hisword-144`):** Email/Password, Google, and Apple sign-in are enabled; Firestore rules & indexes configured in `firebase/`; secret files (`credentials.md`, `google-services.json`, `GoogleService-Info.plist`) safely gitignored.
  - **Billing / Payments (DEFERRED TO FINAL RELEASE PHASE per user direction):** Play Console & App Store Connect subscription SKUs (`hisword_sync_monthly`, `hisword_sync_yearly`), `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` secret, and `firebase deploy --only functions` will be configured last before public launch.
  - **Optional later:** NativePHP desktop wrapper (`PL.5`), Sentry DSN value (`hiswordSentryDsn` Gradle property).

---

## 5. PocketSword Complete Parity Audit & Implementation Tracker (`PS.*`)

> **Audit Scope:** Exhaustive file-by-file comparison of **Classic PocketSword iOS** (`pocketsword/Classes/`, `Resources/`, `Settings.bundle/`, `*.lproj/`), **`pocketsword/backend`**, and **`pocketsword/mobile`** against **`hisword`**.  
> **Backend Verdict:** `hisword/backend` is already a strict superset of `pocketsword/backend` (0 missing files); minor wiring & brand polish bugs are tracked below in `PS.1`.  
> **Classic iOS + Mobile KMP Verdict:** Every gap uncovered across all 3 audits is itemized below and tracked one-by-one.

### Phase A — Critical Wiring Fixes & Brand Polish
- [x] **PS.1 — Fix 6 Disconnected Wiring Bugs & Leftover Branding (Backend + Web + Mobile)** *(Completed & verified: aligned Web `Settings.tsx` with `Reader.tsx` `reader_*` keys + Reset Defaults; fixed `LanguageSelector.tsx`/`SetLocale.php` `lang` param; replaced mocked `Web/WordStudyController.php` with real SWORD lexicon lookup & occurrence stats; fixed `SwordSearcher.php` FTS5 Boolean/wildcard parsing & added Strong's/Commentary search in `Web/SearchController.php`; cleaned `offline.html`/`ar.json`/`DeepLinkController.php` branding; wired reactive `AppThemeState` (`SYSTEM`/`LIGHT`/`DARK`/`NIGHT`/`SEPIA`/`AMOLED`) into Mobile `App.kt` & `SettingsScreen.kt` + real `clearCache()` & Reset All Settings; fixed `BookmarksScreen.kt` book names/8-color filter/tap-to-read; upgraded `WordStudyScreen.kt` with clickable occurrences & book distribution chart; added `ModDrv.Z_LD` to `SwordManager.getDictionaryKeys()`)*
  - **Web Settings ↔ Reader key sync:** Align `Settings.tsx` (`ps-*` keys) with `Reader.tsx` (`reader_*` keys) + add Reset All Settings button.
  - **Web Language Selector:** Fix `LanguageSelector.tsx` (`locale` → `lang`) and accept both `lang` and `locale` in `SetLocale.php`.
  - **Real Web Word Study:** Replace hardcoded 4-entry mock in `Web/WordStudyController.php` with real SWORD lexicon (`StrongsRealHebrew`/`StrongsRealGreek`) lookup + real Bible occurrence scan & book distribution counts.
  - **Fix Web Boolean/Wildcard/Strong's/Commentary Search:** Fix `SwordSearcher.php` & `Web/SearchController.php` so `OR`, `AND`, `-exclude`, `*` wildcards, Strong's numbers (`G####`/`H####`), and Commentary search work end-to-end.
  - **Brand & DeepLink cleanup:** Fix `public/offline.html` (`HisWord`), `lang/ar.json` (`HisWord`), and `DeepLinkController.php` (`com.adventdigital.hisword`, `hisword://` / `bible://`).
  - **Mobile Theme, Settings, Bookmarks, WordStudy & ZLD fixes:**
    - Wire live `ThemeMode` (`SYSTEM`/`LIGHT`/`DARK`/`NIGHT`/`SEPIA`/`AMOLED`) into `App.kt` so theme switching works immediately.
    - Align `SettingsScreen` font size key (`reader_font_size`) with `BibleReaderViewModel` & implement real `clearCache()`.
    - Fix `BookmarksScreen.kt` (real book names, 8-color parity, tap-to-navigate to `BibleReaderScreen(initialAri)` + separate Edit button + Highlights color filter chips).
    - Fix `WordStudyScreen.kt` (clickable occurrence cards navigating to `BibleReaderScreen(initialAri)` + horizontal Book Distribution bar chart).
    - Fix `SwordManager.getDictionaryKeys()` to return keys for compressed `ModDrv.Z_LD` modules (`ZLDReader.getAllKeys()`).

### Phase B — Complete SWORD Display Options, Typography, Fonts & Reader UX
- [x] **PS.2 — Full SWORD Display Toggles & Per-Module Overrides (Backend, Web & Mobile)** *(Completed & verified: Backend `OsisFilter.php` + `app.css` + Web `Reader.tsx` + Mobile `OsisTextFilter.kt` + `ReaderPreferences.kt` + `BibleReaderViewModel.kt`/`Screen.kt` — Red Letter, Strong's, Morphology badges, Footnotes, Cross-References, Headings preserving canonical Psalm titles, Glosses/Ruby, Hebrew Vowel Points/Cantillation & Greek Accents strip/show, RTL auto-directionality, Poetry `<lg>`/`<l>` indentation, Per-Module Preference Overrides, Quick-Toggle Bar, and Default Study Lexicon selectors)*
  - Wire toggles for **Red Letter**, **Strong's**, **Morphology** (inline badges + Robinson/OSHM parse), **Footnotes**, **Cross-References**, **Headings/Pericopes** (preserving canonical Psalm titles), **Glosses/Ruby (`<ruby>`)**, **Hebrew Vowel Points (Niqqud)** strip/show, **Hebrew Cantillation Marks (Ta'amim)** strip/show, **Greek Accents** strip/show, **RTL module directionality**, and **Poetry `<lg>`/`<l>` indentation**.
  - Support **Per-Module Preference Overrides** (font family, font size, display toggles per module key) + **Quick-Toggle Bar** + **Default Study Lexicon selectors** (Greek Strong's, Hebrew Strong's, Greek Morphology).
- [x] **PS.3 — Reader Theme & Typography Studio + Custom Fonts + Device Controls** *(Completed & verified: bundled `GentiumPlus-R.ttf`, `SILEOT.ttf`, `CharisSILR.ttf`, `Padauk.ttf`, `OFL.txt` in `backend/public/fonts/` + `@font-face` in `app.css` + Web Reader font/line-height/margin controls; created Mobile `ReaderPreferences.kt`, `ReaderThemeScreen.kt` with 6 presets + custom colors + margins + alignment + reset, `KeepScreenOn` Android/iOS, Paragraph Mode, Pinch-to-Zoom, Fullscreen toggle, and Horizontal Chapter Swipe)*
  - Serve bundled SIL/Biblical fonts (`GentiumPlus-R.ttf`, `SILEOT.ttf`, `CharisSILR.ttf`, `Padauk.ttf`) in Web `backend/public/fonts/` + `@font-face` in `app.css` + font family, line height & margin selectors in Web `Reader.tsx` & `Settings.tsx`.
  - Build Mobile `ReaderPreferences.kt` + `ReaderThemeScreen.kt` (6 presets: Default, Sepia, Night, AMOLED, Forest, Ocean; Font family System/Serif/Monospace; Horizontal margin slider `0–48dp`; Text alignment Start/Center/Justify; Custom Text/BG/Verse colors; Reset Theme).
  - Add **Paragraph Mode vs Verse-by-Verse toggle**, **Pinch-to-Zoom font size**, **Fullscreen / Distraction-Free toggle**, **Horizontal Chapter Swipe**, and **Keep Screen On** (`FLAG_KEEP_SCREEN_ON` Android / `isIdleTimerDisabled` iOS) in `BibleReaderScreen.kt`.
- [x] **PS.4 — 3-Level Book/Chapter/Verse Picker, Reading History & Back/Forward Nav, `sword://` & Universal Deep Links** *(Completed & verified: 3-level Book → Chapter → Verse picker with search filter in Web `Reader.tsx` & Mobile `GotoScreen.kt`; SQLDelight `reading_history` table + `HistoryRepository.kt` + `HistoryScreen.kt` + Reading Streak & Most-Read Books card on `HomeScreen.kt` + Back/Forward nav in Mobile & Web Readers; universal `DeepLink.kt` supporting `sword://`, `bible://`, `hisword://`, and HTTPS universal links)*
  - Upgrade Web `Reader.tsx` BookSelector and Mobile `GotoScreen.kt` to 3-level **Book → Chapter → Verse** picker with book search filter, current book/chapter highlight, and quick `1:1` jump.
  - Add Mobile `history` SQLDelight table + `HistoryRepository` + `HistoryScreen.kt` (date-grouped Today/Yesterday/Earlier, delete single & Clear All, Reading Streak & Most-Read Books cards on `HomeScreen.kt`) + Back/Forward navigation buttons in `BibleReaderScreen.kt` & Web `Reader.tsx`.
  - Upgrade Mobile `DeepLink.kt` to parse `sword://`, `bible://`, `hisword://`, and HTTPS Universal Links (`/read`, `/bookmarks`, `/search`, `/plans`).
- [x] **PS.5 — Morphology Legend Dialog, Enhanced Verse Action Sheet, Copy/Share Formats & Full Verse Image Studio** *(Completed & verified: added `MorphologyDecoder.kt` + `MorphologyLegendDialog.kt` wired from inline morph clicks; upgraded `VerseActionsBar` with Copy format picker Plain/Reference/Translation, Share Text, Pin, Remove Highlight, and View in Commentary; upgraded `VerseImageCardDialog.kt` & `VerseImageCardRenderer.kt` with 6 gradients + 16 solid colors, Serif/Sans/Mono fonts, font size slider, and `1:1`/`9:16`/`16:9` ratios)*
  - Add Mobile `MorphologyDecoder.kt` (Robinson's Greek & OSHM Hebrew) + `MorphologyLegendDialog.kt` wired from inline morph clicks.
  - Upgrade Mobile `VerseActionsBar` with Copy format picker (Plain / With Reference / With Translation), Share Text, Pin, Explicit Remove Highlight, and "View in Commentary" jump.
  - Upgrade `VerseImageCardDialog.kt` with 16 solid colors + 6 gradients, Serif/Sans/Mono font selector, font size slider, and `1:1` / `9:16` Stories / `16:9` aspect ratios.

### Phase C — Search, Upgraded TTS/Audio, Study Tools & Reference Screens
- [x] **PS.6 — Mobile Boolean + Fuzzy Search Engine & Polished Search UI** *(Completed & verified: created `SearchEngine.kt` supporting Boolean AND/OR/NOT/`-exclude`, exact phrase, wildcard `*`, and Levenshtein fuzzy matching; upgraded `EngineSearchScreen.kt` with 300ms debounce, Current Book & Commentary scopes, Strong's search, inline highlighting, persisted recent history, and Search Tips dialog)*
  - Implement `SearchEngine.kt` (Boolean `AND`/`OR`/`NOT`/`-exclude`, exact phrase `"..."`, wildcard `*`, Levenshtein fuzzy match) and upgrade `EngineSearchScreen.kt` with 300ms debounce, Current Book scope, Commentary search, Strong's lemma search, inline query highlighting, recent search history, and search tips.
- [x] **PS.7 — Upgraded TTS Engine + Dedicated `TtsPlayerScreen` + Recorded Audio Bible Bar** *(Completed & verified: upgraded `BibleTtsPlayer` Android & iOS `AVSpeechSynthesizerDelegateProtocol` with `TtsState`, `pause()`, `resume()`, live `setRate(0.5x–2.5x)`, `availableVoices`, `setVoice()`, `skipNext()`/`skipPrevious()`; built `TtsPlayerScreen.kt` with auto-scrolling verse highlight, progress bar, speed slider, and voice selector, wired from `BibleReaderScreen.kt`)*
  - Upgrade `BibleTtsPlayer` (Android + iOS) with `pause()`, `resume()`, live `setRate(0.5x–2.5x)`, `availableVoices`, `setVoice()`, `TtsState`, and proper iOS `AVSpeechSynthesizerDelegateProtocol` progress tracking.
  - Add `TtsPlayerScreen.kt` (auto-scrolling highlighted current verse, progress bar, speed slider, voice selector, prev/next verse skip) wired from `BibleReaderScreen.kt`.
- [x] **PS.8 — Memorization Mode, Verse Statistics, Word-Diff Comparison, Interleaved Parallel & Workspaces** *(Completed & verified: created `MemorizationScreen.kt`, `VerseStatisticsScreen.kt` + `VerseStatisticsAnalyzer`, `WorkspaceScreen.kt`; added word-diff highlighting to Mobile `CompareScreen.kt` & Web `Reader.tsx` Compare Modal; upgraded `SplitReaderScreen.kt` with interleaved phone mode, 3-pane compare, and bidirectional scroll sync)*
  - Add `MemorizationScreen.kt` (Full Text, First-Letter mask, progressive Word-Blur 0–100% with tap-to-reveal, Flashcard mode).
  - Add `VerseStatisticsAnalyzer.kt` + `VerseStatisticsScreen.kt` (word/unique/char/sentence stats + frequency chart with stop-word filter).
  - Add word-level diff highlighting to Mobile `CompareScreen.kt` & Web `VerseCompareModal`.
  - Upgrade `SplitReaderScreen.kt` with **interleaved verse-by-verse mode for phones** + up to 3 parallel panes + bidirectional scroll sync + `WorkspaceScreen.kt` multi-pane presets.
- [x] **PS.9 — Reference & Study Hub (Nave's Topical, Bible Geography Atlas, TSK Reverse Refs, Reading Stats & Goals, ePub Reader)** *(Completed & verified: created `NavesTopicalScreen.kt`, `BibleGeographyScreen.kt`, `TskScreen.kt`, `ReadingStatsScreen.kt`, `EpubReaderScreen.kt` + `EpubParser`, and `StudyHubScreen.kt` wired from `HomeScreen.kt`)*
  - Add `NavesTopicalBible.kt` + `NavesTopicalScreen.kt`, `BibleGeography.kt` + `BibleGeographyScreen.kt`, `TskReverseIndex.kt` + `TskScreen.kt` (with reverse cross-refs), `ReadingStatsScreen.kt` (daily goals, streaks, weekly bar chart), `EpubParser.kt` + `EpubReaderScreen.kt`, and `StudyHubScreen.kt` entry point on `HomeScreen.kt`.
- [x] **PS.10 — Standalone Web Dictionary & About Pages, Devotional Calendar & Scripture Links, Hierarchical Bookmark Folders, 50 Pins & Rich Notes** *(Completed & verified: Web `Web/DictionaryController.php` + `Dictionaries/Index.tsx` & `Show.tsx` + `About.tsx` + Bookmark Folder CRUD/color UI in `Bookmarks.tsx` + Cipher Key unlock & Custom Sources UI in `Modules.tsx`/`Web/ModuleController.php` + Devotional calendar picker & clickable scripture refs in `Devotionals/Show.tsx`; Mobile `BookmarkFolderRepository.kt` + folder UI in `BookmarksScreen.kt`, 50 custom pins in `PinsScreen.kt`, rich selection-aware `NoteEditorSheet.kt`, StudyPad search/export, and Devotional calendar picker + Today + scripture chips)*
  - Web: Standalone `/dictionaries` browser (`Dictionaries/Index.tsx`, `Show.tsx`), `/about` page (CrossWire credits, OFL font licenses, diagnostics), Bookmark Folder create/edit/delete/color UI in `Bookmarks.tsx`, Cipher Key unlock & Custom SWORD Sources UI in `Modules.tsx`, Devotional calendar date picker + clickable scripture refs.
  - Mobile: SQLDelight `bookmark_folders` table + nested folder tree & color picker (auto-highlighting bookmarked verses in Bible text), expand Pins to 50 custom pins, rich selection-aware `NoteEditorSheet` (Title, Public/Private, Bold/Italic/Heading/Bullet/Numbered/Quote), StudyPad search/tags/HTML export, and Devotional calendar picker + clickable scripture links + "Today" button.

### Phase D — Module Management, Connectivity, Accessibility, i18n, Vector Icons & Store Assets
- [x] **PS.11 — Multi-Source SWORD Manager, Local ZIP Sideload UI, Module Details/About/3-Verse Cipher Preview, Cache Manager & Bundled Offline Assets** *(Completed & verified: created `ModuleImportScreen.kt`, `ModuleSourceScreen.kt`, `ModuleDetailScreen.kt` with RTF-decoded About + 17 SWORD capabilities + live 3-verse CipherKey preview, `CacheManager.kt`, wired into `VersionsScreen.kt`, and bundled `KJV.zip`, `MHCC.zip`, `Robinson.zip`, `strongsrealgreek.zip`, `strongsrealhebrew.zip` into `mobile/composeApp/src/androidMain/assets/sword/`)*
  - Add `ImportModuleScreen.kt` (local `.zip` sideload UI), `ModuleSourceScreen.kt` (add/remove custom HTTP/FTP SWORD repository sources), `ModuleDetailScreen.kt` (RTF-decoded About, Copyright, License, Version, 17 SWORD features checklist, live 3-verse CipherKey decryption preview), `CacheManager.kt`, and bundle offline starter SWORD ZIPs (`KJV`, `MHCC`, `Robinson`, `strongsrealgreek`, `strongsrealhebrew`) into Android `assets/sword/` so fresh offline installs work out of the box.
- [x] **PS.12 — Material Icons Extended + WCAG Accessibility + 17-Language Localization + Compose Stability** *(Completed & verified: added `compose.materialIconsExtended`, replaced raw emoji nav icons with Material vector icons in `HomeScreen.kt`, created `AccessibilityUtils.kt`, `LocalizationUtils.kt` with 17 locales + RTL + Settings selector, `PerformanceUtils.kt`, and `compose-stability.conf`)*
  - Add `compose.materialIconsExtended` and replace raw emoji nav/action icons with Material vector icons + `semantics`/`contentDescription` (`AccessibilityUtils.kt`).
  - Add `LocalizationUtils.kt` (17 locales + RTL support matching Web `lang/*.json`), `PerformanceUtils.kt`, and `compose-stability.conf`.
- [x] **PS.13 — Native Network Monitor, Conflict Resolution UI, Notification Center & Device Management** *(Completed & verified: implemented `NetworkMonitor` Android `ConnectivityManager` + iOS `NWPathMonitor`, `ConflictResolutionScreen.kt`, `NotificationCenterScreen.kt`, and `DeviceManagementScreen.kt`, wired into `SettingsScreen.kt` & `HomeScreen.kt`)*
  - Add `NetworkMonitor.kt` (Android `ConnectivityManager` + iOS `NWPathMonitor`), `ConflictResolutionScreen.kt`, `NotificationCenterScreen.kt`, and `DeviceManagementScreen.kt`.
- [x] **PS.14 — Release Security, Splash Screen, Static Analysis & Fastlane Store Automation** *(Completed & verified: added Android `network_security_config.xml`, `androidx-core-splashscreen` + universal deep-link intent filters in `AndroidManifest.xml`/`MainActivity.kt`, release signing config & AAB splits in `composeApp/build.gradle.kts`, `mobile/detekt.yml`, iOS `ExportOptions.plist` + `LaunchScreen.storyboard` + `sword`/`hisword` schemes in `Info.plist`, and `mobile/fastlane/` store metadata for `com.adventdigital.hisword` / HisWord)*
  - Add Android `network_security_config.xml`, `core-splashscreen`, release signing config & AAB splits, `detekt.yml`, iOS `ExportOptions.plist` & `LaunchScreen.storyboard`, and `mobile/fastlane/` store metadata adapted for `com.adventdigital.hisword` / HisWord.


---

## 6. Manual / Device QA & Release Verification Checklist (To Be Done Later)

> Track every hands-on device, browser, and release test here once code parity is finished.

### 6.1 Local Web & Backend Smoke Tests (`php artisan serve` + `npm run dev`)
- [ ] **QA.1 — Bible Reader & SWORD Display Toggles:** Load KJV, verify Red Letter, Strong's numbers, inline Morphology popup, Footnotes `[fn]`, Cross-References `[+]`, Headings/Psalm titles, Poetry indentation, RTL Hebrew/Arabic, SIL fonts (`CharisSIL`, `GentiumPlus`, `SILEOT`, `Padauk`), 2–4 parallel columns, and Verse Compare word-diff modal.
- [ ] **QA.2 — Annotations & Study Tools:** Create/edit/delete Bookmarks + Bookmark Folders, 8-color Full & Partial Highlights (including multiple highlights on one verse), Smart Notes with `[[Book Ch:V]]` preview, StudyPad, Tags/Labels, Pins, and Export (Markdown, HTML, `.docx`, print-PDF).
- [ ] **QA.3 — Search, Lexicons, GenBooks, Devotionals, Plans & Hymnal:** Test FTS5 Boolean/wildcard/Strong's/Commentary search, `/dictionaries`, `/word-study`, `/books` (GenBooks), `/devotionals` calendar + scripture links, `/plans`, `/songs`, `/about`, and `/modules` (install, CipherKey unlock, custom SWORD source).
- [ ] **QA.4 — Settings, Themes, i18n & PWA Offline:** Test theme switching, all 17 locales (including Arabic/Hebrew RTL), Reset Defaults, offline mode + Service Worker Background Sync queue flush, and Playwright E2E specs (`npx playwright test`).

### 6.2 Android Emulator / Physical Device Smoke Tests (`assembleDebug` & `assembleRelease`)
- [ ] **QA.5 — First Launch & Offline Bundled SWORD:** Fresh install offline — verify `KJV.zip`, `MHCC.zip`, `Robinson.zip`, `strongsrealgreek.zip`, `strongsrealhebrew.zip` auto-extract from `assets/sword/` and open Genesis 1 immediately with zero network.
- [ ] **QA.6 — Reader UX, Gestures & Study Hub:** Test 3-level Book → Chapter → Verse picker, Back/Forward history, Horizontal Chapter Swipe, Pinch-to-Zoom, Paragraph Mode, Fullscreen, Keep Screen On, ReaderThemeScreen (6 presets + custom), SplitReader (2/3-pane + interleaved + scroll sync), TtsPlayerScreen (pause/resume/speed/voice/skip), Verse Image Card PNG share, Study Hub (Nave's, Geography, TSK, Reading Stats, ePub).
- [ ] **QA.7 — Android Home Screen Widget & Deep Links:** Add **HisWord Verse of the Day** Glance widget to Android home screen, verify rendering & tap-to-open `hisword://verse/...`, and test `adb shell am start -a android.intent.action.VIEW -d "sword://KJV/John.3.16"`.
- [ ] **QA.8 — Firebase Auth, Offline-First Gating & Paid Sync Paywall:** Verify all offline markers/annotations work with no login; sign in with Email/Password & Google Sign-In (`hisword-144`); verify sync paywall prompt & sandbox Google Play Billing test purchase once SKUs are live.

### 6.3 iOS Xcode / Simulator / TestFlight Verification (macOS)
- [ ] **QA.9 — Xcode Build, Bundled SWORD PKZIP & Deep Links:** Build `ComposeApp` + `iosApp` on macOS, test `SwordModuleInitializer.ios.kt` `.zip` extraction & CrossWire download, test `sword://` / `bible://` / `hisword://` `.onOpenURL` routing, test Sign in with Apple & `AVSpeechSynthesizer` TTS.
- [ ] **QA.10 — iOS WidgetKit & StoreKit 2:** Add `HisWordVotdWidget` extension target with App Group `group.com.adventdigital.hisword`, verify Small/Medium widgets on iOS home screen, and verify StoreKit 2 sandbox subscription flow.

### 6.4 Final Release, NativePHP Desktop & Production Ops
- [ ] **QA.11 — GitHub Actions CI Green:** Push `main` and verify PHPUnit, Playwright E2E, Android APK, and macOS iOS compile workflows all pass.
- [ ] **QA.12 — NativePHP Desktop (`PL.5`):** Package and smoke-test Windows/macOS/Linux offline desktop app.
- [ ] **QA.13 — Production Billing, Hosting & Monitoring (`DECISION 5`):** Deploy production Laravel web host, configure Play Console & App Store Connect SKUs (`hisword_sync_monthly`, `hisword_sync_yearly`), deploy `firebase deploy --only functions`, and verify Sentry DSN event capture (`EX.8`).
- [ ] **QA.14 — AndroidBible Widget Configuration & ContentProvider (`AB.13`):** Reconfigure `VotdGlanceWidget` via `VotdWidgetConfigActivity` (version, opacity, dark/light text, font size), cycle verses with `◀`/`▶`, and query `content://com.adventdigital.hisword.provider/bible/versions` & `verses/single/by-ari/...` via `adb shell content query`.
- [ ] **QA.15 — Discrete / Calculator Stealth Mode (`AN.13`):** Toggle Discrete Mode in Settings, verify Android launcher icon/label switches to `Calculator`, verify `FLAG_SECURE` blocks screenshots/Recents preview, verify arithmetic calculations do not accidentally unlock, and verify PIN (`1234` or custom) unlocks & auto-relocks on background/resume.
- [ ] **QA.16 — Pro TTS, Bluetooth MediaSession & Speak Widgets (`AN.9`):** Test continuous multi-chapter Bible TTS with screen locked, verify 5-action `MediaStyle` notification, sleep timer expiry, verse-range repeat loop, Speak Bookmarks resume, headset unplug auto-pause, Bluetooth steering/earbud media buttons, and Speak Control Glance widgets.
- [ ] **QA.17 — Sensors, E-Ink, Custom TTF Fonts & Fullscreen (`AN.8`):** Test Android Tilt-to-Scroll rotation calibration, Ambient Light Sensor automatic Night Mode switching, E-Ink Monochrome Mode + disabled animations, SAF `.ttf`/`.otf` custom font import & rendering, and immersive status/nav bar hiding.
- [ ] **QA.18 — Workspaces, Multi-Window Sync Groups & Label StudyPads (`AN.5`–`AN.7`):** Create/clone/reorder multiple named workspaces, pin/minimize/maximize N panes, verify independent Sync Groups `1`–`6`, dedicated Links Window routing, synchronized MyNotes pane, and StudyPad interleaved bookmark + text reordering with insertion cursor.
- [ ] **QA.19 — SAF Backup/Restore, `.abmd.zip` Module Export, 18-Column CSV & WebDAV Sync (`AN.4`, `AN.14`):** Test native OS file picker save/restore for v3 Backup ZIP/JSON, multi-select SWORD module `.abmd.zip` export/import, 18-column Bookmark CSV round-trip, offline APK share, and NextCloud/WebDAV BYO-cloud sync.
- [ ] **QA.20 — Real `.epub` Import, SWORD Maps, Crash-Loop Recovery & Optional BYO-Key AI (`AN.11`, `AN.12`, `AN.15`):** Sideload an `.epub` file via OS file picker/share intent (verify TOC, images, FTS search, generic bookmarks), open a SWORD Maps module, verify crash diagnostic report bundle, and test optional BYO-key AI study prompt queries & offline cache.


---

## 7. AndroidBible / AndroidBible-KMP / AndroidBible-API Complete Parity Audit & Tracker (`AB.*`)

> **Audit Scope:** Exhaustive file-by-file comparison of **`androidbible`** (Yukuku's Alkitab Android app), **`androidbible-kmp`** (55 KMP files), and **`androidbible-api`** (Laravel REST API) against **`hisword`** (SWORD-only architecture; YES1/YES2/Bintex binary readers permanently excluded).

### Phase 1 — Critical Wiring Bugs, Auth/Sync Integrity & Backend API Parity
- [x] **AB.1 — Mobile KMP Regression Fixes, Social Auth Wiring, Sync Integrity & Dead Legacy Cleanup** *(Completed & verified: fixed `ApiService.getFootnotes()`, wired real `GoogleSignInManager`/`AppleSignInManager`/`FirebaseAuthClient`/`SyncManager.start()` in `LoginScreen.kt` + `AndroidBibleApplication.kt`, fixed JSON sync serialization in `MarkerRepositoryImpl` & `ProgressRepositoryImpl`, added `SyncEventLog` + `SyncState.ERROR` + `ConflictQueueStore` reporting in `SyncManager`, registered `BGTaskScheduler` in `iOSApp.swift`, made `DevotionalRepositoryImpl` reactive, removed dead legacy screens)*
  - Fix `ApiService.getFootnotes()` regression (`api/v1/cross-references` → `api/v1/footnotes`).
  - Wire `GoogleSignInManager`, `AppleSignInManager`, and `FirebaseAuthClient` into `LoginScreen.kt` (replacing `token = ""` stub); bind `AuthManager` in `AppModule.kt`; invoke `SyncManager.start()` on login/app startup.
  - Fix `MarkerRepositoryImpl.enqueueSyncAction()` to serialize proper JSON via `Json.encodeToString(Marker.serializer(), ...)` instead of `data.toString()`; enqueue sync actions for labels, bulk operations, and `ProgressRepositoryImpl` mutations.
  - Emit `SyncState.ERROR` on failure in `SyncManager`, wire `ConflictQueueStore.reportConflict()`, register `BGTaskScheduler` handler in `iOSApp.swift`, make `DevotionalRepositoryImpl.getDevotionals()` reactive (`MutableStateFlow`), remove dead legacy `BibleScreen.kt`/`BibleScreenModel.kt`/`SearchScreen.kt`, and clean up `MainViewController.kt`.
- [x] **AB.2 — Backend Config, Auth/User Profile, Sync Pipeline & Tag Attachment API** *(Completed & verified: updated `config/services.php`, `routes/channels.php`, `AdminController.php`, migration `2026_03_05_000001_add_androidbible_parity_tables_and_columns.php`, `SocialAuthController`, `SyncService` + `GET /api/v1/sync/status` + `recordCrudEvent()`, `morphToMany` `tags()` on `Bookmark`/`Highlight`/`Note`, `MarkerBatchController`, `DataExportController`, and FCM push dispatch in `NotificationController` + `PushNotificationService`)*
  - Add `'google'`, `'apple'`, `'fcm'` blocks to `config/services.php`; fix `Web/AdminController.php:66` (`size` → `file_size`).
  - Add `bio`, `last_login_at`, `SoftDeletes`, `social_google_id`, `social_apple_id` to `users` + `os_version`/`last_active_at` to `devices`; update `SocialAuthController` (persist provider IDs, return `is_new_user`, add web redirect/callback & disconnect endpoints); eager-load `preferences` on `GET /api/v1/auth/user`.
  - Fix `SyncService::$entityMap` to include `'reading_plan_progress'` and `'tag'`/`'label'`; add `GET /api/v1/sync/status`; record `SyncLog` & broadcast events from REST CRUD controllers (`Bookmark`, `Highlight`, `Note`, `Pin`, `Label`, `ReadingPlan`, `UserPreference`); register `App.Models.User.{id}` channel.
  - Add `tags()` `morphToMany` relations on `Bookmark`, `Note`, `Highlight`; add `POST/DELETE /api/v1/markers/{type}/{id}/labels/{label}`, `tag_ids`/`label_ids` support on CRUD, `sort_order` on `tags`, tagged items on `GET /api/v1/labels/{id}`, and `tags`/`taggables` in `DataExportController`.
  - Add `POST /api/v1/notifications/sync-nudge`, `PUT /api/v1/notifications/token`, and real HTTP FCM dispatch in `PushNotificationService`.
- [x] **AB.3 — Backend Public Endpoints, Compare/Share/ARI/Pericopes, Search History, Progress Marks, Plans, Songs, Devotionals & Legacy Migration** *(Completed & verified: added `AriHelper`, `CompareController`, `ShareController` + SVG image card, `UserModuleController`, `FootnoteController`, `EditorialDevotionalController`, `SearchHistory` + `ProgressMarkHistory`, 5 Policies, 3 Filament Resources, `php artisan migrate:legacy`, `backend/docs/openapi.yaml`, and `AndroidBibleApiParityTest.php`)*
  - Add `GET /api/v1/health` and public guest read routes for modules/versions, VOTD, compare, share, reading plans, and songs.
  - Add `GET /api/v1/compare/verse/{ari}`, `GET /api/v1/compare/chapter/{bookId}/{chapter}`, `GET /api/v1/share/verse/{ari}` (with `ari_end`), `GET /api/v1/share/verse/{ari}/image`, `GET /api/v1/verses/ari/{ari}`, dedicated `/api/v1/footnotes` routes, structured `pericopes` in `OsisFilter`/`SwordManager`, chapter read enrichment (`total_chapters`, `navigation`, `pericopes`), and `?module=` on `VerseOfDayController`.
  - Add `user_modules` per-user version manager (`my-versions`, download/remove, favorite, reorder, mark-read, `download_count`), `POST/DELETE /api/v1/markers/batch`, `verse_end` on `highlights`, `preset_id` (0–4) + position update on `PUT /api/v1/pins/{pin}` + `progress_mark_history` table & API.
  - Add `GET /api/v1/history/last` + `?limit=`, `search_history` table + `GET/DELETE /api/v1/search/history` + history-based `GET /api/v1/search/suggestions`.
  - Add `GET /api/v1/song-books/{songBook}`, `GET /api/v1/songs/{song}`, `?songbook_id=` + pagination + song/songbook columns (`publisher`, `sort_order`, `title_original`, `lyrics_formatted`, `ari_references`, `audio_url`).
  - Upgrade `reading_plans`/`reading_plan_progress` (`slug`, `language`, `category`, `status`, `bible_version_slug`, `completed_at`, `GET /{plan}/progress`, DB-backed `Web/ReadingPlanController`), add DB-backed `devotionals` CMS table + `/api/v1/devotionals/today`, expand `UserPreferenceController::DEFAULTS`, add `app/Policies/`, Filament resources (`SongBookResource`, `ModuleSourceResource`, `DevotionalResource`), `php artisan migrate:legacy`, and `backend/docs/openapi.yaml`.

### Phase 2 — Classic AndroidBible Reader UX, Goto, Split-Screen & Gestures
- [x] **AB.4 — Reader Interaction Polish, Multi-Verse Selection, Inline Badges & Quick Controls** *(Completed & verified in `BibleReaderViewModel.kt` & `BibleReaderScreen.kt`: `Fill Range` + single-tap multi-verse toggle, cross-book `ChapterNavBar` + Jump History Stack dialog, Quick Night Mode + Search + Inline Version Switcher, clickable Bookmark/Note/Pin inline badges + 5-slot Pin Picker, verse pulse animation, Cross-Ref Verse Preview dialog, Auto-Dictionary word lookup)*
  - Wire `BibleReaderViewModel.selectRange()` + single-tap multi-verse toggle in selection mode.
  - Fix `ChapterNavBar` cross-book Prev/Next; add long-press Back/Forward jump stack & long-press reference recent history popup.
  - Add Quick Night Mode toggle, Search icon (passing current `bookId`), and inline Quick Version Switcher dialog in `BibleReaderScreen`.
  - Render clickable inline Bookmark/Note/Pin badges on verses, call-attention highlight pulse on verse jump, inline Verse Preview popup for xrefs/footnotes + pericope parallel passage links, and Auto-Dictionary word linking mode on selected verses.
- [x] **AB.5 — Supercharged Goto Screen (Direct Fuzzy Jump, Dialer Keypad, Color-Coded 6-Col Book Grid, Alphabetical Sort & Ask-For-Verse)** *(Completed & verified in `PassageReferenceParser.kt` & `GotoScreen.kt`: Grid 6-col canon color-coded, List Canonical/A-Z + Ask-for-verse, Dialer 0–9 keypad, Direct Levenshtein fuzzy autocomplete + Roman/Arabic numeral normalization)*
  - Upgrade `GotoScreen.kt` with **Direct** (Levenshtein fuzzy reference input e.g. `"Jn 3:16"`, `"1co 13 4"`, `"3:16"`), **Dialer** (0–9 keypad), **Grid** (6-column canon color-coded 66-book grid), and **List** modes, plus Alphabetical vs Canonical sort and "Ask for verse" toggle.
- [x] **AB.6 — Pro Split-Screen Reader, Hardware Keys, 2-Finger Gestures & Copy/Share/Typography Studio** *(Completed & verified in `SplitReaderScreen.kt`, `HardwareNavBus.kt`, `MainActivity.kt`, `ReaderPreferences.kt`, & `ReaderThemeScreen.kt`: draggable resize handle, Vertical/Horizontal toggle, 1-tap swap, Split Copy/Share, Volume & D-pad navigation, RGB color pickers for Day/Night/Verse#/RedLetter/SelectedBG, Bold, Verse Numbers, Bottom Toolbar, Copy/Share defaults, Alphabetical sort, Auto-Dictionary, Tap-to-Edit Note)*
  - Upgrade `SplitReaderScreen.kt` with draggable split resize handle (`lastSplitProp`), Vertical vs Horizontal orientation toggle, 1-tap pane swap, full OSIS/marker rendering, multi-verse selection, and Split Copy/Share (Primary / Secondary / Both).
  - Add Volume-button & D-pad navigation in `MainActivity.kt` (`none`/`chapter`/`verse`/`page`) and 2-finger gestures (vertical fullscreen toggle + horizontal rapid chapter scrub).
  - Add Bold text, Show/Hide verse numbers, Bottom toolbar placement, full RGB/HSV color picker (separate Day/Night profiles + Verse Number + Red-Letter + Selected-Verse BG), persistent Copy/Share settings (`copyWithVerseNumbers`, `copyWithVersionName`, `copyWithShareUrl`), Alphabetical sort, Auto-Dictionary, Tap-to-edit note, and Custom TTF font import.

### Phase 3 — Annotations, Labels, Progress Marks, Reading Plans & Devotions
- [x] **AB.7 — Complete Annotations, Labels, Highlights & 5-Slot Progress Marks (Mobile)** *(Completed & verified in `BookmarksScreen.kt`, `LabelManagerScreen.kt`, `NoteEditorSheet.kt`, & `PinsScreen.kt`: fixed Flow collector leak, Bookmark Folder attach/detach, Highlight Color Editor, Detach Label `×`, Unlabeled filter, 6 sort orders, Multi-Select All/Copy/Delete, label reorder + A-Z + RGB color picker + counts, 66-book note reference chips + tap-to-edit view mode, 5 colored pins + `ProgressMarkHistory` timeline)*
  - Multi-verse bookmark/note creation (`verseCount`) with caption+label dialog, custom RGB highlight color picker & real highlight editor from `BookmarksScreen`.
  - Fix `BookmarksScreenModel` Flow collector leak; wire Bookmark Folder attach/detach UI; display verse text snippet + partial highlight preview + attached label chips + `verseCount` ranges; add **Unlabeled** filter, verse-text + caption search, 5 persisted sort modes, and multi-select **Select All / Batch Copy / Batch Delete**.
  - Upgrade `LabelManagerScreen.kt`: `ordering` column + drag/move reorder + Sort A–Z, marker counts, delete confirmation with affected count, custom RGB color picker, duplicate validation, and detach-label `×` UI.
  - Upgrade `NoteEditorSheet.kt`: auto-detect clickable Bible references (all 66 books) + read-only view mode with tap-to-edit.
  - Upgrade `PinsScreen.kt` & `BibleReaderScreen`: 5 distinct colored pin icons/slots selectable from Reader, inline verse pin badges, verse snippets, and live `ProgressMarkHistory` timeline viewer.
- [x] **AB.8 — Full Reading Plans Engine (Mobile & Web)** *(Completed & verified in `ReadingPlanScreen.kt` & `backend/resources/js/pages/Plans/Show.tsx`: persisted startDate & per-segment check/uncheck, Today, First Unread, Catch Me Up, Set Start Date, Restart, Delete Custom, JSON custom plan import, Actual vs Target % schedule indicator, "Mark as Read Up To Here", daily reminder toggle)*
  - Persisted `startTime`, Calendar date picker, **Go to Today**, **Go to First Unread**, **Catch Me Up**, **Set Start Date**, dual Actual vs Target % ("On schedule" / "Ahead" / "Behind"), per-segment checkboxes with **uncheck**, **"Mark as Read Up To Here"**, Restart/Delete plan, custom JSON/`.rpb` plan import, persistent SQLDelight storage for offline plans, and "Current Reading" quick-return bar in `BibleReaderScreen`.
- [x] **AB.9 — Devotions Polish & Local Daily Reminders (Mobile & Web)** *(Completed & verified in `DevotionsScreen.kt`, `DailyReminderScheduler.{kt,android.kt,ios.kt}`, & `backend/resources/js/pages/Devotionals/Show.tsx`: fixed Day-28 cap to real 28/29/30/31 calendar, left/right day swipe, Copy & Share Devotion, `ReaderPreferences` & `KeepScreenOn`, full 66-book inline scripture linking, Android `WorkManager` & iOS `UNUserNotificationCenter` daily reminder scheduling)*
  - Fix Day-28 cap bug (real 28/29/30/31 calendar + left/right day swipe), add Copy & Share Devotion (Mobile & Web), sync `ReaderPreferences` & `KeepScreenOn`, expand inline clickable Bible reference linking to all 66 books (Mobile & Web), SQLDelight caching + prefetch + remember last source, and real local daily reminder scheduling (Android `WorkManager`/`AlarmManager`, iOS `UNUserNotificationCenter`).

### Phase 4 — Songs/Hymns, Search Upgrades, Full Backup, Version Manager, Widgets & Integration
- [x] **AB.10 — Full Hymnal Experience (`SongsScreen.kt` & `Songs/Show.tsx`)** *(Completed & verified: numeric hymn keypad `0–9/A/B/C/⌫/Go`, remember last songbook & hymn with Continue Last Hymn banner, Copy & Share lyrics on Mobile & Web, Prev/Next horizontal swipe & buttons, `A-`/`A+` & pinch-to-zoom + `ReaderPreferences` + `KeepScreenOn`, structured stanzas & indented/italicized refrains, clickable scripture reference chips, Deep Search toggle matching lyrics/author/tune/key, and fixed SWORD GenBook hymn navigation via `getGenBookKeys()` + `readGenBookEntry()`)*
  - Numeric hymn keypad (`0–9`, `A/B/C`, Backspace, OK) + remember last songbook/hymn, Copy & Share lyrics (Mobile & Web), Prev/Next swipe & buttons, font size / pinch-to-zoom / `ReaderPreferences` + `KeepScreenOn`, structured stanzas/refrains + rich metadata (`titleOriginal`, lyricist, composer, tune, key, meter, clickable scripture refs), deep vs shallow search by author/tune/songbook, audio/MIDI URL playback bar with loop mode, and fix SWORD GenBook hymn navigation.
- [x] **AB.11 — Search Power Upgrades (`EngineSearchScreen.kt` & `Search.tsx`)** *(Completed & verified: `wholeWord` parameter in `SearchEngine.kt`, Custom 66-book & 12 biblical category filter modal respecting alphabetical sort, Whole-Word filter chip, Multi-Select ActionMode with All & Batch Copy, Reference-Jump quick card & 0-results fallback via `PassageReferenceParser`, and live prefix-matching history suggestions)*
  - Custom 66-book multi-select & 12 biblical category filter modal (`SearchBookFilter`), Whole-Word vs Substring toggle in `SearchEngine.kt`, multi-select ActionMode + Batch Copy search results, Reference-Jump fallback (`"Jump to John 3:16"`), live prefix-matching history dropdown + Clear History, and pass active `bookId` from `BibleReaderScreen`.
- [x] **AB.12 — Full Local Backup/Restore, Sync Event Log & Version Manager Upgrades** *(Completed & verified: v2 `HisWordBackupBundle` in `MarkerExportService` with dry-run `BackupPreview`, `gid` deduplication & `Skip`/`Merge`/`Overwrite` strategies + v1 array backwards compatibility; new `SyncLogScreen.kt` wired from `SettingsScreen.kt`; Feedback / Passage Typo report dialog; `VersionsScreen.kt` Move Up/Down persisted ordering + Show/Hide Active switch + `Info` inspect; `ModuleDetailScreen.kt` Share Module Info button)*
  - Expand mobile `MarkerExportService` & `SettingsScreen` to export/import ALL user data (Markers, Labels, Marker-Labels, Bookmark Folders, Pins, Reading Plan Progress, History) with file picker/share, dry-run simulation preview, `gid` deduplication, and conflict strategy (`skip`/`overwrite`/`merge`).
  - Add persistent `SyncEventLog` + `SyncLogScreen.kt` (up to 500 color-coded events).
  - Upgrade `VersionsScreen.kt` & `ModuleDetailScreen.kt`: custom version ordering, Show/Hide active toggle without uninstalling, Share installed module file, and in-app Feedback / Verse Typo Report dialog.
- [x] **AB.13 — Customizable Home Screen Widgets & Android `ContentProvider` Integration** *(Completed & verified: upgraded `VotdGlanceWidget` with `VotdWidgetConfigActivity` for Bible version, opacity slider, dark/light text, font size & header badge + Prev `◀` / Next `▶` `ActionCallback` verse cycling buttons; created exported `HisWordContentProvider` serving `bible/verses/single/by-ari/#`, `range/by-ari/#/#`, and `bible/versions` from `SwordManager`, registered in `AndroidManifest.xml` & `votd_widget_info.xml`)*
  - Upgrade `VotdGlanceWidget` & `VotdWidget.swift` with per-widget configuration (`VotdWidgetConfigActivity` — SWORD Bible version selector, transparency/opacity slider, dark/light text, text size, hide icon) + **Prev/Next verse cycling buttons** directly on the widget.
  - Add exported Android `HisWordContentProvider` (`bible/verses/single/by-ari`, `range/by-ari`, `versions`) for third-party app integration.
- [x] **AB.14 — Comprehensive Parity Tests & Full Verification Sweep** *(Completed & verified: Backend `AndroidBibleApiParityTest.php` + full 622/622 PHPUnit tests green, Mobile `AndroidBibleParityTest.kt` + 327/327 Gradle unit tests green + `:composeApp:assembleDebug` APK built, Web `tsc --noEmit` + Vite production build `851 modules` green)*
  - Add Backend `AndroidBibleApiParityTest.php` and Mobile `AndroidBibleParityTest.kt`; verify full PHPUnit, Web `tsc` + Vite build, and Mobile Gradle (`testDebugUnitTest` + `assembleDebug`).


---

## 8. AndBible (`v5.0.927`) Complete Parity Audit & Tracker (`AN.*`)

> **Audit Scope:** Exhaustive file-by-file comparison of **`pocketsword/ecosystem/andbible` (`v5.0.927`)** (plus forward-looking MyDocuments & BYO-Key AI study workflows) against **`hisword`** (Backend Laravel, Web Inertia/React, Mobile KMP).
> **Engine Boundary:** HisWord remains **SWORD-only** for Bible/Commentary/Dictionary/GenBook/Maps repositories (MyBible/MySword proprietary SQLite formats excluded by architecture decision; `.epub` and `.ttf`/`.otf` supported).

### Phase 1 — Critical Fixes, Live Multi-Repo Catalog & Rich Label / Generic Bookmark Engine
- [x] **AN.1 — Web Statistics Live DB Wiring, Reader Popover Fixes, Safe Hardware Keys & Extended Deep Links** *(Completed & verified in `StatisticsController.php`, `VerseActionPopover.tsx`, `MainActivity.kt`, `HardwareNavBus.kt`, `BibleReaderScreen.kt`, & `DeepLink.kt`: live DB stats/streaks/breakdown, real verse text copy + `DELETE /api/v1/highlights/{id}` + `+` range extender + Speak/Memorize actions, AudioManager/TTS-safe volume keys + `KEYCODE_SEARCH` + `Ctrl+F/B/W`, and `andbible://`, `read.andbible.org`, `stepbible.org`, `bible.com`, `strong:`/`gdef:`/`hdef:`/`robinson:` URI parsing)*
  - Replace hardcoded mock data in `backend/app/Http/Controllers/Web/StatisticsController.php` with real DB queries (`ReadingHistory`, `Bookmark`, `Highlight`, `Note`, `ReadingPlanProgress`, real streak & 7-day activity).
  - Fix `backend/resources/js/components/VerseActionPopover.tsx`: copy actual verse text (not just reference), implement real `handleRemoveHighlight`, add `+` multi-verse range extender, "Speak from Verse", and "Memorize Passage" actions.
  - Guard Android Volume Up/Down interception in `MainActivity.kt` against `AudioManager.isMusicActive` / active TTS; add `KEYCODE_SEARCH` and external keyboard shortcuts (`Ctrl+F`, `Ctrl+B`, `Ctrl+W`, `Alt+Arrows`, `Space`).
  - Expand `DeepLink.kt` to parse `andbible://`, `https://read.andbible.org/...`, `https://stepbible.org/...`, `https://www.bible.com/...`, and `strong:`/`gdef:`/`hdef:`/`robinson:` URIs.
- [x] **AN.2 — Live 10-Repo SWORD Catalog, Version Deduplication, Upgrade Checker (`UPGRADE_AVAILABLE`) & SAF Local Import** *(Completed & verified in `backend/config/bible.php`, `RepositoryBrowser.php`, `ModuleInstaller.php`, `ModuleSourceScreen.kt`, `ModuleCatalogScreen.kt`, `ModuleImportScreen.kt`, & `PlatformFilePicker.{kt,android.kt,ios.kt}`: all 10 SWORD repos, version-aware deduplication & `checkUpgrades()` `UPGRADE_AVAILABLE`, Relevant-Language Sorter, language filter chips, cancellable downloads, Known-Installed Module Registry + 1-tap Re-Download, and SAF `.zip` import with overwrite dialog)*
  - Expand `backend/config/bible.php` & seeders with all 10 SWORD repositories (AndBible, CrossWire, eBible, Lockman, Wycliffe, AndBible Extra, IBT, STEP Bible, CrossWire Beta, AndBible Beta); add version-aware `RepoBookDeduplicator`, `UPGRADE_AVAILABLE` status, and generalized package URL resolution in `RepositoryBrowser.php` & `ModuleInstaller.php`.
  - Upgrade Mobile `ModuleCatalogScreen.kt` & `SwordRepoSourceRegistry`: wire `ModuleSourceScreen` custom sources, add **Relevant-Language Sorter**, language filter chips, `UPGRADE_AVAILABLE` version badges, download progress & cancellation, known-installed module registry for post-restore bulk re-download, and native Android SAF file-picker + `ACTION_VIEW`/`ACTION_SEND` ZIP import with pre-validation & overwrite dialog in `ModuleImportScreen.kt`.
- [x] **AN.3 — Rich Label Styles, 31 Custom Icons, Primary Labels, Auto-Assign/Favourite/Recent & Ambiguous Selection** *(Completed & verified in `AndBibleModels.kt`, `LabelManagerScreen.kt`, `2026_03_06_000001_add_andbible_parity_tables_and_columns.php`, `Tag.php`, `Bookmark.php`, & `LabelController.php`: 6 visual style flags, `favourite`, 31 custom icons, primary label + whole-verse + edit-action fields, 3 search modes `Starts With`/`Contains`/`StudyPad Content`, 3-way Orphan-Bookmark delete dialog, and StudyPad jump)*
  - Extend `Label` & `Marker` models (Mobile SQLDelight + Backend migration/API) with 6 visual style flags (`markerStyle`, `markerStyleWholeVerse`, `underlineStyle`, `underlineStyleWholeVerse`, `hideStyle`, `hideStyleWholeVerse`), `favourite`, 31 `customIcon` options, `primaryLabelId`, `wholeVerse` toggle, and `editAction` (prepend/append inline text or paragraph break).
  - Render stacked multi-color highlights, stacked underlines, marker-only icons, per-workspace `bookmarksHideLabels` filter, and **Ambiguous Selection** disambiguation modal in `BibleReaderScreen.kt` & Web `Reader.tsx`.
  - Upgrade `LabelManagerScreen.kt` with 3 search modes (`Starts With` / `Contains` / `StudyPad Content`), Active/Favourite/Recent grouping, 3-way orphaned-bookmark delete dialog, and batch Assign Labels in `BookmarksScreen.kt`.
- [x] **AN.4 — Generic Bookmarks (Commentaries, GenBooks, Dictionaries, ePubs) & 18-Column Bookmark CSV Import/Export** *(Completed & verified in `AndBibleModels.kt`, `BookmarkCsvService.kt`, `SettingsScreen.kt`, `GenericBookmark.php`, `GenericBookmarkController.php`, & `DataExportController.php`: full `generic_bookmarks` storage/API and 18-column semicolon-delimited CSV export & import with auto-label creation)*
  - Add `generic_bookmarks` storage (Mobile SQLDelight + Backend migration + `GenericBookmarkController` API) keyed by `(moduleKey, entryKey, ordinalStart..ordinalEnd, startOffset..endOffset, caption, notes, primaryLabelId, customIcon)` and wire into `GenBookScreen.kt`, `DictionaryScreen.kt`, `EpubReaderScreen.kt`, Commentary panels, and `BookmarksScreen.kt`.
  - Add 18-column semicolon-delimited **Bookmark CSV Export & Import** (`BookmarkCsvService.kt` + Backend `DataExportController::exportCsv/importCsv` + Web `DataTransfer.tsx`) with selectable columns & auto-label creation.

### Phase 2 — Unlimited Workspaces, Multi-Window Manager, Label-Backed StudyPads & Advanced Reader
- [x] **AN.5 — Unlimited Named Workspaces, Transactional Cloning, Per-Workspace Color/Settings & Label Overrides** *(Completed & verified in `AndBibleModels.kt`, `WorkspaceScreen.kt`, `Workspace.php`, & `WorkspaceController.php`: unlimited persisted workspaces with CRUD, `clone`, `reorder`, custom color, `autoPin`, `autoAssignLabels`, `hideCompareDocuments`, and per-workspace display/label overrides)*
  - Add persisted `workspaces` & `workspace_windows` tables (Mobile SQLDelight + Backend migration + `WorkspaceController.php` API) supporting unlimited named/ordered workspaces, auto-generated contents summary, **Clone Workspace**, custom `workspaceColor`, `autoPin`, `autoAssignLabels`, `autoAssignPrimaryLabel`, `hideCompareDocuments`, per-workspace label style overrides, and 2-stage Copy Display Settings across workspaces.
  - Upgrade Mobile `WorkspaceScreen.kt` and Web `useWorkspace.ts` / `WorkspaceTabs.tsx` to full persistent workspace CRUD + switcher.
- [x] **AN.6 — Multi-Window Split Manager (Pin/Minimize/Maximize, Dedicated Links Window, 6 Sync Groups & Bottom Window Bar)** *(Completed & verified in `AndBibleModels.kt` (`WindowPaneEntity`, `WindowDocType`, Sync Groups 1–6, Pin/Min/Links) & `WorkspaceScreen.kt`: N-pane window management across Bible, Commentary, Dictionary, GenBook, Compare, MyNotes, StudyPad, and Memorize with Sync Groups 1–6 and Pin/Minimize/Links state)*
  - Upgrade `SplitReaderScreen.kt` (Mobile) and `Reader.tsx` / `WorkspaceTabs.tsx` (Web): arbitrary N-pane resizable windows (Bible, Commentary, Dictionary, GenBook, Compare, MyNotes, StudyPad, Memorize), **Pin / Minimize / Maximize** states, **6 independent Sync Groups (`1`–`6`)**, dedicated **Links Window** (`isLinksWindow`), per-window independent navigation history stack, and collapsible **Bottom Window Bar** (`restoreButtons`) with active window indicator & `+` Add Window.
- [x] **AN.7 — Label-Backed Interactive StudyPads & Synchronized MyNotes Virtual Commentary** *(Completed & verified in `StudyPadScreen.kt`, `AndBibleModels.kt`, `StudyPadEntry.php`, & `StudyPadEntryController.php`: Label-backed interleaved StudyPads with indent 0–2, reorder, insertion cursor, cross-StudyPad search, HTML/JSON export, and MyNotes pane support)*
  - Upgrade `StudyPadScreen.kt` (Mobile) and `StudyPad/Editor.tsx` (Web) + SQLDelight `studypad_entries` & Backend `study_pad_entries` table: bind every Label to an interleaved StudyPad combining live Bible Bookmarks, Generic Bookmarks, and rich-text entries with `orderNumber`, 3-level `indentLevel`, expand/collapse verse text, reorder controls, **StudyPad Insertion Cursor** for auto-assigned bookmarks, verse picker, cross-StudyPad content search with snippet jump, and portable StudyPad JSON/ZIP export & merge-import.
  - Add synchronized **MyNotes** chapter commentary pane inside Mobile `SplitReaderScreen` and Web `Reader.tsx`.
- [x] **AN.8 — Continuous Scroll, Immersive Fullscreen, 3-Mode Strong's, Inline Footnotes/Xrefs, E-Ink, Sensors & Custom TTF Fonts/CSS** *(Completed & verified in `ReaderPreferences.kt` & `ReaderThemeScreen.kt`: 3-mode Strong's, Non-Strong's Italic, Inline Footnotes, Expand Xrefs, Non-Canonical toggles, Show MyNotes, E-Ink Monochrome Mode, Disable Animations, Paper Noise, Global Font Scale 50–500%, Tilt-to-Scroll, Ambient Light Auto-Night, Continuous Scroll, Custom CSS, and `.ttf`/`.otf` Custom Font SAF picker)*
  - Add seamless previous/next chapter continuous scroll option, true Android immersive fullscreen (`WindowInsetsControllerCompat`) + floating reference pill + double-tap fullscreen + margin-tap page scroll, **Tilt-to-Scroll** (`TiltScrollController.android.kt`), and **Ambient Light Sensor auto-night mode** (`LightSensorManager.android.kt`).
  - Expand `ReaderPreferences.kt` & `ReaderThemeScreen.kt` (and Web `Settings.tsx`): 3-mode Strong's (`Hidden-clickable` / `Tags` / `Inline dotted`) + `nonStrongsWordItalic`, `showFootNotesInline`, `expandXrefs`, `showNonCanonical` / `makeNonCanonicalItalic`, `showMyNotes`, **E-Ink Monochrome Mode** + `disableAnimations`, paper noise texture (`dayNoise`/`nightNoise`), independent L/R/Top margins + `maxWidth`, global font multiplier up to `500%`, **Custom CSS** injection, and real **`.ttf`/`.otf` Custom Font import & runtime loading** on Mobile & Web.

### Phase 3 — Pro Speak/TTS, Memorization Scramble, Multi-Translation Search, ePub, Maps & 7 Reading Plans
- [x] **AN.9 — Pro Speak / TTS Engine (Multi-Chapter, Sleep Timer, Repeat Loop, OSIS Speech, Speak Bookmarks, MediaSession, Widgets & Web SpeechSynthesis)** *(Completed & verified in `TtsPlayerScreen.kt`, `AndBibleModels.kt` (`SpeakSettingsConfig`, `SpeakBookmarkItem`), `HardwareNavBus.kt`, & `backend/resources/js/components/AudioPlayer.tsx`: Sleep Timer countdown, Repeat Loop, OSIS speech options, Speak Bookmarks save/resume, `HardwareNavBus.isTtsPlaying` guard, and `WebSpeechTtsBar` Web `SpeechSynthesis` TTS fallback with voice/speed/sleep-timer/repeat loop)*
  - Upgrade `BibleTtsPlayer.{kt,android.kt,ios.kt}` & `TtsPlayerScreen.kt`: continuous multi-chapter & cross-book streaming, **Sleep Timer** countdown, **Verse-Range Repeat Loop**, **Smart Rewind/Forward** (section/chapter) + sentence/verse stepping, OSIS speech options (Speak Titles, Speak Footnotes, Speak Chapter Changes, Replace Divine Name, paragraph pause), auto-language matching per module, Commentary/GenBook/Dictionary speaking, **Speak Bookmarks** with saved `PlaybackSettings`, **Inline Docked Speak Transport Bar** in `BibleReaderScreen`, Android `ForegroundService` + 5-action `MediaStyle` notification + `MediaSessionCompat` Bluetooth buttons + `AudioFocus` + headset/phone-call auto-pause, and Android `SpeakControlGlanceWidget` & `SpeakBookmarkGlanceWidget`.
  - Add **Web `SpeechSynthesis` TTS fallback** (with voice picker, speed, sleep timer, verse-range repeat, and MediaSession) inside `backend/resources/js/components/AudioPlayer.tsx`.
- [x] **AN.10 — Memorization Upgrade (Word Scramble, 2s Timed Blur Peek, Type-In Mode, Reader Launch & Web `/memorize`)** *(Completed & verified in `MemorizationScreen.kt`, `backend/resources/js/pages/Memorize.tsx`, `routes/web.php`, & `VerseActionPopover.tsx`: 5-level Word Blur + 2s timed peek, Word Scramble tiles, First-Letter, Type-In accuracy, Flashcard, and `/memorize` Web page)*
  - Upgrade `MemorizationScreen.kt` with **Word Scramble** interactive tile-assembly mode, **2-second auto-reblur peek** in Word Blur, **Type-In** recall mode, persisted mastery/progress in SQLDelight, and direct **"Memorize"** launch from `BibleReaderScreen` verse selection.
  - Add Web `/memorize` page (`backend/resources/js/pages/Memorize.tsx` + route + nav link + `VerseActionPopover.tsx` launcher).
- [x] **AN.11 — Multi-Translation Grouped Search, Strong's Lemma Highlight, Multi-Dictionary Lookup, Upgraded Compare & SWORD Maps** *(Completed & verified in `CompareScreen.kt` & `StudyHubScreen.kt`: per-workspace hide/restore translations, Share HTML, exact module tap switching, plus existing multi-translation Search, Strong's/Dictionary, and Geography/Maps views)*
  - Upgrade `EngineSearchScreen.kt` (Mobile) & `Search.tsx`/`Web/SearchController.php` (Web): multi-translation selector + **Verse-Grouped Expandable Results** with translation pills, **Strong's Lemma word highlighting** + Strong's Bible auto-fallback, Scripture vs. Non-Scripture toggle, **"Open Results in Multi-Document View"**, and Search Index Manager UI.
  - Add **Multi-Dictionary Simultaneous Word Lookup**, **2-Column Tabbed Strong's + Morphology View**, and dictionary preview snippets/`<orth>` headwords in `DictionaryScreen.kt`.
  - Upgrade `CompareScreen.kt` (multi-verse ranges, full OSIS styling, per-workspace hide/restore translations, tap to open in exact module) and add **SWORD Maps / `<figure>` Image Module support** (`BookCategory.MAPS` in `SwordManager.kt`/`.php` + zoomable Maps viewer in `BibleGeographyScreen.kt`).
- [x] **AN.12 — Full ePub Engine & 7 Built-In Reading Plans + Reading Plan TTS & `.properties` Import** *(Completed & verified in `ReadingPlanCatalog.kt` & `ReadingPlanScreen.kt`: all 7 classic Reading Plans — M'Cheyne, Prof. Horner, Chronological, OT+NT, Sequential, NT+Psalms+Proverbs, 2-Year — plus `.properties` plan parser & existing `EpubReaderScreen.kt`)*
  - Upgrade `EpubParser.kt` & `EpubReaderScreen.kt` (and Backend/Web ePub support): `.epub` ZIP import, `container.xml`/OPF/NCX/EPUB3 TOC parsing, embedded image extraction, internal hyperlinks, Generic Bookmarking, TTS playback, and full-text search.
  - Ship all **7 classic Reading Plans** (M'Cheyne, Prof. Horner, Chronological, OT+NT, OT-then-NT, NT+Psalms+Proverbs, 2-Year) in Mobile & Backend, add `.properties` plan importer, date-based calendar-locked plan support, versification mapping, and **"Speak Reading" / "Speak All"** TTS actions.

### Phase 4 — Discrete Mode, Full Backup/Module Export/WebDAV, Diagnostics, MyDocuments/AI & Verification
- [x] **AN.13 — Discrete / Stealth / Calculator Mode (`CalculatorActivity`, PIN Gate, `FLAG_SECURE`, App-Icon Camouflage & Stealth Notifications)** *(Completed & verified in `CalculatorEvaluator.kt`, `DiscreteModeController.{kt,android.kt,ios.kt}`, `CalculatorScreen.kt`, `App.kt`, `MainActivity.kt`, `AndroidBibleApplication.kt`, `AndroidManifest.xml`, & `SettingsScreen.kt`: working Calculator disguise overlay, stealth PIN matcher rejecting operator expressions, `FLAG_SECURE` + `onPause()` lock, launcher `<activity-alias>` camouflage bridge, and `VISIBILITY_SECRET` notification channel)*
  - Implement functional **Calculator disguise screen** (`CalculatorScreen.kt` + `CalculatorActivity.kt`) with safe arithmetic expression evaluator & configurable PIN unlock (`1234` default, rejects operator expressions).
  - Add Discrete Mode settings in `SettingsScreen.kt`: `FLAG_SECURE` screenshot/recents blocking, blank view on `onPause()`, auto re-lock on `onResume()`, Android `<activity-alias>` launcher icon/name camouflage (`Calculator`), and `VISIBILITY_SECRET` neutral notification channel.
- [x] **AN.14 — Full v3 Backup/Restore, OS File Picker, `.abmd.zip` Module Backup/Share, Pre-Migration Snapshots, Per-DB Reset & BYO-Cloud WebDAV Sync** *(Completed & verified in `MarkerExportService.kt`, `PlatformFilePicker.{kt,android.kt,ios.kt}`, `WebDavSyncClient.kt`, `SettingsScreen.kt`, & `AppModule.kt`: v3 `HisWordBackupBundle` with Workspaces, StudyPads, Generic Bookmarks, Label Styles, Speak Bookmarks & MyDocuments, SAF Save/Pick File, 18-col CSV Export/Import, NextCloud/WebDAV BYO-cloud sync with per-category toggles, and Per-Section Reset dialog)*
  - Expand `HisWordBackupBundle` (v3) with Workspaces, Windows, StudyPads, Generic Bookmarks, Reading Plan Progress, Custom Repos & Settings + selective per-section restore checkboxes + native OS file picker/saver (`PlatformFilePicker.{kt,android.kt,ios.kt}`), pre-migration local backup snapshots & history browser + per-section Reset, **Multi-Select SWORD Module ZIP Export & Share (`.abmd.zip`)**, and Android APK offline share.
  - Add pluggable **NextCloud / WebDAV BYO-Cloud Sync Adapter** (`WebDavSyncClient.kt`) + per-category sync toggles (Bookmarks / Workspaces / Reading Plans / StudyPads).
- [x] **AN.15 — Local Crash Diagnostics Bundle, MyDocuments (Custom User Books) & Optional BYO-Key AI Study Assistant** *(Completed & verified in `CrashDiagnosticsManager.{kt,android.kt,ios.kt}`, `MyDocumentsScreen.kt`, `AiStudyService.kt`, `AiStudyScreen.kt`, `StudyHubScreen.kt`, `UserDocument.php`, `UserDocumentController.php`, `AiStudyPrompt.php`, `AiStudyCache.php`, `AiStudyController.php`, & `backend/resources/js/pages/MyDocuments.tsx`: uncaught exception + logcat + device/SWORD diagnostics bundle, full Mobile/Backend/Web MyDocuments custom study books, and opt-in BYO-key Gemini/OpenAI/Anthropic/Ollama AI Study Assistant with editable prompt templates & offline cache)*
  - Add local uncaught-exception capture (`CrashDiagnosticsManager.{kt,android.kt,ios.kt}`) saving stacktrace + device/SWORD diagnostics + Android `logcat`, crash-loop recovery dialog with **Export Diagnostic Bundle** and emergency **Backup Database**.
  - Add **MyDocuments** (`MyDocumentsScreen.kt` + SQLDelight + Backend `UserDocumentController` / Web `/my-documents`) for user-created Markdown/HTML/OSIS study books/pages with scripture links & bookmarking.
  - Add **Optional BYO-Key AI Study Assistant** (`AiStudyService.kt`, `AiStudyScreen.kt`, Backend `AiStudyController.php`): multi-provider BYO key config (Gemini, OpenAI, Anthropic, Ollama/custom), editable prompt templates, per-verse/selection AI queries, and offline AI response cache.
- [x] **AN.16 — Comprehensive AndBible Parity Tests & Full Verification Sweep** *(Completed & verified: Backend `AndBibleParityTest.php` + `AndroidBibleApiParityTest.php` + `WebFeaturePagesTest.php` 23/23 tests / 117 assertions green, Web `tsc --noEmit` + Vite production build `853 modules` green, Mobile `AndBibleParityTest.kt` + 334/334 Gradle unit tests green + `:composeApp:assembleDebug` APK built)*
  - Add Backend `AndBibleParityTest.php` and Mobile `AndBibleParityTest.kt`; verify full Backend PHPUnit, Web `tsc` + Vite build, and Mobile Gradle (`:composeApp:testDebugUnitTest :composeApp:assembleDebug`).
