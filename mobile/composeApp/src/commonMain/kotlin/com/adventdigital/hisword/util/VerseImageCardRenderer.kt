package com.adventdigital.hisword.util

data class VerseCardTheme(
    val id: String,
    val name: String,
    val bgStartArgb: Long,
    val bgEndArgb: Long,
    val textArgb: Long,
    val accentArgb: Long,
    val isGradient: Boolean = true,
) {
    companion object {
        val gradientPresets = listOf(
            VerseCardTheme("midnight", "Midnight", 0xFF0F172A, 0xFF312E81, 0xFFFFFFFF, 0xFFA5B4FC, true),
            VerseCardTheme("dawn", "Warm Dawn", 0xFF7C2D12, 0xFFD97706, 0xFFFFFBEB, 0xFFFDE68A, true),
            VerseCardTheme("forest", "Forest", 0xFF064E3B, 0xFF047857, 0xFFECFDF5, 0xFFA7F3D0, true),
            VerseCardTheme("parchment", "Parchment", 0xFFFDF6E3, 0xFFF5E6C8, 0xFF292524, 0xFF78350F, true),
            VerseCardTheme("royal", "Royal", 0xFF3B0764, 0xFF7E22CE, 0xFFFAF5FF, 0xFFE9D5FF, true),
            VerseCardTheme("slate", "Minimal Slate", 0xFF1E293B, 0xFF334155, 0xFFF8FAFC, 0xFF94A3B8, true),
        )

        val solidPresets = listOf(
            VerseCardTheme("solid_ivory", "Ivory", 0xFFFFFBF0, 0xFFFFFBF0, 0xFF1C1917, 0xFF78350F, false),
            VerseCardTheme("solid_obsidian", "Obsidian", 0xFF09090B, 0xFF09090B, 0xFFFAFAFA, 0xFFA1A1AA, false),
            VerseCardTheme("solid_navy", "Navy", 0xFF0C1D36, 0xFF0C1D36, 0xFFF8FAFC, 0xFF93C5FD, false),
            VerseCardTheme("solid_emerald", "Emerald", 0xFF065F46, 0xFF065F46, 0xFFECFDF5, 0xFF6EE7B7, false),
            VerseCardTheme("solid_crimson", "Crimson", 0xFF7F1D1D, 0xFF7F1D1D, 0xFFFEF2F2, 0xFFFCA5A5, false),
            VerseCardTheme("solid_amber", "Amber", 0xFF78350F, 0xFF78350F, 0xFFFFFBEB, 0xFFFCD34D, false),
            VerseCardTheme("solid_plum", "Plum", 0xFF581C87, 0xFF581C87, 0xFFFAF5FF, 0xFFD8B4FE, false),
            VerseCardTheme("solid_teal", "Teal", 0xFF134E4A, 0xFF134E4A, 0xFFF0FDFA, 0xFF5EEAD4, false),
            VerseCardTheme("solid_indigo", "Indigo", 0xFF312E81, 0xFF312E81, 0xFFEEF2FF, 0xFFA5B4FC, false),
            VerseCardTheme("solid_rose", "Rose", 0xFF881337, 0xFF881337, 0xFFFFF1F2, 0xFFFDA4AF, false),
            VerseCardTheme("solid_sand", "Sand", 0xFFF5ECE0, 0xFFF5ECE0, 0xFF3E2723, 0xFF6D4C41, false),
            VerseCardTheme("solid_sage", "Sage", 0xFFECF3EC, 0xFFECF3EC, 0xFF1B4332, 0xFF2D6A4F, false),
            VerseCardTheme("solid_sky", "Sky", 0xFFE0F2FE, 0xFFE0F2FE, 0xFF0C4A6E, 0xFF0284C7, false),
            VerseCardTheme("solid_lavender", "Lavender", 0xFFF3E8FF, 0xFFF3E8FF, 0xFF3B0764, 0xFF7E22CE, false),
            VerseCardTheme("solid_charcoal", "Charcoal", 0xFF27272A, 0xFF27272A, 0xFFF4F4F5, 0xFFD4D4D8, false),
            VerseCardTheme("solid_olive", "Olive", 0xFF365314, 0xFF365314, 0xFFF7FEE7, 0xFFBEF264, false),
        )

        val presets: List<VerseCardTheme> = gradientPresets + solidPresets
    }
}

/**
 * Renders a styled PNG Scripture card and triggers the OS share sheet.
 */
expect class VerseImageCardRenderer {
    fun renderAndShare(verseText: String, reference: String, theme: VerseCardTheme): Boolean
}
