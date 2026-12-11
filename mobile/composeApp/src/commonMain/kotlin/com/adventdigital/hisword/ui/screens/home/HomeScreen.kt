package com.adventdigital.hisword.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adventdigital.hisword.ui.layout.AdaptiveTabItem
import com.adventdigital.hisword.ui.layout.AdaptiveVerticalTabBar
import com.adventdigital.hisword.ui.layout.LocalAdaptiveLayout
import com.adventdigital.hisword.ui.layout.ReadableContentContainer
import com.adventdigital.hisword.ui.layout.ReadableWidth
import com.adventdigital.hisword.ui.layout.SideEdge
import com.adventdigital.hisword.ui.theme.AntiqueGold
import com.adventdigital.hisword.ui.theme.AppThemeState
import com.adventdigital.hisword.ui.theme.ThemeMode
import com.adventdigital.hisword.ui.theme.sanctuarySerifFont
import com.russhwolf.settings.Settings
import org.koin.compose.koinInject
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
        val settings: Settings = koinInject()
        val clipboardManager = LocalClipboardManager.current
        val themeMode by AppThemeState.themeMode.collectAsState()
        val systemDark = isSystemInDarkTheme()
        val isDarkUi = when (themeMode) {
            ThemeMode.DARK, ThemeMode.NIGHT, ThemeMode.AMOLED -> true
            ThemeMode.LIGHT, ThemeMode.SEPIA -> false
            ThemeMode.SYSTEM -> systemDark
        }
        val serifFont = sanctuarySerifFont()
        val layout = LocalAdaptiveLayout.current
        var selectedTab by remember { mutableStateOf(0) }

        val tabItems = remember {
            listOf(
                AdaptiveTabItem(0, "Home", Icons.Filled.Home),
                AdaptiveTabItem(1, "Bible", Icons.AutoMirrored.Filled.MenuBook),
                AdaptiveTabItem(2, "Bookmarks", Icons.Filled.Bookmark),
                AdaptiveTabItem(3, "Search", Icons.Filled.Search),
                AdaptiveTabItem(4, "Settings", Icons.Filled.Settings),
            )
        }
        val onSelectTab: (Int) -> Unit = { idx ->
            selectedTab = idx
            when (idx) {
                1 -> navigator.push(BibleReaderScreen())
                2 -> navigator.push(BookmarksScreen())
                3 -> navigator.push(EngineSearchScreen())
                4 -> navigator.push(SettingsScreen())
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (layout.sideTabEdge == SideEdge.LEADING) {
                AdaptiveVerticalTabBar(
                    items = tabItems,
                    selectedId = selectedTab,
                    onSelect = onSelectTab,
                    layout = layout,
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF14532D), Color(0xFF1D6B3C)),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE6B8),
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            Text(
                                text = "HisWord",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = serifFont,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp,
                                ),
                                color = if (isDarkUi) Color(0xFF6EE7B7) else Color(0xFF14532D),
                            )
                        }
                    },
                    actions = {
                        FilledTonalIconButton(
                            onClick = { AppThemeState.toggleDarkLight(isDarkUi, settings) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        ) {
                            Icon(
                                imageVector = if (isDarkUi) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isDarkUi) "Switch to Ivory Light" else "Switch to Obsidian Dark",
                                tint = if (isDarkUi) Color(0xFFF3C677) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        FilledTonalIconButton(
                            onClick = { navigator.push(NotificationCenterScreen()) },
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                        ) {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            },
            bottomBar = {
                // Floating Editorial Sanctuary Pill Dock (compact phones & narrow Split View only)
                if (!layout.usesVerticalTabBar) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f))
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            modifier = Modifier.widthIn(max = ReadableWidth.Pill).fillMaxWidth(),
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 8.dp,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                tabItems.forEach { item ->
                                    val active = selectedTab == item.id
                                    Surface(
                                        onClick = { onSelectTab(item.id) },
                                        shape = RoundedCornerShape(20.dp),
                                        color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = item.label,
                                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(21.dp),
                                            )
                                            Text(
                                                text = item.label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter,
            ) {
                ReadableContentContainer(
                    maxWidth = ReadableWidth.Content,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                // Editorial Sanctuary Hero Strip (matches Web's luxury header + CTAs)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SCRIPTURE SANCTUARY · OFFLINE-FIRST SWORD ENGINE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                        ),
                        color = if (isDarkUi) Color(0xFFE6B566) else AntiqueGold,
                    )
                    Text(
                        text = "Read, listen, and study Scripture in Greek, Hebrew, and 1,000+ SWORD editions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { navigator.push(BibleReaderScreen()) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF14532D),
                                contentColor = Color(0xFFFAF8F3),
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text("Open Reader", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        OutlinedButton(
                            onClick = { navigator.push(ModuleCatalogScreen()) },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        ) {
                            Text("Library", fontWeight = FontWeight.Medium)
                        }
                    }
                }

                // Luminous Verse of the Day Hero Card
                VerseOfTheDayCard(
                    votd = state.verseOfTheDay,
                    isLoading = state.isLoadingVotd,
                    serifFont = serifFont,
                    onReadClick = { navigator.push(BibleReaderScreen()) },
                    onCopyClick = { text -> clipboardManager.setText(AnnotatedString(text)) },
                )

                // Reading Streak & Most-Read Books Card (PS.4)
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { navigator.push(HistoryScreen()) },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${state.streakDays}-Day Reading Streak",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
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
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Text(
                                    text = "Open any chapter to build your daily reading rhythm.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Quick Action Bento Grid
                Text(
                    "Study & Explore",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Continue Reading",
                        subtitle = "Pick up where you left off",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        accent = Color(0xFF14532D),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(BibleReaderScreen()) },
                    )
                    QuickActionCard(
                        title = "Reading Plans",
                        subtitle = "Daily guided schedules",
                        icon = Icons.Rounded.CalendarMonth,
                        accent = Color(0xFF9A6B2F),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(ReadingPlanScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Songs & Hymns",
                        subtitle = "Classic hymnal & lyrics",
                        icon = Icons.Rounded.MusicNote,
                        accent = Color(0xFF6D28D9),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(SongsScreen()) },
                    )
                    QuickActionCard(
                        title = "My Bookmarks",
                        subtitle = "${state.bookmarkCount} saved passages",
                        icon = Icons.Rounded.Bookmark,
                        accent = Color(0xFFB45309),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(BookmarksScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Daily Devotion",
                        subtitle = "Morning & evening",
                        icon = Icons.Rounded.WbSunny,
                        accent = Color(0xFFD97706),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(DevotionsScreen()) },
                    )
                    QuickActionCard(
                        title = "Study Pad",
                        subtitle = "Research & verse links",
                        icon = Icons.Rounded.EditNote,
                        accent = Color(0xFF0F766E),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(StudyPadScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Word Study",
                        subtitle = "Strong's & morphology",
                        icon = Icons.Rounded.Translate,
                        accent = Color(0xFF1D4ED8),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(WordStudyScreen()) },
                    )
                    QuickActionCard(
                        title = "Split Reader",
                        subtitle = "Parallel translations",
                        icon = Icons.Rounded.ViewColumn,
                        accent = Color(0xFF0369A1),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(SplitReaderScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Labels & Topics",
                        subtitle = "Organize your study",
                        icon = Icons.Rounded.Label,
                        accent = Color(0xFF9333EA),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(LabelManagerScreen()) },
                    )
                    QuickActionCard(
                        title = "Dictionaries",
                        subtitle = "SWORD lexicons",
                        icon = Icons.Rounded.AutoStories,
                        accent = Color(0xFF047857),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(DictionaryScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "General Books",
                        subtitle = "Classics & confessions",
                        icon = Icons.AutoMirrored.Rounded.LibraryBooks,
                        accent = Color(0xFF7C2D12),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(GenBookScreen()) },
                    )
                    QuickActionCard(
                        title = "Pins & Progress",
                        subtitle = "Quick-jump bookmarks",
                        icon = Icons.Rounded.PushPin,
                        accent = Color(0xFFBE123C),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(PinsScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Study Hub",
                        subtitle = "Xiphos, Ezra, Atlas, TSK",
                        icon = Icons.Rounded.Hub,
                        accent = Color(0xFF4338CA),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(StudyHubScreen()) },
                    )
                    QuickActionCard(
                        title = "Module Catalog",
                        subtitle = "CrossWire SWORD library",
                        icon = Icons.Rounded.CloudDownload,
                        accent = Color(0xFF15803D),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(ModuleCatalogScreen()) },
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    QuickActionCard(
                        title = "Parallel Passages",
                        subtitle = "Gospel harmonies",
                        icon = Icons.Rounded.CompareArrows,
                        accent = Color(0xFF0E7490),
                        modifier = Modifier.weight(1f),
                        onClick = { navigator.push(ParallelPassagesScreen()) },
                    )
                    QuickActionCard(
                        title = "Reading History",
                        subtitle = "Recent chapters",
                        icon = Icons.Rounded.History,
                        accent = Color(0xFF57534E),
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

            if (layout.sideTabEdge == SideEdge.TRAILING) {
                AdaptiveVerticalTabBar(
                    items = tabItems,
                    selectedId = selectedTab,
                    onSelect = onSelectTab,
                    layout = layout,
                )
            }
        }
    }
}

@Composable
fun VerseOfTheDayCard(
    votd: VerseOfTheDay?,
    isLoading: Boolean,
    serifFont: FontFamily = FontFamily.Serif,
    onReadClick: () -> Unit = {},
    onCopyClick: (String) -> Unit = {},
) {
    val verseText = votd?.text ?: "For God so loved the world that he gave his one and only Son, that whoever believes in him shall not perish but have eternal life."
    val verseRef = votd?.reference ?: "John 3:16"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, Color(0x28FFFFFF)),
        shadowElevation = 8.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF0A321C),
                            Color(0xFF14532D),
                            Color(0xFF1B6439),
                        ),
                    ),
                )
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x30E6B566),
                            Color.Transparent,
                        ),
                        center = Offset(860f, 80f),
                        radius = 480f,
                    ),
                )
                .padding(22.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0x22FFFFFF),
                    border = BorderStroke(0.5.dp, Color(0x44FDE6B8)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF3C677)),
                        )
                        Text(
                            text = "VERSE OF THE DAY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                            ),
                            color = Color(0xFFFDE6B8),
                        )
                    }
                }

                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color(0xFFFDE6B8),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        text = "\u201C$verseText\u201D",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = serifFont,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Normal,
                            lineHeight = 29.sp,
                        ),
                        color = Color(0xFFFAF8F3),
                    )

                    HorizontalDivider(color = Color(0x24FFFFFF), thickness = 0.5.dp)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = verseRef,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = serifFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = Color(0xFFF3C677),
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = onReadClick,
                                shape = CircleShape,
                                color = Color(0xFFFAF8F3),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "Read Chapter",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF14532D),
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = Color(0xFF14532D),
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            }
                            Surface(
                                onClick = { onCopyClick("$verseText — $verseRef") },
                                shape = CircleShape,
                                color = Color(0x28FFFFFF),
                            ) {
                                Text(
                                    text = "Copy",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.AutoMirrored.Rounded.MenuBook,
    accent: Color = Color(0xFF14532D),
    onClick: () -> Unit = {},
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val displayAccent = if (isDark) {
        when (accent) {
            Color(0xFF14532D), Color(0xFF047857) -> Color(0xFF4ADE80)
            Color(0xFF9A6B2F), Color(0xFFB45309), Color(0xFFD97706) -> Color(0xFFF3C677)
            else -> Color(0xFF5EEAD4)
        }
    } else {
        accent
    }
    val serifFont = sanctuarySerifFont()

    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (isDark) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(displayAccent.copy(alpha = if (isDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = displayAccent,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = serifFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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
