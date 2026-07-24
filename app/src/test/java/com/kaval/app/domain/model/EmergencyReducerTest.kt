package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyReducerTest {
    @Test
    fun sosTriggerEstablishesInitialHighRiskFromTransition() {
        val idle = EmergencySessionState(riskLevel = RiskLevel.SUPPORT)
        val result = idle.apply(EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L))

        val state = result.appliedState()
        assertEquals(RiskLevel.HIGH, state.riskLevel)
        assertEquals(IncidentLifecycle.TRIGGERED, state.lifecycle)
        assertEquals(1_000L, state.interactionPromptPresentedAtMillis)
    }

    @Test
    fun defaultStateIsNotAnActiveSosSession() {
        val state = EmergencySessionState()

        assertEquals(IncidentLifecycle.IDLE, state.lifecycle)
        assertEquals(RiskLevel.SUPPORT, state.riskLevel)
        assertEquals(null, state.triggerMethod)
    }

    @Test
    fun duplicateSosTriggerIsRejectedAndPreservesState() {
        val active = triggered()
        val result = active.apply(EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 2_000L))

        result.assertRejected(TransitionRejectionReason.DUPLICATE_SESSION_TRIGGER, active)
    }

    @Test
    fun autoProtectionStartUsesDocumentedInitialTransition() {
        val triggered = EmergencySessionState().apply(
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
        ).appliedState()
        val result = triggered.apply(EmergencyInput.AutoProtectionStarted(1_001L))

        val state = result.appliedState()
        assertEquals(IncidentLifecycle.AUTO_PROTECTION, state.lifecycle)
        assertEquals(TriggerMethod.EMERGENCY_SOS, state.triggerMethod)
        assertEquals(RiskLevel.HIGH, state.riskLevel)
    }

    @Test
    fun dangerWorseningEscalatesRiskWithCurrentEventEvidence() {
        val state = triggered().apply(EmergencyInput.DangerWorsening(2_000L)).appliedState()

        assertEquals(RiskLevel.CRITICAL, state.riskLevel)
        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
    }

    @Test
    fun riskReductionRequiresPositiveEvidence() {
        val critical = critical()
        val rejected = critical.apply(EmergencyInput.RiskReductionRequested(RiskLevel.HIGH, null, 3_000L))
        val accepted = critical.apply(
            EmergencyInput.RiskReductionRequested(
                proposedRisk = RiskLevel.HIGH,
                evidence = RiskChangeEvidence.USER_CONFIRMED_SEPARATION_FROM_DANGER,
                timestamp = 4_000L
            )
        )

        rejected.assertRejected(TransitionRejectionReason.INVALID_RISK_REDUCTION_EVIDENCE, critical)
        assertEquals(RiskLevel.HIGH, accepted.appliedState().riskLevel)
    }

    @Test
    fun criticalToHighIsRiskReductionAndNeedsEvidence() {
        val critical = critical()
        val result = critical.apply(EmergencyInput.RiskReductionRequested(RiskLevel.HIGH, null, 3_000L))

        result.assertRejected(TransitionRejectionReason.INVALID_RISK_REDUCTION_EVIDENCE, critical)
    }

    @Test
    fun silenceAndTimeoutCannotReduceRisk() {
        val critical = critical()
        val silent = critical.apply(EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 3_000L)).appliedState()
        val timedOut = critical.apply(EmergencyInput.NoResponseTimeout(16_000L)).appliedState()

        assertEquals(RiskLevel.CRITICAL, silent.riskLevel)
        assertEquals(PassiveModeReason.USER_SELECTED_SILENCE, silent.passiveModeReason)
        assertEquals(RiskLevel.CRITICAL, timedOut.riskLevel)
    }

    @Test
    fun unresponsiveCannotReduceRisk() {
        val passive = GuardStateMachine.reduce(
            critical(),
            EmergencyInput.NoResponseTimeout(16_000L)
        )
        val unresponsive = passive.apply(EmergencyInput.NoResponseTimeout(61_000L)).appliedState()

        assertEquals(InteractionMode.UNRESPONSIVE, unresponsive.interactionMode)
        assertEquals(RiskLevel.CRITICAL, unresponsive.riskLevel)
    }

    @Test
    fun sentDeliveredAcknowledgedAndDialerDoNotReduceRiskOrMarkSafe() {
        val state = critical()
            .apply(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 3_000L)).appliedState()
            .apply(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.DELIVERED, 4_000L)).appliedState()
            .apply(EmergencyInput.GuardianAcknowledged("guardian-1", 5_000L)).appliedState()
            .apply(EmergencyInput.EmergencyCallUiOpened(6_000L)).appliedState()

        assertEquals(RiskLevel.CRITICAL, state.riskLevel)
        assertEquals(UserSafetyState.UNKNOWN, state.communication.userSafetyState)
        assertEquals(EmergencyServiceContactStatus.CALL_UI_OPENED, state.communication.emergencyServiceContactStatus)
    }

    @Test
    fun stabilisationRequiresPositiveEvidence() {
        val active = triggered()
        val rejected = active.apply(EmergencyInput.StabilisationReached(2_000L, evidence = null))
        val accepted = active.apply(
            EmergencyInput.StabilisationReached(
                timestamp = 3_000L,
                evidence = RiskChangeEvidence.REPORTED_HAZARD_RESOLVED
            )
        )

        rejected.assertRejected(TransitionRejectionReason.MISSING_POSITIVE_SAFETY_EVIDENCE, active)
        assertEquals(IncidentLifecycle.STABILISING, accepted.appliedState().lifecycle)
    }

    @Test
    fun handoverRequiresVerifiedHandoverEvidence() {
        val active = triggered()
        val rejected = active.apply(
            EmergencyInput.SafeHandoverRequested(
                timestamp = 2_000L,
                evidence = RiskChangeEvidence.GUARDIAN_CONFIRMED_ACTIVE_CONTACT
            )
        )
        val accepted = active.apply(
            EmergencyInput.SafeHandoverRequested(
                timestamp = 3_000L,
                evidence = RiskChangeEvidence.VERIFIED_HANDOVER_COMPLETED
            )
        )

        rejected.assertRejected(TransitionRejectionReason.MISSING_POSITIVE_SAFETY_EVIDENCE, active)
        assertEquals(IncidentLifecycle.SAFE_HANDOVER, accepted.appliedState().lifecycle)
    }

    @Test
    fun closureRequestAloneDoesNotCloseAndSecureClosureRequiresEvidence() {
        val requested = triggered().apply(EmergencyInput.ClosureRequested(2_000L)).appliedState()
        val rejected = requested.apply(EmergencyInput.SecureClosureConfirmed(3_000L, evidence = null))
        val closed = requested.apply(
            EmergencyInput.SecureClosureConfirmed(
                timestamp = 4_000L,
                evidence = RiskChangeEvidence.USER_CONFIRMED_SAFE_THROUGH_SECURE_CLOSURE
            )
        )

        assertEquals(IncidentLifecycle.CLOSURE_PENDING, requested.lifecycle)
        rejected.assertRejected(TransitionRejectionReason.MISSING_POSITIVE_SAFETY_EVIDENCE, requested)
        assertEquals(IncidentLifecycle.CLOSED, closed.appliedState().lifecycle)
    }

    @Test
    fun guardianAcknowledgementCannotStabiliseHandoverOrClose() {
        val acknowledged = triggered().apply(EmergencyInput.GuardianAcknowledged("guardian-1", 2_000L)).appliedState()
        val closureAttempt = acknowledged.apply(EmergencyInput.SecureClosureConfirmed(3_000L))

        assertEquals(IncidentLifecycle.AUTO_PROTECTION, acknowledged.lifecycle)
        closureAttempt.assertRejected(TransitionRejectionReason.INVALID_LIFECYCLE_TRANSITION, acknowledged)
    }

    @Test
    fun closedSessionCannotReopenOrMutate() {
        val closed = triggered()
            .apply(EmergencyInput.ClosureRequested(2_000L)).appliedState()
            .apply(EmergencyInput.SecureClosureConfirmed(3_000L)).appliedState()
        val result = closed.apply(EmergencyInput.DangerReturned(4_000L))

        result.assertRejected(TransitionRejectionReason.TERMINAL_SESSION_CLOSED, closed)
    }

    @Test
    fun validLocationEvidenceUpdatesOnlyLocationAxis() {
        val active = triggered().apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L)).appliedState()
        val location = EmergencyLocation.observed(
            latitude = 12.9,
            longitude = 77.5,
            accuracyMeters = 20f,
            capturedAtMillis = 3_000L,
            source = LocationEvidenceSource.DEVICE_GPS,
            nowMillis = 3_000L
        )
        val updated = active.apply(EmergencyInput.LocationUpdated(location, 3_000L)).appliedState()

        assertEquals(location, updated.location)
        assertEquals(active.riskLevel, updated.riskLevel)
        assertEquals(InteractionMode.DISCREET, updated.interactionMode)
    }

    @Test
    fun invalidLocationEvidenceIsRejected() {
        val active = triggered()
        val invalid = EmergencyLocation(condition = EvidenceCondition.INVALID)
        val result = active.apply(EmergencyInput.LocationUpdated(invalid, 2_000L))

        result.assertRejected(TransitionRejectionReason.INVALID_LOCATION_EVIDENCE, active)
    }

    @Test
    fun communicationChangeDoesNotFabricateDelivery() {
        val active = triggered()
        val offline = active.apply(EmergencyInput.ConnectivityChanged(ConnectivityStatus.OFFLINE, 2_000L)).appliedState()

        assertEquals(ConnectivityStatus.OFFLINE, offline.connectivityStatus)
        assertTrue(offline.communication.guardianDeliveries.isEmpty())
        assertEquals(AlertDeliveryStatus.QUEUED, offline.communication.guardianAlertStatus)
    }

    @Test
    fun rejectedTransitionPreservesCompletePriorState() {
        val active = triggered()
        val result = active.apply(EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 2_000L))

        result.assertRejected(TransitionRejectionReason.DUPLICATE_SESSION_TRIGGER, active)
    }

    @Test
    fun reducerResultIsDeterministicForSameStateAndEvent() {
        val active = triggered()
        val event = EmergencyInput.RiskReductionRequested(
            proposedRisk = RiskLevel.MODERATE,
            evidence = RiskChangeEvidence.USER_CONFIRMED_SEPARATION_FROM_DANGER,
            timestamp = 2_000L
        )

        assertEquals(active.apply(event), active.apply(event))
    }

    @Test
    fun reducerDoesNotNeedAndroidNetworkDatabaseOrClockDependencies() {
        val triggered = EmergencySessionState().apply(
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
        ).appliedState()
        val active = triggered.apply(EmergencyInput.AutoProtectionStarted(1_001L)).appliedState()

        assertEquals(1_000L, active.createdAtMillis)
        assertEquals(1_001L, active.updatedAtMillis)
        assertEquals(RiskLevel.HIGH, active.riskLevel)
    }

    private fun triggered(): EmergencySessionState =
        GuardStateMachine.reduceWithResult(
            GuardStateMachine.reduceWithResult(
                EmergencySessionState(sessionId = "incident-1", createdAtMillis = 1_000L),
                EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
            ).appliedState(),
            EmergencyInput.AutoProtectionStarted(1_000L)
        ).appliedState()

    private fun triggeredOnly(): EmergencySessionState =
        GuardStateMachine.reduceWithResult(
            EmergencySessionState(sessionId = "incident-1"),
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
        ).appliedState()

    private fun critical(): EmergencySessionState =
        triggered().apply(EmergencyInput.DangerWorsening(2_000L)).appliedState()

    private fun EmergencySessionState.apply(input: EmergencyInput): TransitionResult =
        GuardStateMachine.reduceWithResult(this, input)

    private fun TransitionResult.appliedState(): EmergencySessionState =
        when (this) {
            is TransitionResult.Applied -> state
            is TransitionResult.Rejected -> error("Expected applied transition, got $reason")
        }

    private fun TransitionResult.assertRejected(
        reason: TransitionRejectionReason,
        expectedState: EmergencySessionState
    ) {
        assertTrue(this is TransitionResult.Rejected)
        val rejected = this as TransitionResult.Rejected
        assertEquals(reason, rejected.reason)
        assertSame(expectedState, rejected.state)
    }
}
