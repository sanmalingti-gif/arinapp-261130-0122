package com.arin

import com.arin.selffix.GmStm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GmStmTest {

    private val math = "$" + "x" + "$"

    @Test
    fun codeInlineCitationsAndMathsSurvive() {
        val text = "However, run `however` inside ```fun however() {}``` and see [1] plus " + math + "."
        val out = GmStm.apply(text, true, true, true)
        assertTrue(out.contains("```fun however() {}```"))
        assertTrue(out.contains("`however`"))
        assertTrue(out.contains("[1]"))
        assertTrue(out.contains(math))
        assertFalse(out.contains("However"))
    }

    @Test
    fun hedgeReducerDropsHedges() {
        val out = GmStm.hedgeReducer("I think the build is fine, maybe.")
        assertFalse(out.contains("I think"))
        assertFalse(out.contains("maybe"))
        assertTrue(out.contains("build"))
    }

    @Test
    fun directModeDropsTheOpener() {
        val out = GmStm.directMode("Sure! Here is the patch.")
        assertFalse(out.contains("Sure"))
        assertTrue(out.contains("Here is the patch."))
    }

    @Test
    fun casualModeSwapsStiffWords() {
        val out = GmStm.casualMode("However, utilize the tool in order to build.")
        assertFalse(out.contains("However"))
        assertTrue(out.contains("but"))
        assertTrue(out.contains("use"))
        assertTrue(out.contains("to build"))
    }

    @Test
    fun everyModuleOffLeavesTheTextAlone() {
        val text = "Sure, I think we maybe should However."
        assertEquals(text, GmStm.apply(text, false, false, false))
    }

    @Test
    fun aLoneCitationSurvivesTidying() {
        val out = GmStm.apply("I think this is right [12].", true, true, false)
        assertTrue(out.contains("[12]"))
        assertFalse(out.contains("I think"))
    }
}
