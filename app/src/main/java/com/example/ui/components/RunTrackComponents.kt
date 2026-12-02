package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DateStripItem
import com.example.data.model.DateUtils
import com.example.data.model.RoutePoint
import com.example.ui.theme.CharcoalTrack
import com.example.ui.theme.DeepMidnightPlum
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElectricVioletBorder
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MutedLavenderGrey
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.NeonLilac
import com.example.ui.theme.PitchBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalDarkPurple
import com.example.ui.theme.RunTrackGradients
import com.example.ui.theme.SubtleSlateGrey
import com.example.ui.theme.TelemetryTypography
import java.util.Locale

/**
 * PRD 4.2 Metric Tiles:
 * Rounded containers (16dp corner radius) styled with purple gradient fills (#180D26 -> #2D124D),
 * 1px outline with 30% alpha purple, top label in small caps, big bold tabular metric readout,
 * and small inline unit string.
 */
@Composable
fun PurpleGradientMetricTile(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    highlightAccent: Color = NeonLilac,
    isHero: Boolean = false
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(brush = RunTrackGradients.MetricTileGradient)
            .border(width = 1.dp, color = ElectricVioletBorder, shape = shape)
            .padding(horizontal = 16.dp, vertical = if (isHero) 18.dp else 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(Locale.US),
                style = TelemetryTypography.MetricLabelSmallCaps
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(highlightAccent)
            )
        }
        Spacer(modifier = Modifier.height(if (isHero) 10.dp else 6.dp))
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = value,
                style = if (isHero) TelemetryTypography.HeroMetricValue else TelemetryTypography.TileMetricValue
            )
            if (unit.isNotBlank()) {
                Text(
                    text = unit,
                    style = TelemetryTypography.MetricUnitInline,
                    modifier = Modifier.padding(bottom = if (isHero) 6.dp else 3.dp)
                )
            }
        }
    }
}

/**
 * PRD 4.2 Gradient Toggles & Switch Controls:
 * Custom pill-shaped toggles.
 * Inactive state: Deep charcoal track (#1F1F24) with muted grey thumb.
 * Active state: Gradient track (#6D28D9 -> #A855F7) with glowing white/lilac thumb.
 */
@Composable
fun GradientPillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTagName: String = "gradient_pill_toggle"
) {
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "thumbOffset"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) PureWhite else MutedLavenderGrey,
        label = "thumbColor"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DeepObsidian)
            .border(1.dp, ElectricVioletBorder, RoundedCornerShape(14.dp))
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
                fontSize = 14.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedLavenderGrey,
                    fontSize = 11.sp
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .width(54.dp)
                .height(30.dp)
                .clip(CircleShape)
                .then(
                    if (checked) {
                        Modifier.background(brush = RunTrackGradients.ActiveToggleGradient)
                    } else {
                        Modifier.background(color = CharcoalTrack)
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (checked) NeonLilac.copy(alpha = 0.65f) else SubtleSlateGrey.copy(alpha = 0.4f),
                    shape = CircleShape
                )
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(thumbColor)
            )
        }
    }
}

/**
 * PRD 3.2 Interactive Date Picker Strip:
 * Horizontal scrolling date strip on the main dashboard showing days, dates,
 * and neon purple run indicator dots for days with logs.
 */
@Composable
fun HorizontalDateStrip(
    selectedDateString: String,
    todayDateString: String,
    datesWithRuns: Set<String>,
    onSelectDate: (String) -> Unit,
    onOpenFullCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val items = remember(todayDateString, selectedDateString) {
        DateUtils.buildRecentDatesStrip(centerDateString = todayDateString, daysBefore = 12, daysAfter = 2)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(selectedDateString, items) {
        val index = items.indexOfFirst { it.dateString == selectedDateString }
        if (index >= 0) {
            listState.animateScrollToItem((index - 2).coerceAtLeast(0))
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = DateUtils.formatDisplayDate(selectedDateString),
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
                Text(
                    text = if (selectedDateString == todayDateString) {
                        "TODAY'S TELEMETRY LOG"
                    } else {
                        "HISTORICAL DATE LOG ($selectedDateString)"
                    },
                    style = TelemetryTypography.MetricLabelSmallCaps,
                    color = if (selectedDateString == todayDateString) NeonLilac else MutedLavenderGrey
                )
            }

            Surface(
                onClick = onOpenFullCalendar,
                shape = RoundedCornerShape(12.dp),
                color = DeepMidnightPlum,
                border = androidx.compose.foundation.BorderStroke(1.dp, ElectricVioletBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_calendar_modal_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Pick custom date",
                        tint = NeonLilac,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "CALENDAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite
                    )
                }
            }
        }

        LazyRow(
            state = listState,
            contentPadding = PaddingValues(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("horizontal_date_strip")
        ) {
            items(items, key = { it.dateString }) { item ->
                val isSelected = item.dateString == selectedDateString
                val isToday = item.dateString == todayDateString
                val hasRuns = datesWithRuns.contains(item.dateString)

                DateStripPill(
                    item = item,
                    isSelected = isSelected,
                    isToday = isToday,
                    hasRuns = hasRuns,
                    onClick = { onSelectDate(item.dateString) }
                )
            }
        }
    }
}

