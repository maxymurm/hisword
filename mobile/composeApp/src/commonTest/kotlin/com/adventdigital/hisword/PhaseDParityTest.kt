package com.adventdigital.hisword

import com.adventdigital.hisword.ui.screens.notifications.NotificationInboxStore
import com.adventdigital.hisword.ui.screens.sync.ConflictQueueStore
import com.adventdigital.hisword.ui.screens.sync.SyncConflictItem
import com.adventdigital.hisword.ui.screens.versions.ModuleDetailScreen
import com.adventdigital.hisword.ui.screens.versions.SwordRepoSourceRegistry
import com.adventdigital.hisword.util.LocalizationUtils
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhaseDParityTest {

    @Test
    fun rtfAboutDecoderCleansSwordConfigMarkup() {
        val raw = """King James Version\par\pard Public Domain \u169? 1769"""
        val decoded = ModuleDetailScreen.decodeRtfAbout(raw)
        assertTrue(decoded.contains("King James Version"))
        assertTrue(decoded.contains("©"))
        assertFalse(decoded.contains("\\par"))
    }

    @Test
    fun localizationRegistrySupports17LocalesWithRtl() {
        assertTrue(LocalizationUtils.supportedLocales.size >= 17)
        assertTrue(LocalizationUtils.isRtl("ar"))
        assertTrue(LocalizationUtils.isRtl("he"))
        assertFalse(LocalizationUtils.isRtl("en"))
        val es = LocalizationUtils.setLocale("es")
        assertEquals("Español", es.nativeName)
        LocalizationUtils.setLocale("en")
    }

    @Test
    fun builtInSwordSourcesAndConflictNotificationStoresWork() {
        assertTrue(SwordRepoSourceRegistry.builtInSources.size >= 5)
        ConflictQueueStore.reportConflict(
            SyncConflictItem("c1", "note", "John 3:16", "Local edit", "Cloud edit", "10:00", "10:01"),
        )
        assertTrue(ConflictQueueStore.conflicts.value.any { it.id == "c1" })
        ConflictQueueStore.resolve("c1")
        assertFalse(ConflictQueueStore.conflicts.value.any { it.id == "c1" })

        assertTrue(NotificationInboxStore.items.value.isNotEmpty())
    }
}
