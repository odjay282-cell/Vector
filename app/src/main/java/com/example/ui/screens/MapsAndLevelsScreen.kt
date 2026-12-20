package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GameMode
import com.example.data.LevelCatalog
import com.example.data.LevelSpec
import com.example.data.TrackCatalog
import com.example.data.TrackSpec
import com.example.ui.theme.ApexCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PitEmerald
import com.example.ui.theme.PodiumAmber
import com.example.ui.theme.SlateCard
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MapsAndLevelsScreen(
    selectedMapId: String,
    selectedMode: GameMode,
    selectedLaps: Int,
    completedLevels: Long,
    onSelectMap: (String) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onSelectLaps: (Int) -> Unit,
    onLaunchTrack: (TrackSpec) -> Unit,
    onLaunchLevel: (LevelSpec) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        TabRow(
            selectedTabIndex = tab,
            containerColor = ObsidianBg,
            contentColor = ApexCyan
        ) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("MAPS & MODES", style = MaterialTheme.typography.labelLarge) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("CAREER LEVELS", style = MaterialTheme.typography.labelLarge) })
        }

        if (tab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SELECT MODE", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(GameMode.entries) { mode ->
                                FilterChip(
                                    selected = selectedMode == mode,
                                    onClick = { onSelectMode(mode) },
                                    label = { Text(mode.title, style = MaterialTheme.typography.labelLarge) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ApexCyan,
                                        selectedLabelColor = ObsidianBg
                                    )
                                )
                            }
                        }
                        if (selectedMode != GameMode.FREE_ROAM) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("LAPS:", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                listOf(1, 2, 3, 5).forEach { l ->
                                    FilterChip(
                                        selected = selectedLaps == l,
                                        onClick = { onSelectLaps(l) },
                                        label = { Text("$l") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = PodiumAmber,
                                            selectedLabelColor = ObsidianBg
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                items(TrackCatalog.all) { track ->
                    val isSelected = track.id == selectedMapId
                    TrackCard(
                        track = track,
                        isSelected = isSelected,
                        onSelect = { onSelectMap(track.id) },
                        onRace = {
                            onSelectMap(track.id)
                            onLaunchTrack(track)
                        }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(LevelCatalog.all) { level ->
                    val done = level.index.toLong() <= completedLevels
                    val track = TrackCatalog.byId(level.mapId)
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (done) PitEmerald.copy(alpha = 0.5f) else HairlineBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onLaunchLevel(level) }
                            .testTag("level_card_${level.index}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .background(
                                        if (done) PitEmerald.copy(alpha = 0.2f) else ApexCyan.copy(alpha = 0.16f),
                                        RoundedCornerShape(12.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (done) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Completed", tint = PitEmerald)
                                } else {
                                    Text("${level.index}", style = MaterialTheme.typography.titleLarge, color = ApexCyan)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(level.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${track.name}  •  ${level.gameMode.title}  •  ${level.laps} Lap(s)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = PodiumAmber, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Reward: ${level.rewardCredits} CR",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PodiumAmber
                                    )
                                }
                            }
                            Button(
                                onClick = { onLaunchLevel(level) },
                                colors = ButtonDefaults.buttonColors(containerColor = ApexCyan, contentColor = ObsidianBg),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("PLAY", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackCard(
    track: TrackSpec,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onRace: () -> Unit
) {
    val previewRes = when (track.id) {
        "coastal" -> R.drawable.img_map_coastal_1797747626976
        "city_night" -> R.drawable.img_map_city_night_1797747628088
        "mountain" -> R.drawable.img_map_mountain_1797747627846
        else -> null
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) ApexCyan else HairlineBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onSelect)
    ) {
        if (previewRes != null) {
            Image(
                painter = painterResource(id = previewRes),
                contentDescription = track.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(track.skyTopColor),
                                Color(track.skyHorizonColor),
                                Color(track.groundColor)
                            )
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to ObsidianBg.copy(alpha = 0.90f),
                        0.65f to ObsidianBg.copy(alpha = 0.55f),
                        1f to ObsidianBg.copy(alpha = 0.20f)
                    )
                )
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.difficulty.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ApexCyan
                )
                Text(track.name, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text(
                    text = "${track.region}  •  ${track.lapLengthKm} km",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
            Button(
                onClick = onRace,
                colors = ButtonDefaults.buttonColors(containerColor = ApexCyan, contentColor = ObsidianBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("RACE", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
