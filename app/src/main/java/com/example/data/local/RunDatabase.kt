package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.RoutePoint
import com.example.data.model.RunEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class RoutePointTypeConverter {
    @TypeConverter
    fun fromRoutePoints(points: List<RoutePoint>?): String {
        if (points.isNullOrEmpty()) return "[]"
        val array = JSONArray()
        for (p in points) {
            val obj = JSONObject().apply {
                put("latitude", p.latitude)
                put("longitude", p.longitude)
                put("altitude", p.altitude)
                put("speedKmh", p.speedKmh)
                put("timestampEpochMs", p.timestampEpochMs)
            }
            array.put(obj)
        }
        return array.toString()
    }

    @TypeConverter
    fun toRoutePoints(json: String?): List<RoutePoint> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            val list = ArrayList<RoutePoint>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                list.add(
                    RoutePoint(
                        latitude = obj.optDouble("latitude", 0.0),
                        longitude = obj.optDouble("longitude", 0.0),
                        altitude = obj.optDouble("altitude", 0.0),
                        speedKmh = obj.optDouble("speedKmh", 0.0),
                        timestampEpochMs = obj.optLong("timestampEpochMs", 0L)
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }
}

@Dao
interface RunDao {
    @Query("SELECT * FROM runs WHERE userId = :userId ORDER BY startTimeEpochMs DESC")
    fun observeRunsForUser(userId: String): Flow<List<RunEntity>>

    @Query("SELECT * FROM runs WHERE userId = :userId AND dateString = :dateString ORDER BY startTimeEpochMs DESC")
    fun observeRunsForDate(userId: String, dateString: String): Flow<List<RunEntity>>

    @Query("SELECT DISTINCT dateString FROM runs WHERE userId = :userId ORDER BY dateString DESC")
    fun observeDatesWithRuns(userId: String): Flow<List<String>>

    @Query("SELECT * FROM runs WHERE userId = :userId AND syncStatus != 'SYNCED' ORDER BY startTimeEpochMs ASC")
    suspend fun getUnsyncedRuns(userId: String): List<RunEntity>

    @Query("SELECT * FROM runs WHERE runId = :runId LIMIT 1")
    suspend fun getRunById(runId: String): RunEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRun(run: RunEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRuns(runs: List<RunEntity>)

    @Query("UPDATE runs SET syncStatus = :syncStatus, googleDriveFileId = :cloudRef WHERE runId = :runId")
    suspend fun updateSyncStatus(runId: String, syncStatus: String, cloudRef: String)

    @Query("DELETE FROM runs WHERE runId = :runId")
    suspend fun deleteRunById(runId: String)
}

@Database(
    entities = [RunEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(RoutePointTypeConverter::class)
abstract class RunDatabase : RoomDatabase() {
    abstract fun runDao(): RunDao

    companion object {
        @Volatile
        private var INSTANCE: RunDatabase? = null

        fun getInstance(context: Context): RunDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    RunDatabase::class.java,
                    "runtrack_local.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
