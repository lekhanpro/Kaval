package com.kaval.app.data.local.entities

import com.kaval.app.domain.model.AlertDeliveryStatus
import com.kaval.app.domain.model.ClosureStatus
import com.kaval.app.domain.model.CommunicationState
import com.kaval.app.domain.model.ConnectivityStatus
import com.kaval.app.domain.model.DeliveryChannel
import com.kaval.app.domain.model.DeliveryFailureReason
import com.kaval.app.domain.model.EmergencyInput
import com.kaval.app.domain.model.EmergencyLocation
import com.kaval.app.domain.model.EmergencyLocationStatus
import com.kaval.app.domain.model.EmergencyServiceContactStatus
import com.kaval.app.domain.model.EmergencySessionState
import com.kaval.app.domain.model.EvidenceCondition
import com.kaval.app.domain.model.EvidencePolicy
import com.kaval.app.domain.model.GuardStateMachine
import com.kaval.app.domain.model.GuardianAcknowledgementStatus
import com.kaval.app.domain.model.GuardianDelivery
import com.kaval.app.domain.model.GuidanceMode
import com.kaval.app.domain.model.HazardType
import com.kaval.app.domain.model.ImmediateNeed
import com.kaval.app.domain.model.IncidentLifecycle
import com.kaval.app.domain.model.InteractionMode
import com.kaval.app.domain.model.LocationEvidenceSource
import com.kaval.app.domain.model.PassiveModeReason
import com.kaval.app.domain.model.RiskLevel
import com.kaval.app.domain.model.SafetyAnswer
import com.kaval.app.domain.model.TransitionResult
import com.kaval.app.domain.model.TriggerMethod
import com.kaval.app.domain.model.UserSafetyState
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

private const val ACTIVE_SESSION_SNAPSHOT_VERSION = 1

sealed interface EmergencySessionRecoveryResult {
    data object NoActiveSession : EmergencySessionRecoveryResult
    data class Recovered(
        val incidentId: Long,
        val state: EmergencySessionState,
        val escalation: RecoveredEscalation
    ) : EmergencySessionRecoveryResult
    data class CorruptStoredSession(val reason: String) : EmergencySessionRecoveryResult
    data class UnsupportedStoredVersion(val version: Int) : EmergencySessionRecoveryResult
}

data class RecoveredEscalation(
    val deadlineAtMillis: Long?,
    val remainingMillis: Long?,
    val overdue: Boolean
) {
    companion object {
        fun from(deadlineAtMillis: Long?, nowMillis: Long): RecoveredEscalation {
            val remaining = deadlineAtMillis?.let { (it - nowMillis).coerceAtLeast(0L) }
            return RecoveredEscalation(
                deadlineAtMillis = deadlineAtMillis,
                remainingMillis = remaining,
                overdue = deadlineAtMillis?.let { nowMillis > it } == true
            )
        }
    }
}

fun EmergencySessionState.toActiveEntity(
    incidentId: Long,
    escalationDeadlineAtMillis: Long? = null
): ActiveEmergencySessionEntity = ActiveEmergencySessionEntity(
    snapshotVersion = ACTIVE_SESSION_SNAPSHOT_VERSION,
    incidentId = incidentId,
    sessionId = sessionId,
    triggerMethod = triggerMethod?.name,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
    lifecycle = lifecycle.name,
    closureStatus = closureStatus.name,
    interactionMode = interactionMode.name,
    passiveModeReason = passiveModeReason.name,
    interactionPromptPresentedAtMillis = interactionPromptPresentedAtMillis,
    passiveModeStartedAtMillis = passiveModeStartedAtMillis,
    lastUserInteractionAtMillis = lastUserInteractionAtMillis,
    riskLevel = riskLevel.name,
    guidanceMode = guidanceMode.name,
    immediateNeed = immediateNeed?.name,
    activeHazards = encodeHazards(activeHazards),
    currentInstructionId = currentInstructionId,
    currentPromptId = currentPromptId,
    locationStatus = location.status.name,
    locationAccuracyMeters = location.accuracyMeters,
    locationCapturedAtMillis = location.capturedAtMillis,
    locationSource = location.source,
    locationEvidenceSource = location.evidenceSource.name,
    locationIsLastKnown = location.isLastKnown,
    locationCondition = location.condition.name,
    connectivityStatus = connectivityStatus.name,
    guardianDeliveries = encodeGuardianDeliveries(communication.guardianDeliveries.values),
    emergencyServiceContactStatus = communication.emergencyServiceContactStatus.name,
    userSafetyState = communication.userSafetyState.name,
    escalationDeadlineAtMillis = escalationDeadlineAtMillis
)

