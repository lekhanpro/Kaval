package com.kaval.app.presentation

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.kaval.app.KavalApplication
import com.kaval.app.data.repository.KavalRepository
import com.kaval.app.domain.model.AlertDeliveryStatus
import com.kaval.app.domain.model.EmergencyAlert
import com.kaval.app.domain.model.EmergencyInput
import com.kaval.app.domain.model.EmergencyLocationStatus
import com.kaval.app.domain.model.ImmediateNeed
import com.kaval.app.domain.model.IncidentLifecycle
import com.kaval.app.domain.model.InteractionMode
import com.kaval.app.domain.model.KavalLocation
import com.kaval.app.domain.model.KavalLocationState
import com.kaval.app.domain.model.LocationPermissionLevel
import com.kaval.app.domain.model.LocationStatus
import com.kaval.app.domain.model.PassiveModeReason
import com.kaval.app.domain.model.RiskLevel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Stage 7: ViewModel Tests for Interaction Capability Assessment
 * 
 * Tests:
 * - Timer countdown
 * - Timeout dispatch
 * - State persistence across configuration changes
 * - Interaction selection
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EmergencyFlowViewModelTest {

    private lateinit var application: Application
    private lateinit var repository: KavalRepository
    private lateinit var savedStateHandle: SavedStateHandle
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        
        repository = mockk(relaxed = true)
        application = mockk<KavalApplication>(relaxed = true)
        every { (application as KavalApplication).repository } returns repository
        
        savedStateHandle = SavedStateHandle()
    }

    @Test
    fun viewModelStartsWithAutoProtectionSession() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        val state = viewModel.state.value
        
        assertEquals(IncidentLifecycle.AUTO_PROTECTION, state.session.lifecycle)
        assertEquals(InteractionMode.UNKNOWN, state.session.interactionMode)
        assertEquals(15, state.responseSeconds)
    }

    @Test
    fun selectInteractionFullModeSetsState() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        viewModel.selectInteraction(InteractionMode.FULL)
        
        val state = viewModel.state.value.session
        assertEquals(InteractionMode.FULL, state.interactionMode)
        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
        assertEquals(true, state.voiceOutputAllowed)
    }

    @Test
    fun selectInteractionDiscreetModeSetsState() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        viewModel.selectInteraction(InteractionMode.DISCREET)
        
        val state = viewModel.state.value.session
        assertEquals(InteractionMode.DISCREET, state.interactionMode)
        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
        assertEquals(false, state.voiceOutputAllowed)
    }

    @Test
    fun selectInteractionSilentPassiveModeSetsState() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        viewModel.selectInteraction(InteractionMode.SILENT_PASSIVE)
        
        val state = viewModel.state.value.session
        assertEquals(InteractionMode.SILENT_PASSIVE, state.interactionMode)
        assertEquals(IncidentLifecycle.ACTIVE, state.lifecycle)
        assertEquals(false, state.voiceOutputAllowed)
        assertEquals(PassiveModeReason.USER_SELECTED_SILENCE, state.passiveModeReason)
    }

    @Test
    fun selectInteractionCancelsResponseTimer() = runTest {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        advanceTimeBy(5_000L)
        testDispatcher.scheduler.runCurrent()
        
        viewModel.selectInteraction(InteractionMode.DISCREET)
        
        advanceTimeBy(20_000L)
        testDispatcher.scheduler.runCurrent()
        
        // Timer should have stopped, not dispatched timeout
        val state = viewModel.state.value.session
        assertEquals(InteractionMode.DISCREET, state.interactionMode)
    }

    @Test
    fun sessionIdIsPersistedInSavedStateHandle() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        val sessionId = viewModel.state.value.session.sessionId
        
        assertNotNull(savedStateHandle.get<String>("guard_session_id"))
        assertEquals(sessionId, savedStateHandle.get<String>("guard_session_id"))
    }

    @Test
    fun lifecycleIsPersistedInSavedStateHandle() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        viewModel.selectInteraction(InteractionMode.FULL)
        
        assertEquals("ACTIVE", savedStateHandle.get<String>("guard_lifecycle"))
    }

    @Test
    fun interactionModeIsPersistedInSavedStateHandle() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        viewModel.selectInteraction(InteractionMode.DISCREET)
        
        assertEquals("DISCREET", savedStateHandle.get<String>("guard_interaction"))
    }

    @Test
    fun riskLevelIsPersistedInSavedStateHandle() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        assertEquals("HIGH", savedStateHandle.get<String>("guard_risk"))
    }

    @Test
    fun createdTimestampIsPersistedInSavedStateHandle() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        val createdAt = savedStateHandle.get<Long>("guard_created_at")
        assertNotNull(createdAt)
        assert(createdAt!! > 0L)
    }

    @Test
    fun sessionIsRestoredFromSavedStateHandle() {
        // First ViewModel creates session
        val viewModel1 = EmergencyFlowViewModel(application, savedStateHandle)
        val sessionId = viewModel1.state.value.session.sessionId
        
        viewModel1.selectInteraction(InteractionMode.DISCREET)
        
        // Second ViewModel restores from same SavedStateHandle (simulates config change)
        val viewModel2 = EmergencyFlowViewModel(application, savedStateHandle)
        
        assertEquals(sessionId, viewModel2.state.value.session.sessionId)
        assertEquals(InteractionMode.DISCREET, viewModel2.state.value.session.interactionMode)
    }

    @Test
    fun cannotRespondSafelySetsStateToSilentPassive() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        viewModel.cannotRespondSafely()
        
        val state = viewModel.state.value.session
        assertEquals(InteractionMode.SILENT_PASSIVE, state.interactionMode)
        assertEquals(PassiveModeReason.USER_CANNOT_RESPOND, state.passiveModeReason)
        assertEquals(RiskLevel.CRITICAL, state.riskLevel)
    }

    @Test
    fun interactionPromptTimestampIsRecordedInAutoProtection() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        val state = viewModel.state.value.session
        
        assertNotNull(state.interactionPromptPresentedAtMillis)
        assert(state.interactionPromptPresentedAtMillis!! > 0L)
    }

    @Test
    fun lastUserInteractionIsRecordedOnSelection() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        val beforeSelection = viewModel.state.value.session.lastUserInteractionAtMillis
        assertNull(beforeSelection)
        
        viewModel.selectInteraction(InteractionMode.FULL)
        
        val afterSelection = viewModel.state.value.session.lastUserInteractionAtMillis
        assertNotNull(afterSelection)
        assert(afterSelection!! > 0L)
    }

    @Test
    fun noResponseAfterTimeoutDispatchesTimeoutEvent() = runTest {
        // Drive the ViewModel clock from virtual test time so reducer deadlines
        // line up with advanceTimeBy instead of wall-clock time.
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle) {
            testDispatcher.scheduler.currentTime
        }

        // Advance time past the 15 second timeout
        advanceTimeBy(16_000L)
        testDispatcher.scheduler.runCurrent()
        
        val state = viewModel.state.value
        assertEquals(0, state.responseSeconds)
        
        // Verify the session transitioned due to timeout
        assertEquals(InteractionMode.SILENT_PASSIVE, state.session.interactionMode)
        assertEquals(PassiveModeReason.INACTIVITY_TIMEOUT, state.session.passiveModeReason)
    }

    @Test
    fun responseTimerCountsDownEachSecond() = runTest {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        assertEquals(15, viewModel.state.value.responseSeconds)
        
        advanceTimeBy(1_000L)
        testDispatcher.scheduler.runCurrent()
        assertEquals(14, viewModel.state.value.responseSeconds)
        
        advanceTimeBy(1_000L)
        testDispatcher.scheduler.runCurrent()
        assertEquals(13, viewModel.state.value.responseSeconds)
        
        advanceTimeBy(5_000L)
        testDispatcher.scheduler.runCurrent()
        assertEquals(8, viewModel.state.value.responseSeconds)
    }

    @Test
    fun responseTimerStopsAtZero() = runTest {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        
        advanceTimeBy(15_000L)
        testDispatcher.scheduler.runCurrent()
        
        assertEquals(0, viewModel.state.value.responseSeconds)
        
        // Further time should not make it negative
        advanceTimeBy(5_000L)
        testDispatcher.scheduler.runCurrent()
        
        assertEquals(0, viewModel.state.value.responseSeconds)
    }

    @Test
    fun locationIsCurrentOnlyWhileItsFixIsFresh() {
        var clock = 1_000_000L
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle) { clock }
        val fix = KavalLocation(12.5, 77.5, 10f, clock, "test", "link")
        fun statusFor(status: LocationStatus, location: KavalLocation? = fix): EmergencyLocationStatus {
            viewModel.syncFromAppState(
                KavalUiState(locationState = KavalLocationState(location, LocationPermissionLevel.PRECISE, status))
            )
            return viewModel.state.value.session.location.status
        }

        assertEquals(EmergencyLocationStatus.CURRENT, statusFor(LocationStatus.LIVE))
        assertEquals(EmergencyLocationStatus.LAST_KNOWN, statusFor(LocationStatus.WAITING_FOR_GPS))
        assertEquals(EmergencyLocationStatus.LOW_ACCURACY, statusFor(LocationStatus.LIVE, fix.copy(accuracyMeters = 300f)))
        assertEquals(EmergencyLocationStatus.LOW_ACCURACY, statusFor(LocationStatus.APPROXIMATE))
        assertEquals(EmergencyLocationStatus.ACQUIRING, statusFor(LocationStatus.WAITING_FOR_GPS, null))
        assertEquals(EmergencyLocationStatus.UNAVAILABLE, statusFor(LocationStatus.UNAVAILABLE, null))

        clock += 121_000L
        assertEquals(EmergencyLocationStatus.STALE, statusFor(LocationStatus.LIVE))
    }

    @Test
    fun deliveryOfAnEarlierIncidentIsNotClaimedForThisOne() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        val earlier = EmergencyAlert(
            id = 1L,
            type = "SOS",
            timestamp = 1_000L,
            status = "Completed",
            locationLabel = "Location attached",
            contactsNotified = 1,
            isDemo = false,
            smsStatus = "delivered"
        )
        fun statusWith(vararg alerts: EmergencyAlert): AlertDeliveryStatus {
            viewModel.syncFromAppState(KavalUiState(alerts = alerts.toList()), incidentId = 2L)
            return viewModel.state.value.session.communication.guardianAlertStatus
        }

        // The new incident can reach the screen before its own row does.
        assertNotEquals(AlertDeliveryStatus.DELIVERED, statusWith(earlier))
        assertEquals(AlertDeliveryStatus.QUEUED, statusWith(earlier.copy(id = 2L, smsStatus = "queued"), earlier))
    }

    @Test
    fun guardianSummaryIsHandedOutOncePerNeed() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        assertNull(viewModel.takePendingGuardianSummary())

        viewModel.selectNeed(ImmediateNeed.CANNOT_MOVE)
        assertNotNull(viewModel.takePendingGuardianSummary())
        assertNull("A recreated screen must not text guardians again", viewModel.takePendingGuardianSummary())

        viewModel.selectNeed(ImmediateNeed.INJURY_HELP)
        assertNotNull(viewModel.takePendingGuardianSummary())
    }

    @Test
    fun releasingTheEndControlEarlyKeepsSosActive() {
        val viewModel = EmergencyFlowViewModel(application, savedStateHandle)
        var closed = false
        viewModel.requestClosure()

        viewModel.startSecureClosureHold { closed = true }
        testDispatcher.scheduler.advanceTimeBy(2_900L)
        viewModel.cancelSecureClosureHold()
        testDispatcher.scheduler.advanceTimeBy(10_000L)
        assertEquals(false, closed)
        assertEquals(IncidentLifecycle.CLOSURE_PENDING, viewModel.state.value.session.lifecycle)

        viewModel.startSecureClosureHold { closed = true }
        testDispatcher.scheduler.advanceTimeBy(3_001L)
        assertEquals(true, closed)
        assertEquals(IncidentLifecycle.CLOSED, viewModel.state.value.session.lifecycle)
    }
}
