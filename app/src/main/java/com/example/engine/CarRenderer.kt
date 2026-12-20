package com.example.engine

import android.graphics.Color
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.CameraMode
import com.example.data.CarCatalog
import com.example.data.CarSpec
import com.example.data.TrackCatalog
import com.example.data.TrackSpec
import java.util.concurrent.ConcurrentHashMap
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

data class RenderCarInstance(
    val carId: String,
    val colorHex: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val headingDeg: Float,
    val steerDeg: Float,
    val wheelSpinDeg: Float,
    val gearShiftTiltDeg: Float,
    val braking: Boolean,
    val headlightsOn: Boolean,
    val nitroActive: Boolean,
    val isPlayer: Boolean
)

class CarRenderer(
    private val garageMode: Boolean = false
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    private val carMeshes = ConcurrentHashMap<String, CarMeshBundle>()
    @Volatile private var worldMeshes: WorldMeshBundle? = null
    @Volatile private var activeTrackSpec: TrackSpec = TrackCatalog.all.first()
    @Volatile private var pendingTrackSpec: TrackSpec? = null
    @Volatile private var trackSpline: TrackSpline? = null

    @Volatile var garageCarId: String = "m5_cs"
    @Volatile var garageCarColorHex: String = "#1E5BFF"
    @Volatile var garageInteriorView: Boolean = false
    @Volatile var garageOrbitYawDeg: Float = 38f
    @Volatile var garageOrbitPitchDeg: Float = 16f
    @Volatile var garageZoom: Float = 1.0f

    @Volatile var cameraMode: CameraMode = CameraMode.CHASE
    @Volatile var playerSpeedKmh: Float = 0f
    @Volatile var orbitOffsetYawDeg: Float = 0f
    @Volatile var orbitOffsetPitchDeg: Float = 16f
    @Volatile var activeCars: List<RenderCarInstance> = emptyList()
    @Volatile var onFrameTick: ((Float) -> Unit)? = null

    private var viewportW = 1
    private var viewportH = 1
    private var lastFrameNs = System.nanoTime()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val partMatrix = FloatArray(16)

    // Smoothed chase camera
    private var camX = 0f
    private var camY = 4f
    private var camZ = -10f
    private var camInit = false

    fun setTrack(spec: TrackSpec) {
        if (activeTrackSpec.id == spec.id && worldMeshes != null) return
        pendingTrackSpec = spec
        activeTrackSpec = spec
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        shader.compile()
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        carMeshes.clear()
        worldMeshes = null
        pendingTrackSpec = activeTrackSpec
        camInit = false
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        if (!garageMode) {
            onFrameTick?.invoke(dt)
        } else if (!garageInteriorView) {
            garageOrbitYawDeg = (garageOrbitYawDeg + dt * 16f) % 360f
        }

        // Rebuild world meshes on GL thread if track changed
        val pending = pendingTrackSpec
        if (pending != null) {
            pendingTrackSpec = null
            val sp = TrackSpline(pending)
            trackSpline = sp
            worldMeshes = WorldMeshFactory.buildTrackWorld(sp)
            camInit = false
        }

        val track = activeTrackSpec
        val bgHex = if (garageMode) 0xFF0A101B.toInt() else track.skyHorizonColor.toInt()
        GLES20.glClearColor(
            Color.red(bgHex) / 255f,
            Color.green(bgHex) / 255f,
            Color.blue(bgHex) / 255f,
            1f
        )
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val cars = activeCars
        val player = cars.firstOrNull { it.isPlayer }

        // Camera & FOV computation
        val eye = FloatArray(3)
        val target = FloatArray(3)
        val fov: Float

        if (garageMode) {
            val spec = CarCatalog.byId(garageCarId)
            val bundle = getOrBuildCar(spec)
            if (garageInteriorView) {
                eye[0] = bundle.cockpitCamX
                eye[1] = bundle.cockpitCamY
                eye[2] = bundle.cockpitCamZ - 0.16f
                val yawR = Math.toRadians(garageOrbitYawDeg.toDouble())
                target[0] = eye[0] + (sin(yawR) * 2.2).toFloat()
                target[1] = eye[1] - 0.25f + (garageOrbitPitchDeg - 16f) * 0.02f
                target[2] = eye[2] + (cos(yawR) * 2.2).toFloat()
                fov = 66f
            } else {
                val dist = (6.6f / garageZoom.coerceIn(0.6f, 1.8f))
                val yawR = Math.toRadians(garageOrbitYawDeg.toDouble())
                val pitchR = Math.toRadians(garageOrbitPitchDeg.coerceIn(6f, 65f).toDouble())
                eye[0] = (sin(yawR) * cos(pitchR) * dist).toFloat()
                eye[1] = (sin(pitchR) * dist + 0.9f).toFloat()
                eye[2] = (cos(yawR) * cos(pitchR) * dist).toFloat()
                target[0] = 0f; target[1] = 0.72f; target[2] = 0f
                fov = 44f
            }
        } else if (player != null) {
            val pBundle = getOrBuildCar(CarCatalog.byId(player.carId))
            val hRad = Math.toRadians(player.headingDeg.toDouble())
            val fx = sin(hRad).toFloat()
            val fz = cos(hRad).toFloat()
            val rx = fz
            val rz = -fx
            val speedFrac = (playerSpeedKmh.coerceIn(0f, 330f) / 330f)

            when (cameraMode) {
                CameraMode.CHASE -> {
                    val dist = 7.4f + speedFrac * 1.4f
                    val desiredX = player.x - fx * dist
                    val desiredY = player.y + 2.85f + speedFrac * 0.3f
                    val desiredZ = player.z - fz * dist
                    if (!camInit) {
                        camX = desiredX; camY = desiredY; camZ = desiredZ; camInit = true
                    } else {
                        val k = (dt * 9.5f).coerceIn(0.05f, 1f)
                        camX += (desiredX - camX) * k
                        camY += (desiredY - camY) * k
                        camZ += (desiredZ - camZ) * k
                    }
                    eye[0] = camX; eye[1] = camY; eye[2] = camZ
                    target[0] = player.x + fx * 6f
                    target[1] = player.y + 1.05f
                    target[2] = player.z + fz * 6f
                    fov = 56f + speedFrac * 14f
                }
                CameraMode.COCKPIT -> {
                    val localX = pBundle.cockpitCamX
                    val localY = pBundle.cockpitCamY
                    val localZ = pBundle.cockpitCamZ
                    eye[0] = player.x + rx * localX + fx * localZ
                    eye[1] = player.y + localY
                    eye[2] = player.z + rz * localX + fz * localZ
                    target[0] = eye[0] + fx * 18f
                    target[1] = eye[1] - 0.5f
                    target[2] = eye[2] + fz * 18f
                    fov = 68f + speedFrac * 8f
                }
                CameraMode.HOOD -> {
                    eye[0] = player.x + fx * pBundle.hoodCamZ
                    eye[1] = player.y + pBundle.hoodCamY
                    eye[2] = player.z + fz * pBundle.hoodCamZ
                    target[0] = eye[0] + fx * 22f
                    target[1] = eye[1] - 0.4f
                    target[2] = eye[2] + fz * 22f
                    fov = 64f + speedFrac * 12f
                }
                CameraMode.ORBIT -> {
                    val yawR = Math.toRadians((player.headingDeg + 180f + orbitOffsetYawDeg).toDouble())
                    val pitchR = Math.toRadians(orbitOffsetPitchDeg.coerceIn(8f, 68f).toDouble())
                    val dist = 8.4f
                    eye[0] = player.x + (sin(yawR) * cos(pitchR) * dist).toFloat()
                    eye[1] = player.y + (sin(pitchR) * dist + 0.9f).toFloat()
                    eye[2] = player.z + (cos(yawR) * cos(pitchR) * dist).toFloat()
                    target[0] = player.x; target[1] = player.y + 0.9f; target[2] = player.z
                    fov = 52f
                }
                CameraMode.TOP -> {
                    eye[0] = player.x - fx * 3f
                    eye[1] = player.y + 28f + speedFrac * 10f
                    eye[2] = player.z - fz * 3f
                    target[0] = player.x + fx * 4f
                    target[1] = player.y
                    target[2] = player.z + fz * 4f
                    fov = 52f
                }
            }
        } else {
            eye[0] = 0f; eye[1] = 5f; eye[2] = -12f
            target[0] = 0f; target[1] = 1f; target[2] = 0f
            fov = 50f
        }

        Matrix.perspectiveM(projMatrix, 0, fov, aspect, 0.12f, 650f)
        Matrix.setLookAtM(viewMatrix, 0, eye[0], eye[1], eye[2], target[0], target[1], target[2], 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glUseProgram(shader.programId)
        GLES20.glUniformMatrix4fv(shader.uVPMatrix, 1, false, vpMatrix, 0)
        GLES20.glUniform3f(shader.uCameraPos, eye[0], eye[1], eye[2])

        if (garageMode) {
            GLES20.glUniform3f(shader.uSunDir, 0.45f, 0.85f, 0.65f)
            GLES20.glUniform3f(shader.uFogColor, 0.04f, 0.06f, 0.11f)
            GLES20.glUniform1f(shader.uFogDensity, 0.025f)
            GLES20.glUniform1f(shader.uAmbient, 0.48f)
        } else {
            val fc = track.fogColor.toInt()
            GLES20.glUniform3f(shader.uSunDir, track.sunDirX, track.sunDirY, track.sunDirZ)
            GLES20.glUniform3f(shader.uFogColor, Color.red(fc) / 255f, Color.green(fc) / 255f, Color.blue(fc) / 255f)
            GLES20.glUniform1f(shader.uFogDensity, if (track.nightLights) 0.0052f else 0.0028f)
            GLES20.glUniform1f(shader.uAmbient, track.ambientStrength)
        }

        Matrix.setIdentityM(modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(shader.uUsePaintOverride, 0f)

        val world = worldMeshes
        if (world != null) {
            if (garageMode) {
                GLES20.glUniform1f(shader.uEmissive, 0f)
                GLES20.glUniform1f(shader.uSpecular, 0.55f)
                world.garageFloor.draw(shader.aPosition, shader.aNormal, shader.aColor)
                GLES20.glUniform1f(shader.uEmissive, 0.9f)
                world.garageProps.draw(shader.aPosition, shader.aNormal, shader.aColor)
            } else {
                GLES20.glUniform1f(shader.uEmissive, 0f)
                GLES20.glUniform1f(shader.uSpecular, if (track.nightLights) 0.48f else 0.12f)
                world.road.draw(shader.aPosition, shader.aNormal, shader.aColor)
                GLES20.glUniform1f(shader.uSpecular, 0.04f)
                world.terrain.draw(shader.aPosition, shader.aNormal, shader.aColor)
                world.props.draw(shader.aPosition, shader.aNormal, shader.aColor)
                GLES20.glUniform1f(shader.uEmissive, 1.35f)
                world.emissiveProps.draw(shader.aPosition, shader.aNormal, shader.aColor)
            }
        }

        if (garageMode) {
            drawCar(
                RenderCarInstance(
                    carId = garageCarId,
                    colorHex = garageCarColorHex,
                    x = 0f, y = 0f, z = 0f,
                    headingDeg = 0f,
                    steerDeg = if (garageInteriorView) 12f else 18f,
                    wheelSpinDeg = 0f,
                    gearShiftTiltDeg = 0f,
                    braking = false,
                    headlightsOn = true,
                    nitroActive = false,
                    isPlayer = true
                )
            )
        } else {
            for (car in cars) {
                drawCar(car)
            }
        }
    }

    private fun drawCar(car: RenderCarInstance) {
        val spec = CarCatalog.byId(car.carId)
        val bundle = getOrBuildCar(spec)
        val paint = parseHexColor(car.colorHex)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, car.x, car.y, car.z)
        Matrix.rotateM(modelMatrix, 0, car.headingDeg, 0f, 1f, 0f)

        // 1. Glossy painted bodywork
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(shader.uUsePaintOverride, 1f)
        GLES20.glUniform3f(shader.uPaintOverride, paint[0], paint[1], paint[2])
        GLES20.glUniform1f(shader.uEmissive, 0.03f)
        GLES20.glUniform1f(shader.uSpecular, 0.72f)
        bundle.paintBody.draw(shader.aPosition, shader.aNormal, shader.aColor)

        // 2. Interior cockpit, trim, seats, dashboard, spoilers
        GLES20.glUniform1f(shader.uUsePaintOverride, 0f)
        GLES20.glUniform1f(shader.uEmissive, 0.0f)
        GLES20.glUniform1f(shader.uSpecular, 0.25f)
        bundle.trimAndInterior.draw(shader.aPosition, shader.aNormal, shader.aColor)

        // 3. Headlights
        GLES20.glUniform1f(shader.uEmissive, if (car.headlightsOn) 1.5f else 0.15f)
        GLES20.glUniform1f(shader.uSpecular, 0.3f)
        bundle.headlights.draw(shader.aPosition, shader.aNormal, shader.aColor)

        // 4. Tail / Brake lights
        GLES20.glUniform1f(shader.uEmissive, if (car.braking) 2.1f else if (car.headlightsOn) 0.9f else 0.25f)
        bundle.tailLights.draw(shader.aPosition, shader.aNormal, shader.aColor)

        // 5. Animated Steering Wheel (rotates realistically with steerDeg!)
        System.arraycopy(modelMatrix, 0, partMatrix, 0, 16)
        Matrix.translateM(partMatrix, 0, bundle.steerPivotX, bundle.steerPivotY, bundle.steerPivotZ)
        Matrix.rotateM(partMatrix, 0, -18f, 1f, 0f, 0f)
        Matrix.rotateM(partMatrix, 0, -car.steerDeg * 4.2f, 0f, 0f, 1f)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, partMatrix, 0)
        GLES20.glUniform1f(shader.uEmissive, 0.08f)
        GLES20.glUniform1f(shader.uSpecular, 0.38f)
        bundle.steeringWheel.draw(shader.aPosition, shader.aNormal, shader.aColor)

        // 6. Animated Gear Shifter
        System.arraycopy(modelMatrix, 0, partMatrix, 0, 16)
        Matrix.translateM(partMatrix, 0, bundle.gearPivotX, bundle.gearPivotY, bundle.gearPivotZ)
        Matrix.rotateM(partMatrix, 0, car.gearShiftTiltDeg, 1f, 0f, 0f)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, partMatrix, 0)
        bundle.gearStick.draw(shader.aPosition, shader.aNormal, shader.aColor)

        // 7. Four Spinning & Steering Wheels
        val wheelCoords = arrayOf(
            floatArrayOf(-bundle.wheelTrackX, bundle.wheelRadius, bundle.wheelBaseFrontZ, 1f),
            floatArrayOf(bundle.wheelTrackX, bundle.wheelRadius, bundle.wheelBaseFrontZ, 1f),
            floatArrayOf(-bundle.wheelTrackX, bundle.wheelRadius, bundle.wheelBaseRearZ, 0f),
            floatArrayOf(bundle.wheelTrackX, bundle.wheelRadius, bundle.wheelBaseRearZ, 0f)
        )
        GLES20.glUniform1f(shader.uEmissive, 0f)
        GLES20.glUniform1f(shader.uSpecular, 0.42f)
        for (wc in wheelCoords) {
            System.arraycopy(modelMatrix, 0, partMatrix, 0, 16)
            Matrix.translateM(partMatrix, 0, wc[0], wc[1], wc[2])
            if (wc[3] > 0.5f) {
                Matrix.rotateM(partMatrix, 0, -car.steerDeg, 0f, 1f, 0f)
            }
            Matrix.rotateM(partMatrix, 0, car.wheelSpinDeg, 1f, 0f, 0f)
            GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, partMatrix, 0)
            bundle.wheel.draw(shader.aPosition, shader.aNormal, shader.aColor)
        }

        // 8. Semi-transparent Glass (drawn last so interior stays crystal clear!)
        GLES20.glDepthMask(false)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(shader.uEmissive, 0.05f)
        GLES20.glUniform1f(shader.uSpecular, 0.92f)
        bundle.glass.draw(shader.aPosition, shader.aNormal, shader.aColor)
        GLES20.glDepthMask(true)
    }

    private fun getOrBuildCar(spec: CarSpec): CarMeshBundle {
        return carMeshes.getOrPut(spec.id) { CarMeshFactory.build(spec) }
    }

    private fun parseHexColor(hex: String): FloatArray {
        return try {
            val c = Color.parseColor(hex)
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
        } catch (_: Exception) {
            floatArrayOf(0.12f, 0.36f, 1f)
        }
    }
}
