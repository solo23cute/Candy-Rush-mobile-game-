package com.example.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.opengl.Matrix
import android.util.Base64
import com.example.data.PhysicsConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

/** One eye of a hero model, as a ball that sits in the face. */
data class HeroEye(
    val x: Float,
    val y: Float,
    val z: Float,
    val nx: Float,
    val ny: Float,
    val nz: Float,
    val radius: Float
)

data class LoadedGltfHero(
    val mesh: MeshData,
    val baseColor: Bitmap?,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val offsetZ: Float,
    val heroRadius: Float,
    val eyes: List<HeroEye> = emptyList()
)

object GltfMeshLoader {

    fun normalizeHeroMesh(
        mesh: MeshData,
        baseColor: Bitmap?,
        storedEyes: List<HeroEye> = emptyList(),
        useFaceEyes: Boolean = false,
        faceEyeHeight: Float = FACE_EYE_HEIGHT
    ): LoadedGltfHero {
        val verts = mesh.vertices
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE

        var i = 0
        while (i + 7 < verts.size) {
            val px = verts[i]
            val py = verts[i + 1]
            val pz = verts[i + 2]
            if (px < minX) minX = px; if (px > maxX) maxX = px
            if (py < minY) minY = py; if (py > maxY) maxY = py
            if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
            i += 8
        }

        if (minX > maxX) {
            minX = -1f; maxX = 1f; minY = -1f; maxY = 1f; minZ = -1f; maxZ = 1f
        }

        val sizeX = maxX - minX
        val sizeY = maxY - minY
        val sizeZ = maxZ - minZ
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val maxDim = max(sizeX, max(sizeY, sizeZ)).coerceAtLeast(0.001f)
        val scale = (PhysicsConfig.BALL_R * 2f * 1.06f) / maxDim
        val heroR = (maxDim * scale) * 0.5f

        // Eye balls are real shapes, not paint: each one sits on the fur of the face and goes a
        // little into the head, so it keeps its depth when the head turns. The eyes saved with the
        // model win, so a skin or a copy of the model never takes them away.
        val eyes = when {
            storedEyes.isNotEmpty() -> storedEyes
            // The fluffy model takes its eyes from its shape. Every other model has them painted.
            useFaceEyes -> faceEyes(mesh, maxDim * 0.05f, heightFrac = faceEyeHeight)
            else -> emptyList()
        }

        return LoadedGltfHero(
            mesh = mesh,
            baseColor = baseColor,
            scale = scale,
            offsetX = -cx * scale,
            offsetY = -cy * scale,
            offsetZ = -cz * scale,
            heroRadius = heroR,
            eyes = eyes
        )
    }

    /**
     * The eye balls a model starts with: the two face eyes of the fluffy model, or none when the
     * model has its eyes painted on its texture.
     */
    fun eyeAnchors(mesh: MeshData, useFaceEyes: Boolean = false, heightFrac: Float = FACE_EYE_HEIGHT): List<HeroEye> =
        if (useFaceEyes) faceEyes(mesh, heightFrac = heightFrac) else emptyList()

    /** How far each eye ball turns sideways, in degrees, when you look at the face. */
    const val EYE_TILT_DEG = -20f

    /** Eye height as a part of the radius of the model. 0 is the middle of the head. */
    const val FACE_EYE_HEIGHT = -0.22f

    /** How far each eye sits from the middle, as a part of the radius of the model. */
    const val FACE_EYE_SPREAD = 0.30f

