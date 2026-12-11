---
applyTo: '**'
lastUpdated: '2026-12-11'
chatSession: 'session-003'
projectName: 'HisWord'
---

# Project Memory — HisWord

> **AGENT INSTRUCTIONS:** Always read this file FIRST before starting any new conversation. Update after completing tasks, making decisions, or when user says "remember this".

---

## Current Focus

**Architecture:** SWORD-only across Backend, Web, and Mobile (YES1/YES2/Bintex reader support retired on 2026-11-30)
**Current Branch:** main
**Master Tracker:** `docs/PROJECT_TRACKER.md`, **Autonomous QA Tracker:** `docs/testing/AUTONOMOUS_TESTING_TRACKER.md`, **SWORD Module Verification Matrix:** `docs/testing/SWORD_MODULE_VERIFICATION_MATRIX.md`, **iPhone Duo / iPad Guide & Tracker:** `docs/IPHONE_DUO_ADAPTIVE_LAYOUT_GUIDE.md`, & **Android Foldables Guide & Tracker:** `docs/ANDROID_FOLDABLES_ADAPTIVE_LAYOUT_GUIDE.md` (Guide: `docs/testing/HISWORD_AUTONOMOUS_TESTING_GUIDE.md`) — **100% FULL ECOSYSTEM PARITY + EDITORIAL SANCTUARY UI MODERNIZATION + FULL/PARTIAL HIGHLIGHTS + END-TO-END TTS + MODULE-BY-MODULE SWORD VERIFICATION + IPHONE DUO / IPAD & ANDROID FOLDABLES ADAPTIVE ARCHITECTURE COMPLETE** across ALL 8 reference repositories + **NativePHP Desktop (`PL.5`, `nativephp/desktop ^2.6`)**, `EX.7` Glance/WidgetKit VOTD, `EX.8` Sentry SDK, Firebase `hisword-144`, 40 Web / 43 Mobile UI locales (`ar`/`fa`/`he` RTL). **iPhone Duo/iPad & Android Foldables Adaptive Architecture Complete (2026-12-11):** Ported all §§0–11 for iOS (`mobile/iosApp` iOS 17.0 target, `project.yml`, `Info.plist`, `iOSApp.swift` outer `GeometryReader` + `#if compiler(>=6.4)` iOS 27.1 `toolbarVerticalEdge` + `-HisWordDebugVerticalBarEdge`, `IosWindowSceneHelper`, `XCODE_CLOUD_DUO_GUIDE.md`) AND Android Foldables (`androidx.window:window:1.3.0`, `AndroidManifest.xml` `resizeableActivity="true"` + predictive back + freeform min size, `MainActivity.kt` `WindowInfoTracker` + `WindowMetricsCalculator` + `--es hisword_debug_posture book|tabletop|flat|clear`, Book Mode hinge-aligned Bookmarks Split View & Parallel Reader, Tabletop Mode hands-free Bible Reader Study Deck), enforced by dual iOS & Android static API guards in `.github/workflows/ci.yml`. Verified with **366/366 mobile unit tests** (`14/14` `AdaptiveLayoutTest`) and 10 live visual proofs (`docs/screenshots/adaptive/` & `docs/screenshots/foldables/`), catching and fixing `BUG-29` (Compose `widthIn` order), `BUG-30` (sidebar `statusBarsPadding()`), and `BUG-31` (Book Mode Bookmarks `FlowRow` actions). **31 total real bugs caught & fixed (`BUG-01`–`BUG-31`)**.
**Firebase Project:** `hisword-144` (Auth Email/Google/Apple enabled; Firestore rules/indexes deployed; secrets strictly gitignored in `credentials.md`, `mobile/composeApp/google-services.json`, `mobile/iosApp/iosApp/GoogleService-Info.plist`)
**Bundled Offline Assets:** SIL fonts (`GentiumPlus-R.ttf`, `SILEOT.ttf`, `CharisSILR.ttf`, `Padauk.ttf`) in `backend/public/fonts/`; starter SWORD ZIPs (`KJV.zip`, `MHCC.zip`, `Robinson.zip`, `strongsrealgreek.zip`, `strongsrealhebrew.zip`) in `mobile/composeApp/src/androidMain/assets/sword/`; desktop icon in `backend/public/icon.png`.
**Next Priorities (Deferred Final Release Phase):**
1. Hands-on QA (`QA.1`–`QA.48`) across Web, Android emulator/device, iOS Xcode, and NativePHP Desktop (`composer run native:install && composer run native:dev`).
2. Run `composer update` audit pass & Billing / Payments / Production Launch last: Play Console & App Store Connect subscriptions (`hisword_sync_monthly`, `hisword_sync_yearly`), `firebase deploy --only functions`, Sentry DSN (`hiswordSentryDsn`), and production web hosting.

---

## Reference & Inspiration Repositories (DO NOT MODIFY)

