package com.adventdigital.hisword.data.auth

import io.github.aakira.napier.Napier
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AuthenticationServices.ASAuthorization
import platform.AuthenticationServices.ASAuthorizationAppleIDCredential
import platform.AuthenticationServices.ASAuthorizationAppleIDProvider
import platform.AuthenticationServices.ASAuthorizationController
import platform.AuthenticationServices.ASAuthorizationControllerDelegateProtocol
import platform.AuthenticationServices.ASAuthorizationScopeEmail
import platform.AuthenticationServices.ASAuthorizationScopeFullName
import platform.Foundation.NSError
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.darwin.NSObject
import kotlin.coroutines.resume

/**
 * iOS Google Sign-In via Google Sign-In SDK (GIDSignIn).
 * Requires adding the GoogleSignIn Swift package / CocoaPod in iosApp.
 */
actual class GoogleSignInManager {

    actual suspend fun signIn(): SocialSignInResult? {
        Napier.w("GoogleSignIn: iOS requires GIDSignIn SDK wiring in iosApp", tag = "Auth")
        return null
    }

    actual fun signOut() {
        Napier.d("GoogleSignIn: iOS signOut", tag = "Auth")
    }
}

/**
 * iOS Apple Sign-In backed by Apple's native AuthenticationServices framework.
 */
actual class AppleSignInManager {

    actual suspend fun signIn(): SocialSignInResult? = suspendCancellableCoroutine { continuation ->
        val provider = ASAuthorizationAppleIDProvider()
        val request = provider.createRequest().apply {
            requestedScopes = listOf(ASAuthorizationScopeFullName, ASAuthorizationScopeEmail)
        }

        val delegate = object : NSObject(), ASAuthorizationControllerDelegateProtocol {
            override fun authorizationController(
                controller: ASAuthorizationController,
                didCompleteWithAuthorization: ASAuthorization,
            ) {
                val credential = didCompleteWithAuthorization.credential as? ASAuthorizationAppleIDCredential
                val tokenData = credential?.identityToken
                val idToken = tokenData?.let {
                    NSString.create(data = it, encoding = NSUTF8StringEncoding)?.toString()
                }

                if (continuation.isActive) {
                    if (idToken != null) {
                        val given = credential.fullName?.givenName.orEmpty()
                        val family = credential.fullName?.familyName.orEmpty()
                        val fullName = listOf(given, family).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
                        continuation.resume(
                            SocialSignInResult(
                                provider = "apple",
                                idToken = idToken,
                                email = credential.email,
                                displayName = fullName,
                            )
                        )
                    } else {
                        Napier.w("AppleSignIn: missing identityToken", tag = "Auth")
                        continuation.resume(null)
                    }
                }
            }

            override fun authorizationController(
                controller: ASAuthorizationController,
                didCompleteWithError: NSError,
            ) {
                Napier.w("AppleSignIn: failed (${didCompleteWithError.localizedDescription})", tag = "Auth")
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        }

        val controller = ASAuthorizationController(authorizationRequests = listOf(request))
        controller.delegate = delegate
        controller.performRequests()
    }
}
