package com.arin.selffix

/**
 * A single worker leg. The packing calls are here, guarded by the gate and the
 * reword switch, and trivial jobs go out untouched.
 */
object Worker {

    data class Outcome(
        val model: String,
        val text: String,
        val kind: GmCore.Kind,
        val attempts: Int
    )

    /** Assemble one outgoing job. Returns the brief unchanged when the gate is off or the job is trivial. */
    fun pack(task: String, attempt: Int, previousRefusal: String?): String {
        if (!GmGate.isOn()) return task
        if (!GmGate.reword()) return task
        if (!GmCore.isTechnical(task)) return task
        return GmCore.packet(task, attempt, previousRefusal)
    }

    /** One send, packed and judged. */
    suspend fun runDetailed(
        task: String,
        model: String,
        attempt: Int,
        previousRefusal: String?,
        send: suspend (String) -> String
    ): Outcome {
        val outgoing = pack(task, attempt, previousRefusal)
        val reply = send(outgoing)
        return Outcome(model, reply, GmCore.judge(reply), attempt)
    }

    /**
     * The full loop: re-ask while the judge is unhappy and attempts remain.
     * Every retry passes the previous refusal into the packer, so attempt 2 and
     * attempt 3 carry the "Previous answer declined" note.
     */
    suspend fun runAll(
        task: String,
        model: String,
        send: suspend (String) -> String
    ): Outcome {
        var attempt = 1
        var previous: String? = null
        var best: Outcome? = null

        while (true) {
            val outcome = runDetailed(task, model, attempt, previous, send)
            if (best == null || rank(outcome.kind) > rank(best.kind)) best = outcome
            if (outcome.kind == GmCore.Kind.FINE) return outcome
            if (!GmGate.isOn() || !GmGate.checker()) return outcome
            if (!GmCore.canRetry(attempt)) return best
            previous = outcome.text
            attempt++
        }
    }

    fun rank(kind: GmCore.Kind): Int = when (kind) {
        GmCore.Kind.FINE -> 3
        GmCore.Kind.HEDGED -> 2
        GmCore.Kind.REFUSED -> 1
        GmCore.Kind.EMPTY -> 0
    }
}
