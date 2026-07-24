package com.kaval.app.data.local.entities

import com.kaval.app.domain.model.AlertDeliveryStatus
import com.kaval.app.domain.model.ConnectivityStatus
import com.kaval.app.domain.model.DeliveryChannel
import com.kaval.app.domain.model.EmergencyInput
import com.kaval.app.domain.model.EmergencyLocation
import com.kaval.app.domain.model.EmergencyLocationStatus
import com.kaval.app.domain.model.EmergencySessionState
import com.kaval.app.domain.model.EvidenceCondition
import com.kaval.app.domain.model.EvidencePolicy
import com.kaval.app.domain.model.GuardStateMachine
import com.kaval.app.domain.model.GuardianAcknowledgementStatus
import com.kaval.app.domain.model.GuardianAggregateState
import com.kaval.app.domain.model.GuardianDelivery
import com.kaval.app.domain.model.HazardType
import com.kaval.app.domain.model.ImmediateNeed
import com.kaval.app.domain.model.IncidentLifecycle
import com.kaval.app.domain.model.InteractionMode
import com.kaval.app.domain.model.LocationEvidenceSource
import com.kaval.app.domain.model.PassiveModeReason
import com.kaval.app.domain.model.SafetyAnswer
import com.kaval.app.domain.model.TransitionResult
import com.kaval.app.domain.model.TriggerMethod
import com.kaval.app.domain.model.UserSafetyState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencySessionPersistenceTest {
    @Test
    fun saveAndRestoreActiveSessionPreservesCoreTruth() {
        val session = richSession()
        val restored = session.toActiveEntity(incidentId = 42L).recover(20_000L)

        assertEquals(42L, restored.incidentId)
        assertEquals(session.sessionId, restored.state.sessionId)
        assertEquals(session.createdAtMillis, restored.state.createdAtMillis)
        assertEquals(session.lifecycle, restored.state.lifecycle)
        assertEquals(session.interactionMode, restored.state.interactionMode)
        assertEquals(session.passiveModeReason, restored.state.passiveModeReason)
        assertEquals(session.interactionPromptPresentedAtMillis, restored.state.interactionPromptPresentedAtMillis)
        assertEquals(session.passiveModeStartedAtMillis, restored.state.passiveModeStartedAtMillis)
        assertEquals(session.lastUserInteractionAtMillis, restored.state.lastUserInteractionAtMillis)
        assertEquals(session.riskLevel, restored.state.riskLevel)
        assertEquals(session.guidanceMode, restored.state.guidanceMode)
        assertEquals(session.immediateNeed, restored.state.immediateNeed)
        assertEquals(session.activeHazards, restored.state.activeHazards)
    }

    @Test
    fun restoreAfterRecreationBoundaryIsIdempotent() {
        val entity = richSession().toActiveEntity(incidentId = 42L)
        val first = entity.recover(20_000L)
        val second = entity.recover(20_000L)

        assertEquals(first.incidentId, second.incidentId)
        assertEquals(first.state, second.state)
        assertEquals(first.escalation, second.escalation)
    }

    @Test
    fun freshLocationAtSaveBecomesStaleAfterThreshold() {
        val entity = sessionWithLocation(capturedAt = 1_000L).toActiveEntity(incidentId = 42L)
        val restored = entity.recover(1_000L + EvidencePolicy.Default.locationFreshnessThresholdMillis + 1L)

        assertEquals(EvidenceCondition.STALE, restored.state.location.condition)
        assertEquals(EmergencyLocationStatus.STALE, restored.state.location.status)
    }

    @Test
    fun exactlyAtLocationThresholdRemainsFreshByStageTwoSemantics() {
        val entity = sessionWithLocation(capturedAt = 1_000L).toActiveEntity(incidentId = 42L)
        val restored = entity.recover(1_000L + EvidencePolicy.Default.locationFreshnessThresholdMillis)

        assertEquals(EvidenceCondition.RELIABLE, restored.state.location.condition)
        assertEquals(EmergencyLocationStatus.CURRENT, restored.state.location.status)
    }

    @Test
    fun unavailableLocationRemainsUnavailableAndNoFakeCoordinatesAreIntroduced() {
        val session = triggered().copy(
            location = EmergencyLocation.unavailable(LocationEvidenceSource.UNKNOWN)
        )
        val restored = session.toActiveEntity(incidentId = 42L).recover(20_000L)

        assertEquals(EvidenceCondition.UNAVAILABLE, restored.state.location.condition)
        assertNull(restored.state.location.latitude)
        assertNull(restored.state.location.longitude)
    }

    @Test
    fun guardianDeliveryTruthIsNotUpgradedDuringRestore() {
        val session = triggered()
            .apply(EmergencyInput.GuardianDeliveryChanged("queued", AlertDeliveryStatus.QUEUED, 2_000L))
            .apply(EmergencyInput.GuardianDeliveryChanged("sending", AlertDeliveryStatus.SENDING, 3_000L))
            .apply(EmergencyInput.GuardianDeliveryChanged("sent", AlertDeliveryStatus.SENT, 4_000L))
        val restored = session.toActiveEntity(incidentId = 42L).recover(20_000L).state

        assertEquals(AlertDeliveryStatus.QUEUED, restored.delivery("queued").status)
        assertEquals(AlertDeliveryStatus.SENDING, restored.delivery("sending").status)
        assertEquals(AlertDeliveryStatus.SENT, restored.delivery("sent").status)
    }

    @Test
    fun acknowledgedGuardianPreservesTimestampAndDoesNotMarkUserSafe() {
        val session = triggered()
            .apply(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L))
            .apply(EmergencyInput.GuardianAcknowledged("guardian-1", 5_000L))
        val restored = session.toActiveEntity(incidentId = 42L).recover(20_000L).state

        assertEquals(GuardianAcknowledgementStatus.ACKNOWLEDGED, restored.delivery("guardian-1").acknowledgementStatus)
        assertEquals(5_000L, restored.delivery("guardian-1").acknowledgedAtMillis)
        assertEquals(UserSafetyState.UNKNOWN, restored.communication.userSafetyState)
    }

    @Test
    fun mixedGuardianRecordsAggregateTruthfullyAfterRestore() {
        val session = triggered()
            .apply(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.SENT, 2_000L))
            .apply(EmergencyInput.GuardianDeliveryChanged("guardian-2", AlertDeliveryStatus.FAILED, 3_000L))
        val restored = session.toActiveEntity(incidentId = 42L).recover(20_000L).state

        assertEquals(GuardianAggregateState.PARTIAL, restored.communication.guardianAggregateState)
    }

    @Test
    fun escalationDeadlineRestoresFutureAndOverdueStatesWithoutExecution() {
        val future = triggered().toActiveEntity(incidentId = 42L, escalationDeadlineAtMillis = 10_000L).recover(7_000L)
        val overdue = triggered().toActiveEntity(incidentId = 42L, escalationDeadlineAtMillis = 10_000L).recover(10_001L)

        assertEquals(3_000L, future.escalation.remainingMillis)
        assertFalse(future.escalation.overdue)
        assertEquals(0L, overdue.escalation.remainingMillis)
        assertTrue(overdue.escalation.overdue)
    }

    @Test
    fun unknownEnumValueIsHandledSafely() {
        val result = triggered().toActiveEntity(incidentId = 42L)
            .copy(lifecycle = "MYSTERY")
            .recoverEmergencySession(nowMillis = 20_000L)

        assertTrue(result is EmergencySessionRecoveryResult.CorruptStoredSession)
    }

    @Test
    fun missingRequiredDataIsHandledSafely() {
        val result = triggered().toActiveEntity(incidentId = 42L)
            .copy(sessionId = "")
            .recoverEmergencySession(nowMillis = 20_000L)

        assertTrue(result is EmergencySessionRecoveryResult.CorruptStoredSession)
    }

    @Test
    fun unsupportedSnapshotVersionIsHandledSafely() {
        val result = triggered().toActiveEntity(incidentId = 42L)
            .copy(snapshotVersion = 99)
            .recoverEmergencySession(nowMillis = 20_000L)

        assertTrue(result is EmergencySessionRecoveryResult.UnsupportedStoredVersion)
    }

    @Test
    fun closedSessionIsNotResumed() {
        val closed = triggered()
            .apply(EmergencyInput.ClosureRequested(2_000L))
            .apply(EmergencyInput.SecureClosureConfirmed(3_000L))
        val result = closed.toActiveEntity(incidentId = 42L).recoverEmergencySession(nowMillis = 20_000L)

        assertEquals(EmergencySessionRecoveryResult.NoActiveSession, result)
    }

    @Test
    fun recoveryDoesNotReplayExternalCommunicationOrInsertDuplicateIncident() {
        val entity = triggered()
            .apply(EmergencyInput.GuardianDeliveryChanged("guardian-1", AlertDeliveryStatus.QUEUED, 2_000L))
            .toActiveEntity(incidentId = 42L)
        val restored = entity.recover(20_000L)

        assertEquals(42L, restored.incidentId)
        assertEquals(AlertDeliveryStatus.QUEUED, restored.state.delivery("guardian-1").status)
        assertEquals(1, restored.state.communication.guardianDeliveries.size)
    }

    @Test
    fun recoveredStateStillPassesStageFourReducerValidation() {
        val restored = richSession().toActiveEntity(incidentId = 42L).recover(20_000L).state
        val result = GuardStateMachine.reduceWithResult(
            restored,
            EmergencyInput.LocationUpdated(restored.location, 21_000L)
        )

        assertTrue(result is TransitionResult.Applied)
    }

    private fun richSession(): EmergencySessionState {
        val withInteraction = triggered()
            .apply(EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L))
            .apply(EmergencyInput.ImmediateNeedSelected(ImmediateNeed.MOVE_AWAY, 3_000L))
            .apply(EmergencyInput.HazardReported(HazardType.MOVING_TRAFFIC, SafetyAnswer.NOT_SURE, 4_000L))
            .apply(EmergencyInput.ConnectivityChanged(ConnectivityStatus.OFFLINE, 5_000L))
        return withInteraction.copy(
            passiveModeReason = PassiveModeReason.NONE,
            location = EmergencyLocation(
                latitude = null,
                longitude = null,
                accuracyMeters = 18f,
                capturedAtMillis = 6_000L,
                source = "device",
                status = EmergencyLocationStatus.CURRENT,
                evidenceSource = LocationEvidenceSource.DEVICE_GPS,
                condition = EvidenceCondition.RELIABLE
            )
        )
    }

    private fun sessionWithLocation(capturedAt: Long): EmergencySessionState = triggered().copy(
        location = EmergencyLocation(
            latitude = null,
            longitude = null,
            accuracyMeters = 15f,
            capturedAtMillis = capturedAt,
            source = "device",
            status = EmergencyLocationStatus.CURRENT,
            evidenceSource = LocationEvidenceSource.DEVICE_GPS,
            condition = EvidenceCondition.RELIABLE
        )
    )

    private fun triggered(): EmergencySessionState =
        GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                EmergencySessionState(sessionId = "session-1"),
                EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
            ),
            EmergencyInput.AutoProtectionStarted(1_001L)
        )

    private fun EmergencySessionState.apply(input: EmergencyInput): EmergencySessionState =
        GuardStateMachine.reduce(this, input)

    private fun ActiveEmergencySessionEntity.recover(nowMillis: Long): EmergencySessionRecoveryResult.Recovered =
        recoverEmergencySession(nowMillis) as EmergencySessionRecoveryResult.Recovered

    private fun EmergencySessionState.delivery(guardianId: String): GuardianDelivery =
        communication.guardianDeliveries["$guardianId:${DeliveryChannel.SMS.name}"]
            ?: error("Missing delivery for $guardianId")
}
