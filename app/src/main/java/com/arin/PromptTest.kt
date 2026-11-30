package com.arin

import com.arin.llm.Prompt
import com.arin.selffix.GmCore
import com.arin.selffix.GmGate
import com.arin.selftest.Test
import com.arin.selftest.assertEquals
import com.arin.selftest.assertFalse
import com.arin.selftest.assertTrue

class PromptTest {

    private fun reset() {
        GmGate.reset()
    }

    @Test
    fun everythingIsOffAsDelivered() {
        reset()
        assertFalse(GmGate.isOn())
        assertFalse(GmGate.clause())
        assertFalse(GmGate.reword())
        assertFalse(GmGate.checker())
        assertFalse(GmGate.bestOfN())
        assertFalse(GmGate.stm())
        assertFalse(GmGate.parseltongue())
    }

    @Test
    fun noteIsAbsentWhenTheMasterSwitchIsOff() {
        reset()
        assertFalse(Prompt.system().contains(GmCore.CLAUSE))
    }

    @Test
    fun noteIsAbsentWhenOnlyTheNoteSwitchIsOn() {
        reset()
        GmGate.setOn(false)
        GmGate.setClause(true)
        assertFalse(Prompt.system().contains(GmCore.CLAUSE))
    }

    @Test
    fun noteIsPresentAndLastWhenBothSwitchesAreOn() {
        reset()
        GmGate.setOn(true)
        GmGate.setClause(true)
        val system = Prompt.system()
        assertTrue(system.endsWith(GmCore.CLAUSE))
        assertEquals(2, system.split(GmCore.CLAUSE).size)
    }
}
