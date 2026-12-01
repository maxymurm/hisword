# HisWord Firebase Configuration (Paid Cloud Sync)

This directory holds the Cloud Firestore Security Rules and composite indexes for **HisWord Paid Cloud Sync**.

## Files

- `firestore.rules` — Enforces that every sync collection (`markers`, `labels`, `pins`, `studypads`, `preferences`, `reading_progress`) under `users/{uid}/...` requires:
  1. Authenticated owner (`request.auth.uid == uid`), AND
  2. Active paid subscription claim (`request.auth.token.sync_active == true`), set exclusively by server-side App Store / Google Play receipt verification.
- `firestore.indexes.json` — Indexes `updatedAt` for delta pulls.

## Deployment

```bash
npm install -g firebase-tools
firebase login
firebase use <your-hisword-firebase-project-id>
firebase deploy --only firestore:rules,firestore:indexes
```

See [../docs/FIREBASE_PAID_SYNC_ARCHITECTURE.md](../docs/FIREBASE_PAID_SYNC_ARCHITECTURE.md) for the complete receipt verification and client billing integration guide.
