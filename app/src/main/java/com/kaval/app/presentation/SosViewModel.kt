package com.kaval.app.presentation

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kaval.app.KavalApplication
import com.kaval.app.data.local.entities.EmergencySessionRecoveryResult
import com.kaval.app.data.remote.TrackingUploadStatus
import com.kaval.app.data.sms.SmsDeliveryStatusReceiver
import com.kaval.app.domain.model.EmergencyInput
import com.kaval.app.domain.model.EmergencyAlert
import com.kaval.app.domain.model.EmergencyLocation
import com.kaval.app.domain.model.EmergencySms
import com.kaval.app.domain.model.GuardStateMachine
import com.kaval.app.domain.model.KavalLocation
import com.kaval.app.domain.model.LocationStatus
import com.kaval.app.domain.model.LocationPermissionLevel
import com.kaval.app.domain.model.TrustedContact
import com.kaval.app.domain.model.TriggerMethod
import com.kaval.app.service.KavalForegroundService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull

class SosViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as KavalApplication
    private val repository = app.repository
    private val locationTracker = app.locationTracker
    private val trackingClient = app.trackingClient

    /**
     * Starts protection with the permissions the user has already given.
     * Missing ones are asked for afterwards: see [sendSosSms] and [startAudioEvidence].
     */
    fun trigger(
        state: KavalUiState,
        smsPermissionGranted: Boolean,
        audioPermissionGranted: Boolean,
        onEmergencyReady: (Long) -> Unit
    ) = viewModelScope.launch {
        val latestLocationState = locationTracker.state.value
        val location = latestLocationState.location
        val contacts = state.contacts.smsReady()
        val permissionStatus = if (state.demoMode) "not_required" else if (smsPermissionGranted) "granted" else "denied"
        val initialSmsStatus = when {
            state.demoMode -> "demo_blocked"
            !smsPermissionGranted -> "permission_denied"
            contacts.isEmpty() -> "no_valid_sms_contacts"
            else -> "queued"
        }
        val errorReason = when {
            !state.demoMode && !smsPermissionGranted -> "SMS permission denied"
            !state.demoMode && contacts.isEmpty() -> "No valid SMS-ready trusted contacts"
            else -> null
        }
        val locationAttached = location != null && latestLocationState.status != LocationStatus.PERMISSION_NEEDED
        val trackingToken = if (
            !state.demoMode &&
            state.liveLinkSharingEnabled &&
            trackingClient.isBackendConfigured &&
            trackingClient.isGuardianWebConfigured &&
            state.locationState.permissionLevel != LocationPermissionLevel.NONE
        ) {
            trackingClient.newTrackingToken()
        } else {
            null
        }
        val trackingUrl = trackingToken?.let(trackingClient::trackingUrl)
        val triggeredAt = System.currentTimeMillis()
        val message = EmergencySms.sosMessage(state.profile, location, trackingUrl, triggeredAt)
        val incidentId = repository.saveAlert(
            EmergencyAlert(
                type = MESSAGE_TYPE,
                title = "SOS Alert",
                message = message,
                timestamp = triggeredAt,
                status = "Active",
                locationLabel = if (locationAttached) "Location attached" else "Location unavailable",
                contactsNotified = 0,
                isDemo = state.demoMode,
                locationStatus = if (locationAttached) "attached" else "unavailable",
                mapsLink = location?.mapsLink,
                smsStatus = initialSmsStatus,
                contactsAttempted = if (state.demoMode) 0 else contacts.size,
                permissionStatus = permissionStatus,
                errorReason = errorReason
            )
        )
        val triggeredSession = GuardStateMachine.reduce(
            com.kaval.app.domain.model.EmergencySessionState(),
            EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, triggeredAt)
        ).let { session ->
            if (locationAttached && location != null) {
                GuardStateMachine.reduce(
                    session,
                    EmergencyInput.LocationUpdated(location.toEmergencyLocation(isLastKnown = true, nowMillis = triggeredAt), triggeredAt)
                )
            } else {
                session
            }
        }
        repository.saveActiveEmergencySession(incidentId, triggeredSession)

        val autoProtectionSession = GuardStateMachine.reduce(
            triggeredSession,
            EmergencyInput.AutoProtectionStarted(triggeredAt)
        )
        repository.saveActiveEmergencySession(incidentId, autoProtectionSession)
        onEmergencyReady(incidentId)

        supervisorScope {
            launch {
                if (!state.demoMode && (audioPermissionGranted || trackingToken != null)) {
                    runCatching {
                        KavalForegroundService.start(
                            context = app,
                            incidentId = incidentId,
                            trackingToken = trackingToken,
                            displayName = state.profile.name,
                            recordAudio = audioPermissionGranted
                        )
                    }
                }
            }
            launch {
                if (!state.demoMode && smsPermissionGranted && contacts.isNotEmpty()) {
                    runCatching { sendMultipartSms(incidentId, contacts, message, MESSAGE_TYPE) }
                }
            }
            launch {
                if (!state.demoMode) {
                    runCatching { locationTracker.refreshLocation() }
                    val resolved = locationTracker.state.value.location
                    val now = System.currentTimeMillis()
                    // The fix can take half a minute. By then the user may have
                    // answered GUARD or ended SOS, and neither may be undone.
                    val stillActive = repository.updateActiveEmergencySession(
                        incidentId,
                        now,
                        EmergencyInput.LocationUpdated(
                            resolved?.toEmergencyLocation(isLastKnown = false, nowMillis = now)
                                ?: EmergencyLocation.unavailable(),
                            now
                        )
                    )
                    val sentWithoutFreshLocation = location == null || EmergencySms.isStale(location, triggeredAt)
                    val hasFreshLocation = resolved != null && !EmergencySms.isStale(resolved, now)
                    if (stillActive && sentWithoutFreshLocation && hasFreshLocation && smsPermissionGranted && contacts.isNotEmpty()) {
                        sendGuardianUpdate(state, "LOCATION_UPDATE", LOCATION_UPDATE_TEXT)
                    }
                }
            }
        }
    }

    /** Sends the SOS message of [incidentId] once the user has granted SMS permission during the emergency. */
    fun sendSosSms(state: KavalUiState, incidentId: Long) = viewModelScope.launch {
        if (!repository.isEmergencyActive(incidentId)) return@launch
        // Read from storage: Android may have recreated the app behind its own
        // permission dialog, and then the screen state is not loaded yet.
        val incident = repository.alerts.first().firstOrNull { it.id == incidentId } ?: return@launch
        val contacts = repository.contacts.first().smsReady()
        if (incident.isDemo || contacts.isEmpty()) return@launch
        val message = incident.message
        // Also guards against sending the same SOS twice.
        if (!repository.markSmsPermissionGranted(incidentId)) return@launch
        sendMultipartSms(incidentId, contacts, message, MESSAGE_TYPE)

        // The text dates from the moment SOS started; a fix may have come since.
        val location = locationTracker.state.value.location
        if (location != null && !message.contains(location.mapsLink) && !EmergencySms.isStale(location, System.currentTimeMillis())) {
            sendGuardianUpdate(state, "LOCATION_UPDATE", LOCATION_UPDATE_TEXT)
        }
    }

    /** Adds the audio recording once the user has granted the microphone during the emergency. */
    fun startAudioEvidence(state: KavalUiState, incidentId: Long) = viewModelScope.launch {
        if (state.demoMode || !repository.isEmergencyActive(incidentId)) return@launch
        runCatching {
            KavalForegroundService.start(
                context = app,
                incidentId = incidentId,
                trackingToken = null,
                displayName = state.profile.name,
                recordAudio = true
            )
        }
    }

    suspend fun isEmergencyActive(incidentId: Long): Boolean = repository.isEmergencyActive(incidentId)

    /**
     * After the app was killed and reopened, returns the emergency that is
     * still open and picks up its live tracking again.
     */
    suspend fun resumeActiveEmergency(): Long? {
        val recovered = repository.recoverActiveEmergencySession(System.currentTimeMillis())
            as? EmergencySessionRecoveryResult.Recovered ?: return null
        val token = trackingClient.activeTrackingToken()
        if (token != null && locationTracker.hasPermission()) {
            runCatching {
                KavalForegroundService.start(
                    context = app,
                    incidentId = recovered.incidentId,
                    trackingToken = token,
                    displayName = repository.profile.first().name,
                    recordAudio = false
                )
            }
        }
        return recovered.incidentId
    }

    fun sendGuardianUpdate(
        state: KavalUiState,
        messageType: String,
        update: String
    ) = viewModelScope.launch {
        val contacts = state.contacts.smsReady()
        if (state.demoMode || contacts.isEmpty()) return@launch

        // A guardian update is worth more than a perfect fix: refreshing can take
        // half a minute, and the last known position is available at once.
        withTimeoutOrNull(UPDATE_LOCATION_WAIT_MS) { locationTracker.refreshLocation() }
        val location = locationTracker.state.value.location
        val now = System.currentTimeMillis()
        val message = EmergencySms.updateMessage(
            profile = state.profile,
            update = update,
            location = location,
            trackingUrl = trackingClient.activeTrackingToken()
                // Only link to a session the server has confirmed.
                ?.takeIf { TrackingUploadStatus.state.value.lastSuccessAtMillis != null }
                ?.let(trackingClient::trackingUrl),
            nowMillis = now
        )
        val incidentId = repository.saveAlert(
            EmergencyAlert(
                type = messageType,
                title = messageType.replace('_', ' '),
                message = message,
                timestamp = now,
                // The safe message, and any update that finishes after it, belongs to a closed incident.
                status = if (messageType == SAFE_MESSAGE_TYPE || !repository.hasActiveEmergency()) "Completed" else "Active",
                locationLabel = if (location != null) "Location attached" else "Location unavailable",
                contactsNotified = 0,
                isDemo = false,
                locationStatus = if (location != null) "attached" else "unavailable",
                mapsLink = location?.mapsLink,
                smsStatus = "queued",
                contactsAttempted = contacts.size,
                permissionStatus = "granted"
            )
        )
        sendMultipartSms(incidentId, contacts, message, messageType)
    }

    fun completeTrackingSession() = viewModelScope.launch {
        trackingClient.completeActiveSession()
    }

    private suspend fun sendMultipartSms(
        incidentId: Long,
        contacts: List<Pair<TrustedContact, String>>,
        message: String,
        messageType: String
    ) {
        val subscriptionId = SubscriptionManager.getDefaultSmsSubscriptionId()
        @Suppress("DEPRECATION")
        val smsManager = if (subscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        } else {
            SmsManager.getDefault()
        }
        val parts = smsManager.divideMessage(message)
        repository.initializeSmsDeliveries(
            incidentId = incidentId,
            contacts = contacts,
            messageType = messageType,
            subscriptionId = subscriptionId,
            partCount = parts.size
        )

        contacts.forEach { (contact, normalizedPhone) ->
            try {
                val sentIntents = ArrayList<PendingIntent>(parts.size)
                val deliveredIntents = ArrayList<PendingIntent>(parts.size)
                parts.indices.forEach { partIndex ->
                    sentIntents += statusPendingIntent(
                        action = SmsDeliveryStatusReceiver.ACTION_SMS_SENT,
                        incidentId = incidentId,
                        contactId = contact.id,
                        messageType = messageType,
                        partIndex = partIndex,
                        partCount = parts.size
                    )
                    deliveredIntents += statusPendingIntent(
                        action = SmsDeliveryStatusReceiver.ACTION_SMS_DELIVERED,
                        incidentId = incidentId,
                        contactId = contact.id,
                        messageType = messageType,
                        partIndex = partIndex,
                        partCount = parts.size
                    )
                }
                smsManager.sendMultipartTextMessage(
                    normalizedPhone,
                    null,
                    parts,
                    sentIntents,
                    deliveredIntents
                )
            } catch (error: SecurityException) {
                repository.updateSmsSent(
                    incidentId, contact.id, messageType, "FAILED",
                    error.message ?: "SMS permission denied for subscription $subscriptionId", SmsManager.RESULT_ERROR_GENERIC_FAILURE
                )
            } catch (error: RuntimeException) {
                repository.updateSmsSent(
                    incidentId, contact.id, messageType, "FAILED",
                    error.message ?: "SMS send failed for subscription $subscriptionId", SmsManager.RESULT_ERROR_GENERIC_FAILURE
                )
            }
        }
    }

    private fun List<TrustedContact>.smsReady(): List<Pair<TrustedContact, String>> =
        mapNotNull { contact ->
            EmergencySms.normalizePhoneNumber(contact.phoneNumber)?.let { contact to it }
        }

    private fun statusPendingIntent(
        action: String,
        incidentId: Long,
        contactId: Long,
        messageType: String,
        partIndex: Int,
        partCount: Int
    ): PendingIntent {
        val intent = Intent(app, SmsDeliveryStatusReceiver::class.java).apply {
            this.action = action
            putExtra(SmsDeliveryStatusReceiver.EXTRA_INCIDENT_ID, incidentId)
            putExtra(SmsDeliveryStatusReceiver.EXTRA_CONTACT_ID, contactId)
            putExtra(SmsDeliveryStatusReceiver.EXTRA_MESSAGE_TYPE, messageType)
            putExtra(SmsDeliveryStatusReceiver.EXTRA_PART_INDEX, partIndex)
            putExtra(SmsDeliveryStatusReceiver.EXTRA_PART_COUNT, partCount)
        }
        // Android adds the carrier's delivery report to the intent when it fires,
        // which an immutable PendingIntent silently drops. The intent names our
        // own unexported receiver, so nothing else can receive or redirect it.
        val mutability = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val requestCode = listOf(action, incidentId, contactId, partIndex).hashCode()
        return PendingIntent.getBroadcast(
            app,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutability
        )
    }

    private fun KavalLocation.toEmergencyLocation(
        isLastKnown: Boolean,
        nowMillis: Long
    ): EmergencyLocation = EmergencyLocation.observed(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        capturedAtMillis = timestampMillis,
        source = if (isLastKnown) {
            com.kaval.app.domain.model.LocationEvidenceSource.CACHED_LAST_KNOWN
        } else {
            com.kaval.app.domain.model.LocationEvidenceSource.DEVICE_FUSED
        },
        isLastKnown = isLastKnown,
        nowMillis = nowMillis
    )

    companion object {
        private const val MESSAGE_TYPE = "SOS"
        private const val LOCATION_UPDATE_TEXT = "Updated emergency location is now available."
        const val SAFE_MESSAGE_TYPE = "I_AM_SAFE"
        private const val UPDATE_LOCATION_WAIT_MS = 5_000L
    }
}
