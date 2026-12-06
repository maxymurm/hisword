package com.adventdigital.hisword.util

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppLocaleInfo(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val isRtl: Boolean = false,
    val chapterVerseSeparator: String = ":",
)

/**
 * 43-Locale Internationalization & RTL Registry (PS.12 + EZ.15 + BS.7 + XI.13 + BT.10)
 * aligned across PocketSword, Ezra, Bishop, Xiphos, and BibleTime locales plus independent
 * Bible Book-Name Language setting (`BT.10`).
 */
object LocalizationUtils {
    const val KEY_APP_LOCALE = "app_ui_locale"
    const val KEY_BOOKNAME_LOCALE = "bible_bookname_locale"

    val supportedLocales: List<AppLocaleInfo> = listOf(
        AppLocaleInfo("en", "English", "English"),
        AppLocaleInfo("en-GB", "English (UK)", "English (UK)"),
        AppLocaleInfo("af", "Afrikaans", "Afrikaans"),
        AppLocaleInfo("ar", "Arabic", "العربية", isRtl = true),
        AppLocaleInfo("bg", "Bulgarian", "Български"),
        AppLocaleInfo("br", "Breton", "Brezhoneg"),
        AppLocaleInfo("cs", "Czech", "Čeština", chapterVerseSeparator = ","),
        AppLocaleInfo("cy", "Welsh", "Cymraeg"),
        AppLocaleInfo("da", "Danish", "Dansk", chapterVerseSeparator = ","),
        AppLocaleInfo("de", "German", "Deutsch", chapterVerseSeparator = ","),
        AppLocaleInfo("es", "Spanish", "Español"),
        AppLocaleInfo("et", "Estonian", "Eesti"),
        AppLocaleInfo("fa", "Persian", "فارسی", isRtl = true),
        AppLocaleInfo("fi", "Finnish", "Suomi"),
        AppLocaleInfo("fr", "French", "Français"),
        AppLocaleInfo("he", "Hebrew", "עברית", isRtl = true),
        AppLocaleInfo("hi", "Hindi", "हिन्दी"),
        AppLocaleInfo("hu", "Hungarian", "Magyar"),
        AppLocaleInfo("id", "Indonesian", "Bahasa Indonesia"),
        AppLocaleInfo("it", "Italian", "Italiano", chapterVerseSeparator = ","),
        AppLocaleInfo("ja", "Japanese", "日本語"),
        AppLocaleInfo("ko", "Korean", "한국어"),
        AppLocaleInfo("lt", "Lithuanian", "Lietuvių"),
        AppLocaleInfo("lv", "Latvian", "Latviešu"),
        AppLocaleInfo("my", "Burmese", "မြန်မာ"),
        AppLocaleInfo("nb", "Norwegian Bokmål", "Norsk Bokmål"),
        AppLocaleInfo("nl", "Dutch", "Nederlands"),
        AppLocaleInfo("pl", "Polish", "Polski", chapterVerseSeparator = ","),
        AppLocaleInfo("pt", "Portuguese", "Português"),
        AppLocaleInfo("pt-BR", "Portuguese (Brazil)", "Português (Brasil)"),
        AppLocaleInfo("ro", "Romanian", "Română"),
        AppLocaleInfo("ru", "Russian", "Русский"),
        AppLocaleInfo("sk", "Slovak", "Slovenčina", chapterVerseSeparator = ","),
        AppLocaleInfo("sl", "Slovenian", "Slovenščina", chapterVerseSeparator = ","),
        AppLocaleInfo("sv", "Swedish", "Svenska"),
        AppLocaleInfo("sw", "Swahili", "Kiswahili"),
        AppLocaleInfo("th", "Thai", "ไทย"),
        AppLocaleInfo("tpi", "Tok Pisin", "Tok Pisin"),
        AppLocaleInfo("tr", "Turkish", "Türkçe"),
        AppLocaleInfo("uk", "Ukrainian", "Українська"),
        AppLocaleInfo("vi", "Vietnamese", "Tiếng Việt"),
        AppLocaleInfo("zh-Hans", "Chinese (Simplified)", "中文 (简体)"),
        AppLocaleInfo("zh-Hant", "Chinese (Traditional)", "中文 (繁體)"),
    )

    private val _currentLocale = MutableStateFlow(supportedLocales.first())
    val currentLocale: StateFlow<AppLocaleInfo> = _currentLocale.asStateFlow()