fun ActiveEmergencySessionEntity?.recoverEmergencySession(
    nowMillis: Long,
    policy: EvidencePolicy = EvidencePolicy.Default
): EmergencySessionRecoveryResult {
    val entity = this ?: return EmergencySessionRecoveryResult.NoActiveSession
    if (entity.snapshotVersion != ACTIVE_SESSION_SNAPSHOT_VERSION) {
        return EmergencySessionRecoveryResult.UnsupportedStoredVersion(entity.snapshotVersion)
    }
    if (entity.incidentId <= 0L) return EmergencySessionRecoveryResult.CorruptStoredSession("Invalid incident id")
    if (entity.sessionId.isBlank()) return EmergencySessionRecoveryResult.CorruptStoredSession("Missing session id")
    if (entity.createdAtMillis <= 0L || entity.updatedAtMillis < entity.createdAtMillis) {
        return EmergencySessionRecoveryResult.CorruptStoredSession("Invalid timestamps")
    }

    val lifecycle = parseEnum<IncidentLifecycle>(entity.lifecycle)
        ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown lifecycle")
    if (lifecycle == IncidentLifecycle.CLOSED) return EmergencySessionRecoveryResult.NoActiveSession

    val triggerMethod = entity.triggerMethod?.let {
        parseEnum<TriggerMethod>(it)
            ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown trigger method")
    }
    val location = recoverLocation(entity, nowMillis, policy)
        ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Invalid location")
    val hazards = decodeHazards(entity.activeHazards)
        ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Malformed hazards")
    val deliveries = decodeGuardianDeliveries(entity.guardianDeliveries)
        ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Malformed guardian deliveries")

    val base = EmergencySessionState(
        sessionId = entity.sessionId,
        lifecycle = lifecycle,
        triggerMethod = triggerMethod,
        interactionMode = parseEnum<InteractionMode>(entity.interactionMode)
            ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown interaction mode"),
        riskLevel = parseEnum<RiskLevel>(entity.riskLevel)
            ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown risk level"),
        immediateNeed = entity.immediateNeed?.let {
            parseEnum<ImmediateNeed>(it)
                ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown immediate need")
        },
        activeHazards = hazards,
        guidanceMode = parseEnum<GuidanceMode>(entity.guidanceMode)
            ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown guidance mode"),
        currentInstructionId = entity.currentInstructionId,
        currentPromptId = entity.currentPromptId,
        location = location,
        communication = CommunicationState(
            emergencyServiceContactStatus = parseEnum<EmergencyServiceContactStatus>(
                entity.emergencyServiceContactStatus
            ) ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown service contact status"),
            userSafetyState = parseEnum<UserSafetyState>(entity.userSafetyState)
                ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown user safety state")
        ),
        connectivityStatus = parseEnum<ConnectivityStatus>(entity.connectivityStatus)
            ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown connectivity status"),
        createdAtMillis = entity.createdAtMillis,
        updatedAtMillis = entity.updatedAtMillis,
        lastUserInteractionAtMillis = entity.lastUserInteractionAtMillis,
        interactionPromptPresentedAtMillis = entity.interactionPromptPresentedAtMillis,
        passiveModeReason = parseEnum<PassiveModeReason>(entity.passiveModeReason)
            ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown passive reason"),
        passiveModeStartedAtMillis = entity.passiveModeStartedAtMillis,
        closureStatus = parseEnum<ClosureStatus>(entity.closureStatus)
            ?: return EmergencySessionRecoveryResult.CorruptStoredSession("Unknown closure status")
    )
    val recoveredWithDeliveries = deliveries.fold(base) { state, delivery ->
        val delivered = GuardStateMachine.reduce(
            state,
            EmergencyInput.GuardianDeliveryChanged(
                guardianId = delivery.guardianId,
                status = delivery.status,
                timestamp = delivery.updatedAtMillis,
                channel = delivery.channel,
                incidentId = delivery.incidentId,
                failureReason = delivery.failureReason,
                retryCount = delivery.retryCount
            )
        )
        if (delivery.acknowledgementStatus == GuardianAcknowledgementStatus.ACKNOWLEDGED) {
            GuardStateMachine.reduce(
                delivered,
                EmergencyInput.GuardianAcknowledged(
                    guardianId = delivery.guardianId,
                    timestamp = delivery.acknowledgedAtMillis ?: delivery.updatedAtMillis,
                    channel = delivery.channel,
                    incidentId = delivery.incidentId,
                    response = null
                )
            )
        } else {
            delivered
        }
    }.copy(updatedAtMillis = entity.updatedAtMillis)

    return EmergencySessionRecoveryResult.Recovered(
        incidentId = entity.incidentId,
        state = recoveredWithDeliveries,
        escalation = RecoveredEscalation.from(entity.escalationDeadlineAtMillis, nowMillis)
    )
}

