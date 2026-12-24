package com.kaval.app.domain.model

data class KavalLocation(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val timestampMillis: Long,
    val providerStatus: String?,
    val mapsLink: String
)

enum class LocationPermissionLevel {
    NONE,
    APPROXIMATE,
    PRECISE
}

enum class LocationStatus {
    PERMISSION_NEEDED,
    WAITING_FOR_GPS,
    LIVE,
    APPROXIMATE,
    STALE,
    UNAVAILABLE
}

data class KavalLocationState(
    val location: KavalLocation? = null,
    val permissionLevel: LocationPermissionLevel = LocationPermissionLevel.NONE,
    val status: LocationStatus = LocationStatus.PERMISSION_NEEDED,
    val message: String = "Location permission is needed for live safety features."
)

data class UserProfile(
    val name: String = "Kaval User",
    val phoneNumber: String = "",
    val emergencyNote: String = "I may be in danger. Please check on me immediately.",
    val bloodGroup: String? = null,
    val allergies: String? = null,
    val medicalConditions: String? = null,
    val currentMedication: String? = null,
    val medicalNote: String? = null,
    val doctorContact: String? = null,
    val diabetesOrOtherCondition: String? = null
)

data class TrustedContact(
    val id: Long = 0,
    val name: String,
    val phoneNumber: String,
    val relationship: String,
    val isPrimary: Boolean
)

data class EmergencyAlert(
    val id: Long = 0,
    val type: String,
    val timestamp: Long,
    val title: String = type,
    val message: String = "",
    val status: String,
    val locationLabel: String,
    val contactsNotified: Int,
    val isDemo: Boolean,
    val locationStatus: String = "unavailable",
    val mapsLink: String? = null,
    val audioFilePath: String? = null,
    val smsStatus: String = "queued",
    val sentCount: Int = 0,
    val deliveredCount: Int = 0,
    val failedCount: Int = 0,
    val contactsAttempted: Int = 0,
    val permissionStatus: String = "unknown",
    val errorReason: String? = null,
    val contactStatuses: List<SmsContactStatus> = emptyList()
)

data class SmsContactStatus(
    val contactId: Long,
    val contactName: String,
    val phoneNumber: String,
    val messageType: String,
    val sentStatus: String,
    val deliveryStatus: String,
    val sentAtEpochMillis: Long?,
    val deliveredAtEpochMillis: Long?,
    val failureReason: String?,
    val resultCode: Int?,
    val diagnosticText: String? = null
) {
    val displayStatus: String
        get() = when {
            sentStatus == "FAILED" -> "FAILED"
            deliveryStatus == "DELIVERED" -> "DELIVERED"
            deliveryStatus == "NOT_DELIVERED" -> "NOT DELIVERED"
            sentStatus == "SENT" && deliveryStatus == "DELIVERY_UNKNOWN" -> "DELIVERY UNKNOWN"
            sentStatus == "SENT" -> "SENT"
            else -> "PENDING"
        }
}

data class AppearanceSettings(
    val themeMode: String = "System Default",
    val visualStyle: String = "Calm Tone Theme",
    val sosButtonStyle: String = "Comfortable",
    val colorIntensity: String = "Balanced",
    val motionLevel: String = "Standard Motion",
    val textSize: String = "Standard"
)

data class SafetyStatus(
    val status: String = "You are currently safe",
    val locationSharingActive: Boolean = false,
    val riskLevel: String = "Safe Zone"
)
