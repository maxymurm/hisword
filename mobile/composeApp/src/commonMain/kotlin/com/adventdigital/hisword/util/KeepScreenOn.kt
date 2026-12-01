package com.adventdigital.hisword.util

import androidx.compose.runtime.Composable

/**
 * Keeps the device screen awake while reading Scripture (Classic PocketSword "Auto-Sleep Disable" parity).
 */
@Composable
expect fun KeepScreenOn(enabled: Boolean)
