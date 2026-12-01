package com.adventdigital.hisword.util

/**
 * Multiplatform crash reporting abstraction backed by Sentry Android SDK
 * (`io.sentry:sentry-android`) on Android and Sentry Cocoa bridge on iOS.
 * Safely acts as a Napier-only no-op until a non-blank DSN is provided.
 */
expect class CrashReporter {

    /**
     * Initialize the crash reporter with the Sentry DSN.
     * No-op when [dsn] is blank.
     */
    fun initialize(dsn: String)

    /**
     * Whether crash reporting has been initialized with a valid DSN.
     */
    fun isEnabled(): Boolean

    /**
     * Report a non-fatal exception.
     */
    fun reportException(throwable: Throwable)

    /**
     * Set a user identifier for crash reports.
     */
    fun setUserId(userId: String?)

    /**
     * Add a breadcrumb for debugging context.
     */
    fun addBreadcrumb(message: String, category: String = "app")

    /**
     * Record a custom key-value pair for crash context.
     */
    fun setTag(key: String, value: String)
}
