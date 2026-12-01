# HisWord — Songs & Hymns Architecture (`EX.2`)

> **Status:** Implemented End-to-End (Backend + Web + Mobile + SWORD GenBook Hybrid)  
> **Decision:** Hybrid model combining a dedicated structured **SongBook / Song** schema + REST API + Web Hymnal UI **with** native **SWORD GenBook** hymnal discovery on both Web and Mobile.

---

## 1. Why the Hybrid Architecture?

| Need | SWORD GenBook Only | Dedicated SongBook API Only | **HisWord Hybrid (Implemented)** |
|---|---|---|---|
| Custom church hymnals (e.g., SDA Hymnal, *Nyimbo za Kristo*, local worship books) | Hard (must compile `.bks`/`.bdt` binaries) | Native DB/JSON import | **Native DB/JSON + SWORD GenBooks** |
| Structured metadata (`number`, `tune`, `key`, `meter`, `scripture_ref`) | Unstructured HTML/OSIS | First-class columns | **First-class columns** |
| Instant offline access on first launch | Requires module download | Requires sync | **Built-in offline starter hymns + SQLDelight cache + SWORD GenBooks** |
| CrossWire community GenBook hymnals | Native | Not supported | **Automatically surfaced in both Web `/songs` and Mobile `SongsScreen`** |

---

## 2. Database Schema & Seeding

- **Migration:** `backend/database/migrations/2026_03_04_000001_create_songs_tables.php`
  - `song_books`: `id`, `slug` (unique), `title`, `description`, `language`, `is_active`, timestamps.
  - `songs`: `id`, `song_book_id` (FK cascade), `number`, `title`, `lyrics`, `author`, `tune`, `key`, `meter`, `scripture_ref`, timestamps.
- **Models:** `App\Models\SongBook`, `App\Models\Song`.
- **Starter Seeder:** `Database\Seeders\HymnalSeeder` (`php artisan db:seed --class=HymnalSeeder`) seeds 8 public-domain *Classic Christian Hymns* (Amazing Grace, Holy Holy Holy, It Is Well with My Soul, Blessed Assurance, Be Thou My Vision, A Mighty Fortress, Come Thou Fount, What a Friend We Have in Jesus).

---

## 3. REST API & Web Routes

### Authenticated REST API (`/api/v1`)
- `GET /api/v1/song-books` — List active songbooks with `songs_count`.
- `GET /api/v1/song-books/{songBook}/songs` — List all hymns ordered by hymn number.
- `GET /api/v1/songs/search?q=<query>` — Search by hymn number, title, author, or lyrics.

### Web UI (React 19 / Inertia)
- `GET /songs` (`resources/js/pages/Songs/Index.tsx`) — Search bar, Songbooks grid, and auto-discovered SWORD GenBook hymnals.
- `GET /songs/{slug}?number=<n>` (`resources/js/pages/Songs/Show.tsx`) — Split sidebar hymn index, lyric sheet with A-/A+ font sizing, metadata badges (`Author`, `Tune`, `Key`, `Meter`, `Scripture`), and Prev/Next hymn navigation.

---

## 4. Mobile Implementation (KMP)

- **Local Persistence:** SQLDelight `song_books` & `songs` tables in `Sync.sq` + `SongRepositoryImpl.kt`.
- **UI:** `com.adventdigital.hisword.ui.screens.songs.SongsScreen` combines:
  1. Synced SQLDelight `song_books` / `songs` (via `ApiService.getSongBooks()` / `getSongs()`).
  2. Installed SWORD GenBook hymnal modules via `SwordManager.getGenBookModules()`.
  3. Built-in offline public-domain starter hymns so worship lyrics work immediately with zero network.

---

## 5. Adding Custom Church Hymnals

To import a new hymnal (e.g., *Nyimbo za Kristo* or a denominational hymnal):
1. Create a seeder or admin import creating a `SongBook` row (e.g., `slug = 'nyimbo-za-kristo'`, `language = 'sw'`).
2. Bulk-insert `Song` rows with `number`, `title`, `lyrics`, `author`, `tune`, `key`, `meter`, `scripture_ref`.
3. Mobile clients automatically pull the new book into local SQLDelight via `SongRepository.syncSongBooks()`, and Web surfaces it immediately at `/songs/nyimbo-za-kristo`.
