package com.adventdigital.hisword.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ReaderThemePreset(
    val id: String,
    val label: String,
    val bgArgb: Long,
    val textArgb: Long,
    val verseNumberArgb: Long,
    val redLetterArgb: Long,
) {
    DEFAULT("default", "Default", 0xFFF8FAF0, 0xFF1A1C19, 0xFF1B5E20, 0xFFB71C1C),
    SEPIA("sepia", "Sepia", 0xFFF5ECD7, 0xFF3E2723, 0xFF6D4C41, 0xFFA52A2A),
    NIGHT("night", "Night", 0xFF1A1C19, 0xFFE2E3DD, 0xFF81C784, 0xFFEF9A9A),
    AMOLED("amoled", "AMOLED", 0xFF000000, 0xFFE8E8E2, 0xFFA5D6A7, 0xFFFF8A80),
    FOREST("forest", "Forest", 0xFF0D1F17, 0xFFDCEEE2, 0xFF6EE7B7, 0xFFFCA5A5),
    OCEAN("ocean", "Ocean", 0xFF0F172A, 0xFFE2E8F0, 0xFF7DD3FC, 0xFFFDA4AF),
}

enum class ReaderFontOption(val id: String, val label: String) {
    SYSTEM("default", "System Sans"),
    SERIF("serif", "Serif"),
    MONOSPACE("mono", "Monospace"),
    ;

    fun toFontFamily(): FontFamily = when (this) {
        SYSTEM -> FontFamily.Default
        SERIF -> FontFamily.Serif
        MONOSPACE -> FontFamily.Monospace
    }
}

enum class ReaderTextAlign(val id: String, val label: String) {
    START("start", "Left"),
    CENTER("center", "Center"),
    JUSTIFY("justify", "Justify"),
    ;

    fun toCompose(): TextAlign = when (this) {
        START -> TextAlign.Start
        CENTER -> TextAlign.Center
        JUSTIFY -> TextAlign.Justify
    }
}

data class ReaderPreferences(
    val preset: ReaderThemePreset = ReaderThemePreset.DEFAULT,
    val useCustomColors: Boolean = false,
    val customBgArgb: Long = ReaderThemePreset.DEFAULT.bgArgb,
    val customTextArgb: Long = ReaderThemePreset.DEFAULT.textArgb,
    val customVerseNumArgb: Long = ReaderThemePreset.DEFAULT.verseNumberArgb,
    val fontSize: Int = 16,
    val fontOption: ReaderFontOption = ReaderFontOption.SYSTEM,
    val lineSpacing: Float = 1.5f,
    val marginDp: Int = 16,
    val textAlign: ReaderTextAlign = ReaderTextAlign.START,
    val paragraphMode: Boolean = false,
    val keepScreenOn: Boolean = false,
    // SWORD display toggles
    val showRedLetter: Boolean = true,
    val showStrongs: Boolean = false,
    val showMorph: Boolean = false,
    val showFootnotes: Boolean = true,
    val showCrossRefs: Boolean = true,
    val showHeadings: Boolean = true,
    val showGlosses: Boolean = false,
    val stripHebrewVowelPoints: Boolean = false,
    val stripHebrewCantillation: Boolean = false,
    val stripGreekAccents: Boolean = false,
    // Default study lexicons
    val defaultGreekStrongs: String = "StrongsRealGreek",
    val defaultHebrewStrongs: String = "StrongsRealHebrew",
    val defaultGreekMorph: String = "Robinson",
) {
    val effectiveBgColor: Color get() = Color(if (useCustomColors) customBgArgb else preset.bgArgb)
    val effectiveTextColor: Color get() = Color(if (useCustomColors) customTextArgb else preset.textArgb)
    val effectiveVerseNumColor: Color get() = Color(if (useCustomColors) customVerseNumArgb else preset.verseNumberArgb)
    val effectiveRedLetterColor: Color get() = Color(preset.redLetterArgb)
}

object ReaderPreferencesStore {
    private val _prefs = MutableStateFlow(ReaderPreferences())
    val prefs: StateFlow<ReaderPreferences> = _prefs.asStateFlow()

