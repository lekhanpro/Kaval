package com.kaval.app.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.kaval.app.KavalApplication
import com.kaval.app.data.local.entities.EmergencySessionRecoveryResult
import com.kaval.app.domain.model.AlertDeliveryStatus
import com.kaval.app.domain.model.EmergencyInput
import com.kaval.app.domain.model.EmergencyLocation
import com.kaval.app.domain.model.EmergencyLocationStatus
import com.kaval.app.domain.model.EmergencyOutputPolicy
import com.kaval.app.domain.model.EmergencySessionState
import com.kaval.app.domain.model.GuardPlaybooks
import com.kaval.app.domain.model.GuardResponse
import com.kaval.app.domain.model.GuardStateMachine
import com.kaval.app.domain.model.HazardType
import com.kaval.app.domain.model.ImmediateNeed
import com.kaval.app.domain.model.IncidentLifecycle
import com.kaval.app.domain.model.InteractionMode
import com.kaval.app.domain.model.LocationEvidenceSource
import com.kaval.app.domain.model.LocationPermissionLevel
import com.kaval.app.domain.model.LocationStatus
import com.kaval.app.domain.model.RiskLevel
import com.kaval.app.domain.model.SafetyAnswer
import com.kaval.app.domain.model.TransitionResult
import com.kaval.app.domain.model.TriggerMethod
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class EmergencyFlowUiState(
    val session: EmergencySessionState = EmergencySessionState(),
    val responseSeconds: Int = 15,
    val closureHoldSeconds: Int = 0
) {
    /**
     * Which output channels the current interaction mode permits. Derived, not
     * stored, so it cannot go stale or be lost across screen recreation.
     */
    val outputPolicy: EmergencyOutputPolicy
        get() = EmergencyOutputPolicy.forSession(session)
}

class EmergencyFlowViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
    private val timeSource: () -> Long = { System.currentTimeMillis() }
) : AndroidViewModel(application) {
    private fun now(): Long = timeSource()

    private val repository = (application as KavalApplication).repository
    private val mutableState = MutableStateFlow(
        EmergencyFlowUiState(
            session = restoreSession() ?: createAutoProtectionSession(now())
        )
    )
    val state: StateFlow<EmergencyFlowUiState> = mutableState.asStateFlow()
    private var responseTimerJob: Job? = null
    private var closureHoldJob: Job? = null
    private var lastGuardianSummary: String? = null

    init {
        persist(mutableState.value.session)
        recoverDurableSession()
        startResponseTimer()
    }

    fun attachIncidentId(incidentId: Long) {
        if (incidentId > 0L) {
            savedStateHandle[KEY_INCIDENT_ID] = incidentId
            persistDurable(mutableState.value.session)
        }
    }

    fun syncFromAppState(appState: KavalUiState, incidentId: Long? = savedStateHandle.get<Long>(KEY_INCIDENT_ID)) {
        val location = appState.locationState.location
        val status = appState.locationState.status
        val evidence = when {
            appState.locationState.permissionLevel == LocationPermissionLevel.NONE ->
                EmergencyLocation.unavailable(status = EmergencyLocationStatus.PERMISSION_REQUIRED)
            location == null && status == LocationStatus.UNAVAILABLE -> EmergencyLocation.unavailable()
            location == null -> EmergencyLocation.unavailable(status = EmergencyLocationStatus.ACQUIRING)
            // Age and accuracy decide whether a fix may be called current.
            else -> EmergencyLocation.observed(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = location.accuracyMeters,
                capturedAtMillis = location.timestampMillis,
                source = LocationEvidenceSource.DEVICE_FUSED,
                isLastKnown = status != LocationStatus.LIVE && status != LocationStatus.APPROXIMATE,
                nowMillis = now()
            ).let {
                if (status == LocationStatus.APPROXIMATE && it.status == EmergencyLocationStatus.CURRENT) {
                    it.copy(status = EmergencyLocationStatus.LOW_ACCURACY)
                } else {
                    it
                }
            }
        }
        dispatch(EmergencyInput.LocationUpdated(evidence, now()))

        // No fallback to the latest alert: it may belong to an earlier emergency,
        // whose delivery proves nothing about this one.
        val alert = incidentId
            ?.takeIf { it > 0L }
            ?.let { id -> appState.alerts.firstOrNull { it.id == id } }
        val smsStatus = when (alert?.smsStatus) {
            "queued" -> AlertDeliveryStatus.QUEUED
            "sending" -> AlertDeliveryStatus.SENDING
            "sent" -> AlertDeliveryStatus.SENT
            "delivered" -> AlertDeliveryStatus.DELIVERED
            "failed", "permission_denied", "no_valid_sms_contacts" -> AlertDeliveryStatus.FAILED
            "demo_blocked" -> AlertDeliveryStatus.NOT_STARTED
            else -> null
        }
        if (smsStatus != null) {
            dispatch(EmergencyInput.GuardianDeliveryChanged("trusted_contacts", smsStatus, now()))
        }
    }

    /**
     * The summary to send to guardians, once. The screen asks again whenever it
     * is recreated, and a rotation must not text them a second time.
     */
    fun takePendingGuardianSummary(): String? {
        val summary = mutableState.value.session.pendingGuardianSummary
        if (summary == null || summary == lastGuardianSummary) return null
        lastGuardianSummary = summary
        return summary
    }

    fun selectInteraction(mode: InteractionMode) {
        responseTimerJob?.cancel()
        dispatch(EmergencyInput.InteractionSelected(mode, now()))
    }

    fun selectNeed(need: ImmediateNeed) {
        dispatch(EmergencyInput.ImmediateNeedSelected(need, now()))
    }

    fun reportHazard(hazard: HazardType, answer: SafetyAnswer) {
        dispatch(EmergencyInput.HazardReported(hazard, answer, now()))
    }

    /**
     * Stage 10: route an instruction-response tap.
     *
     * If the approved playbook defines a progression edge for this response,
     * advance one step deterministically. Otherwise fall back to the
     * pre-Stage-10 behaviour so non-ESCAPE playbooks are unchanged.
     */
    fun respondToInstruction(response: GuardResponse) {
        val session = mutableState.value.session
        val hasEdge = GuardPlaybooks.nextInstructionAfterResponse(
            session.currentInstructionId,
            response,
            session.activeHazards
        ) != null
        if (hasEdge) {
            dispatch(EmergencyInput.InstructionResponded(response, now()))
            return
        }
        when (response) {
            GuardResponse.CANNOT_DO_THIS -> cannotRespondSafely()
            GuardResponse.CONTINUE_MONITORING,
            GuardResponse.WITH_SAFE_PERSON -> markStabilising()
            else -> dispatch(EmergencyInput.InstructionResponded(response, now()))
        }
    }

    fun cannotRespondSafely() {
        responseTimerJob?.cancel()
        dispatch(EmergencyInput.CannotRespondSafely(now()))
    }

    fun dangerWorsening() {
        dispatch(EmergencyInput.DangerWorsening(now()))
    }

    fun markStabilising() {
        dispatch(EmergencyInput.StabilisationReached(now()))
    }

    fun requestSafeHandover() {
        dispatch(EmergencyInput.SafeHandoverRequested(now()))
    }

    fun requestClosure() {
        dispatch(EmergencyInput.ClosureRequested(now()))
    }

    fun dangerReturned() {
        dispatch(EmergencyInput.DangerReturned(now()))
    }

    fun markCallUiOpened() {
        dispatch(EmergencyInput.EmergencyCallUiOpened(now()))
    }

    /** Runs while the end control is held; [cancelSecureClosureHold] is called on release. */
    fun startSecureClosureHold(onClosed: () -> Unit) {
        closureHoldJob?.cancel()
        closureHoldJob = viewModelScope.launch {
            for (second in 1..3) {
                mutableState.update { it.copy(closureHoldSeconds = second) }
                delay(1_000)
            }
            dispatch(EmergencyInput.SecureClosureConfirmed(now()))
            onClosed()
        }
    }

    fun cancelSecureClosureHold() {
        closureHoldJob?.cancel()
        mutableState.update { it.copy(closureHoldSeconds = 0) }
    }

    private fun dispatch(input: EmergencyInput) {
        mutableState.update {
            val reduced = when (val result = GuardStateMachine.reduceWithResult(it.session, input)) {
                is TransitionResult.Applied -> result.state
                is TransitionResult.Rejected -> result.state
            }
            persist(reduced)
            persistDurable(reduced)
            it.copy(session = reduced)
        }
    }

    private fun startResponseTimer() {
        responseTimerJob?.cancel()
        responseTimerJob = viewModelScope.launch {
            while (isActive && mutableState.value.responseSeconds > 0) {
                delay(1_000)
                val next = mutableState.value.responseSeconds - 1
                mutableState.update { it.copy(responseSeconds = next) }
            }
            // Check if timeout should trigger after countdown completes
            if (mutableState.value.session.interactionMode == InteractionMode.UNKNOWN) {
                dispatch(EmergencyInput.NoResponseTimeout(now()))
            }
        }
    }

    private fun persist(session: EmergencySessionState) {
        savedStateHandle[KEY_SESSION_ID] = session.sessionId
        savedStateHandle[KEY_LIFECYCLE] = session.lifecycle.name
        savedStateHandle[KEY_INTERACTION] = session.interactionMode.name
        savedStateHandle[KEY_RISK] = session.riskLevel.name
        savedStateHandle[KEY_CREATED_AT] = session.createdAtMillis
    }

    private fun persistDurable(session: EmergencySessionState) {
        val incidentId = savedStateHandle.get<Long>(KEY_INCIDENT_ID)?.takeIf { it > 0L } ?: return
        viewModelScope.launch {
            runCatching {
                repository.saveActiveEmergencySession(incidentId, session)
            }
        }
    }

    private fun recoverDurableSession() {
        viewModelScope.launch {
            when (val recovered = repository.recoverActiveEmergencySession(now())) {
                is EmergencySessionRecoveryResult.Recovered -> {
                    savedStateHandle[KEY_INCIDENT_ID] = recovered.incidentId
                    persist(recovered.state)
                    mutableState.update { it.copy(session = recovered.state) }
                }
                EmergencySessionRecoveryResult.NoActiveSession,
                is EmergencySessionRecoveryResult.CorruptStoredSession,
                is EmergencySessionRecoveryResult.UnsupportedStoredVersion -> Unit
            }
        }
    }

    private fun restoreSession(): EmergencySessionState? {
        val sessionId = savedStateHandle.get<String>(KEY_SESSION_ID) ?: return null
        val lifecycleStr = savedStateHandle.get<String>(KEY_LIFECYCLE) ?: return null
        val interactionStr = savedStateHandle.get<String>(KEY_INTERACTION) ?: return null
        val riskStr = savedStateHandle.get<String>(KEY_RISK) ?: return null
        val timestamp = savedStateHandle.get<Long>(KEY_CREATED_AT) ?: return null

        val lifecycle = runCatching { IncidentLifecycle.valueOf(lifecycleStr) }.getOrNull() ?: return null
        val interaction = runCatching { InteractionMode.valueOf(interactionStr) }.getOrNull() ?: return null
        val risk = runCatching { RiskLevel.valueOf(riskStr) }.getOrNull() ?: return null

        // The reducer preserves sessionId, so rebuilding the base session keeps
        // the restored identity; re-apply the persisted state on top of it.
        return createAutoProtectionSession(timestamp, sessionId).copy(
            lifecycle = lifecycle,
            interactionMode = interaction,
            riskLevel = risk,
            updatedAtMillis = now()
        )
    }

    private fun createAutoProtectionSession(
        timestamp: Long,
        sessionId: String? = null
    ): EmergencySessionState {
        val initial = sessionId
            ?.let { EmergencySessionState(sessionId = it) }
            ?: EmergencySessionState()
        val triggered = GuardStateMachine.reduce(
            initial,
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, timestamp)
        )
        return GuardStateMachine.reduce(
            triggered,
            EmergencyInput.AutoProtectionStarted(timestamp)
        )
    }

    companion object {
        private const val KEY_INCIDENT_ID = "incident_id"
        private const val KEY_SESSION_ID = "guard_session_id"
        private const val KEY_LIFECYCLE = "guard_lifecycle"
        private const val KEY_INTERACTION = "guard_interaction"
        private const val KEY_RISK = "guard_risk"
        private const val KEY_CREATED_AT = "guard_created_at"
    }
}
