# HisWord iOS — iPhone Duo, iPad & Xcode Cloud Build Guide

> Aligns HisWord iOS (`com.adventdigital.hisword`) with Apple's **iPhone Duo** and **iPad Multi-Window** checklist (iOS 17.0+ deployment target, Xcode 27.1 / iOS 27.1 SDK).  
> **Full HisWord Guide & Live Tracker (§§0–11):** [`docs/IPHONE_DUO_ADAPTIVE_LAYOUT_GUIDE.md`](../../docs/IPHONE_DUO_ADAPTIVE_LAYOUT_GUIDE.md)

---

## 1. Architecture Overview (Size Classes + Window Only)

HisWord NEVER reads `UIScreen.main`, `UIDevice.current.userInterfaceIdiom`, `UIDevice.current.orientation`, `statusBarOrientation`, or `UIApplication.shared.keyWindow`.

Two independent decisions drive the adaptive layout across both SwiftUI (`iOSApp.swift`) and Compose Multiplatform (`AdaptiveLayout.kt`):

| Decision | Trigger | Effect |
|---|---|---|
| **Side Tabs (`sideTabEdge != nil`)** | System turns bars vertical via `toolbarVerticalEdge` (iPhone Duo closed, Duo open in landscape, or `-HisWordDebugVerticalBarEdge leading\|trailing`) **or** `isWideLayout` | Floating bottom pill becomes a vertical edge bar (`VerticalTabBar`) |
| **Wide Layout (`isWideLayout`)** | `horizontalSizeClass == .regular && verticalSizeClass == .regular` (iPad full screen, wide Split View, Duo open, Android Tablet/unfolded Foldable) | Centered readable columns (`720dp` text / `840dp` content / `520dp` pills) + Bookmarks/Notes 2-pane Master-Detail Split View |

### iPhone Duo Refinement (`sitsLow` + Shared System Column)
- **Duo Portrait (outer/inner with vertical system bar):** Tabs sit **low on the edge** (`sitsLow = true`) at natural thumb height (`width = 76pt`), auto-collapsing to icons-only when vertical height is constrained (`ViewThatFits` / `BoxWithConstraints`).
- **Duo Landscape (`tabEdgeInset >= 44pt`):** Outer `GeometryReader` (outside the content row, never inside `.ignoresSafeArea`) measures the system status column inset; tabs move **into** the system column below `topClearance = 96pt` (`width = max(inset, 60pt)`) so there is never a double-wide black side bar.
- **Duo Open in Portrait (wide, no vertical system bar):** Tabs remain on the persisted `lastSystemBarEdge` (`@AppStorage("tabs.systemBarEdge")` / `Settings`) so they never jump across the screen between poses.
- **iPad / Tablet:** Tabs stay top-aligned like a sidebar (`sitsLow = false`, leading edge).
- **Compact Phones & Narrow Split View:** Floating bottom Editorial Sanctuary pill dock is completely unchanged.

---

## 2. Testing Without iPhone Duo Hardware or Xcode 27.1

On **any** iOS Simulator (Xcode 26.x+) or macOS host:
1. Generate the Xcode project with XcodeGen (`cd mobile/iosApp && xcodegen generate`).
2. Toggle `-HisWordDebugVerticalBarEdge trailing` (or `leading`) in the `iosApp` scheme's Run Arguments, or launch via CLI:
   ```bash
   xcrun simctl launch <UDID> com.adventdigital.hisword -HisWordDebugVerticalBarEdge trailing
   ```
3. Verify portrait (76 pt trailing bar, thumb-low buttons) and landscape (bar shares the trailing system inset below 96 pt clearance).
4. On Android / KMP tests, `AdaptiveLayoutState` is 100% unit-tested in `AdaptiveLayoutTest.kt` and can also be previewed on any tablet/foldable emulator resize (`wm size 2560x1600`, `wm size 2208x1840`).

---

## 3. Xcode Cloud Setup (Xcode 27.1 / iOS 27.1 SDK)

1. **Deployment Target:** `IPHONEOS_DEPLOYMENT_TARGET = 17.0` across project, `iosApp`, and `VotdWidget` (`project.yml`).
2. **Export Compliance:** `ITSAppUsesNonExemptEncryption = false` is committed in `iosApp/Info.plist` so TestFlight Internal Testing post-actions are never blocked by "Missing Compliance".
3. **Orientations & Multi-Window:** `Info.plist` enables Portrait + both Landscapes on iPhone and all 4 orientations on iPad, with `TARGETED_DEVICE_FAMILY = "1,2"` and NO `UIRequiresFullScreen`.
4. **Build Numbering:** `project.yml` script resolves `HISWORD_BUILD_NUMBER` → `CI_BUILD_NUMBER` (Xcode Cloud) → `git rev-list --count HEAD`.
5. **SwiftPM `Package.resolved` & Shared Scheme:** If adding SwiftPM dependencies to a generated `iosApp.xcodeproj`, commit both `iosApp.xcodeproj/xcshareddata/xcschemes/iosApp.xcscheme` and `iosApp.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved` (explicitly whitelisted in `.gitignore`) and verify with:
   ```bash
   xcodebuild -resolvePackageDependencies -disableAutomaticPackageResolution
   ```
6. **Workflow Branch:** Configure Xcode Cloud to archive `iosApp` on latest Xcode (27.1+) from branch `deploy` (`git push origin main:deploy`), with post-action **TestFlight Internal Testing – iOS** (switch to *TestFlight and App Store* before public release).

---

## 4. Open Hardware Checklist (Real iPhone Duo + macOS/Xcode 27.1)
- [ ] Verify inner & outer display in every fold/rotation pose on real iPhone Duo via TestFlight.
- [ ] Verify iPad Slide Over + 50/50 Split View + rotation scroll-position anchor (`ReaderResizeAnchor`).
- [ ] Capture required iPhone Duo App Store screenshots ahead of April 2027 iOS 27 SDK enforcement.
