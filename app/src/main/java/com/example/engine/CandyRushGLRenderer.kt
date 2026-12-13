package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.data.GameCatalog
import com.example.data.GameMode
import com.example.data.PhysicsConfig
import com.example.data.TrailKind
import com.example.data.TreeKind
import com.example.graphics.GltfMeshLoader
import com.example.graphics.LoadedGltfHero
import com.example.graphics.MeshBuilder
import com.example.graphics.MeshData
import com.example.graphics.TexturePainter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class GpuMesh(data: MeshData) {
    val vbo: Int
    val ibo: Int
    val indexCount = data.indices.size

    init {
        val ids = IntArray(2)
        GLES30.glGenBuffers(2, ids, 0)
        vbo = ids[0]
        ibo = ids[1]

        val vb = ByteBuffer.allocateDirect(data.vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(data.vertices)
                position(0)
            }
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        val ib = ByteBuffer.allocateDirect(data.indices.size * 4)
            .order(ByteOrder.nativeOrder()).asIntBuffer().apply {
                put(data.indices)
                position(0)
            }
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, data.indices.size * 4, ib, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun bindAndDraw() {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        val stride = 8 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
    }

    fun dispose() {
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
    }
}

internal object GlHelper {
    private const val VERT_SRC = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNorm;
        layout(location = 2) in vec2 aUv;
        uniform mat4 uMvp;
        uniform mat4 uModel;
        uniform vec2 uUvRepeat;
        uniform vec2 uUvOffset;
        out vec3 vNormal;
        out vec3 vWorldPos;
        out vec2 vUv;
        void main() {
            vec4 wp = uModel * vec4(aPos, 1.0);
            vWorldPos = wp.xyz;
            vNormal = mat3(uModel) * aNorm;
            vUv = aUv * uUvRepeat + uUvOffset;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    private const val FRAG_SRC = """#version 300 es
        precision mediump float;
        in vec3 vNormal;
        in vec3 vWorldPos;
        in vec2 vUv;
        uniform sampler2D uTex;
        uniform float uHasTex;
        uniform vec4 uColor;
        uniform vec3 uEmissive;
        uniform vec3 uLightDir;
        uniform vec3 uCamPos;
        uniform vec3 uFogColor;
        uniform float uFogNear;
        uniform float uFogFar;
        uniform float uUnlit;
        out vec4 fragColor;
        void main() {
            vec4 tex = uHasTex > 0.5 ? texture(uTex, vUv) : vec4(1.0);
            vec4 base = tex * uColor;
            if (base.a < 0.05) discard;
            vec3 col;
            if (uUnlit > 0.5) {
                col = base.rgb + uEmissive;
            } else {
                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                float ndl = max(dot(N, L), 0.0);
                float hemi = N.y * 0.5 + 0.5;
                vec3 amb = mix(vec3(0.48, 0.29, 0.17), vec3(1.0, 0.91, 0.96), hemi) * 0.72;
                vec3 diff = vec3(1.0, 0.95, 0.89) * ndl * 0.85;
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 24.0) * 0.22;
                col = base.rgb * (amb + diff) + vec3(spec) + uEmissive;
            }
            if (uFogFar > uFogNear) {
                float dist = length(uCamPos - vWorldPos);
                float fogF = clamp((dist - uFogNear) / (uFogFar - uFogNear), 0.0, 1.0);
                col = mix(col, uFogColor, fogF);
            }
            fragColor = vec4(col, base.a);
        }
    """

    fun buildProgram(): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, VERT_SRC)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, FRAG_SRC)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        return s
    }

    fun uploadTexture(bmp: Bitmap?, repeat: Boolean = true, recycleAfter: Boolean = false): Int {
        if (bmp == null) return 0
        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        if (recycleAfter) bmp.recycle()
        return tex[0]
    }
}

