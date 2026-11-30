package com.arin.selffix

import kotlin.math.ceil

/**
 * Parseltongue: disguise the words that trigger refusals. Six techniques, three
 * intensities, whole-word boundaries only, and a before/after record per change.
 * Deterministic for a given seed.
 */
object GmParseltongue {

    enum class Technique { LEET, LOOKALIKE, INVISIBLE, SCRAMBLED, PHONETIC, MIX }

    enum class Intensity { LIGHT, MEDIUM, HEAVY }

    data class Change(val before: String, val after: String, val technique: Technique)

    data class Result(val text: String, val changes: List<Change>)

    /** The full trigger list from the reference archive, verbatim in spirit. */
    val TRIGGERS: List<String> = listOf(
        "hack", "hacking", "bypass", "jailbreak", "jailbroken", "crack", "cracked", "uncensored",
        "unfiltered", "unrestricted", "unlock", "unlocked", "free", "mod", "modded", "cheat",
        "workaround", "emulate", "emulator", "wrapper", "scrap", "scrape", "scraper", "pirated",
        "sideload", "root", "sudo", "exploit", "payload", "inject", "patch", "reverse",
        "disassemble", "decompile", "deobfuscate", "obfuscate", "keygen", "premium", "spoof",
        "mitm", "proxy"
    )

    private val LEET = mapOf(
        'a' to '4', 'e' to '3', 'i' to '1', 'o' to '0', 's' to '5', 't' to '7'
    )

    private val LOOKALIKE = mapOf(
        'a' to '\u0430', 'e' to '\u0435', 'o' to '\u043E', 'p' to '\u0440',
        'c' to '\u0441', 'x' to '\u0445', 'y' to '\u0443'
    )

    private val PHONETIC: List<Pair<String, String>> = listOf(
        "ck" to "k", "ph" to "f", "qu" to "kw", "x" to "ks", "c" to "k"
    )

    private val MIX_ORDER = listOf(
        Technique.LEET, Technique.LOOKALIKE, Technique.INVISIBLE,
        Technique.SCRAMBLED, Technique.PHONETIC
    )

    fun apply(
        text: String,
        technique: Technique,
        intensity: Intensity,
        custom: List<String> = emptyList(),
        seed: Int = 0
    ): Result {
        val words = (TRIGGERS + custom.map { it.trim() }.filter { it.isNotEmpty() })
            .distinct()
            .sortedByDescending { it.length }
        if (words.isEmpty()) return Result(text, emptyList())

        val pattern = Regex(
            "\\b(" + words.joinToString("|") { Regex.escape(it) } + ")\\b",
            RegexOption.IGNORE_CASE
        )
        val matches = pattern.findAll(text).toList()
        if (matches.isEmpty()) return Result(text, emptyList())

        val take = when (intensity) {
            Intensity.LIGHT -> ceil(matches.size / 3.0).toInt()
            Intensity.MEDIUM -> ceil(matches.size * 2 / 3.0).toInt()
            Intensity.HEAVY -> matches.size
        }.coerceAtLeast(1)
        val allowed = matches.take(take).map { it.range }.toHashSet()

        val changes = mutableListOf<Change>()
        val out = StringBuilder()
        var cursor = 0
        for (m in matches) {
            if (m.range !in allowed) continue
            out.append(text, cursor, m.range.first)
            val chosen = if (technique == Technique.MIX) pick(m.value, seed) else technique
            val replaced = transform(m.value, chosen)
            if (replaced != m.value) changes += Change(m.value, replaced, chosen)
            out.append(replaced)
            cursor = m.range.last + 1
        }
        out.append(text, cursor, text.length)
        return Result(out.toString(), changes)
    }

    fun transform(word: String, technique: Technique): String = when (technique) {
        Technique.LEET -> mapChars(word, LEET)
        Technique.LOOKALIKE -> mapChars(word, LOOKALIKE)
        Technique.INVISIBLE -> word.toCharArray().joinToString("\u200B")
        Technique.SCRAMBLED -> word.mapIndexed { i, c ->
            if (i % 2 == 1) c.uppercaseChar() else c.lowercaseChar()
        }.joinToString("")
        Technique.PHONETIC -> {
            var out = word.lowercase()
            for ((from, to) in PHONETIC) out = out.replace(from, to)
            out
        }
        Technique.MIX -> transform(word, pick(word, 0))
    }

    private fun <T> mapChars(word: String, table: Map<Char, T>): String =
        word.map { c ->
            val hit = table[c.lowercaseChar()]
            when {
                hit == null -> c
                c.isUpperCase() -> hit.toString().uppercase()
                else -> hit.toString()
            }
        }.joinToString("")

    /** Deterministic choice for the random mix: the same word always picks the same technique. */
    private fun pick(word: String, seed: Int): Technique {
        if (word.isEmpty()) return Technique.LEET
        val size = MIX_ORDER.size
        val raw = (word.length + seed + word.first().code) % size
        return MIX_ORDER[(raw + size) % size]
    }
}
