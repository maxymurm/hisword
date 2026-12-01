package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adventdigital.hisword.util.VerseCardTheme
import com.adventdigital.hisword.util.VerseImageCardRenderer

private enum class CardAspect(val label: String, val ratio: Float) {
    SQUARE("1:1", 1f),
    STORY("9:16", 0.65f),
    WIDE("16:9", 1.55f),
}

private enum class CardFont(val label: String, val family: FontFamily) {
    SERIF("Serif", FontFamily.Serif),
    SANS("Sans", FontFamily.SansSerif),
    MONO("Mono", FontFamily.Monospace),
}

/**
 * Full Verse Image Studio — 6 gradients + 16 solid colors, Serif/Sans/Mono font selector,
 * font size slider, and 1:1 / 9:16 / 16:9 aspect ratio preview.
 */
@Composable
fun VerseImageCardDialog(
    verseText: String,
    reference: String,
    renderer: VerseImageCardRenderer,
    onDismiss: () -> Unit,
) {
    var selectedTheme by remember { mutableStateOf(VerseCardTheme.gradientPresets.first()) }
    var selectedAspect by remember { mutableStateOf(CardAspect.SQUARE) }
    var selectedFont by remember { mutableStateOf(CardFont.SERIF) }
    var fontSizeSp by remember { mutableStateOf(17f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verse Image Studio") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Live preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .aspectRatio(selectedAspect.ratio, matchHeightConstraintsFirst = true)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(selectedTheme.bgStartArgb),
                                    Color(selectedTheme.bgEndArgb),
                                ),
                            ),
                        )
                        .padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "\u201C$verseText\u201D",
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.35f).sp,
                            fontFamily = selectedFont.family,
                            color = Color(selectedTheme.textArgb),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = reference,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(selectedTheme.accentArgb),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "HisWord",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(selectedTheme.accentArgb).copy(alpha = 0.7f),
                        )
                    }
                }

                // Aspect ratio & Font selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CardAspect.entries.forEach { aspect ->
                        FilterChip(
                            selected = selectedAspect == aspect,
                            onClick = { selectedAspect = aspect },
                            label = { Text(aspect.label) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CardFont.entries.forEach { font ->
                        FilterChip(
                            selected = selectedFont == font,
                            onClick = { selectedFont = font },
                            label = { Text(font.label) },
                        )
                    }
                }

                // Font size slider
                Column {
                    Text("Text Size: ${fontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = fontSizeSp,
                        onValueChange = { fontSizeSp = it },
                        valueRange = 12f..26f,
                    )
                }

                // 6 Gradients
                Text("Gradients (6)", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VerseCardTheme.gradientPresets) { preset ->
                        SwatchCircle(preset, selectedTheme.id == preset.id) { selectedTheme = preset }
                    }
                }

                // 16 Solid Colors
                Text("Solid Colors (16)", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VerseCardTheme.solidPresets) { preset ->
                        SwatchCircle(preset, selectedTheme.id == preset.id) { selectedTheme = preset }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    renderer.renderAndShare(verseText, reference, selectedTheme)
                    onDismiss()
                },
            ) {
                Text("Share PNG")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun SwatchCircle(
    preset: VerseCardTheme,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(Color(preset.bgStartArgb), Color(preset.bgEndArgb)),
                ),
            )
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
    )
}
