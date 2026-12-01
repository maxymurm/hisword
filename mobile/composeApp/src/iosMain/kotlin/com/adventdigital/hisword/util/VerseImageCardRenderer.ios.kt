package com.adventdigital.hisword.util

import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

actual class VerseImageCardRenderer {

    actual fun renderAndShare(verseText: String, reference: String, theme: VerseCardTheme): Boolean {
        return try {
            val formatted = "\u201C$verseText\u201D\n— $reference (HisWord)"
            val controller = UIActivityViewController(
                activityItems = listOf(formatted),
                applicationActivities = null,
            )
            val root = UIApplication.sharedApplication.keyWindow?.rootViewController
            root?.presentViewController(controller, animated = true, completion = null)
            true
        } catch (_: Exception) {
            false
        }
    }
}
