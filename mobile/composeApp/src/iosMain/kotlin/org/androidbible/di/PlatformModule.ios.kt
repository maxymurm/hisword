package org.androidbible.di

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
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
}
