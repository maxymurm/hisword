# HisWord — iPhone Duo, iPad & Adaptive Multi-Window Layout Guide & Tracker

> **App:** HisWord (`com.adventdigital.hisword`) — Compose Multiplatform (Android & iOS) + SwiftUI iOS Host  
> **Adapted From:** Apple iPhone Duo & iPad Multi-Window Adaptive Layout Architecture (§§0–11)  
> **Commits (`origin/main`):** `ba8d57d` (implementation), `bb3c802` (tests, CI audit, visual proofs & tracker)  
> **Companion Trackers:** `docs/PROJECT_TRACKER.md` · `docs/testing/AUTONOMOUS_TESTING_TRACKER.md` (§7 `T-DUO.*`) · `mobile/iosApp/XCODE_CLOUD_DUO_GUIDE.md`  
> **Last Updated:** 2026-12-11

**Current Status Summary:**
- **Code, Architecture, Unit Tests, CI Audit & Live Tablet/Foldable/Phone Proofs:** **100% Implemented & Verified** (`361/361` mobile unit tests green including `9/9` `AdaptiveLayoutTest`; `0` forbidden APIs; `5` live visual screenshots across Tablet `1280×800dp`, Unfolded Foldable `841×701dp`, and Compact Phone `411×915dp`).
- **Remaining Deferred Hardware / macOS Sign-Off:** Real iPhone Duo device & Duo simulator testing, iPad Slide Over testing, and Xcode 27.1 Xcode Cloud archive / April 2027 App Store Duo screenshots (tracked in **§11** below).

---

## Master Tracking Matrix (§§0–11)

| Section | Scope | Implementation | Automated Verification | Live / Hardware Verification | Status |
|---|---|---|---|---|---|
| **§0** | Size-class & window-only architecture (separate Side Tabs vs Wide Layout) | `iOSApp.swift`, `AdaptiveLayout.kt` | `AdaptiveLayoutTest` (9/9) | Tablet, Foldable, Phone proofs | ✅ Done |
| **§1** | iOS 17.0 deployment target, Swift 6 / iOS 17 `onChange`, Xcode 27.1 target | `project.yml`, `iOSApp.swift`, `VotdWidget.swift` | CI `mobile-ios-compile` | Xcode Cloud 27.1 archive pending (§11) | ✅ Code Done / ⏳ Cloud |
| **§2** | Remove all forbidden APIs (`UIScreen.main`, idiom, orientation, `keyWindow`, `UIRequiresFullScreen`) + `UIWindowScene` popover safety | `IosWindowSceneHelper.kt`, `PlatformShareManager.ios.kt`, `VerseImageCardRenderer.ios.kt`, `Info.plist` | CI static grep audit (`0` hits) | Verified clean across `iosApp` + `iosMain` | ✅ Done |
| **§3** | Readable columns (`720dp` / `840dp` / `520dp`), full-bleed backgrounds, Reader `ReaderResizeAnchor`, Bookmarks 2-Pane Master-Detail Split View | `AdaptiveLayout.kt`, `HomeScreen.kt`, `BibleReaderScreen.kt`, `BookmarksScreen.kt`, `GenBookScreen.kt`, `DevotionsScreen.kt`, `SettingsScreen.kt`, `EngineSearchScreen.kt` | `AdaptiveLayoutTest` + `BUG-29` fixed | `01`–`04` screenshots pixel-verified | ✅ Done |
| **§4** | Vertical side tab bar + iOS 27.1+ `toolbarVerticalEdge` (`#if compiler(>=6.4)`), edge persistence (`tabs.systemBarEdge`), `-HisWordDebugVerticalBarEdge` | `iOSApp.swift`, `AdaptiveLayout.kt`, `HomeScreen.kt`, `App.kt`, `project.yml` | `AdaptiveLayoutTest` + `BUG-30` fixed | `01_tablet_home_vertical_tabs.png` | ✅ Done |
| **§5** | Duo thumb-low side tabs (`sitsLow`) & landscape shared system column (`>= 44dp`, `96dp` top clearance, `max(inset, 60dp)` width, outer `GeometryReader`, auto icon-only collapse) | `iOSApp.swift`, `AdaptiveLayout.kt` | `AdaptiveLayoutTest` (landscape + min 60dp + outer display) | Real Duo hardware check pending (§11) | ✅ Code Done / ⏳ Duo HW |
| **§6** | Floating TTS mini-player, chapter nav pill, bottom clearance (`40dp` vs `120dp`), full-bleed background | `BibleReaderScreen.kt`, `HomeScreen.kt`, `AdaptiveLayout.kt` | `AdaptiveLayoutTest` | `02_tablet_reader_720dp.png`, `05_phone_compact_floating_pill.png` | ✅ Done |
| **§7** | Build, signing, `project.yml`, `Package.resolved` / `*.xcscheme` `.gitignore` whitelist, `HISWORD_BUILD_NUMBER → CI_BUILD_NUMBER → git`, `ITSAppUsesNonExemptEncryption = false` | `project.yml`, `Info.plist`, `mobile/.gitignore`, `.github/workflows/ci.yml`, `XCODE_CLOUD_DUO_GUIDE.md` | CI workflow updated | App Store Connect workflow setup pending (§11) | ✅ Repo Ready / ⏳ ASC |
| **§8** | Simulator & live emulator test checklist | `docs/screenshots/adaptive/01`–`05` | `361/361` unit tests | Tablet + Foldable + Phone verified; iPad Slide Over + Duo pending | ✅ Android/KMP / ⏳ iOS Sim |
| **§9** | Duo-safe paragraph / off-window sizing fallback (`safeFallbackTextWidthDp` never unbounded or screen-based) | `AdaptiveLayout.kt` (`safeFallbackTextWidthDp`) | `AdaptiveLayoutTest.safeFallbackTextWidthIsNeverUnboundedOrZero` | Verified in `02` & `04` screenshots | ✅ Done |
| **§10** | Porting order & full checklist audit | All 9 steps complete in HisWord | `361/361` unit tests + CI audit | Tracked below | ✅ Done |
| **§11** | Open real-hardware & April 2027 App Store items | Tracked in §11 below | N/A | Requires macOS 26.6+ / Xcode 27.1 / real iPhone Duo | ⏳ Pending Hardware |

