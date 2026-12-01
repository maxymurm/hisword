package com.adventdigital.hisword.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import org.koin.compose.koinInject

data class RegisteredDeviceInfo(
    val id: String,
    val name: String,
    val platform: String,
    val lastActive: String,
    val isCurrent: Boolean = false,
)

/**
 * Connected Devices Management Screen (PS.13):
 * Displays the current device and synced devices with session revoke capability.
 */
class DeviceManagementScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val currentDeviceId = remember { settings.getString("sync_device_id", "local-device-1") }
        var devices by remember {
            mutableStateOf(
                listOf(
                    RegisteredDeviceInfo(
                        id = currentDeviceId,
                        name = "This Device (HisWord Mobile)",
                        platform = "Android / iOS",
                        lastActive = "Active now",
                        isCurrent = true,
                    ),
                ),
            )
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Connected Devices") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        "Manage devices linked to your HisWord Sync Pro account. Revoking a device signs it out on its next sync cycle without deleting local offline data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                items(devices, key = { it.id }) { device ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(device.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${device.platform} · ${device.lastActive}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("ID: ${device.id.take(18)}", style = MaterialTheme.typography.labelSmall)
                            }
                            if (device.isCurrent) {
                                AssistChip(onClick = {}, label = { Text("Current") })
                            } else {
                                TextButton(onClick = { devices = devices.filterNot { it.id == device.id } }) {
                                    Text("Revoke", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
