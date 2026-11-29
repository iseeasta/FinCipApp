package com.fincip.nativeapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SocialCardTest {
    @Test fun roundTrip() {
        val c = Social.Card("Ansh", "iseeasta", 12345L, "preset", 7, "flame", 4)
        assertEquals(c, Social.parseCard(Social.cardPayload(c)))
    }
    @Test fun rejectsGarbage() {
        assertNull(Social.parseCard(null))
        assertNull(Social.parseCard("https://example.com"))
        assertNull(Social.parseCard("fincip://card/!!!"))
        assertNotNull(Social.parseCard(Social.cardPayload(Social.Card("A", "", 1, "seed", 0, "none", 1))))
    }
    @Test fun idStable() { assertEquals("bob#9", Social.Card("Bob", "Bob", 9, "seed", 0, "none", 1).id) }
}
