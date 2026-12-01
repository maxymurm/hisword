package com.adventdigital.hisword.data.billing

import com.adventdigital.hisword.data.auth.FirebaseAuthClient
import com.adventdigital.hisword.data.sync.FirestoreSyncClient
import com.adventdigital.hisword.data.sync.FirestoreSyncPayload
import com.russhwolf.settings.Settings
import io.ktor.client.*
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class InMemorySettings : Settings {
    private val map = mutableMapOf<String, Any>()
    override val keys: Set<String> get() = map.keys
    override val size: Int get() = map.size
    override fun clear() = map.clear()
    override fun remove(key: String) { map.remove(key) }
    override fun hasKey(key: String): Boolean = key in map
    override fun putInt(key: String, value: Int) { map[key] = value }
    override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
    override fun getIntOrNull(key: String): Int? = map[key] as? Int
    override fun putLong(key: String, value: Long) { map[key] = value }
    override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
    override fun getLongOrNull(key: String): Long? = map[key] as? Long
    override fun putString(key: String, value: String) { map[key] = value }
    override fun getString(key: String, defaultValue: String): String = map[key] as? String ?: defaultValue
    override fun getStringOrNull(key: String): String? = map[key] as? String
    override fun putFloat(key: String, value: Float) { map[key] = value }
    override fun getFloat(key: String, defaultValue: Float): Float = map[key] as? Float ?: defaultValue
    override fun getFloatOrNull(key: String): Float? = map[key] as? Float
    override fun putDouble(key: String, value: Double) { map[key] = value }
    override fun getDouble(key: String, defaultValue: Double): Double = map[key] as? Double ?: defaultValue
    override fun getDoubleOrNull(key: String): Double? = map[key] as? Double
    override fun putBoolean(key: String, value: Boolean) { map[key] = value }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
    override fun getBooleanOrNull(key: String): Boolean? = map[key] as? Boolean
}

class SubscriptionGateTest {

    @Test
    fun defaultsToFreeOfflineAndBlocksCloudSync() = runTest {
        val manager = SubscriptionManager(settings = InMemorySettings())
        assertEquals(SyncEntitlement.FREE_OFFLINE, manager.entitlement.value)
        assertFalse(manager.isCloudSyncAllowed)

        val client = FirestoreSyncClient(
            httpClient = HttpClient(),
            subscriptionManager = manager,
            projectIdProvider = { "hisword-test" },
            idTokenProvider = { "fake-token" },
        )

        assertFailsWith<SyncEntitlementRequiredException> {
            client.pushDocument(
                uid = "user-1",
                payload = FirestoreSyncPayload(
                    collection = "markers",
                    gid = "gid-1",
                    deviceId = "dev-1",
                    updatedAt = "2026-12-01T00:00:00Z",
                    jsonBody = "{}",
                ),
            )
        }
    }

    @Test
    fun activeSubscriberUnlocksCloudSyncAndPersistsEntitlement() {
        val settings = InMemorySettings()
        val manager = SubscriptionManager(settings = settings)
        manager.grantEntitlement(SubscriptionManager.PRODUCT_SYNC_YEARLY, SyncEntitlement.ACTIVE_SUBSCRIBER)

        assertTrue(manager.isCloudSyncAllowed)
        assertEquals(SubscriptionManager.PRODUCT_SYNC_YEARLY, manager.activeProductId.value)

        // Persists across app restarts
        val reloaded = SubscriptionManager(settings = settings)
        assertEquals(SyncEntitlement.ACTIVE_SUBSCRIBER, reloaded.entitlement.value)
        assertTrue(reloaded.isCloudSyncAllowed)

        // Revoking returns cleanly to offline free mode
        reloaded.revokeToOfflineFree()
        assertFalse(reloaded.isCloudSyncAllowed)
        assertEquals(SyncEntitlement.FREE_OFFLINE, reloaded.entitlement.value)
    }

    @Test
    fun parsesFirebaseSyncActiveJwtClaim() {
        // Payload: {"sub":"u1","sync_active":true}
        val activeJwt = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1MSIsInN5bmNfYWN0aXZlIjp0cnVlfQ.sig"
        // Payload: {"sub":"u1","sync_active":false}
        val inactiveJwt = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiJ1MSIsInN5bmNfYWN0aXZlIjpmYWxzZX0.sig"

        assertTrue(FirebaseAuthClient.hasSyncActiveClaim(activeJwt))
        assertFalse(FirebaseAuthClient.hasSyncActiveClaim(inactiveJwt))
        assertFalse(FirebaseAuthClient.hasSyncActiveClaim("malformed"))
    }
}
