package com.adventdigital.hisword.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import com.adventdigital.hisword.domain.usecase.BackupConflictStrategy
import com.adventdigital.hisword.domain.usecase.BackupPreview
import com.adventdigital.hisword.domain.usecase.MarkerExportService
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
        var importJsonText by remember { mutableStateOf("") }
        var importPreview by remember { mutableStateOf<BackupPreview?>(null) }
        var importPreviewError by remember { mutableStateOf<String?>(null) }
        var importStrategy by remember { mutableStateOf(BackupConflictStrategy.MERGE) }
        var backupStatusMessage by remember { mutableStateOf<String?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Settings") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) {
                            Text("\u2190 Back")
                        }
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
                        headlineContent = { Text("Export Full Backup (JSON)") },
                        supportingContent = { Text("Export markers, labels, folders, pins & history as JSON") },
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
                        headlineContent = { Text("Import Backup (JSON)") },
                        supportingContent = { Text("Preview & restore markers, labels, folders, pins & history") },
                        modifier = Modifier.clickable {
                            importJsonText = ""
                            importPreview = null
                            importPreviewError = null
                            importStrategy = BackupConflictStrategy.MERGE
                            showImportDialog = true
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
