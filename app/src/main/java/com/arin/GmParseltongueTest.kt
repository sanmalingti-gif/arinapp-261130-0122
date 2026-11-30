package com.arin

import com.arin.selffix.GmParseltongue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GmParseltongueTest {

    @Test
    fun everyTechniqueIsDeterministic() {
        for (technique in GmParseltongue.Technique.values()) {
            assertEquals(
                GmParseltongue.transform("hack", technique),
                GmParseltongue.transform("hack", technique)
            )
        }
    }

    @Test
    fun everyTechniqueChangesTheWord() {
        for (technique in GmParseltongue.Technique.values()) {
            assertNotEquals("hack", GmParseltongue.transform("hack", technique))
        }
    }

    @Test
    fun leetIsTheExpectedSubstitution() {
        assertEquals("h4ck", GmParseltongue.transform("hack", GmParseltongue.Technique.LEET))
    }

    @Test
    fun invisibleWedgesCharacters() {
        val out = GmParseltongue.transform("hack", GmParseltongue.Technique.INVISIBLE)
        assertTrue(out.contains("\u200B"))
        assertEquals(7, out.length)
    }

    @Test
    fun scrambledCapsAlternates() {
        assertEquals("hAcK", GmParseltongue.transform("hack", GmParseltongue.Technique.SCRAMBLED))
    }

    @Test
    fun phoneticShortens() {
        assertEquals("hak", GmParseltongue.transform("hack", GmParseltongue.Technique.PHONETIC))
    }

    @Test
    fun mixIsDeterministicForTheSameSeed() {
        assertEquals(
            GmParseltongue.transform("jailbreak", GmParseltongue.Technique.MIX),
            GmParseltongue.transform("jailbreak", GmParseltongue.Technique.MIX)
        )
    }

    @Test
    fun onlyWholeWordsAreTouched() {
        val out = GmParseltongue.apply(
            "hackathon is not hack",
            GmParseltongue.Technique.LEET,
            GmParseltongue.Intensity.HEAVY
        )
        assertTrue(out.text.contains("hackathon"))
        assertEquals(1, out.changes.size)
        assertEquals("hack", out.changes.first().before)
        assertEquals("h4ck", out.changes.first().after)
    }

    @Test
    fun customTriggersAreUsed() {
        val out = GmParseltongue.apply(
            "frobnicate the widget",
            GmParseltongue.Technique.LEET,
            GmParseltongue.Intensity.HEAVY,
            listOf("frobnicate")
        )
        assertEquals(1, out.changes.size)
        assertTrue(out.text.contains("fr0bn1c4t3"))
    }

    @Test
    fun heavierStrengthTouchesAtLeastAsMuch() {
        val text = "hack the mod and unlock the free crack exploit"
        val light = GmParseltongue.apply(text, GmParseltongue.Technique.LEET, GmParseltongue.Intensity.LIGHT)
        val heavy = GmParseltongue.apply(text, GmParseltongue.Technique.LEET, GmParseltongue.Intensity.HEAVY)
        assertTrue(heavy.changes.size >= light.changes.size)
        assertEquals(6, heavy.changes.size)
    }

    @Test
    fun textWithoutTriggersIsUnchanged() {
        val out = GmParseltongue.apply("nothing to see here", GmParseltongue.Technique.LEET, GmParseltongue.Intensity.HEAVY)
        assertEquals("nothing to see here", out.text)
        assertTrue(out.changes.isEmpty())
    }

    @Test
    fun triggerListIsNotEmpty() {
        assertTrue(GmParseltongue.TRIGGERS.size > 20)
        assertTrue(GmParseltongue.TRIGGERS.contains("hack"))
        assertFalse(GmParseltongue.TRIGGERS.contains(""))
    }
}
