package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationEvidenceTest {
    private val policy = EvidencePolicy.Default
    private val now = 200_000L

    @Test
    fun accurateFreshCurrentLocationFixIsReliable() {
        val location = EmergencyLocation.observed(
            latitude = 12.9716,
            longitude = 77.5946,
            accuracyMeters = 12f,
            capturedAtMillis = now - 10_000L,
            source = LocationEvidenceSource.DEVICE_FUSED,
            nowMillis = now,
            policy = policy
        )

        assertEquals(EmergencyLocationStatus.CURRENT, location.status)
        assertEquals(EvidenceCondition.RELIABLE, location.condition)
        assertEquals(10_000L, location.freshnessMillis)
    }

    @Test
    fun lowAccuracyFreshLocationRemainsFreshButLowConfidence() {
        val location = EmergencyLocation.observed(
            latitude = 12.9716,
            longitude = 77.5946,
            accuracyMeters = policy.acceptableAccuracyMeters + 1f,
            capturedAtMillis = now - 10_000L,
            source = LocationEvidenceSource.DEVICE_GPS,
            nowMillis = now,
            policy = policy
        )

        assertEquals(EmergencyLocationStatus.LOW_ACCURACY, location.status)
        assertEquals(EvidenceCondition.LOW_CONFIDENCE, location.condition)
        assertFalse(location.isStale(now, policy))
    }

    @Test
    fun accurateStaleLocationRemainsDistinguishableFromLowAccuracy() {
        val location = EmergencyLocation.observed(
            latitude = 12.9716,
            longitude = 77.5946,
            accuracyMeters = 10f,
            capturedAtMillis = now - policy.locationFreshnessThresholdMillis - 1L,
            source = LocationEvidenceSource.DEVICE_GPS,
            nowMillis = now,
            policy = policy
        )

        assertEquals(EmergencyLocationStatus.STALE, location.status)
        assertEquals(EvidenceCondition.STALE, location.condition)
        assertNotEquals(EmergencyLocationStatus.LOW_ACCURACY, location.status)
    }

    @Test
    fun lastKnownFixIsRetainedAsLastKnownWhenOtherwiseReliable() {
        val location = EmergencyLocation.observed(
            latitude = 12.9716,
            longitude = 77.5946,
            accuracyMeters = 10f,
            capturedAtMillis = now - 10_000L,
            source = LocationEvidenceSource.CACHED_LAST_KNOWN,
            isLastKnown = true,
            nowMillis = now,
            policy = policy
        )

        assertEquals(EmergencyLocationStatus.LAST_KNOWN, location.status)
        assertTrue(location.isLastKnown)
        assertEquals(EvidenceCondition.RELIABLE, location.condition)
    }

    @Test
    fun unavailableLocationHasNoCoordinates() {
        val location = EmergencyLocation.unavailable()

        assertFalse(location.hasCoordinates)
        assertEquals(EmergencyLocationStatus.UNAVAILABLE, location.status)
        assertEquals(EvidenceCondition.UNAVAILABLE, location.condition)
    }

    @Test
    fun invalidLatitudeOrLongitudeIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            EmergencyLocation.observed(
                latitude = 91.0,
                longitude = 77.5946,
                accuracyMeters = 10f,
                capturedAtMillis = now,
                source = LocationEvidenceSource.DEVICE_GPS,
                nowMillis = now
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            EmergencyLocation.observed(
                latitude = 12.9716,
                longitude = 181.0,
                accuracyMeters = 10f,
                capturedAtMillis = now,
                source = LocationEvidenceSource.DEVICE_GPS,
                nowMillis = now
            )
        }
    }

    @Test
    fun freshHighConfidenceInferredMovementIsReliable() {
        val fact = InferredFact.observed(
            value = true,
            observedAtMillis = now - 10_000L,
            source = LocationEvidenceSource.DEVICE_FUSED,
            confidence = EvidenceConfidence.HIGH
        )

        assertEquals(EvidenceCondition.RELIABLE, fact.conditionAt(now, policy))
    }

    @Test
    fun lowConfidenceInferredMovementIsLowConfidence() {
        val fact = InferredFact.observed(
            value = true,
            observedAtMillis = now - 10_000L,
            source = LocationEvidenceSource.DEVICE_FUSED,
            confidence = EvidenceConfidence.LOW
        )

        assertEquals(EvidenceCondition.LOW_CONFIDENCE, fact.conditionAt(now, policy))
    }

    @Test
    fun staleInferredMovementIsStaleEvenWhenHighConfidence() {
        val fact = InferredFact.observed(
            value = true,
            observedAtMillis = now - policy.factFreshnessThresholdMillis - 1L,
            source = LocationEvidenceSource.DEVICE_FUSED,
            confidence = EvidenceConfidence.HIGH
        )

        assertEquals(EvidenceCondition.STALE, fact.conditionAt(now, policy))
    }

    @Test
    fun contradictorySensorEvidenceStaysContradictory() {
        val fact = InferredFact.contradictory<Boolean>(
            observedAtMillis = now - 1_000L,
            source = LocationEvidenceSource.DEVICE_FUSED
        )
        val location = EmergencyLocation.contradictory(
            capturedAtMillis = now - 1_000L,
            nowMillis = now,
            source = LocationEvidenceSource.DEVICE_FUSED
        )

        assertEquals(EvidenceCondition.CONTRADICTORY, fact.conditionAt(now, policy))
        assertEquals(EmergencyLocationStatus.CONTRADICTORY, location.status)
    }

    @Test
    fun locationFreshnessBoundaryUsesGreaterThanThreshold() {
        val before = deriveCondition(
            capturedAtMillis = now - policy.locationFreshnessThresholdMillis + 1L,
            accuracyMeters = 10f,
            isContradictory = false,
            nowMillis = now,
            policy = policy
        )
        val at = deriveCondition(
            capturedAtMillis = now - policy.locationFreshnessThresholdMillis,
            accuracyMeters = 10f,
            isContradictory = false,
            nowMillis = now,
            policy = policy
        )
        val after = deriveCondition(
            capturedAtMillis = now - policy.locationFreshnessThresholdMillis - 1L,
            accuracyMeters = 10f,
            isContradictory = false,
            nowMillis = now,
            policy = policy
        )

        assertEquals(EvidenceCondition.RELIABLE, before)
        assertEquals(EvidenceCondition.RELIABLE, at)
        assertEquals(EvidenceCondition.STALE, after)
    }

    @Test
    fun questionIsNotPermittedWhenEvidenceIsReliable() {
        assertFalse(
            mayAskAboutInferredFact(
                EvidenceCondition.RELIABLE,
                setOf(BehaviourImpact.NEXT_EMERGENCY_ACTION)
            )
        )
    }

    @Test
    fun questionIsNotPermittedWhenUnreliableEvidenceCannotAffectBehaviour() {
        assertFalse(mayAskAboutInferredFact(EvidenceCondition.STALE, emptySet()))
    }

    @Test
    fun questionIsPermittedWhenStaleEvidenceCanAffectBehaviour() {
        assertTrue(
            mayAskAboutInferredFact(
                EvidenceCondition.STALE,
                setOf(BehaviourImpact.GUARDIAN_PAYLOAD)
            )
        )
    }

    @Test
    fun questionIsPermittedWhenLowConfidenceEvidenceCanAffectBehaviour() {
        assertTrue(
            mayAskAboutInferredFact(
                EvidenceCondition.LOW_CONFIDENCE,
                setOf(BehaviourImpact.ESCALATION_DECISION)
            )
        )
    }

    @Test
    fun freshnessAndConfidenceRemainIndependent() {
        val staleHighConfidence = InferredFact.observed(
            value = true,
            observedAtMillis = now - policy.factFreshnessThresholdMillis - 1L,
            source = LocationEvidenceSource.DEVICE_FUSED,
            confidence = EvidenceConfidence.HIGH
        )
        val freshLowConfidence = InferredFact.observed(
            value = true,
            observedAtMillis = now - 1_000L,
            source = LocationEvidenceSource.DEVICE_FUSED,
            confidence = EvidenceConfidence.LOW
        )

        assertEquals(EvidenceConfidence.HIGH, staleHighConfidence.confidence)
        assertEquals(EvidenceCondition.STALE, staleHighConfidence.conditionAt(now, policy))
        assertEquals(EvidenceConfidence.LOW, freshLowConfidence.confidence)
        assertEquals(EvidenceCondition.LOW_CONFIDENCE, freshLowConfidence.conditionAt(now, policy))
    }

    @Test
    fun locationEvidenceDoesNotAlterInteractionOrRiskAxes() {
        val initial = GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                EmergencySessionState(),
                EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, 1_000L)
            ),
            EmergencyInput.AutoProtectionStarted(1_001L)
        )
        val discreet = GuardStateMachine.reduce(
            initial,
            EmergencyInput.InteractionSelected(InteractionMode.DISCREET, 2_000L)
        )
        val updated = GuardStateMachine.reduce(
            discreet,
            EmergencyInput.LocationUpdated(
                EmergencyLocation.observed(
                    latitude = 12.9716,
                    longitude = 77.5946,
                    accuracyMeters = 100f,
                    capturedAtMillis = now - 1_000L,
                    source = LocationEvidenceSource.DEVICE_GPS,
                    nowMillis = now
                ),
                now
            )
        )

        assertEquals(InteractionMode.DISCREET, updated.interactionMode)
        assertEquals(discreet.riskLevel, updated.riskLevel)
    }
}
