package com.kaval.app.presentation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kaval.app.core.components.BottomNavItems
import com.kaval.app.core.components.GlobalSOSButton
import com.kaval.app.core.components.KavalBottomNavBar
import com.kaval.app.core.theme.KavalColors
import com.kaval.app.core.theme.KavalTheme
import com.kaval.app.domain.model.LocationPermissionLevel
import com.kaval.app.domain.model.ReadinessCheck
import com.kaval.app.domain.model.ReadinessFix
import com.kaval.app.domain.model.ReadinessItem
import com.kaval.app.presentation.navigation.KavalRoutes
import com.kaval.app.presentation.screens.ActivityLogScreen
import com.kaval.app.presentation.screens.AppearanceScreen
import com.kaval.app.presentation.screens.AboutKavalScreen
import com.kaval.app.presentation.screens.ContactsScreen
import com.kaval.app.presentation.screens.EmergencyCountdownScreen
import com.kaval.app.presentation.screens.EmergencyFlowScreen
import com.kaval.app.presentation.screens.FakeCallScreen
import com.kaval.app.presentation.screens.GuardianModeSettingsScreen
import com.kaval.app.presentation.screens.HomeScreen
import com.kaval.app.presentation.screens.HelplineScreen
import com.kaval.app.presentation.screens.JourneyDestinationSearchScreen
import com.kaval.app.presentation.screens.MapScreen
import com.kaval.app.presentation.screens.MedicalInfoScreen
import com.kaval.app.presentation.screens.PermissionExplanationContent
import com.kaval.app.presentation.screens.PermissionsScreen
import com.kaval.app.presentation.screens.ProfileScreen
import com.kaval.app.presentation.screens.PrivacyDataScreen
import com.kaval.app.presentation.screens.SafetyPreferencesScreen
import com.kaval.app.presentation.screens.SettingsScreen
import com.kaval.app.presentation.screens.SosSettingsScreen
import com.kaval.app.presentation.screens.TestSosScreen
import com.kaval.app.service.KavalForegroundService

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KavalApp(
    viewModel: AppViewModel = viewModel(),
    sosViewModel: SosViewModel = viewModel(),
    readinessViewModel: ReadinessViewModel = viewModel(),
    openEmergencyIncidentId: Long? = null,
    onEmergencyIntentConsumed: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val readiness by readinessViewModel.items.collectAsStateWithLifecycle()
    val readinessDialogVisible by readinessViewModel.dialogVisible.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val bottomRoutes = BottomNavItems.map { it.route }.toSet()
    var pendingSmsPermissionGranted by remember { mutableStateOf(false) }
    var showSmsExplanation by remember { mutableStateOf(false) }
    var showAudioExplanation by remember { mutableStateOf(false) }
    var showCoarseLocationExplanation by remember { mutableStateOf(false) }
    var showFineLocationExplanation by remember { mutableStateOf(false) }
    var locationPermissionDenied by remember { mutableStateOf(false) }
    var locationExplanationOffered by remember { mutableStateOf(false) }

    val fineLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshLocationPermission()
        locationPermissionDenied = false
        if (granted || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            viewModel.refreshLocation()
        }
    }

    val coarseLocationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshLocationPermission()
        locationPermissionDenied = !granted
        if (granted) showFineLocationExplanation = true
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLocation()
    }

    LaunchedEffect(currentRoute, state.locationState.permissionLevel) {
        if (currentRoute == KavalRoutes.Map &&
            state.locationState.permissionLevel == com.kaval.app.domain.model.LocationPermissionLevel.NONE &&
            !locationExplanationOffered
        ) {
            locationExplanationOffered = true
            showCoarseLocationExplanation = true
        }
    }

    fun beginLocationPermissionFlow() {
        when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED -> {
                showCoarseLocationExplanation = true
            }
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED -> {
                showFineLocationExplanation = true
            }
            else -> viewModel.refreshLocation()
        }
    }

    fun openJourneySearch() {
        if (state.locationState.permissionLevel == LocationPermissionLevel.NONE) {
            beginLocationPermissionFlow()
            return
        }
        navController.navigate(KavalRoutes.JourneySearch)
    }

    /** Sends "Fix now" to the screen or system setting that can actually resolve the problem. */
    fun applyReadinessFix(item: ReadinessItem) {
        readinessViewModel.dismissDialog()
        when (item.fix) {
            ReadinessFix.APP_PERMISSION_SETTINGS ->
                if (item.check == ReadinessCheck.LOCATION) {
                    beginLocationPermissionFlow()
                } else {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        )
                    )
                }
            ReadinessFix.LOCATION_SOURCE_SETTINGS ->
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            ReadinessFix.GUARDIAN_SETUP -> navController.navigate(KavalRoutes.Contacts)
            ReadinessFix.SEND_TEST_ALERT -> navController.navigate(KavalRoutes.TestSos)
            ReadinessFix.RETRY_TRACKING_UPLOAD -> navController.navigate(KavalRoutes.GuardianSettings)
            // "No signal" has no settings screen — the dialog already named the cause.
            ReadinessFix.NONE -> Unit
        }
    }

    fun navigateBack() {
        if (!navController.popBackStack()) {
            navController.navigate(KavalRoutes.Home) {
                popUpTo(KavalRoutes.Home) { inclusive = true }
            }
        }
    }

    fun enterEmergencyMode(incidentId: Long) {
        if (incidentId <= 0L) return
        navController.navigate(KavalRoutes.emergencyMode(incidentId)) {
            popUpTo(KavalRoutes.Home)
        }
    }

    LaunchedEffect(openEmergencyIncidentId) {
        val incidentId = openEmergencyIncidentId
        if (incidentId != null && incidentId > 0L) {
            enterEmergencyMode(incidentId)
            onEmergencyIntentConsumed()
        }
    }

    fun triggerSos(smsPermissionGranted: Boolean, audioPermissionGranted: Boolean) {
        sosViewModel.trigger(state, smsPermissionGranted, audioPermissionGranted) { incidentId ->
            enterEmergencyMode(incidentId)
        }
    }

    fun hasRecordingPermissions(): Boolean {
        val hasAudio = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotifications = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        return hasAudio && hasNotifications
    }

    fun continueAfterSmsDecision(smsPermissionGranted: Boolean) {
        pendingSmsPermissionGranted = smsPermissionGranted
        if (!state.audioEvidenceEnabled) {
            triggerSos(smsPermissionGranted, audioPermissionGranted = false)
        } else if (hasRecordingPermissions()) {
            triggerSos(smsPermissionGranted, audioPermissionGranted = true)
        } else {
            showAudioExplanation = true
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val audioGranted = grants[Manifest.permission.RECORD_AUDIO] == true
        val notificationGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            grants[Manifest.permission.POST_NOTIFICATIONS] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        triggerSos(
            smsPermissionGranted = pendingSmsPermissionGranted,
            audioPermissionGranted = audioGranted && notificationGranted
        )
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        continueAfterSmsDecision(granted)
    }

    fun triggerEmergencyFlow() {
        if (state.demoMode) {
            triggerSos(smsPermissionGranted = false, audioPermissionGranted = false)
            return
        }

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (hasSmsPermission) {
            continueAfterSmsDecision(smsPermissionGranted = true)
        } else {
            showSmsExplanation = true
        }
    }
    KavalTheme(settings = state.appearance) {
        Scaffold(
            topBar = {
                if (currentRoute in bottomRoutes) {
                    KavalMainTopBar(
                        demoMode = state.demoMode,
                        onMenu = { navController.navigate(KavalRoutes.Settings) }
                    )
                }
            },
            floatingActionButton = {
                if (currentRoute in bottomRoutes && currentRoute != KavalRoutes.Home) {
                    GlobalSOSButton(onActivate = { navController.navigate(KavalRoutes.Countdown) })
                }
            },
            bottomBar = {
                if (currentRoute in bottomRoutes) {
                    KavalBottomNavBar(currentRoute, BottomNavItems) { route ->
                        navController.navigate(route) {
                            popUpTo(KavalRoutes.Home)
                            launchSingleTop = true
                        }
                    }
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = KavalRoutes.Home,
                modifier = Modifier.padding(padding)
            ) {
                composable(KavalRoutes.Home) {
                    HomeScreen(
                        state = state,
                        readiness = readiness,
                        readinessDialogVisible = readinessDialogVisible,
                        onCheckReadiness = { readinessViewModel.checkStatus() },
                        onDismissReadinessDialog = readinessViewModel::dismissDialog,
                        onFixReadiness = { applyReadinessFix(it) },
                        onSos = { navController.navigate(KavalRoutes.Countdown) },
                        onSettings = { navController.navigate(KavalRoutes.Settings) },
                        onFakeCall = { navController.navigate(KavalRoutes.FakeCall) },
                        onRefresh = {
                            viewModel.refreshLocation()
                            readinessViewModel.refresh()
                        },
                        onGuardianModeChange = viewModel::setGuardianMode,
                        onPassiveSafetyChange = viewModel::setPassiveSafety,
                        onStartJourney = { openJourneySearch() },
                        onBoarded = viewModel::markBoarded,
                        onReached = viewModel::markReached
                    )
                }
                composable(KavalRoutes.Map) {
                    MapScreen(
                        state = state,
                        onBack = { navigateBack() },
                        locationAccessDenied = locationPermissionDenied,
                        onRequestLocationPermission = { beginLocationPermissionFlow() },
                        onRefreshLocation = viewModel::refreshLocation,
                        onDestinationQueryChange = viewModel::updateDestinationQuery,
                        onSearchDestinations = viewModel::searchDestinations,
                        onDestinationSelected = viewModel::setDestination,
                        onClearDestination = viewModel::clearDestination,
                        onStartJourney = viewModel::startJourney,
                        onRefreshRouteEta = viewModel::refreshRouteEta
                    )
                }
                composable(KavalRoutes.Helpline) {
                    HelplineScreen(state.contacts)
                }
                composable(KavalRoutes.Contacts) {
                    ContactsScreen(
                        contacts = state.contacts,
                        onSave = viewModel::saveContact,
                        onDelete = viewModel::deleteContact,
                        onBack = { navigateBack() }
                    )
                }
                composable(KavalRoutes.Activity) {
                    ActivityLogScreen(
                        alerts = state.alerts,
                        retentionDays = state.logRetentionDays,
                        onRetentionChange = viewModel::setLogRetentionDays,
                        onBack = { navigateBack() }
                    )
                }
                composable(KavalRoutes.Settings) {
                    SettingsScreen(
                        state = state,
                        onProfile = { navController.navigate(KavalRoutes.Profile) },
                        onContacts = { navController.navigate(KavalRoutes.Contacts) },
                        onMedicalInfo = { navController.navigate(KavalRoutes.MedicalInfo) },
                        onSosSettings = { navController.navigate(KavalRoutes.SosSettings) },
                        onGuardianSettings = { navController.navigate(KavalRoutes.GuardianSettings) },
                        onSafetyPreferences = { navController.navigate(KavalRoutes.SafetyPreferences) },
                        onPermissions = { navController.navigate(KavalRoutes.Permissions) },
                        onPrivacyData = { navController.navigate(KavalRoutes.PrivacyData) },
                        onAppearance = { navController.navigate(KavalRoutes.Appearance) },
                        onTestSos = { navController.navigate(KavalRoutes.TestSos) },
                        onHistory = { navController.navigate(KavalRoutes.Activity) },
                        onAbout = { navController.navigate(KavalRoutes.About) }
                    )
                }
                composable(KavalRoutes.Profile) {
                    ProfileScreen(
                        profile = state.profile,
                        onSave = viewModel::saveProfile,
                        onBack = { navigateBack() }
                    )
                }
                composable(KavalRoutes.Appearance) {
                    AppearanceScreen(settings = state.appearance, onSave = viewModel::saveAppearance, onBack = { navigateBack() })
                }
                composable(KavalRoutes.MedicalInfo) {
                    MedicalInfoScreen(
                        profile = state.profile,
                        onSave = viewModel::saveProfile,
                        onBack = { navigateBack() }
                    )
                }
                composable(KavalRoutes.SosSettings) {
                    SosSettingsScreen(
                        state = state,
                        onBack = { navigateBack() },
                        onDemoModeChange = viewModel::setDemoMode,
                        onAudioEvidenceChange = viewModel::setAudioEvidenceEnabled
                    )
                }
                composable(KavalRoutes.GuardianSettings) {
                    GuardianModeSettingsScreen(
                        state = state,
                        onBack = { navigateBack() },
                        onContacts = { navController.navigate(KavalRoutes.Contacts) },
                        onGuardianModeChange = viewModel::setGuardianMode
                    )
                }
                composable(KavalRoutes.SafetyPreferences) {
                    SafetyPreferencesScreen(
                        state = state,
                        onBack = { navigateBack() },
                        onPassiveSafetyChange = viewModel::setPassiveSafety
                    )
                }
                composable(KavalRoutes.Permissions) {
                    PermissionsScreen(state = state, onBack = { navigateBack() })
                }
                composable(KavalRoutes.PrivacyData) {
                    PrivacyDataScreen(
                        alerts = state.alerts,
                        retentionDays = state.logRetentionDays,
                        onRetentionChange = viewModel::setLogRetentionDays,
                        onClearInactiveLogs = viewModel::clearInactiveLogs,
                        onBack = { navigateBack() }
                    )
                }
                composable(KavalRoutes.TestSos) {
                    TestSosScreen(state = state, onBack = { navigateBack() })
                }
                composable(KavalRoutes.About) {
                    AboutKavalScreen(onBack = { navigateBack() })
                }
                composable(KavalRoutes.JourneySearch) {
                    JourneyDestinationSearchScreen(
                        state = state,
                        onBack = { navigateBack() },
                        onDestinationQueryChange = viewModel::updateDestinationQuery,
                        onSearchDestinations = viewModel::searchDestinations,
                        onDestinationSelected = viewModel::setDestination,
                        onClearDestination = viewModel::clearDestination,
                        onRefreshLocation = viewModel::refreshLocation,
                        onRefreshRouteEta = viewModel::refreshRouteEta,
                        onStartJourney = {
                            viewModel.refreshLocation()
                            viewModel.startJourney()
                            navigateBack()
                        }
                    )
                }
                composable(KavalRoutes.FakeCall) { FakeCallScreen(onBack = { navigateBack() }) }
                composable(KavalRoutes.Countdown) {
                    EmergencyCountdownScreen(
                        onCancel = { navController.popBackStack() },
                        onTriggered = { triggerEmergencyFlow() }
                    )
                }
                composable(
                    route = KavalRoutes.EmergencyModePattern,
                    arguments = listOf(navArgument(KavalRoutes.EmergencyIncidentArg) { type = NavType.LongType })
                ) { backStackEntry ->
                    val incidentId = backStackEntry.arguments?.getLong(KavalRoutes.EmergencyIncidentArg) ?: -1L
                    EmergencyFlowScreen(
                        incidentId = incidentId,
                        state = state,
                        onGuardianUpdate = { type, message ->
                            sosViewModel.sendGuardianUpdate(state, type, message)
                        },
                        onSafe = {
                            sosViewModel.sendGuardianUpdate(
                                state,
                                "I_AM_SAFE",
                                "${state.profile.name.ifBlank { "Kaval user" }} confirmed they are safe. Emergency monitoring can stop."
                            )
                            sosViewModel.completeTrackingSession()
                            KavalForegroundService.stop(context)
                            viewModel.stopEmergency()
                            navController.navigate(KavalRoutes.Home) {
                                popUpTo(KavalRoutes.Home) { inclusive = true }
                            }
                        },
                        onStopRecording = { KavalForegroundService.stopRecording(context) }
                    )
                }
            }
        }
    }

    if (showCoarseLocationExplanation) {
        ModalBottomSheet(onDismissRequest = { showCoarseLocationExplanation = false }) {
            PermissionExplanationContent(
                title = "Allow approximate location?",
                reason = "Kaval needs your location to show your position and share it with guardians during emergencies.",
                onAllow = {
                    showCoarseLocationExplanation = false
                    coarseLocationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                },
                onDismiss = { showCoarseLocationExplanation = false }
            )
        }
    }

    if (showFineLocationExplanation) {
        ModalBottomSheet(onDismissRequest = { showFineLocationExplanation = false }) {
            PermissionExplanationContent(
                title = "Enable precise location?",
                reason = "Precise location helps Kaval place you accurately on the map and attach a more useful location to SOS alerts.",
                onAllow = {
                    showFineLocationExplanation = false
                    fineLocationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                },
                onDismiss = {
                    showFineLocationExplanation = false
                    viewModel.refreshLocation()
                }
            )
        }
    }

    if (showSmsExplanation) {
        ModalBottomSheet(onDismissRequest = {
            showSmsExplanation = false
            continueAfterSmsDecision(smsPermissionGranted = false)
        }) {
            PermissionExplanationContent(
                title = "Allow emergency SMS?",
                reason = "Kaval uses SMS only when a real SOS is triggered. If denied, Emergency Mode still opens, but trusted contacts will not receive the cellular alert.",
                onAllow = {
                    showSmsExplanation = false
                    smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
                },
                onDismiss = {
                    showSmsExplanation = false
                    continueAfterSmsDecision(smsPermissionGranted = false)
                }
            )
        }
    }

    if (showAudioExplanation) {
        ModalBottomSheet(onDismissRequest = {
            showAudioExplanation = false
            triggerSos(pendingSmsPermissionGranted, audioPermissionGranted = false)
        }) {
            PermissionExplanationContent(
                title = "Record local SOS evidence?",
                reason = "Kaval records audio only after a real SOS so you have local evidence. A persistent notification stays visible, recording stops after 10 minutes, and the file never leaves this device unless you share it.",
                onAllow = {
                    showAudioExplanation = false
                    val permissions = buildList {
                        add(Manifest.permission.RECORD_AUDIO)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }.toTypedArray()
                    audioPermissionLauncher.launch(permissions)
                },
                onDismiss = {
                    showAudioExplanation = false
                    triggerSos(pendingSmsPermissionGranted, audioPermissionGranted = false)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KavalMainTopBar(
    demoMode: Boolean,
    onMenu: () -> Unit
) {
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onMenu) {
                Icon(Icons.Default.Menu, contentDescription = "Open profile and settings")
            }
        },
        title = {
            Row {
                Icon(
                    Icons.Default.Security,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(22.dp),
                    tint = KavalColors.Emergency
                )
                Text("Kaval", fontWeight = FontWeight.Bold)
            }
        },
        actions = {
            if (demoMode) {
                Text(
                    "DEMO",
                    modifier = Modifier.padding(end = 8.dp),
                    color = KavalColors.Warning,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
