package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.RoutePoint
import com.example.data.model.RunEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RunRepositoryRuleTest : FirestoreEmulatorTestBase() {

    private fun sampleRun(runId: String, userId: String): RunEntity {
        return RunEntity(
            runId = runId,
            userId = userId,
            dateString = "2026-11-02",
            startTimeEpochMs = 1793604600000L,
            endTimeEpochMs = 1793607000000L,
            durationSeconds = 2400L,
            distanceMeters = 6240.8,
            avgSpeedKmh = 9.36,
            topSpeedKmh = 13.85,
            syncStatus = RunEntity.SYNC_STATUS_PENDING,
            routePoints = listOf(
                RoutePoint(
                    latitude = 28.6139,
                    longitude = 77.2090,
                    altitude = 216.4,
                    speedKmh = 8.4,
                    timestampEpochMs = 1793604601000L
                )
            )
        )
    }

    @Test
    fun createOrSyncRun_validPayload_createsDocumentAndReturnsRunId() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = RunRepository(db = firestore, runDao = null, auth = auth)
        val uniqueRunId = "run_${UUID.randomUUID().toString().replace("-", "_")}"

        val result = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createOrSyncRun(sampleRun(uniqueRunId, uid))
        }
        assertTrue(result.isSuccess)
        assertEquals(uniqueRunId, result.getOrThrow())
    }

    @Test
    fun pullAndMergeUserRunsFromCloud_authenticatedOwner_returnsMatchingRuns() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = RunRepository(db = firestore, runDao = null, auth = auth)
        val uniqueRunId = "run_${UUID.randomUUID().toString().replace("-", "_")}"

        withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createOrSyncRun(sampleRun(uniqueRunId, uid)).getOrThrow()
        }

        val listResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.pullAndMergeUserRunsFromCloud()
        }
        assertTrue(listResult.isSuccess)
        assertTrue(listResult.getOrThrow().any { it.runId == uniqueRunId })
    }

    @Test
    fun observeCloudRuns_authenticatedOwner_emitsRealtimeUpdates() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = RunRepository(db = firestore, runDao = null, auth = auth)
        val uniqueRunId = "run_${UUID.randomUUID().toString().replace("-", "_")}"

        withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createOrSyncRun(sampleRun(uniqueRunId, uid)).getOrThrow()
        }

        val emitted = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeCloudRuns(uid).first { runs -> runs.any { it.runId == uniqueRunId } }
        }
        assertTrue(emitted.any { it.runId == uniqueRunId })
    }

    @Test
    fun getRunByIdFromCloud_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val aliceRepo = RunRepository(db = firestore, runDao = null, auth = auth)
        val uniqueRunId = "run_${UUID.randomUUID().toString().replace("-", "_")}"

        withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.createOrSyncRun(sampleRun(uniqueRunId, aliceUid)).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobRepo = RunRepository(db = firestore, runDao = null, auth = auth)
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                bobRepo.getRunByIdFromCloud(aliceUid, uniqueRunId)
            }
            fail("Expected FirebaseFirestoreException PERMISSION_DENIED")
        } catch (e: FirebaseFirestoreException) {
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, e.code)
        }
    }

    @Test
    fun observeCloudRuns_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        auth.signOut()
        val repository = RunRepository(db = firestore, runDao = null, auth = auth)

        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeCloudRuns(aliceUid).first()
            }
            fail("Expected exception for unauthenticated flow collection")
        } catch (e: Exception) {
            val firestoreEx = e.unwrapFirestoreException()
            assertNotNull("Expected nested FirebaseFirestoreException, got $e", firestoreEx)
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx?.code)
        }
    }

    private companion object {
        const val ALICE_EMAIL = "alice@runtrack.test"
        const val BOB_EMAIL = "bob@runtrack.test"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 4000L
    }
}
