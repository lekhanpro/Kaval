package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Stage 11: Stabilisation, handover, and secure closure.
 *
 * Tests the complete lifecycle after immediate danger without confusing
 * temporary safety with closure.
 */
class StabilisationAndClosureTest {

    private fun activeSession() = EmergencySessionState(
        lifecycle = IncidentLifecycle.ACTIVE,
        interactionMode = InteractionMode.FULL,
        riskLevel = RiskLevel.HIGH,
        createdAtMillis = 1_000L
    )

    @Test
    fun stabilisationRemainsActiveSession() {
        val stabilised = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        assertEquals(IncidentLifecycle.STABILISING, stabilised.lifecycle)
        assertNotEquals(IncidentLifecycle.CLOSED, stabilised.lifecycle)
        assertEquals(ClosureStatus.NONE, stabilised.closureStatus)
    }

    @Test
    fun stabilisationPreservesLocationSharing() {
        val withLocation = activeSession().copy(
            location = EmergencyLocation.observed(
                latitude = 12.9,
                longitude = 77.5,
                accuracyMeters = 10f,
                capturedAtMillis = 1_500L,
                source = LocationEvidenceSource.DEVICE_GPS,
                nowMillis = 1_500L
            )
        )

        val stabilised = GuardStateMachine.reduce(
            withLocation,
            EmergencyInput.StabilisationReached(2_000L)
        )

        assertEquals(IncidentLifecycle.STABILISING, stabilised.lifecycle)
        // Location evidence preserved
        assertEquals(12.9, stabilised.location.latitude!!, 0.01)
        assertEquals(77.5, stabilised.location.longitude!!, 0.01)
    }

    @Test
    fun stabilisationPreservesGuardianState() {
        val withGuardian = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.GuardianDeliveryChanged("g1", AlertDeliveryStatus.SENT, 1_500L)
        )

        val stabilised = GuardStateMachine.reduce(
            withGuardian,
            EmergencyInput.StabilisationReached(2_000L)
        )

