package org.androidbible.di

import android.content.Context
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings
import org.androidbible.data.local.AndroidBibleDatabase
import org.androidbible.data.sword.SwordModuleInitializer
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

    single { SwordModuleInitializer(androidContext()) }
}
