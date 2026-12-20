package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CameraMode
import com.example.data.CarCatalog
import com.example.data.CarSpec
import com.example.data.GameMode
import com.example.data.GameRepository
import com.example.data.LeaderboardEntry
import com.example.data.LevelSpec
import com.example.data.PlayerProfile
import com.example.data.RaceRoom
import com.example.data.RacerState
import com.example.data.TransmissionMode
import com.example.game.HudSnapshot
import com.example.game.RaceConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppTab { HOME, GARAGE, MAPS, ONLINE, BOARD }

class ApexDriveViewModel(
    private val repository: GameRepository,
    val currentUserId: String,
    private val initialDisplayName: String?
) : ViewModel() {

    private companion object {
        const val TAG = "ApexDriveVM"
        const val STOP_TIMEOUT = 5000L
    }

    val profileState: StateFlow<UiState<PlayerProfile>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile>> { profile ->
            UiState.Success(profile ?: PlayerProfile(userId = currentUserId, displayName = initialDisplayName ?: "Driver"))
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Profile observe error", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Could not load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val waitingRoomsState: StateFlow<UiState<List<RaceRoom>>> = repository.observeWaitingRooms()
        .map<List<RaceRoom>, UiState<List<RaceRoom>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Rooms observe error", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Could not load rooms"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard()
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Leaderboard observe error", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Could not load leaderboard"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    private val _activeTab = MutableStateFlow(AppTab.HOME)
    val activeTab = _activeTab.asStateFlow()

    private val _selectedMapId = MutableStateFlow("coastal")
    val selectedMapId = _selectedMapId.asStateFlow()

    private val _selectedMode = MutableStateFlow(GameMode.RACE)
    val selectedMode = _selectedMode.asStateFlow()

    private val _selectedLaps = MutableStateFlow(2)
    val selectedLaps = _selectedLaps.asStateFlow()

    private val _activeRace = MutableStateFlow<RaceConfig?>(null)
    val activeRace = _activeRace.asStateFlow()

    private val _activeRoom = MutableStateFlow<RaceRoom?>(null)
    val activeRoom = _activeRoom.asStateFlow()

    private val _roomRacers = MutableStateFlow<List<RacerState>>(emptyList())
    val roomRacers = _roomRacers.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage = _statusMessage.asStateFlow()

    private var roomJob: Job? = null
    private var racersJob: Job? = null
    private var lastTelemetryPushMs = 0L

    init {
        viewModelScope.launch {
            repository.ensureProfile(currentUserId, initialDisplayName)
                .onFailure { Log.w(TAG, "ensureProfile failed", it) }
        }
    }

    fun currentProfile(): PlayerProfile =
        (profileState.value as? UiState.Success)?.data
            ?: PlayerProfile(userId = currentUserId, displayName = initialDisplayName ?: "Driver")

    fun setTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun setSelectedMap(mapId: String) {
        _selectedMapId.value = mapId
    }

    fun setSelectedMode(mode: GameMode) {
        _selectedMode.value = mode
    }

    fun setSelectedLaps(laps: Int) {
        _selectedLaps.value = laps.coerceIn(1, 5)
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun selectCar(car: CarSpec) {
        val profile = currentProfile()
        if (car.id !in profile.unlockedCarIds) {
            if (profile.credits < car.priceCredits) {
                _statusMessage.value = "Need ${car.priceCredits - profile.credits} more CR to unlock ${car.name}"
                return
            }
            val newCredits = profile.credits - car.priceCredits
            val newUnlocked = (profile.unlockedCarIds + car.id).distinct()
            viewModelScope.launch {
                repository.updateProfile(
                    currentUserId,
                    mapOf(
                        "credits" to newCredits,
                        "unlockedCarIds" to newUnlocked,
                        "selectedCarId" to car.id,
                        "carColorHex" to car.defaultColorHex
                    )
                ).onSuccess {
                    _statusMessage.value = "Unlocked ${car.name}!"
                }.onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Failed to unlock car"
                }
            }
        } else {
            viewModelScope.launch {
                repository.updateProfile(
                    currentUserId,
                    mapOf(
                        "selectedCarId" to car.id,
                        "carColorHex" to car.defaultColorHex
                    )
                )
            }
        }
    }

    fun setCarColor(hex: String) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, mapOf("carColorHex" to hex))
        }
    }

    fun setTransmissionMode(mode: TransmissionMode) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, mapOf("transmissionMode" to mode.name))
        }
    }

    fun setCameraMode(mode: CameraMode) {
        viewModelScope.launch {
            repository.updateProfile(currentUserId, mapOf("cameraMode" to mode.name))
        }
    }

    fun launchQuickRace(
        mapId: String = _selectedMapId.value,
        mode: GameMode = _selectedMode.value,
        laps: Int = _selectedLaps.value,
        level: LevelSpec? = null
    ) {
        val profile = currentProfile()
        val transmission = enumValues<TransmissionMode>()
            .firstOrNull { it.name == profile.transmissionMode } ?: TransmissionMode.MANUAL
        _activeRace.value = RaceConfig(
            mapId = level?.mapId ?: mapId,
            gameMode = level?.gameMode ?: mode,
            laps = level?.laps ?: laps,
            carId = profile.selectedCarId,
            carColorHex = profile.carColorHex,
            transmissionMode = transmission,
            level = level,
            aiDifficulty = level?.aiDifficulty ?: 0.76f
        )
    }

    fun exitRace() {
        _activeRace.value = null
    }

    fun onRaceFinished(config: RaceConfig, hud: HudSnapshot, distanceKm: Double) {
        val profile = currentProfile()
        val newCredits = profile.credits + hud.earnedCredits.toLong()
        val won = hud.position == 1 || hud.starsEarned >= 2
        val newWins = profile.totalWins + if (won) 1L else 0L
        val newCompleted = if (config.level != null && config.level.index.toLong() > profile.completedLevels) {
            config.level.index.toLong()
        } else profile.completedLevels
        val bestLap = when {
            hud.bestLapMs <= 0L -> profile.bestLapMs
            profile.bestLapMs == 0L -> hud.bestLapMs
            else -> minOf(profile.bestLapMs, hud.bestLapMs)
        }
        viewModelScope.launch {
            repository.updateProfile(
                currentUserId,
                mapOf(
                    "credits" to newCredits,
                    "totalWins" to newWins,
                    "completedLevels" to newCompleted,
                    "totalDistanceKm" to (profile.totalDistanceKm + distanceKm),
                    "bestLapMs" to bestLap
                )
            )
            if (config.roomId != null) {
                repository.finishRoom(config.roomId)
            }
            if (config.gameMode != GameMode.FREE_ROAM && (hud.bestLapMs > 0L || hud.driftScore > 0)) {
                val car = CarCatalog.byId(config.carId)
                repository.submitLeaderboardEntry(
                    displayName = profile.displayName,
                    car = car,
                    mapId = config.mapId,
                    gameMode = config.gameMode,
                    lapTimeMs = if (hud.bestLapMs > 0L) hud.bestLapMs else hud.raceTimeMs,
                    topSpeedKmh = hud.topSpeedKmh,
                    score = if (config.gameMode == GameMode.DRIFT) hud.driftScore else (hud.earnedCredits + (if (won) 1500 else 500))
                )
            }
        }
    }

    // --- Multiplayer Rooms ---
    fun createMultiplayerRoom(mapId: String, mode: GameMode, laps: Int) {
        val profile = currentProfile()
        viewModelScope.launch {
            repository.createRoom(
                hostName = profile.displayName,
                mapId = mapId,
                gameMode = mode,
                laps = laps,
                carId = profile.selectedCarId,
                carColorHex = profile.carColorHex
            ).onSuccess { room ->
                attachRoomListeners(room.id)
                _statusMessage.value = "Room ${room.roomCode} created!"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to create room"
            }
        }
    }

    fun joinMultiplayerRoom(code: String) {
        val profile = currentProfile()
        viewModelScope.launch {
            repository.joinRoomByCode(
                rawCode = code,
                displayName = profile.displayName,
                carId = profile.selectedCarId,
                carColorHex = profile.carColorHex
            ).onSuccess { room ->
                attachRoomListeners(room.id)
                _statusMessage.value = "Joined room ${room.roomCode}"
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not join room"
            }
        }
    }

    fun startMultiplayerRoom() {
        val room = _activeRoom.value ?: return
        viewModelScope.launch {
            repository.startRoom(room.id).onFailure {
                _statusMessage.value = it.localizedMessage ?: "Could not start race"
            }
        }
    }

    fun leaveRoom() {
        roomJob?.cancel()
        racersJob?.cancel()
        _activeRoom.value = null
        _roomRacers.value = emptyList()
    }

    fun pushTelemetryIfDue(config: RaceConfig, hud: HudSnapshot) {
        val roomId = config.roomId ?: return
        val room = _activeRoom.value ?: return
        val now = System.currentTimeMillis()
        if (!hud.finished && now - lastTelemetryPushMs < 180L) return
        lastTelemetryPushMs = now
        val profile = currentProfile()
        val state = RacerState(
            userId = currentUserId,
            displayName = profile.displayName,
            carId = config.carId,
            carColorHex = config.carColorHex,
            memberUids = room.memberUids,
            posX = hud.posX.toDouble(),
            posZ = hud.posZ.toDouble(),
            headingDeg = hud.headingDeg.toDouble(),
            speedKmh = hud.speedKmh.toDouble(),
            gear = hud.gear.toLong(),
            progress = hud.progress.toDouble(),
            finished = hud.finished,
            finishTimeMs = if (hud.finished) hud.raceTimeMs else 0L
        )
        viewModelScope.launch {
            repository.pushRacerTelemetry(roomId, state)
        }
    }

    private fun attachRoomListeners(roomId: String) {
        roomJob?.cancel()
        racersJob?.cancel()

        roomJob = viewModelScope.launch {
            repository.observeRoom(roomId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Room listener error", fsError ?: error)
                }
                .collect { room ->
                    _activeRoom.value = room
                    if (room != null && room.status == "RACING" && _activeRace.value?.roomId != room.id) {
                        val profile = currentProfile()
                        val mode = enumValues<GameMode>().firstOrNull { it.name == room.gameMode } ?: GameMode.RACE
                        val trans = enumValues<TransmissionMode>().firstOrNull { it.name == profile.transmissionMode } ?: TransmissionMode.MANUAL
                        _activeRace.value = RaceConfig(
                            mapId = room.mapId,
                            gameMode = mode,
                            laps = room.laps.toInt().coerceIn(1, 5),
                            carId = profile.selectedCarId,
                            carColorHex = profile.carColorHex,
                            transmissionMode = trans,
                            roomId = room.id,
                            roomCode = room.roomCode
                        )
                    }
                }
        }

        racersJob = viewModelScope.launch {
            repository.observeRacers(roomId, currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Racers listener error", fsError ?: error)
                }
                .collect { racers ->
                    _roomRacers.value = racers
                }
        }
    }
}