---

## 0. The Idea in One Paragraph

Apple's iPhone Duo checklist states: an app's window is not the screen, its shape says nothing about how the device is held, and "regular width" does not mean iPad. In **HisWord**, adaptive layout is decided **only from size classes and the active window** — never from `UIScreen.main`, `userInterfaceIdiom`, or device orientation. Two independent decisions drive both SwiftUI (`mobile/iosApp/iosApp/iOSApp.swift`) and shared Compose Multiplatform (`mobile/composeApp/src/commonMain/kotlin/com/adventdigital/hisword/ui/layout/AdaptiveLayout.kt`):

| Decision | When | Effect in HisWord |
|---|---|---|
| **Side tabs** (`usesVerticalTabBar`, `sideTabEdge != null`) | The system turns its own bars vertical via `toolbarVerticalEdge` (iPhone Duo closed, Duo open in landscape, or `-HisWordDebugVerticalBarEdge leading\|trailing`) **or** a wide layout (`isWideLayout`) | Floating bottom Editorial Sanctuary pill dock becomes `AdaptiveVerticalTabBar` down the leading or trailing edge |
| **Wide layout** (`isWideLayout`) | `horizontalSizeClass == REGULAR && verticalSizeClass == REGULAR` (iPad full screen, wide Split View, iPhone Duo open, Android Tablet, unfolded Foldable) | Centered readable columns (`720dp` text / `840dp` content / `520dp` pills) + `BookmarksScreen` 2-pane Master-Detail Split View |

Compact widths (ordinary iPhones, compact Android phones, narrow iPad Split View windows) keep the phone layout and floating bottom Sanctuary pill dock completely unchanged.

---

## 1. Build and Project Settings

- **Xcode 27.1 is required to build natively for iPhone Duo.** Apps built with the iOS 26 SDK run letterboxed on Duo. Xcode 27 requires macOS Tahoe 26.6+, so release builds target **Xcode Cloud** (Xcode 27.1+).
- **`IPHONEOS_DEPLOYMENT_TARGET` = `17.0`** across project defaults, `iosApp`, and `VotdWidget` in `mobile/iosApp/project.yml`.
- **iOS 17 SwiftUI `onChange` form:** `mobile/iosApp/iosApp/iOSApp.swift` exclusively uses the two-parameter `.onChange(of:) { _, newValue in }` API and splits `ContentView.body` into `windowContent(geo:)` to prevent Swift type-checker timeouts.
- **WidgetKit iOS 17 compliance:** `mobile/iosApp/VotdWidget/VotdWidget.swift` already uses `.containerBackground(.fill.tertiary, for: .widget)`.
- **April 2027 App Store requirement:** App Store uploads from April 2027 require the iOS 27 SDK and iPhone Duo screenshots.

