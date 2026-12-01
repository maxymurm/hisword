package com.adventdigital.hisword.util

actual class PlatformDiscreteModeBridge {
    actual fun applyLauncherCamouflage(discreteEnabled: Boolean) {
        // iOS alternate app icons require Info.plist CFBundleAlternateIcons configured in Xcode
    }

    actual fun ensureStealthNotificationChannel() {
        // iOS uses UNUserNotificationCenter privacy previews
    }
}
