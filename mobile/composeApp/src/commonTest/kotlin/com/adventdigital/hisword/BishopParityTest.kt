package com.adventdigital.hisword

import com.adventdigital.hisword.data.bishop.BibleSyncMessage
import com.adventdigital.hisword.data.bishop.BibleSyncMode
import com.adventdigital.hisword.data.bishop.BibleSyncProtocol
import com.adventdigital.hisword.data.bishop.BibleSyncStore
import com.adventdigital.hisword.data.bishop.EusebianCanonsRegistry
import com.adventdigital.hisword.data.bishop.NtvmrClient
import com.adventdigital.hisword.ui.components.ImageFilterMatrices
import com.adventdigital.hisword.util.LocalizationUtils
import com.adventdigital.hisword.util.SwordUrlRouter
import com.adventdigital.hisword.util.SwordUrlTarget
import com.russhwolf.settings.Settings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class BishopFakeSettings : Settings {
    private val map = mutableMapOf<String, Any>()
    override val keys: Set<String> get() = map.keys
    override val size: Int get() = map.size
    override fun clear() = map.clear()
    override fun remove(key: String) { map.remove(key) }
    override fun hasKey(key: String): Boolean = map.containsKey(key)
    override fun putInt(key: String, value: Int) { map[key] = value }
    override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
    override fun getIntOrNull(key: String): Int? = map[key] as? Int
    override fun putLong(key: String, value: Long) { map[key] = value }
    override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
    override fun getLongOrNull(key: String): Long? = map[key] as? Long
    override fun putString(key: String, value: String) { map[key] = value }
    override fun getString(key: String, defaultValue: String): String = map[key] as? String ?: defaultValue
    override fun getStringOrNull(key: String): String? = map[key] as? String
    override fun putFloat(key: String, value: Float) { map[key] = value }
    override fun getFloat(key: String, defaultValue: Float): Float = map[key] as? Float ?: defaultValue
    override fun getFloatOrNull(key: String): Float? = map[key] as? Float
    override fun putDouble(key: String, value: Double) { map[key] = value }
    override fun getDouble(key: String, defaultValue: Double): Double = map[key] as? Double ?: defaultValue
    override fun getDoubleOrNull(key: String): Double? = map[key] as? Double
    override fun putBoolean(key: String, value: Boolean) { map[key] = value }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
    override fun getBooleanOrNull(key: String): Boolean? = map[key] as? Boolean
}

class BishopParityTest {

    @Test
    fun eusebianCanonsLookupXmlAndTablesWork() {
        val badges = EusebianCanonsRegistry.chapterBadges(41, 1) // Mark 1
        assertTrue(badges.containsKey(1))
        assertEquals("II", badges[1]?.table)
        assertTrue(badges[1]?.hasParallels == true)

        val parallels = EusebianCanonsRegistry.parallelsForVerse(41, 1, 1)
        assertEquals(3, parallels.size)
        assertEquals(listOf(40, 41, 42), parallels.map { it.bookId })

        val xmlParsed = EusebianCanonsRegistry.parseSwordEusebianXml(
            """<EusebianNumber id="2.1" table="II" osisRef="Mark.1.1-2" assocates="1.103 3.70" />""",
        )
        assertNotNull(xmlParsed)
        assertEquals("II", xmlParsed.table)
        assertEquals(listOf("1.103", "3.70"), xmlParsed.associates)
    }

    @Test
    fun ntvmrWitnessXmlParserAndNtGuardWork() {
        assertFalse(NtvmrClient.isNewTestament(1))  // Genesis
        assertTrue(NtvmrClient.isNewTestament(43))  // John
        assertTrue(NtvmrClient.digitalEcmUrl("John.3.16").contains("indexContent=John.3.16"))

        val xml = """
            <manuscripts>
                <manuscript docID="20001" gaNum="01 (Codex Sinaiticus)">
                    <originYear>IV</originYear>
                    <page pageID="123" folio="247r" biblicalContent="John 3:1-21">
                        <image thumbURL="https://ntvmr.uni-muenster.de/t.jpg" viewURL="https://ntvmr.uni-muenster.de/v.jpg" />
                        <transcription uri="https://ntvmr.uni-muenster.de/tr.html" />
                    </page>
                </manuscript>
            </manuscripts>
        """.trimIndent()

        val list = NtvmrClient.parseWitnessXml(xml)
        assertEquals(1, list.size)
        assertEquals("01", list[0].gaNum)
        assertEquals("IV", list[0].century)
        assertEquals("247r", list[0].pages[0].folio)
        assertNotNull(list[0].pages[0].transcriptionUrl)
    }

    @Test
    fun bibleSyncPacketCodecAndDeduplicatingStoreWork() {
        val msg = BibleSyncMessage("m1", "nav", "Pastor", "YouthGroup", "KJV", "John.3.16")
        val packet = BibleSyncProtocol.encodePacket(msg)
        val decoded = BibleSyncProtocol.decodePacket(packet, expectedPassphrase = "YouthGroup")
        assertNotNull(decoded)
        assertEquals("John.3.16", decoded.osisRef)
        assertEquals("Pastor", decoded.userName)
        assertNull(BibleSyncProtocol.decodePacket(packet, expectedPassphrase = "WrongPass"))

        val store = BibleSyncStore(BishopFakeSettings())
        store.configure(BibleSyncMode.SPEAKER, "Pastor", "YouthGroup")
        store.recordEvent(msg)
        store.recordEvent(msg.copy(id = "m2")) // same osisRef -> deduplicated to top
        assertEquals(1, store.state.value.events.size)
    }

    @Test
    fun passageStudyJspRouterImageFiltersAnd32LocalesWork() {
        val target = SwordUrlRouter.parse("passagestudy.jsp?key=John+3%3A16&mod=KJV")
        assertIs<SwordUrlTarget.Scripture>(target)
        assertEquals("John 3:16", target.reference)
        assertEquals("KJV", target.moduleKey)

        val inverted = ImageFilterMatrices.buildColorMatrix(brightness = 10f, contrast = 1.5f, invert = true, grayscale = true)
        assertEquals(20, inverted.values.size)

        assertTrue(LocalizationUtils.supportedLocales.size >= 32)
        assertEquals("vi", LocalizationUtils.autoDetect("vi_VN").code)
        assertEquals("tpi", LocalizationUtils.setLocale("tpi").code)
        LocalizationUtils.setLocale("en")
    }
}
