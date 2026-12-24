package com.kaval.app.core.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kaval.app.core.theme.KavalColors
import com.kaval.app.core.theme.KavalThemeTokens
import com.kaval.app.domain.model.EmergencyAlert
import com.kaval.app.domain.model.TrustedContact
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay

@Composable
fun KavalGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = KavalThemeTokens.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.radius),
        colors = CardDefaults.cardColors(containerColor = tokens.surface),
        border = BorderStroke(tokens.borderWidth, tokens.border.copy(alpha = if (tokens.isEmergencyContrast) 1f else 0.72f)),
        elevation = CardDefaults.cardElevation(defaultElevation = tokens.cardElevation)
    ) {
        Column(Modifier.padding(tokens.cardPadding), verticalArrangement = Arrangement.spacedBy(tokens.contentSpacing), content = content)
    }
}

@Composable
fun SectionContainer(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = KavalThemeTokens.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(if (tokens.isMinimal) 0.dp else tokens.radius),
        color = tokens.surface,
        border = BorderStroke(tokens.borderWidth, tokens.border.copy(alpha = if (tokens.isEmergencyContrast) 1f else 0.7f))
    ) {
        Column(Modifier.padding(vertical = if (tokens.isMinimal) 2.dp else 6.dp), content = content)
    }
}

@Composable
fun KavalSectionHeader(title: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = KavalColors.Muted)
    }
}

@Composable
fun KavalStatusBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    val tokens = KavalThemeTokens.current
    Text(
        text = text,
        modifier = modifier
            .background(color.copy(alpha = if (tokens.isEmergencyContrast) 0.28f else 0.16f), RoundedCornerShape(if (tokens.isMinimal) 6.dp else 50.dp))
            .border(tokens.borderWidth, color.copy(alpha = if (tokens.isEmergencyContrast) 1f else 0.42f), RoundedCornerShape(if (tokens.isMinimal) 6.dp else 50.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        color = color,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    KavalStatusBadge(text, color, modifier)
}

@Composable
fun KavalPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, emergency: Boolean = false) {
    val tokens = KavalThemeTokens.current
    Button(
        onClick = onClick,
        modifier = modifier.height(tokens.buttonHeight),
        shape = RoundedCornerShape(if (tokens.isMinimal) tokens.innerRadius else tokens.radius),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (emergency) tokens.emergency else tokens.button,
            contentColor = if (emergency) Color.White else tokens.buttonText,
            disabledContainerColor = tokens.disabled,
            disabledContentColor = tokens.textSecondary
        ),
        contentPadding = PaddingValues(horizontal = 18.dp)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PrimaryActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, emergency: Boolean = false) {
    KavalPrimaryButton(text, onClick, modifier, emergency)
}

@Composable
fun KavalSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = KavalThemeTokens.current
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(tokens.buttonHeight - 2.dp),
        shape = RoundedCornerShape(if (tokens.isMinimal) tokens.innerRadius else tokens.radius),
        border = BorderStroke(tokens.borderWidth, tokens.border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = tokens.primary)
    ) {
        Text(text)
    }
}

@Composable
fun SecondaryActionButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    KavalSecondaryButton(text, onClick, modifier)
}

@Composable
fun KavalSOSButton(onActivate: () -> Unit, modifier: Modifier = Modifier) {
    val tokens = KavalThemeTokens.current
    val isPressed = remember { mutableStateOf(false) }
    val hasActivated = remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "sos-pulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "pulse"
    )

    LaunchedEffect(isPressed.value) {
        if (isPressed.value) {
            delay(1_500)
            if (isPressed.value && !hasActivated.value) {
                hasActivated.value = true
                isPressed.value = false
                onActivate()
            }
        } else {
            hasActivated.value = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(112.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(104.dp)
                .scale(pulse)
                .background(tokens.emergency.copy(alpha = if (tokens.isEmergencyContrast) 0.24f else 0.14f), RoundedCornerShape(tokens.radius + 4.dp))
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .scale(if (isPressed.value) 0.96f else 1f)
                .background(tokens.emergency, RoundedCornerShape(tokens.radius))
                .border(tokens.borderWidth + 1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(tokens.radius))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed.value = true
                        waitForUpOrCancellation()
                        if (!hasActivated.value) isPressed.value = false
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Hold for SOS", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text("SMS, live tracking, local recording", color = Color.White.copy(alpha = 0.86f), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun GlobalSOSButton(onActivate: () -> Unit) {
    val tokens = KavalThemeTokens.current
    FloatingActionButton(
        onClick = onActivate,
        containerColor = tokens.emergency,
        contentColor = Color.White,
        shape = if (tokens.isMinimal) RoundedCornerShape(tokens.innerRadius) else CircleShape
    ) {
        Text("SOS", fontWeight = FontWeight.Black)
    }
}

data class KavalNavItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun KavalBottomNavBar(currentRoute: String?, items: List<KavalNavItem>, onNavigate: (String) -> Unit) {
    val tokens = KavalThemeTokens.current
    NavigationBar(containerColor = tokens.navigation, tonalElevation = tokens.cardElevation) {
        items.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.route,
                onClick = { onNavigate(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label, tint = if (currentRoute == item.route) tokens.primary else tokens.icon) },
                label = { Text(item.label) }
            )
        }
    }
}

@Composable
fun SettingsRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    val tokens = KavalThemeTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(tokens.navigationSelected, RoundedCornerShape(if (tokens.isMinimal) 6.dp else 50.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tokens.icon)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = KavalColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = KavalColors.Muted)
    }
}

