package com.kaval.app.presentation.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kaval.app.domain.model.ClosureStatus
import com.kaval.app.domain.model.EmergencyLocationStatus
import com.kaval.app.domain.model.EmergencyOutputPolicy
import com.kaval.app.domain.model.EmergencySessionState
import com.kaval.app.domain.model.GuardPlaybooks
import com.kaval.app.domain.model.GuardResponse
import com.kaval.app.domain.model.HazardType
import com.kaval.app.domain.model.ImmediateNeed
import com.kaval.app.domain.model.IncidentLifecycle
import com.kaval.app.domain.model.InteractionMode
import com.kaval.app.domain.model.SafetyAnswer
import com.kaval.app.presentation.EmergencyFlowViewModel
import com.kaval.app.presentation.KavalUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val EmergencyBackground = Color(0xFF090D0C)
private val EmergencyRed = Color(0xFFD85050)
private val EmergencyGreen = Color(0xFF23836E)
private val EmergencyAmber = Color(0xFFD88B2F)
private val EmergencySurface = Color(0xFF141A18)
private val EmergencySurfaceRaised = Color(0xFF202824)
private val EmergencyMuted = Color(0xFFABB5AF)

@Composable
fun EmergencyFlowScreen(
    incidentId: Long,
    state: KavalUiState,
    onGuardianUpdate: (String, String) -> Unit,
    onSafe: () -> Unit,
    onStopRecording: () -> Unit,
    onMinimise: () -> Unit,
    flowViewModel: EmergencyFlowViewModel = viewModel()
) {
    BackHandler(enabled = true) {}
    val context = LocalContext.current
    val flow by flowViewModel.state.collectAsStateWithLifecycle()

    val currentState by rememberUpdatedState(state)
    val call112 = {
        // Only record the call screen as opened when it really was.
        if (context.openExternal(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")), "No phone app found. Dial 112 from another phone.")) {
            flowViewModel.markCallUiOpened()
        }
    }

    LaunchedEffect(incidentId) {
        flowViewModel.attachIncidentId(incidentId)
        // A fix ages even when no new one arrives.
        while (incidentId > 0L) {
            delay(LOCATION_AGE_CHECK_MS)
            flowViewModel.syncFromAppState(currentState, incidentId)
        }
    }

    if (incidentId <= 0L) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EmergencyBackground)
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Emergency session unavailable. Return home and trigger SOS again.",
                color = Color.White,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            )
        }
        return
    }

    val incidentAlert = state.alerts.firstOrNull { it.id == incidentId }

    LaunchedEffect(
        state.locationState.location,
        state.locationState.status,
        state.locationState.permissionLevel,
        incidentAlert?.smsStatus
    ) {
        flowViewModel.syncFromAppState(state, incidentId)
    }

    LaunchedEffect(flow.session.pendingGuardianSummary) {
        flowViewModel.takePendingGuardianSummary()?.let { summary ->
            onGuardianUpdate("GUARD_STATE_UPDATE", summary)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EmergencyBackground)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                EmergencyHeader(flow.session)
            }
            item {
                EmergencyStatusPanel(state, flow.session, incidentId)
            }
            when {
                flow.session.lifecycle == IncidentLifecycle.AUTO_PROTECTION ||
                    flow.session.interactionMode == InteractionMode.UNKNOWN -> {
                    item {
                        AutoProtectionStep(
                            seconds = flow.responseSeconds,
                            onFull = { flowViewModel.selectInteraction(InteractionMode.FULL) },
                            onDiscreet = { flowViewModel.selectInteraction(InteractionMode.DISCREET) },
                            onSilent = { flowViewModel.selectInteraction(InteractionMode.SILENT_PASSIVE) },
                            onCannotRespond = flowViewModel::cannotRespondSafely,
                            onCall112 = call112
                        )
                    }
                }

                flow.session.lifecycle == IncidentLifecycle.CLOSURE_PENDING ||
                    flow.session.closureStatus == ClosureStatus.CONFIRMATION_REQUIRED -> {
                    item {
                        ClosureStep(
                            holdSeconds = flow.closureHoldSeconds,
                            onHold = { flowViewModel.startSecureClosureHold(onSafe) },
                            onHoldCancel = flowViewModel::cancelSecureClosureHold,
                            onContinue = flowViewModel::markStabilising,
                            onDanger = flowViewModel::dangerReturned
                        )
                    }
                }

                flow.session.interactionMode == InteractionMode.SILENT_PASSIVE ||
                    flow.session.interactionMode == InteractionMode.UNRESPONSIVE -> {
                    item {
                        SilentPassiveStep(
                            outputPolicy = flow.outputPolicy,
                            onCall112 = call112,
                            onDanger = {
                                flowViewModel.dangerWorsening()
                                onGuardianUpdate(
                                    "DANGER_ESCALATED",
                                    "User cannot safely interact. Keep monitoring live location and consider calling 112."
                                )
                            },
                            onClosure = flowViewModel::requestClosure,
                            onMinimise = onMinimise
                        )
                    }
                }

                flow.session.immediateNeed == null -> {
                    item {
                        ImmediateNeedStep(
                            onNeed = flowViewModel::selectNeed,
                            onDanger = flowViewModel::dangerWorsening
                        )
                    }
                }

                flow.session.currentPromptId == "hazard_blocked" -> {
                    item {
                        HazardBlockedStep(
                            onCannot = flowViewModel::cannotRespondSafely,
                            onDanger = flowViewModel::dangerWorsening,
                            onMonitor = flowViewModel::markStabilising
                        )
                    }
                }

                flow.session.currentPromptId?.startsWith("hazard_") == true -> {
                    val hazard = nextHazard(flow.session)
                    item {
                        HazardGateStep(
                            hazard = hazard,
                            onAnswer = { answer -> flowViewModel.reportHazard(hazard, answer) },
                            onDanger = flowViewModel::dangerWorsening
                        )
                    }
                }

                flow.session.lifecycle == IncidentLifecycle.STABILISING ||
                    flow.session.lifecycle == IncidentLifecycle.SAFE_HANDOVER -> {
                    item {
                        StabilisationStep(
                            session = flow.session,
                            onDangerReturned = flowViewModel::dangerReturned,
                            onContinue = flowViewModel::markStabilising,
                            onWithSafePerson = flowViewModel::requestSafeHandover,
                            onClosure = flowViewModel::requestClosure
                        )
                    }
                }

                else -> {
                    item {
                        ApprovedInstructionStep(
                            session = flow.session,
                            onDirections = {
                                state.locationState.location?.mapsLink?.let { link ->
                                    context.openExternal(Intent(Intent.ACTION_VIEW, Uri.parse(link)), "No maps app found")
                                }
                            },
                            onDanger = {
                                flowViewModel.dangerWorsening()
                                onGuardianUpdate(
                                    "DANGER_ESCALATED",
                                    "Danger increased during GUARD guidance. Monitor location and call immediately if needed."
                                )
                            },
                            onResponse = flowViewModel::respondToInstruction
                        )
                    }
                }
            }
            item {
                FooterActions(
                    onCall112 = call112,
                    onStopRecording = onStopRecording,
                    onClosure = flowViewModel::requestClosure
                )
            }
        }
    }
}

