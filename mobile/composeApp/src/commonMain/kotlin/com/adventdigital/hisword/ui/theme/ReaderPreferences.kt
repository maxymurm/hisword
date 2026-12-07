package com.adventdigital.hisword.ui.theme

import androidx.compose.runtime.Composable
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
    DEFAULT("default", "Ivory", 0xFFFAF8F3, 0xFF1C1917, 0xFF14532D, 0xFF9F2B2B),
    SEPIA("sepia", "Sepia", 0xFFF5ECD7, 0xFF3A281E, 0xFF8C4A27, 0xFF9A2A2A),
    FOREST("forest", "Sage", 0xFFEFF5F0, 0xFF18261E, 0xFF14532D, 0xFF9F2B2B),
    NIGHT("night", "Midnight", 0xFF0D1012, 0xFFECE8DF, 0xFF4ADE80, 0xFFFCA5A5),
    OCEAN("ocean", "Slate", 0xFF131B26, 0xFFE2E8F0, 0xFF5EEAD4, 0xFFFDA4AF),
    AMOLED("amoled", "AMOLED", 0xFF000000, 0xFFE8E6E1, 0xFF4ADE80, 0xFFFCA5A5),
}

enum class ReaderFontOption(val id: String, val label: String) {
    SERIF("serif", "Charis SIL"),
    GENTIUM("gentium", "Gentium Plus"),
    SYSTEM("default", "System Sans"),
    MONOSPACE("mono", "Monospace"),
    CURSIVE("cursive", "Calligraphic"),
    ;

    fun toFontFamily(): FontFamily = when (this) {
        SYSTEM -> FontFamily.Default
        SERIF, GENTIUM -> FontFamily.Serif
        MONOSPACE -> FontFamily.Monospace
        CURSIVE -> FontFamily.Cursive
    }

