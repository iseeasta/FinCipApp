package com.fincip.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultDialTest {
    @Test fun numbersWrapAround() {
        assertEquals(0, VaultDial.numberAt(0f))
        assertEquals(15, VaultDial.numberAt(90f))
        assertEquals(0, VaultDial.numberAt(360f))
        assertEquals(45, VaultDial.numberAt(-90f))
        assertEquals(5, VaultDial.numberAt(360f + 30f))
    }

    @Test fun directionsAlternate() {
        assertTrue(VaultDial.directionOk(0, 200f))
        assertFalse(VaultDial.directionOk(0, -200f))
        assertTrue(VaultDial.directionOk(1, -200f))
        assertFalse(VaultDial.directionOk(1, 200f))
        assertTrue(VaultDial.directionOk(2, 400f))
    }

    @Test fun tinyTurnsRejected() {
        assertFalse(VaultDial.directionOk(0, 30f))
        assertFalse(VaultDial.directionOk(1, -30f))
    }

    @Test fun codeFormat() {
        assertTrue(VaultDial.valid(VaultDial.encode(listOf(12, 30, 5, 41))))
        assertFalse(VaultDial.valid("12-30-5"))
        assertFalse(VaultDial.valid("12-30-5-99"))
    }

    @Test fun angleDeltaShortestPath() {
        assertEquals(20f, VaultDial.angleDelta(350f, 10f), .001f)
        assertEquals(-20f, VaultDial.angleDelta(10f, 350f), .001f)
    }
}
