package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 8 guardian escalation policy.
 *
 * All timing is passed in explicitly, so these run in deterministic virtual
 * time with no dispatcher or clock stubbing.
 */
class GuardianEscalationPolicyTest {

    private val baseSession = EmergencySessionState(
        lifecycle = IncidentLifecycle.ACTIVE,
        interactionMode = InteractionMode.FULL,
        riskLevel = RiskLevel.HIGH
    )

    private val resendMs = GuardianEscalationPolicy.GUARDIAN_RESEND_INTERVAL_MS
    private val promptMs = GuardianEscalationPolicy.USER_PROMPT_INTERVAL_MS

    @Test
    fun guardianResendIsNotDueBeforeTheInterval() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = resendMs - 1,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.Idle)
    }

    @Test
    fun guardianResendIsDueExactlyAtTheInterval() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = resendMs,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.ResendGuardianAlert)
        assertEquals(1, (decision as GuardianEscalationPolicy.Decision.ResendGuardianAlert).attempt)
    }

    @Test
    fun resendSchedulesTheNextCheckOneIntervalOut() {
        val now = resendMs
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = now,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        ) as GuardianEscalationPolicy.Decision.ResendGuardianAlert

        assertEquals(now + resendMs, decision.nextCheckAtMillis)
    }

    @Test
    fun attemptCounterIncrementsFromPriorResendCount() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = resendMs,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null,
            resendCount = 2
        ) as GuardianEscalationPolicy.Decision.ResendGuardianAlert

        assertEquals(3, decision.attempt)
    }

    @Test
    fun acknowledgedGuardianAlertPausesEscalation() {
        val acknowledged = baseSession.copy(
            communication = baseSession.communication.copy(
                guardianAlertStatus = AlertDeliveryStatus.ACKNOWLEDGED
            )
        )

        val decision = GuardianEscalationPolicy.evaluate(
            state = acknowledged,
            nowMillis = resendMs * 10,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        )

        assertEquals(
            GuardianEscalationPolicy.PauseReason.GUARDIAN_ACKNOWLEDGED,
            (decision as GuardianEscalationPolicy.Decision.Paused).reason
        )
    }

    @Test
    fun anySingleAcknowledgingGuardianPausesEscalation() {
        val acknowledged = baseSession.copy(
            communication = baseSession.communication.copy(
                guardianDeliveries = mapOf(
                    "g1:SMS" to GuardianDelivery(
                        guardianId = "g1",
                        status = AlertDeliveryStatus.DELIVERED,
                        updatedAtMillis = 0L,
                        channel = DeliveryChannel.SMS,
                        acknowledgementStatus = GuardianAcknowledgementStatus.ACKNOWLEDGED
                    )
                )
            )
        )

        val decision = GuardianEscalationPolicy.evaluate(
            state = acknowledged,
            nowMillis = resendMs * 10,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        )

        assertEquals(
            GuardianEscalationPolicy.PauseReason.GUARDIAN_ACKNOWLEDGED,
            (decision as GuardianEscalationPolicy.Decision.Paused).reason
        )
    }

    @Test
    fun closedIncidentPausesEscalation() {
        val closed = baseSession.copy(lifecycle = IncidentLifecycle.CLOSED)

        val decision = GuardianEscalationPolicy.evaluate(
            state = closed,
            nowMillis = resendMs * 10,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        )

        assertEquals(
            GuardianEscalationPolicy.PauseReason.INCIDENT_NOT_ACTIVE,
            (decision as GuardianEscalationPolicy.Decision.Paused).reason
        )
    }

    @Test
    fun autoProtectionIsStillEscalatable() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession.copy(lifecycle = IncidentLifecycle.AUTO_PROTECTION),
            nowMillis = resendMs,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.ResendGuardianAlert)
    }

    @Test
    fun exhaustedResendBudgetPausesEscalation() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = resendMs * 100,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null,
            resendCount = GuardianEscalationPolicy.MAX_GUARDIAN_RESENDS
        )

        assertEquals(
            GuardianEscalationPolicy.PauseReason.RESEND_BUDGET_EXHAUSTED,
            (decision as GuardianEscalationPolicy.Decision.Paused).reason
        )
    }

    @Test
    fun userPromptIsDueAfterThePromptInterval() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = promptMs,
            lastGuardianSendAtMillis = null,
            lastUserPromptAtMillis = 0L
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.PromptUser)
    }

    @Test
    fun silentPassiveUserIsNotPrompted() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession.copy(interactionMode = InteractionMode.SILENT_PASSIVE),
            nowMillis = promptMs * 10,
            lastGuardianSendAtMillis = null,
            lastUserPromptAtMillis = 0L
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.Idle)
    }

    @Test
    fun discreetUserIsNotPrompted() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession.copy(interactionMode = InteractionMode.DISCREET),
            nowMillis = promptMs * 10,
            lastGuardianSendAtMillis = null,
            lastUserPromptAtMillis = 0L
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.Idle)
    }

    @Test
    fun unresponsiveUserIsNotPrompted() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession.copy(interactionMode = InteractionMode.UNRESPONSIVE),
            nowMillis = promptMs * 10,
            lastGuardianSendAtMillis = null,
            lastUserPromptAtMillis = 0L
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.Idle)
    }

    @Test
    fun silentPassiveUserStillGetsGuardianResends() {
        // The user cannot answer, which makes guardian escalation more
        // important, not less.
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession.copy(interactionMode = InteractionMode.SILENT_PASSIVE),
            nowMillis = resendMs,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = null
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.ResendGuardianAlert)
    }

    @Test
    fun guardianResendTakesPriorityOverUserPrompt() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = resendMs,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = 0L
        )

        assertTrue(decision is GuardianEscalationPolicy.Decision.ResendGuardianAlert)
    }

    @Test
    fun idleReportsTheEarliestUpcomingDeadline() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = 0L,
            lastGuardianSendAtMillis = 0L,
            lastUserPromptAtMillis = 0L
        ) as GuardianEscalationPolicy.Decision.Idle

        // The prompt interval is shorter, so it is what we wake for.
        assertEquals(promptMs, decision.nextCheckAtMillis)
    }

    @Test
    fun idleWithNoTimersHasNoNextCheck() {
        val decision = GuardianEscalationPolicy.evaluate(
            state = baseSession,
            nowMillis = 0L,
            lastGuardianSendAtMillis = null,
            lastUserPromptAtMillis = null
        ) as GuardianEscalationPolicy.Decision.Idle

        assertNull(decision.nextCheckAtMillis)
    }

    @Test
    fun escalationDeadlineIsOneIntervalAfterTheLastSend() {
        assertEquals(
            resendMs,
            GuardianEscalationPolicy.escalationDeadline(nowMillis = 5_000L, lastGuardianSendAtMillis = 0L)
        )
    }

    @Test
    fun escalationDeadlineFallsBackToNowWhenNothingHasBeenSent() {
        assertEquals(
            5_000L + resendMs,
            GuardianEscalationPolicy.escalationDeadline(nowMillis = 5_000L, lastGuardianSendAtMillis = null)
        )
    }
}
