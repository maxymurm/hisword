package com.adventdigital.hisword.di

import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.auth.FirebaseAuthClient
import com.adventdigital.hisword.data.billing.SubscriptionManager
import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.remote.ApiService
import com.adventdigital.hisword.data.remote.HisWordApiClient
import com.adventdigital.hisword.data.remote.HttpClientFactory
import com.adventdigital.hisword.data.repository.*
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import com.adventdigital.hisword.data.sync.FirestoreSyncClient
import com.adventdigital.hisword.data.sync.ReverbClient
import com.adventdigital.hisword.data.sync.SyncConflictResolver
import com.adventdigital.hisword.data.sync.SyncEngine
import com.adventdigital.hisword.data.sync.SyncManager
import com.adventdigital.hisword.domain.repository.*
import com.adventdigital.hisword.domain.usecase.MarkerExportService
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
        val tokenStorage: com.adventdigital.hisword.data.auth.TokenStorage = get()
        val settings: Settings = get()
        HttpClientFactory.create(
            baseUrl = ApiConfig.BASE_URL,
            tokenProvider = { tokenStorage.getAccessToken() ?: settings.getStringOrNull("auth_token") },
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
    single { com.adventdigital.hisword.data.auth.AuthManager(apiClient = get(), tokenStorage = get()) }
    single<BibleRepository> { BibleRepositoryImpl(get(), get()) }
    single<BibleVersionRepository> { BibleVersionRepositoryImpl(get()) }
    single<MarkerRepository> { MarkerRepositoryImpl(get(), get()) }
    single<ProgressRepository> { ProgressRepositoryImpl(get(), get()) }
    single<ReadingPlanRepository> { ReadingPlanRepositoryImpl(get(), get()) }
    single<DevotionalRepository> { DevotionalRepositoryImpl(get()) }
    single<SongRepository> { SongRepositoryImpl(get(), get()) }
    single<UserPreferenceRepository> { UserPreferenceRepositoryImpl(get(), get()) }
    single { HistoryRepository(get()) }
    single { BookmarkFolderRepository(get()) }
    single { com.adventdigital.hisword.data.cache.CacheManager(get(), get()) }

    // Backup & Export Service + Ezra & Bishop Study Stores (EZ.9 / BS.2 / BS.5)
    single { com.adventdigital.hisword.data.ezra.EzraStore(settings = get()) }
    single { com.adventdigital.hisword.domain.usecase.EzraExportService(ezraStore = get()) }
    single { com.adventdigital.hisword.data.bishop.NtvmrClient(httpClient = get()) }
    single { com.adventdigital.hisword.data.bishop.BibleSyncStore(settings = get()) }
    single { MarkerExportService(markerRepo = get(), progressRepo = get(), historyRepo = get(), folderRepo = get()) }
    single { com.adventdigital.hisword.data.sync.WebDavSyncClient(httpClient = get(), settings = get()) }
    single { com.adventdigital.hisword.data.andbible.AiStudyService(httpClient = get(), settings = get()) }

    // Firebase Auth + Paid Cloud Sync Subscription Gate + Cloud Firestore Sync
    single {
        FirebaseAuthClient(
            httpClient = get(),
            tokenStorage = get(),
            apiKeyProvider = { ApiConfig.FIREBASE_API_KEY },
        )
    }
    single {
        SubscriptionManager(
            settings = get(),
            billingBridge = get(),
            httpClient = get(),
            firebaseAuth = get(),
            functionsBaseUrlProvider = { ApiConfig.FUNCTIONS_BASE_URL },
        )
    }
    single {
        val firebaseAuth: FirebaseAuthClient = get()
        FirestoreSyncClient(
            httpClient = get(),
            subscriptionManager = get(),
            projectIdProvider = { ApiConfig.FIREBASE_PROJECT_ID },
            idTokenProvider = { firebaseAuth.currentIdToken() },
        )
    }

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
    var FIREBASE_PROJECT_ID: String = "hisword-144"
    var FIREBASE_API_KEY: String = ""
    var FUNCTIONS_BASE_URL: String = "https://us-central1-hisword-144.cloudfunctions.net/"
    var SENTRY_DSN: String = ""
}

fun initKoin(appDeclaration: KoinApplication.() -> Unit = {}) {
    startKoin {
        appDeclaration()
        modules(appModule, platformModule)
    }
}
