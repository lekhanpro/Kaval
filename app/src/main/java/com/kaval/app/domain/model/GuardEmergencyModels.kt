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

enum class RiskChangeEvidence {
    USER_CONFIRMED_SEPARATION_FROM_DANGER,
    REPORTED_HAZARD_RESOLVED,
    GUARDIAN_CONFIRMED_ACTIVE_CONTACT,
    VERIFIED_HANDOVER_COMPLETED,
    USER_CONFIRMED_SAFE_THROUGH_SECURE_CLOSURE
}

enum class TransitionRejectionReason {
    DUPLICATE_SESSION_TRIGGER,
    TERMINAL_SESSION_CLOSED,
    INVALID_LIFECYCLE_TRANSITION,
    MISSING_POSITIVE_SAFETY_EVIDENCE,
    INVALID_RISK_REDUCTION_EVIDENCE,
    STALE_OR_WRONG_INCIDENT_EVIDENCE,
    INVALID_LOCATION_EVIDENCE
}

sealed interface TransitionResult {
    data class Applied(val state: EmergencySessionState) : TransitionResult
    data class Rejected(
        val state: EmergencySessionState,
        val reason: TransitionRejectionReason
    ) : TransitionResult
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
    PERMISSION_REQUIRED,
    CONTRADICTORY
}

enum class LocationEvidenceSource {
    DEVICE_GPS,
    DEVICE_NETWORK,
    DEVICE_FUSED,
    CACHED_LAST_KNOWN,
    USER_REPORTED,
    UNKNOWN
}

enum class EvidenceCondition {
    RELIABLE,
    UNAVAILABLE,
    STALE,
    LOW_CONFIDENCE,
    CONTRADICTORY,
    INVALID
}

enum class EvidenceConfidence {
    HIGH,
    MEDIUM,
    LOW,
    UNKNOWN
}

