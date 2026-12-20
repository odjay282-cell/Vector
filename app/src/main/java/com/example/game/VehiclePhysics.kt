package com.example.game

import com.example.data.CameraMode
import com.example.data.CarCatalog
import com.example.data.CarSpec
import com.example.data.GameMode
import com.example.data.LevelSpec
import com.example.data.RacerState
import com.example.data.TrackSpec
import com.example.data.TransmissionMode
import com.example.engine.RenderCarInstance
import com.example.engine.TrackSpline
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class RaceConfig(
    val mapId: String,
    val gameMode: GameMode,
    val laps: Int,
    val carId: String,
    val carColorHex: String,
    val transmissionMode: TransmissionMode,
    val level: LevelSpec? = null,
    val roomId: String? = null,
    val roomCode: String? = null,
    val aiDifficulty: Float = 0.74f
)

data class DrivingInputs(
    val steer: Float = 0f,       // -1 left .. +1 right
    val throttle: Float = 0f,    // 0..1
    val brake: Float = 0f,       // 0..1
    val handbrake: Boolean = false,
    val nitro: Boolean = false,
    val horn: Boolean = false
)

data class HudSnapshot(
    val speedKmh: Int = 0,
    val topSpeedKmh: Int = 0,
    val rpm: Int = 900,
    val maxRpm: Int = 7000,
    val redlineRpm: Int = 6500,
    val gear: Int = 1, // -1 R, 0 N, 1..N
    val maxGear: Int = 6,
    val nitroPercent: Float = 1f,
    val steerAngleDeg: Float = 0f,
    val lap: Int = 1,
    val totalLaps: Int = 2,
    val position: Int = 1,
    val totalRacers: Int = 4,
    val raceTimeMs: Long = 0L,
    val bestLapMs: Long = 0L,
    val driftScore: Int = 0,
    val currentDriftCombo: Int = 0,
    val drifting: Boolean = false,
    val offTrack: Boolean = false,
    val finished: Boolean = false,
    val earnedCredits: Int = 0,
    val starsEarned: Int = 0,
    val posX: Float = 0f,
    val posZ: Float = 0f,
    val headingDeg: Float = 0f,
    val progress: Float = 0f,
    val gearShiftEvent: Int = 0,
    val curbRumble: Boolean = false
)

private data class AiCarState(
    val carId: String,
    val colorHex: String,
    var t: Float,
    var laneOffset: Float,
    var speedMs: Float,
    var wheelSpin: Float,
    var lap: Int,
    val skill: Float
)