    private val _bookNameLocale = MutableStateFlow("auto")
    val bookNameLocale: StateFlow<String> = _bookNameLocale.asStateFlow()

    fun setBookNameLanguage(code: String, settings: Settings? = null) {
        _bookNameLocale.value = code.ifBlank { "auto" }
        settings?.putString(KEY_BOOKNAME_LOCALE, _bookNameLocale.value)
    }

    fun load(settings: Settings): AppLocaleInfo {
        val code = settings.getStringOrNull(KEY_APP_LOCALE) ?: "en"
        val found = findLocale(code)
        _currentLocale.value = found
        return found
    }

    fun setLocale(code: String, settings: Settings? = null): AppLocaleInfo {
        val found = findLocale(code)
        _currentLocale.value = found
        settings?.putString(KEY_APP_LOCALE, found.code)
        return found
    }

    fun autoDetect(systemLocaleTag: String, settings: Settings? = null): AppLocaleInfo {
        val normalized = systemLocaleTag.replace('_', '-').trim()
        val exact = supportedLocales.firstOrNull { it.code.equals(normalized, ignoreCase = true) }
        val base = normalized.substringBefore('-')
        val found = exact
            ?: supportedLocales.firstOrNull { it.code.equals(base, ignoreCase = true) }
            ?: supportedLocales.first()
        _currentLocale.value = found
        settings?.putString(KEY_APP_LOCALE, found.code)
        return found
    }

    fun formatChapterVerse(chapter: Int, verse: Int, localeCode: String = _currentLocale.value.code): String {
        val sep = findLocale(localeCode).chapterVerseSeparator
        return "$chapter$sep$verse"
    }

    fun isRtl(code: String): Boolean = findLocale(code).isRtl

    fun findLocale(code: String): AppLocaleInfo =
        supportedLocales.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: supportedLocales.firstOrNull { it.code.equals(code.substringBefore('-'), ignoreCase = true) }
            ?: supportedLocales.first()
}

/**
 * Core localized UI labels helper (`EZ.15`) keyed by active locale code.
 */
object HisWordStrings {
    private val labels: Map<String, Map<String, String>> = mapOf(
        "en" to mapOf("read" to "Read", "search" to "Search", "bookmarks" to "Bookmarks", "notes" to "Notes", "settings" to "Settings", "tags" to "Tags"),
        "de" to mapOf("read" to "Lesen", "search" to "Suche", "bookmarks" to "Lesezeichen", "notes" to "Notizen", "settings" to "Einstellungen", "tags" to "Stichwörter"),
        "es" to mapOf("read" to "Leer", "search" to "Buscar", "bookmarks" to "Marcadores", "notes" to "Notas", "settings" to "Ajustes", "tags" to "Etiquetas"),
        "fr" to mapOf("read" to "Lire", "search" to "Rechercher", "bookmarks" to "Signets", "notes" to "Notes", "settings" to "Paramètres", "tags" to "Étiquettes"),
        "pt-BR" to mapOf("read" to "Ler", "search" to "Pesquisar", "bookmarks" to "Favoritos", "notes" to "Anotações", "settings" to "Configurações", "tags" to "Tags"),
        "ro" to mapOf("read" to "Citește", "search" to "Caută", "bookmarks" to "Semne de carte", "notes" to "Notițe", "settings" to "Setări", "tags" to "Etichete"),
        "sk" to mapOf("read" to "Čítať", "search" to "Hľadať", "bookmarks" to "Záložky", "notes" to "Poznámky", "settings" to "Nastavenia", "tags" to "Štítky"),
        "sl" to mapOf("read" to "Beri", "search" to "Išči", "bookmarks" to "Zaznamki", "notes" to "Opombe", "settings" to "Nastavitve", "tags" to "Oznake"),
        "uk" to mapOf("read" to "Читати", "search" to "Пошук", "bookmarks" to "Закладки", "notes" to "Нотатки", "settings" to "Налаштування", "tags" to "Теги"),
        "ar" to mapOf("read" to "اقرأ", "search" to "بحث", "bookmarks" to "إشارات مرجعية", "notes" to "ملاحظات", "settings" to "الإعدادات", "tags" to "وسوم"),
    )

    fun get(key: String, localeCode: String = LocalizationUtils.currentLocale.value.code): String =
        labels[localeCode]?.get(key)
            ?: labels[localeCode.substringBefore('-')]?.get(key)
            ?: labels["en"]?.get(key)
            ?: key
}
