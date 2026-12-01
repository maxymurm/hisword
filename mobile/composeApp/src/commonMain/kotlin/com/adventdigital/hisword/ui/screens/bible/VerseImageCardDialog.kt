package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.adventdigital.hisword.util.VerseCardTheme
import com.adventdigital.hisword.util.VerseImageCardRenderer

/**
 * Interactive Verse Image Card preview & theme picker dialog.
 */
@Composable
fun VerseImageCardDialog(
    verseText: String,
    reference: String,
    renderer: VerseImageCardRenderer,
    onDismiss: () -> Unit,
) {
    var selectedTheme by remember { mutableStateOf(VerseCardTheme.presets.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share Verse Card") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live gradient preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(selectedTheme.bgStartArgb),
                                    Color(selectedTheme.bgEndArgb),
                                ),
                            ),
                        )
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "\u201C$verseText\u201D",
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                            color = Color(selectedTheme.textArgb),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = reference,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(selectedTheme.accentArgb),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "HisWord",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(selectedTheme.accentArgb).copy(alpha = 0.7f),
                        )
                    }
                }

                // Theme swatches
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    VerseCardTheme.presets.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(preset.bgStartArgb), Color(preset.bgEndArgb)),
                                    ),
                                )
                                .border(
                                    width = if (preset.id == selectedTheme.id) 3.dp else 1.dp,
                                    color = if (preset.id == selectedTheme.id) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        Color.Gray.copy(alpha = 0.4f)
                                    },
                                    shape = CircleShape,
                                )
                                .clickable { selectedTheme = preset },
                        )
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
