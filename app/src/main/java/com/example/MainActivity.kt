package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.CameraMode
import com.example.data.GameRepository
import com.example.data.PlayerProfile
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.LeaderboardScreen
import com.example.ui.screens.MapsAndLevelsScreen
import com.example.ui.screens.MultiplayerScreen
import com.example.ui.screens.RaceScreen
import com.example.ui.theme.ApexCyan
import com.example.ui.theme.ApexDriveTheme
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SlateCardHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ApexDriveViewModel
import com.example.viewmodel.AppTab
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ApexDriveTheme {
                ApexDriveRoot()
            }
        }
    }
}

@Composable
private fun ApexDriveRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedGameHost(
                currentUserId = user.uid,
                displayName = user.displayName
            )
        }
    }
}

@Composable
private fun AuthenticatedGameHost(
    currentUserId: String,
    displayName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: ApexDriveViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ApexDriveViewModel(GameRepository(db), currentUserId, displayName)
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val roomsState by vm.waitingRoomsState.collectAsStateWithLifecycle()
    val leaderboardState by vm.leaderboardState.collectAsStateWithLifecycle()
    val activeTab by vm.activeTab.collectAsStateWithLifecycle()
    val selectedMapId by vm.selectedMapId.collectAsStateWithLifecycle()
    val selectedMode by vm.selectedMode.collectAsStateWithLifecycle()
    val selectedLaps by vm.selectedLaps.collectAsStateWithLifecycle()
    val activeRace by vm.activeRace.collectAsStateWithLifecycle()
    val activeRoom by vm.activeRoom.collectAsStateWithLifecycle()
    val roomRacers by vm.roomRacers.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMsg) {
        if (statusMsg != null) {
            snackbarHostState.showSnackbar(statusMsg ?: "")
            vm.clearStatusMessage()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
        ?: PlayerProfile(userId = currentUserId, displayName = displayName ?: "Driver")

    val raceConfig = activeRace
    if (raceConfig != null) {
        val initialCam = enumValues<CameraMode>()
            .firstOrNull { it.name == profile.cameraMode } ?: CameraMode.CHASE
        RaceScreen(
            config = raceConfig,
            currentUserId = currentUserId,
            remoteRacers = roomRacers,
            initialCamera = initialCam,
            onCameraChanged = { vm.setCameraMode(it) },
            onTelemetry = { hud -> vm.pushTelemetryIfDue(raceConfig, hud) },
            onRaceFinished = { hud, distKm -> vm.onRaceFinished(raceConfig, hud, distKm) },
            onExit = { vm.exitRace() }
        )
        return
    }

    // Back handler returns secondary tabs to Home
    if (activeTab != AppTab.HOME) {
        BackHandler { vm.setTab(AppTab.HOME) }
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = CarbonSurface) {
                val navColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = ApexCyan,
                    selectedTextColor = ApexCyan,
                    indicatorColor = SlateCardHigh,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary
                )
                NavigationBarItem(
                    selected = activeTab == AppTab.HOME,
                    onClick = { vm.setTab(AppTab.HOME) },
                    icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                    label = { Text("Home") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = activeTab == AppTab.GARAGE,
                    onClick = { vm.setTab(AppTab.GARAGE) },
                    icon = { Icon(Icons.Filled.DirectionsCar, contentDescription = "Garage") },
                    label = { Text("Garage") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = activeTab == AppTab.MAPS,
                    onClick = { vm.setTab(AppTab.MAPS) },
                    icon = { Icon(Icons.Filled.Map, contentDescription = "Maps") },
                    label = { Text("Maps") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = activeTab == AppTab.ONLINE,
                    onClick = { vm.setTab(AppTab.ONLINE) },
                    icon = { Icon(Icons.Filled.Groups, contentDescription = "Online") },
                    label = { Text("Online") },
                    colors = navColors
                )
                NavigationBarItem(
                    selected = activeTab == AppTab.BOARD,
                    onClick = { vm.setTab(AppTab.BOARD) },
                    icon = { Icon(Icons.Filled.EmojiEvents, contentDescription = "Ranks") },
                    label = { Text("Ranks") },
                    colors = navColors
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                AppTab.HOME -> HomeHubScreen(
                    profile = profile,
                    selectedMapId = selectedMapId,
                    onQuickDrive = { mode -> vm.launchQuickRace(mode = mode) },
                    onOpenGarage = { vm.setTab(AppTab.GARAGE) },
                    onOpenMaps = { vm.setTab(AppTab.MAPS) },
                    onOpenMultiplayer = { vm.setTab(AppTab.ONLINE) },
                    onSignOut = {
                        vm.leaveRoom()
                        signOut(credentialManager, scope)
                    }
                )
                AppTab.GARAGE -> GarageScreen(
                    profile = profile,
                    onSelectCar = { vm.selectCar(it) },
                    onSelectColor = { vm.setCarColor(it) },
                    onDriveNow = { vm.launchQuickRace() }
                )
                AppTab.MAPS -> MapsAndLevelsScreen(
                    selectedMapId = selectedMapId,
                    selectedMode = selectedMode,
                    selectedLaps = selectedLaps,
                    completedLevels = profile.completedLevels,
                    onSelectMap = { vm.setSelectedMap(it) },
                    onSelectMode = { vm.setSelectedMode(it) },
                    onSelectLaps = { vm.setSelectedLaps(it) },
                    onLaunchTrack = { track -> vm.launchQuickRace(mapId = track.id) },
                    onLaunchLevel = { level -> vm.launchQuickRace(level = level) }
                )
                AppTab.ONLINE -> MultiplayerScreen(
                    currentUserId = currentUserId,
                    selectedMapId = selectedMapId,
                    selectedMode = selectedMode,
                    selectedLaps = selectedLaps,
                    waitingRoomsState = roomsState,
                    activeRoom = activeRoom,
                    roomRacers = roomRacers,
                    onCreateRoom = { vm.createMultiplayerRoom(selectedMapId, selectedMode, selectedLaps) },
                    onJoinRoom = { code -> vm.joinMultiplayerRoom(code) },
                    onStartRoom = { vm.startMultiplayerRoom() },
                    onLeaveRoom = { vm.leaveRoom() }
                )
                AppTab.BOARD -> LeaderboardScreen(state = leaderboardState)
            }
        }
    }
}
