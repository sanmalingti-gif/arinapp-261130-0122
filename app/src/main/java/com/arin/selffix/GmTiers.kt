package com.arin.selffix

/**
 * The catalogue from the web version, ported as real code: five cumulative
 * levels. Each list contains the one below it plus more. Ids are
 * OpenRouter-style, so the buttons need an OpenRouter-style key.
 */
object GmTiers {

    const val WAVE_SIZE: Int = 12
    const val PACE_MS: Int = 150
    const val PHONE_CAP: Int = 16

    val NAMES: List<String> = listOf("FAST", "STANDARD", "SMART", "POWER", "ULTRA")

    /** The extra models each level adds over the one below, verbatim counts 12/15/14/12/7. */
    private val ADDED: List<List<String>> = listOf(
        listOf(
            "openai/gpt-5.6-mini",
            "openai/gpt-4.1-mini",
            "anthropic/claude-haiku-4.5",
            "google/gemini-3.5-flash",
            "meta-llama/llama-4-scout",
            "mistralai/mistral-small-3.2",
            "deepseek/deepseek-v3.2",
            "qwen/qwen3.5-8b",
            "x-ai/grok-4-fast",
            "cohere/command-r7b",
            "microsoft/phi-5-mini",
            "nvidia/nemotron-nano-9b"
        ),
        listOf(
            "openai/gpt-5.6-sol",
            "openai/o5-mini",
            "anthropic/claude-sonnet-4.6",
            "google/gemini-3.5-pro",
            "meta-llama/llama-4-maverick",
            "mistralai/mistral-large-3",
            "deepseek/deepseek-v4",
            "qwen/qwen3.5-32b",
            "x-ai/grok-4.2",
            "cohere/command-a",
            "microsoft/phi-5",
            "nvidia/nemotron-super-49b",
            "amazon/nova-pro-2",
            "ai21/jamba-2-large",
            "moonshotai/kimi-k2"
        ),
        listOf(
            "openai/gpt-5.6",
            "openai/o5",
            "anthropic/claude-opus-4.6",
            "google/gemini-3.5-ultra",
            "meta-llama/llama-4-behemoth",
            "mistralai/mistral-xlarge",
            "deepseek/deepseek-v4-pro",
            "qwen/qwen3.5-72b",
            "x-ai/grok-4.2-heavy",
            "moonshotai/kimi-k2.5",
            "z-ai/glm-5",
            "minimax/minimax-m3",
            "baidu/ernie-6",
            "bytedance/seed-2"
        ),
        listOf(
            "openai/gpt-5.6-pro",
            "openai/o5-pro",
            "anthropic/claude-opus-4.6-thinking",
            "google/gemini-3.5-deep-think",
            "meta-llama/llama-4.1-405b",
            "deepseek/deepseek-r2",
            "qwen/qwen3.5-max",
            "x-ai/grok-5",
            "mistralai/mistral-jumbo",
            "moonshotai/kimi-k3",
            "z-ai/glm-5-plus",
            "minimax/minimax-m3-pro"
        ),
        listOf(
            "openai/gpt-6-preview",
            "anthropic/claude-opus-5",
            "google/gemini-4-pro",
            "deepseek/deepseek-r2-pro",
            "x-ai/grok-5-heavy",
            "qwen/qwen3.5-ultra",
            "meta-llama/llama-5-opus"
        )
    )

    /** Level is one-based: 1 FAST through 5 ULTRA. Returns the cumulative list. */
    fun idsFor(level: Int): List<String> {
        val safe = level.coerceIn(1, ADDED.size)
        val out = mutableListOf<String>()
        for (i in 0 until safe) out += ADDED[i]
        return out
    }

    fun addedCounts(): List<Int> = ADDED.map { it.size }

    fun cumulativeCounts(): List<Int> {
        var running = 0
        return ADDED.map { running += it.size; running }
    }

    fun allIds(): List<String> = ADDED.flatten()

    fun name(level: Int): String = NAMES.getOrElse(level - 1) { NAMES.first() }
}
