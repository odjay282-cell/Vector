package com.example.engine

import kotlin.random.Random

data class WorldMeshBundle(
    val road: GpuMesh,
    val terrain: GpuMesh,
    val props: GpuMesh,
    val emissiveProps: GpuMesh,
    val garageFloor: GpuMesh,
    val garageProps: GpuMesh
)

object WorldMeshFactory {

    fun buildTrackWorld(spline: TrackSpline): WorldMeshBundle {
        val spec = spline.spec
        val roadB = MeshBuilder(16000)
        val terrainB = MeshBuilder(10000)
        val propsB = MeshBuilder(16000)
        val emissiveB = MeshBuilder(4000)

        val asphalt = spec.asphaltColor.toInt()
        val shoulder = spec.shoulderColor.toInt()
        val ground = spec.groundColor.toInt()
        val curbRed = 0xFFD92B3A.toInt()
        val curbWhite = 0xFFEBF0F7.toInt()
        val laneWhite = 0xFFD8E2F0.toInt()
        val guardrail = 0xFFA2AFBF.toInt()

        val n = spline.samples.size
        val hw = spline.roadHalfWidth
        val sw = hw + 3.8f

        val ar = r(asphalt); val ag = g(asphalt); val ab = b(asphalt)
        val sr = r(shoulder); val sg = g(shoulder); val sb = b(shoulder)
        val gr = r(ground); val gg = g(ground); val gb = b(ground)

        // Wide ground plane underneath the track
        val groundY = -12.5f
        val extent = spec.trackRadius * 3.8f
        terrainB.quad(
            -extent, groundY, -extent,
            -extent, groundY, extent,
            extent, groundY, extent,
            extent, groundY, -extent,
            gr, gg, gb
        )

        for (i in 0 until n) {
            val s0 = spline.samples[i]
            val s1 = spline.samples[(i + 1) % n]

            // Asphalt ribbon
            val lx0 = s0.x - s0.nx * hw; val lz0 = s0.z - s0.nz * hw
            val rx0 = s0.x + s0.nx * hw; val rz0 = s0.z + s0.nz * hw
            val lx1 = s1.x - s1.nx * hw; val lz1 = s1.z - s1.nz * hw
            val rx1 = s1.x + s1.nx * hw; val rz1 = s1.z + s1.nz * hw
            val altShade = if (i % 2 == 0) 1f else 0.94f
            roadB.quad(
                lx0, s0.y, lz0,
                rx0, s0.y, rz0,
                rx1, s1.y, rz1,
                lx1, s1.y, lz1,
                ar * altShade, ag * altShade, ab * altShade
            )

            // Center dashed lane markings (or checkered start line!)
            if (i == 0) {
                val tiles = 10
                for (t in 0 until tiles) {
                    val f0 = -1f + (t.toFloat() / tiles) * 2f
                    val f1 = -1f + ((t + 1).toFloat() / tiles) * 2f
                    val col = if (t % 2 == 0) curbWhite else 0xFF141820.toInt()
                    val cr = r(col); val cg = g(col); val cb = b(col)
                    roadB.quad(
                        s0.x + s0.nx * hw * f0, s0.y + 0.04f, s0.z + s0.nz * hw * f0,
                        s0.x + s0.nx * hw * f1, s0.y + 0.04f, s0.z + s0.nz * hw * f1,
                        s1.x + s1.nx * hw * f1, s1.y + 0.04f, s1.z + s1.nz * hw * f1,
                        s1.x + s1.nx * hw * f0, s1.y + 0.04f, s1.z + s1.nz * hw * f0,
                        cr, cg, cb
                    )
                }
            } else if (i % 2 == 0) {
                val lw = 0.22f
                roadB.quad(
                    s0.x - s0.nx * lw, s0.y + 0.03f, s0.z - s0.nz * lw,
                    s0.x + s0.nx * lw, s0.y + 0.03f, s0.z + s0.nz * lw,
                    s1.x + s1.nx * lw, s1.y + 0.03f, s1.z + s1.nz * lw,
                    s1.x - s1.nx * lw, s1.y + 0.03f, s1.z - s1.nz * lw,
                    r(laneWhite), g(laneWhite), b(laneWhite)
                )
            }

            // Red/white racing curbs
            val curbCol = if (i % 2 == 0) curbRed else curbWhite
            val cR = r(curbCol); val cG = g(curbCol); val cB = b(curbCol)
            val cw = 0.9f
            roadB.quad(
                s0.x - s0.nx * (hw + cw), s0.y + 0.05f, s0.z - s0.nz * (hw + cw),
                s0.x - s0.nx * hw, s0.y + 0.02f, s0.z - s0.nz * hw,
                s1.x - s1.nx * hw, s1.y + 0.02f, s1.z - s1.nz * hw,
                s1.x - s1.nx * (hw + cw), s1.y + 0.05f, s1.z - s1.nz * (hw + cw),
                cR, cG, cB
            )
            roadB.quad(
                s0.x + s0.nx * hw, s0.y + 0.02f, s0.z + s0.nz * hw,
                s0.x + s0.nx * (hw + cw), s0.y + 0.05f, s0.z + s0.nz * (hw + cw),
                s1.x + s1.nx * (hw + cw), s1.y + 0.05f, s1.z + s1.nz * (hw + cw),
                s1.x + s1.nx * hw, s1.y + 0.02f, s1.z + s1.nz * hw,
                cR, cG, cB
            )

            // Embankment shoulders dropping cleanly to ground level
            val slx0 = s0.x - s0.nx * sw; val slz0 = s0.z - s0.nz * sw
            val srx0 = s0.x + s0.nx * sw; val srz0 = s0.z + s0.nz * sw
            val slx1 = s1.x - s1.nx * sw; val slz1 = s1.z - s1.nz * sw
            val srx1 = s1.x + s1.nx * sw; val srz1 = s1.z + s1.nz * sw
            terrainB.quad(slx0, s0.y - 0.12f, slz0, lx0, s0.y - 0.04f, lz0, lx1, s1.y - 0.04f, lz1, slx1, s1.y - 0.12f, slz1, sr, sg, sb)
            terrainB.quad(rx0, s0.y - 0.04f, rz0, srx0, s0.y - 0.12f, srz0, srx1, s1.y - 0.12f, srz1, rx1, s1.y - 0.04f, rz1, sr, sg, sb)
            // Outer skirts so elevated hills look grounded
            terrainB.quad(slx0 - s0.nx * 14f, groundY, slz0 - s0.nz * 14f, slx0, s0.y - 0.12f, slz0, slx1, s1.y - 0.12f, slz1, slx1 - s1.nx * 14f, groundY, slz1 - s1.nz * 14f, sr * 0.85f, sg * 0.85f, sb * 0.85f)
            terrainB.quad(srx0, s0.y - 0.12f, srz0, srx0 + s0.nx * 14f, groundY, srz0 + s0.nz * 14f, srx1 + s1.nx * 14f, groundY, srz1 + s1.nz * 14f, srx1, s1.y - 0.12f, srz1, sr * 0.85f, sg * 0.85f, sb * 0.85f)

            // Guardrails & posts
            val railDist = hw + 2.1f
            if (i % 2 == 0) {
                propsB.box(s0.x - s0.nx * railDist, s0.y + 0.52f, s0.z - s0.nz * railDist, 0.25f, 1.05f, 0.25f, 0xFF6B778C.toInt())
                propsB.box(s0.x + s0.nx * railDist, s0.y + 0.52f, s0.z + s0.nz * railDist, 0.25f, 1.05f, 0.25f, 0xFF6B778C.toInt())
            }
            val grR = r(guardrail); val grG = g(guardrail); val grB = b(guardrail)
            propsB.quad(
                s0.x - s0.nx * railDist, s0.y + 0.45f, s0.z - s0.nz * railDist,
                s0.x - s0.nx * railDist, s0.y + 0.88f, s0.z - s0.nz * railDist,
                s1.x - s1.nx * railDist, s1.y + 0.88f, s1.z - s1.nz * railDist,
                s1.x - s1.nx * railDist, s1.y + 0.45f, s1.z - s1.nz * railDist,
                grR, grG, grB
            )
            propsB.quad(
                s0.x + s0.nx * railDist, s0.y + 0.88f, s0.z + s0.nz * railDist,
                s0.x + s0.nx * railDist, s0.y + 0.45f, s0.z + s0.nz * railDist,
                s1.x + s1.nx * railDist, s1.y + 0.45f, s1.z + s1.nz * railDist,
                s1.x + s1.nx * railDist, s1.y + 0.88f, s1.z + s1.nz * railDist,
                grR, grG, grB
            )
        }

        // Start/Finish Gantry Arch
        val start = spline.samples[0]
        val gw = hw + 2.4f
        propsB.box(start.x - start.nx * gw, start.y + 4.0f, start.z - start.nz * gw, 1.0f, 8.2f, 1.0f, 0xFF202736.toInt())
        propsB.box(start.x + start.nx * gw, start.y + 4.0f, start.z + start.nz * gw, 1.0f, 8.2f, 1.0f, 0xFF202736.toInt())
        // Span beam
        val midY = start.y + 7.6f
        propsB.quad(
            start.x - start.nx * (gw + 0.5f), midY - 0.7f, start.z - start.nz * (gw + 0.5f),
            start.x + start.nx * (gw + 0.5f), midY - 0.7f, start.z + start.nz * (gw + 0.5f),
            start.x + start.nx * (gw + 0.5f), midY + 0.8f, start.z + start.nz * (gw + 0.5f),
            start.x - start.nx * (gw + 0.5f), midY + 0.8f, start.z - start.nz * (gw + 0.5f),
            0.12f, 0.16f, 0.24f
        )
        // Glowing green/cyan gantry strip lights
        for (l in -2..2) {
            val offset = l * (hw * 0.34f)
            emissiveB.box(
                start.x + start.nx * offset, midY - 0.25f, start.z + start.nz * offset,
                1.2f, 0.38f, 0.55f,
                if (l == 0) 0xFF00E5A0.toInt() else 0xFF00D4FF.toInt()
            )
        }

        // Themed Scenery Props around the track
        val rng = Random(spec.trackSeed * 997)
        for (i in 4 until n step 4) {
            val s = spline.samples[i]
            val side = if (i % 8 == 0) 1f else -1f
            val dist = hw + 9f + rng.nextFloat() * 14f
            val px = s.x + s.nx * side * dist
            val pz = s.z + s.nz * side * dist
            val py = s.y - 0.5f

            when (spec.id) {
                "city_night" -> {
                    // Glowing skyscrapers + sleek streetlamps!
                    val bh = 22f + rng.nextFloat() * 48f
                    val bw = 10f + rng.nextFloat() * 9f
                    propsB.box(px, py + bh * 0.5f, pz, bw, bh, bw, 0xFF141C2E.toInt())
                    val neonCol = when (i % 3) {
                        0 -> 0xFF00D4FF.toInt()
                        1 -> 0xFFFFB020.toInt()
                        else -> 0xFFFF3B6A.toInt()
                    }
                    emissiveB.box(px, py + bh - 0.8f, pz, bw + 0.3f, 0.8f, bw + 0.3f, neonCol)
                    emissiveB.box(px, py + bh * 0.55f, pz, bw + 0.15f, 0.5f, bw + 0.15f, neonCol)
                    // Streetlamp right by road
                    val lx = s.x + s.nx * side * (hw + 2.8f)
                    val lz = s.z + s.nz * side * (hw + 2.8f)
                    propsB.cylinderY(lx, s.y, lz, 0.12f, 0.08f, 6.2f, 6, 0xFF3E4A60.toInt())
                    emissiveB.box(lx - s.nx * side * 0.8f, s.y + 6.1f, lz - s.nz * side * 0.8f, 1.4f, 0.25f, 0.5f, 0xFFFFD89B.toInt())
                }
                "coastal" -> {
                    // Palm tree trunks + crowns
                    val th = 6.5f + rng.nextFloat() * 3.5f
                    propsB.cylinderY(px, py, pz, 0.36f, 0.22f, th, 6, 0xFF7B573A.toInt())
                    propsB.cylinderY(px, py + th - 0.4f, pz, 2.8f, 0.2f, 1.9f, 7, 0xFF2E8B45.toInt())
                }
                "mountain", "snow_pass" -> {
                    // Pine trees + tall distant peaks
                    val leafCol = if (spec.id == "snow_pass") 0xFF7FA3B8.toInt() else 0xFF1F4E2E.toInt()
                    val th = 7f + rng.nextFloat() * 5f
                    propsB.cylinderY(px, py, pz, 0.38f, 0.18f, 2.5f, 5, 0xFF5A3D28.toInt())
                    propsB.cylinderY(px, py + 2.0f, pz, 2.8f, 0.2f, th, 6, leafCol)
                    if (i % 12 == 0) {
                        val mx = s.x + s.nx * side * (hw + 46f)
                        val mz = s.z + s.nz * side * (hw + 46f)
                        val mh = 28f + rng.nextFloat() * 24f
                        propsB.cylinderY(mx, groundY, mz, 22f, 2f, mh, 6, 0xFF4C5B6E.toInt())
                        propsB.cylinderY(mx, groundY + mh * 0.65f, mz, 9f, 1f, mh * 0.38f, 6, 0xFFEAF2FA.toInt())
                    }
                }
                "desert" -> {
                    // Red sandstone mesas & rock spires
                    val mh = 12f + rng.nextFloat() * 24f
                    val mw = 8f + rng.nextFloat() * 14f
                    propsB.cylinderY(px, groundY, pz, mw, mw * 0.65f, mh, 6, 0xFFA55834.toInt())
                }
                "circuit" -> {
                    // Grandstands and sponsor gantries
                    if (i % 16 == 4) {
                        propsB.box(px, s.y + 4f, pz, 18f, 8f, 9f, 0xFF2B3447.toInt())
                        propsB.box(px, s.y + 8.5f, pz, 19f, 0.9f, 10f, 0xFFE53042.toInt())
                    } else {
                        propsB.cylinderY(px, py, pz, 0.32f, 0.2f, 2.2f, 5, 0xFF5E422B.toInt())
                        propsB.cylinderY(px, py + 2.0f, pz, 2.6f, 0.8f, 4.5f, 6, 0xFF33783B.toInt())
                    }
                }
            }
        }

        // --- Garage Showroom Floor & Light Rings ---
        val gFloor = MeshBuilder(2000)
        val gProps = MeshBuilder(2000)
        gFloor.cylinderY(0f, -0.05f, 0f, 4.2f, 4.2f, 0.08f, 36, 0xFF1A2334.toInt())
        gFloor.cylinderY(0f, -0.09f, 0f, 18f, 18f, 0.04f, 36, 0xFF0C121E.toInt())
        // Glowing showroom rim ring
        gProps.cylinderY(0f, 0.02f, 0f, 4.35f, 4.35f, 0.04f, 36, 0xFF00D4FF.toInt())
        // Showroom light pillars
        for (a in 0 until 6) {
            val ang = (a * 60.0) * Math.PI / 180.0
            val px = (kotlin.math.cos(ang) * 7.2).toFloat()
            val pz = (kotlin.math.sin(ang) * 7.2).toFloat()
            gProps.box(px, 2.6f, pz, 0.16f, 5.2f, 0.16f, 0xFF2B3B58.toInt())
        }

        return WorldMeshBundle(
            road = roadB.build(),
            terrain = terrainB.build(),
            props = propsB.build(),
            emissiveProps = emissiveB.build(),
            garageFloor = gFloor.build(),
            garageProps = gProps.build()
        )
    }

    private fun r(color: Int): Float = ((color shr 16) and 0xFF) / 255f
    private fun g(color: Int): Float = ((color shr 8) and 0xFF) / 255f
    private fun b(color: Int): Float = (color and 0xFF) / 255f
}
