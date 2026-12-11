# HisWord — Android Foldables, Tablets & Large-Screen Adaptive Layout Guide & Tracker

> **App:** HisWord (`com.adventdigital.hisword`) — Compose Multiplatform (Android & iOS) + Jetpack WindowManager  
> **Mirrors:** `docs/IPHONE_DUO_ADAPTIVE_LAYOUT_GUIDE.md` (§§0–11) — adapted for **Google Play Large-Screen App Quality (Tier 1 / Tier 2)** & **Android 14–16 Foldables / Multi-Window / Desktop Windowing**  
> **Companion Trackers:** `docs/PROJECT_TRACKER.md` · `docs/testing/AUTONOMOUS_TESTING_TRACKER.md` (§8 `T-FOLD.*`) · `docs/IPHONE_DUO_ADAPTIVE_LAYOUT_GUIDE.md`  
> **Last Updated:** 2026-12-11

**Current Status Summary:**
- **Code, Jetpack WindowManager Posture Engine, Book Mode, Tabletop Mode, Unit Tests, CI Audit & Live Visual Proofs:** **100% Implemented & Verified** (`366/366` mobile unit tests green including `14/14` `AdaptiveLayoutTest` with 5 dedicated Android Foldable posture tests; `0` forbidden APIs; `5` live visual screenshots across Folded Cover, Unfolded Flat, Book Mode Bookmarks, Tabletop Mode Reader, and Book Mode Parallel Split Reader).
- **Remaining Deferred Hardware / Play Console Sign-Off:** Physical foldable OEM device matrix (Pixel Fold / Galaxy Z Fold / Galaxy Z Flip / OnePlus Open), Chromebook / Android Desktop freeform drag QA, and Play Console Large-Screen / Foldable listing screenshots (tracked in **§11** below).

---

## Master Tracking Matrix (§§0–11)

| Section | Scope | Implementation | Automated Verification | Live / Hardware Verification | Status |
|---|---|---|---|---|---|
| **§0** | Window-size-class & `FoldingFeature` architecture (Folded Cover, Flat Unfolded, Book Mode, Tabletop Mode, Split-Screen) | `MainActivity.kt`, `AdaptiveLayout.kt` | `AdaptiveLayoutTest` (14/14) | 5 live foldable posture screenshots | ✅ Done |
| **§1** | Android SDK 35 target, `androidx.window:window:1.3.0`, `resizeableActivity="true"`, `configChanges` continuity, predictive back, freeform min size | `AndroidManifest.xml`, `libs.versions.toml`, `build.gradle.kts` | `:composeApp:assembleDebug` + CI | Verified live zero-recreate resize | ✅ Done |
| **§2** | Remove & block all forbidden APIs (`android:screenOrientation`, `resizeableActivity="false"`, `defaultDisplay`, `getRealMetrics`, `getRealSize`, `requestedOrientation`, `displayMetrics.widthPixels`) | `MainActivity.kt`, `AndroidManifest.xml` | CI static grep guard (`0` hits) | Verified clean across `androidMain` | ✅ Done |
| **§3** | Readable columns (`720dp` / `840dp` / `520dp`), full-bleed backgrounds, Reader `ReaderResizeAnchor`, hinge-aware Bookmarks Master-Detail Split View | `AdaptiveLayout.kt`, `HomeScreen.kt`, `BibleReaderScreen.kt`, `BookmarksScreen.kt`, `GenBookScreen.kt`, `DevotionsScreen.kt`, `SettingsScreen.kt`, `EngineSearchScreen.kt` | `AdaptiveLayoutTest` + `BUG-29`/`BUG-31` fixed | `01`–`05` screenshots pixel-verified | ✅ Done |
| **§4** | Navigation rail (`AdaptiveVerticalTabBar` on unfolded inner display / tablets), compact floating bottom pill on folded cover & narrow Split-Screen, debug posture CLI (`hisword_debug_posture`) | `MainActivity.kt`, `AdaptiveLayout.kt`, `HomeScreen.kt` | `AdaptiveLayoutTest` + `BUG-30` fixed | `01_foldable_cover_compact.png`, `02_foldable_flat_unfolded.png` | ✅ Done |
| **§5** | **Book Mode (`HALF_OPENED` + `VERTICAL` hinge)** & **Tabletop Mode (`HALF_OPENED` + `HORIZONTAL` hinge)** — hinge-aligned split panes & hands-free Tabletop Study Deck | `MainActivity.kt`, `AdaptiveLayout.kt`, `BookmarksScreen.kt`, `SplitReaderScreen.kt`, `BibleReaderScreen.kt` | `AdaptiveLayoutTest` (Book + Tabletop + zero-width crease) | `03`, `04`, `05` live screenshots | ✅ Done |
| **§6** | Floating pills (`520dp`), Tabletop bottom bar suppression (zero duplicate controls), hardware keyboard (`Ctrl+F/B/W`, `D-Pad`, `Page Up/Down`), edge-to-edge cutouts | `MainActivity.kt`, `BibleReaderScreen.kt`, `HomeScreen.kt` | `AdaptiveLayoutTest` | `04_foldable_tabletop_reader.png` | ✅ Done |
| **§7** | Gradle, R8/ProGuard, CI static large-screen guard & Google Play Large-Screen Tier 1/2 readiness | `.github/workflows/ci.yml`, `build.gradle.kts`, `AndroidManifest.xml` | CI `mobile-tests` job | Play Console large-screen screenshots pending (§11) | ✅ Repo Ready / ⏳ Play |
| **§8** | Emulator & live posture test matrix + visual evidence | `docs/screenshots/foldables/01`–`05` | `366/366` unit tests | All 5 postures verified live | ✅ Done |
| **§9** | Bounded off-window fallback sizing (`safeFallbackTextWidthDp`) & zero-width crease minimum hinge gap (`12dp` / `16dp`) | `AdaptiveLayout.kt` | `AdaptiveLayoutTest` | Verified in `03`–`05` | ✅ Done |
| **§10** | Implementation order audit (all 9 steps complete) | Complete across `androidMain` + `commonMain` | `366/366` unit tests + CI guard | Tracked below | ✅ Done |
| **§11** | Open physical OEM foldable & Play Store release sign-off | Tracked in §11 below | N/A | Requires physical Pixel Fold / Z Fold / Z Flip / Chromebook | ⏳ Pending Hardware |

