package com.kaval.app.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kaval.app.KavalApplication
import com.kaval.app.data.remote.TrackingUploadStatus
import com.kaval.app.domain.model.ReadinessItem
import com.kaval.app.domain.model.ReadinessPolicy
import com.kaval.app.domain.model.ReadinessState
import com.kaval.app.presentation.readiness.ReadinessSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Owns the home-screen readiness row.
 *
 * Kept separate from [AppViewModel] because readiness is re-evaluated on
 * demand (the user taps the row) rather than continuously — folding it into
 * that view model's `combine` would recompute permission and system-settings
 * lookups on every unrelated state change.
 */
class ReadinessViewModel(application: Application) : AndroidViewModel(application) {
    private val kavalApplication = application as KavalApplication
    private val repository = kavalApplication.repository
    private val locationTracker = kavalApplication.locationTracker
    private val trackingClient = kavalApplication.trackingClient

    private val mutableItems = MutableStateFlow(emptyList<ReadinessItem>())
    val items: StateFlow<List<ReadinessItem>> = mutableItems.asStateFlow()

    private val mutableDialogVisible = MutableStateFlow(false)
    val dialogVisible: StateFlow<Boolean> = mutableDialogVisible.asStateFlow()

    init {
        refresh()
    }

    /** Re-evaluates all four checks. Safe to call repeatedly. */
    fun refresh() = viewModelScope.launch {
        locationTracker.refreshPermissionState()
        mutableItems.value = ReadinessPolicy.evaluate(
            ReadinessSnapshot.capture(
                context = getApplication(),
                nowMillis = System.currentTimeMillis(),
                locationState = locationTracker.state.value,
                contacts = repository.contacts.first(),
                alerts = repository.alerts.first(),
                trackingUploadState = TrackingUploadStatus.state.value,
                guardianWebConfigured = trackingClient.isGuardianWebConfigured
            )
        )
    }

    /** Row tap: re-check first so the dialog never reports stale results. */
    fun checkStatus() = viewModelScope.launch {
        refresh().join()
        mutableDialogVisible.value = true
    }

    fun dismissDialog() {
        mutableDialogVisible.value = false
    }
}

/** The problems to list, in display order. Empty means everything passed. */
fun List<ReadinessItem>.needingAttention(): List<ReadinessItem> =
    filter { it.state != ReadinessState.READY }
