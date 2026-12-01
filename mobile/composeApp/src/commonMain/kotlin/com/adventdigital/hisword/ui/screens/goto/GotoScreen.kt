package com.adventdigital.hisword.ui.screens.goto

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.sword.SwordVersification
import com.adventdigital.hisword.ui.theme.ReaderPreferencesStore
import com.adventdigital.hisword.util.PassageReferenceParser
import com.russhwolf.settings.Settings
import org.koin.compose.koinInject

private enum class GotoTabMode(val label: String) {
    GRID("Grid"),
    LIST("List"),
    DIALER("Dialer"),
    DIRECT("Direct"),
}

private fun canonColorForBookId(bookId: Int): Color = when (bookId) {
    in 1..5 -> Color(0xFF1E88E5)   // Pentateuch
    in 6..17 -> Color(0xFF43A047)  // History
    in 18..22 -> Color(0xFF8E24AA) // Wisdom / Poetry
    in 23..27 -> Color(0xFFE53935) // Major Prophets
    in 28..39 -> Color(0xFFFB8C00) // Minor Prophets
    in 40..43 -> Color(0xFF00897B) // Gospels
    44 -> Color(0xFF3949AB)        // Acts
    in 45..57 -> Color(0xFF6D4C41) // Pauline Epistles
    in 58..65 -> Color(0xFF546E7A) // General Epistles
    else -> Color(0xFFD81B60)      // Revelation
}

/**
 * Supercharged Goto Passage Screen (AB.5 — AndroidBible + PocketSword Parity):
 * - Grid: Compact 6-column canon color-coded 66-book abbreviation grid
 * - List: 3-level Book → Chapter → Verse with Canonical / A–Z sort & "Ask for verse" toggle
 * - Dialer: Book picker + large 0–9 numeric keypad for chapter & verse
 * - Direct: Fuzzy Levenshtein text jump ("Jn 3:16", "1co 13 4", "3:16") with live suggestions
 */
