package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adventdigital.hisword.data.sword.osis.MorphologyDecoder

/**
 * Interactive Morphology Parse & Legend Dialog (Robinson's Greek & OSHM Hebrew).
 */
@Composable
fun MorphologyLegendDialog(
    morphCode: String,
    onDismiss: () -> Unit,
) {
    val parsed = remember(morphCode) { MorphologyDecoder.decode(morphCode) }
    var showLegend by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(parsed.shortCode, fontWeight = FontWeight.Bold)
                Text(
                    parsed.language,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(parsed.summary, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)

                if (parsed.features.isNotEmpty()) {
                    HorizontalDivider()
                    parsed.features.forEach { (label, value) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                HorizontalDivider()
                TextButton(onClick = { showLegend = !showLegend }) {
                    Text(if (showLegend) "Hide Morphology Legend" else "Show Morphology Code Legend")
                }

                if (showLegend) {
                    MorphologyDecoder.quickReferenceLegend.forEach { (code, desc) ->
                        Column {
                            Text(code, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
