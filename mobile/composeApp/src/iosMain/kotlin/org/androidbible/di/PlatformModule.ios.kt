package org.androidbible.di

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import org.androidbible.data.auth.AppleSignInManager
import org.androidbible.data.auth.GoogleSignInManager
import org.androidbible.data.local.AndroidBibleDatabase
import org.androidbible.data.sword.SwordModuleInitializer
import org.androidbible.data.sync.BackgroundSyncScheduler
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

    single { SwordModuleInitializer() }
    single { BackgroundSyncScheduler() }
    single { GoogleSignInManager() }
    single { AppleSignInManager() }
}