    @Composable
    fun toComposeFontFamily(): FontFamily = when (this) {
        SERIF -> sanctuarySerifFont()
        GENTIUM -> gentiumSerifFont()
        SYSTEM -> FontFamily.Default
        MONOSPACE -> FontFamily.Monospace
        CURSIVE -> FontFamily.Cursive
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

enum class VolumeNavMode(val id: String, val label: String) {
    NONE("none", "Volume (Default)"),
    CHAPTER("chapter", "Next / Previous Chapter"),
    VERSE("verse", "Scroll by Verse"),
    PAGE("page", "Scroll by Page"),
}

enum class StrongsDisplayMode(val id: String, val label: String) {
    HIDDEN_CLICKABLE("hidden", "Hidden (Word Clickable)"),
    LINKS("links", "Explicit Tags (H1234 / G26)"),
    INLINE_DOTTED("inline", "Inline Dotted Underline"),
}

data class ReaderPreferences(
    val preset: ReaderThemePreset = ReaderThemePreset.DEFAULT,
    val useCustomColors: Boolean = false,
    val isNightQuickMode: Boolean = false,
    // Day custom colors
    val customBgArgb: Long = ReaderThemePreset.DEFAULT.bgArgb,
    val customTextArgb: Long = ReaderThemePreset.DEFAULT.textArgb,
    val customVerseNumArgb: Long = ReaderThemePreset.DEFAULT.verseNumberArgb,
    val customRedLetterArgb: Long = ReaderThemePreset.DEFAULT.redLetterArgb,
    val customSelectedVerseBgArgb: Long = 0x336366F1,
    // Separate Night custom colors (AndroidBible parity)
    val nightBgArgb: Long = ReaderThemePreset.NIGHT.bgArgb,
    val nightTextArgb: Long = ReaderThemePreset.NIGHT.textArgb,
    val nightVerseNumArgb: Long = ReaderThemePreset.NIGHT.verseNumberArgb,
    val nightRedLetterArgb: Long = ReaderThemePreset.NIGHT.redLetterArgb,
    // Typography & Layout (Editorial Book Defaults)
    val fontSize: Int = 18,
    val fontOption: ReaderFontOption = ReaderFontOption.SERIF,
    val customFontPath: String = "",
    val boldText: Boolean = false,
    val lineSpacing: Float = 1.65f,
    val marginDp: Int = 20,
    val textAlign: ReaderTextAlign = ReaderTextAlign.START,
    val paragraphMode: Boolean = false,
    val showVerseNumbers: Boolean = true,
    val bottomToolbar: Boolean = false,
    val keepScreenOn: Boolean = false,
    // Copy & Share defaults (AndroidBible settings_copy_share.xml)
    val copyWithVerseNumbers: Boolean = true,
    val copyWithVersionName: Boolean = true,
    val copyWithShareUrl: Boolean = false,
    // Navigation & Usage (AndroidBible settings_usage.xml)
    val alphabeticBookSort: Boolean = false,
    val gotoAskForVerse: Boolean = true,
    val volumeButtonNavigation: VolumeNavMode = VolumeNavMode.NONE,
    val autoDictionaryAnalyze: Boolean = false,
    val tapToEditNote: Boolean = true,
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
    // AndBible Advanced Display & E-Ink / Sensor Controls (AN.8)
    val strongsDisplayMode: StrongsDisplayMode = StrongsDisplayMode.HIDDEN_CLICKABLE,
    val nonStrongsWordItalic: Boolean = false,
    val showFootNotesInline: Boolean = false,
    val expandXrefs: Boolean = false,
    val showNonCanonical: Boolean = true,
    val makeNonCanonicalItalic: Boolean = false,
    val showMyNotes: Boolean = true,
    val eInkMonochromeMode: Boolean = false,
    val disableAnimations: Boolean = false,
    val dayPaperNoise: Int = 0,
    val nightPaperNoise: Int = 0,
    val topMarginDp: Int = 8,
    val maxWidthDp: Int = 0, // 0 = full width
    val globalFontScalePercent: Int = 100, // 50..500%
    val customCss: String = "",
    val tiltToScroll: Boolean = false,
    val ambientLightAutoNight: Boolean = false,
    val continuousScroll: Boolean = false,
    // Ezra Study & Layout Options (EZ.10)
    val copyVerseReferenceBeforeText: Boolean = false,
    val userContentFontFamily: String = "same",
    val bookLoadingMode: String = "chapter", // chapter | large_books | complete_book
    val showBookIntro: Boolean = true,
    val showInlineTags: Boolean = true,
    val showInlineNotes: Boolean = false,
    val wifiOnlySync: Boolean = false,
) {
    val effectiveBgColor: Color
        get() = when {
            eInkMonochromeMode -> Color.White
            isNightQuickMode -> Color(if (useCustomColors) nightBgArgb else ReaderThemePreset.NIGHT.bgArgb)
            useCustomColors -> Color(customBgArgb)
            else -> Color(preset.bgArgb)
        }

    val effectiveTextColor: Color
        get() = when {
            eInkMonochromeMode -> Color.Black
            isNightQuickMode -> Color(if (useCustomColors) nightTextArgb else ReaderThemePreset.NIGHT.textArgb)
            useCustomColors -> Color(customTextArgb)
            else -> Color(preset.textArgb)
        }

    val effectiveVerseNumColor: Color
        get() = when {
            eInkMonochromeMode -> Color.DarkGray
            isNightQuickMode -> Color(if (useCustomColors) nightVerseNumArgb else ReaderThemePreset.NIGHT.verseNumberArgb)
            useCustomColors -> Color(customVerseNumArgb)
            else -> Color(preset.verseNumberArgb)
        }

    val effectiveRedLetterColor: Color
        get() = when {
            eInkMonochromeMode -> Color.Black
            isNightQuickMode -> Color(if (useCustomColors) nightRedLetterArgb else ReaderThemePreset.NIGHT.redLetterArgb)
            useCustomColors -> Color(customRedLetterArgb)
            else -> Color(preset.redLetterArgb)
        }

    val effectiveSelectedVerseBgColor: Color get() = Color(customSelectedVerseBgArgb)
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
        val fontId = settings.getString("${modPrefix}font_family", settings.getString("reader_font_family", "serif"))
        val alignId = settings.getString("reader_text_align", "start")
        val volId = settings.getString("reader_volume_nav", VolumeNavMode.NONE.id)

        val loaded = ReaderPreferences(
            preset = preset,
            useCustomColors = settings.getBoolean("reader_use_custom_colors", false),
            isNightQuickMode = settings.getBoolean("reader_night_quick_mode", false),
            customBgArgb = settings.getLong("reader_custom_bg", preset.bgArgb),
            customTextArgb = settings.getLong("reader_custom_text", preset.textArgb),
            customVerseNumArgb = settings.getLong("reader_custom_verse_num", preset.verseNumberArgb),
            customRedLetterArgb = settings.getLong("reader_custom_red_letter", preset.redLetterArgb),
            customSelectedVerseBgArgb = settings.getLong("reader_custom_selected_bg", 0x2614532D),
            nightBgArgb = settings.getLong("reader_night_bg", ReaderThemePreset.NIGHT.bgArgb),
            nightTextArgb = settings.getLong("reader_night_text", ReaderThemePreset.NIGHT.textArgb),
            nightVerseNumArgb = settings.getLong("reader_night_verse_num", ReaderThemePreset.NIGHT.verseNumberArgb),
            nightRedLetterArgb = settings.getLong("reader_night_red_letter", ReaderThemePreset.NIGHT.redLetterArgb),
            fontSize = settings.getInt("${modPrefix}font_size", settings.getInt("reader_font_size", 19)),
            fontOption = ReaderFontOption.entries.firstOrNull { it.id == fontId } ?: ReaderFontOption.SERIF,
            customFontPath = settings.getString("reader_custom_font_path", ""),
            boldText = settings.getBoolean("reader_bold_text", false),
            lineSpacing = settings.getFloat("${modPrefix}line_spacing", settings.getFloat("reader_line_spacing", 1.5f)),
            marginDp = settings.getInt("reader_margin_dp", 16),
            textAlign = ReaderTextAlign.entries.firstOrNull { it.id == alignId } ?: ReaderTextAlign.START,
            paragraphMode = settings.getBoolean("${modPrefix}paragraph_mode", settings.getBoolean("reader_paragraph_mode", false)),
            showVerseNumbers = settings.getBoolean("reader_show_verse_numbers", true),
            bottomToolbar = settings.getBoolean("reader_bottom_toolbar", false),
            keepScreenOn = settings.getBoolean("reader_keep_screen_on", false),
            copyWithVerseNumbers = settings.getBoolean("reader_copy_verse_numbers", true),
            copyWithVersionName = settings.getBoolean("reader_copy_version_name", true),
            copyWithShareUrl = settings.getBoolean("reader_copy_share_url", false),
            alphabeticBookSort = settings.getBoolean("reader_alphabetic_books", false),
            gotoAskForVerse = settings.getBoolean("reader_goto_ask_verse", true),
            volumeButtonNavigation = VolumeNavMode.entries.firstOrNull { it.id == volId } ?: VolumeNavMode.NONE,
            autoDictionaryAnalyze = settings.getBoolean("reader_auto_dictionary", false),
            tapToEditNote = settings.getBoolean("reader_tap_to_edit_note", true),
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
            strongsDisplayMode = StrongsDisplayMode.entries.firstOrNull {
                it.id == settings.getString("reader_strongs_mode", StrongsDisplayMode.HIDDEN_CLICKABLE.id)
            } ?: StrongsDisplayMode.HIDDEN_CLICKABLE,
            nonStrongsWordItalic = settings.getBoolean("reader_non_strongs_italic", false),
            showFootNotesInline = settings.getBoolean("reader_footnotes_inline", false),
            expandXrefs = settings.getBoolean("reader_expand_xrefs", false),
            showNonCanonical = settings.getBoolean("reader_show_non_canonical", true),
            makeNonCanonicalItalic = settings.getBoolean("reader_non_canonical_italic", false),
            showMyNotes = settings.getBoolean("reader_show_my_notes", true),
            eInkMonochromeMode = settings.getBoolean("reader_eink_monochrome", false),
            disableAnimations = settings.getBoolean("reader_disable_animations", false),
            dayPaperNoise = settings.getInt("reader_day_noise", 0),
            nightPaperNoise = settings.getInt("reader_night_noise", 0),
            topMarginDp = settings.getInt("reader_top_margin_dp", 8),
            maxWidthDp = settings.getInt("reader_max_width_dp", 0),
            globalFontScalePercent = settings.getInt("reader_font_scale_pct", 100),
            customCss = settings.getString("reader_custom_css", ""),
            tiltToScroll = settings.getBoolean("reader_tilt_to_scroll", false),
            ambientLightAutoNight = settings.getBoolean("reader_light_auto_night", false),
            continuousScroll = settings.getBoolean("reader_continuous_scroll", false),
            copyVerseReferenceBeforeText = settings.getBoolean("ezra_copy_ref_before", false),
            userContentFontFamily = settings.getString("ezra_user_font", "same"),
            bookLoadingMode = settings.getString("ezra_book_loading_mode", "chapter"),
            showBookIntro = settings.getBoolean("ezra_show_book_intro", true),
            showInlineTags = settings.getBoolean("ezra_show_inline_tags", true),
            showInlineNotes = settings.getBoolean("ezra_show_inline_notes", false),
            wifiOnlySync = settings.getBoolean("ezra_wifi_only_sync", false),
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
        settings.putBoolean("reader_night_quick_mode", prefs.isNightQuickMode)
        settings.putLong("reader_custom_bg", prefs.customBgArgb)
        settings.putLong("reader_custom_text", prefs.customTextArgb)
        settings.putLong("reader_custom_verse_num", prefs.customVerseNumArgb)
        settings.putLong("reader_custom_red_letter", prefs.customRedLetterArgb)
        settings.putLong("reader_custom_selected_bg", prefs.customSelectedVerseBgArgb)
        settings.putLong("reader_night_bg", prefs.nightBgArgb)
        settings.putLong("reader_night_text", prefs.nightTextArgb)
        settings.putLong("reader_night_verse_num", prefs.nightVerseNumArgb)
        settings.putLong("reader_night_red_letter", prefs.nightRedLetterArgb)
        settings.putInt("${prefix}font_size", prefs.fontSize)
        settings.putString("${prefix}font_family", prefs.fontOption.id)
        settings.putString("reader_custom_font_path", prefs.customFontPath)
        settings.putBoolean("reader_bold_text", prefs.boldText)
        settings.putFloat("${prefix}line_spacing", prefs.lineSpacing)
        settings.putInt("reader_margin_dp", prefs.marginDp)
        settings.putString("reader_text_align", prefs.textAlign.id)
        settings.putBoolean("${prefix}paragraph_mode", prefs.paragraphMode)
        settings.putBoolean("reader_show_verse_numbers", prefs.showVerseNumbers)
        settings.putBoolean("reader_bottom_toolbar", prefs.bottomToolbar)
        settings.putBoolean("reader_keep_screen_on", prefs.keepScreenOn)
        settings.putBoolean("reader_copy_verse_numbers", prefs.copyWithVerseNumbers)
        settings.putBoolean("reader_copy_version_name", prefs.copyWithVersionName)
        settings.putBoolean("reader_copy_share_url", prefs.copyWithShareUrl)
        settings.putBoolean("reader_alphabetic_books", prefs.alphabeticBookSort)
        settings.putBoolean("reader_goto_ask_verse", prefs.gotoAskForVerse)
        settings.putString("reader_volume_nav", prefs.volumeButtonNavigation.id)
        settings.putBoolean("reader_auto_dictionary", prefs.autoDictionaryAnalyze)
        settings.putBoolean("reader_tap_to_edit_note", prefs.tapToEditNote)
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
        settings.putString("reader_strongs_mode", prefs.strongsDisplayMode.id)
        settings.putBoolean("reader_non_strongs_italic", prefs.nonStrongsWordItalic)
        settings.putBoolean("reader_footnotes_inline", prefs.showFootNotesInline)
        settings.putBoolean("reader_expand_xrefs", prefs.expandXrefs)
        settings.putBoolean("reader_show_non_canonical", prefs.showNonCanonical)
        settings.putBoolean("reader_non_canonical_italic", prefs.makeNonCanonicalItalic)
        settings.putBoolean("reader_show_my_notes", prefs.showMyNotes)
        settings.putBoolean("reader_eink_monochrome", prefs.eInkMonochromeMode)
        settings.putBoolean("reader_disable_animations", prefs.disableAnimations)
        settings.putInt("reader_day_noise", prefs.dayPaperNoise)
        settings.putInt("reader_night_noise", prefs.nightPaperNoise)
        settings.putInt("reader_top_margin_dp", prefs.topMarginDp)
        settings.putInt("reader_max_width_dp", prefs.maxWidthDp)
        settings.putInt("reader_font_scale_pct", prefs.globalFontScalePercent)
        settings.putString("reader_custom_css", prefs.customCss)
        settings.putBoolean("reader_tilt_to_scroll", prefs.tiltToScroll)
        settings.putBoolean("reader_light_auto_night", prefs.ambientLightAutoNight)
        settings.putBoolean("reader_continuous_scroll", prefs.continuousScroll)
        settings.putBoolean("ezra_copy_ref_before", prefs.copyVerseReferenceBeforeText)
        settings.putString("ezra_user_font", prefs.userContentFontFamily)
        settings.putString("ezra_book_loading_mode", prefs.bookLoadingMode)
        settings.putBoolean("ezra_show_book_intro", prefs.showBookIntro)
        settings.putBoolean("ezra_show_inline_tags", prefs.showInlineTags)
        settings.putBoolean("ezra_show_inline_notes", prefs.showInlineNotes)
        settings.putBoolean("ezra_wifi_only_sync", prefs.wifiOnlySync)
    }

    fun reset(settings: Settings): ReaderPreferences {
        val defaults = ReaderPreferences()
        save(settings, defaults)
        return defaults
    }
}
