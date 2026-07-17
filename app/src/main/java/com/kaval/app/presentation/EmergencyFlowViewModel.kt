package com.kaval.app.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.kaval.app.KavalApplication
import com.kaval.app.domain.model.AlertDeliveryStatus
import com.kaval.app.domain.model.EmergencyInput
import com.kaval.app.domain.model.EmergencyAlert
import com.kaval.app.domain.model.EmergencyLocation
import com.kaval.app.domain.model.EmergencyLocationStatus
import com.kaval.app.domain.model.EmergencySessionState
import com.kaval.app.domain.model.GuardStateMachine
import com.kaval.app.domain.model.HazardType
import com.kaval.app.domain.model.ImmediateNeed
import com.kaval.app.domain.model.InteractionMode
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
)

class EmergencyFlowViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {
    private val repository = (application as KavalApplication).repository
    private val mutableState = MutableStateFlow(
        EmergencyFlowUiState(
            session = restoreSession() ?: GuardStateMachine.reduce(
                EmergencySessionState(),
                EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, now())
            )
        )
    )
    val state: StateFlow<EmergencyFlowUiState> = mutableState.asStateFlow()
    private var responseTimerJob: Job? = null
    private var closureHoldJob: Job? = null
    private var lastPersistedSnapshotKey: String? = null

    init {
        persist(mutableState.value.session)
        persistSnapshot(mutableState.value.session)
        startResponseTimer()
    }

    fun attachIncidentId(incidentId: Long) {
        if (incidentId > 0L) savedStateHandle[KEY_INCIDENT_ID] = incidentId
    }

    fun syncFromAppState(appState: KavalUiState, incidentId: Long? = savedStateHandle.get<Long>(KEY_INCIDENT_ID)) {
        val location = appState.locationState.location
        val locationStatus = when {
            appState.locationState.permissionLevel == com.kaval.app.domain.model.LocationPermissionLevel.NONE ->
                EmergencyLocationStatus.PERMISSION_REQUIRED
            location == null -> EmergencyLocationStatus.ACQUIRING
            appState.locationState.status == com.kaval.app.domain.model.LocationStatus.APPROXIMATE ->
                EmergencyLocationStatus.LOW_ACCURACY
            else -> EmergencyLocationStatus.CURRENT
        }
        dispatch(
            EmergencyInput.LocationUpdated(
                EmergencyLocation(
                    latitude = location?.latitude,
                    longitude = location?.longitude,
                    accuracyMeters = location?.accuracyMeters,
                    capturedAtMillis = location?.timestampMillis,
                    source = "device",
                    status = locationStatus,
                    freshnessMillis = location?.let { now() - it.timestampMillis }
                ),
                now()
            )
        )

        val alert = incidentId
            ?.takeIf { it > 0L }
            ?.let { id -> appState.alerts.firstOrNull { it.id == id } }
            ?: appState.alerts.firstOrNull()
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
            persistSnapshot(reduced)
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
                if (next == 0 && mutableState.value.session.interactionMode == InteractionMode.UNKNOWN) {
                    dispatch(EmergencyInput.NoResponseTimeout(now()))
                    break
                }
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

    private fun persistSnapshot(session: EmergencySessionState) {
        val snapshotKey = listOf(
            session.sessionId,
            session.lifecycle.name,
            session.interactionMode.name,
            session.immediateNeed?.name.orEmpty(),
            session.guidanceMode.name,
            session.currentPromptId.orEmpty(),
            session.location.status.name,
            session.communication.guardianAlertStatus.name,
            session.closureStatus.name
        ).joinToString("|")
        if (snapshotKey == lastPersistedSnapshotKey) return
        lastPersistedSnapshotKey = snapshotKey
        viewModelScope.launch {
            repository.saveAlert(
                EmergencyAlert(
                    type = "GUARD_STATE",
                    title = "GUARD ${session.lifecycle.name.lowercase().replace('_', ' ')}",
                    message = buildString {
                        appendLine("session=${session.sessionId}")
                        appendLine("lifecycle=${session.lifecycle.name}")
                        appendLine("interaction=${session.interactionMode.name}")
                        appendLine("risk=${session.riskLevel.name}")
                        appendLine("need=${session.immediateNeed?.name ?: "UNKNOWN"}")
                        appendLine("guidance=${session.guidanceMode.name}")
                        appendLine("prompt=${session.currentPromptId ?: "NONE"}")
                        appendLine("locationStatus=${session.location.status.name}")
                        appendLine("guardianStatus=${session.communication.guardianAlertStatus.name}")
                        appendLine("closure=${session.closureStatus.name}")
                    },
                    timestamp = session.updatedAtMillis.takeIf { it > 0 } ?: System.currentTimeMillis(),
                    status = session.lifecycle.name,
                    locationLabel = session.location.status.name,
                    contactsNotified = 0,
                    isDemo = false,
                    locationStatus = session.location.status.name.lowercase(),
                    mapsLink = null,
                    smsStatus = session.communication.guardianAlertStatus.name.lowercase(),
                    permissionStatus = "not_required"
                )
            )
        }
    }

    private fun restoreSession(): EmergencySessionState? {
        val sessionId = savedStateHandle.get<String>(KEY_SESSION_ID) ?: return null
        val timestamp = savedStateHandle.get<Long>(KEY_CREATED_AT) ?: now()
        return GuardStateMachine.reduce(
            EmergencySessionState(sessionId = sessionId),
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, timestamp)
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

private fun now(): Long = System.currentTimeMillis()