enum class BehaviourImpact {
    NEXT_EMERGENCY_ACTION,
    ROUTE_OR_STATE_TRANSITION,
    AVAILABLE_BUTTON_SET,
    GUARDIAN_PAYLOAD,
    RESPONDER_PAYLOAD,
    ESCALATION_DECISION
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

enum class DeliveryChannel {
    SMS,
    PHONE_CALL_REQUEST
}

enum class DeliveryFailureReason {
    UNKNOWN,
    PERMISSION_DENIED,
    NO_VALID_CONTACT,
    TEMPORARY_FAILURE,
    PERMANENT_FAILURE,
    UNSUPPORTED_DELIVERY_RECEIPT
}

enum class GuardianAcknowledgementStatus {
    NOT_ACKNOWLEDGED,
    ACKNOWLEDGED
}

enum class GuardianAggregateState {
    NOT_STARTED,
    PENDING,
    PARTIAL,
    SENT,
    DELIVERED,
    ACKNOWLEDGED,
    ALL_FAILED
}

enum class UserSafetyState {
    UNKNOWN,
    USER_CONFIRMED_SAFE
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
    val freshnessMillis: Long? = null,
    val evidenceSource: LocationEvidenceSource = LocationEvidenceSource.UNKNOWN,
    val isLastKnown: Boolean = false,
    val condition: EvidenceCondition = EvidenceCondition.UNAVAILABLE
) {
    val hasCoordinates: Boolean
        get() = latitude != null && longitude != null

    fun ageMillis(nowMillis: Long): Long? =
        capturedAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) }

    fun isStale(nowMillis: Long, policy: EvidencePolicy = EvidencePolicy.Default): Boolean =
        ageMillis(nowMillis)?.let { it > policy.locationFreshnessThresholdMillis } ?: false

    companion object {
        fun unavailable(
            source: LocationEvidenceSource = LocationEvidenceSource.UNKNOWN,
            status: EmergencyLocationStatus = EmergencyLocationStatus.UNAVAILABLE
        ): EmergencyLocation = EmergencyLocation(
            latitude = null,
            longitude = null,
            accuracyMeters = null,
            capturedAtMillis = null,
            source = source.name.lowercase(),
            status = status,
            evidenceSource = source,
            condition = EvidenceCondition.UNAVAILABLE
        )

        fun observed(
            latitude: Double,
            longitude: Double,
            accuracyMeters: Float?,
            capturedAtMillis: Long,
            source: LocationEvidenceSource,
            isLastKnown: Boolean = false,
            nowMillis: Long,
            policy: EvidencePolicy = EvidencePolicy.Default
        ): EmergencyLocation {
            require(latitude in -90.0..90.0) { "Latitude must be within -90..90" }
            require(longitude in -180.0..180.0) { "Longitude must be within -180..180" }
            require(accuracyMeters == null || accuracyMeters >= 0f) { "Accuracy must be non-negative when supplied" }
            val condition = deriveCondition(
                capturedAtMillis = capturedAtMillis,
                accuracyMeters = accuracyMeters,
                isContradictory = false,
                nowMillis = nowMillis,
                policy = policy
            )
            return EmergencyLocation(
                latitude = latitude,
                longitude = longitude,
                accuracyMeters = accuracyMeters,
                capturedAtMillis = capturedAtMillis,
                source = source.name.lowercase(),
                status = deriveStatus(condition, isLastKnown),
                freshnessMillis = (nowMillis - capturedAtMillis).coerceAtLeast(0L),
                evidenceSource = source,
                isLastKnown = isLastKnown,
                condition = condition
            )
        }

        fun contradictory(
            capturedAtMillis: Long?,
            nowMillis: Long,
            source: LocationEvidenceSource = LocationEvidenceSource.UNKNOWN
        ): EmergencyLocation = EmergencyLocation(
            capturedAtMillis = capturedAtMillis,
            source = source.name.lowercase(),
            status = EmergencyLocationStatus.CONTRADICTORY,
            freshnessMillis = capturedAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) },
            evidenceSource = source,
            condition = EvidenceCondition.CONTRADICTORY
        )

        fun deriveStatus(condition: EvidenceCondition, isLastKnown: Boolean): EmergencyLocationStatus = when {
            condition == EvidenceCondition.CONTRADICTORY -> EmergencyLocationStatus.CONTRADICTORY
            condition == EvidenceCondition.UNAVAILABLE -> EmergencyLocationStatus.UNAVAILABLE
            condition == EvidenceCondition.STALE -> EmergencyLocationStatus.STALE
            condition == EvidenceCondition.LOW_CONFIDENCE -> EmergencyLocationStatus.LOW_ACCURACY
            isLastKnown -> EmergencyLocationStatus.LAST_KNOWN
            else -> EmergencyLocationStatus.CURRENT
        }
    }
}

data class EvidencePolicy(
    val locationFreshnessThresholdMillis: Long,
    val acceptableAccuracyMeters: Float,
    val factFreshnessThresholdMillis: Long,
    val minimumConfidence: EvidenceConfidence
) {
    companion object {
        val Default = EvidencePolicy(
            locationFreshnessThresholdMillis = 120_000L,
            acceptableAccuracyMeters = 50f,
            factFreshnessThresholdMillis = 60_000L,
            minimumConfidence = EvidenceConfidence.MEDIUM
        )
    }
}

fun deriveCondition(
    capturedAtMillis: Long?,
    accuracyMeters: Float?,
    isContradictory: Boolean,
    nowMillis: Long,
    policy: EvidencePolicy = EvidencePolicy.Default
): EvidenceCondition = when {
    isContradictory -> EvidenceCondition.CONTRADICTORY
    capturedAtMillis == null -> EvidenceCondition.UNAVAILABLE
    nowMillis - capturedAtMillis > policy.locationFreshnessThresholdMillis -> EvidenceCondition.STALE
    accuracyMeters != null && accuracyMeters > policy.acceptableAccuracyMeters -> EvidenceCondition.LOW_CONFIDENCE
    else -> EvidenceCondition.RELIABLE
}

