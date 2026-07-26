package com.kaval.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stage 10: deterministic ESCAPE guidance progression.
 *
 * Covers the happy-path escape sequence, the cannot-do branch, the
 * danger-worsening branch, and the one-instruction-per-step invariant.
 */
class EscapeGuidanceTest {
    private fun triggered(time: Long = 1_000L): EmergencySessionState =
        GuardStateMachine.reduce(
            GuardStateMachine.reduce(
                EmergencySessionState(),
                EmergencyInput.SosTriggered(TriggerMethod.EMERGENCY_SOS, time)
            ),
            EmergencyInput.AutoProtectionStarted(time)
        )

    /** Session in ESCAPE with every gating hazard answered NO. */
    private fun escapeReady(): EmergencySessionState {
        var state = GuardStateMachine.reduce(
            triggered(),
            EmergencyInput.InteractionSelected(InteractionMode.FULL, 2_000L)
        )
        state = GuardStateMachine.reduce(
            state,
            EmergencyInput.ImmediateNeedSelected(ImmediateNeed.MOVE_AWAY, 3_000L)
        )
        var time = 4_000L
        while (state.currentPromptId?.startsWith("hazard_") == true) {
            val hazard = HazardType.valueOf(
                state.currentPromptId!!.removePrefix("hazard_").uppercase()
            )
            state = GuardStateMachine.reduce(
                state,
                EmergencyInput.HazardReported(hazard, SafetyAnswer.NO, time)
            )
            time += 1_000L
        }
        return state
    }

    @Test
    fun clearedHazardsPresentFirstEscapeInstruction() {
        val state = escapeReady()

        assertEquals(GuidanceMode.ESCAPE, state.guidanceMode)
        assertEquals("instruction", state.currentPromptId)
        assertEquals("escape_public_place", state.currentInstructionId)
    }

    @Test
    fun escapeHappyPathAdvancesThroughApprovedSequence() {
        var state = escapeReady()

        state = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.START_DIRECTIONS, 10_000L)
        )
        assertEquals("escape_keep_moving", state.currentInstructionId)

        state = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.CONTINUE_MONITORING, 11_000L)
        )
        assertEquals("escape_arrived_stay", state.currentInstructionId)
    }

    @Test
    fun everyEscapeStepComesFromApprovedPlaybook() {
        var state = escapeReady()
        val responses = listOf(GuardResponse.START_DIRECTIONS, GuardResponse.CONTINUE_MONITORING)
        var time = 10_000L
        for (response in responses) {
            state = GuardStateMachine.reduce(
                state,
                EmergencyInput.InstructionResponded(response, time)
            )
            val instruction = state.currentInstruction
            assertNotNull(instruction)
            assertEquals("escape_v1", instruction!!.playbookId)
            time += 1_000L
        }
    }

    @Test
    fun oneResponseAdvancesAtMostOneInstruction() {
        val state = escapeReady()
        val after = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.START_DIRECTIONS, 10_000L)
        )

        // A single response reaches only the immediate successor, never a
        // later step in the sequence.
        assertEquals("escape_keep_moving", after.currentInstructionId)
        val expectedNext = GuardPlaybooks.nextInstructionAfterResponse(
            state.currentInstructionId,
            GuardResponse.START_DIRECTIONS,
            state.activeHazards
        )
        assertEquals(expectedNext?.id, after.currentInstructionId)
    }

    @Test
    fun cannotDoThisHoldsPositionInsteadOfAdvancing() {
        val state = escapeReady()
        val after = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.CANNOT_DO_THIS, 10_000L)
        )

        assertEquals("escape_hold_position", after.currentInstructionId)
        // Conservative hold: risk is not reduced by failing to act.
        assertTrue(after.riskLevel.ordinal >= state.riskLevel.ordinal)
    }

    @Test
    fun cannotDoWhileMovingAlsoHoldsPosition() {
        var state = escapeReady()
        state = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.START_DIRECTIONS, 10_000L)
        )
        state = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.CANNOT_DO_THIS, 11_000L)
        )

        assertEquals("escape_hold_position", state.currentInstructionId)
    }

    @Test
    fun dangerWorseningEscalatesRiskAndDoesNotAdvanceEscape() {
        val state = escapeReady()
        val after = GuardStateMachine.reduce(
            state,
            EmergencyInput.DangerWorsening(10_000L)
        )

        assertEquals(RiskLevel.CRITICAL, after.riskLevel)
        assertEquals(IncidentLifecycle.ACTIVE, after.lifecycle)
        // Danger never pushes the user forward through the escape sequence.
        assertEquals(state.currentInstructionId, after.currentInstructionId)
    }

    @Test
    fun hazardBlocksProgressionEvenWhenEdgeExists() {
        val state = escapeReady().copy(
            activeHazards = mapOf(HazardType.FIRE to SafetyAnswer.YES)
        )
        val next = GuardPlaybooks.nextInstructionAfterResponse(
            state.currentInstructionId,
            GuardResponse.START_DIRECTIONS,
            state.activeHazards
        )

        assertNull(next)
        val after = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.START_DIRECTIONS, 10_000L)
        )
        assertEquals(state.currentInstructionId, after.currentInstructionId)
    }

    @Test
    fun notSureHazardNeverUnblocksProgression() {
        val state = escapeReady().copy(
            activeHazards = mapOf(HazardType.MOVING_TRAFFIC to SafetyAnswer.NOT_SURE)
        )
        val next = GuardPlaybooks.nextInstructionAfterResponse(
            state.currentInstructionId,
            GuardResponse.START_DIRECTIONS,
            state.activeHazards
        )

        assertNull(next)
    }

    @Test
    fun undefinedResponseEdgeKeepsCurrentInstruction() {
        val state = escapeReady()
        val after = GuardStateMachine.reduce(
            state,
            EmergencyInput.InstructionResponded(GuardResponse.HOLD_TO_END_SOS, 10_000L)
        )

        assertEquals(state.currentInstructionId, after.currentInstructionId)
        assertEquals(state.riskLevel, after.riskLevel)
    }

    @Test
    fun escapeInstructionsNeverExceedFourResponses() {
        listOf(
            "escape_public_place",
            "escape_keep_moving",
            "escape_arrived_stay",
            "escape_hold_position"
        ).forEach { id ->
            val instruction = GuardPlaybooks.instructionById(id)
            assertNotNull("missing approved instruction $id", instruction)
            assertTrue(instruction!!.availableResponses.size <= 4)
        }
    }
}
