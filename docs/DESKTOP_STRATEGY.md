# HisWord — Desktop Target Strategy (`PL.5`: NativePHP vs Kotlin/KMP vs Web PWA)

> **Question:** Should HisWord ship Desktop via **NativePHP** (wrapping the existing Laravel 12 + React 19/Inertia backend) or **Compose Multiplatform `jvm("desktop")`**?

---

## Side-by-Side Comparison for HisWord

| Criterion | **NativePHP (Recommended)** | **Compose Multiplatform `jvm("desktop")`** | **Web PWA (Zero-Install)** |
|---|---|---|---|
| **Effort to Ship v1** | **Lowest (days)** — wraps existing `hisword/backend/` directly | **Medium–High (weeks)** — needs desktop-tuned menus, windowing, keyboard shortcuts & JVM SQLite/SWORD drivers | **Already Done** (PWA + Service Worker live today) |
| **Feature Completeness on Day 1** | **100% of Web Study Power**: 4-column Parallel Reader, Split Commentary, GenBooks tree, Gospel Harmonies, StudyPad live preview, Strong's + Robinson/OSHM morph popup, DOCX/PDF export, Songs & Hymns, Audio player | Shares mobile screens (touch-first layouts need desktop adaptation) | 100% of Web Study Power |
| **Offline SWORD Engine** | **100% Offline** — PHP 8.4 + Pure-PHP SWORD engine + local SQLite FTS5 bundled inside the desktop app | **100% Offline** — Kotlin SWORD engine + SQLDelight JVM | Cached chapters offline; full SWORD library requires server |
| **Firebase Paid Sync Integration** | Uses Firebase JS SDK directly inside React 19 frontend (identical auth & Firestore rules as Web) | Uses `FirestoreSyncClient` (Ktor REST) shared with Mobile | Uses Firebase JS SDK directly |
| **App Footprint / RAM** | ~120–180 MB installer, ~220 MB RAM (Electron) | ~70–90 MB installer (jlink JVM), ~120 MB RAM | 0 MB install |
| **Team Familiarity** | **High** — you already have hands-on NativePHP experience | Medium | High |

---

## Recommendation

**Go with NativePHP for Desktop** (paired with the Web PWA for zero-install browser access):

1. You already built a rich, desktop-grade study UI in `hisword/backend/` (React 19 + Inertia + Tailwind + 4-column parallel reader + split commentary + tree GenBooks + StudyPad + DOCX/PDF export + full SWORD engine + SQLite FTS5).
2. Wrapping `hisword/backend/` in **NativePHP** gives you native Windows (`.exe`/`.msi`), macOS (`.dmg`), and Linux (`.AppImage`) offline Bible study apps **without maintaining a second desktop UI**.
3. Since Cloud Sync is moving to **Firebase (Auth + Firestore)** gated by paid subscriptions, the React frontend inside NativePHP can talk directly to Firebase Firestore using the exact same `firestore.rules` and `sync_active` custom claim as Android & iOS!
4. Keep Compose Multiplatform focused cleanly on **Android & iOS** where native touch UX, Google Play Billing, StoreKit 2, and native TTS shine.

---

## Implemented NativePHP Desktop Setup (`nativephp/desktop ^2.6`)

- **Config:** `backend/config/nativephp.php` (`com.adventdigital.hisword`, `hisword://` deep-link scheme, GitHub auto-updater `maxymurm/hisword`, `prebuild: ['npm run build']`).
- **Provider:** `backend/app/Providers/NativeAppServiceProvider.php` — native OS File/Edit/Study/View/Window/Help menus, global shortcuts (`CmdOrCtrl+Shift+B` Quick Search, `CmdOrCtrl+Shift+P` Parallel Window), MenuBar tray popover (`/desktop/tray`), `1360×860` main window (`rememberState()`), tuned `phpIni()` (`512M` memory / `256M` upload for SWORD ZIPs).
- **Deep Links & Bootstrap:** `backend/app/Services/Desktop/DesktopBootstrapService.php` + `HandleDesktopDeepLink` (`sword://`, `hisword://`, `bible://`) + `HandleDesktopEvents`.
- **Native Windows & File Dialogs:** `backend/app/Http/Controllers/Web/DesktopController.php` (`/desktop/tray`, `/desktop/status`, `/desktop/window/parallel`, `/desktop/dialog/import-sword`, `/desktop/dialog/import-bookmarks`) + `backend/resources/js/pages/DesktopTray.tsx`.
- **CI Releases:** `.github/workflows/desktop.yml` builds Windows (`.exe`), macOS (`.dmg`), and Linux (`.AppImage`) installers on `v*` tags or manual workflow dispatch.

### Local Commands (inside `hisword/backend`)
```bash
composer run native:install   # First-time Electron runtime install
composer run native:dev       # Launch HisWord Desktop locally (php artisan native:run)
composer run native:build     # Package installer for current OS (php artisan native:build)
```
