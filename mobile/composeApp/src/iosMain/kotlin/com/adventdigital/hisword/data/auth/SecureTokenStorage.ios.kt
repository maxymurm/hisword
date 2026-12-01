package com.adventdigital.hisword.data.auth

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

/**
 * iOS encrypted TokenStorage backed by Keychain Services.
 */
@OptIn(ExperimentalForeignApi::class)
actual class SecureTokenStorage : TokenStorage {

    actual override fun getAccessToken(): String? = readKeychain(KEY_ACCESS)

    actual override fun setAccessToken(token: String) = writeKeychain(KEY_ACCESS, token)

    actual override fun clearAccessToken() = deleteKeychain(KEY_ACCESS)

    actual override fun getRefreshToken(): String? = readKeychain(KEY_REFRESH)

    actual override fun setRefreshToken(token: String) = writeKeychain(KEY_REFRESH, token)

    actual override fun clearRefreshToken() = deleteKeychain(KEY_REFRESH)

    actual override fun clearAll() {
        deleteKeychain(KEY_ACCESS)
        deleteKeychain(KEY_REFRESH)
    }

    private fun writeKeychain(account: String, value: String) {
        deleteKeychain(account)
        val nsString = value as NSString
        val data = nsString.dataUsingEncoding(NSUTF8StringEncoding) ?: return

        val query = CFDictionaryCreateMutable(
            null,
            4,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        )
        CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(query, kSecAttrService, CFBridgingRetain(SERVICE_NAME))
        CFDictionaryAddValue(query, kSecAttrAccount, CFBridgingRetain(account))
        CFDictionaryAddValue(query, kSecValueData, CFBridgingRetain(data))
        SecItemAdd(query, null)
    }

    private fun readKeychain(account: String): String? = memScoped {
        val query = CFDictionaryCreateMutable(
            null,
            5,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        )
        CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(query, kSecAttrService, CFBridgingRetain(SERVICE_NAME))
        CFDictionaryAddValue(query, kSecAttrAccount, CFBridgingRetain(account))
        CFDictionaryAddValue(query, kSecReturnData, kCFBooleanTrue)
        CFDictionaryAddValue(query, kSecMatchLimit, kSecMatchLimitOne)

        val result = alloc<CFTypeRefVar>()
        val status = SecItemCopyMatching(query, result.ptr)
        if (status != errSecSuccess) return null

        val nsData = CFBridgingRelease(result.value) as? NSData ?: return null
        NSString.create(data = nsData, encoding = NSUTF8StringEncoding) as? String
    }

    private fun deleteKeychain(account: String) {
        val query = CFDictionaryCreateMutable(
            null,
            3,
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        )
        CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(query, kSecAttrService, CFBridgingRetain(SERVICE_NAME))
        CFDictionaryAddValue(query, kSecAttrAccount, CFBridgingRetain(account))
        SecItemDelete(query)
    }

    companion object {
        private const val SERVICE_NAME = "com.adventdigital.hisword.auth"
        private const val KEY_ACCESS = "access_token"
        private const val KEY_REFRESH = "refresh_token"
    }
}
