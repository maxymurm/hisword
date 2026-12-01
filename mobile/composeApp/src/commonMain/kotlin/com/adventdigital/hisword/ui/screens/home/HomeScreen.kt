package com.adventdigital.hisword.ui.screens.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.adventdigital.hisword.data.remote.ApiService
import com.adventdigital.hisword.data.remote.VerseOfTheDay
import com.adventdigital.hisword.data.repository.HistoryRepository
import com.adventdigital.hisword.data.repository.MostReadBookStat
import com.adventdigital.hisword.data.sync.SyncManager
import com.adventdigital.hisword.domain.model.Marker
import com.adventdigital.hisword.domain.repository.AuthRepository
import com.adventdigital.hisword.domain.repository.MarkerRepository
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.ui.screens.bible.SplitReaderScreen
import com.adventdigital.hisword.ui.screens.bookmarks.PinsScreen
import com.adventdigital.hisword.ui.screens.devotions.DevotionsScreen
import com.adventdigital.hisword.ui.screens.history.HistoryScreen
import com.adventdigital.hisword.ui.screens.markers.BookmarksScreen
import com.adventdigital.hisword.ui.screens.markers.LabelManagerScreen
import com.adventdigital.hisword.ui.screens.notifications.NotificationCenterScreen
import com.adventdigital.hisword.ui.screens.readingplan.ReadingPlanScreen
import com.adventdigital.hisword.ui.screens.search.EngineSearchScreen
import com.adventdigital.hisword.ui.screens.settings.SettingsScreen
import com.adventdigital.hisword.ui.screens.songs.SongsScreen
import com.adventdigital.hisword.ui.screens.study.DictionaryScreen
import com.adventdigital.hisword.ui.screens.study.GenBookScreen
import com.adventdigital.hisword.ui.screens.study.ParallelPassagesScreen
import com.adventdigital.hisword.ui.screens.study.StudyHubScreen
import com.adventdigital.hisword.ui.screens.study.StudyPadScreen
import com.adventdigital.hisword.ui.screens.study.WordStudyScreen
import com.adventdigital.hisword.ui.screens.versions.ModuleCatalogScreen
import com.adventdigital.hisword.ui.widget.VotdWidgetManager
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class HomeScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { HomeScreenModel() }
        val state by screenModel.state.collectAsState()
        var selectedTab by remember { mutableStateOf(0) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("HisWord") },
                    actions = {
                        IconButton(onClick = { navigator.push(NotificationCenterScreen()) }) {
                            Icon(Icons.Filled.Notifications, contentDescription = "Notifications")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                )
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                        label = { Text("Home") },
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = "Bible") },
                        label = { Text("Bible") },
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; navigator.push(BibleReaderScreen()) },
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.Bookmark, contentDescription = "Bookmarks") },
                        label = { Text("Bookmarks") },
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2; navigator.push(BookmarksScreen()) },
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                        label = { Text("Search") },
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3; navigator.push(EngineSearchScreen()) },
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") },
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4; navigator.push(SettingsScreen()) },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Verse of the Day Card
                VerseOfTheDayCard(
                    votd = state.verseOfTheDay,
                    isLoading = state.isLoadingVotd,
                )

                // Reading Streak & Most-Read Books Card (PS.4)
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { navigator.push(HistoryScreen()) },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Reading Streak: ${state.streakDays} day${if (state.streakDays == 1) "" else "s"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = "History \u2192",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (state.mostReadBooks.isNotEmpty()) {
                            Text(
                                text = "Most read: " + state.mostReadBooks.take(3).joinToString(" · ") { "${it.bookName} (${it.readCount})" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        } else {
                            Text(
                                text = "Open any chapter to build your daily reading streak.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }

                // Quick Action Cards
                Text(
                    "Quick Access",
                    style = MaterialTheme.typography.titleMedium,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Continue\nReading",
                        subtitle = "Pick up where\nyou left off",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(BibleReaderScreen()) },
                    )
                    QuickActionCard(
                        title = "Reading\nPlans",
                        subtitle = "Stay on track",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(ReadingPlanScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Songs &\nHymns",
                        subtitle = "Browse hymnal",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(SongsScreen()) },
                    )
                    QuickActionCard(
                        title = "My\nBookmarks",
                        subtitle = "${state.bookmarkCount} saved",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(BookmarksScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Daily\nDevotion",
                        subtitle = "Today's reading",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(DevotionsScreen()) },
                    )
                    QuickActionCard(
                        title = "Study\nPad",
                        subtitle = "Research notes",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(StudyPadScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Word\nStudy",
                        subtitle = "Strong's lookup",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(WordStudyScreen()) },
                    )
                    QuickActionCard(
                        title = "Split\nReader",
                        subtitle = "Parallel versions",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(SplitReaderScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Labels &\nTopics",
                        subtitle = "Organize study",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(LabelManagerScreen()) },
                    )
                    QuickActionCard(
                        title = "Dictionaries &\nLexicons",
                        subtitle = "Browse SWORD dicts",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(DictionaryScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "General\nBooks",
                        subtitle = "SWORD classics & books",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(GenBookScreen()) },
                    )
                    QuickActionCard(
                        title = "Pins &\nProgress",
                        subtitle = "Up to 50 pins",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(PinsScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Study &\nReference Hub",
                        subtitle = "Memorize, Atlas, TSK, Stats",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(StudyHubScreen()) },
                    )
                    QuickActionCard(
                        title = "Module\nCatalog",
                        subtitle = "Download SWORD",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(ModuleCatalogScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Parallel\nPassages",
                        subtitle = "Gospel harmonies",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(ParallelPassagesScreen()) },
                    )
                    QuickActionCard(
                        title = "Reading\nHistory",
                        subtitle = "Recent chapters",
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(HistoryScreen()) },
                    )
                }

                // Sync status
                if (state.pendingSyncItems > 0) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    "Sync Pending",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    "${state.pendingSyncItems} items to sync",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            FilledTonalButton(onClick = { screenModel.syncNow() }) {
                                Text("Sync Now")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VerseOfTheDayCard(
    votd: VerseOfTheDay?,
    isLoading: Boolean,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Verse of the Day",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            } else if (votd != null) {
                Text(
                    text = "\u201C${votd.text}\u201D",
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "\u2014 ${votd.reference}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            } else {
                Text(
                    "\u201CFor God so loved the world that he gave his one and only Son, " +
                        "that whoever believes in him shall not perish but have eternal life.\u201D",
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "\u2014 John 3:16",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
fun QuickActionCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

data class HomeState(
    val verseOfTheDay: VerseOfTheDay? = null,
    val isLoadingVotd: Boolean = true,
    val bookmarkCount: Int = 0,
    val pendingSyncItems: Int = 0,
    val isLoggedIn: Boolean = false,
    val streakDays: Int = 0,
    val mostReadBooks: List<MostReadBookStat> = emptyList(),
)

class HomeScreenModel : ScreenModel, KoinComponent {

    private val api: ApiService by inject()
    private val authRepo: AuthRepository by inject()
    private val markerRepo: MarkerRepository by inject()
    private val syncManager: SyncManager by inject()
    private val historyRepo: HistoryRepository by inject()
    private val votdWidgetManager: VotdWidgetManager by inject()

    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state.asStateFlow()

    init {
        loadVerseOfTheDay()
        observeSync()
        observeAuth()
        observeBookmarks()
        loadReadingStats()
    }

    private fun loadReadingStats() {
        screenModelScope.launch {
            _state.value = _state.value.copy(
                streakDays = historyRepo.getCurrentStreakDays(),
                mostReadBooks = historyRepo.getMostReadBooks(5),
            )
        }
    }

    private fun observeBookmarks() {
        screenModelScope.launch {
            markerRepo.getMarkers(Marker.KIND_BOOKMARK).collect { bookmarks ->
                _state.value = _state.value.copy(bookmarkCount = bookmarks.size)
            }
        }
    }

    private fun loadVerseOfTheDay() {
        screenModelScope.launch {
            try {
                val votd = api.getVerseOfTheDay()
                votdWidgetManager.updateWidget(votd)
                _state.value = _state.value.copy(
                    verseOfTheDay = votd,
                    isLoadingVotd = false,
                )
            } catch (_: Exception) {
                _state.value = _state.value.copy(isLoadingVotd = false)
            }
        }
    }

    private fun observeSync() {
        screenModelScope.launch {
            syncManager.pendingCount.collect { count ->
                _state.value = _state.value.copy(pendingSyncItems = count)
            }
        }
    }

    private fun observeAuth() {
        screenModelScope.launch {
            authRepo.isLoggedIn().collect { loggedIn ->
                _state.value = _state.value.copy(isLoggedIn = loggedIn)
            }
        }
    }

    fun syncNow() {
        screenModelScope.launch {
            syncManager.fullSync()
        }
    }
}