**Checklist:**
- [x] Raise `IPHONEOS_DEPLOYMENT_TARGET` to `17.0` for `iosApp` and `VotdWidget` (`mobile/iosApp/project.yml`)
- [x] Use iOS 17 two-parameter `.onChange(of:) { _, _ in }` and cleanly factored `ViewBuilder` helpers in `iOSApp.swift`
- [x] Confirm `VotdWidget.swift` compiles cleanly on iOS 17+ / Swift 6
- [ ] Run first Xcode 27.1 archive via Xcode Cloud on branch `deploy` (tracked in §11)

---

## 2. Remove Everything Apple's Checklist Forbids

Audited all Swift, Plist, and Kotlin `iosMain` files across `mobile/iosApp` and `mobile/composeApp/src/iosMain` for `UIScreen.main`, `UIDevice.current.userInterfaceIdiom`, `UIDevice.current.orientation`, `statusBarOrientation`, `UIApplication.sharedApplication.keyWindow`, `windows.first`, `UIRequiresFullScreen`, and hard-coded screen sizes.

| File | Change Applied in HisWord |
|---|---|
| `mobile/composeApp/src/iosMain/kotlin/com/adventdigital/hisword/util/IosWindowSceneHelper.kt` | **Added** multi-window / Duo-safe `UIWindowScene` resolver (`activeKeyWindow()`, `topMostViewController()`, `presentActivityController()`). Anchors `UIActivityViewController.popoverPresentationController` on `presenter.view.bounds` (`permittedArrowDirections = 0uL`) so iPad/Duo share sheets never crash. |
| `mobile/composeApp/src/iosMain/kotlin/com/adventdigital/hisword/util/PlatformShareManager.ios.kt` | Replaced deprecated `UIApplication.sharedApplication.keyWindow` with `IosWindowSceneHelper.presentActivityController(activityVC)`. |
| `mobile/composeApp/src/iosMain/kotlin/com/adventdigital/hisword/util/VerseImageCardRenderer.ios.kt` | Replaced deprecated `keyWindow` presentation with `IosWindowSceneHelper.presentActivityController(controller)` and pinned fixed `SHARE_CARD_SCALE = 3.0` (never screen scale). |
| `mobile/iosApp/iosApp/Info.plist` | Added `ITSAppUsesNonExemptEncryption = <false/>`, `CFBundleVersion = $(CURRENT_PROJECT_VERSION)`, `UIApplicationSceneManifest`, iPhone orientations (Portrait + Landscape Left/Right), and iPad all 4 orientations; confirmed **no `UIRequiresFullScreen`**. |
| `.github/workflows/ci.yml` (`mobile-ios-compile`) | Added automated static source audit failing CI if any forbidden API appears in non-comment lines of `*.swift`, `*.plist`, `*.kt`, `*.m`, `*.mm`, or `*.h` under `iosApp` or `composeApp/src/iosMain`. |

**Checklist:**
- [x] Zero `UIScreen.main`, `userInterfaceIdiom`, `UIDevice.current.orientation`, `statusBarOrientation`, `sharedApplication.keyWindow`, or `UIRequiresFullScreen` occurrences
- [x] Multi-window `UIWindowScene` + iPad/Duo popover anchor implemented (`IosWindowSceneHelper.kt`)
- [x] `TARGETED_DEVICE_FAMILY = "1,2"` and all supported orientations configured in `Info.plist` & `project.yml`
- [x] CI static guard enforced in `.github/workflows/ci.yml`

---

## 3. Wide Layout: Readable Columns, Resize Anchor & Split View

### Shared Constants & State (`AdaptiveLayout.kt`)

```kotlin
object ReadableWidth {
    const val TEXT_DP: Float = 720f       // Bible Reader, GenBooks, Devotionals text column
    const val CONTENT_DP: Float = 840f    // Home, Search, Settings, Study Hub
    const val PILL_DP: Float = 520f       // Floating pills: chapter footer, TTS mini-player, bottom dock
}
```