private fun recoverLocation(
    entity: ActiveEmergencySessionEntity,
    nowMillis: Long,
    policy: EvidencePolicy
): EmergencyLocation? {
    val condition = parseEnum<EvidenceCondition>(entity.locationCondition) ?: return null
    val status = parseEnum<EmergencyLocationStatus>(entity.locationStatus) ?: return null
    val source = parseEnum<LocationEvidenceSource>(entity.locationEvidenceSource) ?: return null
    val recoveredCondition = when {
        condition == EvidenceCondition.UNAVAILABLE -> condition
        entity.locationCapturedAtMillis != null &&
            nowMillis - entity.locationCapturedAtMillis > policy.locationFreshnessThresholdMillis ->
            EvidenceCondition.STALE
        else -> condition
    }
    val recoveredStatus = when {
        recoveredCondition == EvidenceCondition.STALE -> EmergencyLocationStatus.STALE
        else -> status
    }
    return EmergencyLocation(
        latitude = null,
        longitude = null,
        accuracyMeters = entity.locationAccuracyMeters,
        capturedAtMillis = entity.locationCapturedAtMillis,
        source = entity.locationSource,
        status = recoveredStatus,
        freshnessMillis = entity.locationCapturedAtMillis?.let { (nowMillis - it).coerceAtLeast(0L) },
        evidenceSource = source,
        isLastKnown = entity.locationIsLastKnown,
        condition = recoveredCondition
    )
}

private inline fun <reified T : Enum<T>> parseEnum(value: String): T? =
    enumValues<T>().firstOrNull { it.name == value }

private fun encodeHazards(hazards: Map<HazardType, SafetyAnswer>): String =
    hazards.entries.joinToString(";") { "${it.key.name}=${it.value.name}" }

private fun decodeHazards(encoded: String): Map<HazardType, SafetyAnswer>? {
    if (encoded.isBlank()) return emptyMap()
    return encoded.split(";").associate { entry ->
        val parts = entry.split("=", limit = 2)
        if (parts.size != 2) return null
        val hazard = parseEnum<HazardType>(parts[0]) ?: return null
        val answer = parseEnum<SafetyAnswer>(parts[1]) ?: return null
        hazard to answer
    }
}

private fun encodeGuardianDeliveries(deliveries: Collection<GuardianDelivery>): String =
    deliveries.joinToString("\n") { delivery ->
        listOf(
            enc(delivery.guardianId),
            delivery.channel.name,
            delivery.status.name,
            delivery.updatedAtMillis.toString(),
            delivery.incidentId?.toString().orEmpty(),
            delivery.failureReason?.name.orEmpty(),
            delivery.retryCount.toString(),
            delivery.acknowledgementStatus.name,
            delivery.acknowledgedAtMillis?.toString().orEmpty()
        ).joinToString("|")
    }

private fun decodeGuardianDeliveries(encoded: String): List<GuardianDelivery>? {
    if (encoded.isBlank()) return emptyList()
    return encoded.lines().filter { it.isNotBlank() }.map { line ->
        val parts = line.split("|")
        if (parts.size != 9) return null
        GuardianDelivery(
            guardianId = dec(parts[0]),
            channel = parseEnum<DeliveryChannel>(parts[1]) ?: return null,
            status = parseEnum<AlertDeliveryStatus>(parts[2]) ?: return null,
            updatedAtMillis = parts[3].toLongOrNull() ?: return null,
            incidentId = parts[4].takeIf { it.isNotBlank() }?.toLongOrNull(),
            failureReason = parts[5].takeIf { it.isNotBlank() }?.let {
                parseEnum<DeliveryFailureReason>(it) ?: return null
            },
            retryCount = parts[6].toIntOrNull() ?: return null,
            acknowledgementStatus = parseEnum<GuardianAcknowledgementStatus>(parts[7]) ?: return null,
            acknowledgedAtMillis = parts[8].takeIf { it.isNotBlank() }?.toLongOrNull()
        )
    }
}

private fun enc(value: String): String =
    URLEncoder.encode(value, StandardCharsets.UTF_8.name())

private fun dec(value: String): String =
    URLDecoder.decode(value, StandardCharsets.UTF_8.name())