    /**
     * Two eye balls on the front of a face of a model that has no real texture places.
     * The right eye is found on the fur that faces out of the front. The left eye is its mirror
     * image, so both eyes sit at the same height and the same depth, in the middle of the face.
     */
    fun faceEyes(
        mesh: MeshData,
        radius: Float = 0f,
        heightFrac: Float = FACE_EYE_HEIGHT,
        spreadFrac: Float = FACE_EYE_SPREAD
    ): List<HeroEye> {
        val verts = mesh.vertices
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        var i = 0
        while (i + 7 < verts.size) {
            val x = verts[i]; val y = verts[i + 1]; val z = verts[i + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            i += 8
        }
        if (minX > maxX) return emptyList()
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val r = max(maxX - minX, max(maxY - minY, maxZ - minZ)) * 0.5f
        if (r <= 0.0001f) return emptyList()
        // An eye is 5% of the longest side of the model wide, unless a size is given.
        val eyeRadius = if (radius > 0f) radius else r * 2f * 0.05f
        val targetX = cx + spreadFrac * r
        val targetY = cy + heightFrac * r
        var bestScore = Float.MAX_VALUE
        var bestX = 0f; var bestY = 0f; var bestZ = 0f
        var bestNx = 0f; var bestNy = 0f; var bestNz = 1f
        i = 0
        while (i + 7 < verts.size) {
            val x = verts[i]; val y = verts[i + 1]; val z = verts[i + 2]
            val nx = verts[i + 3]; val ny = verts[i + 4]; val nz = verts[i + 5]
            i += 8
            // Only fur that faces out of the front of the head can hold an eye.
            if (nz < 0.5f) continue
            val dx = x - targetX
            val dy = y - targetY
            // A place near the wanted spot wins, and a place further out of the face wins.
            val score = (dx * dx + dy * dy) * 4f - 0.35f * z - 0.05f * nz
            if (score < bestScore) {
                bestScore = score
                bestX = x; bestY = y; bestZ = z
                val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                bestNx = nx / nl; bestNy = ny / nl; bestNz = nz / nl
            }
        }
        if (bestScore == Float.MAX_VALUE) return emptyList()
        val mirrorX = 2f * cx - bestX
        return listOf(
            HeroEye(mirrorX, bestY, bestZ, -bestNx, bestNy, bestNz, eyeRadius),
            HeroEye(bestX, bestY, bestZ, bestNx, bestNy, bestNz, eyeRadius)
        )
    }

    @Volatile
    private var cachedPuffHero: LoadedGltfHero? = null

    fun loadPuffHero(context: Context): LoadedGltfHero? {
        cachedPuffHero?.let { return it }
        return synchronized(this) {
            cachedPuffHero?.let { return@synchronized it }
            val loaded = runCatching {
                val gltfJson = context.assets.open("model2/optimized.gltf").bufferedReader().use { it.readText() }
                val root = JSONObject(gltfJson)
                val accessors = root.getJSONArray("accessors")
                val bufferViews = root.getJSONArray("bufferViews")
                val idxAcc = accessors.getJSONObject(0)
                val posAcc = accessors.getJSONObject(1)
                val idxCount = idxAcc.getInt("count")
                val vertCount = posAcc.getInt("count")
                val idxBv = bufferViews.getJSONObject(idxAcc.getInt("bufferView"))
                val vertBv = bufferViews.getJSONObject(posAcc.getInt("bufferView"))
                val idxOffset = idxBv.optInt("byteOffset", 0)
                val vertOffset = vertBv.optInt("byteOffset", 0)
                val stride = vertBv.optInt("byteStride", 28)

                val binBytes = context.assets.open("model2/buffer.bin").use { it.readBytes() }
                val bb = ByteBuffer.wrap(binBytes).order(ByteOrder.LITTLE_ENDIAN)

                val indices = IntArray(idxCount)
                bb.position(idxOffset)
                for (i in 0 until idxCount) {
                    indices[i] = bb.int
                }

                val vertices = FloatArray(vertCount * 8)
                for (i in 0 until vertCount) {
                    val base = vertOffset + i * stride
                    val uRaw = bb.getShort(base + 12).toInt() and 0xFFFF
                    val vRaw = bb.getShort(base + 14).toInt() and 0xFFFF
                    val o = i * 8
                    vertices[o] = bb.getFloat(base)
                    vertices[o + 1] = bb.getFloat(base + 4)
                    vertices[o + 2] = bb.getFloat(base + 8)
                    vertices[o + 3] = bb.getFloat(base + 16)
                    vertices[o + 4] = bb.getFloat(base + 20)
                    vertices[o + 5] = bb.getFloat(base + 24)
                    vertices[o + 6] = uRaw / 65535f
                    vertices[o + 7] = vRaw / 65535f
                }

                val baseColor = TexturePainter.loadAssetBitmap(context, "model2/baseColor_1.jpg", maxDim = 512)
                // The big purple puff keeps its own painted eyes, as it always had.
                normalizeHeroMesh(MeshData(vertices, indices), baseColor)
            }.getOrNull()
            cachedPuffHero = loaded
            loaded
        }
    }

    /**
     * How a skin image wraps a model. AUTO keeps the model's own UVs, or a tube when it has none.
     * The other modes make UVs for the model, so any image goes on any model.
     */
    enum class UvMode { AUTO, BOX, SPHERE, CYLINDER, PLANAR }

    /**
     * Load a bundled GLB pet model from Android assets. Results are cached so
     * the renderer does not re-parse the same companion model on every frame.
     */
    private val bundledModelCache = mutableMapOf<String, LoadedGltfHero>()

    fun loadModelFromAsset(context: Context, assetPath: String): LoadedGltfHero? =
        synchronized(this) {
            bundledModelCache[assetPath]?.let { return@synchronized it }
            val loaded = runCatching {
                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                if (bytes.size < 12) return@runCatching null
                parseGlbBytes(bytes)
            }.getOrNull()
            if (loaded != null) bundledModelCache[assetPath] = loaded
            loaded
        }

    fun loadCustomModelFromUri(
        context: Context,
        uri: Uri,
        uvMode: UvMode = UvMode.AUTO,
        flipV: Boolean = false
    ): LoadedGltfHero? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
        if (bytes.size < 12) return@runCatching null

        // Check GLB magic 'glTF' (0x46546C67 LE)
        val hdr = ByteBuffer.wrap(bytes, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        if (hdr.int == 0x46546C67) {
            return@runCatching parseGlbBytes(bytes, uvMode, flipV)
        }

        // Check JSON GLTF
        val headText = bytes.copyOfRange(0, minOf(bytes.size, 256)).toString(Charsets.UTF_8).trimStart()
        if (headText.startsWith("{")) {
            val root = JSONObject(bytes.toString(Charsets.UTF_8))
            val binBytes = extractGltfEmbeddedBuffer(root)
            val mesh = parseGltfInternal(root, binBytes, uvMode, flipV) ?: return@runCatching null
            val tex = extractGltfEmbeddedImage(root, binBytes)
            return@runCatching normalizeHeroMesh(mesh, tex)
        }

        // Otherwise treat as Wavefront .OBJ
        val mesh = parseObjBytes(bytes) ?: return@runCatching null
        normalizeHeroMesh(mesh, null)
    }.getOrNull()

    private fun parseGlbBytes(
        bytes: ByteArray,
        uvMode: UvMode = UvMode.AUTO,
        flipV: Boolean = false
    ): LoadedGltfHero? {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.int
        val version = bb.int
        val totalLen = bb.int
        if (magic != 0x46546C67 || version != 2) return null

        var jsonText: String? = null
        var binChunk: ByteArray? = null

        var pos = 12
        val limit = minOf(totalLen, bytes.size)
        while (pos + 8 <= limit) {
            bb.position(pos)
            val chunkLen = bb.int
            val chunkType = bb.int
            val dataStart = pos + 8
            val dataEnd = minOf(dataStart + chunkLen, limit)
            if (chunkType == 0x4E4F534A) { // JSON
                jsonText = bytes.copyOfRange(dataStart, dataEnd).toString(Charsets.UTF_8)
            } else if (chunkType == 0x004E4942) { // BIN
                binChunk = bytes.copyOfRange(dataStart, dataEnd)
            }
            pos = dataEnd
        }

        val root = JSONObject(jsonText ?: return null)
        val bin = binChunk ?: extractGltfEmbeddedBuffer(root)
        val mesh = parseGltfInternal(root, bin, uvMode, flipV) ?: return null
        val tex = extractGltfEmbeddedImage(root, bin)
        return normalizeHeroMesh(mesh, tex)
    }

    private fun extractGltfEmbeddedBuffer(root: JSONObject): ByteArray {
        val buffers = root.optJSONArray("buffers") ?: return ByteArray(0)
        if (buffers.length() == 0) return ByteArray(0)
        val uri = buffers.getJSONObject(0).optString("uri", "")
        return decodeDataUri(uri) ?: ByteArray(0)
    }

    private fun extractGltfEmbeddedImage(root: JSONObject, bin: ByteArray): Bitmap? = runCatching {
        val images = root.optJSONArray("images") ?: return@runCatching null
        if (images.length() == 0) return@runCatching null

        var imgIndex = 0
        val materials = root.optJSONArray("materials")
        val textures = root.optJSONArray("textures")
        if (materials != null && materials.length() > 0 && textures != null) {
            val pbr = materials.getJSONObject(0).optJSONObject("pbrMetallicRoughness")
            val texIdx = pbr?.optJSONObject("baseColorTexture")?.optInt("index", -1) ?: -1
            if (texIdx in 0 until textures.length()) {
                val srcIdx = textures.getJSONObject(texIdx).optInt("source", 0)
                if (srcIdx in 0 until images.length()) imgIndex = srcIdx
            }
        }

        val imgObj = images.getJSONObject(imgIndex)
        val uri = imgObj.optString("uri", "")
        if (uri.isNotEmpty()) {
            val data = decodeDataUri(uri) ?: return@runCatching null
            return@runCatching BitmapFactory.decodeByteArray(data, 0, data.size)
        }
        val bvIdx = imgObj.optInt("bufferView", -1)
        if (bvIdx >= 0) {
            val bvs = root.getJSONArray("bufferViews")
            val bv = bvs.getJSONObject(bvIdx)
            val off = bv.optInt("byteOffset", 0)
            val len = bv.getInt("byteLength")
            if (off >= 0 && off + len <= bin.size) {
                return@runCatching BitmapFactory.decodeByteArray(bin, off, len)
            }
        }
        null
    }.getOrNull()

    private fun decodeDataUri(uri: String): ByteArray? {
        if (!uri.startsWith("data:")) return null
        val comma = uri.indexOf(',')
        if (comma < 0) return null
        val payload = uri.substring(comma + 1)
        return runCatching { Base64.decode(payload, Base64.DEFAULT) }.getOrNull()
    }

    private fun parseGltfInternal(
        root: JSONObject,
        binBytes: ByteArray,
        uvMode: UvMode = UvMode.AUTO,
        flipV: Boolean = false
    ): MeshData? {
        // The UV wrap modes make one box for every part of the model, so parts line up.
        // See worldBoundsOfAll below.
        val accessors = root.optJSONArray("accessors") ?: return null
        val bufferViews = root.optJSONArray("bufferViews") ?: return null
        val meshes = root.optJSONArray("meshes") ?: return null
        if (meshes.length() == 0) return null

        val bb = ByteBuffer.wrap(binBytes).order(ByteOrder.LITTLE_ENDIAN)

        // Build per-mesh world transform from nodes if present
        val meshMatrices = ArrayList<Pair<Int, FloatArray>>()
        val nodes = root.optJSONArray("nodes")
        if (nodes != null && nodes.length() > 0) {
            val scenes = root.optJSONArray("scenes")
            val sceneIdx = root.optInt("scene", 0)
            val rootNodes = if (scenes != null && sceneIdx in 0 until scenes.length()) {
                scenes.getJSONObject(sceneIdx).optJSONArray("nodes")
            } else null

            fun visitNode(nodeIdx: Int, parentMat: FloatArray) {
                val n = nodes.optJSONObject(nodeIdx) ?: return
                val local = FloatArray(16)
                Matrix.setIdentityM(local, 0)
                val matArr = n.optJSONArray("matrix")
                if (matArr != null && matArr.length() == 16) {
                    for (k in 0 until 16) local[k] = matArr.getDouble(k).toFloat()
                } else {
                    val tr = n.optJSONArray("translation")
                    if (tr != null && tr.length() == 3) {
                        Matrix.translateM(local, 0, tr.getDouble(0).toFloat(), tr.getDouble(1).toFloat(), tr.getDouble(2).toFloat())
                    }
                    val rot = n.optJSONArray("rotation")
                    if (rot != null && rot.length() == 4) {
                        val qMat = quatToMatrix(
                            rot.getDouble(0).toFloat(),
                            rot.getDouble(1).toFloat(),
                            rot.getDouble(2).toFloat(),
                            rot.getDouble(3).toFloat()
                        )
                        val tmp = FloatArray(16)
                        Matrix.multiplyMM(tmp, 0, local, 0, qMat, 0)
                        System.arraycopy(tmp, 0, local, 0, 16)
                    }
                    val sc = n.optJSONArray("scale")
                    if (sc != null && sc.length() == 3) {
                        Matrix.scaleM(local, 0, sc.getDouble(0).toFloat(), sc.getDouble(1).toFloat(), sc.getDouble(2).toFloat())
                    }
                }
                val world = FloatArray(16)
                Matrix.multiplyMM(world, 0, parentMat, 0, local, 0)
                val mIdx = n.optInt("mesh", -1)
                if (mIdx in 0 until meshes.length()) {
                    meshMatrices.add(mIdx to world)
                }
                val children = n.optJSONArray("children")
                if (children != null) {
                    for (c in 0 until children.length()) {
                        visitNode(children.getInt(c), world)
                    }
                }
            }

            val idMat = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
            if (rootNodes != null && rootNodes.length() > 0) {
                for (r in 0 until rootNodes.length()) visitNode(rootNodes.getInt(r), idMat)
            } else {
                for (nIdx in 0 until nodes.length()) {
                    val mIdx = nodes.getJSONObject(nIdx).optInt("mesh", -1)
                    if (mIdx >= 0) meshMatrices.add(mIdx to idMat)
                }
            }
        }
        if (meshMatrices.isEmpty()) {
            val idMat = FloatArray(16).also { Matrix.setIdentityM(it, 0) }
            for (mIdx in 0 until meshes.length()) meshMatrices.add(mIdx to idMat)
        }

        // Box, ball and front UVs need the size of the model. One box covers every part, so a model
        // with several parts gets no seams between them.
        val modelBounds = if (uvMode == UvMode.BOX || uvMode == UvMode.SPHERE || uvMode == UvMode.PLANAR) {
            worldBoundsOfAll(bb, accessors, bufferViews, meshes, meshMatrices)
        } else {
            null
        }

        val allVerts = ArrayList<Float>()
        val allInds = ArrayList<Int>()

        for ((meshIdx, worldMat) in meshMatrices) {
            val prims = meshes.getJSONObject(meshIdx).optJSONArray("primitives") ?: continue
            for (pIdx in 0 until prims.length()) {
                val prim = prims.getJSONObject(pIdx)
                val attrs = prim.optJSONObject("attributes") ?: continue
                val posIdx = attrs.optInt("POSITION", -1)
                if (posIdx < 0) continue

                val normIdx = attrs.optInt("NORMAL", -1)
                val uvIdx = attrs.optInt("TEXCOORD_0", -1)
                val idxAccIdx = prim.optInt("indices", -1)

                val posAcc = accessors.getJSONObject(posIdx)
                val vertCount = posAcc.getInt("count")
                if (vertCount <= 0) continue

                val posData = readVecAttr(bb, accessors, bufferViews, posIdx, 3) ?: continue
                val normData = if (normIdx >= 0) readVecAttr(bb, accessors, bufferViews, normIdx, 3) else null
                val uvData = if (uvIdx >= 0) readVecAttr(bb, accessors, bufferViews, uvIdx, 2) else null

                val primInds: IntArray = if (idxAccIdx >= 0) {
                    readIndices(bb, accessors, bufferViews, idxAccIdx) ?: IntArray(vertCount) { it }
                } else {
                    IntArray(vertCount) { it }
                }

                // Compute fallback normals if needed
                val computedNormals = if (normData == null) computeSmoothNormals(posData, primInds, vertCount) else null
                val normMat = worldMat

                val baseVert = allVerts.size / 8
                val tmpIn = FloatArray(4)
                val tmpOut = FloatArray(4)
                for (v in 0 until vertCount) {
                    tmpIn[0] = posData[v * 3]
                    tmpIn[1] = posData[v * 3 + 1]
                    tmpIn[2] = posData[v * 3 + 2]
                    tmpIn[3] = 1f
                    Matrix.multiplyMV(tmpOut, 0, worldMat, 0, tmpIn, 0)
                    val wx = tmpOut[0]; val wy = tmpOut[1]; val wz = tmpOut[2]

                    val srcN = normData ?: computedNormals!!
                    tmpIn[0] = srcN[v * 3]
                    tmpIn[1] = srcN[v * 3 + 1]
                    tmpIn[2] = srcN[v * 3 + 2]
                    tmpIn[3] = 0f
                    Matrix.multiplyMV(tmpOut, 0, normMat, 0, tmpIn, 0)
                    val nl = sqrt(tmpOut[0] * tmpOut[0] + tmpOut[1] * tmpOut[1] + tmpOut[2] * tmpOut[2]).coerceAtLeast(1e-5f)

                    val nx = tmpOut[0] / nl
                    val ny = tmpOut[1] / nl
                    val nz = tmpOut[2] / nl

                    val u: Float
                    val uvV: Float
                    if (uvData != null && uvMode == UvMode.AUTO) {
                        u = uvData[v * 2]
                        uvV = uvData[v * 2 + 1]
                    } else {
                        val mode = if (uvMode == UvMode.AUTO) UvMode.CYLINDER else uvMode
                        val uv = uvFor(mode, wx, wy, wz, nx, ny, nz, modelBounds)
                        u = uv[0]
                        uvV = if (flipV) 1f - uv[1] else uv[1]
                    }

                    allVerts.add(wx); allVerts.add(wy); allVerts.add(wz)
                    allVerts.add(nx); allVerts.add(ny); allVerts.add(nz)
                    allVerts.add(u); allVerts.add(uvV)
                }
                for (ind in primInds) {
                    allInds.add(baseVert + ind)
                }
            }
        }

        if (allVerts.isEmpty() || allInds.isEmpty()) return null
        return MeshData(allVerts.toFloatArray(), allInds.toIntArray())
    }

    /**
     * The world-space box of the whole model, every part in one box:
     * minX, minY, minZ, maxX, maxY, maxZ. Null when the model has no points.
     */
    private fun worldBoundsOfAll(
        bb: ByteBuffer,
        accessors: JSONArray,
        bufferViews: JSONArray,
        meshes: JSONArray,
        meshMatrices: List<Pair<Int, FloatArray>>
    ): FloatArray? {
        val b = floatArrayOf(
            Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE,
            -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE
        )
        var seen = false
        val tmpIn = FloatArray(4)
        val tmpOut = FloatArray(4)
        for ((meshIdx, worldMat) in meshMatrices) {
            val prims = meshes.getJSONObject(meshIdx).optJSONArray("primitives") ?: continue
            for (pIdx in 0 until prims.length()) {
                val attrs = prims.getJSONObject(pIdx).optJSONObject("attributes") ?: continue
                val posIdx = attrs.optInt("POSITION", -1)
                if (posIdx < 0) continue
                val posData = readVecAttr(bb, accessors, bufferViews, posIdx, 3) ?: continue
                val count = posData.size / 3
                for (v in 0 until count) {
                    tmpIn[0] = posData[v * 3]
                    tmpIn[1] = posData[v * 3 + 1]
                    tmpIn[2] = posData[v * 3 + 2]
                    tmpIn[3] = 1f
                    Matrix.multiplyMV(tmpOut, 0, worldMat, 0, tmpIn, 0)
                    if (tmpOut[0] < b[0]) b[0] = tmpOut[0]
                    if (tmpOut[1] < b[1]) b[1] = tmpOut[1]
                    if (tmpOut[2] < b[2]) b[2] = tmpOut[2]
                    if (tmpOut[0] > b[3]) b[3] = tmpOut[0]
                    if (tmpOut[1] > b[4]) b[4] = tmpOut[1]
                    if (tmpOut[2] > b[5]) b[5] = tmpOut[2]
                    seen = true
                }
            }
        }
        return if (seen) b else null
    }

    /**
     * The UV of one vertex for one mode. The image wraps the model as a box, a ball, a tube, or a
     * flat picture on the front. A tube needs no size, so it also serves a model with no bounds.
     */
    private fun uvFor(
        mode: UvMode,
        wx: Float,
        wy: Float,
        wz: Float,
        nx: Float,
        ny: Float,
        nz: Float,
        bounds: FloatArray?
    ): FloatArray {
        if (mode == UvMode.CYLINDER || bounds == null) {
            val u = ((atan2(wx.toDouble(), wz.toDouble()) / (2.0 * Math.PI)) + 0.5).toFloat()
            val v = 0.5f - (wy * 0.25f).coerceIn(-0.45f, 0.45f)
            return floatArrayOf(u, v)
        }
        val dx = (bounds[3] - bounds[0]).coerceAtLeast(1e-5f)
        val dy = (bounds[4] - bounds[1]).coerceAtLeast(1e-5f)
        val dz = (bounds[5] - bounds[2]).coerceAtLeast(1e-5f)
        return when (mode) {
            UvMode.PLANAR -> floatArrayOf(
                (wx - bounds[0]) / dx,
                1f - (wy - bounds[1]) / dy
            )
            UvMode.SPHERE -> {
                val cx = (bounds[0] + bounds[3]) * 0.5f
                val cy = (bounds[1] + bounds[4]) * 0.5f
                val cz = (bounds[2] + bounds[5]) * 0.5f
                val u = ((atan2(wx - cx, wz - cz) / (2.0 * Math.PI)) + 0.5).toFloat()
                val v = 0.5f - ((wy - cy) / dy).coerceIn(-0.5f, 0.5f)
                floatArrayOf(u, v)
            }
            else -> {
                // BOX: the side the face points at takes the image.
                val ax = kotlin.math.abs(nx)
                val ay = kotlin.math.abs(ny)
                val az = kotlin.math.abs(nz)
                when {
                    ax >= ay && ax >= az ->
                        floatArrayOf((wz - bounds[2]) / dz, 1f - (wy - bounds[1]) / dy)
                    ay >= ax && ay >= az ->
                        floatArrayOf((wx - bounds[0]) / dx, (wz - bounds[2]) / dz)
                    else ->
                        floatArrayOf((wx - bounds[0]) / dx, 1f - (wy - bounds[1]) / dy)
                }
            }
        }
    }

    private fun readVecAttr(
        bb: ByteBuffer,
        accessors: JSONArray,
        bufferViews: JSONArray,
        accIdx: Int,
        components: Int
    ): FloatArray? {
        val acc = accessors.getJSONObject(accIdx)
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val normalized = acc.optBoolean("normalized", false)
        val baseOff = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val compSize = when (compType) {
            5120, 5121 -> 1
            5122, 5123 -> 2
            else -> 4
        }
        val stride = bv.optInt("byteStride", components * compSize).coerceAtLeast(components * compSize)
        val out = FloatArray(count * components)
        for (i in 0 until count) {
            val row = baseOff + i * stride
            if (row + components * compSize > bb.capacity()) break
            for (c in 0 until components) {
                val p = row + c * compSize
                out[i * components + c] = when (compType) {
                    5126 -> bb.getFloat(p)
                    5123 -> {
                        val v = bb.getShort(p).toInt() and 0xFFFF
                        if (normalized) v / 65535f else v.toFloat()
                    }
                    5122 -> {
                        val v = bb.getShort(p).toInt()
                        if (normalized) max(-1f, v / 32767f) else v.toFloat()
                    }
                    5121 -> {
                        val v = bb.get(p).toInt() and 0xFF
                        if (normalized) v / 255f else v.toFloat()
                    }
                    5120 -> {
                        val v = bb.get(p).toInt()
                        if (normalized) max(-1f, v / 127f) else v.toFloat()
                    }
                    else -> bb.getFloat(p)
                }
            }
        }
        return out
    }

    private fun readIndices(
        bb: ByteBuffer,
        accessors: JSONArray,
        bufferViews: JSONArray,
        accIdx: Int
    ): IntArray? {
        val acc = accessors.getJSONObject(accIdx)
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx < 0) return null
        val bv = bufferViews.getJSONObject(bvIdx)
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val off = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val elemSize = when (compType) {
            5121 -> 1
            5123 -> 2
            else -> 4
        }
        val stride = bv.optInt("byteStride", elemSize).coerceAtLeast(elemSize)
        val out = IntArray(count)
        for (i in 0 until count) {
            val p = off + i * stride
            if (p + elemSize > bb.capacity()) break
            out[i] = when (compType) {
                5121 -> bb.get(p).toInt() and 0xFF
                5123 -> bb.getShort(p).toInt() and 0xFFFF
                else -> bb.getInt(p)
            }
        }
        return out
    }

