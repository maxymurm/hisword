package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.StateFlow

enum class NetworkType { WIFI, CELLULAR, ETHERNET, NONE, OTHER }

data class NetworkStatus(
    val isOnline: Boolean = true,
    val type: NetworkType = NetworkType.WIFI,
)

/**
 * Native Network Connectivity Monitor (PS.13):
 * - Android: ConnectivityManager.NetworkCallback
 * - iOS: Network.NWPathMonitor
 */
expect class NetworkMonitor {
    val status: StateFlow<NetworkStatus>
    fun start()
    fun stop()
}