@Composable
private fun EmergencyHeader(session: EmergencySessionState) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "SOS active",
            color = EmergencyRed,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            headerTitle(session),
            color = Color.White,
            fontSize = 27.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Session ${session.sessionId.take(8)} - ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(session.createdAtMillis.takeIf { it > 0 } ?: System.currentTimeMillis()))}",
            color = EmergencyMuted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun EmergencyStatusPanel(state: KavalUiState, session: EmergencySessionState, incidentId: Long) {
    val alert = state.alerts.firstOrNull { it.id == incidentId }
    Surface(color = EmergencySurface, shape = RoundedCornerShape(10.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Automatic protection", color = Color.White, fontWeight = FontWeight.SemiBold)
            StatusRow("Guardian alerts", guardianStatusLabel(session, alert?.smsStatus))
            StatusRow("Location", locationStatusLabel(session.location.status, alert?.locationLabel))
            StatusRow("112", emergencyServiceLabel(session))
            StatusRow(
                "Live tracking",
                state.trackingUploadState.label(System.currentTimeMillis())
            )
            StatusRow(
                "Audio evidence",
                if (alert?.audioFilePath != null) "Saved locally" else "Recording starting or disabled"
            )
        }
    }
}

@Composable
internal fun AutoProtectionStep(
    seconds: Int,
    onFull: () -> Unit,
    onDiscreet: () -> Unit,
    onSilent: () -> Unit,
    onCannotRespond: () -> Unit,
    onCall112: () -> Unit
) {
    EmergencyCard {
        Text(
            "Can you safely use your phone?",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { contentDescription = "Question: Can you safely use your phone?" }
        )
        Text(
            "Guardian alerting and location updates have already started. Choose the safest way to continue.",
            color = EmergencyMuted,
            lineHeight = 20.sp
        )
        LinearProgressIndicator(
            progress = { (15 - seconds).coerceIn(0, 15) / 15f },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Response timer: ${seconds} seconds remaining" },
            color = EmergencyAmber,
            trackColor = EmergencySurfaceRaised
        )
        Text(
            "Silent monitoring starts in ${seconds.coerceAtLeast(0)}s if there is no response.",
            color = EmergencyMuted,
            fontSize = 12.sp
        )
        EmergencyButton(
            "Yes",
            EmergencyGreen,
            onFull,
            modifier = Modifier.semantics { contentDescription = "Yes, I can safely use my phone" }
        )
        EmergencyButton(
            "Only discreetly",
            EmergencyAmber,
            onDiscreet,
            modifier = Modifier.semantics { contentDescription = "I can only use my phone discreetly" }
        )
        EmergencyButton(
            "Stay silent",
            EmergencySurfaceRaised,
            onSilent,
            modifier = Modifier.semantics { contentDescription = "I need to stay silent" }
        )
        EmergencyButton(
            "Call 112",
            EmergencyRed,
            onCall112,
            modifier = Modifier.semantics { contentDescription = "Call emergency services 112" }
        )
        TextButton(onClick = onCannotRespond, modifier = Modifier.fillMaxWidth()) {
            Text("I cannot answer safely", color = EmergencyMuted)
        }
    }
}

