package com.adventdigital.hisword.data.sync

import com.adventdigital.hisword.data.billing.SubscriptionManager
import com.adventdigital.hisword.data.billing.SyncEntitlementRequiredException
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class FirestoreSyncPayload(
    val collection: String,
    val gid: String,
    val deviceId: String,
    val updatedAt: String,
    val isDeleted: Boolean = false,
    val jsonBody: String,
)

/**
 * Pure-KMP Cloud Firestore REST sync transport strictly gated by [SubscriptionManager].
 *
 * Enforces the HisWord product rule:
 * - Local SQLDelight annotations & markers are ALWAYS free & offline.
 * - Cloud push/pull to Firestore requires BOTH a valid Firebase ID token AND
 *   an active paid subscription (`sync_active == true` also enforced in `firestore.rules`).
 */
class FirestoreSyncClient(
    private val httpClient: HttpClient,
    private val subscriptionManager: SubscriptionManager,
    private val projectIdProvider: () -> String,
    private val idTokenProvider: () -> String?,
) {
    /**
     * Push a synced entity document to `users/{uid}/{collection}/{gid}`.
     * Throws [SyncEntitlementRequiredException] if the user does not have an active subscription.
     */
    suspend fun pushDocument(uid: String, payload: FirestoreSyncPayload): Boolean {
        requirePaidSync()
        val projectId = projectIdProvider().ifBlank { return false }
        val idToken = idTokenProvider() ?: return false

        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/users/$uid/${payload.collection}/${payload.gid}"
        val response = httpClient.patch(url) {
            header(HttpHeaders.Authorization, "Bearer $idToken")
            contentType(ContentType.Application.Json)
            setBody(
                mapOf(
                    "fields" to mapOf(
                        "gid" to mapOf("stringValue" to payload.gid),
                        "deviceId" to mapOf("stringValue" to payload.deviceId),
                        "updatedAt" to mapOf("stringValue" to payload.updatedAt),
                        "isDeleted" to mapOf("booleanValue" to payload.isDeleted),
                        "payload" to mapOf("stringValue" to payload.jsonBody),
                    ),
                ),
            )
        }
        return response.status.isSuccess()
    }

    /**
     * Pull all documents in `users/{uid}/{collection}` updated since [sinceIso].
     * Throws [SyncEntitlementRequiredException] if unsubscribed.
     */
    suspend fun pullCollectionRaw(uid: String, collection: String): String {
        requirePaidSync()
        val projectId = projectIdProvider().ifBlank { return "{}" }
        val idToken = idTokenProvider() ?: return "{}"

        val url = "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents/users/$uid/$collection"
        val response = httpClient.get(url) {
            header(HttpHeaders.Authorization, "Bearer $idToken")
        }
        return if (response.status.isSuccess()) response.bodyAsText() else "{}"
    }

    fun requirePaidSync() {
        if (!subscriptionManager.isCloudSyncAllowed) {
            throw SyncEntitlementRequiredException()
        }
    }
}
