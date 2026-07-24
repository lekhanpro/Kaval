package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardStateMachineTest {
    private fun triggered(time: Long = 1_000L): EmergencySessionState =
        GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                EmergencySessionState(),
                EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, time)
            ),
            EmergencyInput.AutoProtectionStarted(time)
        )

    @Test
    fun sosTriggerCreatesTriggeredSessionBeforeAutomaticProtection() {
        val state = GuardStateMachine.reduce(
            EmergencySessionState(),
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
        )

        assertEquals(IncidentLifecycle.TRIGGERED, state.lifecycle)
        assertEquals(AlertDeliveryStatus.QUEUED, state.communication.guardianAlertStatus)
        assertEquals(EmergencyLocationStatus.ACQUIRING, state.location.status)
        assertEquals("active_status", state.currentPromptId)
        assertEquals(1_000L, state.interactionPromptPresentedAtMillis)
    }

    @Test
    fun sosTriggerEntersAutomaticProtectionAndQueuesGuardianAlert() {
        val state = triggered()

        assertEquals(IncidentLifecycle.AUTO_PROTECTION, state.lifecycle)
        assertEquals(AlertDeliveryStatus.QUEUED, state.communication.guardianAlertStatus)
        assertEquals(EmergencyLocationStatus.ACQUIRING, state.location.status)
        assertEquals("active_status", state.currentPromptId)
    }

    @Test
    fun questionsDoNotBlockGuardianAlertInitiation() {
        val state = triggered()

        assertEquals(InteractionMode.UNKNOWN, state.interactionMode)
        assertEquals(AlertDeliveryStatus.QUEUED, state.communication.guardianAlertStatus)
    }

    @Test
    fun fullInteractionModeAllowsVoiceOutputAndImmediateNeedPrompt() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
        assertEquals(InteractionMode.FULL, state.interactionMode)
        assertTrue(state.voiceOutputAllowed)
        assertEquals("immediate_need", state.currentPromptId)
    }

    @Test
    fun discreetModeSuppressesVoiceOutput() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L)
        )

        assertEquals(InteractionMode.DISCREET, state.interactionMode)
        assertFalse(state.voiceOutputAllowed)
    }

    @Test
    fun silentModeStopsConversationalPromptsWithoutClosing() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 2_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
        assertEquals(InteractionMode.SILENT_PASSIVE, state.interactionMode)
        assertNull(state.currentPromptId)
    }

    @Test
    fun noResponseDoesNotCloseIncident() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.NoResponseTimeout(16_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
        assertEquals(InteractionMode.SILENT_PASSIVE, state.interactionMode)
        assertNotEquals(IncidentLifecycle.CLOSED, state.lifecycle)
    }

    @Test
    fun sosTriggerRecordsInteractionPromptPresentationTime() {
        val state = triggered(time = 1_000L)

        assertEquals(1_000L, state.interactionPromptPresentedAtMillis)
        assertEquals(InteractionMode.UNKNOWN, state.interactionMode)
    }

    @Test
    fun unknownDoesNotRemainIndefinitelyAfterInteractionTimeout() {
        val state = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.NoResponseTimeout(16_000L)
        )

        assertEquals(InteractionMode.SILENT_PASSIVE, state.interactionMode)
        assertEquals(PassiveModeReason.INACTIVITY_TIMEOUT, state.passiveModeReason)
        assertEquals(16_000L, state.passiveModeStartedAtMillis)
    }

    @Test
    fun discreetModeRemainsDiscreetAfterInteractionInactivityAlone() {
        val discreet = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L)
        )
        val timedOut = GuardStateMachine.reduce(
            discreet,
            EmergencyInput.NoResponseTimeout(61_000L)
        )

        assertEquals(InteractionMode.DISCREET, timedOut.interactionMode)
        assertEquals(PassiveModeReason.NONE, timedOut.passiveModeReason)
    }

    @Test
    fun userSelectedSilentPassiveRemainsSilentAfterInactivityAlone() {
        val silent = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 2_000L)
        )
        val timedOut = GuardStateMachine.reduce(
            silent,
            EmergencyInput.NoResponseTimeout(61_000L)
        )

        assertEquals(InteractionMode.SILENT_PASSIVE, timedOut.interactionMode)
        assertEquals(PassiveModeReason.USER_SELECTED_SILENCE, timedOut.passiveModeReason)
    }

    @Test
    fun inactivityDerivedPassiveBecomesUnresponsiveOnlyAfterConfirmationWindow() {
        val passive = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.NoResponseTimeout(16_000L)
        )
        val before = GuardStateMachine.reduce(
            passive,
            EmergencyInput.NoResponseTimeout(60_999L)
        )
        val at = GuardStateMachine.reduce(
            passive,
            EmergencyInput.NoResponseTimeout(61_000L)
        )

        assertEquals(InteractionMode.SILENT_PASSIVE, before.interactionMode)
        assertEquals(InteractionMode.UNRESPONSIVE, at.interactionMode)
        assertEquals(PassiveModeReason.INACTIVITY_TIMEOUT, at.passiveModeReason)
    }

    @Test
    fun explicitSilentModeAndInactivityPassiveRemainDistinguishable() {
        val explicitSilent = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 2_000L)
        )
        val inactivityPassive = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.NoResponseTimeout(16_000L)
        )

        assertEquals(InteractionMode.SILENT_PASSIVE, explicitSilent.interactionMode)
        assertEquals(InteractionMode.SILENT_PASSIVE, inactivityPassive.interactionMode)
        assertEquals(PassiveModeReason.USER_SELECTED_SILENCE, explicitSilent.passiveModeReason)
        assertEquals(PassiveModeReason.INACTIVITY_TIMEOUT, inactivityPassive.passiveModeReason)
    }

    @Test
    fun interactionTimeoutDoesNotReduceRisk() {
        val critical = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.DangerWorsening(2_000L)
        )
        val timedOut = GuardStateMachine.reduce(
            critical,
            EmergencyInput.NoResponseTimeout(16_000L)
        )

        assertEquals(RiskLevel.CRITICAL, timedOut.riskLevel)
    }

    @Test
    fun interactionTimeoutDoesNotClaimUnconsciousness() {
        val timedOut = GuardStateMachine.reduce(
            triggered(time = 1_000L),
            EmergencyInput.NoResponseTimeout(16_000L)
        )

        assertEquals(InteractionMode.SILENT_PASSIVE, timedOut.interactionMode)
        assertNotEquals(InteractionMode.UNRESPONSIVE, timedOut.interactionMode)
    }

    @Test
    fun interactionTimeoutBoundaryIsDeterministic() {
        val initial = triggered(time = 1_000L)
        val before = GuardStateMachine.reduce(
            initial,
            EmergencyInput.NoResponseTimeout(15_999L)
        )
        val at = GuardStateMachine.reduce(
            initial,
            EmergencyInput.NoResponseTimeout(16_000L)
        )
        val after = GuardStateMachine.reduce(
            initial,
            EmergencyInput.NoResponseTimeout(16_001L)
        )

        assertEquals(InteractionMode.UNKNOWN, before.interactionMode)
        assertEquals(InteractionMode.SILENT_PASSIVE, at.interactionMode)
        assertEquals(InteractionMode.SILENT_PASSIVE, after.interactionMode)
    }

    @Test
    fun dangerWorseningRaisesEscalation() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.DangerWorsening(2_000L)
        )

        assertEquals(RiskLevel.CRITICAL, state.riskLevel)
        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
    }

    @Test
    fun stabilisationDoesNotCloseSession() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.StabilisationReached(2_000L)
        )

        assertEquals(IncidentLifecycle.STABILISING, state.lifecycle)
        assertNotEquals(IncidentLifecycle.CLOSED, state.lifecycle)
    }

    @Test
    fun guardianAcknowledgementDoesNotCloseSession() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.GuardianAcknowledged("guardian-1", 2_000L)
        )

        assertEquals(AlertDeliveryStatus.ACKNOWLEDGED, state.communication.guardianAlertStatus)
        assertNotEquals(IncidentLifecycle.CLOSED, state.lifecycle)
    }

    @Test
    fun oneClosureRequestDoesNotCloseSession() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.ClosureRequested(2_000L)
        )

        assertEquals(IncidentLifecycle.CLOSURE_PENDING, state.lifecycle)
        assertEquals(ClosureStatus.CONFIRMATION_REQUIRED, state.closureStatus)
    }

    @Test
    fun secureClosureReachesClosed() {
        val pending = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.ClosureRequested(2_000L)
        )
        val closed = GuardStateMachine.reduce(
            pending,
            EmergencyInput.SecureClosureConfirmed(3_000L)
        )

        assertEquals(IncidentLifecycle.CLOSED, closed.lifecycle)
        assertEquals(ClosureStatus.SECURELY_CLOSED, closed.closureStatus)
    }

    @Test
    fun dangerReturningFromStabilisationReturnsToActive() {
        val stabilising = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.StabilisationReached(2_000L)
        )
        val active = GuardStateMachine.reduce(
            stabilising,
            EmergencyInput.DangerReturned(3_000L)
        )

        assertEquals(IncidentLifecycle.ACTIVE, active.lifecycle)
        assertEquals(RiskLevel.CRITICAL, active.riskLevel)
    }

    @Test
    fun lastKnownLocationStoresFreshnessMetadata() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.LocationUpdated(
                EmergencyLocation(
                    latitude = 12.9,
                    longitude = 77.5,
                    accuracyMeters = 42f,
                    capturedAtMillis = 1_000L,
                    status = EmergencyLocationStatus.LAST_KNOWN,
                    freshnessMillis = 5_000L
                ),
                6_000L
            )
        )

        assertEquals(EmergencyLocationStatus.LAST_KNOWN, state.location.status)
        assertEquals(42f, state.location.accuracyMeters)
        assertEquals(5_000L, state.location.freshnessMillis)
    }

    @Test
    fun staleLocationIsLabelledStale() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.LocationUpdated(
                EmergencyLocation(status = EmergencyLocationStatus.STALE, freshnessMillis = 600_000L),
                2_000L
            )
        )

        assertEquals(EmergencyLocationStatus.STALE, state.location.status)
    }

    @Test
    fun freshLocationReplacesPreviousLocation() {
        val old = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.LocationUpdated(
                EmergencyLocation(latitude = 1.0, longitude = 1.0, status = EmergencyLocationStatus.LAST_KNOWN),
                2_000L
            )
        )
        val fresh = GuardStateMachine.reduce(
            old,
            EmergencyInput.LocationUpdated(
                EmergencyLocation(latitude = 2.0, longitude = 2.0, status = EmergencyLocationStatus.CURRENT),
                3_000L
            )
        )

        assertEquals(EmergencyLocationStatus.CURRENT, fresh.location.status)
        assertEquals(2.0, fresh.location.latitude ?: 0.0, 0.0)
    }

    @Test
    fun failedDeliveryDoesNotBecomeAcknowledged() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.FAILED, 2_000L)
        )

        assertEquals(AlertDeliveryStatus.FAILED, state.communication.guardianAlertStatus)
    }

    @Test
    fun offlineAlertRemainsQueued() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.ConnectivityChanged(ConnectivityStatus.OFFLINE, 2_000L)
        )

        assertEquals(ConnectivityStatus.OFFLINE, state.connectivityStatus)
        assertEquals(AlertDeliveryStatus.QUEUED, state.communication.guardianAlertStatus)
    }

    @Test
    fun retriedAlertPreservesSessionIdentity() {
        val initial = triggered()
        val retry = GuardStateMachine.reduce(
            initial,
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.RETRYING, 2_000L)
        )

        assertEquals(initial.sessionId, retry.sessionId)
        assertEquals(AlertDeliveryStatus.RETRYING, retry.communication.guardianAlertStatus)
    }

    @Test
    fun permissionDenialProducesRecoverableLocationState() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.LocationUpdated(
                EmergencyLocation(status = EmergencyLocationStatus.PERMISSION_REQUIRED),
                2_000L
            )
        )

        assertEquals(EmergencyLocationStatus.PERMISSION_REQUIRED, state.location.status)
        assertEquals(IncidentLifecycle.AUTO_PROTECTION, state.lifecycle)
    }

    @Test
    fun locationFailureDoesNotTerminateSession() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.LocationUpdated(
                EmergencyLocation(status = EmergencyLocationStatus.UNAVAILABLE),
                2_000L
            )
        )

        assertNotEquals(IncidentLifecycle.CLOSED, state.lifecycle)
    }

    @Test
    fun guidanceComesFromApprovedLibrary() {
        val instruction = GuardPlaybooks.firstInstructionFor(GuidanceMode.ESCAPE)

        assertEquals("escape_v1", instruction.playbookId)
        assertNotNull(GuardPlaybooks.instructionById(instruction.id))
    }

    @Test
    fun unknownHazardDoesNotPassAsClear() {
        val withNeed = GuardStateMachine.reduce(
            GuardStateMachine.reduce(triggered(), EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L)),
            EmergencyInput.ImmediateNeedSelected(ImmediateNeed.MOVE_AWAY, 3_000L)
        )
        val state = GuardStateMachine.reduce(
            withNeed,
            EmergencyInput.HazardReported(HazardType.MOVING_TRAFFIC, SafetyAnswer.NOT_SURE, 4_000L)
        )

        assertNull(state.currentInstructionId)
        assertEquals(RiskLevel.CRITICAL, state.riskLevel)
    }

    @Test
    fun fireOrSmokeBlocksShelterInstruction() {
        val withNeed = GuardStateMachine.reduce(
            GuardStateMachine.reduce(triggered(), EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L)),
            EmergencyInput.ImmediateNeedSelected(ImmediateNeed.CANNOT_MOVE, 3_000L)
        )
        val state = GuardStateMachine.reduce(
            withNeed,
            EmergencyInput.HazardReported(HazardType.FIRE, SafetyAnswer.YES, 4_000L)
        )

        assertNull(state.currentInstructionId)
        assertEquals("hazard_blocked", state.currentPromptId)
    }

    @Test
    fun movingTrafficBlocksUnsafeMovementInstruction() {
        val withNeed = GuardStateMachine.reduce(
            GuardStateMachine.reduce(triggered(), EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L)),
            EmergencyInput.ImmediateNeedSelected(ImmediateNeed.MOVE_AWAY, 3_000L)
        )
        val state = GuardStateMachine.reduce(
            withNeed,
            EmergencyInput.HazardReported(HazardType.MOVING_TRAFFIC, SafetyAnswer.YES, 4_000L)
        )

        assertNull(state.currentInstructionId)
        assertEquals("hazard_blocked", state.currentPromptId)
    }

    @Test
    fun optionalClassificationCannotSetArbitraryInstruction() {
        val state = triggered()

        assertNull(state.currentInstructionId)
        assertNull(GuardPlaybooks.instructionById("model_generated_first_aid"))
    }

    @Test
    fun unrestrictedGeneratedInstructionCannotReachUiState() {
        val instruction = GuardPlaybooks.firstInstructionFor(GuidanceMode.MEDICAL)

        assertTrue(instruction.playbookId.endsWith("_v1"))
        assertFalse(instruction.text.contains("AI", ignoreCase = true))
    }

    @Test
    fun firstGuidanceRouteNeedsNoKeyboardInput() {
        val withNeed = GuardStateMachine.reduce(
            GuardStateMachine.reduce(triggered(), EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L)),
            EmergencyInput.ImmediateNeedSelected(ImmediateNeed.MONITOR_ONLY, 3_000L)
        )

        assertNotNull(withNeed.currentPromptId)
        assertFalse(withNeed.currentPromptId.orEmpty().contains("text"))
    }

    @Test
    fun approvedInstructionHasNoMoreThanFourResponses() {
        GuardPlaybooks.firstInstructionFor(GuidanceMode.ESCAPE).availableResponses.let {
            assertTrue(it.size <= 4)
        }
    }

    @Test
    fun discreetModeHasNoVoiceSideEffect() {
        val state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L)
        )

        assertFalse(state.voiceOutputAllowed)
    }

    @Test
    fun closureRequiresSecureInteraction() {
        val requested = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.ClosureRequested(2_000L)
        )

        assertEquals(ClosureStatus.CONFIRMATION_REQUIRED, requested.closureStatus)
        assertNotEquals(IncidentLifecycle.CLOSED, requested.lifecycle)
    }
}
