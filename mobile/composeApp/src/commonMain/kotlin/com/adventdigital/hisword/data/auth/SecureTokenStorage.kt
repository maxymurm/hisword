package com.adventdigital.hisword.data.auth

/**
 * Platform-backed encrypted token storage:
 * - Android: AndroidKeyStore AES-256-GCM encrypted SharedPreferences
 * - iOS: Keychain Services (kSecClassGenericPassword)
 */
expect class SecureTokenStorage : TokenStorage {
    override fun getAccessToken(): String?
    override fun setAccessToken(token: String)
    override fun clearAccessToken()
    override fun getRefreshToken(): String?
    override fun setRefreshToken(token: String)
    override fun clearRefreshToken()
    override fun clearAll()
}
