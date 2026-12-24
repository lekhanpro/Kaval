package com.kaval.app.service

import android.content.pm.ServiceInfo

/** The foreground service types an emergency may claim, given what it really uses. */
internal fun emergencyServiceTypes(shareLocation: Boolean, recordAudio: Boolean): Int {
    var types = 0
    if (shareLocation) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
    if (recordAudio) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
    return types
}

/** 2 s, 4 s, 8 s, then every 15 s for as long as the emergency lasts. */
internal fun sessionRetryDelayMillis(attempt: Int): Long =
    (2_000L shl attempt.coerceIn(0, 3)).coerceAtMost(15_000L)

/** States only what is happening now: a requested session is not a shared location. */
internal fun emergencyNotificationText(
    trackingRequested: Boolean,
    trackingConfirmed: Boolean,
    recording: Boolean
): String {
    val tracking = when {
        !trackingRequested -> null
        trackingConfirmed -> "Live location sharing is on"
        else -> "Connecting live location sharing"
    }
    return listOfNotNull(tracking, "Recording audio on this phone".takeIf { recording })
        .joinToString(". ")
        .ifEmpty { "Open Kaval to continue or end SOS" }
}
