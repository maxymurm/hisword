package com.adventdigital.hisword.util

import platform.UIKit.UIActivityViewController
import platform.UIKit.UIPasteboard

/**
 * iOS native share sheet (UIActivityViewController) and clipboard (UIPasteboard).
 * Uses [IosWindowSceneHelper] for iPad / Split View / iPhone Duo multi-window safety.
 */
actual class PlatformShareManager {

    actual fun shareText(text: String, title: String) {
        val activityVC = UIActivityViewController(
            activityItems = listOf(text),
            applicationActivities = null,
        )
        IosWindowSceneHelper.presentActivityController(activityVC)
    }

    actual fun copyToClipboard(text: String) {
        UIPasteboard.generalPasteboard.string = text
    }
}
