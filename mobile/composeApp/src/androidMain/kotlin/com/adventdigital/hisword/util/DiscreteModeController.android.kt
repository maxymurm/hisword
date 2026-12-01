package com.adventdigital.hisword.util

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

actual class PlatformDiscreteModeBridge(private val context: Context) {

    actual fun applyLauncherCamouflage(discreteEnabled: Boolean) {
        val pm = context.packageManager
        val mainComp = ComponentName(context, "com.adventdigital.hisword.MainActivityLauncher")
        val calcComp = ComponentName(context, "com.adventdigital.hisword.CalculatorLauncher")

        runCatching {
            pm.setComponentEnabledSetting(
                calcComp,
                if (discreteEnabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
            pm.setComponentEnabledSetting(
                mainComp,
                if (discreteEnabled) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        if (discreteEnabled) {
            ensureStealthNotificationChannel()
        }
    }

    actual fun ensureStealthNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                STEALTH_CHANNEL_ID,
                "Calculator",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                lockscreenVisibility = Notification.VISIBILITY_SECRET
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val STEALTH_CHANNEL_ID = "hisword_calc_stealth"
    }
}
