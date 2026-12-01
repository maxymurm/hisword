# HisWord — Firebase Paid Cloud Sync & App Store Billing Architecture

> **Status:** Architecture & Client Gate Implemented (awaiting Firebase project config `google-services.json` / `GoogleService-Info.plist` & store product IDs)  
> **Strategic Pivot:** Replaces Laravel Forge + Reverb WebSocket server infrastructure with **Firebase Auth + Cloud Firestore**, gated strictly behind **App Store (StoreKit 2) & Google Play Billing** subscriptions.

---

## 1. Product Tier Boundary (Offline-First Promise)

| Feature | Free (No Account / Offline) | HisWord Sync Pro (Signed In + Paid Subscription) |
|---|---|---|
| SWORD Bibles, Commentaries, Lexicons, Devotionals, GenBooks | **100% Free & Offline** | Included |
| Bookmarks, Full/Partial/Multiple Highlights, Notes, StudyPads, Labels, Pins | **100% Free & Offline** (SQLDelight) | Included + Real-Time Multi-Device Cloud Sync |
| Offline Full-Text Search, Split-Screen, Verse Compare, Gospel Harmonies | **100% Free & Offline** | Included |
| Native TTS Audio, Verse Image Cards, Songs & Hymns, JSON Backup/Restore | **100% Free & Offline** | Included |
| Cloud Sync across Android, iOS, Web & Desktop | Not enabled | **Unlocked via Active Store Subscription** |
| Real-Time Conflict Resolution (LWW + Echo Suppression) | Local only | **Cloud Firestore Real-Time Sync** |

**Key Policy Rule:** Signing in does **not** lock or delete local offline data. Local SQLDelight remains the primary source of truth; once signed in, cloud push/pull requires an active subscription (`SyncEntitlement.ACTIVE_SUBSCRIBER`). If a subscription lapses, all data stays safely readable and editable offline on the device.

---

## 2. Why Firebase Instead of Laravel Forge + Reverb?

1. **Zero Persistent WebSocket Ops:** Eliminates managing Redis, Horizon, Reverb supervisors, TLS renewals, and horizontal socket scaling on Forge.
2. **Scales to Zero:** Free Spark / low-cost Blaze usage proportional strictly to **paying sync subscribers** — unit economics stay profitably positive per subscriber.
3. **Native Mobile Resilience:** Built-in offline-friendly document model + HTTPS REST/SDK transport + Auth (Email, Google, Apple).
4. **Server-Enforced Paywall:** Firestore Security Rules (`firebase/firestore.rules`) enforce `request.auth.token.sync_active == true` at the database layer — impossible for a modified client to bypass.

---

## 3. App Store & Google Play Receipt Verification Flow

```
Mobile App (Android Play Billing / iOS StoreKit 2)
   │ 1. User taps Subscribe (hisword_sync_monthly / hisword_sync_yearly)
   ▼
Store Purchase Receipt / Purchase Token
   │ 2. Client sends receipt (or RevenueCat SDK webhook fires)
   ▼
Firebase Cloud Function (verifySubscriptionReceipt)
   │ 3. Verifies with Google Play Developer API / Apple App Store Server API v2
   │ 4. Sets Firebase Auth Custom Claim: { sync_active: true, plan, expires_at }
   │ 5. Writes read-only status doc: users/{uid}/billing/subscription
   ▼
Mobile Client refreshes Firebase ID Token
   │ 6. SubscriptionManager transitions to ACTIVE_SUBSCRIBER
   │ 7. FirestoreSyncClient pushes offline SQLDelight queue & pulls cloud delta
```

> **Recommendation for fastest StoreKit 2 + Play Billing + Web Stripe unification:** Use **RevenueCat** (free up to \$2.5k MTR) connected to the Firebase Extension (`firestore-revenuecat-purchases`), which automatically validates Apple/Google receipts, handles renewals, grace periods, refunds, and sets the `sync_active` custom claim in Firebase Auth!

---

## 4. Firestore Document Schema

All synced records live under `users/{uid}/{collection}/{gid}`:

- `users/{uid}/markers/{gid}` — Bookmarks (`kind=0`), Notes (`kind=1`), Highlights (`kind=2`, including `startOffset`, `endOffset`, `color`, `ari`, `verseCount`, `caption`).
- `users/{uid}/labels/{gid}` — Labels/Topics (`title`, `backgroundColor`, `ordering`).
- `users/{uid}/pins/{gid}` — Progress Marks / 5 Pins (`preset`, `ari`, `caption`).
- `users/{uid}/studypads/{gid}` — StudyPad documents (`title`, `content`, `linkedAris`).
- `users/{uid}/preferences/{key}` — Reader appearance & workspace preferences.
- `users/{uid}/reading_progress/{planId}` — Completed reading plan days.

Every document includes:
- `gid` (UUID v4)
- `deviceId` (UUID per install — used for echo suppression)
- `updatedAt` (ISO-8601 UTC timestamp — LWW tie-breaker)
- `isDeleted` (boolean tombstone — delete wins)

---

## 5. Product IDs (Configure in Play Console & App Store Connect)

| Product ID | Billing Period | Suggested Price | Entitlement |
|---|---|---|---|
| `hisword_sync_monthly` | Monthly | \$2.99 / mo | `sync_active` |
| `hisword_sync_yearly` | Annual (Save ~35%) | \$22.99 / yr | `sync_active` |

---

## 6. Deployment Checklist (When Ready for Store Submission)

1. Create Firebase project (`hisword-app`) and enable **Firebase Auth** (Email, Google, Apple) + **Cloud Firestore**.
2. Deploy rules & indexes:
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes
   ```
3. Add `google-services.json` to `mobile/composeApp/` and `GoogleService-Info.plist` to `mobile/iosApp/iosApp/`.
4. Create `hisword_sync_monthly` and `hisword_sync_yearly` subscriptions in **Google Play Console** and **App Store Connect**.
5. Wire Google Play Billing Library (`com.android.billingclient:billing-ktx`) in `BillingPlatformBridge.android.kt` and StoreKit 2 (`Product.purchase()`) in `BillingPlatformBridge.ios.kt` (or RevenueCat KMP SDK).
