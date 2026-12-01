package com.adventdigital.hisword.ui.screens.study

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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

data class BiblicalPlace(
    val name: String,
    val region: String,
    val coordinates: String,
    val significance: String,
    val references: List<Triple<String, Int, Int>>,
)

object BibleGeography {
    val places: List<BiblicalPlace> = listOf(
        BiblicalPlace("Jerusalem", "Judea", "31.7767° N, 35.2345° E", "City of David, Temple Mount, Crucifixion, Resurrection, and Pentecost.", listOf(Triple("2Sam", 5, 7), Triple("Ps", 122, 6), Triple("Luke", 19, 41), Triple("Acts", 2, 1))),
        BiblicalPlace("Bethlehem", "Judea", "31.7054° N, 35.2024° E", "Birthplace of King David and Jesus the Messiah ('House of Bread').", listOf(Triple("Mic", 5, 2), Triple("Ruth", 1, 19), Triple("Matt", 2, 1), Triple("Luke", 2, 4))),
        BiblicalPlace("Nazareth", "Galilee", "32.7019° N, 35.3035° E", "Childhood home of Jesus in lower Galilee.", listOf(Triple("Luke", 1, 26), Triple("Matt", 2, 23), Triple("Luke", 4, 16))),
        BiblicalPlace("Capernaum", "Galilee", "32.8803° N, 35.5753° E", "Headquarters of Jesus' Galilean ministry on the north shore of Galilee.", listOf(Triple("Matt", 4, 13), Triple("Mark", 2, 1), Triple("John", 6, 59))),
        BiblicalPlace("Sea of Galilee", "Galilee", "32.8231° N, 35.5831° E", "Freshwater lake where Jesus called disciples, calmed the storm, and walked on water.", listOf(Triple("Matt", 4, 18), Triple("Mark", 4, 39), Triple("John", 21, 1))),
        BiblicalPlace("Jordan River", "Israel / Jordan", "32.0000° N, 35.5500° E", "River crossed by Israel into Canaan and site of Jesus' baptism.", listOf(Triple("Josh", 3, 17), Triple("2Kgs", 5, 14), Triple("Matt", 3, 13))),
        BiblicalPlace("Mount Sinai (Horeb)", "Sinai Peninsula", "28.5392° N, 33.9749° E", "Where God revealed the Ten Commandments and Covenant to Moses.", listOf(Triple("Exod", 3, 1), Triple("Exod", 19, 20), Triple("1Kgs", 19, 8))),
        BiblicalPlace("Babylon", "Mesopotamia", "32.5364° N, 44.4208° E", "Capital of Nebuchadnezzar's empire and site of the 70-year Jewish exile.", listOf(Triple("Gen", 11, 9), Triple("Dan", 1, 1), Triple("Ps", 137, 1), Triple("Rev", 18, 2))),
        BiblicalPlace("Damascus", "Syria", "33.5138° N, 36.2765° E", "Ancient Syrian capital; road where Saul of Tarsus encountered the risen Christ.", listOf(Triple("Gen", 15, 2), Triple("Acts", 9, 3), Triple("Gal", 1, 17))),
        BiblicalPlace("Antioch (Syria)", "Syria", "36.2021° N, 36.1604° E", "Sending base for Paul's missionary journeys; disciples first called Christians here.", listOf(Triple("Acts", 11, 26), Triple("Acts", 13, 1))),
        BiblicalPlace("Ephesus", "Asia Minor", "37.9411° N, 27.3419° E", "Major hub of Paul's 3rd journey and recipient of Ephesians and Revelation's first letter.", listOf(Triple("Acts", 19, 1), Triple("Eph", 1, 1), Triple("Rev", 2, 1))),
        BiblicalPlace("Corinth", "Greece", "37.9058° N, 22.8802° E", "Bustling port city where Paul ministered 18 months and wrote 1–2 Corinthians.", listOf(Triple("Acts", 18, 1), Triple("1Cor", 1, 2))),
        BiblicalPlace("Rome", "Italy", "41.9028° N, 12.4964° E", "Imperial capital where Paul preached under house arrest and wrote Prison Epistles.", listOf(Triple("Acts", 28, 16), Triple("Rom", 1, 7))),
        BiblicalPlace("Patmos", "Aegean Sea", "37.3090° N, 26.5471° E", "Rocky island of John's exile where he received the Book of Revelation.", listOf(Triple("Rev", 1, 9))),
    )

    val regions: List<String> = listOf("All") + places.map { it.region }.distinct()
}

/**
 * Biblical Geography Atlas Screen (PS.9).
 */
class BibleGeographyScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        var selectedRegion by remember { mutableStateOf("All") }
        var search by remember { mutableStateOf("") }

        val filtered = remember(selectedRegion, search) {
            BibleGeography.places.filter { place ->
                val matchesRegion = selectedRegion == "All" || place.region == selectedRegion
                val matchesQuery = search.isBlank() ||
                    place.name.contains(search, ignoreCase = true) ||
                    place.significance.contains(search, ignoreCase = true)
                matchesRegion && matchesQuery
            }
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Bible Geography Atlas") },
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
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search cities, rivers, mountains...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(BibleGeography.regions) { region ->
                        FilterChip(
                            selected = selectedRegion == region,
                            onClick = { selectedRegion = region },
                            label = { Text(region) },
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.name }) { place ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(place.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(place.region, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(place.coordinates, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                Text(place.significance, style = MaterialTheme.typography.bodySmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    place.references.forEach { (osis, ch, v) ->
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