---

## 0. The Idea in One Paragraph

Google's Android Large-Screen & Foldable quality guidelines mirror Apple's iPhone Duo principle: **never assume screen dimensions equal window dimensions, never lock orientation, never split text across a physical fold crease, and never lose reading state across fold/unfold or multi-window resize.** In **HisWord**, Android layout is driven purely by **Jetpack WindowManager (`WindowMetricsCalculator` + `WindowInfoTracker` `FoldingFeature`)** streamed from `MainActivity.kt` into shared Compose Multiplatform (`AdaptiveLayout.kt`):

| Posture / Window State | Trigger (`MainActivity.kt` → `AdaptiveLayoutState`) | Effect in HisWord |
|---|---|---|
| **Folded Cover Display / Compact Phone** | `widthDp < 600dp` (e.g. Pixel Fold / Galaxy Z Fold outer screen `360–412dp`) | Single-pane phone layout + floating bottom Editorial Sanctuary pill dock |
| **Narrow Android Split-Screen / Freeform** | `widthDp < 600dp` even on an unfolded tablet/foldable | Drops back to compact phone layout cleanly (zero squeezed 2-pane columns) |
| **Unfolded Flat Inner Display / Tablet** | `widthDp >= 600dp && heightDp >= 600dp`, `FoldPosture.FLAT` | `76dp` leading vertical sidebar (`AdaptiveVerticalTabBar`), centered `720dp`/`840dp` columns, `520dp` pills, Bookmarks 2-Pane Split View |
| **Book Mode (Half-Opened Vertical Hinge)** | `FoldingFeature.State.HALF_OPENED` + `Orientation.VERTICAL` (or `isSeparating`/`isOccluding`) | `BookmarksScreen` Master-Detail & `SplitReaderScreen` Parallel Bible/Commentary snap cleanly to left & right of the physical hinge crease (`verticalHingeLeadingPaneWidthDp` + `verticalHingeGapDp >= 12dp`) |
| **Tabletop Mode (Half-Opened Horizontal Hinge)** | `FoldingFeature.State.HALF_OPENED` + `Orientation.HORIZONTAL` | `BibleReaderScreen` renders Scripture cleanly in the **upper half above the fold** and docks the **Tabletop Hands-Free Study & Audio Deck** in the **lower half**; `SplitReaderScreen` snaps Top/Bottom around the horizontal hinge (`horizontalHingeGapDp >= 16dp`) |

