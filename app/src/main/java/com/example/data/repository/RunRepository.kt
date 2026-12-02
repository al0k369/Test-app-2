package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.RunDao
import com.example.data.local.RunDatabase
import com.example.data.model.DailyRunSummary
import com.example.data.model.RunEntity
import com.example.data.model.RunFirestoreDocument
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class RunRepository(
    private val db: FirebaseFirestore,
    private val runDao: RunDao? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    // Convenience constructor resolving R.string.firestore_database_id and local Room DAO
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        runDao = RunDatabase.getInstance(context.applicationContext).runDao(),
        auth = Firebase.auth
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- Local-First Room Reactive Flows ---

    fun observeLocalRunsForUser(userId: String): Flow<List<RunEntity>> {
        val dao = runDao ?: return observeCloudRuns(userId)
        return dao.observeRunsForUser(userId)
    }

    fun observeLocalRunsForDate(userId: String, dateString: String): Flow<List<RunEntity>> {
        val dao = runDao ?: return observeCloudRuns(userId).map { list ->
            list.filter { it.dateString == dateString }
        }
        return dao.observeRunsForDate(userId, dateString)
    }

    fun observeDailySummary(userId: String, dateString: String): Flow<DailyRunSummary> {
        return observeLocalRunsForDate(userId, dateString).map { runsForDay ->
            val totalDist = runsForDay.sumOf { it.distanceMeters }
            val totalSec = runsForDay.sumOf { it.durationSeconds }
            val activeHours = totalSec / 3600.0
            val avgSpeed = if (activeHours > 0.0) {
                (totalDist / 1000.0) / activeHours
            } else if (runsForDay.isNotEmpty()) {
                runsForDay.map { it.avgSpeedKmh }.average()
            } else {
                0.0
            }
            val topSpeed = runsForDay.maxOfOrNull { it.topSpeedKmh } ?: 0.0
            DailyRunSummary(
                dateString = dateString,
                totalDistanceMeters = totalDist,
                totalDurationSeconds = totalSec,
                avgSpeedKmh = avgSpeed,
                topSpeedKmh = topSpeed,
                runCount = runsForDay.size,
                runs = runsForDay
            )
        }
    }

    fun observeDatesWithRuns(userId: String): Flow<Set<String>> {
        val dao = runDao ?: return observeCloudRuns(userId).map { list ->
            list.map { it.dateString }.toSet()
        }
        return dao.observeDatesWithRuns(userId).map { it.toSet() }
    }

    // --- Cloud Firestore Profile & Run Sync Operations ---

    suspend fun syncUserProfile(
        displayName: String,
        email: String,
        avatarUrl: String?
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val docRef = db.collection("users").document(uid)
        return try {
            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val createPayload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to displayName.ifBlank { "Runner" }.take(100),
                    "email" to email.ifBlank { "runner@runtrack.app" }.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!avatarUrl.isNullOrBlank()) {
                    createPayload["avatarUrl"] = avatarUrl.take(1000)
                }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to displayName.ifBlank { "Runner" }.take(100),
                    "email" to email.ifBlank { "runner@runtrack.app" }.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!avatarUrl.isNullOrBlank()) {
                    updatePayload["avatarUrl"] = avatarUrl.take(1000)
                }
                docRef.update(updatePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Writes run to local Room storage first (Local-First Architecture),
     * then uploads to Cloud Firestore under /users/{uid}/runs/{runId}.
     */
    suspend fun createOrSyncRun(run: RunEntity): Result<String> {
        val uid = requireUserId()
        val effectiveRunId = run.runId.ifBlank { "run_${System.currentTimeMillis()}" }
        val normalizedRun = run.copy(
            runId = effectiveRunId,
            userId = uid,
            syncStatus = RunEntity.SYNC_STATUS_PENDING
        )

        // 1. Write immediately to local Room DB (offline-first)
        runDao?.upsertRun(normalizedRun)

        // 2. Upload to Cloud Firestore
        val docRef = db.collection("users").document(uid)
            .collection("runs").document(effectiveRunId)

        val boundedRoutePoints = normalizedRun.routePoints.take(5000).map { it.toMap() }
        val writePayload = mutableMapOf<String, Any>(
            "userId" to uid,
            "dateString" to normalizedRun.dateString,
            "startTimeEpochMs" to normalizedRun.startTimeEpochMs,
            "endTimeEpochMs" to normalizedRun.endTimeEpochMs.coerceAtLeast(normalizedRun.startTimeEpochMs),
            "durationSeconds" to normalizedRun.durationSeconds.coerceIn(0L, 604800L),
            "distanceMeters" to normalizedRun.distanceMeters.coerceIn(0.0, 1000000.0),
            "avgSpeedKmh" to normalizedRun.avgSpeedKmh.coerceIn(0.0, 150.0),
            "topSpeedKmh" to normalizedRun.topSpeedKmh.coerceIn(0.0, 150.0),
            "syncStatus" to RunEntity.SYNC_STATUS_SYNCED,
            "routePoints" to boundedRoutePoints,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (normalizedRun.notes.isNotBlank()) {
            writePayload["notes"] = normalizedRun.notes.take(500)
        }

        return try {
            docRef.set(writePayload).await()
            val cloudRefId = "firestore_$effectiveRunId"
            runDao?.updateSyncStatus(
                runId = effectiveRunId,
                syncStatus = RunEntity.SYNC_STATUS_SYNCED,
                cloudRef = cloudRefId
            )
            Result.success(effectiveRunId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Fetches a specific run document from /users/{ownerUid}/runs/{runId}.
     */
    suspend fun getRunByIdFromCloud(ownerUid: String, runId: String): Result<RunEntity?> {
        val docRef = db.collection("users").document(ownerUid)
            .collection("runs").document(runId)
        return try {
            val snap = docRef.get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                val doc = snap.toObject(
                    RunFirestoreDocument::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(doc?.toRunEntity())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docRef.path)
            throw e
        }
    }

    /**
     * Queries the authenticated user's runs from Cloud Firestore (aligned with security rules)
     * and populates the local Room database.
     */
    suspend fun pullAndMergeUserRunsFromCloud(): Result<List<RunEntity>> {
        val uid = requireUserId()
        val runsCollection = db.collection("users").document(uid).collection("runs")
        val path = runsCollection.path
        return try {
            val querySnapshot = runsCollection
                .whereEqualTo("userId", uid)
                .get()
                .await()
            val cloudRuns = querySnapshot.toObjects(
                RunFirestoreDocument::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toRunEntity() }

            if (cloudRuns.isNotEmpty()) {
                runDao?.upsertRuns(cloudRuns)
            }
            Result.success(cloudRuns)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    /**
     * Real-time Firestore snapshot Flow scoped to the user's runs collection.
     * Automatically syncs incoming cloud runs into local Room storage when Room is present.
     */
    fun observeCloudRuns(userId: String = requireUserId()): Flow<List<RunEntity>> = flow {
        val runsCollection = db.collection("users").document(userId).collection("runs")
        val path = runsCollection.path
        emitAll(
            runsCollection
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    val runs = snapshot.toObjects(
                        RunFirestoreDocument::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toRunEntity() }
                    if (runs.isNotEmpty() && runDao != null) {
                        runDao.upsertRuns(runs)
                    }
                    runs
                }
                .catch { error ->
                    if (error is Exception) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Uploads any locally stored PENDING runs to Cloud Firestore when connectivity is available.
     */
    suspend fun syncPendingLocalRuns(): Int {
        val uid = auth.currentUser?.uid ?: return 0
        val dao = runDao ?: return 0
        val unsynced = dao.getUnsyncedRuns(uid)
        var syncedCount = 0
        for (pendingRun in unsynced) {
            val res = createOrSyncRun(pendingRun)
            if (res.isSuccess) {
                syncedCount++
            }
        }
        return syncedCount
    }

    suspend fun deleteRun(runId: String): Result<Unit> {
        val uid = requireUserId()
        runDao?.deleteRunById(runId)
        val docRef = db.collection("users").document(uid).collection("runs").document(runId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }
}
