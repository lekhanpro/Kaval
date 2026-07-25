package com.kaval.app.presentation.readiness

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.kaval.app.data.remote.TrackingUploadState
import com.kaval.app.domain.model.AlertDeliveryStatus
import com.kaval.app.domain.model.EmergencyAlert
import com.kaval.app.domain.model.EndpointHealth
import com.kaval.app.domain.model.KavalLocationState
import com.kaval.app.domain.model.ReadinessInput
import com.kaval.app.domain.model.SmsAttemptOutcome
import com.kaval.app.domain.model.TrustedContact

/**
 * Turns live app state into the flat [ReadinessInput] the domain policy reads.
 *
 * Everything Android-specific about readiness — permission checks, the system
 * location toggle — lives here, so `ReadinessPolicy` stays a pure function.
 */
object ReadinessSnapshot {

    fun capture(
        context: Context,
        nowMillis: Long,
        locationState: KavalLocationState,
        contacts: List<TrustedContact>,
        alerts: List<EmergencyAlert>,
        trackingUploadState: TrackingUploadState,
        guardianWebConfigured: Boolean
    ): ReadinessInput {
        // Demo alerts prove nothing about real delivery, so they are ignored.
        val lastRealAlert = alerts.firstOrNull { !it.isDemo }
        return ReadinessInput(
            nowMillis = nowMillis,
            locationPermissionLevel = locationState.permissionLevel,
            locationServicesEnabled = context.locationServicesEnabled(),
            lastLocationFixAtMillis = locationState.location?.timestampMillis,
            guardianCount = contacts.size,
            lastGuardianDeliveryStatus = lastRealAlert?.guardianDeliveryStatus(),
            lastGuardianSendAtMillis = lastRealAlert?.timestamp,
            trackingEndpointHealth = trackingUploadState.endpointHealth(guardianWebConfigured),
            smsPermissionGranted = context.granted(Manifest.permission.SEND_SMS),
            lastSmsOutcome = lastRealAlert.smsOutcome(),
            lastSmsFailureReason = lastRealAlert?.failureReason()
        )
    }

    private fun Context.granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun Context.locationServicesEnabled(): Boolean {
        val manager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(manager)
    }

    /**
     * A guardian counts as acknowledged only when a contact confirmed delivery;
     * SMS has no read receipt, so DELIVERED is as far as we can honestly claim.
     */
    private fun EmergencyAlert.guardianDeliveryStatus(): AlertDeliveryStatus? = when {
        contactStatuses.isEmpty() && sentCount == 0 && failedCount == 0 -> null
        deliveredCount > 0 -> AlertDeliveryStatus.ACKNOWLEDGED
        sentCount > 0 -> AlertDeliveryStatus.SENT
        failedCount > 0 -> AlertDeliveryStatus.FAILED
        else -> null
    }

    private fun EmergencyAlert?.smsOutcome(): SmsAttemptOutcome = when {
        this == null -> SmsAttemptOutcome.NONE
        deliveredCount > 0 -> SmsAttemptOutcome.DELIVERED
        sentCount > 0 -> SmsAttemptOutcome.SENT
        failedCount > 0 -> SmsAttemptOutcome.FAILED
        else -> SmsAttemptOutcome.NONE
    }

    private fun EmergencyAlert.failureReason(): String? = errorReason
        ?: contactStatuses.firstNotNullOfOrNull { it.failureReason }

    private fun TrackingUploadState.endpointHealth(configured: Boolean): EndpointHealth = when {
        !configured -> EndpointHealth.NOT_CHECKED
        hasRecentFailure -> EndpointHealth.UNREACHABLE
        lastSuccessAtMillis != null -> EndpointHealth.REACHABLE
        else -> EndpointHealth.NOT_CHECKED
    }
}