@Composable
private fun DateStripPill(
    item: DateStripItem,
    isSelected: Boolean,
    isToday: Boolean,
    hasRuns: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .width(58.dp)
            .clip(shape)
            .then(
                if (isSelected) {
                    Modifier.background(brush = RunTrackGradients.ActiveToggleGradient)
                } else {
                    Modifier.background(color = DeepObsidian)
                }
            )
            .border(
                width = if (isSelected || isToday) 1.5.dp else 1.dp,
                color = when {
                    isSelected -> NeonLilac
                    isToday -> ElectricViolet.copy(alpha = 0.7f)
                    else -> ElectricVioletBorder.copy(alpha = 0.2f)
                },
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .testTag("date_pill_${item.dateString}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.dayOfWeekShort,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) PureWhite else MutedLavenderGrey,
                fontSize = 10.sp
            )
            Text(
                text = item.dayNumber,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = PureWhite
            )
            // Neon indicator dot for days with saved run logs (PRD 3.2)
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            hasRuns && isSelected -> PureWhite
                            hasRuns -> NeonLilac
                            else -> Color.Transparent
                        }
                    )
            )
        }
    }
}

/**
 * PRD 4.2 Map Display Styling:
 * - Custom dark vector styling (pitch black water/void, dark obsidian road grid).
 * - Route polyline drawn in high-contrast glowing neon purple (#C084FC, stroke width 12px).
 * - Current position marker: Pulsing concentric purple ring.
 */
