package com.adventdigital.hisword.util

data class VerseCardTheme(
    val id: String,
    val name: String,
    val bgStartArgb: Long,
    val bgEndArgb: Long,
    val textArgb: Long,
    val accentArgb: Long,
) {
    companion object {
        val presets = listOf(
            VerseCardTheme("midnight", "Midnight", 0xFF0F172A, 0xFF312E81, 0xFFFFFFFF, 0xFFA5B4FC),
            VerseCardTheme("dawn", "Warm Dawn", 0xFF7C2D12, 0xFFD97706, 0xFFFFFBEB, 0xFFFDE68A),
            VerseCardTheme("forest", "Forest", 0xFF064E3B, 0xFF047857, 0xFFECFDF5, 0xFFA7F3D0),
            VerseCardTheme("parchment", "Parchment", 0xFFFDF6E3, 0xFFF5E6C8, 0xFF292524, 0xFF78350F),
            VerseCardTheme("royal", "Royal", 0xFF3B0764, 0xFF7E22CE, 0xFFFAF5FF, 0xFFE9D5FF),
            VerseCardTheme("slate", "Minimal Slate", 0xFF1E293B, 0xFF334155, 0xFFF8FAFC, 0xFF94A3B8),
        )
    }
}

/**
 * Renders a styled 1080×1080 PNG Scripture card and triggers the OS share sheet.
 */
expect class VerseImageCardRenderer {
    fun renderAndShare(verseText: String, reference: String, theme: VerseCardTheme): Boolean
}