        assertEquals(IncidentLifecycle.STABILISING, stabilised.lifecycle)
        assertEquals(AlertDeliveryStatus.SENT, stabilised.communication.guardianAlertStatus)
    }

    @Test
    fun guardianAcknowledgementDoesNotCloseSession() {
        val stabilised = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        val acknowledged = GuardStateMachine.reduce(
            stabilised,
            EmergencyInput.GuardianAcknowledged("guardian-1", 3_000L)
        )

        assertNotEquals(IncidentLifecycle.CLOSED, acknowledged.lifecycle)
        assertEquals(IncidentLifecycle.STABILISING, acknowledged.lifecycle)
    }

    @Test
    fun safeHandoverIsExplicitTransition() {
        val stabilised = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        val handover = GuardStateMachine.reduce(
            stabilised,
            EmergencyInput.SafeHandoverRequested(3_000L)
        )

        assertEquals(IncidentLifecycle.SAFE_HANDOVER, handover.lifecycle)
        assertEquals("safe_handover", handover.currentPromptId)
    }

    @Test
    fun closureRequiresSecureConfirmation() {
        val stabilised = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        // First: Request closure
        val closureRequested = GuardStateMachine.reduce(
            stabilised,
            EmergencyInput.ClosureRequested(3_000L)
        )

        assertEquals(IncidentLifecycle.CLOSURE_PENDING, closureRequested.lifecycle)
        assertEquals(ClosureStatus.CONFIRMATION_REQUIRED, closureRequested.closureStatus)
        assertNotEquals(IncidentLifecycle.CLOSED, closureRequested.lifecycle)

        // Second: Secure confirmation required
        val closed = GuardStateMachine.reduce(
            closureRequested,
            EmergencyInput.SecureClosureConfirmed(4_000L)
        )

        assertEquals(IncidentLifecycle.CLOSED, closed.lifecycle)
        assertEquals(ClosureStatus.SECURELY_CLOSED, closed.closureStatus)
    }

    @Test
    fun oneTapCannotEndSos() {
        val active = activeSession()

        val closureRequested = GuardStateMachine.reduce(
            active,
            EmergencyInput.ClosureRequested(2_000L)
        )

        // Still not closed after one tap
        assertEquals(IncidentLifecycle.CLOSURE_PENDING, closureRequested.lifecycle)
        assertNotEquals(IncidentLifecycle.CLOSED, closureRequested.lifecycle)
    }

    @Test
    fun dangerReturnedFromStabilisationReactivates() {
        val stabilised = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        val dangerReturned = GuardStateMachine.reduce(
            stabilised,
            EmergencyInput.DangerReturned(3_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, dangerReturned.lifecycle)
        assertEquals(RiskLevel.CRITICAL, dangerReturned.riskLevel)
        assertEquals(ClosureStatus.NONE, dangerReturned.closureStatus)
    }

    @Test
    fun dangerReturnedFromHandoverReactivates() {
        val handover = GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                activeSession(),
                EmergencyInput.StabilisationReached(2_000L)
            ),
            EmergencyInput.SafeHandoverRequested(3_000L)
        )

        val dangerReturned = GuardStateMachine.reduce(
            handover,
            EmergencyInput.DangerReturned(4_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, dangerReturned.lifecycle)
        assertEquals(RiskLevel.CRITICAL, dangerReturned.riskLevel)
    }

    @Test
    fun dangerReturnedFromClosurePendingReactivates() {
        val closurePending = GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                activeSession(),
                EmergencyInput.StabilisationReached(2_000L)
            ),
            EmergencyInput.ClosureRequested(3_000L)
        )

        val dangerReturned = GuardStateMachine.reduce(
            closurePending,
            EmergencyInput.DangerReturned(4_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, dangerReturned.lifecycle)
        assertEquals(RiskLevel.CRITICAL, dangerReturned.riskLevel)
        assertEquals(ClosureStatus.NONE, dangerReturned.closureStatus)
    }

    @Test
    fun closedSessionClearsActivePrompts() {
        val closed = GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                activeSession().copy(currentPromptId = "danger_worsening"),
                EmergencyInput.ClosureRequested(2_000L)
            ),
            EmergencyInput.SecureClosureConfirmed(3_000L)
        )

        assertNull(closed.currentPromptId)
        assertNull(closed.currentInstructionId)
    }

    @Test
    fun closedSessionCannotBeReopened() {
        val closed = GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                activeSession(),
                EmergencyInput.ClosureRequested(2_000L)
            ),
            EmergencyInput.SecureClosureConfirmed(3_000L)
        )

        // Attempt to reopen
        val result = GuardStateMachine.reduceWithResult(
            closed,
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 4_000L)
        )

        // Must be rejected
        assertEquals(TransitionResult.Rejected::class, result::class)
        assertEquals(IncidentLifecycle.CLOSED, closed.lifecycle)
    }

    @Test
    fun closureRequestPreservesGuardianDeliveries() {
        val withGuardians = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.GuardianDeliveryChanged("g1", AlertDeliveryStatus.DELIVERED, 1_500L)
        )

        val closurePending = GuardStateMachine.reduce(
            withGuardians,
            EmergencyInput.ClosureRequested(2_000L)
        )

        // Guardian records preserved during closure process
        assertEquals(1, closurePending.communication.guardianDeliveries.size)
        assertEquals(AlertDeliveryStatus.DELIVERED, closurePending.communication.guardianAlertStatus)
    }

    @Test
    fun stabilisationRecordsLastUserInteraction() {
        val stabilised = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        assertEquals(2_000L, stabilised.lastUserInteractionAtMillis)
    }

    @Test
    fun closureRequestRecordsLastUserInteraction() {
        val closurePending = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.ClosureRequested(2_500L)
        )

        assertEquals(2_500L, closurePending.lastUserInteractionAtMillis)
    }

    @Test
    fun secureClosureConfirmsTimestamp() {
        val closed = GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                activeSession(),
                EmergencyInput.ClosureRequested(2_000L)
            ),
            EmergencyInput.SecureClosureConfirmed(3_000L)
        )

        assertEquals(3_000L, closed.lastUserInteractionAtMillis)
        assertEquals(3_000L, closed.updatedAtMillis)
    }

    @Test
    fun stoppedMovementDoesNotAutoClose() {
        val withLocation = activeSession().copy(
            location = EmergencyLocation.observed(
                latitude = 12.9,
                longitude = 77.5,
                accuracyMeters = 10f,
                capturedAtMillis = 1_500L,
                source = LocationEvidenceSource.DEVICE_GPS,
                nowMillis = 1_500L
            )
        )

        // Same location update (no movement)
        val sameLocation = GuardStateMachine.reduce(
            withLocation,
            EmergencyInput.LocationUpdated(
                EmergencyLocation.observed(
                    latitude = 12.9,
                    longitude = 77.5,
                    accuracyMeters = 10f,
                    capturedAtMillis = 10_000L,
                    source = LocationEvidenceSource.DEVICE_GPS,
                    nowMillis = 10_000L
                ),
                10_000L
            )
        )

        // Session remains active despite no movement
        assertEquals(IncidentLifecycle.ACTIVE, sameLocation.lifecycle)
    }

    @Test
    fun reachingPublicPlaceDoesNotAutoClose() {
        // User reports they're in a public place, but this alone doesn't close
        val stabilised = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        assertEquals(IncidentLifecycle.STABILISING, stabilised.lifecycle)
        assertNotEquals(IncidentLifecycle.CLOSED, stabilised.lifecycle)
    }

    @Test
    fun inactivityDoesNotCloseSession() {
        // Start with UNKNOWN mode (before user chooses interaction)
        // to allow NoResponseTimeout to trigger SILENT_PASSIVE transition
        val unknownMode = activeSession().copy(
            interactionMode = InteractionMode.UNKNOWN,
            interactionPromptPresentedAtMillis = 1_000L
        )
        
        val silent = GuardStateMachine.reduce(
            unknownMode,
            EmergencyInput.NoResponseTimeout(16_000L)
        )

        assertEquals(InteractionMode.SILENT_PASSIVE, silent.interactionMode)
        assertEquals(IncidentLifecycle.ACTIVE, silent.lifecycle)
        assertNotEquals(IncidentLifecycle.CLOSED, silent.lifecycle)
    }

    @Test
    fun networkFailureDoesNotCloseSession() {
        val offline = GuardStateMachine.reduce(
            activeSession(),
            EmergencyInput.ConnectivityChanged(ConnectivityStatus.OFFLINE, 2_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, offline.lifecycle)
        assertNotEquals(IncidentLifecycle.CLOSED, offline.lifecycle)
    }
}
