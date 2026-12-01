package com.adventdigital.hisword

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.adventdigital.hisword.app.App
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.ui.theme.VolumeNavMode
import com.adventdigital.hisword.util.DeepLinkHandler
import com.adventdigital.hisword.util.DiscreteModeStateHolder
import com.adventdigital.hisword.util.HardwareNavBus
import com.adventdigital.hisword.util.HardwareNavDirection

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyDiscreteSecurityFlag()
        handleDeepLink(intent)
        setContent {
            App()
        }
    }

    override fun onResume() {
        super.onResume()
        applyDiscreteSecurityFlag()
    }

    override fun onPause() {
        super.onPause()
        DiscreteModeStateHolder.lockIfEnabled()
    }

    private fun applyDiscreteSecurityFlag() {
        if (DiscreteModeStateHolder.state.value.enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (HardwareNavBus.isReaderActive && event.action == KeyEvent.ACTION_DOWN) {
            val mode = ReaderPreferencesStore.prefs.value.volumeButtonNavigation
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val audioBusy = (audioManager?.isMusicActive == true) || HardwareNavBus.isTtsPlaying

            if (mode != VolumeNavMode.NONE && !audioBusy) {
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

            if (event.isCtrlPressed) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_F -> {
                        HardwareNavBus.emit(HardwareNavDirection.OPEN_SEARCH)
                        return true
                    }
                    KeyEvent.KEYCODE_B -> {
                        HardwareNavBus.emit(HardwareNavDirection.OPEN_GOTO)
                        return true
                    }
                    KeyEvent.KEYCODE_W -> {
                        HardwareNavBus.emit(HardwareNavDirection.OPEN_WORKSPACES)
                        return true
                    }
                }
            }

            when (event.keyCode) {
                KeyEvent.KEYCODE_SEARCH -> {
                    HardwareNavBus.emit(HardwareNavDirection.OPEN_SEARCH)
                    return true
                }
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
            lower.startsWith("andbible://") ||
            lower.startsWith("strong:") ||
            lower.startsWith("gdef:") ||
            lower.startsWith("hdef:") ||
            lower.startsWith("robinson:") ||
            lower.startsWith("https://") ||
            lower.startsWith("http://")
        ) {
            DeepLinkHandler.emit(uri)
        }
    }
}
