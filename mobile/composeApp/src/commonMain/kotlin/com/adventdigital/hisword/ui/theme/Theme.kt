package com.adventdigital.hisword.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import hisword.composeapp.generated.resources.Res
import hisword.composeapp.generated.resources.charis_sil_regular
import hisword.composeapp.generated.resources.gentium_plus_regular
import org.jetbrains.compose.resources.Font

// Editorial Sanctuary Palette — Deep Emerald, Antique Gold & Warm Ivory Paper
val Primary = Color(0xFF14532D)
val OnPrimary = Color(0xFFFFFFFF)
val PrimaryContainer = Color(0xFFE6F0EA)
val OnPrimaryContainer = Color(0xFF0A2E1A)
val Secondary = Color(0xFF9A6B2F)
val OnSecondary = Color(0xFFFFFFFF)
val SecondaryContainer = Color(0xFFF6EFE4)
val OnSecondaryContainer = Color(0xFF3E2910)
val Tertiary = Color(0xFF2E5C6E)
val OnTertiary = Color(0xFFFFFFFF)
val Background = Color(0xFFFAF8F3)
val OnBackground = Color(0xFF1C1917)
val Surface = Color(0xFFFAF8F3)
val OnSurface = Color(0xFF1C1917)
val Error = Color(0xFFB3261E)

// Refined 8-color highlight palette (translucent-friendly, editorial paper tones)
val HighlightYellow = Color(0xFFFEF08A)
val HighlightGreen = Color(0xFFBBF7D0)
val HighlightBlue = Color(0xFFBFDBFE)
val HighlightPink = Color(0xFFFBCFE8)
val HighlightPurple = Color(0xFFE9D5FF)
val HighlightOrange = Color(0xFFFED7AA)
val HighlightRed = Color(0xFFFECACA)
val HighlightTeal = Color(0xFF99F6E4)

val RedLetterColor = Color(0xFF9F2B2B)
val AntiqueGold = Color(0xFFB47B2B)
val SanctuaryEmeraldDeep = Color(0xFF0E3B23)
val SanctuaryEmeraldMid = Color(0xFF185A37)

val HighlightPalette: List<Pair<Int, Color>> = listOf(
    1 to HighlightYellow,
    2 to HighlightGreen,
    3 to HighlightBlue,
    4 to HighlightPink,
    5 to HighlightPurple,
    6 to HighlightOrange,
    7 to HighlightRed,
    8 to HighlightTeal,
)

fun highlightColorForIndex(index: Int?): Color? =
    HighlightPalette.firstOrNull { it.first == index }?.second

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    secondary = Secondary,
    onSecondary = OnSecondary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnTertiary,
    tertiaryContainer = Color(0xFFE0F0F5),
    onTertiaryContainer = Color(0xFF0E2F3B),
    background = Background,
    onBackground = OnBackground,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = Color(0xFFF1ECE2),
    onSurfaceVariant = Color(0xFF57534E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F4EC),
    surfaceContainer = Color(0xFFF3EFE6),
    surfaceContainerHigh = Color(0xFFEDE8DC),
    surfaceContainerHighest = Color(0xFFE5DFD2),
    outline = Color(0xFFC8C0B2),
    outlineVariant = Color(0xFFE5DFD3),
    error = Error,
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF4ADE80),
    onPrimary = Color(0xFF042F1E),
    primaryContainer = Color(0xFF102E1F),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFFE6B566),
    onSecondary = Color(0xFF332208),
    secondaryContainer = Color(0xFF241E14),
    onSecondaryContainer = Color(0xFFFDE6B8),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF062925),
    tertiaryContainer = Color(0xFF102A29),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = Color(0xFF0D1012),
    onBackground = Color(0xFFECE8DF),
    surface = Color(0xFF0D1012),
    onSurface = Color(0xFFECE8DF),
    surfaceVariant = Color(0xFF181D21),
    onSurfaceVariant = Color(0xFF9E9A92),
    surfaceContainerLowest = Color(0xFF13171B),
    surfaceContainerLow = Color(0xFF14191D),
    surfaceContainer = Color(0xFF181E23),
    surfaceContainerHigh = Color(0xFF1F262C),
    surfaceContainerHighest = Color(0xFF283139),
    outline = Color(0xFF39434D),
    outlineVariant = Color(0xFF222A31),
    error = Color(0xFFFFB4AB),
)

@Composable
fun sanctuarySerifFont(): FontFamily = FontFamily(
    Font(Res.font.charis_sil_regular, FontWeight.Normal),
    Font(Res.font.charis_sil_regular, FontWeight.Medium),
    Font(Res.font.charis_sil_regular, FontWeight.SemiBold),
    Font(Res.font.charis_sil_regular, FontWeight.Bold),
)

@Composable
fun gentiumSerifFont(): FontFamily = FontFamily(
    Font(Res.font.gentium_plus_regular, FontWeight.Normal),
    Font(Res.font.gentium_plus_regular, FontWeight.Bold),
)

fun buildSanctuaryTypography(serifFamily: FontFamily = FontFamily.Serif): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = serifFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 54.sp,
        lineHeight = 62.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = serifFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = serifFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = serifFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.15.sp,
    ),
)

