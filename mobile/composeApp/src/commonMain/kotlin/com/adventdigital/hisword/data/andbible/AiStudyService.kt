package com.adventdigital.hisword.data.andbible

import com.russhwolf.settings.Settings
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
enum class AiProviderType(val label: String, val defaultModel: String, val defaultBaseUrl: String) {
    GEMINI("Google Gemini", "gemini-2.0-flash", "https://generativelanguage.googleapis.com/v1beta"),
    OPENAI("OpenAI", "gpt-4o-mini", "https://api.openai.com/v1"),
    ANTHROPIC("Anthropic Claude", "claude-3-5-haiku-latest", "https://api.anthropic.com/v1"),
    CUSTOM_OPENAI("Custom / Local Ollama", "llama3.2", "http://10.0.2.2:11434/v1"),
}

@Serializable
data class AiProviderConfig(
    val provider: AiProviderType = AiProviderType.GEMINI,
    val apiKey: String = "",
    val model: String = AiProviderType.GEMINI.defaultModel,
    val customBaseUrl: String = "",
)

/**
 * Optional BYO-Key AI Study Assistant Service (AN.15):
 * 100% opt-in; executes directly against user's chosen provider using their own API key
 * and caches every generated study note locally in [AndBibleStore] for offline review.
 */
class AiStudyService(
    private val httpClient: HttpClient,
    private val settings: Settings,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadConfig(): AiProviderConfig {
        val raw = settings.getStringOrNull(KEY_AI_CONFIG) ?: return AiProviderConfig()
        return runCatching { json.decodeFromString<AiProviderConfig>(raw) }.getOrDefault(AiProviderConfig())
    }

    fun saveConfig(config: AiProviderConfig) {
        settings.putString(KEY_AI_CONFIG, json.encodeToString(config))
    }

    fun renderPrompt(template: AiPromptTemplate, reference: String, moduleKey: String, passageText: String): String {
        return template.userTemplate
            .replace("{{reference}}", reference)
            .replace("{{module}}", moduleKey)
            .replace("{{text}}", passageText)
    }

    suspend fun runStudyPrompt(
        prompt: AiPromptTemplate,
        reference: String,
        moduleKey: String,
        passageText: String,
    ): Result<AiCachedStudy> = runCatching {
        val cfg = loadConfig()
        if (cfg.provider != AiProviderType.CUSTOM_OPENAI && cfg.apiKey.isBlank()) {
            error("Enter your ${cfg.provider.label} API key in AI Settings first.")
        }
        val rendered = renderPrompt(prompt, reference, moduleKey, passageText)
        val model = cfg.model.ifBlank { cfg.provider.defaultModel }
        val baseUrl = cfg.customBaseUrl.ifBlank { cfg.provider.defaultBaseUrl }.trimEnd('/')

        val responseText = when (cfg.provider) {
            AiProviderType.GEMINI -> {
                val url = "$baseUrl/models/$model:generateContent?key=${cfg.apiKey.trim()}"
                val payload = """{"contents":[{"parts":[{"text":${json.encodeToString("${prompt.systemPrompt}\n\n$rendered")}}]}]}"""
                val resp = httpClient.post(url) {
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
                if (!resp.status.isSuccess()) error("Gemini HTTP ${resp.status.value}: ${resp.bodyAsText().take(200)}")
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content
                    ?: "Empty response from Gemini."
            }
            AiProviderType.ANTHROPIC -> {
                val url = "$baseUrl/messages"
                val payload = """{"model":${json.encodeToString(model)},"max_tokens":1024,"system":${json.encodeToString(prompt.systemPrompt)},"messages":[{"role":"user","content":${json.encodeToString(rendered)}}]}"""
                val resp = httpClient.post(url) {
                    header("x-api-key", cfg.apiKey.trim())
                    header("anthropic-version", "2023-06-01")
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
                if (!resp.status.isSuccess()) error("Anthropic HTTP ${resp.status.value}: ${resp.bodyAsText().take(200)}")
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                root["content"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content
                    ?: "Empty response from Anthropic."
            }
            AiProviderType.OPENAI, AiProviderType.CUSTOM_OPENAI -> {
                val url = "$baseUrl/chat/completions"
                val payload = """{"model":${json.encodeToString(model)},"messages":[{"role":"system","content":${json.encodeToString(prompt.systemPrompt)}},{"role":"user","content":${json.encodeToString(rendered)}}]}"""
                val resp = httpClient.post(url) {
                    if (cfg.apiKey.isNotBlank()) header(HttpHeaders.Authorization, "Bearer ${cfg.apiKey.trim()}")
                    contentType(ContentType.Application.Json)
                    setBody(payload)
                }
                if (!resp.status.isSuccess()) error("${cfg.provider.label} HTTP ${resp.status.value}: ${resp.bodyAsText().take(200)}")
                val root = json.parseToJsonElement(resp.bodyAsText()).jsonObject
                root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("message")?.jsonObject
                    ?.get("content")?.jsonPrimitive?.content
                    ?: "Empty response."
            }
        }

        val cached = AiCachedStudy(
            id = "ai_${Clock.System.now().toEpochMilliseconds()}",
            promptName = prompt.name,
            passageRef = reference,
            moduleKey = moduleKey,
            provider = cfg.provider.label,
            model = model,
            responseText = responseText.trim(),
            createdAt = Clock.System.now().toString(),
        )
        AndBibleStore.addAiCacheEntry(settings, cached)
        cached
    }

    companion object {
        private const val KEY_AI_CONFIG = "hisword_ai_provider_config"
    }
}
