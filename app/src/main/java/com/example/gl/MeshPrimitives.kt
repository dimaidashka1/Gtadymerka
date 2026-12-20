package com.example.gl

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MeshBuffer(data: FloatArray) {
    val vertexCount: Int = data.size / 8
    val buffer: FloatBuffer = ByteBuffer
        .allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    private var vboId: Int = 0

    fun uploadToGpu() {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        if (ids[0] != 0) {
            vboId = ids[0]
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            buffer.position(0)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertexCount * 32, buffer, GLES20.GL_STATIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    fun draw(shader: ShaderProgram) {
        if (shader.lastBoundMesh !== this) {
            shader.lastBoundMesh = this
            if (vboId != 0) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                if (shader.aPosition >= 0) {
                    GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, 32, 0)
                }
                if (shader.aNormal >= 0) {
                    GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, 32, 12)
                }
                if (shader.aTexCoord >= 0) {
                    GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, 32, 24)
                }
            } else {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                if (shader.aPosition >= 0) {
                    buffer.position(0)
                    GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, 32, buffer)
                }
                if (shader.aNormal >= 0) {
                    buffer.position(3)
                    GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, 32, buffer)
                }
                if (shader.aTexCoord >= 0) {
                    buffer.position(6)
                    GLES20.glVertexAttribPointer(shader.aTexCoord, 2, GLES20.GL_FLOAT, false, 32, buffer)
                }
            }
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }
}

object MeshPrimitives {
    @Volatile var isReady: Boolean = false
        private set
    lateinit var cube: MeshBuffer
    lateinit var frontFaceQuad: MeshBuffer
    lateinit var flatQuad: MeshBuffer
    lateinit var cylinder: MeshBuffer
    lateinit var cone: MeshBuffer
    lateinit var gableRoof: MeshBuffer
    lateinit var rampWedge: MeshBuffer
    lateinit var openCylinder: MeshBuffer
    lateinit var sphereLow: MeshBuffer
    lateinit var steeringWheelRim: MeshBuffer

    fun init() {
        cube = buildCube().apply { uploadToGpu() }
        frontFaceQuad = buildFrontFaceQuad().apply { uploadToGpu() }
        flatQuad = buildFlatQuad().apply { uploadToGpu() }
        cylinder = buildCylinder(14, closed = true).apply { uploadToGpu() }
        openCylinder = buildCylinder(18, closed = false).apply { uploadToGpu() }
        cone = buildCone(12).apply { uploadToGpu() }
        gableRoof = buildGableRoof().apply { uploadToGpu() }
        rampWedge = buildRampWedge().apply { uploadToGpu() }
        sphereLow = buildSphere(10, 7).apply { uploadToGpu() }
        steeringWheelRim = buildTorus(majorR = 0.5f, minorR = 0.068f, majorSegs = 36, minorSegs = 12).apply { uploadToGpu() }
        isReady = true
    }

    private fun MutableList<Float>.vert(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
    ) {
        add(x); add(y); add(z)
        add(nx); add(ny); add(nz)
        add(u); add(v)
    }

    private fun buildCube(): MeshBuffer {
        val d = mutableListOf<Float>()
        fun face(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
        ) {
            d.vert(x0, y0, z0, nx, ny, nz, 0f, 1f)
            d.vert(x1, y1, z1, nx, ny, nz, 1f, 1f)
            d.vert(x2, y2, z2, nx, ny, nz, 1f, 0f)
            d.vert(x0, y0, z0, nx, ny, nz, 0f, 1f)
            d.vert(x2, y2, z2, nx, ny, nz, 1f, 0f)
            d.vert(x3, y3, z3, nx, ny, nz, 0f, 0f)
        }
        val h = 0.5f
        face(-h, -h, h, h, -h, h, h, h, h, -h, h, h, 0f, 0f, 1f)
        face(h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h, 0f, 0f, -1f)
        face(h, -h, h, h, -h, -h, h, h, -h, h, h, h, 1f, 0f, 0f)
        face(-h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h, -1f, 0f, 0f)
        face(-h, h, h, h, h, h, h, h, -h, -h, h, -h, 0f, 1f, 0f)
        face(-h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h, 0f, -1f, 0f)
        return MeshBuffer(d.toFloatArray())
    }

    private fun buildFrontFaceQuad(): MeshBuffer {
        val d = mutableListOf<Float>()
        val h = 0.5f
        d.vert(-h, -h, 0f, 0f, 0f, 1f, 0f, 1f)
        d.vert(h, -h, 0f, 0f, 0f, 1f, 1f, 1f)
        d.vert(h, h, 0f, 0f, 0f, 1f, 1f, 0f)
        d.vert(-h, -h, 0f, 0f, 0f, 1f, 0f, 1f)
        d.vert(h, h, 0f, 0f, 0f, 1f, 1f, 0f)
        d.vert(-h, h, 0f, 0f, 0f, 1f, 0f, 0f)
        return MeshBuffer(d.toFloatArray())
    }

