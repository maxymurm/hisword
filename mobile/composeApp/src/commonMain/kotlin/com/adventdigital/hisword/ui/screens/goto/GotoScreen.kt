package com.adventdigital.hisword.ui.screens.goto

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.adventdigital.hisword.data.sword.SwordVersification

/**
 * 3-Level Book → Chapter → Verse picker with book search filter, current highlight,
 * and quick chapter `1:1` jump (Classic PocketSword & AndBible parity).
 */
class GotoScreen(
    private val currentBookId: Int = 0,
    private val currentChapter: Int = 0,
    private val onNavigateWithVerse: ((bookId: Int, chapter: Int, verse: Int) -> Unit)? = null,
    private val onNavigate: (bookId: Int, chapter: Int) -> Unit,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var selectedBookIndex by remember { mutableStateOf(-1) }
        var selectedChapter by remember { mutableStateOf(-1) }
        var showOt by remember { mutableStateOf(currentBookId <= 0 || currentBookId <= SwordVersification.otBooks.size) }
        var searchQuery by remember { mutableStateOf("") }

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
                        )
                    },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("Back") }
                    },
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                when {
                    selectedBookIndex >= 0 && selectedChapter > 0 -> {
                        // Level 3: Verse picker
                        val book = SwordVersification.allBooks[selectedBookIndex]
                        val bookId = selectedBookIndex + 1
                        val verseCount = SwordVersification.getVerseCount(selectedBookIndex, selectedChapter).coerceAtLeast(1)

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { selectedChapter = -1 }) {
                                Text("\u25C0 Chapters")
                            }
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
                                ) {
                                    Text("$verse")
                                }
                            }
                        }
                    }

                    selectedBookIndex >= 0 -> {
                        // Level 2: Chapter picker
                        val book = SwordVersification.allBooks[selectedBookIndex]
                        val bookId = selectedBookIndex + 1

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { selectedBookIndex = -1 }) {
                                Text("\u25C0 Books")
                            }
                            TextButton(onClick = { finishNavigation(bookId, 1, 1) }) {
                                Text("Quick 1:1 \u2192")
                            }
                        }

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(6),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items((1..book.chapterCount).toList()) { chapter ->
                                val isCurrent = bookId == currentBookId && chapter == currentChapter
                                if (isCurrent) {
                                    Button(
                                        onClick = {
                                            if (onNavigateWithVerse != null) {
                                                selectedChapter = chapter
                                            } else {
                                                finishNavigation(bookId, chapter, 1)
                                            }
                                        },
                                        contentPadding = PaddingValues(4.dp),
                                    ) {
                                        Text("$chapter")
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = {
                                            if (onNavigateWithVerse != null) {
                                                selectedChapter = chapter
                                            } else {
                                                finishNavigation(bookId, chapter, 1)
                                            }
                                        },
                                        contentPadding = PaddingValues(4.dp),
                                    ) {
                                        Text("$chapter")
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        // Level 1: Book picker with live search filter + OT/NT tabs
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Filter books (e.g. Psalms, Rom, John)...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )

                        if (searchQuery.isBlank()) {
                            TabRow(selectedTabIndex = if (showOt) 0 else 1) {
                                Tab(selected = showOt, onClick = { showOt = true }) {
                                    Text("Old Testament", modifier = Modifier.padding(12.dp))
                                }
                                Tab(selected = !showOt, onClick = { showOt = false }) {
                                    Text("New Testament", modifier = Modifier.padding(12.dp))
                                }
                            }
                        }

                        val displayList = remember(searchQuery, showOt) {
                            if (searchQuery.isNotBlank()) {
                                val q = searchQuery.trim().lowercase()
                                SwordVersification.allBooks.mapIndexedNotNull { idx, book ->
                                    if (book.name.lowercase().contains(q) ||
                                        book.abbrev.lowercase().contains(q) ||
                                        book.osisId.lowercase().contains(q)
                                    ) {
                                        idx to book
                                    } else {
                                        null
                                    }
                                }
                            } else {
                                val books = if (showOt) SwordVersification.otBooks else SwordVersification.ntBooks
                                val offset = if (showOt) 0 else SwordVersification.otBooks.size
                                books.mapIndexed { i, b -> (offset + i) to b }
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        ) {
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
                                            if (onNavigateWithVerse != null) {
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
                }
            }
        }
    }
}