    fun load(settings: Settings, moduleKey: String? = null): ReaderPreferences {
        val modPrefix = if (!moduleKey.isNullOrBlank() && settings.getBoolean("module_pref_${moduleKey}_enabled", false)) {
            "module_pref_${moduleKey}_"
        } else {
            "reader_"
        }

        val presetId = settings.getString("reader_theme_preset", ReaderThemePreset.DEFAULT.id)
        val preset = ReaderThemePreset.entries.firstOrNull { it.id == presetId } ?: ReaderThemePreset.DEFAULT
        val fontId = settings.getString("${modPrefix}font_family", settings.getString("reader_font_family", "default"))
        val alignId = settings.getString("reader_text_align", "start")

        val loaded = ReaderPreferences(
            preset = preset,
            useCustomColors = settings.getBoolean("reader_use_custom_colors", false),
            customBgArgb = settings.getLong("reader_custom_bg", preset.bgArgb),
            customTextArgb = settings.getLong("reader_custom_text", preset.textArgb),
            customVerseNumArgb = settings.getLong("reader_custom_verse_num", preset.verseNumberArgb),
            fontSize = settings.getInt("${modPrefix}font_size", settings.getInt("reader_font_size", 16)),
            fontOption = ReaderFontOption.entries.firstOrNull { it.id == fontId } ?: ReaderFontOption.SYSTEM,
            lineSpacing = settings.getFloat("${modPrefix}line_spacing", settings.getFloat("reader_line_spacing", 1.5f)),
            marginDp = settings.getInt("reader_margin_dp", 16),
            textAlign = ReaderTextAlign.entries.firstOrNull { it.id == alignId } ?: ReaderTextAlign.START,
            paragraphMode = settings.getBoolean("${modPrefix}paragraph_mode", settings.getBoolean("reader_paragraph_mode", false)),
            keepScreenOn = settings.getBoolean("reader_keep_screen_on", false),
            showRedLetter = settings.getBoolean("${modPrefix}show_red_letter", settings.getBoolean("reader_show_red_letter", true)),
            showStrongs = settings.getBoolean("${modPrefix}show_strongs", settings.getBoolean("reader_show_strongs", false)),
            showMorph = settings.getBoolean("${modPrefix}show_morph", settings.getBoolean("reader_show_morph", false)),
            showFootnotes = settings.getBoolean("${modPrefix}show_footnotes", settings.getBoolean("reader_show_footnotes", true)),
            showCrossRefs = settings.getBoolean("${modPrefix}show_xrefs", settings.getBoolean("reader_show_xrefs", true)),
            showHeadings = settings.getBoolean("${modPrefix}show_headings", settings.getBoolean("reader_show_headings", true)),
            showGlosses = settings.getBoolean("${modPrefix}show_glosses", settings.getBoolean("reader_show_glosses", false)),
            stripHebrewVowelPoints = settings.getBoolean("${modPrefix}strip_hvp", settings.getBoolean("reader_strip_hvp", false)),
            stripHebrewCantillation = settings.getBoolean("${modPrefix}strip_cantillation", settings.getBoolean("reader_strip_cantillation", false)),
            stripGreekAccents = settings.getBoolean("${modPrefix}strip_greek_accents", settings.getBoolean("reader_strip_greek_accents", false)),
            defaultGreekStrongs = settings.getString("default_greek_strongs", "StrongsRealGreek"),
            defaultHebrewStrongs = settings.getString("default_hebrew_strongs", "StrongsRealHebrew"),
            defaultGreekMorph = settings.getString("default_greek_morph", "Robinson"),
        )
        _prefs.value = loaded
        return loaded
    }

    fun save(settings: Settings, prefs: ReaderPreferences, moduleKey: String? = null) {
        _prefs.value = prefs
        val prefix = if (!moduleKey.isNullOrBlank() && settings.getBoolean("module_pref_${moduleKey}_enabled", false)) {
            "module_pref_${moduleKey}_"
        } else {
            "reader_"
        }
        settings.putString("reader_theme_preset", prefs.preset.id)
        settings.putBoolean("reader_use_custom_colors", prefs.useCustomColors)
        settings.putLong("reader_custom_bg", prefs.customBgArgb)
        settings.putLong("reader_custom_text", prefs.customTextArgb)
        settings.putLong("reader_custom_verse_num", prefs.customVerseNumArgb)
        settings.putInt("${prefix}font_size", prefs.fontSize)
        settings.putString("${prefix}font_family", prefs.fontOption.id)
        settings.putFloat("${prefix}line_spacing", prefs.lineSpacing)
        settings.putInt("reader_margin_dp", prefs.marginDp)
        settings.putString("reader_text_align", prefs.textAlign.id)
        settings.putBoolean("${prefix}paragraph_mode", prefs.paragraphMode)
        settings.putBoolean("reader_keep_screen_on", prefs.keepScreenOn)
        settings.putBoolean("${prefix}show_red_letter", prefs.showRedLetter)
        settings.putBoolean("${prefix}show_strongs", prefs.showStrongs)
        settings.putBoolean("${prefix}show_morph", prefs.showMorph)
        settings.putBoolean("${prefix}show_footnotes", prefs.showFootnotes)
        settings.putBoolean("${prefix}show_xrefs", prefs.showCrossRefs)
        settings.putBoolean("${prefix}show_headings", prefs.showHeadings)
        settings.putBoolean("${prefix}show_glosses", prefs.showGlosses)
        settings.putBoolean("${prefix}strip_hvp", prefs.stripHebrewVowelPoints)
        settings.putBoolean("${prefix}strip_cantillation", prefs.stripHebrewCantillation)
        settings.putBoolean("${prefix}strip_greek_accents", prefs.stripGreekAccents)
        settings.putString("default_greek_strongs", prefs.defaultGreekStrongs)
        settings.putString("default_hebrew_strongs", prefs.defaultHebrewStrongs)
        settings.putString("default_greek_morph", prefs.defaultGreekMorph)
    }

    fun reset(settings: Settings): ReaderPreferences {
        val defaults = ReaderPreferences()
        save(settings, defaults)
        return defaults
    }
}
