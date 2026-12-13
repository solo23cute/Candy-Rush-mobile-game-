package com.example.graphics

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.CustomModelKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

object ImageTo3DGenerator {

    fun generateFromBitmap(
        source: Bitmap,
        style: CustomModelKind
    ): LoadedGltfHero {
        val tex = Bitmap.createScaledBitmap(source, 512, 512, true)
        val mesh = when (style) {
            CustomModelKind.IMAGE_3D_ORB -> MeshBuilder.sphere(1f, 28, 20)
            CustomModelKind.IMAGE_3D_BLOCK -> MeshBuilder.box(1.5f, 1.5f, 1.5f)
            else -> buildReliefCutoutMesh(tex)
        }
        return GltfMeshLoader.normalizeHeroMesh(mesh, tex)
    }

    /**
     * Converts any 2D Bitmap into a plump, double-sided 3D extruded & puffed cutout mesh.
     * Transparent regions (or uniform studio backdrop if opaque) are carved away so the
     * image subject pops out as a chunky 3D toy character with clean side walls and UVs.
     */
    private fun buildReliefCutoutMesh(bitmap: Bitmap): MeshData {
        val grid = 44
        val sample = Bitmap.createScaledBitmap(bitmap, grid, grid, true)
        val pixels = IntArray(grid * grid)
        sample.getPixels(pixels, 0, grid, 0, 0, grid, grid)
        sample.recycle()

        // Detect whether image has transparency
        var transparentCount = 0
        for (c in pixels) {
            if (((c ushr 24) and 0xFF) < 40) transparentCount++
        }

        val mask = BooleanArray(grid * grid)
        if (transparentCount > (grid * grid) / 14) {
            for (i in pixels.indices) {
                mask[i] = ((pixels[i] ushr 24) and 0xFF) >= 40
            }
        } else {
            // Check outer border for uniform studio background color
            val corner = pixels[0]
            val cr = Color.red(corner); val cg = Color.green(corner); val cb = Color.blue(corner)
            var bgCount = 0
            for (y in 0 until grid) {
                for (x in 0 until grid) {
                    val c = pixels[y * grid + x]
                    val dr = abs(Color.red(c) - cr)
                    val dg = abs(Color.green(c) - cg)
                    val db = abs(Color.blue(c) - cb)
                    val isBg = (dr + dg + db) < 55
                    if (isBg) bgCount++
                    mask[y * grid + x] = !isBg
                }
            }
            val fgCount = pixels.size - bgCount
            // If backdrop detection removed too much or nothing, keep full rounded sticker silhouette
            if (fgCount < pixels.size / 6 || bgCount < pixels.size / 10) {
                for (y in 0 until grid) {
                    for (x in 0 until grid) {
                        val nx = (x + 0.5f) / grid * 2f - 1f
                        val ny = (y + 0.5f) / grid * 2f - 1f
                        mask[y * grid + x] = (abs(nx) <= 0.92f && abs(ny) <= 0.92f && (nx * nx + ny * ny) <= 1.45f)
                    }
                }
            }
        }

        // Compute distance-to-outside field on cell centers (grid x grid)
        val dist = FloatArray(grid * grid) { 0f }
        for (i in pixels.indices) {
            if (mask[i]) dist[i] = 999f
        }
        // 2-pass Chamfer distance
        for (y in 0 until grid) {
            for (x in 0 until grid) {
                val idx = y * grid + x
                if (!mask[idx]) continue
                var d = dist[idx]
                if (x > 0) d = min(d, dist[idx - 1] + 1f) else d = min(d, 1f)
                if (y > 0) d = min(d, dist[idx - grid] + 1f) else d = min(d, 1f)
                dist[idx] = d
            }
        }
        for (y in grid - 1 downTo 0) {
            for (x in grid - 1 downTo 0) {
                val idx = y * grid + x
                if (!mask[idx]) continue
                var d = dist[idx]
                if (x < grid - 1) d = min(d, dist[idx + 1] + 1f) else d = min(d, 1f)
                if (y < grid - 1) d = min(d, dist[idx + grid] + 1f) else d = min(d, 1f)
                dist[idx] = d
            }
        }

        var maxDist = 1f
        for (d in dist) if (d > maxDist) maxDist = d

        val vRow = grid + 1
        val vCount = vRow * vRow
        val zHeight = FloatArray(vCount)
        val vx = FloatArray(vCount)
        val vy = FloatArray(vCount)
        val vu = FloatArray(vCount)
        val vv = FloatArray(vCount)

        for (y in 0..grid) {
            for (x in 0..grid) {
                val vi = y * vRow + x
                vu[vi] = x.toFloat() / grid
                vv[vi] = y.toFloat() / grid
                vx[vi] = (vu[vi] - 0.5f) * 2f
                vy[vi] = (0.5f - vv[vi]) * 2f

                // Average adjacent active cells
                var sumD = 0f
                var hits = 0
                for (dy in -1..0) {
                    for (dx in -1..0) {
                        val cx = x + dx
                        val cy = y + dy
                        if (cx in 0 until grid && cy in 0 until grid && mask[cy * grid + cx]) {
                            sumD += dist[cy * grid + cx]
                            hits++
                        }
                    }
                }
                zHeight[vi] = if (hits == 4) {
                    val norm = (sumD / 4f / maxDist).coerceIn(0f, 1f)
                    0.16f + 0.42f * sqrt(norm)
                } else {
                    0.12f
                }
            }
        }

        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()

        fun addVertex(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Int {
            val id = verts.size / 8
            verts.add(px); verts.add(py); verts.add(pz)
            verts.add(nx); verts.add(ny); verts.add(nz)
            verts.add(u); verts.add(v)
            return id
        }

        val frontVerts = IntArray(vCount) { -1 }
        val backVerts = IntArray(vCount) { -1 }

        fun getFront(vi: Int): Int {
            if (frontVerts[vi] >= 0) return frontVerts[vi]
            val id = addVertex(vx[vi], vy[vi], zHeight[vi], 0f, 0f, 1f, vu[vi], vv[vi])
            frontVerts[vi] = id
            return id
        }

        fun getBack(vi: Int): Int {
            if (backVerts[vi] >= 0) return backVerts[vi]
            val id = addVertex(vx[vi], vy[vi], -zHeight[vi], 0f, 0f, -1f, vu[vi], vv[vi])
            backVerts[vi] = id
            return id
        }

        // Front & back faces + perimeter side walls
        for (y in 0 until grid) {
            for (x in 0 until grid) {
                if (!mask[y * grid + x]) continue
                val i00 = y * vRow + x
                val i10 = y * vRow + x + 1
                val i01 = (y + 1) * vRow + x
                val i11 = (y + 1) * vRow + x + 1

                // Front (+Z)
                val f00 = getFront(i00); val f10 = getFront(i10)
                val f01 = getFront(i01); val f11 = getFront(i11)
                inds.add(f00); inds.add(f01); inds.add(f11)
                inds.add(f00); inds.add(f11); inds.add(f10)

                // Back (-Z)
                val b00 = getBack(i00); val b10 = getBack(i10)
                val b01 = getBack(i01); val b11 = getBack(i11)
                inds.add(b00); inds.add(b11); inds.add(b01)
                inds.add(b00); inds.add(b10); inds.add(b11)

                fun addWall(a: Int, b: Int, nx: Float, ny: Float) {
                    val wfA = addVertex(vx[a], vy[a], zHeight[a], nx, ny, 0f, vu[a], vv[a])
                    val wfB = addVertex(vx[b], vy[b], zHeight[b], nx, ny, 0f, vu[b], vv[b])
                    val wbB = addVertex(vx[b], vy[b], -zHeight[b], nx, ny, 0f, vu[b], vv[b])
                    val wbA = addVertex(vx[a], vy[a], -zHeight[a], nx, ny, 0f, vu[a], vv[a])
                    inds.add(wfA); inds.add(wbA); inds.add(wbB)
                    inds.add(wfA); inds.add(wbB); inds.add(wfB)
                }

                // Boundary edges
                if (x == 0 || !mask[y * grid + (x - 1)]) addWall(i01, i00, -1f, 0f)
                if (x == grid - 1 || !mask[y * grid + (x + 1)]) addWall(i10, i11, 1f, 0f)
                if (y == 0 || !mask[(y - 1) * grid + x]) addWall(i00, i10, 0f, 1f)
                if (y == grid - 1 || !mask[(y + 1) * grid + x]) addWall(i11, i01, 0f, -1f)
            }
        }

        // Smooth front/back vertex normals for nice 3D shading on puffy pillow surface
        val vArr = verts.toFloatArray()
        val iArr = inds.toIntArray()
        val accN = FloatArray(vArr.size / 8 * 3)
        var t = 0
        while (t + 2 < iArr.size) {
            val ia = iArr[t]; val ib = iArr[t + 1]; val ic = iArr[t + 2]
            val ax = vArr[ia * 8]; val ay = vArr[ia * 8 + 1]; val az = vArr[ia * 8 + 2]
            val ux = vArr[ib * 8] - ax; val uy = vArr[ib * 8 + 1] - ay; val uz = vArr[ib * 8 + 2] - az
            val vx2 = vArr[ic * 8] - ax; val vy2 = vArr[ic * 8 + 1] - ay; val vz2 = vArr[ic * 8 + 2] - az
            val nx = uy * vz2 - uz * vy2
            val ny = uz * vx2 - ux * vz2
            val nz = ux * vy2 - uy * vx2
            accN[ia * 3] += nx; accN[ia * 3 + 1] += ny; accN[ia * 3 + 2] += nz
            accN[ib * 3] += nx; accN[ib * 3 + 1] += ny; accN[ib * 3 + 2] += nz
            accN[ic * 3] += nx; accN[ic * 3 + 1] += ny; accN[ic * 3 + 2] += nz
            t += 3
        }
        val totalV = vArr.size / 8
        for (vi in 0 until totalV) {
            val nx = accN[vi * 3]; val ny = accN[vi * 3 + 1]; val nz = accN[vi * 3 + 2]
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l > 1e-5f) {
                vArr[vi * 8 + 3] = nx / l
                vArr[vi * 8 + 4] = ny / l
                vArr[vi * 8 + 5] = nz / l
            }
        }
        return MeshData(vArr, iArr)
    }
}
