package com.adventdigital.hisword.di

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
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
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

actual val platformModule = module {
    single<SqlDriver> {
        AndroidSqliteDriver(
            schema = AndroidBibleDatabase.Schema,
            context = androidContext(),
            name = "hisword.db",
        )
    }

    single<Settings> {
        val prefs = androidContext().getSharedPreferences("hisword_prefs", Context.MODE_PRIVATE)
        SharedPreferencesSettings(prefs)
    }

    single<TokenStorage> { SecureTokenStorage(androidContext()) }
    single { SwordModuleInitializer(androidContext()) }
    single { BackgroundSyncScheduler(androidContext()) }
    single { GoogleSignInManager(androidContext()) }
    single { AppleSignInManager() }
    single { PlatformShareManager(androidContext()) }
    single { BibleTtsPlayer(androidContext()) }
    single { VerseImageCardRenderer(androidContext()) }
    single { BillingPlatformBridge(androidContext()) }
    single { NetworkMonitor(androidContext()) }
    single { VotdWidgetManager(androidContext()) }
    single { CrashReporter(androidContext()) }
    single { com.adventdigital.hisword.util.CrashDiagnosticsManager(androidContext()) }
    single { com.adventdigital.hisword.util.PlatformDiscreteModeBridge(androidContext()) }
    single { com.adventdigital.hisword.util.DailyReminderScheduler(androidContext()) }
}
