package com.adventdigital.hisword

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.adventdigital.hisword.app.App
import com.adventdigital.hisword.util.DeepLinkHandler

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleDeepLink(intent)
        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val uri = intent?.data?.toString() ?: return
        val lower = uri.lowercase()
        if (lower.startsWith("bible://") ||
            lower.startsWith("sword://") ||
            lower.startsWith("hisword://") ||
            lower.startsWith("https://") ||
            lower.startsWith("http://")
        ) {
            DeepLinkHandler.emit(uri)
        }
    }
}
