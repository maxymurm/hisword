# HisWord

A comprehensive, cross-platform Bible study application powered by the **SWORD engine** — supporting 10,000+ free Bible versions, commentaries, dictionaries, lexicons, and general books from CrossWire and compatible SWORD repositories.

Available on **Android**, **iOS**, and **Web**.

---

## Repository Structure

```
hisword/
├── backend/            ← Laravel 12 API + Web frontend (PHP 8.4)
├── mobile/             ← Compose Multiplatform app (Android + iOS)
├── docs/               ← Architecture, migration, API reference
│   ├── ARCHITECTURE.md ← SWORD engine & sync architecture
│   ├── MIGRATION.md    ← Legacy repo migration notes
│   └── PROJECT_DOCUMENTATION.md
├── agents/             ← AI agent automation docs
└── .github/
    └── instructions/memory.instruction.md
```

---

## Reference & Inspiration Repositories (Read-Only)

Other repositories in the parent workspace are kept strictly for **reference and inspiration** (not maintained as part of HisWord):

| Repo / Path | Role |
|-------------|------|
| `../pocketsword` | Original iOS/PHP/KMP SWORD implementation |
| `../pocketsword/ecosystem/andbible` | Reference: AndBible (Android/Vue.js SWORD study features) |
| `../pocketsword/ecosystem/bishop` | Reference: CrossWire Bishop mobile SWORD app |
| `../pocketsword/ecosystem/ezra` | Reference: Ezra Bible App (tagging, word study, study pad UX) |
| `../pocketsword/ecosystem/xiphos` | Reference: Xiphos desktop SWORD client |
| `../pocketsword/ecosystem/bibletime` | Reference: BibleTime desktop SWORD client |
| `../pocketsword/ecosystem/jsword` | Reference: JSword Java SWORD engine |
| `../androidbible*` | Reference only: Yukuku's active `androidbible` project (YES/Bintex reader support retired in HisWord; ARI & sync concepts referenced) |

---

## Technology Stack

### Backend (`/backend`)
- **Framework:** Laravel 12 + PHP 8.4
- **Engine:** Pure-PHP SWORD engine (`zText`, `RawText`, `zCom`, `RawCom`, `zLD`, `RawLD4`, `RawGenBook` + OSIS/GBF/ThML/TEI filters)
- **Database:** PostgreSQL 16
- **Cache/Queue:** Redis 7 + Laravel Horizon
- **WebSocket:** Laravel Reverb (Pusher protocol)
- **Search:** SWORD FTS5 + Meilisearch
- **Auth:** Laravel Sanctum (Bearer tokens + Google/Apple OAuth)
- **Admin:** Filament 3
- **Web Frontend:** Inertia.js + React 19 + Tailwind CSS 4

### Mobile (`/mobile`)
- **Platform:** Compose Multiplatform (Android + iOS)
- **Language:** Kotlin 2.1+ (`commonMain` shared architecture)
- **Engine:** Pure-Kotlin KMP SWORD engine (`ZTextReader`, `RawComReader`, `RawLD4Reader`, `ZLDReader`, `RawGenBookReader`)
- **DI:** Koin 4
- **Database:** SQLDelight 2 (multiplatform SQLite)
- **Networking:** Ktor 3
- **Serialization:** kotlinx.serialization

---

## Developer

Maxwell Murunga (@maxymurm) / Advent Digital
