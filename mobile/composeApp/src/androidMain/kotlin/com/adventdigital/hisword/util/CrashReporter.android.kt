package com.adventdigital.hisword.util

import android.content.Context
import io.github.aakira.napier.Napier
import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.android.core.SentryAndroid
import io.sentry.protocol.User

/**
 * Android [CrashReporter] implementation wired to `io.sentry:sentry-android`.
 * Remains safely dormant (Napier logging only) until initialized with a non-blank Sentry DSN.
 */
actual class CrashReporter(private val context: Context) {

    @Volatile
    private var enabled: Boolean = false

    actual fun initialize(dsn: String) {
        val trimmed = dsn.trim()
        if (trimmed.isEmpty()) {
            Napier.d("Sentry DSN not configured; CrashReporter running in local log mode", tag = "CrashReporter")
            return
        }
        try {
            SentryAndroid.init(context) { options ->
                options.dsn = trimmed
                options.tracesSampleRate = 0.2
                options.isEnableAutoSessionTracking = true
                options.isAttachStacktrace = true
                options.isSendDefaultPii = false
            }
            enabled = true
            Napier.i("Sentry CrashReporter initialized (Android)", tag = "CrashReporter")
        } catch (e: Exception) {
            Napier.w("Sentry initialization failed: ${e.message}", tag = "CrashReporter")
        }
    }

    actual fun isEnabled(): Boolean = enabled

    actual fun reportException(throwable: Throwable) {
        Napier.e("Non-fatal: ${throwable.message}", throwable, tag = "CrashReporter")
        if (enabled) {
            Sentry.captureException(throwable)
        }
    }

    actual fun setUserId(userId: String?) {
        Napier.d("Set user: $userId", tag = "CrashReporter")
        if (enabled) {
            if (userId.isNullOrBlank()) {
                Sentry.setUser(null)
            } else {
                Sentry.setUser(User().apply { id = userId })
            }
        }
    }

    actual fun addBreadcrumb(message: String, category: String) {
        Napier.d("Breadcrumb [$category]: $message", tag = "CrashReporter")
        if (enabled) {
            Sentry.addBreadcrumb(
                Breadcrumb().apply {
                    this.message = message
                    this.category = category
                }
            )
        }
    }

    actual fun setTag(key: String, value: String) {
        Napier.d("Tag $key=$value", tag = "CrashReporter")
        if (enabled) {
            Sentry.setTag(key, value)
        }
    }
}