data class InferredFact<T>(
    val value: T? = null,
    val observedAtMillis: Long? = null,
    val source: LocationEvidenceSource = LocationEvidenceSource.UNKNOWN,
    val confidence: EvidenceConfidence = EvidenceConfidence.UNKNOWN,
    val condition: EvidenceCondition = EvidenceCondition.UNAVAILABLE
) {
    val hasValue: Boolean
        get() = value != null

    fun ageMillis(nowMillis: Long): Long? =
        observedAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) }

    fun conditionAt(nowMillis: Long, policy: EvidencePolicy = EvidencePolicy.Default): EvidenceCondition {
        if (condition in setOf(EvidenceCondition.UNAVAILABLE, EvidenceCondition.CONTRADICTORY, EvidenceCondition.INVALID)) {
            return condition
        }
        val observedAt = observedAtMillis ?: return EvidenceCondition.UNAVAILABLE
        if (nowMillis - observedAt > policy.factFreshnessThresholdMillis) return EvidenceCondition.STALE
        if (confidence.ordinal > policy.minimumConfidence.ordinal) return EvidenceCondition.LOW_CONFIDENCE
        return EvidenceCondition.RELIABLE
    }

    companion object {
        fun <T> observed(
            value: T,
            observedAtMillis: Long,
            source: LocationEvidenceSource,
            confidence: EvidenceConfidence
        ): InferredFact<T> = InferredFact(
            value = value,
            observedAtMillis = observedAtMillis,
            source = source,
            confidence = confidence,
            condition = EvidenceCondition.RELIABLE
        )

        fun <T> unavailable(source: LocationEvidenceSource = LocationEvidenceSource.UNKNOWN): InferredFact<T> =
            InferredFact(source = source, condition = EvidenceCondition.UNAVAILABLE)

        fun <T> contradictory(observedAtMillis: Long?, source: LocationEvidenceSource): InferredFact<T> =
            InferredFact(observedAtMillis = observedAtMillis, source = source, condition = EvidenceCondition.CONTRADICTORY)
    }
}

fun mayAskAboutInferredFact(
    evidenceCondition: EvidenceCondition,
    possibleBehaviourImpacts: Set<BehaviourImpact>
): Boolean {
    val evidenceNeedsUserInput = evidenceCondition in setOf(
        EvidenceCondition.UNAVAILABLE,
        EvidenceCondition.STALE,
        EvidenceCondition.LOW_CONFIDENCE,
        EvidenceCondition.CONTRADICTORY
    )
    return evidenceNeedsUserInput && possibleBehaviourImpacts.isNotEmpty()
}

data class GuardianDelivery(
    val guardianId: String,
    val status: AlertDeliveryStatus,
    val updatedAtMillis: Long,
    val channel: DeliveryChannel = DeliveryChannel.SMS,
    val incidentId: Long? = null,
    val failureReason: DeliveryFailureReason? = null,
    val retryCount: Int = 0,
    val acknowledgementStatus: GuardianAcknowledgementStatus =
        GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED,
    val acknowledgedAtMillis: Long? = null,
    val guardianResponse: String? = null
)

