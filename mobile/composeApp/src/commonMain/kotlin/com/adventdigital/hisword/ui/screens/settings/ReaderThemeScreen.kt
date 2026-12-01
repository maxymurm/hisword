package com.adventdigital.hisword.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.russhwolf.settings.Settings
import com.adventdigital.hisword.data.sword.SwordManager
import com.adventdigital.hisword.ui.theme.*
import org.koin.compose.koinInject

/**
 * Reader Theme & Typography Studio + SWORD Display & Default Lexicon Configuration.
 */
class ReaderThemeScreen(
    private val moduleKey: String? = null,
) : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settings: Settings = koinInject()
        val swordManager: SwordManager = koinInject()
        var prefs by remember { mutableStateOf(ReaderPreferencesStore.load(settings, moduleKey)) }
        var perModuleEnabled by remember {
            mutableStateOf(
                !moduleKey.isNullOrBlank() && settings.getBoolean("module_pref_${moduleKey}_enabled", false),
            )
        }
        val dictModules = remember { swordManager.getDictionaryModules().keys.sorted() }

        fun update(transform: (ReaderPreferences) -> ReaderPreferences) {
            val next = transform(prefs)
            prefs = next
            ReaderPreferencesStore.save(settings, next, if (perModuleEnabled) moduleKey else null)
        }

        var rgbPickerTarget by remember { mutableStateOf<String?>(null) }
        val customColorSwatches = listOf(
            0xFFF8FAF0, 0xFFF5ECD7, 0xFFFFFFFF, 0xFF1A1C19, 0xFF000000, 0xFF0F172A, 0xFF0D1F17, 0xFF2D1B2E,
        )
        val textColorSwatches = listOf(
            0xFF1A1C19, 0xFF3E2723, 0xFFE2E3DD, 0xFFFFFFFF, 0xFFDCEEE2, 0xFFE2E8F0, 0xFFFFF8E1,
        )

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Reader Theme & Display") },
                    navigationIcon = {
                        TextButton(onClick = { navigator.pop() }) { Text("\u2190") }
                    },
                    actions = {
                        TextButton(onClick = { prefs = ReaderPreferencesStore.reset(settings) }) {
                            Text("Reset")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                )
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Live Scripture Preview
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(prefs.effectiveBgColor)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                            .padding(horizontal = prefs.marginDp.dp, vertical = 16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "John 3:16 — Live Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = prefs.effectiveVerseNumColor,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "16 For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life.",
                                fontSize = prefs.fontSize.sp,
                                lineHeight = (prefs.fontSize * prefs.lineSpacing).sp,
                                fontFamily = prefs.fontOption.toFontFamily(),
                                textAlign = prefs.textAlign.toCompose(),
                                color = if (prefs.showRedLetter) prefs.effectiveRedLetterColor else prefs.effectiveTextColor,
                            )
                        }
                    }
                }

                // Per-module override switch
                if (!moduleKey.isNullOrBlank()) {
                    item {
                        ListItem(
                            headlineContent = { Text("Per-Module Override ($moduleKey)") },
                            supportingContent = { Text("Save font & SWORD display toggles specifically for $moduleKey") },
                            trailingContent = {
                                Switch(
                                    checked = perModuleEnabled,
                                    onCheckedChange = { enabled ->
                                        perModuleEnabled = enabled
                                        settings.putBoolean("module_pref_${moduleKey}_enabled", enabled)
                                        ReaderPreferencesStore.save(settings, prefs, if (enabled) moduleKey else null)
                                    },
                                )
                            },
                        )
                    }
                }

                // 6 Theme Presets
                item {
                    Text("Reader Theme Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ReaderThemePreset.entries) { preset ->
                            FilterChip(
                                selected = !prefs.useCustomColors && prefs.preset == preset,
                                onClick = { update { it.copy(preset = preset, useCustomColors = false) } },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.bgArgb))
                                            .border(1.dp, Color(preset.verseNumberArgb), CircleShape),
                                    )
                                },
                                label = { Text(preset.label) },
                            )
                        }
                    }
                }

                // Custom Background / Text Colors
                item {
                    Text("Custom Colors", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Background", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        customColorSwatches.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (prefs.useCustomColors && prefs.customBgArgb == argb) 3.dp else 1.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                    )
                                    .clickable { update { it.copy(useCustomColors = true, customBgArgb = argb) } },
                            )
                        }
                    }
                    Text("Text", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        textColorSwatches.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (prefs.useCustomColors && prefs.customTextArgb == argb) 3.dp else 1.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape,
                                    )
                                    .clickable { update { it.copy(useCustomColors = true, customTextArgb = argb) } },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Custom RGB Color Pickers (Day & Night)", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        val targets = listOf(
                            "day_bg" to "Day BG",
                            "day_text" to "Day Text",
                            "day_vnum" to "Verse #",
                            "day_red" to "Red Letter",
                            "sel_bg" to "Selected BG",
                            "night_bg" to "Night BG",
                            "night_text" to "Night Text",
                        )
                        items(targets) { (key, label) ->
                            OutlinedButton(
                                onClick = { rgbPickerTarget = key },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }

                // Typography Controls
                item {
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Text("Typography & Layout", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))

                    Text("Font Family", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        ReaderFontOption.entries.forEach { opt ->
                            FilterChip(
                                selected = prefs.fontOption == opt,
                                onClick = { update { it.copy(fontOption = opt) } },
                                label = { Text(opt.label) },
                            )
                        }
                    }

                    Text("Text Alignment", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                        ReaderTextAlign.entries.forEach { align ->
                            FilterChip(
                                selected = prefs.textAlign == align,
                                onClick = { update { it.copy(textAlign = align) } },
                                label = { Text(align.label) },
                            )
                        }
                    }

                    Text("Font Size: ${prefs.fontSize}sp", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.fontSize.toFloat(),
                        onValueChange = { v -> update { it.copy(fontSize = v.toInt()) } },
                        valueRange = 12f..32f,
                    )

                    Text("Line Spacing: ${(prefs.lineSpacing * 10).toInt() / 10.0}×", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.lineSpacing,
                        onValueChange = { v -> update { it.copy(lineSpacing = v) } },
                        valueRange = 1.1f..2.5f,
                    )

                    Text("Horizontal Margins: ${prefs.marginDp}dp", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = prefs.marginDp.toFloat(),
                        onValueChange = { v -> update { it.copy(marginDp = v.toInt()) } },
                        valueRange = 0f..48f,
                    )
                }

                // SWORD Text Display & Device Toggles
                item {
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Text("SWORD Display & Reading Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                item { ToggleRow("Bold Text", "Render scripture body in bold weight", prefs.boldText) { v -> update { it.copy(boldText = v) } } }
                item { ToggleRow("Show Verse Numbers", "Hide for distraction-free reading", prefs.showVerseNumbers) { v -> update { it.copy(showVerseNumbers = v) } } }
                item { ToggleRow("Bottom Reader Toolbar", "Move navigation controls closer to thumb", prefs.bottomToolbar) { v -> update { it.copy(bottomToolbar = v) } } }
                item { ToggleRow("Paragraph Mode", "Flow verses into continuous paragraphs", prefs.paragraphMode) { v -> update { it.copy(paragraphMode = v) } } }
                item { ToggleRow("Keep Screen On", "Prevent screen auto-sleep while reading", prefs.keepScreenOn) { v -> update { it.copy(keepScreenOn = v) } } }
                item { ToggleRow("Auto-Dictionary Mode", "Analyze selected verses against installed dictionaries", prefs.autoDictionaryAnalyze) { v -> update { it.copy(autoDictionaryAnalyze = v) } } }
                item { ToggleRow("Alphabetical Book Sort", "Sort books A–Z in Goto and Search filters", prefs.alphabeticBookSort) { v -> update { it.copy(alphabeticBookSort = v) } } }
                item { ToggleRow("Tap to Edit Note", "Tap note text to begin editing immediately", prefs.tapToEditNote) { v -> update { it.copy(tapToEditNote = v) } } }

                // Copy & Share Defaults + Hardware Keys (AndroidBible settings_copy_share & settings_usage)
                item {
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Text("Copy, Share & Hardware Keys", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                item { ToggleRow("Copy with Verse Numbers", "Include verse numbers on multi-verse copy/share", prefs.copyWithVerseNumbers) { v -> update { it.copy(copyWithVerseNumbers = v) } } }
                item { ToggleRow("Copy with Version Name", "Append translation name (e.g. KJV)", prefs.copyWithVersionName) { v -> update { it.copy(copyWithVersionName = v) } } }
                item { ToggleRow("Copy with Share URL", "Append hisword.app deep-link URL", prefs.copyWithShareUrl) { v -> update { it.copy(copyWithShareUrl = v) } } }
                item {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text("Volume Button Navigation", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                            items(VolumeNavMode.entries) { mode ->
                                FilterChip(
                                    selected = prefs.volumeButtonNavigation == mode,
                                    onClick = { update { it.copy(volumeButtonNavigation = mode) } },
                                    label = { Text(mode.label) },
                                )
                            }
                        }
                    }
                }
                item { ToggleRow("Red Letters", "Highlight Words of Christ in red", prefs.showRedLetter) { v -> update { it.copy(showRedLetter = v) } } }
                item { ToggleRow("Strong's Numbers", "Show clickable H/G lexical numbers", prefs.showStrongs) { v -> update { it.copy(showStrongs = v) } } }
                item { ToggleRow("Morphology Codes", "Show clickable Robinson/OSHM grammar tags", prefs.showMorph) { v -> update { it.copy(showMorph = v) } } }
                item { ToggleRow("Footnotes", "Show inline footnote chips", prefs.showFootnotes) { v -> update { it.copy(showFootnotes = v) } } }
                item { ToggleRow("Cross-References", "Show inline cross-reference chips", prefs.showCrossRefs) { v -> update { it.copy(showCrossRefs = v) } } }
                item { ToggleRow("Section Headings", "Canonical Psalm titles are always preserved", prefs.showHeadings) { v -> update { it.copy(showHeadings = v) } } }
                item { ToggleRow("Glosses / Ruby", "Show interlinear word glosses", prefs.showGlosses) { v -> update { it.copy(showGlosses = v) } } }
                item { ToggleRow("Hide Hebrew Vowel Points", "Strip Niqqud vowel marks", prefs.stripHebrewVowelPoints) { v -> update { it.copy(stripHebrewVowelPoints = v) } } }
                item { ToggleRow("Hide Hebrew Cantillation", "Strip Ta'amim cantillation marks", prefs.stripHebrewCantillation) { v -> update { it.copy(stripHebrewCantillation = v) } } }
                item { ToggleRow("Hide Greek Accents", "Strip polytonic Greek diacritics", prefs.stripGreekAccents) { v -> update { it.copy(stripGreekAccents = v) } } }

                // AndBible Advanced Display, E-Ink, Sensors & Custom CSS/Fonts (AN.8)
                item {
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    Text("Advanced Display, E-Ink & Sensors", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                item {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text("Strong's Display Mode", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                            items(com.adventdigital.hisword.ui.theme.StrongsDisplayMode.entries) { m ->
                                FilterChip(
                                    selected = prefs.strongsDisplayMode == m,
                                    onClick = { update { it.copy(strongsDisplayMode = m, showStrongs = m != com.adventdigital.hisword.ui.theme.StrongsDisplayMode.HIDDEN_CLICKABLE) } },
                                    label = { Text(m.label) },
                                )
                            }
                        }
                    }
                }
                item { ToggleRow("Italicize Non-Strong's Words", "Highlight translator-supplied words lacking Strong's", prefs.nonStrongsWordItalic) { v -> update { it.copy(nonStrongsWordItalic = v) } } }
                item { ToggleRow("Inline Footnotes", "Render footnotes directly inside scripture text", prefs.showFootNotesInline) { v -> update { it.copy(showFootNotesInline = v) } } }
                item { ToggleRow("Expand Cross-References", "Show cross-reference lists expanded inline", prefs.expandXrefs) { v -> update { it.copy(expandXrefs = v) } } }
                item { ToggleRow("Show Non-Canonical Headings", "Include translator section headings", prefs.showNonCanonical) { v -> update { it.copy(showNonCanonical = v) } } }
                item { ToggleRow("Italicize Non-Canonical Text", "Distinguish non-canonical additions in italics", prefs.makeNonCanonicalItalic) { v -> update { it.copy(makeNonCanonicalItalic = v) } } }
                item { ToggleRow("Show MyNotes Indicators", "Display inline note markers in Bible text", prefs.showMyNotes) { v -> update { it.copy(showMyNotes = v) } } }
                item { ToggleRow("E-Ink Monochrome Mode", "Pure high-contrast black-on-white palette for e-ink screens", prefs.eInkMonochromeMode) { v -> update { it.copy(eInkMonochromeMode = v) } } }
                item { ToggleRow("Disable Animations", "Reduce motion for e-ink displays & accessibility", prefs.disableAnimations) { v -> update { it.copy(disableAnimations = v) } } }
                item { ToggleRow("Continuous Multi-Chapter Scroll", "Auto-advance smoothly across chapter boundaries", prefs.continuousScroll) { v -> update { it.copy(continuousScroll = v) } } }
                item { ToggleRow("Tilt-to-Scroll Sensor", "Scroll smoothly by tilting device forward/back", prefs.tiltToScroll) { v -> update { it.copy(tiltToScroll = v) } } }
                item { ToggleRow("Ambient Light Auto-Night Mode", "Switch Day/Night automatically using light sensor", prefs.ambientLightAutoNight) { v -> update { it.copy(ambientLightAutoNight = v) } } }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Global Accessibility Font Scale: ${prefs.globalFontScalePercent}%", style = MaterialTheme.typography.labelMedium)
                        Slider(
                            value = prefs.globalFontScalePercent.toFloat(),
                            onValueChange = { v -> update { it.copy(globalFontScalePercent = v.toInt()) } },
                            valueRange = 50f..500f,
                        )
                        Text("Day Paper Texture Noise: ${prefs.dayPaperNoise}% · Top Margin: ${prefs.topMarginDp}dp", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = prefs.dayPaperNoise.toFloat(),
                            onValueChange = { v -> update { it.copy(dayPaperNoise = v.toInt()) } },
                            valueRange = 0f..100f,
                        )
                        val pickFont = com.adventdigital.hisword.util.rememberFilePickerLauncher(
                            mimeTypes = arrayOf("font/ttf", "font/otf", "application/octet-stream", "*/*"),
                        ) { fileName, _ ->
                            update { it.copy(customFontPath = fileName) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { pickFont() }) {
                                Text(if (prefs.customFontPath.isBlank()) "Import Custom .TTF/.OTF Font" else "Font: ${prefs.customFontPath}")
                            }
                            if (prefs.customFontPath.isNotBlank()) {
                                TextButton(onClick = { update { it.copy(customFontPath = "") } }) { Text("Clear") }
                            }
                        }
                        OutlinedTextField(
                            value = prefs.customCss,
                            onValueChange = { v -> update { it.copy(customCss = v) } },
                            label = { Text("Custom Reader CSS (optional)") },
                            placeholder = { Text(".verse { letter-spacing: 0.02em; }") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Default Study Lexicons
                if (dictModules.isNotEmpty()) {
                    item {
                        HorizontalDivider()
                        Spacer(Modifier.height(8.dp))
                        Text("Default Study Lexicons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("Greek Strong's: ${prefs.defaultGreekStrongs}", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            items(dictModules) { key ->
                                FilterChip(
                                    selected = prefs.defaultGreekStrongs.equals(key, ignoreCase = true),
                                    onClick = { update { it.copy(defaultGreekStrongs = key) } },
                                    label = { Text(key) },
                                )
                            }
                        }
                        Text("Hebrew Strong's: ${prefs.defaultHebrewStrongs}", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            items(dictModules) { key ->
                                FilterChip(
                                    selected = prefs.defaultHebrewStrongs.equals(key, ignoreCase = true),
                                    onClick = { update { it.copy(defaultHebrewStrongs = key) } },
                                    label = { Text(key) },
                                )
                            }
                        }
                        Text("Greek Morphology: ${prefs.defaultGreekMorph}", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                            items(dictModules) { key ->
                                FilterChip(
                                    selected = prefs.defaultGreekMorph.equals(key, ignoreCase = true),
                                    onClick = { update { it.copy(defaultGreekMorph = key) } },
                                    label = { Text(key) },
                                )
                            }
                        }
                    }
                }
            }
        }

        rgbPickerTarget?.let { target ->
            val initialArgb = when (target) {
                "day_bg" -> prefs.customBgArgb
                "day_text" -> prefs.customTextArgb
                "day_vnum" -> prefs.customVerseNumArgb
                "day_red" -> prefs.customRedLetterArgb
                "sel_bg" -> prefs.customSelectedVerseBgArgb
                "night_bg" -> prefs.nightBgArgb
                else -> prefs.nightTextArgb
            }
            RgbColorPickerDialog(
                title = "Pick Custom Color",
                initialArgb = initialArgb,
                onApply = { chosen ->
                    update { p ->
                        when (target) {
                            "day_bg" -> p.copy(useCustomColors = true, customBgArgb = chosen)
                            "day_text" -> p.copy(useCustomColors = true, customTextArgb = chosen)
                            "day_vnum" -> p.copy(useCustomColors = true, customVerseNumArgb = chosen)
                            "day_red" -> p.copy(useCustomColors = true, customRedLetterArgb = chosen)
                            "sel_bg" -> p.copy(customSelectedVerseBgArgb = chosen)
                            "night_bg" -> p.copy(useCustomColors = true, nightBgArgb = chosen)
                            else -> p.copy(useCustomColors = true, nightTextArgb = chosen)
                        }
                    }
                    rgbPickerTarget = null
                },
                onDismiss = { rgbPickerTarget = null },
            )
        }
    }
}

@Composable
fun RgbColorPickerDialog(
    title: String,
    initialArgb: Long,
    onApply: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var r by remember { mutableStateOf(((initialArgb shr 16) and 0xFF).toFloat()) }
    var g by remember { mutableStateOf(((initialArgb shr 8) and 0xFF).toFloat()) }
    var b by remember { mutableStateOf((initialArgb and 0xFF).toFloat()) }
    val alpha = ((initialArgb shr 24) and 0xFF).let { if (it == 0L) 0xFFL else it }
    val previewArgb = (alpha shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(previewArgb))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
                )
                Text("Red: ${r.toInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(value = r, onValueChange = { r = it }, valueRange = 0f..255f)
                Text("Green: ${g.toInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(value = g, onValueChange = { g = it }, valueRange = 0f..255f)
                Text("Blue: ${b.toInt()}", style = MaterialTheme.typography.labelSmall)
                Slider(value = b, onValueChange = { b = it }, valueRange = 0f..255f)
            }
        },
        confirmButton = {
            Button(onClick = { onApply(previewArgb) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
    )
}
