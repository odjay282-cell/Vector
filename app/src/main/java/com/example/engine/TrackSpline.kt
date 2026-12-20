package com.example.engine

import com.example.data.TrackSpec
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class TrackSample(
    val x: Float,
    val y: Float,
    val z: Float,
    val tx: Float,
    val tz: Float,
    val nx: Float,
    val nz: Float,
    val dist: Float
)

data class TrackProjection(
    val sampleIndex: Int,
    val t: Float, // 0..1 around loop
    val lateralOffset: Float, // signed meters from centerline
    val y: Float,
    val tx: Float,
    val tz: Float,
    val distFromCenter: Float
)

class TrackSpline(val spec: TrackSpec) {
    val roadHalfWidth = when (spec.id) {
        "circuit" -> 9.2f
        "desert" -> 8.8f
        "coastal" -> 8.0f
        "city_night" -> 8.4f
        "mountain" -> 7.2f
        "snow_pass" -> 7.6f
        else -> 8.0f
    }

    val samples: List<TrackSample>
    val totalLength: Float

    init {
        val count = 240
        val ptsX = FloatArray(count)
        val ptsY = FloatArray(count)
        val ptsZ = FloatArray(count)
        val r = spec.trackRadius
        val seed = spec.trackSeed

        for (i in 0 until count) {
            val a = (i.toDouble() / count) * PI * 2.0
            val radialMod = when (seed) {
                1 -> 1.0 + 0.22 * sin(2 * a) + 0.14 * cos(3 * a) + 0.08 * sin(5 * a) // Coastal
                2 -> 1.0 + 0.26 * cos(2 * a) + 0.12 * sin(4 * a) + 0.06 * cos(6 * a) // City
                3 -> 1.0 + 0.28 * sin(3 * a) + 0.18 * cos(5 * a) + 0.10 * sin(7 * a) // Mountain
                4 -> 1.0 + 0.30 * sin(2 * a + 0.5) + 0.16 * cos(3 * a)                // Desert
                5 -> 1.0 + 0.24 * cos(2 * a) + 0.16 * sin(3 * a) - 0.08 * cos(4 * a) // Circuit
                else -> 1.0 + 0.25 * sin(2 * a) + 0.18 * cos(4 * a) + 0.10 * sin(6 * a)// Snow
            }
            ptsX[i] = (cos(a) * r * radialMod).toFloat()
            ptsZ[i] = (sin(a) * r * radialMod).toFloat()
            ptsY[i] = when (seed) {
                3 -> (sin(a * 2) * 11.0 + cos(a * 3) * 5.0).toFloat()
                1 -> (sin(a * 2) * 3.5 + 2.0).toFloat()
                6 -> (sin(a * 3) * 6.5 + cos(a * 2) * 4.0).toFloat()
                4 -> (sin(a * 2) * 3.0).toFloat()
                else -> 0f
            }
        }

        val built = ArrayList<TrackSample>(count)
        var accDist = 0f
        for (i in 0 until count) {
            val prev = (i - 1 + count) % count
            val next = (i + 1) % count
            if (i > 0) {
                val dx = ptsX[i] - ptsX[prev]
                val dz = ptsZ[i] - ptsZ[prev]
                accDist += sqrt(dx * dx + dz * dz)
            }
            var tx = ptsX[next] - ptsX[prev]
            var tz = ptsZ[next] - ptsZ[prev]
            val tLen = sqrt(tx * tx + tz * tz).coerceAtLeast(1e-4f)
            tx /= tLen
            tz /= tLen
            // Right normal
            val nx = -tz
            val nz = tx
            built.add(TrackSample(ptsX[i], ptsY[i], ptsZ[i], tx, tz, nx, nz, accDist))
        }
        val closeDx = ptsX[0] - ptsX[count - 1]
        val closeDz = ptsZ[0] - ptsZ[count - 1]
        totalLength = accDist + sqrt(closeDx * closeDx + closeDz * closeDz)
        samples = built
    }

    fun sampleAtT(tNorm: Float): TrackSample {
        val wrapped = ((tNorm % 1f) + 1f) % 1f
        val idx = (wrapped * samples.size).toInt().coerceIn(0, samples.size - 1)
        return samples[idx]
    }

    fun headingDegAt(index: Int): Float {
        val s = samples[(index % samples.size + samples.size) % samples.size]
        return Math.toDegrees(atan2(s.tx.toDouble(), s.tz.toDouble())).toFloat()
    }

    fun project(x: Float, z: Float, hintIndex: Int = -1): TrackProjection {
        val n = samples.size
        var bestIdx = 0
        var bestDistSq = Float.MAX_VALUE
        if (hintIndex in 0 until n) {
            val searchRadius = 18
            for (offset in -searchRadius..searchRadius) {
                val idx = (hintIndex + offset + n) % n
                val s = samples[idx]
                val dx = x - s.x
                val dz = z - s.z
                val dSq = dx * dx + dz * dz
                if (dSq < bestDistSq) {
                    bestDistSq = dSq
                    bestIdx = idx
                }
            }
        }
        if (hintIndex !in 0 until n || bestDistSq > 1600f) {
            for (i in 0 until n) {
                val s = samples[i]
                val dx = x - s.x
                val dz = z - s.z
                val dSq = dx * dx + dz * dz
                if (dSq < bestDistSq) {
                    bestDistSq = dSq
                    bestIdx = i
                }
            }
        }
        val s = samples[bestIdx]
        val dx = x - s.x
        val dz = z - s.z
        val lat = dx * s.nx + dz * s.nz
        val absDist = sqrt(bestDistSq)
        return TrackProjection(
            sampleIndex = bestIdx,
            t = bestIdx.toFloat() / n.toFloat(),
            lateralOffset = lat,
            y = s.y,
            tx = s.tx,
            tz = s.tz,
            distFromCenter = absDist
        )
    }
}
