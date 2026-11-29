package com.arin.llm

import com.arin.data.AppSettings

/** One reachable provider. Address, key and model are used exactly as saved. */
data class Provider(
    val id: String,
    val label: String,
    val url: String,
    val key: String,
    val model: String,
    val local: Boolean = false
)

object Providers {

    const val LOCAL_ID = "local"
    const val CUSTOM_ID = "custom"

    val REMOTE_IDS: List<String> = listOf(
        "openai", "anthropic", "gemini", "groq", "deepseek", "openrouter"
    )

    private val LABELS = mapOf(
        "openai" to "OpenAI",
        "anthropic" to "Anthropic",
        "gemini" to "Gemini",
        "groq" to "Groq",
        "deepseek" to "DeepSeek",
        "openrouter" to "OpenRouter"
    )

    private val URLS = mapOf(
        "openai" to "https://api.openai.com/v1/chat/completions",
        "anthropic" to "https://api.anthropic.com/v1/messages",
        "gemini" to "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
        "groq" to "https://api.groq.com/openai/v1/chat/completions",
        "deepseek" to "https://api.deepseek.com/v1/chat/completions",
        "openrouter" to "https://openrouter.ai/api/v1/chat/completions"
    )

    private val DEFAULT_MODELS = mapOf(
        "openai" to "gpt-4o-mini",
        "anthropic" to "claude-3-5-sonnet-latest",
        "gemini" to "gemini-1.5-pro",
        "groq" to "llama-3.3-70b-versatile",
        "deepseek" to "deepseek-chat",
        "openrouter" to "auto"
    )

    const val LOCAL_URL = "http://127.0.0.1:11434/v1/chat/completions"
    const val LOCAL_MODEL = "llama3.2"

    fun label(id: String): String = when (id) {
        LOCAL_ID -> "Local model"
        CUSTOM_ID -> "Custom API"
        else -> LABELS[id] ?: id
    }

    fun defaultModel(id: String): String = DEFAULT_MODELS[id] ?: ""

    fun remote(id: String, settings: AppSettings): Provider? {
        val url = URLS[id] ?: return null
        val key = settings.keys[id].orEmpty()
        if (key.isBlank()) return null
        val model = settings.models[id]?.takeIf { it.isNotBlank() } ?: defaultModel(id)
        return Provider(id, label(id), url, key, model)
    }

    fun custom(settings: AppSettings): Provider? {
        if (settings.customUrl.isBlank()) return null
        return Provider(
            CUSTOM_ID,
            label(CUSTOM_ID),
            settings.customUrl.trim(),
            settings.customKey,
            settings.customModel.ifBlank { settings.models[CUSTOM_ID].orEmpty() }
        )
    }

    fun local(settings: AppSettings): Provider = Provider(
        LOCAL_ID,
        label(LOCAL_ID),
        LOCAL_URL,
        "",
        settings.models[LOCAL_ID]?.takeIf { it.isNotBlank() } ?: LOCAL_MODEL,
        local = true
    )

    /** The chosen provider, falling back to the first configured one, else null. */
    fun active(settings: AppSettings): Provider? {
        when (settings.activeProvider) {
            CUSTOM_ID -> custom(settings)?.let { return it }
            LOCAL_ID -> return local(settings)
            else -> remote(settings.activeProvider, settings)?.let { return it }
        }
        for (id in REMOTE_IDS) {
            remote(id, settings)?.let { return it }
        }
        custom(settings)?.let { return it }
        return null
    }
}
