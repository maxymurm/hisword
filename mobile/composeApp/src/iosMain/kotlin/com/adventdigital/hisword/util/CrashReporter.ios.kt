package com.adventdigital.hisword.util

import io.github.aakira.napier.Napier

/**
 * Swift bridge interface allowing `iosApp` to plug in `SentryCocoa` (via SPM)
 * without forcing CocoaPods linkage on non-macOS hosts.
 */
interface SentryIosDelegate {
    fun start(dsn: String)
    fun captureError(message: String, stackTrace: String)
    fun setUserId(userId: String?)
    fun addBreadcrumb(message: String, category: String)
    fun setTag(key: String, value: String)
}

object SentryIosBridgeHolder {
    var delegate: SentryIosDelegate? = null
}

/**
 * iOS [CrashReporter] implementation forwarding to [SentryIosBridgeHolder.delegate]
 * when configured with a non-blank DSN, while always logging locally via Napier.
 */
actual class CrashReporter {

    private var enabled: Boolean = false

    actual fun initialize(dsn: String) {
        val trimmed = dsn.trim()
        if (trimmed.isEmpty()) {
            Napier.d("Sentry DSN not configured; CrashReporter running in local log mode (iOS)", tag = "CrashReporter")
            return
        }
        val bridge = SentryIosBridgeHolder.delegate
        if (bridge != null) {
            bridge.start(trimmed)
            enabled = true
            Napier.i("Sentry CrashReporter initialized (iOS)", tag = "CrashReporter")
        } else {
            Napier.w("Sentry DSN provided but SentryIosBridgeHolder.delegate is not attached", tag = "CrashReporter")
        }
    }

    actual fun isEnabled(): Boolean = enabled

    actual fun reportException(throwable: Throwable) {
        Napier.e("Non-fatal: ${throwable.message}", throwable, tag = "CrashReporter")
        if (enabled) {
            SentryIosBridgeHolder.delegate?.captureError(
                message = throwable.message ?: throwable::class.simpleName ?: "Unknown error",
                stackTrace = throwable.stackTraceToString(),
            )
        }
    }

    actual fun setUserId(userId: String?) {
        Napier.d("Set user: $userId", tag = "CrashReporter")
        if (enabled) {
            SentryIosBridgeHolder.delegate?.setUserId(userId)
        }
    }

    actual fun addBreadcrumb(message: String, category: String) {
        Napier.d("Breadcrumb [$category]: $message", tag = "CrashReporter")
        if (enabled) {
            SentryIosBridgeHolder.delegate?.addBreadcrumb(message, category)
        }
    }

    actual fun setTag(key: String, value: String) {
        Napier.d("Tag $key=$value", tag = "CrashReporter")
        if (enabled) {
            SentryIosBridgeHolder.delegate?.setTag(key, value)
        }
    }
}