@Composable
fun DarkVectorRouteMapCanvas(
    routePoints: List<RoutePoint>,
    isLiveTracking: Boolean,
    modifier: Modifier = Modifier,
    lastAccuracyMeters: Float = 0f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mapPulse")
    val pulseRadiusMultiplier by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseRadius"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAlpha"
    )

    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(PitchBlack)
            .border(1.dp, ElectricVioletBorder, shape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // 1. Dark vector background & subtle obsidian urban sector blocks
            drawRect(color = PitchBlack)

            val gridStep = 44.dp.toPx()
            val gridColor = Color(0xFF17171F)
            val majorRoadColor = Color(0xFF201C2B)

            var x = 0f
            var colIndex = 0
            while (x <= w) {
                drawLine(
                    color = if (colIndex % 3 == 0) majorRoadColor else gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, h),
                    strokeWidth = if (colIndex % 3 == 0) 2.5f else 1f
                )
                x += gridStep
                colIndex++
            }

            var y = 0f
            var rowIndex = 0
            while (y <= h) {
                drawLine(
                    color = if (rowIndex % 3 == 0) majorRoadColor else gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = if (rowIndex % 3 == 0) 2.5f else 1f
                )
                y += gridStep
                rowIndex++
            }

            // Atmospheric diagonal arterial avenue lines
            drawLine(
                color = DeepMidnightPlum.copy(alpha = 0.65f),
                start = Offset(0f, h * 0.78f),
                end = Offset(w, h * 0.18f),
                strokeWidth = 6f
            )
            drawLine(
                color = DeepMidnightPlum.copy(alpha = 0.45f),
                start = Offset(w * 0.15f, 0f),
                end = Offset(w * 0.85f, h),
                strokeWidth = 4f
            )

            val pad = 36.dp.toPx()
            val usableW = (w - pad * 2).coerceAtLeast(10f)
            val usableH = (h - pad * 2).coerceAtLeast(10f)

            if (routePoints.isEmpty()) {
                // Waiting for first GPS fix: draw pulsing radar ring in center
                val center = Offset(w / 2f, h / 2f)
                drawCircle(
                    color = ElectricViolet.copy(alpha = pulseAlpha * 0.55f),
                    radius = 42.dp.toPx() * pulseRadiusMultiplier,
                    center = center
                )
                drawCircle(
                    color = NeonLilac.copy(alpha = 0.35f),
                    radius = 16.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = NeonLilac,
                    radius = 6.dp.toPx(),
                    center = center
                )
            } else {
                val minLat = routePoints.minOf { it.latitude }
                val maxLat = routePoints.maxOf { it.latitude }
                val minLng = routePoints.minOf { it.longitude }
                val maxLng = routePoints.maxOf { it.longitude }

                val latSpan = (maxLat - minLat).coerceAtLeast(0.0005)
                val lngSpan = (maxLng - minLng).coerceAtLeast(0.0005)

                fun mapPoint(pt: RoutePoint): Offset {
                    val normX = ((pt.longitude - minLng) / lngSpan).toFloat()
                    val normY = ((pt.latitude - minLat) / latSpan).toFloat()
                    val px = pad + normX * usableW
                    val py = h - pad - normY * usableH
                    return Offset(px, py)
                }

                val mappedOffsets = routePoints.map { mapPoint(it) }

                if (mappedOffsets.size >= 2) {
                    val routePath = Path().apply {
                        moveTo(mappedOffsets.first().x, mappedOffsets.first().y)
                        for (i in 1 until mappedOffsets.size) {
                            lineTo(mappedOffsets[i].x, mappedOffsets[i].y)
                        }
                    }

                    // Outer neon purple glow halo
                    drawPath(
                        path = routePath,
                        color = ElectricViolet.copy(alpha = 0.35f),
                        style = Stroke(
                            width = 28f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // PRD 4.2: Route polyline drawn in high-contrast glowing neon purple (#C084FC, stroke width 12px)
                    drawPath(
                        path = routePath,
                        color = NeonLilac,
                        style = Stroke(
                            width = 12f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // Start marker (Emerald ring)
                val startOffset = mappedOffsets.first()
                drawCircle(
                    color = PitchBlack,
                    radius = 8.dp.toPx(),
                    center = startOffset
                )
                drawCircle(
                    color = NeonEmerald,
                    radius = 6.dp.toPx(),
                    center = startOffset
                )

                // Current / End position marker: Pulsing concentric purple ring (PRD 4.2)
                val currentOffset = mappedOffsets.last()
                if (isLiveTracking) {
                    drawCircle(
                        color = ElectricViolet.copy(alpha = pulseAlpha),
                        radius = 34.dp.toPx() * pulseRadiusMultiplier,
                        center = currentOffset
                    )
                    drawCircle(
                        color = NeonLilac.copy(alpha = pulseAlpha * 0.9f),
                        radius = 22.dp.toPx() * pulseRadiusMultiplier,
                        center = currentOffset,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                drawCircle(
                    color = RoyalDarkPurple,
                    radius = 10.dp.toPx(),
                    center = currentOffset
                )
                drawCircle(
                    color = NeonLilac,
                    radius = 7.dp.toPx(),
                    center = currentOffset
                )
                drawCircle(
                    color = PureWhite,
                    radius = 3.5.dp.toPx(),
                    center = currentOffset
                )
            }
        }

        // Top-left live GPS telemetry overlay chip
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(DeepMidnightPlum.copy(alpha = 0.88f))
                .border(1.dp, ElectricVioletBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "GPS Filter Status",
                tint = NeonLilac,
                modifier = Modifier.size(14.dp)
            )
            val pointsLabel = "${routePoints.size} pts"
            val accText = if (lastAccuracyMeters > 0f) {
                String.format(Locale.US, "±%.1fm (≤15m Filter)", lastAccuracyMeters)
            } else {
                "≤15m Noise Filter Active"
            }
            Text(
                text = "$pointsLabel • $accText",
                style = MaterialTheme.typography.labelSmall,
                color = PureWhite,
                fontSize = 10.sp
            )
        }

        // Bottom-right coordinate readout if points exist
        if (routePoints.isNotEmpty()) {
            val latest = routePoints.last()
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(PitchBlack.copy(alpha = 0.82f))
                    .border(1.dp, ElectricVioletBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = String.format(
                        Locale.US,
                        "%.4f° N, %.4f° E",
                        latest.latitude,
                        latest.longitude
                    ),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    color = MutedLavenderGrey
                )
            }
        }
    }
}
