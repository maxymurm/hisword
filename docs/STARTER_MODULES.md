# HisWord — Starter SWORD Modules Strategy (`SW.5`)

> **Status:** Implemented (Hybrid: Lightweight First-Launch Onboarding Downloader + Optional Build-Time Asset Drop-In)

---

## 1. Decision & Trade-Off Analysis

| Strategy | App Store Binary Size | Offline Without Internet on First Launch | Multi-Language Flexibility | Verdict |
|---|---|---|---|---|
| **Hard-bundle KJV + Strong's in Git/APK** | +6.1 MB (~3.4 MB KJV + 1.1 MB Greek + 1.6 MB Hebrew) | Instant | English-centric download tax for Swahili/Spanish/French users | Optional flavor |
| **First-Launch Onboarding Starter Pack (Default)** | Lean (~18–22 MB APK/IPA) | Requires one-time ~6 MB fetch on first launch | Users choose exact modules (`KJV`, `Strong's`, `MHCC`, `Spurgeon`, or full CrossWire catalog) | **Default** |

HisWord implements **BOTH** paths seamlessly:

1. **Default Store Build (Onboarding Starter Pack Downloader):**
   - On first launch, `OnboardingScreen` (Slide 4: *Download Starter Study Pack*) lets the user install a curated starter pack (`KJV` 3.4 MB + `StrongsGreek` 1.1 MB + `StrongsHebrew` 1.6 MB + optional `MHCC` 2.3 MB & `Spurgeon` 0.9 MB) in one tap directly from CrossWire's HTTPS rawzip mirror, or jump straight to `ModuleCatalogScreen` to pick another language (e.g., `Swahili`, `SpaRV`, `FreLSG`).
   - ZIPs are extracted safely (zip-slip protected) via `SwordModuleInitializer.installFromZip()` into `filesDir/sword/` (Android) or `Documents/sword/` (iOS), then immediately loaded into `SwordManager`.

2. **Optional Air-Gapped / Offline-Bundled Flavor (Build-Time Drop-In):**
   - If distributing an offline-first APK/IPA for low-connectivity mission fields, simply drop any CrossWire `.zip` files (e.g., `KJV.zip`, `Swahili.zip`, `StrongsGreek.zip`, `StrongsHebrew.zip`) into:
     - Android: `mobile/composeApp/src/androidMain/assets/sword/`
     - iOS: `mobile/iosApp/iosApp/Resources/sword/`
   - `AndroidBibleApplication.onCreate()` and `OnboardingScreenModel.init` automatically invoke `SwordModuleInitializer.initializeModules()`, extract all bundled `.zip` files on first boot, mark them `"Installed offline"`, and skip downloading them again.

---

## 2. Starter Pack Contents & Sizes

| Module Key | Type | Approx. Size | Default Selected |
|---|---|---|---|
| `KJV` | Bible (with Strong's & Morph) | 3.4 MB | Yes |
| `StrongsGreek` | Greek Lexicon | 1.1 MB | Yes |
| `StrongsHebrew` | Hebrew Lexicon | 1.6 MB | Yes |
| `MHCC` | Matthew Henry Concise Commentary | 2.3 MB | Optional |
| `Spurgeon` | Morning & Evening Devotional | 0.9 MB | Optional |

---

## 3. Code References

- Onboarding UI & Downloader: `mobile/composeApp/src/commonMain/kotlin/com/adventdigital/hisword/ui/screens/onboarding/OnboardingScreen.kt`
- Full CrossWire Catalog & Uninstall: `mobile/composeApp/src/commonMain/kotlin/com/adventdigital/hisword/ui/screens/versions/ModuleCatalogScreen.kt`
- Platform ZIP Extraction: `SwordModuleInitializer.android.kt` / `SwordModuleInitializer.ios.kt`