    private fun buildFlatQuad(): MeshBuffer {
        val d = mutableListOf<Float>()
        val h = 0.5f
        d.vert(-h, 0f, h, 0f, 1f, 0f, 0f, 1f)
        d.vert(h, 0f, h, 0f, 1f, 0f, 1f, 1f)
        d.vert(h, 0f, -h, 0f, 1f, 0f, 1f, 0f)
        d.vert(-h, 0f, h, 0f, 1f, 0f, 0f, 1f)
        d.vert(h, 0f, -h, 0f, 1f, 0f, 1f, 0f)
        d.vert(-h, 0f, -h, 0f, 1f, 0f, 0f, 0f)
        return MeshBuffer(d.toFloatArray())
    }

    private fun buildCylinder(segments: Int, closed: Boolean): MeshBuffer {
        val d = mutableListOf<Float>()
        val r = 0.5f
        val h = 0.5f
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val u0 = i.toFloat() / segments
            val u1 = (i + 1).toFloat() / segments

            d.vert(c0 * r, -h, s0 * r, c0, 0f, s0, u0, 1f)
            d.vert(c1 * r, -h, s1 * r, c1, 0f, s1, u1, 1f)
            d.vert(c1 * r, h, s1 * r, c1, 0f, s1, u1, 0f)
            d.vert(c0 * r, -h, s0 * r, c0, 0f, s0, u0, 1f)
            d.vert(c1 * r, h, s1 * r, c1, 0f, s1, u1, 0f)
            d.vert(c0 * r, h, s0 * r, c0, 0f, s0, u0, 0f)

            if (closed) {
                d.vert(0f, h, 0f, 0f, 1f, 0f, 0.5f, 0.5f)
                d.vert(c1 * r, h, s1 * r, 0f, 1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
                d.vert(c0 * r, h, s0 * r, 0f, 1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)

                d.vert(0f, -h, 0f, 0f, -1f, 0f, 0.5f, 0.5f)
                d.vert(c0 * r, -h, s0 * r, 0f, -1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)
                d.vert(c1 * r, -h, s1 * r, 0f, -1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
            }
        }
        return MeshBuffer(d.toFloatArray())
    }

    private fun buildCone(segments: Int): MeshBuffer {
        val d = mutableListOf<Float>()
        val r = 0.5f
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nm = (a0 + a1) * 0.5f
            d.vert(c0 * r, -0.5f, s0 * r, cos(nm), 0.45f, sin(nm), 0f, 1f)
            d.vert(c1 * r, -0.5f, s1 * r, cos(nm), 0.45f, sin(nm), 1f, 1f)
            d.vert(0f, 0.5f, 0f, cos(nm), 0.65f, sin(nm), 0.5f, 0f)
        }
        return MeshBuffer(d.toFloatArray())
    }

    private fun buildGableRoof(): MeshBuffer {
        val d = mutableListOf<Float>()
        val h = 0.5f
        d.vert(-h, -h, -h, -0.7f, 0.7f, 0f, 0f, 1f)
        d.vert(-h, -h, h, -0.7f, 0.7f, 0f, 1f, 1f)
        d.vert(0f, h, h, -0.7f, 0.7f, 0f, 1f, 0f)
        d.vert(-h, -h, -h, -0.7f, 0.7f, 0f, 0f, 1f)
        d.vert(0f, h, h, -0.7f, 0.7f, 0f, 1f, 0f)
        d.vert(0f, h, -h, -0.7f, 0.7f, 0f, 0f, 0f)
        d.vert(h, -h, h, 0.7f, 0.7f, 0f, 0f, 1f)
        d.vert(h, -h, -h, 0.7f, 0.7f, 0f, 1f, 1f)
        d.vert(0f, h, -h, 0.7f, 0.7f, 0f, 1f, 0f)
        d.vert(h, -h, h, 0.7f, 0.7f, 0f, 0f, 1f)
        d.vert(0f, h, -h, 0.7f, 0.7f, 0f, 1f, 0f)
        d.vert(0f, h, h, 0.7f, 0.7f, 0f, 0f, 0f)
        d.vert(-h, -h, h, 0f, 0f, 1f, 0f, 1f)
        d.vert(h, -h, h, 0f, 0f, 1f, 1f, 1f)
        d.vert(0f, h, h, 0f, 0f, 1f, 0.5f, 0f)
        d.vert(h, -h, -h, 0f, 0f, -1f, 0f, 1f)
        d.vert(-h, -h, -h, 0f, 0f, -1f, 1f, 1f)
        d.vert(0f, h, -h, 0f, 0f, -1f, 0.5f, 0f)
        return MeshBuffer(d.toFloatArray())
    }

