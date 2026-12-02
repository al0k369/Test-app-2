package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RoutePoint(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val altitude: Double = 0.0,
    val speedKmh: Double = 0.0,
    val timestampEpochMs: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "latitude" to latitude,
        "longitude" to longitude,
        "altitude" to altitude,
        "speedKmh" to speedKmh,
        "timestampEpochMs" to timestampEpochMs
    )

    companion object {
        fun fromMap(map: Map<*, *>): RoutePoint {
            return RoutePoint(
                latitude = (map["latitude"] as? Number)?.toDouble() ?: 0.0,
                longitude = (map["longitude"] as? Number)?.toDouble() ?: 0.0,
                altitude = (map["altitude"] as? Number)?.toDouble() ?: 0.0,
                speedKmh = (map["speedKmh"] as? Number)?.toDouble() ?: 0.0,
                timestampEpochMs = (map["timestampEpochMs"] as? Number)?.toLong() ?: 0L
            )
        }
    }
}

@Entity(tableName = "runs")
data class RunEntity(
    @PrimaryKey
    val runId: String = "",
    val userId: String = "",
    val dateString: String = "", // Immutable YYYY-MM-DD derived from startTimeEpochMs
    val startTimeEpochMs: Long = 0L,
    val endTimeEpochMs: Long = 0L,
    val durationSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val topSpeedKmh: Double = 0.0,
    val syncStatus: String = SYNC_STATUS_PENDING,
    val googleDriveFileId: String = "",
    val routePoints: List<RoutePoint> = emptyList(),
    val notes: String = ""
) {
    val distanceKm: Double
        get() = distanceMeters / 1000.0

    companion object {
        const val SYNC_STATUS_PENDING = "PENDING"
        const val SYNC_STATUS_SYNCING = "SYNCING"
        const val SYNC_STATUS_SYNCED = "SYNCED"
    }
}

@IgnoreExtraProperties
data class RunFirestoreDocument(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateString: String = "",
    val startTimeEpochMs: Long = 0L,
    val endTimeEpochMs: Long = 0L,
    val durationSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val topSpeedKmh: Double = 0.0,
    val syncStatus: String = RunEntity.SYNC_STATUS_SYNCED,
    val routePoints: List<Map<String, Any>> = emptyList(),
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toRunEntity(): RunEntity {
        val parsedPoints = routePoints.map { RoutePoint.fromMap(it) }
        return RunEntity(
            runId = id,
            userId = userId,
            dateString = dateString,
            startTimeEpochMs = startTimeEpochMs,
            endTimeEpochMs = endTimeEpochMs,
            durationSeconds = durationSeconds,
            distanceMeters = distanceMeters,
            avgSpeedKmh = avgSpeedKmh,
            topSpeedKmh = topSpeedKmh,
            syncStatus = RunEntity.SYNC_STATUS_SYNCED,
            googleDriveFileId = "firestore_$id",
            routePoints = parsedPoints,
            notes = notes ?: ""
        )
    }
}

data class DailyRunSummary(
    val dateString: String,
    val totalDistanceMeters: Double = 0.0,
    val totalDurationSeconds: Long = 0L,
    val avgSpeedKmh: Double = 0.0,
    val topSpeedKmh: Double = 0.0,
    val runCount: Int = 0,
    val runs: List<RunEntity> = emptyList()
) {
    val totalDistanceKm: Double
        get() = totalDistanceMeters / 1000.0
}

data class ActiveRunTelemetryState(
    val isTracking: Boolean = false,
    val isPaused: Boolean = false,
    val isSimulatedGps: Boolean = false,
    val activeRunId: String = "",
    val startDateString: String = "",
    val startTimeEpochMs: Long = 0L,
    val durationSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val currentSpeedKmh: Double = 0.0,
    val avgSpeedKmh: Double = 0.0,
    val topSpeedKmh: Double = 0.0,
    val lastAccuracyMeters: Float = 0f,
    val routePoints: List<RoutePoint> = emptyList()
) {
    val distanceKm: Double
        get() = distanceMeters / 1000.0
}

object DateUtils {
    private fun dateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun displayDateFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE, MMM d, yyyy", Locale.US)

    private fun timeFormat(): SimpleDateFormat =
        SimpleDateFormat("hh:mm a", Locale.US)

    fun formatDateString(epochMs: Long = System.currentTimeMillis()): String {
        return dateFormat().format(Date(epochMs))
    }

    fun formatDisplayDate(dateString: String): String {
        return try {
            val parsed = dateFormat().parse(dateString) ?: return dateString
            displayDateFormat().format(parsed)
        } catch (e: Exception) {
            dateString
        }
    }

    fun formatTimeOfDay(epochMs: Long): String {
        return timeFormat().format(Date(epochMs))
    }

    fun formatDurationHms(totalSeconds: Long): String {
        val safeSec = totalSeconds.coerceAtLeast(0L)
        val hours = safeSec / 3600
        val minutes = (safeSec % 3600) / 60
        val seconds = safeSec % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun generateRunId(startTimeEpochMs: Long): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(startTimeEpochMs))
        val suffix = (startTimeEpochMs % 1000000).toString().padStart(6, '0')
        return "run_${suffix}_$stamp"
    }

    fun buildRecentDatesStrip(centerDateString: String, daysBefore: Int = 10, daysAfter: Int = 3): List<DateStripItem> {
        val formatter = dateFormat()
        val dayNameFormat = SimpleDateFormat("EEE", Locale.US)
        val dayNumFormat = SimpleDateFormat("dd", Locale.US)
        val monthFormat = SimpleDateFormat("MMM", Locale.US)

        val baseDate = try {
            formatter.parse(centerDateString) ?: Date()
        } catch (e: Exception) {
            Date()
        }

        val cal = Calendar.getInstance()
        val result = mutableListOf<DateStripItem>()
        for (offset in -daysBefore..daysAfter) {
            cal.time = baseDate
            cal.add(Calendar.DAY_OF_YEAR, offset)
            val d = cal.time
            val ds = formatter.format(d)
            result.add(
                DateStripItem(
                    dateString = ds,
                    dayOfWeekShort = dayNameFormat.format(d).uppercase(Locale.US),
                    dayNumber = dayNumFormat.format(d),
                    monthShort = monthFormat.format(d).uppercase(Locale.US)
                )
            )
        }
        return result
    }
}

data class DateStripItem(
    val dateString: String,
    val dayOfWeekShort: String,
    val dayNumber: String,
    val monthShort: String
)