    private fun parseObjBytes(bytes: ByteArray): MeshData? {
        val pos = ArrayList<Float>()
        val uvs = ArrayList<Float>()
        val norms = ArrayList<Float>()
        val verts = ArrayList<Float>()
        val inds = ArrayList<Int>()
        val vertCache = HashMap<String, Int>()

        val reader = BufferedReader(InputStreamReader(ByteArrayInputStream(bytes)))
        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachLine
            val parts = line.split(Regex("\\s+"))
            when (parts[0]) {
                "v" -> if (parts.size >= 4) {
                    pos.add(parts[1].toFloatOrNull() ?: 0f)
                    pos.add(parts[2].toFloatOrNull() ?: 0f)
                    pos.add(parts[3].toFloatOrNull() ?: 0f)
                }
                "vt" -> if (parts.size >= 3) {
                    uvs.add(parts[1].toFloatOrNull() ?: 0f)
                    uvs.add(1f - (parts[2].toFloatOrNull() ?: 0f))
                }
                "vn" -> if (parts.size >= 4) {
                    norms.add(parts[1].toFloatOrNull() ?: 0f)
                    norms.add(parts[2].toFloatOrNull() ?: 1f)
                    norms.add(parts[3].toFloatOrNull() ?: 0f)
                }
                "f" -> if (parts.size >= 4) {
                    val polyIndices = IntArray(parts.size - 1)
                    for (k in 1 until parts.size) {
                        val token = parts[k]
                        val existing = vertCache[token]
                        if (existing != null) {
                            polyIndices[k - 1] = existing
                        } else {
                            val sub = token.split("/")
                            val pRaw = sub.getOrNull(0)?.toIntOrNull() ?: 1
                            val posCount = pos.size / 3
                            val pIdx = if (pRaw < 0) posCount + pRaw else pRaw - 1
                            val px = pos.getOrElse(pIdx * 3) { 0f }
                            val py = pos.getOrElse(pIdx * 3 + 1) { 0f }
                            val pz = pos.getOrElse(pIdx * 3 + 2) { 0f }

                            val tRaw = sub.getOrNull(1)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                            val uvCount = uvs.size / 2
                            val tIdx = tRaw?.let { if (it < 0) uvCount + it else it - 1 } ?: -1
                            val u = if (tIdx in 0 until uvCount) uvs[tIdx * 2] else ((atan2(px.toDouble(), pz.toDouble()) / (2.0 * Math.PI)) + 0.5).toFloat()
                            val v = if (tIdx in 0 until uvCount) uvs[tIdx * 2 + 1] else 0.5f

                            val nRaw = sub.getOrNull(2)?.takeIf { it.isNotEmpty() }?.toIntOrNull()
                            val nCount = norms.size / 3
                            val nIdx = nRaw?.let { if (it < 0) nCount + it else it - 1 } ?: -1
                            val nx = if (nIdx in 0 until nCount) norms[nIdx * 3] else 0f
                            val ny = if (nIdx in 0 until nCount) norms[nIdx * 3 + 1] else 1f
                            val nz = if (nIdx in 0 until nCount) norms[nIdx * 3 + 2] else 0f

                            val idx = verts.size / 8
                            verts.add(px); verts.add(py); verts.add(pz)
                            verts.add(nx); verts.add(ny); verts.add(nz)
                            verts.add(u); verts.add(v)
                            vertCache[token] = idx
                            polyIndices[k - 1] = idx
                        }
                    }
                    // Triangle fan
                    for (k in 1 until polyIndices.size - 1) {
                        inds.add(polyIndices[0])
                        inds.add(polyIndices[k])
                        inds.add(polyIndices[k + 1])
                    }
                }
            }
        }

