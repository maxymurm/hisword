package com.adventdigital.hisword.data.billing

import android.content.Context

/**
 * Android Google Play Billing bridge.
 * Ready to delegate to `com.android.billingclient.api.BillingClient` once Play Console
 * product IDs (`hisword_sync_monthly`, `hisword_sync_yearly`) & `google-services.json` are linked.
 */
actual class BillingPlatformBridge(private val context: Context) {

    actual val storeName: String = "Google Play"

    actual suspend fun purchaseSubscription(productId: String): PurchaseResult {
        return PurchaseResult(
            success = false,
            productId = productId,
            errorMessage = "Configure Google Play Console product '$productId' & BillingClient to complete live store checkout.",
        )
    }

    actual suspend fun restorePurchases(): PurchaseResult {
        return PurchaseResult(
            success = false,
            errorMessage = "No active Google Play subscription found for this account.",
        )
    }
}