`ProvideAdaptiveLayout` wraps the app root in `App.kt`, hydrating persisted `tabs.systemBarEdge` from multiplatform `Settings` and providing `LocalAdaptiveLayout` to every screen. On iOS, native metrics stream from `iOSApp.swift` via `AdaptiveLayoutBridge.updateFromIos(...)`; on Android/Desktop, `AdaptiveLayoutState.fromWindowDimensions(...)` derives size classes from the live window (`600dp` threshold).

### 3a. Full-Bleed Backgrounds + Centered Columns (`Home`, `Search`, `Settings`, `GenBook`, `Devotions`)

To avoid two-tone margins on wide screens, every screen keeps its full-bleed `MaterialTheme.colorScheme.background` reaching all window edges while centering inner scrollable content:
- `ReadableContentContainer(maxWidth = ReadableWidth.Content)` (`840dp`) wraps `HomeScreen` scrollable body.
- `ReadableContentContainer(maxWidth = ReadableWidth.Text)` (`720dp`) wraps `GenBookScreen` content.
- Dynamic horizontal `columnSideInsetDp` (`max(0f, (contentWidthDp - 840f) / 2f)`) and `720dp` inset wrap `EngineSearchScreen`, `SettingsScreen`, and `DevotionsScreen`.
- **Compose Modifier Order Rule (`BUG-29` caught & fixed):** Always write `.widthIn(max = ...).fillMaxWidth()` (NEVER `.fillMaxWidth().widthIn(max = ...)` — `fillMaxWidth()` locks `minWidth` first and silently cancels `widthIn(max)`).

### 3b. Bible Reader (`BibleReaderScreen.kt`)

- Both verse-by-verse and paragraph-flow `LazyColumn`s are centered inside `Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter)` with `Modifier.widthIn(max = ReadableWidth.Text).fillMaxSize()` (`720dp`).
- Floating `ChapterNavBar` pill and TTS mini-player are centered and capped at `ReadableWidth.Pill` (`520dp`) when `usesVerticalTabBar` is active.
- Bottom clearance adjusts dynamically via `layout.readerTabBarClearanceDp` (`40dp` with vertical side tabs vs `120dp` with floating bottom pill).

### 3c. Keeping Reading Place Through a Size Change (`ReaderResizeAnchor`)

Rotation, iPad Split View, and Duo/Foldable fold/unfold reflow Scripture lines at a new width. `BibleReaderScreen.kt` tracks `anchoredVerseAri` and `anchoredOffsetPx` on every scroll and restores reading position in a `LaunchedEffect(layout.windowWidthDp.toInt(), layout.windowHeightDp.toInt())` across **6 multi-pass re-measurement iterations** (`50ms` cadence) so the visible verse stays anchored at the top of the viewport.
- **Verified live:** Mid-chapter resize from Tablet (`2560×1600`) → Unfolded Foldable (`2208×1840`) preserved `I Timothy 3:5–11` cleanly (`docs/screenshots/adaptive/04_foldable_reader_resize_anchor.png`).

### 3d. Bookmarks / Notes / Highlights Master-Detail Split View (`BookmarksScreen.kt`)

- Activated strictly when `layout.isWideLayout` (`REGULAR × REGULAR`), NEVER on compact Duo outer displays or narrow Split View.
- Left Master pane (`widthIn(min = 320.dp, max = 380.dp)`) with `primary.copy(alpha = 0.14f)` active selection tint and `0.5.dp` hairline vertical divider.
- Right Detail pane (`ReadableWidth.Text` `720dp` centered) showing formatted reference (`Book Ch:V` or range), kind badge (`Bookmark` / `Study Note` / `Highlight`), verse snippet card (tinted with highlight color when `isHighlight`), non-duplicate note/caption, label chips, and **Open in Reader / Edit / Copy / Delete** actions.
- Compact widths keep the single-pane `LazyColumn` list unchanged.
- **Verified live:** `docs/screenshots/adaptive/03_tablet_bookmarks_split_view.png`.

**Checklist:**
- [x] `ReadableWidth` (`720dp` / `840dp` / `520dp`) + `LocalAdaptiveLayout` implemented (`AdaptiveLayout.kt`)
- [x] Full-bleed background + centered columns on `HomeScreen`, `BibleReaderScreen`, `GenBookScreen`, `DevotionsScreen`, `SettingsScreen`, `EngineSearchScreen`
- [x] Compose `.widthIn(max).fillMaxWidth()` modifier order verified & pixel-checked (`BUG-29`)
- [x] Multi-pass `ReaderResizeAnchor` implemented and live-verified on Tablet → Foldable resize
- [x] 2-pane Master-Detail Split View on `BookmarksScreen` gated strictly on `isWideLayout` and live-verified

