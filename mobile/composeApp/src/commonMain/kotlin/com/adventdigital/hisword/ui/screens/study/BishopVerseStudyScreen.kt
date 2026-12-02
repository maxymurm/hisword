package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.bishop.*
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.data.sword.osis.MorphologyDecoder
import com.adventdigital.hisword.data.sword.osis.OsisTextFilter
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.BibleReaderViewModel
import com.adventdigital.hisword.util.Ari
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/**
 * CrossWire Bishop Unified Verse Study Screen (`BS.1`–`BS.3`, `BS.5`):
 * 0. Interlinear Word Study (offline OSIS word-by-word tokens + stacked lexicons + morph decode)
 * 1. All Commentaries (stacked collapsible accordions across every installed commentary module)
 * 2. INTF NTVMR Witnesses (live NT manuscript lookup + folio/century/GA#)
 * 3. Eusebian Canons I–X (offline Gospel parallel passages + Canon Tables I–X browser)
 * 4. BibleSync (Speaker/Audience mode, Passphrase, Broadcast current verse, Chat & jump list)
 */
class BishopVerseStudyScreen(
    private val initialAri: Int = Ari.encode(43, 3, 16), // John 3:16 default
    private val initialTab: Int = 0,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val swordManager: SwordManager = koinInject()
        val ntvmrClient: NtvmrClient = koinInject()
        val bibleSyncStore: BibleSyncStore = koinInject()
        val syncState by bibleSyncStore.state.collectAsState()
        val scope = rememberCoroutineScope()

        val (bookId, chapter, verse) = remember(initialAri) { Ari.decode(initialAri) }
        val bookName = BibleReaderViewModel.getBookName(bookId)
        val bookOsis = SwordBibleReader.bookDefForId(bookId)?.osisId ?: "John"
        val osisRef = "$bookOsis.$chapter.$verse"

        var selectedTab by remember { mutableStateOf(initialTab) }

        // Tab 0 & 1 offline SWORD data
        var rawVerse by remember { mutableStateOf("") }
        var activeBibleKey by remember { mutableStateOf("KJV") }
        var stackedCommentaries by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
        var collapsedComms by remember { mutableStateOf<Set<String>>(emptySet()) }

        // Tab 2 NTVMR Witnesses
        var witnesses by remember { mutableStateOf<List<NtvmrManuscript>>(emptyList()) }
        var witnessLoading by remember { mutableStateOf(false) }
        var witnessError by remember { mutableStateOf<String?>(null) }

        // Tab 3 Eusebian Canons
        var selectedCanonTable by remember { mutableStateOf("I") }
        val verseParallels = remember(bookId, chapter, verse) {
            EusebianCanonsRegistry.parallelsForVerse(bookId, chapter, verse)
        }
        val tableGroups = remember(selectedCanonTable) {
            EusebianCanonsRegistry.groupsForTable(selectedCanonTable)
        }

        // Tab 4 BibleSync
        var userDraft by remember { mutableStateOf(syncState.userName) }
        var passDraft by remember { mutableStateOf(syncState.passphrase) }
        var chatDraft by remember { mutableStateOf("") }

        LaunchedEffect(initialAri) {
            withContext(Dispatchers.IO) {
                swordManager.loadModules()
                val bibles = swordManager.getBibleModules()
                val modKey = if ("KJV" in bibles) "KJV" else bibles.keys.firstOrNull() ?: "KJV"
                activeBibleKey = modKey
                rawVerse = swordManager.readVerse(modKey, bookOsis, chapter, verse, stripMarkup = false)

                val comms = swordManager.getCommentaryModules().mapNotNull { (key, cfg) ->
                    val entry = swordManager.readVerse(key, bookOsis, chapter, verse, stripMarkup = true).trim()
                    if (entry.isBlank()) null else (cfg.description.ifBlank { key } to entry)
                }.sortedBy { it.first }
                stackedCommentaries = comms
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Verse Study — $bookName $chapter:$verse") },
                    navigationIcon = { TextButton(onClick = { navigator.pop() }) { Text("Back") } },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
                    listOf("Interlinear", "Commentaries", "Witnesses", "Eusebian", "BibleSync").forEachIndexed { i, title ->
                        Tab(selected = selectedTab == i, onClick = { selectedTab = i }, text = { Text(title) })
                    }
                }

                when (selectedTab) {
                    // 0. INTERLINEAR WORD-BY-WORD
                    0 -> {
                        val segments = remember(rawVerse) { OsisTextFilter.parseRichSegments(rawVerse) }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                                    Text(
                                        OsisTextFilter.stripMarkup(rawVerse).ifBlank { "Open a SWORD Bible module to inspect interlinear words." },
                                        modifier = Modifier.padding(12.dp),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            items(segments.filter { it.text.isNotBlank() }) { seg ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(seg.text.trim(), fontWeight = FontWeight.Bold)
                                            seg.morph?.let { mc ->
                                                Text(MorphologyDecoder.decode(mc).summary.ifBlank { mc }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                            }
                                        }
                                        if (seg.strongs.isNotEmpty()) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                seg.strongs.forEach { sn ->
                                                    AssistChip(
                                                        onClick = { navigator.push(WordStudyScreen(initialStrongsNumber = sn)) },
                                                        label = { Text(sn) },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. STACKED ALL COMMENTARIES
                    1 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (stackedCommentaries.isEmpty()) {
                            item { Text("No installed commentary entries for $bookName $chapter:$verse.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        items(stackedCommentaries, key = { it.first }) { (name, body) ->
                            val collapsed = name in collapsedComms
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "${if (collapsed) "▸" else "▾"} $name",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            collapsedComms = if (collapsed) collapsedComms - name else collapsedComms + name
                                        },
                                    )
                                    if (!collapsed) {
                                        Text(body, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }

                    // 2. INTF NTVMR WITNESS STUDY
                    2 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            if (!NtvmrClient.isNewTestament(bookId)) {
                                Text("INTF NTVMR Witness Study covers New Testament manuscripts only (Matthew–Revelation).")
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(
                                        enabled = !witnessLoading,
                                        onClick = {
                                            witnessLoading = true
                                            witnessError = null
                                            scope.launch {
                                                val res = withContext(Dispatchers.IO) { ntvmrClient.fetchWitnesses(osisRef) }
                                                res.onSuccess { witnesses = it }
                                                    .onFailure { witnessError = it.message ?: "Unable to fetch NTVMR witnesses" }
                                                witnessLoading = false
                                            }
                                        },
                                    ) { Text(if (witnessLoading) "Loading..." else "Load NTVMR Witnesses ($osisRef)") }
                                }
                            }
                        }
                        witnessError?.let { err -> item { Text(err, color = MaterialTheme.colorScheme.error) } }
                        items(witnesses, key = { "${it.docId}_${it.gaNum}" }) { ms ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${ms.gaNum} — Century ${ms.century}", fontWeight = FontWeight.Bold)
                                    ms.pages.forEach { pg ->
                                        Text("fol. ${pg.folio}: ${pg.biblicalContent}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    // 3. EUSEBIAN CANONS I–X
                    3 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (verseParallels.isNotEmpty()) {
                            item {
                                Text(
                                    "Canon Table ${verseParallels.first().table} — ${EusebianCanonsRegistry.canonDescriptions[verseParallels.first().table].orEmpty()}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            items(verseParallels, key = { it.id }) { sec ->
                                val bName = BibleReaderViewModel.getBookName(sec.bookId)
                                val ref = "$bName ${sec.chapter}:${sec.verseStart}" + if (sec.verseEnd > sec.verseStart) "-${sec.verseEnd}" else ""
                                Card(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        navigator.push(BibleReaderScreen(initialAri = Ari.encode(sec.bookId, sec.chapter, sec.verseStart)))
                                    },
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("$ref (§${sec.id})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        val osis = SwordBibleReader.bookDefForId(sec.bookId)?.osisId
                                        val txt = if (osis != null) swordManager.readVerse(activeBibleKey, osis, sec.chapter, sec.verseStart, stripMarkup = true) else ""
                                        if (txt.isNotBlank()) Text(txt, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        item {
                            Text("Browse Canon Tables I–X", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")) { roman ->
                                    FilterChip(
                                        selected = selectedCanonTable == roman,
                                        onClick = { selectedCanonTable = roman },
                                        label = { Text(roman) },
                                    )
                                }
                            }
                        }
                        items(tableGroups) { group ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    group.forEach { sec ->
                                        val bName = BibleReaderViewModel.getBookName(sec.bookId).take(4)
                                        AssistChip(
                                            onClick = { navigator.push(BibleReaderScreen(initialAri = Ari.encode(sec.bookId, sec.chapter, sec.verseStart))) },
                                            label = { Text("$bName ${sec.chapter}:${sec.verseStart}") },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. BIBLESYNC SPEAKER / AUDIENCE
                    4 -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BibleSyncMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = syncState.mode == mode,
                                        onClick = { bibleSyncStore.configure(mode, userDraft, passDraft) },
                                        label = { Text(mode.label) },
                                    )
                                }
                            }
                        }
                        item {
                            OutlinedTextField(value = userDraft, onValueChange = { userDraft = it }, label = { Text("Display Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(value = passDraft, onValueChange = { passDraft = it }, label = { Text("Session Passphrase") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    bibleSyncStore.configure(BibleSyncMode.SPEAKER, userDraft, passDraft)
                                    bibleSyncStore.recordEvent(
                                        BibleSyncMessage(
                                            id = "nav_${osisRef}_${syncState.events.size}",
                                            cmd = "nav",
                                            userName = userDraft,
                                            passphrase = passDraft,
                                            moduleKey = activeBibleKey,
                                            osisRef = osisRef,
                                        ),
                                    )
                                }) { Text("Broadcast $bookName $chapter:$verse") }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(value = chatDraft, onValueChange = { chatDraft = it }, label = { Text("BibleSync Chat") }, modifier = Modifier.weight(1f), singleLine = true)
                                FilledTonalButton(onClick = {
                                    if (chatDraft.isNotBlank()) {
                                        bibleSyncStore.recordEvent(
                                            BibleSyncMessage(
                                                id = "chat_${syncState.events.size}",
                                                cmd = "chat",
                                                userName = userDraft,
                                                passphrase = passDraft,
                                                chatText = chatDraft.trim(),
                                            ),
                                        )
                                        chatDraft = ""
                                    }
                                }) { Text("Send") }
                            }
                        }
                        items(syncState.events, key = { it.id }) { ev ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("${ev.userName} (${ev.cmd.uppercase()})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(ev.osisRef ?: ev.chatText.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
