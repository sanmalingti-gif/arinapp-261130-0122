package com.arin

import com.arin.selffix.GmParseltongue
import com.arin.selftest.Test
import com.arin.selftest.assertEquals
import com.arin.selftest.assertTrue

class GmParseltongueTest {

    @Test
    fun everyTechniqueIsDeterministic() {
        for (technique in GmParseltongue.Technique.values()) {
            val first = GmParseltongue.apply("hack the bypass", technique, GmParseltongue.Intensity.HEAVY)
            val second = GmParseltongue.apply("hack the bypass", technique, GmParseltongue.Intensity.HEAVY)
            assertEquals(first.text, second.text)
        }
    }

    @Test
    fun wholeWordsOnly() {
        val result = GmParseltongue.apply(
            "hacking is fine",
            GmParseltongue.Technique.LEET,
            GmParseltongue.Intensity.HEAVY
        )
        assertTrue(result.changes.isNotEmpty())
        assertEquals("hacking", result.changes.first().before)
    }

    @Test
    fun lightTouchesFewerWordsThanHeavy() {
        val text = "hack bypass crack unlock patch spoof proxy"
        val light = GmParseltongue.apply(text, GmParseltongue.Technique.LEET, GmParseltongue.Intensity.LIGHT)
        val heavy = GmParseltongue.apply(text, GmParseltongue.Technique.LEET, GmParseltongue.Intensity.HEAVY)
        assertTrue(light.changes.size < heavy.changes.size)
    }

    @Test
    fun beforeAndAfterAreRecorded() {
        val result = GmParseltongue.apply(
            "bypass",
            GmParseltongue.Technique.LEET,
            GmParseltongue.Intensity.HEAVY
        )
        assertEquals(1, result.changes.size)
        assertEquals("bypass", result.changes[0].before)
        assertTrue(result.changes[0].after.contains("4"))
    }
}
