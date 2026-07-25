package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Home-screen readiness checks.
 *
 * Table-driven over the three states per check, plus the live-tracking cascade
 * from location. All timing is explicit, so no clock stubbing is needed.
 */
class ReadinessPolicyTest {

    private val now = 1_000_000L
    private val freshnessMs = ReadinessPolicy.LOCATION_FRESHNESS_WINDOW_MS

    /** Every check green, used as the base for single-field mutations. */
    private val allReady = ReadinessInput(
        nowMillis = now,
        locationPermissionLevel = LocationPermissionLevel.PRECISE,
        locationServicesEnabled = true,
        lastLocationFixAtMillis = now - 1_000L,
        guardianCount = 2,
        lastGuardianDeliveryStatus = AlertDeliveryStatus.ACKNOWLEDGED,
        lastGuardianSendAtMillis = now - 1_000L,
        trackingEndpointHealth = EndpointHealth.REACHABLE,
        smsPermissionGranted = true,
        lastSmsOutcome = SmsAttemptOutcome.DELIVERED
    )

    // --- Location ---------------------------------------------------------

    @Test
    fun locationIsReadyWithPermissionServicesAndAFreshFix() {
        assertEquals(ReadinessState.READY, ReadinessPolicy.location(allReady).state)
    }

    @Test
    fun locationIsUnknownWithoutPermission() {
        val item = ReadinessPolicy.location(
            allReady.copy(locationPermissionLevel = LocationPermissionLevel.NONE)
        )

        assertEquals(ReadinessState.UNKNOWN, item.state)
        assertEquals(ReadinessFix.APP_PERMISSION_SETTINGS, item.fix)
    }

    @Test
    fun locationNeedsAttentionWhenServicesAreOff() {
        val item = ReadinessPolicy.location(allReady.copy(locationServicesEnabled = false))

        assertEquals(ReadinessState.ATTENTION, item.state)
        assertEquals(ReadinessFix.LOCATION_SOURCE_SETTINGS, item.fix)
    }

    @Test
    fun locationIsUnknownBeforeTheFirstFix() {
        val item = ReadinessPolicy.location(allReady.copy(lastLocationFixAtMillis = null))

        assertEquals(ReadinessState.UNKNOWN, item.state)
    }

    @Test
    fun locationNeedsAttentionWhenTheFixIsStale() {
        val item = ReadinessPolicy.location(
            allReady.copy(lastLocationFixAtMillis = now - freshnessMs - 1)
        )

        assertEquals(ReadinessState.ATTENTION, item.state)
    }

    @Test
    fun locationIsStillReadyExactlyAtTheFreshnessBoundary() {
        val item = ReadinessPolicy.location(
            allReady.copy(lastLocationFixAtMillis = now - freshnessMs)
        )

        assertEquals(ReadinessState.READY, item.state)
    }

    @Test
    fun approximatePermissionStillCounts() {
        val item = ReadinessPolicy.location(
            allReady.copy(locationPermissionLevel = LocationPermissionLevel.APPROXIMATE)
        )

        assertEquals(ReadinessState.READY, item.state)
    }

    // --- Guardians --------------------------------------------------------

    @Test
    fun guardiansAreReadyOnceAnAlertIsAcknowledged() {
        assertEquals(ReadinessState.READY, ReadinessPolicy.guardians(allReady).state)
    }

    @Test
    fun zeroGuardiansIsUnknown() {
        val item = ReadinessPolicy.guardians(allReady.copy(guardianCount = 0))

        assertEquals(ReadinessState.UNKNOWN, item.state)
        assertEquals(ReadinessFix.GUARDIAN_SETUP, item.fix)
    }

    @Test
    fun untestedGuardianIsUnknownNotReady() {
        // An unverified contact is not proven to work.
        val item = ReadinessPolicy.guardians(allReady.copy(lastGuardianDeliveryStatus = null))

        assertEquals(ReadinessState.UNKNOWN, item.state)
        assertEquals(ReadinessFix.SEND_TEST_ALERT, item.fix)
    }

    @Test
    fun failedGuardianDeliveryNeedsAttention() {
        val item = ReadinessPolicy.guardians(
            allReady.copy(lastGuardianDeliveryStatus = AlertDeliveryStatus.FAILED)
        )

        assertEquals(ReadinessState.ATTENTION, item.state)
    }

    @Test
    fun deliveredButUnacknowledgedIsUnknownInsideTheResendWindow() {
        val item = ReadinessPolicy.guardians(
            allReady.copy(lastGuardianDeliveryStatus = AlertDeliveryStatus.DELIVERED)
        )

        assertEquals(ReadinessState.UNKNOWN, item.state)
    }

    @Test
    fun deliveredButUnacknowledgedNeedsAttentionPastTheResendWindow() {
        val item = ReadinessPolicy.guardians(
            allReady.copy(
                lastGuardianDeliveryStatus = AlertDeliveryStatus.DELIVERED,
                lastGuardianSendAtMillis =
                    now - GuardianEscalationPolicy.GUARDIAN_RESEND_INTERVAL_MS - 1
            )
        )

        assertEquals(ReadinessState.ATTENTION, item.state)
    }

    // --- Live tracking ----------------------------------------------------

