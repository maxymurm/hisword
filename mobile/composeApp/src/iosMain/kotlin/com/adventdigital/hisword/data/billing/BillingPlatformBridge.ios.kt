package com.adventdigital.hisword.data.billing

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Callback interface implemented in Swift (`StoreKit2Bridge.swift`) using native
 * iOS StoreKit 2 (`Product.products(for:)`, `product.purchase()`, `Transaction.currentEntitlements`).
 */
interface IosStoreKit2Delegate {
    fun purchase(productId: String, onComplete: (success: Boolean, productId: String?, jwsReceipt: String?, error: String?) -> Unit)
    fun restore(onComplete: (success: Boolean, productId: String?, jwsReceipt: String?, error: String?) -> Unit)
}

object StoreKit2BridgeHolder {
    var delegate: IosStoreKit2Delegate? = null
}

actual class BillingPlatformBridge {

    actual val storeName: String = "App Store"

    actual suspend fun purchaseSubscription(productId: String): PurchaseResult {
        val delegate = StoreKit2BridgeHolder.delegate
            ?: return PurchaseResult(
                success = false,
                productId = productId,
                errorMessage = "StoreKit 2 delegate not registered in iOSApp.swift.",
            )

        return suspendCancellableCoroutine { cont ->
            delegate.purchase(productId) { success, prodId, receipt, error ->
                if (cont.isActive) {
                    cont.resume(
                        PurchaseResult(
                            success = success,
                            productId = prodId,
                            purchaseToken = receipt,
                            errorMessage = error,
                        ),
                    )
                }
            }
        }
    }

    actual suspend fun restorePurchases(): PurchaseResult {
        val delegate = StoreKit2BridgeHolder.delegate
            ?: return PurchaseResult(
                success = false,
                errorMessage = "StoreKit 2 delegate not registered in iOSApp.swift.",
            )

        return suspendCancellableCoroutine { cont ->
            delegate.restore { success, prodId, receipt, error ->
                if (cont.isActive) {
                    cont.resume(
                        PurchaseResult(
                            success = success,
                            productId = prodId,
                            purchaseToken = receipt,
                            errorMessage = error,
                        ),
                    )
                }
            }
        }
    }
}
