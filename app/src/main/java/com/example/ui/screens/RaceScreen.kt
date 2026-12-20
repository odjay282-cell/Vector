package com.example.ui.screens

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.CameraMode
import com.example.data.CarCatalog
import com.example.data.GameMode
import com.example.data.RacerState
import com.example.data.TrackCatalog
import com.example.data.TransmissionMode
import com.example.engine.CarRenderer
import com.example.game.DrivingInputs
import com.example.game.EngineAudioSynth
import com.example.game.HudSnapshot
import com.example.game.RaceConfig
import com.example.game.VehicleSimulation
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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RaceScreen(
    config: RaceConfig,
    currentUserId: String,
    remoteRacers: List<RacerState>,
    initialCamera: CameraMode,
    onCameraChanged: (CameraMode) -> Unit,
    onTelemetry: (HudSnapshot) -> Unit,
    onRaceFinished: (HudSnapshot, Double) -> Unit,
    onExit: () -> Unit
) {
    BackHandler { onExit() }
    val haptic = LocalHapticFeedback.current

    val carSpec = remember(config.carId) { CarCatalog.byId(config.carId) }
    val trackSpec = remember(config.mapId) { TrackCatalog.byId(config.mapId) }
    val sim = remember(config) {
        VehicleSimulation(config, carSpec, trackSpec).apply {
            cameraMode = initialCamera
        }
    }
    val audio = remember { EngineAudioSynth() }
    val renderer = remember(config) {
        CarRenderer(garageMode = false).apply {
            setTrack(trackSpec)
            cameraMode = initialCamera
        }
    }

    var hud by remember { mutableStateOf(HudSnapshot(totalLaps = config.laps, maxGear = carSpec.gearRatios.size, maxRpm = carSpec.maxRpm, redlineRpm = carSpec.redlineRpm)) }
    var cameraMode by remember { mutableStateOf(initialCamera) }
    var transMode by remember { mutableStateOf(config.transmissionMode) }
    var headlights by remember { mutableStateOf(trackSpec.nightLights) }
    var muted by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var useWheel by remember { mutableStateOf(true) }
    var showHGate by remember { mutableStateOf(false) }
    var lastGearEvent by remember { mutableIntStateOf(0) }
    var finishReported by remember { mutableStateOf(false) }

    // Live control inputs
    var steerInput by remember { mutableFloatStateOf(0f) }
    var gasPressed by remember { mutableStateOf(false) }
    var brakePressed by remember { mutableStateOf(false) }
    var handbrakePressed by remember { mutableStateOf(false) }
    var nitroPressed by remember { mutableStateOf(false) }
    var hornPressed by remember { mutableStateOf(false) }

    LaunchedEffect(remoteRacers, currentUserId) {
        sim.setRemoteRacers(remoteRacers, currentUserId)
    }

    DisposableEffect(Unit) {
        audio.start()
        onDispose {
            audio.stop()
        }
    }

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    DisposableEffect(Unit) {
        onDispose { glViewRef?.onPause() }
    }

    // Bind simulation step into GL render thread tick
    renderer.onFrameTick = { dt ->
        if (!paused) {
            sim.cameraMode = cameraMode
            sim.headlightsOn = headlights
            sim.transmissionMode = transMode
            val inputs = DrivingInputs(
                steer = steerInput,
                throttle = if (gasPressed) 1f else 0f,
                brake = if (brakePressed) 1f else 0f,
                handbrake = handbrakePressed,
                nitro = nitroPressed,
                horn = hornPressed
            )
            val (nextHud, renderCars) = sim.step(dt, inputs)
            renderer.cameraMode = cameraMode
            renderer.playerSpeedKmh = nextHud.speedKmh.toFloat()
            renderer.activeCars = renderCars

            audio.rpmFraction = nextHud.rpm.toFloat() / nextHud.maxRpm.coerceAtLeast(1)
            audio.throttle = if (gasPressed) 1f else 0f
            audio.drifting = nextHud.drifting
            audio.hornPressed = hornPressed
            audio.muted = muted

            hud = nextHud
            if (config.roomId != null) {
                onTelemetry(nextHud)
            }
        }
    }

    LaunchedEffect(hud.gearShiftEvent) {
        if (hud.gearShiftEvent != lastGearEvent) {
            lastGearEvent = hud.gearShiftEvent
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    LaunchedEffect(hud.finished) {
        if (hud.finished && !finishReported) {
            finishReported = true
            onRaceFinished(hud, sim.getDistanceKm())
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        // Full-bleed 3D OpenGL Viewport (drag on screen in ORBIT camera!)
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glViewRef = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(cameraMode) {
                    if (cameraMode == CameraMode.ORBIT) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            renderer.orbitOffsetYawDeg -= dragAmount.x * 0.45f
                            renderer.orbitOffsetPitchDeg = (renderer.orbitOffsetPitchDeg + dragAmount.y * 0.25f).coerceIn(8f, 68f)
                        }
                    }
                }
        )

        // TOP TELEMETRY & UTILITY BAR
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Race Stats Pill
                Surface(
                    color = ObsidianBg.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (config.gameMode == GameMode.RACE) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("POS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text("${hud.position}/${hud.totalRacers}", style = MaterialTheme.typography.titleMedium, color = PodiumAmber)
                            }
                        }
                        if (config.gameMode != GameMode.FREE_ROAM) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("LAP", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text("${hud.lap}/${hud.totalLaps}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (config.gameMode == GameMode.DRIFT) "DRIFT" else "TIME", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                text = if (config.gameMode == GameMode.DRIFT) "${hud.driftScore}" else formatRaceTime(hud.raceTimeMs),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (config.gameMode == GameMode.DRIFT) RacingRed else ApexCyan
                            )
                        }
                    }
                }

                // Utility Icons (Camera, Lights, Audio, Pause)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(1.dp, ApexCyan.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val next = cameraMode.next()
                                cameraMode = next
                                renderer.cameraMode = next
                                onCameraChanged(next)
                            }
                            .testTag("camera_switch_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = "Switch camera", tint = ApexCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(cameraMode.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = ApexCyan)
                        }
                    }
                    IconButton(
                        onClick = { headlights = !headlights },
                        modifier = Modifier.background(ObsidianBg.copy(alpha = 0.65f), CircleShape)
                    ) {
                        Icon(Icons.Filled.LightMode, contentDescription = "Toggle headlights", tint = if (headlights) PodiumAmber else TextSecondary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { muted = !muted },
                        modifier = Modifier.background(ObsidianBg.copy(alpha = 0.65f), CircleShape)
                    ) {
                        Icon(if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Toggle sound", tint = if (muted) TextSecondary else ApexCyan, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { paused = !paused },
                        modifier = Modifier
                            .background(ObsidianBg.copy(alpha = 0.65f), CircleShape)
                            .testTag("pause_button")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = TextPrimary, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Center Digital Tachometer + Speedometer + Gear Cluster
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                val rpmFrac = (hud.rpm.toFloat() / hud.maxRpm.coerceAtLeast(1)).coerceIn(0f, 1f)
                val barColor = when {
                    rpmFrac > 0.88f -> RacingRed
                    rpmFrac > 0.72f -> PodiumAmber
                    else -> ApexCyan
                }
                Row(
                    modifier = Modifier
                        .background(ObsidianBg.copy(alpha = 0.74f), RoundedCornerShape(16.dp))
                        .border(1.dp, barColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${hud.speedKmh}",
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp),
                            color = TextPrimary
                        )
                        Text("KM/H", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(barColor.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                            .border(1.5.dp, barColor, RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showHGate = !showHGate }
                            .testTag("gear_indicator_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = gearLabel(hud.gear),
                            style = MaterialTheme.typography.headlineMedium,
                            color = barColor
                        )
                    }
                    Column(horizontalAlignment = Alignment.Start, modifier = Modifier.width(68.dp)) {
                        Text("${hud.rpm} RPM", style = MaterialTheme.typography.labelSmall, color = barColor)
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(HairlineBorder, RoundedCornerShape(3.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(rpmFrac)
                                    .height(6.dp)
                                    .background(barColor, RoundedCornerShape(3.dp))
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(transMode.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                if (hud.currentDriftCombo > 25) {
                    Text(
                        text = "DRIFT +${hud.currentDriftCombo}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PodiumAmber,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Expandable H-PATTERN MANUAL GEAR GATE OVERLAY
        if (showHGate) {
            Surface(
                color = ObsidianBg.copy(alpha = 0.92f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .border(1.dp, ApexCyan.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("GEARBOX", style = MaterialTheme.typography.labelLarge, color = ApexCyan)
                        IconButton(onClick = { showHGate = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close gearbox", tint = TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    // Auto/Manual toggle
                    Surface(
                        color = SlateCardHigh,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                transMode = if (transMode == TransmissionMode.MANUAL) TransmissionMode.AUTO else TransmissionMode.MANUAL
                            }
                    ) {
                        Text(
                            text = if (transMode == TransmissionMode.MANUAL) "MANUAL MODE" else "AUTO MODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = PitEmerald,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    val allGears = listOf(-1, 0) + (1..carSpec.gearRatios.size).toList()
                    allGears.chunked(3).forEach { rowGears ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowGears.forEach { g ->
                                val active = hud.gear == g
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(if (active) ApexCyan else SlateCard, RoundedCornerShape(10.dp))
                                        .border(1.dp, if (active) ApexCyan else HairlineBorder, RoundedCornerShape(10.dp))
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            transMode = TransmissionMode.MANUAL
                                            sim.setGear(g)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = gearLabel(g),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (active) ObsidianBg else TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // BOTTOM DRIVING CONTROLS (Steering Wheel / Arrows LEFT + Pedals & Shifter RIGHT)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // LEFT: Steering Wheel OR Arrow Steering
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .border(1.dp, HairlineBorder, RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .clickable { useWheel = !useWheel }
                            .testTag("toggle_steering_mode")
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Tune, contentDescription = null, tint = ApexCyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (useWheel) "WHEEL" else "ARROWS", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                    Surface(
                        color = if (hornPressed) PodiumAmber else ObsidianBg.copy(alpha = 0.72f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(48.dp)
                            .border(1.dp, PodiumAmber.copy(alpha = 0.6f), CircleShape)
                            .pointerInteropFilter { ev ->
                                hornPressed = ev.action != MotionEvent.ACTION_UP && ev.action != MotionEvent.ACTION_CANCEL
                                true
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = "Horn", tint = if (hornPressed) ObsidianBg else PodiumAmber, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                if (useWheel) {
                    SteeringWheelControl(
                        steerValue = steerInput,
                        onSteerChange = { steerInput = it }
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ArrowSteerButton("◀", onPress = { steerInput = if (it) -1f else 0f })
                        ArrowSteerButton("▶", onPress = { steerInput = if (it) 1f else 0f })
                    }
                }
            }

            // RIGHT: Gear Paddles + Nitro + Handbrake + Brake + Gas Pedals
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Quick Gear Paddles + Nitro + Handbrake
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Gear Down
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .size(48.dp)
                            .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                transMode = TransmissionMode.MANUAL
                                sim.shiftDown()
                            }
                            .testTag("gear_down_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.ArrowDropDown, contentDescription = "Shift down", tint = TextPrimary, modifier = Modifier.size(30.dp))
                        }
                    }
                    // Gear Up
                    Surface(
                        color = ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .size(48.dp)
                            .border(1.dp, ApexCyan, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                transMode = TransmissionMode.MANUAL
                                sim.shiftUp()
                            }
                            .testTag("gear_up_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.ArrowDropUp, contentDescription = "Shift up", tint = ApexCyan, modifier = Modifier.size(30.dp))
                        }
                    }
                    // Nitro Boost
                    Surface(
                        color = if (nitroPressed) ApexCyan else ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .width(68.dp)
                            .border(1.dp, ApexCyan, RoundedCornerShape(12.dp))
                            .pointerInteropFilter { ev ->
                                nitroPressed = ev.action != MotionEvent.ACTION_UP && ev.action != MotionEvent.ACTION_CANCEL
                                true
                            }
                            .testTag("nitro_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = "Nitro", tint = if (nitroPressed) ObsidianBg else ApexCyan, modifier = Modifier.size(18.dp))
                            Text("${(hud.nitroPercent * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = if (nitroPressed) ObsidianBg else ApexCyan)
                        }
                    }
                }

                // Handbrake + Brake + Gas
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    // Handbrake / Drift
                    Surface(
                        color = if (handbrakePressed) PodiumAmber else ObsidianBg.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(56.dp)
                            .height(68.dp)
                            .border(1.5.dp, PodiumAmber, RoundedCornerShape(14.dp))
                            .pointerInteropFilter { ev ->
                                handbrakePressed = ev.action != MotionEvent.ACTION_UP && ev.action != MotionEvent.ACTION_CANCEL
                                true
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("DRIFT", style = MaterialTheme.typography.labelSmall, color = if (handbrakePressed) ObsidianBg else PodiumAmber)
                        }
                    }
                    // Brake Pedal
                    Surface(
                        color = if (brakePressed) RacingRed else ObsidianBg.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .width(68.dp)
                            .height(82.dp)
                            .border(2.dp, RacingRed, RoundedCornerShape(16.dp))
                            .pointerInteropFilter { ev ->
                                brakePressed = ev.action != MotionEvent.ACTION_UP && ev.action != MotionEvent.ACTION_CANCEL
                                true
                            }
                            .testTag("brake_pedal")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("BRAKE", style = MaterialTheme.typography.labelLarge, color = if (brakePressed) ObsidianBg else RacingRed)
                        }
                    }
                    // Gas Pedal
                    Surface(
                        color = if (gasPressed) PitEmerald else ObsidianBg.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .width(74.dp)
                            .height(106.dp)
                            .border(2.dp, PitEmerald, RoundedCornerShape(16.dp))
                            .pointerInteropFilter { ev ->
                                gasPressed = ev.action != MotionEvent.ACTION_UP && ev.action != MotionEvent.ACTION_CANCEL
                                true
                            }
                            .testTag("gas_pedal")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("GAS", style = MaterialTheme.typography.titleMedium, color = if (gasPressed) ObsidianBg else PitEmerald)
                        }
                    }
                }
            }
        }

        // PAUSE OVERLAY
        if (paused && !hud.finished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .padding(24.dp)
                        .border(1.dp, ApexCyan.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).width(260.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("PAUSED", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                        Text("${carSpec.name} • ${trackSpec.name}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        Button(
                            onClick = { paused = false },
                            colors = ButtonDefaults.buttonColors(containerColor = ApexCyan, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("RESUME", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                sim.reset()
                                finishReported = false
                                paused = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("RESTART")
                        }
                        OutlinedButton(
                            onClick = onExit,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("EXIT TO MENU", color = RacingRed)
                        }
                    }
                }
            }
        }

        // FINISH PODIUM OVERLAY
        if (hud.finished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .padding(24.dp)
                        .border(1.5.dp, PodiumAmber, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(26.dp).width(300.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (config.gameMode == GameMode.RACE) "FINISHED P${hud.position}" else "RUN COMPLETE",
                            style = MaterialTheme.typography.headlineLarge,
                            color = PodiumAmber
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (i in 1..3) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = if (i <= hud.starsEarned) PodiumAmber else HairlineBorder,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            FinishStat("TIME", formatRaceTime(hud.raceTimeMs), ApexCyan)
                            FinishStat("TOP", "${hud.topSpeedKmh} km/h", PitEmerald)
                            FinishStat("DRIFT", "${hud.driftScore}", RacingRed)
                        }
                        Surface(
                            color = PodiumAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = "+${hud.earnedCredits} CR REWARD",
                                style = MaterialTheme.typography.titleMedium,
                                color = PodiumAmber,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        Button(
                            onClick = {
                                sim.reset()
                                finishReported = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ApexCyan, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("RACE AGAIN", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = onExit,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("BACK TO GARAGE")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinishStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ArrowSteerButton(symbol: String, onPress: (Boolean) -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        color = if (pressed) ApexCyan else ObsidianBg.copy(alpha = 0.80f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .size(74.dp)
            .border(2.dp, ApexCyan, RoundedCornerShape(16.dp))
            .pointerInteropFilter { ev ->
                val down = ev.action != MotionEvent.ACTION_UP && ev.action != MotionEvent.ACTION_CANCEL
                pressed = down
                onPress(down)
                true
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, fontSize = 26.sp, color = if (pressed) ObsidianBg else ApexCyan)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SteeringWheelControl(
    steerValue: Float,
    onSteerChange: (Float) -> Unit
) {
    val wheelAngleDeg = steerValue * 110f
    var wheelWidthPx by remember { mutableFloatStateOf(320f) }
    Box(
        modifier = Modifier
            .size(136.dp)
            .onSizeChanged { wheelWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInteropFilter { ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                        val norm = ((ev.x / wheelWidthPx) - 0.5f) * 2.2f
                        onSteerChange(norm.coerceIn(-1f, 1f))
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        onSteerChange(0f)
                    }
                }
                true
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension * 0.44f
            // Semi-transparent backing ring
            drawCircle(color = ObsidianBg.copy(alpha = 0.55f), radius = r + 6.dp.toPx(), center = c)
            // Outer leather rim
            drawCircle(color = Color(0xFF1F2736), radius = r, center = c, style = Stroke(width = 14.dp.toPx()))
            drawCircle(color = ApexCyan.copy(alpha = 0.65f), radius = r + 6.dp.toPx(), center = c, style = Stroke(width = 1.5.dp.toPx()))

            val rad = Math.toRadians(wheelAngleDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()

            // 3 Sport spokes rotating with wheelAngleDeg
            val spokeLeft = Offset(c.x - cosA * r * 0.9f, c.y - sinA * r * 0.9f)
            val spokeRight = Offset(c.x + cosA * r * 0.9f, c.y + sinA * r * 0.9f)
            val spokeBottom = Offset(c.x - sinA * r * 0.9f, c.y + cosA * r * 0.9f)
            drawLine(color = Color(0xFFB5C2D6), start = c, end = spokeLeft, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(color = Color(0xFFB5C2D6), start = c, end = spokeRight, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)
            drawLine(color = Color(0xFFB5C2D6), start = c, end = spokeBottom, strokeWidth = 8.dp.toPx(), cap = StrokeCap.Round)

            // Red 12-o'clock centering stripe
            val topX = c.x + sinA * r
            val topY = c.y - cosA * r
            drawCircle(color = RacingRed, radius = 6.dp.toPx(), center = Offset(topX, topY))

            // Center hub airbag badge
            drawCircle(color = Color(0xFF111827), radius = r * 0.30f, center = c)
            drawCircle(color = ApexCyan, radius = r * 0.30f, center = c, style = Stroke(width = 2.dp.toPx()))
        }
    }
}

private fun gearLabel(gear: Int): String = when (gear) {
    -1 -> "R"
    0 -> "N"
    else -> gear.toString()
}
