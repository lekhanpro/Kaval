package com.kaval.app.domain.model

/**
 * Home-screen SOS readiness.
 *
 * Answers "would an SOS actually get out right now?" for the four things that
 * have to work: location, guardians, live tracking, SMS fallback. Like
 * [EmergencyOutputPolicy] and [GuardianEscalationPolicy] this holds no Android
 * dependencies and reads the clock only through `nowMillis`, so every state is
 * reachable in a unit test.
 *
 * Turning a [ReadinessFix] into an actual Intent is the caller's job — the
 * domain names the remediation, the UI layer knows how to open it.
 */
object ReadinessPolicy {

    /** A location fix older than this no longer proves we can locate the user. */
    const val LOCATION_FRESHNESS_WINDOW_MS: Long = 120_000L

    fun evaluate(input: ReadinessInput): List<ReadinessItem> {
        val location = location(input)
        return listOf(
            location,
            guardians(input),
            liveTracking(input, location.state),
            smsFallback(input)
        )
    }

    fun location(input: ReadinessInput): ReadinessItem {
        val check = ReadinessCheck.LOCATION
        if (input.locationPermissionLevel == LocationPermissionLevel.NONE) {
            return ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "Location permission has not been granted yet.",
                fix = ReadinessFix.APP_PERMISSION_SETTINGS
            )
        }
        if (!input.locationServicesEnabled) {
            return ReadinessItem(
                check = check,
                state = ReadinessState.ATTENTION,
                detail = "Location services are switched off on this device.",
                fix = ReadinessFix.LOCATION_SOURCE_SETTINGS
            )
        }
        val fixAgeMs = input.lastLocationFixAtMillis?.let { input.nowMillis - it }
        if (fixAgeMs == null) {
            return ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "Still waiting for the first location fix.",
                fix = ReadinessFix.LOCATION_SOURCE_SETTINGS
            )
        }
        if (fixAgeMs > LOCATION_FRESHNESS_WINDOW_MS) {
            return ReadinessItem(
                check = check,
                state = ReadinessState.ATTENTION,
                detail = "Last location fix is ${fixAgeMs / 60_000L} min old — we may send a stale position.",
                fix = ReadinessFix.LOCATION_SOURCE_SETTINGS
            )
        }
        return ReadinessItem(
            check = check,
            state = ReadinessState.READY,
            detail = "Live location is available and recent."
        )
    }

    fun guardians(input: ReadinessInput): ReadinessItem {
        val check = ReadinessCheck.GUARDIANS
        if (input.guardianCount == 0) {
            return ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "No trusted contacts added yet, so nobody would be alerted.",
                fix = ReadinessFix.GUARDIAN_SETUP
            )
        }
        return when (input.lastGuardianDeliveryStatus) {
            // An unverified contact is not a proven one — never tested stays UNKNOWN.
            null, AlertDeliveryStatus.NOT_STARTED -> ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "${input.guardianCount} contact(s) added but never tested — send a test alert to confirm.",
                fix = ReadinessFix.SEND_TEST_ALERT
            )
            AlertDeliveryStatus.FAILED -> ReadinessItem(
                check = check,
                state = ReadinessState.ATTENTION,
                detail = "The last guardian alert failed to send.",
                fix = ReadinessFix.SEND_TEST_ALERT
            )
            AlertDeliveryStatus.ACKNOWLEDGED -> ReadinessItem(
                check = check,
                state = ReadinessState.READY,
                detail = "The last alert reached a guardian's phone."
            )
            else -> guardianAwaitingAcknowledgement(input, check)
        }
    }

    /**
     * Live tracking has no independent truth of its own: a healthy tracking
     * endpoint is useless if we cannot locate the user, so Location gates it.
     */
    fun liveTracking(input: ReadinessInput, locationState: ReadinessState): ReadinessItem {
        val check = ReadinessCheck.LIVE_TRACKING
        if (locationState != ReadinessState.READY) {
            return ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "Live tracking needs location first — fix the location check.",
                fix = ReadinessFix.LOCATION_SOURCE_SETTINGS
            )
        }
        return when (input.trackingEndpointHealth) {
            EndpointHealth.NOT_CHECKED -> ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "The guardian tracking page has not been reached this session.",
                fix = ReadinessFix.RETRY_TRACKING_UPLOAD
            )
            EndpointHealth.UNREACHABLE -> ReadinessItem(
                check = check,
                state = ReadinessState.ATTENTION,
                detail = "The guardian tracking page could not be reached — guardians may not see live updates.",
                fix = ReadinessFix.RETRY_TRACKING_UPLOAD
            )
            EndpointHealth.REACHABLE -> ReadinessItem(
                check = check,
                state = ReadinessState.READY,
                detail = "Guardians can follow a live tracking link."
            )
        }
    }

    fun smsFallback(input: ReadinessInput): ReadinessItem {
        val check = ReadinessCheck.SMS_FALLBACK
        if (!input.smsPermissionGranted) {
            return ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "SMS permission has not been granted, so the offline fallback cannot run.",
                fix = ReadinessFix.APP_PERMISSION_SETTINGS
            )
        }
        return when (input.lastSmsOutcome) {
            SmsAttemptOutcome.NONE -> ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "No SMS has been sent yet, so delivery is unproven.",
                fix = ReadinessFix.SEND_TEST_ALERT
            )
            SmsAttemptOutcome.FAILED -> ReadinessItem(
                check = check,
                state = ReadinessState.ATTENTION,
                // No OS screen fixes "no signal" — naming the cause is the fix.
                detail = input.lastSmsFailureReason
                    ?: "The last SMS failed to send (no signal, no SIM, or carrier rejection).",
                fix = ReadinessFix.NONE
            )
            SmsAttemptOutcome.SENT, SmsAttemptOutcome.DELIVERED -> ReadinessItem(
                check = check,
                state = ReadinessState.READY,
                detail = "The last SMS fallback went through."
            )
        }
    }

    private fun guardianAwaitingAcknowledgement(
        input: ReadinessInput,
        check: ReadinessCheck
    ): ReadinessItem {
        val sentAt = input.lastGuardianSendAtMillis
        val overdue = sentAt != null &&
            input.nowMillis - sentAt > GuardianEscalationPolicy.GUARDIAN_RESEND_INTERVAL_MS
        return if (overdue) {
            ReadinessItem(
                check = check,
                state = ReadinessState.ATTENTION,
                detail = "No guardian has acknowledged the last alert.",
                fix = ReadinessFix.SEND_TEST_ALERT
            )
        } else {
            ReadinessItem(
                check = check,
                state = ReadinessState.UNKNOWN,
                detail = "Waiting for a guardian to acknowledge the last alert.",
                fix = ReadinessFix.SEND_TEST_ALERT
            )
        }
    }
}