        if (verts.isEmpty() || inds.isEmpty()) return null
        val vertsArr = verts.toFloatArray()
        val indsArr = inds.toIntArray()
        if (norms.isEmpty()) {
            val vCount = vertsArr.size / 8
            val flatPos = FloatArray(vCount * 3)
            for (i in 0 until vCount) {
                flatPos[i * 3] = vertsArr[i * 8]
                flatPos[i * 3 + 1] = vertsArr[i * 8 + 1]
                flatPos[i * 3 + 2] = vertsArr[i * 8 + 2]
            }
            val smooth = computeSmoothNormals(flatPos, indsArr, vCount)
            for (i in 0 until vCount) {
                vertsArr[i * 8 + 3] = smooth[i * 3]
                vertsArr[i * 8 + 4] = smooth[i * 3 + 1]
                vertsArr[i * 8 + 5] = smooth[i * 3 + 2]
            }
        }
        return MeshData(vertsArr, indsArr)
    }

    private fun computeSmoothNormals(pos: FloatArray, inds: IntArray, vertCount: Int): FloatArray {
        val out = FloatArray(vertCount * 3)
        var t = 0
        while (t + 2 < inds.size) {
            val i0 = inds[t]; val i1 = inds[t + 1]; val i2 = inds[t + 2]
            if (i0 in 0 until vertCount && i1 in 0 until vertCount && i2 in 0 until vertCount) {
                val x0 = pos[i0 * 3]; val y0 = pos[i0 * 3 + 1]; val z0 = pos[i0 * 3 + 2]
                val ux = pos[i1 * 3] - x0; val uy = pos[i1 * 3 + 1] - y0; val uz = pos[i1 * 3 + 2] - z0
                val vx = pos[i2 * 3] - x0; val vy = pos[i2 * 3 + 1] - y0; val vz = pos[i2 * 3 + 2] - z0
                val nx = uy * vz - uz * vy
                val ny = uz * vx - ux * vz
                val nz = ux * vy - uy * vx
                out[i0 * 3] += nx; out[i0 * 3 + 1] += ny; out[i0 * 3 + 2] += nz
                out[i1 * 3] += nx; out[i1 * 3 + 1] += ny; out[i1 * 3 + 2] += nz
                out[i2 * 3] += nx; out[i2 * 3 + 1] += ny; out[i2 * 3 + 2] += nz
            }
            t += 3
        }
        for (i in 0 until vertCount) {
            val nx = out[i * 3]; val ny = out[i * 3 + 1]; val nz = out[i * 3 + 2]
            val l = sqrt(nx * nx + ny * ny + nz * nz)
            if (l > 1e-5f) {
                out[i * 3] = nx / l; out[i * 3 + 1] = ny / l; out[i * 3 + 2] = nz / l
            } else {
                out[i * 3 + 1] = 1f
            }
        }
        return out
    }

    private fun quatToMatrix(x: Float, y: Float, z: Float, w: Float): FloatArray {
        val m = FloatArray(16)
        val xx = x * x; val yy = y * y; val zz = z * z
        val xy = x * y; val xz = x * z; val yz = y * z
        val wx = w * x; val wy = w * y; val wz = w * z
        m[0] = 1f - 2f * (yy + zz); m[1] = 2f * (xy + wz); m[2] = 2f * (xz - wy); m[3] = 0f
        m[4] = 2f * (xy - wz); m[5] = 1f - 2f * (xx + zz); m[6] = 2f * (yz + wx); m[7] = 0f
        m[8] = 2f * (xz + wy); m[9] = 2f * (yz - wx); m[10] = 1f - 2f * (xx + yy); m[11] = 0f
        m[12] = 0f; m[13] = 0f; m[14] = 0f; m[15] = 1f
        return m
    }
}
