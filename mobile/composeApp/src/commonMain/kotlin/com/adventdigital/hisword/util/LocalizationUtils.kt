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
)

/**
 * 17-Locale Internationalization & RTL Registry (PS.12) matching Web backend lang JSON locales.
 */
object LocalizationUtils {
    const val KEY_APP_LOCALE = "app_ui_locale"

    val supportedLocales: List<AppLocaleInfo> = listOf(
        AppLocaleInfo("en", "English", "English"),
        AppLocaleInfo("es", "Spanish", "Español"),
        AppLocaleInfo("fr", "French", "Français"),
        AppLocaleInfo("de", "German", "Deutsch"),
        AppLocaleInfo("pt", "Portuguese", "Português"),
        AppLocaleInfo("ar", "Arabic", "العربية", isRtl = true),
        AppLocaleInfo("he", "Hebrew", "עברית", isRtl = true),
        AppLocaleInfo("zh", "Chinese", "中文"),
        AppLocaleInfo("ko", "Korean", "한국어"),
        AppLocaleInfo("ja", "Japanese", "日本語"),
        AppLocaleInfo("ru", "Russian", "Русский"),
        AppLocaleInfo("id", "Indonesian", "Bahasa Indonesia"),
        AppLocaleInfo("sw", "Swahili", "Kiswahili"),
        AppLocaleInfo("it", "Italian", "Italiano"),
        AppLocaleInfo("nl", "Dutch", "Nederlands"),
        AppLocaleInfo("pl", "Polish", "Polski"),
        AppLocaleInfo("hi", "Hindi", "हिन्दी"),
    )

    private val _currentLocale = MutableStateFlow(supportedLocales.first())
    val currentLocale: StateFlow<AppLocaleInfo> = _currentLocale.asStateFlow()

    fun load(settings: Settings): AppLocaleInfo {
        val code = settings.getStringOrNull(KEY_APP_LOCALE) ?: "en"
        val found = supportedLocales.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: supportedLocales.first()
        _currentLocale.value = found
        return found
    }

    fun setLocale(code: String, settings: Settings? = null): AppLocaleInfo {
        val found = supportedLocales.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: supportedLocales.first()
        _currentLocale.value = found
        settings?.putString(KEY_APP_LOCALE, found.code)
        return found
    }

    fun isRtl(code: String): Boolean =
        supportedLocales.firstOrNull { it.code.equals(code, ignoreCase = true) }?.isRtl == true
}
