package org.androidbible.di

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import org.androidbible.data.auth.AppleSignInManager
import org.androidbible.data.auth.GoogleSignInManager
import org.androidbible.data.auth.SecureTokenStorage
import org.androidbible.data.auth.TokenStorage
import org.androidbible.data.local.AndroidBibleDatabase
import org.androidbible.data.sword.SwordModuleInitializer
import org.androidbible.data.sync.BackgroundSyncScheduler
import org.androidbible.util.BibleTtsPlayer
import org.androidbible.util.PlatformShareManager
import org.androidbible.util.VerseImageCardRenderer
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
}
