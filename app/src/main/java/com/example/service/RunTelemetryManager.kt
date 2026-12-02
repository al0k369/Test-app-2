package com.example.service

import android.location.Location
import com.example.data.model.ActiveRunTelemetryState
import com.example.data.model.DateUtils
import com.example.data.model.RoutePoint
import com.example.data.model.RunEntity
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Singleton engine coordinating active GPS run telemetry, noise filtering (accuracy <= 15m),
 * geodesic distance accumulation, active workout duration timer, and optional GPS simulation
 * for testing in stationary emulators.
 */
object RunTelemetryManager {

    const val MAX_HORIZONTAL_ACCURACY_METERS = 15.0f

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var timerJob: Job? = null
    private var simulatorJob: Job? = null

    private val _telemetryState = MutableStateFlow(ActiveRunTelemetryState())
    val telemetryState: StateFlow<ActiveRunTelemetryState> = _telemetryState.asStateFlow()

    fun startNewSession(simulateGps: Boolean = false) {
        val current = _telemetryState.value
        if (current.isTracking) return

        val nowMs = System.currentTimeMillis()
        val startDate = DateUtils.formatDateString(nowMs)
        val runId = DateUtils.generateRunId(nowMs)

        _telemetryState.value = ActiveRunTelemetryState(
            isTracking = true,
            isPaused = false,
            isSimulatedGps = simulateGps,
            activeRunId = runId,
            startDateString = startDate,
            startTimeEpochMs = nowMs,
            durationSeconds = 0L,
            distanceMeters = 0.0,
            currentSpeedKmh = 0.0,
            avgSpeedKmh = 0.0,
            topSpeedKmh = 0.0,
            lastAccuracyMeters = 4.2f,
            routePoints = emptyList()
        )

        startActiveTimer()
        if (simulateGps) {
            startSimulatedGpsStream()
        }
    }

    fun setPaused(paused: Boolean) {
        _telemetryState.update { state ->
            if (!state.isTracking) state
            else state.copy(
                isPaused = paused,
                currentSpeedKmh = if (paused) 0.0 else state.currentSpeedKmh
            )
        }
    }

    fun togglePause() {
        val current = _telemetryState.value
        if (current.isTracking) {
            setPaused(!current.isPaused)
        }
    }

    fun setSimulatedGpsEnabled(enabled: Boolean) {
        _telemetryState.update { it.copy(isSimulatedGps = enabled) }
        if (enabled && _telemetryState.value.isTracking) {
            startSimulatedGpsStream()
        } else {
            simulatorJob?.cancel()
            simulatorJob = null
        }
    }

    /**
     * Processes a hardware or simulated location fix according to PRD Section 3.1:
     * - Discards coordinates with horizontal accuracy error > 15m (accuracy > 15).
     * - Accumulates geodesic distance via Location.distanceBetween().
     * - Computes current speed (km/h = m/s * 3.6), dynamic avgSpeedKmh, and topSpeedKmh.
     */
    fun onLocationUpdate(
        latitude: Double,
        longitude: Double,
        altitude: Double,
        speedMetersPerSec: Float,
        accuracyMeters: Float,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        val current = _telemetryState.value
        if (!current.isTracking || current.isPaused) return

        // PRD 3.1 Outlier & Noise Filtering: discard accuracy > 15m
        if (accuracyMeters > MAX_HORIZONTAL_ACCURACY_METERS) {
            return
        }

        val existingPoints = current.routePoints
        var deltaMeters = 0.0
        if (existingPoints.isNotEmpty()) {
            val prev = existingPoints.last()
            val results = FloatArray(1)
            Location.distanceBetween(
                prev.latitude,
                prev.longitude,
                latitude,
                longitude,
                results
            )
            val dist = results[0].toDouble()
            // Guard against zero-jitter or impossible teleportation (>60m in 1s)
            if (dist in 0.3..60.0) {
                deltaMeters = dist
            }
        }

        val derivedSpeedKmh = if (speedMetersPerSec > 0f) {
            (speedMetersPerSec * 3.6).coerceIn(0.0, 45.0)
        } else if (existingPoints.isNotEmpty() && deltaMeters > 0.0) {
            val prev = existingPoints.last()
            val dtSec = ((timestampMs - prev.timestampEpochMs) / 1000.0).coerceAtLeast(1.0)
            ((deltaMeters / dtSec) * 3.6).coerceIn(0.0, 45.0)
        } else {
            0.0
        }

        val newDistanceMeters = current.distanceMeters + deltaMeters
        val activeHours = (current.durationSeconds.coerceAtLeast(1L)) / 3600.0
        val newAvgSpeedKmh = ((newDistanceMeters / 1000.0) / activeHours).coerceIn(0.0, 45.0)
        val newTopSpeedKmh = maxOf(current.topSpeedKmh, derivedSpeedKmh)

        val newPoint = RoutePoint(
            latitude = latitude,
            longitude = longitude,
            altitude = altitude,
            speedKmh = derivedSpeedKmh,
            timestampEpochMs = timestampMs
        )

        _telemetryState.update { state ->
            state.copy(
                distanceMeters = newDistanceMeters,
                currentSpeedKmh = derivedSpeedKmh,
                avgSpeedKmh = newAvgSpeedKmh,
                topSpeedKmh = newTopSpeedKmh,
                lastAccuracyMeters = accuracyMeters,
                routePoints = state.routePoints + newPoint
            )
        }
    }

