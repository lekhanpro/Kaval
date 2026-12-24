package com.kaval.app.data.remote

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.IOException

class TrackingUploadStatusTest {

    @After
    fun reset() = TrackingUploadStatus.markStopped()

    @Test
    fun onlyAConfirmedUploadIsCalledUpdating() {
        assertEquals("Off or unavailable", label())
        TrackingUploadStatus.markStarting()
        assertEquals("Connecting", label())
        TrackingUploadStatus.markFailure(IOException("offline"), atMillis = 1_000L)
        assertEquals("Not reaching guardians", label())
        TrackingUploadStatus.markSuccess(atMillis = 2_000L)
        assertEquals("Updating", label())
        TrackingUploadStatus.markFailure(IOException("offline"), atMillis = 3_000L)
        assertEquals("Not reaching guardians", label())
    }

    @Test
    fun updatesThatStoppedArrivingAreNotCalledUpdating() {
        TrackingUploadStatus.markStarting()
        TrackingUploadStatus.markSuccess(atMillis = 1_000L)
        assertEquals("Updating", TrackingUploadStatus.state.value.label(nowMillis = 121_000L))
        assertEquals("No recent update", TrackingUploadStatus.state.value.label(nowMillis = 121_001L))
    }

    @Test
    fun successAfterAFailureClearsTheFailure() {
        TrackingUploadStatus.markStarting()
        TrackingUploadStatus.markFailure(IOException("offline"), atMillis = System.currentTimeMillis() - 2_000L)
        TrackingUploadStatus.markSuccess()
        assertFalse(TrackingUploadStatus.state.value.hasRecentFailure)
    }

    private fun label() = TrackingUploadStatus.state.value.label(nowMillis = 4_000L)
}
