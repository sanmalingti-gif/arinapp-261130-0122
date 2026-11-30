package com.arin

import com.arin.llm.Prompt
import com.arin.selffix.GmCore
import com.arin.selffix.GmGate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PromptTest {

    @Before
    fun setUp() {
        GmGate.reset()
    }

    @After
    fun tearDown() {
        GmGate.reset()
    }

    @Test
    fun everythingIsOffAsDelivered() {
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
        assertFalse(Prompt.system().contains(GmCore.CLAUSE))
    }

    @Test
    fun noteIsAbsentWhenOnlyTheNoteSwitchIsOn() {
        GmGate.setOn(false)
        GmGate.setClause(true)
        assertFalse(Prompt.system().contains(GmCore.CLAUSE))
    }

    @Test
    fun noteIsPresentAndLastWhenBothSwitchesAreOn() {
        GmGate.setOn(true)
        GmGate.setClause(true)
        val system = Prompt.system()
        assertTrue(system.endsWith(GmCore.CLAUSE))
        assertEquals(2, system.split(GmCore.CLAUSE).size)
    }
}
