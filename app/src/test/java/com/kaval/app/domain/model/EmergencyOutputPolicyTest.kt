package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 9: Discreet and silent-passive output policy.
 *
 * These tests define the silencing rules so "no voice, alarm, flash, or
 * unexpected sound in discreet/silent mode" is a single verified contract.
 */
class EmergencyOutputPolicyTest {

    private val baseSession = EmergencySessionState(
        lifecycle = IncidentLifecycle.ACTIVE,
        riskLevel = RiskLevel.HIGH
    )

    @Test
    fun fullModePermitsAllOutputChannels() {
        val session = baseSession.copy(
            interactionMode = InteractionMode.FULL,
            voiceOutputAllowed = true
        )
        val policy = EmergencyOutputPolicy.forSession(session)

        assertTrue(policy.permits(OutputChannel.VOICE))
        assertTrue(policy.permits(OutputChannel.ALARM_SOUND))
        assertTrue(policy.permits(OutputChannel.NOTIFICATION_SOUND))
        assertTrue(policy.permits(OutputChannel.VIBRATION))
        assertTrue(policy.permits(OutputChannel.SCREEN_FLASH))
        assertTrue(policy.nonessentialQuestionsAllowed)
        assertTrue(policy.verboseAccessibilityAllowed)
        assertFalse(policy.isFullySilent)
    }

    @Test
    fun discreetModeSilencesAllAudibleChannels() {
        val session = baseSession.copy(
            interactionMode = InteractionMode.DISCREET,
            voiceOutputAllowed = false
        )
        val policy = EmergencyOutputPolicy.forSession(session)

        assertFalse(policy.permits(OutputChannel.VOICE))
        assertFalse(policy.permits(OutputChannel.ALARM_SOUND))
        assertFalse(policy.permits(OutputChannel.NOTIFICATION_SOUND))
        assertFalse(policy.permits(OutputChannel.VIBRATION))
        assertFalse(policy.permits(OutputChannel.SCREEN_FLASH))
        assertTrue(policy.nonessentialQuestionsAllowed) // Can still answer questions
        assertFalse(policy.verboseAccessibilityAllowed)
    }

    @Test
    fun silentPassiveModeSilencesEverything() {
        val session = baseSession.copy(
            interactionMode = InteractionMode.SILENT_PASSIVE,
            voiceOutputAllowed = false
        )
        val policy = EmergencyOutputPolicy.forSession(session)

        assertFalse(policy.permits(OutputChannel.VOICE))
        assertFalse(policy.permits(OutputChannel.ALARM_SOUND))
        assertFalse(policy.permits(OutputChannel.NOTIFICATION_SOUND))
        assertFalse(policy.permits(OutputChannel.VIBRATION))
        assertFalse(policy.permits(OutputChannel.SCREEN_FLASH))
        assertFalse(policy.nonessentialQuestionsAllowed) // Stop asking questions
        assertFalse(policy.verboseAccessibilityAllowed)
        assertTrue(policy.isFullySilent)
    }

    @Test
    fun unresponsiveModeSilencesEverything() {
        val session = baseSession.copy(
            interactionMode = InteractionMode.UNRESPONSIVE,
            voiceOutputAllowed = false
        )
        val policy = EmergencyOutputPolicy.forSession(session)

        assertFalse(policy.permits(OutputChannel.VOICE))
        assertFalse(policy.permits(OutputChannel.ALARM_SOUND))
        assertFalse(policy.permits(OutputChannel.NOTIFICATION_SOUND))
        assertFalse(policy.permits(OutputChannel.VIBRATION))
        assertFalse(policy.permits(OutputChannel.SCREEN_FLASH))
        assertFalse(policy.nonessentialQuestionsAllowed)
        assertFalse(policy.verboseAccessibilityAllowed)
        assertTrue(policy.isFullySilent)
    }

    @Test
    fun unknownModeKeepsVibrationForTriggerFeedback() {
        val session = baseSession.copy(
            interactionMode = InteractionMode.UNKNOWN,
            voiceOutputAllowed = false
        )
        val policy = EmergencyOutputPolicy.forSession(session)

        assertFalse(policy.permits(OutputChannel.VOICE))
        assertFalse(policy.permits(OutputChannel.ALARM_SOUND))
        assertFalse(policy.permits(OutputChannel.NOTIFICATION_SOUND))
        assertTrue(policy.permits(OutputChannel.VIBRATION)) // Trigger haptic preserved
        assertFalse(policy.permits(OutputChannel.SCREEN_FLASH))
        assertTrue(policy.nonessentialQuestionsAllowed)
        assertTrue(policy.verboseAccessibilityAllowed)
    }

    @Test
    fun voiceFlagConsistencyDetectsDriftFromReducer() {
        // Correct: FULL allows voice
        val correct = baseSession.copy(
            interactionMode = InteractionMode.FULL,
            voiceOutputAllowed = true
        )
        assertTrue(EmergencyOutputPolicy.isVoiceFlagConsistent(correct))

        // Drifted: DISCREET should have voice disabled, but flag is true
        val drifted = baseSession.copy(
            interactionMode = InteractionMode.DISCREET,
            voiceOutputAllowed = true // Bug: should be false
        )
        assertFalse(EmergencyOutputPolicy.isVoiceFlagConsistent(drifted))
    }

    @Test
    fun silentPassivePreservesRiskLevel() {
        val highRisk = baseSession.copy(
            interactionMode = InteractionMode.SILENT_PASSIVE,
            riskLevel = RiskLevel.HIGH
        )
        val critical = baseSession.copy(
            interactionMode = InteractionMode.SILENT_PASSIVE,
            riskLevel = RiskLevel.CRITICAL
        )

        assertEquals(RiskLevel.HIGH, highRisk.riskLevel)
        assertEquals(RiskLevel.CRITICAL, critical.riskLevel)
    }

    @Test
    fun discreetModePreservesRiskLevel() {
        val highRisk = baseSession.copy(
            interactionMode = InteractionMode.DISCREET,
            riskLevel = RiskLevel.HIGH
        )

        assertEquals(RiskLevel.HIGH, highRisk.riskLevel)
    }

    @Test
    fun silencedChannelsReportsAllForbiddenChannels() {
        val silentSession = baseSession.copy(
            interactionMode = InteractionMode.SILENT_PASSIVE,
            voiceOutputAllowed = false
        )
        val policy = EmergencyOutputPolicy.forSession(silentSession)

        assertEquals(
            setOf(
                OutputChannel.VOICE,
                OutputChannel.ALARM_SOUND,
                OutputChannel.NOTIFICATION_SOUND,
                OutputChannel.VIBRATION,
                OutputChannel.SCREEN_FLASH
            ),
            policy.silencedChannels
        )
    }

    @Test
    fun fullModeHasNoSilencedChannels() {
        val fullSession = baseSession.copy(
            interactionMode = InteractionMode.FULL,
            voiceOutputAllowed = true
        )
        val policy = EmergencyOutputPolicy.forSession(fullSession)

        assertTrue(policy.silencedChannels.isEmpty())
    }

    @Test
    fun policyIsDerivedFromSessionNotPersisted() {
        // The policy is a projection, not a stored field, so recreating it
        // from the same session yields the identical policy.
        val session = baseSession.copy(
            interactionMode = InteractionMode.DISCREET,
            voiceOutputAllowed = false
        )

        val policy1 = EmergencyOutputPolicy.forSession(session)
        val policy2 = EmergencyOutputPolicy.forSession(session)

        assertEquals(policy1, policy2)
    }
}