val AppTypography = buildSanctuaryTypography(FontFamily.Serif)

// Night mode colors (Warm deep charcoal for late-night reading)
private val NightColorScheme = darkColorScheme(
    primary = Color(0xFF6EE7B7),
    onPrimary = Color(0xFF042F1E),
    primaryContainer = Color(0xFF0F261C),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFFF3C677),
    onSecondary = Color(0xFF2B1C06),
    secondaryContainer = Color(0xFF211B12),
    onSecondaryContainer = Color(0xFFFDE6B8),
    tertiary = Color(0xFF7DD3FC),
    onTertiary = Color(0xFF082F49),
    background = Color(0xFF0B0D0F),
    onBackground = Color(0xFFDCDAD4),
    surface = Color(0xFF0B0D0F),
    onSurface = Color(0xFFDCDAD4),
    surfaceContainer = Color(0xFF14171A),
    surfaceContainerHigh = Color(0xFF1B1F23),
    outlineVariant = Color(0xFF252A30),
    error = Color(0xFFFFB4AB),
)

// Warm Sepia Parchment mode
private val SepiaColorScheme = lightColorScheme(
    primary = Color(0xFF7C4A22),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADCC6),
    onPrimaryContainer = Color(0xFF3A2312),
    secondary = Color(0xFF8C5A2B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEDE1CE),
    onSecondaryContainer = Color(0xFF3E2714),
    background = Color(0xFFF5ECD7),
    onBackground = Color(0xFF3A281E),
    surface = Color(0xFFF5ECD7),
    onSurface = Color(0xFF3A281E),
    surfaceContainer = Color(0xFFEDE2C9),
    surfaceContainerHigh = Color(0xFFE6D9BC),
    outlineVariant = Color(0xFFD6C6A5),
    error = Color(0xFFB3261E),
)

// Pure AMOLED dark mode
private val AmoledColorScheme = darkColorScheme(
    primary = Color(0xFF86EFAC),
    onPrimary = Color(0xFF002412),
    primaryContainer = Color(0xFF0B2117),
    onPrimaryContainer = Color(0xFFBBF7D0),
    secondary = Color(0xFFF3C677),
    onSecondary = Color(0xFF261804),
    secondaryContainer = Color(0xFF1A150E),
    onSecondaryContainer = Color(0xFFFDE6B8),
    tertiary = Color(0xFF7DD3FC),
    onTertiary = Color(0xFF06253A),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE8E6E1),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFE8E6E1),
    surfaceVariant = Color(0xFF0E1012),
    onSurfaceVariant = Color(0xFFA8A29E),
    surfaceContainer = Color(0xFF0E1012),
    surfaceContainerHigh = Color(0xFF16191D),
    outlineVariant = Color(0xFF22262B),
    error = Color(0xFFFFB4AB),
)

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Ivory Light"),
    DARK("Midnight Dark"),
    NIGHT("Deep Night"),
    SEPIA("Warm Sepia"),
    AMOLED("AMOLED Black"),
}

/**
 * Global reactive theme state persisted in multiplatform Settings.
 * Observed at the root `App()` composable so changing theme in SettingsScreen
 * or ReaderThemeScreen updates the entire application immediately.
 */
object AppThemeState {
    const val KEY_THEME_MODE = "app_theme_mode"

    private val _themeMode = kotlinx.coroutines.flow.MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: kotlinx.coroutines.flow.StateFlow<ThemeMode> = _themeMode

    fun load(settings: com.russhwolf.settings.Settings) {
        val saved = settings.getStringOrNull(KEY_THEME_MODE)
        val parsed = ThemeMode.entries.firstOrNull { it.name.equals(saved, ignoreCase = true) }
        if (parsed != null) {
            _themeMode.value = parsed
        }
    }

    fun setThemeMode(mode: ThemeMode, settings: com.russhwolf.settings.Settings? = null) {
        _themeMode.value = mode
        settings?.putString(KEY_THEME_MODE, mode.name)
    }

    fun toggleDarkLight(currentlyDark: Boolean, settings: com.russhwolf.settings.Settings? = null) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next, settings)
        // Keep Reader paper synced with global dark/light toggle for seamless immersion
        val curPrefs = ReaderPreferencesStore.prefs.value
        val nextPreset = if (currentlyDark) ReaderThemePreset.DEFAULT else ReaderThemePreset.NIGHT
        if (settings != null) {
            ReaderPreferencesStore.save(settings, curPrefs.copy(preset = nextPreset, isNightQuickMode = !currentlyDark))
        }
    }
}

@Composable
fun AndroidBibleTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.NIGHT -> NightColorScheme
        ThemeMode.SEPIA -> SepiaColorScheme
        ThemeMode.AMOLED -> AmoledColorScheme
        ThemeMode.SYSTEM -> if (darkTheme) DarkColorScheme else LightColorScheme
    }
    val serifFamily = sanctuarySerifFont()
    val typography = buildSanctuaryTypography(serifFamily)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        content = content,
    )
}
