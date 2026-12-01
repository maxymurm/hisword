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
import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.request.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.SwordModuleInitializer
import org.koin.compose.koinInject

enum class CatalogCategory(val label: String) {
    ALL("All"),
    BIBLE("Bibles"),
    COMMENTARY("Commentaries"),
    DICTIONARY("Dictionaries"),
    DEVOTIONAL("Devotionals"),
    GENBOOK("GenBooks"),
}

data class CatalogModuleItem(
    val key: String,
    val name: String,
    val description: String,
    val language: String,
    val category: CatalogCategory,
    val downloadUrl: String = "https://www.crosswire.org/ftpmirror/pub/sword/packages/rawzip/$key.zip",
    val approxSizeMb: String = "",
)

/**
 * In-app CrossWire SWORD Repository Browser & Module Installer.
 * Downloads SWORD module ZIPs, extracts them into the local SWORD directory,
 * reloads SwordManager, and supports clean module uninstallation.
 */
class ModuleCatalogScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val swordManager: SwordManager = koinInject()
        val initializer: SwordModuleInitializer = koinInject()
        val httpClient: HttpClient = koinInject()
        val scope = rememberCoroutineScope()

        var searchQuery by remember { mutableStateOf("") }
        var selectedCategory by remember { mutableStateOf(CatalogCategory.ALL) }
        var installedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
        var downloadingKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
        var statusMessage by remember { mutableStateOf<String?>(null) }

        fun refreshInstalled() {
            swordManager.loadModules()
            installedKeys = swordManager.getModules().keys.map { it.lowercase() }.toSet()
        }

        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) { refreshInstalled() }
        }

        val filtered = remember(searchQuery, selectedCategory) {
            val q = searchQuery.trim().lowercase()
            CURATED_CROSSWIRE_CATALOG.filter { item ->
                val catMatch = selectedCategory == CatalogCategory.ALL || item.category == selectedCategory
                val queryMatch = q.isEmpty() ||
                    item.key.lowercase().contains(q) ||
                    item.name.lowercase().contains(q) ||
                    item.description.lowercase().contains(q) ||
                    item.language.lowercase().contains(q)
                catMatch && queryMatch
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("CrossWire Module Catalog") },
                    navigationIcon = {
                        IconButton(onClick = { navigator.pop() }) {
                            Text("\u2190", style = MaterialTheme.typography.titleLarge)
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
                    placeholder = { Text("Search Bibles, commentaries, lexicons...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CatalogCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                        )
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
                        val isInstalled = item.key.lowercase() in installedKeys
                        val isDownloading = item.key in downloadingKeys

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
                                        if (item.approxSizeMb.isNotBlank()) {
                                            Text(
                                                text = item.approxSizeMb,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = item.name,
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
                                    isDownloading -> {
                                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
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
                                        FilledTonalButton(
                                            onClick = {
                                                downloadingKeys = downloadingKeys + item.key
                                                statusMessage = "Downloading ${item.key} from CrossWire..."
                                                scope.launch {
                                                    val success = try {
                                                        val bytes: ByteArray = withContext(Dispatchers.IO) {
                                                            httpClient.get(item.downloadUrl).body()
                                                        }
                                                        withContext(Dispatchers.Default) {
                                                            val ok = initializer.installFromZip(bytes)
                                                            if (ok) refreshInstalled()
                                                            ok
                                                        }
                                                    } catch (e: Exception) {
                                                        statusMessage = "Download failed for ${item.key}: ${e.message ?: "network error"}"
                                                        false
                                                    }
                                                    downloadingKeys = downloadingKeys - item.key
                                                    if (success) {
                                                        statusMessage = "Installed ${item.key} successfully!"
                                                    }
                                                }
                                            },
                                        ) {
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
        val CURATED_CROSSWIRE_CATALOG = listOf(
            // Bibles
            CatalogModuleItem("KJV", "King James Version (1769) with Strong's", "Classic English translation with Strong's numbers and morphology", "en", CatalogCategory.BIBLE, approxSizeMb = "3.4 MB"),
            CatalogModuleItem("ASV", "American Standard Version (1901)", "Literal English Bible translation", "en", CatalogCategory.BIBLE, approxSizeMb = "1.8 MB"),
            CatalogModuleItem("WEB", "World English Bible", "Public domain modern English translation", "en", CatalogCategory.BIBLE, approxSizeMb = "2.1 MB"),
            CatalogModuleItem("YLT", "Young's Literal Translation", "Strictly literal translation of Hebrew and Greek texts", "en", CatalogCategory.BIBLE, approxSizeMb = "1.7 MB"),
            CatalogModuleItem("BBE", "Bible in Basic English", "Simple everyday English translation", "en", CatalogCategory.BIBLE, approxSizeMb = "1.6 MB"),
            CatalogModuleItem("BSB", "Berean Standard Bible", "Modern readable and accurate English translation", "en", CatalogCategory.BIBLE, approxSizeMb = "2.2 MB"),
            CatalogModuleItem("SpaRV", "Reina-Valera (1909)", "Classic Spanish Bible translation", "es", CatalogCategory.BIBLE, approxSizeMb = "1.8 MB"),
            CatalogModuleItem("FreLSG", "Louis Segond (1910)", "Classic French Bible translation", "fr", CatalogCategory.BIBLE, approxSizeMb = "1.8 MB"),
            CatalogModuleItem("Swahili", "Swahili Union Version", "Swahili Bible translation", "sw", CatalogCategory.BIBLE, approxSizeMb = "1.6 MB"),
            // Commentaries
            CatalogModuleItem("MHCC", "Matthew Henry's Concise Commentary", "Verse-by-verse devotional & expository commentary on the whole Bible", "en", CatalogCategory.COMMENTARY, approxSizeMb = "2.3 MB"),
            CatalogModuleItem("TSK", "Treasury of Scripture Knowledge", "Over 500,000 Bible cross-references indexed by verse", "en", CatalogCategory.COMMENTARY, approxSizeMb = "3.8 MB"),
            CatalogModuleItem("Gill", "John Gill's Expositor", "Comprehensive verse-by-verse exposition of the Old and New Testaments", "en", CatalogCategory.COMMENTARY, approxSizeMb = "16.5 MB"),
            CatalogModuleItem("Barnes", "Albert Barnes' Notes on the Bible", "Classic scholarly commentary on Scripture", "en", CatalogCategory.COMMENTARY, approxSizeMb = "11.2 MB"),
            CatalogModuleItem("JFB", "Jamieson, Fausset, and Brown Commentary", "Critical and explanatory commentary on the whole Bible", "en", CatalogCategory.COMMENTARY, approxSizeMb = "4.1 MB"),
            // Dictionaries & Lexicons
            CatalogModuleItem("StrongsGreek", "Strong's Greek Bible Dictionary", "Complete Strong's Greek lexicon (G1–G5624)", "en", CatalogCategory.DICTIONARY, approxSizeMb = "1.1 MB"),
            CatalogModuleItem("StrongsHebrew", "Strong's Hebrew Bible Dictionary", "Complete Strong's Hebrew lexicon (H1–H8674)", "en", CatalogCategory.DICTIONARY, approxSizeMb = "1.6 MB"),
            CatalogModuleItem("Robinson", "Robinson's Morphological Analysis Codes", "Greek NT morphological code definitions", "en", CatalogCategory.DICTIONARY, approxSizeMb = "0.2 MB"),
            CatalogModuleItem("Easton", "Easton's Bible Dictionary", "Illustrated Bible dictionary of people, places, and topics", "en", CatalogCategory.DICTIONARY, approxSizeMb = "1.5 MB"),
            CatalogModuleItem("Smith", "Smith's Bible Dictionary", "Classic encyclopedic Bible dictionary", "en", CatalogCategory.DICTIONARY, approxSizeMb = "1.3 MB"),
            // Daily Devotionals
            CatalogModuleItem("Spurgeon", "Spurgeon's Morning and Evening", "Daily devotional readings by Charles H. Spurgeon", "en", CatalogCategory.DEVOTIONAL, approxSizeMb = "0.9 MB"),
            CatalogModuleItem("Daily", "Daily Light on the Daily Path", "Scripture-only morning and evening daily readings", "en", CatalogCategory.DEVOTIONAL, approxSizeMb = "0.5 MB"),
            // General Books
            CatalogModuleItem("Pilgrim", "The Pilgrim's Progress", "John Bunyan's classic Christian allegory", "en", CatalogCategory.GENBOOK, approxSizeMb = "0.6 MB"),
            CatalogModuleItem("Josephus", "The Complete Works of Flavius Josephus", "Antiquities of the Jews & The Wars of the Jews", "en", CatalogCategory.GENBOOK, approxSizeMb = "2.9 MB"),
            CatalogModuleItem("Westminster", "Westminster Confession & Catechisms", "Historic Reformed confession and catechisms", "en", CatalogCategory.GENBOOK, approxSizeMb = "0.3 MB"),
        )
    }
}
