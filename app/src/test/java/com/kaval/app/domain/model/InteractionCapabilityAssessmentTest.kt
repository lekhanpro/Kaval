package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 7: Interaction Capability Assessment Tests
 * 
 * Tests the interaction capability selection screen where the user chooses:
 * - Yes (FULL mode)
 * - Only discreetly (DISCREET mode)
 * - Stay silent (SILENT_PASSIVE mode)
 * 
 * Or times out with no response → SILENT_PASSIVE with INACTIVITY_TIMEOUT reason
 */
class InteractionCapabilityAssessmentTest {

    @Test
    fun autoProtectionMustBeRunningBeforeInteractionPrompt() {
        val idle = EmergencySessionState()
        
        assertEquals(IncidentLifecycle.IDLE, idle.lifecycle)
        assertEquals(InteractionMode.UNKNOWN, idle.interactionMode)
        assertNull(idle.interactionPromptPresentedAtMillis)
    }

    @Test
    fun autoProtectionStartRecordsInteractionPromptTimestamp() {
        val triggered = EmergencySessionState()
            .apply(EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L))
            .appliedState()
        
        val autoProtection = triggered
            .apply(EmergencyInput.AutoProtectionStarted(1_000L))
            .appliedState()
        
        assertEquals(IncidentLifecycle.AUTO_PROTECTION, autoProtection.lifecycle)
        assertEquals(1_000L, autoProtection.interactionPromptPresentedAtMillis)
        assertEquals(InteractionMode.UNKNOWN, autoProtection.interactionMode)
    }

    @Test
    fun selectingFullModeTransitionsToActiveWithVoiceOutput() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val fullMode = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L))
            .appliedState()
        
        assertEquals(IncidentLifecycle.ACTIVE, fullMode.lifecycle)
        assertEquals(InteractionMode.FULL, fullMode.interactionMode)
        assertEquals(true, fullMode.voiceOutputAllowed)
        assertEquals(2_000L, fullMode.lastUserInteractionAtMillis)
        assertEquals(PassiveModeReason.NONE, fullMode.passiveModeReason)
        assertNull(fullMode.passiveModeStartedAtMillis)
        assertEquals("immediate_need", fullMode.currentPromptId)
    }

    @Test
    fun selectingDiscreetModeTransitionsToActiveWithoutVoiceOutput() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val discreetMode = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 3_000L))
            .appliedState()
        
        assertEquals(IncidentLifecycle.ACTIVE, discreetMode.lifecycle)
        assertEquals(InteractionMode.DISCREET, discreetMode.interactionMode)
        assertEquals(false, discreetMode.voiceOutputAllowed)
        assertEquals(3_000L, discreetMode.lastUserInteractionAtMillis)
        assertEquals(PassiveModeReason.NONE, discreetMode.passiveModeReason)
        assertNull(discreetMode.passiveModeStartedAtMillis)
        assertEquals("immediate_need", discreetMode.currentPromptId)
    }

    @Test
    fun selectingSilentModeTransitionsToActiveInPassiveMode() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val silentMode = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 4_000L))
            .appliedState()
        
        assertEquals(IncidentLifecycle.ACTIVE, silentMode.lifecycle)
        assertEquals(InteractionMode.SILENT_PASSIVE, silentMode.interactionMode)
        assertEquals(false, silentMode.voiceOutputAllowed)
        assertEquals(4_000L, silentMode.lastUserInteractionAtMillis)
        assertEquals(PassiveModeReason.USER_SELECTED_SILENCE, silentMode.passiveModeReason)
        assertEquals(4_000L, silentMode.passiveModeStartedAtMillis)
        assertNull(silentMode.currentPromptId)
    }

    @Test
    fun noResponseAfterTimeoutTransitionsToSilentPassive() {
        val autoProtection = autoProtectionSession(1_000L)
        val timeoutAt = 1_000L + GuardStateMachine.INITIAL_INTERACTION_TIMEOUT_MS
        
        val timedOut = autoProtection
            .apply(EmergencyInput.NoResponseTimeout(timeoutAt))
            .appliedState()
        
        assertEquals(IncidentLifecycle.ACTIVE, timedOut.lifecycle)
        assertEquals(InteractionMode.SILENT_PASSIVE, timedOut.interactionMode)
        assertEquals(false, timedOut.voiceOutputAllowed)
        assertEquals(PassiveModeReason.INACTIVITY_TIMEOUT, timedOut.passiveModeReason)
        assertEquals(timeoutAt, timedOut.passiveModeStartedAtMillis)
        assertNull(timedOut.currentPromptId)
    }

    @Test
    fun timeoutBeforeDeadlineDoesNotChangeMode() {
        val autoProtection = autoProtectionSession(1_000L)
        val beforeDeadline = 1_000L + GuardStateMachine.INITIAL_INTERACTION_TIMEOUT_MS - 1L
        
        val notYetTimedOut = autoProtection
            .apply(EmergencyInput.NoResponseTimeout(beforeDeadline))
            .appliedState()
        
        assertEquals(IncidentLifecycle.AUTO_PROTECTION, notYetTimedOut.lifecycle)
        assertEquals(InteractionMode.UNKNOWN, notYetTimedOut.interactionMode)
    }

    @Test
    fun timeoutAtExactDeadlineTransitionsToSilentPassive() {
        val autoProtection = autoProtectionSession(1_000L)
        val exactDeadline = 1_000L + GuardStateMachine.INITIAL_INTERACTION_TIMEOUT_MS
        
        val timedOut = autoProtection
            .apply(EmergencyInput.NoResponseTimeout(exactDeadline))
            .appliedState()
        
        assertEquals(InteractionMode.SILENT_PASSIVE, timedOut.interactionMode)
        assertEquals(PassiveModeReason.INACTIVITY_TIMEOUT, timedOut.passiveModeReason)
    }

    @Test
    fun noResponseDoesNotReduceRiskLevel() {
        val autoProtection = autoProtectionSession(1_000L)
        assertEquals(RiskLevel.HIGH, autoProtection.riskLevel)
        
        val timedOut = autoProtection
            .apply(EmergencyInput.NoResponseTimeout(16_000L))
            .appliedState()
        
        assertEquals(RiskLevel.HIGH, timedOut.riskLevel)
    }

    @Test
    fun noResponseDoesNotCloseIncident() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val timedOut = autoProtection
            .apply(EmergencyInput.NoResponseTimeout(16_000L))
            .appliedState()
        
        assertEquals(IncidentLifecycle.ACTIVE, timedOut.lifecycle)
        assertTrue(timedOut.lifecycle != IncidentLifecycle.CLOSED)
        assertTrue(timedOut.lifecycle != IncidentLifecycle.CLOSURE_PENDING)
    }

    @Test
    fun duplicateInteractionSelectionIsIdempotent() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val first = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L))
            .appliedState()
        
        val second = first
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L))
            .appliedState()
        
        assertEquals(InteractionMode.DISCREET, first.interactionMode)
        assertEquals(InteractionMode.DISCREET, second.interactionMode)
    }

    @Test
    fun staleTimeoutAfterUserSelectionDoesNotOverrideChoice() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val userChoseDiscreet = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 5_000L))
            .appliedState()
        
        val staleTimeout = userChoseDiscreet
            .apply(EmergencyInput.NoResponseTimeout(16_000L))
            .appliedState()
        
        assertEquals(InteractionMode.DISCREET, staleTimeout.interactionMode)
        assertEquals(PassiveModeReason.NONE, staleTimeout.passiveModeReason)
    }

    @Test
    fun userCanSelectSilentModeBeforeTimeout() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val userChoseSilent = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 8_000L))
            .appliedState()
        
        assertEquals(InteractionMode.SILENT_PASSIVE, userChoseSilent.interactionMode)
        assertEquals(PassiveModeReason.USER_SELECTED_SILENCE, userChoseSilent.passiveModeReason)
    }

    @Test
    fun interactionCapabilityChoiceRecordsLastUserInteraction() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val full = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_500L))
            .appliedState()
        
        assertEquals(2_500L, full.lastUserInteractionAtMillis)
    }

    @Test
    fun timeoutDoesNotRecordLastUserInteraction() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val timedOut = autoProtection
            .apply(EmergencyInput.NoResponseTimeout(16_000L))
            .appliedState()
        
        assertNull(timedOut.lastUserInteractionAtMillis)
    }

    @Test
    fun autoProtectionKeepsCommunicationStateActive() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val selected = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 3_000L))
            .appliedState()
        
        assertTrue(selected.communication.guardianAlertStatus != AlertDeliveryStatus.NOT_STARTED)
        assertEquals(autoProtection.communication.guardianAlertStatus, selected.communication.guardianAlertStatus)
    }

    @Test
    fun interactionSelectionPreservesLocationState() {
        val location = EmergencyLocation.observed(
            latitude = 12.9,
            longitude = 77.5,
            accuracyMeters = 20f,
            capturedAtMillis = 1_500L,
            source = LocationEvidenceSource.DEVICE_GPS,
            nowMillis = 1_500L
        )
        val autoProtection = autoProtectionSession(1_000L)
            .apply(EmergencyInput.LocationUpdated(location, 1_500L))
            .appliedState()
        
        val selected = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.FULL, 4_000L))
            .appliedState()
        
        assertEquals(location.latitude, selected.location.latitude)
        assertEquals(location.longitude, selected.location.longitude)
    }

    @Test
    fun discreetAndSilentModeDisableVoiceOutput() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val discreet = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L))
            .appliedState()
        
        val silent = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 3_000L))
            .appliedState()
        
        assertEquals(false, discreet.voiceOutputAllowed)
        assertEquals(false, silent.voiceOutputAllowed)
    }

    @Test
    fun fullModeEnablesVoiceOutput() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val full = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L))
            .appliedState()
        
        assertEquals(true, full.voiceOutputAllowed)
    }

    @Test
    fun silentPassiveModeStopsShowingPrompts() {
        val autoProtection = autoProtectionSession(1_000L)
        assertNotNull(autoProtection.currentPromptId)
        
        val silent = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.SILENT_PASSIVE, 2_000L))
            .appliedState()
        
        assertNull(silent.currentPromptId)
    }

    @Test
    fun fullAndDiscreetModeContinueToImmediateNeedPrompt() {
        val autoProtection = autoProtectionSession(1_000L)
        
        val full = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L))
            .appliedState()
        
        val discreet = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 3_000L))
            .appliedState()
        
        assertEquals("immediate_need", full.currentPromptId)
        assertEquals("immediate_need", discreet.currentPromptId)
    }

    @Test
    fun sessionIdIsPreservedThroughInteractionSelection() {
        val autoProtection = autoProtectionSession(1_000L)
        val sessionId = autoProtection.sessionId
        
        val selected = autoProtection
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L))
            .appliedState()
        
        assertEquals(sessionId, selected.sessionId)
    }

    @Test
    fun interactionCapabilityAssessmentIsDeterministic() {
        val autoProtection1 = autoProtectionSession(1_000L)
        val autoProtection2 = autoProtectionSession(1_000L)
        
        val event = EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 3_000L)
        
        val result1 = autoProtection1.apply(event).appliedState()
        val result2 = autoProtection2.apply(event).appliedState()
        
        assertEquals(result1.interactionMode, result2.interactionMode)
        assertEquals(result1.voiceOutputAllowed, result2.voiceOutputAllowed)
        assertEquals(result1.lifecycle, result2.lifecycle)
    }

    // Helper functions
    private fun autoProtectionSession(timestamp: Long): EmergencySessionState {
        return EmergencySessionState()
            .apply(EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, timestamp))
            .appliedState()
            .apply(EmergencyInput.AutoProtectionStarted(timestamp))
            .appliedState()
    }

    private fun EmergencySessionState.apply(input: EmergencyInput): TransitionResult =
        GuardStateMachine.reduceWithResult(this, input)

    private fun TransitionResult.appliedState(): EmergencySessionState =
        when (this) {
            is TransitionResult.Applied -> state
            is TransitionResult.Rejected -> error("Expected applied transition, got $reason")
        }
}
