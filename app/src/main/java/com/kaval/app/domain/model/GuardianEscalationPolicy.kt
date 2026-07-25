package com.kaval.app.domain.model

/**
 * Stage 8 guardian escalation.
 *
 * Decides *whether* a guardian resend or user prompt is due. It holds no
 * Android dependencies and reads the clock only through the `nowMillis`
 * argument, so escalation timing is testable under virtual time the same way
 * the response timer is.
 *
 * Scheduling the resulting action is the caller's job — see
 * `GuardianEscalationScheduler`.
 */
object GuardianEscalationPolicy {

    /** How long to wait before re-sending an unacknowledged guardian alert. */
    const val GUARDIAN_RESEND_INTERVAL_MS: Long = 120_000L

    /** How long to wait before re-prompting a user who has gone quiet. */
    const val USER_PROMPT_INTERVAL_MS: Long = 60_000L

    /** Upper bound on automatic resends, so a stuck incident cannot spam guardians. */
    const val MAX_GUARDIAN_RESENDS: Int = 5

    sealed interface Decision {
        /** Nothing is due yet; re-evaluate no earlier than [nextCheckAtMillis]. */
        data class Idle(val nextCheckAtMillis: Long?) : Decision

        /** Escalation is deliberately halted; [reason] explains why. */
        data class Paused(val reason: PauseReason) : Decision

        /** A guardian alert should be re-sent now. */
        data class ResendGuardianAlert(
            val attempt: Int,
            val nextCheckAtMillis: Long
        ) : Decision

        /** The user should be re-prompted now. */
        data class PromptUser(val nextCheckAtMillis: Long) : Decision
    }

    enum class PauseReason {
        /** A guardian acknowledged, so resending would be noise. */
        GUARDIAN_ACKNOWLEDGED,

        /** The incident is no longer active. */
        INCIDENT_NOT_ACTIVE,

        /** The user is engaged and answering; the countdown owns this window. */
        USER_RESPONSIVE,

        /** Every resend attempt has been used. */
        RESEND_BUDGET_EXHAUSTED
    }

    /**
     * @param lastGuardianSendAtMillis when a guardian alert was last dispatched.
     * @param lastUserPromptAtMillis when the user was last prompted.
     * @param resendCount how many automatic resends have already happened.
     */
    fun evaluate(
        state: EmergencySessionState,
        nowMillis: Long,
        lastGuardianSendAtMillis: Long?,
        lastUserPromptAtMillis: Long?,
        resendCount: Int = 0
    ): Decision {
        pauseReasonFor(state, resendCount)?.let { return Decision.Paused(it) }

        val guardianDueAt = lastGuardianSendAtMillis?.plus(GUARDIAN_RESEND_INTERVAL_MS)
        if (guardianDueAt != null && nowMillis >= guardianDueAt) {
            return Decision.ResendGuardianAlert(
                attempt = resendCount + 1,
                nextCheckAtMillis = nowMillis + GUARDIAN_RESEND_INTERVAL_MS
            )
        }

        // Only a user who can actually perceive a prompt is worth prompting.
        val promptDueAt = lastUserPromptAtMillis?.plus(USER_PROMPT_INTERVAL_MS)
        if (promptDueAt != null && nowMillis >= promptDueAt && state.interactionMode.acceptsUserPrompts()) {
            return Decision.PromptUser(nextCheckAtMillis = nowMillis + USER_PROMPT_INTERVAL_MS)
        }

        val nextCheck = listOfNotNull(guardianDueAt, promptDueAt).minOrNull()
        return Decision.Idle(nextCheckAtMillis = nextCheck)
    }

    /** Absolute deadline to persist so escalation survives process death. */
    fun escalationDeadline(
        nowMillis: Long,
        lastGuardianSendAtMillis: Long?
    ): Long? = lastGuardianSendAtMillis?.plus(GUARDIAN_RESEND_INTERVAL_MS)
        ?: nowMillis.plus(GUARDIAN_RESEND_INTERVAL_MS)

    private fun pauseReasonFor(
        state: EmergencySessionState,
        resendCount: Int
    ): PauseReason? = when {
        !state.lifecycle.isEscalatable() -> PauseReason.INCIDENT_NOT_ACTIVE
        state.communication.guardianAlertStatus == AlertDeliveryStatus.ACKNOWLEDGED ->
            PauseReason.GUARDIAN_ACKNOWLEDGED
        state.communication.guardianDeliveries.values.any {
            it.acknowledgementStatus == GuardianAcknowledgementStatus.ACKNOWLEDGED
        } -> PauseReason.GUARDIAN_ACKNOWLEDGED
        resendCount >= MAX_GUARDIAN_RESENDS -> PauseReason.RESEND_BUDGET_EXHAUSTED
        else -> null
    }
}

/** Escalation only applies while an incident is genuinely running. */
private fun IncidentLifecycle.isEscalatable(): Boolean = when (this) {
    IncidentLifecycle.TRIGGERED,
    IncidentLifecycle.AUTO_PROTECTION,
    IncidentLifecycle.ACTIVE -> true
    else -> false
}

/**
 * Passive and unresponsive users cannot answer a prompt, and prompting a
 * discreet user risks exposing them — resends still continue for all of them.
 */
private fun InteractionMode.acceptsUserPrompts(): Boolean = when (this) {
    InteractionMode.FULL, InteractionMode.UNKNOWN -> true
    else -> false
}
