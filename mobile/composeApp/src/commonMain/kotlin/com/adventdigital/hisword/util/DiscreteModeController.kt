package com.adventdigital.hisword.util

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscreteModeState(
    val enabled: Boolean = false,
    val showCalculator: Boolean = true,
    val pin: String = "1234",
    val isLocked: Boolean = false,
)

/**
 * Discrete / Stealth / Calculator Mode controller (AN.13 — AndBible Discrete Mode parity).
 */
object DiscreteModeStateHolder {
    private const val KEY_ENABLED = "discrete_mode_enabled"
    private const val KEY_SHOW_CALC = "discrete_show_calculator"
    private const val KEY_PIN = "discrete_calculator_pin"

    private val _state = MutableStateFlow(DiscreteModeState())
    val state: StateFlow<DiscreteModeState> = _state.asStateFlow()

    fun hydrate(settings: Settings) {
        val enabled = settings.getBoolean(KEY_ENABLED, false)
        val showCalc = settings.getBoolean(KEY_SHOW_CALC, true)
        val pin = settings.getString(KEY_PIN, "1234").ifBlank { "1234" }
        _state.value = DiscreteModeState(
            enabled = enabled,
            showCalculator = showCalc,
            pin = pin,
            isLocked = enabled && showCalc,
        )
    }

    fun update(settings: Settings, enabled: Boolean, showCalculator: Boolean, pin: String) {
        val cleanPin = pin.filter { it.isDigit() }.ifBlank { "1234" }
        settings.putBoolean(KEY_ENABLED, enabled)
        settings.putBoolean(KEY_SHOW_CALC, showCalculator)
        settings.putString(KEY_PIN, cleanPin)
        _state.value = _state.value.copy(
            enabled = enabled,
            showCalculator = showCalculator,
            pin = cleanPin,
            isLocked = if (!enabled) false else _state.value.isLocked,
        )
    }

    fun lockIfEnabled() {
        if (_state.value.enabled && _state.value.showCalculator) {
            _state.value = _state.value.copy(isLocked = true)
        }
    }

    fun tryUnlock(input: String): Boolean {
        if (CalculatorEvaluator.isPinMatch(input, _state.value.pin)) {
            _state.value = _state.value.copy(isLocked = false)
            return true
        }
        return false
    }
}

expect class PlatformDiscreteModeBridge {
    fun applyLauncherCamouflage(discreteEnabled: Boolean)
    fun ensureStealthNotificationChannel()
}
