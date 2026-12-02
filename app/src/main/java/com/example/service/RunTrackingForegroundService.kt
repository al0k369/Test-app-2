package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.DateUtils
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * PRD 3.1 Real-Time Run Telemetry Foreground Service:
 * - Uses FOREGROUND_SERVICE_LOCATION with persistent notification.
 * - Polls FusedLocationProviderClient with PRIORITY_HIGH_ACCURACY at 1s interval or 2m displacement.
 */
class RunTrackingForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var notificationObserverJob: Job? = null
    private var isLocationUpdatesActive = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            for (location in result.locations) {
                val accuracy = if (location.hasAccuracy()) location.accuracy else 10.0f
                val speedMps = if (location.hasSpeed()) location.speed else 0f
                val altitude = if (location.hasAltitude()) location.altitude else 0.0
                RunTelemetryManager.onLocationUpdate(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    altitude = altitude,
                    speedMetersPerSec = speedMps,
                    accuracyMeters = accuracy,
                    timestampMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_OR_RESUME -> {
                val simulate = intent.getBooleanExtra(EXTRA_SIMULATE_GPS, false)
                if (!RunTelemetryManager.telemetryState.value.isTracking) {
                    RunTelemetryManager.startNewSession(simulateGps = simulate)
                } else {
                    RunTelemetryManager.setPaused(false)
                }
                promoteToForeground()
                startHardwareLocationUpdates()
                observeTelemetryForNotification()
            }
            ACTION_PAUSE -> {
                RunTelemetryManager.setPaused(true)
            }
            ACTION_STOP -> {
                stopLocationUpdates()
                notificationObserverJob?.cancel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground() {
        val notification = buildTelemetryNotification(
            distanceKm = 0.0,
            durationSeconds = 0L,
            speedKmh = 0.0,
            isPaused = false
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startHardwareLocationUpdates() {
        if (isLocationUpdatesActive) return
        val hasFine = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return

        // PRD 3.1: PRIORITY_HIGH_ACCURACY with 1-second interval and 2-meter displacement threshold
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setMinUpdateDistanceMeters(2.0f)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            fusedLocationClient.requestLocationUpdates(
                request,
                locationCallback,
                Looper.getMainLooper()
            )
            isLocationUpdatesActive = true
        } catch (e: SecurityException) {
            isLocationUpdatesActive = false
        }
    }

    private fun stopLocationUpdates() {
        if (isLocationUpdatesActive) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            isLocationUpdatesActive = false
        }
    }

    private fun observeTelemetryForNotification() {
        notificationObserverJob?.cancel()
        notificationObserverJob = serviceScope.launch {
            RunTelemetryManager.telemetryState.collectLatest { state ->
                if (state.isTracking) {
                    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    manager.notify(
                        NOTIFICATION_ID,
                        buildTelemetryNotification(
                            distanceKm = state.distanceKm,
                            durationSeconds = state.durationSeconds,
                            speedKmh = state.currentSpeedKmh,
                            isPaused = state.isPaused
                        )
                    )
                }
            }
        }
    }

    private fun buildTelemetryNotification(
        distanceKm: Double,
        durationSeconds: Long,
        speedKmh: Double,
        isPaused: Boolean
    ): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusPrefix = if (isPaused) "PAUSED" else "LIVE"
        val formattedTime = DateUtils.formatDurationHms(durationSeconds)
        val contentText = String.format(
            Locale.US,
            "%s • %.2f km • %s • %.1f km/h",
            statusPrefix,
            distanceKm,
            formattedTime,
            speedKmh
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingOpen)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Displays real-time GPS distance, timer, and speed during active runs."
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        stopLocationUpdates()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "runtrack_telemetry_channel"
        const val NOTIFICATION_ID = 4091
        const val ACTION_START_OR_RESUME = "com.example.service.action.START_OR_RESUME"
        const val ACTION_PAUSE = "com.example.service.action.PAUSE"
        const val ACTION_STOP = "com.example.service.action.STOP"
        const val EXTRA_SIMULATE_GPS = "extra_simulate_gps"

        fun startService(context: Context, simulateGps: Boolean = false) {
            val intent = Intent(context, RunTrackingForegroundService::class.java).apply {
                action = ACTION_START_OR_RESUME
                putExtra(EXTRA_SIMULATE_GPS, simulateGps)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopService(context: Context) {
            val intent = Intent(context, RunTrackingForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