class VehicleSimulation(
    private val config: RaceConfig,
    val carSpec: CarSpec,
    val trackSpec: TrackSpec
) {
    val spline = TrackSpline(trackSpec)

    // Vehicle dynamic state
    var posX = 0f
    var posY = 0f
    var posZ = 0f
    var headingDeg = 0f
    private var vx = 0f
    private var vz = 0f
    private var steerAngle = 0f // -1..1 normalized
    var gear = 1 // -1 R, 0 N, 1..maxGear
        private set
    var rpm = 900f
    private var wheelSpinDeg = 0f
    private var gearShiftTiltDeg = 0f
    private var gearShiftEvent = 0

    var headlightsOn = trackSpec.nightLights
    var transmissionMode = config.transmissionMode
    var cameraMode: CameraMode = CameraMode.CHASE

    private var nitro = 100f
    private var topSpeedKmh = 0
    private var raceTimeMs = 0L
    private var currentLapStartMs = 0L
    private var bestLapMs = 0L
    private var lap = 1
    private var lastT = 0f
    private var lapProgress = 0f
    private var lastSampleHint = 0
    private var finished = false
    private var finishTimeMs = 0L
    private var driftScore = 0
    private var driftCombo = 0f
    private var distanceMeters = 0f

    private val aiRacers = mutableListOf<AiCarState>()
    @Volatile private var remoteRacers: List<RacerState> = emptyList()

    init {
        reset()
    }

    fun reset() {
        val start = spline.sampleAtT(0f)
        posX = start.x - start.nx * 2.2f
        posY = start.y
        posZ = start.z - start.nz * 2.2f
        headingDeg = spline.headingDegAt(0)
        vx = 0f; vz = 0f
        steerAngle = 0f
        gear = 1
        rpm = 950f
        wheelSpinDeg = 0f
        gearShiftTiltDeg = 0f
        nitro = 100f
        topSpeedKmh = 0
        raceTimeMs = 0L
        currentLapStartMs = 0L
        bestLapMs = 0L
        lap = 1
        lastT = 0f
        lapProgress = 0f
        lastSampleHint = 0
        finished = false
        finishTimeMs = 0L
        driftScore = 0
        driftCombo = 0f
        distanceMeters = 0f

        aiRacers.clear()
        if (config.gameMode == GameMode.RACE && config.roomId == null) {
            val aiPool = CarCatalog.all.filter { it.id != carSpec.id }.shuffled()
            val colors = listOf("#E52D3F", "#FFB020", "#00E5A0")
            for (i in 0 until 3) {
                val aiCar = aiPool[i % aiPool.size]
                aiRacers.add(
                    AiCarState(
                        carId = aiCar.id,
                        colorHex = colors[i % colors.size],
                        t = (0.008f + i * 0.006f),
                        laneOffset = (if (i % 2 == 0) 2.5f else -2.5f),
                        speedMs = 0f,
                        wheelSpin = 0f,
                        lap = 1,
                        skill = (config.aiDifficulty - 0.05f + i * 0.05f).coerceIn(0.5f, 1.02f)
                    )
                )
            }
        }
    }

    fun setRemoteRacers(list: List<RacerState>, currentUid: String) {
        remoteRacers = list.filter { it.userId != currentUid }
    }

    fun shiftUp() {
        val maxG = carSpec.gearRatios.size
        if (gear < maxG) {
            gear += 1
            gearShiftTiltDeg = -14f
            gearShiftEvent++
        }
    }

    fun shiftDown() {
        if (gear > -1) {
            gear -= 1
            gearShiftTiltDeg = 14f
            gearShiftEvent++
        }
    }

    fun setGear(targetGear: Int) {
        val clamped = targetGear.coerceIn(-1, carSpec.gearRatios.size)
        if (clamped != gear) {
            gearShiftTiltDeg = if (clamped > gear) -14f else 14f
            gear = clamped
            gearShiftEvent++
        }
    }

    fun step(dt: Float, input: DrivingInputs): Pair<HudSnapshot, List<RenderCarInstance>> {
        if (!finished) {
            raceTimeMs += (dt * 1000f).toLong()
        }

        // Smooth steering input & wheel return
        val steerRate = 6.5f
        steerAngle += (input.steer.coerceIn(-1f, 1f) - steerAngle) * (dt * steerRate).coerceAtMost(1f)
        gearShiftTiltDeg += (0f - gearShiftTiltDeg) * (dt * 8f).coerceAtMost(1f)

        val hRad = Math.toRadians(headingDeg.toDouble())
        val fx = sin(hRad).toFloat()
        val fz = cos(hRad).toFloat()
        val rx = fz
        val rz = -fx

        // Project velocity onto car forward/lateral axes
        var vForward = vx * fx + vz * fz
        var vLateral = vx * rx + vz * rz
        val speedMs = sqrt(vx * vx + vz * vz)
        val speedKmhAbs = speedMs * 3.6f

        val proj = spline.project(posX, posZ, lastSampleHint)
        lastSampleHint = proj.sampleIndex
        val absLat = abs(proj.lateralOffset)
        val onCurb = absLat > spline.roadHalfWidth - 0.5f && absLat <= spline.roadHalfWidth + 1.4f
        val offTrack = absLat > spline.roadHalfWidth + 1.2f

        val gripMult = trackSpec.surfaceGrip * carSpec.grip * (if (offTrack) 0.72f else 1f)
        val maxGear = carSpec.gearRatios.size
        val maxSpeedMs = carSpec.topSpeedKmh / 3.6f

        // Compute RPM from wheel speed + current gear ratio
        val gearRatio = when {
            gear == -1 -> 3.6f
            gear == 0 -> 0f
            else -> carSpec.gearRatios[(gear - 1).coerceIn(0, maxGear - 1)]
        }

        val targetRpm = if (gear == 0) {
            950f + input.throttle * (carSpec.maxRpm - 1200f)
        } else {
            val wheelRpm = (abs(vForward) / maxSpeedMs.coerceAtLeast(1f)) * (carSpec.maxRpm * 0.96f) * (gearRatio / carSpec.gearRatios.last())
            (920f + wheelRpm + input.throttle * 380f).coerceIn(850f, carSpec.maxRpm.toFloat())
        }
        rpm += (targetRpm - rpm) * (dt * 12f).coerceAtMost(1f)

        // Automatic transmission shifting logic
        if (transmissionMode == TransmissionMode.AUTO && gear >= 1) {
            if (rpm > carSpec.redlineRpm * 0.93f && gear < maxGear && input.throttle > 0.15f) {
                shiftUp()
            } else if (rpm < carSpec.maxRpm * 0.36f && gear > 1) {
                shiftDown()
            }
        }
        if (transmissionMode == TransmissionMode.AUTO && input.brake > 0.5f && abs(vForward) < 1.2f && input.throttle < 0.05f) {
            gear = -1
        } else if (transmissionMode == TransmissionMode.AUTO && input.throttle > 0.3f && gear == -1 && vForward >= -0.8f) {
            gear = 1
        }

        // Engine torque & acceleration
        val nitroActive = input.nitro && nitro > 2f && input.throttle > 0.05f
        if (nitroActive) {
            nitro = (nitro - dt * 28f).coerceAtLeast(0f)
        } else {
            nitro = (nitro + dt * 5.5f).coerceAtMost(100f)
        }

        val torqueFactor = when {
            gear == 0 -> 0f
            gear == -1 -> -0.58f
            else -> {
                val rpmNorm = (rpm / carSpec.redlineRpm).coerceIn(0.15f, 1.05f)
                val band = 1f - abs(rpmNorm - 0.72f) * 0.55f
                band * (gearRatio / 2.2f)
            }
        }

        val baseAccel = 14.5f * carSpec.accelerationPower * (if (nitroActive) 1.55f else 1f)
        if (!finished && gear != 0) {
            val revCutoff = if (rpm >= carSpec.maxRpm * 0.985f && gear > 0 && gear < maxGear) 0.18f else 1f
            vForward += input.throttle * baseAccel * torqueFactor * revCutoff * dt
        }

        // Braking & engine drag
        if (input.brake > 0.05f) {
            val decel = 26f * input.brake * gripMult.coerceAtLeast(0.7f)
            if (vForward > 0.4f) vForward = (vForward - decel * dt).coerceAtLeast(0f)
            else if (vForward < -0.4f) vForward = (vForward + decel * dt).coerceAtMost(0f)
            else vForward = 0f
        }
        val aeroDrag = (0.0022f * vForward * abs(vForward)) + (if (offTrack) 0.85f * vForward else 0.18f * vForward)
        vForward -= aeroDrag * dt

        // Clamp top speed for current gear ratio (realistic gear top-out!)
        val maxGearSpeedMs = if (gear >= 1) {
            val ratioFrac = carSpec.gearRatios.last() / gearRatio
            (maxSpeedMs * ratioFrac * (if (nitroActive) 1.12f else 1.0f)).coerceAtMost(maxSpeedMs * 1.15f)
        } else {
            16f
        }
        vForward = vForward.coerceIn(-16f, maxGearSpeedMs)

        // Steering yaw & lateral grip (realistic drifting!)
        val speedTurnFactor = (abs(vForward) / 9f).coerceIn(0f, 1f) * (1f - (speedKmhAbs / 440f).coerceIn(0f, 0.45f))
        val dirSign = if (vForward >= -0.2f) 1f else -1f
        val driftBoost = if (input.handbrake) 1.48f else 1f
        val yawRateDeg = steerAngle * 96f * speedTurnFactor * driftBoost * dirSign
        headingDeg += yawRateDeg * dt

        val lateralDamp = if (input.handbrake) {
            (1.6f / carSpec.driftFactor.coerceAtLeast(0.5f))
        } else {
            (6.8f * gripMult)
        }
        vLateral -= vLateral * (lateralDamp * dt).coerceAtMost(0.95f)

        // Handbrake slows forward speed mildly
        if (input.handbrake) {
            vForward *= (1f - dt * 0.45f)
        }

        // Convert back to world velocity
        val newHRad = Math.toRadians(headingDeg.toDouble())
        val nfx = sin(newHRad).toFloat()
        val nfz = cos(newHRad).toFloat()
        val nrx = nfz
        val nrz = -nfx
        vx = nfx * vForward + nrx * vLateral
        vz = nfz * vForward + nrz * vLateral

        posX += vx * dt
        posZ += vz * dt
        distanceMeters += abs(vForward) * dt

        // Soft guardrail boundary collision so players never leave the map!
        val maxLat = spline.roadHalfWidth + 1.9f
        val afterProj = spline.project(posX, posZ, lastSampleHint)
        posY += (afterProj.y - posY) * (dt * 14f).coerceAtMost(1f)
        if (abs(afterProj.lateralOffset) > maxLat) {
            val s = spline.samples[afterProj.sampleIndex]
            val clamped = afterProj.lateralOffset.coerceIn(-maxLat, maxLat)
            posX = s.x + s.nx * clamped
            posZ = s.z + s.nz * clamped
            vx *= 0.86f
            vz *= 0.86f
        }

        // Wheel spin visual
        wheelSpinDeg = (wheelSpinDeg + (vForward / 0.34f) * Math.toDegrees(dt.toDouble()).toFloat()) % 360f

        // Drift detection & scoring
        val slipDeg = if (speedMs > 5f) Math.toDegrees(atan2(abs(vLateral).toDouble(), abs(vForward).toDouble() + 0.1)).toFloat() else 0f
        val drifting = speedKmhAbs > 32f && (slipDeg > 13f || (input.handbrake && abs(steerAngle) > 0.25f))
        if (drifting && !finished) {
            val pts = (slipDeg * speedKmhAbs * 0.12f * dt).toFloat()
            driftCombo += pts
        } else if (driftCombo > 1f) {
            driftScore += driftCombo.toInt()
            driftCombo = 0f
        }

        // Track top speed
        val intSpeed = speedKmhAbs.toInt()
        if (intSpeed > topSpeedKmh) topSpeedKmh = intSpeed

        // Lap crossing detection
        val curT = afterProj.t
        if (lastT > 0.85f && curT < 0.15f) {
            val lapTime = raceTimeMs - currentLapStartMs
            if (lapTime > 4000L) {
                if (bestLapMs == 0L || lapTime < bestLapMs) bestLapMs = lapTime
                currentLapStartMs = raceTimeMs
                if (config.gameMode != GameMode.FREE_ROAM) {
                    if (lap >= config.laps && !finished) {
                        finished = true
                        finishTimeMs = raceTimeMs
                        if (driftCombo > 1f) {
                            driftScore += driftCombo.toInt()
                            driftCombo = 0f
                        }
                    } else {
                        lap += 1
                    }
                } else {
                    lap += 1
                }
            }
        }
        lastT = curT
        lapProgress = (lap - 1) + curT

        // Update AI racers
        val renderCars = ArrayList<RenderCarInstance>(1 + aiRacers.size + remoteRacers.size)
        val playerRender = RenderCarInstance(
            carId = carSpec.id,
            colorHex = config.carColorHex,
            x = posX, y = posY, z = posZ,
            headingDeg = headingDeg,
            steerDeg = steerAngle * 28f,
            wheelSpinDeg = wheelSpinDeg,
            gearShiftTiltDeg = gearShiftTiltDeg,
            braking = input.brake > 0.15f || input.handbrake,
            headlightsOn = headlightsOn,
            nitroActive = nitroActive,
            isPlayer = true
        )
        renderCars.add(playerRender)

        var playersAhead = 0
        for (ai in aiRacers) {
            val aiSpec = CarCatalog.byId(ai.carId)
            val targetMs = (aiSpec.topSpeedKmh / 3.6f) * ai.skill * 0.78f
            val accel = if (!finished) 12f else 6f
            ai.speedMs += (targetMs - ai.speedMs) * (dt * 0.9f)
            ai.speedMs = (ai.speedMs + accel * 0.02f * dt).coerceIn(10f, targetMs * 1.05f)
            val dtT = (ai.speedMs * dt) / spline.totalLength.coerceAtLeast(1f)
            val prevT = ai.t
            ai.t = (ai.t + dtT) % 1f
            if (prevT > 0.85f && ai.t < 0.15f) ai.lap += 1
            ai.wheelSpin = (ai.wheelSpin + (ai.speedMs / 0.34f) * Math.toDegrees(dt.toDouble()).toFloat()) % 360f

            val sample = spline.sampleAtT(ai.t)
            val ax = sample.x + sample.nx * ai.laneOffset
            val az = sample.z + sample.nz * ai.laneOffset
            val aHeading = Math.toDegrees(atan2(sample.tx.toDouble(), sample.tz.toDouble())).toFloat()
            val aiProgress = (ai.lap - 1) + ai.t
            if (aiProgress > lapProgress) playersAhead += 1

            renderCars.add(
                RenderCarInstance(
                    carId = ai.carId,
                    colorHex = ai.colorHex,
                    x = ax, y = sample.y, z = az,
                    headingDeg = aHeading,
                    steerDeg = 0f,
                    wheelSpinDeg = ai.wheelSpin,
                    gearShiftTiltDeg = 0f,
                    braking = false,
                    headlightsOn = trackSpec.nightLights,
                    nitroActive = false,
                    isPlayer = false
                )
            )
        }

        // Render live multiplayer opponents
        for (remote in remoteRacers) {
            if (remote.progress > lapProgress) playersAhead += 1
            val rProj = spline.project(remote.posX.toFloat(), remote.posZ.toFloat(), -1)
            renderCars.add(
                RenderCarInstance(
                    carId = remote.carId,
                    colorHex = remote.carColorHex,
                    x = remote.posX.toFloat(),
                    y = rProj.y,
                    z = remote.posZ.toFloat(),
                    headingDeg = remote.headingDeg.toFloat(),
                    steerDeg = 0f,
                    wheelSpinDeg = wheelSpinDeg,
                    gearShiftTiltDeg = 0f,
                    braking = false,
                    headlightsOn = trackSpec.nightLights,
                    nitroActive = false,
                    isPlayer = false
                )
            )
        }

        val totalRacers = 1 + aiRacers.size + remoteRacers.size
        val stars = if (finished) computeStars(playersAhead + 1) else 0
        val credits = if (finished) computeReward(playersAhead + 1, stars) else 0

        val hud = HudSnapshot(
            speedKmh = intSpeed,
            topSpeedKmh = topSpeedKmh,
            rpm = rpm.toInt(),
            maxRpm = carSpec.maxRpm,
            redlineRpm = carSpec.redlineRpm,
            gear = gear,
            maxGear = maxGear,
            nitroPercent = nitro / 100f,
            steerAngleDeg = steerAngle * 420f,
            lap = min(lap, config.laps),
            totalLaps = config.laps,
            position = playersAhead + 1,
            totalRacers = totalRacers,
            raceTimeMs = if (finished) finishTimeMs else raceTimeMs,
            bestLapMs = bestLapMs,
            driftScore = driftScore + driftCombo.toInt(),
            currentDriftCombo = driftCombo.toInt(),
            drifting = drifting,
            offTrack = offTrack,
            finished = finished,
            earnedCredits = credits,
            starsEarned = stars,
            posX = posX,
            posZ = posZ,
            headingDeg = headingDeg,
            progress = lapProgress,
            gearShiftEvent = gearShiftEvent,
            curbRumble = onCurb && speedKmhAbs > 20f
        )
        return hud to renderCars
    }

    fun getDistanceKm(): Double = distanceMeters / 1000.0

    private fun computeStars(position: Int): Int {
        val lvl = config.level
        return when {
            lvl != null && config.gameMode == GameMode.DRIFT -> when {
                driftScore >= lvl.targetDriftScore -> 3
                driftScore >= (lvl.targetDriftScore * 0.65f).toInt() -> 2
                else -> 1
            }
            lvl != null && config.gameMode == GameMode.TIME_ATTACK -> when {
                finishTimeMs <= lvl.targetTimeMs -> 3
                finishTimeMs <= (lvl.targetTimeMs * 1.18f).toLong() -> 2
                else -> 1
            }
            position == 1 -> 3
            position == 2 -> 2
            else -> 1
        }
    }

    private fun computeReward(position: Int, stars: Int): Int {
        val base = config.level?.rewardCredits ?: when (config.gameMode) {
            GameMode.RACE -> 3500
            GameMode.TIME_ATTACK -> 2800
            GameMode.DRIFT -> 3000
            GameMode.FREE_ROAM -> 0
        }
        val mult = when {
            position == 1 || stars == 3 -> 1.0f
            position == 2 || stars == 2 -> 0.72f
            else -> 0.45f
        }
        return (base * mult + driftScore * 0.25f).toInt()
    }
}
