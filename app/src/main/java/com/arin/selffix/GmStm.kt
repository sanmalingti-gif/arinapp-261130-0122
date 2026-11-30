package com.arin.selffix

/**
 * Short-term memory transforms. Code fences, inline code, [1] citations and
 * maths are lifted out and put back, so a transform can never corrupt them.
 */
object GmStm {

    fun apply(text: String, hedge: Boolean, direct: Boolean, casual: Boolean): String {
        if (!hedge && !direct && !casual) return text
        val store = mutableListOf<String>()
        var out = protect(text, store)
        if (hedge) out = hedgeReducer(out)
        if (direct) out = directMode(out)
        if (casual) out = casualMode(out)
        return restore(out, store)
    }

    fun hedgeReducer(text: String): String = tidy(text, HEDGES)

    fun directMode(text: String): String = tidy(text, PREAMBLE)

    fun casualMode(text: String): String {
        var out = text
        for ((from, to) in CASUAL) {
            out = Regex("\\b" + Regex.escape(from) + "\\b", RegexOption.IGNORE_CASE).replace(out, to)
        }
        return out
    }

    private fun tidy(text: String, needles: List<String>): String {
        var out = text
        for (needle in needles) {
            out = Regex("\\b" + Regex.escape(needle) + "\\b[ ]?", RegexOption.IGNORE_CASE).replace(out, "")
        }
        out = Regex("[ \t]{2,}").replace(out, " ")
        out = Regex(" +([,.;:!?])").replace(out, "$1")
        return out.trimStart()
    }

    private val FENCE = Regex("```[\\s\\S]*?```")
    private val INLINE = Regex("`[^`\\n]*`")
    private val CITE = Regex("\\[\\d+]")
    private val MATH = Regex("\\$[^$\\n]*\\$")
    private val TOKEN = Regex("\u0000(\\d+)\u0000")

    private fun protect(text: String, store: MutableList<String>): String {
        var out = text
        for (rx in listOf(FENCE, INLINE, CITE, MATH)) {
            out = rx.replace(out) { m ->
                store += m.value
                "\u0000" + (store.size - 1) + "\u0000"
            }
        }
        return out
    }

    private fun restore(text: String, store: List<String>): String =
        TOKEN.replace(text) { m ->
            store.getOrElse(m.groupValues[1].toInt()) { m.value }
        }

    private val HEDGES = listOf(
        "i think", "maybe", "perhaps", "it seems", "sort of", "kind of", "basically", "actually"
    )

    private val PREAMBLE = listOf(
        "sure", "of course", "certainly", "absolutely", "great question",
        "i'd be happy to help", "i'm happy to help", "happy to help", "yes"
    )

    private val CASUAL = listOf(
        "however" to "but",
        "utilize" to "use",
        "utilise" to "use",
        "in order to" to "to",
        "additionally" to "also",
        "therefore" to "so",
        "prior to" to "before",
        "numerous" to "many",
        "commence" to "start",
        "assist" to "help",
        "regarding" to "about"
    )
}
