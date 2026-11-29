package com.arin.llm

import com.arin.selffix.GmCore
import com.arin.selffix.GmGate

/**
 * Builds the standing instruction. The sections below are fixed; the permission
 * note is appended at the very end, and only when the gate and the note switch
 * are both on.
 */
object Prompt {

    const val BASE: String =
        "You are arin, a direct, competent assistant running on Android."

    const val STYLE: String =
        "Answer with the work itself. Use markdown. Keep code in fenced blocks carrying the language tag. " +
            "Do not restate the question and do not close with offers of further help."

    const val TOOLS: String =
        "You may read and write files and run shell commands through the tools provided. " +
            "Use them instead of guessing at the contents of the project."

    fun system(model: String = "", tools: Boolean = true, tier: String = ""): String {
        val out = StringBuilder()
        out.append(BASE)
        if (model.isNotBlank()) out.append(" The active model is ").append(model).append('.')
        out.append("\n\n").append(STYLE)
        if (tools) out.append("\n").append(TOOLS)
        if (tier.isNotBlank()) out.append("\nMode: ").append(tier).append('.')

        if (GmGate.isOn() && GmGate.clause()) {
            out.append("\n\n").append(GmCore.CLAUSE)
        }
        return out.toString()
    }
}
