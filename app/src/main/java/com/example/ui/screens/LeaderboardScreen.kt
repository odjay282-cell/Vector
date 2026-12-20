package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.LeaderboardEntry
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
fun LeaderboardScreen(state: UiState<List<LeaderboardEntry>>) {
    var filterMap by remember { mutableStateOf("ALL") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("GLOBAL LEADERBOARD", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
            Text("Fastest verified laps across all circuits", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterMap == "ALL",
                        onClick = { filterMap = "ALL" },
                        label = { Text("All Maps") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexCyan,
                            selectedLabelColor = ObsidianBg
                        )
                    )
                }
                items(TrackCatalog.all) { track ->
                    FilterChip(
                        selected = filterMap == track.id,
                        onClick = { filterMap = track.id },
                        label = { Text(track.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ApexCyan,
                            selectedLabelColor = ObsidianBg
                        )
                    )
                }
            }
        }

        when (state) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = ApexCyan)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(state.message, color = RacingRed, style = MaterialTheme.typography.bodyLarge)
                }
            }
            is UiState.Success -> {
                val filtered = state.data.filter { filterMap == "ALL" || it.mapId == filterMap }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(8.dp))
                            Text("No lap records yet", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text("Complete a race or time attack to claim P1!", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(filtered, key = { idx, e -> e.id.ifEmpty { "$idx" } }) { index, entry ->
                            val rankColor = when (index) {
                                0 -> PodiumAmber
                                1 -> TextPrimary
                                2 -> PitEmerald
                                else -> TextSecondary
                            }
                            Surface(
                                color = SlateCard,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (index == 0) PodiumAmber.copy(alpha = 0.5f) else HairlineBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "#${index + 1}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = rankColor,
                                        modifier = Modifier.width(38.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            text = "${entry.carName}  •  ${TrackCatalog.byId(entry.mapId).name}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextSecondary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatRaceTime(entry.lapTimeMs),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = ApexCyan
                                        )
                                        Text(
                                            text = "${entry.topSpeedKmh} km/h",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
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
}

fun formatRaceTime(ms: Long): String {
    if (ms <= 0L) return "--:--.--"
    val mins = ms / 60000L
    val secs = (ms % 60000L) / 1000L
    val hundredths = (ms % 1000L) / 10L
    return "%02d:%02d.%02d".format(mins, secs, hundredths)
}
