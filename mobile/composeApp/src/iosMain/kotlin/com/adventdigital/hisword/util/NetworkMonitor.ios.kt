package com.adventdigital.hisword.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.Network.nw_interface_type_cellular
import platform.Network.nw_interface_type_wifi
import platform.Network.nw_interface_type_wired
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.Network.nw_path_uses_interface_type
import platform.darwin.dispatch_get_main_queue

actual class NetworkMonitor {
    private val _status = MutableStateFlow(NetworkStatus(true, NetworkType.WIFI))
    actual val status: StateFlow<NetworkStatus> = _status.asStateFlow()
    private var monitor = nw_path_monitor_create()
    private var started = false

    actual fun start() {
        if (started) return
        started = true
        val m = monitor
        nw_path_monitor_set_update_handler(m) { path ->
            val online = nw_path_get_status(path) == nw_path_status_satisfied
            val type = when {
                !online -> NetworkType.NONE
                nw_path_uses_interface_type(path, nw_interface_type_wifi) -> NetworkType.WIFI
                nw_path_uses_interface_type(path, nw_interface_type_cellular) -> NetworkType.CELLULAR
                nw_path_uses_interface_type(path, nw_interface_type_wired) -> NetworkType.ETHERNET
                else -> NetworkType.OTHER
            }
            _status.value = NetworkStatus(online, type)
        }
        nw_path_monitor_set_queue(m, dispatch_get_main_queue())
        nw_path_monitor_start(m)
    }

    actual fun stop() {
        if (!started) return
        started = false
        nw_path_monitor_cancel(monitor)
        monitor = nw_path_monitor_create()
    }
}
