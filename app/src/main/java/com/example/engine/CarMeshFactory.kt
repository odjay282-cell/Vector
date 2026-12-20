package com.example.engine

import com.example.data.CarArchetype
import com.example.data.CarSpec

data class CarMeshBundle(
    val paintBody: GpuMesh,     // tinted dynamically with selected car paint hex
    val trimAndInterior: GpuMesh, // bumpers, grilles, seats, dash, pillars, mirrors, exhaust, spoilers
    val glass: GpuMesh,         // semi-transparent tinted windows
    val headlights: GpuMesh,    // glowing LED front lights
    val tailLights: GpuMesh,    // rear crimson lights (boosted on brake)
    val steeringWheel: GpuMesh, // centered at wheel pivot so renderer rotates it live!
    val gearStick: GpuMesh,     // centered at shifter base so renderer tilts it live!
    val wheel: GpuMesh,         // single wheel mesh drawn 4x (spin + front steer)
    val steerPivotX: Float,
    val steerPivotY: Float,
    val steerPivotZ: Float,
    val gearPivotX: Float,
    val gearPivotY: Float,
    val gearPivotZ: Float,
    val cockpitCamX: Float,
    val cockpitCamY: Float,
    val cockpitCamZ: Float,
    val hoodCamY: Float,
    val hoodCamZ: Float,
    val wheelBaseFrontZ: Float,
    val wheelBaseRearZ: Float,
    val wheelTrackX: Float,
    val wheelRadius: Float
)

object CarMeshFactory {

