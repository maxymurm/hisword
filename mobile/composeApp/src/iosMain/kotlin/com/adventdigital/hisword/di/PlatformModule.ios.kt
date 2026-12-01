package com.adventdigital.hisword.di

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.auth.AppleSignInManager
import com.adventdigital.hisword.data.auth.GoogleSignInManager
import com.adventdigital.hisword.data.auth.SecureTokenStorage
import com.adventdigital.hisword.data.auth.TokenStorage
import com.adventdigital.hisword.data.billing.BillingPlatformBridge
import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import com.adventdigital.hisword.data.sync.BackgroundSyncScheduler
import com.adventdigital.hisword.ui.widget.VotdWidgetManager
import com.adventdigital.hisword.util.BibleTtsPlayer
import com.adventdigital.hisword.util.CrashReporter
import com.adventdigital.hisword.util.NetworkMonitor
import com.adventdigital.hisword.util.PlatformShareManager
import com.adventdigital.hisword.util.VerseImageCardRenderer
import org.koin.dsl.module
import platform.Foundation.NSUserDefaults

actual val platformModule = module {
    single<SqlDriver> {
        NativeSqliteDriver(
            schema = AndroidBibleDatabase.Schema,
            name = "hisword.db",
        )
    }

    single<Settings> {
        NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults)
    }

    single<TokenStorage> { SecureTokenStorage() }
    single { SwordModuleInitializer() }
    single { BackgroundSyncScheduler() }
    single { GoogleSignInManager() }
    single { AppleSignInManager() }
    single { PlatformShareManager() }
    single { BibleTtsPlayer() }
    single { VerseImageCardRenderer() }
    single { BillingPlatformBridge() }
    single { NetworkMonitor() }
    single { VotdWidgetManager() }
    single { CrashReporter() }
    single { com.adventdigital.hisword.util.CrashDiagnosticsManager() }
    single { com.adventdigital.hisword.util.PlatformDiscreteModeBridge() }
    single { com.adventdigital.hisword.util.DailyReminderScheduler() }
}
