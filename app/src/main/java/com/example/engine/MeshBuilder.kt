package com.example.engine

import android.opengl.GLES20
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GpuMesh(
    val buffer: FloatBuffer,
    val vertexCount: Int
) {
    fun draw(
        posHandle: Int,
        normHandle: Int,
        colorHandle: Int,
        mode: Int = GLES20.GL_TRIANGLES
    ) {
        if (vertexCount <= 0) return
        val stride = MeshBuilder.FLOATS_PER_VERTEX * 4
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(posHandle)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)

        buffer.position(3)
        GLES20.glEnableVertexAttribArray(normHandle)
        GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)

        buffer.position(6)
        GLES20.glEnableVertexAttribArray(colorHandle)
        GLES20.glVertexAttribPointer(colorHandle, 4, GLES20.GL_FLOAT, false, stride, buffer)

        GLES20.glDrawArrays(mode, 0, vertexCount)
    }
}

class MeshBuilder(initialFloats: Int = 4096) {
    companion object {
        const val FLOATS_PER_VERTEX = 10 // x,y,z, nx,ny,nz, r,g,b,a
    }

    private var data = FloatArray(initialFloats)
    private var size = 0

    private fun ensureCapacity(extra: Int) {
        if (size + extra <= data.size) return
        var newCap = data.size * 2
        while (newCap < size + extra) newCap *= 2
        data = data.copyOf(newCap)
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        ensureCapacity(FLOATS_PER_VERTEX)
        data[size++] = x
        data[size++] = y
        data[size++] = z
        data[size++] = nx
        data[size++] = ny
        data[size++] = nz
        data[size++] = r
        data[size++] = g
        data[size++] = b
        data[size++] = a
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
        flipNormal: Boolean = false
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        nx /= len; ny /= len; nz /= len
        if (flipNormal) { nx = -nx; ny = -ny; nz = -nz }
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a)
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float, a: Float = 1f
    ) {
        tri(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a)
        tri(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, a)
    }

    fun box(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        color: Int,
        alpha: Float = 1f,
        topTint: Float = 1.06f,
        sideTint: Float = 0.94f
    ) {
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        val tr = (r * topTint).coerceAtMost(1f)
        val tg = (g * topTint).coerceAtMost(1f)
        val tb = (b * topTint).coerceAtMost(1f)
        val sr = (r * sideTint).coerceAtMost(1f)
        val sg = (g * sideTint).coerceAtMost(1f)
        val sb = (b * sideTint).coerceAtMost(1f)

        // +Z (front)
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, alpha)
        // -Z (rear)
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, alpha)
        // +X (right)
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, sr, sg, sb, alpha)
        // -X (left)
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, sr, sg, sb, alpha)
        // +Y (top)
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, tr, tg, tb, alpha)
        // -Y (bottom)
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, sr * 0.65f, sg * 0.65f, sb * 0.65f, alpha)
    }

    /** Extruded side profile along X axis to give cars sculpted hoods, sloping windshields, and fastback roofs. */
    fun taperedPrism(
        zRear: Float, zFront: Float,
        yBottomRear: Float, yBottomFront: Float,
        yTopRear: Float, yTopFront: Float,
        halfWBottomRear: Float, halfWBottomFront: Float,
        halfWTopRear: Float, halfWTopFront: Float,
        color: Int,
        alpha: Float = 1f,
        topBrighten: Float = 1.08f
    ) {
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val tr = (r * topBrighten).coerceAtMost(1f)
        val tg = (g * topBrighten).coerceAtMost(1f)
        val tb = (b * topBrighten).coerceAtMost(1f)
        val sr = r * 0.93f; val sg = g * 0.93f; val sb = b * 0.93f

        // 8 corners
        val rlb = floatArrayOf(-halfWBottomRear, yBottomRear, zRear)
        val rrb = floatArrayOf(halfWBottomRear, yBottomRear, zRear)
        val rlt = floatArrayOf(-halfWTopRear, yTopRear, zRear)
        val rrt = floatArrayOf(halfWTopRear, yTopRear, zRear)

        val flb = floatArrayOf(-halfWBottomFront, yBottomFront, zFront)
        val frb = floatArrayOf(halfWBottomFront, yBottomFront, zFront)
        val flt = floatArrayOf(-halfWTopFront, yTopFront, zFront)
        val frt = floatArrayOf(halfWTopFront, yTopFront, zFront)

        // Top
        quad(flt[0], flt[1], flt[2], frt[0], frt[1], frt[2], rrt[0], rrt[1], rrt[2], rlt[0], rlt[1], rlt[2], tr, tg, tb, alpha)
        // Bottom
        quad(rlb[0], rlb[1], rlb[2], rrb[0], rrb[1], rrb[2], frb[0], frb[1], frb[2], flb[0], flb[1], flb[2], r * 0.5f, g * 0.5f, b * 0.5f, alpha)
        // Front (+Z)
        quad(flb[0], flb[1], flb[2], frb[0], frb[1], frb[2], frt[0], frt[1], frt[2], flt[0], flt[1], flt[2], r, g, b, alpha)
        // Rear (-Z)
        quad(rrb[0], rrb[1], rrb[2], rlb[0], rlb[1], rlb[2], rlt[0], rlt[1], rlt[2], rrt[0], rrt[1], rrt[2], r, g, b, alpha)
        // Right (+X)
        quad(frb[0], frb[1], frb[2], rrb[0], rrb[1], rrb[2], rrt[0], rrt[1], rrt[2], frt[0], frt[1], frt[2], sr, sg, sb, alpha)
        // Left (-X)
        quad(rlb[0], rlb[1], rlb[2], flb[0], flb[1], flb[2], flt[0], flt[1], flt[2], rlt[0], rlt[1], rlt[2], sr, sg, sb, alpha)
    }

    /** Vertical cylinder (trees, pillars, lampposts, mountain rocks). */
    fun cylinderY(
        cx: Float, yBottom: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float, height: Float,
        segments: Int, color: Int, alpha: Float = 1f
    ) {
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val yTop = yBottom + height
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val x0b = cx + c0 * radiusBottom; val z0b = cz + s0 * radiusBottom
            val x1b = cx + c1 * radiusBottom; val z1b = cz + s1 * radiusBottom
            val x0t = cx + c0 * radiusTop; val z0t = cz + s0 * radiusTop
            val x1t = cx + c1 * radiusTop; val z1t = cz + s1 * radiusTop
            quad(x0b, yBottom, z0b, x1b, yBottom, z1b, x1t, yTop, z1t, x0t, yTop, z0t, r, g, b, alpha)
            if (radiusTop > 0.001f) {
                tri(cx, yTop, cz, x0t, yTop, z0t, x1t, yTop, z1t, (r * 1.1f).coerceAtMost(1f), (g * 1.1f).coerceAtMost(1f), (b * 1.1f).coerceAtMost(1f), alpha)
            }
        }
    }

    /** Horizontal cylinder along X axis (tires, rims, steering column, exhausts). */
    fun cylinderX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float,
        segments: Int, color: Int,
        sideColor: Int = color,
        alpha: Float = 1f
    ) {
        val r = ((color shr 16) and 0xFF) / 255f
        val g = ((color shr 8) and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        val sr = ((sideColor shr 16) and 0xFF) / 255f
        val sg = ((sideColor shr 8) and 0xFF) / 255f
        val sb = (sideColor and 0xFF) / 255f
        val x0 = cx - width * 0.5f
        val x1 = cx + width * 0.5f
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segments) * (Math.PI * 2.0).toFloat()
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            quad(x0, y0, z0, x0, y1, z1, x1, y1, z1, x1, y0, z0, r, g, b, alpha)
            tri(x1, cy, cz, x1, y0, z0, x1, y1, z1, sr, sg, sb, alpha)
            tri(x0, cy, cz, x0, y1, z1, x0, y0, z0, sr, sg, sb, alpha)
        }
    }

    /** Torus ring lying in X-Y plane (facing +Z / driver) for realistic steering wheel rim. */
    fun torusXY(
        cx: Float, cy: Float, cz: Float,
        majorR: Float, minorR: Float,
        majorSegs: Int, minorSegs: Int,
        color: Int,
        topAccentColor: Int = color
    ) {
        for (i in 0 until majorSegs) {
            val u0 = (i.toFloat() / majorSegs) * (Math.PI * 2.0).toFloat()
            val u1 = ((i + 1).toFloat() / majorSegs) * (Math.PI * 2.0).toFloat()
            val deg = (i.toFloat() / majorSegs) * 360f
            val col = if (deg in 80f..100f) topAccentColor else color
            val r = ((col shr 16) and 0xFF) / 255f
            val g = ((col shr 8) and 0xFF) / 255f
            val b = (col and 0xFF) / 255f

            // Flat-bottom sporty wheel shaping
            val flat0 = if (sin(u0) < -0.78f) -0.78f * majorR else sin(u0) * majorR
            val flat1 = if (sin(u1) < -0.78f) -0.78f * majorR else sin(u1) * majorR
            val cu0 = cos(u0); val cu1 = cos(u1)

            for (j in 0 until minorSegs) {
                val v0 = (j.toFloat() / minorSegs) * (Math.PI * 2.0).toFloat()
                val v1 = ((j + 1).toFloat() / minorSegs) * (Math.PI * 2.0).toFloat()
                val cv0 = cos(v0); val sv0 = sin(v0)
                val cv1 = cos(v1); val sv1 = sin(v1)

                val p00x = cx + (majorR + minorR * cv0) * cu0
                val p00y = cy + flat0 + minorR * cv0 * sin(u0)
                val p00z = cz + minorR * sv0

                val p10x = cx + (majorR + minorR * cv0) * cu1
                val p10y = cy + flat1 + minorR * cv0 * sin(u1)
                val p10z = cz + minorR * sv0

                val p11x = cx + (majorR + minorR * cv1) * cu1
                val p11y = cy + flat1 + minorR * cv1 * sin(u1)
                val p11z = cz + minorR * sv1

                val p01x = cx + (majorR + minorR * cv1) * cu0
                val p01y = cy + flat0 + minorR * cv1 * sin(u0)
                val p01z = cz + minorR * sv1

                quad(p00x, p00y, p00z, p10x, p10y, p10z, p11x, p11y, p11z, p01x, p01y, p01z, r, g, b, 1f)
            }
        }
    }

    fun build(): GpuMesh {
        val bb = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, size)
        fb.position(0)
        return GpuMesh(fb, size / FLOATS_PER_VERTEX)
    }
}

