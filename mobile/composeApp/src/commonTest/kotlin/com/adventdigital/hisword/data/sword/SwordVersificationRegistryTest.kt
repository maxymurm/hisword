package com.adventdigital.hisword.data.sword

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SwordVersificationRegistryTest {

    @Test
    fun parsesStandardConfValues() {
        assertEquals(
            SwordVersificationRegistry.VersificationType.KJV,
            SwordVersificationRegistry.VersificationType.fromConfValue(null),
        )
        assertEquals(
            SwordVersificationRegistry.VersificationType.CATHOLIC,
            SwordVersificationRegistry.VersificationType.fromConfValue("Catholic"),
        )
        assertEquals(
            SwordVersificationRegistry.VersificationType.SYNODAL,
            SwordVersificationRegistry.VersificationType.fromConfValue("Synodal"),
        )
        assertEquals(
            SwordVersificationRegistry.VersificationType.GERMAN,
            SwordVersificationRegistry.VersificationType.fromConfValue("German"),
        )
        assertTrue(SwordVersificationRegistry.VersificationType.CATHOLIC.hasDeuterocanon)
        assertFalse(SwordVersificationRegistry.VersificationType.KJV.hasDeuterocanon)
    }

    @Test
    fun mapsSeptuagintAndKjvPsalms() {
        val synodal = SwordVersificationRegistry.VersificationType.SYNODAL
        // Psalm 23 in KJV is Psalm 22 in Synodal/LXX/Vulgate
        assertEquals(22, SwordVersificationRegistry.mapPsalmFromKjv(synodal, 23))
        assertEquals(23, SwordVersificationRegistry.mapPsalmToKjv(synodal, 22))
        // Psalm 150 is unchanged
        assertEquals(150, SwordVersificationRegistry.mapPsalmFromKjv(synodal, 150))
        // KJV stays identity
        assertEquals(23, SwordVersificationRegistry.mapPsalmFromKjv(SwordVersificationRegistry.VersificationType.KJV, 23))
    }
}
