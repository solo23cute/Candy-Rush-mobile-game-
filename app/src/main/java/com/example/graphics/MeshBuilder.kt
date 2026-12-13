package com.example.graphics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class MeshData(
    val vertices: FloatArray, // interleaved x, y, z, nx, ny, nz, u, v
    val indices: IntArray
)

object MeshBuilder {
    fun box(w: Float = 1f, h: Float = 1f, d: Float = 1f): MeshData {
        val hw = w * 0.5f; val hh = h * 0.5f; val hd = d * 0.5f
        val verts = ArrayList<Float>(24 * 8)
        val inds = ArrayList<Int>(36)

        fun face(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            val base = verts.size / 8
            fun v(x: Float, y: Float, z: Float, u: Float, vv: Float) {
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(nx); verts.add(ny); verts.add(nz)
                verts.add(u); verts.add(vv)
            }
            v(ax, ay, az, 0f, 1f)
            v(bx, by, bz, 1f, 1f)
            v(cx, cy, cz, 1f, 0f)
            v(dx, dy, dz, 0f, 0f)
            inds.add(base); inds.add(base + 1); inds.add(base + 2)
            inds.add(base); inds.add(base + 2); inds.add(base + 3)
        }

        // +Z, -Z, +X, -X, +Y, -Y
        face(-hw, -hh, hd, hw, -hh, hd, hw, hh, hd, -hw, hh, hd, 0f, 0f, 1f)
        face(hw, -hh, -hd, -hw, -hh, -hd, -hw, hh, -hd, hw, hh, -hd, 0f, 0f, -1f)
        face(hw, -hh, hd, hw, -hh, -hd, hw, hh, -hd, hw, hh, hd, 1f, 0f, 0f)
        face(-hw, -hh, -hd, -hw, -hh, hd, -hw, hh, hd, -hw, hh, -hd, -1f, 0f, 0f)
        face(-hw, hh, hd, hw, hh, hd, hw, hh, -hd, -hw, hh, -hd, 0f, 1f, 0f)
        face(-hw, -hh, -hd, hw, -hh, -hd, hw, -hh, hd, -hw, -hh, hd, 0f, -1f, 0f)

        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun plane(w: Float = 1f, h: Float = 1f, repeatU: Float = 1f, repeatV: Float = 1f): MeshData {
        val hw = w * 0.5f; val hh = h * 0.5f
        val verts = floatArrayOf(
            -hw, -hh, 0f, 0f, 0f, 1f, 0f, repeatV,
            hw, -hh, 0f, 0f, 0f, 1f, repeatU, repeatV,
            hw, hh, 0f, 0f, 0f, 1f, repeatU, 0f,
            -hw, hh, 0f, 0f, 0f, 1f, 0f, 0f
        )
        val inds = intArrayOf(0, 1, 2, 0, 2, 3)
        return MeshData(verts, inds)
    }

    fun sphere(radius: Float = 1f, segW: Int = 16, segH: Int = 12): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        for (y in 0..segH) {
            val v = y.toFloat() / segH
            val phi = v * PI.toFloat()
            for (x in 0..segW) {
                val u = x.toFloat() / segW
                val theta = u * 2f * PI.toFloat()
                val nx = -cos(theta) * sin(phi)
                val ny = cos(phi)
                val nz = sin(theta) * sin(phi)
                verts.add(nx * radius); verts.add(ny * radius); verts.add(nz * radius)
                verts.add(nx); verts.add(ny); verts.add(nz)
                verts.add(u); verts.add(1f - v)
            }
        }
        val row = segW + 1
        for (y in 0 until segH) {
            for (x in 0 until segW) {
                val a = y * row + x
                val b = a + row
                val c = b + 1
                val d = a + 1
                if (y != 0) {
                    inds.add(a); inds.add(b); inds.add(d)
                }
                if (y != segH - 1) {
                    inds.add(b); inds.add(c); inds.add(d)
                }
            }
        }
        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun cylinder(radiusTop: Float, radiusBottom: Float, height: Float, segs: Int = 16): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        val halfH = height * 0.5f
        val slope = (radiusBottom - radiusTop) / height
        for (y in 0..1) {
            val py = if (y == 0) halfH else -halfH
            val r = if (y == 0) radiusTop else radiusBottom
            val v = y.toFloat()
            for (x in 0..segs) {
                val u = x.toFloat() / segs
                val theta = u * 2f * PI.toFloat()
                val sx = sin(theta)
                val cz = cos(theta)
                val len = sqrt(1f + slope * slope)
                verts.add(r * sx); verts.add(py); verts.add(r * cz)
                verts.add(sx / len); verts.add(slope / len); verts.add(cz / len)
                verts.add(u); verts.add(v)
            }
        }
        val row = segs + 1
        for (x in 0 until segs) {
            val a = x; val b = x + row; val c = b + 1; val d = a + 1
            inds.add(a); inds.add(b); inds.add(d)
            inds.add(b); inds.add(c); inds.add(d)
        }
        // caps
        fun cap(top: Boolean) {
            val r = if (top) radiusTop else radiusBottom
            if (r <= 0.001f) return
            val ny = if (top) 1f else -1f
            val py = if (top) halfH else -halfH
            val center = verts.size / 8
            verts.add(0f); verts.add(py); verts.add(0f)
            verts.add(0f); verts.add(ny); verts.add(0f)
            verts.add(0.5f); verts.add(0.5f)
            val start = verts.size / 8
            for (x in 0..segs) {
                val theta = (x.toFloat() / segs) * 2f * PI.toFloat()
                val sx = sin(theta); val cz = cos(theta)
                verts.add(r * sx); verts.add(py); verts.add(r * cz)
                verts.add(0f); verts.add(ny); verts.add(0f)
                verts.add(0.5f + sx * 0.5f); verts.add(0.5f + cz * 0.5f)
            }
            for (x in 0 until segs) {
                if (top) {
                    inds.add(center); inds.add(start + x); inds.add(start + x + 1)
                } else {
                    inds.add(center); inds.add(start + x + 1); inds.add(start + x)
                }
            }
        }
        cap(true); cap(false)
        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun cone(radius: Float, height: Float, segs: Int = 12): MeshData =
        cylinder(0f, radius, height, segs)

    fun torus(radius: Float, tube: Float, radialSegs: Int = 10, tubularSegs: Int = 24, arc: Float = 2f * PI.toFloat()): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        for (j in 0..radialSegs) {
            for (i in 0..tubularSegs) {
                val u = (i.toFloat() / tubularSegs) * arc
                val v = (j.toFloat() / radialSegs) * 2f * PI.toFloat()
                val px = (radius + tube * cos(v)) * cos(u)
                val py = (radius + tube * cos(v)) * sin(u)
                val pz = tube * sin(v)
                val cx = radius * cos(u)
                val cy = radius * sin(u)
                var nx = px - cx; var ny = py - cy; var nz = pz
                val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                nx /= len; ny /= len; nz /= len
                verts.add(px); verts.add(py); verts.add(pz)
                verts.add(nx); verts.add(ny); verts.add(nz)
                verts.add(i.toFloat() / tubularSegs); verts.add(j.toFloat() / radialSegs)
            }
        }
        val row = tubularSegs + 1
        for (j in 0 until radialSegs) {
            for (i in 0 until tubularSegs) {
                val a = row * j + i
                val b = row * (j + 1) + i
                val c = row * (j + 1) + i + 1
                val d = row * j + i + 1
                inds.add(a); inds.add(b); inds.add(d)
                inds.add(b); inds.add(c); inds.add(d)
            }
        }
        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun ring(innerR: Float, outerR: Float, segs: Int = 24): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * 2f * PI.toFloat()
            val ca = cos(a); val sa = sin(a)
            verts.add(innerR * ca); verts.add(innerR * sa); verts.add(0f)
            verts.add(0f); verts.add(0f); verts.add(1f)
            verts.add(0f); verts.add(i.toFloat() / segs)
            verts.add(outerR * ca); verts.add(outerR * sa); verts.add(0f)
            verts.add(0f); verts.add(0f); verts.add(1f)
            verts.add(1f); verts.add(i.toFloat() / segs)
        }
        for (i in 0 until segs) {
            val k = i * 2
            inds.add(k); inds.add(k + 1); inds.add(k + 3)
            inds.add(k); inds.add(k + 3); inds.add(k + 2)
        }
        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun discCircle(radius: Float, segs: Int = 24): MeshData {
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        verts.add(0f); verts.add(0f); verts.add(0f)
        verts.add(0f); verts.add(0f); verts.add(1f)
        verts.add(0.5f); verts.add(0.5f)
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * 2f * PI.toFloat()
            val ca = cos(a); val sa = sin(a)
            verts.add(radius * ca); verts.add(radius * sa); verts.add(0f)
            verts.add(0f); verts.add(0f); verts.add(1f)
            verts.add(0.5f + ca * 0.5f); verts.add(0.5f + sa * 0.5f)
        }
        for (i in 1..segs) {
            inds.add(0); inds.add(i); inds.add(i + 1)
        }
        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun rampWedge(len: Float = 3.6f, height: Float = 1.7f, width: Float = 2.6f): MeshData {
        val hw = width * 0.5f
        val hl = len * 0.5f
        // triangle in YZ plane extruded along X [-hw, hw]
        // bottom front (+hl, 0), bottom back (-hl, 0), top back (-hl, height)
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        fun addTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= l; ny /= l; nz /= l
            val base = verts.size / 8
            verts.add(x0); verts.add(y0); verts.add(z0); verts.add(nx); verts.add(ny); verts.add(nz); verts.add(0f); verts.add(0f)
            verts.add(x1); verts.add(y1); verts.add(z1); verts.add(nx); verts.add(ny); verts.add(nz); verts.add(1f); verts.add(0f)
            verts.add(x2); verts.add(y2); verts.add(z2); verts.add(nx); verts.add(ny); verts.add(nz); verts.add(0.5f); verts.add(1f)
            inds.add(base); inds.add(base + 1); inds.add(base + 2)
        }
        // Left & right sides
        addTri(-hw, 0f, hl, -hw, 0f, -hl, -hw, height, -hl)
        addTri(hw, 0f, -hl, hw, 0f, hl, hw, height, -hl)
        // Slope top
        addTri(-hw, 0f, hl, hw, 0f, hl, hw, height, -hl)
        addTri(-hw, 0f, hl, hw, height, -hl, -hw, height, -hl)
        // Back wall
        addTri(-hw, 0f, -hl, hw, 0f, -hl, hw, height, -hl)
        addTri(-hw, 0f, -hl, hw, height, -hl, -hw, height, -hl)
        // Bottom
        addTri(-hw, 0f, -hl, -hw, 0f, hl, hw, 0f, hl)
        addTri(-hw, 0f, -hl, hw, 0f, hl, hw, 0f, -hl)
        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }

    fun crystalShard(radius: Float = 0.45f, height: Float = 2.0f, sides: Int = 6): MeshData {
        // Faceted hexagonal prism base + tapered crystal point
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        val midY = height * 0.68f
        for (i in 0 until sides) {
            val a0 = (i.toFloat() / sides) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / sides) * 2f * PI.toFloat()
            val nx = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            val x0 = cos(a0) * radius; val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius; val z1 = sin(a1) * radius
            val tx0 = x0 * 0.72f; val tz0 = z0 * 0.72f
            val tx1 = x1 * 0.72f; val tz1 = z1 * 0.72f
            val b = verts.size / 8
            fun v(px: Float, py: Float, pz: Float, unx: Float, uny: Float, unz: Float, u: Float, vv: Float) {
                verts.add(px); verts.add(py); verts.add(pz)
                verts.add(unx); verts.add(uny); verts.add(unz)
                verts.add(u); verts.add(vv)
            }
            v(x0, 0f, z0, nx, 0.1f, nz, 0f, 1f)
            v(x1, 0f, z1, nx, 0.1f, nz, 1f, 1f)
            v(tx1, midY, tz1, nx, 0.25f, nz, 1f, 0.3f)
            v(tx0, midY, tz0, nx, 0.25f, nz, 0f, 0.3f)
            v(0f, height, 0f, nx * 0.6f, 0.8f, nz * 0.6f, 0.5f, 0f)
            inds.add(b); inds.add(b + 1); inds.add(b + 2)
            inds.add(b); inds.add(b + 2); inds.add(b + 3)
            inds.add(b + 3); inds.add(b + 2); inds.add(b + 4)
        }
        return MeshData(verts.toFloatArray(), inds.toIntArray())
    }
}
