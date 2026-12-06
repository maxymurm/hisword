package com.adventdigital.hisword.data.sword.io

import com.adventdigital.hisword.data.sword.SwordModuleConfig

/**
 * Applies SWORD Sapphire II decryption using the module's configured `CipherKey`.
 */
object CipherUtils {

    fun applyCipher(data: ByteArray, config: SwordModuleConfig): ByteArray {
        val cipherKey = config.rawEntries["cipherkey"] ?: return data
        if (cipherKey.isEmpty() || data.isEmpty()) return data
        return SapphireCipher.decryptBytes(data, cipherKey)
    }

    fun encrypt(data: ByteArray, config: SwordModuleConfig): ByteArray {
        val cipherKey = config.rawEntries["cipherkey"] ?: return data
        if (cipherKey.isEmpty() || data.isEmpty()) return data
        return SapphireCipher.encryptBytes(data, cipherKey)
    }

    fun requiresCipherKey(config: SwordModuleConfig): Boolean =
        config.rawEntries.containsKey("cipherkey")

    fun isLocked(config: SwordModuleConfig): Boolean =
        config.rawEntries.containsKey("cipherkey") &&
            config.rawEntries["cipherkey"].isNullOrEmpty()
}
