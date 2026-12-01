# HisWord — Master Status & Remaining Work Tracker

> **Last Audited:** 2026-11-30  
> **Architecture:** SWORD-Only (YES1/YES2/Bintex retired) — Laravel 12 + React 19/Inertia (Web) + Compose Multiplatform (Android & iOS)  
> **Purpose:** Single source of truth for everything implemented, partially wired, stubbed, or still pending across **Backend**, **Web**, and **Mobile**. Track items one by one by checking off `- [ ]` → `- [x]`.

---

## 1. Feature Status Matrix (Verified Against Codebase)

Legend: **Done** = implemented & wired end-to-end | **Partial** = core exists, gaps/wiring remain | **Stub** = placeholder/unwired | **Missing** = not yet built

| Feature Area | Backend (Laravel 12) | Web (React 19 / Inertia) | Mobile (KMP Android/iOS) | Key Remaining Gap |
|---|---|---|---|---|
| **SWORD Bible Reading** | **Done** (`ZText`, `RawText`) | **Done** (`Reader.tsx`) | **Partial** (`ZText` only) | Mobile missing `RawTextReader` & non-KJV versifications; `HomeScreen` still opens legacy `BibleScreen` |
| **SWORD Commentaries** | **Done** (`ZCom`, `RawCom`) | **Done** (`CommentaryPanel`) | **Partial** (`RawCom` only) | Mobile missing `ZComReader` (most CrossWire commentaries are `zCom`) |
| **SWORD Dictionaries / Lexicons** | **Done** (`RawLD`, `ZLD`) | **Done** (`DictionaryPopup`) | **Partial** (`RawLD4`, `ZLD`) | Mobile lacks inline clickable Strong's/morph tags & general dictionary browser |
| **SWORD GenBooks** | **Partial** (`RawGenBookReader` only) | **Missing** | **Partial** (`RawGenBookReader` only) | No GenBook controller, routes, or tree-navigation UI on Web or Mobile |
| **CrossWire Module Manager** | **Done** (`RepositoryBrowser`, `ModuleInstaller`) | **Done** (`Modules.tsx`, `ModuleWizard`) | **Missing** | Mobile `VersionsScreen` only lists local files; no in-app browse/download/uninstall |
| **Bookmarks** | **Done** (CRUD + folders) | **Done** (`Bookmarks.tsx`) | **Partial** (`BookmarksScreen`) | Sync contract mismatch with backend; no folders UI on mobile; `HomeScreen` count is `0` |
| **Full-Verse Highlights** | **Done** (8 colors) | **Done** (8 colors) | **Partial** (4–6 colors) | Sync contract mismatch; `VerseContextMenu` not wired into `BibleReaderScreen` |
| **Partial Highlights (Word Range)** | **Partial** (DB columns exist) | **Missing** | **Missing** | Backend DB has `text_range_start`/`end`, not returned in `ReaderController` or supported in Web/Mobile UI or SQLDelight |
| **Multiple Highlights per Verse** | **Partial** (DB allows rows) | **Missing** | **Missing** | Web maps 1 color per verse; Mobile `highlightCache` is `Map<Int, Int>` (overwrites previous highlight) |
| **Smart Notes & Labels / Topics** | **Partial** (`Note`, `Tag`, `StudyPad`) | **Done** (`Notes`, `Tags`, `StudyPad`) | **Partial** (`NoteEditorSheet`, `LabelManager`, `StudyPad`) | Backend lacks `/api/v1/labels` API; Mobile `NoteEditorSheet`/`LabelManager` unwired from reader; StudyPad stored in `Settings` (not SQLDelight/synced) |
| **Pins & Progress Marks** | **Done** (`PinController`) | **Done** (`Pins.tsx`) | **Partial** (SQLDelight only) | Mobile has `ProgressRepositoryImpl` but no Pins / Progress Marks UI |
| **Sync Architecture & Reverb** | **Partial** (2 parallel systems) | **Partial** (`useSync.ts`, `syncQueue.ts`) | **Partial** (2 parallel classes) | Mobile `ApiService` endpoints & payloads don't match backend `routes/api.php`; `SyncEngine` & `ReverbClient` not wired in Koin |
| **Parallel / Split-Screen Reader** | **Done** (`/api/read/...`) | **Partial** (2-pane + `WorkspaceTabs`) | **Partial** (`SplitReaderScreen`) | Mobile `SplitReaderScreen` unreachable from UI, no synchronized scroll or nav bar; no Bible+Commentary split |
| **Verse Comparison** | **Missing** (no compare API) | **Missing** | **Stub** (`CompareScreen`) | Mobile calls nonexistent `/api/v1/bible/compare`; should read offline SWORD modules & be wired from verse menu |
| **Cross-References** | **Done** (`CrossReferenceController`) | **Partial** (`CrossReferences.tsx`) | **Partial** (`CrossReferenceScreen`) | Inline OSIS `<note type="crossReference">` not rendered in Web `ReaderController` (`null`) or Mobile `OsisTextFilter`; screen unwired from reader |
| **Footnotes** | **Partial** (`OsisFilter` only) | **Stub** (`footnotes: null`) | **Missing** | `ReaderController` hardcodes `'footnotes' => null`; Mobile `OsisTextFilter` strips `<note>` tags |
| **Parallel Passages (Harmonies)** | **Missing** | **Missing** | **Missing** | No Gospel harmony / synoptic parallel passage index or viewer |
| **Offline Full-Text Search** | **Done** (`SwordSearcher` FTS5) | **Done** (`Search.tsx`, `AdvancedSearchPanel`) | **Partial** (`EngineSearchScreen`) | Mobile does slow brute-force chapter scan (no SQLite FTS5 index), unreachable from `HomeScreen`, no click-to-verse navigation |
| **Reading Plans** | **Done** (`ReadingPlanController`) | **Done** (`Plans/Index`, `Show`) | **Partial** (`ReadingPlanScreen`) | Mobile API paths mismatch backend; tapping a day doesn't open passage in reader; no bundled offline starter plans |
| **Daily Devotionals** | **Done** (wired to SWORD `readDictionaryEntry`) | **Done** (`Devotionals/Index`, `Show`) | **Partial** (`DevotionsScreen`) | Mobile calls legacy `/api/v1/devotionals/{id}` instead of offline SWORD devotional or backend `/{module}/today` |
| **Word Study (Strong's / Morph)** | **Done** (`WordStudyController`) | **Done** (`WordStudyPanel`) | **Partial** (`WordStudyScreen`) | Mobile words not tappable inside reader; occurrence scan is brute-force; no Robinson morphology popup |
| **Songs & Hymns** | **Missing** | **Missing** | **Partial** (`SongsScreen`) | Mobile has UI + SQLDelight tables, but no backend endpoints or GenBook hymnal wiring |
| **Audio Bible & TTS** | **Done** (`AudioController`) | **Done** (`AudioPlayer.tsx`) | **Missing** | No audio player or platform TTS on Mobile |
| **Verse Image Cards** | **Done** (`VerseImageController`) | **Done** (`VerseImageModal.tsx`) | **Missing** | Mobile `PlatformShareManager` shares plain text only |
| **Export & Print** | **Partial** (MD/HTML/JSON) | **Done** (`Export.tsx`, `PrintController`) | **Partial** (`MarkerExportService`) | No real DOCX (`PhpWord`) or PDF export; no mobile import/backup UI |
| **Widgets / Crash Reporting / Auth** | **Done** (Sanctum; no `/auth/social`) | **Done** (Auth + PWA) | **Partial** (WorkManager & Credential Mgr done) | Mobile `VotdWidgetManager` & `CrashReporter` (Sentry) are stubs; `TokenStorage` unencrypted; backend missing `/api/v1/auth/social` |

---

## 2. Detailed Pending Work Tracker

### Priority 0 — Critical Wiring & Contract Alignment (Do First)

These are the highest-leverage fixes because several already-built features cannot talk to each other until these are resolved.

- [ ] **P0.1 — Align Mobile `ApiService.kt` with Backend `routes/api.php`**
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
- [ ] **P0.3 — Consolidate Dual Sync Engines (Mobile & Backend)**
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
- [ ] **AN.4 — Smart Notes, Backlinks & Verse-Link Indexing**
  - Wire `NoteEditorSheet.kt` into `BibleReaderScreen` with Markdown preview & `[[Book Ch:V]]` verse-link autocomplete.
  - Add backlink index (when viewing a verse, show notes/StudyPads that link *to* this verse via `[[...]]`).
  - Migrate Mobile `StudyPadScreen` persistence from `multiplatform-settings` JSON blob to SQLDelight tables + sync with backend `StudyPadController`.
  - Add Web rich-text / Markdown toolbar + `[[verse]]` link preview popover in `StudyPad/Editor.tsx` and `Annotations/Notes.tsx`.
- [ ] **AN.5 — Labels / Topics / Tagging Parity**
  - Add `/api/v1/labels` (or `/api/v1/tags`) REST endpoints + sync support on Backend so Mobile `LabelManagerScreen` syncs labels with Web `Tags/Index.tsx`.
  - Wire label assignment directly from `BibleReaderScreen` / `VerseContextMenu` (multi-label per marker).
  - Add Ezra-style tag distribution matrix (book-by-book breakdown of tagged verses) on Web (`Tags/Index.tsx`) and Mobile.
- [ ] **AN.6 — Bookmarks Folders & Pins / Progress Marks**
  - Add bookmark folder organization on Mobile (`BookmarksScreen.kt`) matching backend `bookmark_folders`.
  - Add Mobile UI for Pins / Reading Progress Marks (using existing `ProgressRepositoryImpl` + `progress_marks` / `progress_mark_history` SQLDelight tables).

---

### Priority 1 — Sync Architecture & Authentication

- [ ] **SY.1 — Unify Real-Time WebSocket Channel & Echo Prevention**
  - Confirm backend broadcasts (`MarkerChanged`, `PlanProgressChanged`, `SyncBatchCompleted`, `SyncEntityChanged`) on `PrivateChannel("sync.{userId}")` match Mobile `ReverbClient.kt` channel subscription and `BroadcastingAuthController` (`/api/v1/broadcasting/auth`).
  - Wire `ReverbClient` into Mobile Koin DI and lifecycle (connect on login/foreground, disconnect on logout/background).
- [ ] **SY.2 — Encrypted Token Storage on Mobile**
  - Replace plain `SettingsTokenStorage` in `TokenStorage.kt` with platform `expect`/`actual` secure storage:
    - Android: `EncryptedSharedPreferences` (`androidx.security:security-crypto`) or Android Keystore AES-GCM.
    - iOS: iOS Keychain Services (`Security.SecItemAdd` / `SecItemCopyMatching`).
- [ ] **SY.3 — Backend Social Auth Endpoint (`/api/v1/auth/social`)**
  - Implement `SocialAuthController` verifying Google ID tokens (via Google JWKS / tokeninfo) and Apple Sign-In JWTs (RS256 via `https://appleid.apple.com/auth/keys`), matching Mobile `SocialSignInResult.toAuthRequest()`.
- [ ] **SY.4 — Web Offline Queue, Service Worker Background Sync & Web Push**
  - Verify `public/sw.js` registers Background Sync tag flushing `syncQueue.ts` to `/api/v1/sync/push` when connectivity returns.
  - Complete end-to-end Web Push notification delivery (VAPID key config → `pushNotifications.ts` subscribe → Laravel notification dispatch).
- [ ] **SY.5 — End-to-End Multi-Device Sync Integration Tests**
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
- [ ] **PR.3 — Web Multi-Version Parallel & Persistent Workspaces**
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
- [ ] **CF.3 — Parallel Passages (Gospel Harmony & OT/NT Parallels)**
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
- [ ] **SW.2 — Multi-Versification Support on Mobile**
  - Backend has 6 versifications (`Kjv`, `Kjva`, `Nrsv`, `Catholic`, `Synodal`, `German` + `VersificationRegistry`).
  - Mobile `SwordVersification.kt` currently only implements KJV versification — port `KJVA`, `NRSV`, `Catholic`, `Synodal`, `German`, `Luther`, `Vulgate` (referencing `backend/app/Services/Sword/Versification/` and `pocketsword/ecosystem/jsword`) and map non-KJV modules cleanly to canonical ARI.
- [ ] **SW.3 — In-App CrossWire Repository Browser & Module Installer on Mobile**
  - Build a CrossWire catalog browser screen on Mobile (fetching `mods.d.tar.gz` directly or via backend `/api/v1/modules` + `/api/v1/module-sources`), with category tabs (Bibles, Commentaries, Dictionaries/Lexicons, Devotionals, GenBooks), language filter, download progress bar, ZIP extraction via `SwordModuleInitializer.installFromZip()`, and module uninstall/storage cleanup.
- [ ] **SW.4 — Encrypted (Cipher) Module Unlock UI**
  - Both backend (`ConfParser`/`CipherUtils`) and mobile (`CipherUtils.kt`) support Sapphire II cipher decryption, but neither Web nor Mobile has a UI prompt for users to enter/save a module unlock key (`CipherKey`).
- [ ] **SW.5 — Bundled Starter SWORD Modules for First-Launch Offline Experience**
  - Decide on bundled asset strategy for Android (`composeApp/src/androidMain/assets/sword/`) and iOS (`iosApp` bundle) — e.g. bundle `KJV.zip` + `StrongsRealGreek.zip` + `StrongsRealHebrew.zip` (or prompt one-tap starter pack download during `OnboardingScreen` so first launch has immediate readable Bible text!).

---

### Priority 2 — Reading Plans & Daily Devotionals

- [ ] **RD.1 — Reading Plans End-to-End Integration**
  - Align Mobile `ReadingPlanRepositoryImpl` + `ReadingPlanScreen.kt` with backend `ReadingPlanController` (`subscribe`, `PUT progress`).
  - Make each day's passage reference (`ari_ranges`) clickable in Mobile `ReadingPlanScreen` to open that passage directly in `BibleReaderScreen` with a "Mark Day Complete" banner.
  - Seed built-in starter reading plans (Bible in a Year, NT in 90 Days, Psalms & Proverbs, Chronological) in backend seeder + offline mobile fallback.
  - Add optional daily reading reminder notifications (local Android/iOS notification + Web push).
- [ ] **RD.2 — Daily Devotionals Offline SWORD Support**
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
- [ ] **DW.4 — Fast Word Study Concordance & Morphology Lookup**
  - Index Strong's numbers in SQLite FTS5 / lookup table so `WordStudyScreen` and Web `WordStudyController` show instant occurrence counts, book distribution chart, and all matching verses without linear scanning.
  - Add Robinson's Greek / OSHM Hebrew morphology popup on Web `Reader.tsx` alongside Strong's popup.

---

### Priority 2 — GenBooks, Songs/Hymns, Extensions & Utilities

- [ ] **EX.1 — GenBooks Reader (Backend, Web, Mobile)**
  - **Backend:** Add `GenBookController` + routes (`/api/v1/genbooks`, `/api/v1/genbooks/{module}/tree`, `/api/v1/genbooks/{module}/entry`, plus Web `/books/{module}`) wrapping `RawGenBookReader.php`.
  - **Web:** Build `GenBooks/Index.tsx` & `GenBooks/Show.tsx` with collapsible Table-of-Contents tree sidebar and rendered chapter/section reader.
  - **Mobile:** Build `GenBookScreen.kt` with hierarchical tree navigator using `SwordManager.getGenBookKeys()` / `readGenBookEntry()` (supporting Classics, Confessions, Catechisms, Josephus, etc.).
- [ ] **EX.2 — Songs & Hymns Strategy**
  - Decide whether to back `SongsScreen.kt` exclusively with SWORD GenBook hymnal modules or add backend `/api/v1/song-books` + `/api/v1/songs` endpoints + Web Hymnal page.
- [ ] **EX.3 — Audio Bible & Text-to-Speech (Mobile)**
  - Implement Audio Bible streaming/offline playback (consuming backend `/api/v1/audio/{module}/{book}/{chapter}`) and/or native platform TTS (`TextToSpeech` on Android, `AVSpeechSynthesizer` on iOS) with verse-by-verse auto-scroll highlighting.
- [ ] **EX.4 — Verse Image Card Generator (Mobile)**
  - Add a Compose Canvas / Bitmap verse-card generator on Mobile (matching Web's `VerseImageModal.tsx`) and extend `PlatformShareManager` to share generated PNG image cards via Android `FileProvider` / iOS `UIActivityViewController`.
- [ ] **EX.5 — Real DOCX & PDF Export (Backend & Web)**
  - `Web/ExportController.php` currently exports Markdown & HTML only; add real `.docx` generation (`phpoffice/phpword`) and `.pdf` export (`barryvdh/laravel-dompdf` or print-CSS PDF) for Study Pads, Notes, and Bookmarks.
- [ ] **EX.6 — Mobile Backup / Export & Import UI**
  - Expose `MarkerExportService` + JSON import/backup in Mobile `SettingsScreen` / `BookmarksScreen` (compatible with Web `DataTransfer.tsx`).
- [ ] **EX.7 — Real VOTD Home Screen Widgets (Android & iOS)**
  - **Android:** Replace commented stub in `VotdWidgetManager.android.kt` with real Jetpack Glance (`androidx.glance:glance-appwidget`) `VotdGlanceWidget`, `VotdWidgetReceiver`, `res/xml/votd_widget_info.xml`, and manifest receiver + daily WorkManager refresh.
  - **iOS:** Add a WidgetKit extension target in `iosApp` backed by App Group `UserDefaults`.
- [ ] **EX.8 — Real Sentry Crash Reporting on Mobile**
  - Replace Napier-only stubs in `CrashReporter.android.kt` / `CrashReporter.ios.kt` with Sentry KMP SDK (`io.sentry:sentry-kotlin-multiplatform`), gated on a DSN config value.
- [ ] **EX.9 — Replace Deprecated `ClickableText` in `StudyPadScreen.kt`**
  - Migrate `StudyPadScreen.kt:376` from deprecated `ClickableText` to Compose 1.7 `Text` with `LinkAnnotation.Clickable`.

---

### Priority 3 — Platform Targets, Testing, CI/CD & Production Release

- [ ] **PL.1 — Backend Full Test Suite Hygiene & Performance**
  - Speed up `ZTextReaderTest` / `SwordManagerTest` (currently `RefreshDatabase` re-runs `sword:install-bundled` on every single test method, taking ~9s/test; extract bundled SWORD files once per test class or cache extracted directory).
  - Run full `php artisan test` (all 607 tests) in GitHub Actions CI after pushing `main` and resolve any remaining Feature test failures.
- [ ] **PL.2 — Playwright E2E Tests in CI**
  - Wire existing Playwright specs (`backend/tests/e2e/{accessibility,auth,home,navigation}.spec.ts`) into `.github/workflows/ci.yml`.
- [ ] **PL.3 — iOS Build, Project Config & TestFlight**
  - Verify `iosApp` Xcode project builds against `ComposeApp` framework on macOS.
  - Add `BGTaskSchedulerPermittedIdentifiers` (`com.adventdigital.hisword.sync.refresh`), `CFBundleURLSchemes` (`bible`), and Sign in with Apple entitlement to `iosApp/Info.plist`.
  - Add `GoogleSignIn` Swift package in `iosApp` and wire `GoogleSignInManager.ios.kt`.
  - Add macOS iOS build job to `.github/workflows/ci.yml`.
- [ ] **PL.4 — Android Production Readiness**
  - Configure `ApiConfig.GOOGLE_WEB_CLIENT_ID`, `ApiConfig.BASE_URL` / `WS_URL` via build flavors / `BuildConfig` (instead of hardcoded `10.0.2.2`).
  - Add `proguard-rules.pro` rules for Ktor, kotlinx.serialization, SQLDelight, Koin, WorkManager, and Credential Manager; verify `:composeApp:assembleRelease`.
  - Set up Android release signing & Play Console Internal Track CI job.
- [ ] **PL.5 — Desktop Target (Optional)**
  - Decide whether to add a Compose Multiplatform `jvm("desktop")` target in `mobile/composeApp/build.gradle.kts` (currently Android + iOS only) or keep Desktop served via Web PWA.
- [ ] **PL.6 — Production Backend Deployment Verification**
  - Verify Laravel Forge server provisioning, PostgreSQL 16 + Redis 7 + Meilisearch + Reverb + Horizon supervisor processes, automated PostgreSQL backups, `.env.production` secrets, and Sentry error reporting.
- [ ] **PL.7 — Package Namespace Cleanup (Low Priority / Optional)**
  - Mobile Kotlin source files still live under `package org.androidbible.*` (inherited from scaffold) while Android `applicationId`/`namespace` is `com.adventdigital.hisword`. Decide whether to keep `org.androidbible` internally or refactor package names to `com.adventdigital.hisword`.

---

## 3. Recommended Execution Order (Track One by One)

1. **Sprint 1 (Unblock End-to-End Flow):** `P0.2` (fix mobile navigation + remove duplicate screens) → `SW.1` (`ZComReader` + `RawTextReader`) → `DW.3` (fix commentary panel module filter) → `CF.1`/`CF.2` (inline footnotes & cross-references).
2. **Sprint 2 (Core Study Power — AndBible/Ezra Parity):** `AN.1` & `AN.2` (partial & multiple highlights) → `PR.1` & `PR.2` (synchronized split-screen & offline verse comparison) → `SR.1` & `SR.2` (offline SQLite FTS5 search) → `DW.1` (inline clickable Strong's/morphology).
3. **Sprint 3 (Unified Sync & API Contract):** `P0.1` (align Mobile `ApiService` ↔ Backend routes) → `P0.3` (unify sync engine + Reverb) → `SY.1`–`SY.5` (encrypted tokens, social auth endpoint, E2E sync test).
4. **Sprint 4 (Content & Extensions):** `SW.3` (Mobile CrossWire module downloader) → `EX.1` (GenBooks Web + Mobile) → `RD.1`/`RD.2` (Reading Plans & offline SWORD Devotionals) → `EX.3`–`EX.8` (Audio/TTS, Verse Images, DOCX/PDF, Widgets, Sentry).
5. **Sprint 5 (Release & Ops):** `PL.1`–`PL.6` (CI green across all 607 backend tests + E2E + mobile, iOS Xcode/TestFlight, Android release APK, Forge deploy).
