package com.adventdigital.hisword.data.bishop

import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

/**
 * CrossWire Bishop BibleSync Protocol (BSP — UDP Multicast `224.0.0.1:22272`) Codec & State Store (`BS.5`).
 */
enum class BibleSyncMode(val label: String) {
    OFF("Off"),
    AUDIENCE("Audience (Receive)"),
    SPEAKER("Speaker (Broadcast)"),
}

@Serializable
data class BibleSyncMessage(
    val id: String,
    val cmd: String, // "nav" | "chat" | "announce"
    val userName: String,
    val passphrase: String = "BibleSync",
    val moduleKey: String = "KJV",
    val osisRef: String? = null,
    val chatText: String? = null,
    val timestamp: Long = 0L,
)

data class BibleSyncState(
    val mode: BibleSyncMode = BibleSyncMode.OFF,
    val userName: String = "HisWord User",
    val passphrase: String = "BibleSync",
    val events: List<BibleSyncMessage> = emptyList(),
)

object BibleSyncProtocol {
    const val MULTICAST_GROUP = "224.0.0.1"
    const val MULTICAST_PORT = 22272
    const val MAGIC_HEADER = "BSP/1.1"

    /**
     * Encode a CrossWire BibleSync BSP text packet.
     */
    fun encodePacket(msg: BibleSyncMessage): String = buildString {
        appendLine(MAGIC_HEADER)
        appendLine("cmd:${msg.cmd}")
        appendLine("user:${msg.userName}")
        appendLine("pass:${msg.passphrase}")
        appendLine("bible:${msg.moduleKey}")
        if (!msg.osisRef.isNullOrBlank()) appendLine("ref:${msg.osisRef}")
        if (!msg.chatText.isNullOrBlank()) appendLine("chat:${msg.chatText}")
    }

    /**
     * Decode a CrossWire BibleSync BSP packet, filtering by expected passphrase.
     */
    fun decodePacket(packet: String, expectedPassphrase: String? = null): BibleSyncMessage? {
        val lines = packet.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty() || !lines.first().startsWith("BSP/")) return null
        val fields = mutableMapOf<String, String>()
        for (line in lines.drop(1)) {
            val idx = line.indexOf(':')
            if (idx > 0) {
                fields[line.substring(0, idx).lowercase()] = line.substring(idx + 1).trim()
            }
        }
        val pass = fields["pass"] ?: "BibleSync"
        if (expectedPassphrase != null && pass != expectedPassphrase) return null
        val cmd = fields["cmd"] ?: return null
        val user = fields["user"] ?: "Unknown"
        return BibleSyncMessage(
            id = "bsp_${cmd}_${fields["ref"].orEmpty()}_${user.hashCode()}",
            cmd = cmd,
            userName = user,
            passphrase = pass,
            moduleKey = fields["bible"] ?: "KJV",
            osisRef = fields["ref"],
            chatText = fields["chat"],
        )
    }
}

class BibleSyncStore(private val settings: Settings) {
    private val _state = MutableStateFlow(
        BibleSyncState(
            userName = settings.getString("biblesync_user", "HisWord User"),
            passphrase = settings.getString("biblesync_pass", "BibleSync"),
        ),
    )
    val state: StateFlow<BibleSyncState> = _state.asStateFlow()

    fun configure(mode: BibleSyncMode, userName: String, passphrase: String) {
        val cleanUser = userName.trim().ifBlank { "HisWord User" }
        val cleanPass = passphrase.trim().ifBlank { "BibleSync" }
        settings.putString("biblesync_user", cleanUser)
        settings.putString("biblesync_pass", cleanPass)
        _state.value = _state.value.copy(mode = mode, userName = cleanUser, passphrase = cleanPass)
    }

    /**
     * Record an incoming or outgoing BibleSync event (bubble-to-top deduplication on `nav` osisRef, matching Bishop).
     */
    fun recordEvent(msg: BibleSyncMessage) {
        val current = _state.value
        val deduped = if (msg.cmd == "nav" && !msg.osisRef.isNullOrBlank()) {
            current.events.filterNot { it.cmd == "nav" && it.osisRef == msg.osisRef }
        } else {
            current.events
        }
        _state.value = current.copy(events = (listOf(msg) + deduped).take(50))
    }

    fun clearEvents() {
        _state.value = _state.value.copy(events = emptyList())
    }
}
