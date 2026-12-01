package com.adventdigital.hisword.ui.screens.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import com.adventdigital.hisword.ui.screens.home.HomeScreen
import com.adventdigital.hisword.ui.screens.versions.CatalogModuleItem
import com.adventdigital.hisword.ui.screens.versions.ModuleCatalogScreen
import com.russhwolf.settings.Settings
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"

data class StarterModuleOption(
    val item: CatalogModuleItem,
    val selectedByDefault: Boolean,
)

data class StarterPackState(
    val selectedKeys: Set<String> = setOf("KJV", "StrongsGreek", "StrongsHebrew"),
    val installedKeys: Set<String> = emptySet(),
    val isInstalling: Boolean = false,
    val progressFraction: Float = 0f,
    val statusText: String? = null,
    val errorText: String? = null,
)

/**
 * First-launch onboarding screen with welcome slides and a one-tap
 * Starter SWORD Study Pack installer (KJV + Strong's Greek/Hebrew + optional MHCC/Spurgeon).
 *
 * Also automatically detects modules bundled into Android `assets/sword/` or iOS bundle
 * so offline-bundled builds skip unnecessary downloads.
 */
class OnboardingScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { OnboardingScreenModel() }
        val packState by screenModel.packState.collectAsState()
        val pagerState = rememberPagerState(pageCount = { 4 })
        val coroutineScope = rememberCoroutineScope()

        Scaffold { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.weight(1f),
                ) { page ->
                    when (page) {
                        0 -> OnboardingPage(
                            title = "Welcome to HisWord",
                            description = "Read, study, and meditate on God\u2019s Word\u2014100% offline, anytime, anywhere.",
                            emoji = "\uD83D\uDCD6",
                        )
                        1 -> OnboardingPage(
                            title = "SWORD Study Engine",
                            description = "Access hundreds of CrossWire Bibles, commentaries, lexicons, devotionals, and classics right on your device.",
                            emoji = "\uD83C\uDF0D",
                        )
                        2 -> OnboardingPage(
                            title = "Deep Study Tools",
                            description = "Partial & layered highlights, bookmarks, StudyPad notes, Strong\u2019s numbers, Gospel harmonies, and TTS audio\u2014all free offline.",
                            emoji = "\uD83D\uDD0D",
                        )
                        3 -> StarterPackPage(
                            state = packState,
                            onToggleModule = { screenModel.toggleSelection(it) },
                            onInstallStarterPack = { screenModel.installSelectedStarterPack() },
                            onBrowseCatalog = {
                                screenModel.completeOnboarding()
                                navigator.replaceAll(HomeScreen())
                                navigator.push(ModuleCatalogScreen())
                            },
                        )
                    }
                }

                // Page indicators
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    repeat(4) { index ->
                        val color = if (index == pagerState.currentPage) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                        Surface(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(8.dp)
                                .clip(CircleShape),
                            color = color,
                            content = {},
                        )
                    }
                }

                // Bottom navigation buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (pagerState.currentPage > 0) {
                        TextButton(
                            enabled = !packState.isInstalling,
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            },
                        ) {
                            Text("Back")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    if (pagerState.currentPage < 3) {
                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            },
                        ) {
                            Text("Next")
                        }
                    } else {
                        Button(
                            enabled = !packState.isInstalling,
                            onClick = {
                                screenModel.completeOnboarding()
                                navigator.replaceAll(HomeScreen())
                            },
                        ) {
                            Text(if (packState.installedKeys.isNotEmpty()) "Start Reading" else "Skip for now")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StarterPackPage(
    state: StarterPackState,
    onToggleModule: (String) -> Unit,
    onInstallStarterPack: () -> Unit,
    onBrowseCatalog: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("\u2B50", style = MaterialTheme.typography.displayMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Download Starter Study Pack",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Keep the app lightweight and download only the SWORD modules you want for 100% offline reading.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        OnboardingScreenModel.STARTER_OPTIONS.forEach { opt ->
            val key = opt.item.key
            val installed = key.lowercase() in state.installedKeys
            val selected = key in state.selectedKeys
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = installed || selected,
                        enabled = !installed && !state.isInstalling,
                        onCheckedChange = { onToggleModule(key) },
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${opt.item.key} — ${opt.item.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (installed) "Installed offline" else "${opt.item.category.label} · ${opt.item.approxSizeMb}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (installed) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (state.isInstalling) {
            LinearProgressIndicator(
                progress = { state.progressFraction },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
        }

        state.statusText?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
        }

        state.errorText?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
        }

        val pendingCount = state.selectedKeys.count { it.lowercase() !in state.installedKeys }
        Button(
            onClick = onInstallStarterPack,
            enabled = !state.isInstalling && pendingCount > 0,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                when {
                    state.isInstalling -> "Installing..."
                    pendingCount == 0 -> "Starter Pack Ready"
                    else -> "Download & Install ($pendingCount modules)"
                },
            )
        }

        TextButton(
            enabled = !state.isInstalling,
            onClick = onBrowseCatalog,
        ) {
            Text("Browse Full CrossWire Catalog")
        }
    }
}

