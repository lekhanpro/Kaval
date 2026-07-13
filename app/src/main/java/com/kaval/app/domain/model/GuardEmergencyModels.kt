package com.kaval.app.domain.model

import java.util.UUID

enum class IncidentLifecycle {
    IDLE,
    TRIGGERED,
    AUTO_PROTECTION,
    ACTIVE,
    STABILISING,
    SAFE_HANDOVER,
    CLOSURE_PENDING,
    CLOSED
}

enum class InteractionMode {
    UNKNOWN,
    FULL,
    DISCREET,
    SILENT_PASSIVE,
    UNRESPONSIVE
}

enum class PassiveModeReason {
    NONE,
    USER_SELECTED_SILENCE,
    USER_CANNOT_RESPOND,
    INACTIVITY_TIMEOUT
}

enum class RiskLevel {
    SUPPORT,
    MODERATE,
    HIGH,
    CRITICAL
}

enum class ImmediateNeed {
    MOVE_AWAY,
    CANNOT_MOVE,
    INJURY_HELP,
    MONITOR_ONLY
}

enum class GuidanceMode {
    NONE,
    ESCAPE,
    SHELTER,
    TRAPPED,
    MEDICAL,
    GOOD_SAMARITAN,
    STRANDED
}

enum class TriggerMethod {
    EMERGENCY_SOS,
    SAFETY_ASSIST,
    HELP_SOMEONE,
    DISCREET_SOS
}

enum class ActorRole {
    SELF,
    HELPING_SOMEONE,
    UNKNOWN
}

enum class HazardType {
    FIRE,
    SMOKE,
    GAS_OR_FUEL,
    ELECTRICITY,
    MOVING_TRAFFIC,
    DEEP_WATER,
    STRUCTURAL_DAMAGE,
    VIOLENCE,
    WEAPONS,
    AGGRESSIVE_PERSON,
    UNSAFE_CROWD,
    UNKNOWN_HAZARD
}

enum class SafetyAnswer {
    YES,
    NO,
    NOT_SURE,
    CANNOT_ANSWER_SAFELY
}

enum class EmergencyLocationStatus {
    UNKNOWN,
    LAST_KNOWN,
    ACQUIRING,
    CURRENT,
    LOW_ACCURACY,
    STALE,
    UNAVAILABLE,
    PERMISSION_REQUIRED
}

enum class AlertDeliveryStatus {
    NOT_STARTED,
    QUEUED,
    SENDING,
    SENT,
    DELIVERED,
    ACKNOWLEDGED,
    FAILED,
    RETRYING
}

enum class EmergencyServiceContactStatus {
    NOT_CONTACTED,
    CALL_UI_OPENED,
    USER_CONFIRMED_CONTACTED,
    CONTACT_CONFIRMED_BY_INTEGRATION
}

enum class BatteryStatus {
    UNKNOWN,
    OK,
    LOW,
    CRITICAL
}

enum class ConnectivityStatus {
    UNKNOWN,
    ONLINE,
    OFFLINE,
    DEGRADED
}

enum class ClosureStatus {
    NONE,
    REQUESTED,
    CONFIRMATION_REQUIRED,
    SECURELY_CLOSED
}

enum class GuardResponse {
    START_DIRECTIONS,
    CANNOT_DO_THIS,
    DANGER_INCREASING,
    CONTINUE_MONITORING,
    WITH_SAFE_PERSON,
    HOLD_TO_END_SOS
}

data class EmergencyLocation(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val capturedAtMillis: Long? = null,
    val source: String = "device",
    val status: EmergencyLocationStatus = EmergencyLocationStatus.UNKNOWN,
    val freshnessMillis: Long? = null
)

data class GuardianDelivery(
    val guardianId: String,
    val status: AlertDeliveryStatus,
    val updatedAtMillis: Long
)

data class CommunicationState(
    val guardianAlertStatus: AlertDeliveryStatus = AlertDeliveryStatus.NOT_STARTED,
    val guardianDeliveries: Map<String, GuardianDelivery> = emptyMap(),
    val emergencyServiceContactStatus: EmergencyServiceContactStatus =
        EmergencyServiceContactStatus.NOT_CONTACTED
)

