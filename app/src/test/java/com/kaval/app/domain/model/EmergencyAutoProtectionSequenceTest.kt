package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyAutoProtectionSequenceTest {
    @Test
    fun sosTriggerPersistsTriggeredBeforeAutoProtection() {
        val triggered = GuardStateMachine.reduce(
            EmergencySessionState(sessionId = "incident-42"),
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
        )
        val autoProtected = GuardStateMachine.reduce(
            triggered,
            EmergencyInput.AutoProtectionStarted(1_001L)
        )

        assertEquals(IncidentLifecycle.TRIGGERED, triggered.lifecycle)
        assertEquals(IncidentLifecycle.AUTO_PROTECTION, autoProtected.lifecycle)
        assertEquals(triggered.sessionId, autoProtected.sessionId)
        assertEquals(TriggerMethod.EMERGENCY_SOS, autoProtected.triggerMethod)
    }

    @Test
    fun alertInitiationOccursBeforeInteractionQuestionAnswer() {
        val triggered = GuardStateMachine.reduce(
            EmergencySessionState(),
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
        )
        val autoProtected = GuardStateMachine.reduce(
            triggered,
            EmergencyInput.AutoProtectionStarted(1_001L)
        )

        assertEquals(InteractionMode.UNKNOWN, autoProtected.interactionMode)
        assertEquals(AlertDeliveryStatus.QUEUED, autoProtected.communication.guardianAlertStatus)
        assertEquals("active_status", autoProtected.currentPromptId)
    }

    @Test
    fun lastKnownLocationCanBeUsedImmediatelyAndFreshLocationMayArriveLater() {
        val autoProtected = autoProtected()
        val withLastKnown = GuardStateMachine.reduce(
            autoProtected,
            EmergencyInput.LocationUpdated(
                EmergencyLocation.observed(
                    latitude = 12.9,
                    longitude = 77.5,
                    accuracyMeters = 30f,
                    capturedAtMillis = 900L,
                    source = LocationEvidenceSource.CACHED_LAST_KNOWN,
                    isLastKnown = true,
                    nowMillis = 1_000L
                ),
                1_000L
            )
        )
        val withFresh = GuardStateMachine.reduce(
            withLastKnown,
            EmergencyInput.LocationUpdated(
                EmergencyLocation.observed(
                    latitude = 12.91,
                    longitude = 77.51,
                    accuracyMeters = 12f,
                    capturedAtMillis = 2_000L,
                    source = LocationEvidenceSource.DEVICE_FUSED,
                    nowMillis = 2_000L
                ),
                2_000L
            )
        )

        assertEquals(EmergencyLocationStatus.LAST_KNOWN, withLastKnown.location.status)
        assertEquals(EmergencyLocationStatus.CURRENT, withFresh.location.status)
        assertEquals(12.91, withFresh.location.latitude ?: 0.0, 0.0)
    }

    @Test
    fun oneFailedParallelStatusDoesNotCloseOrCancelOtherEmergencyAxes() {
        val active = autoProtected()
        val smsFailed = GuardStateMachine.reduce(
            active,
            EmergencyInput.GuardianDeliveryChanged(
                guardianId = "guardian-1",
                status = AlertDeliveryStatus.FAILED,
                timestamp = 2_000L,
                failureReason = DeliveryFailureReason.TEMPORARY_FAILURE
            )
        )
        val locationArrived = GuardStateMachine.reduce(
            smsFailed,
            EmergencyInput.LocationUpdated(
                EmergencyLocation.observed(
                    latitude = 12.9,
                    longitude = 77.5,
                    accuracyMeters = 15f,
                    capturedAtMillis = 3_000L,
                    source = LocationEvidenceSource.DEVICE_FUSED,
                    nowMillis = 3_000L
                ),
                3_000L
            )
        )

        assertEquals(AlertDeliveryStatus.FAILED, smsFailed.communication.guardianAlertStatus)
        assertEquals(EmergencyLocationStatus.CURRENT, locationArrived.location.status)
        assertNotEquals(IncidentLifecycle.CLOSED, locationArrived.lifecycle)
    }

    @Test
    fun networkFailurePreservesActiveLocalSession() {
        val offline = GuardStateMachine.reduce(
            autoProtected(),
            EmergencyInput.ConnectivityChanged(ConnectivityStatus.OFFLINE, 2_000L)
        )

        assertEquals(IncidentLifecycle.AUTO_PROTECTION, offline.lifecycle)
        assertEquals(ConnectivityStatus.OFFLINE, offline.connectivityStatus)
        assertEquals(AlertDeliveryStatus.QUEUED, offline.communication.guardianAlertStatus)
    }

    @Test
    fun duplicateTriggerFollowsExistingApprovedRejectionPolicy() {
        val active = autoProtected()
        val duplicate = GuardStateMachine.reduceWithResult(
            active,
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 2_000L)
        )

        assertTrue(duplicate is TransitionResult.Rejected)
        assertEquals(active, (duplicate as TransitionResult.Rejected).state)
        assertEquals(TransitionRejectionReason.DUPLICATE_SESSION_TRIGGER, duplicate.reason)
    }

    @Test
    fun externalStatusesRemainHonestWithoutAcknowledgementOrFakeGps() {
        val active = autoProtected()
        val sent = GuardStateMachine.reduce(
            active,
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L)
        )
        val unavailableLocation = GuardStateMachine.reduce(
            sent,
            EmergencyInput.LocationUpdated(EmergencyLocation.unavailable(), 3_000L)
        )

        assertEquals(AlertDeliveryStatus.SENT, unavailableLocation.communication.guardianAlertStatus)
        assertEquals(GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED, unavailableLocation.delivery("guardian-1").acknowledgementStatus)
        assertEquals(EmergencyLocationStatus.UNAVAILABLE, unavailableLocation.location.status)
        assertEquals(UserSafetyState.UNKNOWN, unavailableLocation.communication.userSafetyState)
    }

    private fun autoProtected(): EmergencySessionState {
        val triggered = GuardStateMachine.reduce(
            EmergencySessionState(sessionId = "incident-42"),
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
        )
        return GuardStateMachine.reduce(
            triggered,
            EmergencyInput.AutoProtectionStarted(1_001L)
        )
    }

    private fun EmergencySessionState.delivery(guardianId: String): GuardianDelivery =
        communication.guardianDeliveries.getValue("$guardianId:${DeliveryChannel.SMS.name}")
}
