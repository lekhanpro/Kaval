package com.kaval.app.presentation

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.kaval.app.KavalApplication
import com.kaval.app.data.repository.KavalRepository
import com.kaval.app.domain.model.EmergencyInput
import com.kaval.app.domain.model.IncidentLifecycle
import com.kaval.app.domain.model.InteractionMode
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
}
