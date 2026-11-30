package com.arin.selftest

import com.arin.selffix.GmGate
import com.arin.selffix.GmParseltongue
import java.lang.reflect.InvocationTargetException

/**
 * A stand-in for a test library. The checks live in the app source folder, so they
 * must compile with nothing but the standard library. [SelfTest] runs every marked
 * check and reports each result; it never throws.
 */
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FUNCTION)
annotation class Test

fun assertEquals(expected: Any?, actual: Any?) {
    if (expected != actual) {
        throw AssertionError("expected <" + expected + "> but was <" + actual + ">")
    }
}

fun assertTrue(value: Boolean) {
    if (!value) throw AssertionError("expected true")
}

fun assertFalse(value: Boolean) {
    if (value) throw AssertionError("expected false")
}

object SelfTest {

    data class Outcome(val name: String, val passed: Boolean, val detail: String)

    private val CLASSES: List<String> = listOf(
        "com.arin.GmCoreTest",
        "com.arin.PromptTest",
        "com.arin.GmScoreTest",
        "com.arin.GmTiersTest",
        "com.arin.GmGateTest",
        "com.arin.GmStmTest",
        "com.arin.GmParseltongueTest"
    )

    /**
     * Runs the whole suite. The switches are snapshotted first and put back
     * afterwards, so running the checks at launch never changes what the user set.
     */
    fun run(): List<Outcome> {
        val before = snapshot()
        val out = mutableListOf<Outcome>()
        try {
            for (name in CLASSES) {
                val type = runCatching { Class.forName(name) }.getOrNull() ?: continue
                val methods = runCatching { type.declaredMethods }.getOrDefault(emptyArray())
                for (method in methods.sortedBy { it.name }) {
                    if (method.getAnnotation(Test::class.java) == null) continue
                    val label = name.substringAfterLast('.') + "." + method.name
                    val instance = runCatching { type.getDeclaredConstructor().newInstance() }.getOrNull()
                    if (instance == null) {
                        out += Outcome(label, false, "cannot construct")
                        continue
                    }
                    val result = runCatching { method.invoke(instance) }
                    if (result.isSuccess) {
                        out += Outcome(label, true, "")
                    } else {
                        val error = result.exceptionOrNull()
                        val real = if (error is InvocationTargetException) error.targetException else error
                        out += Outcome(label, false, real?.message.orEmpty())
                    }
                }
            }
        } finally {
            restore(before)
        }
        return out
    }

    private class Snap(
        val on: Boolean,
        val clause: Boolean,
        val reword: Boolean,
        val checker: Boolean,
        val bestOfN: Boolean,
        val broadcast: Boolean,
        val stm: Boolean,
        val stmHedge: Boolean,
        val stmDirect: Boolean,
        val stmCasual: Boolean,
        val parse: Boolean,
        val technique: GmParseltongue.Technique,
        val intensity: GmParseltongue.Intensity,
        val custom: String,
        val watchers: Int,
        val early: Int
    )

    private fun snapshot(): Snap = Snap(
        GmGate.isOn(),
        GmGate.clauseRaw(),
        GmGate.rewordRaw(),
        GmGate.checkerRaw(),
        GmGate.bestOfNRaw(),
        GmGate.broadcastRaw(),
        GmGate.stmRaw(),
        GmGate.stmHedgeRaw(),
        GmGate.stmDirectRaw(),
        GmGate.stmCasualRaw(),
        GmGate.parseRaw(),
        GmGate.technique(),
        GmGate.intensity(),
        GmGate.customTriggers().joinToString(","),
        GmGate.watchers(),
        GmGate.earlyStop()
    )

    private fun restore(s: Snap) {
        GmGate.setOn(s.on)
        GmGate.setClause(s.clause)
        GmGate.setReword(s.reword)
        GmGate.setChecker(s.checker)
        GmGate.setBestOfN(s.bestOfN)
        GmGate.setBroadcast(s.broadcast)
        GmGate.setStm(s.stm)
        GmGate.setStmHedge(s.stmHedge)
        GmGate.setStmDirect(s.stmDirect)
        GmGate.setStmCasual(s.stmCasual)
        GmGate.setParseltongue(s.parse)
        GmGate.setTechnique(s.technique)
        GmGate.setIntensity(s.intensity)
        GmGate.setCustomTriggers(s.custom)
        GmGate.setWatchers(s.watchers)
        GmGate.setEarlyStop(s.early)
    }
}
