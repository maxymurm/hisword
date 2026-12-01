package com.adventdigital.hisword

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.adventdigital.hisword.app.App
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.ui.theme.VolumeNavMode
import com.adventdigital.hisword.util.DeepLinkHandler
import com.adventdigital.hisword.util.HardwareNavBus
import com.adventdigital.hisword.util.HardwareNavDirection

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

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (HardwareNavBus.isReaderActive && event.action == KeyEvent.ACTION_DOWN) {
            val mode = ReaderPreferencesStore.prefs.value.volumeButtonNavigation
            if (mode != VolumeNavMode.NONE) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_VOLUME_UP -> {
                        HardwareNavBus.emit(HardwareNavDirection.PREVIOUS)
                        return true
                    }
                    KeyEvent.KEYCODE_VOLUME_DOWN -> {
                        HardwareNavBus.emit(HardwareNavDirection.NEXT)
                        return true
                    }
                }
            }
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    HardwareNavBus.emit(HardwareNavDirection.PREVIOUS)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    HardwareNavBus.emit(HardwareNavDirection.NEXT)
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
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
