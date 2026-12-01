package com.adventdigital.hisword.data.billing

import com.russhwolf.settings.Settings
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
            grantEntitlement(productId = productId, state = SyncEntitlement.ACTIVE_SUBSCRIBER)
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
            grantEntitlement(productId = result.productId, state = SyncEntitlement.ACTIVE_SUBSCRIBER)
        }
        return result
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
