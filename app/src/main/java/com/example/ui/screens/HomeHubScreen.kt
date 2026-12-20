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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CarCatalog
import com.example.data.GameMode
import com.example.data.PlayerProfile
import com.example.data.TrackCatalog
import com.example.ui.theme.ApexCyan
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PitEmerald
import com.example.ui.theme.PodiumAmber
import com.example.ui.theme.RacingRed
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateCardHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeHubScreen(
    profile: PlayerProfile,
    selectedMapId: String,
    onQuickDrive: (GameMode) -> Unit,
    onOpenGarage: () -> Unit,
    onOpenMaps: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onSignOut: () -> Unit
) {
    val activeCar = CarCatalog.byId(profile.selectedCarId)
    val activeTrack = TrackCatalog.byId(selectedMapId)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "APEX DRIVE",
                        style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 1.6.sp),
                        color = TextPrimary
                    )
                    Text(
                        text = "Welcome back, ${profile.displayName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(1.dp, PodiumAmber.copy(alpha = 0.5f), RoundedCornerShape(50))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                Icons.Filled.EmojiEvents,
                                contentDescription = "Credits",
                                tint = PodiumAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${profile.credits} CR",
                                style = MaterialTheme.typography.labelLarge,
                                color = PodiumAmber
                            )
                        }
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }

        // Hero Card with Quick Play
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, ApexCyan.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_garage_1797747627200),
                    contentDescription = "Featured car showroom",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to ObsidianBg.copy(alpha = 0.15f),
                                0.55f to ObsidianBg.copy(alpha = 0.72f),
                                1f to ObsidianBg.copy(alpha = 0.96f)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                        .background(ObsidianBg.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(PitEmerald)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${activeCar.carClass} CLASS  •  ${activeCar.horsepower} HP",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = activeCar.name.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${activeTrack.name}  •  ${activeCar.gearRatios.size}-Speed ${activeCar.drivetrain}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onQuickDrive(GameMode.RACE) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ApexCyan,
                                contentColor = ObsidianBg
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("quick_race_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("DRIVE NOW", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = onOpenGarage,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlateCardHigh,
                                contentColor = TextPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("open_garage_button")
                        ) {
                            Icon(Icons.Filled.DirectionsCar, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("3D GARAGE", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Player Telemetry Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChip("WINS", "${profile.totalWins}", ApexCyan, Modifier.weight(1f))
                StatChip("LEVELS", "${profile.completedLevels}/12", PodiumAmber, Modifier.weight(1f))
                StatChip("CARS", "${profile.unlockedCarIds.size}/6", PitEmerald, Modifier.weight(1f))
            }
        }

        // Game Modes Section
        item {
            Text(
                text = "GAME MODES",
                style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.2.sp),
                color = TextSecondary
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModeTile(
                    title = "Circuit Race",
                    subtitle = "vs 3 AI Cars",
                    icon = Icons.Filled.Flag,
                    accent = ApexCyan,
                    onClick = { onQuickDrive(GameMode.RACE) },
                    modifier = Modifier.weight(1f).testTag("mode_race_card")
                )
                ModeTile(
                    title = "Time Attack",
                    subtitle = "Chase Gold",
                    icon = Icons.Filled.Timer,
                    accent = PodiumAmber,
                    onClick = { onQuickDrive(GameMode.TIME_ATTACK) },
                    modifier = Modifier.weight(1f).testTag("mode_time_card")
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModeTile(
                    title = "Drift Zone",
                    subtitle = "Chain Combos",
                    icon = Icons.Filled.Whatshot,
                    accent = RacingRed,
                    onClick = { onQuickDrive(GameMode.DRIFT) },
                    modifier = Modifier.weight(1f).testTag("mode_drift_card")
                )
                ModeTile(
                    title = "Free Roam",
                    subtitle = "Cockpit & Gears",
                    icon = Icons.Filled.Speed,
                    accent = PitEmerald,
                    onClick = { onQuickDrive(GameMode.FREE_ROAM) },
                    modifier = Modifier.weight(1f).testTag("mode_freeroam_card")
                )
            }
        }

        // Online Multiplayer Banner
        item {
            Surface(
                color = SlateCard,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ApexCyan.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenMultiplayer)
                    .testTag("home_multiplayer_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(ApexCyan.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Groups,
                            contentDescription = null,
                            tint = ApexCyan,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ONLINE MULTIPLAYER",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Create or join live rooms with friends worldwide",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Open multiplayer",
                        tint = ApexCyan
                    )
                }
            }
        }

        // Maps & Career Shortcut
        item {
            Surface(
                color = SlateCard,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenMaps)
                    .testTag("home_maps_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(PodiumAmber.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Route,
                            contentDescription = null,
                            tint = PodiumAmber,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "6 MAPS & 12 LEVELS",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Coastal • City Night • Mountain • Desert • Circuit • Snow",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .background(SlateCard, RoundedCornerShape(14.dp))
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp)
    ) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = accent)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}

@Composable
private fun ModeTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}
