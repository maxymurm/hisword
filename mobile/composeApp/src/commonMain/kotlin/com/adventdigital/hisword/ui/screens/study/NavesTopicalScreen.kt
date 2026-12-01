package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.adventdigital.hisword.data.repository.SwordBibleReader
import com.adventdigital.hisword.ui.screens.bible.BibleReaderScreen
import com.adventdigital.hisword.util.Ari

data class TopicalEntry(
    val topic: String,
    val category: String,
    val summary: String,
    val references: List<Triple<String, Int, Int>>, // (OSIS, chapter, verse)
)

object NavesTopicalBible {
    val entries: List<TopicalEntry> = listOf(
        TopicalEntry("Grace", "Salvation", "Unmerited favor and empowering kindness of God toward humanity.", listOf(Triple("Eph", 2, 8), Triple("Rom", 3, 24), Triple("2Cor", 12, 9), Triple("Titus", 2, 11), Triple("John", 1, 14))),
        TopicalEntry("Faith", "Christian Life", "Trust, assurance, and active reliance upon God and His promises.", listOf(Triple("Heb", 11, 1), Triple("Rom", 10, 17), Triple("Gal", 2, 20), Triple("Jas", 2, 17), Triple("Hab", 2, 4))),
        TopicalEntry("Love (Agape)", "Character of God", "Self-giving covenant love defining God's nature and the greatest commandment.", listOf(Triple("1John", 4, 8), Triple("1Cor", 13, 4), Triple("John", 3, 16), Triple("Rom", 8, 38), Triple("Matt", 22, 37))),
        TopicalEntry("Prayer", "Worship", "Communion, petition, thanksgiving, and intercession with God.", listOf(Triple("Phil", 4, 6), Triple("Matt", 6, 9), Triple("1Thess", 5, 17), Triple("Jas", 5, 16), Triple("Ps", 145, 18))),
        TopicalEntry("Salvation", "Salvation", "Deliverance from sin and death through Jesus Christ.", listOf(Triple("Acts", 4, 12), Triple("Rom", 10, 9), Triple("John", 14, 6), Triple("Ps", 62, 1), Triple("Isa", 12, 2))),
        TopicalEntry("Creation", "Theology", "God's sovereign creation of heaven, earth, and life by His Word.", listOf(Triple("Gen", 1, 1), Triple("Ps", 19, 1), Triple("John", 1, 3), Triple("Col", 1, 16), Triple("Rev", 4, 11))),
        TopicalEntry("Covenant", "Redemption", "God's binding promises to Noah, Abraham, Israel, David, and the New Covenant in Christ.", listOf(Triple("Gen", 9, 13), Triple("Gen", 12, 2), Triple("Jer", 31, 31), Triple("Luke", 22, 20), Triple("Heb", 8, 6))),
        TopicalEntry("Holy Spirit", "Theology", "The Comforter, Teacher, and Sanctifier indwelling believers.", listOf(Triple("John", 14, 26), Triple("Acts", 1, 8), Triple("Rom", 8, 26), Triple("Gal", 5, 22), Triple("Joel", 2, 28))),
        TopicalEntry("Forgiveness", "Grace", "Pardon of sin by God and the call to forgive others.", listOf(Triple("1John", 1, 9), Triple("Ps", 103, 12), Triple("Eph", 4, 32), Triple("Col", 3, 13), Triple("Matt", 6, 14))),
        TopicalEntry("Wisdom", "Wisdom", "Reverence for the LORD leading to discernment and righteous living.", listOf(Triple("Prov", 1, 7), Triple("Prov", 3, 5), Triple("Jas", 1, 5), Triple("Jas", 3, 17), Triple("1Cor", 1, 24))),
        TopicalEntry("Peace", "Christian Life", "Shalom — wholeness and tranquility guarded by Christ.", listOf(Triple("John", 14, 27), Triple("Isa", 26, 3), Triple("Phil", 4, 7), Triple("Rom", 5, 1), Triple("Num", 6, 26))),
        TopicalEntry("Sabbath & Rest", "Worship", "God's appointed seventh-day rest and spiritual rest in Christ.", listOf(Triple("Gen", 2, 2), Triple("Exod", 20, 8), Triple("Isa", 58, 13), Triple("Mark", 2, 27), Triple("Heb", 4, 9))),
        TopicalEntry("Resurrection & Second Coming", "Prophecy", "The blessed hope of Christ's return and the resurrection of the righteous.", listOf(Triple("1Cor", 15, 51), Triple("1Thess", 4, 16), Triple("John", 11, 25), Triple("John", 14, 1), Triple("Rev", 21, 4))),
        TopicalEntry("Scripture & Word of God", "Revelation", "Divine inspiration, authority, and sufficiency of the Bible.", listOf(Triple("2Tim", 3, 16), Triple("Ps", 119, 105), Triple("Heb", 4, 12), Triple("Isa", 40, 8), Triple("2Pet", 1, 21))),
    )

    fun search(query: String): List<TopicalEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        return entries.filter {
            it.topic.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.summary.lowercase().contains(q)
        }
    }
}

/**
 * Nave's Topical Bible browser screen (PS.9).
 */
class NavesTopicalScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var query by remember { mutableStateOf("") }
        val filtered = remember(query) { NavesTopicalBible.search(query) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Nave's Topical Bible") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter topics (e.g. Grace, Faith, Covenant)...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                )

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.topic }) { entry ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(entry.topic, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(entry.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(entry.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    entry.references.forEach { (osis, ch, v) ->
                                        AssistChip(
                                            onClick = {
                                                val bookId = SwordBibleReader.bookIdForOsis(osis) ?: return@AssistChip
                                                navigator.push(BibleReaderScreen(initialAri = Ari.encode(bookId, ch, v)))
                                            },
                                            label = { Text("$osis $ch:$v") },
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
