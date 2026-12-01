package com.adventdigital.hisword

import android.app.Application
import com.adventdigital.hisword.BuildConfig
import com.adventdigital.hisword.data.billing.AndroidActivityTracker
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
import com.adventdigital.hisword.ui.widget.VotdWidgetManager
import com.adventdigital.hisword.util.CrashReporter
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.logger.Level

class AndroidBibleApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Napier.base(DebugAntilog())
        registerActivityLifecycleCallbacks(AndroidActivityTracker)

        ApiConfig.BASE_URL = BuildConfig.HISWORD_BASE_URL
        ApiConfig.WS_URL = BuildConfig.HISWORD_WS_URL
        ApiConfig.GOOGLE_WEB_CLIENT_ID = BuildConfig.HISWORD_GOOGLE_WEB_CLIENT_ID
        ApiConfig.FIREBASE_PROJECT_ID = BuildConfig.HISWORD_FIREBASE_PROJECT_ID.ifBlank {
            readGoogleServicesString("project_id") ?: "hisword-144"
        }
        ApiConfig.FIREBASE_API_KEY = BuildConfig.HISWORD_FIREBASE_API_KEY.ifBlank {
            readGoogleServicesString("google_api_key") ?: ""
        }
        ApiConfig.FUNCTIONS_BASE_URL = BuildConfig.HISWORD_FUNCTIONS_BASE_URL
        ApiConfig.SENTRY_DSN = BuildConfig.HISWORD_SENTRY_DSN

        initKoin {
            androidLogger(Level.DEBUG)
            androidContext(this@AndroidBibleApplication)
        }

        val crashReporter: CrashReporter = get()
        crashReporter.initialize(ApiConfig.SENTRY_DSN)

        val crashDiagnostics: com.adventdigital.hisword.util.CrashDiagnosticsManager = get()
        crashDiagnostics.installHandler()

        val settings: com.russhwolf.settings.Settings = get()
        com.adventdigital.hisword.data.andbible.AndBibleStore.hydrate(settings)
        com.adventdigital.hisword.util.DiscreteModeStateHolder.hydrate(settings)

        val initializer: SwordModuleInitializer = get()
        val swordManager: SwordManager = get()
        val syncScheduler: BackgroundSyncScheduler = get()
        val syncManager: com.adventdigital.hisword.data.sync.SyncManager = get()
        val authRepo: com.adventdigital.hisword.domain.repository.AuthRepository = get()
        val votdWidgetManager: VotdWidgetManager = get()

        appScope.launch {
            if (initializer.initializeModules()) {
                swordManager.loadModules()
            }
            if (!authRepo.getToken().isNullOrBlank()) {
                syncManager.start()
            }
        }

        syncScheduler.schedulePeriodicSync()
        votdWidgetManager.scheduleDailyRefresh()
    }

    private fun readGoogleServicesString(resName: String): String? {
        return try {
            val id = resources.getIdentifier(resName, "string", packageName)
            if (id != 0) getString(id) else null
        } catch (_: Exception) {
            null
        }
    }
}