data class CommunicationState(
    val guardianAlertStatus: AlertDeliveryStatus = AlertDeliveryStatus.NOT_STARTED,
    val guardianDeliveries: Map<String, GuardianDelivery> = emptyMap(),
    val guardianAggregateState: GuardianAggregateState = GuardianAggregateState.NOT_STARTED,
    val userSafetyState: UserSafetyState = UserSafetyState.UNKNOWN,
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

    data class AutoProtectionStarted(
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

    data class InstructionResponded(
        val response: GuardResponse,
        val timestamp: Long
    ) : EmergencyInput

    data class LocationUpdated(
        val location: EmergencyLocation,
        val timestamp: Long
    ) : EmergencyInput

    data class GuardianDeliveryChanged(
        val guardianId: String,
        val status: AlertDeliveryStatus,
        val timestamp: Long,
        val channel: DeliveryChannel = DeliveryChannel.SMS,
        val incidentId: Long? = null,
        val failureReason: DeliveryFailureReason? = null,
        val retryCount: Int? = null
    ) : EmergencyInput

    data class GuardianAcknowledged(
        val guardianId: String,
        val timestamp: Long,
        val channel: DeliveryChannel = DeliveryChannel.SMS,
        val incidentId: Long? = null,
        val response: String? = null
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
    data class StabilisationReached(
        val timestamp: Long,
        val evidence: RiskChangeEvidence? = RiskChangeEvidence.USER_CONFIRMED_SEPARATION_FROM_DANGER
    ) : EmergencyInput

    data class SafeHandoverRequested(
        val timestamp: Long,
        val evidence: RiskChangeEvidence? = RiskChangeEvidence.VERIFIED_HANDOVER_COMPLETED
    ) : EmergencyInput

    data class ClosureRequested(val timestamp: Long) : EmergencyInput

    data class SecureClosureConfirmed(
        val timestamp: Long,
        val evidence: RiskChangeEvidence? = RiskChangeEvidence.USER_CONFIRMED_SAFE_THROUGH_SECURE_CLOSURE
    ) : EmergencyInput

    data class DangerReturned(val timestamp: Long) : EmergencyInput

    data class RiskReductionRequested(
        val proposedRisk: RiskLevel,
        val evidence: RiskChangeEvidence?,
        val timestamp: Long,
        val incidentId: Long? = null
    ) : EmergencyInput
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
            id = "escape_keep_moving",
            playbookId = "escape_v1",
            text = "Keep moving toward that place. Stay where other people can see you.",
            blockedByHazards = setOf(
                HazardType.FIRE,
                HazardType.SMOKE,
                HazardType.GAS_OR_FUEL,
                HazardType.MOVING_TRAFFIC,
                HazardType.VIOLENCE,
                HazardType.WEAPONS
            ),
            availableResponses = listOf(
                GuardResponse.CONTINUE_MONITORING,
                GuardResponse.CANNOT_DO_THIS,
                GuardResponse.DANGER_INCREASING
            )
        ),
        GuardInstruction(
            id = "escape_arrived_stay",
            playbookId = "escape_v1",
            text = "Stay inside among people and keep your phone with you.",
            availableResponses = listOf(
                GuardResponse.WITH_SAFE_PERSON,
                GuardResponse.CONTINUE_MONITORING,
                GuardResponse.DANGER_INCREASING
            )
        ),
        GuardInstruction(
            id = "escape_hold_position",
            playbookId = "escape_v1",
            text = "Stop. Stay where you are, keep other people in sight, and keep monitoring active.",
            availableResponses = listOf(
                GuardResponse.CONTINUE_MONITORING,
                GuardResponse.WITH_SAFE_PERSON,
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

    /**
     * Stage 10: deterministic ESCAPE step progression.
     *
     * Maps (current instruction, tapped response) to the next approved
     * instruction id. Every edge is version-controlled here — no generated
     * text can extend or reorder the flow. Responses without an entry keep
     * the current instruction, and non-ESCAPE playbooks are untouched
     * (single-instruction behaviour is unchanged for them in this stage).
     */
    private val escapeProgression: Map<Pair<String, GuardResponse>, String> = mapOf(
        ("escape_public_place" to GuardResponse.START_DIRECTIONS) to "escape_keep_moving",
        // "I cannot do this" → conservative hold, never a push forward.
        ("escape_public_place" to GuardResponse.CANNOT_DO_THIS) to "escape_hold_position",
        ("escape_keep_moving" to GuardResponse.CONTINUE_MONITORING) to "escape_arrived_stay",
        ("escape_keep_moving" to GuardResponse.CANNOT_DO_THIS) to "escape_hold_position",
        ("escape_arrived_stay" to GuardResponse.CONTINUE_MONITORING) to "escape_arrived_stay"
    )

    fun nextInstructionAfterResponse(
        currentInstructionId: String?,
        response: GuardResponse,
        hazards: Map<HazardType, SafetyAnswer>
    ): GuardInstruction? {
        val currentId = currentInstructionId ?: return null
        val nextId = escapeProgression[currentId to response] ?: return null
        val next = instructionById(nextId) ?: return null
        val blocked = next.blockedByHazards.any { hazards[it] != null && hazards[it] != SafetyAnswer.NO }
        return if (blocked) null else next
    }
}

object GuardStateMachine {
    fun reduceWithResult(
        state: EmergencySessionState,
        input: EmergencyInput
    ): TransitionResult {
        validateTransition(state, input)?.let { reason ->
            return TransitionResult.Rejected(state, reason)
        }
        return TransitionResult.Applied(reduce(state, input))
    }

    fun reduce(
        state: EmergencySessionState,
        input: EmergencyInput
    ): EmergencySessionState = when (input) {
        is EmergencyInput.SosTriggered -> EmergencySessionState(
            sessionId = state.sessionId,
            lifecycle = IncidentLifecycle.TRIGGERED,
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

        is EmergencyInput.AutoProtectionStarted -> state.copy(
            lifecycle = IncidentLifecycle.AUTO_PROTECTION,
            triggerMethod = state.triggerMethod ?: TriggerMethod.SAFETY_ASSIST,
            riskLevel = maxOf(state.riskLevel, RiskLevel.HIGH),
            communication = state.communication.copy(
                guardianAlertStatus = when (state.communication.guardianAlertStatus) {
                    AlertDeliveryStatus.NOT_STARTED -> AlertDeliveryStatus.QUEUED
                    else -> state.communication.guardianAlertStatus
                }
            ),
            location = if (state.location.status == EmergencyLocationStatus.UNKNOWN) {
                EmergencyLocation(status = EmergencyLocationStatus.ACQUIRING)
            } else {
                state.location
            },
            currentPromptId = state.currentPromptId ?: "active_status",
            createdAtMillis = state.createdAtMillis.takeIf { it > 0L } ?: input.timestamp,
            updatedAtMillis = input.timestamp,
            interactionPromptPresentedAtMillis = state.interactionPromptPresentedAtMillis ?: input.timestamp,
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

        is EmergencyInput.InstructionResponded -> reduceInstructionResponse(state, input)

        is EmergencyInput.LocationUpdated -> state.copy(
            location = input.location,
            updatedAtMillis = input.timestamp
        )

        is EmergencyInput.GuardianDeliveryChanged -> {
            val deliveryKey = deliveryKey(input.guardianId, input.channel)
            val existing = state.communication.guardianDeliveries[deliveryKey]
            val updated = applyDeliveryEvent(existing, input)
            val deliveries = state.communication.guardianDeliveries + (deliveryKey to updated)
            state.copy(
                communication = state.communication.withGuardianDeliveries(deliveries),
                updatedAtMillis = input.timestamp
            )
        }

        is EmergencyInput.GuardianAcknowledged -> {
            val deliveryKey = deliveryKey(input.guardianId, input.channel)
            val existing = state.communication.guardianDeliveries[deliveryKey]
            val updated = applyAcknowledgementEvent(existing, input)
            val deliveries = state.communication.guardianDeliveries + (deliveryKey to updated)
            state.copy(
                communication = state.communication.withGuardianDeliveries(deliveries),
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

        is EmergencyInput.RiskReductionRequested -> state.copy(
            riskLevel = input.proposedRisk,
            updatedAtMillis = input.timestamp
        )
    }

    private fun validateTransition(
        state: EmergencySessionState,
        input: EmergencyInput
    ): TransitionRejectionReason? {
        if (state.lifecycle == IncidentLifecycle.CLOSED) {
            return TransitionRejectionReason.TERMINAL_SESSION_CLOSED
        }
        return when (input) {
            is EmergencyInput.SosTriggered -> validateSessionStart(state)

            is EmergencyInput.AutoProtectionStarted -> validateAutoProtectionStart(state)

            is EmergencyInput.StabilisationReached -> {
                if (input.evidence in stabilisationEvidence) null
                else TransitionRejectionReason.MISSING_POSITIVE_SAFETY_EVIDENCE
            }

            is EmergencyInput.SafeHandoverRequested -> {
                if (input.evidence == RiskChangeEvidence.VERIFIED_HANDOVER_COMPLETED) null
                else TransitionRejectionReason.MISSING_POSITIVE_SAFETY_EVIDENCE
            }

            is EmergencyInput.SecureClosureConfirmed -> when {
                state.lifecycle != IncidentLifecycle.CLOSURE_PENDING ->
                    TransitionRejectionReason.INVALID_LIFECYCLE_TRANSITION
                input.evidence in secureClosureEvidence -> null
                else -> TransitionRejectionReason.MISSING_POSITIVE_SAFETY_EVIDENCE
            }

            is EmergencyInput.RiskReductionRequested -> validateRiskReduction(state, input)

            is EmergencyInput.LocationUpdated -> {
                if (input.location.condition == EvidenceCondition.INVALID) {
                    TransitionRejectionReason.INVALID_LOCATION_EVIDENCE
                } else {
                    null
                }
            }

            else -> null
        }
    }

    private fun validateSessionStart(state: EmergencySessionState): TransitionRejectionReason? =
        if (state.lifecycle == IncidentLifecycle.IDLE) null else TransitionRejectionReason.DUPLICATE_SESSION_TRIGGER

    private fun validateAutoProtectionStart(state: EmergencySessionState): TransitionRejectionReason? =
        when (state.lifecycle) {
            IncidentLifecycle.IDLE,
            IncidentLifecycle.TRIGGERED -> null
            else -> TransitionRejectionReason.DUPLICATE_SESSION_TRIGGER
        }

    private fun validateRiskReduction(
        state: EmergencySessionState,
        input: EmergencyInput.RiskReductionRequested
    ): TransitionRejectionReason? {
        val isReduction = input.proposedRisk.ordinal < state.riskLevel.ordinal
        if (!isReduction) return null
        return if (input.evidence in riskReductionEvidence) {
            null
        } else {
            TransitionRejectionReason.INVALID_RISK_REDUCTION_EVIDENCE
        }
    }

    private val riskReductionEvidence = setOf(
        RiskChangeEvidence.USER_CONFIRMED_SEPARATION_FROM_DANGER,
        RiskChangeEvidence.REPORTED_HAZARD_RESOLVED,
        RiskChangeEvidence.VERIFIED_HANDOVER_COMPLETED,
        RiskChangeEvidence.USER_CONFIRMED_SAFE_THROUGH_SECURE_CLOSURE
    )

    private val stabilisationEvidence = setOf(
        RiskChangeEvidence.USER_CONFIRMED_SEPARATION_FROM_DANGER,
        RiskChangeEvidence.REPORTED_HAZARD_RESOLVED
    )

    private val secureClosureEvidence = setOf(
        RiskChangeEvidence.USER_CONFIRMED_SAFE_THROUGH_SECURE_CLOSURE,
        RiskChangeEvidence.VERIFIED_HANDOVER_COMPLETED
    )

    /**
     * Stage 10: advance the approved playbook one step per user response.
     *
     * Only [GuardPlaybooks.nextInstructionAfterResponse] can choose the next
     * instruction, so progression is deterministic and hazard-gated. Responses
     * with no defined edge leave the instruction unchanged. DANGER_INCREASING
     * and CANNOT_DO_THIS-without-an-edge are routed through their dedicated
     * inputs by the caller, not here.
     */
    private fun reduceInstructionResponse(
        state: EmergencySessionState,
        input: EmergencyInput.InstructionResponded
    ): EmergencySessionState {
        val next = GuardPlaybooks.nextInstructionAfterResponse(
            currentInstructionId = state.currentInstructionId,
            response = input.response,
            hazards = state.activeHazards
        ) ?: return state.copy(
            lastUserInteractionAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp
        )
        return state.copy(
            currentInstructionId = next.id,
            currentPromptId = "instruction",
            lastUserInteractionAtMillis = input.timestamp,
            updatedAtMillis = input.timestamp
        )
    }

    private fun guidanceFor(need: ImmediateNeed): GuidanceMode = when (need) {        ImmediateNeed.MOVE_AWAY -> GuidanceMode.ESCAPE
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

    private fun deliveryKey(guardianId: String, channel: DeliveryChannel): String =
        "$guardianId:${channel.name}"

    private fun applyDeliveryEvent(
        existing: GuardianDelivery?,
        input: EmergencyInput.GuardianDeliveryChanged
    ): GuardianDelivery {
        if (existing != null && !sameIncident(existing.incidentId, input.incidentId)) return existing
        if (existing != null && input.timestamp < existing.updatedAtMillis) return existing

        val truthfulStatus = truthfulDeliveryStatus(input.status, input.channel)
        val retryCount = when {
            input.retryCount != null -> input.retryCount
            truthfulStatus == AlertDeliveryStatus.RETRYING -> (existing?.retryCount ?: 0) + 1
            else -> existing?.retryCount ?: 0
        }
        val failureReason = when {
            input.status == AlertDeliveryStatus.DELIVERED &&
                !supportsDeliveryReceipt(input.channel) -> DeliveryFailureReason.UNSUPPORTED_DELIVERY_RECEIPT
            truthfulStatus == AlertDeliveryStatus.FAILED -> input.failureReason ?: DeliveryFailureReason.UNKNOWN
            truthfulStatus == AlertDeliveryStatus.SENT ||
                truthfulStatus == AlertDeliveryStatus.DELIVERED -> null
            else -> input.failureReason ?: existing?.failureReason
        }

        return GuardianDelivery(
            guardianId = input.guardianId,
            status = truthfulStatus,
            updatedAtMillis = input.timestamp,
            channel = input.channel,
            incidentId = input.incidentId ?: existing?.incidentId,
            failureReason = failureReason,
            retryCount = retryCount,
            acknowledgementStatus = existing?.acknowledgementStatus
                ?: GuardianAcknowledgementStatus.NOT_ACKNOWLEDGED,
            acknowledgedAtMillis = existing?.acknowledgedAtMillis,
            guardianResponse = existing?.guardianResponse
        )
    }

    private fun applyAcknowledgementEvent(
        existing: GuardianDelivery?,
        input: EmergencyInput.GuardianAcknowledged
    ): GuardianDelivery {
        if (existing != null && !sameIncident(existing.incidentId, input.incidentId)) return existing
        val existingAckAt = existing?.acknowledgedAtMillis
        if (existingAckAt != null && input.timestamp < existingAckAt) return existing

        return GuardianDelivery(
            guardianId = input.guardianId,
            status = existing?.status ?: AlertDeliveryStatus.NOT_STARTED,
            updatedAtMillis = maxOf(existing?.updatedAtMillis ?: input.timestamp, input.timestamp),
            channel = input.channel,
            incidentId = input.incidentId ?: existing?.incidentId,
            failureReason = existing?.failureReason,
            retryCount = existing?.retryCount ?: 0,
            acknowledgementStatus = GuardianAcknowledgementStatus.ACKNOWLEDGED,
            acknowledgedAtMillis = input.timestamp,
            guardianResponse = input.response ?: existing?.guardianResponse
        )
    }

    private fun sameIncident(existingIncidentId: Long?, incomingIncidentId: Long?): Boolean =
        existingIncidentId == null || incomingIncidentId == null || existingIncidentId == incomingIncidentId

    private fun supportsDeliveryReceipt(channel: DeliveryChannel): Boolean = when (channel) {
        DeliveryChannel.SMS -> true
        DeliveryChannel.PHONE_CALL_REQUEST -> false
    }

    private fun truthfulDeliveryStatus(
        status: AlertDeliveryStatus,
        channel: DeliveryChannel
    ): AlertDeliveryStatus = when {
        status == AlertDeliveryStatus.ACKNOWLEDGED -> AlertDeliveryStatus.SENT
        status == AlertDeliveryStatus.DELIVERED && !supportsDeliveryReceipt(channel) -> AlertDeliveryStatus.SENT
        else -> status
    }

    private fun CommunicationState.withGuardianDeliveries(
        deliveries: Map<String, GuardianDelivery>
    ): CommunicationState {
        val aggregate = aggregateGuardianState(deliveries.values)
        return copy(
            guardianDeliveries = deliveries,
            guardianAggregateState = aggregate,
            guardianAlertStatus = aggregateLegacyAlertStatus(deliveries.values, aggregate)
        )
    }

    private fun aggregateGuardianState(deliveries: Collection<GuardianDelivery>): GuardianAggregateState {
        if (deliveries.any { it.acknowledgementStatus == GuardianAcknowledgementStatus.ACKNOWLEDGED }) {
            return GuardianAggregateState.ACKNOWLEDGED
        }
        if (deliveries.isEmpty() || deliveries.all { it.status == AlertDeliveryStatus.NOT_STARTED }) {
            return GuardianAggregateState.NOT_STARTED
        }
        if (deliveries.all { it.status == AlertDeliveryStatus.FAILED }) {
            return GuardianAggregateState.ALL_FAILED
        }
        val pendingStatuses = setOf(
            AlertDeliveryStatus.QUEUED,
            AlertDeliveryStatus.SENDING,
            AlertDeliveryStatus.RETRYING
        )
        if (deliveries.all { it.status in pendingStatuses }) {
            return GuardianAggregateState.PENDING
        }
        val hasTerminalFailure = deliveries.any { it.status == AlertDeliveryStatus.FAILED }
        val hasPending = deliveries.any { it.status in pendingStatuses }
        val hasDelivered = deliveries.any { it.status == AlertDeliveryStatus.DELIVERED }
        val hasSent = deliveries.any { it.status == AlertDeliveryStatus.SENT }
        val hasReached = hasDelivered || hasSent
        return when {
            hasTerminalFailure && hasPending -> GuardianAggregateState.PARTIAL
            hasReached && (hasTerminalFailure || hasPending) -> GuardianAggregateState.PARTIAL
            hasDelivered -> GuardianAggregateState.DELIVERED
            hasSent -> GuardianAggregateState.SENT
            else -> GuardianAggregateState.PENDING
        }
    }

    private fun aggregateLegacyAlertStatus(
        deliveries: Collection<GuardianDelivery>,
        aggregate: GuardianAggregateState
    ): AlertDeliveryStatus = when {
        aggregate == GuardianAggregateState.ACKNOWLEDGED -> AlertDeliveryStatus.ACKNOWLEDGED
        aggregate == GuardianAggregateState.ALL_FAILED -> AlertDeliveryStatus.FAILED
        aggregate == GuardianAggregateState.NOT_STARTED -> AlertDeliveryStatus.NOT_STARTED
        deliveries.any { it.status == AlertDeliveryStatus.DELIVERED } -> AlertDeliveryStatus.DELIVERED
        deliveries.any { it.status == AlertDeliveryStatus.SENT } -> AlertDeliveryStatus.SENT
        deliveries.any { it.status == AlertDeliveryStatus.SENDING } -> AlertDeliveryStatus.SENDING
        deliveries.any { it.status == AlertDeliveryStatus.RETRYING } -> AlertDeliveryStatus.RETRYING
        else -> AlertDeliveryStatus.QUEUED
    }

    const val INITIAL_INTERACTION_TIMEOUT_MS: Long = 15_000L
    const val UNRESPONSIVE_CONFIRMATION_MS: Long = 45_000L
}
