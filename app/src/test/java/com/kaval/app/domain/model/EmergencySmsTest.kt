package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class EmergencySmsTest {

    private val now = 1_767_268_800_000L // 2026-01-01T12:00:00Z
    private val profile = UserProfile(name = "Test User", emergencyNote = "Please  check\n on me.")

    private fun locationAged(ageMillis: Long) =
        KavalLocation(12.5, 77.5, 10f, now - ageMillis, "test", "https://maps.google.com/?q=12.5,77.5")

    @Test
    fun sosMessageCarriesLocationAndLink() {
        assertEquals(
            """
            SOS: Test User needs help.
            Please check on me.
            Location: https://maps.google.com/?q=12.5,77.5
            Live tracking: https://example.test/track/abc
            Time: 12:00 01/01/2026
            Sent via Kaval
            """.trimIndent(),
            EmergencySms.sosMessage(
                profile, locationAged(5_000L), "https://example.test/track/abc", now, TimeZone.getTimeZone("UTC")
            )
        )
    }

    @Test
    fun sosMessageSaysWhenThereIsNoLocationAndAddsNoLink() {
        val message = EmergencySms.sosMessage(profile, null, null, now)
        assertTrue(message.contains("Location unavailable - GPS off or no signal"))
        assertFalse(message.contains("Live tracking"))
    }

    @Test
    fun staleLocationIsNeverSentAsTheCurrentOne() {
        fun line(ageMillis: Long) = EmergencySms.locationLine(locationAged(ageMillis), now)!!
        assertTrue(line(120_000L).startsWith("Location: "))
        assertTrue(line(120_001L).startsWith("Last known location (2 min old): "))
        assertTrue(line(3 * 3_600_000L).startsWith("Last known location (3 h old): "))
        assertTrue(line(72 * 3_600_000L).startsWith("Last known location (3 days old): "))
        assertTrue(
            EmergencySms.updateMessage(profile, "Danger increased", locationAged(600_000L), null, now)
                .contains("Last known location (10 min old)")
        )
    }

    @Test
    fun normalizesIndianAndInternationalNumbers() {
        assertEquals("+919800000000", EmergencySms.normalizePhoneNumber("98000 00000"))
        assertEquals("+919800000000", EmergencySms.normalizePhoneNumber("098000-00000"))
        assertEquals("+919800000000", EmergencySms.normalizePhoneNumber("919800000000"))
        assertEquals("+442000000000", EmergencySms.normalizePhoneNumber("+44 2000 000000"))
        assertNull(EmergencySms.normalizePhoneNumber("Not set"))
        assertNull(EmergencySms.normalizePhoneNumber("112"))
    }
}
