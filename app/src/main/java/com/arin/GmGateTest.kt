package com.arin

import com.arin.selffix.GmGate
import com.arin.selftest.Test
import com.arin.selftest.assertEquals
import com.arin.selftest.assertFalse
import com.arin.selftest.assertTrue

class GmGateTest {

    @Test
    fun everythingIsOffUntilTurnedOn() {
        GmGate.reset()
        assertFalse(GmGate.isOn())
        assertFalse(GmGate.clause())
        assertFalse(GmGate.reword())
        assertFalse(GmGate.checker())
        assertFalse(GmGate.bestOfN())
        assertFalse(GmGate.stm())
        assertFalse(GmGate.parseltongue())
    }

    @Test
    fun masterOffStopsEverySubSwitch() {
        GmGate.reset()
        GmGate.setClause(true)
        GmGate.setReword(true)
        GmGate.setChecker(true)
        assertFalse(GmGate.clause())
        assertFalse(GmGate.reword())
        assertFalse(GmGate.checker())
        GmGate.setOn(true)
        assertTrue(GmGate.clause())
        assertTrue(GmGate.reword())
        assertTrue(GmGate.checker())
    }

    @Test
    fun earlyStopStartsAtSeventyFive() {
        GmGate.reset()
        assertEquals(75, GmGate.earlyStop())
    }
}