class ShaderProgram {
    var programId: Int = 0
        private set
    var uVPMatrix = -1; private set
    var uModelMatrix = -1; private set
    var uSunDir = -1; private set
    var uFogColor = -1; private set
    var uFogDensity = -1; private set
    var uAmbient = -1; private set
    var uEmissive = -1; private set
    var uSpecular = -1; private set
    var uPaintOverride = -1; private set
    var uUsePaintOverride = -1; private set
    var uCameraPos = -1; private set

    var aPosition = -1; private set
    var aNormal = -1; private set
    var aColor = -1; private set

    private val vertexSrc = """
        uniform mat4 uVPMatrix;
        uniform mat4 uModelMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec4 vColor;
        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vWorldNormal = normalize((uModelMatrix * vec4(aNormal, 0.0)).xyz);
            vColor = aColor;
            gl_Position = uVPMatrix * worldPos;
        }
    """.trimIndent()

    private val fragmentSrc = """
        precision mediump float;
        uniform vec3 uSunDir;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uAmbient;
        uniform float uEmissive;
        uniform float uSpecular;
        uniform vec3 uPaintOverride;
        uniform float uUsePaintOverride;
        uniform vec3 uCameraPos;
        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec4 vColor;
        void main() {
            vec3 baseColor = mix(vColor.rgb, uPaintOverride, uUsePaintOverride);
            vec3 n = normalize(vWorldNormal);
            vec3 l = normalize(uSunDir);
            vec3 v = normalize(uCameraPos - vWorldPos);
            float ndl = max(dot(n, l), 0.0);
            float backFill = max(dot(n, vec3(-l.x, 0.4, -l.z)), 0.0) * 0.25;
            vec3 h = normalize(l + v);
            float spec = pow(max(dot(n, h), 0.0), 36.0) * uSpecular;
            float fresnel = pow(1.0 - max(dot(n, v), 0.0), 3.0) * uSpecular * 0.45;
            vec3 lit = baseColor * (uAmbient + ndl * 0.72 + backFill + uEmissive) + vec3(spec + fresnel);
            float dist = length(uCameraPos - vWorldPos);
            float fog = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.55)), 0.0, 1.0);
            vec3 finalColor = mix(lit, uFogColor, fog);
            gl_FragColor = vec4(finalColor, vColor.a);
        }
    """.trimIndent()

    fun compile() {
        val vs = loadShader(GLES20.GL_VERTEX_SHADER, vertexSrc)
        val fs = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentSrc)
        programId = GLES20.glCreateProgram()
        GLES20.glAttachShader(programId, vs)
        GLES20.glAttachShader(programId, fs)
        GLES20.glLinkProgram(programId)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(programId, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e("ShaderProgram", "Link error: ${GLES20.glGetProgramInfoLog(programId)}")
        }
        uVPMatrix = GLES20.glGetUniformLocation(programId, "uVPMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uSunDir = GLES20.glGetUniformLocation(programId, "uSunDir")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uAmbient = GLES20.glGetUniformLocation(programId, "uAmbient")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uSpecular = GLES20.glGetUniformLocation(programId, "uSpecular")
        uPaintOverride = GLES20.glGetUniformLocation(programId, "uPaintOverride")
        uUsePaintOverride = GLES20.glGetUniformLocation(programId, "uUsePaintOverride")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aColor = GLES20.glGetAttribLocation(programId, "aColor")
    }

    private fun loadShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("ShaderProgram", "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
