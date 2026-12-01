package com.adventdigital.hisword.data.billing

import com.adventdigital.hisword.data.auth.FirebaseAuthClient
import com.russhwolf.settings.Settings
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * Subscription entitlement states governing Paid Cloud Sync.
 *
 * Offline features (reading, SWORD modules, bookmarks, highlights, notes, StudyPads,
 * pins, search, TTS, verse cards) are ALWAYS free regardless of entitlement.
 */
enum class SyncEntitlement {
    FREE_OFFLINE,
    ACTIVE_SUBSCRIBER,
    GRACE_PERIOD,
    EXPIRED,
}

@Serializable
data class SyncSubscriptionPlan(
    val productId: String,
    val title: String,
    val billingPeriodLabel: String,
    val displayPrice: String,
    val badge: String? = null,
)

data class PurchaseResult(
    val success: Boolean,
    val productId: String? = null,
    val purchaseToken: String? = null,
    val errorMessage: String? = null,
)

/**
 * Platform App Store billing bridge.
 * - Android: Google Play Billing Library
 * - iOS: StoreKit 2
 */
expect class BillingPlatformBridge {
    val storeName: String
    suspend fun purchaseSubscription(productId: String): PurchaseResult
    suspend fun restorePurchases(): PurchaseResult
}

/**
 * Single source of truth for Paid Cloud Sync entitlements.
 */
class SubscriptionManager(
    private val settings: Settings,
    private val billingBridge: BillingPlatformBridge? = null,
    private val httpClient: HttpClient? = null,
    private val firebaseAuth: FirebaseAuthClient? = null,
    private val functionsBaseUrlProvider: () -> String = { "" },
) {
    private val _entitlement = MutableStateFlow(loadStoredEntitlement())
    val entitlement: StateFlow<SyncEntitlement> = _entitlement.asStateFlow()

    private val _activeProductId = MutableStateFlow(settings.getStringOrNull(KEY_PRODUCT_ID))
    val activeProductId: StateFlow<String?> = _activeProductId.asStateFlow()

    val isCloudSyncAllowed: Boolean
        get() = _entitlement.value == SyncEntitlement.ACTIVE_SUBSCRIBER ||
            _entitlement.value == SyncEntitlement.GRACE_PERIOD

    val storeDisplayName: String
        get() = billingBridge?.storeName ?: "App Store"

    fun availablePlans(): List<SyncSubscriptionPlan> = DEFAULT_PLANS

    suspend fun purchase(productId: String): PurchaseResult {
        val bridge = billingBridge ?: return PurchaseResult(
            success = false,
            errorMessage = "Store billing bridge is not configured on this platform.",
        )
        val result = bridge.purchaseSubscription(productId)
        if (result.success) {
            val verified = verifyReceiptOnServer(
                store = if (bridge.storeName.contains("Google", ignoreCase = true)) "google_play" else "app_store",
                productId = result.productId ?: productId,
                receiptToken = result.purchaseToken,
            )
            if (verified) {
                grantEntitlement(productId = result.productId ?: productId, state = SyncEntitlement.ACTIVE_SUBSCRIBER)
            } else {
                return PurchaseResult(
                    success = false,
                    productId = result.productId ?: productId,
                    purchaseToken = result.purchaseToken,
                    errorMessage = "Purchase succeeded on ${bridge.storeName}, but server receipt verification failed. Please sign in and tap Restore Purchases.",
                )
            }
        }
        return result
    }

    suspend fun restore(): PurchaseResult {
        val bridge = billingBridge ?: return PurchaseResult(
            success = false,
            errorMessage = "Store billing bridge is not configured on this platform.",
        )
        val result = bridge.restorePurchases()
        if (result.success && result.productId != null) {
            val verified = verifyReceiptOnServer(
                store = if (bridge.storeName.contains("Google", ignoreCase = true)) "google_play" else "app_store",
                productId = result.productId,
                receiptToken = result.purchaseToken,
            )
            if (verified) {
                grantEntitlement(productId = result.productId, state = SyncEntitlement.ACTIVE_SUBSCRIBER)
            }
        }
        return result
    }

    /**
     * Submits the App Store JWS or Google Play purchase token to Firebase Cloud Function
     * `verifySubscriptionReceipt` so the server validates the receipt and sets the
     * Firebase Auth custom claim `sync_active: true`, then refreshes the ID token.
     */
    private suspend fun verifyReceiptOnServer(
        store: String,
        productId: String,
        receiptToken: String?,
    ): Boolean {
        val client = httpClient ?: return true
        val auth = firebaseAuth ?: return true
        val baseUrl = functionsBaseUrlProvider().trimEnd('/')
        val idToken = auth.currentIdToken()
        if (baseUrl.isBlank() || idToken.isNullOrBlank() || receiptToken.isNullOrBlank()) {
            return false
        }

        return try {
            val response = client.post("$baseUrl/verifySubscriptionReceipt") {
                header(HttpHeaders.Authorization, "Bearer $idToken")
                contentType(ContentType.Application.Json)
                setBody(
                    mapOf(
                        "store" to store,
                        "productId" to productId,
                        "receiptToken" to receiptToken,
                        "packageName" to "com.adventdigital.hisword",
                    ),
                )
            }
            if (response.status.isSuccess()) {
                // Refresh JWT immediately so new `sync_active: true` claim takes effect in Firestore
                auth.refreshSession()
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Called after Firebase Auth custom claim (`sync_active`) or store receipt verification confirms status.
     */
    fun grantEntitlement(productId: String?, state: SyncEntitlement = SyncEntitlement.ACTIVE_SUBSCRIBER) {
        settings.putString(KEY_ENTITLEMENT, state.name)
        if (productId != null) {
            settings.putString(KEY_PRODUCT_ID, productId)
        }
        _entitlement.value = state
        _activeProductId.value = productId
    }

    fun revokeToOfflineFree() {
        settings.putString(KEY_ENTITLEMENT, SyncEntitlement.FREE_OFFLINE.name)
        settings.remove(KEY_PRODUCT_ID)
        _entitlement.value = SyncEntitlement.FREE_OFFLINE
        _activeProductId.value = null
    }

    private fun loadStoredEntitlement(): SyncEntitlement {
        val raw = settings.getStringOrNull(KEY_ENTITLEMENT) ?: return SyncEntitlement.FREE_OFFLINE
        return SyncEntitlement.entries.firstOrNull { it.name == raw } ?: SyncEntitlement.FREE_OFFLINE
    }

    companion object {
        const val PRODUCT_SYNC_MONTHLY = "hisword_sync_monthly"
        const val PRODUCT_SYNC_YEARLY = "hisword_sync_yearly"

        private const val KEY_ENTITLEMENT = "hisword_sync_entitlement"
        private const val KEY_PRODUCT_ID = "hisword_sync_product_id"

        val DEFAULT_PLANS = listOf(
            SyncSubscriptionPlan(
                productId = PRODUCT_SYNC_YEARLY,
                title = "HisWord Sync Annual",
                billingPeriodLabel = "per year",
                displayPrice = "$22.99",
                badge = "Save 35%",
            ),
            SyncSubscriptionPlan(
                productId = PRODUCT_SYNC_MONTHLY,
                title = "HisWord Sync Monthly",
                billingPeriodLabel = "per month",
                displayPrice = "$2.99",
            ),
        )
    }
}

class SyncEntitlementRequiredException(
    message: String = "An active HisWord Sync subscription is required to sync annotations across devices. All local offline markers remain free.",
) : IllegalStateException(message)