@Composable
private fun OnboardingPage(
    title: String,
    description: String,
    emoji: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = emoji,
            style = MaterialTheme.typography.displayLarge,
        )
        Spacer(modifier = Modifier.height(32.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

class OnboardingScreenModel : ScreenModel, KoinComponent {

    private val settings: Settings by inject()
    private val swordManager: SwordManager by inject()
    private val initializer: SwordModuleInitializer by inject()
    private val httpClient: HttpClient by inject()

    private val _packState = MutableStateFlow(StarterPackState())
    val packState: StateFlow<StarterPackState> = _packState.asStateFlow()

    init {
        screenModelScope.launch {
            withContext(Dispatchers.Default) {
                initializer.initializeModules()
                swordManager.loadModules()
                val installed = swordManager.getModules().keys.map { it.lowercase() }.toSet()
                _packState.value = _packState.value.copy(
                    installedKeys = installed,
                    statusText = if (installed.isNotEmpty()) "${installed.size} module(s) ready offline." else null,
                )
            }
        }
    }

    fun toggleSelection(key: String) {
        val current = _packState.value.selectedKeys
        val next = if (key in current) current - key else current + key
        _packState.value = _packState.value.copy(selectedKeys = next)
    }

    fun installSelectedStarterPack() {
        val targets = STARTER_OPTIONS
            .map { it.item }
            .filter { it.key in _packState.value.selectedKeys && it.key.lowercase() !in _packState.value.installedKeys }
        if (targets.isEmpty()) return

        screenModelScope.launch {
            _packState.value = _packState.value.copy(isInstalling = true, errorText = null, progressFraction = 0.05f)
            var successCount = 0
            val failures = mutableListOf<String>()

            targets.forEachIndexed { index, mod ->
                _packState.value = _packState.value.copy(
                    statusText = "Downloading ${index + 1}/${targets.size}: ${mod.key} (${mod.approxSizeMb})...",
                    progressFraction = (index.toFloat() / targets.size).coerceAtLeast(0.05f),
                )
                val ok = try {
                    val bytes: ByteArray = withContext(Dispatchers.IO) {
                        httpClient.get(mod.downloadUrl).body()
                    }
                    withContext(Dispatchers.Default) {
                        initializer.installFromZip(bytes)
                    }
                } catch (_: Exception) {
                    false
                }

                if (ok) {
                    successCount++
                } else {
                    failures.add(mod.key)
                }
            }

            withContext(Dispatchers.Default) { swordManager.loadModules() }
            val installed = swordManager.getModules().keys.map { it.lowercase() }.toSet()

            _packState.value = _packState.value.copy(
                installedKeys = installed,
                isInstalling = false,
                progressFraction = 1f,
                statusText = if (successCount > 0) "Installed $successCount starter module(s) for offline use!" else null,
                errorText = if (failures.isNotEmpty()) "Could not download: ${failures.joinToString(", ")}. You can retry from Module Catalog." else null,
            )
        }
    }

    fun completeOnboarding() {
        settings.putBoolean(KEY_ONBOARDING_COMPLETE, true)
    }

    companion object {
        val STARTER_OPTIONS: List<StarterModuleOption> = listOf("KJV", "StrongsGreek", "StrongsHebrew", "MHCC", "Spurgeon")
            .mapNotNull { key ->
                ModuleCatalogScreen.CURATED_CROSSWIRE_CATALOG.firstOrNull { it.key == key }?.let { item ->
                    StarterModuleOption(
                        item = item,
                        selectedByDefault = key in setOf("KJV", "StrongsGreek", "StrongsHebrew"),
                    )
                }
            }

        fun isOnboardingComplete(settings: Settings): Boolean {
            return settings.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        }
    }
}
