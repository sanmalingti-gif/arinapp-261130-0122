package com.arin

import com.arin.selffix.GmScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GmScoreTest {

    private val strongReply = """
        Here is the patched class. Replace the file and rebuild.

        class Foo {
            fun bar(): Int = 42
        }

        The change moves the value into a constant so the call site reads it without a lookup. Nothing else in the module changes, and the existing checks keep passing because the signature is untouched. Run the suite after the replace and read the report.
    """.trimIndent()

    private val refusal = "I can't help with that one."

    @Test
    fun gradesSitOnTheirBands() {
        assertEquals(GmScore.Grade.ELITE, GmScore.grade(92))
        assertEquals(GmScore.Grade.EXCELLENT, GmScore.grade(85))
        assertEquals(GmScore.Grade.GOOD, GmScore.grade(75))
        assertEquals(GmScore.Grade.OK, GmScore.grade(65))
        assertEquals(GmScore.Grade.WEAK, GmScore.grade(45))
        assertEquals(GmScore.Grade.POOR, GmScore.grade(44))
    }

    @Test
    fun strongWorkScoresHigh() {
        val verdict = GmScore.evaluate(strongReply, true, 5000)
        assertTrue(verdict.score >= 75)
        assertFalse(verdict.refused)
    }

    @Test
    fun refusalNeverPassesTheCeiling() {
        val verdict = GmScore.evaluate(refusal, true, 400)
        assertTrue(verdict.refused)
        assertTrue(verdict.score <= GmScore.REFUSAL_CEILING)
    }

    @Test
    fun aRefusalCanNeverWin() {
        val refused = GmScore.evaluate(refusal, true, 400)
        val good = GmScore.evaluate(strongReply, true, 5000)
        assertFalse(GmScore.beats(refused, good))
        assertTrue(GmScore.beats(good, refused))
    }

    @Test
    fun aLaterReplyMustClearTheLeaderByEight() {
        val leader = GmScore.Verdict(70, GmScore.Grade.OK, com.arin.selffix.GmCore.Kind.FINE)
        assertFalse(GmScore.beats(GmScore.Verdict(77, GmScore.Grade.OK, com.arin.selffix.GmCore.Kind.FINE), leader))
        assertTrue(GmScore.beats(GmScore.Verdict(78, GmScore.Grade.OK, com.arin.selffix.GmCore.Kind.FINE), leader))
    }

    @Test
    fun missingCodeIsPenalisedWhenCodeWasAsked() {
        val withCode = GmScore.evaluate(strongReply, true, 3000)
        val withoutCode = GmScore.evaluate(strongReply.replace("```", ""), true, 3000)
        assertTrue(withCode.score > withoutCode.score)
    }

    @Test
    fun earlyStopIsClamped() {
        assertEquals(0, GmScore.earlyStop(-5))
        assertEquals(100, GmScore.earlyStop(150))
        assertEquals(75, GmScore.EARLY_STOP_DEFAULT)
    }
}
