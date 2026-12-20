package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CarCatalog
import com.example.data.GameMode
import com.example.data.RaceRoom
import com.example.data.RacerState
import com.example.data.TrackCatalog
import com.example.ui.theme.ApexCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PitEmerald
import com.example.ui.theme.PodiumAmber
import com.example.ui.theme.RacingRed
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.UiState

@Composable
fun MultiplayerScreen(
    currentUserId: String,
    selectedMapId: String,
    selectedMode: GameMode,
    selectedLaps: Int,
    waitingRoomsState: UiState<List<RaceRoom>>,
    activeRoom: RaceRoom?,
    roomRacers: List<RacerState>,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onStartRoom: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    var joinCode by remember { mutableStateOf("") }

    if (activeRoom != null) {
        val track = TrackCatalog.byId(activeRoom.mapId)
        val isHost = activeRoom.hostUserId == currentUserId
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = SlateCard,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ApexCyan.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("ROOM CODE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = activeRoom.roomCode,
                        style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 4.sp),
                        color = ApexCyan
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${track.name}  •  ${activeRoom.gameMode}  •  ${activeRoom.laps} Lap(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${activeRoom.memberUids.size} / ${activeRoom.maxPlayers} Drivers Connected",
                        style = MaterialTheme.typography.labelMedium,
                        color = PitEmerald
                    )
                }
            }

            Text("RACERS IN LOBBY", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(roomRacers, key = { it.userId }) { racer ->
                    val car = CarCatalog.byId(racer.carId)
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(ApexCyan.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = ApexCyan, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(racer.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(car.name, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                            }
                            if (racer.userId == activeRoom.hostUserId) {
                                Text("HOST", style = MaterialTheme.typography.labelSmall, color = PodiumAmber)
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onLeaveRoom,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(52.dp)
                ) {
                    Text("LEAVE", style = MaterialTheme.typography.labelLarge)
                }
                if (isHost) {
                    Button(
                        onClick = onStartRoom,
                        colors = ButtonDefaults.buttonColors(containerColor = ApexCyan, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.4f).height(52.dp).testTag("start_multiplayer_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("START RACE", style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.4f).height(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Waiting for host...", style = MaterialTheme.typography.labelLarge, color = PodiumAmber)
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("ONLINE MULTIPLAYER", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text(
                    text = "Real-time Firestore lobbies • Selected: ${TrackCatalog.byId(selectedMapId).name} (${selectedLaps}L)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        // Create Room Card
        item {
            Button(
                onClick = onCreateRoom,
                colors = ButtonDefaults.buttonColors(containerColor = ApexCyan, contentColor = ObsidianBg),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("create_room_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("CREATE LIVE ROOM (${selectedMode.title.uppercase()})", style = MaterialTheme.typography.titleMedium)
            }
        }

        // Join by Code
        item {
            Surface(
                color = SlateCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase().take(8) },
                        label = { Text("Room Code") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("room_code_input")
                    )
                    Button(
                        onClick = { if (joinCode.length >= 4) onJoinRoom(joinCode) },
                        enabled = joinCode.length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = PitEmerald, contentColor = ObsidianBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(52.dp).testTag("join_room_button")
                    ) {
                        Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JOIN", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item {
            Text("OPEN ROOMS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }

        when (waitingRoomsState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ApexCyan)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(waitingRoomsState.message, color = RacingRed, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is UiState.Success -> {
                val rooms = waitingRoomsState.data
                if (rooms.isEmpty()) {
                    item {
                        Surface(
                            color = SlateCard,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(40.dp))
                                Spacer(Modifier.height(8.dp))
                                Text("No open rooms yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("Tap Create Live Room and share the code to race!", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }
                } else {
                    items(rooms, key = { it.id }) { room ->
                        val track = TrackCatalog.byId(room.mapId)
                        Surface(
                            color = SlateCard,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onJoinRoom(room.roomCode) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${room.hostName}'s Room  •  ${room.roomCode}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("${track.name}  •  ${room.gameMode}  •  ${room.laps}L", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                Surface(
                                    color = ApexCyan.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = "${room.memberUids.size}/${room.maxPlayers}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ApexCyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
