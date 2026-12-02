package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ActiveRunTelemetryState
import com.example.data.model.DailyRunSummary
import com.example.data.model.DateUtils
import com.example.data.model.RunEntity
import com.example.ui.components.DarkVectorRouteMapCanvas
import com.example.ui.components.GradientPillToggle
import com.example.ui.components.HorizontalDateStrip
import com.example.ui.components.PurpleGradientMetricTile
import com.example.ui.theme.DeepMidnightPlum
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElectricVioletBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedLavenderGrey
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonLilac
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalDarkPurple
import com.example.ui.theme.RunTrackGradients
import com.example.ui.theme.TelemetryTypography
import com.example.viewmodel.SyncFeedbackState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun HomeDashboardScreen(
    selectedDateString: String,
    todayDateString: String,
    dailySummary: DailyRunSummary,
    datesWithRuns: Set<String>,
    activeTelemetry: ActiveRunTelemetryState,
    syncState: SyncFeedbackState,
    onSelectDate: (String) -> Unit,
    onJumpToToday: () -> Unit,
    onOpenCalendarModal: () -> Unit,
    onStartWorkout: (simulateGps: Boolean) -> Unit,
    onResumeActiveRunScreen: () -> Unit,
    onSelectRunDetail: (RunEntity) -> Unit
) {
    val context = LocalContext.current
    var startWithDemoGps by remember { mutableStateOf(true) }

    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Proceed with workout start (hardware GPS if granted + optional demo simulator)
        onStartWorkout(startWithDemoGps)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Top Header & Cloud Sync Pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "RUNTRACK",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            letterSpacing = 1.5.sp
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (syncState.isSyncing) Icons.Default.CloudSync else Icons.Default.CloudDone,
                                contentDescription = "Cloud Sync Status",
                                tint = if (syncState.errorMessage != null) NeonAmber else NeonEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = syncState.statusMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedLavenderGrey,
                                fontSize = 12.sp
                            )
                        }
                    }

                    if (selectedDateString != todayDateString) {
                        Surface(
                            onClick = onJumpToToday,
                            shape = RoundedCornerShape(12.dp),
                            color = RoyalDarkPurple,
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonLilac),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("jump_to_today_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Today,
                                    contentDescription = "Jump to Today",
                                    tint = NeonLilac,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "TODAY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite
                                )
                            }
                        }
                    }
                }
            }

            // 2. Horizontal Multi-Date Strip
            item {
                HorizontalDateStrip(
                    selectedDateString = selectedDateString,
                    todayDateString = todayDateString,
                    datesWithRuns = datesWithRuns,
                    onSelectDate = onSelectDate,
                    onOpenFullCalendar = onOpenCalendarModal
                )
            }

            // 3. Active Run Banner (if a run is currently recording in background) OR Start Run CTA Card
            item {
                if (activeTelemetry.isTracking) {
                    ActiveWorkoutBanner(
                        telemetry = activeTelemetry,
                        onOpenActiveScreen = onResumeActiveRunScreen
                    )
                } else {
                    StartRunCtaCard(
                        startWithDemoGps = startWithDemoGps,
                        onToggleDemoGps = { startWithDemoGps = it },
                        onStartRunClicked = {
                            permissionLauncher.launch(permissionsToRequest)
                        }
                    )
                }
            }

            // 4. Daily Aggregate Telemetry Grid for Selected Date (PRD 3.2 & 4.2)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DAILY AGGREGATE METRICS",
                            style = TelemetryTypography.MetricLabelSmallCaps,
                            color = NeonLilac
                        )
                        Text(
                            text = "${dailySummary.runCount} ${if (dailySummary.runCount == 1) "SESSION" else "SESSIONS"}",
                            style = TelemetryTypography.MetricLabelSmallCaps,
                            color = MutedLavenderGrey
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PurpleGradientMetricTile(
                            label = "DAY DISTANCE",
                            value = String.format(Locale.US, "%.2f", dailySummary.totalDistanceKm),
                            unit = "km",
                            isHero = true,
                            highlightAccent = NeonLilac,
                            modifier = Modifier.weight(1f)
                        )
                        PurpleGradientMetricTile(
                            label = "DAY DURATION",
                            value = DateUtils.formatDurationHms(dailySummary.totalDurationSeconds),
                            unit = "",
                            isHero = true,
                            highlightAccent = ElectricViolet,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PurpleGradientMetricTile(
                            label = "AVG SPEED",
                            value = String.format(Locale.US, "%.1f", dailySummary.avgSpeedKmh),
                            unit = "km/h",
                            highlightAccent = NeonEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        PurpleGradientMetricTile(
                            label = "PEAK TOP SPEED",
                            value = String.format(Locale.US, "%.1f", dailySummary.topSpeedKmh),
                            unit = "km/h",
                            highlightAccent = NeonAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Section Header for Date's Discrete Runs
            item {
                Text(
                    text = "RECORDED RUNS ON $selectedDateString",
                    style = TelemetryTypography.MetricLabelSmallCaps,
                    color = MutedLavenderGrey,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (dailySummary.runs.isEmpty()) {
                item {
                    EmptyDayRunsCard(dateString = selectedDateString)
                }
            } else {
                items(dailySummary.runs, key = { it.runId }) { run ->
                    SavedRunCard(
                        run = run,
                        onClick = { onSelectRunDetail(run) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StartRunCtaCard(
    startWithDemoGps: Boolean,
    onToggleDemoGps: (Boolean) -> Unit,
    onStartRunClicked: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brush = RunTrackGradients.MetricTileGradient)
            .border(1.5.dp, ElectricViolet.copy(alpha = 0.6f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "READY TO TRACK OUTDOOR RUN",
                    style = TelemetryTypography.MetricLabelSmallCaps,
                    color = NeonLilac
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "High-Accuracy GPS + Foreground Telemetry",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
            }
        }

        GradientPillToggle(
            checked = startWithDemoGps,
            onCheckedChange = onToggleDemoGps,
            label = "Enable Live Outdoor GPS Route Stream",
            subtitle = "Streams realistic GPS coordinates on stationary emulators alongside hardware GPS",
            testTagName = "dashboard_demo_gps_toggle"
        )

        Button(
            onClick = onStartRunClicked,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricViolet,
                contentColor = PureWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("start_run_cta_button")
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Start Run",
                tint = PureWhite
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "START RUN",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable
private fun ActiveWorkoutBanner(
    telemetry: ActiveRunTelemetryState,
    onOpenActiveScreen: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brush = RunTrackGradients.ActiveToggleGradient)
            .border(1.5.dp, PureWhite.copy(alpha = 0.5f), shape)
            .clickable(onClick = onOpenActiveScreen)
            .padding(16.dp)
            .testTag("resume_active_run_banner"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (telemetry.isPaused) "RUN PAUSED • TAP TO OPEN" else "LIVE RUN IN PROGRESS • TAP TO VIEW",
                style = TelemetryTypography.MetricLabelSmallCaps,
                color = PureWhite
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = String.format(
                    Locale.US,
                    "%.2f km • %s • %.1f km/h",
                    telemetry.distanceKm,
                    DateUtils.formatDurationHms(telemetry.durationSeconds),
                    telemetry.currentSpeedKmh
                ),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = PureWhite
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
            contentDescription = "Open Active Run",
            tint = PureWhite,
            modifier = Modifier.size(28.dp)
        )
    }
}

@Composable
fun SavedRunCard(
    run: RunEntity,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DeepObsidian)
            .border(1.dp, ElectricVioletBorder, shape)
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("saved_run_card_${run.runId}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(brush = RunTrackGradients.MetricTileGradient)
                    .border(1.dp, ElectricVioletBorder, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Route,
                    contentDescription = "Route trace",
                    tint = NeonLilac,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.2f km", run.distanceKm),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = PureWhite
                    )
                    SyncStatusBadge(syncStatus = run.syncStatus)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${DateUtils.formatTimeOfDay(run.startTimeEpochMs)} • ${DateUtils.formatDurationHms(run.durationSeconds)} • Avg ${String.format(Locale.US, "%.1f", run.avgSpeedKmh)} km/h",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedLavenderGrey
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "TOP",
                style = TelemetryTypography.MetricLabelSmallCaps,
                fontSize = 9.sp
            )
            Text(
                text = String.format(Locale.US, "%.1f", run.topSpeedKmh),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = NeonLilac
            )
            Text(
                text = "km/h",
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 10.sp,
                color = MutedLavenderGrey
            )
        }
    }
}

@Composable
fun SyncStatusBadge(syncStatus: String) {
    val isSynced = syncStatus == RunEntity.SYNC_STATUS_SYNCED
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSynced) NeonEmerald.copy(alpha = 0.15f) else NeonAmber.copy(alpha = 0.15f))
            .border(
                width = 0.8.dp,
                color = if (isSynced) NeonEmerald.copy(alpha = 0.6f) else NeonAmber.copy(alpha = 0.6f),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (isSynced) Icons.Default.CheckCircle else Icons.Default.CloudSync,
            contentDescription = syncStatus,
            tint = if (isSynced) NeonEmerald else NeonAmber,
            modifier = Modifier.size(10.dp)
        )
        Text(
            text = syncStatus,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = if (isSynced) NeonEmerald else NeonAmber
        )
    }
}

@Composable
private fun EmptyDayRunsCard(dateString: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DeepObsidian)
            .border(1.dp, ElectricVioletBorder, RoundedCornerShape(16.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
            contentDescription = "No runs logged",
            tint = NeonLilac.copy(alpha = 0.7f),
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = "No Runs Recorded on $dateString",
            style = MaterialTheme.typography.titleMedium,
            color = PureWhite
        )
        Text(
            text = "Tap START RUN above to record live GPS telemetry, or select another date with a neon indicator dot.",
            style = MaterialTheme.typography.bodyMedium,
            color = MutedLavenderGrey,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/**
 * PRD Section 5.4 Run Summary Modal / Detail View:
 * Complete session post-mortem with full route visual, stats breakdown, and Google account auto-sync indicator.
 */
@Composable
fun RunSummaryDialog(
    run: RunEntity,
    onDismiss: () -> Unit,
    onDeleteRun: (String) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, NeonLilac.copy(alpha = 0.6f), RoundedCornerShape(24.dp)),
            color = PitchBlack
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "RUN TELEMETRY SUMMARY",
                            style = TelemetryTypography.MetricLabelSmallCaps,
                            color = NeonLilac
                        )
                        Text(
                            text = "${DateUtils.formatDisplayDate(run.dateString)} • ${DateUtils.formatTimeOfDay(run.startTimeEpochMs)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_summary_modal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Summary",
                            tint = PureWhite
                        )
                    }
                }

                // Route Polyline Trace Map
                DarkVectorRouteMapCanvas(
                    routePoints = run.routePoints,
                    isLiveTracking = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                )

                // Google Cloud Sync Confirmation Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepMidnightPlum)
                        .border(1.dp, ElectricVioletBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = "Cloud Sync",
                            tint = NeonLilac,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Google Account Cloud Sync",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite
                        )
                    }
                    SyncStatusBadge(syncStatus = run.syncStatus)
                }

                // Telemetry Breakdown Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PurpleGradientMetricTile(
                        label = "DISTANCE",
                        value = String.format(Locale.US, "%.2f", run.distanceKm),
                        unit = "km",
                        modifier = Modifier.weight(1f)
                    )
                    PurpleGradientMetricTile(
                        label = "DURATION",
                        value = DateUtils.formatDurationHms(run.durationSeconds),
                        unit = "",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PurpleGradientMetricTile(
                        label = "AVG SPEED",
                        value = String.format(Locale.US, "%.2f", run.avgSpeedKmh),
                        unit = "km/h",
                        highlightAccent = NeonEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    PurpleGradientMetricTile(
                        label = "TOP SPEED",
                        value = String.format(Locale.US, "%.2f", run.topSpeedKmh),
                        unit = "km/h",
                        highlightAccent = NeonAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onDeleteRun(run.runId) },
                        modifier = Modifier.testTag("delete_run_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Run",
                            tint = NeonCoral
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Log", color = NeonCoral)
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                    ) {
                        Text("Done", color = PureWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * PRD 3.2 Full Calendar Modal View to pick any custom past date (YYYY-MM-DD).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomCalendarPickerModal(
    selectedDateString: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val initialMillis = remember(selectedDateString) {
        try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            sdf.parse(selectedDateString)?.time ?: System.currentTimeMillis()
        } catch (e: Exception) {
            System.currentTimeMillis()
        }
    }

    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }
                        onDateSelected(sdf.format(Date(millis)))
                    }
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier.testTag("confirm_calendar_date_button")
            ) {
                Text("Select Date", color = PureWhite)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MutedLavenderGrey)
            }
        },
        colors = DatePickerDefaults.colors(containerColor = DeepObsidian)
    ) {
        DatePicker(
            state = datePickerState,
            colors = DatePickerDefaults.colors(
                containerColor = DeepObsidian,
                titleContentColor = NeonLilac,
                headlineContentColor = PureWhite,
                weekdayContentColor = MutedLavenderGrey,
                subheadContentColor = PureWhite,
                dayContentColor = PureWhite,
                selectedDayContainerColor = ElectricViolet,
                selectedDayContentColor = PureWhite,
                todayDateBorderColor = NeonLilac,
                todayContentColor = NeonLilac
            )
        )
    }
}

