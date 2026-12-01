package com.adventdigital.hisword.data.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.adventdigital.hisword.di.ApiConfig

/**
 * Android Google Sign-In via AndroidX Credential Manager + Google ID library.
 * Configure [ApiConfig.GOOGLE_WEB_CLIENT_ID] with your OAuth 2.0 Web Client ID.
 */
actual class GoogleSignInManager(
    private val context: Context,
) {
    private val credentialManager by lazy { CredentialManager.create(context) }
    private val signOutScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    actual suspend fun signIn(): SocialSignInResult? {
        val webClientId = ApiConfig.GOOGLE_WEB_CLIENT_ID
        if (webClientId.isBlank()) {
            Napier.w("GoogleSignIn: ApiConfig.GOOGLE_WEB_CLIENT_ID is not configured", tag = "Auth")
            return null
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                request = request,
                context = context,
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                SocialSignInResult(
                    provider = "google",
                    idToken = googleCred.idToken,
                    email = googleCred.id,
                    displayName = googleCred.displayName,
                )
            } else {
                Napier.w("GoogleSignIn: unexpected credential type ${credential.type}", tag = "Auth")
                null
            }
        } catch (e: GetCredentialCancellationException) {
            Napier.d("GoogleSignIn: user cancelled", tag = "Auth")
            null
        } catch (e: GoogleIdTokenParsingException) {
            Napier.e("GoogleSignIn: invalid Google ID token", e, tag = "Auth")
            null
        } catch (e: GetCredentialException) {
            Napier.e("GoogleSignIn: credential request failed", e, tag = "Auth")
            null
        }
    }

    actual fun signOut() {
        signOutScope.launch {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
                Napier.d("GoogleSignIn: credential state cleared", tag = "Auth")
            } catch (e: Exception) {
                Napier.w("GoogleSignIn: clearCredentialState failed", e, tag = "Auth")
            }
        }
    }
}

/**
 * Android Apple Sign-In: not a native flow on Android. Returns null.
 */
actual class AppleSignInManager {
    actual suspend fun signIn(): SocialSignInResult? {
        Napier.d("AppleSignIn: not available natively on Android", tag = "Auth")
        return null
    }
}