@Composable
fun ReadinessRow(title: String, subtitle: String, ready: Boolean, icon: ImageVector = Icons.Default.CheckCircle) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (ready) KavalColors.Safe else KavalColors.Warning)
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = KavalColors.Muted, style = MaterialTheme.typography.bodyMedium)
        }
        KavalStatusBadge(if (ready) "Ready" else "Check", if (ready) KavalColors.Safe else KavalColors.Warning)
    }
}

@Composable
fun SectionDivider() {
    val tokens = KavalThemeTokens.current
    Divider(color = tokens.border.copy(alpha = if (tokens.isEmergencyContrast) 1f else 0.55f), thickness = tokens.borderWidth)
}

@Composable
fun KavalContactCard(contact: TrustedContact, onEdit: () -> Unit, onDelete: () -> Unit) {
    KavalGlassCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ContactPhone, contentDescription = null, tint = KavalColors.Trust)
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(contact.name, fontWeight = FontWeight.Bold)
                    if (contact.isPrimary) KavalStatusBadge("Primary", KavalColors.Safe)
                }
                Text(contact.relationship, color = KavalColors.Muted)
                Text(contact.phoneNumber)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KavalSecondaryButton("Edit", onEdit, Modifier.weight(1f))
            KavalSecondaryButton("Delete", onDelete, Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KavalActivityCard(
    alert: EmergencyAlert,
    onPlayRecording: (String) -> Unit = {},
    onShareRecording: (String) -> Unit = {}
) {
    var contactsExpanded by remember(alert.id) { mutableStateOf(false) }

    KavalGlassCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = KavalColors.Emergency)
            Column(Modifier.weight(1f)) {
                Text(alert.type, fontWeight = FontWeight.Bold)
                Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(alert.timestamp)), color = KavalColors.Muted)
            }
            KavalStatusBadge(if (alert.isDemo) "Demo" else "Real", if (alert.isDemo) KavalColors.Trust else KavalColors.Safe)
        }
        Text("Status: ${alert.status}")
        Text("Location: ${alert.locationLabel}")
        Text("SMS: ${alert.smsStatus.replace('_', ' ')}")
        if (!alert.isDemo) {
            Text("Sent: ${alert.sentCount}/${alert.contactsAttempted}")
            Text("Delivered: ${alert.deliveredCount}")
            Text("Failed: ${alert.failedCount}")
        }
        alert.errorReason?.let { Text("Issue: $it", color = KavalColors.Warning) }
        alert.audioFilePath?.let { path ->
            val recording = remember(path) { File(path) }
            val recordingAvailable = recording.exists()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                    .border(1.dp, KavalColors.Trust.copy(alpha = 0.24f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.GraphicEq, contentDescription = null, tint = KavalColors.Trust)
                    Column(Modifier.weight(1f)) {
                        Text("Local SOS recording", fontWeight = FontWeight.Bold)
                        Text(
                            if (recordingAvailable) {
                                "${recording.name} - ${formatFileSize(recording.length())}"
                            } else {
                                "Recording file is unavailable on this device"
                            },
                            color = KavalColors.Muted
                        )
                        Text("Stored inside Kaval. It is shared only when you choose Share.", color = KavalColors.Muted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KavalPrimaryButton(
                        "Play in app",
                        { onPlayRecording(path) },
                        Modifier.weight(1f),
                        emergency = false
                    )
                    KavalSecondaryButton(
                        "Share",
                        { onShareRecording(path) },
                        Modifier.weight(1f)
                    )
                }
            }
        }
        if (alert.contactStatuses.isNotEmpty()) {
            TextButton(onClick = { contactsExpanded = !contactsExpanded }) {
                Text(if (contactsExpanded) "Hide contact results" else "Show contact results")
            }
            if (contactsExpanded) {
                alert.contactStatuses.forEach { contact ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(contact.contactName, fontWeight = FontWeight.Bold)
                            Text(contact.phoneNumber, color = KavalColors.Muted)
                        }
                        val statusColor = when (contact.displayStatus) {
                            "SENT", "DELIVERED" -> KavalColors.Safe
                            "FAILED", "NOT DELIVERED" -> KavalColors.Warning
                            else -> KavalColors.Trust
                        }
                        KavalStatusBadge(contact.displayStatus, statusColor)
                    }
                    contact.failureReason?.let { reason ->
                        Text(reason, color = KavalColors.Warning)
                    }
                    contact.diagnosticText?.let { diagnostic ->
                        Text(diagnostic, color = KavalColors.Muted)
                    }
                    contact.resultCode?.let { code ->
                        Text("Android resultCode: $code", color = KavalColors.Muted)
                    }
                }
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kilobytes = bytes / 1024.0
    return if (kilobytes < 1024) {
        "%.1f KB".format(kilobytes)
    } else {
        "%.1f MB".format(kilobytes / 1024.0)
    }
}

@Composable
fun KavalRiskCard(title: String, description: String, color: Color, icon: ImageVector = Icons.Default.CheckCircle) {
    KavalGlassCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = color)
            Column {
                Text(title, fontWeight = FontWeight.Bold)
                Text(description, color = KavalColors.Muted)
            }
        }
    }
}

val BottomNavItems = listOf(
    KavalNavItem("home", "Home", Icons.Default.Home),
    KavalNavItem("map", "Maps", Icons.Default.Map),
    KavalNavItem("helpline", "Helplines", Icons.Default.LocalHospital)
)

@Composable
fun EmptyState(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        textAlign = TextAlign.Center,
        color = KavalColors.Muted
    )
}

@Composable
fun QuickAction(label: String, icon: ImageVector = Icons.Default.Call, modifier: Modifier = Modifier, onClick: () -> Unit) {
    KavalGlassCard(
        modifier = modifier
            .height(92.dp)
            .clickable(onClick = onClick)
    ) {
        Spacer(Modifier.height(0.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}
