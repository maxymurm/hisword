package com.adventdigital.hisword.data.auth

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.http.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@Serializable
data class FirebaseAuthSession(
    val uid: String,
    val email: String? = null,
    val idToken: String,
    val refreshToken: String,
    val syncActive: Boolean = false,
)

@Serializable
private data class FirebasePasswordSignInResponse(
    val localId: String,
    val email: String? = null,
    val idToken: String,
    val refreshToken: String,
)

@Serializable
private data class FirebaseRefreshResponse(
    @SerialName("user_id") val userId: String,
    @SerialName("id_token") val idToken: String,
    @SerialName("refresh_token") val refreshToken: String,
)

/**
 * Pure-KMP Firebase Authentication client (Identity Toolkit REST API).
 *
 * Works identically on Android, iOS, and unit tests, storing tokens in
 * [TokenStorage] (AndroidKeyStore AES-GCM / iOS Keychain) and inspecting
 * server-issued `sync_active` JWT custom claims for Paid Cloud Sync.
 */
class FirebaseAuthClient(
    private val httpClient: HttpClient,
    private val tokenStorage: TokenStorage,
    private val apiKeyProvider: () -> String,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun signUpWithEmail(email: String, password: String): Result<FirebaseAuthSession> = runCatching {
        val apiKey = requireApiKey()
        val resp: FirebasePasswordSignInResponse = httpClient.post(
            "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey",
        ) {
            contentType(ContentType.Application.Json)
            setBody(mapOf("email" to email, "password" to password, "returnSecureToken" to true))
        }.body()
        persistSession(resp.localId, resp.email, resp.idToken, resp.refreshToken)
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseAuthSession> = runCatching {
        val apiKey = requireApiKey()
        val resp: FirebasePasswordSignInResponse = httpClient.post(
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey",
        ) {
            contentType(ContentType.Application.Json)
            setBody(mapOf("email" to email, "password" to password, "returnSecureToken" to true))
        }.body()
        persistSession(resp.localId, resp.email, resp.idToken, resp.refreshToken)
    }

    /**
     * Exchange a Google or Apple OAuth ID token for a Firebase Auth session.
     * @param providerId `"google.com"` or `"apple.com"`
     */
    suspend fun signInWithProviderIdToken(
        providerId: String,
        oauthIdToken: String,
    ): Result<FirebaseAuthSession> = runCatching {
        val apiKey = requireApiKey()
        val resp: FirebasePasswordSignInResponse = httpClient.post(
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=$apiKey",
        ) {
            contentType(ContentType.Application.Json)
            setBody(
                mapOf(
                    "postBody" to "id_token=$oauthIdToken&providerId=$providerId",
                    "requestUri" to "https://hisword-144.firebaseapp.com/__/auth/handler",
                    "returnIdpCredential" to true,
                    "returnSecureToken" to true,
                ),
            )
        }.body()
        persistSession(resp.localId, resp.email, resp.idToken, resp.refreshToken)
    }

    /**
     * Force-refresh the Firebase ID token (required right after receipt verification
     * sets the `sync_active: true` custom claim on the server).
     */
    suspend fun refreshSession(): Result<FirebaseAuthSession> = runCatching {
        val apiKey = requireApiKey()
        val refreshToken = tokenStorage.getRefreshToken()
            ?: error("No Firebase refresh token stored.")

        val resp: FirebaseRefreshResponse = httpClient.post(
            "https://securetoken.googleapis.com/v1/token?key=$apiKey",
        ) {
            contentType(ContentType.Application.Json)
            setBody(mapOf("grant_type" to "refresh_token", "refresh_token" to refreshToken))
        }.body()

        persistSession(resp.userId, null, resp.idToken, resp.refreshToken)
    }

    fun currentIdToken(): String? = tokenStorage.getAccessToken()

    fun signOut() {
        tokenStorage.clearAll()
    }

    private fun persistSession(
        uid: String,
        email: String?,
        idToken: String,
        refreshToken: String,
    ): FirebaseAuthSession {
        tokenStorage.setAccessToken(idToken)
        tokenStorage.setRefreshToken(refreshToken)
        return FirebaseAuthSession(
            uid = uid,
            email = email,
            idToken = idToken,
            refreshToken = refreshToken,
            syncActive = hasSyncActiveClaim(idToken),
        )
    }

    private fun requireApiKey(): String {
        val key = apiKeyProvider().trim()
        require(key.isNotEmpty()) {
            "Firebase API key is not configured. Ensure google-services.json / GoogleService-Info.plist is present."
        }
        return key
    }

    companion object {
        /**
         * Inspects the JWT payload of a Firebase ID token for the server-set `sync_active: true` claim.
         * Note: Firestore Security Rules perform authoritative cryptographic verification server-side.
         */
        @OptIn(ExperimentalEncodingApi::class)
        fun hasSyncActiveClaim(jwt: String): Boolean {
            return try {
                val parts = jwt.split('.')
                if (parts.size < 2) return false
                val payloadB64 = parts[1].replace('-', '+').replace('_', '/')
                val padded = payloadB64 + "=".repeat((4 - payloadB64.length % 4) % 4)
                val decoded = Base64.decode(padded).decodeToString()
                val obj = Json.parseToJsonElement(decoded).jsonObject
                obj["sync_active"]?.jsonPrimitive?.booleanOrNull == true
            } catch (_: Exception) {
                false
            }
        }
    }
}