class GotoScreen(
    private val currentBookId: Int = 1,
    private val currentChapter: Int = 1,
    private val onNavigateWithVerse: ((bookId: Int, chapter: Int, verse: Int) -> Unit)? = null,
    private val onNavigate: (bookId: Int, chapter: Int) -> Unit,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val storedPrefs by ReaderPreferencesStore.prefs.collectAsState()

        var tabMode by remember { mutableStateOf(GotoTabMode.GRID) }
        var selectedBookIndex by remember { mutableStateOf(-1) }
        var selectedChapter by remember { mutableStateOf(-1) }
        var showOt by remember { mutableStateOf(currentBookId <= 0 || currentBookId <= SwordVersification.otBooks.size) }
        var searchQuery by remember { mutableStateOf("") }
        var alphabeticSort by remember { mutableStateOf(storedPrefs.alphabeticBookSort) }
        var askForVerse by remember { mutableStateOf(storedPrefs.gotoAskForVerse) }

        // Direct mode state
        var directInput by remember { mutableStateOf("") }

        // Dialer mode state
        var dialerBookIndex by remember { mutableStateOf((currentBookId - 1).coerceIn(0, 65)) }
        var dialerChapterText by remember { mutableStateOf(currentChapter.coerceAtLeast(1).toString()) }
        var dialerVerseText by remember { mutableStateOf("") }
        var dialerFocusVerse by remember { mutableStateOf(false) }
        var showDialerBookPicker by remember { mutableStateOf(false) }

        fun finishNavigation(bookId: Int, chapter: Int, verse: Int = 1) {
            if (onNavigateWithVerse != null) {
                onNavigateWithVerse.invoke(bookId, chapter, verse)
            } else {
                onNavigate(bookId, chapter)
            }
            navigator.pop()
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            when {
                                selectedBookIndex >= 0 && selectedChapter > 0 ->
                                    "${SwordVersification.allBooks[selectedBookIndex].name} $selectedChapter — Verse"
                                selectedBookIndex >= 0 ->
                                    "${SwordVersification.allBooks[selectedBookIndex].name} — Chapter"
                                else -> "Go to Passage"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        TextButton(onClick = {
                            when {
                                selectedChapter > 0 -> selectedChapter = -1
                                selectedBookIndex >= 0 -> selectedBookIndex = -1
                                else -> navigator.pop()
                            }
                        }) { Text("Back") }
                    },
                    actions = {
                        TextButton(onClick = {
                            alphabeticSort = !alphabeticSort
                            ReaderPreferencesStore.save(settings, storedPrefs.copy(alphabeticBookSort = alphabeticSort))
                        }) { Text(if (alphabeticSort) "A-Z" else "Canon") }
                        if (onNavigateWithVerse != null) {
                            TextButton(onClick = {
                                askForVerse = !askForVerse
                                ReaderPreferencesStore.save(settings, storedPrefs.copy(gotoAskForVerse = askForVerse))
                            }) { Text(if (askForVerse) "Ch:V" else "Ch") }
                        }
                    },
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                when {
                    selectedBookIndex >= 0 && selectedChapter > 0 -> {
                        val book = SwordVersification.allBooks[selectedBookIndex]
                        val bookId = selectedBookIndex + 1
                        val verseCount = SwordVersification.getVerseCount(selectedBookIndex, selectedChapter).coerceAtLeast(1)

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { selectedChapter = -1 }) { Text("\u25C0 Chapters") }
                            FilledTonalButton(onClick = { finishNavigation(bookId, selectedChapter, 1) }) {
                                Text("Go to ${book.abbrev} $selectedChapter:1")
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(6),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items((1..verseCount).toList()) { verse ->
                                OutlinedButton(
                                    onClick = { finishNavigation(bookId, selectedChapter, verse) },
                                    contentPadding = PaddingValues(4.dp),
                                ) { Text("$verse") }
                            }
                        }
                    }

                    selectedBookIndex >= 0 -> {
                        val book = SwordVersification.allBooks[selectedBookIndex]
                        val bookId = selectedBookIndex + 1

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { selectedBookIndex = -1 }) { Text("\u25C0 Books") }
                            TextButton(onClick = { finishNavigation(bookId, 1, 1) }) { Text("Quick 1:1 \u2192") }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(6),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items((1..book.chapterCount).toList()) { chapter ->
                                val isCurrent = bookId == currentBookId && chapter == currentChapter
                                val onTap = {
                                    if (onNavigateWithVerse != null && askForVerse) {
                                        selectedChapter = chapter
                                    } else {
                                        finishNavigation(bookId, chapter, 1)
                                    }
                                }
                                if (isCurrent) {
                                    Button(onClick = onTap, contentPadding = PaddingValues(4.dp)) { Text("$chapter") }
                                } else {
                                    FilledTonalButton(onClick = onTap, contentPadding = PaddingValues(4.dp)) { Text("$chapter") }
                                }
                            }
                        }
                    }

                    else -> {
                        TabRow(selectedTabIndex = tabMode.ordinal) {
                            GotoTabMode.entries.forEach { mode ->
                                Tab(
                                    selected = tabMode == mode,
                                    onClick = { tabMode = mode },
                                    text = { Text(mode.label, maxLines = 1) },
                                )
                            }
                        }

                        when (tabMode) {
                            GotoTabMode.GRID -> {
                                val booksIndexed = remember(alphabeticSort) {
                                    val base = SwordVersification.allBooks.mapIndexed { idx, b -> idx to b }
                                    if (alphabeticSort) base.sortedBy { it.second.name } else base
                                }
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(6),
                                    contentPadding = PaddingValues(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    items(booksIndexed, key = { it.first }) { (idx, book) ->
                                        val bookId = idx + 1
                                        val tint = canonColorForBookId(bookId)
                                        val isCurrent = bookId == currentBookId
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isCurrent) tint else tint.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
                                            modifier = Modifier
                                                .height(44.dp)
                                                .clickable {
                                                    if (book.chapterCount == 1) {
                                                        if (onNavigateWithVerse != null && askForVerse) {
                                                            selectedBookIndex = idx
                                                            selectedChapter = 1
                                                        } else {
                                                            finishNavigation(bookId, 1, 1)
                                                        }
                                                    } else {
                                                        selectedBookIndex = idx
                                                    }
                                                },
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(2.dp)) {
                                                Text(
                                                    text = book.abbrev.take(5),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isCurrent) Color.White else tint,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            GotoTabMode.LIST -> {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Filter books (e.g. Psalms, Rom, John)...") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                )

                                if (searchQuery.isBlank() && !alphabeticSort) {
                                    TabRow(selectedTabIndex = if (showOt) 0 else 1) {
                                        Tab(selected = showOt, onClick = { showOt = true }) {
                                            Text("Old Testament", modifier = Modifier.padding(10.dp))
                                        }
                                        Tab(selected = !showOt, onClick = { showOt = false }) {
                                            Text("New Testament", modifier = Modifier.padding(10.dp))
                                        }
                                    }
                                }

                                val displayList = remember(searchQuery, showOt, alphabeticSort) {
                                    val base = when {
                                        searchQuery.isNotBlank() -> {
                                            val q = searchQuery.trim().lowercase()
                                            SwordVersification.allBooks.mapIndexedNotNull { idx, book ->
                                                if (book.name.lowercase().contains(q) ||
                                                    book.abbrev.lowercase().contains(q) ||
                                                    book.osisId.lowercase().contains(q)
                                                ) idx to book else null
                                            }
                                        }
                                        alphabeticSort -> SwordVersification.allBooks.mapIndexed { idx, b -> idx to b }
                                        else -> {
                                            val books = if (showOt) SwordVersification.otBooks else SwordVersification.ntBooks
                                            val offset = if (showOt) 0 else SwordVersification.otBooks.size
                                            books.mapIndexed { i, b -> (offset + i) to b }
                                        }
                                    }
                                    if (alphabeticSort) base.sortedBy { it.second.name } else base
                                }

                                LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                                    items(displayList, key = { it.first }) { (globalIdx, book) ->
                                        val bookId = globalIdx + 1
                                        val isCurrent = bookId == currentBookId
                                        ListItem(
                                            headlineContent = {
                                                Text(
                                                    book.name,
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                )
                                            },
                                            supportingContent = { Text("${book.chapterCount} chapters") },
                                            trailingContent = { Text(book.abbrev, style = MaterialTheme.typography.labelSmall) },
                                            modifier = Modifier.clickable {
                                                if (book.chapterCount == 1) {
                                                    if (onNavigateWithVerse != null && askForVerse) {
                                                        selectedBookIndex = globalIdx
                                                        selectedChapter = 1
                                                    } else {
                                                        finishNavigation(bookId, 1, 1)
                                                    }
                                                } else {
                                                    selectedBookIndex = globalIdx
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            GotoTabMode.DIALER -> {
                                val dialerBook = SwordVersification.allBooks[dialerBookIndex]
                                val parsedCh = (dialerChapterText.toIntOrNull() ?: 1).coerceIn(1, dialerBook.chapterCount)
                                val maxV = SwordVersification.getVerseCount(dialerBookIndex, parsedCh).coerceAtLeast(1)
                                val parsedV = (dialerVerseText.toIntOrNull() ?: 1).coerceIn(1, maxV)

                                Column(
                                    modifier = Modifier.fillMaxSize().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { showDialerBookPicker = true },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text("${dialerBook.name} (${dialerBook.chapterCount} ch) \u25BE")
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedCard(
                                            modifier = Modifier.weight(1f).clickable { dialerFocusVerse = false },
                                            border = BorderStroke(
                                                if (!dialerFocusVerse) 2.dp else 1.dp,
                                                if (!dialerFocusVerse) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            ),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("Chapter (1..${dialerBook.chapterCount})", style = MaterialTheme.typography.labelSmall)
                                                Text(dialerChapterText.ifEmpty { "1" }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(":", style = MaterialTheme.typography.headlineMedium)
                                        OutlinedCard(
                                            modifier = Modifier.weight(1f).clickable { dialerFocusVerse = true },
                                            border = BorderStroke(
                                                if (dialerFocusVerse) 2.dp else 1.dp,
                                                if (dialerFocusVerse) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            ),
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("Verse (1..$maxV)", style = MaterialTheme.typography.labelSmall)
                                                Text(dialerVerseText.ifEmpty { "1" }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }

                                    val keypadRows = listOf(
                                        listOf("1", "2", "3"),
                                        listOf("4", "5", "6"),
                                        listOf("7", "8", "9"),
                                        listOf("C", "0", "\u232B"),
                                    )
                                    keypadRows.forEach { row ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            row.forEach { key ->
                                                FilledTonalButton(
                                                    onClick = {
                                                        when (key) {
                                                            "C" -> if (dialerFocusVerse) dialerVerseText = "" else dialerChapterText = ""
                                                            "\u232B" -> if (dialerFocusVerse) {
                                                                dialerVerseText = dialerVerseText.dropLast(1)
                                                            } else {
                                                                dialerChapterText = dialerChapterText.dropLast(1)
                                                            }
                                                            else -> if (dialerFocusVerse) {
                                                                if (dialerVerseText.length < 3) dialerVerseText += key
                                                            } else {
                                                                if (dialerChapterText.length < 3) dialerChapterText += key
                                                            }
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f).height(52.dp),
                                                ) {
                                                    Text(key, style = MaterialTheme.typography.titleLarge)
                                                }
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = { finishNavigation(dialerBookIndex + 1, parsedCh, parsedV) },
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) {
                                        Text("Go to ${dialerBook.name} $parsedCh:$parsedV")
                                    }
                                }

                                if (showDialerBookPicker) {
                                    AlertDialog(
                                        onDismissRequest = { showDialerBookPicker = false },
                                        title = { Text("Select Book") },
                                        text = {
                                            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                                                items(SwordVersification.allBooks.indices.toList()) { idx ->
                                                    val b = SwordVersification.allBooks[idx]
                                                    ListItem(
                                                        headlineContent = { Text(b.name) },
                                                        trailingContent = { Text("${b.chapterCount} ch") },
                                                        modifier = Modifier.clickable {
                                                            dialerBookIndex = idx
                                                            dialerChapterText = "1"
                                                            dialerVerseText = ""
                                                            dialerFocusVerse = false
                                                            showDialerBookPicker = false
                                                        },
                                                    )
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            TextButton(onClick = { showDialerBookPicker = false }) { Text("Close") }
                                        },
                                    )
                                }
                            }

                            GotoTabMode.DIRECT -> {
                                val suggestions = remember(directInput, currentBookId) {
                                    PassageReferenceParser.suggest(directInput, currentBookId, limit = 8)
                                }
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    OutlinedTextField(
                                        value = directInput,
                                        onValueChange = { directInput = it },
                                        label = { Text("Type passage (e.g. Jn 3:16, 1co 13 4, 3:16)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    val parsedDirect = PassageReferenceParser.parse(directInput, currentBookId)
                                    Button(
                                        onClick = {
                                            parsedDirect?.let { finishNavigation(it.bookId, it.chapter, it.verseStart) }
                                        },
                                        enabled = parsedDirect != null,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(parsedDirect?.let { "Jump to ${it.displayText}" } ?: "Enter a Bible reference")
                                    }
                                    if (suggestions.isNotEmpty()) {
                                        Text("Matches", style = MaterialTheme.typography.labelLarge)
                                        LazyColumn {
                                            items(suggestions) { ref ->
                                                ListItem(
                                                    headlineContent = { Text(ref.displayText, fontWeight = FontWeight.Medium) },
                                                    supportingContent = { Text("Tap to jump directly") },
                                                    modifier = Modifier.clickable {
                                                        finishNavigation(ref.bookId, ref.chapter, ref.verseStart)
                                                    },
                                                )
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
    }
}
