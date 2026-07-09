package com.kaval.app.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kaval.app.KavalApplication
import com.kaval.app.data.remote.TrackingUploadState
import com.kaval.app.data.remote.TrackingUploadStatus
import com.kaval.app.data.remote.RouteEtaClient
import com.kaval.app.domain.model.AppearanceSettings
import com.kaval.app.domain.model.EmergencyAlert
import com.kaval.app.domain.model.KavalLocationState
import com.kaval.app.domain.model.LocationStatus
import com.kaval.app.domain.model.SafetyStatus
import com.kaval.app.domain.model.TrustedContact
import com.kaval.app.domain.model.UserProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class KavalUiState(
    val contacts: List<TrustedContact> = emptyList(),
    val alerts: List<EmergencyAlert> = emptyList(),
    val demoMode: Boolean = true,
    val audioEvidenceEnabled: Boolean = true,
    val profile: UserProfile = UserProfile(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val safetyStatus: SafetyStatus = SafetyStatus(),
    val emergencyMessage: String = "",
    val locationState: KavalLocationState = KavalLocationState(),
    val trackingUploadState: TrackingUploadState = TrackingUploadState(),
    val logRetentionDays: Int = 28,
    val guardianModeActive: Boolean = false,
    val passiveSafetyActive: Boolean = false,
    val journeyActive: Boolean = false,
    val journeyPhase: String = "Before",
    val journeyStatus: String = "No journey active",
    val destinationName: String = "",
    val destinationLatitude: Double? = null,
    val destinationLongitude: Double? = null,
    val destinationDistanceKm: Double? = null,
    val destinationEtaMinutes: Int? = null,
    val destinationEtaSource: String = "No route selected",
    val destinationEtaLoading: Boolean = false,
    val destinationEtaError: String? = null,
    val destinationEtaApproximate: Boolean = true
)

private data class SafetyModes(
    val guardianModeActive: Boolean = false,
    val passiveSafetyActive: Boolean = false,
    val journeyActive: Boolean = false,
    val journeyPhase: String = "Before",
    val journeyStatus: String = "No journey active",
    val destinationName: String = "",
    val destinationLatitude: Double? = null,
    val destinationLongitude: Double? = null
)

private data class RouteEtaUiState(
    val distanceKm: Double? = null,
    val etaMinutes: Int? = null,
    val source: String = "No route selected",
    val loading: Boolean = false,
    val error: String? = null,
    val approximate: Boolean = true
)

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val kavalApplication = application as KavalApplication
    private val repository = kavalApplication.repository
    private val locationTracker = kavalApplication.locationTracker
    private val routeEtaClient = RouteEtaClient(application)
    private val safetyModes = MutableStateFlow(SafetyModes())
    private val routeEta = MutableStateFlow(RouteEtaUiState())

    private val appearanceRetentionAndAudio = combine(
        repository.appearance,
        repository.logRetentionDays,
        repository.audioEvidenceEnabled
    ) { appearance, retentionDays, audioEvidenceEnabled ->
        Triple(appearance, retentionDays, audioEvidenceEnabled)
    }

    private val persistedState = combine(
        repository.contacts,
        repository.alerts,
        repository.demoMode,
        repository.profile,
        appearanceRetentionAndAudio
    ) { contacts, alerts, demoMode, profile, settings ->
        val (appearance, retentionDays, audioEvidenceEnabled) = settings
        val locationSharing = alerts.firstOrNull()?.status == "Active"
        KavalUiState(
            contacts = contacts,
            alerts = alerts,
            demoMode = demoMode,
            audioEvidenceEnabled = audioEvidenceEnabled,
            profile = profile,
            appearance = appearance,
            logRetentionDays = retentionDays,
            safetyStatus = SafetyStatus(
                status = if (locationSharing) "Emergency mode active" else "You are currently safe",
                locationSharingActive = locationSharing,
                riskLevel = if (locationSharing) "Tracking Active" else "Safe Zone"
            ),
            emergencyMessage = buildEmergencyMessage(profile)
        )
    }

    val uiState: StateFlow<KavalUiState> = combine(
        persistedState,
        safetyModes,
        locationTracker.state,
        TrackingUploadStatus.state,
        routeEta
    ) { state, modes, locationState, trackingUploadState, route ->
        val approximateDistance = calculateApproxDistanceKm(
            locationState.location?.latitude,
            locationState.location?.longitude,
            modes.destinationLatitude,
            modes.destinationLongitude
        )
        val approximateEta = calculateApproxEtaMinutes(approximateDistance)
        state.copy(
            locationState = locationState,
            trackingUploadState = trackingUploadState,
            guardianModeActive = modes.guardianModeActive,
            passiveSafetyActive = modes.passiveSafetyActive,
            journeyActive = modes.journeyActive,
            journeyPhase = modes.journeyPhase,
            journeyStatus = modes.journeyStatus,
            destinationName = modes.destinationName,
            destinationLatitude = modes.destinationLatitude,
            destinationLongitude = modes.destinationLongitude,
            destinationDistanceKm = route.distanceKm ?: approximateDistance,
            destinationEtaMinutes = route.etaMinutes ?: approximateEta,
            destinationEtaSource = route.source.takeIf { route.distanceKm != null }
                ?: if (approximateDistance != null) "Approximate straight-line fallback" else "No route selected",
            destinationEtaLoading = route.loading,
            destinationEtaError = route.error,
            destinationEtaApproximate = route.distanceKm == null || route.approximate
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KavalUiState())

    init {
        locationTracker.refreshPermissionState()
    }

    fun refreshLocationPermission() {
        locationTracker.refreshPermissionState()
    }

    fun refreshLocation() = viewModelScope.launch {
        locationTracker.refreshLocation()
    }

    fun saveContact(contact: TrustedContact) = viewModelScope.launch {
        repository.saveContact(contact)
    }

    fun deleteContact(contact: TrustedContact) = viewModelScope.launch {
        repository.deleteContact(contact)
    }

    fun stopEmergency() = viewModelScope.launch {
        val state = uiState.value
        val location = state.locationState.location
        repository.saveAlert(
            EmergencyAlert(
                type = "Emergency Mode",
                timestamp = System.currentTimeMillis(),
                status = "Completed",
                locationLabel = if (location != null) "Location attached" else "Location unavailable",
                contactsNotified = state.contacts.size,
                isDemo = state.demoMode,
                locationStatus = if (location != null) "attached" else "unavailable",
                mapsLink = location?.mapsLink
            )
        )
    }

    fun setDemoMode(enabled: Boolean) = viewModelScope.launch {
        repository.setDemoMode(enabled)
    }

    fun setAudioEvidenceEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setAudioEvidenceEnabled(enabled)
    }

    fun setLogRetentionDays(days: Int) = viewModelScope.launch {
        repository.setLogRetentionDays(days)
    }

    fun saveProfile(profile: UserProfile) = viewModelScope.launch {
        repository.saveProfile(profile)
    }

    fun saveAppearance(settings: AppearanceSettings) = viewModelScope.launch {
        repository.saveAppearance(settings)
    }

    fun clearInactiveLogs() = viewModelScope.launch {
        repository.clearInactiveLogs()
    }

    fun setGuardianMode(enabled: Boolean) {
        val current = safetyModes.value
        safetyModes.value = current.copy(
            guardianModeActive = enabled,
            passiveSafetyActive = if (enabled) true else current.passiveSafetyActive,
            journeyStatus = if (enabled) "Guardian is watching your route" else if (current.journeyActive) current.journeyStatus else "No journey active"
        )
    }

    fun setPassiveSafety(enabled: Boolean) {
        val current = safetyModes.value
        safetyModes.value = current.copy(
            passiveSafetyActive = enabled,
            journeyStatus = if (enabled && !current.journeyActive) {
                "Passive monitoring active"
            } else if (!enabled && !current.journeyActive) {
                "No journey active"
            } else {
                current.journeyStatus
            }
        )
    }

    fun startJourney() {
        safetyModes.value = safetyModes.value.copy(
            journeyActive = true,
            journeyPhase = "During",
            journeyStatus = safetyModes.value.destinationName.takeIf { it.isNotBlank() }
                ?.let { "Journey active toward $it" } ?: "Journey active",
            guardianModeActive = true,
            passiveSafetyActive = true
        )
    }

    fun setDestination(name: String, latitude: Double?, longitude: Double?) {
        safetyModes.value = safetyModes.value.copy(
            destinationName = name,
            destinationLatitude = latitude,
            destinationLongitude = longitude,
            journeyStatus = if (name.isBlank()) "No destination selected" else "Destination selected: $name"
        )
        refreshRouteEtaFor(name, latitude, longitude)
    }

    fun refreshRouteEta() = viewModelScope.launch {
        val state = uiState.value
        refreshRouteEtaFor(state.destinationName, state.destinationLatitude, state.destinationLongitude)
    }

    private fun refreshRouteEtaFor(
        destinationName: String,
        endLatitude: Double?,
        endLongitude: Double?
    ) = viewModelScope.launch {
        val state = uiState.value
        val location = state.locationState.location
        if (location == null || endLatitude == null || endLongitude == null) {
            routeEta.value = RouteEtaUiState(
                source = "Approximate straight-line fallback",
                error = "Live GPS and destination coordinates are required for route ETA."
            )
            return@launch
        }

        routeEta.value = routeEta.value.copy(loading = true, error = null)
        routeEtaClient.fetchEta(
            destinationName = destinationName,
            startLatitude = location.latitude,
            startLongitude = location.longitude,
            endLatitude = endLatitude,
            endLongitude = endLongitude
        ).onSuccess { result ->
            routeEta.value = RouteEtaUiState(
                distanceKm = result.distanceKm,
                etaMinutes = result.etaMinutes,
                source = result.source,
                approximate = result.approximate
            )
        }.onFailure { error ->
            routeEta.value = RouteEtaUiState(
                source = "Approximate straight-line fallback",
                error = error.message ?: "Route ETA unavailable",
                approximate = true
            )
        }
    }

    fun markBoarded() {
        safetyModes.value = safetyModes.value.copy(
            journeyActive = true,
            journeyPhase = "During",
            journeyStatus = "I've boarded - guardian update queued",
            guardianModeActive = true
        )
    }

    fun markReached() {
        safetyModes.value = safetyModes.value.copy(
            journeyActive = false,
            journeyPhase = "After",
            journeyStatus = "Arrived safely - guardian anxiety cleared",
            guardianModeActive = false
        )
    }
}

private fun calculateApproxDistanceKm(
    startLatitude: Double?,
    startLongitude: Double?,
    endLatitude: Double?,
    endLongitude: Double?
): Double? {
    if (startLatitude == null || startLongitude == null || endLatitude == null || endLongitude == null) return null
    val results = FloatArray(1)
    android.location.Location.distanceBetween(startLatitude, startLongitude, endLatitude, endLongitude, results)
    return results.first().toDouble() / 1000.0
}

private fun calculateApproxEtaMinutes(distanceKm: Double?): Int? {
    if (distanceKm == null) return null
    return kotlin.math.ceil((distanceKm / 25.0) * 60.0).toInt().coerceAtLeast(1)
}

private fun buildEmergencyMessage(profile: UserProfile): String {
    return """
        Emergency Alert from ${profile.name}.

        ${profile.emergencyNote}

        Location:
        Latest verified GPS location is attached when available.

        Time:
        Current device time

        Battery:
        82%

        Sent via Kaval.
    """.trimIndent()
}
