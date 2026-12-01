package com.adventdigital.hisword.ui.screens.versions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import com.adventdigital.hisword.util.LocalizationUtils
import org.koin.compose.koinInject

enum class CatalogCategory(val label: String) {
    ALL("All"),
    BIBLE("Bibles"),
    COMMENTARY("Commentaries"),
    DICTIONARY("Dictionaries"),
    DEVOTIONAL("Devotionals"),
    GENBOOK("GenBooks"),
    MAPS("Maps"),
}

data class CatalogModuleItem(
    val key: String,
    val name: String,
    val description: String,
    val language: String,
    val category: CatalogCategory,
    val version: String = "1.0",
    val sourceId: String = "crosswire",
    val downloadUrl: String = "https://www.crosswire.org/ftpmirror/pub/sword/packages/rawzip/$key.zip",
    val approxSizeMb: String = "",
    val recommended: Boolean = false,
)

/**
 * Multi-Repository SWORD Module Catalog & Installer (PS.11 + AN.2):
 * - Uses all 10 built-in + custom repositories from `SwordRepoSourceRegistry`
 * - Relevant-Language Sorter prioritizing active app locale, installed languages & major languages
 * - Version upgrade detector (`UPGRADE_AVAILABLE`) comparing catalog version vs installed `.conf` Version
 * - Cancellable downloads + Known-Installed Module Registry for 1-tap post-restore re-download
 */
class ModuleCatalogScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val swordManager: SwordManager = koinInject()
        val initializer: SwordModuleInitializer = koinInject()
        val httpClient: HttpClient = koinInject()
        val settings: Settings = koinInject()
        val scope = rememberCoroutineScope()

        val allSources = remember { SwordRepoSourceRegistry.loadAll(settings) }
        var selectedSourceId by remember { mutableStateOf<String?>(null) }
        var searchQuery by remember { mutableStateOf("") }
        var selectedCategory by remember { mutableStateOf(CatalogCategory.ALL) }
        var selectedLanguage by remember { mutableStateOf<String?>(null) }
        var installedVersions by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
        var downloadingJobs by remember { mutableStateOf<Map<String, Job>>(emptyMap()) }
        var knownInstalledKeys by remember { mutableStateOf(loadKnownInstalled(settings)) }
        var statusMessage by remember { mutableStateOf<String?>(null) }

        fun refreshInstalled() {
            swordManager.loadModules()
            val mods = swordManager.getModules()
            installedVersions = mods.mapValues { (_, cfg) ->
                cfg.rawEntries["version"]?.trim().orEmpty().ifBlank { "1.0" }
            }
            if (mods.isNotEmpty()) {
                val merged = knownInstalledKeys + mods.keys.map { it.lowercase() }
                knownInstalledKeys = merged
                saveKnownInstalled(settings, merged)
            }
        }

        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) { refreshInstalled() }
        }

        val relevantLanguages = remember(installedVersions) {
            val installedLangs = swordManager.getModules().values.map { it.language.lowercase() }.toSet()
            val activeLocale = LocalizationUtils.currentLocale.value.code.lowercase()
            sortLanguagesByRelevance(
                languages = CURATED_CROSSWIRE_CATALOG.map { it.language.lowercase() }.distinct(),
                activeLocale = activeLocale,
                installedLanguages = installedLangs,
            )
        }

        val missingKnownModules = remember(knownInstalledKeys, installedVersions) {
            CURATED_CROSSWIRE_CATALOG.filter { item ->
                item.key.lowercase() in knownInstalledKeys && item.key.lowercase() !in installedVersions
            }
        }

        val filtered = remember(searchQuery, selectedCategory, selectedLanguage, selectedSourceId) {
            val q = searchQuery.trim().lowercase()
            CURATED_CROSSWIRE_CATALOG.filter { item ->
                val catMatch = selectedCategory == CatalogCategory.ALL || item.category == selectedCategory
                val langMatch = selectedLanguage == null || item.language.equals(selectedLanguage, ignoreCase = true)
                val srcMatch = selectedSourceId == null || item.sourceId == selectedSourceId
                val queryMatch = q.isEmpty() ||
                    item.key.lowercase().contains(q) ||
                    item.name.lowercase().contains(q) ||
                    item.description.lowercase().contains(q) ||
                    item.language.lowercase().contains(q)
                catMatch && langMatch && srcMatch && queryMatch
            }.sortedWith(
                compareByDescending<CatalogModuleItem> { it.recommended }
                    .thenBy { relevantLanguages.indexOf(it.language.lowercase()).let { idx -> if (idx < 0) 999 else idx } }
                    .thenBy { it.name },
            )
        }

        fun startDownload(item: CatalogModuleItem) {
            val chosenSource = allSources.find { it.id == (selectedSourceId ?: item.sourceId) }
                ?: allSources.first { it.id == "crosswire" }
            val url = chosenSource.buildZipUrl(item.key)
            statusMessage = "Downloading ${item.key} from ${chosenSource.caption}..."
            val job = scope.launch {
                val success = try {
                    val bytes: ByteArray = withContext(Dispatchers.IO) {
                        httpClient.get(url).body()
                    }
                    withContext(Dispatchers.Default) {
                        val ok = initializer.installFromZip(bytes)
                        if (ok) refreshInstalled()
                        ok
                    }
                } catch (_: CancellationException) {
                    statusMessage = "Cancelled download for ${item.key}."
                    false
                } catch (e: Exception) {
                    statusMessage = "Download failed for ${item.key}: ${e.message ?: "network error"}"
                    false
                } finally {
                    downloadingJobs = downloadingJobs - item.key
                }
                if (success) {
                    statusMessage = "Installed ${item.key} (v${item.version}) successfully!"
                }
            }
            downloadingJobs = downloadingJobs + (item.key to job)
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("SWORD Module Catalog") },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    actions = {
                        TextButton(onClick = { navigator.push(ModuleSourceScreen()) }) {
                            Text("Sources (${allSources.size})")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search Bibles, commentaries, lexicons, maps...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )

                // Category filter row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CatalogCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }

                // Relevant-Language filter row + Source switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = selectedLanguage == null,
                        onClick = { selectedLanguage = null },
                        label = { Text("All Langs") },
                    )
                    relevantLanguages.forEach { lang ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            onClick = { selectedLanguage = if (selectedLanguage == lang) null else lang },
                            label = { Text(lang.uppercase()) },
                        )
                    }
                    allSources.take(5).forEach { src ->
                        FilterChip(
                            selected = selectedSourceId == src.id,
                            onClick = { selectedSourceId = if (selectedSourceId == src.id) null else src.id },
                            label = { Text(src.caption.substringBefore(" ")) },
                        )
                    }
                }

                // Known-Installed Re-Download Banner
                if (missingKnownModules.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${missingKnownModules.size} previously installed module(s) missing",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    missingKnownModules.joinToString(", ") { it.key },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            FilledTonalButton(onClick = {
                                missingKnownModules.forEach { startDownload(it) }
                            }) { Text("Re-Download") }
                        }
                    }
                }

                statusMessage?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { statusMessage = null }) { Text("OK") }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.key }) { item ->
                        val installedVer = installedVersions[item.key.lowercase()]
                        val isInstalled = installedVer != null
                        val upgradeAvailable = isInstalled && compareVersions(item.version, installedVer!!) > 0
                        val activeJob = downloadingJobs[item.key]

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.key,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = MaterialTheme.shapes.extraSmall,
                                        ) {
                                            Text(
                                                text = item.category.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (item.recommended) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = MaterialTheme.shapes.extraSmall,
                                            ) {
                                                Text(
                                                    text = "Recommended",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        if (upgradeAvailable) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = MaterialTheme.shapes.extraSmall,
                                            ) {
                                                Text(
                                                    text = "Upgrade v${item.version}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${item.name} (${item.language.uppercase()} · ${item.approxSizeMb})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Spacer(Modifier.width(10.dp))

                                when {
                                    activeJob != null -> {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                            TextButton(
                                                onClick = { activeJob.cancel() },
                                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                            ) { Text("Cancel", style = MaterialTheme.typography.labelSmall) }
                                        }
                                    }
                                    upgradeAvailable -> {
                                        Button(onClick = { startDownload(item) }) {
                                            Text("Update")
                                        }
                                    }
                                    isInstalled -> {
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    val cfg = swordManager.getModules()[item.key.lowercase()]
                                                    val removed = withContext(Dispatchers.Default) {
                                                        val ok = initializer.uninstallModule(item.key, cfg?.dataPath)
                                                        refreshInstalled()
                                                        ok
                                                    }
                                                    statusMessage = if (removed) {
                                                        "Uninstalled ${item.key}."
                                                    } else {
                                                        "Could not remove ${item.key}."
                                                    }
                                                }
                                            },
                                        ) {
                                            Text("Remove")
                                        }
                                    }
                                    else -> {
                                        FilledTonalButton(onClick = { startDownload(item) }) {
                                            Text("Install")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val KEY_KNOWN_INSTALLED = "known_installed_sword_keys"
        private val MAJOR_LANGUAGES = listOf("en", "es", "fr", "de", "pt", "ru", "ar", "zh", "he", "grc", "sw")

        fun sortLanguagesByRelevance(
            languages: List<String>,
            activeLocale: String = "en",
            installedLanguages: Set<String> = emptySet(),
        ): List<String> {
            return languages.distinct().sortedWith(
                compareBy<String> { lang ->
                    when {
                        lang.equals(activeLocale, ignoreCase = true) -> 0
                        lang.lowercase() in installedLanguages -> 1
                        MAJOR_LANGUAGES.contains(lang.lowercase()) -> 2 + MAJOR_LANGUAGES.indexOf(lang.lowercase())
                        else -> 100
                    }
                }.thenBy { it },
            )
        }

        fun compareVersions(a: String, b: String): Int {
            val pa = a.split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            val pb = b.split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
            val maxLen = maxOf(pa.size, pb.size)
            for (i in 0 until maxLen) {
                val va = pa.getOrElse(i) { 0 }
                val vb = pb.getOrElse(i) { 0 }
                if (va != vb) return va.compareTo(vb)
            }
            return 0
        }

        private fun loadKnownInstalled(settings: Settings): Set<String> =
            settings.getStringOrNull(KEY_KNOWN_INSTALLED)
                ?.split(",")
                ?.map { it.trim().lowercase() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet()

        private fun saveKnownInstalled(settings: Settings, keys: Set<String>) {
            settings.putString(KEY_KNOWN_INSTALLED, keys.joinToString(","))
        }

        val CURATED_CROSSWIRE_CATALOG = listOf(
            // Bibles
            CatalogModuleItem("KJV", "King James Version (1769) with Strong's", "Classic English translation with Strong's numbers and morphology", "en", CatalogCategory.BIBLE, version = "2.10", approxSizeMb = "3.4 MB", recommended = true),
            CatalogModuleItem("BSB", "Berean Standard Bible", "Modern readable and accurate English translation", "en", CatalogCategory.BIBLE, version = "1.2", sourceId = "ebible", approxSizeMb = "2.2 MB", recommended = true),
            CatalogModuleItem("WEB", "World English Bible", "Public domain modern English translation", "en", CatalogCategory.BIBLE, version = "3.1", approxSizeMb = "2.1 MB", recommended = true),
            CatalogModuleItem("ASV", "American Standard Version (1901)", "Literal English Bible translation", "en", CatalogCategory.BIBLE, version = "1.3", approxSizeMb = "1.8 MB"),
            CatalogModuleItem("YLT", "Young's Literal Translation", "Strictly literal translation of Hebrew and Greek texts", "en", CatalogCategory.BIBLE, version = "1.1", approxSizeMb = "1.7 MB"),
            CatalogModuleItem("BBE", "Bible in Basic English", "Simple everyday English translation", "en", CatalogCategory.BIBLE, version = "1.1", approxSizeMb = "1.6 MB"),
            CatalogModuleItem("SpaRV", "Reina-Valera (1909)", "Classic Spanish Bible translation", "es", CatalogCategory.BIBLE, version = "1.6", approxSizeMb = "1.8 MB", recommended = true),
            CatalogModuleItem("FreLSG", "Louis Segond (1910)", "Classic French Bible translation", "fr", CatalogCategory.BIBLE, version = "1.2", approxSizeMb = "1.8 MB", recommended = true),
            CatalogModuleItem("Swahili", "Swahili Union Version", "Swahili Bible translation", "sw", CatalogCategory.BIBLE, version = "1.1", approxSizeMb = "1.6 MB", recommended = true),
            // Commentaries
            CatalogModuleItem("MHCC", "Matthew Henry's Concise Commentary", "Verse-by-verse devotional & expository commentary on the whole Bible", "en", CatalogCategory.COMMENTARY, version = "1.4", approxSizeMb = "2.3 MB", recommended = true),
            CatalogModuleItem("TSK", "Treasury of Scripture Knowledge", "Over 500,000 Bible cross-references indexed by verse", "en", CatalogCategory.COMMENTARY, version = "1.3", approxSizeMb = "3.8 MB", recommended = true),
            CatalogModuleItem("Gill", "John Gill's Expositor", "Comprehensive verse-by-verse exposition of the Old and New Testaments", "en", CatalogCategory.COMMENTARY, version = "1.2", approxSizeMb = "16.5 MB"),
            CatalogModuleItem("Barnes", "Albert Barnes' Notes on the Bible", "Classic scholarly commentary on Scripture", "en", CatalogCategory.COMMENTARY, version = "1.2", approxSizeMb = "11.2 MB"),
            CatalogModuleItem("JFB", "Jamieson, Fausset, and Brown Commentary", "Critical and explanatory commentary on the whole Bible", "en", CatalogCategory.COMMENTARY, version = "1.2", approxSizeMb = "4.1 MB"),
            // Dictionaries & Lexicons
            CatalogModuleItem("StrongsGreek", "Strong's Greek Bible Dictionary", "Complete Strong's Greek lexicon (G1–G5624)", "en", CatalogCategory.DICTIONARY, version = "1.5", approxSizeMb = "1.1 MB", recommended = true),
            CatalogModuleItem("StrongsHebrew", "Strong's Hebrew Bible Dictionary", "Complete Strong's Hebrew lexicon (H1–H8674)", "en", CatalogCategory.DICTIONARY, version = "1.5", approxSizeMb = "1.6 MB", recommended = true),
            CatalogModuleItem("Robinson", "Robinson's Morphological Analysis Codes", "Greek NT morphological code definitions", "en", CatalogCategory.DICTIONARY, version = "2.0", approxSizeMb = "0.2 MB", recommended = true),
            CatalogModuleItem("Easton", "Easton's Bible Dictionary", "Illustrated Bible dictionary of people, places, and topics", "en", CatalogCategory.DICTIONARY, version = "1.3", approxSizeMb = "1.5 MB"),
            CatalogModuleItem("Smith", "Smith's Bible Dictionary", "Classic encyclopedic Bible dictionary", "en", CatalogCategory.DICTIONARY, version = "1.2", approxSizeMb = "1.3 MB"),
            // Daily Devotionals
            CatalogModuleItem("Spurgeon", "Spurgeon's Morning and Evening", "Daily devotional readings by Charles H. Spurgeon", "en", CatalogCategory.DEVOTIONAL, version = "1.2", approxSizeMb = "0.9 MB", recommended = true),
            CatalogModuleItem("Daily", "Daily Light on the Daily Path", "Scripture-only morning and evening daily readings", "en", CatalogCategory.DEVOTIONAL, version = "1.1", approxSizeMb = "0.5 MB"),
            // General Books & Maps
            CatalogModuleItem("Pilgrim", "The Pilgrim's Progress", "John Bunyan's classic Christian allegory", "en", CatalogCategory.GENBOOK, version = "1.1", approxSizeMb = "0.6 MB"),
            CatalogModuleItem("Josephus", "The Complete Works of Flavius Josephus", "Antiquities of the Jews & The Wars of the Jews", "en", CatalogCategory.GENBOOK, version = "1.1", approxSizeMb = "2.9 MB"),
            CatalogModuleItem("Westminster", "Westminster Confession & Catechisms", "Historic Reformed confession and catechisms", "en", CatalogCategory.GENBOOK, version = "1.1", approxSizeMb = "0.3 MB"),
            CatalogModuleItem("ABS_Essay_GoodSam_SWB", "American Bible Society Maps & Essays", "Biblical atlas maps and historical essays (SWORD Maps)", "en", CatalogCategory.MAPS, version = "1.1", approxSizeMb = "4.2 MB"),
        )
    }
}