    fun build(spec: CarSpec): CarMeshBundle {
        val paint = MeshBuilder(3000)
        val trim = MeshBuilder(6000)
        val glass = MeshBuilder(1200)
        val head = MeshBuilder(600)
        val tail = MeshBuilder(600)
        val wheelB = MeshBuilder(1500)
        val steerB = MeshBuilder(2400)
        val gearB = MeshBuilder(400)

        val arch = spec.archetype
        val hw = spec.widthM * 0.5f
        val hl = spec.lengthM * 0.5f
        val h = spec.heightM

        val darkTrim = 0xFF1A1F29.toInt()
        val carbon = 0xFF232833.toInt()
        val chrome = 0xFFC8D2E0.toInt()
        val leatherDark = 0xFF1F242E.toInt()
        val leatherTan = 0xFF634836.toInt()
        val dashGlowCyan = 0xFF19D6FF.toInt()
        val dashGlowRed = 0xFFFF384B.toInt()
        val windowTint = 0xFF101C2E.toInt()
        val ledWhite = 0xFFF4FAFF.toInt()
        val brakeRed = 0xFFE61B2E.toInt()
        val caliperAccent = when (arch) {
            CarArchetype.GT_COUPE -> 0xFFFFB020.toInt()
            CarArchetype.SEDAN -> 0xFFD92B3A.toInt()
            CarArchetype.HOT_HATCH -> 0xFFFF3040.toInt()
            CarArchetype.RALLY_SEDAN -> 0xFF00D4FF.toInt()
            else -> 0xFF8C96A6.toInt()
        }

        val wheelRadius = when (arch) {
            CarArchetype.CLASSIC_BOX -> 0.28f
            CarArchetype.HOT_HATCH, CarArchetype.HATCH_AERO -> 0.32f
            CarArchetype.GT_COUPE -> 0.35f
            else -> 0.34f
        }
        val wheelWidth = when (arch) {
            CarArchetype.CLASSIC_BOX -> 0.17f
            CarArchetype.GT_COUPE -> 0.28f
            CarArchetype.SEDAN, CarArchetype.RALLY_SEDAN -> 0.25f
            else -> 0.21f
        }
        val wbFront = hl * 0.62f
        val wbRear = -hl * 0.62f
        val trackX = hw - 0.12f

        val beltY = when (arch) {
            CarArchetype.GT_COUPE -> 0.78f
            CarArchetype.CLASSIC_BOX -> 0.80f
            CarArchetype.SEDAN -> 0.88f
            else -> 0.86f
        }
        val roofY = h
        val noseY = when (arch) {
            CarArchetype.GT_COUPE -> 0.64f
            CarArchetype.CLASSIC_BOX -> 0.76f
            CarArchetype.SEDAN -> 0.78f
            else -> 0.74f
        }
        val underY = 0.22f

        // --- 1. PAINTED BODY SHELL (distinct per archetype!) ---
        val bodyColor = 0xFFFFFFFF.toInt() // overridden by paint uniform

        // Main lower tub
        paint.taperedPrism(
            zRear = -hl, zFront = hl,
            yBottomRear = underY, yBottomFront = underY,
            yTopRear = beltY, yTopFront = noseY,
            halfWBottomRear = hw, halfWBottomFront = hw * 0.96f,
            halfWTopRear = hw * 0.95f, halfWTopFront = hw * 0.90f,
            color = bodyColor
        )

        // Sculpted hood bulge
        val hoodStartZ = when (arch) {
            CarArchetype.CLASSIC_BOX -> hl * 0.22f
            CarArchetype.HOT_HATCH, CarArchetype.HATCH_AERO -> hl * 0.28f
            else -> hl * 0.14f
        }
        paint.taperedPrism(
            zRear = hoodStartZ, zFront = hl * 0.96f,
            yBottomRear = beltY - 0.04f, yBottomFront = noseY - 0.04f,
            yTopRear = beltY + 0.05f, yTopFront = noseY + 0.01f,
            halfWBottomRear = hw * 0.86f, halfWBottomFront = hw * 0.78f,
            halfWTopRear = hw * 0.78f, halfWTopFront = hw * 0.68f,
            color = bodyColor
        )

        // Flared wheel arches (gives BMW M5 / GT3 / Rally widebody stance!)
        val archFlare = when (arch) {
            CarArchetype.GT_COUPE -> 0.10f
            CarArchetype.RALLY_SEDAN -> 0.09f
            CarArchetype.SEDAN -> 0.06f
            else -> 0.04f
        }
        for (side in floatArrayOf(-1f, 1f)) {
            paint.box(side * (hw - 0.02f), wheelRadius + 0.08f, wbFront, archFlare * 2f, 0.28f, wheelRadius * 2.5f, bodyColor)
            paint.box(side * (hw - 0.02f), wheelRadius + 0.08f, wbRear, archFlare * 2f, 0.28f, wheelRadius * 2.5f, bodyColor)
        }

        // Roof panel & cabin pillars (silhouette differs dramatically between Sedan, Hatch, Maruti 800, GT Coupe!)
        val roofRearZ: Float
        val roofFrontZ: Float
        val windshieldBaseZ = hoodStartZ + 0.06f
        val rearDeckZ: Float

        when (arch) {
            CarArchetype.SEDAN, CarArchetype.RALLY_SEDAN -> {
                roofFrontZ = hl * 0.04f
                roofRearZ = -hl * 0.44f
                rearDeckZ = -hl * 0.76f
                // Trunk decklid
                paint.taperedPrism(-hl * 0.96f, roofRearZ, beltY - 0.03f, beltY - 0.03f, beltY + 0.05f, beltY + 0.07f, hw * 0.88f, hw * 0.90f, hw * 0.84f, hw * 0.85f, bodyColor)
            }
            CarArchetype.GT_COUPE -> {
                roofFrontZ = hl * 0.02f
                roofRearZ = -hl * 0.34f
                rearDeckZ = -hl * 0.88f
                paint.taperedPrism(-hl * 0.95f, roofRearZ, beltY - 0.02f, beltY - 0.02f, beltY + 0.02f, roofY - 0.05f, hw * 0.90f, hw * 0.88f, hw * 0.82f, hw * 0.74f, bodyColor)
            }
            CarArchetype.CLASSIC_BOX -> {
                // Iconic upright boxy Maruti 800 cabin!
                roofFrontZ = hl * 0.08f
                roofRearZ = -hl * 0.82f
                rearDeckZ = -hl * 0.95f
            }
            CarArchetype.HOT_HATCH, CarArchetype.HATCH_AERO -> {
                roofFrontZ = hl * 0.12f
                roofRearZ = -hl * 0.68f
                rearDeckZ = -hl * 0.94f
            }
        }

        // Solid Roof
        val roofW = hw * if (arch == CarArchetype.CLASSIC_BOX) 0.86f else 0.76f
        paint.box(0f, roofY - 0.03f, (roofFrontZ + roofRearZ) * 0.5f, roofW * 2f, 0.06f, roofFrontZ - roofRearZ, bodyColor)

        // A, B, C Pillars (painted frames so cockpit is visible!)
        val pillarThick = if (arch == CarArchetype.CLASSIC_BOX) 0.06f else 0.075f
        for (side in floatArrayOf(-1f, 1f)) {
            val topX = side * (roofW - 0.04f)
            val botX = side * (hw * 0.90f)
            // A-pillar
            paint.quad(botX - side * pillarThick, beltY, windshieldBaseZ, botX, beltY, windshieldBaseZ, topX, roofY - 0.04f, roofFrontZ, topX - side * pillarThick, roofY - 0.04f, roofFrontZ, bodyColor.toFloatColorR(), bodyColor.toFloatColorG(), bodyColor.toFloatColorB())
            paint.quad(botX, beltY, windshieldBaseZ, botX, beltY, windshieldBaseZ - 0.08f, topX, roofY - 0.04f, roofFrontZ - 0.08f, topX, roofY - 0.04f, roofFrontZ, bodyColor.toFloatColorR(), bodyColor.toFloatColorG(), bodyColor.toFloatColorB())
            // B-pillar
            val bZ = (roofFrontZ + roofRearZ) * 0.52f
            trim.box(side * (hw * 0.86f), (beltY + roofY) * 0.5f, bZ, 0.05f, roofY - beltY, 0.09f, darkTrim)
            // C-pillar
            paint.quad(botX, beltY, rearDeckZ, botX - side * 0.08f, beltY, rearDeckZ, topX - side * 0.06f, roofY - 0.04f, roofRearZ, topX, roofY - 0.04f, roofRearZ, bodyColor.toFloatColorR(), bodyColor.toFloatColorG(), bodyColor.toFloatColorB())
            paint.quad(botX, beltY, rearDeckZ + 0.14f, botX, beltY, rearDeckZ, topX, roofY - 0.04f, roofRearZ, topX, roofY - 0.04f, roofRearZ + 0.14f, bodyColor.toFloatColorR(), bodyColor.toFloatColorG(), bodyColor.toFloatColorB())
        }

        // --- 2. EXTERIOR TRIM, GRILLES, SPOILERS, MIRRORS, EXHAUSTS ---
        // Front splitter & side skirts
        trim.box(0f, underY + 0.03f, hl + 0.02f, hw * 1.92f, 0.07f, 0.18f, carbon)
        for (side in floatArrayOf(-1f, 1f)) {
            trim.box(side * (hw + 0.01f), underY + 0.04f, 0f, 0.08f, 0.07f, hl * 1.05f, carbon)
        }
        // Rear diffuser & exhaust pipes
        trim.box(0f, underY + 0.06f, -hl - 0.02f, hw * 1.88f, 0.16f, 0.14f, carbon)
        val exhaustCount = if (arch == CarArchetype.SEDAN || arch == CarArchetype.GT_COUPE) 4 else 2
        if (exhaustCount == 4) {
            for (ex in floatArrayOf(-hw * 0.62f, -hw * 0.48f, hw * 0.48f, hw * 0.62f)) {
                trim.box(ex, underY + 0.09f, -hl - 0.06f, 0.09f, 0.08f, 0.12f, chrome)
            }
        } else {
            for (ex in floatArrayOf(-hw * 0.55f, hw * 0.55f)) {
                trim.box(ex, underY + 0.09f, -hl - 0.06f, 0.09f, 0.08f, 0.10f, chrome)
            }
        }

        // Characteristic Front Grille!
        val grilleY = underY + (noseY - underY) * 0.54f
        if (arch == CarArchetype.SEDAN) {
            // Iconic twin kidney sport grille (BMW M5 style!)
            trim.box(-0.24f, grilleY + 0.03f, hl + 0.02f, 0.40f, 0.25f, 0.07f, darkTrim)
            trim.box(0.24f, grilleY + 0.03f, hl + 0.02f, 0.40f, 0.25f, 0.07f, darkTrim)
            trim.box(-0.24f, grilleY + 0.03f, hl + 0.04f, 0.43f, 0.03f, 0.04f, chrome)
            trim.box(0.24f, grilleY + 0.03f, hl + 0.04f, 0.43f, 0.03f, 0.04f, chrome)
            trim.box(0f, underY + 0.16f, hl + 0.02f, hw * 1.48f, 0.16f, 0.06f, darkTrim)
        } else if (arch == CarArchetype.CLASSIC_BOX) {
            // Retro horizontal slat grille (Maruti 800 style!)
            trim.box(0f, grilleY + 0.02f, hl + 0.01f, hw * 1.15f, 0.18f, 0.05f, darkTrim)
            trim.box(0f, grilleY + 0.05f, hl + 0.03f, hw * 1.12f, 0.025f, 0.03f, chrome)
            trim.box(0f, grilleY - 0.01f, hl + 0.03f, hw * 1.12f, 0.025f, 0.03f, chrome)
            trim.box(0f, underY + 0.10f, hl + 0.05f, hw * 1.94f, 0.16f, 0.14f, darkTrim)
        } else {
            // Wide aggressive honeycomb sport grille
            trim.box(0f, grilleY - 0.02f, hl + 0.02f, hw * 1.25f, 0.26f, 0.06f, darkTrim)
            trim.box(0f, grilleY + 0.02f, hl + 0.04f, hw * 1.20f, 0.03f, 0.03f, chrome)
        }

        // License plate frame (front & rear)
        trim.box(0f, underY + 0.20f, hl + 0.05f, 0.44f, 0.11f, 0.02f, 0xFFEAEFF7.toInt())
        trim.box(0f, underY + 0.34f, -hl - 0.02f, 0.46f, 0.12f, 0.02f, 0xFFEAEFF7.toInt())

        // Side Mirrors
        for (side in floatArrayOf(-1f, 1f)) {
            trim.box(side * (hw * 0.96f), beltY + 0.08f, roofFrontZ + 0.16f, 0.14f, 0.05f, 0.08f, darkTrim)
            paint.box(side * (hw * 1.07f), beltY + 0.10f, roofFrontZ + 0.15f, 0.18f, 0.11f, 0.13f, bodyColor)
        }

        // Rear Spoiler / GT Wing / Rally Scoop
        when (arch) {
            CarArchetype.GT_COUPE -> {
                trim.box(-hw * 0.48f, beltY + 0.26f, -hl + 0.18f, 0.06f, 0.42f, 0.20f, carbon)
                trim.box(hw * 0.48f, beltY + 0.26f, -hl + 0.18f, 0.06f, 0.42f, 0.20f, carbon)
                trim.box(0f, beltY + 0.47f, -hl + 0.14f, hw * 1.98f, 0.05f, 0.30f, carbon)
            }
            CarArchetype.RALLY_SEDAN -> {
                trim.box(-hw * 0.62f, beltY + 0.22f, -hl + 0.20f, 0.07f, 0.34f, 0.18f, bodyColor)
                trim.box(hw * 0.62f, beltY + 0.22f, -hl + 0.20f, 0.07f, 0.34f, 0.18f, bodyColor)
                trim.box(0f, beltY + 0.39f, -hl + 0.18f, hw * 1.48f, 0.05f, 0.24f, carbon)
                // Roof intake scoop
                trim.box(0f, roofY + 0.05f, roofFrontZ - 0.18f, 0.34f, 0.10f, 0.36f, carbon)
            }
            CarArchetype.SEDAN -> {
                // Subtle M5 CS carbon lip spoiler
                trim.box(0f, beltY + 0.08f, -hl + 0.12f, hw * 1.56f, 0.045f, 0.14f, carbon)
            }
            CarArchetype.HOT_HATCH, CarArchetype.HATCH_AERO -> {
                // Roof-edge sporty hatch spoiler
                trim.box(0f, roofY + 0.01f, roofRearZ - 0.06f, roofW * 1.92f, 0.05f, 0.22f, carbon)
            }
            CarArchetype.CLASSIC_BOX -> {
                // Clean roof gutter trim
                trim.box(0f, roofY + 0.005f, roofRearZ, roofW * 1.85f, 0.03f, 0.06f, darkTrim)
            }
        }

        // --- 3. HEADLIGHTS & TAIL/BRAKE LIGHTS ---
        val hlY = noseY - 0.08f
        if (arch == CarArchetype.SEDAN) {
            // Iconic twin angel-eye LED signature
            for (side in floatArrayOf(-1f, 1f)) {
                head.box(side * (hw * 0.62f), hlY, hl + 0.01f, 0.19f, 0.09f, 0.06f, ledWhite)
                head.box(side * (hw * 0.80f), hlY + 0.01f, hl - 0.01f, 0.14f, 0.09f, 0.06f, ledWhite)
            }
        } else if (arch == CarArchetype.CLASSIC_BOX) {
            for (side in floatArrayOf(-1f, 1f)) {
                head.box(side * (hw * 0.72f), hlY, hl + 0.01f, 0.28f, 0.15f, 0.06f, 0xFFFFF4CC.toInt())
            }
        } else {
            for (side in floatArrayOf(-1f, 1f)) {
                head.box(side * (hw * 0.70f), hlY, hl + 0.01f, 0.34f, 0.09f, 0.06f, ledWhite)
            }
        }
        // Tail / brake lights
        val tlY = beltY - 0.10f
        for (side in floatArrayOf(-1f, 1f)) {
            val w = if (arch == CarArchetype.CLASSIC_BOX) 0.26f else 0.44f
            tail.box(side * (hw * 0.66f), tlY, -hl - 0.01f, w, 0.11f, 0.06f, brakeRed)
        }
        if (arch == CarArchetype.GT_COUPE || arch == CarArchetype.RALLY_SEDAN) {
            // Rear LED light bar
            tail.box(0f, tlY + 0.02f, -hl - 0.015f, hw * 1.48f, 0.04f, 0.04f, brakeRed)
        }

        // --- 4. REAL 3D INTERIOR COCKPIT (visible through glass & in Cockpit Camera!) ---
        val interiorFloorY = underY + 0.09f
        trim.box(0f, interiorFloorY, 0.0f, hw * 1.72f, 0.08f, hl * 1.05f, leatherDark)

        // Dashboard cowl across front cabin
        val dashZ = roofFrontZ + 0.22f
        val dashY = beltY - 0.05f
        val seatColor = if (arch == CarArchetype.SEDAN) leatherTan else leatherDark
        trim.box(0f, dashY - 0.08f, dashZ, hw * 1.68f, 0.28f, 0.44f, leatherDark)
        // Hooded digital instrument cluster behind steering wheel (left-hand drive: x = -0.34)
        val driverX = -hw * 0.39f
        trim.box(driverX, dashY + 0.08f, dashZ + 0.04f, 0.42f, 0.16f, 0.24f, carbon)
        // Glowing speedometer/RPM cluster bars
        head.box(driverX - 0.08f, dashY + 0.06f, dashZ - 0.09f, 0.13f, 0.07f, 0.02f, dashGlowCyan)
        tail.box(driverX + 0.09f, dashY + 0.06f, dashZ - 0.09f, 0.13f, 0.07f, 0.02f, dashGlowRed)
        // Center infotainment display
        trim.box(0f, dashY + 0.09f, dashZ - 0.08f, 0.30f, 0.15f, 0.04f, carbon)
        head.box(0f, dashY + 0.09f, dashZ - 0.105f, 0.26f, 0.11f, 0.015f, dashGlowCyan)

        // Center console tunnel running between front seats
        trim.box(0f, interiorFloorY + 0.19f, dashZ - 0.42f, 0.26f, 0.28f, 0.85f, carbon)
        // Front Bucket Seats (driver + passenger)
        for (sx in floatArrayOf(driverX, -driverX)) {
            val seatZ = dashZ - 0.68f
            trim.box(sx, interiorFloorY + 0.14f, seatZ + 0.12f, 0.48f, 0.14f, 0.48f, seatColor)
            trim.box(sx, interiorFloorY + 0.46f, seatZ - 0.10f, 0.46f, 0.56f, 0.14f, seatColor)
            trim.box(sx, interiorFloorY + 0.80f, seatZ - 0.12f, 0.26f, 0.18f, 0.12f, seatColor)
        }
        // Rear bench seat (except compact 2-seat look on GT3)
        if (arch != CarArchetype.GT_COUPE) {
            val rearZ = dashZ - 1.25f
            trim.box(0f, interiorFloorY + 0.18f, rearZ + 0.08f, hw * 1.44f, 0.16f, 0.44f, seatColor)
            trim.box(0f, interiorFloorY + 0.46f, rearZ - 0.12f, hw * 1.44f, 0.46f, 0.14f, seatColor)
        }
        // Interior rearview mirror hanging from windshield top
        trim.box(0f, roofY - 0.13f, roofFrontZ - 0.06f, 0.22f, 0.06f, 0.05f, darkTrim)

        // --- 5. ANIMATED 3D STEERING WHEEL (pivot at center of wheel hub) ---
        val steerX = driverX
        val steerY = dashY + 0.01f
        val steerZ = dashZ - 0.28f
        steerB.torusXY(0f, 0f, 0f, 0.175f, 0.022f, 20, 8, leatherDark, 0xFFFF384B.toInt())
        // Center hub & badge
        steerB.box(0f, 0f, 0f, 0.11f, 0.09f, 0.045f, carbon)
        steerB.box(0f, 0.005f, -0.026f, 0.04f, 0.04f, 0.01f, dashGlowCyan)
        // Three metallic sport spokes
        steerB.box(-0.09f, 0f, 0f, 0.12f, 0.032f, 0.022f, chrome)
        steerB.box(0.09f, 0f, 0f, 0.12f, 0.032f, 0.022f, chrome)
        steerB.box(0f, -0.09f, 0f, 0.036f, 0.11f, 0.022f, chrome)
        // Paddle shifters behind wheel
        steerB.box(-0.12f, 0.02f, 0.035f, 0.03f, 0.11f, 0.015f, 0xFFD92B3A.toInt())
        steerB.box(0.12f, 0.02f, 0.035f, 0.03f, 0.11f, 0.015f, 0xFFD92B3A.toInt())

        // --- 6. ANIMATED 3D GEAR SHIFTER (pivot at console boot) ---
        val gearX = 0f
        val gearY = interiorFloorY + 0.34f
        val gearZ = dashZ - 0.28f
        gearB.cylinderY(0f, 0f, 0f, 0.014f, 0.012f, 0.18f, 8, chrome)
        gearB.cylinderY(0f, 0.17f, 0f, 0.032f, 0.026f, 0.055f, 10, if (arch == CarArchetype.CLASSIC_BOX) darkTrim else 0xFFD92B3A.toInt())

        // --- 7. TINTED SEMI-TRANSPARENT WINDOWS ---
        val glassAlpha = 0.42f
        // Front windshield
        glass.quad(
            -hw * 0.86f, beltY, windshieldBaseZ,
            hw * 0.86f, beltY, windshieldBaseZ,
            roofW - 0.04f, roofY - 0.04f, roofFrontZ,
            -(roofW - 0.04f), roofY - 0.04f, roofFrontZ,
            ((windowTint shr 16) and 0xFF) / 255f,
            ((windowTint shr 8) and 0xFF) / 255f,
            (windowTint and 0xFF) / 255f,
            glassAlpha
        )
        // Rear window
        glass.quad(
            roofW - 0.05f, roofY - 0.04f, roofRearZ,
            -(roofW - 0.05f), roofY - 0.04f, roofRearZ,
            -hw * 0.84f, beltY + 0.02f, rearDeckZ,
            hw * 0.84f, beltY + 0.02f, rearDeckZ,
            ((windowTint shr 16) and 0xFF) / 255f,
            ((windowTint shr 8) and 0xFF) / 255f,
            (windowTint and 0xFF) / 255f,
            glassAlpha
        )
        // Side windows
        for (side in floatArrayOf(-1f, 1f)) {
            val bx = side * (hw * 0.88f)
            val tx = side * (roofW - 0.03f)
            if (side > 0) {
                glass.quad(bx, beltY, windshieldBaseZ - 0.05f, bx, beltY, rearDeckZ + 0.05f, tx, roofY - 0.04f, roofRearZ + 0.05f, tx, roofY - 0.04f, roofFrontZ - 0.04f, 0.08f, 0.13f, 0.22f, 0.30f)
            } else {
                glass.quad(bx, beltY, rearDeckZ + 0.05f, bx, beltY, windshieldBaseZ - 0.05f, tx, roofY - 0.04f, roofFrontZ - 0.04f, tx, roofY - 0.04f, roofRearZ + 0.05f, 0.08f, 0.13f, 0.22f, 0.30f)
            }
        }

        // --- 8. REALISTIC 3D WHEEL (Tire + 5-spoke Alloy Rim + Brake Caliper) ---
        wheelB.cylinderX(0f, 0f, 0f, wheelRadius, wheelWidth, 16, 0xFF171A20.toInt(), 0xFF20242C.toInt())
        val rimR = wheelRadius * 0.66f
        wheelB.cylinderX(0f, 0f, 0f, rimR, wheelWidth + 0.015f, 14, 0xFF2C3340.toInt(), 0xFF9EAAB8.toInt())
        // 5 metallic spokes
        for (k in 0 until 5) {
            val ang = (k * 72.0) * Math.PI / 180.0
            val dy = (kotlin.math.cos(ang) * rimR * 0.48).toFloat()
            val dz = (kotlin.math.sin(ang) * rimR * 0.48).toFloat()
            wheelB.box(0f, dy, dz, wheelWidth + 0.03f, 0.045f, 0.045f, 0xFFD5DFEC.toInt())
        }
        // Center hub & caliper pop
        wheelB.box(0f, 0f, 0f, wheelWidth + 0.04f, 0.08f, 0.08f, 0xFF1C222D.toInt())
        wheelB.box(0f, rimR * 0.32f, -rimR * 0.48f, wheelWidth * 0.6f, 0.12f, 0.09f, caliperAccent)

        return CarMeshBundle(
            paintBody = paint.build(),
            trimAndInterior = trim.build(),
            glass = glass.build(),
            headlights = head.build(),
            tailLights = tail.build(),
            steeringWheel = steerB.build(),
            gearStick = gearB.build(),
            wheel = wheelB.build(),
            steerPivotX = steerX,
            steerPivotY = steerY,
            steerPivotZ = steerZ,
            gearPivotX = gearX,
            gearPivotY = gearY,
            gearPivotZ = gearZ,
            cockpitCamX = driverX,
            cockpitCamY = roofY - 0.25f,
            cockpitCamZ = dashZ - 0.56f,
            hoodCamY = noseY + 0.26f,
            hoodCamZ = hl * 0.15f,
            wheelBaseFrontZ = wbFront,
            wheelBaseRearZ = wbRear,
            wheelTrackX = trackX,
            wheelRadius = wheelRadius
        )
    }

    private fun Int.toFloatColorR(): Float = ((this shr 16) and 0xFF) / 255f
    private fun Int.toFloatColorG(): Float = ((this shr 8) and 0xFF) / 255f
    private fun Int.toFloatColorB(): Float = (this and 0xFF) / 255f
}