data class GuardInstruction(
    val id: String,
    val playbookId: String,
    val text: String,
    val allowedWhenHazardsClear: Set<HazardType> = emptySet(),
    val blockedByHazards: Set<HazardType> = emptySet(),
    val availableResponses: List<GuardResponse>
)

data class EmergencySessionState(
    val sessionId: String = UUID.randomUUID().toString(),
    val lifecycle: IncidentLifecycle = IncidentLifecycle.IDLE,
    val triggerMethod: TriggerMethod? = null,
    val interactionMode: InteractionMode = InteractionMode.UNKNOWN,
    val riskLevel: RiskLevel = RiskLevel.SUPPORT,
    val actorRole: ActorRole = ActorRole.SELF,
    val immediateNeed: ImmediateNeed? = null,
    val activeHazards: Map<HazardType, SafetyAnswer> = emptyMap(),
    val guidanceMode: GuidanceMode = GuidanceMode.NONE,
    val currentInstructionId: String? = null,
    val currentPromptId: String? = null,
    val location: EmergencyLocation = EmergencyLocation(),
    val communication: CommunicationState = CommunicationState(),
    val batteryStatus: BatteryStatus = BatteryStatus.UNKNOWN,
    val connectivityStatus: ConnectivityStatus = ConnectivityStatus.UNKNOWN,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val lastUserInteractionAtMillis: Long? = null,
    val interactionPromptPresentedAtMillis: Long? = null,
    val passiveModeReason: PassiveModeReason = PassiveModeReason.NONE,
    val passiveModeStartedAtMillis: Long? = null,
    val closureStatus: ClosureStatus = ClosureStatus.NONE,
    val voiceOutputAllowed: Boolean = false,
    val pendingGuardianSummary: String? = null
) {
    val currentInstruction: GuardInstruction?
        get() = currentInstructionId?.let(GuardPlaybooks::instructionById)
}

sealed interface EmergencyInput {
    data class SosTriggered(
        val triggerMethod: TriggerMethod,
        val timestamp: Long
    ) : EmergencyInput

    data class InteractionSelected(
        val mode: InteractionMode,
        val timestamp: Long
    ) : EmergencyInput

    data class ImmediateNeedSelected(
        val need: ImmediateNeed,
        val timestamp: Long
    ) : EmergencyInput

    data class HazardReported(
        val hazard: HazardType,
        val answer: SafetyAnswer,
        val timestamp: Long
    ) : EmergencyInput

    data class LocationUpdated(
        val location: EmergencyLocation,
        val timestamp: Long
    ) : EmergencyInput

    data class GuardianDeliveryChanged(
        val guardianId: String,
        val status: AlertDeliveryStatus,
        val timestamp: Long
    ) : EmergencyInput

    data class GuardianAcknowledged(
        val guardianId: String,
        val timestamp: Long
    ) : EmergencyInput

    data class ConnectivityChanged(
        val status: ConnectivityStatus,
        val timestamp: Long
    ) : EmergencyInput

    data class EmergencyCallUiOpened(val timestamp: Long) : EmergencyInput
    data class EmergencyServiceConfirmedByUser(val timestamp: Long) : EmergencyInput
    data class DangerWorsening(val timestamp: Long) : EmergencyInput
    data class CannotRespondSafely(val timestamp: Long) : EmergencyInput
    data class NoResponseTimeout(val timestamp: Long) : EmergencyInput
    data class StabilisationReached(val timestamp: Long) : EmergencyInput
    data class SafeHandoverRequested(val timestamp: Long) : EmergencyInput
    data class ClosureRequested(val timestamp: Long) : EmergencyInput
    data class SecureClosureConfirmed(val timestamp: Long) : EmergencyInput
    data class DangerReturned(val timestamp: Long) : EmergencyInput
}

