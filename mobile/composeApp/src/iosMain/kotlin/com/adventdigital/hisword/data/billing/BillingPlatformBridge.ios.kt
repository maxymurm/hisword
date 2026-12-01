package com.adventdigital.hisword.data.billing

/**
 * iOS StoreKit 2 billing bridge.
 * Ready to delegate to Swift StoreKit 2 (`Product.purchase()` / `Transaction.currentEntitlements`)
 * once App Store Connect IAPs (`hisword_sync_monthly`, `hisword_sync_yearly`) & `GoogleService-Info.plist` are linked.
 */
actual class BillingPlatformBridge {

    actual val storeName: String = "App Store"

    actual suspend fun purchaseSubscription(productId: String): PurchaseResult {
        return PurchaseResult(
            success = false,
            productId = productId,
            errorMessage = "Configure App Store Connect product '$productId' & StoreKit 2 bridge to complete live checkout.",
        )
    }

    actual suspend fun restorePurchases(): PurchaseResult {
        return PurchaseResult(
            success = false,
            errorMessage = "No active App Store subscription found for this Apple ID.",
        )
    }
}