---

## 1. Build, Manifest & Continuity Settings

- **Jetpack WindowManager (`androidx.window:window:1.3.0`)** declared in `mobile/gradle/libs.versions.toml` and `mobile/composeApp/build.gradle.kts` (`androidMain.dependencies`).
- **SDK Targets:** `compileSdk = 35`, `targetSdk = 35`, `minSdk = 24` (Android 15/16 edge-to-edge & large-screen defaults active).
- **`AndroidManifest.xml` Large-Screen & Continuity Attributes:**
  - `android:resizeableActivity="true"` on both `<application>` and `<activity android:name=".MainActivity">`.
  - `android:enableOnBackInvokedCallback="true"` on `<application>` for Android 14–16 predictive back animations.
  - `android:configChanges="orientation|screenSize|screenLayout|keyboardHidden|mnc|colorMode|density|fontScale|fontWeightAdjustment|keyboard|layoutDirection|locale|mcc|navigation|smallestScreenSize|touchscreen|uiMode"` on `MainActivity` so folding, unfolding, rotating, or dragging Split-Screen **never destroys or recreates the Activity** (instant continuity with zero SQLite/Voyager state reset!).
  - `<layout android:minWidth="320dp" android:minHeight="360dp" />` on `MainActivity` for Android Desktop Windowing & Freeform resize bounds.
  - **Zero `android:screenOrientation` locks** anywhere in the manifest.

**Checklist:**
- [x] Add `androidx.window:window:1.3.0` to `libs.versions.toml` & `composeApp/build.gradle.kts`
- [x] Set `android:resizeableActivity="true"`, `android:enableOnBackInvokedCallback="true"`, and `<layout android:minWidth="320dp" android:minHeight="360dp" />` in `AndroidManifest.xml`
- [x] Keep full `android:configChanges` (including `screenSize|smallestScreenSize|screenLayout|orientation|density|uiMode`) with zero `screenOrientation` lock
- [x] Keep `enableEdgeToEdge()` active in `MainActivity.onCreate()`

---

## 2. Remove & Block Everything Android Large-Screen / Foldable Guidelines Forbid