    private fun buildRampWedge(): MeshBuffer {
        val d = mutableListOf<Float>()
        val h = 0.5f
        d.vert(-h, -h, -h, 0f, 0.75f, -0.66f, 0f, 1f)
        d.vert(h, -h, -h, 0f, 0.75f, -0.66f, 1f, 1f)
        d.vert(h, h, h, 0f, 0.75f, -0.66f, 1f, 0f)
        d.vert(-h, -h, -h, 0f, 0.75f, -0.66f, 0f, 1f)
        d.vert(h, h, h, 0f, 0.75f, -0.66f, 1f, 0f)
        d.vert(-h, h, h, 0f, 0.75f, -0.66f, 0f, 0f)
        d.vert(-h, -h, h, 0f, 0f, 1f, 0f, 1f)
        d.vert(h, -h, h, 0f, 0f, 1f, 1f, 1f)
        d.vert(h, h, h, 0f, 0f, 1f, 1f, 0f)
        d.vert(-h, -h, h, 0f, 0f, 1f, 0f, 1f)
        d.vert(h, h, h, 0f, 0f, 1f, 1f, 0f)
        d.vert(-h, h, h, 0f, 0f, 1f, 0f, 0f)
        d.vert(-h, -h, -h, -1f, 0f, 0f, 0f, 1f)
        d.vert(-h, h, h, -1f, 0f, 0f, 1f, 0f)
        d.vert(-h, -h, h, -1f, 0f, 0f, 1f, 1f)
        d.vert(h, -h, h, 1f, 0f, 0f, 0f, 1f)
        d.vert(h, h, h, 1f, 0f, 0f, 0f, 0f)
        d.vert(h, -h, -h, 1f, 0f, 0f, 1f, 1f)
        return MeshBuffer(d.toFloatArray())
    }

    private fun buildSphere(slices: Int, stacks: Int): MeshBuffer {
        val d = mutableListOf<Float>()
        val r = 0.5f
        for (i in 0 until stacks) {
            val phi0 = PI.toFloat() * (-0.5f + i.toFloat() / stacks)
            val phi1 = PI.toFloat() * (-0.5f + (i + 1).toFloat() / stacks)
            for (j in 0 until slices) {
                val th0 = 2f * PI.toFloat() * (j.toFloat() / slices)
                val th1 = 2f * PI.toFloat() * ((j + 1).toFloat() / slices)
                val x00 = cos(phi0) * cos(th0); val y00 = sin(phi0); val z00 = cos(phi0) * sin(th0)
                val x10 = cos(phi1) * cos(th0); val y10 = sin(phi1); val z10 = cos(phi1) * sin(th0)
                val x11 = cos(phi1) * cos(th1); val y11 = sin(phi1); val z11 = cos(phi1) * sin(th1)
                val x01 = cos(phi0) * cos(th1); val y01 = sin(phi0); val z01 = cos(phi0) * sin(th1)

                d.vert(x00 * r, y00 * r, z00 * r, x00, y00, z00, j.toFloat() / slices, i.toFloat() / stacks)
                d.vert(x10 * r, y10 * r, z10 * r, x10, y10, z10, j.toFloat() / slices, (i + 1).toFloat() / stacks)
                d.vert(x11 * r, y11 * r, z11 * r, x11, y11, z11, (j + 1).toFloat() / slices, (i + 1).toFloat() / stacks)

                d.vert(x00 * r, y00 * r, z00 * r, x00, y00, z00, j.toFloat() / slices, i.toFloat() / stacks)
                d.vert(x11 * r, y11 * r, z11 * r, x11, y11, z11, (j + 1).toFloat() / slices, (i + 1).toFloat() / stacks)
                d.vert(x01 * r, y01 * r, z01 * r, x01, y01, z01, (j + 1).toFloat() / slices, i.toFloat() / stacks)
            }
        }
        return MeshBuffer(d.toFloatArray())
    }

    /**
     * Smooth solid 3D torus in the XY plane around the Z axis (for steering wheel rims).
     */
    private fun buildTorus(majorR: Float, minorR: Float, majorSegs: Int, minorSegs: Int): MeshBuffer {
        val d = mutableListOf<Float>()
        val twoPi = (2.0 * PI).toFloat()
        for (i in 0 until majorSegs) {
            val u0 = i.toFloat() / majorSegs
            val u1 = (i + 1).toFloat() / majorSegs
            val th0 = u0 * twoPi
            val th1 = u1 * twoPi
            val c0 = cos(th0); val s0 = sin(th0)
            val c1 = cos(th1); val s1 = sin(th1)
            for (j in 0 until minorSegs) {
                val v0 = j.toFloat() / minorSegs
                val v1 = (j + 1).toFloat() / minorSegs
                val ph0 = v0 * twoPi
                val ph1 = v1 * twoPi
                val cp0 = cos(ph0); val sp0 = sin(ph0)
                val cp1 = cos(ph1); val sp1 = sin(ph1)

                fun addPt(ct: Float, st: Float, cp: Float, sp: Float, u: Float, v: Float) {
                    val rr = majorR + minorR * cp
                    d.vert(rr * ct, rr * st, minorR * sp, cp * ct, cp * st, sp, u, v)
                }

                addPt(c0, s0, cp0, sp0, u0, v0)
                addPt(c1, s1, cp0, sp0, u1, v0)
                addPt(c1, s1, cp1, sp1, u1, v1)

                addPt(c0, s0, cp0, sp0, u0, v0)
                addPt(c1, s1, cp1, sp1, u1, v1)
                addPt(c0, s0, cp1, sp1, u0, v1)
            }
        }
        return MeshBuffer(d.toFloatArray())
    }
}
