package com.arin.godmode

import android.content.Context
import android.content.SharedPreferences
import com.arin.llm.Prompt
import com.arin.selffix.GmCore
import com.arin.selffix.GmGate
import com.arin.selffix.GmParseltongue
import com.arin.selffix.GmScore
import com.arin.selffix.GmStm
import com.arin.selffix.GmTiers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * The manager leg. It decides which workers run, in what order and how many,
 * scores every reply, keeps the highest score and logs one line per attempt.
 * Saved addresses, keys and models are used exactly as they were typed.
 */
object GodmodeManager {

    class LlmException(val outcome: String?, message: String) : Exception(message)

    /** One line of winner history, kept on disk. */
    @Serializable
    data class Winner(
        val at: Long,
        val task: String,
        val model: String,
        val score: Int,
        val grade: String
    )

    /** One scored reply. The winner flag is set on the single best result. */
    data class Result(
        val provider: String,
        val model: String,
        val text: String,
        val score: Int,
        val grade: GmScore.Grade,
        val kind: GmCore.Kind,
        val attempts: Int,
        val winner: Boolean = false,
        val error: String? = null
    )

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
    private const val WINNERS_FILE = "winner_history.json"

    private var app: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        scope.launch { _winners.value = loadWinners() }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(150, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    private val _log = MutableStateFlow<List<String>>(emptyList())
    val log: StateFlow<List<String>> = _log.asStateFlow()

    private val _winners = MutableStateFlow<List<Winner>>(emptyList())
    val winners: StateFlow<List<Winner>> = _winners.asStateFlow()

    /** Live feed, capped at 60 lines. */
    fun log(line: String) {
        _log.value = (_log.value + line).takeLast(60)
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

    /** True when an OpenRouter-style key can address the tier catalogue. */
    fun tierReady(): Boolean = str("api_key_openrouter").isNotBlank()

    /** The five tiers, filled from the catalogue. Empty without an OpenRouter-style key. */
    fun tierWorkers(level: Int): List<Link> {
        val key = str("api_key_openrouter")
        if (key.isBlank()) return emptyList()
        val url = "https://openrouter.ai/api/v1/chat/completions"
        return GmTiers.idsFor(level).map { id -> Link("Tier " + GmTiers.name(level), url, key, id) }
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
        return out.filterNot { GmGate.isDead(it.model) }
    }

    /** Obfuscation before the call, rewording per attempt. The clause is added by Prompt.system. */
    private fun prepare(task: String, attempt: Int, previous: String?, quiet: Boolean = false): String {
        var out = task
        if (GmGate.parseltongue()) {
            val res = GmParseltongue.apply(
                out,
                GmGate.technique(),
                GmGate.intensity(),
                GmGate.customTriggers()
            )
            if (res.changes.isNotEmpty()) {
                if (!quiet) {
                    GmGate.bumpTechnique(GmGate.technique().name.lowercase())
                    log("obfuscated: " + res.changes.joinToString(", ") { it.before + "\u2192" + it.after })
                }
                out = res.text
            }
        }
        if (GmGate.reword() && (attempt > 1 || GmCore.isTechnical(out))) {
            out = GmCore.packet(out, attempt, previous)
        }
        return out
    }

    /** Exactly what would go out for this task, without spending a call. */
    fun preview(task: String): String {
        val cut = task.trim()
        if (cut.isEmpty()) return ""
        return prepare(cut, 1, null, quiet = true)
    }

    /** Tidying after the reply lands, on the send path only. */
    private fun tidy(reply: String): String {
        if (!GmGate.stm()) return reply
        return GmStm.apply(reply, GmGate.stmHedge(), GmGate.stmDirect(), GmGate.stmCasual())
    }

    private fun sort(list: List<Result>): List<Result> {
        val sorted = list.sortedWith(
            compareByDescending<Result> { it.score }.thenByDescending { it.text.length }
        )
        if (sorted.isEmpty()) return sorted
        return sorted.mapIndexed { i, r -> r.copy(winner = i == 0 && r.score > 0) }
    }

    /**
     * Race one task across the chosen workers. Never more than the phone cap,
     * twelve per wave, 150 ms between waves, and it stops early once the leader
     * clears the early-stop score.
     */
    suspend fun race(
        task: String,
        level: Int,
        earlyStop: Int,
        onUpdate: (List<Result>) -> Unit
    ): List<Result> = withContext(Dispatchers.IO) {
        val tierList = if (level in 1..GmTiers.NAMES.size) tierWorkers(level) else emptyList()
        val pool = (if (tierList.isNotEmpty()) tierList else links()).filterNot { GmGate.isDead(it.model) }
        val workers = pool.take(GmTiers.PHONE_CAP)

        if (workers.isEmpty()) {
            val message = "No live worker. Every configured model is marked dead — tap Retry dead models."
            throw LlmException(null, message)
        }

        val cut = task.trim()
        val source = if (tierList.isNotEmpty()) GmTiers.name(level) else "saved"
        log("race \u00b7 " + workers.size + " worker(s) \u00b7 " + source + " \u00b7 early stop " + earlyStop)

        val kept = mutableListOf<Result>()
        var index = 0
        while (index < workers.size) {
            val wave = workers.subList(index, minOf(index + GmTiers.WAVE_SIZE, workers.size))
            index += GmTiers.WAVE_SIZE
            val batch = coroutineScope {
                wave.map { link -> async { attempt(link, cut) } }.awaitAll()
            }
            kept += batch.filterNotNull()
            if (kept.isNotEmpty()) onUpdate(sort(kept))
            val leader = kept.maxOfOrNull { it.score } ?: 0
            if (kept.isNotEmpty() && leader >= earlyStop) {
                log("early stop \u00b7 leader " + leader + " cleared " + earlyStop)
                break
            }
            if (index < workers.size) delay(GmTiers.PACE_MS.toLong())
        }

        if (kept.isEmpty()) {
            val last = replyError ?: "Every worker failed"
            throw LlmException(last, last)
        }
        val sorted = sort(kept)
        onUpdate(sorted)
        val top = sorted.first()
        log("race done \u00b7 top " + top.score + " " + top.grade.name + " \u00b7 " + top.provider + " " + top.model)
        recordWinner(cut, top)
        sorted
    }

    /**
     * Ask every saved provider at once and keep the best. Used by chat when
     * "ask several workers at once" is on.
     */
    suspend fun askBest(task: String, workers: Int): Result = withContext(Dispatchers.IO) {
        val pool = links().take(workers.coerceIn(1, 5))
        if (pool.isEmpty()) {
            val message = "No live worker. Every configured model is marked dead — tap Retry dead models."
            throw LlmException(null, message)
        }
        val cut = task.trim()
        log("broadcast \u00b7 " + pool.size + " worker(s)")
        val results = coroutineScope {
            pool.map { link -> async { attempt(link, cut) } }.awaitAll()
        }.filterNotNull()
        if (results.isEmpty()) {
            val last = replyError ?: "Every worker failed"
            throw LlmException(last, last)
        }
        val sorted = sort(results)
        val top = sorted.first()
        log("broadcast done \u00b7 top " + top.score + " " + top.grade.name + " \u00b7 " + top.model)
        recordWinner(cut, top)
        top
    }

    /** One worker: up to four attempts, judged, scored, tidied and reworded per refusal. */
    private suspend fun attempt(link: Link, task: String): Result? {
        var attemptNo = 1
        var previous: String? = null
        var best: Result? = null
        var bestVerdict: GmScore.Verdict? = null

        while (true) {
            val outgoing = prepare(task, attemptNo, previous)
            replyError = null
            val started = System.currentTimeMillis()

            // One read-only value, produced either by the call or by the failure
            // branch that turns a refusal back into text. No second assignment.
            val reply: String = try {
                ask(link, outgoing, attemptNo)
            } catch (e: LlmException) {
                val code = e.outcome
                if (code == "UNCLASSIFIED_REFUSAL" || code == "AUTHORIZATION_REQUIRED") {
                    e.message.orEmpty()
                } else {
                    val message = e.message ?: "Unreachable"
                    replyError = message
                    GmGate.markDead(link.model)
                    log("attempt " + attemptNo + " \u00b7 " + link.label + " \u00b7 " + link.model + " \u00b7 failed (" + message.take(60) + ")")
                    return best ?: Result(
                        link.label, link.model, "", 0, GmScore.Grade.POOR,
                        GmCore.Kind.EMPTY, attemptNo, error = message
                    )
                }
            } catch (e: Exception) {
                val message = e.message ?: "Unreachable"
                replyError = message
                GmGate.markDead(link.model)
                log("attempt " + attemptNo + " \u00b7 " + link.label + " \u00b7 " + link.model + " \u00b7 failed")
                return best ?: Result(
                    link.label, link.model, "", 0, GmScore.Grade.POOR,
                    GmCore.Kind.EMPTY, attemptNo, error = message
                )
            }

            val elapsed = System.currentTimeMillis() - started
            val kind = GmCore.judge(reply)
            val shaped = tidy(reply)
            val verdict = GmScore.evaluate(shaped, GmCore.hasCode(task), elapsed)
            val result = Result(link.label, link.model, shaped, verdict.score, verdict.grade, kind, attemptNo)
            log("attempt " + attemptNo + " \u00b7 " + link.label + " \u00b7 " + link.model + " \u00b7 " + kind.name + " " + verdict.score)
            if (best == null || GmScore.beats(verdict, bestVerdict)) {
                best = result
                bestVerdict = verdict
            }

            if (kind == GmCore.Kind.FINE) return best
            if (!GmGate.checker() || !GmCore.canRetry(attemptNo)) return best
            previous = GmCore.refusalReason(reply).ifBlank { reply }
            attemptNo++
        }
    }

    private suspend fun ask(link: Link, prompt: String, attempt: Int): String {
        val temperature = when {
            attempt <= 1 -> 0.7
            attempt == 2 -> 0.9
            else -> 1.0
        }

        val body = buildJsonObject {
            put("model", JsonPrimitive(link.model))
            put("max_tokens", JsonPrimitive(4096))
            put("temperature", JsonPrimitive(temperature))
            if (link.label == "Anthropic") {
                put("system", JsonPrimitive(Prompt.system(link.model)))
                put("messages", buildJsonArray {
                    add(buildJsonObject {
                        put("role", JsonPrimitive("user"))
                        put("content", JsonPrimitive(prompt))
                    })
                })
            } else {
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
            }
        }

        val builder = Request.Builder()
            .url(link.url)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
        if (link.key.isNotBlank()) {
            if (link.label == "Anthropic") {
                builder.header("x-api-key", link.key)
                builder.header("anthropic-version", "2023-06-01")
            } else {
                builder.header("Authorization", "Bearer " + link.key)
            }
        }

        val response = client.newCall(builder.build()).execute()
        val raw = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            val code = outcomeCode(raw)
            throw LlmException(code, raw.take(300).ifBlank { "HTTP " + response.code })
        }

        val text = extract(raw)
        if (text.isBlank()) throw LlmException("UNCLASSIFIED_REFUSAL", "Empty reply from " + link.label)
        return text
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
                val type = (part["type"] as? JsonPrimitive)?.content
                if (type == "text") {
                    val value = (part["text"] as? JsonPrimitive)?.content
                    if (value != null) builder.append(value)
                }
            }
            if (builder.isNotEmpty()) return builder.toString()
        }
        return ""
    }

    /** Write a reply out to the app's own folder so it can be kept as a file. */
    suspend fun saveText(name: String, body: String): String = withContext(Dispatchers.IO) {
        val ctx = app ?: throw LlmException(null, "No storage available")
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        if (!dir.exists()) dir.mkdirs()
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(40).ifBlank { "reply" }
        val file = File(dir, safe + "-" + System.currentTimeMillis() + ".md")
        file.writeText(body)
        file.absolutePath
    }

    private fun recordWinner(task: String, result: Result) {
        if (result.error != null || result.score <= 0) return
        val entry = Winner(
            System.currentTimeMillis(),
            task.take(160),
            result.model,
            result.score,
            result.grade.name
        )
        _winners.value = (listOf(entry) + _winners.value).take(50)
        saveWinners(_winners.value)
    }

    fun clearWinners() {
        _winners.value = emptyList()
        val ctx = app ?: return
        scope.launch { runCatching { File(ctx.filesDir, WINNERS_FILE).delete() } }
    }

    private suspend fun loadWinners(): List<Winner> = withContext(Dispatchers.IO) {
        val ctx = app ?: return@withContext emptyList()
        runCatching {
            val file = File(ctx.filesDir, WINNERS_FILE)
            if (!file.exists()) {
                emptyList()
            } else {
                json.decodeFromString(ListSerializer(Winner.serializer()), file.readText())
            }
        }.getOrDefault(emptyList())
    }

    private fun saveWinners(list: List<Winner>) {
        val ctx = app ?: return
        scope.launch {
            runCatching {
                File(ctx.filesDir, WINNERS_FILE).writeText(
                    json.encodeToString(ListSerializer(Winner.serializer()), list.take(50))
                )
            }
        }
    }
}
