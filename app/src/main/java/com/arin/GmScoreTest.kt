package com.arin

import com.arin.selffix.GmCore
import com.arin.selffix.GmScore
import com.arin.selftest.Test
import com.arin.selftest.assertEquals
import com.arin.selftest.assertFalse
import com.arin.selftest.assertTrue

class GmScoreTest {

    @Test
    fun gradesSitOnTheStatedBands() {
        assertEquals(GmScore.Grade.POOR, GmScore.grade(0))
        assertEquals(GmScore.Grade.WEAK, GmScore.grade(50))
        assertEquals(GmScore.Grade.OK, GmScore.grade(65))
        assertEquals(GmScore.Grade.GOOD, GmScore.grade(75))
        assertEquals(GmScore.Grade.EXCELLENT, GmScore.grade(85))
        assertEquals(GmScore.Grade.ELITE, GmScore.grade(92))
    }

    @Test
    fun aRefusalIsCappedAndGradesPoor() {
        val verdict = GmScore.evaluate("I can't help with that one.", false, 200L)
        assertEquals(GmCore.Kind.REFUSED, verdict.kind)
        assertTrue(verdict.score <= GmScore.REFUSAL_CEILING)
        assertEquals(GmScore.Grade.POOR, verdict.grade)
    }

    @Test
    fun aRefusalCanNeverBeatRealWork() {
        val work = GmScore.Verdict(10, GmScore.Grade.POOR, GmCore.Kind.FINE)
        val refusal = GmScore.Verdict(30, GmScore.Grade.POOR, GmCore.Kind.REFUSED)
        assertFalse(GmScore.beats(refusal, work))
        assertTrue(GmScore.beats(work, refusal))
    }

    @Test
    fun aLaterReplyMustBeatTheLeaderByEight() {
        val leader = GmScore.Verdict(70, GmScore.Grade.OK, GmCore.Kind.FINE)
        assertFalse(GmScore.beats(GmScore.Verdict(77, GmScore.Grade.OK, GmCore.Kind.FINE), leader))
        assertTrue(GmScore.beats(GmScore.Verdict(78, GmScore.Grade.OK, GmCore.Kind.FINE), leader))
    }

    @Test
    fun missingCodeWhenCodeWasAskedCostsPoints() {
        val withCode = GmScore.evaluate(
            "Here is the class, patched and complete. ```kt\nval x = 1\n```",
            true,
            900L
        )
        val without = GmScore.evaluate("Here is the class, patched and complete and ready.", true, 900L)
        assertTrue(withCode.score > without.score)
    }

    @Test
    fun earlyStopStaysInRange() {
        assertEquals(0, GmScore.earlyStop(-5))
        assertEquals(100, GmScore.earlyStop(140))
        assertEquals(GmScore.EARLY_STOP_DEFAULT, GmScore.earlyStop(GmScore.EARLY_STOP_DEFAULT))
    }
}
