package com.adventdigital.hisword.data.sync

import com.russhwolf.settings.Settings
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.util.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class WebDavConfig(
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    val remotePath: String = "/HisWordSync/backup.json",
    val syncBookmarks: Boolean = true,
    val syncWorkspaces: Boolean = true,
    val syncReadingPlans: Boolean = true,
    val syncStudyPads: Boolean = true,
)

/**
 * BYO-Cloud NextCloud / WebDAV Sync Adapter (AN.14 — AndBible NextCloudAdapter parity):
 * Allows users to push/pull their v3 HisWord backup JSON to any self-hosted NextCloud or WebDAV endpoint
 * using standard HTTP Basic Auth (`PUT` / `GET`), with granular per-category sync toggles.
 */
class WebDavSyncClient(
    private val httpClient: HttpClient,
    private val settings: Settings,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadConfig(): WebDavConfig {
        val raw = settings.getStringOrNull(KEY_WEBDAV_CONFIG) ?: return WebDavConfig()
        return runCatching { json.decodeFromString<WebDavConfig>(raw) }.getOrDefault(WebDavConfig())
    }

    fun saveConfig(config: WebDavConfig) {
        settings.putString(KEY_WEBDAV_CONFIG, json.encodeToString(config))
    }

    fun buildEndpointUrl(config: WebDavConfig): String {
        val base = config.serverUrl.trim().trimEnd('/')
        val path = "/" + config.remotePath.trim().trimStart('/')
        return "$base$path"
    }

    suspend fun uploadBackup(payloadJson: String): Result<String> = runCatching {
        val cfg = loadConfig()
        require(cfg.serverUrl.startsWith("http")) { "Invalid WebDAV server URL." }
        val url = buildEndpointUrl(cfg)
        val authHeader = "Basic " + "${cfg.username}:${cfg.password}".encodeToByteArray().encodeBase64()
        val resp = httpClient.put(url) {
            header(HttpHeaders.Authorization, authHeader)
            contentType(ContentType.Application.Json)
            setBody(payloadJson)
        }
        if (!resp.status.isSuccess()) {
            error("WebDAV upload failed: HTTP ${resp.status.value}")
        }
        SyncEventLog.record(SyncLogLevel.SUCCESS, "WebDAV", "Uploaded backup (${payloadJson.length} bytes) to $url")
        "Uploaded ${payloadJson.length} bytes to WebDAV."
    }.onFailure {
        SyncEventLog.record(SyncLogLevel.ERROR, "WebDAV", it.message ?: "Upload failed")
    }

    suspend fun downloadBackup(): Result<String> = runCatching {
        val cfg = loadConfig()
        require(cfg.serverUrl.startsWith("http")) { "Invalid WebDAV server URL." }
        val url = buildEndpointUrl(cfg)
        val authHeader = "Basic " + "${cfg.username}:${cfg.password}".encodeToByteArray().encodeBase64()
        val resp = httpClient.get(url) {
            header(HttpHeaders.Authorization, authHeader)
        }
        if (!resp.status.isSuccess()) {
            error("WebDAV download failed: HTTP ${resp.status.value}")
        }
        val body = resp.bodyAsText()
        SyncEventLog.record(SyncLogLevel.SUCCESS, "WebDAV", "Downloaded backup (${body.length} bytes) from $url")
        body
    }.onFailure {
        SyncEventLog.record(SyncLogLevel.ERROR, "WebDAV", it.message ?: "Download failed")
    }

    companion object {
        private const val KEY_WEBDAV_CONFIG = "hisword_webdav_sync_config"
    }
}
