package com.kaval.app.data.remote

import com.kaval.app.domain.model.EvidencePolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TrackingUploadState(
    val active: Boolean = false,
    val lastSuccessAtMillis: Long? = null,
    val lastFailureAtMillis: Long? = null,
    val failureCount: Int = 0,
    val lastError: String? = null
) {
    val hasRecentFailure: Boolean
        get() = lastFailureAtMillis != null &&
            (lastSuccessAtMillis == null || lastFailureAtMillis > lastSuccessAtMillis)

    /** What the emergency screen may claim. Only a recent confirmed upload is "Updating". */
    fun label(nowMillis: Long): String = when {
        !active -> "Off or unavailable"
        hasRecentFailure -> "Not reaching guardians"
        lastSuccessAtMillis == null -> "Connecting"
        // The guardian page calls a position of this age stale as well.
        nowMillis - lastSuccessAtMillis > EvidencePolicy.Default.locationFreshnessThresholdMillis -> "No recent update"
        else -> "Updating"
    }
}

object TrackingUploadStatus {
    private val mutableState = MutableStateFlow(TrackingUploadState())
    val state: StateFlow<TrackingUploadState> = mutableState.asStateFlow()

    fun markStarting() {
        mutableState.value = TrackingUploadState(active = true)
    }

    fun markSuccess(atMillis: Long = System.currentTimeMillis()) {
        mutableState.value = mutableState.value.copy(
            active = true,
            lastSuccessAtMillis = atMillis,
            lastError = null
        )
    }

    fun markFailure(error: Throwable, atMillis: Long = System.currentTimeMillis()) {
        val current = mutableState.value
        mutableState.value = current.copy(
            active = true,
            lastFailureAtMillis = atMillis,
            failureCount = current.failureCount + 1,
            lastError = error.message?.take(96) ?: error::class.java.simpleName
        )
    }

    fun markStopped() {
        mutableState.value = TrackingUploadState()
    }
}