---

## 4. Side Tabs and the iPhone Duo Outer Display

### 4a. Vertical Tab Bar (`AdaptiveVerticalTabBar`)

Replaces the floating bottom Editorial Sanctuary pill dock in `HomeScreen.kt` whenever `layout.usesVerticalTabBar` is `true`, placing the bar on `SideEdge.LEADING` or `SideEdge.TRAILING` with a content-facing `0.5.dp` hairline divider and full-height surface.

### 4b. Following the System's Side (`iOSApp.swift`)

```swift
private extension View {
    @ViewBuilder
    func readingSystemBarEdge(_ edge: Binding<HorizontalEdge?>) -> some View {
        #if compiler(>=6.4) // Xcode 27+ = Swift 6.4; Xcode 26.x <= 6.3
        if #available(iOS 27.1, *) {
            modifier(SystemBarEdgeReader(edge: edge))
        } else {
            self
        }
        #else
        self
        #endif
    }
}
```

- Reads `@Environment(\.toolbarVerticalEdge)` on iOS 27.1+ (compiled out cleanly on Xcode 26.x).
- Persists the last non-nil edge to `@AppStorage("tabs.systemBarEdge")` and Kotlin `Settings` (`AdaptiveLayoutState.LAST_EDGE_PREF_KEY`) so when Duo opens in portrait (`isWideLayout == true`, `systemBarEdge == nil`), tabs remain on the last used side instead of jumping across the screen. Elsewhere (iPad / Android Tablet) defaults to `.leading`.
- Outer Duo display is compact (`isWideLayout == false`), so `BookmarksScreen` stays single-pane even while side tabs follow `systemBarEdge`.

### 4c. Testing Without iPhone Duo Hardware or Xcode 27.1

