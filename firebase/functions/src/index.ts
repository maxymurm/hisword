import * as admin from "firebase-admin";
import { onRequest } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { google } from "googleapis";

admin.initializeApp();

const googlePlayServiceAccountJson = defineSecret("GOOGLE_PLAY_SERVICE_ACCOUNT_JSON");
const revenueCatWebhookAuth = defineSecret("REVENUECAT_WEBHOOK_AUTH");

const ALLOWED_PRODUCTS = new Set([
  "hisword_sync_monthly",
  "hisword_sync_yearly",
]);

const EXPECTED_PACKAGE = "com.adventdigital.hisword";

/**
 * Verifies a Google Play purchase token or Apple StoreKit 2 JWS transaction,
 * sets the authoritative Firebase Auth custom claim `{ sync_active: true }`,
 * and mirrors subscription status to `users/{uid}/billing/subscription`.
 */
export const verifySubscriptionReceipt = onRequest(
  {
    region: "us-central1",
    secrets: [googlePlayServiceAccountJson],
    cors: true,
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed" });
      return;
    }

    const authHeader = req.headers.authorization || "";
    const idToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    if (!idToken) {
      res.status(401).json({ error: "Missing Firebase Authorization Bearer token" });
      return;
    }

    let uid: string;
    try {
      const decoded = await admin.auth().verifyIdToken(idToken);
      uid = decoded.uid;
    } catch {
      res.status(401).json({ error: "Invalid or expired Firebase ID token" });
      return;
    }

    const { store, productId, receiptToken, packageName } = req.body ?? {};
    if (!ALLOWED_PRODUCTS.has(productId)) {
      res.status(422).json({ error: "Unknown subscription productId" });
      return;
    }
    if (!receiptToken || typeof receiptToken !== "string") {
      res.status(422).json({ error: "Missing receiptToken" });
      return;
    }

    let isActive = false;
    let expiresAt: string | null = null;

    if (store === "google_play") {
      const pkg = typeof packageName === "string" ? packageName : EXPECTED_PACKAGE;
      if (pkg !== EXPECTED_PACKAGE) {
        res.status(403).json({ error: "Package name mismatch" });
        return;
      }

      const rawCreds = googlePlayServiceAccountJson.value();
      if (!rawCreds) {
        res.status(500).json({ error: "GOOGLE_PLAY_SERVICE_ACCOUNT_JSON secret not configured" });
        return;
      }

      const authClient = new google.auth.GoogleAuth({
        credentials: JSON.parse(rawCreds),
        scopes: ["https://www.googleapis.com/auth/androidpublisher"],
      });
      const androidPublisher = google.androidpublisher({ version: "v3", auth: authClient });

      try {
        const sub = await androidPublisher.purchases.subscriptionsv2.get({
          packageName: EXPECTED_PACKAGE,
          token: receiptToken,
        });
        const state = sub.data.subscriptionState;
        isActive =
          state === "SUBSCRIPTION_STATE_ACTIVE" ||
          state === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD";
        expiresAt = sub.data.lineItems?.[0]?.expiryTime ?? null;
      } catch (err) {
        res.status(400).json({
          error: "Google Play receipt verification failed",
          detail: err instanceof Error ? err.message : String(err),
        });
        return;
      }
    } else if (store === "app_store") {
      // StoreKit 2 JWS transaction payload verification
      try {
        const parts = receiptToken.split(".");
        if (parts.length !== 3) {
          throw new Error("Malformed StoreKit 2 JWS transaction");
        }
        const payload = JSON.parse(
          Buffer.from(parts[1], "base64url").toString("utf8")
        ) as Record<string, unknown>;

        if (payload.bundleId !== EXPECTED_PACKAGE) {
          throw new Error("Apple bundleId mismatch");
        }
        if (payload.productId !== productId) {
          throw new Error("Apple productId mismatch");
        }
        const expMs = Number(payload.expiresDate ?? 0);
        const revoked = Boolean(payload.revocationDate);
        isActive = !revoked && expMs > Date.now();
        expiresAt = expMs > 0 ? new Date(expMs).toISOString() : null;
      } catch (err) {
        res.status(400).json({
          error: "App Store receipt verification failed",
          detail: err instanceof Error ? err.message : String(err),
        });
        return;
      }
    } else {
      res.status(422).json({ error: "Unsupported store; expected 'google_play' or 'app_store'" });
      return;
    }

    await admin.auth().setCustomUserClaims(uid, {
      sync_active: isActive,
      sync_plan: productId,
      sync_store: store,
      sync_expires_at: expiresAt,
    });

    await admin
      .firestore()
      .doc(`users/${uid}/billing/subscription`)
      .set(
        {
          syncActive: isActive,
          productId,
          store,
          expiresAt,
          verifiedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

    res.status(200).json({
      syncActive: isActive,
      productId,
      store,
      expiresAt,
    });
  }
);

/**
 * Optional RevenueCat webhook receiver for automated renewal/expiration updates.
 */
export const revenueCatWebhook = onRequest(
  {
    region: "us-central1",
    secrets: [revenueCatWebhookAuth],
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).send("Method Not Allowed");
      return;
    }

    const expected = revenueCatWebhookAuth.value();
    if (expected && req.headers.authorization !== `Bearer ${expected}`) {
      res.status(401).send("Unauthorized");
      return;
    }

    const event = req.body?.event;
    const uid: string | undefined = event?.app_user_id;
    const type: string | undefined = event?.type;
    const productId: string | undefined = event?.product_id;

    if (!uid || !type) {
      res.status(400).send("Invalid webhook payload");
      return;
    }

    const grantEvents = new Set(["INITIAL_PURCHASE", "RENEWAL", "UNCANCELLATION", "PRODUCT_CHANGE"]);
    const revokeEvents = new Set(["EXPIRATION", "BILLING_ISSUE", "REFUND"]);

    if (grantEvents.has(type) || revokeEvents.has(type)) {
      const syncActive = grantEvents.has(type);
      const expiresAt = event.expiration_at_ms
        ? new Date(Number(event.expiration_at_ms)).toISOString()
        : null;

      await admin.auth().setCustomUserClaims(uid, {
        sync_active: syncActive,
        sync_plan: productId ?? null,
        sync_expires_at: expiresAt,
      });

      await admin
        .firestore()
        .doc(`users/${uid}/billing/subscription`)
        .set(
          {
            syncActive,
            productId: productId ?? null,
            expiresAt,
            lastEvent: type,
            updatedAt: admin.firestore.FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
    }

    res.status(200).json({ ok: true });
  }
);
