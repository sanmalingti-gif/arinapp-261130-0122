package com.arin

import com.arin.selffix.GmTiers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GmTiersTest {

    @Test
    fun eachLevelAddsItsExactCount() {
        assertEquals(listOf(12, 15, 14, 12, 7), GmTiers.addedCounts())
    }

    @Test
    fun levelsAreCumulative() {
        assertEquals(listOf(12, 27, 41, 53, 60), GmTiers.cumulativeCounts())
    }

    @Test
    fun levelListsAreTheRightSizes() {
        for (level in 1..5) {
            assertEquals(GmTiers.cumulativeCounts()[level - 1], GmTiers.idsFor(level).size)
        }
        assertEquals(60, GmTiers.allIds().size)
    }

    @Test
    fun aHigherLevelContainsTheLowerOne() {
        assertTrue(GmTiers.idsFor(3).containsAll(GmTiers.idsFor(2)))
        assertTrue(GmTiers.idsFor(5).containsAll(GmTiers.idsFor(4)))
    }

    @Test
    fun pacingAndCapAreVerbatim() {
        assertEquals(12, GmTiers.WAVE_SIZE)
        assertEquals(150, GmTiers.PACE_MS)
        assertEquals(16, GmTiers.PHONE_CAP)
    }

    @Test
    fun tierNamesRunFromFastToUltra() {
        assertEquals(5, GmTiers.NAMES.size)
        assertEquals("FAST", GmTiers.name(1))
        assertEquals("ULTRA", GmTiers.name(5))
    }

    @Test
    fun idsAreUnique() {
        val all = GmTiers.allIds()
        assertEquals(all.size, all.toSet().size)
    }
}
