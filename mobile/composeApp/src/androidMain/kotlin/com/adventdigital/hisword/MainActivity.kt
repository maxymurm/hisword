package com.adventdigital.hisword

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import androidx.window.layout.WindowMetricsCalculator
import com.adventdigital.hisword.app.App
import com.adventdigital.hisword.ui.layout.AdaptiveLayoutBridge
import com.adventdigital.hisword.ui.layout.FoldPosture
import com.adventdigital.hisword.ui.layout.HingeBoundsDp
import com.adventdigital.hisword.ui.layout.HingeOrientation
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.ui.theme.VolumeNavMode
import com.adventdigital.hisword.util.DeepLinkHandler
import com.adventdigital.hisword.util.DiscreteModeStateHolder
import com.adventdigital.hisword.util.HardwareNavBus
import com.adventdigital.hisword.util.HardwareNavDirection
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var latestLayoutInfo: WindowLayoutInfo? = null
    private var debugPostureOverride: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        applyDiscreteSecurityFlag()
        captureDebugPosture(intent)
        handleDeepLink(intent)
        observeWindowLayout()
        pushWindowLayoutMetrics()
        setContent {
            App()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        pushWindowLayoutMetrics()
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        pushWindowLayoutMetrics()
    }

    private fun observeWindowLayout() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(this@MainActivity)
                    .windowLayoutInfo(this@MainActivity)
                    .collect { info ->
                        latestLayoutInfo = info
                        pushWindowLayoutMetrics()
                    }
            }
        }
    }

    private fun captureDebugPosture(intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val extra = intent?.getStringExtra(EXTRA_DEBUG_POSTURE)?.lowercase()?.trim()
        if (extra != null) {
            debugPostureOverride = if (extra == "clear" || extra == "none") null else extra
            pushWindowLayoutMetrics()
        }
    }

    private fun pushWindowLayoutMetrics() {
        val metrics = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(this)
        val density = resources.displayMetrics.density.coerceAtLeast(1f)
        val widthDp = metrics.bounds.width() / density
        val heightDp = metrics.bounds.height() / density

        val debugMode = if (BuildConfig.DEBUG) debugPostureOverride else null
        if (debugMode != null) {
            when (debugMode) {
                "book" -> {
                    val hingeCenter = widthDp / 2f
                    AdaptiveLayoutBridge.updateFromAndroid(
                        widthDp = widthDp,
                        heightDp = heightDp,
                        foldPosture = FoldPosture.BOOK,
                        hinge = HingeBoundsDp(
                            leftDp = hingeCenter - 12f,
                            topDp = 0f,
                            rightDp = hingeCenter + 12f,
                            bottomDp = heightDp,
                            orientation = HingeOrientation.VERTICAL,
                            isSeparating = true,
                            isOccluding = true,
                        ),
                    )
                    return
                }
                "tabletop" -> {
                    val hingeCenter = heightDp / 2f
                    AdaptiveLayoutBridge.updateFromAndroid(
                        widthDp = widthDp,
                        heightDp = heightDp,
                        foldPosture = FoldPosture.TABLETOP,
                        hinge = HingeBoundsDp(
                            leftDp = 0f,
                            topDp = hingeCenter - 12f,
                            rightDp = widthDp,
                            bottomDp = hingeCenter + 12f,
                            orientation = HingeOrientation.HORIZONTAL,
                            isSeparating = true,
                            isOccluding = true,
                        ),
                    )
                    return
                }
                "flat" -> {
                    AdaptiveLayoutBridge.updateFromAndroid(
                        widthDp = widthDp,
                        heightDp = heightDp,
                        foldPosture = FoldPosture.FLAT,
                        hinge = null,
                    )
                    return
                }
            }
        }

        val foldingFeature = latestLayoutInfo?.displayFeatures
            ?.filterIsInstance<FoldingFeature>()
            ?.firstOrNull()

        if (foldingFeature == null) {
            AdaptiveLayoutBridge.updateFromAndroid(
                widthDp = widthDp,
                heightDp = heightDp,
                foldPosture = FoldPosture.FLAT,
                hinge = null,
            )
            return
        }

        val bounds = foldingFeature.bounds
        val orientation = when (foldingFeature.orientation) {
            FoldingFeature.Orientation.VERTICAL -> HingeOrientation.VERTICAL
            FoldingFeature.Orientation.HORIZONTAL -> HingeOrientation.HORIZONTAL
            else -> HingeOrientation.NONE
        }
        val posture = when {
            foldingFeature.state == FoldingFeature.State.HALF_OPENED &&
                orientation == HingeOrientation.VERTICAL -> FoldPosture.BOOK
            foldingFeature.state == FoldingFeature.State.HALF_OPENED &&
                orientation == HingeOrientation.HORIZONTAL -> FoldPosture.TABLETOP
            else -> FoldPosture.FLAT
        }
        val hinge = HingeBoundsDp(
            leftDp = bounds.left / density,
            topDp = bounds.top / density,
            rightDp = bounds.right / density,
            bottomDp = bounds.bottom / density,
            orientation = orientation,
            isSeparating = foldingFeature.isSeparating,
            isOccluding = foldingFeature.occlusionType == FoldingFeature.OcclusionType.FULL,
        )
        AdaptiveLayoutBridge.updateFromAndroid(
            widthDp = widthDp,
            heightDp = heightDp,
            foldPosture = posture,
            hinge = hinge,
        )
    }

    companion object {
        /**
         * Debug stand-in for testing Android Foldable Book & Tabletop postures on any emulator:
         * `adb shell am start -n com.adventdigital.hisword/.MainActivity --es hisword_debug_posture book|tabletop|flat|clear`
         */
        const val EXTRA_DEBUG_POSTURE = "hisword_debug_posture"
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
        captureDebugPosture(intent)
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
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_PAGE_UP -> {
                    HardwareNavBus.emit(HardwareNavDirection.PREVIOUS)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_PAGE_DOWN -> {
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
