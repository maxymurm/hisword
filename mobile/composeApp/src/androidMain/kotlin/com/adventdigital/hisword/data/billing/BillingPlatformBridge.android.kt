package com.adventdigital.hisword.data.billing

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import kotlin.coroutines.resume

/**
 * Tracks the currently resumed Android Activity so Google Play Billing can
 * present its native purchase sheet cleanly from shared KMP ViewModels/Screens.
 */
object AndroidActivityTracker : Application.ActivityLifecycleCallbacks {
    private var currentRef: WeakReference<Activity>? = null

    val currentActivity: Activity?
        get() = currentRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }

    override fun onActivityResumed(activity: Activity) {
        currentRef = WeakReference(activity)
    }

    override fun onActivityPaused(activity: Activity) {
        if (currentRef?.get() === activity) currentRef = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        currentRef = WeakReference(activity)
    }

    override fun onActivityStarted(activity: Activity) {}
    override fun onActivityStopped(activity: Activity) {}
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
    override fun onActivityDestroyed(activity: Activity) {}
}

/**
 * Real Google Play Billing Library 7.x bridge for HisWord Paid Cloud Sync subscriptions.
 */
actual class BillingPlatformBridge(private val context: Context) {

    actual val storeName: String = "Google Play"

    private var pendingPurchaseContinuation: CancellableContinuation<PurchaseResult>? = null
    private var pendingProductId: String? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        val cont = pendingPurchaseContinuation ?: return@PurchasesUpdatedListener
        pendingPurchaseContinuation = null

        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val purchase = purchases?.firstOrNull { p ->
                    p.purchaseState == Purchase.PurchaseState.PURCHASED
                }
                if (purchase != null) {
                    acknowledgeIfNeeded(purchase)
                    val productId = purchase.products.firstOrNull() ?: pendingProductId
                    if (cont.isActive) {
                        cont.resume(
                            PurchaseResult(
                                success = true,
                                productId = productId,
                                purchaseToken = purchase.purchaseToken,
                            ),
                        )
                    }
                } else if (cont.isActive) {
                    cont.resume(
                        PurchaseResult(
                            success = false,
                            errorMessage = "Purchase is pending Google Play confirmation.",
                        ),
                    )
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                if (cont.isActive) {
                    cont.resume(PurchaseResult(success = false, errorMessage = "Purchase canceled."))
                }
            }
            else -> {
                if (cont.isActive) {
                    cont.resume(
                        PurchaseResult(
                            success = false,
                            errorMessage = billingResult.debugMessage.ifBlank {
                                "Google Play Billing error (${billingResult.responseCode})."
                            },
                        ),
                    )
                }
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
        )
        .build()

    private suspend fun ensureConnected(): Boolean {
        if (billingClient.isReady) return true
        return suspendCancellableCoroutine { cont ->
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) {
                        cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                    }
                }

                override fun onBillingServiceDisconnected() {
                    if (cont.isActive) cont.resume(false)
                }
            })
        }
    }

    actual suspend fun purchaseSubscription(productId: String): PurchaseResult {
        val activity = AndroidActivityTracker.currentActivity
            ?: return PurchaseResult(success = false, errorMessage = "No active Android screen available for checkout.")

        if (!ensureConnected()) {
            return PurchaseResult(success = false, errorMessage = "Could not connect to Google Play Billing.")
        }

        val queryParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                ),
            )
            .build()

        val details: ProductDetails = suspendCancellableCoroutine<ProductDetails?> { cont ->
            billingClient.queryProductDetailsAsync(queryParams) { result, list ->
                if (cont.isActive) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        cont.resume(list.firstOrNull())
                    } else {
                        cont.resume(null)
                    }
                }
            }
        } ?: return PurchaseResult(
            success = false,
            productId = productId,
            errorMessage = "Subscription '$productId' not yet active in Google Play Console.",
        )

        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            ?: return PurchaseResult(success = false, errorMessage = "No subscription offer token available.")

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build(),
                ),
            )
            .build()

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                pendingProductId = productId
                pendingPurchaseContinuation = cont
                cont.invokeOnCancellation { pendingPurchaseContinuation = null }

                val launchResult = billingClient.launchBillingFlow(activity, flowParams)
                if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    pendingPurchaseContinuation = null
                    if (cont.isActive) {
                        cont.resume(
                            PurchaseResult(
                                success = false,
                                errorMessage = launchResult.debugMessage.ifBlank { "Unable to open Google Play checkout." },
                            ),
                        )
                    }
                }
            }
        }
    }

    actual suspend fun restorePurchases(): PurchaseResult {
        if (!ensureConnected()) {
            return PurchaseResult(success = false, errorMessage = "Could not connect to Google Play Billing.")
        }

        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        return suspendCancellableCoroutine { cont ->
            billingClient.queryPurchasesAsync(params) { result, purchases ->
                if (!cont.isActive) return@queryPurchasesAsync
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val active = purchases.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                    if (active != null) {
                        acknowledgeIfNeeded(active)
                        cont.resume(
                            PurchaseResult(
                                success = true,
                                productId = active.products.firstOrNull(),
                                purchaseToken = active.purchaseToken,
                            ),
                        )
                    } else {
                        cont.resume(
                            PurchaseResult(
                                success = false,
                                errorMessage = "No active Google Play subscription found.",
                            ),
                        )
                    }
                } else {
                    cont.resume(
                        PurchaseResult(
                            success = false,
                            errorMessage = result.debugMessage.ifBlank { "Failed to query Google Play purchases." },
                        ),
                    )
                }
            }
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (!purchase.isAcknowledged) {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(params) { /* logged by Play Billing */ }
        }
    }
}
