---
applyTo: '**'
lastUpdated: '2026-11-30'
chatSession: 'session-002'
projectName: 'HisWord'
---

# Project Memory — HisWord

> **AGENT INSTRUCTIONS:** Always read this file FIRST before starting any new conversation. Update after completing tasks, making decisions, or when user says "remember this".

---

## Current Focus

**Architecture:** SWORD-only across Backend, Web, and Mobile (YES1/YES2/Bintex reader support retired on 2026-11-30)
**Current Branch:** main
**Next Priorities:**
1. Verify backend `php artisan test` and frontend `npm run build` in an environment with PHP 8.4 + Node 22 installed (or via GitHub Actions CI).
2. Complete native platform SDK integrations currently stubbed in mobile:
   - `SocialSignIn.android.kt` (Google Credential Manager) & `SocialSignIn.ios.kt` (GIDSignIn / `ASAuthorizationController`)
   - `BackgroundSyncScheduler.android.kt` (WorkManager) & `BackgroundSyncScheduler.ios.kt` (`BGTaskScheduler`)
3. Optionally build and smoke-test an Android debug APK (`:composeApp:assembleDebug`) on an emulator/device.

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
- Pure-Kotlin SWORD engine (`composeApp/src/commonMain/kotlin/org/androidbible/data/sword/`)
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

### Kotlin Mobile (`mobile/composeApp/src/commonMain/kotlin/org/androidbible/`)
- `data/sword/` — `SwordManager`, `SwordModuleConfig`, `SwordVersification`, `SwordModuleInitializer`, readers (`ZTextReader`, `RawComReader`, `RawLD4Reader`, `ZLDReader`, `RawGenBookReader`), filters (`OsisTextFilter`, `GbfTextFilter`, `ThmlTextFilter`, `TeiTextFilter`)
- `data/repository/SwordBibleReader.kt` — Implements `BibleReader`
- `domain/repository/BibleReader.kt` — `BibleReader` interface & `BibleReaderFactory`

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
