package org.androidbible

import android.app.Application
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.androidbible.data.sword.SwordManager
import org.androidbible.data.sword.SwordModuleInitializer
import org.androidbible.data.sync.BackgroundSyncScheduler
import org.androidbible.di.initKoin
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

class AndroidBibleApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Napier.base(DebugAntilog())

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
