# HisWord — SWORD Architecture

---

## Overview

HisWord uses a **SWORD-only** module engine across Backend (PHP), Web (React + Inertia), and Mobile (Kotlin Multiplatform).

> **Note:** Earlier experimental support for YES1/YES2 (Bintex) binary modules was retired because `yukuku/androidbible` is actively maintained upstream. Sibling repositories (`androidbible*`, `pocketsword`, and `pocketsword/ecosystem/*`) are retained as read-only reference and UX inspiration.

---

## 1. Backend SWORD Architecture (`/backend`)

```
GET /api/v1/read/{moduleKey}/{book}/{chapter}
         │
         ▼
BibleReaderFactory
         │
         ▼
SwordManager::readChapter($module, $book, $chapter)
         │
         ▼
ZTextReader / RawTextReader / ZComReader / RawComReader / ZLDReader / RawLD4Reader / RawGenBookReader
         │
         ▼
OsisFilter / GbfFilter / ThmlFilter / TeiFilter / PlainFilter
         │
         ▼
Structured verse output (raw, html, plain, strongs_data)
```

---

## 2. Mobile SWORD Architecture (`/mobile`)

```kotlin
interface BibleReader {
    suspend fun readChapter(moduleKey: String, bookId: Int, chapter: Int): List<Verse>
    suspend fun readVerse(moduleKey: String, ari: Int): Verse?
    suspend fun hasDataFiles(moduleKey: String): Boolean
    suspend fun search(moduleKey: String, query: String, maxResults: Int = 200): List<SearchResult>
    suspend fun getModuleInfo(moduleKey: String): ModuleInfo?
}
```

`SwordBibleReader` implements `BibleReader` on top of `SwordManager` (`commonMain`), reading directly from compressed/raw SWORD module files on Android and iOS.

---

## 3. Versification & Canonical ARI Encoding

SWORD modules declare versification systems (`KJV`, `KJVA`, `NRSV`, `Catholic`, `Synodal`, `German`, `Luther`, `Vulgate`).
Verse references for bookmarks, highlights, notes, and reading progress use a compact 24-bit integer **ARI (Absolute Reference Integer)** so user annotations remain module-neutral:

```kotlin
fun encode(bookId: Int, chapter: Int, verse: Int): Int =
    (bookId shl 16) or (chapter shl 8) or verse
// bookId: 1..66 (Genesis=1, Revelation=66)
```

---

## 4. Markup Rendering

| Source Markup | Filter | Capabilities |
|---------------|--------|--------------|
| OSIS XML | `OsisFilter.php` / `OsisTextFilter.kt` | Red-letter, Strong's numbers, morphology, footnotes, cross-refs, section titles |
| GBF | `GbfFilter.php` / `GbfTextFilter.kt` | Legacy General Bible Format tags |
| ThML | `ThmlFilter.php` / `ThmlTextFilter.kt` | Theological Markup Language |
| TEI | `TeiFilter.php` / `TeiTextFilter.kt` | Dictionaries & lexicons |
| Plain | `PlainFilter.php` | Plain text modules |

---

## 5. Sync Architecture

Markers (bookmarks, highlights, notes), labels, and reading progress sync across devices using UUID `gid` identifiers, revision tracking (`SyncShadow`), and real-time WebSocket broadcasts over **Laravel Reverb** (`private-user.{userId}` authenticated via Sanctum Bearer tokens).

---

## 6. Module Download Flow (CrossWire & SWORD Repositories)

1. `RepositoryBrowser` fetches `mods.d.tar.gz` from configured SWORD repositories (e.g. CrossWire).
2. `ModuleInstaller` (backend) / `SwordModuleInitializer` (mobile) downloads and extracts module archives into `mods.d/` and `modules/`.
3. `ConfParser` / `SwordModuleConfig` parses `.conf` metadata (`ModDrv`, `DataPath`, `Versification`, `SourceType`, `CipherKey`).
