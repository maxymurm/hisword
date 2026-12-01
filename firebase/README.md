# HisWord Firebase Configuration (`hisword-144` — Paid Cloud Sync)

This directory contains the Firebase project configuration, Cloud Firestore Security Rules, composite indexes, and TypeScript Cloud Functions for **HisWord Paid Cloud Sync**.

## Project Details
- **Project Name:** HisWord
- **Project ID:** `hisword-144` (configured in `.firebaserc`)
- **Project Number:** `849832919951`
- **Secret Config Files (gitignored):**
  - `../credentials.md`
  - `../mobile/composeApp/google-services.json`
  - `../mobile/iosApp/iosApp/GoogleService-Info.plist`

## Deploy Firestore Rules & Indexes

```bash
cd firebase
firebase login
firebase use hisword-144
firebase deploy --only firestore:rules,firestore:indexes
```

## Deploy Receipt Verification Cloud Functions

```bash
cd firebase/functions
npm install
npm run build
cd ..
firebase functions:secrets:set GOOGLE_PLAY_SERVICE_ACCOUNT_JSON
firebase functions:secrets:set REVENUECAT_WEBHOOK_AUTH
firebase deploy --only functions
```

See [../docs/FIREBASE_PAID_SYNC_ARCHITECTURE.md](../docs/FIREBASE_PAID_SYNC_ARCHITECTURE.md) for the complete architecture, product IDs (`hisword_sync_monthly`, `hisword_sync_yearly`), and store setup checklist.