object GuardPlaybooks {
    private val instructions = listOf(
        GuardInstruction(
            id = "escape_public_place",
            playbookId = "escape_v1",
            text = "Move into the nearest occupied public place.",
            blockedByHazards = setOf(
                HazardType.FIRE,
                HazardType.SMOKE,
                HazardType.GAS_OR_FUEL,
                HazardType.MOVING_TRAFFIC,
                HazardType.VIOLENCE,
                HazardType.WEAPONS
            ),
            availableResponses = listOf(
                GuardResponse.START_DIRECTIONS,
                GuardResponse.CANNOT_DO_THIS,
                GuardResponse.DANGER_INCREASING
            )
        ),
        GuardInstruction(
            id = "shelter_stay_visible",
            playbookId = "shelter_v1",
            text = "Stay visible and move away from the hazard if you can do that safely.",
            blockedByHazards = setOf(
                HazardType.FIRE,
                HazardType.SMOKE,
                HazardType.GAS_OR_FUEL,
                HazardType.STRUCTURAL_DAMAGE
            ),
            availableResponses = listOf(
                GuardResponse.CANNOT_DO_THIS,
                GuardResponse.DANGER_INCREASING,
                GuardResponse.CONTINUE_MONITORING
            )
        ),
        GuardInstruction(
            id = "trapped_minimise_interaction",
            playbookId = "trapped_v1",
            text = "Stay quiet and keep the phone with you. Kaval will keep sharing updates.",
            availableResponses = listOf(
                GuardResponse.DANGER_INCREASING,
                GuardResponse.CONTINUE_MONITORING
            )
        ),
        GuardInstruction(
            id = "medical_call_help",
            playbookId = "medical_v1",
            text = "Call 112 or ask the nearest person to call 112 if you cannot.",
            blockedByHazards = setOf(HazardType.MOVING_TRAFFIC, HazardType.FIRE, HazardType.SMOKE),
            availableResponses = listOf(
                GuardResponse.CANNOT_DO_THIS,
                GuardResponse.DANGER_INCREASING,
                GuardResponse.CONTINUE_MONITORING
            )
        ),
        GuardInstruction(
            id = "monitor_continue",
            playbookId = "monitor_v1",
            text = "Keep monitoring active and move toward people or a staffed place if anything changes.",
            availableResponses = listOf(
                GuardResponse.DANGER_INCREASING,
                GuardResponse.CONTINUE_MONITORING,
                GuardResponse.WITH_SAFE_PERSON
            )
        )
    )

    fun instructionById(id: String): GuardInstruction? = instructions.firstOrNull { it.id == id }

    fun firstInstructionFor(mode: GuidanceMode): GuardInstruction = when (mode) {
        GuidanceMode.ESCAPE -> instructionById("escape_public_place")
        GuidanceMode.SHELTER -> instructionById("shelter_stay_visible")
        GuidanceMode.TRAPPED -> instructionById("trapped_minimise_interaction")
        GuidanceMode.MEDICAL -> instructionById("medical_call_help")
        GuidanceMode.GOOD_SAMARITAN -> instructionById("medical_call_help")
        GuidanceMode.STRANDED -> instructionById("monitor_continue")
        GuidanceMode.NONE -> instructionById("monitor_continue")
    } ?: instructions.last()

    fun nextRelevantHazard(mode: GuidanceMode, hazards: Map<HazardType, SafetyAnswer>): HazardType? {
        val candidates = when (mode) {
            GuidanceMode.ESCAPE -> listOf(
                HazardType.MOVING_TRAFFIC,
                HazardType.VIOLENCE,
                HazardType.WEAPONS,
                HazardType.FIRE
            )
            GuidanceMode.SHELTER -> listOf(
                HazardType.FIRE,
                HazardType.SMOKE,
                HazardType.GAS_OR_FUEL,
                HazardType.STRUCTURAL_DAMAGE
            )
            GuidanceMode.TRAPPED -> listOf(
                HazardType.VIOLENCE,
                HazardType.WEAPONS,
                HazardType.FIRE,
                HazardType.SMOKE
            )
            GuidanceMode.MEDICAL, GuidanceMode.GOOD_SAMARITAN -> listOf(
                HazardType.MOVING_TRAFFIC,
                HazardType.FIRE,
                HazardType.ELECTRICITY
            )
            GuidanceMode.STRANDED, GuidanceMode.NONE -> listOf(HazardType.UNKNOWN_HAZARD)
        }
        return candidates.firstOrNull { it !in hazards }
    }
}