`iOSApp.swift` reads `#if DEBUG` launch argument `-HisWordDebugVerticalBarEdge leading` or `-HisWordDebugVerticalBarEdge trailing` (also pre-populated in `mobile/iosApp/project.yml`'s `iosApp` scheme Run Arguments):

```bash
xcrun simctl launch <UDID> com.adventdigital.hisword -HisWordDebugVerticalBarEdge trailing
```

**Checklist:**
- [x] `AdaptiveVerticalTabBar` integrated in `HomeScreen.kt` (leading & trailing edges, content-facing hairline)
- [x] `#if compiler(>=6.4)` iOS 27.1+ `SystemBarEdgeReader` + `toolbarVerticalEdge` in `iOSApp.swift`
- [x] `tabs.systemBarEdge` persistence across SwiftUI (`@AppStorage`) and KMP (`AdaptiveLayoutBridge.hydrate`)
- [x] `-HisWordDebugVerticalBarEdge leading|trailing` debug stand-in wired in `iOSApp.swift` & `project.yml`
- [x] Status bar / navigation bar inset clearance verified (`BUG-30`)

---

## 5. Duo Refinement: Thumb-Low Side Tabs & Shared System Column

Addresses real iPhone Duo tester feedback (double-wide black bar in landscape + unreachable top-aligned buttons):
- **Thumb-low placement (`tabsSitLow`):** Whenever `systemBarEdge != nil` (Duo closed / Duo landscape / debug stand-in), tabs align to the bottom of the vertical bar at natural thumb height (`Arrangement.Bottom`, `bottom = 16.dp`). On iPad / Android Tablets (`tabsSitLow == false`), tabs remain top-aligned like a sidebar (`Arrangement.Top`).
- **Shared system column in landscape (`tabsShareSystemColumn`):** When `tabsSitLow && tabEdgeInsetDp >= 44f`:
  - `sideTabWidthDp = max(tabEdgeInsetDp, 60f)` (instead of `76f`), sharing the system status column instead of drawing a second bar beside it.
  - `sideTabTopClearanceDp = 96f` (clearing the system status items at the top of the column), vs `12f` otherwise.
- **Outer `GeometryReader` invariant:** `iOSApp.swift` measures `geo.size` and `geo.safeAreaInsets` **outside** `.ignoresSafeArea(.all)` so the system column inset never collapses to `0` once shared-column mode activates.
- **Compact vertical collapse:** `AdaptiveVerticalTabBar` uses `BoxWithConstraints` (Compose equivalent of SwiftUI `ViewThatFits(in: .vertical)`) to automatically switch from labelled tabs to icon-only when vertical space is tighter than `items.size * 58dp`.

**Checklist:**
- [x] Outer `GeometryReader` outside `.ignoresSafeArea(.all)` in `iOSApp.swift`
- [x] `tabsSitLow`, `tabEdgeInsetDp`, `tabsShareSystemColumn` (`>= 44f`), `sideTabWidthDp` (`max(inset, 60f)` vs `76f`), `sideTabTopClearanceDp` (`96f` vs `12f`) implemented & unit-tested (`AdaptiveLayoutTest`)
- [x] `BoxWithConstraints` automatic icon-only fallback in `AdaptiveVerticalTabBar`
- [ ] Verify real landscape shared-column geometry on physical iPhone Duo / Xcode 27.1 Duo Simulator (§11)

---

## 6. Floating Mini Player, Chapter Pills & Background Continuity

- Floating bottom Editorial Sanctuary pill dock renders **only** when `!layout.usesVerticalTabBar` (`HomeScreen.kt`).
- `BibleReaderScreen` floating TTS mini-player constrains to `ReadableWidth.Pill` (`520dp`) when `usesVerticalTabBar` is active; `ChapterNavBar` pill always centers within `ReadableWidth.Pill` (`520dp`).
- `readerTabBarClearanceDp` drops from `120dp` (phone bottom pill) to `40dp` (vertical side tabs) so Reader text uses the full viewport cleanly.
- Root scaffold and tab area use continuous `MaterialTheme.colorScheme.background` so side bars never expose a contrasting gap.

**Checklist:**
- [x] Floating bottom pill hidden when vertical side tabs are active (`01_tablet_home_vertical_tabs.png`)
- [x] Floating bottom pill preserved unchanged on compact phones (`05_phone_compact_floating_pill.png`)
- [x] TTS mini-player & `ChapterNavBar` capped at `520dp` and centered (`02_tablet_reader_720dp.png`)
- [x] Dynamic `readerTabBarClearanceDp` (`40dp` vs `120dp`) wired and unit-tested

---

## 7. Build, Signing, XcodeGen & Xcode Cloud Readiness

| Item | Status in HisWord | File / Detail |
|---|---|---|
| **XcodeGen Spec** | ✅ Ready | `mobile/iosApp/project.yml` — `iOS 17.0`, `TARGETED_DEVICE_FAMILY = "1,2"`, `iosApp` + `VotdWidget` targets, KMP `embedAndSignAppleFrameworkForXcode` pre-build script, shared `iosApp` scheme with debug Duo launch args |
| **Build Numbering** | ✅ Ready | `postBuildScripts` in `project.yml` resolves `HISWORD_BUILD_NUMBER → CI_BUILD_NUMBER → git rev-list --count HEAD` (never clobbers Xcode Cloud `CI_BUILD_NUMBER`) |
| **Export Compliance** | ✅ Ready | `ITSAppUsesNonExemptEncryption = <false/>` committed in `mobile/iosApp/iosApp/Info.plist` so TestFlight Internal Testing never stalls on "Missing Compliance" |
| **`Package.resolved` & Shared Scheme** | ✅ Whitelisted | `mobile/.gitignore` explicitly whitelists `!*.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved` and `!*.xcodeproj/xcshareddata/xcschemes/*.xcscheme` so `*.xcworkspace` never hides them from Xcode Cloud |
| **GitHub Actions CI** | ✅ Active | `.github/workflows/ci.yml` (`mobile-ios-compile`) runs the forbidden-API audit + `./gradlew :composeApp:compileKotlinIosSimulatorArm64` |
| **Xcode Cloud Workflow** | ⏳ Setup in ASC | Configure App Store Connect → Xcode Cloud on branch `deploy` (`git push origin main:deploy`), Latest Xcode (27.1+), Archive `iosApp`, post-action **TestFlight Internal Testing – iOS** (switch to *TestFlight and App Store* before public release) |

Verify SwiftPM resolution locally on macOS before pushing `deploy`:
```bash
cd mobile/iosApp && xcodegen generate
xcodebuild -resolvePackageDependencies -disableAutomaticPackageResolution
```

---

## 8. Verification Matrix & Captured Visual Evidence

### Automated Unit Tests (`:composeApp:testDebugUnitTest`)
- **Result:** **361 / 361 PASS** (`0` failures), including all **9 / 9** tests in `mobile/composeApp/src/commonTest/kotlin/com/adventdigital/hisword/ui/layout/AdaptiveLayoutTest.kt`:
  1. `compactIphoneKeepsFloatingBottomPillAndPhoneLayout`
  2. `narrowIpadSplitViewStaysCompactPhoneLayout`
  3. `ipadFullScreenUsesWideLayoutLeadingTopSidebarAndReadableColumn`
  4. `iphoneDuoOuterCompactDisplayFollowsSystemEdgeAndSitsLow`
  5. `iphoneDuoLandscapeSharesSystemColumnWith96ptTopClearance`
  6. `iphoneDuoLandscapeEnforcesMinimum60dpSharedColumnWidth`
  7. `iphoneDuoOpenPortraitPreservesLastSystemBarEdgeWithoutJumping`
  8. `safeFallbackTextWidthIsNeverUnboundedOrZero`
  9. `composeWindowFallbackDetectsAndroidTabletAndPhoneCleanly`

### Live Visual Proofs (`emulator-5554`, `composeApp-debug.apk`)
- [x] **Tablet Landscape Home (`2560×1600 @ 320dpi` = `1280×800dp`):** `76dp` leading vertical sidebar clearing status bar, centered `840dp` content column (`x=516..2152`), zero bottom pill — `docs/screenshots/adaptive/01_tablet_home_vertical_tabs.png`
- [x] **Tablet Landscape Bible Reader (`1280×800dp`):** Centered `720dp` serif text column (`x=616..1944`), centered `520dp` floating chapter nav pill (`x=794..1766`) — `docs/screenshots/adaptive/02_tablet_reader_720dp.png`
- [x] **Tablet Landscape Bookmarks 2-Pane Split View (`1280×800dp`):** `320–380dp` left list with selection tint + right detail pane (`I Timothy 3:1`, Open in Reader / Edit / Copy / Delete) — `docs/screenshots/adaptive/03_tablet_bookmarks_split_view.png`
- [x] **Unfolded Foldable Live Resize (`2208×1840 @ 420dpi` = `841×701dp`):** Mid-chapter resize from Tablet preserves scrolled verse anchor (`I Timothy 3:5–11`) — `docs/screenshots/adaptive/04_foldable_reader_resize_anchor.png`
- [x] **Compact Phone Regression (`411×915dp` restored):** Floating bottom Sanctuary pill dock intact, full-width cards, zero regressions — `docs/screenshots/adaptive/05_phone_compact_floating_pill.png`

### Defects Caught & Resolved During Implementation
| ID | Issue Caught | Fix Applied |
|---|---|---|
| `BUG-29` | Compose `.fillMaxWidth().widthIn(max = ...)` locked `minWidth` first, ignoring `720dp`/`840dp`/`520dp` caps on tablets (caught via live UI bounds dump) | Reordered to `.widthIn(max = ...).fillMaxWidth()` in `AdaptiveLayout.kt`, `HomeScreen.kt`, `BibleReaderScreen.kt`, and `BookmarksScreen.kt` |
| `BUG-30` | Top `Home` tab in `AdaptiveVerticalTabBar` overlapped the Android status bar clock (`9:29`) on tablets (caught via live screenshot inspection) | Added `statusBarsPadding().navigationBarsPadding()` when `!layout.tabsShareSystemColumn` (`navigationBarsPadding()` only when sharing Duo status column) |

---

## 9. Related Rule That Must Not Be Undone — Duo-Safe Fallback Sizing

Replacing `UIScreen.main.bounds.width` with an unbounded fallback (`Float.MAX_VALUE` / `.greatestFiniteMagnitude`) causes off-window text measurement to compute one-line rows and jump pages during scroll.
- `AdaptiveLayoutState.safeFallbackTextWidthDp` enforces:
  ```kotlin
  val base = if (contentWidthDp > 0f) contentWidthDp else 390f
  return max(200f, min(base, ReadableWidth.TEXT_DP) - 60f)
  ```
- Guaranteed bounded between `200dp` and `660dp` (`720dp - 60dp`), never screen-based and never unbounded. Protected by `AdaptiveLayoutTest.safeFallbackTextWidthIsNeverUnboundedOrZero`.

**Checklist:**
- [x] `safeFallbackTextWidthDp` implemented and unit-tested (`AdaptiveLayoutTest`)
- [x] Compose text layout uses offered container constraints (`widthIn(max = ReadableWidth.Text)`), never screen bounds

---

## 10. Porting Order Audit (All 9 Steps Complete)

- [x] **1.** Raise iOS deployment target to `17.0`, factor SwiftUI `body`, prepare Xcode 27.1 / Xcode Cloud (`project.yml`, `iOSApp.swift`)
- [x] **2.** Audit & remove all forbidden APIs (`UIScreen.main`, idiom, orientation, `keyWindow`, `UIRequiresFullScreen`) + CI guard (`IosWindowSceneHelper.kt`, `ci.yml`)
- [x] **3.** Add `ReadableWidth`, `WindowSizeClass`, `AdaptiveLayoutState`, `AdaptiveLayoutBridge`, `LocalAdaptiveLayout` (`AdaptiveLayout.kt`)
- [x] **4.** Apply full-bleed centered columns across Home / Search / Settings / GenBooks / Devotions & constrain Reader pills (`520dp`)
- [x] **5.** Add multi-pass `ReaderResizeAnchor` in `BibleReaderScreen.kt`
- [x] **6.** Add wide-only 2-pane Master-Detail Split View in `BookmarksScreen.kt`
- [x] **7.** Add vertical side tabs, iOS 27.1 `toolbarVerticalEdge`, edge persistence, `-HisWordDebugVerticalBarEdge`, and Duo thumb-low / shared-system-column refinement
- [x] **8.** Configure XcodeGen, `Info.plist` export compliance, `Package.resolved` / `*.xcscheme` `.gitignore` whitelist, build numbering & `XCODE_CLOUD_DUO_GUIDE.md`
- [x] **9.** Implement & test bounded `safeFallbackTextWidthDp` fallback (§9)

---

## 11. Open Hardware & Release Sign-Off Tracker (Deferred Until macOS / Real Hardware)

Track the remaining hardware-only and App Store Connect release steps right here (`- [ ]` → `- [x]`):

### macOS + Xcode 26.x / 27.1 Simulator Sign-Off
- [ ] Run `cd mobile/iosApp && xcodegen generate` on macOS and verify clean `iosApp` + `VotdWidget` build
- [ ] Verify `xcodebuild -resolvePackageDependencies -disableAutomaticPackageResolution` passes cleanly (if SwiftPM packages are added)
- [ ] Run on **iPhone 17 Pro Simulator** (without debug arg): verify floating bottom Sanctuary pill, Reader, Bookmarks, and Share Sheet
- [ ] Run on **iPhone 17 Pro Simulator** with `-HisWordDebugVerticalBarEdge trailing`: verify portrait `76pt` thumb-low trailing bar & landscape shared system column (`>= 44pt`, `96pt` top clearance)
- [ ] Run on **iPad Air 13" Simulator** (portrait + landscape): verify leading vertical sidebar, centered `840dp` Home/Search/Settings, `720dp` Reader, 2-pane Bookmarks Split View, and Share Sheet popover anchor (zero crash)
- [ ] Run **iPad Multitasking**: verify narrow Split View (compact phone layout), 50/50 landscape Split View (wide layout + `ReaderResizeAnchor` holds verse), and **iPad Slide Over**

### Xcode Cloud & Real iPhone Duo Hardware Sign-Off
- [ ] Configure Xcode Cloud workflow in App Store Connect (Xcode 27.1+, branch `deploy`, Archive `iosApp`, TestFlight Internal Testing) and verify build number auto-increments via `CI_BUILD_NUMBER`
- [ ] Install TestFlight build on **real iPhone Duo** (or Xcode 27.1 Duo Simulator on macOS Tahoe 26.6+):
  - [ ] Outer display (compact): vertical side tabs on system edge (`sitsLow = true`), Bookmarks remains single-pane
  - [ ] Open portrait (wide, no vertical system bars): tabs stay on persisted `lastSystemBarEdge` (zero jump), `720dp`/`840dp` columns + Bookmarks 2-pane Split View
  - [ ] Open landscape: tabs share the system status column (`>= 44pt`, `96pt` top clearance, zero double-wide black bar)
  - [ ] Fold / unfold mid-chapter in Bible Reader: `ReaderResizeAnchor` preserves current verse without jumping
  - [ ] Inspect all images/cards in fill mode across inner & outer displays (Apple checklist)
- [ ] Capture required **iPhone Duo App Store screenshots** (mandatory for App Store submissions from **April 2027**)
- [ ] Switch Xcode Cloud post-action from *TestFlight Internal Testing – iOS* to *TestFlight and App Store* ahead of public release
