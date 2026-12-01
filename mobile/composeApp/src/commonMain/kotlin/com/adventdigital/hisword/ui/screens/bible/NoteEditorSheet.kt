package com.adventdigital.hisword.ui.screens.bible

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adventdigital.hisword.util.Ari

/**
 * Rich selection-aware Markdown Note Editor bottom sheet (PS.10):
 * - Optional Note Title + Private/Public visibility toggle
 * - Selection-aware Markdown formatting: Bold, Italic, Heading, Bullet List, Numbered List, Blockquote
 * - Live Markdown Preview tab
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorSheet(
    ari: Int,
    initialText: String = "",
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val (bookId, chapter, verse) = Ari.decode(ari)
    val bookName = BibleReaderViewModel.getBookName(bookId)

    val parsedInitial = remember(initialText) {
        val lines = initialText.lines()
        if (lines.firstOrNull()?.startsWith("# ") == true && lines.size > 1) {
            lines.first().removePrefix("# ") to lines.drop(1).joinToString("\n").trimStart()
        } else {
            "" to initialText
        }
    }

    var title by remember { mutableStateOf(parsedInitial.first) }
    var isPublic by remember { mutableStateOf(false) }
    var bodyValue by remember { mutableStateOf(TextFieldValue(parsedInitial.second)) }
    val tapToEditEnabled = com.adventdigital.hisword.ui.theme.ReaderPreferencesStore.prefs.value.tapToEditNote
    var showPreview by remember { mutableStateOf(initialText.isNotBlank() && tapToEditEnabled) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun applyWrap(prefix: String, suffix: String = prefix) {
        val sel = bodyValue.selection
        val text = bodyValue.text
        val start = sel.min.coerceIn(0, text.length)
        val end = sel.max.coerceIn(start, text.length)
        val selected = if (end > start) text.substring(start, end) else "text"
        val replaced = text.substring(0, start) + prefix + selected + suffix + text.substring(end)
        val cursor = start + prefix.length + selected.length + suffix.length
        bodyValue = TextFieldValue(replaced, TextRange(cursor))
    }

    fun applyLinePrefix(linePrefix: String) {
        val text = bodyValue.text
        val pos = bodyValue.selection.start.coerceIn(0, text.length)
        val lineStart = text.lastIndexOf('\n', (pos - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val replaced = text.substring(0, lineStart) + linePrefix + text.substring(lineStart)
        bodyValue = TextFieldValue(replaced, TextRange(pos + linePrefix.length))
    }

    fun composeFinalMarkdown(): String {
        val body = bodyValue.text.trim()
        val header = title.trim().takeIf { it.isNotEmpty() }?.let { "# $it\n\n" }.orEmpty()
        val visibilityTag = if (isPublic) "\n\n<!-- visibility:public -->" else ""
        return (header + body + visibilityTag).trim()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .imePadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$bookName $chapter:$verse",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(
                        onClick = { onSave(composeFinalMarkdown()) },
                        enabled = bodyValue.text.isNotBlank() || title.isNotBlank(),
                    ) { Text("Save") }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Title + Public/Private visibility toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Note Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilterChip(
                    selected = isPublic,
                    onClick = { isPublic = !isPublic },
                    label = { Text(if (isPublic) "Public" else "Private") },
                )
            }

            Spacer(Modifier.height(8.dp))

            // Selection-aware Markdown toolbar
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarkdownToolbarButton("B") { applyWrap("**") }
                MarkdownToolbarButton("I") { applyWrap("*") }
                MarkdownToolbarButton("H") { applyLinePrefix("## ") }
                MarkdownToolbarButton("•") { applyLinePrefix("- ") }
                MarkdownToolbarButton("1.") { applyLinePrefix("1. ") }
                MarkdownToolbarButton("❝") { applyLinePrefix("> ") }
                Spacer(Modifier.width(8.dp))
                FilterChip(
                    selected = showPreview,
                    onClick = { showPreview = !showPreview },
                    label = { Text("Preview") },
                )
            }

            Spacer(Modifier.height(8.dp))

            if (showPreview) {
                val fullMd = composeFinalMarkdown()
                val detectedRefs = remember(fullMd) {
                    com.adventdigital.hisword.util.PassageReferenceParser.extractInlineReferences(fullMd)
                }
                val navigator = cafe.adriel.voyager.navigator.LocalNavigator.current
                Surface(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = renderMarkdown(fullMd),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (detectedRefs.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Detected Scripture References (tap to read)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                detectedRefs.distinctBy { it.ref.startAri }.forEach { item ->
                                    AssistChip(
                                        onClick = {
                                            onDismiss()
                                            navigator?.push(BibleReaderScreen(initialAri = item.ref.startAri))
                                        },
                                        label = { Text(item.ref.displayText) },
                                    )
                                }
                            }
                        }
                        if (tapToEditEnabled) {
                            OutlinedButton(onClick = { showPreview = false }) { Text("Tap to Edit Note") }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = bodyValue,
                    onValueChange = { bodyValue = it },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    label = { Text("Note (Markdown supported)") },
                    minLines = 8,
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun MarkdownToolbarButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.height(36.dp).widthIn(min = 38.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

internal fun renderMarkdown(input: String): AnnotatedString {
    return buildAnnotatedString {
        for (line in input.lines()) {
            when {
                line.startsWith("<!--") -> continue
                line.startsWith("## ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp)) {
                        append(line.removePrefix("## "))
                    }
                }
                line.startsWith("# ") -> {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp)) {
                        append(line.removePrefix("# "))
                    }
                }
                line.startsWith("> ") -> {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append("│ ")
                        appendInlineMarkdown(line.removePrefix("> "))
                    }
                }
                line.startsWith("- ") -> {
                    append("• ")
                    appendInlineMarkdown(line.removePrefix("- "))
                }
                else -> appendInlineMarkdown(line)
            }
            append("\n")
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(line: String) {
    var i = 0
    while (i < line.length) {
        when {
            line.startsWith("**", i) -> {
                val end = line.indexOf("**", i + 2)
                if (end > 0) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(line.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(line[i]); i++
                }
            }
            line[i] == '*' && (i + 1 < line.length && line[i + 1] != '*') -> {
                val end = line.indexOf('*', i + 1)
                if (end > 0) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(line.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(line[i]); i++
                }
            }
            else -> {
                append(line[i]); i++
            }
        }
    }
}