object GuardStateMachine {
    fun reduce(
        state: EmergencySessionState,
        input: EmergencyInput
    ): EmergencySessionState = when (input) {
        is EmergencyInput.SosTriggered -> EmergencySessionState(
            lifecycle = IncidentLifecycle.AUTO_PROTECTION,
            triggerMethod = input.triggerMethod,
            riskLevel = RiskLevel.HIGH,
            communication = CommunicationState(guardianAlertStatus = AlertDeliveryStatus.QUEUED),
            location = EmergencyLocation(status = EmergencyLocationStatus.ACQUIRING),
            currentPromptId = "active_status",
            createdAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp,
            interactionPromptPresentedAtMillis = input.timestamp,
            voiceOutputAllowed = false
        )

        is EmergencyInput.InteractionSelected -> {
            val mode = input.mode
            state.copy(
                lifecycle = IncidentLifecycle.ACTIVE,
                interactionMode = mode,
                currentPromptId = if (mode == InteractionMode.SILENT_PASSIVE) null else "immediate_need",
                voiceOutputAllowed = mode == InteractionMode.FULL,
                lastUserInteractionAtMillis = input.timestamp,
                passiveModeReason = if (mode == InteractionMode.SILENT_PASSIVE) {
                    PassiveModeReason.USER_SELECTED_SILENCE
                } else {
                    PassiveModeReason.NONE
                },
                passiveModeStartedAtMillis = if (mode == InteractionMode.SILENT_PASSIVE) input.timestamp else null,
                updatedAtMillis = input.timestamp
            )
        }

        is EmergencyInput.ImmediateNeedSelected -> {
            val guidance = guidanceFor(input.need)
            state.copy(
                lifecycle = IncidentLifecycle.ACTIVE,
                immediateNeed = input.need,
                guidanceMode = guidance,
                currentPromptId = GuardPlaybooks.nextRelevantHazard(guidance, state.activeHazards)
                    ?.let { "hazard_${it.name.lowercase()}" },
                currentInstructionId = null,
                riskLevel = riskFor(input.need, state.riskLevel),
                lastUserInteractionAtMillis = input.timestamp,
                updatedAtMillis = input.timestamp,
                pendingGuardianSummary = "GUARD need selected: ${input.need.name}"
            )
        }

        is EmergencyInput.HazardReported -> {
            val hazards = state.activeHazards + (input.hazard to input.answer)
            val blocked = input.answer != SafetyAnswer.NO
            val nextHazard = GuardPlaybooks.nextRelevantHazard(state.guidanceMode, hazards)
            val instruction = GuardPlaybooks.firstInstructionFor(state.guidanceMode)
            val safeToShowInstruction = !blocked && nextHazard == null &&
                instruction.blockedByHazards.none { hazards[it] != null && hazards[it] != SafetyAnswer.NO }
            state.copy(
                activeHazards = hazards,
                currentPromptId = when {
                    safeToShowInstruction -> "instruction"
                    blocked -> "hazard_blocked"
                    nextHazard != null -> "hazard_${nextHazard.name.lowercase()}"
                    else -> "instruction"
                },
                currentInstructionId = if (safeToShowInstruction) instruction.id else null,
                riskLevel = if (blocked) RiskLevel.CRITICAL else state.riskLevel,
                lastUserInteractionAtMillis = input.timestamp,
                updatedAtMillis = input.timestamp
            )
        }

        is EmergencyInput.LocationUpdated -> state.copy(
            location = input.location,
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.GuardianDeliveryChanged -> {
            val delivery = GuardianDelivery(input.guardianId, input.status, input.timestamp)
            val deliveries = state.communication.guardianDeliveries + (input.guardianId to delivery)
            state.copy(
                communication = state.communication.copy(
                    guardianAlertStatus = aggregateGuardianStatus(deliveries.values.map { it.status }),
                    guardianDeliveries = deliveries
                ),
                updatedAtMillis = input.timestamp
            )
        }

        is EmergencyInput.GuardianAcknowledged -> {
            val existing = state.communication.guardianDeliveries[input.guardianId]
            val delivery = GuardianDelivery(
                guardianId = input.guardianId,
                status = AlertDeliveryStatus.ACKNOWLEDGED,
                updatedAtMillis = input.timestamp
            )
            state.copy(
                communication = state.communication.copy(
                    guardianAlertStatus = AlertDeliveryStatus.ACKNOWLEDGED,
                    guardianDeliveries = state.communication.guardianDeliveries +
                        (input.guardianId to (existing?.copy(status = AlertDeliveryStatus.ACKNOWLEDGED) ?: delivery))
                ),
                updatedAtMillis = input.timestamp
            )
        }

        is EmergencyInput.ConnectivityChanged -> {
            val guardianStatus = if (
                input.status == ConnectivityStatus.OFFLINE &&
                state.communication.guardianAlertStatus in setOf(AlertDeliveryStatus.QUEUED, AlertDeliveryStatus.SENDING)
            ) {
                AlertDeliveryStatus.QUEUED
            } else {
                state.communication.guardianAlertStatus
            }
            state.copy(
                connectivityStatus = input.status,
                communication = state.communication.copy(guardianAlertStatus = guardianStatus),
                updatedAtMillis = input.timestamp
            )
        }

        is EmergencyInput.EmergencyCallUiOpened -> state.copy(
            communication = state.communication.copy(
                emergencyServiceContactStatus = EmergencyServiceContactStatus.CALL_UI_OPENED
            ),
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.EmergencyServiceConfirmedByUser -> state.copy(
            communication = state.communication.copy(
                emergencyServiceContactStatus = EmergencyServiceContactStatus.USER_CONFIRMED_CONTACTED
            ),
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.DangerWorsening -> state.copy(
            lifecycle = IncidentLifecycle.ACTIVE,
            riskLevel = RiskLevel.CRITICAL,
            closureStatus = ClosureStatus.NONE,
            currentPromptId = if (state.interactionMode == InteractionMode.SILENT_PASSIVE) null else "danger_worsening",
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.CannotRespondSafely -> state.copy(
            lifecycle = IncidentLifecycle.ACTIVE,
            interactionMode = InteractionMode.SILENT_PASSIVE,
            riskLevel = RiskLevel.CRITICAL,
            currentPromptId = null,
            voiceOutputAllowed = false,
            lastUserInteractionAtMillis = input.timestamp,
            passiveModeReason = PassiveModeReason.USER_CANNOT_RESPOND,
            passiveModeStartedAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.NoResponseTimeout -> reduceNoResponseTimeout(state, input.timestamp)

        is EmergencyInput.StabilisationReached -> state.copy(
            lifecycle = IncidentLifecycle.STABILISING,
            currentPromptId = "stabilising",
            closureStatus = ClosureStatus.NONE,
            lastUserInteractionAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.SafeHandoverRequested -> state.copy(
            lifecycle = IncidentLifecycle.SAFE_HANDOVER,
            currentPromptId = "safe_handover",
            lastUserInteractionAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.ClosureRequested -> state.copy(
            lifecycle = IncidentLifecycle.CLOSURE_PENDING,
            closureStatus = ClosureStatus.CONFIRMATION_REQUIRED,
            currentPromptId = "closure_confirm",
            lastUserInteractionAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.SecureClosureConfirmed -> state.copy(
            lifecycle = IncidentLifecycle.CLOSED,
            closureStatus = ClosureStatus.SECURELY_CLOSED,
            currentPromptId = null,
            currentInstructionId = null,
            lastUserInteractionAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.DangerReturned -> state.copy(
            lifecycle = IncidentLifecycle.ACTIVE,
            riskLevel = RiskLevel.CRITICAL,
            closureStatus = ClosureStatus.NONE,
            currentPromptId = if (state.interactionMode == InteractionMode.SILENT_PASSIVE) null else "danger_worsening",
            updatedAtMillis = input.timestamp
        )
    }

    private fun guidanceFor(need: ImmediateNeed): GuidanceMode = when (need) {
        ImmediateNeed.MOVE_AWAY -> GuidanceMode.ESCAPE
        ImmediateNeed.CANNOT_MOVE -> GuidanceMode.TRAPPED
        ImmediateNeed.INJURY_HELP -> GuidanceMode.MEDICAL
        ImmediateNeed.MONITOR_ONLY -> GuidanceMode.STRANDED
    }

    private fun riskFor(need: ImmediateNeed, current: RiskLevel): RiskLevel = when (need) {
        ImmediateNeed.MOVE_AWAY -> maxOf(current, RiskLevel.HIGH)
        ImmediateNeed.CANNOT_MOVE -> RiskLevel.CRITICAL
        ImmediateNeed.INJURY_HELP -> RiskLevel.CRITICAL
        ImmediateNeed.MONITOR_ONLY -> maxOf(current, RiskLevel.MODERATE)
    }

    private fun reduceNoResponseTimeout(
        state: EmergencySessionState,
        timestamp: Long
    ): EmergencySessionState {
        val promptAt = state.interactionPromptPresentedAtMillis ?: return state.copy(updatedAtMillis = timestamp)
        val responseDeadline = promptAt + INITIAL_INTERACTION_TIMEOUT_MS
        val unresponsiveDeadline = (state.passiveModeStartedAtMillis ?: timestamp) + UNRESPONSIVE_CONFIRMATION_MS
        return when {
            timestamp < responseDeadline -> state.copy(updatedAtMillis = timestamp)
            state.interactionMode == InteractionMode.UNKNOWN -> state.copy(
                lifecycle = IncidentLifecycle.ACTIVE,
                interactionMode = InteractionMode.SILENT_PASSIVE,
                currentPromptId = null,
                voiceOutputAllowed = false,
                passiveModeReason = PassiveModeReason.INACTIVITY_TIMEOUT,
                passiveModeStartedAtMillis = timestamp,
                updatedAtMillis = timestamp
            )
            state.interactionMode == InteractionMode.SILENT_PASSIVE &&
                state.passiveModeReason == PassiveModeReason.INACTIVITY_TIMEOUT &&
                timestamp >= unresponsiveDeadline -> state.copy(
                    lifecycle = IncidentLifecycle.ACTIVE,
                    interactionMode = InteractionMode.UNRESPONSIVE,
                    currentPromptId = null,
                    voiceOutputAllowed = false,
                    updatedAtMillis = timestamp
                )
            else -> state.copy(updatedAtMillis = timestamp)
        }
    }

    private fun aggregateGuardianStatus(statuses: Collection<AlertDeliveryStatus>): AlertDeliveryStatus {
        if (statuses.isEmpty()) return AlertDeliveryStatus.NOT_STARTED
        return when {
            statuses.any { it == AlertDeliveryStatus.ACKNOWLEDGED } -> AlertDeliveryStatus.ACKNOWLEDGED
            statuses.any { it == AlertDeliveryStatus.DELIVERED } -> AlertDeliveryStatus.DELIVERED
            statuses.any { it == AlertDeliveryStatus.SENT } -> AlertDeliveryStatus.SENT
            statuses.any { it == AlertDeliveryStatus.SENDING } -> AlertDeliveryStatus.SENDING
            statuses.any { it == AlertDeliveryStatus.RETRYING } -> AlertDeliveryStatus.RETRYING
            statuses.all { it == AlertDeliveryStatus.FAILED } -> AlertDeliveryStatus.FAILED
            else -> AlertDeliveryStatus.QUEUED
        }
    }

    const val INITIAL_INTERACTION_TIMEOUT_MS: Long = 15_000L
    const val UNRESPONSIVE_CONFIRMATION_MS: Long = 45_000L
}
