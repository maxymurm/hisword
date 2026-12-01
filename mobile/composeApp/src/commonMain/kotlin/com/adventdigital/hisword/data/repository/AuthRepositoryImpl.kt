package com.adventdigital.hisword.data.repository

import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import com.adventdigital.hisword.data.auth.TokenStorage
import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.remote.ApiService
import com.adventdigital.hisword.domain.model.*
import com.adventdigital.hisword.domain.repository.AuthRepository

class AuthRepositoryImpl(
    private val api: ApiService,
    private val db: AndroidBibleDatabase,
    private val settings: Settings,
    private val tokenStorage: TokenStorage? = null,
) : AuthRepository {

    private val _currentUser = MutableStateFlow<User?>(null)
    private val _isLoggedIn = MutableStateFlow(readStoredToken() != null)

    override suspend fun login(request: LoginRequest): AuthToken {
        val response = api.login(request)
        saveToken(response.token)
        _currentUser.value = response.user
        _isLoggedIn.value = true
        return AuthToken(token = response.token, user = response.user)
    }

    override suspend fun register(request: RegisterRequest): AuthToken {
        val response = api.register(request)
        saveToken(response.token)
        _currentUser.value = response.user
        _isLoggedIn.value = true
        return AuthToken(token = response.token, user = response.user)
    }

    override suspend fun socialAuth(request: SocialAuthRequest): AuthToken {
        val response = api.socialAuth(request)
        saveToken(response.token)
        _currentUser.value = response.user
        _isLoggedIn.value = true
        return AuthToken(token = response.token, user = response.user)
    }

    override suspend fun forgotPassword(email: String) {
        api.forgotPassword(ForgotPasswordRequest(email))
    }

    override suspend fun changePassword(request: ChangePasswordRequest) {
        api.changePassword(request)
    }

    override suspend fun updateProfile(request: UpdateProfileRequest): User {
        val user = api.updateProfile(request)
        _currentUser.value = user
        return user
    }

    override suspend fun deleteAccount() {
        api.deleteAccount()
        clearToken()
        _currentUser.value = null
        _isLoggedIn.value = false
    }

    override suspend fun logout() {
        try {
            api.logout()
        } catch (_: Exception) {
            // Best effort
        }
        clearToken()
        _currentUser.value = null
        _isLoggedIn.value = false
    }

    override suspend fun getProfile(): User {
        val user = api.getProfile()
        _currentUser.value = user
        return user
    }

    override fun isLoggedIn(): Flow<Boolean> = _isLoggedIn

    override fun getCurrentUser(): Flow<User?> = _currentUser

    override fun getToken(): String? = readStoredToken()

    private fun readStoredToken(): String? {
        tokenStorage?.getAccessToken()?.let { return it }
        // One-time migration from legacy unencrypted Settings key if present
        val legacy = settings.getStringOrNull(KEY_TOKEN)
        if (legacy != null && tokenStorage != null) {
            tokenStorage.setAccessToken(legacy)
            settings.remove(KEY_TOKEN)
        }
        return legacy
    }

    private fun saveToken(token: String) {
        if (tokenStorage != null) {
            tokenStorage.setAccessToken(token)
            settings.remove(KEY_TOKEN)
        } else {
            settings[KEY_TOKEN] = token
        }
    }

    private fun clearToken() {
        tokenStorage?.clearAll()
        settings.remove(KEY_TOKEN)
    }

    companion object {
        private const val KEY_TOKEN = "auth_token"
    }
}