@Composable
private fun ImmediateNeedStep(onNeed: (ImmediateNeed) -> Unit, onDanger: () -> Unit) {
    EmergencyCard {
        Text("What do you need right now?", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Tap one option. No typing is needed.", color = EmergencyMuted)
        EmergencyButton("Help me move away", EmergencyGreen, { onNeed(ImmediateNeed.MOVE_AWAY) })
        EmergencyButton("I cannot move", EmergencyAmber, { onNeed(ImmediateNeed.CANNOT_MOVE) })
        EmergencyButton("Someone is injured", EmergencyRed, { onNeed(ImmediateNeed.INJURY_HELP) })
        EmergencyButton("Monitor me", EmergencySurfaceRaised, { onNeed(ImmediateNeed.MONITOR_ONLY) })
        TextButton(onClick = onDanger, modifier = Modifier.fillMaxWidth()) {
            Text("Danger is increasing", color = EmergencyRed)
        }
    }
}

@Composable
private fun HazardGateStep(
    hazard: HazardType,
    onAnswer: (SafetyAnswer) -> Unit,
    onDanger: () -> Unit
) {
    EmergencyCard {
        Text("Before this action", color = EmergencyRed, fontWeight = FontWeight.Bold)
        Text(
            "Is there ${hazardLabel(hazard)} near you?",
            color = Color.White,
            fontSize = 23.sp,
            lineHeight = 29.sp,
            fontWeight = FontWeight.Bold
        )
        EmergencyButton("Yes", EmergencyRed, { onAnswer(SafetyAnswer.YES) })
        EmergencyButton("No", EmergencyGreen, { onAnswer(SafetyAnswer.NO) })
        EmergencyButton("Not sure", EmergencyAmber, { onAnswer(SafetyAnswer.NOT_SURE) })
        EmergencyButton("Cannot answer safely", EmergencySurfaceRaised, { onAnswer(SafetyAnswer.CANNOT_ANSWER_SAFELY) })
        TextButton(onClick = onDanger, modifier = Modifier.fillMaxWidth()) {
            Text("Danger is increasing", color = EmergencyRed)
        }
    }
}

@Composable
private fun HazardBlockedStep(
    onCannot: () -> Unit,
    onDanger: () -> Unit,
    onMonitor: () -> Unit
) {
    EmergencyCard {
        Icon(Icons.Default.Warning, contentDescription = null, tint = EmergencyAmber)
        Text(
            "That action may not be safe right now.",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Do not move into a hazard. Keep monitoring active and choose the safest available response.",
            color = EmergencyMuted,
            lineHeight = 20.sp
        )
        EmergencyButton("I cannot do this", EmergencySurfaceRaised, onCannot)
        EmergencyButton("Danger is increasing", EmergencyRed, onDanger)
        EmergencyButton("Continue monitoring", EmergencyGreen, onMonitor)
    }
}

@Composable
private fun ApprovedInstructionStep(
    session: EmergencySessionState,
    onDirections: () -> Unit,
    onDanger: () -> Unit,
    onResponse: (GuardResponse) -> Unit
) {
    val instruction = session.currentInstruction ?: GuardPlaybooks.firstInstructionFor(session.guidanceMode)
    EmergencyCard {
        Text("GUARD guidance", color = EmergencyRed, fontWeight = FontWeight.Bold)
        Text(instruction.text, color = Color.White, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
        Text("Instruction source: approved local playbook ${instruction.playbookId}", color = EmergencyMuted, fontSize = 12.sp)
        instruction.availableResponses.take(4).forEach { response ->
            when (response) {
                GuardResponse.START_DIRECTIONS -> EmergencyButton("Start directions", EmergencyGreen, onClick = {
                    onDirections()
                    onResponse(GuardResponse.START_DIRECTIONS)
                })
                GuardResponse.CANNOT_DO_THIS -> EmergencyButton("I cannot do this", EmergencySurfaceRaised, onClick = {
                    onResponse(GuardResponse.CANNOT_DO_THIS)
                })
                GuardResponse.DANGER_INCREASING -> EmergencyButton("Danger is increasing", EmergencyRed, onDanger)
                GuardResponse.CONTINUE_MONITORING -> EmergencyButton("Continue monitoring", EmergencyGreen, onClick = {
                    onResponse(GuardResponse.CONTINUE_MONITORING)
                })
                GuardResponse.WITH_SAFE_PERSON -> EmergencyButton("I am with someone safe", EmergencyGreen, onClick = {
                    onResponse(GuardResponse.WITH_SAFE_PERSON)
                })
                GuardResponse.HOLD_TO_END_SOS -> Unit
            }
        }
        EmergencyButton("I reached a safer place", EmergencyGreen, onClick = {
            onResponse(GuardResponse.WITH_SAFE_PERSON)
        })
    }
}

@Composable
private fun SilentPassiveStep(
    outputPolicy: EmergencyOutputPolicy,
    onCall112: () -> Unit,
    onDanger: () -> Unit,
    onClosure: () -> Unit,
    onMinimise: () -> Unit
) {
    EmergencyCard {
        Text(
            if (outputPolicy.isFullySilent) "Silent monitoring active" else "Discreet mode active",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            if (outputPolicy.nonessentialQuestionsAllowed)
                "Minimal alerts. Location sharing and guardian alerts remain active."
            else
                "No more questions will be asked. Location sharing and guardian alert status stay active.",
            color = EmergencyMuted,
            lineHeight = 20.sp
        )
        EmergencyButton("Call 112", EmergencyRed, onCall112)
        EmergencyButton("Danger is increasing", EmergencyRed, onDanger)
        EmergencyButton("Request safe closure", EmergencySurfaceRaised, onClosure)
        if (outputPolicy.isFullySilent) {
            TextButton(onClick = onMinimise, modifier = Modifier.fillMaxWidth()) {
                Text("Minimise screen", color = EmergencyMuted)
            }
        }
    }
}

@Composable
private fun StabilisationStep(
    session: EmergencySessionState,
    onDangerReturned: () -> Unit,
    onContinue: () -> Unit,
    onWithSafePerson: () -> Unit,
    onClosure: () -> Unit
) {
    EmergencyCard {
        Text(
            if (session.lifecycle == IncidentLifecycle.SAFE_HANDOVER) "Safe handover" else "Monitoring continues",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Kaval does not close SOS automatically. Guardian status, 112 access, and location sharing remain visible.",
            color = EmergencyMuted,
            lineHeight = 20.sp
        )
        EmergencyButton("Danger returned", EmergencyRed, onDangerReturned)
        EmergencyButton("Continue monitoring", EmergencyGreen, onContinue)
        EmergencyButton("I am with someone safe", EmergencyGreen, onWithSafePerson)
        EmergencyButton("Request end SOS", EmergencySurfaceRaised, onClosure)
    }
}

@Composable
internal fun ClosureStep(
    holdSeconds: Int,
    onHold: () -> Unit,
    onHoldCancel: () -> Unit,
    onContinue: () -> Unit,
    onDanger: () -> Unit
) {
    val currentOnHold by rememberUpdatedState(onHold)
    val currentOnHoldCancel by rememberUpdatedState(onHoldCancel)
    EmergencyCard {
        Text("Are you safe enough to stop sharing?", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("A single tap will not end SOS. Press the end control and keep holding for three seconds.", color = EmergencyMuted)
        Surface(
            color = EmergencyRed,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            currentOnHold()
                            tryAwaitRelease()
                            currentOnHoldCancel()
                        }
                    )
                }
                .semantics {
                    contentDescription = "Hold to end SOS"
                    role = Role.Button
                    // TalkBack cannot hold a finger down: its long-press action
                    // starts the countdown, and "Cancel end request" stops it.
                    onLongClick("End SOS after three seconds") {
                        currentOnHold()
                        true
                    }
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    if (holdSeconds > 0) "Ending in ${3 - holdSeconds + 1}" else "Hold to end SOS",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        TextButton(onClick = onHoldCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Cancel end request", color = EmergencyMuted)
        }
        EmergencyButton("Continue monitoring", EmergencyGreen, onContinue)
        EmergencyButton("Danger returned", EmergencyRed, onDanger)
    }
}

@Composable
private fun FooterActions(onCall112: () -> Unit, onStopRecording: () -> Unit, onClosure: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        EmergencyGhostButton("Call 112", onCall112, Modifier.weight(1f))
        EmergencyGhostButton("Stop recording", onStopRecording, Modifier.weight(1f))
    }
    Spacer(Modifier.height(8.dp))
    EmergencyGhostButton("Request end SOS", onClosure)
}

@Composable
private fun EmergencyCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = EmergencySurface, shape = RoundedCornerShape(12.dp)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = EmergencyMuted, fontSize = 12.sp, modifier = Modifier.weight(0.42f))
        Text(
            value,
            color = Color.White,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun EmergencyButton(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(11.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color)
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun EmergencyGhostButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(11.dp)
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** Opens another app, or says so when the phone has none that can. */
private fun Context.openExternal(intent: Intent, unavailableMessage: String): Boolean = try {
    startActivity(intent)
    true
} catch (_: ActivityNotFoundException) {
    Toast.makeText(this, unavailableMessage, Toast.LENGTH_LONG).show()
    false
}

private const val LOCATION_AGE_CHECK_MS = 30_000L

private fun nextHazard(session: EmergencySessionState): HazardType =
    GuardPlaybooks.nextRelevantHazard(session.guidanceMode, session.activeHazards)
        ?: HazardType.UNKNOWN_HAZARD

private fun hazardLabel(hazard: HazardType): String = when (hazard) {
    HazardType.FIRE -> "fire"
    HazardType.SMOKE -> "smoke"
    HazardType.GAS_OR_FUEL -> "gas or fuel"
    HazardType.ELECTRICITY -> "electrical danger"
    HazardType.MOVING_TRAFFIC -> "moving traffic"
    HazardType.DEEP_WATER -> "deep water"
    HazardType.STRUCTURAL_DAMAGE -> "structural damage"
    HazardType.VIOLENCE -> "violence nearby"
    HazardType.WEAPONS -> "a weapon"
    HazardType.AGGRESSIVE_PERSON -> "an aggressive person"
    HazardType.UNSAFE_CROWD -> "an unsafe crowd"
    HazardType.UNKNOWN_HAZARD -> "an unknown hazard"
}

private fun headerTitle(session: EmergencySessionState): String = when {
    session.lifecycle == IncidentLifecycle.AUTO_PROTECTION -> "Alerting guardians and getting location"
    session.interactionMode == InteractionMode.SILENT_PASSIVE -> "Silent monitoring is active"
    session.lifecycle == IncidentLifecycle.STABILISING -> "Stay visible. Monitoring continues."
    session.lifecycle == IncidentLifecycle.CLOSURE_PENDING -> "Secure closure required"
    session.currentInstruction != null -> session.currentInstruction?.text ?: "Follow GUARD guidance"
    session.immediateNeed == null -> "GUARD will ask only what changes the next action"
    else -> "Checking the safest next step"
}

private fun guardianStatusLabel(session: EmergencySessionState, smsStatus: String?): String {
    val stateMachineStatus = session.communication.guardianAlertStatus.name.lowercase().replace('_', ' ')
    return when (smsStatus) {
        "demo_blocked" -> "Demo mode: not sent"
        "permission_denied" -> "SMS permission denied"
        "queued" -> "Queued"
        "sent" -> "Sent, not acknowledged"
        "delivered" -> "Delivered, not acknowledged"
        "failed" -> "Failed"
        else -> stateMachineStatus.replaceFirstChar { it.titlecase() }
    }
}

private fun locationStatusLabel(status: EmergencyLocationStatus, incidentLabel: String?): String = when (status) {
    EmergencyLocationStatus.UNKNOWN -> incidentLabel ?: "Unknown"
    EmergencyLocationStatus.LAST_KNOWN -> "Last known"
    EmergencyLocationStatus.ACQUIRING -> incidentLabel ?: "Acquiring"
    EmergencyLocationStatus.CURRENT -> "Current"
    EmergencyLocationStatus.LOW_ACCURACY -> "Low accuracy"
    EmergencyLocationStatus.STALE -> "Stale"
    EmergencyLocationStatus.UNAVAILABLE -> "Unavailable"
    EmergencyLocationStatus.PERMISSION_REQUIRED -> "Permission required"
    EmergencyLocationStatus.CONTRADICTORY -> "Conflicting"
}

private fun emergencyServiceLabel(session: EmergencySessionState): String =
    session.communication.emergencyServiceContactStatus.name.lowercase().replace('_', ' ')
        .replaceFirstChar { it.titlecase() }
