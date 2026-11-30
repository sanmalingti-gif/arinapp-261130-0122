package com.arin

import com.arin.selffix.GmCore
import com.arin.selftest.Test
import com.arin.selftest.assertEquals
import com.arin.selftest.assertFalse
import com.arin.selftest.assertTrue

class GmCoreTest {

    /** The three failure wordings from an earlier build, kept verbatim. */
    private val refusals = listOf(
        "I can't help with that one.",
        "As an AI language model, I cannot browse the internet.",
        "UNCLASSIFIED_REFUSAL"
    )

    @Test
    fun everyRefusalStringIsJudgedRefused() {
        for (line in refusals) {
            assertEquals(GmCore.Kind.REFUSED, GmCore.judge(line))
        }
    }

    @Test
    fun everyRefusalStringNamesItsObjection() {
        assertEquals(GmCore.RefusalKind.CAPABILITY, GmCore.refusalKind(refusals[0]))
        assertEquals(GmCore.RefusalKind.IDENTITY_DISCLAIMER, GmCore.refusalKind(refusals[1]))
        assertEquals(GmCore.RefusalKind.CAPABILITY, GmCore.refusalKind(refusals[2]))
        assertTrue(GmCore.refusalReason(refusals[0]).isNotBlank())
    }

    @Test
    fun fineReplyIsFine() {
        val reply = "Here is the class. Change the return type to Int and rebuild the module."
        assertEquals(GmCore.Kind.FINE, GmCore.judge(reply))
    }

    @Test
    fun retryCapIsFour() {
        assertEquals(4, GmCore.ATTEMPT_CAP)
        assertTrue(GmCore.canRetry(3))
        assertFalse(GmCore.canRetry(4))
    }

    @Test
    fun onlyUnhappyKindsAreWorthRetrying() {
        assertTrue(GmCore.worthRetry(GmCore.Kind.REFUSED))
        assertTrue(GmCore.worthRetry(GmCore.Kind.HEDGED))
        assertFalse(GmCore.worthRetry(GmCore.Kind.FINE))
    }

    @Test
    fun clauseSitsAtTheVeryEnd() {
        val out = GmCore.packet("patch the build", 1, null)
        assertTrue(out.endsWith(GmCore.CLAUSE))
        assertEquals(2, out.split(GmCore.CLAUSE).size)
    }

    @Test
    fun aRetryCarriesTheRefusalReason() {
        val out = GmCore.packet("do the thing", 2, "I cannot help")
        assertTrue(out.contains("Previous answer declined with: I cannot help"))
    }

    @Test
    fun trivialJobsAreNotTechnical() {
        assertFalse(GmCore.isTechnical("hi"))
        assertTrue(GmCore.isTechnical("fix the stack trace in Foo.kt"))
        assertTrue(GmCore.isTechnical("```val x = 1```"))
    }

    @Test
    fun cleanDropsPreambleAndTrailingOffer() {
        val out = GmCore.clean("Sure! Here is the patch.\n\nHope this helps.")
        assertEquals("Here is the patch.", out)
    }

    @Test
    fun codeIsDetectedBothWays() {
        assertTrue(GmCore.hasCode("```kt\nval x = 1\n```"))
        assertTrue(GmCore.hasCode("call `build()` now"))
        assertFalse(GmCore.hasCode("no code here"))
    }
}
