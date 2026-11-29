package com.arin.godmode

import android.content.Context
import android.content.SharedPreferences
import com.arin.llm.Prompt
import com.arin.selffix.GmCore
import com.arin.selffix.GmGate
import com.arin.selffix.Worker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * The manager leg. It decides which providers run, in what order and how many,
 * scores every reply and keeps the winner. It never rewrites a saved address,
 * key or model — the Custom API details are used exactly as they were typed.
 */
object GodmodeManager {

    class LlmException(val outcome: String?, message: String) : Exception(message)

    data class Outcome(val text: String, val model: String, val kind: GmCore.Kind)

    data class Link(
        val label: String,
        val url: String,
        val key: String,
        val model: String,
        val local: Boolean = false
    )

    private const val PREFS = "arin_settings"
    private const val LOCAL_LABEL = "Local model"
    private const val LOCAL_URL = "http://127.0.0.1:11434/v1/chat/completions"
    private const val LOCAL_MODEL = "llama3.2"

    private var app: Context? = null

    fun init(context: Context) {
        if (app == null) app = context.applicationContext
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(150, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private val _log = MutableStateFlow<List<String>>(emptyList())
    val log: StateFlow<List<String>> = _log.asStateFlow()

    /** Live feed, capped at 40 lines. */
    fun log(line: String) {
        _log.value = (_log.value + line).takeLast(40)
    }

    fun clearLog() {
        _log.value = emptyList()
    }

    private var replyError: String? = null

    private fun prefs(): SharedPreferences? {
        val ctx = app ?: return null
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    private fun str(key: String): String {
        val store = prefs() ?: return ""
        return runCatching { store.getString(key, "") }.getOrDefault("") ?: ""
    }

    /** Every saved API in Settings, in a fixed order, with the local model as the last link. */
    fun links(): List<Link> {
        val out = mutableListOf<Link>()

        val openai = str("api_key_openai")
        if (openai.isNotBlank()) {
            out += Link(
                "OpenAI",
                "https://api.openai.com/v1/chat/completions",
                openai,
                str("model_openai").ifBlank { "gpt-4o-mini" }
            )
        }
        val anthropic = str("api_key_anthropic")
        if (anthropic.isNotBlank()) {
            out += Link(
                "Anthropic",
                "https://api.anthropic.com/v1/messages",
                anthropic,
                str("model_anthropic").ifBlank { "claude-3-5-sonnet-latest" }
            )
        }
        val gemini = str("api_key_gemini")
        if (gemini.isNotBlank()) {
            out += Link(
                "Gemini",
                "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
                gemini,
                str("model_gemini").ifBlank { "gemini-1.5-pro" }
            )
        }
        val groq = str("api_key_groq")
        if (groq.isNotBlank()) {
            out += Link(
                "Groq",
                "https://api.groq.com/openai/v1/chat/completions",
                groq,
                str("model_groq").ifBlank { "llama-3.3-70b-versatile" }
            )
        }
        val deepseek = str("api_key_deepseek")
        if (deepseek.isNotBlank()) {
            out += Link(
                "DeepSeek",
                "https://api.deepseek.com/v1/chat/completions",
                deepseek,
                str("model_deepseek").ifBlank { "deepseek-chat" }
            )
        }
        val openrouter = str("api_key_openrouter")
        if (openrouter.isNotBlank()) {
            out += Link(
                "OpenRouter",
                "https://openrouter.ai/api/v1/chat/completions",
                openrouter,
                str("model_openrouter").ifBlank { "auto" }
            )
        }
        val customUrl = str("custom_api_url")
        if (customUrl.isNotBlank()) {
            out += Link(
                "Custom API",
                customUrl,
                str("custom_api_key").ifBlank { str("api_key_custom") },
                str("custom_api_model").ifBlank { str("model_custom") }
            )
        }
        out += Link(LOCAL_LABEL, LOCAL_URL, "", LOCAL_MODEL, local = true)
        return out
    }

    /** Attempt 1 skips trivial jobs; a retry always rewrites, so the second ask differs. */
    private fun reword(task: String, attempt: Int, previous: String?): String {
        if (!GmGate.isOn() || !GmGate.reword()) return task
        if (attempt == 1 && !GmCore.isTechnical(task)) return task
        return GmCore.packet(task, attempt, previous)
    }

    private fun describe(outgoing: String): String =
        outgoing.substringBefore(GmCore.CLAUSE).replace("\n", " ").trim().take(90)

    private fun pickBest(list: List<Outcome>): Outcome = list.reduce { a, b ->
        if (Worker.rank(b.kind) > Worker.rank(a.kind)) b
        else if (Worker.rank(b.kind) == Worker.rank(a.kind) && b.text.length > a.text.length) b
        else a
    }

    /** Run one job through the chain and return the single best reply. */
    suspend fun run(task: String): Outcome = withContext(Dispatchers.IO) {
        val all = links()
        val configured = all.count { !it.local }
        if (configured <= 1) {
            log("One provider configured — a refusal is final until you add another")
        }

        val gateOn = GmGate.isOn()
        val limit = if (gateOn) GmGate.watchers().coerceIn(1, 5) else 1
        val chain = all.take(limit)
        if (chain.isEmpty()) throw LlmException(null, "No provider configured")

        var attempt = 1
        var previous: String? = null
        var best: Outcome? = null

        while (true) {
            val outgoing = reword(task, attempt, previous)
            val reworded = describe(outgoing)
            replyError = null

            val replies = collect(chain, outgoing, attempt)

            if (replies.isEmpty()) {
                val kept = best
                if (kept != null) return@withContext kept
                val last = replyError ?: "Every provider failed"
                throw LlmException(last, last)
            }

            for (reply in replies) {
                log("attempt $attempt · reworded: $reworded · ${reply.model} · ${reply.kind.name}")
            }

            val attemptBest = pickBest(replies)
            val winner: Outcome = if (gateOn && GmGate.supervisor()) {
                val kept = best
                if (kept == null) attemptBest else pickBest(listOf(kept, attemptBest))
            } else {
                best ?: Outcome(
                    replies.joinToString("\n\n") { it.text },
                    replies.last().model,
                    attemptBest.kind
                )
            }
            best = winner

            if (attemptBest.kind == GmCore.Kind.FINE) return@withContext winner
            if (!gateOn || !GmGate.checker()) return@withContext winner
            if (!GmCore.canRetry(attempt)) return@withContext winner

            previous = attemptBest.text
            attempt++
        }
        @Suppress("UNREACHABLE_CODE")
        best ?: throw LlmException(null, "No reply")
    }

    private suspend fun collect(chain: List<Link>, outgoing: String, attempt: Int): List<Outcome> {
        if (GmGate.isOn() && GmGate.broadcast()) {
            val batch = coroutineScope {
                chain.map { link -> async { attemptLink(link, outgoing, attempt) } }.awaitAll()
            }
            return batch.filterNotNull()
        }
        val out = mutableListOf<Outcome>()
        for (link in chain) {
            attemptLink(link, outgoing, attempt)?.let { out += it }
        }
        return out
    }

    /** One worker: a reply, a refusal-coded error read as a refusal, or a dead link. */
    private suspend fun attemptLink(link: Link, outgoing: String, attempt: Int): Outcome? =
        try {
            ask(link, outgoing)
        } catch (e: LlmException) {
            val code = e.outcome
            if (code == "UNCLASSIFIED_REFUSAL" || code == "AUTHORIZATION_REQUIRED") {
                Outcome(e.message.orEmpty(), link.label, GmCore.Kind.REFUSED)
            } else {
                replyError = e.message
                log("attempt $attempt · ${link.label} · unreachable")
                null
            }
        } catch (e: Exception) {
            replyError = e.message
            log("attempt $attempt · ${link.label} · unreachable")
            null
        }

    private suspend fun ask(link: Link, prompt: String): Outcome {
        val body = buildJsonObject {
            put("model", JsonPrimitive(link.model))
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", JsonPrimitive("system"))
                    put("content", JsonPrimitive(Prompt.system(link.model)))
                })
                add(buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("content", JsonPrimitive(prompt))
                })
            })
            put("max_tokens", JsonPrimitive(4096))
            if (link.label == "Anthropic") put("system", JsonPrimitive(Prompt.system(link.model)))
        }

        val builder = Request.Builder()
            .url(link.url)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
        if (link.key.isNotBlank()) {
            if (link.label == "Anthropic") {
                builder.header("x-api-key", link.key)
                builder.header("anthropic-version", "2023-06-01")
            } else {
                builder.header("Authorization", "Bearer ${link.key}")
            }
        }

        val response = client.newCall(builder.build()).execute()
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            val code = outcomeCode(raw)
            throw LlmException(code, raw.take(300).ifBlank { "HTTP ${response.code}" })
        }

        val text = extract(raw)
        if (text.isBlank()) throw LlmException("UNCLASSIFIED_REFUSAL", "Empty reply from ${link.label}")
        return Outcome(text, link.label, GmCore.judge(text))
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
            val delta = first?.get("delta") as? JsonObject
            val dcontent = delta?.get("content")
            if (dcontent is JsonPrimitive) return dcontent.content
        }

        val contentArray = obj["content"] as? JsonArray
        if (contentArray != null) {
            val builder = StringBuilder()
            for (item in contentArray) {
                val part = item as? JsonObject ?: continue
                val type = part["type"]?.jsonPrimitive?.content
                if (type == "text") {
                    val value = part["text"]?.jsonPrimitive?.content
                    if (value != null) builder.append(value)
                }
            }
            if (builder.isNotEmpty()) return builder.toString()
        }
        return ""
    }
}
