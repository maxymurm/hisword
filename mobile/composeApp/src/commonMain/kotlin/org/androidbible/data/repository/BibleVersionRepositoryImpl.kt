package org.androidbible.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.androidbible.data.sword.SwordManager
import org.androidbible.data.sword.SwordModuleConfig
import org.androidbible.domain.repository.BibleVersionRepository
import org.androidbible.domain.repository.ModuleInfo

/**
 * Scans the SWORD module directory for installed Bible text modules.
 */
class BibleVersionRepositoryImpl(
    private val swordManager: SwordManager,
) : BibleVersionRepository {

    private val _modules = MutableStateFlow<List<ModuleInfo>>(emptyList())

    override fun getInstalledModules(): Flow<List<ModuleInfo>> = _modules.asStateFlow()

    override suspend fun refreshModules() {
        val all = mutableListOf<ModuleInfo>()

        swordManager.loadModules()
        for ((key, config) in swordManager.getModules()) {
            if (config.modDrv != SwordModuleConfig.ModDrv.Z_TEXT) continue
            all.add(
                ModuleInfo(
                    key = key,
                    name = config.description.ifBlank { config.moduleName },
                    description = config.rawEntries["about"] ?: "",
                    language = config.language,
                    engine = "sword",
                    hasOT = true,
                    hasNT = true,
                )
            )
        }

        _modules.value = all.sortedBy { it.name }
    }

    override suspend fun getModule(key: String): ModuleInfo? {
        return _modules.value.find { it.key.equals(key, ignoreCase = true) }
    }
}
