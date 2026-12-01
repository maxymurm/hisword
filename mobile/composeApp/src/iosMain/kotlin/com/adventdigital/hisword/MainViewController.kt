package com.adventdigital.hisword

import androidx.compose.ui.window.ComposeUIViewController
import com.adventdigital.hisword.app.App
import com.adventdigital.hisword.util.DeepLinkHandler

fun MainViewController() = ComposeUIViewController { App() }

/**
 * Forward incoming iOS custom scheme or Universal Link URLs into [DeepLinkHandler].
 */
fun handleDeepLink(url: String) {
    val lower = url.lowercase()
    if (lower.startsWith("bible://") ||
        lower.startsWith("sword://") ||
        lower.startsWith("hisword://") ||
        lower.startsWith("https://") ||
        lower.startsWith("http://")
    ) {
        DeepLinkHandler.emit(url)
    }
}
