package com.example.ui.screens

import android.graphics.Color as AndroidColor
import android.opengl.GLSurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CarCatalog
import com.example.data.CarSpec
import com.example.data.PlayerProfile
import com.example.engine.CarRenderer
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
fun GarageScreen(
    profile: PlayerProfile,
    onSelectCar: (CarSpec) -> Unit,
    onSelectColor: (String) -> Unit,
    onDriveNow: () -> Unit
) {
    val context = LocalContext.current
    var previewCarId by remember(profile.selectedCarId) { mutableStateOf(profile.selectedCarId) }
    var interiorView by remember { mutableStateOf(false) }

    val previewCar = remember(previewCarId) { CarCatalog.byId(previewCarId) }
    val isUnlocked = previewCar.id in profile.unlockedCarIds
    val isSelected = previewCar.id == profile.selectedCarId
    val displayColor = if (isSelected) profile.carColorHex else previewCar.defaultColorHex

    val renderer = remember {
        CarRenderer(garageMode = true).apply {
            garageCarId = previewCarId
            garageCarColorHex = displayColor
        }
    }
    renderer.garageCarId = previewCarId
    renderer.garageCarColorHex = displayColor
    renderer.garageInteriorView = interiorView

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    DisposableEffect(Unit) {
        onDispose { glViewRef?.onPause() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .verticalScroll(rememberScrollState())
    ) {
        // Live Interactive 3D Car Showroom Viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(Color(0xFF0A101B))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        renderer.garageOrbitYawDeg -= dragAmount.x * 0.45f
                        renderer.garageOrbitPitchDeg = (renderer.garageOrbitPitchDeg + dragAmount.y * 0.25f).coerceIn(6f, 65f)
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    GLSurfaceView(ctx).apply {
                        setEGLContextClientVersion(2)
                        setRenderer(renderer)
                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                        glViewRef = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ObsidianBg.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(50))
                ) {
                    Text(
                        text = "${previewCar.brandTag}  •  CLASS ${previewCar.carClass}",
                        style = MaterialTheme.typography.labelLarge,
                        color = ApexCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                // Interior / Exterior toggle
                Surface(
                    color = if (interiorView) ApexCyan else ObsidianBg.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .border(1.dp, ApexCyan, RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            interiorView = !interiorView
                            renderer.garageOrbitYawDeg = if (interiorView) 0f else 38f
                        }
                        .testTag("garage_interior_toggle")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Videocam,
                            contentDescription = "Toggle interior camera",
                            tint = if (interiorView) ObsidianBg else ApexCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (interiorView) "EXTERIOR" else "INTERIOR",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (interiorView) ObsidianBg else ApexCyan
                        )
                    }
                }
            }

            Text(
                text = if (interiorView) "Drag to look around cockpit" else "Drag to rotate 360°",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 10.dp)
                    .background(ObsidianBg.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(previewCar.name, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text(previewCar.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, PodiumAmber.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                ) {
                    Text(
                        text = "${profile.credits} CR",
                        style = MaterialTheme.typography.labelLarge,
                        color = PodiumAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Paint Swatches
            if (isSelected) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("PAINT FINISH", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(CarCatalog.paintSwatches) { hex ->
                            val active = profile.carColorHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color(AndroidColor.parseColor(hex)))
                                    .border(
                                        width = if (active) 3.dp else 1.5.dp,
                                        color = if (active) ApexCyan else HairlineBorder,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectColor(hex) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = "Selected paint",
                                        tint = if (hex == "#F2F4F8" || hex == "#FFD12A") ObsidianBg else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Performance Spec Bars
            Surface(
                color = SlateCard,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpecBar("POWER", "${previewCar.horsepower} HP", previewCar.horsepower / 650f, ApexCyan)
                    SpecBar("TOP SPEED", "${previewCar.topSpeedKmh} KM/H", previewCar.topSpeedKmh / 350f, PodiumAmber)
                    SpecBar("ACCEL", "${previewCar.gearRatios.size} GEARS • ${previewCar.drivetrain}", (previewCar.accelerationPower / 1.45f).coerceIn(0f, 1f), PitEmerald)
                    SpecBar("GRIP", "${previewCar.weightKg} KG", (previewCar.grip / 1.25f).coerceIn(0f, 1f), RacingRed)
                }
            }

            // Primary Action Button
            Button(
                onClick = {
                    if (isSelected) onDriveNow() else onSelectCar(previewCar)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isSelected -> ApexCyan
                        isUnlocked -> PitEmerald
                        else -> PodiumAmber
                    },
                    contentColor = ObsidianBg
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("garage_action_button")
            ) {
                Icon(
                    imageVector = when {
                        isSelected -> Icons.Filled.PlayArrow
                        isUnlocked -> Icons.Filled.Check
                        else -> Icons.Filled.Lock
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isSelected -> "DRIVE ${previewCar.name.uppercase()}"
                        isUnlocked -> "EQUIP ${previewCar.name.uppercase()}"
                        else -> "UNLOCK FOR ${previewCar.priceCredits} CR"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // Car Roster Selector
            Text("ALL CARS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(CarCatalog.all) { car ->
                    val unlocked = car.id in profile.unlockedCarIds
                    val focused = car.id == previewCar.id
                    Surface(
                        color = if (focused) SlateCardHigh else SlateCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(152.dp)
                            .border(
                                width = if (focused) 2.dp else 1.dp,
                                color = if (focused) ApexCyan else HairlineBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { previewCarId = car.id }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(car.carClass, style = MaterialTheme.typography.labelLarge, color = ApexCyan)
                                if (!unlocked) {
                                    Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = PodiumAmber, modifier = Modifier.size(14.dp))
                                } else if (car.id == profile.selectedCarId) {
                                    Icon(Icons.Filled.Check, contentDescription = "Equipped", tint = PitEmerald, modifier = Modifier.size(15.dp))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(car.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
                            Text(
                                text = if (unlocked) "${car.horsepower} HP • ${car.drivetrain}" else "${car.priceCredits} CR",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (unlocked) TextSecondary else PodiumAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecBar(label: String, value: String, progress: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = HairlineBorder,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}
