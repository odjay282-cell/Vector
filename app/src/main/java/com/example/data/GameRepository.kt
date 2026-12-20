package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeProfile(userId: String): Flow<PlayerProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        PlayerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(userId: String, rawDisplayName: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed" }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = rawDisplayName
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.take(40)
                    ?: "Driver"
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "selectedCarId" to "m5_cs",
                    "carColorHex" to "#1E5BFF",
                    "credits" to 10000L,
                    "unlockedCarIds" to listOf("city_800", "swift_rs", "m5_cs"),
                    "completedLevels" to 0L,
                    "totalWins" to 0L,
                    "totalDistanceKm" to 0.0,
                    "bestLapMs" to 0L,
                    "transmissionMode" to TransmissionMode.MANUAL.name,
                    "cameraMode" to CameraMode.CHASE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(userId: String, updates: Map<String, Any>): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Account changed" }
            val allowed = setOf(
                "displayName", "selectedCarId", "carColorHex",
                "credits", "unlockedCarIds", "completedLevels", "totalWins",
                "totalDistanceKm", "bestLapMs", "transmissionMode", "cameraMode"
            )
            val filtered = updates.filterKeys { it in allowed }.toMutableMap()
            filtered["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("users").document(uid).update(filtered).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeWaitingRooms(): Flow<List<RaceRoom>> = flow {
        val path = "rooms"
        emitAll(
            db.collection("rooms")
                .whereEqualTo("status", "WAITING")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RaceRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoom(roomId: String): Flow<RaceRoom?> = flow {
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        RaceRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createRoom(
        hostName: String,
        mapId: String,
        gameMode: GameMode,
        laps: Int,
        carId: String,
        carColorHex: String
    ): Result<RaceRoom> {
        val code = generateRoomCode()
        val roomId = "room_$code"
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val safeName = hostName.trim().ifEmpty { "Host" }.take(40)
            val safeColor = validateHexColor(carColorHex)
            val roomPayload = mapOf(
                "roomCode" to code,
                "hostUserId" to uid,
                "hostName" to safeName,
                "mapId" to mapId.take(32),
                "gameMode" to gameMode.name,
                "laps" to laps.coerceIn(1, 5).toLong(),
                "status" to "WAITING",
                "memberUids" to listOf(uid),
                "maxPlayers" to 4L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomId).set(roomPayload).await()

            val racerPayload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "carId" to carId,
                "carColorHex" to safeColor,
                "memberUids" to listOf(uid),
                "posX" to 0.0,
                "posZ" to 0.0,
                "headingDeg" to 0.0,
                "speedKmh" to 0.0,
                "gear" to 1L,
                "progress" to 0.0,
                "finished" to false,
                "finishTimeMs" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomId).collection("racers").document(uid)
                .set(racerPayload).await()

            Result.success(
                RaceRoom(
                    id = roomId,
                    roomCode = code,
                    hostUserId = uid,
                    hostName = safeName,
                    mapId = mapId,
                    gameMode = gameMode.name,
                    laps = laps.coerceIn(1, 5).toLong(),
                    status = "WAITING",
                    memberUids = listOf(uid),
                    maxPlayers = 4L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        displayName: String,
        carId: String,
        carColorHex: String
    ): Result<RaceRoom> {
        val code = rawCode.trim().uppercase().filter { it.isLetterOrDigit() }
        if (code.length < 4 || code.length > 12) {
            return Result.failure(IllegalArgumentException("Enter a valid room code."))
        }
        val roomId = "room_$code"
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("rooms").document(roomId)
            val snap = ref.get().await()
            val room = snap.toObject(
                RaceRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Room $code not found."))

            if (room.status != "WAITING" && uid !in room.memberUids) {
                return Result.failure(IllegalStateException("Race already started."))
            }
            val updatedMembers = if (uid in room.memberUids) {
                room.memberUids
            } else {
                if (room.memberUids.size >= room.maxPlayers) {
                    return Result.failure(IllegalStateException("Room is full."))
                }
                room.memberUids + uid
            }
            if (uid !in room.memberUids) {
                ref.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val safeName = displayName.trim().ifEmpty { "Racer" }.take(40)
            val racerPayload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "carId" to carId,
                "carColorHex" to validateHexColor(carColorHex),
                "memberUids" to updatedMembers,
                "posX" to 0.0,
                "posZ" to 0.0,
                "headingDeg" to 0.0,
                "speedKmh" to 0.0,
                "gear" to 1L,
                "progress" to 0.0,
                "finished" to false,
                "finishTimeMs" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.collection("racers").document(uid).set(racerPayload).await()

            Result.success(room.copy(id = roomId, memberUids = updatedMembers))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "status" to "RACING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishRoom(roomId: String): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            db.collection("rooms").document(roomId).update(
                mapOf(
                    "status" to "FINISHED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRacers(roomId: String, currentUserId: String): Flow<List<RacerState>> = flow {
        val path = "rooms/$roomId/racers"
        emitAll(
            db.collection("rooms").document(roomId).collection("racers")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RacerState::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pushRacerTelemetry(
        roomId: String,
        state: RacerState
    ): Result<Unit> {
        val path = "rooms/$roomId/racers/${state.userId}"
        return try {
            val uid = requireUserId()
            check(uid == state.userId)
            val members = if (uid in state.memberUids) state.memberUids else state.memberUids + uid
            val payload = mapOf(
                "userId" to uid,
                "displayName" to state.displayName.trim().ifEmpty { "Racer" }.take(40),
                "carId" to state.carId.take(40),
                "carColorHex" to validateHexColor(state.carColorHex),
                "memberUids" to members.take(6),
                "posX" to state.posX.coerceIn(-20000.0, 20000.0),
                "posZ" to state.posZ.coerceIn(-20000.0, 20000.0),
                "headingDeg" to state.headingDeg.coerceIn(-720.0, 720.0),
                "speedKmh" to state.speedKmh.coerceIn(-120.0, 550.0),
                "gear" to state.gear.coerceIn(-1L, 7L),
                "progress" to state.progress.coerceIn(-1.0, 10.0),
                "finished" to state.finished,
                "finishTimeMs" to state.finishTimeMs.coerceIn(0L, 3600000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("rooms").document(roomId).collection("racers").document(uid)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("publicEntry", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { if (it.lapTimeMs > 0) it.lapTimeMs else Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitLeaderboardEntry(
        displayName: String,
        car: CarSpec,
        mapId: String,
        gameMode: GameMode,
        lapTimeMs: Long,
        topSpeedKmh: Int,
        score: Int
    ): Result<Unit> {
        val path = "leaderboard"
        return try {
            val uid = requireUserId()
            val ref = db.collection("leaderboard").document()
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName.trim().ifEmpty { "Driver" }.take(40),
                "carId" to car.id,
                "carName" to car.name.take(50),
                "mapId" to mapId.take(32),
                "gameMode" to gameMode.name,
                "lapTimeMs" to lapTimeMs.coerceIn(0L, 3600000L),
                "topSpeedKmh" to topSpeedKmh.coerceIn(0, 550).toLong(),
                "score" to score.coerceIn(0, 10000000).toLong(),
                "publicEntry" to true,
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }

    private fun validateHexColor(hex: String): String {
        return if (Regex("^#[0-9A-Fa-f]{6}$").matches(hex)) hex else "#1E5BFF"
    }
}
