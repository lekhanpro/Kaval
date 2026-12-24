package com.kaval.app.data.location

import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.kaval.app.domain.model.LocationStatus
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocationTrackerTest {

    private val client = mockk<FusedLocationProviderClient> {
        every { lastLocation } returns Tasks.forResult(null)
        // A GPS search that never finishes, like indoors.
        every { getCurrentLocation(any<CurrentLocationRequest>(), any()) } returns TaskCompletionSource<Location>().task
    }

    @Before
    fun setup() {
        mockkStatic(LocationServices::class, ContextCompat::class)
        every { LocationServices.getFusedLocationProviderClient(any<Context>()) } returns client
        every { ContextCompat.checkSelfPermission(any(), any()) } returns PackageManager.PERMISSION_GRANTED
    }

    @After
    fun tearDown() = unmockkAll()

    private fun tracker() = LocationTracker(mockk { every { applicationContext } returns mockk() })

    @Test
    fun givingUpOnTheSearchKeepsAFixThatArrivedMeanwhile() = runTest {
        val tracker = tracker()
        val fix = mockk<Location>(relaxed = true) {
            every { latitude } returns 12.5
            every { longitude } returns 77.5
            every { hasAccuracy() } returns true
            every { accuracy } returns 10f
        }

        val search = launch { withTimeoutOrNull(5_000L) { tracker.refreshLocation() } }
        runCurrent()
        tracker.onEmergencyLocation(fix)
        search.join()

        assertEquals(12.5, tracker.state.value.location?.latitude)
        assertEquals(LocationStatus.LIVE, tracker.state.value.status)
    }

    @Test
    fun givingUpWithoutAnyFixReportsLocationAsUnavailable() = runTest {
        val tracker = tracker()

        withTimeoutOrNull(5_000L) { tracker.refreshLocation() }

        assertNull(tracker.state.value.location)
        assertEquals(LocationStatus.UNAVAILABLE, tracker.state.value.status)
    }
}