    /**
     * Finalizes the active session and returns the immutable RunEntity ready for Room + Cloud sync.
     */
    fun finishSession(userId: String): RunEntity? {
        val snap = _telemetryState.value
        if (!snap.isTracking) return null

        timerJob?.cancel()
        timerJob = null
        simulatorJob?.cancel()
        simulatorJob = null

        val endTimeMs = System.currentTimeMillis()
        val activeHours = (snap.durationSeconds.coerceAtLeast(1L)) / 3600.0
        val finalAvgSpeed = if (snap.distanceMeters > 0.0) {
            ((snap.distanceMeters / 1000.0) / activeHours).coerceIn(0.0, 150.0)
        } else {
            0.0
        }

        val record = RunEntity(
            runId = snap.activeRunId.ifBlank { DateUtils.generateRunId(snap.startTimeEpochMs) },
            userId = userId,
            dateString = snap.startDateString.ifBlank { DateUtils.formatDateString(snap.startTimeEpochMs) },
            startTimeEpochMs = snap.startTimeEpochMs,
            endTimeEpochMs = endTimeMs.coerceAtLeast(snap.startTimeEpochMs),
            durationSeconds = snap.durationSeconds,
            distanceMeters = snap.distanceMeters,
            avgSpeedKmh = finalAvgSpeed,
            topSpeedKmh = snap.topSpeedKmh,
            syncStatus = RunEntity.SYNC_STATUS_PENDING,
            routePoints = snap.routePoints
        )

        _telemetryState.value = ActiveRunTelemetryState()
        return record
    }

    private fun startActiveTimer() {
        timerJob?.cancel()
        timerJob = engineScope.launch {
            while (isActive) {
                delay(1000L)
                _telemetryState.update { state ->
                    if (!state.isTracking || state.isPaused) {
                        state
                    } else {
                        val nextSec = state.durationSeconds + 1L
                        val activeHours = nextSec / 3600.0
                        val updatedAvg = if (activeHours > 0.0) {
                            ((state.distanceMeters / 1000.0) / activeHours).coerceIn(0.0, 150.0)
                        } else {
                            state.avgSpeedKmh
                        }
                        state.copy(
                            durationSeconds = nextSec,
                            avgSpeedKmh = updatedAvg
                        )
                    }
                }
            }
        }
    }

    private fun startSimulatedGpsStream() {
        simulatorJob?.cancel()
        simulatorJob = engineScope.launch {
            var baseLat = 28.6139
            var baseLng = 77.2090
            var step = 0
            // Emit initial anchor point
            onLocationUpdate(
                latitude = baseLat,
                longitude = baseLng,
                altitude = 216.4,
                speedMetersPerSec = 3.1f,
                accuracyMeters = 3.8f
            )
            while (isActive) {
                delay(1000L)
                val current = _telemetryState.value
                if (!current.isTracking) break
                if (!current.isPaused && current.isSimulatedGps) {
                    step++
                    val angle = step * 0.09
                    // ~3.2 to 3.9 m/s (~11.5 to 14.0 km/h) realistic curved outdoor running path
                    val dLat = 0.000028 * cos(angle * 0.45) + 0.000012
                    val dLng = 0.000031 * sin(angle * 0.35) + 0.000014
                    baseLat += dLat
                    baseLng += dLng
                    val speedMps = (3.15 + 0.65 * sin(step * 0.18)).toFloat()
                    val alt = 216.4 + 2.5 * sin(step * 0.05)
                    onLocationUpdate(
                        latitude = baseLat,
                        longitude = baseLng,
                        altitude = alt,
                        speedMetersPerSec = speedMps,
                        accuracyMeters = 3.9f
                    )
                }
            }
        }
    }
}
