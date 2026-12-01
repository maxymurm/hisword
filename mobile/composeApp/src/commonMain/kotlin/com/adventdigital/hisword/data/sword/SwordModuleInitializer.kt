package com.adventdigital.hisword.data.sword

expect class SwordModuleInitializer {
    fun getModulesBasePath(): String
    suspend fun initializeModules(): Boolean
    fun isInitialized(): Boolean
    suspend fun installFromZip(zipBytes: ByteArray): Boolean
    suspend fun uninstallModule(moduleKey: String, relativeDataPath: String? = null): Boolean
}
