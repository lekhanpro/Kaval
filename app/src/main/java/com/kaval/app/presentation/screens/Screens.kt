package com.kaval.app.presentation.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.kaval.app.core.components.EmptyState
import com.kaval.app.core.components.KavalActivityCard
import com.kaval.app.core.components.KavalContactCard
import com.kaval.app.core.components.KavalGlassCard
import com.kaval.app.core.components.KavalPrimaryButton
import com.kaval.app.core.components.KavalRiskCard
import com.kaval.app.core.components.KavalSOSButton
import com.kaval.app.core.components.KavalSecondaryButton
import com.kaval.app.core.components.KavalSectionHeader
import com.kaval.app.core.components.KavalStatusBadge
import com.kaval.app.core.components.QuickAction
import com.kaval.app.core.components.ReadinessRow
import com.kaval.app.core.components.SectionContainer
import com.kaval.app.core.components.SectionDivider
import com.kaval.app.core.components.SettingsRow
import com.kaval.app.BuildConfig
import com.kaval.app.core.theme.KavalColors
import com.kaval.app.core.theme.KavalThemeTokens
import com.kaval.app.domain.model.AppearanceSettings
import com.kaval.app.domain.model.EmergencyAlert
import com.kaval.app.domain.model.LocationPermissionLevel
import com.kaval.app.domain.model.LocationStatus
import com.kaval.app.domain.model.TrustedContact
import com.kaval.app.domain.model.UserProfile
import com.kaval.app.presentation.KavalUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KavalScreen(
    onRefresh: (() -> Unit)? = null,
    content: LazyListScope.() -> Unit
) {
    val tokens = KavalThemeTokens.current
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val listContent: @Composable () -> Unit = {
        LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        tokens.background,
                        if (tokens.isMinimal) tokens.background else tokens.surfaceAlt.copy(alpha = 0.55f),
                        tokens.background
                    )
                )
            )
            .padding(horizontal = if (tokens.isMinimal) 16.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(tokens.contentSpacing + 4.dp),
        content = {
            item { Spacer(Modifier.height(10.dp)) }
            content()
            item { Spacer(Modifier.height(18.dp)) }
        }
    )
    }
    if (onRefresh == null) {
        listContent()
    } else {
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                refreshing = true
                onRefresh()
                scope.launch {
                    delay(900L)
                    refreshing = false
                }
            }
        ) {
            listContent()
        }
    }
}

