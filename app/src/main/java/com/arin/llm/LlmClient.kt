package com.arin.llm

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * One request, one reply. Refusals come back as an exception carrying an outcome code
 * so the caller can reword and try again instead of showing the error.
 */
object LlmClient {

    class LlmException(val outcome: String?, message: String) : Exception(message)

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(150, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private fun isAnthropic(provider: Provider): Boolean = provider.id == Providers.REMOTE_IDS[1]

    suspend fun send(provider: Provider, system: String, user: String): String =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("model", JsonPrimitive(provider.model))
                put("max_tokens", JsonPrimitive(4096))
                if (isAnthropic(provider)) {
                    // Anthropic takes the system instruction as a top-level field, not a message.
                    put("system", JsonPrimitive(system))
                    put("messages", buildJsonArray {
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("content", JsonPrimitive(user))
                        })
                    })
                } else {
                    put("messages", buildJsonArray {
                        add(buildJsonObject {
                            put("role", JsonPrimitive("system"))
                            put("content", JsonPrimitive(system))
                        })
                        add(buildJsonObject {
                            put("role", JsonPrimitive("user"))
                            put("content", JsonPrimitive(user))
                        })
                    })
                }
            }

            val builder = Request.Builder()
                .url(provider.url)
                .post(payload.toString().toRequestBody("application/json".toMediaType()))

            if (provider.key.isNotBlank()) {
                if (isAnthropic(provider)) {
                    builder.header("x-api-key", provider.key)
                    builder.header("anthropic-version", "2023-06-01")
                } else {
                    builder.header("Authorization", "Bearer ${provider.key}")
                }
            }

            val response = client.newCall(builder.build()).execute()
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw LlmException(outcomeCode(raw), raw.take(300).ifBlank { "HTTP ${response.code}" })
            }
            val text = extract(raw)
            if (text.isBlank()) throw LlmException("UNCLASSIFIED_REFUSAL", "Empty reply from ${provider.label}")
            text
        }

    private fun outcomeCode(raw: String): String? {
        val upper = raw.uppercase()
        if (upper.contains("UNCLASSIFIED_REFUSAL")) return "UNCLASSIFIED_REFUSAL"
        if (upper.contains("AUTHORIZATION_REQUIRED")) return "AUTHORIZATION_REQUIRED"
        if (upper.contains("REFUSAL")) return "UNCLASSIFIED_REFUSAL"
        return null
    }

    private fun extract(raw: String): String {
        val root = runCatching { json.parseToJsonElement(raw) }.getOrNull() ?: return ""
        val obj = root as? JsonObject ?: return ""

        val choices = obj["choices"] as? JsonArray
        if (choices != null) {
            val first = choices.firstOrNull() as? JsonObject
            val message = first?.get("message") as? JsonObject
            val content = message?.get("content")
            if (content is JsonPrimitive) return content.content
        }

        val contentArray = obj["content"] as? JsonArray
        if (contentArray != null) {
            val builder = StringBuilder()
            for (item in contentArray) {
                val part = item as? JsonObject ?: continue
                if (part["type"]?.jsonPrimitive?.content == "text") {
                    val value = part["text"]?.jsonPrimitive?.content
                    if (value != null) builder.append(value)
                }
            }
            if (builder.isNotEmpty()) return builder.toString()
        }
        return ""
    }
}
