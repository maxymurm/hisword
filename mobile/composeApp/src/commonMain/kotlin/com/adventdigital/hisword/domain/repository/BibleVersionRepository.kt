package com.adventdigital.hisword.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Repository that scans the SWORD module directory
 * and provides a list of installed Bible modules.
 */
interface BibleVersionRepository {
    fun getInstalledModules(): Flow<List<ModuleInfo>>
    suspend fun refreshModules()
    suspend fun getModule(key: String): ModuleInfo?
}