class CandyRushGLRenderer(
    private val context: Context,
    private val engine: CandyRushEngine
) : GLSurfaceView.Renderer {

    private var prog = 0
    private var uMvp = 0; private var uModel = 0; private var uUvRepeat = 0; private var uUvOffset = 0
    private var uTex = 0; private var uHasTex = 0; private var uColor = 0; private var uEmissive = 0
    private var uLightDir = 0; private var uCamPos = 0; private var uFogColor = 0
    private var uFogNear = 0; private var uFogFar = 0; private var uUnlit = 0

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    // Meshes
    private lateinit var mBox: GpuMesh
    private lateinit var mSphere: GpuMesh
    private lateinit var mCylinder: GpuMesh
    private lateinit var mCone: GpuMesh
    private lateinit var mTorusHalf: GpuMesh
    private lateinit var mTorusFull: GpuMesh
    private lateinit var mPlane: GpuMesh
    private lateinit var mRing: GpuMesh
    private lateinit var mCircle: GpuMesh
    private lateinit var mRamp: GpuMesh
    private var mHero: GpuMesh? = null
    private var heroInfo: LoadedGltfHero? = null
    private var mCustomHero: GpuMesh? = null
    private var customHeroInfo: LoadedGltfHero? = null

    // Textures
    private val frostingTex = IntArray(GameCatalog.THEMES.size)
    private val spongeTex = IntArray(GameCatalog.THEMES.size)
    private val signTex = IntArray(GameCatalog.THEMES.size)
    private var texWater = 0
    private var texWafer = 0
    private var texChoco = 0
    private var texCane = 0
    private var texLolliRed = 0
    private var texLolliBlue = 0
    private var texSky = 0
    private var texPoster = 0
    private var texPlush = 0
    private var texHeroDefault = 0
    private var texHeroCurrent = 0
    private val texCoins = mutableMapOf<String, Int>()
    private val texSparks = mutableMapOf<String, Int>()
    private val texTrails = mutableMapOf<TrailKind, Int>()

    private var heroSourceBmp: Bitmap? = null
    private var desiredHeroTexBmp: Bitmap? = null
    private var desiredHeroIsPlush: Boolean = false
    private val glQueue = ConcurrentLinkedQueue<() -> Unit>()
    private var lastFrameNs = System.nanoTime()
    private val farMounts = mutableListOf<FarMount>()
    private val skyClouds = mutableListOf<SkyCloud>()

    private data class FarMount(val x: Float, val z: Float, val r: Float, val variant: Int)
    private data class SkyCloud(val x: Float, val y: Float, val z: Float, val puffs: List<FloatArray>)

    private var curCoinId = "star"
    private var curGemId = "spark"

    init {
        val rng = Random(77)
        for (i in 0 until 7) {
            val x = 56f + i * 22f + rng.nextFloat() * 10f - 5f
            val z = -186f + rng.nextFloat() * 16f - 8f
            farMounts.add(FarMount(-x, z, 26f + rng.nextFloat() * 14f, i % 3))
            farMounts.add(FarMount(x, z, 26f + rng.nextFloat() * 14f, (i + 1) % 3))
        }
        for (i in 0 until 6) {
            val puffs = List(3 + rng.nextInt(3)) {
                floatArrayOf(rng.nextFloat() * 10f - 5f, rng.nextFloat() * 2f - 1f, rng.nextFloat() * 4f - 2f, 2f + rng.nextFloat() * 2f)
            }
            skyClouds.add(SkyCloud(rng.nextFloat() * 220f - 110f, 62f + rng.nextFloat() * 34f, rng.nextFloat() * 60f - 40f, puffs))
        }
    }

    fun requestHeroTextureUpdate(bmp: Bitmap?, isPlush: Boolean) {
        requestHeroAppearance(customHero = null, clearCustomMesh = true, texBmp = bmp, isPlush = isPlush)
    }

    fun requestHeroAppearance(
        customHero: LoadedGltfHero?,
        clearCustomMesh: Boolean,
        texBmp: Bitmap?,
        isPlush: Boolean
    ) {
        glQueue.add {
            if (customHero != null) {
                mCustomHero?.dispose()
                mCustomHero = GpuMesh(customHero.mesh)
                customHeroInfo = customHero
            } else if (clearCustomMesh) {
                mCustomHero?.dispose()
                mCustomHero = null
                customHeroInfo = null
            }
            desiredHeroIsPlush = isPlush
            desiredHeroTexBmp = texBmp
            if (isPlush) {
                texHeroCurrent = texPlush
            } else if (texBmp != null) {
                if (texHeroCurrent != 0 && texHeroCurrent != texPlush && texHeroCurrent != texHeroDefault) {
                    GLES30.glDeleteTextures(1, intArrayOf(texHeroCurrent), 0)
                }
                texHeroCurrent = GlHelper.uploadTexture(texBmp, repeat = false, recycleAfter = false)
            } else if (customHero != null) {
                if (texHeroCurrent != 0 && texHeroCurrent != texPlush && texHeroCurrent != texHeroDefault) {
                    GLES30.glDeleteTextures(1, intArrayOf(texHeroCurrent), 0)
                }
                texHeroCurrent = if (customHero.baseColor != null) {
                    GlHelper.uploadTexture(customHero.baseColor, repeat = false, recycleAfter = false)
                } else {
                    0
                }
            } else {
                texHeroCurrent = texHeroDefault
            }
        }
    }

    fun updatePickupStyles(coinId: String, gemId: String) {
        curCoinId = coinId
        curGemId = gemId
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        prog = GlHelper.buildProgram()
        uMvp = GLES30.glGetUniformLocation(prog, "uMvp")
        uModel = GLES30.glGetUniformLocation(prog, "uModel")
        uUvRepeat = GLES30.glGetUniformLocation(prog, "uUvRepeat")
        uUvOffset = GLES30.glGetUniformLocation(prog, "uUvOffset")
        uTex = GLES30.glGetUniformLocation(prog, "uTex")
        uHasTex = GLES30.glGetUniformLocation(prog, "uHasTex")
        uColor = GLES30.glGetUniformLocation(prog, "uColor")
        uEmissive = GLES30.glGetUniformLocation(prog, "uEmissive")
        uLightDir = GLES30.glGetUniformLocation(prog, "uLightDir")
        uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
        uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
        uFogNear = GLES30.glGetUniformLocation(prog, "uFogNear")
        uFogFar = GLES30.glGetUniformLocation(prog, "uFogFar")
        uUnlit = GLES30.glGetUniformLocation(prog, "uUnlit")

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        mBox = GpuMesh(MeshBuilder.box(1f, 1f, 1f))
        mSphere = GpuMesh(MeshBuilder.sphere(1f, 16, 12))
        mCylinder = GpuMesh(MeshBuilder.cylinder(1f, 1f, 1f, 16))
        mCone = GpuMesh(MeshBuilder.cone(1f, 1f, 12))
        mTorusHalf = GpuMesh(MeshBuilder.torus(1f, 0.22f, 8, 22, PI.toFloat()))
        mTorusFull = GpuMesh(MeshBuilder.torus(1f, 0.08f, 8, 24, (2.0 * PI).toFloat()))
        mPlane = GpuMesh(MeshBuilder.plane(1f, 1f))
        mRing = GpuMesh(MeshBuilder.ring(0.55f, 0.95f, 24))
        mCircle = GpuMesh(MeshBuilder.discCircle(1f, 24))
        mRamp = GpuMesh(MeshBuilder.rampWedge())

        mCustomHero = customHeroInfo?.let { GpuMesh(it.mesh) }
        texHeroCurrent = 0
        heroInfo = GltfMeshLoader.loadPuffHero(context)
        heroInfo?.let { info ->
            mHero = GpuMesh(info.mesh)
            heroSourceBmp = info.baseColor
            texHeroDefault = GlHelper.uploadTexture(info.baseColor, repeat = false, recycleAfter = false)
        }
        texPlush = GlHelper.uploadTexture(TexturePainter.loadAssetBitmap(context, "Gemini_Generated_Image_srk9e0srk9e0srk9.jpeg"), repeat = false, recycleAfter = true)
        texHeroCurrent = when {
            desiredHeroIsPlush -> texPlush
            desiredHeroTexBmp != null -> GlHelper.uploadTexture(desiredHeroTexBmp, repeat = false, recycleAfter = false)
            customHeroInfo?.baseColor != null -> GlHelper.uploadTexture(customHeroInfo?.baseColor, repeat = false, recycleAfter = false)
            else -> texHeroDefault
        }

        // Load textures
        GameCatalog.THEMES.forEachIndexed { i, t ->
            frostingTex[i] = GlHelper.uploadTexture(TexturePainter.frostingBitmap(t), repeat = true, recycleAfter = true)
            spongeTex[i] = GlHelper.uploadTexture(TexturePainter.spongeBitmap(t), repeat = true, recycleAfter = true)
            signTex[i] = GlHelper.uploadTexture(TexturePainter.signBitmap(t.name), repeat = false, recycleAfter = true)
        }
        texWater = GlHelper.uploadTexture(TexturePainter.waterBitmap(), repeat = true, recycleAfter = true)
        texWafer = GlHelper.uploadTexture(TexturePainter.waferBitmap(), repeat = true, recycleAfter = true)
        texChoco = GlHelper.uploadTexture(TexturePainter.chocolateBitmap(), repeat = true, recycleAfter = true)
        texCane = GlHelper.uploadTexture(TexturePainter.stripeBitmap(0xFFFF3B5C.toInt(), 0xFFFFF6F2.toInt()), repeat = true, recycleAfter = true)
        texLolliRed = GlHelper.uploadTexture(TexturePainter.discBitmap(0xFFFF3B5C.toInt(), 0xFFFFF6F2.toInt()), repeat = false, recycleAfter = true)
        texLolliBlue = GlHelper.uploadTexture(TexturePainter.discBitmap(0xFF3BA9FF.toInt(), 0xFFFFFFFF.toInt()), repeat = false, recycleAfter = true)
        texSky = GlHelper.uploadTexture(TexturePainter.loadAssetBitmap(context, "assets/sky.jpg"), repeat = false, recycleAfter = true)
        texPoster = GlHelper.uploadTexture(TexturePainter.loadAssetBitmap(context, "assets/puff-poster.jpg"), repeat = false, recycleAfter = true)

        for (c in GameCatalog.WORLD_COIN) {
            texCoins[c.id] = GlHelper.uploadTexture(TexturePainter.coinBitmap(c.id), repeat = false, recycleAfter = true)
        }
        for (g in GameCatalog.WORLD_GEM) {
            texSparks[g.id] = GlHelper.uploadTexture(TexturePainter.sparkBitmap(g.id), repeat = false, recycleAfter = true)
        }
        for (tk in TrailKind.entries) {
            if (tk != TrailKind.NONE) {
                texTrails[tk] = GlHelper.uploadTexture(TexturePainter.trailBitmap(tk), repeat = false, recycleAfter = true)
            }
        }
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val aspect = width.toFloat() / height.coerceAtLeast(1)
        Matrix.perspectiveM(proj, 0, PhysicsConfig.CAM_FOV, aspect, 0.1f, 400f)
        engine.setViewport(width.toFloat(), height.toFloat(), context.resources.displayMetrics.density)
    }

    override fun onDrawFrame(gl: GL10?) {
        while (true) {
            val task = glQueue.poll() ?: break
            task()
        }
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastFrameNs = now
        engine.step(dt)

        GLES30.glClearColor(engine.fogRgb[0], engine.fogRgb[1], engine.fogRgb[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        GLES30.glUseProgram(prog)
        Matrix.setLookAtM(
            view, 0,
            engine.camPos[0], engine.camPos[1], engine.camPos[2],
            engine.camLook[0], engine.camLook[1], engine.camLook[2],
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        GLES30.glUniform3f(uLightDir, -0.45f, 0.85f, 0.35f)
        GLES30.glUniform3f(uCamPos, engine.camPos[0], engine.camPos[1], engine.camPos[2])
        GLES30.glUniform3f(uFogColor, engine.fogRgb[0], engine.fogRgb[1], engine.fogRgb[2])
        GLES30.glUniform1f(uFogNear, 95f)
        GLES30.glUniform1f(uFogFar, 215f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(uTex, 0)

        drawSkyAndFarLand()
        drawOcean()

        if (engine.plinkoActive) {
            drawPlinkoBoard()
        } else {
            for (seg in engine.segments) {
                drawSegment(seg)
            }
            drawHero()
            drawDustRing()
            drawTrails()
        }
    }

    private fun drawSkyAndFarLand() {
        val cx = engine.camPos[0]
        val cz = engine.camPos[2]

        // Sky backdrop (no fog)
        GLES30.glUniform1f(uFogFar, 0f)
        GLES30.glDepthMask(false)
        drawMesh(
            mPlane, tex = texSky,
            tx = cx, ty = 85f, tz = cz - 260f,
            sx = 420f, sy = 170f, sz = 1f,
            colorRgb = floatArrayOf(engine.skyTintRgb[0], engine.skyTintRgb[1], engine.skyTintRgb[2]),
            uvRepX = 0.5f, uvRepY = 0.66f, uvOffX = 0.25f, uvOffY = 0.0f,
            unlit = true
        )

        // Pastel rainbow arch
        val rainbowCols = intArrayOf(0xFF9AA2, 0xFFB7B2, 0xFFDAC1, 0xE2F0CB, 0xB5EAD7, 0xC7CEEA)
        rainbowCols.forEachIndexed { i, c ->
            val r = 28f - i * 1.7f
            drawMesh(mTorusHalf, tx = cx, ty = 0f, tz = cz - 230f, sx = r, sy = r, sz = 4f, colorHex = c, unlit = true)
        }
        GLES30.glDepthMask(true)
        GLES30.glUniform1f(uFogNear, 95f)
        GLES30.glUniform1f(uFogFar, 215f)

        // Far candy mountains & castle
        val hillColors = intArrayOf(0xFFB3D9, 0xFFD6A5, 0xC9B6FF)
        for (m in farMounts) {
            drawMesh(mSphere, tx = cx + m.x, ty = -m.r * 0.12f, tz = cz + m.z, sx = m.r, sy = m.r * 0.62f, sz = m.r, colorHex = hillColors[m.variant])
        }
        // Candy castle on right
        drawFarTower(cx + 34f, cz - 176f, 26f, 3.6f, 0xFF8FC0)
        drawFarTower(cx + 45f, cz - 170f, 18f, 2.9f, 0xFF5F7E)
        drawFarTower(cx + 25f, cz - 170f, 14f, 2.4f, 0xA8E6A1)
        // Smaller keep on left
        drawFarTower(cx - 42f, cz - 170f, 18f, 2.8f, 0xFFCF6E)

        // Sky clouds
        for (cl in skyClouds) {
            for (p in cl.puffs) {
                drawMesh(mSphere, tx = cx + cl.x + p[0], ty = cl.y + p[1], tz = cz - 230f + cl.z + p[2], sx = p[3], sy = p[3], sz = p[3], colorHex = 0xFFF6FB, unlit = true)
            }
        }
    }

    private fun drawFarTower(x: Float, z: Float, h: Float, w: Float, colorHex: Int) {
        drawMesh(mCylinder, tx = x, ty = h * 0.5f, tz = z, sx = w, sy = h, sz = w, colorHex = 0xFFF6E2)
        val rh = 3.6f * w * 1.15f
        drawMesh(mCone, tx = x, ty = h + rh * 0.5f, tz = z, sx = w * 1.95f, sy = rh, sz = w * 1.95f, colorHex = colorHex)
    }

    private fun drawOcean() {
        drawMesh(
            mPlane, tex = texWater,
            tx = 0f, ty = -1.4f, tz = engine.ballZ,
            rx = -90f,
            sx = 900f, sy = 900f, sz = 1f,
            colorRgb = engine.waterRgb,
            uvRepX = 26f, uvRepY = 26f, uvOffY = (engine.t * 0.015f) % 1f
        )
    }

    private fun drawSegment(seg: TrackSegment) {
        val sz = seg.z
        val ti = engine.activeThemeIndex
        val halfW = PhysicsConfig.HALF_W

        // Ground body & lip
        drawMesh(mBox, tex = spongeTex[ti], tx = 0f, ty = -2.5f, tz = sz, sx = PhysicsConfig.ROAD_W, sy = 5f, sz = PhysicsConfig.SEG_LEN, uvRepX = 3f, uvRepY = 1f)
        drawMesh(mBox, tex = frostingTex[ti], tx = 0f, ty = -0.28f, tz = sz, sx = PhysicsConfig.ROAD_W + 0.7f, sy = 0.55f, sz = PhysicsConfig.SEG_LEN, uvRepX = 2f, uvRepY = 3f)
        // Wafer path
        drawMesh(mBox, tex = texWafer, tx = 0f, ty = 0.03f, tz = sz, sx = PhysicsConfig.ROAD_W - 0.2f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, uvRepX = 2.2f, uvRepY = 1f)

        // Side rails & neon strips
        for (s in intArrayOf(-1, 1)) {
            drawMesh(mBox, tex = texCane, tx = s * (halfW + 0.3f), ty = 0.15f, tz = sz, sx = 0.45f, sy = 0.55f, sz = PhysicsConfig.SEG_LEN, uvRepX = 10f, uvRepY = 1f)
            drawMesh(mBox, tx = s * (halfW - 0.12f), ty = 0.12f, tz = sz, sx = 0.2f, sy = 0.12f, sz = PhysicsConfig.SEG_LEN, colorHex = if (s < 0) 0x2FF0FF else 0xFF3FB0, unlit = true)
        }

        // Scenery
        for (sc in seg.scenery) {
            drawScenery(sc, sz)
        }

        // Boosters
        for (b in seg.boosters) {
            val wx = b.x; val wz = sz + b.z
            when (b.kind) {
                BoosterKind.PAD -> {
                    drawMesh(mCylinder, tex = texCane, tx = wx, ty = 0.13f, tz = wz, sx = 1.6f, sy = 0.26f, sz = 1.6f)
                    drawMesh(mCylinder, tx = wx, ty = 0.33f, tz = wz, sx = 1.15f, sy = 0.2f, sz = 1.15f, colorHex = 0xFF8FC0)
                    drawMesh(mCone, tx = wx, ty = 1.15f, tz = wz, sx = 0.45f, sy = 0.7f, sz = 0.45f, colorHex = 0xFFF6E2)
                }
                BoosterKind.RAMP -> {
                    drawMesh(mRamp, tex = texWafer, tx = wx, ty = 0f, tz = wz)
                }
                BoosterKind.BOUNCY -> {
                    val s = b.scale
                    drawMesh(mCylinder, tex = texChoco, tx = wx, ty = 0.17f * s, tz = wz, sx = 1.4f * s, sy = 0.34f * s, sz = 1.4f * s)
                    drawMesh(mCylinder, tx = wx, ty = 0.55f * s, tz = wz, sx = 1.05f * s, sy = 1.1f * s, sz = 1.05f * s, colorHex = 0xFFCF6E)
                    drawMesh(mSphere, tex = texChoco, tx = wx, ty = 1.15f * s, tz = wz, sx = 1.1f * s, sy = 1.1f * s, sz = 1.1f * s)
                    drawMesh(mSphere, tx = wx, ty = 1.72f * s, tz = wz, sx = 1.0f * s, sy = 0.9f * s, sz = 1.0f * s, colorHex = 0xC8875C)
                }
            }
        }

        // Obstacles
        for (o in seg.obstacles) {
            drawObstacle(o, sz)
        }

        // Pickups
        for (p in seg.pickups) {
            if (!p.visible) continue
            val wx = p.x; val wy = p.y; val wz = sz + p.z
            val tex = if (p.kind == PickupKind.SPARK) (texSparks[curGemId] ?: 0) else (texCoins[curCoinId] ?: 0)
            val sc = if (p.kind == PickupKind.SPARK) 2.1f else 1.5f
            drawMesh(mPlane, tex = tex, tx = wx, ty = wy, tz = wz, rz = p.rotZ * 57.2958f, sx = sc, sy = sc, sz = 1f, unlit = true)
        }
    }

    private fun drawScenery(sc: SceneryObj, segZ: Float) {
        val wx = sc.x; val wy = sc.y; val wz = segZ + sc.z
        val s = sc.scale
        val halfW = PhysicsConfig.HALF_W
        when (sc.kind) {
            SceneryKind.SIDE_WALK -> {
                val side = sc.side
                drawMesh(mBox, tx = side * (halfW + 2.6f), ty = PhysicsConfig.DECK_TOP * 0.5f, tz = segZ, sx = 4.2f, sy = 1.1f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFC2E0)
                drawMesh(mBox, tex = texCane, tx = side * (halfW + 4.55f), ty = 1.35f, tz = segZ, sx = 0.35f, sy = 0.5f, sz = PhysicsConfig.SEG_LEN, uvRepX = 8f, uvRepY = 1f)
                drawMesh(mBox, tex = texCane, tx = side * (halfW + 1.0f), ty = 1.15f, tz = segZ, sx = 0.3f, sy = 0.2f, sz = PhysicsConfig.SEG_LEN, uvRepX = 8f, uvRepY = 1f)
            }
            SceneryKind.DECK_RAMP -> {
                drawMesh(mBox, tex = texWafer, tx = sc.side * (halfW + 1.55f), ty = 0.57f, tz = wz, rz = sc.side * 24f, sx = 2.6f, sy = 0.28f, sz = 3.0f)
            }
            SceneryKind.TERRACE -> {
                drawMesh(mBox, tx = sc.side * (halfW + 2.6f), ty = 1.8f, tz = wz, sx = 3.6f, sy = 1.4f, sz = 7f, colorHex = 0xFFC2E0)
                drawMesh(mBox, tex = texCane, tx = sc.side * (halfW + 4.3f), ty = 2.7f, tz = wz, sx = 0.35f, sy = 0.5f, sz = 7f)
            }
            SceneryKind.SHELF -> {
                val drop = wy + 1.5f
                drawMesh(mCylinder, tex = texCane, tx = wx - 1.7f, ty = wy - drop * 0.5f, tz = wz, sx = 0.55f, sy = drop, sz = 0.55f)
                drawMesh(mCylinder, tex = texCane, tx = wx + 1.7f, ty = wy - drop * 0.5f, tz = wz, sx = 0.55f, sy = drop, sz = 0.55f)
                drawMesh(mBox, tex = texChoco, tx = wx, ty = wy - 0.33f, tz = wz, sx = 5.4f, sy = 1.1f, sz = 7f)
                drawMesh(mBox, tx = wx, ty = wy + 0.2f, tz = wz, sx = 5.6f, sy = 0.4f, sz = 7.2f, colorHex = 0xFFF6E2)
                drawMesh(mBox, tx = wx, ty = wy + 0.34f, tz = wz, sx = 5.7f, sy = 0.16f, sz = 7.3f, colorHex = 0xFF8FC0)
            }
            SceneryKind.CANDY_HILL -> {
                val hc = intArrayOf(0xFFB3D9, 0xFFD6A5, 0xC9B6FF)[sc.variant % 3]
                drawMesh(mSphere, tx = wx, ty = -s * 0.12f, tz = wz, sx = s, sy = s * 0.55f, sz = s, colorHex = hc)
            }
            SceneryKind.GINGER_HOUSE -> {
                drawMesh(mBox, tx = wx, ty = 1.15f * s, tz = wz, ry = sc.rotY * 57.3f, sx = 2.8f * s, sy = 2.3f * s, sz = 2.4f * s, colorHex = 0xB5713A)
                drawMesh(mCone, tx = wx, ty = 3.0f * s, tz = wz, ry = 45f + sc.rotY * 57.3f, sx = 2.3f * s, sy = 1.6f * s, sz = 2.3f * s, colorHex = 0xFFF6EA)
            }
            SceneryKind.CANDY_TREE -> {
                drawMesh(mCylinder, tx = wx, ty = wy + 1.3f * s, tz = wz, sx = 0.25f * s, sy = 2.6f * s, sz = 0.25f * s, colorHex = 0xFFF8EE)
                val crownCol = intArrayOf(0xFF8FC0, 0xA8E6A1, 0xFFCF6E)[(sc.treeKind.ordinal) % 3]
                when (sc.treeKind) {
                    TreeKind.CANE -> drawMesh(mTorusHalf, tex = texCane, tx = wx, ty = wy + 2.8f * s, tz = wz, sx = 1.1f * s, sy = 1.1f * s, sz = 1.1f * s)
                    TreeKind.CUPCAKE -> {
                        drawMesh(mCylinder, tx = wx, ty = wy + 2.85f * s, tz = wz, sx = s, sy = 0.55f * s, sz = s, colorHex = 0xFFF6E2)
                        drawMesh(mSphere, tx = wx, ty = wy + 3.25f * s, tz = wz, sx = 1.05f * s, sy = 1.05f * s, sz = 1.05f * s, colorHex = crownCol)
                    }
                    else -> {
                        drawMesh(mSphere, tx = wx - 0.5f * s, ty = wy + 2.8f * s, tz = wz, sx = 0.9f * s, sy = 0.9f * s, sz = 0.9f * s, colorHex = crownCol)
                        drawMesh(mSphere, tx = wx + 0.5f * s, ty = wy + 3.1f * s, tz = wz, sx = 0.85f * s, sy = 0.85f * s, sz = 0.85f * s, colorHex = crownCol)
                    }
                }
            }
            SceneryKind.ICE_CREAM -> {
                val scoopCol = intArrayOf(0xFFB3D9, 0xB8F0D8, 0xFFF3D6, 0x9C6446)[sc.variant % 4]
                drawMesh(mCone, tex = texWafer, tx = wx, ty = 1.8f * s, tz = wz, rx = 180f, sx = 1.7f * s, sy = 3.6f * s, sz = 1.7f * s)
                drawMesh(mSphere, tx = wx, ty = 4.0f * s, tz = wz, sx = 1.55f * s, sy = 1.55f * s, sz = 1.55f * s, colorHex = scoopCol)
            }
            SceneryKind.CRYSTAL_CLUSTER -> {
                val c = if (sc.variant == 0) 0xFFB347 else 0x6FD8FF
                drawMesh(mCone, tx = wx, ty = 1.2f * s, tz = wz, sx = 0.55f * s, sy = 2.4f * s, sz = 0.55f * s, colorHex = c)
                drawMesh(mCone, tx = wx + 0.6f * s, ty = 0.9f * s, tz = wz, rz = -15f, sx = 0.45f * s, sy = 1.8f * s, sz = 0.45f * s, colorHex = c)
            }
            SceneryKind.CUPCAKE -> {
                drawMesh(mCylinder, tex = texCane, tx = wx, ty = 0.7f * s, tz = wz, sx = 0.95f * s, sy = 1.4f * s, sz = 0.95f * s)
                drawMesh(mSphere, tx = wx, ty = 1.95f * s, tz = wz, sx = 0.9f * s, sy = 0.9f * s, sz = 0.9f * s, colorHex = 0xFFB3D9)
            }
            SceneryKind.GUMMY_BEAR -> {
                drawMesh(mSphere, tx = wx, ty = 1.15f * s, tz = wz, sx = 1.15f * s, sy = 1.25f * s, sz = s, colorHex = 0xFF5FA8)
                drawMesh(mSphere, tx = wx, ty = 2.5f * s, tz = wz, sx = 0.8f * s, sy = 0.8f * s, sz = 0.8f * s, colorHex = 0xFF5FA8)
                drawMesh(mSphere, tx = wx - 0.55f * s, ty = 3.1f * s, tz = wz, sx = 0.3f * s, sy = 0.3f * s, sz = 0.3f * s, colorHex = 0xFF5FA8)
                drawMesh(mSphere, tx = wx + 0.55f * s, ty = 3.1f * s, tz = wz, sx = 0.3f * s, sy = 0.3f * s, sz = 0.3f * s, colorHex = 0xFF5FA8)
            }
            SceneryKind.CAKE_ISLET -> {
                val ti = engine.activeThemeIndex
                drawMesh(mCylinder, tex = spongeTex[ti], tx = wx, ty = -1.7f, tz = wz, sx = 4.7f, sy = 3.2f, sz = 4.7f)
                drawMesh(mCylinder, tx = wx, ty = -0.75f, tz = wz, sx = 4.72f, sy = 0.34f, sz = 4.72f, colorHex = 0xFFF6E2)
                drawMesh(mCylinder, tex = frostingTex[ti], tx = wx, ty = 0.1f, tz = wz, sx = 4.9f, sy = 0.55f, sz = 4.9f)
            }
            SceneryKind.CANDY_CANE -> {
                drawMesh(mTorusHalf, tex = texCane, tx = wx, ty = 1.05f * s, tz = wz, sx = 1.05f * s, sy = 1.05f * s, sz = 1.05f * s)
            }
            SceneryKind.CANE_COLUMN -> {
                drawMesh(mCylinder, tex = texCane, tx = wx, ty = wy + 2.2f, tz = wz, sx = 1.0f, sy = 7f, sz = 1.0f)
            }
            SceneryKind.BUSH -> {
                drawMesh(mSphere, tx = wx, ty = 0.6f * s, tz = wz, sx = 0.9f * s, sy = 0.8f * s, sz = 0.9f * s, colorHex = 0x8BE06A)
            }
            SceneryKind.POSTER -> {
                drawMesh(mBox, tex = texCane, tx = wx, ty = 3.9f, tz = wz, ry = sc.rotY * 57.3f, sx = 4.4f, sy = 4.4f, sz = 0.2f)
                drawMesh(mPlane, tex = texPoster, tx = wx, ty = 3.9f, tz = wz + 0.13f, ry = sc.rotY * 57.3f, sx = 4.0f, sy = 4.0f, sz = 1f, unlit = true)
            }
            SceneryKind.GATE -> {
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tex = texCane, tx = side * 8.5f, ty = 3.8f, tz = wz, sx = 0.62f, sy = 7.6f, sz = 0.62f)
                    drawMesh(mSphere, tx = side * 8.5f, ty = 7.9f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.62f, colorHex = 0xFFCF6E)
                }
                drawMesh(mTorusHalf, tex = texCane, tx = 0f, ty = 7.6f, tz = wz, sx = 8.6f, sy = 3.87f, sz = 1.5f)
                drawMesh(mPlane, tex = signTex[sc.variant % signTex.size], tx = 0f, ty = 6.2f, tz = wz + 0.25f, sx = 4.8f, sy = 1.5f, sz = 1f, unlit = true)
            }
            SceneryKind.LOLLIPOP_DECOR -> {
                drawMesh(mCylinder, tx = wx, ty = wy + 1.6f * s, tz = wz, sx = 0.1f * s, sy = 3.2f * s, sz = 0.1f * s, colorHex = 0xFFF8EE)
                val headTex = if (sc.variant == 0) texLolliRed else texLolliBlue
                drawMesh(mCylinder, tex = headTex, tx = wx, ty = wy + 3.4f * s, tz = wz, rx = 90f, sx = 0.85f * s, sy = 0.24f * s, sz = 0.85f * s)
            }
            SceneryKind.GUMDROP_DECOR -> {
                val c = intArrayOf(0xFF6FAE, 0x8BE06A, 0xFFD34D, 0xB07CFF, 0x6FD8FF)[sc.variant % 5]
                drawMesh(mSphere, tx = wx, ty = wy + 0.42f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.62f * s, colorHex = c)
            }
            SceneryKind.MARSHMALLOW_DECOR -> {
                drawMesh(mBox, tx = wx, ty = wy + 0.36f * s, tz = wz, sx = 0.95f * s, sy = 0.72f * s, sz = 0.95f * s, colorHex = 0xFFFAF2)
            }
            else -> {}
        }
    }

    private fun drawObstacle(o: ObstacleObj, segZ: Float) {
        val wx = o.x; val wz = segZ + o.z
        when (o.kind) {
            ObstacleKind.FENCE -> {
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tex = texCane, tx = wx + s * 1.5f, ty = 0.85f, tz = wz, sx = 0.22f, sy = 1.75f, sz = 0.22f)
                }
                drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, sx = 3.3f, sy = 0.2f, sz = 0.16f, colorRgb = engine.hurdleRgb)
                drawMesh(mBox, tx = wx, ty = 1.2f, tz = wz, sx = 3.3f, sy = 0.2f, sz = 0.16f, colorRgb = engine.hurdleRgb)
            }
            ObstacleKind.MACARON -> {
                val col = intArrayOf(0xFF8FC0, 0xA8E6A1, 0xFFCF6E)[o.variant % 3]
                drawMesh(mSphere, tx = wx, ty = 1.0f, tz = wz, sx = 0.95f, sy = 0.55f, sz = 0.95f, colorHex = col)
                drawMesh(mSphere, tx = wx, ty = 0.34f, tz = wz, sx = 0.95f, sy = 0.55f, sz = 0.95f, colorHex = col)
                drawMesh(mCylinder, tx = wx, ty = 0.67f, tz = wz, sx = 0.78f, sy = 0.3f, sz = 0.78f, colorHex = 0xFFF6E2)
            }
            ObstacleKind.LOLLIPOP -> {
                drawMesh(mCylinder, tx = wx, ty = 1.6f, tz = wz, sx = 0.1f, sy = 3.2f, sz = 0.1f, colorHex = 0xFFF8EE)
                val headTex = if (o.variant % 2 == 0) texLolliRed else texLolliBlue
                drawMesh(mCylinder, tex = headTex, tx = wx, ty = 3.4f, tz = wz, rx = 90f, sx = 0.85f, sy = 0.24f, sz = 0.85f)
            }
            ObstacleKind.CHOCOLATE -> {
                drawMesh(mBox, tex = texChoco, tx = wx, ty = 0.95f, tz = wz, ry = o.rotY * 57.3f, sx = 2.6f, sy = 1.9f, sz = 1.3f, uvRepX = 2f, uvRepY = 2f)
            }
            ObstacleKind.CITRUS -> {
                val (rind, pulp) = when (o.variant % 3) {
                    0 -> 0xFFA62B to 0xFFBE55
                    1 -> 0x6ECB63 to 0xA8E890
                    else -> 0xFF9E7D to 0xFF6F7D
                }
                drawMesh(mCylinder, tx = wx, ty = 0.95f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 0.95f, sy = 0.34f, sz = 0.95f, colorHex = rind)
                drawMesh(mCylinder, tx = wx, ty = 0.95f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 0.74f, sy = 0.38f, sz = 0.74f, colorHex = pulp)
            }
            ObstacleKind.CLOUD -> {
                val puffs = arrayOf(
                    floatArrayOf(0f, 1.0f, 0f, 0.71f),
                    floatArrayOf(-0.72f, 0.9f, 0.1f, 0.53f),
                    floatArrayOf(0.72f, 0.9f, 0.1f, 0.53f),
                    floatArrayOf(-0.36f, 1.42f, 0f, 0.5f),
                    floatArrayOf(0.36f, 1.42f, 0f, 0.5f)
                )
                for (p in puffs) {
                    drawMesh(mSphere, tx = wx + p[0], ty = p[1], tz = wz + p[2], sx = p[3], sy = p[3], sz = p[3], colorHex = 0xFFFDFB)
                }
                drawMesh(mSphere, tx = wx - 0.28f, ty = 1.12f, tz = wz + 0.72f, sx = 0.1f, sy = 0.1f, sz = 0.1f, colorHex = 0x33202C)
                drawMesh(mSphere, tx = wx + 0.28f, ty = 1.12f, tz = wz + 0.72f, sx = 0.1f, sy = 0.1f, sz = 0.1f, colorHex = 0x33202C)
            }
            ObstacleKind.BAR -> {
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tex = texCane, tx = wx + s * 1.4f, ty = 0.57f, tz = wz, sx = 0.24f, sy = 1.15f, sz = 0.24f)
                }
                drawMesh(mBox, tx = wx, ty = 1.75f, tz = wz, sx = 3.3f, sy = 0.5f, sz = 0.4f, colorRgb = engine.hurdleRgb)
            }
        }
    }

    private fun drawHero() {
        // Blob shadow
        val lift = (engine.ballY - PhysicsConfig.groundY(engine.ballX) - PhysicsConfig.BALL_R).coerceAtLeast(0f)
        val shadowScale = (1f - lift * 0.16f).coerceIn(0.45f, 1f) * PhysicsConfig.BALL_R * 1.15f
        val shadowAlpha = (0.2f - lift * 0.03f).coerceIn(0.05f, 0.2f)
        drawMesh(
            mCircle,
            tx = engine.ballX, ty = PhysicsConfig.groundY(engine.ballX) + 0.03f, tz = engine.ballZ,
            rx = -90f, sx = shadowScale, sy = shadowScale, sz = 1f,
            colorHex = 0x8A3B66, alpha = shadowAlpha, unlit = true
        )

        // Build hierarchy: playerGroup -> visualRoot -> model
        val info = customHeroInfo ?: heroInfo
        val heroMesh = mCustomHero ?: mHero
        if (heroMesh != null && info != null) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, engine.ballX, engine.heroRenderY, engine.ballZ)
            Matrix.rotateM(model, 0, engine.heroGroupRotY * 57.2958f, 0f, 1f, 0f)
            Matrix.rotateM(model, 0, engine.heroGroupRotZ * 57.2958f, 0f, 0f, 1f)
            Matrix.scaleM(model, 0, engine.heroScaleX, engine.heroScaleY, engine.heroScaleZ)
            Matrix.rotateM(model, 0, engine.heroRotX * 57.2958f, 1f, 0f, 0f)
            Matrix.rotateM(model, 0, engine.heroRotZ * 57.2958f, 0f, 0f, 1f)
            Matrix.rotateM(model, 0, engine.heroRotY * 57.2958f, 0f, 1f, 0f)
            Matrix.translateM(model, 0, info.offsetX, info.offsetY + engine.heroBobY, info.offsetZ)
            Matrix.scaleM(model, 0, info.scale, info.scale, info.scale)

            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES30.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
            GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0)
            GLES30.glUniform2f(uUvRepeat, 1f, 1f)
            GLES30.glUniform2f(uUvOffset, 0f, 0f)
            GLES30.glUniform4f(uColor, 1f, 1f, 1f, 1f)
            GLES30.glUniform3f(uEmissive, 0f, 0f, 0f)
            GLES30.glUniform1f(uUnlit, 0f)
            if (texHeroCurrent != 0) {
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texHeroCurrent)
                GLES30.glUniform1f(uHasTex, 1f)
            } else {
                GLES30.glUniform1f(uHasTex, 0f)
            }
            heroMesh.bindAndDraw()
        } else {
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, sx = PhysicsConfig.BALL_R, sy = PhysicsConfig.BALL_R * 0.96f, sz = PhysicsConfig.BALL_R, colorHex = 0xB07CF0)
        }

        // Curl shell
        val k = engine.rolloCurl
        if (k > 0.03f) {
            val s = 1f + (1f - k) * 0.45f
            val r = (info?.heroRadius ?: PhysicsConfig.BALL_R) * s
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, sx = r * 1.3f, sy = r * 1.3f, sz = r * 1.3f, colorHex = 0xFFF6C9, alpha = k * 0.28f, unlit = true)
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rz = engine.curlRotZ * 57.2958f, sx = r * 1.55f, sy = r * 1.55f, sz = r * 1.55f, colorHex = 0xFFE98A, alpha = k * 0.9f, unlit = true)
        }
    }

    private fun drawDustRing() {
        if (engine.dustLife <= 0f) return
        val k = (engine.dustLife / 0.4f).coerceAtLeast(0f)
        val sc = 1f + (1f - k) * 2.4f
        drawMesh(mRing, tx = engine.dustX, ty = 0.06f, tz = engine.dustZ, rx = -90f, sx = sc, sy = sc, sz = 1f, colorHex = 0xFFF0F6, alpha = k * 0.75f, unlit = true)
    }

    private fun drawTrails() {
        GLES30.glDepthMask(false)
        for (dot in engine.trailPool) {
            if (!dot.active) continue
            val k = (dot.life / dot.maxLife).coerceIn(0f, 1f)
            val sc = dot.size * (0.3f + 0.7f * k)
            val alpha = dot.opacity * (k * 1.4f).coerceAtMost(1f)
            val tex = texTrails[dot.kind] ?: 0
            drawMesh(mPlane, tex = tex, tx = dot.x, ty = dot.y, tz = dot.z, rz = dot.rotZ * 57.2958f, sx = sc, sy = sc, sz = 1f, colorHex = dot.color, alpha = alpha, unlit = true)
        }
        GLES30.glDepthMask(true)
    }

    private fun drawPlinkoBoard() {
        drawMesh(mBox, tx = 0f, ty = 7f, tz = -12f, sx = 18f, sy = 14f, sz = 0.6f, colorHex = 0x2B1B3D)
        for (s in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = s * 9.2f, ty = 7f, tz = 0f, sx = 0.45f, sy = 14f, sz = 26f, colorHex = 0xFF5FA2)
        }
        for (peg in engine.plinkoPegs) {
            drawMesh(mSphere, tx = peg.x, ty = peg.y, tz = peg.z, sx = 0.24f, sy = 0.24f, sz = 0.24f, colorHex = 0xFFD36B)
        }
        for (slot in engine.plinkoSlots) {
            drawMesh(mBox, tx = slot.x, ty = slot.y, tz = slot.z, rz = slot.rotZ * 57.3f, sx = 2.6f, sy = 0.5f, sz = 3.2f, colorHex = 0x1B2B4A)
        }
        drawMesh(mBox, tx = 0f, ty = 7.4f, tz = 0f, sx = 8f, sy = 0.5f, sz = 3f, colorHex = 0x3A2A4A)
        if (engine.plinkoBallVisible) {
            drawMesh(mSphere, tx = engine.plinkoBallX, ty = engine.plinkoBallY, tz = engine.plinkoBallZ, rx = engine.plinkoBallRotX * 57.3f, rz = engine.plinkoBallRotZ * 57.3f, sx = 0.55f, sy = 0.55f, sz = 0.55f, colorHex = 0xFFE066)
        }
    }

    private fun drawMesh(
        mesh: GpuMesh,
        tex: Int = 0,
        tx: Float = 0f, ty: Float = 0f, tz: Float = 0f,
        rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
        colorHex: Int = 0xFFFFFF,
        colorRgb: FloatArray? = null,
        alpha: Float = 1f,
        uvRepX: Float = 1f, uvRepY: Float = 1f,
        uvOffX: Float = 0f, uvOffY: Float = 0f,
        unlit: Boolean = false
    ) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, tx, ty, tz)
        if (ry != 0f) Matrix.rotateM(model, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(model, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(model, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(model, 0, sx, sy, sz)

        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
        GLES30.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES30.glUniform2f(uUvRepeat, uvRepX, uvRepY)
        GLES30.glUniform2f(uUvOffset, uvOffX, uvOffY)

        if (colorRgb != null) {
            GLES30.glUniform4f(uColor, colorRgb[0], colorRgb[1], colorRgb[2], alpha)
        } else {
            val r = ((colorHex shr 16) and 0xFF) / 255f
            val g = ((colorHex shr 8) and 0xFF) / 255f
            val b = (colorHex and 0xFF) / 255f
            GLES30.glUniform4f(uColor, r, g, b, alpha)
        }
        GLES30.glUniform3f(uEmissive, 0f, 0f, 0f)
        GLES30.glUniform1f(uUnlit, if (unlit) 1f else 0f)
        if (tex != 0) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
            GLES30.glUniform1f(uHasTex, 1f)
        } else {
            GLES30.glUniform1f(uHasTex, 0f)
        }
        mesh.bindAndDraw()
    }
}

