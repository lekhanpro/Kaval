package com.kaval.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kaval.app.core.theme.KavalColors
import com.kaval.app.domain.model.ReadinessCheck
import com.kaval.app.domain.model.ReadinessItem
import com.kaval.app.domain.model.ReadinessState

/**
 * Four flat status squares — deliberately not pill- or button-shaped, since
 * the individual squares do nothing on tap. Only the row as a whole is
 * clickable, and it says so with an explicit "Check status" affordance.
 */
@Composable
fun StatusRow(
    items: List<ReadinessItem>,
    onCheckStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Check safety readiness", onClick = onCheckStatus)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Safety readiness", fontWeight = FontWeight.SemiBold)
            Text(
                "Check status",
                color = KavalColors.Trust,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items.forEach { item ->
                StatusSquare(item, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatusSquare(item: ReadinessItem, modifier: Modifier = Modifier) {
    val tint = item.state.tint()
    Column(
        // TalkBack reads label + state here, so state is available without a tap.
        modifier = modifier.semantics { contentDescription = item.contentDescription },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .background(tint.copy(alpha = 0.18f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                item.check.icon(),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            item.label,
            color = KavalColors.Muted,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/**
 * One aggregate dialog rather than four per-icon ones — four separate
 * interruption points for one question is worse than a single list.
 */
@Composable
fun ReadinessDialog(
    items: List<ReadinessItem>,
    onDismiss: () -> Unit,
    onFix: (ReadinessItem) -> Unit
) {
    val problems = items.filter { it.state != ReadinessState.READY }
    if (problems.isEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("We're good to go") },
            text = { Text("All checks passed") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (problems.size == 1) "1 thing needs attention"
                else "${problems.size} things need attention"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                problems.forEach { problem ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(problem.label, fontWeight = FontWeight.SemiBold, color = problem.state.tint())
                        Text(
                            problem.detail,
                            color = KavalColors.Muted,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        // "Fix now" routes to the first problem — the list is already in
        // dependency order, so the first fix often clears the ones below it.
        confirmButton = { TextButton(onClick = { onFix(problems.first()) }) { Text("Fix now") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } }
    )
}

@Composable
private fun ReadinessState.tint(): Color = when (this) {
    ReadinessState.READY -> KavalColors.Safe
    ReadinessState.ATTENTION -> KavalColors.Warning
    ReadinessState.UNKNOWN -> KavalColors.Muted
}

private fun ReadinessCheck.icon(): ImageVector = when (this) {
    ReadinessCheck.LOCATION -> Icons.Default.LocationOn
    ReadinessCheck.GUARDIANS -> Icons.Default.Person
    ReadinessCheck.LIVE_TRACKING -> Icons.Default.Map
    ReadinessCheck.SMS_FALLBACK -> Icons.Default.Send
}
