package com.adventdigital.hisword.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.local.AndroidBibleDatabase
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sync.SyncManager
import com.adventdigital.hisword.data.sync.SyncState
import com.adventdigital.hisword.domain.repository.AuthRepository
import com.adventdigital.hisword.domain.repository.UserPreferenceRepository
import com.adventdigital.hisword.data.andbible.AndBibleStore
import com.adventdigital.hisword.data.sync.WebDavConfig
import com.adventdigital.hisword.data.sync.WebDavSyncClient
import com.adventdigital.hisword.domain.usecase.BackupConflictStrategy
import com.adventdigital.hisword.domain.usecase.BackupPreview
import com.adventdigital.hisword.domain.usecase.BookmarkCsvService
import com.adventdigital.hisword.domain.usecase.MarkerExportService
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.util.CrashDiagnosticsManager
import com.adventdigital.hisword.util.DiscreteModeStateHolder
import com.adventdigital.hisword.util.PlatformDiscreteModeBridge
import com.adventdigital.hisword.util.rememberFilePickerLauncher
import com.adventdigital.hisword.util.rememberFileSaverLauncher
import org.koin.compose.koinInject
import com.adventdigital.hisword.ui.layout.LocalAdaptiveLayout
import com.adventdigital.hisword.ui.screens.auth.LoginScreen
import com.adventdigital.hisword.ui.screens.notifications.NotificationCenterScreen
import com.adventdigital.hisword.ui.screens.subscription.SyncPaywallScreen
import com.adventdigital.hisword.ui.screens.sync.ConflictResolutionScreen
import com.adventdigital.hisword.ui.screens.sync.SyncLogScreen
import com.adventdigital.hisword.ui.screens.versions.ModuleSourceScreen
import com.adventdigital.hisword.ui.theme.AppThemeState
import com.adventdigital.hisword.ui.theme.ThemeMode
import com.adventdigital.hisword.util.LocalizationUtils
import com.adventdigital.hisword.util.PlatformShareManager
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class SettingsScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { SettingsScreenModel() }
        val state by screenModel.state.collectAsState()
        var showLicensesDialog by remember { mutableStateOf(false) }
        var showImportDialog by remember { mutableStateOf(false) }
        var showResetDialog by remember { mutableStateOf(false) }
        var showFeedbackDialog by remember { mutableStateOf(false) }
        var showDiscreteDialog by remember { mutableStateOf(false) }
        var showWebDavDialog by remember { mutableStateOf(false) }
        var showPerSectionResetDialog by remember { mutableStateOf(false) }
        var importJsonText by remember { mutableStateOf("") }
        var importPreview by remember { mutableStateOf<BackupPreview?>(null) }
        var importPreviewError by remember { mutableStateOf<String?>(null) }
        var importStrategy by remember { mutableStateOf(BackupConflictStrategy.MERGE) }
        var backupStatusMessage by remember { mutableStateOf<String?>(null) }

        val settings: Settings = koinInject()
        val discreteState by DiscreteModeStateHolder.state.collectAsState()
        val discreteBridge: PlatformDiscreteModeBridge = koinInject()
        val crashDiagnostics: CrashDiagnosticsManager = koinInject()
        val webDavClient: WebDavSyncClient = koinInject()
        val markerRepo: MarkerRepository = koinInject()
        val scope = rememberCoroutineScope()

        val launchJsonBackupPicker = rememberFilePickerLauncher(
            mimeTypes = arrayOf("application/json", "text/plain", "*/*"),
        ) { _, bytes ->
            importJsonText = bytes.decodeToString()
            showImportDialog = true
        }
        val launchCsvImportPicker = rememberFilePickerLauncher(
            mimeTypes = arrayOf("text/csv", "text/plain", "*/*"),
        ) { _, bytes ->
            scope.launch {
                val report = BookmarkCsvService.importCsv(markerRepo, bytes.decodeToString())
                backupStatusMessage = "CSV imported: ${report.created} bookmarks, ${report.labelsCreated} labels created (${report.errors} errors)."
            }
        }
        val launchFileSaver = rememberFileSaverLauncher(
            mimeType = "application/json",
        ) { _, msg -> backupStatusMessage = msg }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            "Settings",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
        ) { padding ->
            val layout = LocalAdaptiveLayout.current
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = (16f + layout.columnSideInsetDp).dp,
                    vertical = 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Account section
                item {
                    Text(
                        "Account",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                item {
                    if (state.isLoggedIn) {
                        ListItem(
                            headlineContent = { Text(state.userName) },
                            supportingContent = { Text(state.userEmail) },
                            trailingContent = {
                                TextButton(onClick = { screenModel.logout() }) {
                                    Text("Logout")
                                }
                            },
                        )
                    } else {
                        ListItem(
                            headlineContent = { Text("Sign In") },
                            supportingContent = { Text("Sync your data across devices") },
                            modifier = Modifier.clickable {
                                navigator.push(LoginScreen())
                            },
                        )
                    }
                }

                item { HorizontalDivider() }

                // Display section
                item {
                    Text(
                        "Display",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Font Size", style = MaterialTheme.typography.bodyLarge)
                            Text("${state.fontSize}sp", style = MaterialTheme.typography.bodyMedium)
                        }
                        Slider(
                            value = state.fontSize.toFloat(),
                            onValueChange = { screenModel.setFontSize(it.toInt()) },
                            valueRange = 12f..32f,
                            steps = 9,
                        )
                    }
                }

                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("App Theme", style = MaterialTheme.typography.bodyLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ThemeMode.entries) { mode ->
                                FilterChip(
                                    selected = state.themeMode == mode,
                                    onClick = { screenModel.setThemeMode(mode) },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                    }
                }

                item {
                    ListItem(
                        headlineContent = { Text("Reader Theme & Display Studio") },
                        supportingContent = { Text("6 presets, margins, alignment, SWORD toggles & default lexicons") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { navigator.push(ReaderThemeScreen()) },
                    )
                }

                item {
                    val currentLocale by LocalizationUtils.currentLocale.collectAsState()
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("App Language (${currentLocale.nativeName})", style = MaterialTheme.typography.bodyLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(LocalizationUtils.supportedLocales, key = { it.code }) { loc ->
                                FilterChip(
                                    selected = currentLocale.code == loc.code,
                                    onClick = { screenModel.setLanguage(loc.code) },
                                    label = { Text(loc.nativeName) },
                                )
                            }
                        }
                    }
                }

                item { HorizontalDivider() }

                // Sync section
                item {
                    Text(
                        "Cloud Sync (Paid Subscription)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("HisWord Sync Pro (Firebase)") },
                        supportingContent = { Text("Offline study is always free · Subscribe via App Store for multi-device sync") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { navigator.push(SyncPaywallScreen()) },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Sync Conflict Resolution") },
                        supportingContent = { Text("Review & merge offline edit conflicts") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { navigator.push(ConflictResolutionScreen()) },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Sync Event Log") },
                        supportingContent = { Text("Inspect push/pull history, warnings & errors") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { navigator.push(SyncLogScreen()) },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Connected Devices") },
                        supportingContent = { Text("Manage synced devices & sessions") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { navigator.push(DeviceManagementScreen()) },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Notifications") },
                        supportingContent = { Text("Daily verse, reminders & system updates") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { navigator.push(NotificationCenterScreen()) },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("SWORD Repository Sources") },
                        supportingContent = { Text("CrossWire, eBible, Xiphos & custom mirrors") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { navigator.push(ModuleSourceScreen()) },
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = when (state.syncState) {
                                SyncState.PUSHING, SyncState.PULLING -> MaterialTheme.colorScheme.tertiaryContainer
                                SyncState.ERROR -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                        ),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        when (state.syncState) {
                                            SyncState.PUSHING -> "Syncing (uploading)..."
                                            SyncState.PULLING -> "Syncing (downloading)..."
                                            SyncState.ERROR -> "Sync Error"
                                            else -> "Sync Status"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        "${state.pendingSyncItems} pending items",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (state.lastSyncTime != null) {
                                        Text(
                                            "Last sync: ${state.lastSyncTime}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                val isSyncing = state.syncState == SyncState.PUSHING ||
                                    state.syncState == SyncState.PULLING
                                FilledTonalButton(
                                    onClick = { screenModel.syncNow() },
                                    enabled = !isSyncing,
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                        )
                                    } else {
                                        Text("Sync Now")
                                    }
                                }
                            }
                        }
                    }
                }

                item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }

                // Data Management section
                item {
                    Text(
                        "Data",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Export Full Backup v3 (Save to Device / Share)") },
                        supportingContent = { Text("Markers, labels, styles, workspaces, StudyPads, generic bookmarks, pins & history") },
                        trailingContent = {
                            TextButton(onClick = {
                                screenModel.generateBackupPayload { payload ->
                                    launchFileSaver("hisword-backup-v3.json", payload.encodeToByteArray())
                                }
                            }) { Text("Save File") }
                        },
                        modifier = Modifier.clickable {
                            screenModel.exportBackupJson { msg -> backupStatusMessage = msg }
                        },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Export Notes & Highlights (Text)") },
                        supportingContent = { Text("Share human-readable study summary") },
                        modifier = Modifier.clickable {
                            screenModel.exportBackupText { msg -> backupStatusMessage = msg }
                        },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Bookmark CSV (18 Columns — Export / Import)") },
                        supportingContent = { Text("AndBible semicolon-delimited CSV with auto-label creation") },
                        trailingContent = {
                            Row {
                                TextButton(onClick = { launchCsvImportPicker() }) { Text("Import") }
                                TextButton(onClick = {
                                    scope.launch {
                                        val csv = BookmarkCsvService.exportCsv(markerRepo)
                                        screenModel.shareRawText(csv, "HisWord Bookmarks (CSV)")
                                        backupStatusMessage = "Exported 18-column CSV (${csv.length} bytes)."
                                    }
                                }) { Text("Export") }
                            }
                        },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Import Backup (JSON / Device File)") },
                        supportingContent = { Text("Pick a JSON file or paste backup to preview & restore") },
                        trailingContent = {
                            TextButton(onClick = { launchJsonBackupPicker() }) { Text("Pick File") }
                        },
                        modifier = Modifier.clickable {
                            importJsonText = ""
                            importPreview = null
                            importPreviewError = null
                            importStrategy = BackupConflictStrategy.MERGE
                            showImportDialog = true
                        },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("BYO-Cloud NextCloud / WebDAV Sync") },
                        supportingContent = { Text("Self-hosted WebDAV backup sync with per-category toggles") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { showWebDavDialog = true },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Discrete / Calculator Stealth Mode") },
                        supportingContent = {
                            Text(
                                if (discreteState.enabled) "ACTIVE (PIN protected · FLAG_SECURE enabled)"
                                else "Calculator disguise, PIN lock, FLAG_SECURE & launcher icon camouflage",
                            )
                        },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { showDiscreteDialog = true },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Reset Individual Data Sections") },
                        supportingContent = { Text("Reset Workspaces, StudyPads, Generic Bookmarks, MyDocuments, or AI Cache") },
                        modifier = Modifier.clickable { showPerSectionResetDialog = true },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Export Crash Diagnostics & Logcat Bundle") },
                        supportingContent = { Text("Share stacktrace, memory/storage stats & SWORD diagnostics") },
                        modifier = Modifier.clickable {
                            val bundle = crashDiagnostics.loadDiagnosticBundle(screenModel.installedModuleKeys())
                            screenModel.shareRawText(bundle.diagnosticsSummary, "HisWord Crash Diagnostics")
                            backupStatusMessage = "Diagnostic report ready (${bundle.crashCountLastHour} crashes in last hour)."
                        },
                    )
                }

                if (backupStatusMessage != null) {
                    item {
                        Text(
                            text = backupStatusMessage!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }

                item {
                    ListItem(
                        headlineContent = { Text("Clear Cache") },
                        supportingContent = { Text("Clear offline verse & SWORD caches (${state.cachedVerseCount} verses cached)") },
                        modifier = Modifier.clickable {
                            screenModel.clearCache { msg -> backupStatusMessage = msg }
                        },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Reset All Settings") },
                        supportingContent = { Text("Restore reader typography, display toggles, and theme to defaults") },
                        modifier = Modifier.clickable { showResetDialog = true },
                    )
                }

                if (state.isLoggedIn) {
                    item {
                        ListItem(
                            headlineContent = {
                                Text(
                                    "Delete Account",
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
                            supportingContent = {
                                Text(
                                    "Permanently delete your account and data",
                                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                                )
                            },
                            modifier = Modifier.clickable {
                                screenModel.showDeleteConfirmation()
                            },
                        )
                    }
                }

                item { HorizontalDivider() }

                // About section
                item {
                    Text(
                        "About",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Version") },
                        supportingContent = { Text("1.0.0") },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Send Feedback / Report Passage Typo") },
                        supportingContent = { Text("Share bug report, suggestion, or Bible text typo with diagnostics") },
                        trailingContent = { Text("\u2192") },
                        modifier = Modifier.clickable { showFeedbackDialog = true },
                    )
                }

                item {
                    ListItem(
                        headlineContent = { Text("Open Source Licenses") },
                        supportingContent = { Text("SWORD, Compose Multiplatform, Ktor, SQLDelight, Koin") },
                        modifier = Modifier.clickable { showLicensesDialog = true },
                    )
                }
            }
        }

        // Delete account confirmation dialog
        if (state.showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { screenModel.dismissDeleteConfirmation() },
                title = { Text("Delete Account") },
                text = { Text("Are you sure? This action cannot be undone. All your data will be permanently deleted.") },
                confirmButton = {
                    TextButton(
                        onClick = { screenModel.deleteAccount(onComplete = { navigator.pop() }) },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { screenModel.dismissDeleteConfirmation() }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (showImportDialog) {
            AlertDialog(
                onDismissRequest = { showImportDialog = false },
                title = { Text("Import Full JSON Backup") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Paste your exported HisWord JSON backup (v1 marker array or v2 full bundle):",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedTextField(
                            value = importJsonText,
                            onValueChange = {
                                importJsonText = it
                                importPreview = null
                                importPreviewError = null
                            },
                            label = { Text("JSON Backup") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                enabled = importJsonText.isNotBlank(),
                                onClick = {
                                    screenModel.previewBackupJson(
                                        jsonText = importJsonText,
                                        onPreview = { preview ->
                                            importPreview = preview
                                            importPreviewError = null
                                        },
                                        onError = { err ->
                                            importPreview = null
                                            importPreviewError = err
                                        },
                                    )
                                },
                            ) { Text("Dry-Run Preview") }
                        }
                        if (importPreviewError != null) {
                            Text(
                                importPreviewError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        importPreview?.let { p ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Backup v${p.formatVersion} Dry-Run Preview", style = MaterialTheme.typography.labelMedium)
                                    Text("• ${p.markerCount} markers (${p.duplicateMarkerCount} already exist)", style = MaterialTheme.typography.bodySmall)
                                    Text("• ${p.labelCount} labels · ${p.folderCount} folders", style = MaterialTheme.typography.bodySmall)
                                    Text("• ${p.pinCount} pins · ${p.historyCount} history entries", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        Text("Conflict Strategy", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(BackupConflictStrategy.entries) { strategy ->
                                FilterChip(
                                    selected = importStrategy == strategy,
                                    onClick = { importStrategy = strategy },
                                    label = { Text(strategy.label) },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = importJsonText.isNotBlank(),
                        onClick = {
                            screenModel.importBackupJson(importJsonText, importStrategy) { msg ->
                                backupStatusMessage = msg
                                showImportDialog = false
                            }
                        },
                    ) {
                        Text("Restore")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showImportDialog = false }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (showFeedbackDialog) {
            var category by remember { mutableStateOf("Passage Typo") }
            var reference by remember { mutableStateOf("") }
            var details by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showFeedbackDialog = false },
                title = { Text("Send Feedback / Report Typo") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("Passage Typo", "Bug Report", "Feature Idea")) { cat ->
                                FilterChip(
                                    selected = category == cat,
                                    onClick = { category = cat },
                                    label = { Text(cat) },
                                )
                            }
                        }
                        if (category == "Passage Typo") {
                            OutlinedTextField(
                                value = reference,
                                onValueChange = { reference = it },
                                label = { Text("Bible Version & Verse (e.g. KJV John 3:16)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        OutlinedTextField(
                            value = details,
                            onValueChange = { details = it },
                            label = { Text("Describe the issue or suggestion") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = details.isNotBlank(),
                        onClick = {
                            screenModel.submitFeedback(category, reference, details)
                            backupStatusMessage = "Feedback report ready to share."
                            showFeedbackDialog = false
                        },
                    ) { Text("Send") }
                },
                dismissButton = {
                    TextButton(onClick = { showFeedbackDialog = false }) { Text("Cancel") }
                },
            )
        }

        if (showDiscreteDialog) {
            var enabled by remember { mutableStateOf(discreteState.enabled) }
            var showCalc by remember { mutableStateOf(discreteState.showCalculator) }
            var pin by remember { mutableStateOf(discreteState.pin) }
            AlertDialog(
                onDismissRequest = { showDiscreteDialog = false },
                title = { Text("Discrete / Calculator Stealth Mode") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Protects privacy with a working Calculator screen, FLAG_SECURE screenshot blocking, stealth notifications, and Calculator launcher icon.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Enable Discrete Mode")
                            Switch(checked = enabled, onCheckedChange = { enabled = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Require Calculator PIN on Launch/Resume")
                            Switch(checked = showCalc, onCheckedChange = { showCalc = it })
                        }
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it.filter { c -> c.isDigit() } },
                            label = { Text("Numeric Unlock PIN (default 1234)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        DiscreteModeStateHolder.update(settings, enabled, showCalc, pin)
                        discreteBridge.applyLauncherCamouflage(enabled)
                        backupStatusMessage = if (enabled) "Discrete Mode enabled (PIN: ${pin.ifBlank { "1234" }})." else "Discrete Mode disabled."
                        showDiscreteDialog = false
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showDiscreteDialog = false }) { Text("Cancel") } },
            )
        }

        if (showWebDavDialog) {
            var cfg by remember { mutableStateOf(webDavClient.loadConfig()) }
            AlertDialog(
                onDismissRequest = { showWebDavDialog = false },
                title = { Text("NextCloud / WebDAV BYO-Cloud Sync") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cfg.serverUrl,
                            onValueChange = { cfg = cfg.copy(serverUrl = it) },
                            label = { Text("WebDAV Server URL") },
                            placeholder = { Text("https://cloud.example.com/remote.php/dav/files/user") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = cfg.username,
                            onValueChange = { cfg = cfg.copy(username = it) },
                            label = { Text("Username") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = cfg.password,
                            onValueChange = { cfg = cfg.copy(password = it) },
                            label = { Text("App Password") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = cfg.remotePath,
                            onValueChange = { cfg = cfg.copy(remotePath = it) },
                            label = { Text("Remote Backup Path") },
                            singleLine = true,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = cfg.syncBookmarks, onClick = { cfg = cfg.copy(syncBookmarks = !cfg.syncBookmarks) }, label = { Text("Bookmarks") })
                            FilterChip(selected = cfg.syncWorkspaces, onClick = { cfg = cfg.copy(syncWorkspaces = !cfg.syncWorkspaces) }, label = { Text("Workspaces") })
                            FilterChip(selected = cfg.syncStudyPads, onClick = { cfg = cfg.copy(syncStudyPads = !cfg.syncStudyPads) }, label = { Text("StudyPads") })
                        }
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            webDavClient.saveConfig(cfg.copy(enabled = true))
                            scope.launch {
                                val res = webDavClient.downloadBackup()
                                backupStatusMessage = res.fold(
                                    onSuccess = { jsonText ->
                                        screenModel.importBackupJson(jsonText, BackupConflictStrategy.MERGE) { msg -> backupStatusMessage = msg }
                                        "Restoring WebDAV backup..."
                                    },
                                    onFailure = { it.message ?: "WebDAV pull failed" },
                                )
                                showWebDavDialog = false
                            }
                        }) { Text("Pull") }
                        Button(onClick = {
                            webDavClient.saveConfig(cfg.copy(enabled = true))
                            screenModel.generateBackupPayload { payload ->
                                scope.launch {
                                    val res = webDavClient.uploadBackup(payload)
                                    backupStatusMessage = res.fold(onSuccess = { it }, onFailure = { it.message ?: "WebDAV push failed" })
                                    showWebDavDialog = false
                                }
                            }
                        }) { Text("Save & Push") }
                    }
                },
                dismissButton = { TextButton(onClick = { showWebDavDialog = false }) { Text("Close") } },
            )
        }

        if (showPerSectionResetDialog) {
            AlertDialog(
                onDismissRequest = { showPerSectionResetDialog = false },
                title = { Text("Reset Individual Data Section") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "workspaces" to "Workspaces & Windows",
                            "studypads" to "Label StudyPads",
                            "generic_bookmarks" to "Generic Bookmarks",
                            "my_documents" to "My Documents",
                            "ai_cache" to "Offline AI Study Cache",
                        ).forEach { (key, label) ->
                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    AndBibleStore.resetSection(settings, key)
                                    backupStatusMessage = "Reset $label."
                                    showPerSectionResetDialog = false
                                },
                            ) { Text("Reset $label") }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showPerSectionResetDialog = false }) { Text("Close") } },
            )
        }

        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text("Reset All Settings") },
                text = { Text("Reset font size, theme, and SWORD display preferences back to defaults? Your bookmarks, highlights, and notes will not be affected.") },
                confirmButton = {
                    TextButton(onClick = {
                        screenModel.resetAllSettings { msg -> backupStatusMessage = msg }
                        showResetDialog = false
                    }) {
                        Text("Reset")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) {
                        Text("Cancel")
                    }
                },
            )
        }

        if (showLicensesDialog) {
            AlertDialog(
                onDismissRequest = { showLicensesDialog = false },
                title = { Text("Open Source Licenses") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "HisWord is built with the following open-source projects:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        val licenses = listOf(
                            "CrossWire SWORD Module Format — GPL v2",
                            "Kotlin & Compose Multiplatform — Apache 2.0",
                            "Ktor Client & WebSockets — Apache 2.0",
                            "SQLDelight — Apache 2.0",
                            "Koin Dependency Injection — Apache 2.0",
                            "Voyager Navigation — MIT",
                            "Coil Image Loading — Apache 2.0",
                            "Napier Logging — Apache 2.0",
                            "Multiplatform Settings — Apache 2.0",
                        )
                        licenses.forEach { entry ->
                            Text("• $entry", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showLicensesDialog = false }) {
                        Text("Close")
                    }
                },
            )
        }
    }
}

data class SettingsState(
    val isLoggedIn: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val fontSize: Int = 16,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val cachedVerseCount: Long = 0L,
    val pendingSyncItems: Int = 0,
    val syncState: SyncState = SyncState.IDLE,
    val lastSyncTime: String? = null,
    val showDeleteDialog: Boolean = false,
)

class SettingsScreenModel : ScreenModel, KoinComponent {

    private val authRepo: AuthRepository by inject()
    private val syncManager: SyncManager by inject()
    private val prefRepo: UserPreferenceRepository by inject()
    private val exportService: MarkerExportService by inject()
    private val shareManager: PlatformShareManager by inject()
    private val settings: Settings by inject()
    private val db: AndroidBibleDatabase by inject()
    private val swordManager: SwordManager by inject()

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        screenModelScope.launch {
            authRepo.isLoggedIn().collect { isLoggedIn ->
                _state.value = _state.value.copy(isLoggedIn = isLoggedIn)
            }
        }
        screenModelScope.launch {
            authRepo.getCurrentUser().collect { user ->
                if (user != null) {
                    _state.value = _state.value.copy(
                        userName = user.name,
                        userEmail = user.email,
                    )
                }
            }
        }
        screenModelScope.launch {
            syncManager.syncState.collect { syncState ->
                _state.value = _state.value.copy(syncState = syncState)
            }
        }
        screenModelScope.launch {
            syncManager.pendingCount.collect { count ->
                _state.value = _state.value.copy(pendingSyncItems = count)
            }
        }
        screenModelScope.launch {
            syncManager.lastSyncTime.collect { time ->
                _state.value = _state.value.copy(lastSyncTime = time)
            }
        }
        screenModelScope.launch {
            AppThemeState.themeMode.collect { mode ->
                _state.value = _state.value.copy(themeMode = mode)
            }
        }
        loadPreferences()
    }

    private fun loadPreferences() {
        screenModelScope.launch {
            val fontSize = settings.getInt("reader_font_size", prefRepo.get("reader_font_size")?.toIntOrNull() ?: 16)
            val cachedCount = runCatching { db.bibleQueries.countAllCachedVerses().executeAsOne() }.getOrDefault(0L)
            _state.value = _state.value.copy(
                fontSize = fontSize,
                themeMode = AppThemeState.themeMode.value,
                cachedVerseCount = cachedCount,
            )
        }
    }

    fun logout() {
        screenModelScope.launch {
            authRepo.logout()
        }
    }

    fun setFontSize(size: Int) {
        val clamped = size.coerceIn(12, 32)
        _state.value = _state.value.copy(fontSize = clamped)
        settings.putInt("reader_font_size", clamped)
        screenModelScope.launch {
            prefRepo.set("reader_font_size", clamped.toString())
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        AppThemeState.setThemeMode(mode, settings)
        _state.value = _state.value.copy(themeMode = mode)
        screenModelScope.launch {
            prefRepo.set(AppThemeState.KEY_THEME_MODE, mode.name)
        }
    }

    fun setLanguage(code: String) {
        LocalizationUtils.setLocale(code, settings)
        screenModelScope.launch {
            prefRepo.set(LocalizationUtils.KEY_APP_LOCALE, code)
        }
    }

    fun syncNow() {
        screenModelScope.launch {
            syncManager.fullSync()
        }
    }

    fun clearCache(onResult: (String) -> Unit = {}) {
        screenModelScope.launch {
            val previous = runCatching { db.bibleQueries.countAllCachedVerses().executeAsOne() }.getOrDefault(0L)
            runCatching { db.bibleQueries.clearAllVerseCache() }
            runCatching { swordManager.clearAllCaches() }
            _state.value = _state.value.copy(cachedVerseCount = 0L)
            onResult("Cleared $previous cached verses and SWORD decompression caches.")
        }
    }

    fun resetAllSettings(onResult: (String) -> Unit = {}) {
        screenModelScope.launch {
            listOf(
                "reader_font_size",
                "reader_line_spacing",
                "reader_show_strongs",
                "reader_show_morph",
                "reader_show_red_letter",
                "reader_show_footnotes",
                "reader_show_xrefs",
                "reader_show_headings",
                "reader_paragraph_mode",
                "reader_font_family",
                "reader_margin_dp",
                "reader_keep_screen_on",
                "reader_strip_hvp",
                "reader_strip_cantillation",
                "reader_strip_greek_accents",
                AppThemeState.KEY_THEME_MODE,
            ).forEach { settings.remove(it) }
            AppThemeState.setThemeMode(ThemeMode.SYSTEM, settings)
            _state.value = _state.value.copy(fontSize = 16, themeMode = ThemeMode.SYSTEM)
            prefRepo.set("reader_font_size", "16")
            prefRepo.set(AppThemeState.KEY_THEME_MODE, ThemeMode.SYSTEM.name)
            onResult("All reader & display settings reset to defaults.")
        }
    }

    fun generateBackupPayload(onPayload: (String) -> Unit) {
        screenModelScope.launch {
            runCatching { exportService.exportFullBackupJson() }.onSuccess(onPayload)
        }
    }

    fun shareRawText(text: String, title: String) {
        shareManager.shareText(text, title)
    }

    fun installedModuleKeys(): List<String> = swordManager.getModules().keys.toList()

    fun exportBackupJson(onResult: (String) -> Unit) {
        screenModelScope.launch {
            try {
                val payload = exportService.exportFullBackupJson()
                shareManager.shareText(payload, "HisWord Full Backup (JSON)")
                onResult("Exported full JSON backup (${payload.length} bytes).")
            } catch (e: Exception) {
                onResult("Export failed: ${e.message}")
            }
        }
    }

    fun exportBackupText(onResult: (String) -> Unit) {
        screenModelScope.launch {
            try {
                val payload = exportService.exportAsPlainText()
                shareManager.shareText(payload, "HisWord Study Export")
                onResult("Exported study summary.")
            } catch (e: Exception) {
                onResult("Export failed: ${e.message}")
            }
        }
    }

    fun previewBackupJson(
        jsonText: String,
        onPreview: (BackupPreview) -> Unit,
        onError: (String) -> Unit,
    ) {
        screenModelScope.launch {
            try {
                onPreview(exportService.previewBackupJson(jsonText))
            } catch (e: Exception) {
                onError("Invalid JSON backup: ${e.message}")
            }
        }
    }

    fun importBackupJson(
        jsonText: String,
        strategy: BackupConflictStrategy = BackupConflictStrategy.MERGE,
        onResult: (String) -> Unit,
    ) {
        screenModelScope.launch {
            try {
                val summary = exportService.importFullBackupJson(jsonText, strategy)
                onResult(summary.toHumanMessage())
            } catch (e: Exception) {
                onResult("Import failed: ${e.message}")
            }
        }
    }

    fun submitFeedback(category: String, reference: String, details: String) {
        val installedModules = swordManager.getBibleModules().keys.joinToString(", ").ifBlank { "none" }
        val report = buildString {
            appendLine("HisWord Feedback ($category)")
            appendLine("App Version: 1.0.0")
            appendLine("Installed SWORD Modules: $installedModules")
            if (reference.isNotBlank()) appendLine("Passage Reference: $reference")
            appendLine()
            appendLine(details.trim())
        }
        shareManager.shareText(report, "HisWord $category")
    }

    fun showDeleteConfirmation() {
        _state.value = _state.value.copy(showDeleteDialog = true)
    }

    fun dismissDeleteConfirmation() {
        _state.value = _state.value.copy(showDeleteDialog = false)
    }

    fun deleteAccount(onComplete: () -> Unit) {
        screenModelScope.launch {
            try {
                authRepo.deleteAccount()
                onComplete()
            } catch (_: Exception) {
                _state.value = _state.value.copy(showDeleteDialog = false)
            }
        }
    }
}