    @Test
    fun trackingIsReadyWhenLocationIsReadyAndTheEndpointIsReachable() {
        val item = ReadinessPolicy.liveTracking(allReady, ReadinessState.READY)

        assertEquals(ReadinessState.READY, item.state)
    }

    @Test
    fun trackingNeedsAttentionWhenTheEndpointIsUnreachable() {
        val item = ReadinessPolicy.liveTracking(
            allReady.copy(trackingEndpointHealth = EndpointHealth.UNREACHABLE),
            ReadinessState.READY
        )

        assertEquals(ReadinessState.ATTENTION, item.state)
    }

    @Test
    fun trackingIsUnknownBeforeTheEndpointIsChecked() {
        val item = ReadinessPolicy.liveTracking(
            allReady.copy(trackingEndpointHealth = EndpointHealth.NOT_CHECKED),
            ReadinessState.READY
        )

        assertEquals(ReadinessState.UNKNOWN, item.state)
    }

    @Test
    fun trackingCannotBeReadyWhileLocationNeedsAttention() {
        // Endpoint health is irrelevant if we cannot locate the user.
        val item = ReadinessPolicy.liveTracking(allReady, ReadinessState.ATTENTION)

        assertEquals(ReadinessState.UNKNOWN, item.state)
        assertEquals(ReadinessFix.LOCATION_SOURCE_SETTINGS, item.fix)
    }

    @Test
    fun trackingCannotBeReadyWhileLocationIsUnknown() {
        val item = ReadinessPolicy.liveTracking(allReady, ReadinessState.UNKNOWN)

        assertEquals(ReadinessState.UNKNOWN, item.state)
    }

    // --- SMS fallback -----------------------------------------------------

    @Test
    fun smsIsReadyAfterADeliveredSend() {
        assertEquals(ReadinessState.READY, ReadinessPolicy.smsFallback(allReady).state)
    }

    @Test
    fun smsIsReadyAfterAConfirmedSend() {
        val item = ReadinessPolicy.smsFallback(allReady.copy(lastSmsOutcome = SmsAttemptOutcome.SENT))

        assertEquals(ReadinessState.READY, item.state)
    }

    @Test
    fun smsIsUnknownWithoutPermission() {
        val item = ReadinessPolicy.smsFallback(allReady.copy(smsPermissionGranted = false))

        assertEquals(ReadinessState.UNKNOWN, item.state)
        assertEquals(ReadinessFix.APP_PERMISSION_SETTINGS, item.fix)
    }

    @Test
    fun smsIsUnknownBeforeAnyAttempt() {
        val item = ReadinessPolicy.smsFallback(allReady.copy(lastSmsOutcome = SmsAttemptOutcome.NONE))

        assertEquals(ReadinessState.UNKNOWN, item.state)
    }

    @Test
    fun failedSmsNeedsAttentionAndSurfacesTheCarrierReason() {
        val item = ReadinessPolicy.smsFallback(
            allReady.copy(
                lastSmsOutcome = SmsAttemptOutcome.FAILED,
                lastSmsFailureReason = "No cellular service"
            )
        )

        assertEquals(ReadinessState.ATTENTION, item.state)
        assertEquals("No cellular service", item.detail)
        // There is no OS screen that fixes "no signal".
        assertEquals(ReadinessFix.NONE, item.fix)
    }

    // --- Aggregate --------------------------------------------------------

    @Test
    fun evaluateReturnsTheFourChecksInDisplayOrder() {
        val items = ReadinessPolicy.evaluate(allReady)

        assertEquals(
            listOf(
                ReadinessCheck.LOCATION,
                ReadinessCheck.GUARDIANS,
                ReadinessCheck.LIVE_TRACKING,
                ReadinessCheck.SMS_FALLBACK
            ),
            items.map { it.check }
        )
    }

    @Test
    fun evaluateIsAllReadyForAFullyConfiguredDevice() {
        assertTrue(ReadinessPolicy.evaluate(allReady).all { it.state == ReadinessState.READY })
    }

    @Test
    fun locationFailureCascadesIntoLiveTrackingThroughEvaluate() {
        val items = ReadinessPolicy.evaluate(allReady.copy(locationServicesEnabled = false))
        val tracking = items.first { it.check == ReadinessCheck.LIVE_TRACKING }

        assertEquals(ReadinessState.ATTENTION, items.first().state)
        assertEquals(ReadinessState.UNKNOWN, tracking.state)
    }

    @Test
    fun aFreshInstallIsUnknownEverywhereRatherThanAlarming() {
        // Nothing has been tested yet, so nothing has actually failed.
        val items = ReadinessPolicy.evaluate(ReadinessInput(nowMillis = now))

        assertTrue(items.all { it.state == ReadinessState.UNKNOWN })
    }

    @Test
    fun contentDescriptionAnnouncesLabelAndState() {
        val items = ReadinessPolicy.evaluate(allReady)

        assertEquals("Location, ready", items.first().contentDescription)
        assertEquals(
            "Guardians, needs attention",
            ReadinessPolicy.guardians(
                allReady.copy(lastGuardianDeliveryStatus = AlertDeliveryStatus.FAILED)
            ).contentDescription
        )
    }
}
