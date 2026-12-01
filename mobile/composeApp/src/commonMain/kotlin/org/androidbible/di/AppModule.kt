package org.androidbible.di

import com.russhwolf.settings.Settings
import org.androidbible.data.local.AndroidBibleDatabase
import org.androidbible.data.remote.ApiService
import org.androidbible.data.remote.HisWordApiClient
import org.androidbible.data.remote.HttpClientFactory
import org.androidbible.data.repository.*
import org.androidbible.data.sword.SwordManager
import org.androidbible.data.sword.SwordModuleInitializer
import org.androidbible.data.sync.ReverbClient
import org.androidbible.data.sync.SyncConflictResolver
import org.androidbible.data.sync.SyncEngine
import org.androidbible.data.sync.SyncManager
import org.androidbible.domain.repository.*
import org.androidbible.domain.usecase.MarkerExportService
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

expect val platformModule: Module

val appModule = module {
    // Database
    single {
        AndroidBibleDatabase(get())
    }

    // HTTP Client
    single {
        val authRepo: AuthRepository = get()
        HttpClientFactory.create(
            baseUrl = ApiConfig.BASE_URL,
            tokenProvider = { authRepo.getToken() },
        )
    }

    // API Service & Resilient Client
    single { ApiService(get()) }
    single { HisWordApiClient(api = get()) }

    // Bible Engine Readers
    // SWORD engine: loads modules from platform-specific sword directory
    single {
        val initializer: SwordModuleInitializer = get()
        val basePath = initializer.getModulesBasePath()
        val manager = SwordManager(basePath)
        manager.loadModules()
        manager
    }

    single<BibleReader>(named("sword")) {
        SwordBibleReader(swordManager = get(), db = get())
    }

    // Reader factory (SWORD)
    single {
        BibleReaderFactory(
            swordReader = get(named("sword")),
        )
    }

    // Repositories
    single<AuthRepository> { AuthRepositoryImpl(get(), get(), get(), get()) }
    single<BibleRepository> { BibleRepositoryImpl(get(), get()) }
    single<BibleVersionRepository> { BibleVersionRepositoryImpl(get()) }
    single<MarkerRepository> { MarkerRepositoryImpl(get(), get()) }
    single<ProgressRepository> { ProgressRepositoryImpl(get(), get()) }
    single<ReadingPlanRepository> { ReadingPlanRepositoryImpl(get(), get()) }
    single<DevotionalRepository> { DevotionalRepositoryImpl(get()) }
    single<SongRepository> { SongRepositoryImpl(get(), get()) }
    single<UserPreferenceRepository> { UserPreferenceRepositoryImpl(get(), get()) }

    // Backup & Export Service
    single { MarkerExportService(get()) }

    // Real-time & Delta Sync Pipeline (Reverb + SyncEngine + SyncManager facade)
    single { ReverbClient(client = get(), wsUrl = ApiConfig.WS_URL) }
    single { SyncConflictResolver() }
    single { SyncEngine(db = get(), api = get(), reverb = get(), conflictResolver = get()) }
    single { SyncManager(get(), get(), get()) }
}

object ApiConfig {
    var BASE_URL: String = "http://10.0.2.2:8000/"
    var WS_URL: String = "ws://10.0.2.2:8080/"
    var GOOGLE_WEB_CLIENT_ID: String = ""
}

fun initKoin(appDeclaration: KoinApplication.() -> Unit = {}) {
    startKoin {
        appDeclaration()
        modules(appModule, platformModule)
    }
}
