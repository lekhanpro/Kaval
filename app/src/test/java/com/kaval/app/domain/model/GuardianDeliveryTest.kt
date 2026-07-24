package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardianDeliveryTest {
    @Test
    fun multipleGuardiansAreTrackedIndependently() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.FAILED, 3_000L))

        assertEquals(AlertDeliveryStatus.SENT, state.delivery("guardian-1").status)
        assertEquals(AlertDeliveryStatus.FAILED, state.delivery("guardian-2").status)
        assertEquals(GuardianAggregateState.PARTIAL, state.communication.guardianAggregateState)
    }

    @Test
    fun allGuardianMessagesQueuedArePending() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.QUEUED, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.QUEUED, 3_000L))

        assertEquals(GuardianAggregateState.PENDING, state.communication.guardianAggregateState)
        assertEquals(AlertDeliveryStatus.QUEUED, state.communication.guardianAlertStatus)
    }

    @Test
    fun oneGuardianSentAndOneFailedIsPartial() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.FAILED, 3_000L))

        assertEquals(GuardianAggregateState.PARTIAL, state.communication.guardianAggregateState)
        assertNotEquals(AlertDeliveryStatus.FAILED, state.communication.guardianAlertStatus)
    }

    @Test
    fun oneGuardianAcknowledgedDoesNotChangeOtherGuardianOrCloseEmergency() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.FAILED, 3_000L))
            .applyInput(EmergencyInput.GuardianAcknowledged("guardian-1", 4_000L))

        assertEquals(
            GuardianAcknowledgementStatus.ACKNOWLEDGED,
            state.delivery("guardian-1").acknowledgementStatus
        )
        assertEquals(
            GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED,
            state.delivery("guardian-2").acknowledgementStatus
        )
        assertEquals(GuardianAggregateState.ACKNOWLEDGED, state.communication.guardianAggregateState)
        assertEquals(UserSafetyState.UNKNOWN, state.communication.userSafetyState)
        assertNotEquals(IncidentLifecycle.CLOSED, state.lifecycle)
    }

    @Test
    fun allGuardiansFailedOnlyWhenEveryRecordFailed() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.FAILED, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.FAILED, 3_000L))

        assertEquals(GuardianAggregateState.ALL_FAILED, state.communication.guardianAggregateState)
        assertEquals(AlertDeliveryStatus.FAILED, state.communication.guardianAlertStatus)
    }

    @Test
    fun failedDeliveryMovingToRetryingPreventsAllFailedAggregate() {
        val failed = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.FAILED, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.FAILED, 3_000L))
        val retrying = failed.applyInput(
            EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.RETRYING, 4_000L)
        )

        assertEquals(GuardianAggregateState.PARTIAL, retrying.communication.guardianAggregateState)
        assertEquals(1, retrying.delivery("guardian-2").retryCount)
    }

    @Test
    fun successfulRecoveryAfterTemporaryFailureIsPartialUntilEveryGuardianRecovers() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.FAILED, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.RETRYING, 3_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.SENT, 4_000L))

        assertEquals(AlertDeliveryStatus.SENT, state.delivery("guardian-2").status)
        assertEquals(GuardianAggregateState.PARTIAL, state.communication.guardianAggregateState)
    }

    @Test
    fun duplicateAcknowledgementIsIdempotent() {
        val once = triggered().applyInput(EmergencyInput.GuardianAcknowledged("guardian-1", 2_000L))
        val twice = once.applyInput(EmergencyInput.GuardianAcknowledged("guardian-1", 2_000L))

        assertEquals(1, twice.communication.guardianDeliveries.size)
        assertEquals(2_000L, twice.delivery("guardian-1").acknowledgedAtMillis)
    }

    @Test
    fun olderAcknowledgementDoesNotOverwriteNewerAcknowledgement() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianAcknowledged("guardian-1", 5_000L, response = "Seen"))
            .applyInput(EmergencyInput.GuardianAcknowledged("guardian-1", 3_000L, response = "Old"))

        assertEquals(5_000L, state.delivery("guardian-1").acknowledgedAtMillis)
        assertEquals("Seen", state.delivery("guardian-1").guardianResponse)
    }

    @Test
    fun acknowledgementForWrongIncidentIsIgnored() {
        val state = triggered()
            .applyInput(
                EmergencyInput.GuardianDeliveryChanged(
                    guardianId = "guardian-1",
                    status = AlertDeliveryStatus.SENT,
                    timestamp = 2_000L,
                    incidentId = 10L
                )
            )
            .applyInput(
                EmergencyInput.GuardianAcknowledged(
                    guardianId = "guardian-1",
                    timestamp = 3_000L,
                    incidentId = 11L
                )
            )

        assertEquals(GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED, state.delivery("guardian-1").acknowledgementStatus)
        assertNull(state.delivery("guardian-1").acknowledgedAtMillis)
    }

    @Test
    fun unsupportedChannelCannotProduceTruthfulDelivered() {
        val state = triggered().applyInput(
            EmergencyInput.GuardianDeliveryChanged(
                guardianId = "guardian-1",
                status = AlertDeliveryStatus.DELIVERED,
                timestamp = 2_000L,
                channel = DeliveryChannel.PHONE_CALL_REQUEST
            )
        )

        assertEquals(AlertDeliveryStatus.SENT, state.delivery("guardian-1", DeliveryChannel.PHONE_CALL_REQUEST).status)
        assertEquals(
            DeliveryFailureReason.UNSUPPORTED_DELIVERY_RECEIPT,
            state.delivery("guardian-1", DeliveryChannel.PHONE_CALL_REQUEST).failureReason
        )
    }

    @Test
    fun sentDoesNotBecomeAcknowledged() {
        val state = triggered().applyInput(
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L)
        )

        assertEquals(AlertDeliveryStatus.SENT, state.delivery("guardian-1").status)
        assertEquals(GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED, state.delivery("guardian-1").acknowledgementStatus)
    }

    @Test
    fun deliveredDoesNotBecomeAcknowledged() {
        val state = triggered().applyInput(
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.DELIVERED, 2_000L)
        )

        assertEquals(AlertDeliveryStatus.DELIVERED, state.delivery("guardian-1").status)
        assertEquals(GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED, state.delivery("guardian-1").acknowledgementStatus)
    }

    @Test
    fun oneGuardianFailureDoesNotMarkAllGuardiansUnreachable() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.FAILED, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.SENDING, 3_000L))

        assertEquals(GuardianAggregateState.PARTIAL, state.communication.guardianAggregateState)
    }

    @Test
    fun openingDialerDoesNotEqualConfirmedEmergencyServiceContact() {
        val state = triggered().applyInput(EmergencyInput.EmergencyCallUiOpened(2_000L))

        assertEquals(EmergencyServiceContactStatus.CALL_UI_OPENED, state.communication.emergencyServiceContactStatus)
        assertNotEquals(
            EmergencyServiceContactStatus.CONTACT_CONFIRMED_BY_INTEGRATION,
            state.communication.emergencyServiceContactStatus
        )
    }

    @Test
    fun duplicateDeliveryEventsDoNotCreateDuplicateRecords() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L))

        assertEquals(1, state.communication.guardianDeliveries.size)
    }

    @Test
    fun olderDeliveryEventDoesNotOverwriteNewerState() {
        val state = triggered()
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 5_000L))
            .applyInput(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.FAILED, 3_000L))

        assertEquals(AlertDeliveryStatus.SENT, state.delivery("guardian-1").status)
        assertEquals(5_000L, state.delivery("guardian-1").updatedAtMillis)
    }

    @Test
    fun communicationStateAndDeliveryStateRemainIndependent() {
        val delivered = triggered().applyInput(
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L)
        )
        val offline = delivered.applyInput(EmergencyInput.ConnectivityChanged(ConnectivityStatus.OFFLINE, 3_000L))

        assertEquals(ConnectivityStatus.OFFLINE, offline.connectivityStatus)
        assertEquals(AlertDeliveryStatus.SENT, offline.delivery("guardian-1").status)
    }

    @Test
    fun deliveryUpdatesDoNotChangeInteractionState() {
        val discreet = triggered().applyInput(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L))
        val delivered = discreet.applyInput(
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 3_000L)
        )

        assertEquals(InteractionMode.DISCREET, delivered.interactionMode)
        assertEquals(discreet.passiveModeReason, delivered.passiveModeReason)
    }

    @Test
    fun deliveryUpdatesDoNotChangeLocationEvidence() {
        val location = EmergencyLocation.observed(
            latitude = 12.9,
            longitude = 77.5,
            accuracyMeters = 10f,
            capturedAtMillis = 1_000L,
            source = LocationEvidenceSource.DEVICE_GPS,
            nowMillis = 1_000L
        )
        val located = triggered().applyInput(EmergencyInput.LocationUpdated(location, 2_000L))
        val delivered = located.applyInput(
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 3_000L)
        )

        assertEquals(location, delivered.location)
    }

    @Test
    fun deliveryEventForAcknowledgementStatusDoesNotConflateTransportAndAck() {
        val state = triggered().applyInput(
            EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.ACKNOWLEDGED, 2_000L)
        )

        assertEquals(AlertDeliveryStatus.SENT, state.delivery("guardian-1").status)
        assertEquals(GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED, state.delivery("guardian-1").acknowledgementStatus)
    }

    @Test
    fun acknowledgedDeliveryKeepsUserSafetyUnknown() {
        val state = triggered().applyInput(EmergencyInput.GuardianAcknowledged("guardian-1", 2_000L))

        assertEquals(GuardianAggregateState.ACKNOWLEDGED, state.communication.guardianAggregateState)
        assertEquals(UserSafetyState.UNKNOWN, state.communication.userSafetyState)
    }

    private fun triggered(): EmergencySessionState =
        GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                EmergencySessionState(sessionId = "incident-1", createdAtMillis = 1_000L),
                EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
            ),
            EmergencyInput.AutoProtectionStarted(1_001L)
        )

    private fun EmergencySessionState.applyInput(input: EmergencyInput): EmergencySessionState =
        GuardStateMachine.reduce(this, input)

    private fun EmergencySessionState.delivery(
        guardianId: String,
        channel: DeliveryChannel = DeliveryChannel.SMS
    ): GuardianDelivery = communication.guardianDeliveries["$guardianId:${channel.name}"]
        ?: error("Missing delivery for $guardianId on $channel")
}