@Composable
fun HomeScreen(
    state: KavalUiState,
    onSos: () -> Unit,
    onSettings: () -> Unit,
    onFakeCall: () -> Unit,
    onRefresh: () -> Unit,
    onGuardianModeChange: (Boolean) -> Unit,
    onPassiveSafetyChange: (Boolean) -> Unit,
    onStartJourney: () -> Unit,
    onBoarded: () -> Unit,
    onReached: () -> Unit
) {
    KavalScreen(onRefresh = onRefresh) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Good to have you here",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Kaval is checking the essentials before you need them.",
                    color = KavalColors.Muted
                )
            }
        }
        item {
            KavalSOSButton(onActivate = onSos)
        }
        item {
            SectionContainer {
                ReadinessRow(
                    "Location enabled",
                    state.locationState.readinessLabel(),
                    state.locationState.status == LocationStatus.LIVE || state.locationState.status == LocationStatus.APPROXIMATE,
                    Icons.Default.LocationOn
                )
                SectionDivider()
                ReadinessRow(
                    "Guardians active",
                    if (state.contacts.isEmpty()) "Add at least one trusted contact" else "${state.contacts.size} contact(s) configured",
                    state.contacts.isNotEmpty(),
                    Icons.Default.Person
                )
                SectionDivider()
                ReadinessRow(
                    "Live tracking ready",
                    if (state.demoMode) "Demo mode blocks real guardian alerts" else "Guardian links can be shared during SOS",
                    !state.demoMode,
                    Icons.Default.Map
                )
                SectionDivider()
                ReadinessRow(
                    "SMS fallback ready",
                    if (state.demoMode) "Turn off demo mode for real SMS" else "Ready after Android SMS permission",
                    !state.demoMode,
                    Icons.Default.Send
                )
            }
        }
        item {
            KavalGlassCard {
                KavalSectionHeader("Quick actions")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickAction("Fake call", Icons.Default.Phone, Modifier.weight(1f), onFakeCall)
                    QuickAction("Test SOS", Icons.Default.Warning, Modifier.weight(1f), onSos)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnsafeSituationSheet(
    onDismiss: () -> Unit,
    onSafetyCall: () -> Unit,
    onShareLocation: () -> Unit,
    onSos: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KavalSectionHeader("What is happening?")
            KavalSecondaryButton("Cab / auto feels unsafe", onSafetyCall, Modifier.fillMaxWidth())
            KavalSecondaryButton("Someone is following me", onSos, Modifier.fillMaxWidth())
            KavalSecondaryButton("I need an exit excuse", onSafetyCall, Modifier.fillMaxWidth())
            KavalSecondaryButton("I want someone to know I'm monitored", onShareLocation, Modifier.fillMaxWidth())
            KavalSecondaryButton("Share my live location", onShareLocation, Modifier.fillMaxWidth())
            KavalPrimaryButton("Start safety call", onSafetyCall, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
fun MapScreen(
    state: KavalUiState,
    onBack: () -> Unit,
    locationAccessDenied: Boolean,
    onRequestLocationPermission: () -> Unit,
    onRefreshLocation: () -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onSearchDestinations: () -> Unit,
    onDestinationSelected: (String, Double?, Double?) -> Unit,
    onClearDestination: () -> Unit,
    onStartJourney: () -> Unit,
    onRefreshRouteEta: () -> Unit
) {
    val context = LocalContext.current
    val locationState = state.locationState
    var recenterSignal by remember { mutableIntStateOf(0) }
    KavalScreen {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("GPS Status", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Supports SOS and Journey route guidance", color = KavalColors.Muted)
                }
            }
        }
        item {
            if (BuildConfig.MAPTILER_KEY.isBlank()) {
                KavalGlassCard {
                    KavalSectionHeader("Map unavailable")
                    Text("Add MAPTILER_KEY to local.properties to load MapLibre tiles.")
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    MapLibreLocationMap(
                        location = locationState.location,
                        destinationLatitude = state.destinationLatitude,
                        destinationLongitude = state.destinationLongitude,
                        routePoints = state.destinationRoutePoints,
                        mapTilerKey = BuildConfig.MAPTILER_KEY,
                        recenterSignal = recenterSignal,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (locationState.location == null) {
                        KavalStatusBadge(
                            "No live GPS fix yet",
                            KavalColors.Warning,
                            Modifier.align(Alignment.TopCenter).padding(12.dp)
                        )
                    }
                }
            }
        }
        item {
            KavalGlassCard {
                KavalStatusBadge(
                    locationState.status.displayLabel(),
                    locationState.status.statusColor()
                )
                Text(locationState.message, color = KavalColors.Muted)
                Text("Permission state: ${locationState.permissionLevel.displayLabel()}", color = KavalColors.Muted)
                locationState.location?.let { location ->
                    location.accuracyMeters?.let { accuracy ->
                        if (accuracy > 50f) {
                            Text("Location accuracy is weak", fontWeight = FontWeight.Bold, color = KavalColors.Warning)
                            Text("Current accuracy: ±${accuracy.toInt()}m", fontWeight = FontWeight.Bold)
                            Text("Move near a window or open area for better tracking.", color = KavalColors.Muted)
                        } else {
                            Text("Location accuracy: ${location.accuracyLabel()} ±${accuracy.toInt()}m", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (locationState.status == LocationStatus.STALE && (location.accuracyMeters ?: Float.MAX_VALUE) <= 50f) {
                        Text("Using last known GPS fix. Tap Refresh Location for a live update.", color = KavalColors.Warning)
                    }
                    Text("Updated ${formatLocationAge(location.timestampMillis)}", fontWeight = FontWeight.Bold)
                }
                if (locationAccessDenied && locationState.permissionLevel == LocationPermissionLevel.NONE) {
                    Text("Location access denied", fontWeight = FontWeight.Bold)
                    Text("You can continue without location, retry, or enable access in App Settings.", color = KavalColors.Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KavalSecondaryButton("Try again", onRequestLocationPermission, Modifier.weight(1f))
                        KavalPrimaryButton(
                            "App Settings",
                            {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                            },
                            Modifier.weight(1f)
                        )
                    }
                } else if (locationState.status == LocationStatus.PERMISSION_NEEDED) {
                    Text("Kaval uses location only when you request safety features. Background location is not requested.")
                    KavalPrimaryButton(
                        "Allow Location",
                        onRequestLocationPermission,
                        Modifier.fillMaxWidth()
                    )
                } else {
                    KavalSecondaryButton("Refresh Location", onRefreshLocation, Modifier.fillMaxWidth())
                    if (locationState.location != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KavalSecondaryButton(
                                "Recenter",
                                { recenterSignal += 1 },
                                Modifier.weight(1f)
                            )
                            KavalPrimaryButton(
                                "Open in Google Maps",
                                { openInGoogleMaps(context, locationState.location.mapsLink) },
                                Modifier.weight(1f)
                            )
                        }
                    }
                    if (locationState.status == LocationStatus.UNAVAILABLE) {
                        Text("Enable location permission and device GPS to continue.", color = KavalColors.Muted)
                        KavalSecondaryButton(
                            "Open Location Settings",
                            { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
                            Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        item {
            KavalGlassCard {
                KavalSectionHeader("Route guidance", "Type a destination, choose a place, then calculate route ETA from live GPS.")
                OutlinedTextField(
                    value = state.destinationSearchQuery,
                    onValueChange = onDestinationQueryChange,
                    label = { Text("Destination") },
                    placeholder = { Text("Where do you want to go?") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KavalSecondaryButton(
                        if (state.destinationSearchLoading) "Searching..." else "Retry search",
                        onSearchDestinations,
                        Modifier.weight(1f)
                    )
                    KavalSecondaryButton(
                        "Refresh GPS",
                        onRefreshLocation,
                        Modifier.weight(1f)
                    )
                }
                state.destinationSearchError?.let { Text(it, color = KavalColors.Warning) }
                if (state.destinationSearchLoading) {
                    Text("Fetching place suggestions...", color = KavalColors.Muted)
                }
                state.destinationSuggestions.forEach { suggestion ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(suggestion.name, fontWeight = FontWeight.Bold)
                            Text(suggestion.address, color = KavalColors.Muted)
                            suggestion.distanceKm?.let { distance ->
                                Text("${"%.1f".format(distance)} km away", color = KavalColors.Muted)
                            }
                        }
                        TextButton(
                            onClick = {
                                onDestinationSelected(
                                    suggestion.name,
                                    suggestion.latitude,
                                    suggestion.longitude
                                )
                            }
                        ) { Text("Choose") }
                    }
                }
                if (state.destinationName.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Selected destination", color = KavalColors.Muted)
                            Text(state.destinationName, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = onClearDestination) { Text("Clear") }
                    }
                    if (state.destinationDistanceKm != null && state.destinationEtaMinutes != null) {
                        Text("ETA: ${state.destinationEtaMinutes} min", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Distance: ${"%.1f".format(state.destinationDistanceKm)} km")
                        Text(
                            if (state.destinationEtaApproximate) {
                                "Approximate straight-line fallback"
                            } else {
                                "Suggested route from ${state.destinationEtaSource}"
                            },
                            color = if (state.destinationEtaApproximate) KavalColors.Warning else KavalColors.Safe
                        )
                        Text("Safety scoring is not available yet, so Kaval does not call this the safest route.", color = KavalColors.Muted)
                        state.destinationEtaError?.let { Text("Route issue: $it", color = KavalColors.Warning) }
                        KavalSecondaryButton(
                            if (state.destinationEtaLoading) "Calculating route..." else "Refresh route ETA",
                            onRefreshRouteEta,
                            Modifier.fillMaxWidth()
                        )
                        KavalPrimaryButton("Start journey", onStartJourney, Modifier.fillMaxWidth())
                    } else {
                        Text("Add valid latitude and longitude plus a live GPS fix to calculate ETA.", color = KavalColors.Muted)
                    }
                }
            }
        }
        item {
            KavalGlassCard {
                KavalSectionHeader("Emergency location link")
                Text(
                    if (locationState.location != null) {
                        "Ready to attach to SOS SMS and safety updates."
                    } else {
                        "No location link is available yet. SOS will still open and explain that location is unavailable."
                    }
                )
                Text("Kaval keeps only the latest location in memory. It does not store continuous movement history.", color = KavalColors.Muted)
            }
        }
    }
}

@Composable
fun PermissionExplanationContent(
    title: String,
    reason: String,
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(reason, color = KavalColors.Muted)
        KavalPrimaryButton("Allow", onAllow, Modifier.fillMaxWidth())
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Not now") }
    }
}

@Composable
private fun LocationStatus.statusColor(): Color {
    return when (this) {
        LocationStatus.LIVE -> KavalColors.Safe
        LocationStatus.APPROXIMATE, LocationStatus.STALE -> KavalColors.Warning
        LocationStatus.PERMISSION_NEEDED, LocationStatus.UNAVAILABLE -> KavalColors.Emergency
        LocationStatus.WAITING_FOR_GPS -> KavalColors.Trust
    }
}

private fun LocationPermissionLevel.displayLabel(): String {
    return when (this) {
        LocationPermissionLevel.NONE -> "Not granted"
        LocationPermissionLevel.APPROXIMATE -> "Approximate granted"
        LocationPermissionLevel.PRECISE -> "Precise granted"
    }
}

private fun com.kaval.app.domain.model.KavalLocation.accuracyLabel(): String {
    val accuracy = accuracyMeters ?: return "Unknown"
    return when {
        accuracy <= 25f -> "Good"
        accuracy <= 50f -> "Moderate"
        else -> "Weak"
    }
}

private fun openInGoogleMaps(context: android.content.Context, mapsLink: String) {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mapsLink)))
}

private fun com.kaval.app.domain.model.KavalLocationState.readinessLabel(): String {
    return when (status) {
        LocationStatus.LIVE -> "Ready"
        LocationStatus.APPROXIMATE -> "Approximate"
        LocationStatus.STALE -> "Stale"
        LocationStatus.WAITING_FOR_GPS -> "Waiting"
        LocationStatus.PERMISSION_NEEDED -> "Permission needed"
        LocationStatus.UNAVAILABLE -> "Unavailable"
    }
}

private fun LocationStatus.displayLabel(): String {
    return when (this) {
        LocationStatus.PERMISSION_NEEDED -> "Permission Needed"
        LocationStatus.WAITING_FOR_GPS -> "Waiting for GPS"
        LocationStatus.LIVE -> "Live Location Active"
        LocationStatus.APPROXIMATE -> "Approximate Location Only"
        LocationStatus.STALE -> "Location Stale"
        LocationStatus.UNAVAILABLE -> "Location Unavailable"
    }
}

private fun formatLocationAge(timestampMillis: Long): String {
    val ageSeconds = ((System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L) / 1_000L)
    return when {
        ageSeconds < 10 -> "Just now"
        ageSeconds < 60 -> "$ageSeconds seconds ago"
        ageSeconds < 3_600 -> "${ageSeconds / 60} minutes ago"
        else -> "Over an hour ago"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JourneyDestinationSearchScreen(
    state: KavalUiState,
    onBack: () -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onSearchDestinations: () -> Unit,
    onDestinationSelected: (String, Double?, Double?) -> Unit,
    onClearDestination: () -> Unit,
    onRefreshLocation: () -> Unit,
    onRefreshRouteEta: () -> Unit,
    onStartJourney: () -> Unit
) {
    Scaffold(topBar = { KavalTopBar("Where are you going?", onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                OutlinedTextField(
                    value = state.destinationSearchQuery,
                    onValueChange = onDestinationQueryChange,
                    label = { Text("Destination") },
                    placeholder = { Text("Where do you want to go?") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KavalSecondaryButton(
                        if (state.destinationSearchLoading) "Searching..." else "Retry search",
                        onSearchDestinations,
                        Modifier.weight(1f)
                    )
                    KavalSecondaryButton(
                        "Refresh GPS",
                        onRefreshLocation,
                        Modifier.weight(1f)
                    )
                }
            }
            item {
                KavalGlassCard {
                    KavalSectionHeader("Suggestions", "Choose the matching place to calculate route ETA.")
                    state.destinationSearchError?.let { Text(it, color = KavalColors.Warning) }
                    if (state.destinationSearchLoading) {
                        Text("Fetching place suggestions...", color = KavalColors.Muted)
                    }
                    if (state.destinationSuggestions.isEmpty() && !state.destinationSearchLoading && state.destinationSearchError == null) {
                        Text("Start typing to see live place suggestions.", color = KavalColors.Muted)
                    }
                    state.destinationSuggestions.forEach { suggestion ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(suggestion.name, fontWeight = FontWeight.Bold)
                                Text(suggestion.address, color = KavalColors.Muted)
                                suggestion.distanceKm?.let { distance ->
                                    Text("${"%.1f".format(distance)} km away", color = KavalColors.Muted)
                                }
                            }
                            TextButton(
                                onClick = {
                                    onDestinationSelected(
                                        suggestion.name,
                                        suggestion.latitude,
                                        suggestion.longitude
                                    )
                                }
                            ) { Text("Choose") }
                        }
                    }
                }
            }
            item {
                KavalGlassCard {
                    KavalSectionHeader("ETA preview")
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (state.destinationName.isBlank()) "No destination selected yet." else state.destinationName, fontWeight = FontWeight.Bold)
                            if (state.destinationRoutePoints.isNotEmpty()) {
                                Text("Route drawn on map with ${state.destinationRoutePoints.size} points.", color = KavalColors.Muted)
                            }
                        }
                        if (state.destinationName.isNotBlank()) {
                            TextButton(onClick = onClearDestination) { Text("Clear") }
                        }
                    }
                    if (state.destinationDistanceKm != null && state.destinationEtaMinutes != null) {
                        Text("ETA: ${state.destinationEtaMinutes} min", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Distance: ${"%.1f".format(state.destinationDistanceKm)} km")
                        Text(
                            if (state.destinationEtaApproximate) {
                                "Approximate straight-line fallback"
                            } else {
                                "Suggested route from ${state.destinationEtaSource}"
                            },
                            color = if (state.destinationEtaApproximate) KavalColors.Warning else KavalColors.Safe
                        )
                        Text("Safety scoring is not available yet, so Kaval does not call this the safest route.", color = KavalColors.Muted)
                        state.destinationEtaError?.let { Text("Route issue: $it", color = KavalColors.Warning) }
                        KavalSecondaryButton(
                            if (state.destinationEtaLoading) "Calculating route..." else "Refresh route ETA",
                            onRefreshRouteEta,
                            Modifier.fillMaxWidth()
                        )
                        KavalPrimaryButton("Start journey", onStartJourney, Modifier.fillMaxWidth())
                    } else {
                        Text("Live GPS plus destination coordinates are required before ETA can be calculated.", color = KavalColors.Muted)
                    }
                }
            }
        }
    }
}

@Composable
fun ContactsScreen(
    contacts: List<TrustedContact>,
    onSave: (TrustedContact) -> Unit,
    onDelete: (TrustedContact) -> Unit,
    onBack: () -> Unit
) {
    var editing by remember { mutableStateOf<TrustedContact?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { KavalTopBar("Trusted Contacts", onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = null; showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add contact")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(Modifier.height(10.dp)) }
            item { KavalSectionHeader("Trusted Contacts", "Manual entry for MVP. No contacts permission required.") }
            if (contacts.isEmpty()) {
                item { EmptyState("No trusted contacts yet. Add someone you trust before presenting the SOS flow.") }
            } else {
                items(contacts, key = { it.id }) { contact ->
                    KavalContactCard(
                        contact = contact,
                        onEdit = { editing = contact; showDialog = true },
                        onDelete = { onDelete(contact) }
                    )
                }
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }

    if (showDialog) {
        ContactDialog(
            initial = editing,
            onDismiss = { showDialog = false },
            onSave = {
                onSave(it)
                showDialog = false
            }
        )
    }
}

@Composable
private fun ContactDialog(initial: TrustedContact?, onDismiss: () -> Unit, onSave: (TrustedContact) -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember { mutableStateOf(initial?.phoneNumber.orEmpty()) }
    var relationship by remember { mutableStateOf(initial?.relationship.orEmpty()) }
    var primary by remember { mutableStateOf(initial?.isPrimary ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add contact" else "Edit contact") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, singleLine = true)
                OutlinedTextField(relationship, { relationship = it }, label = { Text("Relationship") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(primary, { primary = it })
                    Text("Primary contact")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        TrustedContact(
                            id = initial?.id ?: 0,
                            name = name.ifBlank { "Trusted Contact" },
                            phoneNumber = phone.ifBlank { "Not set" },
                            relationship = relationship.ifBlank { "Trusted person" },
                            isPrimary = primary
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ActivityLogScreen(
    alerts: List<EmergencyAlert>,
    retentionDays: Int,
    onRetentionChange: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var recordingPath by remember { mutableStateOf<String?>(null) }
    val recordings = remember(alerts) { alerts.filter { it.audioFilePath != null } }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                    writer.write(buildSafetyLogCsv(alerts))
                }
            }.onSuccess {
                Toast.makeText(context, "Incident Log exported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Could not export Incident Log", Toast.LENGTH_LONG).show()
            }
        }
    }
    KavalScreen {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                KavalSectionHeader("Incident Log", "Per-contact SOS message outcomes and emergency details.")
            }
        }
        item {
            KavalGlassCard {
                Text(
                    "Logs older than ${if (retentionDays == 90) "3 months" else "4 weeks"} are automatically cleared for your privacy.",
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KavalSecondaryButton("4 weeks", { onRetentionChange(28) }, Modifier.weight(1f))
                    KavalSecondaryButton("3 months", { onRetentionChange(90) }, Modifier.weight(1f))
                }
                KavalPrimaryButton(
                    "Export CSV",
                    { exportLauncher.launch("kaval-incident-log.csv") },
                    Modifier.fillMaxWidth()
                )
            }
        }
        if (recordings.isNotEmpty()) {
            item {
                KavalSectionHeader(
                    "Local recordings",
                    "SOS audio is stored inside this app. Play it here or share it manually."
                )
            }
            items(recordings.take(3), key = { "recording-${it.id}" }) { alert ->
                KavalGlassCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = KavalColors.Trust)
                        Column(Modifier.weight(1f)) {
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                    .format(Date(alert.timestamp)),
                                fontWeight = FontWeight.Bold
                            )
                            Text(alert.audioFilePath?.let { File(it).name }.orEmpty(), color = KavalColors.Muted)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KavalPrimaryButton(
                            "Play",
                            { alert.audioFilePath?.let { recordingPath = it } },
                            Modifier.weight(1f)
                        )
                        KavalSecondaryButton(
                            "Share",
                            { alert.audioFilePath?.let { shareRecording(context, it) } },
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        if (alerts.isEmpty()) {
            item { EmptyState("No emergency activity yet.") }
        } else {
            items(alerts, key = { it.id }) { alert ->
                KavalActivityCard(
                    alert = alert,
                    onPlayRecording = { recordingPath = it },
                    onShareRecording = { shareRecording(context, it) }
                )
            }
        }
    }

    recordingPath?.let { path ->
        RecordingPlayerSheet(path = path, onDismiss = { recordingPath = null })
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordingPlayerSheet(path: String, onDismiss: () -> Unit) {
    val file = remember(path) { File(path) }
    val player = remember(path) {
        runCatching {
            MediaPlayer().apply {
                setDataSource(path)
                prepare()
            }
        }.getOrNull()
    }
    var isPlaying by remember(path) { mutableStateOf(false) }
    var position by remember(path) { mutableIntStateOf(0) }
    val duration = player?.duration?.coerceAtLeast(0) ?: 0

    DisposableEffect(player) {
        player?.setOnCompletionListener {
            isPlaying = false
            position = duration
        }
        onDispose {
            runCatching { player?.stop() }
            player?.release()
        }
    }
    LaunchedEffect(isPlaying, player) {
        while (isPlaying && player != null) {
            position = player.currentPosition.coerceIn(0, duration.coerceAtLeast(1))
            delay(250)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("SOS recording", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                if (file.exists()) file.name else "Recording file is unavailable on this device",
                color = KavalColors.Muted
            )
            Text(
                "Stored locally inside Kaval. It is not uploaded and leaves this phone only if you share it.",
                color = KavalColors.Muted
            )
            IconButton(
                onClick = {
                    if (player == null) return@IconButton
                    if (isPlaying) player.pause() else player.start()
                    isPlaying = !isPlaying
                },
                enabled = player != null
            ) {
                Icon(
                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play"
                )
            }
            Slider(
                value = position.toFloat(),
                onValueChange = {
                    position = it.toInt()
                    player?.seekTo(position)
                },
                valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                enabled = player != null
            )
            Text("${formatDuration(position)} / ${formatDuration(duration)}", color = KavalColors.Muted)
            Text("Open Incident Log > Local recordings to play or share later.", color = KavalColors.Muted)
        }
    }
}

private fun shareRecording(context: Context, path: String) {
    val file = File(path)
    if (!file.exists()) {
        Toast.makeText(context, "Recording file is unavailable", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "audio/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share SOS recording"))
}

private fun formatDuration(milliseconds: Int): String {
    val totalSeconds = milliseconds.coerceAtLeast(0) / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
private fun buildSafetyLogCsv(alerts: List<EmergencyAlert>): String {
    val header = "time,type,title,message,mode,status,location_status,maps_link,sms_status,sent,delivered,failed,contacts_attempted,contact_results,recording,error"
    val rows = alerts.map { alert ->
        val contactResults = alert.contactStatuses.joinToString("; ") { contact ->
            buildString {
                append(contact.contactName)
                append(": ")
                append(contact.sentStatus)
                append("/")
                append(contact.deliveryStatus)
                contact.failureReason?.let { append(" (").append(it).append(")") }
            }
        }
        listOf(
            DateFormat.getDateTimeInstance().format(Date(alert.timestamp)),
            alert.type,
            alert.title,
            alert.message,
            if (alert.isDemo) "Demo" else "Real",
            alert.status,
            alert.locationStatus,
            alert.mapsLink.orEmpty(),
            alert.smsStatus,
            alert.sentCount,
            alert.deliveredCount,
            alert.failedCount,
            alert.contactsAttempted,
            contactResults,
            alert.audioFilePath?.let { File(it).name }.orEmpty(),
            alert.errorReason.orEmpty()
        ).joinToString(",") { csvEscape(it.toString()) }
    }
    return (listOf(header) + rows).joinToString("\n")
}
private fun csvEscape(value: String): String = "\"${value.replace("\"", "\"\"")}\""

@Composable
fun HelplineScreen(contacts: List<TrustedContact>) {
    val context = LocalContext.current
    data class HelplineItem(val number: String, val name: String, val description: String)
    val sections = listOf(
        "Emergency" to listOf(
            HelplineItem("112", "Unified emergency response", "Police, fire, rescue, and medical emergency help"),
            HelplineItem("101", "Fire", "Fire, gas leak, explosion, or rescue")
        ),
        "Police" to listOf(
            HelplineItem("100", "Police", "Crime, threat, theft, or immediate police assistance"),
            HelplineItem("1930", "Cyber Crime", "Online fraud, scams, and digital threats"),
            HelplineItem("139", "Railway assistance", "Railway security and medical assistance")
        ),
        "Ambulance / Medical" to listOf(
            HelplineItem("108", "Emergency ambulance", "Medical emergency service; availability varies by state"),
            HelplineItem("102", "National Ambulance Service", "Ambulance and maternal or child health transport")
        ),
        "Women Safety" to listOf(
            HelplineItem("181", "Women Helpline", "Support for women in distress"),
            HelplineItem("1091", "Harassment calls", "Anti-obscene or threatening calls")
        ),
        "Mental Health" to listOf(
            HelplineItem("14416", "Tele-MANAS", "Mental health support and counselling")
        ),
        "College / Local Security" to listOf(
            HelplineItem("1070", "Disaster relief", "Natural calamities and local disaster assistance")
        ),
        "Custom Helplines" to contacts.map {
            HelplineItem(it.phoneNumber, it.name, it.relationship)
        }
    )
    KavalScreen {
        item { KavalSectionHeader("Helplines", "National services. Kaval opens the dialer so you stay in control.") }
        item {
            KavalGlassCard {
                KavalStatusBadge("Emergency", KavalColors.Emergency)
                Text("112 Unified Emergency Response", fontWeight = FontWeight.Bold)
                Text("Use this first for immediate police, fire, rescue, or medical help.", color = KavalColors.Muted)
                KavalPrimaryButton(
                    "Dial 112",
                    { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) },
                    Modifier.fillMaxWidth(),
                    emergency = true
                )
            }
        }
        sections.forEach { (title, items) ->
            item { KavalSectionHeader(title) }
            if (items.isEmpty()) {
                item { EmptyState("No custom helplines yet. Add trusted contacts from Menu.") }
            } else {
                item {
                    SectionContainer {
                        items.forEachIndexed { index, helpline ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                KavalStatusBadge(helpline.number, if (helpline.number == "112") KavalColors.Emergency else KavalColors.Trust)
                                Column(Modifier.weight(1f)) {
                                    Text(helpline.name, fontWeight = FontWeight.SemiBold)
                                    Text(helpline.description, color = KavalColors.Muted)
                                }
                                IconButton(onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(helpline.number)}"))
                                    )
                                }) {
                                    Icon(Icons.Default.Call, contentDescription = "Dial ${helpline.number}")
                                }
                            }
                            if (index < items.lastIndex) SectionDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    state: KavalUiState,
    onProfile: () -> Unit,
    onContacts: () -> Unit,
    onMedicalInfo: () -> Unit,
    onSosSettings: () -> Unit,
    onGuardianSettings: () -> Unit,
    onSafetyPreferences: () -> Unit,
    onPermissions: () -> Unit,
    onPrivacyData: () -> Unit,
    onAppearance: () -> Unit,
    onTestSos: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit
) {
    KavalScreen {
        item { KavalSectionHeader("Settings", "Emergency setup, privacy, theme, and safety history.") }
        item {
            SectionContainer {
                com.kaval.app.core.components.SettingsRow("Profile", "Name, phone, and emergency identity note", Icons.Default.Person, onProfile)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Emergency Contacts", "People contacted during SOS", Icons.Default.Person, onContacts)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Medical Info", "Blood group, allergies, and doctor note", Icons.Default.Info, onMedicalInfo)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("SOS Settings", "Countdown, SMS fallback, local recording", Icons.Default.Warning, onSosSettings)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Guardian Mode Settings", "Live tracking and guardian alerts", Icons.Default.LocationOn, onGuardianSettings)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Safety Preferences", "Passive monitoring and discreet mode", Icons.Default.CheckCircle, onSafetyPreferences)
            }
        }
        item {
            SectionContainer {
                com.kaval.app.core.components.SettingsRow("Permissions", "Location, SMS, microphone, notifications", Icons.Default.Menu, onPermissions)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Privacy & Data", "Logs, recordings, export, deletion", Icons.Default.Info, onPrivacyData)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Appearance & Theme", "Five complete visual identities", Icons.Default.Palette, onAppearance)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Test SOS", "Verify emergency readiness safely", Icons.Default.Phone, onTestSos)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("Emergency History", "Incidents, SMS outcomes, recordings", Icons.Default.Warning, onHistory)
                SectionDivider()
                com.kaval.app.core.components.SettingsRow("About KAVAL", "Purpose, safety notes, and version", Icons.Default.Info, onAbout)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    onSave: (UserProfile) -> Unit,
    onBack: () -> Unit
) {
    var name by remember(profile) { mutableStateOf(profile.name) }
    var phone by remember(profile) { mutableStateOf(profile.phoneNumber) }
    var note by remember(profile) { mutableStateOf(profile.emergencyNote) }

    Scaffold(topBar = { KavalTopBar("Profile", onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { KavalSectionHeader("Personal identity", "Used in SOS messages and guardian-facing alerts.") }
            item { OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth()) }
            item { OutlinedTextField(phone, { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth()) }
            item {
                OutlinedTextField(
                    note,
                    { note = it },
                    label = { Text("Emergency message note") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
            item {
                KavalPrimaryButton(
                    text = "Save Profile",
                    onClick = {
                        onSave(profile.copy(name = name, phoneNumber = phone, emergencyNote = note))
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicalInfoScreen(
    profile: UserProfile,
    onSave: (UserProfile) -> Unit,
    onBack: () -> Unit
) {
    var blood by remember(profile) { mutableStateOf(profile.bloodGroup.orEmpty()) }
    var allergies by remember(profile) { mutableStateOf(profile.allergies.orEmpty()) }
    var conditions by remember(profile) { mutableStateOf(profile.medicalConditions.orEmpty()) }
    var medication by remember(profile) { mutableStateOf(profile.currentMedication.orEmpty()) }
    var medicalNote by remember(profile) { mutableStateOf(profile.medicalNote.orEmpty()) }
    var doctor by remember(profile) { mutableStateOf(profile.doctorContact.orEmpty()) }
    var diabetes by remember(profile) { mutableStateOf(profile.diabetesOrOtherCondition.orEmpty()) }

    Scaffold(topBar = { KavalTopBar("Medical Info", onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { KavalSectionHeader("Medical information", "Stored locally for future SOS/emergency context.") }
            item { OutlinedTextField(blood, { blood = it }, label = { Text("Blood group") }, modifier = Modifier.fillMaxWidth()) }
            item { OutlinedTextField(allergies, { allergies = it }, label = { Text("Allergies") }, modifier = Modifier.fillMaxWidth(), minLines = 2) }
            item { OutlinedTextField(conditions, { conditions = it }, label = { Text("Medical conditions") }, modifier = Modifier.fillMaxWidth(), minLines = 2) }
            item { OutlinedTextField(medication, { medication = it }, label = { Text("Current medication") }, modifier = Modifier.fillMaxWidth(), minLines = 2) }
            item { OutlinedTextField(medicalNote, { medicalNote = it }, label = { Text("Emergency medical note") }, modifier = Modifier.fillMaxWidth(), minLines = 3) }
            item { OutlinedTextField(doctor, { doctor = it }, label = { Text("Doctor/contact optional") }, modifier = Modifier.fillMaxWidth()) }
            item { OutlinedTextField(diabetes, { diabetes = it }, label = { Text("Diabetes or other condition") }, modifier = Modifier.fillMaxWidth()) }
            item {
                KavalPrimaryButton(
                    text = "Save Medical Info",
                    onClick = {
                        onSave(
                            profile.copy(
                                bloodGroup = blood.ifBlank { null },
                                allergies = allergies.ifBlank { null },
                                medicalConditions = conditions.ifBlank { null },
                                currentMedication = medication.ifBlank { null },
                                medicalNote = medicalNote.ifBlank { null },
                                doctorContact = doctor.ifBlank { null },
                                diabetesOrOtherCondition = diabetes.ifBlank { null }
                            )
                        )
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosSettingsScreen(
    state: KavalUiState,
    onBack: () -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onAudioEvidenceChange: (Boolean) -> Unit
) {
    var countdown by remember { mutableStateOf("3 seconds") }
    var emergencyDisplay by remember { mutableStateOf(true) }
    Scaffold(topBar = { KavalTopBar("SOS Settings", onBack) }) { padding ->
        SettingsList(padding) {
            item { KavalSectionHeader("SOS Settings", "Controls that affect emergency trigger behavior.") }
            item { ToggleCard("Demo mode", if (state.demoMode) "Real SMS is blocked." else "Real SMS can send after permission.", state.demoMode, onDemoModeChange) }
            item { ChoiceGroup("Countdown duration", listOf("3 seconds", "5 seconds", "10 seconds"), countdown) { countdown = it } }
            item { ToggleCard("Audio evidence", "Visible foreground recording after SOS. Local-only.", state.audioEvidenceEnabled, onAudioEvidenceChange) }
            item { ToggleCard("Emergency display mode", "Keeps the high-contrast emergency board visible during SOS.", emergencyDisplay) { emergencyDisplay = it } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuardianModeSettingsScreen(
    state: KavalUiState,
    onBack: () -> Unit,
    onContacts: () -> Unit,
    onGuardianModeChange: (Boolean) -> Unit
) {
    var liveLinks by remember { mutableStateOf(true) }
    var journeyVisibility by remember { mutableStateOf(true) }
    Scaffold(topBar = { KavalTopBar("Guardian Mode Settings", onBack) }) { padding ->
        SettingsList(padding) {
            item { KavalSectionHeader("Guardian Mode Settings", "Local MVP controls for live tracking and journey visibility.") }
            item { ToggleCard("Guardian mode", state.journeyStatus, state.guardianModeActive, onGuardianModeChange) }
            item { ToggleCard("Live-link sharing", "Guardian links can be included in SOS and journey SMS.", liveLinks) { liveLinks = it } }
            item { ToggleCard("Journey visibility", "Show journey phase and ETA where technically available.", journeyVisibility) { journeyVisibility = it } }
            item {
                KavalGlassCard {
                    KavalSectionHeader("Guardian contacts", "${state.contacts.size} trusted contact(s) configured")
                    KavalPrimaryButton("Manage contacts", onContacts, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafetyPreferencesScreen(
    state: KavalUiState,
    onBack: () -> Unit,
    onPassiveSafetyChange: (Boolean) -> Unit
) {
    var lateNight by remember { mutableStateOf(false) }
    var discreet by remember { mutableStateOf(true) }
    Scaffold(topBar = { KavalTopBar("Safety Preferences", onBack) }) { padding ->
        SettingsList(padding) {
            item { KavalSectionHeader("Safety Preferences", "Local MVP behavior switches.") }
            item { ToggleCard("Passive monitoring", state.journeyStatus, state.passiveSafetyActive, onPassiveSafetyChange) }
            item { ToggleCard("Late-night mode", "Auto-activates passive monitoring after 9 PM in a later scheduler phase.", lateNight) { lateNight = it } }
            item { ToggleCard("Discreet emergency behavior", "Use calmer language and less visible emergency cues when possible.", discreet) { discreet = it } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsScreen(state: KavalUiState, onBack: () -> Unit) {
    val context = LocalContext.current
    fun granted(permission: String): Boolean = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    val notificationReady = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || granted(Manifest.permission.POST_NOTIFICATIONS)
    Scaffold(topBar = { KavalTopBar("Permissions", onBack) }) { padding ->
        SettingsList(padding) {
            item { KavalSectionHeader("Permission readiness", "Status reflects Android permissions on this device.") }
            item { PermissionRow("Location", state.locationState.permissionLevel.displayLabel(), state.locationState.permissionLevel != LocationPermissionLevel.NONE) }
            item { PermissionRow("SMS", if (granted(Manifest.permission.SEND_SMS)) "Granted" else "Not granted", granted(Manifest.permission.SEND_SMS)) }
            item { PermissionRow("Notifications", if (notificationReady) "Granted or not required" else "Not granted", notificationReady) }
            item { PermissionRow("Microphone", if (granted(Manifest.permission.RECORD_AUDIO)) "Granted" else "Not granted", granted(Manifest.permission.RECORD_AUDIO)) }
            item {
                KavalPrimaryButton(
                    "Open app permission settings",
                    {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                    },
                    Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyDataScreen(
    alerts: List<EmergencyAlert>,
    retentionDays: Int,
    onRetentionChange: (Int) -> Unit,
    onClearInactiveLogs: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(buildSafetyLogCsv(alerts)) }
            }.onSuccess {
                Toast.makeText(context, "Incident Log exported", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }
    Scaffold(topBar = { KavalTopBar("Privacy & Data", onBack) }) { padding ->
        SettingsList(padding) {
            item { KavalSectionHeader("Local logs", "${alerts.size} incident record(s) stored on this device.") }
            item { ChoiceGroup("Auto-delete logs", listOf("28 days", "90 days"), if (retentionDays == 90) "90 days" else "28 days") { onRetentionChange(if (it == "90 days") 90 else 28) } }
            item { KavalSecondaryButton("Export CSV", { exportLauncher.launch("kaval-incident-log.csv") }, Modifier.fillMaxWidth()) }
            item { KavalPrimaryButton("Clear inactive local logs", { confirmClear = true }, Modifier.fillMaxWidth(), emergency = true) }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear inactive logs?") },
            text = { Text("This removes completed incident logs and SMS status rows from this device. Active emergency records are kept.") },
            confirmButton = {
                TextButton(onClick = { onClearInactiveLogs(); confirmClear = false }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestSosScreen(state: KavalUiState, onBack: () -> Unit) {
    Scaffold(topBar = { KavalTopBar("Test SOS", onBack) }) { padding ->
        SettingsList(padding) {
            item { KavalSectionHeader("Guided test checklist", "Test mode does not contact emergency services.") }
            item { PermissionRow("SMS readiness", if (state.demoMode) "Demo mode enabled" else "Real SMS path enabled", !state.demoMode) }
            item { PermissionRow("GPS readiness", state.locationState.status.displayLabel(), state.locationState.location != null) }
            item { PermissionRow("Guardian link readiness", if (state.contacts.isEmpty()) "No contacts configured" else "${state.contacts.size} contact(s)", state.contacts.isNotEmpty()) }
            item { PermissionRow("Recording readiness", if (state.audioEvidenceEnabled) "Audio evidence enabled" else "Disabled", state.audioEvidenceEnabled) }
            item { Text("Use this checklist before a real safety test. Do not call 112 from this page.", color = KavalColors.Muted) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutKavalScreen(onBack: () -> Unit) {
    Scaffold(topBar = { KavalTopBar("About KAVAL", onBack) }) { padding ->
        SettingsList(padding) {
            item {
                KavalGlassCard {
                    KavalSectionHeader("KAVAL", "Personal safety companion app")
                    Text("Kaval helps you send SOS alerts, share live safety links, record local evidence, and guide trusted contacts during high-risk moments.")
                    Text("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = KavalColors.Muted)
                }
            }
            item {
                KavalGlassCard {
                    KavalSectionHeader("Safety limitation")
                    Text("Kaval is not a replacement for police, ambulance, fire, or emergency services. SMS, GPS, internet, and delivery receipts depend on device, carrier, permissions, and signal.")
                }
            }
        }
    }
}

@Composable
private fun SettingsList(
    padding: androidx.compose.foundation.layout.PaddingValues,
    content: LazyListScope.() -> Unit
) {
    val tokens = KavalThemeTokens.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(tokens.background, if (tokens.isMinimal) tokens.background else tokens.surfaceAlt.copy(alpha = 0.5f))
                )
            )
            .padding(padding)
            .padding(if (tokens.isMinimal) 16.dp else 18.dp),
        verticalArrangement = Arrangement.spacedBy(tokens.contentSpacing + 2.dp),
        content = content
    )
}

@Composable
private fun ToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    KavalGlassCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(description, color = KavalColors.Muted)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun PermissionRow(title: String, status: String, ready: Boolean) {
    KavalGlassCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(status, color = KavalColors.Muted)
            }
            KavalStatusBadge(if (ready) "Ready" else "Needs attention", if (ready) KavalColors.Safe else KavalColors.Warning)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(settings: AppearanceSettings, onSave: (AppearanceSettings) -> Unit, onBack: () -> Unit) {
    var current by remember(settings) { mutableStateOf(settings) }

    Scaffold(topBar = { KavalTopBar("Appearance", onBack) }) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ChoiceGroup(
                    "Theme",
                    listOf(
                        "Calm Tone Theme",
                        "Minimalist Theme",
                        "Warm Safety Theme",
                        "Dark Professional Theme",
                        "High-Contrast Emergency Theme"
                    ),
                    current.visualStyle
                ) {
                    current = current.copy(visualStyle = it)
                    onSave(current)
                }
            }
            item { ChoiceGroup("Mode", listOf("System Default", "Light", "Dark"), current.themeMode) { current = current.copy(themeMode = it); onSave(current) } }
            item { ChoiceGroup("Emergency Display", listOf("Silent SOS screen", "Discreet mode", "High visibility mode"), current.motionLevel) { current = current.copy(motionLevel = it) } }
            item { ChoiceGroup("Text Size", listOf("Compact", "Standard", "Large"), current.textSize) { current = current.copy(textSize = it) } }
            item { ChoiceGroup("Button Size", listOf("Compact", "Comfortable", "Large"), current.sosButtonStyle) { current = current.copy(sosButtonStyle = it) } }
            item {
                KavalGlassCard {
                    KavalSectionHeader("Live Preview")
                    KavalStatusBadge("Safety status", KavalColors.Safe)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { KavalSOSButton(onActivate = {}) }
                    KavalStatusBadge("Example warning", KavalColors.Warning)
                    KavalStatusBadge("Example safe", KavalColors.Safe)
                }
            }
            item {
                KavalPrimaryButton(
                    text = "Done",
                    onClick = { onSave(current); onBack() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ChoiceGroup(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    KavalGlassCard {
        KavalSectionHeader(title)
        options.forEach { option ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(option)
                Checkbox(checked = selected == option, onCheckedChange = { if (it) onSelect(option) })
            }
        }
    }
}

@Composable
fun FakeCallScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var caller by remember { mutableStateOf("Mom") }
    var delayLabel by remember { mutableStateOf("Immediate") }
    var incoming by remember { mutableStateOf(false) }
    var answered by remember { mutableStateOf(false) }
    var remainingDelaySeconds by remember { mutableIntStateOf(0) }
    var scheduleGeneration by remember { mutableIntStateOf(0) }
    var callDurationSeconds by remember { mutableIntStateOf(0) }
    val callers = listOf("Mom", "Brother", "Friend", "Emergency Contact")
    val delays = listOf("Immediate", "10 sec", "30 sec", "1 min")

    LaunchedEffect(scheduleGeneration) {
        if (remainingDelaySeconds > 0) {
            while (remainingDelaySeconds > 0) {
                delay(1_000L)
                remainingDelaySeconds -= 1
            }
            incoming = true
        }
    }

    DisposableEffect(incoming, answered) {
        var ringtone: Ringtone? = null
        val vibrator = context.kavalVibrator()
        if (incoming && !answered) {
            val toneUri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context, toneUri)
            ringtone?.audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) ringtone?.isLooping = true
            ringtone?.play()
            val vibrationPattern = longArrayOf(0, 700, 500, 700, 1_200)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(vibrationPattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(vibrationPattern, 0)
            }
        }
        onDispose {
            ringtone?.stop()
            vibrator?.cancel()
        }
    }

    LaunchedEffect(answered, incoming) {
        if (answered && incoming) {
            callDurationSeconds = 0
            while (answered && incoming) {
                delay(1_000L)
                callDurationSeconds += 1
            }
        }
    }

    if (incoming) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF05070B))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(Modifier.height(18.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .background(Color(0xFF1F2937), RoundedCornerShape(56.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(caller.firstOrNull()?.uppercase() ?: "C", style = MaterialTheme.typography.displayMedium, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text(caller, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Color.White)
                    Text(
                        if (answered) formatCallDuration(callDurationSeconds) else "Calling...",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
                if (answered) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                            CallControl("Mute", Icons.Default.Pause)
                            CallControl("Speaker", Icons.Default.GraphicEq)
                            CallControl("Keypad", Icons.Default.Menu)
                        }
                        FloatingActionButton(
                            onClick = { incoming = false; answered = false },
                            containerColor = Color(0xFFE53935),
                            contentColor = Color.White
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "End call")
                        }
                    }
                } else {
                    IncomingCallResponder(
                        onAnswer = { answered = true },
                        onDecline = { incoming = false; answered = false }
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }
        return
    }

    Scaffold(topBar = { KavalTopBar("Call setup", onBack) }) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(padding)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    KavalGlassCard {
                        KavalSectionHeader("Caller display name", "This is the name shown on the incoming call screen.")
                        OutlinedTextField(
                            value = caller,
                            onValueChange = { caller = it.take(32) },
                            label = { Text("Contact name") },
                            placeholder = { Text("Mom, Friend, Driver...") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
                item { ChoiceGroup("Quick names", callers, caller) { caller = it } }
                item { ChoiceGroup("Delay", delays, delayLabel) { delayLabel = it } }
                item {
                    KavalPrimaryButton(
                        text = if (remainingDelaySeconds > 0) "Call Scheduled" else "Start Call",
                        onClick = {
                            remainingDelaySeconds = when (delayLabel) {
                                "10 sec" -> 10
                                "30 sec" -> 30
                                "1 min" -> 60
                                else -> 0
                            }
                            if (remainingDelaySeconds == 0) {
                                incoming = true
                            } else {
                                scheduleGeneration += 1
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (remainingDelaySeconds > 0) {
                    item {
                        KavalGlassCard {
                            Text("Incoming call will appear in $remainingDelaySeconds seconds.")
                            KavalSecondaryButton(
                                "Cancel Call",
                                {
                                    scheduleGeneration += 1
                                    remainingDelaySeconds = 0
                                },
                                Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
    }
}

@Composable
private fun IncomingCallResponder(
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(26.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CallShortcut("Remind Me", Icons.Default.Info)
            CallShortcut("Message", Icons.Default.Send)
        }
        SlideToAnswer(onAnswer = onAnswer)
        TextButton(onClick = onDecline) {
            Text("Decline", color = Color.White.copy(alpha = 0.68f))
        }
    }
}

@Composable
private fun CallShortcut(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
        Text(label, color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SlideToAnswer(onAnswer: () -> Unit) {
    val density = LocalDensity.current
    val thumbSize = 54.dp
    var thumbOffsetPx by remember { mutableStateOf(0f) }

    BoxWithConstraints(
        modifier = Modifier
            .width(270.dp)
            .height(64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(Color(0xFFC7C7CC).copy(alpha = 0.82f))
            .padding(5.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val maxOffsetPx = with(density) { (maxWidth - thumbSize - 10.dp).toPx() }.coerceAtLeast(0f)
        val dragState = rememberDraggableState { delta ->
            thumbOffsetPx = (thumbOffsetPx + delta).coerceIn(0f, maxOffsetPx)
        }
        Text(
            "slide to answer",
            modifier = Modifier.align(Alignment.Center),
            color = Color(0xFF5E5E64),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetPx.roundToInt(), 0) }
                .size(thumbSize)
                .clip(RoundedCornerShape(27.dp))
                .background(Color.White)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = dragState,
                    onDragStopped = {
                        if (thumbOffsetPx >= maxOffsetPx * 0.72f) {
                            thumbOffsetPx = maxOffsetPx
                            onAnswer()
                        } else {
                            thumbOffsetPx = 0f
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Call, contentDescription = "Slide to answer", tint = Color(0xFF61C46E))
        }
    }
}

@Composable
private fun CallControl(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = Color.White)
        }
        Text(label, color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodySmall)
    }
}

private fun formatCallDuration(seconds: Int): String {
    val minutes = seconds / 60
    val remainingSeconds = seconds % 60
    return "%02d:%02d".format(minutes, remainingSeconds)
}

private fun android.content.Context.kavalVibrator(): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        getSystemService(Vibrator::class.java)
    }
}

@Composable
fun EmergencyCountdownScreen(onCancel: () -> Unit, onTriggered: () -> Unit) {
    var count by remember { mutableIntStateOf(3) }
    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        @Suppress("DEPRECATION")
        val wakeLock = context.getSystemService(PowerManager::class.java).newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "Kaval:SosCountdown"
        ).apply { acquire(10_000L) }
        view.keepScreenOn = true

        onDispose {
            if (wakeLock.isHeld) wakeLock.release()
            view.keepScreenOn = false
        }
    }
    LaunchedEffect(Unit) {
        while (count > 0) {
            delay(1000)
            count -= 1
        }
        onTriggered()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(KavalColors.Emergency)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("Emergency alert in", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Text(count.coerceAtLeast(0).toString(), color = Color.White, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black)
            Text("Cancel if this was accidental.", color = Color.White.copy(alpha = 0.9f))
            KavalSecondaryButton("Cancel", onCancel)
        }
    }
}

@Composable
fun EmergencyModeScreen(state: KavalUiState, onStop: () -> Unit) {
    BackHandler(enabled = true) {}
    val context = LocalContext.current
    val alert = state.alerts.firstOrNull()
    var responseSeconds by remember(alert?.id) { mutableIntStateOf(15) }
    var critical by remember(alert?.id) { mutableStateOf(false) }

    LaunchedEffect(alert?.id, critical) {
        if (!critical) {
            while (responseSeconds > 0) {
                delay(1_000L)
                responseSeconds -= 1
            }
            critical = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(18.dp)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (critical) "CRITICAL - UNABLE TO RESPOND" else "EMERGENCY ACTIVE",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black
                    )
                    Text("Emergency ID: ${alert?.id ?: "Pending"}", color = Color.White.copy(alpha = 0.72f))
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("SMS: ${alert?.smsStatus?.replace('_', ' ') ?: "queued"}", color = Color.White)
                    Text("Sent: ${alert?.sentCount ?: 0}/${alert?.contactsAttempted ?: 0}  Delivered: ${alert?.deliveredCount ?: 0}  Failed: ${alert?.failedCount ?: 0}", color = Color.White.copy(alpha = 0.78f))
                    Text("Location: ${alert?.locationLabel ?: "Checking location"}", color = Color.White)
                    Text("Audio: ${if (alert?.audioFilePath != null) "Recording locally" else "Not recording"}", color = Color.White)
                }
            }
            item {
                if (!critical) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Are you able to respond?", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        KavalPrimaryButton("YES, I'M HERE", { critical = false }, Modifier.fillMaxWidth())
                        KavalSecondaryButton("NO / CAN'T RESPOND", { critical = true }, Modifier.fillMaxWidth())
                        Text("Auto-classifying in: ${responseSeconds.coerceAtLeast(0)}s", color = Color.White.copy(alpha = 0.78f))
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    KavalPrimaryButton("I AM SAFE", onStop, Modifier.fillMaxWidth(), emergency = false)
                    KavalPrimaryButton("STILL IN DANGER", { critical = true }, Modifier.fillMaxWidth(), emergency = false)
                    KavalPrimaryButton(
                        "CALL 112",
                        { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) },
                        Modifier.fillMaxWidth(),
                        emergency = true
                    )
                    KavalSecondaryButton("Recording audio - Stop", { AudioRecordingStopper.stop(context) }, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private object AudioRecordingStopper {
    fun stop(context: Context) {
        com.kaval.app.service.KavalForegroundService.stopRecording(context)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KavalTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        }
    )
}
