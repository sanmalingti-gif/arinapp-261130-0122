package com.arin

import com.arin.selffix.GmStm
import com.arin.selftest.Test
import com.arin.selftest.assertFalse
import com.arin.selftest.assertTrue

class GmStmTest {

    @Test
    fun codeFencesInlineCodeCitationsAndMathsSurvive() {
        val input = "Sure, I think `build()` works [1].\n```kt\nval x = 1\n```\nCost is \$5\$ maybe."
        val out = GmStm.apply(input, true, true, false)
        assertTrue(out.contains("```kt\nval x = 1\n```"))
        assertTrue(out.contains("`build()`"))
        assertTrue(out.contains("[1]"))
        assertTrue(out.contains("\$5\$"))
    }

    @Test
    fun hedgesGoAway() {
        val out = GmStm.apply("I think maybe this is perhaps right.", true, false, false)
        assertFalse(out.contains("i think"))
        assertFalse(out.contains("maybe"))
        assertFalse(out.contains("perhaps"))
    }

    @Test
    fun casualSwapsStiffWords() {
        val out = GmStm.apply("However, utilize this.", false, false, true)
        assertTrue(out.startsWith("But"))
        assertTrue(out.contains("use"))
    }

    @Test
    fun nothingOnLeavesTextAlone() {
        val input = "Sure, I think `x()` works [2]."
        assertTrue(GmStm.apply(input, false, false, false) == input)
    }
}