enum class ReadinessState {
    /** The check ran and passed. */
    READY,

    /** The check ran and found a real problem. */
    ATTENTION,

    /** Not tested yet, or permission not requested — absence of proof, not proof of failure. */
    UNKNOWN
}

enum class ReadinessCheck(val label: String) {
    LOCATION("Location"),
    GUARDIANS("Guardians"),
    LIVE_TRACKING("Tracking"),
    SMS_FALLBACK("SMS")
}

/** Where "Fix now" should send the user. Resolved to an Intent or route by the UI layer. */
enum class ReadinessFix {
    NONE,
    APP_PERMISSION_SETTINGS,
    LOCATION_SOURCE_SETTINGS,
    GUARDIAN_SETUP,
    SEND_TEST_ALERT,
    RETRY_TRACKING_UPLOAD
}

enum class EndpointHealth {
    NOT_CHECKED,
    REACHABLE,
    UNREACHABLE
}

enum class SmsAttemptOutcome {
    NONE,
    SENT,
    DELIVERED,
    FAILED
}

data class ReadinessItem(
    val check: ReadinessCheck,
    val state: ReadinessState,
    val detail: String,
    val fix: ReadinessFix = ReadinessFix.NONE
) {
    val label: String get() = check.label

    /** TalkBack reads this without the user having to open the dialog. */
    val contentDescription: String
        get() = "$label, " + when (state) {
            ReadinessState.READY -> "ready"
            ReadinessState.ATTENTION -> "needs attention"
            ReadinessState.UNKNOWN -> "not checked"
        }
}

/** Everything the four checks need, snapshotted at one instant. */
data class ReadinessInput(
    val nowMillis: Long,
    val locationPermissionLevel: LocationPermissionLevel = LocationPermissionLevel.NONE,
    val locationServicesEnabled: Boolean = false,
    val lastLocationFixAtMillis: Long? = null,
    val guardianCount: Int = 0,
    val lastGuardianDeliveryStatus: AlertDeliveryStatus? = null,
    val lastGuardianSendAtMillis: Long? = null,
    val trackingEndpointHealth: EndpointHealth = EndpointHealth.NOT_CHECKED,
    val smsPermissionGranted: Boolean = false,
    val lastSmsOutcome: SmsAttemptOutcome = SmsAttemptOutcome.NONE,
    val lastSmsFailureReason: String? = null
)
