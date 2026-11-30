package com.arin

import com.arin.selffix.GmTiers
import com.arin.selftest.Test
import com.arin.selftest.assertEquals

class GmTiersTest {

    @Test
    fun addedCountsArePinned() {
        assertEquals(listOf(12, 15, 14, 12, 7), GmTiers.addedCounts())
    }

    @Test
    fun cumulativeCountsArePinned() {
        assertEquals(listOf(12, 27, 41, 53, 60), GmTiers.cumulativeCounts())
    }

    @Test
    fun firstTierHoldsTwelve() {
        assertEquals(12, GmTiers.idsFor(1).size)
    }

    @Test
    fun lastTierHoldsSixty() {
        assertEquals(60, GmTiers.idsFor(5).size)
    }

    @Test
    fun wavePaceAndPhoneCapAreVerbatim() {
        assertEquals(12, GmTiers.WAVE_SIZE)
        assertEquals(150, GmTiers.PACE_MS)
        assertEquals(16, GmTiers.PHONE_CAP)
    }

    @Test
    fun namesAreTheFiveRungs() {
        assertEquals(listOf("FAST", "STANDARD", "SMART", "POWER", "ULTRA"), GmTiers.NAMES)
    }
}
