package com.kaval.app.service

import android.content.pm.ServiceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class EmergencyServicePolicyTest {

    @Test
    fun serviceClaimsOnlyWhatTheEmergencyUses() {
        val location = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        val microphone = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        assertEquals(location, emergencyServiceTypes(shareLocation = true, recordAudio = false))
        assertEquals(microphone, emergencyServiceTypes(shareLocation = false, recordAudio = true))
        assertEquals(location or microphone, emergencyServiceTypes(shareLocation = true, recordAudio = true))
    }

    @Test
    fun sessionRetriesBackOffButNeverStop() {
        assertEquals(
            listOf(2_000L, 4_000L, 8_000L, 15_000L, 15_000L),
            listOf(0, 1, 2, 3, 500).map(::sessionRetryDelayMillis)
        )
    }

    @Test
    fun notificationStatesOnlyWhatIsHappening() {
        assertEquals("Connecting live location sharing", emergencyNotificationText(true, false, false))
        assertEquals(
            "Live location sharing is on. Recording audio on this phone",
            emergencyNotificationText(true, true, true)
        )
        assertEquals("Recording audio on this phone", emergencyNotificationText(false, false, true))
    }
}
