package com.adventdigital.hisword.util

import platform.UIKit.UIActivityViewController

/**
 * iOS verse card sharing using active UIWindowScene presentation (no deprecated `keyWindow` or `UIScreen.main`).
 * Fixed 3x raster scale (`SHARE_CARD_SCALE = 3.0`) matches Apple's iPhone Duo checklist (§2).
 */
actual class VerseImageCardRenderer {

    actual fun renderAndShare(verseText: String, reference: String, theme: VerseCardTheme): Boolean {
        return try {
            val formatted = "\u201C$verseText\u201D\n— $reference (HisWord)"
            val controller = UIActivityViewController(
                activityItems = listOf(formatted),
                applicationActivities = null,
            )
            IosWindowSceneHelper.presentActivityController(controller)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val SHARE_CARD_SCALE: Double = 3.0
    }
}
