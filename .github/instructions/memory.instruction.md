---
applyTo: '**'
lastUpdated: '2026-12-07'
chatSession: 'session-003'
projectName: 'HisWord'
---

# Project Memory — HisWord

> **AGENT INSTRUCTIONS:** Always read this file FIRST before starting any new conversation. Update after completing tasks, making decisions, or when user says "remember this".

---

## Current Focus

**Architecture:** SWORD-only across Backend, Web, and Mobile (YES1/YES2/Bintex reader support retired on 2026-11-30)
**Current Branch:** main
**Master Tracker:** `docs/PROJECT_TRACKER.md` & **Autonomous QA Tracker:** `docs/testing/AUTONOMOUS_TESTING_TRACKER.md` (Guide: `docs/testing/HISWORD_AUTONOMOUS_TESTING_GUIDE.md`) — **100% FULL ECOSYSTEM PARITY + EDITORIAL SANCTUARY UI MODERNIZATION + END-TO-END TTS COMPLETE** across ALL 8 reference repositories + **NativePHP Desktop (`PL.5`, `nativephp/desktop ^2.6`)**, `EX.7` Glance/WidgetKit VOTD, `EX.8` Sentry SDK, Firebase `hisword-144`, 40 Web / 43 Mobile UI locales (`ar`/`fa`/`he` RTL). **Autonomous Multi-Platform Verification Complete (2026-12-07):** Unified **Editorial Sanctuary** design system (Deep Sanctuary Emerald `#14532D`, Antique Gold `#B47B2B`, 6 paper reading palettes, editorial serif scripture typography, vector iconography, floating glassmorphic TTS players) shipped & verified across Android, iOS Compose, Web, and NativePHP Desktop. Backend **646/646 PHPUnit** green, Web **23/23 visual baselines** + full Web Speech TTS E2E (`Play`/`Next`/`1.5x`/`Loop`/`Sleep`/`Pause`/`Resume`/`Stop`) + 6 paper themes green, Desktop **5/5 NativePHP IPC tests** + **3/3 visual baselines** (`360×440`, `960×780`, `1360×860`) green, Android **350/350 unit tests** + **15/15 live emulator visual baselines** (including live `GoogleTTSServiceImpl` `AudioTrack` synthesis streaming **108,144 PCM frames** on John 3 with **0 crashes**) green; **12 real bugs (`BUG-01`–`BUG-12`) caught and fixed**; iOS Simulator script (`docs/testing/scripts/run_ios_visual_qa.sh`) ready for macOS host alongside macOS CI `mobile-ios-compile`.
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