Audited all Kotlin and XML files under `mobile/composeApp/src/androidMain` for:
- `android:screenOrientation` / `requestedOrientation` (causes letterboxing on Android 12L–16 tablets & foldables)
- `android:resizeableActivity="false"` (blocks Split-Screen, Desktop Windowing & Play Tier 1/2)
- `windowManager.defaultDisplay`, `getRealMetrics()`, `getRealSize()`, `displayMetrics.widthPixels`, `displayMetrics.heightPixels` (reports full physical display instead of the app's active window!)

| File | Implementation / Guard |
|---|---|
| `mobile/composeApp/src/androidMain/kotlin/com/adventdigital/hisword/MainActivity.kt` | Measures window bounds exclusively via `WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this)` (divided by `resources.displayMetrics.density`) and streams `WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this)` inside `repeatOnLifecycle(Lifecycle.State.STARTED)`. Also updates on `onConfigurationChanged` and `onMultiWindowModeChanged`. |
| `.github/workflows/ci.yml` (`mobile-tests`) | Added automated static source audit failing CI if any forbidden API (`android:screenOrientation`, `resizeableActivity="false"`, `defaultDisplay`, `getRealMetrics`, `getRealSize`, `requestedOrientation`, `displayMetrics.widthPixels`, `displayMetrics.heightPixels`) is introduced into `composeApp/src/androidMain`. |

**Checklist:**
- [x] Zero forbidden Android large-screen / foldable APIs across `composeApp/src/androidMain`
- [x] `WindowMetricsCalculator` + `WindowInfoTracker` wired in `MainActivity.kt`
- [x] CI static guard enforced in `.github/workflows/ci.yml` (`mobile-tests` job)

---

## 3. Wide Layout: Readable Columns, Resize Anchor & Hinge-Aware Master-Detail

### Shared Constants & Posture State (`AdaptiveLayout.kt`)

```kotlin
object ReadableWidth {
    const val TEXT_DP: Float = 720f       // Bible Reader, GenBooks, Devotionals text column
    const val CONTENT_DP: Float = 840f    // Home, Search, Settings, Study Hub
    const val PILL_DP: Float = 520f       // Floating pills: chapter footer, TTS mini-player, bottom dock
}
enum class FoldPosture { FLAT, BOOK, TABLETOP }
enum class HingeOrientation { NONE, VERTICAL, HORIZONTAL }
```

### 3a. Full-Bleed Backgrounds + Centered Columns (`Home`, `Search`, `Settings`, `GenBook`, `Devotions`)

- Every screen preserves full-bleed `MaterialTheme.colorScheme.background` to all edges while centering inner scrollable content (`840dp` content / `720dp` reading text).
- **Compose Modifier Order Invariant (`BUG-29`):** Always place `.widthIn(max = ...)` **before** `.fillMaxWidth()` / `.fillMaxSize()` so Compose caps `maxWidth` before filling.

### 3b. Bible Reader & Continuity Across Fold/Unfold (`BibleReaderScreen.kt`)

- Centered `720dp` reading column + centered `520dp` floating `ChapterNavBar` & TTS mini-player.
- **`ReaderResizeAnchor`:** Tracks `anchoredVerseAri` + `anchoredOffsetPx` on scroll and restores the exact verse across 6 multi-pass re-measurement iterations whenever `windowWidthDp` or `windowHeightDp` changes (folding/unfolding, rotating, or dragging Android Split-Screen).

### 3c. Bookmarks Master-Detail Split View (`BookmarksScreen.kt`)

- Activates when `layout.isWideLayout || layout.isBookMode`.
- On flat tablets/unfolded displays: `320–380dp` left Master list + `0.5dp` hairline + right Detail pane.
- In **Book Mode** (`layout.hasSeparatingVerticalHinge`): Master list snaps to `layout.verticalHingeLeadingPaneWidthDp` followed by a `layout.verticalHingeGapDp` crease-avoidance gap so no card or button ever straddles the fold.
- Action buttons & label chips use **`FlowRow`** (`BUG-31` fixed) so narrow Book Mode right panes (`~360dp`) wrap cleanly without crushing text vertically.

**Checklist:**
- [x] Centered `720dp`/`840dp`/`520dp` columns with full-bleed backgrounds
- [x] `ReaderResizeAnchor` preserves verse position across fold/unfold/resize
- [x] Hinge-aware Bookmarks Master-Detail Split View with `FlowRow` detail actions (`BUG-31` fixed)

---

## 4. Navigation Rail vs Bottom Pill & Deterministic Debug Posture Override

- **Folded Cover Display (`widthDp < 600dp`) & Narrow Android Split-Screen:** Shows the floating bottom Editorial Sanctuary pill dock (`!layout.usesVerticalTabBar`).
- **Unfolded Inner Display (`widthDp >= 600dp && heightDp >= 600dp`) & Android Tablets:** Switches automatically to `AdaptiveVerticalTabBar` (`76dp` leading rail with `statusBarsPadding().navigationBarsPadding()`, `BUG-30` fixed).
- **Testing Fold Postures on ANY Emulator or Device (`#DEBUG` only):**
  `MainActivity.kt` handles `--es hisword_debug_posture book|tabletop|flat|clear` live via `onNewIntent` (no restart needed thanks to `launchMode="singleTop"`):
  ```bash
  # Simulate Book Mode (vertical hinge down center)
  adb shell am start -n com.adventdigital.hisword/.MainActivity --es hisword_debug_posture book

  # Simulate Tabletop Mode (horizontal hinge across middle)
  adb shell am start -n com.adventdigital.hisword/.MainActivity --es hisword_debug_posture tabletop

  # Simulate Unfolded Flat or clear override back to live WindowInfoTracker
  adb shell am start -n com.adventdigital.hisword/.MainActivity --es hisword_debug_posture flat
  adb shell am start -n com.adventdigital.hisword/.MainActivity --es hisword_debug_posture clear
  ```

**Checklist:**
- [x] Floating bottom pill on Folded Cover Display & narrow Split-Screen (`01_foldable_cover_compact.png`)
- [x] `AdaptiveVerticalTabBar` on Unfolded Flat Display & Tablets (`02_foldable_flat_unfolded.png`)
- [x] Live `--es hisword_debug_posture book|tabletop|flat|clear` debug stand-in in `MainActivity.kt`

---

## 5. Foldable Postures: Book Mode & Tabletop Mode

### 5a. Book Mode (`FoldPosture.BOOK` / Vertical Separating Hinge)
- **`BookmarksScreen.kt`:** Master list occupies `[0 .. hinge.leftDp]`, crease spacer occupies `max(hinge.widthDp, 12dp)`, Detail pane occupies the right half `[hinge.rightDp .. windowWidthDp]`.
- **`SplitReaderScreen.kt`:** 2-pane Parallel Bible / Commentary Reader automatically snaps Left Pane | Hinge Crease Gap | Right Pane directly onto the physical vertical fold (`05_foldable_book_mode_split_reader.png`) — reading like an open two-page study Bible!

### 5b. Tabletop Mode (`FoldPosture.TABLETOP` / Horizontal Separating Hinge)
- **`BibleReaderScreen.kt`:** Automatically suppresses the default Scaffold `bottomBar` and splits vertically across the horizontal hinge:
  - **Upper Half (angled toward the reader):** Full-width centered Scripture `ChapterContent` reading surface cleanly above the crease.
  - **Hinge Crease Gap:** `max(hinge.heightDp, 16dp)` clean divider band so zero lines of Scripture fall into the bend.
  - **Lower Half (resting flat on the desk):** Dedicated **TABLETOP STUDY DECK** centered within `520dp` (`‹ Prev`, emerald `Listen / Pause Audio` TTS toggle, `Next ›`, `Aa Typography`, and 1-tap `Parallel Split`).
- **`SplitReaderScreen.kt`:** Automatically snaps Top Pane / Horizontal Hinge Gap / Bottom Pane around the horizontal fold.

**Checklist:**
- [x] Book Mode hinge-aligned 2-pane Bookmarks (`03_foldable_book_mode_bookmarks.png`)
- [x] Book Mode hinge-aligned Parallel Split Reader (`05_foldable_book_mode_split_reader.png`)
- [x] Tabletop Mode hands-free Bible Reader + Study Deck (`04_foldable_tabletop_reader.png`)
- [x] Tabletop Mode Top/Bottom hinge-aligned Parallel Split Reader

---

## 6. Floating Controls, Hardware Keyboard & Input Support

- **No duplicate controls in Tabletop Mode:** Default `ChapterNavBar` bottom bar hides automatically when `layout.isTabletopMode` is active so the Tabletop Study Deck is the single clean control surface.
- **Hardware Keyboard / Tablet Cover / Chromebook Shortcuts (`MainActivity.dispatchKeyEvent`):**
  - `Ctrl+F` → Open Scripture Search
  - `Ctrl+B` → Open Book/Chapter Goto Picker
  - `Ctrl+W` → Open Workspaces
  - `D-Pad Left` / `Page Up` → Previous Chapter
  - `D-Pad Right` / `Page Down` → Next Chapter
  - `Volume Up/Down` → Optional chapter/scroll navigation (automatically yielded when TTS or music is playing)

**Checklist:**
- [x] Floating pills capped at `520dp` on wide layouts; Tabletop bottom bar deduplicated
- [x] Hardware keyboard shortcuts (`Ctrl+F/B/W`, `D-Pad`, `Page Up/Down`, `Search`) wired in `MainActivity.kt`

---

## 7. Build, CI & Google Play Large-Screen Tier 1 / Tier 2 Readiness

| Requirement | Google Play Tier | Status in HisWord | Verification |
|---|---|---|---|
| `resizeableActivity="true"` + no orientation lock | Tier 2 / Tier 1 | ✅ Done | `AndroidManifest.xml` + CI static guard |
| State & scroll preservation across fold/unfold/resize | Tier 2 | ✅ Done | `configChanges` + `ReaderResizeAnchor` |
| Adaptive Navigation Rail on `>= 600dp` + Bottom Pill on `< 600dp` | Tier 1 | ✅ Done | `AdaptiveVerticalTabBar` + `HomeScreen.kt` |
| Multi-pane Master-Detail + Parallel Reader | Tier 1 | ✅ Done | `BookmarksScreen.kt` + `SplitReaderScreen.kt` |
| Jetpack WindowManager Book Mode & Tabletop Mode hinge awareness | Tier 1 (Differentiated) | ✅ Done | `MainActivity.kt` + `AdaptiveLayout.kt` |
| External keyboard navigation shortcuts | Tier 1 | ✅ Done | `MainActivity.dispatchKeyEvent` |
| CI static guard preventing forbidden screen/orientation APIs | Engineering Guard | ✅ Done | `.github/workflows/ci.yml` (`mobile-tests`) |
| Play Console 7"/10" Tablet & Foldable store screenshots | Store Release | ⏳ Pending | Tracked in §11 |

---

## 8. Verification Matrix & Captured Visual Evidence

### Automated Unit Tests (`:composeApp:testDebugUnitTest`)
- **Result:** **366 / 366 PASS** (`0` failures), including **14 / 14** tests in `mobile/composeApp/src/commonTest/kotlin/com/adventdigital/hisword/ui/layout/AdaptiveLayoutTest.kt` (9 iOS/Duo/cross-platform + 5 Android Foldable posture tests):
  1. `androidFoldableCoverDisplayKeepsCompactPhoneLayout`
  2. `androidFoldableBookModeAlignsSplitPanesAroundVerticalHinge`
  3. `androidFoldableTabletopModeSplitsTopReadingAndBottomDeckAroundHorizontalHinge`
  4. `androidSplitScreenNarrowWindowOnFoldableStaysCompact`
  5. `androidZeroWidthNonOccludingCreaseStillEnforcesMinimumHingeGap`

### Live Visual Proofs (`emulator-5554`, `composeApp-debug.apk`)
- [x] **Folded Cover Display (`411×915dp`, native compact):** Floating bottom Sanctuary pill dock, full-width cards — `docs/screenshots/foldables/01_foldable_cover_compact.png`
- [x] **Unfolded Flat Inner Display (`2208×1840 @ 420dpi` = `841×701dp`, `FLAT`):** `76dp` leading vertical sidebar below status bar, centered content column, zero bottom pill — `docs/screenshots/foldables/02_foldable_flat_unfolded.png`
- [x] **Book Mode — Bookmarks Master-Detail (`841×701dp`, `BOOK`):** Hinge-aligned left Master list + `24dp` vertical hinge crease gap + right Detail pane with `FlowRow` action buttons (`BUG-31` fixed) — `docs/screenshots/foldables/03_foldable_book_mode_bookmarks.png`
- [x] **Tabletop Mode — Bible Reader (`1840×2208 @ 420dpi` = `701×841dp`, `TABLETOP`):** `I TIMOTHY 3` Scripture in upper half above horizontal fold crease + `TABLETOP STUDY DECK` (`‹ Prev`, `Listen`, `Next ›`, `Aa Typography`, `Parallel Split`) in lower half — `docs/screenshots/foldables/04_foldable_tabletop_reader.png`
- [x] **Book Mode — Parallel Split Reader (`841×701dp`, `BOOK`):** Left page `King James Version` | `24dp` center vertical hinge gap | Right page `Matthew Henry's Commentary` — `docs/screenshots/foldables/05_foldable_book_mode_split_reader.png`

### Defects Caught & Resolved During Android Foldable Implementation
| ID | Issue Caught | Fix Applied |
|---|---|---|
| `BUG-29` | Compose `.fillMaxWidth().widthIn(max = ...)` ignored max-width column caps on tablets/foldables | Reordered to `.widthIn(max = ...).fillMaxWidth()` across `AdaptiveLayout.kt`, `HomeScreen.kt`, `BibleReaderScreen.kt`, `BookmarksScreen.kt` |
| `BUG-30` | `AdaptiveVerticalTabBar` top tab overlapped status bar clock on Android tablets/foldables | Applied `statusBarsPadding().navigationBarsPadding()` when not sharing Duo system column |
| `BUG-31` | Bookmarks Detail pane action `Row` squeezed `Delete` vertically (`D/e/l/e/t/e`) inside the `~360dp` right half of Book Mode (caught via `03_foldable_book_mode_bookmarks.png` inspection!) | Replaced action & label `Row`s with `FlowRow` (`maxLines = 1`) in `BookmarksScreen.kt` |

---

## 9. Related Guardrails That Must Not Be Undone

- **Bounded Fallback Width (`safeFallbackTextWidthDp`):** Never fall back to physical screen width or `Float.MAX_VALUE`; always bound between `200dp` and `660dp` (`ReadableWidth.TEXT_DP - 60dp`).
- **Zero-Width Folding Crease Minimum Gap:** Many modern Samsung/Pixel foldables report a `0px`-wide separating `FoldingFeature` (`isSeparating = true, isOccluding = false`). `verticalHingeGapDp` enforces at least `12dp` and `horizontalHingeGapDp` enforces at least `16dp` so text and buttons never touch the crease line even when `bounds.width() == 0`.

**Checklist:**
- [x] `safeFallbackTextWidthDp` bounded and unit-tested
- [x] Minimum `12dp` vertical / `16dp` horizontal hinge gap enforced for zero-width non-occluding folds (`AdaptiveLayoutTest`)

---

## 10. Implementation Order Audit (All 9 Steps Complete)

- [x] **1.** Audit `AndroidManifest.xml`, `MainActivity.kt`, and `androidMain` for forbidden screen/orientation APIs
- [x] **2.** Add `androidx.window:window:1.3.0`, `resizeableActivity="true"`, predictive back, and freeform `<layout>` min dimensions
- [x] **3.** Extend `AdaptiveLayout.kt` with `FoldPosture`, `HingeOrientation`, `HingeBoundsDp`, hinge geometry helpers, and `AdaptiveLayoutBridge.updateFromAndroid(...)`
- [x] **4.** Wire `WindowInfoTracker.windowLayoutInfo` + `WindowMetricsCalculator` + `onConfigurationChanged` + `onMultiWindowModeChanged` + `--es hisword_debug_posture` in `MainActivity.kt`
- [x] **5.** Integrate hinge-aware Book Mode & Tabletop Mode into `BookmarksScreen.kt`, `SplitReaderScreen.kt`, and `BibleReaderScreen.kt`
- [x] **6.** Add hardware keyboard `Page Up / Page Down` + `Ctrl+F/B/W` support in `MainActivity.kt`
- [x] **7.** Add 5 Android Foldable posture unit tests in `AdaptiveLayoutTest.kt` (`14/14` adaptive, `366/366` total)
- [x] **8.** Add Android Foldable / Large-Screen static API guard to `.github/workflows/ci.yml` (`mobile-tests`)
- [x] **9.** Capture & inspect all 5 live Android Foldable visual proofs (`docs/screenshots/foldables/01`–`05`) and fix `BUG-31`

---

## 11. Open Physical Hardware & Play Console Sign-Off Tracker (Deferred Until Release QA)

Track the remaining physical-device and Play Console steps right here (`- [ ]` → `- [x]`):

### Physical Foldable & Multi-Window Hardware Matrix
- [ ] Test on **Google Pixel Fold / Pixel 9 Pro Fold** (outer cover → flat inner → half-open Book Mode → Tabletop Mode → Android Split-Screen 50/50 & 70/30)
- [ ] Test on **Samsung Galaxy Z Fold** (Multi-Active Window, Flex Mode Panel, DeX / Freeform window drag)
- [ ] Test on **Samsung Galaxy Z Flip / Motorola Razr** (clamshell horizontal hinge Tabletop Mode with TTS audio deck)
- [ ] Test on **Android 15/16 Tablet / Chromebook** (Desktop Windowing freeform resize down to `320×360dp` min bounds, physical keyboard `Ctrl+F`/`Ctrl+B`/`Ctrl+W`/`Page Up`/`Page Down`, mouse hover & scroll wheel)
- [ ] Test live **fold/unfold mid-chapter** during active TTS audio playback (verify audio continues uninterrupted and `ReaderResizeAnchor` holds current verse)

### Google Play Console Large-Screen Release Sign-Off
- [ ] Upload required **7-inch Tablet, 10-inch Tablet, and Foldable** screenshots to Google Play Console (enables Large-Screen Editorial badge & avoids Play Store "May not be optimized for your device" warning)
- [ ] Verify Google Play Pre-Launch Report passes with zero large-screen compatibility warnings across tablet & foldable test devices
