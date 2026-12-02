package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOutGoogle
import com.example.data.local.RunDatabase
import com.example.data.model.RunEntity
import com.example.data.repository.RunRepository
import com.example.ui.screens.ActiveRunScreen
import com.example.ui.screens.AuthGateScreen
import com.example.ui.screens.CustomCalendarPickerModal
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MultiDateHistoryScreen
import com.example.ui.screens.ProfileAndCloudSyncScreen
import com.example.ui.screens.RunSummaryDialog
import com.example.ui.theme.DeepMidnightPlum
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MutedLavenderGrey
import com.example.ui.theme.NeonLilac
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RunTrackTheme
import com.example.viewmodel.RunTrackScreen
import com.example.viewmodel.RunTrackViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RunTrackTheme {
                RunTrackAppRoot()
            }
        }
    }
}

@Composable
fun RunTrackAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthGateScreen(onAuthSuccess = { /* authStateFlow automatically transitions */ })
    } else {
        AuthenticatedRunTrackShell(user = user)
    }
}

@Composable
private fun AuthenticatedRunTrackShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RunTrackViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                val runDao = RunDatabase.getInstance(app).runDao()
                val repository = RunRepository(
                    db = firestore,
                    runDao = runDao,
                    auth = Firebase.auth
                )
                RunTrackViewModel(
                    repository = repository,
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Runner",
                    userEmail = user.email ?: "",
                    userAvatarUrl = user.photoUrl?.toString()
                )
            }
        }
    )

    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val todayDateString by viewModel.todayDateString.collectAsStateWithLifecycle()
    val selectedDateString by viewModel.selectedDateString.collectAsStateWithLifecycle()
    val dailySummary by viewModel.selectedDaySummary.collectAsStateWithLifecycle()
    val allUserRuns by viewModel.allUserRuns.collectAsStateWithLifecycle()
    val datesWithRuns by viewModel.datesWithRuns.collectAsStateWithLifecycle()
    val activeTelemetry by viewModel.activeTelemetry.collectAsStateWithLifecycle()
    val selectedRunForDetail by viewModel.selectedRunForDetail.collectAsStateWithLifecycle()
    val showCalendarModal by viewModel.showCalendarModal.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = PitchBlack,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                containerColor = DeepObsidian,
                windowInsets = WindowInsets.navigationBars
            ) {
                val navItems = listOf(
                    Triple(RunTrackScreen.DASHBOARD, "Dashboard", Icons.Default.Dashboard),
                    Triple(RunTrackScreen.ACTIVE_RUN, "Tracker", Icons.AutoMirrored.Filled.DirectionsRun),
                    Triple(RunTrackScreen.HISTORY_CALENDAR, "Multi-Date", Icons.Default.CalendarMonth),
                    Triple(RunTrackScreen.PROFILE_SYNC, "Cloud Sync", Icons.Default.Person)
                )
                navItems.forEach { (screen, label, icon) ->
                    NavigationBarItem(
                        selected = currentScreen == screen,
                        onClick = { viewModel.navigateTo(screen) },
                        icon = { Icon(imageVector = icon, contentDescription = label) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = PureWhite,
                            selectedTextColor = NeonLilac,
                            indicatorColor = DeepMidnightPlum,
                            unselectedIconColor = MutedLavenderGrey,
                            unselectedTextColor = MutedLavenderGrey
                        ),
                        modifier = Modifier.testTag("nav_${screen.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                RunTrackScreen.DASHBOARD -> {
                    HomeDashboardScreen(
                        selectedDateString = selectedDateString,
                        todayDateString = todayDateString,
                        dailySummary = dailySummary,
                        datesWithRuns = datesWithRuns,
                        activeTelemetry = activeTelemetry,
                        syncState = syncState,
                        onSelectDate = { viewModel.selectDate(it) },
                        onJumpToToday = { viewModel.jumpToToday() },
                        onOpenCalendarModal = { viewModel.setShowCalendarModal(true) },
                        onStartWorkout = { simulate -> viewModel.startWorkout(context, simulateGps = simulate) },
                        onResumeActiveRunScreen = { viewModel.navigateTo(RunTrackScreen.ACTIVE_RUN) },
                        onSelectRunDetail = { viewModel.openRunDetail(it) }
                    )
                }
                RunTrackScreen.ACTIVE_RUN -> {
                    ActiveRunScreen(
                        telemetry = activeTelemetry,
                        onTogglePause = { viewModel.togglePauseWorkout() },
                        onToggleSimulateGps = { viewModel.setSimulatedGps(it) },
                        onFinishRun = { viewModel.finishAndSaveWorkout(context) },
                        onNavigateBackToDashboard = { viewModel.navigateTo(RunTrackScreen.DASHBOARD) }
                    )
                }
                RunTrackScreen.HISTORY_CALENDAR -> {
                    MultiDateHistoryScreen(
                        allRuns = allUserRuns,
                        datesWithRuns = datesWithRuns,
                        selectedDateString = selectedDateString,
                        onSelectDateAndViewDashboard = { dateStr ->
                            viewModel.selectDate(dateStr)
                            viewModel.navigateTo(RunTrackScreen.DASHBOARD)
                        },
                        onOpenCalendarModal = { viewModel.setShowCalendarModal(true) },
                        onSelectRunDetail = { viewModel.openRunDetail(it) },
                        onNavigateBack = { viewModel.navigateTo(RunTrackScreen.DASHBOARD) }
                    )
                }
                RunTrackScreen.PROFILE_SYNC -> {
                    val syncedCount = allUserRuns.count { it.syncStatus == RunEntity.SYNC_STATUS_SYNCED }
                    ProfileAndCloudSyncScreen(
                        userId = user.uid,
                        displayName = user.displayName ?: "Runner",
                        email = user.email ?: "",
                        totalRunsCount = allUserRuns.size,
                        syncedRunsCount = syncedCount,
                        syncState = syncState,
                        onManualSync = { viewModel.triggerManualCloudSync() },
                        onSignOut = {
                            signOutGoogle(
                                credentialManager = credentialManager,
                                onSignOutComplete = {},
                                scope = scope
                            )
                        },
                        onNavigateBack = { viewModel.navigateTo(RunTrackScreen.DASHBOARD) }
                    )
                }
            }

            if (showCalendarModal) {
                CustomCalendarPickerModal(
                    selectedDateString = selectedDateString,
                    onDateSelected = { pickedDate ->
                        viewModel.selectDate(pickedDate)
                    },
                    onDismiss = { viewModel.setShowCalendarModal(false) }
                )
            }

            val detailRun = selectedRunForDetail
            if (detailRun != null) {
                RunSummaryDialog(
                    run = detailRun,
                    onDismiss = { viewModel.dismissRunDetail() },
                    onDeleteRun = { runId -> viewModel.deleteRunRecord(runId) }
                )
            }
        }
    }
}
