package com.adventdigital.hisword

import android.app.Application
import com.adventdigital.hisword.BuildConfig
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import com.adventdigital.hisword.data.sync.BackgroundSyncScheduler
import com.adventdigital.hisword.di.ApiConfig
import com.adventdigital.hisword.di.initKoin
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

class AndroidBibleApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Napier.base(DebugAntilog())

        ApiConfig.BASE_URL = BuildConfig.HISWORD_BASE_URL
        ApiConfig.WS_URL = BuildConfig.HISWORD_WS_URL
        ApiConfig.GOOGLE_WEB_CLIENT_ID = BuildConfig.HISWORD_GOOGLE_WEB_CLIENT_ID

        initKoin {
            androidLogger(Level.DEBUG)
            androidContext(this@AndroidBibleApplication)
        }

        val initializer: SwordModuleInitializer = get()
        val swordManager: SwordManager = get()
        val syncScheduler: BackgroundSyncScheduler = get()

        appScope.launch {
            if (initializer.initializeModules()) {
                swordManager.loadModules()
            }
        }

        syncScheduler.schedulePeriodicSync()
    }
}
