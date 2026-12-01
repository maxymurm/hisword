package com.adventdigital.hisword.ui.widget

import com.adventdigital.hisword.data.remote.VerseOfTheDay
import platform.Foundation.NSUserDefaults

private const val APP_GROUP_SUITE = "group.com.adventdigital.hisword"

/**
 * Optional Swift callback registered from `iOSApp.swift` to trigger
 * `WidgetCenter.shared.reloadAllTimelines()` after Kotlin writes new VOTD data.
 */
object VotdWidgetBridgeHolder {
    var onReloadTimelines: (() -> Unit)? = null
}

/**
 * iOS implementation of [VotdWidgetManager].
 * Persists the latest Verse of the Day into the shared App Group `NSUserDefaults`
 * (`group.com.adventdigital.hisword`) consumed by `iosApp/VotdWidget/VotdWidget.swift`.
 */
actual class VotdWidgetManager {

    actual fun updateWidget(votd: VerseOfTheDay) {
        val defaults = NSUserDefaults(suiteName = APP_GROUP_SUITE)
            ?: NSUserDefaults.standardUserDefaults
        defaults.setObject(votd.text, forKey = "votd_text")
        defaults.setObject(votd.reference, forKey = "votd_reference")
        defaults.setInteger(votd.ari.toLong(), forKey = "votd_ari")
        defaults.setObject(votd.versionName, forKey = "votd_version")
        defaults.synchronize()
        VotdWidgetBridgeHolder.onReloadTimelines?.invoke()
    }

    actual fun isWidgetSupported(): Boolean = true
}