All sibling folders in the workspace are **reference/inspiration only**:
- `../pocketsword` — Legacy PocketSword iOS + PHP/KMP SWORD work
- `../pocketsword/ecosystem/andbible` — AndBible SWORD features & UX reference
- `../pocketsword/ecosystem/bishop` — CrossWire Bishop mobile SWORD reference
- `../pocketsword/ecosystem/ezra` — Ezra Bible App study tools / tagging / study pad reference
- `../pocketsword/ecosystem/xiphos` — Xiphos SWORD client reference
- `../pocketsword/ecosystem/bibletime` — BibleTime SWORD client reference
- `../pocketsword/ecosystem/jsword` — JSword engine reference
- `../androidbible`, `../androidbible-api`, `../androidbible-kmp` — Yukuku's active `androidbible` project & ports (reference only; YES/Bintex reader retired in HisWord)

---

## Project Identity

- **App Name:** HisWord
- **Package:** `com.adventdigital.hisword`
- **GitHub:** https://github.com/maxymurm/hisword
- **Developer:** Maxwell Murunga (@maxymurm) / Advent Digital

---

## Tech Stack

### Backend (`/backend`)
- Laravel 12, PHP 8.4
- Pure-PHP SWORD engine (`app/Services/Sword/`)
- PostgreSQL 16, Redis 7, Meilisearch
- Laravel Reverb (WebSocket, Pusher protocol)
- Laravel Horizon (queues), Laravel Sanctum (auth), Filament 3 (admin)
- Inertia.js + React 19 + Tailwind CSS 4 (web frontend)

### Mobile (`/mobile`)
- Compose Multiplatform (Android + iOS)
- Kotlin 2.1+, shared `commonMain`
- Pure-Kotlin SWORD engine (`composeApp/src/commonMain/kotlin/com/adventdigital/hisword/data/sword/`)
- Koin 4 (DI), SQLDelight 2, Ktor 3, Voyager, kotlinx.serialization

---

## SWORD Engine Architecture

### PHP Backend (`backend/app/Services/Sword/`)
- `SwordManager.php` — High-level API (`readVerse`, `readChapter`, `hasDataFiles`)
- `BibleReaderFactory.php` — Facade delegating to `SwordManager`
- `ConfParser.php` — `.conf` parser
- `SwordSearcher.php` — FTS5 full-text search
- `ModuleInstaller.php` & `RepositoryBrowser.php` — CrossWire catalog + ZIP installation
- Readers: `ZTextReader`, `RawTextReader`, `ZComReader`, `RawComReader`, `ZLDReader`, `RawLD4Reader`, `RawGenBookReader`
- Filters: `OsisFilter`, `GbfFilter`, `ThmlFilter`, `TeiFilter`, `PlainFilter`

### Kotlin Mobile (`mobile/composeApp/src/commonMain/kotlin/com/adventdigital/hisword/`)
- `data/sword/` — `SwordManager`, `SwordModuleConfig`, `SwordVersification`, `SwordVersificationRegistry`, `SwordModuleInitializer`, `ParallelPassageRegistry`, readers (`ZTextReader`, `RawTextReader`, `ZComReader`, `RawComReader`, `RawLD4Reader`, `ZLDReader`, `RawGenBookReader`), filters (`OsisTextFilter` with rich segments/footnotes/cross-refs/Strong's, `GbfTextFilter`, `ThmlTextFilter`, `TeiTextFilter`)
- `data/billing/` — `SubscriptionManager`, `BillingPlatformBridge` (Google Play / StoreKit 2 paid sync paywall gate)
- `data/sync/` — `FirestoreSyncClient` (strictly gated by `SubscriptionManager.isCloudSyncAllowed`), `SyncEngine`, `ReverbClient`
- `data/repository/SwordBibleReader.kt` — Implements `BibleReader` with SQLite `verse_cache` offline search index + binary fallback
- `di/AppModule.kt` — Koin DI wiring `SubscriptionManager`, `FirestoreSyncClient`, `HisWordApiClient`, `ReverbClient`, `SyncConflictResolver`, `SyncEngine`, `SyncManager`

---

## ARI Encoding (Module-Neutral Verse Reference)
```
ari = (bookId shl 16) or (chapter shl 8) or verse
bookId: 1-66 (Genesis=1, Revelation=66)
chapter: 1-150
verse: 1-176
```
Mapped to/from SWORD OSIS IDs via `SwordBibleReader` / `SwordVersification`.

---

## Sync Protocol
- **GID**: UUID v4 per marker/label/progress mark
- **Revision & SyncShadow**: Delta sync with conflict detection (`POST /api/v1/sync/markers`)
- **Echo prevention**: Reverb events on `private-user.{userId}` carry `device_id`
- **Broadcasting Auth**: `POST /api/v1/broadcasting/auth` (Sanctum Bearer)

---

## Recent Decisions

### 2026-11-30 — Retire YES/YES2/Bintex Reader Support (SWORD-Only)
- **Decision:** Removed all YES1/YES2/Bintex reader code, catalog endpoints, seeders, migrations, and UI toggles from `hisword/backend` and `hisword/mobile`.
- **Rationale:** `yukuku/androidbible` is actively maintained upstream, so maintaining a separate YES2 reader is unnecessary; `hisword` focuses exclusively on SWORD modules while keeping `androidbible` and `pocketsword/ecosystem/*` (`andbible`, `bishop`, `ezra`, `xiphos`, `bibletime`, `jsword`) for reference and UX inspiration.
