package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ActiveRunTelemetryState
import com.example.data.model.DateUtils
import com.example.ui.components.DarkVectorRouteMapCanvas
import com.example.ui.components.GradientPillToggle
import com.example.ui.components.PurpleGradientMetricTile
import com.example.ui.theme.DeepMidnightPlum
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElectricVioletBorder
import com.example.ui.theme.MutedLavenderGrey
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonLilac
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RunTrackGradients
import com.example.ui.theme.TelemetryTypography
import java.util.Locale

/**
 * PRD Section 5.3 Active Run Screen:
 * - Split dark map showing real-time glowing neon purple polyline (#C084FC) & pulsing marker.
 * - Glowing telemetry tiles (Distance, Duration Timer, Current Speed, Avg Speed, Top Speed).
 * - Pause/Resume & Finish gradient controls.
 */
@Composable
fun ActiveRunScreen(
    telemetry: ActiveRunTelemetryState,
    onTogglePause: () -> Unit,
    onToggleSimulateGps: (Boolean) -> Unit,
    onFinishRun: () -> Unit,
    onNavigateBackToDashboard: () -> Unit
) {
    val context = LocalContext.current

    BackHandler {
        onNavigateBackToDashboard()
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Status Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DeepObsidian)
                    .border(1.dp, ElectricVioletBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (telemetry.isPaused) NeonAmber else NeonEmerald)
                    )
                    Column {
                        Text(
                            text = if (telemetry.isPaused) "WORKOUT PAUSED" else "FOREGROUND GPS ACTIVE",
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite
                        )
                        Text(
                            text = "Date Attribution: ${telemetry.startDateString.ifBlank { DateUtils.formatDateString() }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLavenderGrey
                        )
                    }
                }

                Text(
                    text = DateUtils.formatDurationHms(telemetry.durationSeconds),
                    style = TelemetryTypography.CompactMetricValue,
                    color = NeonLilac
                )
            }

            // Live Dark Vector Route Map Canvas
            DarkVectorRouteMapCanvas(
                routePoints = telemetry.routePoints,
                isLiveTracking = !telemetry.isPaused,
                lastAccuracyMeters = telemetry.lastAccuracyMeters,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
                    .testTag("active_run_map_canvas")
            )

            // Stationary Emulator Helper Toggle (PRD 4.2 Gradient Pill Toggle)
            GradientPillToggle(
                checked = telemetry.isSimulatedGps,
                onCheckedChange = onToggleSimulateGps,
                label = "Demo Outdoor GPS Stream",
                subtitle = "Simulates 1s high-accuracy outdoor route movement when testing on a stationary emulator",
                testTagName = "simulate_gps_toggle"
            )

            // Hero Distance & Duration Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PurpleGradientMetricTile(
                    label = "DISTANCE",
                    value = String.format(Locale.US, "%.2f", telemetry.distanceKm),
                    unit = "km",
                    isHero = true,
                    highlightAccent = NeonLilac,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_distance")
                )
                PurpleGradientMetricTile(
                    label = "DURATION",
                    value = DateUtils.formatDurationHms(telemetry.durationSeconds),
                    unit = "",
                    isHero = true,
                    highlightAccent = ElectricViolet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_duration")
                )
            }

            // Speed Telemetry Row (Current Speed, Avg Speed, Top Speed)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PurpleGradientMetricTile(
                    label = "CURRENT SPEED",
                    value = String.format(Locale.US, "%.1f", telemetry.currentSpeedKmh),
                    unit = "km/h",
                    highlightAccent = NeonEmerald,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_current_speed")
                )
                PurpleGradientMetricTile(
                    label = "AVG SPEED",
                    value = String.format(Locale.US, "%.1f", telemetry.avgSpeedKmh),
                    unit = "km/h",
                    highlightAccent = NeonLilac,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_avg_speed")
                )
                PurpleGradientMetricTile(
                    label = "TOP SPEED",
                    value = String.format(Locale.US, "%.1f", telemetry.topSpeedKmh),
                    unit = "km/h",
                    highlightAccent = NeonAmber,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_top_speed")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Pause / Resume & Finish Run Action Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onTogglePause,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeepMidnightPlum,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .border(1.5.dp, NeonLilac, RoundedCornerShape(16.dp))
                        .testTag("pause_resume_run_button")
                ) {
                    Icon(
                        imageVector = if (telemetry.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (telemetry.isPaused) "Resume Run" else "Pause Run",
                        tint = NeonLilac
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (telemetry.isPaused) "RESUME" else "PAUSE",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onFinishRun,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricViolet,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .testTag("finish_run_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Finish and Save Run",
                        tint = PureWhite
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "FINISH & SAVE",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