/**
 * PRD Section 5.5 Multi-Date History Screen:
 * Browse all recorded dates, lifetime totals, and filter by any date.
 */
@Composable
fun MultiDateHistoryScreen(
    allRuns: List<RunEntity>,
    datesWithRuns: Set<String>,
    selectedDateString: String,
    onSelectDateAndViewDashboard: (String) -> Unit,
    onOpenCalendarModal: () -> Unit,
    onSelectRunDetail: (RunEntity) -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    val totalLifetimeKm = remember(allRuns) { allRuns.sumOf { it.distanceMeters } / 1000.0 }
    val totalLifetimeSec = remember(allRuns) { allRuns.sumOf { it.durationSeconds } }
    val peakLifetimeSpeed = remember(allRuns) { allRuns.maxOfOrNull { it.topSpeedKmh } ?: 0.0 }
    val groupedByDate = remember(allRuns) { allRuns.groupBy { it.dateString } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "MULTI-DATE LOG ARCHIVE",
                            style = TelemetryTypography.MetricLabelSmallCaps,
                            color = NeonLilac
                        )
                        Text(
                            text = "${datesWithRuns.size} Active Days • ${allRuns.size} Total Runs",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite
                        )
                    }

                    Button(
                        onClick = onOpenCalendarModal,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepMidnightPlum),
                        modifier = Modifier.border(1.dp, ElectricVioletBorder, RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Pick Date",
                            tint = NeonLilac,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Date", color = PureWhite)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PurpleGradientMetricTile(
                        label = "LIFETIME DIST",
                        value = String.format(Locale.US, "%.2f", totalLifetimeKm),
                        unit = "km",
                        modifier = Modifier.weight(1f)
                    )
                    PurpleGradientMetricTile(
                        label = "LIFETIME TIME",
                        value = DateUtils.formatDurationHms(totalLifetimeSec),
                        unit = "",
                        modifier = Modifier.weight(1f)
                    )
                    PurpleGradientMetricTile(
                        label = "PEAK SPEED",
                        value = String.format(Locale.US, "%.1f", peakLifetimeSpeed),
                        unit = "km/h",
                        highlightAccent = NeonAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (groupedByDate.isEmpty()) {
                item {
                    EmptyDayRunsCard(dateString = selectedDateString)
                }
            } else {
                groupedByDate.forEach { (dateStr, runsOnDate) ->
                    item(key = "header_$dateStr") {
                        val dayKm = runsOnDate.sumOf { it.distanceMeters } / 1000.0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(DeepMidnightPlum)
                                .clickable { onSelectDateAndViewDashboard(dateStr) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$dateStr • ${DateUtils.formatDisplayDate(dateStr)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = NeonLilac
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f km (%d)", dayKm, runsOnDate.size),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = PureWhite
                            )
                        }
                    }

                    items(runsOnDate, key = { it.runId }) { run ->
                        SavedRunCard(
                            run = run,
                            onClick = { onSelectRunDetail(run) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * PRD Section 5 Profile & Cloud Sync Screen:
 * Google Account status, manual cloud sync trigger, and Sign Out button.
 */
@Composable
fun ProfileAndCloudSyncScreen(
    userId: String,
    displayName: String,
    email: String,
    totalRunsCount: Int,
    syncedRunsCount: Int,
    syncState: SyncFeedbackState,
    onManualSync: () -> Unit,
    onSignOut: () -> Unit,
    onNavigateBack: () -> Unit
) {
    BackHandler(onBack = onNavigateBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PitchBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "GOOGLE ACCOUNT & CLOUD SYNC",
                style = TelemetryTypography.MetricLabelSmallCaps,
                color = NeonLilac
            )

            // User Identity Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(brush = RunTrackGradients.MetricTileGradient)
                    .border(1.dp, ElectricVioletBorder, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(ElectricViolet),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayName.firstOrNull()?.uppercase() ?: "R",
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite
                        )
                    }
                    Column {
                        Text(
                            text = displayName.ifBlank { "Google Runner" },
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Text(
                            text = email.ifBlank { "Authenticated via Google SSO" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLavenderGrey
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Google UID: $userId",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = MutedLavenderGrey
                )
            }

            // Storage Pipeline Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PurpleGradientMetricTile(
                    label = "LOCAL ROOM DB",
                    value = totalRunsCount.toString(),
                    unit = "runs",
                    modifier = Modifier.weight(1f)
                )
                PurpleGradientMetricTile(
                    label = "CLOUD FIRESTORE",
                    value = syncedRunsCount.toString(),
                    unit = "synced",
                    highlightAccent = NeonEmerald,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DeepObsidian)
                    .border(1.dp, ElectricVioletBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Synchronization Pipeline Status",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
                Text(
                    text = syncState.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonEmerald
                )
                Button(
                    onClick = onManualSync,
                    enabled = !syncState.isSyncing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("manual_cloud_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = "Sync Now",
                        tint = PureWhite
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (syncState.isSyncing) "Syncing..." else "Sync Runs with Google Cloud Now",
                        color = PureWhite,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DeepMidnightPlum,
                    contentColor = NeonCoral
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .border(1.dp, NeonCoral.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Sign Out",
                    tint = NeonCoral
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Sign Out of Google Account",
                    fontWeight = FontWeight.Bold,
                    color = NeonCoral
                )
            }
        }
    }
}
