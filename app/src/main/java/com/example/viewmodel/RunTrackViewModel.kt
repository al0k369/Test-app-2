package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActiveRunTelemetryState
import com.example.data.model.DailyRunSummary
import com.example.data.model.DateUtils
import com.example.data.model.RunEntity
import com.example.data.repository.RunRepository
import com.example.service.RunTelemetryManager
import com.example.service.RunTrackingForegroundService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class RunTrackScreen {
    DASHBOARD,
    ACTIVE_RUN,
    HISTORY_CALENDAR,
    PROFILE_SYNC
}

data class SyncFeedbackState(
    val isSyncing: Boolean = false,
    val lastSyncedTimestampMs: Long? = null,
    val statusMessage: String = "Cloud Firestore Connected",
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class RunTrackViewModel(
    private val repository: RunRepository,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
    private val userAvatarUrl: String?
) : ViewModel() {

    private val _currentScreen = MutableStateFlow(RunTrackScreen.DASHBOARD)
    val currentScreen: StateFlow<RunTrackScreen> = _currentScreen.asStateFlow()

    private val _todayDateString = MutableStateFlow(DateUtils.formatDateString())
    val todayDateString: StateFlow<String> = _todayDateString.asStateFlow()

    private val _selectedDateString = MutableStateFlow(DateUtils.formatDateString())
    val selectedDateString: StateFlow<String> = _selectedDateString.asStateFlow()

    // Modal state for Run Summary (post-run or historical detail)
    private val _selectedRunForDetail = MutableStateFlow<RunEntity?>(null)
    val selectedRunForDetail: StateFlow<RunEntity?> = _selectedRunForDetail.asStateFlow()

    private val _showCalendarModal = MutableStateFlow(false)
    val showCalendarModal: StateFlow<Boolean> = _showCalendarModal.asStateFlow()

    private val _syncState = MutableStateFlow(SyncFeedbackState())
    val syncState: StateFlow<SyncFeedbackState> = _syncState.asStateFlow()

    // Live telemetry stream from Foreground Service / RunTelemetryManager
    val activeTelemetry: StateFlow<ActiveRunTelemetryState> = RunTelemetryManager.telemetryState

    // Reactive DailyRunSummary for the currently selected YYYY-MM-DD date
    val selectedDaySummary: StateFlow<DailyRunSummary> = _selectedDateString
        .flatMapLatest { dateStr ->
            repository.observeDailySummary(currentUserId, dateStr)
        }
        .catch { e ->
            Log.w(TAG, "Error observing daily summary", e)
            emit(DailyRunSummary(dateString = _selectedDateString.value))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DailyRunSummary(dateString = _selectedDateString.value)
        )

    // All runs for the authenticated user (for overall lifetime stats and history view)
    val allUserRuns: StateFlow<List<RunEntity>> = repository.observeLocalRunsForUser(currentUserId)
        .catch { e ->
            Log.w(TAG, "Error observing all user runs", e)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    // Set of YYYY-MM-DD strings that have at least 1 recorded run (drives neon dots on date strip)
    val datesWithRuns: StateFlow<Set<String>> = repository.observeDatesWithRuns(currentUserId)
        .catch { e ->
            Log.w(TAG, "Error observing dates with runs", e)
            emit(emptySet())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptySet()
        )

    init {
        initializeUserAndCloudSync()
        observeCloudRealtimeMirror()
        startMidnightRolloverWatcher()
    }

    private fun initializeUserAndCloudSync() {
        viewModelScope.launch {
            _syncState.value = _syncState.value.copy(
                isSyncing = true,
                statusMessage = "Syncing with Google Account..."
            )
            repository.syncUserProfile(
                displayName = userDisplayName,
                email = userEmail,
                avatarUrl = userAvatarUrl
            )
            repository.syncPendingLocalRuns()
            val pullRes = repository.pullAndMergeUserRunsFromCloud()
            if (pullRes.isSuccess) {
                _syncState.value = SyncFeedbackState(
                    isSyncing = false,
                    lastSyncedTimestampMs = System.currentTimeMillis(),
                    statusMessage = "All runs synced to Google Account",
                    errorMessage = null
                )
            } else {
                _syncState.value = SyncFeedbackState(
                    isSyncing = false,
                    lastSyncedTimestampMs = _syncState.value.lastSyncedTimestampMs,
                    statusMessage = "Offline-first mode active",
                    errorMessage = pullRes.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    private fun observeCloudRealtimeMirror() {
        viewModelScope.launch {
            repository.observeCloudRuns(currentUserId)
                .catch { e ->
                    Log.w(TAG, "Realtime cloud mirror paused: ${e.message}")
                }
                .collect {
                    _syncState.value = _syncState.value.copy(
                        isSyncing = false,
                        lastSyncedTimestampMs = System.currentTimeMillis(),
                        statusMessage = "Synced with Google Cloud Firestore",
                        errorMessage = null
                    )
                }
        }
    }

    /**
     * PRD 3.2 Automatic Day Rollover:
     * When the physical device crosses midnight (00:00:00), automatically updates the "Today" index.
     * Workouts started prior to midnight stay cataloged under their initial start timestamp date.
     */
    private fun startMidnightRolloverWatcher() {
        viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                val latestToday = DateUtils.formatDateString()
                val previousToday = _todayDateString.value
                if (latestToday != previousToday) {
                    _todayDateString.value = latestToday
                    if (_selectedDateString.value == previousToday) {
                        _selectedDateString.value = latestToday
                    }
                }
            }
        }
    }

    fun selectDate(dateString: String) {
        _selectedDateString.value = dateString
    }

    fun jumpToToday() {
        val today = DateUtils.formatDateString()
        _todayDateString.value = today
        _selectedDateString.value = today
    }

    fun navigateTo(screen: RunTrackScreen) {
        _currentScreen.value = screen
    }

    fun setShowCalendarModal(show: Boolean) {
        _showCalendarModal.value = show
    }

    fun openRunDetail(run: RunEntity) {
        _selectedRunForDetail.value = run
    }

    fun dismissRunDetail() {
        _selectedRunForDetail.value = null
    }

    fun startWorkout(context: Context, simulateGps: Boolean = false) {
        RunTelemetryManager.startNewSession(simulateGps = simulateGps)
        RunTrackingForegroundService.startService(context, simulateGps = simulateGps)
        _currentScreen.value = RunTrackScreen.ACTIVE_RUN
    }

    fun togglePauseWorkout() {
        RunTelemetryManager.togglePause()
    }

    fun setSimulatedGps(enabled: Boolean) {
        RunTelemetryManager.setSimulatedGpsEnabled(enabled)
    }

    fun finishAndSaveWorkout(context: Context) {
        RunTrackingForegroundService.stopService(context)
        val finalizedRun = RunTelemetryManager.finishSession(currentUserId) ?: run {
            _currentScreen.value = RunTrackScreen.DASHBOARD
            return
        }

        // Select the run's attributed date and open Summary Modal immediately
        _selectedDateString.value = finalizedRun.dateString
        _selectedRunForDetail.value = finalizedRun
        _currentScreen.value = RunTrackScreen.DASHBOARD

        viewModelScope.launch {
            _syncState.value = _syncState.value.copy(
                isSyncing = true,
                statusMessage = "Uploading run to Google Account..."
            )
            val result = repository.createOrSyncRun(finalizedRun)
            if (result.isSuccess) {
                val syncedRun = finalizedRun.copy(
                    syncStatus = RunEntity.SYNC_STATUS_SYNCED,
                    googleDriveFileId = "firestore_${finalizedRun.runId}"
                )
                if (_selectedRunForDetail.value?.runId == finalizedRun.runId) {
                    _selectedRunForDetail.value = syncedRun
                }
                _syncState.value = SyncFeedbackState(
                    isSyncing = false,
                    lastSyncedTimestampMs = System.currentTimeMillis(),
                    statusMessage = "Run synced to Google Cloud",
                    errorMessage = null
                )
            } else {
                _syncState.value = SyncFeedbackState(
                    isSyncing = false,
                    lastSyncedTimestampMs = _syncState.value.lastSyncedTimestampMs,
                    statusMessage = "Saved locally (Pending cloud sync)",
                    errorMessage = result.exceptionOrNull()?.localizedMessage
                )
            }
        }
    }

    fun triggerManualCloudSync() {
        initializeUserAndCloudSync()
    }

    fun deleteRunRecord(runId: String) {
        viewModelScope.launch {
            if (_selectedRunForDetail.value?.runId == runId) {
                _selectedRunForDetail.value = null
            }
            repository.deleteRun(runId)
        }
    }

    private companion object {
        const val TAG = "RunTrackVM"
    }
}
