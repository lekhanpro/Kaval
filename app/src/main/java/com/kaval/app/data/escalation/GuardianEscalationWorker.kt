package com.kaval.app.data.escalation

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kaval.app.KavalApplication
import com.kaval.app.domain.model.GuardianEscalationPolicy
import java.util.concurrent.TimeUnit

/**
 * Stage 8 guardian escalation scheduling.
 *
 * Re-arms itself one step at a time rather than running a periodic job: each
 * run asks [GuardianEscalationPolicy] what is due, acts, then enqueues the next
 * check at the deadline the policy returns. A paused decision simply stops
 * re-arming, which is what makes acknowledgement cancel escalation.
 */
class GuardianEscalationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as KavalApplication
        val incidentId = inputData.getLong(KEY_INCIDENT_ID, -1L)
        if (incidentId <= 0L) return Result.failure()

        val resendCount = inputData.getInt(KEY_RESEND_COUNT, 0)
        val now = System.currentTimeMillis()

        val recovered = runCatching { app.repository.recoverActiveEmergencySession(now) }
            .getOrNull() ?: return Result.retry()

        val session = (recovered as? com.kaval.app.data.local.entities.EmergencySessionRecoveryResult.Recovered)
            ?.state ?: return Result.success() // No active incident: escalation is over.

        val decision = GuardianEscalationPolicy.evaluate(
            state = session,
            nowMillis = now,
            lastGuardianSendAtMillis = if (inputData.keyValueMap.containsKey(KEY_LAST_SEND_AT))
                inputData.getLong(KEY_LAST_SEND_AT, now) else null,
            lastUserPromptAtMillis = if (inputData.keyValueMap.containsKey(KEY_LAST_PROMPT_AT))
                inputData.getLong(KEY_LAST_PROMPT_AT, now) else null,
            resendCount = resendCount
        )

        return when (decision) {
            is GuardianEscalationPolicy.Decision.Paused -> Result.success()

            is GuardianEscalationPolicy.Decision.ResendGuardianAlert -> {
                GuardianEscalationScheduler.schedule(
                    context = applicationContext,
                    incidentId = incidentId,
                    delayMillis = decision.nextCheckAtMillis - now,
                    resendCount = decision.attempt,
                    lastGuardianSendAtMillis = now,
                    lastUserPromptAtMillis = if (inputData.keyValueMap.containsKey(KEY_LAST_PROMPT_AT))
                        inputData.getLong(KEY_LAST_PROMPT_AT, now) else null
                )
                Result.success(workDataOf(KEY_ACTION to ACTION_RESEND_GUARDIAN))
            }

            is GuardianEscalationPolicy.Decision.PromptUser -> {
                GuardianEscalationScheduler.schedule(
                    context = applicationContext,
                    incidentId = incidentId,
                    delayMillis = decision.nextCheckAtMillis - now,
                    resendCount = resendCount,
                    lastGuardianSendAtMillis = if (inputData.keyValueMap.containsKey(KEY_LAST_SEND_AT))
                        inputData.getLong(KEY_LAST_SEND_AT, now) else null,
                    lastUserPromptAtMillis = now
                )
                Result.success(workDataOf(KEY_ACTION to ACTION_PROMPT_USER))
            }

            is GuardianEscalationPolicy.Decision.Idle -> {
                decision.nextCheckAtMillis?.let { nextAt ->
                    GuardianEscalationScheduler.schedule(
                        context = applicationContext,
                        incidentId = incidentId,
                        delayMillis = nextAt - now,
                        resendCount = resendCount,
                        lastGuardianSendAtMillis = if (inputData.keyValueMap.containsKey(KEY_LAST_SEND_AT))
                            inputData.getLong(KEY_LAST_SEND_AT, now) else null,
                        lastUserPromptAtMillis = if (inputData.keyValueMap.containsKey(KEY_LAST_PROMPT_AT))
                            inputData.getLong(KEY_LAST_PROMPT_AT, now) else null
                    )
                }
                Result.success()
            }
        }
    }

    companion object {
        const val KEY_INCIDENT_ID = "incident_id"
        const val KEY_RESEND_COUNT = "resend_count"
        const val KEY_LAST_SEND_AT = "last_guardian_send_at"
        const val KEY_LAST_PROMPT_AT = "last_user_prompt_at"
        const val KEY_ACTION = "action"
        const val ACTION_RESEND_GUARDIAN = "resend_guardian"
        const val ACTION_PROMPT_USER = "prompt_user"
    }
}

object GuardianEscalationScheduler {
    private const val UNIQUE_WORK_PREFIX = "guardian_escalation_"

    private fun uniqueWorkName(incidentId: Long) = "$UNIQUE_WORK_PREFIX$incidentId"

    fun schedule(
        context: Context,
        incidentId: Long,
        delayMillis: Long,
        resendCount: Int = 0,
        lastGuardianSendAtMillis: Long? = null,
        lastUserPromptAtMillis: Long? = null
    ) {
        val data = Data.Builder()
            .putLong(GuardianEscalationWorker.KEY_INCIDENT_ID, incidentId)
            .putInt(GuardianEscalationWorker.KEY_RESEND_COUNT, resendCount)
            .apply {
                lastGuardianSendAtMillis?.let {
                    putLong(GuardianEscalationWorker.KEY_LAST_SEND_AT, it)
                }
                lastUserPromptAtMillis?.let {
                    putLong(GuardianEscalationWorker.KEY_LAST_PROMPT_AT, it)
                }
            }
            .build()

        val request = OneTimeWorkRequestBuilder<GuardianEscalationWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .setInputData(data)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
            .addTag(uniqueWorkName(incidentId))
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName(incidentId),
            // REPLACE so a fresh guardian send resets the interval instead of
            // stacking a second escalation chain on the same incident.
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    /** Called on acknowledgement or closure. Safe to call when nothing is queued. */
    fun cancel(context: Context, incidentId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueWorkName(incidentId))
    }
}

private fun workDataOf(vararg pairs: Pair<String, String>): Data =
    Data.Builder().apply { pairs.forEach { (k, v) -> putString(k, v) } }.build()
