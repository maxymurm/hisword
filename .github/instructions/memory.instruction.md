---
applyTo: '**'
lastUpdated: '2026-12-10'
chatSession: 'session-003'
projectName: 'HisWord'
---

# Project Memory — HisWord

> **AGENT INSTRUCTIONS:** Always read this file FIRST before starting any new conversation. Update after completing tasks, making decisions, or when user says "remember this".

---

## Current Focus

**Architecture:** SWORD-only across Backend, Web, and Mobile (YES1/YES2/Bintex reader support retired on 2026-11-30)
**Current Branch:** main
**Master Tracker:** `docs/PROJECT_TRACKER.md`, **Autonomous QA Tracker:** `docs/testing/AUTONOMOUS_TESTING_TRACKER.md`, & **SWORD Module Verification Matrix:** `docs/testing/SWORD_MODULE_VERIFICATION_MATRIX.md` (Guide: `docs/testing/HISWORD_AUTONOMOUS_TESTING_GUIDE.md`) — **100% FULL ECOSYSTEM PARITY + EDITORIAL SANCTUARY UI MODERNIZATION + FULL/PARTIAL HIGHLIGHTS + END-TO-END TTS + MODULE-BY-MODULE SWORD VERIFICATION COMPLETE** across ALL 8 reference repositories + **NativePHP Desktop (`PL.5`, `nativephp/desktop ^2.6`)**, `EX.7` Glance/WidgetKit VOTD, `EX.8` Sentry SDK, Firebase `hisword-144`, 40 Web / 43 Mobile UI locales (`ar`/`fa`/`he` RTL). **Module-by-Module SWORD Verification Complete (2026-12-09):** Verified **32 real CrossWire/AndBible/eBible SWORD modules + Built-in Hymnal** across **ALL 12 binary drivers** (`zCom`, `zCom4`, `RawCom`, `RawCom4`, `RawFiles`, `zLD`, `RawLD`, `RawLD4`, `RawGenBook`, `zText`, `zText4`, `RawText`), **4 markup filters** (`OSIS`, `ThML`, `GBF`, `TEI`), **Sapphire II cipher**, **non-KJV versifications** (`Catholic` Deuterocanon `Tob 1`, `Leningrad`, `Synodal`, `Vulg`), **RTL Hebrew (`WLC` `hbo`) & Arabic (`AraSVD`)**, **Polytonic Greek (`SBLGNT`)**, and **Cyrillic (`RusSynodal`)** across PHP Engine, Web Playwright E2E (`sword_modules_verification.spec.ts`, 15 PNGs), Mobile Kotlin KMP (`RealSwordModulesIntegrationTest`, 31/31 real modules PASS), and live Android Emulator (`emulator-5554`). Caught and fixed **16 additional real bugs (`BUG-13`–`BUG-28`, 28 total)** including critical Android/iOS `zLD` streaming zlib inflate (`ZlibDecompressor`), AndBible `/zip/` URLs, streaming `indexTextModule()` OOM fix, `DidacheEnglish` `DataPath` discovery, Catholic Deuterocanon Web routing, Web Dictionary `[object Object]`, `hbo` RTL alignment, `DevotionsScreen` Dark Mode heading contrast, **and full cross-platform paragraph/line-break & `.prose` editorial typography parity across ALL 5 PHP filters, Web/Desktop CSS, ALL 4 Mobile Kotlin SWORD filters, and Mobile GenBook/Devotions/Dictionary Compose screens (`BUG-24`–`BUG-28`)**.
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