class MakerPreviewGLRenderer(private val context: Context) : GLSurfaceView.Renderer {
    private var prog = 0
    private var uMvp = 0; private var uModel = 0; private var uUvRepeat = 0; private var uUvOffset = 0
    private var uTex = 0; private var uHasTex = 0; private var uColor = 0; private var uEmissive = 0
    private var uLightDir = 0; private var uCamPos = 0; private var uFogColor = 0
    private var uFogNear = 0; private var uFogFar = 0; private var uUnlit = 0

    private val proj = FloatArray(16)
    private val view = FloatArray(16)
    private val vp = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)

    private var heroMesh: GpuMesh? = null
    private var heroInfo: LoadedGltfHero? = null
    private var customMesh: GpuMesh? = null
    private var customInfo: LoadedGltfHero? = null
    private var desiredTexBmp: Bitmap? = null
    private var texId = 0
    private var defaultTexId = 0
    private var angleY = -15f
    private var lastNs = System.nanoTime()
    private val queue = ConcurrentLinkedQueue<() -> Unit>()

    fun updateTexture(bmp: Bitmap?) {
        if (bmp == null) return
        desiredTexBmp = bmp
        queue.add {
            if (texId != 0 && texId != defaultTexId) GLES30.glDeleteTextures(1, intArrayOf(texId), 0)
            texId = GlHelper.uploadTexture(bmp, repeat = false, recycleAfter = false)
        }
    }

    fun updatePreviewModel(customHero: LoadedGltfHero?, texBmp: Bitmap?, resetToDefault: Boolean = false) {
        if (texBmp != null) desiredTexBmp = texBmp
        else if (resetToDefault) desiredTexBmp = null
        queue.add {
            if (customHero != null) {
                customMesh?.dispose()
                customMesh = GpuMesh(customHero.mesh)
                customInfo = customHero
            } else if (resetToDefault) {
                customMesh?.dispose()
                customMesh = null
                customInfo = null
            }
            if (texBmp != null) {
                if (texId != 0 && texId != defaultTexId) GLES30.glDeleteTextures(1, intArrayOf(texId), 0)
                texId = GlHelper.uploadTexture(texBmp, repeat = false, recycleAfter = false)
            } else if (customHero != null) {
                if (texId != 0 && texId != defaultTexId) GLES30.glDeleteTextures(1, intArrayOf(texId), 0)
                texId = if (customHero.baseColor != null) {
                    GlHelper.uploadTexture(customHero.baseColor, repeat = false, recycleAfter = false)
                } else 0
            } else if (resetToDefault) {
                texId = defaultTexId
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        prog = GlHelper.buildProgram()
        uMvp = GLES30.glGetUniformLocation(prog, "uMvp")
        uModel = GLES30.glGetUniformLocation(prog, "uModel")
        uUvRepeat = GLES30.glGetUniformLocation(prog, "uUvRepeat")
        uUvOffset = GLES30.glGetUniformLocation(prog, "uUvOffset")
        uTex = GLES30.glGetUniformLocation(prog, "uTex")
        uHasTex = GLES30.glGetUniformLocation(prog, "uHasTex")
        uColor = GLES30.glGetUniformLocation(prog, "uColor")
        uEmissive = GLES30.glGetUniformLocation(prog, "uEmissive")
        uLightDir = GLES30.glGetUniformLocation(prog, "uLightDir")
        uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
        uFogColor = GLES30.glGetUniformLocation(prog, "uFogColor")
        uFogNear = GLES30.glGetUniformLocation(prog, "uFogNear")
        uFogFar = GLES30.glGetUniformLocation(prog, "uFogFar")
        uUnlit = GLES30.glGetUniformLocation(prog, "uUnlit")

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        texId = 0
        heroInfo = GltfMeshLoader.loadPuffHero(context)
        heroInfo?.let { info ->
            heroMesh = GpuMesh(info.mesh)
            defaultTexId = GlHelper.uploadTexture(info.baseColor, repeat = false, recycleAfter = false)
        }
        customMesh = customInfo?.let { GpuMesh(it.mesh) }
        texId = when {
            desiredTexBmp != null -> GlHelper.uploadTexture(desiredTexBmp, repeat = false, recycleAfter = false)
            customInfo?.baseColor != null -> GlHelper.uploadTexture(customInfo?.baseColor, repeat = false, recycleAfter = false)
            else -> defaultTexId
        }
        lastNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        Matrix.perspectiveM(proj, 0, 34f, width.toFloat() / height.coerceAtLeast(1), 0.1f, 50f)
    }

    override fun onDrawFrame(gl: GL10?) {
        while (true) {
            val task = queue.poll() ?: break
            task()
        }
        val now = System.nanoTime()
        val dt = ((now - lastNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
        lastNs = now
        angleY = (angleY + dt * 26f) % 360f

        GLES30.glClearColor(0.141f, 0.102f, 0.231f, 1f) // #241a3b
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val mesh = customMesh ?: heroMesh ?: return
        val info = customInfo ?: heroInfo ?: return

        GLES30.glUseProgram(prog)
        Matrix.setLookAtM(view, 0, 0f, 0.2f, 4.2f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, angleY, 0f, 1f, 0f)
        Matrix.translateM(model, 0, info.offsetX, info.offsetY, info.offsetZ)
        Matrix.scaleM(model, 0, info.scale, info.scale, info.scale)
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)

        GLES30.glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, model, 0)
        GLES30.glUniform2f(uUvRepeat, 1f, 1f)
        GLES30.glUniform2f(uUvOffset, 0f, 0f)
        GLES30.glUniform4f(uColor, 1f, 1f, 1f, 1f)
        GLES30.glUniform3f(uEmissive, 0f, 0f, 0f)
        GLES30.glUniform3f(uLightDir, 0.4f, 0.65f, 0.8f)
        GLES30.glUniform3f(uCamPos, 0f, 0.2f, 4.2f)
        GLES30.glUniform1f(uFogFar, 0f)
        GLES30.glUniform1f(uUnlit, 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(uTex, 0)
        if (texId != 0) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glUniform1f(uHasTex, 1f)
        } else {
            GLES30.glUniform1f(uHasTex, 0f)
        }
        mesh.bindAndDraw()
    }
}
