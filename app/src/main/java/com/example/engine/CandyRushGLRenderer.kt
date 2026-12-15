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
import com.example.graphics.HeroEye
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
import kotlin.math.floor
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

    /** Fixed place of each star in the night sky: x, y, z offset and size. */
    private val nightStars: List<FloatArray> = run {
        val r = Random(11)
        List(100) {
            floatArrayOf(
                r.nextFloat() * 430f - 215f,
                16f + r.nextFloat() * 135f,
                r.nextFloat() * 70f - 35f,
                0.7f + r.nextFloat() * 1.7f
            )
        }
    }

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
    private lateinit var mCrystal: GpuMesh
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
    private var texChocoRoad = 0
    private var texWaffleCone = 0
    private var texPeppermint = 0
    private var texRainbowLolli = 0
    private var texDonutGlaze = 0
    private var texChevronPad = 0
    private var texChoco = 0
    private var texCane = 0
    private var texLolliRed = 0
    private var texLolliBlue = 0
    private var texSky = 0
    private var texPoster = 0
    private var texGrass = 0
    private var texHeroDefault = 0
    private var texHeroCurrent = 0
    private val texCoins = mutableMapOf<String, Int>()
    private val texSparks = mutableMapOf<String, Int>()
    private val texTrails = mutableMapOf<TrailKind, Int>()

    private var heroSourceBmp: Bitmap? = null
    private var desiredHeroTexBmp: Bitmap? = null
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

    fun requestHeroAppearance(
        customHero: LoadedGltfHero?,
        clearCustomMesh: Boolean,
        texBmp: Bitmap?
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
            desiredHeroTexBmp = texBmp
            if (texBmp != null) {
                if (texHeroCurrent != 0 && texHeroCurrent != texHeroDefault) {
                    GLES30.glDeleteTextures(1, intArrayOf(texHeroCurrent), 0)
                }
                texHeroCurrent = GlHelper.uploadTexture(texBmp, repeat = false, recycleAfter = false)
            } else if (customHero != null) {
                if (texHeroCurrent != 0 && texHeroCurrent != texHeroDefault) {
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

        // Reset GL IDs on new EGL surface
        mHero = null
        mCustomHero = null
        frostingTex.fill(0)
        spongeTex.fill(0)
        signTex.fill(0)
        texSky = 0; texPoster = 0
        texHeroDefault = 0; texHeroCurrent = 0
        texCoins.clear(); texSparks.clear(); texTrails.clear()

        // Fast lightweight primitive meshes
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
        mCrystal = GpuMesh(MeshBuilder.crystalShard())

        // Upload only tiny essential textures needed for Frame 1 immediately
        val initTheme = engine.activeThemeIndex
        val th0 = GameCatalog.THEMES[initTheme]
        frostingTex[initTheme] = GlHelper.uploadTexture(TexturePainter.frostingBitmap(th0), repeat = true, recycleAfter = true)
        spongeTex[initTheme] = GlHelper.uploadTexture(TexturePainter.spongeBitmap(th0), repeat = true, recycleAfter = true)
        signTex[initTheme] = GlHelper.uploadTexture(TexturePainter.signBitmap(th0.name), repeat = false, recycleAfter = true)

        texWater = GlHelper.uploadTexture(TexturePainter.waterBitmap(), repeat = true, recycleAfter = true)
        texWafer = GlHelper.uploadTexture(TexturePainter.waferBitmap(), repeat = true, recycleAfter = true)
        texChocoRoad = GlHelper.uploadTexture(TexturePainter.chocoRoadBitmap(), repeat = true, recycleAfter = true)
        texWaffleCone = GlHelper.uploadTexture(TexturePainter.waffleConeBitmap(), repeat = true, recycleAfter = true)
        texPeppermint = GlHelper.uploadTexture(TexturePainter.peppermintPinwheelBitmap(), repeat = false, recycleAfter = true)
        texRainbowLolli = GlHelper.uploadTexture(TexturePainter.rainbowDiscBitmap(), repeat = false, recycleAfter = true)
        texDonutGlaze = GlHelper.uploadTexture(TexturePainter.donutGlazeBitmap(), repeat = true, recycleAfter = true)
        texChevronPad = GlHelper.uploadTexture(TexturePainter.chevronPadBitmap(), repeat = false, recycleAfter = true)
        texChoco = GlHelper.uploadTexture(TexturePainter.chocolateBitmap(), repeat = true, recycleAfter = true)
        texCane = GlHelper.uploadTexture(TexturePainter.stripeBitmap(0xFFE62B47.toInt(), 0xFFFFF8F5.toInt()), repeat = true, recycleAfter = true)
        texLolliRed = GlHelper.uploadTexture(TexturePainter.discBitmap(0xFFFF3B5C.toInt(), 0xFFFFF6F2.toInt()), repeat = false, recycleAfter = true)
        texLolliBlue = GlHelper.uploadTexture(TexturePainter.discBitmap(0xFF3BA9FF.toInt(), 0xFFFFFFFF.toInt()), repeat = false, recycleAfter = true)
        texCoins[curCoinId] = GlHelper.uploadTexture(
            if (curCoinId == "star") {
                TexturePainter.loadMaskedIconBitmap(context, "assets/star_coin.webp", size = 128, circleClip = true, darkCutoff = 42)
                    ?: TexturePainter.coinBitmap(curCoinId)
            } else {
                TexturePainter.coinBitmap(curCoinId)
            },
            repeat = false,
            recycleAfter = true
        )
        texSparks[curGemId] = GlHelper.uploadTexture(
            if (curGemId == "spark") {
                TexturePainter.loadMaskedIconBitmap(context, "assets/sparkle_gem.webp", size = 128, circleClip = false, darkCutoff = 54)
                    ?: TexturePainter.sparkBitmap(curGemId)
            } else {
                TexturePainter.sparkBitmap(curGemId)
            },
            repeat = false,
            recycleAfter = true
        )

        customHeroInfo?.let { mCustomHero = GpuMesh(it.mesh) }
        desiredHeroTexBmp?.let {
            texHeroCurrent = GlHelper.uploadTexture(it, repeat = false, recycleAfter = false)
        }

        // Load heavy 7.5MB GLTF mesh, large JPEGs, and secondary biomes off the GL thread
        Thread {
            val loadedHero = GltfMeshLoader.loadPuffHero(context)
            val skyBmp = TexturePainter.loadAssetBitmap(context, "assets/sky.jpg", maxDim = 1024)
            val posterBmp = TexturePainter.loadAssetBitmap(context, "assets/puff-poster.jpg", maxDim = 512)
            val grassBmp = TexturePainter.loadAssetBitmap(context, "assets/island_grass.webp", maxDim = 256)
            glQueue.add {
                loadedHero?.let { info ->
                    heroInfo = info
                    mHero = GpuMesh(info.mesh)
                    heroSourceBmp = info.baseColor
                    texHeroDefault = GlHelper.uploadTexture(info.baseColor, repeat = false, recycleAfter = false)
                }
                if (skyBmp != null) texSky = GlHelper.uploadTexture(skyBmp, repeat = false, recycleAfter = true)
                if (posterBmp != null) texPoster = GlHelper.uploadTexture(posterBmp, repeat = false, recycleAfter = true)
                if (grassBmp != null) texGrass = GlHelper.uploadTexture(grassBmp, repeat = true, recycleAfter = true)
                texHeroCurrent = when {
                    desiredHeroTexBmp != null -> GlHelper.uploadTexture(desiredHeroTexBmp, repeat = false, recycleAfter = false)
                    customHeroInfo?.baseColor != null -> GlHelper.uploadTexture(customHeroInfo?.baseColor, repeat = false, recycleAfter = false)
                    else -> texHeroDefault
                }
            }

            // Remaining biome, pickup, and trail textures in background
            GameCatalog.THEMES.forEachIndexed { i, t ->
                if (i != initTheme) {
                    val f = TexturePainter.frostingBitmap(t)
                    val s = TexturePainter.spongeBitmap(t)
                    val sg = TexturePainter.signBitmap(t.name)
                    glQueue.add {
                        if (frostingTex[i] == 0) frostingTex[i] = GlHelper.uploadTexture(f, repeat = true, recycleAfter = true) else f.recycle()
                        if (spongeTex[i] == 0) spongeTex[i] = GlHelper.uploadTexture(s, repeat = true, recycleAfter = true) else s.recycle()
                        if (signTex[i] == 0) signTex[i] = GlHelper.uploadTexture(sg, repeat = false, recycleAfter = true) else sg.recycle()
                    }
                }
            }
            for (c in GameCatalog.WORLD_COIN) {
                if (c.id != curCoinId) {
                    val bmp = if (c.id == "star") {
                        TexturePainter.loadMaskedIconBitmap(context, "assets/star_coin.webp", size = 128, circleClip = true, darkCutoff = 42)
                            ?: TexturePainter.coinBitmap(c.id)
                    } else {
                        TexturePainter.coinBitmap(c.id)
                    }
                    glQueue.add { texCoins[c.id] = GlHelper.uploadTexture(bmp, repeat = false, recycleAfter = true) }
                }
            }
            for (g in GameCatalog.WORLD_GEM) {
                if (g.id != curGemId) {
                    val bmp = if (g.id == "spark") {
                        TexturePainter.loadMaskedIconBitmap(context, "assets/sparkle_gem.webp", size = 128, circleClip = false, darkCutoff = 54)
                            ?: TexturePainter.sparkBitmap(g.id)
                    } else {
                        TexturePainter.sparkBitmap(g.id)
                    }
                    glQueue.add { texSparks[g.id] = GlHelper.uploadTexture(bmp, repeat = false, recycleAfter = true) }
                }
            }
            for (tk in TrailKind.entries) {
                if (tk != TrailKind.NONE) {
                    val bmp = TexturePainter.trailBitmap(tk)
                    glQueue.add { texTrails[tk] = GlHelper.uploadTexture(bmp, repeat = false, recycleAfter = true) }
                }
            }
        }.start()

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
        if (engine.plinkoActive) {
            // Dedicated Plinko camera: frames the whole peg board head-on
            Matrix.setLookAtM(view, 0, 0f, 4.2f, 52f, 0f, 4.2f, -6f, 0f, 1f, 0f)
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        }

        GLES30.glUniform3f(uLightDir, -0.45f, 0.85f, 0.35f)
        GLES30.glUniform3f(uCamPos, engine.camPos[0], engine.camPos[1], engine.camPos[2])
        GLES30.glUniform3f(uFogColor, engine.fogRgb[0], engine.fogRgb[1], engine.fogRgb[2])
        GLES30.glUniform1f(uFogNear, 95f)
        GLES30.glUniform1f(uFogFar, 215f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform1i(uTex, 0)

        if (engine.plinkoActive) {
            drawPlinkoBoard()
        } else {
            drawSkyAndFarLand()
            drawOcean()
            for (seg in engine.segments) {
                drawSegment(seg)
            }
            if (engine.activeThemeIndex >= GameCatalog.CHICK_THEME_INDEX) drawNightLife()
            if (engine.activeThemeIndex == GameCatalog.RAINY_THEME_INDEX) drawRain()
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

        if (engine.activeThemeIndex >= GameCatalog.MIDNIGHT_THEME_INDEX) {
            // Night level: two thick neon rainbows in the sky, a field of stars and a pale moon.
            val neon = intArrayOf(0xFF4D6D, 0xFFB347, 0xFFE64D, 0x5CE07A, 0x4DD2FF, 0x8C6BFF)
            for (arc in 0 until 2) {
                val bx = cx + if (arc == 0) -38f else 48f
                neon.forEachIndexed { i, c ->
                    val r = 60f - i * 3.6f + arc * 7f
                    drawMesh(
                        mTorusHalf, tx = bx, ty = -2f, tz = cz - 232f,
                        sx = r, sy = r * 0.9f, sz = 5f,
                        colorHex = c, alpha = 0.85f, unlit = true
                    )
                }
            }
            // Stars: small white balls that sit far behind the track and twinkle.
            nightStars.forEachIndexed { i, st ->
                val tw = 0.5f + 0.5f * sin(engine.t * 2.1f + i * 1.7f)
                val size = st[3] * (0.7f + 0.55f * tw)
                drawMesh(
                    mSphere, tx = cx + st[0], ty = st[1], tz = cz - 210f + st[2],
                    sx = size, sy = size, sz = size,
                    colorHex = 0xFFFFFF, alpha = 0.55f + 0.45f * tw, unlit = true
                )
            }
            // A shooting star crosses the sky now and then.
            val shoot = engine.t % 7f
            if (shoot < 1.1f) {
                val k = shoot / 1.1f
                val sx = cx - 130f + k * 240f
                val sy = 132f - k * 52f
                for (j in 0 until 5) {
                    val size = 3.4f - j * 0.6f
                    drawMesh(
                        mSphere, tx = sx - j * 4.6f, ty = sy + j * 1.0f, tz = cz - 206f,
                        sx = size, sy = size, sz = size,
                        colorHex = 0xFFF3B0, alpha = 0.9f - j * 0.16f, unlit = true
                    )
                }
            }
            // Moon
            drawMesh(mSphere, tx = cx + 104f, ty = 82f, tz = cz - 245f, sx = 15f, sy = 15f, sz = 15f, colorHex = 0xFFF6E0, unlit = true)
            drawMesh(mSphere, tx = cx + 100f, ty = 79f, tz = cz - 244f, sx = 18f, sy = 18f, sz = 18f, colorHex = 0x8F7ADA, alpha = 0.18f, unlit = true)
        } else {
            // Pastel rainbow arch on right & center horizon
            val rainbowCols = intArrayOf(0xFF8AA5, 0xFFB784, 0xFFEA8A, 0x9DF0B8, 0x8BE2FF, 0xC7B8FF)
            rainbowCols.forEachIndexed { i, c ->
                val r = 46f - i * 2.2f
                drawMesh(mTorusHalf, tx = cx + 28f, ty = -2f, tz = cz - 225f, sx = r, sy = r * 0.85f, sz = 4f, colorHex = c, alpha = 0.72f, unlit = true)
            }
        }
        GLES30.glDepthMask(true)
        GLES30.glUniform1f(uFogNear, 105f)
        GLES30.glUniform1f(uFogFar, 235f)

        // Towering Waffle Cone Mountains & Frosted Chocolate Peaks on Horizon
        for (i in farMounts.indices) {
            val m = farMounts[i]
            val mx = cx + m.x
            val mz = cz + m.z
            val mh = m.r * 1.15f
            val mw = m.r * 0.62f
            if (i % 2 == 0) {
                drawWafflePeak(mx, mz, mw, mh, isWaffle = true)
            } else {
                drawWafflePeak(mx, mz, mw * 0.85f, mh * 0.78f, isWaffle = false)
            }
        }

        // Sky clouds lit with warm pink cotton glow
        for (cl in skyClouds) {
            for (p in cl.puffs) {
                drawMesh(mSphere, tx = cx + cl.x + p[0], ty = cl.y + p[1], tz = cz - 220f + cl.z + p[2], sx = p[3] * 1.4f, sy = p[3] * 0.95f, sz = p[3], colorHex = 0xFFF4F9, unlit = true)
            }
        }
    }

    private fun drawWafflePeak(x: Float, z: Float, w: Float, h: Float, isWaffle: Boolean) {
        if (isWaffle) {
            drawMesh(mCone, tex = texWaffleCone, tx = x, ty = h * 0.5f - 2f, tz = z, sx = w, sy = h, sz = w, uvRepX = 3f, uvRepY = 3f)
        } else {
            drawMesh(mCone, tx = x, ty = h * 0.5f - 2f, tz = z, sx = w, sy = h, sz = w, colorHex = 0x9C6644)
        }
        // Whipped-cream icing snowcap + drips + colorful sprinkles
        drawMesh(mCone, tx = x, ty = h * 0.82f - 2f, tz = z, sx = w * 0.38f, sy = h * 0.36f, sz = w * 0.38f, colorHex = 0xFFFBFE)
        drawMesh(mSphere, tx = x, ty = h * 0.70f - 2f, tz = z, sx = w * 0.34f, sy = h * 0.12f, sz = w * 0.34f, colorHex = 0xFFFBFE)
        // Night level: sprinkles on the cream, so the cone hills match the picture.
        if (engine.activeThemeIndex >= GameCatalog.MIDNIGHT_THEME_INDEX) {
            val cols = intArrayOf(0xFF4D6D, 0xFFE64D, 0x4DD2FF, 0x8C6BFF, 0x5CE07A)
            for (i in 0 until 6) {
                val a = i * 1.05f
                val rr = w * 0.30f
                drawMesh(
                    mSphere,
                    tx = x + cos(a) * rr, ty = h * 0.70f - 2f + h * 0.05f, tz = z + sin(a) * rr,
                    sx = w * 0.07f, sy = w * 0.07f, sz = w * 0.07f,
                    colorHex = cols[i % cols.size], unlit = true
                )
            }
        }
    }

    /** Slanted bright rain streaks around the camera for the rainy night level. */
    private fun drawRain() {
        val cx = engine.camPos[0]
        val cy = engine.camPos[1]
        val cz = engine.camPos[2]
        for (i in 0 until 60) {
            val x = cx + ((i * 37) % 120 - 60) * 0.9f
            val fall = (engine.t * 62f + i * 9.3f) % 30f
            val y = cy + 20f - fall
            val z = cz - 8f - ((i * 13) % 46)
            drawMesh(
                mBox, tx = x, ty = y, tz = z,
                rz = 14f, sx = 0.06f, sy = 1.9f, sz = 0.06f,
                colorHex = 0xD8E8FF, alpha = 0.55f, unlit = true
            )
        }
    }

    /** Moving details for the six night picture levels: fireflies, leaves, steam and sparks. */
    private fun drawNightLife() {
        val cx = engine.camPos[0]
        val cz = engine.camPos[2]
        val t = engine.t
        GLES30.glDepthMask(false)
        when (engine.activeThemeIndex) {
            GameCatalog.CHICK_THEME_INDEX -> {
                // Golden fireflies drift over the nests and the eggs.
                for (i in 0 until 28) {
                    val ph = t * 0.9f + i * 1.37f
                    val x = cx + sin(ph * 0.6f + i * 0.7f) * 26f
                    val z = cz - 5f - ((i * 11) % 52)
                    val y = 3.2f + sin(ph * 1.3f) * 1.1f
                    val glow = 0.5f + 0.5f * sin(ph * 2.3f)
                    val sz = 0.14f + 0.06f * glow
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = 0xFFF08A, alpha = 0.35f + 0.55f * glow, unlit = true)
                }
            }
            GameCatalog.GUMMY_EGG_THEME_INDEX -> {
                // Pastel sugar sparkles pop over the banks.
                val cols = intArrayOf(0xFF8ACB, 0xFFFFFF, 0xFF9AD2, 0x8CFFB0, 0xFFE45C)
                for (i in 0 until 30) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val ph = t * 1.4f + i * 0.93f
                    val x = side * (18.5f + ((i * 7) % 12))
                    val z = cz - 4f - ((i * 17) % 56)
                    val y = 3.6f + 1.8f * (0.5f + 0.5f * sin(ph))
                    val sz = 0.17f * (0.6f + 0.4f * sin(ph * 2f))
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.85f, unlit = true)
                }
            }
            GameCatalog.RAINY_THEME_INDEX -> {
                // A lightning bolt flashes in the sky and rain rings spread on the road.
                val flash = t % 4.5f
                if (flash < 0.28f) {
                    val on = if (flash < 0.10f || flash > 0.18f) 1f else 0.35f
                    val bx = cx + 46f + sin(t * 0.7f) * 22f
                    val by = 96f
                    val bz = cz - 176f
                    for (j in 0 until 6) {
                        drawMesh(
                            mBox, tx = bx + ((j * 3) % 5 - 2) * 1.3f, ty = by - j * 3.6f, tz = bz,
                            rz = if (j % 2 == 0) 24f else -24f,
                            sx = 0.55f, sy = 4.6f, sz = 0.55f,
                            colorHex = 0xEAF4FF, alpha = 0.9f * on, unlit = true
                        )
                    }
                    drawMesh(mSphere, tx = bx, ty = by + 4f, tz = bz, sx = 9f, sy = 7f, sz = 2f, colorHex = 0xBFD8FF, alpha = 0.22f * on, unlit = true)
                }
                val rippleCols = intArrayOf(0xBFE2FF, 0xFFFFFF, 0xB388FF)
                for (i in 0 until 18) {
                    val life = (t * 1.1f + i * 0.61f) % 1f
                    val x = cx + (((i * 53) % 17) - 8) * 0.95f
                    val z = cz - 4f - ((i * 19) % 48)
                    val ring = 0.25f + life * 1.15f
                    drawMesh(mRing, tx = x, ty = 0.12f, tz = z, rx = -90f, sx = ring, sy = ring, sz = 1f, colorHex = rippleCols[i % rippleCols.size], alpha = (1f - life) * 0.65f, unlit = true)
                }
            }
            GameCatalog.GARDEN_THEME_INDEX -> {
                // Green and orange leaves fall and spin over the gummy garden.
                val cols = intArrayOf(0x8CFF8A, 0xFF8A3D, 0xFFD166, 0xC9A6FF)
                for (i in 0 until 34) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val fall = (t * 2.4f + i * 1.37f) % 12f
                    val x = side * (17.6f + ((i * 9) % 14)) + sin(t * 0.9f + i) * 0.8f
                    val z = cz - 3f - ((i * 13) % 54)
                    val y = 10.2f - fall
                    drawMesh(
                        mBox, tx = x, ty = y, tz = z,
                        ry = (t * 85f + i * 41f) % 360f, rz = 22f + sin(t * 2f + i) * 22f,
                        sx = 0.36f, sy = 0.14f, sz = 0.24f,
                        colorHex = cols[i % cols.size], alpha = 0.92f
                    )
                }
            }
            GameCatalog.CUPCAKE_HOUSE_THEME_INDEX -> {
                // Pink and sky-blue sugar lights float up beside the cupcake cottage.
                val cols = intArrayOf(0xFF9ACB, 0x9BE8FF, 0xFFFFFF, 0xC9A6FF)
                for (i in 0 until 26) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 0.85f + i * 0.77f) % 4.2f
                    val x = side * (18.4f + ((i * 11) % 10)) + sin(t * 1.1f + i) * 0.5f
                    val z = cz - 5f - ((i * 19) % 54)
                    val y = 3.0f + rise
                    val k = rise / 4.2f
                    val sz = 0.20f * (1f - 0.4f * k)
                    drawMesh(mSphere, tx = x, ty = y, tz = z, ry = (t * 40f + i * 30f) % 360f, sx = sz * 1.2f, sy = sz, sz = sz * 0.6f, colorHex = cols[i % cols.size], alpha = (1f - k) * 0.9f, unlit = true)
                }
            }
            GameCatalog.SNACK_THEME_INDEX -> {
                // Steam rises from the fast food stands and the neon signs twinkle.
                for (i in 0 until 18) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 1.5f + i * 1.13f) % 4.5f
                    val x = side * (17.8f + ((i * 9) % 12)) + sin(t + i) * 0.45f
                    val z = cz - 4f - ((i * 15) % 50)
                    val y = 3.6f + rise
                    val k = rise / 4.5f
                    val sz = 0.42f + k * 0.55f
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = 0xFFFFFF, alpha = 0.30f * (1f - k), unlit = true)
                }
                val cols = intArrayOf(0xFFD24D, 0xFF8A3D, 0xE23D4D, 0x8CFF8A)
                for (i in 0 until 20) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val blink = 0.5f + 0.5f * sin(t * 3.2f + i * 1.9f)
                    val x = side * (17.2f + ((i * 7) % 11))
                    val z = cz - 5f - ((i * 17) % 52)
                    val y = 4.6f + ((i * 5) % 5) * 0.55f
                    val sz = 0.10f + 0.11f * blink
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.35f + 0.6f * blink, unlit = true)
                }
            }
            else -> {}
        }
        GLES30.glDepthMask(true)
    }

    private fun drawOcean() {
        drawMesh(
            mPlane, tex = texWater,
            tx = 0f, ty = -1.4f, tz = engine.ballZ,
            rx = -90f,
            sx = 900f, sy = 900f, sz = 1f,
            colorRgb = engine.waterRgb,
            uvRepX = 30f, uvRepY = 30f, uvOffY = (engine.t * 0.025f) % 1f
        )
    }

    /** Full-saturation rainbow colour for a hue in [0, 1), wrapping around. */
    private fun hueToRgb(hue: Float): Int {
        val h = (hue - floor(hue)) * 6f
        val i = h.toInt()
        val f = h - i
        val q = 1f - f
        val r: Float
        val g: Float
        val b: Float
        when (i % 6) {
            0 -> { r = 1f; g = f; b = 0f }
            1 -> { r = q; g = 1f; b = 0f }
            2 -> { r = 0f; g = 1f; b = f }
            3 -> { r = 0f; g = q; b = 1f }
            4 -> { r = f; g = 0f; b = 1f }
            else -> { r = 1f; g = 0f; b = q }
        }
        return ((r * 255f).toInt() shl 16) or ((g * 255f).toInt() shl 8) or (b * 255f).toInt()
    }

    private fun drawSegment(seg: TrackSegment) {
        val sz = seg.z
        val ti = engine.activeThemeIndex
        val halfW = PhysicsConfig.HALF_W

        // Track foundation sponge + chocolate-rimmed base
        drawMesh(mBox, tex = spongeTex[ti], tx = 0f, ty = -2.4f, tz = sz, sx = PhysicsConfig.ROAD_W + 0.4f, sy = 4.6f, sz = PhysicsConfig.SEG_LEN, uvRepX = 3f, uvRepY = 1f)

        // 3-Lane Candy Surface:
        // Left & Right lanes = warm diagonal striped wafer planks
        // Center lane = segmented beveled chocolate slabs
        val laneW = PhysicsConfig.ROAD_W / 3f
        drawMesh(mBox, tex = texWafer, tx = -laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, uvRepX = 1.6f, uvRepY = 2.6f)
        drawMesh(mBox, tex = texChocoRoad, tx = 0f, ty = -0.01f, tz = sz, sx = laneW, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, uvRepX = 1f, uvRepY = 2.0f)
        drawMesh(mBox, tex = texWafer, tx = laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, uvRepX = 1.6f, uvRepY = 2.6f)

        // Luminous Cyan (left) & Magenta (right) neon divider strips between the 3 lanes
        // (Rainbow Candy levels: both strips cycle through the rainbow as the track rolls)
        val divLeft = -laneW * 0.5f
        val divRight = laneW * 0.5f
        val rainbowRun = engine.rainbowRun
        val divColL = if (rainbowRun) hueToRgb(engine.t * 0.45f - sz * 0.004f) else 0x3BF4FF
        val divColR = if (rainbowRun) hueToRgb(engine.t * 0.45f - sz * 0.004f + 0.5f) else 0xFF5CD1
        drawMesh(mBox, tx = divLeft, ty = 0.10f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, unlit = true)
        drawMesh(mBox, tx = divLeft, ty = 0.09f, tz = sz, sx = 0.56f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, alpha = 0.35f, unlit = true)
        drawMesh(mBox, tx = divRight, ty = 0.10f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, unlit = true)
        drawMesh(mBox, tx = divRight, ty = 0.09f, tz = sz, sx = 0.56f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, alpha = 0.35f, unlit = true)

        // Outer Candy-Cane Striped Border Rails (cylindrical along track edges)
        if (ti >= GameCatalog.MIDNIGHT_THEME_INDEX) {
            // Midnight level: a real candy cane, made of red and white pieces in a row.
            val pins = 6
            val step = PhysicsConfig.SEG_LEN / pins
            for (s in intArrayOf(-1, 1)) {
                for (p in 0 until pins) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + step * (p + 0.5f)
                    drawMesh(
                        mCylinder,
                        tx = s * (halfW + 0.34f), ty = 0.26f, tz = zz,
                        rx = 90f, sx = 0.50f, sy = step * 1.02f, sz = 0.50f,
                        colorHex = if (p % 2 == 0) 0xFFE62B47.toInt() else 0xFFFFF8F5.toInt()
                    )
                }
            }
        } else {
            for (s in intArrayOf(-1, 1)) {
                drawMesh(
                    mCylinder, tex = texCane,
                    tx = s * (halfW + 0.32f), ty = 0.18f, tz = sz,
                    rx = 90f, sx = 0.42f, sy = PhysicsConfig.SEG_LEN, sz = 0.42f,
                    uvRepX = 1f, uvRepY = 6f
                )
            }
        }

        // Scenery
        for (sc in seg.scenery) {
            drawScenery(sc, sz)
        }

        // Boosters (Chevron Speed Pads, Ramps, Bouncy Cupcakes)
        for (b in seg.boosters) {
            val wx = b.x; val wz = sz + b.z
            when (b.kind) {
                BoosterKind.PAD -> {
                    drawMesh(mBox, tex = texChevronPad, tx = wx, ty = 0.13f, tz = wz, sx = 2.4f, sy = 0.12f, sz = 3.0f, unlit = true)
                    drawMesh(mBox, tx = wx, ty = 0.10f, tz = wz, sx = 2.75f, sy = 0.06f, sz = 3.35f, colorHex = 0xFFFFB830.toInt(), alpha = 0.45f, unlit = true)
                }
                BoosterKind.RAMP -> {
                    drawMesh(mRamp, tex = texWafer, tx = wx, ty = 0f, tz = wz)
                }
                BoosterKind.BOUNCY -> {
                    val s = b.scale
                    // Rainbow Candy levels: the cupcake frosting becomes a rainbow swirl
                    val frostCol = if (engine.rainbowRun) hueToRgb(engine.t * 0.5f + wz * 0.02f) else 0xFFCF6E
                    drawMesh(mCylinder, tex = texChoco, tx = wx, ty = 0.17f * s, tz = wz, sx = 1.4f * s, sy = 0.34f * s, sz = 1.4f * s)
                    drawMesh(mCylinder, tx = wx, ty = 0.55f * s, tz = wz, sx = 1.05f * s, sy = 1.1f * s, sz = 1.05f * s, colorHex = frostCol)
                    drawMesh(mSphere, tex = texChoco, tx = wx, ty = 1.15f * s, tz = wz, sx = 1.1f * s, sy = 1.1f * s, sz = 1.1f * s)
                    drawMesh(mSphere, tx = wx, ty = 1.72f * s, tz = wz, sx = 1.0f * s, sy = 0.9f * s, sz = 1.0f * s, colorHex = 0xC8875C)
                }
            }
        }

        // Obstacles
        for (o in seg.obstacles) {
            drawObstacle(o, sz)
        }

        // Pickups (Coins, Sparkles, Rainbow Jellybeans, and 7 Candy Power-Ups)
        val jellyCols = intArrayOf(0xFF4F88, 0xFFB830, 0xFFE14D, 0x5CE07A, 0x5EE8FF, 0xB07CFF)
        for (p in seg.pickups) {
            if (!p.visible) continue
            val wx = p.x; val wy = p.y; val wz = sz + p.z
            val magPulse = if (p.magnetized) 1.18f else 1f
            when (p.kind) {
                PickupKind.JELLYBEAN -> {
                    val jc = if (engine.rainbowRun) {
                        hueToRgb(engine.t * 0.6f - wz * 0.03f + p.variant * 0.17f)
                    } else {
                        jellyCols[p.variant % jellyCols.size]
                    }
                    val bob = sin(engine.t * 3.4f + p.variant) * 0.18f
                    drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, rz = (p.variant - 2) * 14f, sx = 0.55f * magPulse, sy = 0.85f * magPulse, sz = 0.55f * magPulse, colorHex = jc)
                    drawMesh(mSphere, tx = wx - 0.12f, ty = wy + bob + 0.16f, tz = wz + 0.18f, sx = 0.18f, sy = 0.25f, sz = 0.15f, colorHex = 0xFFFFFF, alpha = 0.7f, unlit = true)
                }
                PickupKind.SPARK -> {
                    val tex = texSparks[curGemId] ?: 0
                    drawMesh(mPlane, tex = tex, tx = wx, ty = wy, tz = wz, rz = p.rotZ * 57.2958f, sx = 2.1f * magPulse, sy = 2.1f * magPulse, sz = 1f, unlit = true)
                }
                PickupKind.COIN -> {
                    val tex = texCoins[curCoinId] ?: 0
                    drawMesh(mPlane, tex = tex, tx = wx, ty = wy, tz = wz, ry = sin(engine.t * 2.5f + wz * 0.2f) * 22f, sx = 1.65f * magPulse, sy = 1.65f * magPulse, sz = 1f, unlit = true)
                }
                PickupKind.BOOSTER -> {
                    val bob = sin(engine.t * 4.2f + wz * 0.2f) * 0.2f
                    drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.62f * magPulse, sy = 0.62f * magPulse, sz = 0.62f * magPulse, colorHex = 0x7CFFEA, unlit = true)
                    drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.95f * magPulse, sy = 0.95f * magPulse, sz = 0.95f * magPulse, colorHex = 0x7CFFEA, alpha = 0.3f, unlit = true)
                }
                PickupKind.POWERUP -> {
                    val pk = p.powerUpKind ?: PowerUpKind.MAGNET
                    val bob = sin(engine.t * 3.8f + wz * 0.15f) * 0.22f
                    val spin = engine.t * 115f
                    val glowScale = 1.18f + sin(engine.t * 6.5f) * 0.10f
                    val primaryRgb = (pk.accentHex and 0xFFFFFFL).toInt()
                    val secondaryRgb = (pk.secondaryHex and 0xFFFFFFL).toInt()
                    // Outer candy aura ring so power-ups pop on the track
                    drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 25f, ry = spin, sx = glowScale, sy = glowScale, sz = glowScale, colorHex = secondaryRgb, alpha = 0.65f, unlit = true)
                    when (pk) {
                        PowerUpKind.MAGNET -> {
                            // Red/Pink Candy Horseshoe U-Magnet with glowing cyan tips
                            drawMesh(mBox, tx = wx, ty = wy + bob - 0.34f, tz = wz, ry = spin, sx = 0.96f, sy = 0.28f, sz = 0.32f, colorHex = 0xFF3E8E)
                            drawMesh(mBox, tx = wx - 0.34f, ty = wy + bob + 0.08f, tz = wz, ry = spin, sx = 0.28f, sy = 0.64f, sz = 0.32f, colorHex = 0xFF4D9E)
                            drawMesh(mBox, tx = wx + 0.34f, ty = wy + bob + 0.08f, tz = wz, ry = spin, sx = 0.28f, sy = 0.64f, sz = 0.32f, colorHex = 0xFF4D9E)
                            drawMesh(mBox, tx = wx - 0.34f, ty = wy + bob + 0.44f, tz = wz, ry = spin, sx = 0.30f, sy = 0.22f, sz = 0.34f, colorHex = 0x8FF6FF, unlit = true)
                            drawMesh(mBox, tx = wx + 0.34f, ty = wy + bob + 0.44f, tz = wz, ry = spin, sx = 0.30f, sy = 0.22f, sz = 0.34f, colorHex = 0x8FF6FF, unlit = true)
                        }
                        PowerUpKind.SHIELD -> {
                            // Glossy pink gumball inside translucent bubblegum bubble
                            drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.48f, sy = 0.48f, sz = 0.48f, colorHex = 0xFF4F9E)
                            drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.86f, sy = 0.86f, sz = 0.86f, colorHex = 0x9DFBFF, alpha = 0.46f, unlit = true)
                        }
                        PowerUpKind.DOUBLE_SCORE -> {
                            // Golden Starburst Caramel 2X Disc
                            drawMesh(mCylinder, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.78f, sy = 0.26f, sz = 0.78f, colorHex = 0xFFD84D)
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin, rz = 45f, sx = 0.72f, sy = 0.22f, sz = 0.34f, colorHex = 0xFFFFFF, unlit = true)
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin, rz = -45f, sx = 0.72f, sy = 0.22f, sz = 0.34f, colorHex = 0xFF942B, unlit = true)
                        }
                        PowerUpKind.SUPER_JUMP -> {
                            // Coiled lime-and-lemon sour gummy bounce spring
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob - 0.28f, tz = wz, rx = 90f, sx = 0.62f, sy = 0.62f, sz = 0.62f, colorHex = 0x5CE07A)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 90f, sx = 0.72f, sy = 0.72f, sz = 0.72f, colorHex = 0xFFF066)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob + 0.28f, tz = wz, rx = 90f, sx = 0.56f, sy = 0.56f, sz = 0.56f, colorHex = 0x5CE07A)
                        }
                        PowerUpKind.SUGAR_RUSH -> {
                            // Rainbow swirl candy rocket
                            drawMesh(mCylinder, tx = wx, ty = wy + bob, tz = wz, rz = 25f, ry = spin, sx = 0.46f, sy = 0.92f, sz = 0.46f, colorHex = 0xFF4D9E)
                            drawMesh(mSphere, tx = wx - 0.14f, ty = wy + bob + 0.48f, tz = wz, sx = 0.34f, sy = 0.34f, sz = 0.34f, colorHex = 0x6EFAFF, unlit = true)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 70f, ry = spin, sx = 0.78f, sy = 0.78f, sz = 0.78f, colorHex = 0xFFD84D, unlit = true)
                        }
                        PowerUpKind.CANDY_RAIN -> {
                            // Striped Purple & Gold Candy Pinata Cube
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin, rx = 18f, sx = 0.78f, sy = 0.78f, sz = 0.78f, colorHex = 0xB366FF)
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin, rx = 18f, sx = 0.84f, sy = 0.24f, sz = 0.84f, colorHex = 0xFFD84D, unlit = true)
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin, rx = 18f, sx = 0.24f, sy = 0.84f, sz = 0.84f, colorHex = 0xFF7AE0, unlit = true)
                        }
                        PowerUpKind.PEPPERMINT_FREEZE -> {
                            // Icy-mint crystalline peppermint wheel
                            drawMesh(mCylinder, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.78f, sy = 0.22f, sz = 0.78f, colorHex = 0x6BE8FF)
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin, sx = 0.96f, sy = 0.16f, sz = 0.24f, colorHex = 0xFFFFFF, unlit = true)
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin, sx = 0.16f, sy = 0.96f, sz = 0.24f, colorHex = 0xFFFFFF, unlit = true)
                        }
                        PowerUpKind.JAWBREAKER -> {
                            // Blue-and-white jawbreaker: a glossy ball with candy rings
                            drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.62f, colorHex = 0x3D7BFF)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.74f, sy = 0.74f, sz = 0.74f, colorHex = 0xE8F4FF, unlit = true)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 0f, rz = 90f + spin * 0.5f, sx = 0.56f, sy = 0.56f, sz = 0.56f, colorHex = 0xFFFFFF, unlit = true)
                        }
                        PowerUpKind.CARAMEL_GLIDE -> {
                            // Golden caramel parachute disc with a light swirl
                            drawMesh(mCylinder, tx = wx, ty = wy + bob + 0.22f, tz = wz, rx = 90f, ry = spin * 0.5f, sx = 0.94f, sy = 0.16f, sz = 0.94f, colorHex = 0xFFB347)
                            drawMesh(mBox, tx = wx, ty = wy + bob + 0.22f, tz = wz, ry = spin * 0.5f, sx = 0.94f, sy = 0.10f, sz = 0.20f, colorHex = 0xFFF3C4, unlit = true)
                            drawMesh(mBox, tx = wx, ty = wy + bob + 0.22f, tz = wz, ry = spin * 0.5f, sx = 0.20f, sy = 0.10f, sz = 0.94f, colorHex = 0xFFF3C4, unlit = true)
                        }
                        PowerUpKind.TRIPLE_SPRINKLE -> {
                            // Pink donut ring with three orbiting sprinkle drops (3x)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.66f, sy = 0.66f, sz = 0.66f, colorHex = 0xFF6FD8)
                            for (k in 0 until 3) {
                                val a = engine.t * 2.2f + k * 2.0944f
                                drawMesh(mSphere, tx = wx + cos(a) * 0.62f, ty = wy + bob + sin(a * 2f) * 0.12f, tz = wz + sin(a) * 0.62f, sx = 0.17f, sy = 0.17f, sz = 0.17f, colorHex = 0xFFE066, unlit = true)
                            }
                        }
                        PowerUpKind.TURBO_TAFFY -> {
                            // Twisted orange taffy ring with a yellow core: a speed pickup
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.72f, sy = 0.72f, sz = 0.72f, colorHex = 0xFF9A3C)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 0f, ry = spin * 1.4f, rz = 90f, sx = 0.5f, sy = 0.5f, sz = 0.5f, colorHex = 0xFFF0A0, unlit = true)
                        }
                        PowerUpKind.CANDY_COMET -> {
                            // Glowing aqua comet with a trailing sparkle tail
                            drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.5f, sy = 0.5f, sz = 0.5f, colorHex = 0x7AF0FF, unlit = true)
                            drawMesh(mSphere, tx = wx, ty = wy + bob + 0.05f, tz = wz + 0.5f, sx = 0.32f, sy = 0.32f, sz = 0.32f, colorHex = 0xBFFBFF, alpha = 0.8f, unlit = true)
                            drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz + 0.95f, sx = 0.2f, sy = 0.2f, sz = 0.2f, colorHex = 0xFFFFFF, alpha = 0.6f, unlit = true)
                        }
                        PowerUpKind.SUGAR_WINGS -> {
                            // Pastel sugar wings on a candy body, ready to fly
                            drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.4f, sy = 0.4f, sz = 0.4f, colorHex = 0xFFD6F5)
                            drawMesh(mBox, tx = wx - 0.55f, ty = wy + bob + 0.1f, tz = wz, rz = 25f + sin(engine.t * 9f) * 18f, sx = 0.8f, sy = 0.14f, sz = 0.5f, colorHex = 0xB8F0FF, unlit = true)
                            drawMesh(mBox, tx = wx + 0.55f, ty = wy + bob + 0.1f, tz = wz, rz = -25f - sin(engine.t * 9f) * 18f, sx = 0.8f, sy = 0.14f, sz = 0.5f, colorHex = 0xB8F0FF, unlit = true)
                        }
                        PowerUpKind.CANE_COMBO_LOCK -> {
                            // Red padlock ring holding the combo streak in place
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.78f, sy = 0.78f, sz = 0.78f, colorHex = 0xFF4D6D)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.52f, sy = 0.52f, sz = 0.52f, colorHex = 0xFFFFFF, unlit = true)
                            drawMesh(mBox, tx = wx, ty = wy + bob + 0.05f, tz = wz, ry = spin, sx = 0.22f, sy = 0.22f, sz = 0.22f, colorHex = 0xFF4D6D)
                        }
                    }
                    if (p.magnetized) {
                        drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 1.0f, sy = 1.0f, sz = 1.0f, colorHex = primaryRgb, alpha = 0.25f, unlit = true)
                    }
                }
            }
        }
    }

    private fun drawScenery(sc: SceneryObj, segZ: Float) {
        val wx = sc.x; val wy = sc.y; val wz = segZ + sc.z
        val s = sc.scale
        val ti = engine.activeThemeIndex
        when (sc.kind) {
            SceneryKind.BANK_CLIFF -> {
                // Raised Pink-Frosted Cake Riverbanks framing the Chocolate River
                val bankX = sc.side * 25.5f
                drawMesh(mBox, tex = spongeTex[ti], tx = bankX, ty = 0.35f, tz = segZ, sx = 17f, sy = 3.8f, sz = PhysicsConfig.SEG_LEN, uvRepX = 3f, uvRepY = 2f)
                drawMesh(mBox, tex = frostingTex[ti], tx = bankX - sc.side * 0.25f, ty = 2.32f, tz = segZ, sx = 17.5f, sy = 0.65f, sz = PhysicsConfig.SEG_LEN, uvRepX = 3f, uvRepY = 3f)
                // Glossy scalloped frosting drip ledge overlooking river
                val edgeX = sc.side * 16.95f
                drawMesh(mCylinder, tx = edgeX, ty = 2.25f, tz = segZ, rx = 90f, sx = 0.55f, sy = PhysicsConfig.SEG_LEN, sz = 0.45f, colorHex = 0xFFAFD6)
            }
            SceneryKind.WATERFALL -> {
                // Chocolate waterfall pouring from bank cliff into the river with cream foam
                val fx = sc.side * 16.85f
                drawMesh(
                    mPlane, tex = texWater,
                    tx = fx, ty = 0.55f, tz = wz,
                    ry = -sc.side * 90f,
                    sx = 3.4f, sy = 3.9f, sz = 1f,
                    colorRgb = engine.waterRgb,
                    uvRepX = 1.5f, uvRepY = 2.5f, uvOffY = -(engine.t * 0.75f) % 1f
                )
                drawMesh(mSphere, tx = sc.side * 15.8f, ty = -1.1f, tz = wz, sx = 2.0f, sy = 0.65f, sz = 2.3f, colorHex = 0xFFF5EB, alpha = 0.88f)
            }
            SceneryKind.MARSHMALLOW_CLUSTER -> {
                val bob = sin(engine.t * 1.9f + wz * 0.4f) * 0.08f
                if (sc.variant == 0) {
                    // Cream foam island with marshmallows
                    drawMesh(mCylinder, tx = wx, ty = -1.26f, tz = wz, sx = 2.3f * s, sy = 0.14f, sz = 1.8f * s, colorHex = 0xFFF6F0, alpha = 0.9f)
                }
                drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = 18f, sx = 1.0f * s, sy = 0.82f * s, sz = 1.0f * s, colorHex = 0xFFFBF8)
                drawMesh(mBox, tx = wx + 1.05f * s, ty = wy + bob * 0.7f, tz = wz + 0.5f * s, ry = -22f, sx = 0.85f * s, sy = 0.74f * s, sz = 0.85f * s, colorHex = 0xFFF8F2)
                if (sc.variant >= 1) {
                    drawMesh(mBox, tx = wx - 0.5f * s, ty = wy + 0.55f * s + bob, tz = wz - 0.3f * s, ry = 35f, sx = 0.75f * s, sy = 0.68f * s, sz = 0.75f * s, colorHex = 0xFFFFFF)
                }
            }
            SceneryKind.ARCHWAY -> {
                // Iconic Rounded Red-and-White Candy Cane Archway spanning across the 3 lanes
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCylinder, tex = texCane, tx = side * 8.3f, ty = 2.6f, tz = wz, sx = 0.58f, sy = 5.2f, sz = 0.58f, uvRepX = 1f, uvRepY = 4f)
                }
                drawMesh(mTorusHalf, tex = texCane, tx = 0f, ty = 5.2f, tz = wz, sx = 8.3f, sy = 3.1f, sz = 1.35f, uvRepX = 6f, uvRepY = 1f)
                // Night level: a neon rainbow arc over the road, as in the picture.
                if (engine.activeThemeIndex >= GameCatalog.MIDNIGHT_THEME_INDEX) {
                    val neon = intArrayOf(0xFF4D6D, 0xFFB347, 0xFFE64D, 0x5CE07A, 0x4DD2FF, 0x8C6BFF)
                    neon.forEachIndexed { i, c ->
                        val r = 13.5f - i * 0.55f
                        drawMesh(
                            mTorusHalf, tx = 0f, ty = 5.2f, tz = wz - 1.2f,
                            sx = r, sy = r * 0.62f, sz = 0.5f,
                            colorHex = c, alpha = 0.85f, unlit = true
                        )
                    }
                }
            }
            SceneryKind.WAFFLE_MOUNTAIN -> {
                drawWafflePeak(wx, wz, 8.5f * s, 14.5f * s, isWaffle = sc.variant != 2)
            }
            SceneryKind.WINDMILL -> {
                // Wafer Windmill Tower + Spinning Candy Blades
                drawMesh(mCylinder, tx = wx, ty = wy + 2.8f * s, tz = wz, sx = 1.5f * s, sy = 5.6f * s, sz = 1.5f * s, colorHex = 0xFFB87648.toInt())
                drawMesh(mCone, tx = wx, ty = wy + 6.5f * s, tz = wz, sx = 2.1f * s, sy = 2.1f * s, sz = 2.1f * s, colorHex = 0xFFF5EE)
                val rotDeg = (engine.t * 48f) % 360f
                drawMesh(mBox, tex = texWafer, tx = wx, ty = wy + 4.4f * s, tz = wz + 1.65f * s, rz = rotDeg, sx = 0.55f * s, sy = 5.4f * s, sz = 0.18f)
                drawMesh(mBox, tex = texWafer, tx = wx, ty = wy + 4.4f * s, tz = wz + 1.65f * s, rz = rotDeg + 90f, sx = 0.55f * s, sy = 5.4f * s, sz = 0.18f)
                drawMesh(mSphere, tx = wx, ty = wy + 4.4f * s, tz = wz + 1.75f * s, sx = 0.42f * s, sy = 0.42f * s, sz = 0.42f * s, colorHex = 0xFF66A6)
            }
            SceneryKind.CANDY_HILL -> {
                if (texGrass != 0 && sc.variant == 0) {
                    drawMesh(mSphere, tex = texGrass, tx = wx, ty = -s * 0.12f, tz = wz, sx = s, sy = s * 0.55f, sz = s, uvRepX = 3f, uvRepY = 3f)
                } else {
                    val hc = intArrayOf(0xFFB3D9, 0xFFD6A5, 0xC9B6FF)[sc.variant % 3]
                    drawMesh(mSphere, tx = wx, ty = -s * 0.12f, tz = wz, sx = s, sy = s * 0.55f, sz = s, colorHex = hc)
                }
            }
            SceneryKind.GINGER_HOUSE -> {
                drawMesh(mBox, tx = wx, ty = wy + 1.2f * s, tz = wz, ry = sc.rotY * 57.3f, sx = 3.1f * s, sy = 2.4f * s, sz = 2.6f * s, colorHex = 0x9E5E32)
                drawMesh(mCone, tx = wx, ty = wy + 3.2f * s, tz = wz, ry = 45f + sc.rotY * 57.3f, sx = 2.7f * s, sy = 1.8f * s, sz = 2.7f * s, colorHex = 0xFFFBF7)
                drawMesh(mBox, tx = wx, ty = wy + 0.75f * s, tz = wz + 1.34f * s, sx = 0.7f * s, sy = 1.3f * s, sz = 0.15f, colorHex = 0x5C2D16)
            }
            SceneryKind.CANDY_TREE -> {
                // Lush Pink Cotton Candy Tree on wafer trunk
                val nightTree = engine.activeThemeIndex >= GameCatalog.MIDNIGHT_THEME_INDEX
                drawMesh(mCylinder, tx = wx, ty = wy + 1.5f * s, tz = wz, sx = 0.34f * s, sy = 3.0f * s, sz = 0.34f * s, colorHex = 0xFFD3AE)
                // Night level: the tree is fluffy and white, like the picture.
                val crownCol = if (nightTree) 0xFFFFFF else intArrayOf(0xFFB2D8, 0xFF9ECE, 0xFFC8E6)[(sc.treeKind.ordinal) % 3]
                if (nightTree) {
                    drawMesh(mSphere, tx = wx, ty = wy + 3.3f * s, tz = wz, sx = 1.75f * s, sy = 1.5f * s, sz = 1.75f * s, colorHex = crownCol, alpha = 0.22f, unlit = true)
                }
                drawMesh(mSphere, tx = wx, ty = wy + 3.3f * s, tz = wz, sx = 1.5f * s, sy = 1.3f * s, sz = 1.5f * s, colorHex = crownCol)
                drawMesh(mSphere, tx = wx - 0.85f * s, ty = wy + 2.85f * s, tz = wz + 0.2f * s, sx = 1.0f * s, sy = 0.95f * s, sz = 1.0f * s, colorHex = crownCol)
                drawMesh(mSphere, tx = wx + 0.85f * s, ty = wy + 2.9f * s, tz = wz - 0.2f * s, sx = 1.05f * s, sy = 0.95f * s, sz = 1.05f * s, colorHex = crownCol)
                drawMesh(mSphere, tx = wx, ty = wy + 4.15f * s, tz = wz, sx = 0.95f * s, sy = 0.9f * s, sz = 0.95f * s, colorHex = if (nightTree) 0xFFF6FF else 0xFFD8EE)
            }
            SceneryKind.ICE_CREAM -> {
                val scoopCol = intArrayOf(0xFFB3D9, 0xB8F0D8, 0xFFF3D6, 0x9C6446)[sc.variant % 4]
                drawMesh(mCone, tex = texWaffleCone, tx = wx, ty = 1.8f * s, tz = wz, rx = 180f, sx = 1.7f * s, sy = 3.6f * s, sz = 1.7f * s)
                drawMesh(mSphere, tx = wx, ty = 4.0f * s, tz = wz, sx = 1.55f * s, sy = 1.55f * s, sz = 1.55f * s, colorHex = scoopCol)
            }
            SceneryKind.CRYSTAL_CLUSTER -> {
                // Luminous Faceted Candy Crystals (Amber Gold on left, Ice Cyan on right)
                val c = if (sc.variant == 0) 0xFFBD42 else 0x5EE8FF
                // Night level: the crystals glow from inside, like the picture.
                if (engine.activeThemeIndex >= GameCatalog.MIDNIGHT_THEME_INDEX) {
                    drawMesh(mSphere, tx = wx, ty = wy + 0.5f * s, tz = wz, sx = 2.4f * s, sy = 2.6f * s, sz = 2.4f * s, colorHex = c, alpha = 0.20f, unlit = true)
                    drawMesh(mCrystal, tx = wx + 0.2f * s, ty = wy + 0.4f * s, tz = wz, rz = -6f, sx = 1.5f * s, sy = 2.1f * s, sz = 1.5f * s, colorHex = 0xFFFFFF, alpha = 0.30f, unlit = true)
                }
                drawMesh(mCrystal, tx = wx, ty = wy, tz = wz, rz = 8f, sx = 1.4f * s, sy = 1.85f * s, sz = 1.4f * s, colorHex = c, alpha = 0.90f)
                drawMesh(mCrystal, tx = wx + 0.85f * s, ty = wy, tz = wz + 0.35f * s, rz = -22f, sx = 1.05f * s, sy = 1.3f * s, sz = 1.05f * s, colorHex = c, alpha = 0.86f)
                drawMesh(mCrystal, tx = wx - 0.75f * s, ty = wy, tz = wz + 0.45f * s, rz = 26f, sx = 0.9f * s, sy = 1.05f * s, sz = 0.9f * s, colorHex = c, alpha = 0.86f)
            }
            SceneryKind.CUPCAKE -> {
                // Cupcake Cottage with striped wrapper, swirled white frosting peak & arched door
                drawMesh(mCylinder, tex = texCane, tx = wx, ty = wy + 1.15f * s, tz = wz, sx = 1.5f * s, sy = 2.3f * s, sz = 1.5f * s, colorHex = 0x9E5A7A)
                drawMesh(mSphere, tx = wx, ty = wy + 2.55f * s, tz = wz, sx = 1.75f * s, sy = 1.15f * s, sz = 1.75f * s, colorHex = 0xFFFBF8)
                drawMesh(mCone, tx = wx, ty = wy + 3.6f * s, tz = wz, sx = 1.1f * s, sy = 1.25f * s, sz = 1.1f * s, colorHex = 0xFFFBF8)
                drawMesh(mBox, tx = wx, ty = wy + 0.65f * s, tz = wz + 1.45f * s, sx = 0.65f * s, sy = 1.1f * s, sz = 0.2f, colorHex = 0x6B3B22)
            }
            SceneryKind.GUMMY_BEAR -> {
                drawGummyBear(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            }
            SceneryKind.GATE -> {
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCylinder, tex = texCane, tx = side * 8.5f, ty = 3.8f, tz = wz, sx = 0.62f, sy = 7.6f, sz = 0.62f)
                    drawMesh(mSphere, tx = side * 8.5f, ty = 7.9f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.62f, colorHex = 0xFFCF6E)
                }
                drawMesh(mTorusHalf, tex = texCane, tx = 0f, ty = 7.6f, tz = wz, sx = 8.6f, sy = 3.87f, sz = 1.5f)
                drawMesh(mPlane, tex = signTex[sc.variant % signTex.size], tx = 0f, ty = 6.2f, tz = wz + 0.25f, sx = 4.8f, sy = 1.5f, sz = 1f, unlit = true)
            }
            SceneryKind.LOLLIPOP_DECOR -> {
                drawMesh(mCylinder, tx = wx, ty = wy + 1.6f * s, tz = wz, sx = 0.12f * s, sy = 3.2f * s, sz = 0.12f * s, colorHex = 0xFFF8EE)
                val headTex = when (sc.variant % 3) {
                    0 -> texLolliRed
                    1 -> texRainbowLolli
                    else -> texLolliBlue
                }
                drawMesh(mCylinder, tex = headTex, tx = wx, ty = wy + 3.4f * s, tz = wz, rx = 90f, sx = 1.05f * s, sy = 0.28f * s, sz = 1.05f * s)
            }
            SceneryKind.GUMDROP_DECOR -> {
                val c = intArrayOf(0xFF6FAE, 0x8BE06A, 0xFFD34D, 0xB07CFF, 0x6FD8FF)[sc.variant % 5]
                drawMesh(mSphere, tx = wx, ty = wy + 0.42f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.62f * s, colorHex = c)
            }
            SceneryKind.MARSHMALLOW_DECOR -> {
                drawMesh(mBox, tx = wx, ty = wy + 0.36f * s, tz = wz, sx = 0.95f * s, sy = 0.72f * s, sz = 0.95f * s, colorHex = 0xFFFAF2)
            }
            SceneryKind.CHICK -> drawChick(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant == 1, sc.variant)
            SceneryKind.HEN_NEST -> drawHenNest(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.GOLDEN_EGG -> drawGoldenEgg(wx, wy, wz, s)
            SceneryKind.CANDY_EGG -> drawCandyEgg(wx, wy, wz, s, sc.variant)
            SceneryKind.FAST_FOOD -> drawFastFood(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.VEGGIE -> drawVeggie(wx, wy, wz, s, sc.variant)
            SceneryKind.CUPCAKE_HOUSE -> drawCupcakeHouse(wx, wy, wz, s, sc.rotY * 57.3f)
            else -> {}
        }
    }

    private fun drawGummyBear(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int = 0) {
        // Rainbow Candy levels: every gummy bear cycles through the rainbow down the track
        val night = engine.activeThemeIndex >= GameCatalog.MIDNIGHT_THEME_INDEX
        val nightCols = intArrayOf(0xFF3B4D, 0xFFD24D, 0x5BE05B, 0x3B8CFF, 0xB05BFF)
        val pink = when {
            engine.rainbowRun -> hueToRgb(engine.t * 0.35f + wz * 0.03f)
            // Night level: each bear is a bright gummy color, like the picture.
            night -> nightCols[Math.floorMod(variant, nightCols.size)]
            else -> 0xFFFF4D96.toInt()
        }
        val alpha = 0.90f
        // Night level: a soft glow around the gummy bear, so it shines in the dark.
        if (night) {
            drawMesh(mSphere, tx = wx, ty = wy + 1.3f * s, tz = wz, sx = 1.5f * s, sy = 1.75f * s, sz = 1.35f * s, colorHex = pink, alpha = 0.22f, unlit = true)
        }
        // Seated plump gummy legs
        drawMesh(mSphere, tx = wx - 0.58f * s, ty = wy + 0.42f * s, tz = wz + 0.55f * s, sx = 0.45f * s, sy = 0.4f * s, sz = 0.65f * s, colorHex = pink, alpha = alpha)
        drawMesh(mSphere, tx = wx + 0.58f * s, ty = wy + 0.42f * s, tz = wz + 0.55f * s, sx = 0.45f * s, sy = 0.4f * s, sz = 0.65f * s, colorHex = pink, alpha = alpha)
        // Body
        drawMesh(mSphere, tx = wx, ty = wy + 1.15f * s, tz = wz, ry = rotYDeg, sx = 1.12f * s, sy = 1.25f * s, sz = 0.98f * s, colorHex = pink, alpha = alpha)
        // Cute arms
        drawMesh(mSphere, tx = wx - 0.95f * s, ty = wy + 1.35f * s, tz = wz + 0.25f * s, sx = 0.38f * s, sy = 0.45f * s, sz = 0.38f * s, colorHex = pink, alpha = alpha)
        drawMesh(mSphere, tx = wx + 0.95f * s, ty = wy + 1.35f * s, tz = wz + 0.25f * s, sx = 0.38f * s, sy = 0.45f * s, sz = 0.38f * s, colorHex = pink, alpha = alpha)
        // Head + snout + ears
        drawMesh(mSphere, tx = wx, ty = wy + 2.48f * s, tz = wz, ry = rotYDeg, sx = 0.92f * s, sy = 0.85f * s, sz = 0.88f * s, colorHex = pink, alpha = alpha)
        drawMesh(mSphere, tx = wx, ty = wy + 2.36f * s, tz = wz + 0.72f * s, sx = 0.36f * s, sy = 0.28f * s, sz = 0.30f * s, colorHex = 0xFFFF79B0.toInt(), alpha = alpha)
        drawMesh(mSphere, tx = wx - 0.65f * s, ty = wy + 3.15f * s, tz = wz, sx = 0.33f * s, sy = 0.33f * s, sz = 0.26f * s, colorHex = pink, alpha = alpha)
        drawMesh(mSphere, tx = wx + 0.65f * s, ty = wy + 3.15f * s, tz = wz, sx = 0.33f * s, sy = 0.33f * s, sz = 0.26f * s, colorHex = pink, alpha = alpha)
        // Tiny eyes
        drawMesh(mSphere, tx = wx - 0.30f * s, ty = wy + 2.62f * s, tz = wz + 0.76f * s, sx = 0.09f * s, sy = 0.09f * s, sz = 0.09f * s, colorHex = 0xFF5C0A30.toInt())
        drawMesh(mSphere, tx = wx + 0.30f * s, ty = wy + 2.62f * s, tz = wz + 0.76f * s, sx = 0.09f * s, sy = 0.09f * s, sz = 0.09f * s, colorHex = 0xFF5C0A30.toInt())
    }

    /** A fluffy chick, with an umbrella over it for the rainy level. */
    private fun drawChick(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, umbrella: Boolean, variant: Int) {
        val body = 0xFFF8D84D.toInt()
        val wing = 0xFFEFC53A.toInt()
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = wx + k * 0.22f * s, ty = wy + 0.06f * s, tz = wz + 0.12f * s, ry = rotYDeg, sx = 0.22f * s, sy = 0.10f * s, sz = 0.35f * s, colorHex = 0xFFFF9A2B.toInt())
        }
        drawMesh(mSphere, tx = wx, ty = wy + 0.62f * s, tz = wz, ry = rotYDeg, sx = 0.78f * s, sy = 0.72f * s, sz = 0.7f * s, colorHex = body)
        drawMesh(mSphere, tx = wx, ty = wy + 1.2f * s, tz = wz, ry = rotYDeg, sx = 0.56f * s, sy = 0.56f * s, sz = 0.54f * s, colorHex = body)
        drawMesh(mSphere, tx = wx, ty = wy + 1.5f * s, tz = wz, sx = 0.16f * s, sy = 0.2f * s, sz = 0.16f * s, colorHex = 0xFFFFE066.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 1.14f * s, tz = wz + 0.62f * s, rx = 90f, sx = 0.17f * s, sy = 0.34f * s, sz = 0.17f * s, colorHex = 0xFFFF8A1F.toInt())
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.2f * s, ty = wy + 1.28f * s, tz = wz + 0.50f * s, sx = 0.09f * s, sy = 0.1f * s, sz = 0.09f * s, colorHex = 0x2B1B2F.toInt())
            drawMesh(mSphere, tx = wx + k * 0.62f * s, ty = wy + 0.62f * s, tz = wz, rz = k * 18f, sx = 0.26f * s, sy = 0.44f * s, sz = 0.5f * s, colorHex = wing)
        }
        if (umbrella) {
            val cols = intArrayOf(0xFFFF5C7A.toInt(), 0xFF7CD4FF.toInt(), 0xFFFFD84D.toInt(), 0xFF8CFF8A.toInt(), 0xFFC79BFF.toInt())
            val col = cols[Math.floorMod(variant, cols.size)]
            drawMesh(mCylinder, tx = wx + 0.75f * s, ty = wy + 1.3f * s, tz = wz + 0.1f * s, sx = 0.09f * s, sy = 2.4f * s, sz = 0.09f * s, colorHex = 0xFFF4E8.toInt())
            drawMesh(mSphere, tx = wx + 0.55f * s, ty = wy + 2.5f * s, tz = wz + 0.1f * s, sx = 1.45f * s, sy = 0.48f * s, sz = 1.45f * s, colorHex = col)
            drawMesh(mCylinder, tx = wx + 0.55f * s, ty = wy + 2.48f * s, tz = wz + 0.1f * s, sx = 1.45f * s, sy = 0.08f * s, sz = 1.45f * s, colorHex = col)
            drawMesh(mSphere, tx = wx + 0.55f * s, ty = wy + 2.72f * s, tz = wz + 0.1f * s, sx = 0.14f * s, sy = 0.22f * s, sz = 0.14f * s, colorHex = 0xFFFFF4A8.toInt(), unlit = true)
        }
    }

    /** A straw nest with eggs. Variant 0 has a white hen, variant 1 has one chick. */
    private fun drawHenNest(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 0.10f * s, tz = wz, sx = 1.05f * s, sy = 0.3f * s, sz = 0.9f * s, colorHex = 0xFFB26A.toInt())
        drawMesh(mTorusFull, tx = wx, ty = wy + 0.22f * s, tz = wz, rx = 90f, sx = 1.1f * s, sy = 0.95f * s, sz = 0.62f * s, colorHex = 0xC98A4A.toInt())
        val eggCols = intArrayOf(0xFFFFF4DE.toInt(), 0xFFFFD84D.toInt(), 0xFFFFB6DC.toInt())
        for (k in 0 until 3) {
            val a = k * 2.0944f
            drawMesh(mSphere, tx = wx + cos(a) * 0.42f * s, ty = wy + 0.42f * s, tz = wz + sin(a) * 0.32f * s, sx = 0.34f * s, sy = 0.46f * s, sz = 0.34f * s, colorHex = eggCols[k])
        }
        if (variant == 1) {
            drawChick(wx, wy + 0.12f * s, wz, s * 0.85f, rotYDeg, umbrella = false, variant = 0)
            return
        }
        val white = 0xFFFBF6EE.toInt()
        drawMesh(mSphere, tx = wx, ty = wy + 0.95f * s, tz = wz, ry = rotYDeg, sx = 0.88f * s, sy = 0.82f * s, sz = 0.8f * s, colorHex = white)
        drawMesh(mSphere, tx = wx, ty = wy + 1.62f * s, tz = wz + 0.1f * s, ry = rotYDeg, sx = 0.56f * s, sy = 0.54f * s, sz = 0.54f * s, colorHex = white)
        drawMesh(mCone, tx = wx, ty = wy + 1.56f * s, tz = wz + 0.68f * s, rx = 90f, sx = 0.16f * s, sy = 0.32f * s, sz = 0.16f * s, colorHex = 0xFFFF8A1F.toInt())
        for (k in 0 until 3) {
            drawMesh(mSphere, tx = wx + (k - 1) * 0.16f * s, ty = wy + 2.0f * s, tz = wz + 0.12f * s, sx = 0.16f * s, sy = 0.22f * s, sz = 0.16f * s, colorHex = 0xFFE23D4D.toInt())
        }
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.22f * s, ty = wy + 1.72f * s, tz = wz + 0.56f * s, sx = 0.09f * s, sy = 0.1f * s, sz = 0.09f * s, colorHex = 0x2B1B2F.toInt())
            drawMesh(mSphere, tx = wx + k * 0.66f * s, ty = wy + 1.0f * s, tz = wz, rz = k * 15f, sx = 0.28f * s, sy = 0.5f * s, sz = 0.56f * s, colorHex = 0xFFEFE6.toInt())
        }
        drawMesh(mSphere, tx = wx, ty = wy + 1.25f * s, tz = wz - 0.72f * s, sx = 0.42f * s, sy = 0.5f * s, sz = 0.4f * s, colorHex = white)
    }

    /** A big golden egg with a warm glow. */
    private fun drawGoldenEgg(wx: Float, wy: Float, wz: Float, s: Float) {
        drawMesh(mSphere, tx = wx, ty = wy + 0.85f * s, tz = wz, sx = 1.15f * s, sy = 1.45f * s, sz = 1.15f * s, colorHex = 0xFFE066.toInt(), alpha = 0.20f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 0.78f * s, tz = wz, sx = 0.62f * s, sy = 0.86f * s, sz = 0.62f * s, colorHex = 0xFFD24D.toInt())
        drawMesh(mSphere, tx = wx - 0.16f * s, ty = wy + 1.08f * s, tz = wz + 0.42f * s, sx = 0.16f * s, sy = 0.24f * s, sz = 0.12f * s, colorHex = 0xFFFFF8D6.toInt(), alpha = 0.8f, unlit = true)
    }

    /** A pastel egg with a painted stripe. */
    private fun drawCandyEgg(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFB6D6FF.toInt(), 0xFFC6F2D2.toInt(), 0xFFFFE2F0.toInt(), 0xFFFFF2C2.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 0.72f * s, tz = wz, sx = 0.62f * s, sy = 0.84f * s, sz = 0.62f * s, colorHex = cols[Math.floorMod(variant, cols.size)])
        drawMesh(mSphere, tx = wx, ty = wy + 0.78f * s, tz = wz, sx = 0.64f * s, sy = 0.24f * s, sz = 0.64f * s, colorHex = 0xFFFFFF.toInt(), alpha = 0.85f)
        drawMesh(mSphere, tx = wx, ty = wy + 1.26f * s, tz = wz, sx = 0.2f * s, sy = 0.2f * s, sz = 0.2f * s, colorHex = 0xFFFFD84D.toInt(), unlit = true)
    }

    /** Corn (variant 0) or a carrot (variant 1) for the gummy garden level. */
    private fun drawVeggie(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        if (variant == 0) {
            drawMesh(mCone, tx = wx, ty = wy + 0.5f * s, tz = wz, sx = 0.85f * s, sy = 1.1f * s, sz = 0.85f * s, colorHex = 0x7CD65C.toInt())
            drawMesh(mCylinder, tx = wx, ty = wy + 1.05f * s, tz = wz, sx = 0.5f * s, sy = 1.5f * s, sz = 0.5f * s, colorHex = 0xFFE05C.toInt())
            for (k in 0 until 3) {
                drawMesh(mTorusFull, tx = wx, ty = wy + (0.65f + k * 0.38f) * s, tz = wz, rx = 90f, sx = 0.52f * s, sy = 0.52f * s, sz = 0.16f * s, colorHex = 0xFFFFB347.toInt())
            }
            drawMesh(mCone, tx = wx, ty = wy + 2.0f * s, tz = wz, sx = 0.28f * s, sy = 0.4f * s, sz = 0.28f * s, colorHex = 0xFFF6C24D.toInt())
        } else {
            drawMesh(mCone, tx = wx, ty = wy + 0.95f * s, tz = wz, rx = 180f, sx = 0.56f * s, sy = 1.7f * s, sz = 0.56f * s, colorHex = 0xFFFF8A2B.toInt())
            for (k in 0 until 3) {
                val a = k * 2.0944f
                drawMesh(mSphere, tx = wx + cos(a) * 0.22f * s, ty = wy + 1.95f * s, tz = wz + sin(a) * 0.22f * s, sx = 0.24f * s, sy = 0.42f * s, sz = 0.24f * s, colorHex = 0x6ED65C.toInt())
            }
        }
    }

    /** Midnight fast food: 0 burger, 1 fries, 2 hot dog, 3 soda cup, 4 pretzel. */
    private fun drawFastFood(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        when (Math.floorMod(variant, 5)) {
            0 -> {
                drawMesh(mSphere, tx = wx, ty = wy + 0.22f * s, tz = wz, ry = rotYDeg, sx = 0.82f * s, sy = 0.3f * s, sz = 0.78f * s, colorHex = 0xD9964A.toInt())
                drawMesh(mBox, tx = wx, ty = wy + 0.46f * s, tz = wz, ry = rotYDeg, sx = 1.35f * s, sy = 0.22f * s, sz = 1.25f * s, colorHex = 0x6B3A22.toInt())
                drawMesh(mBox, tx = wx, ty = wy + 0.62f * s, tz = wz, ry = rotYDeg, sx = 1.38f * s, sy = 0.10f * s, sz = 1.28f * s, colorHex = 0xFFD24D.toInt())
                drawMesh(mBox, tx = wx, ty = wy + 0.74f * s, tz = wz, ry = rotYDeg, sx = 1.42f * s, sy = 0.12f * s, sz = 1.32f * s, colorHex = 0x6ED65C.toInt())
                drawMesh(mSphere, tx = wx, ty = wy + 0.98f * s, tz = wz, ry = rotYDeg, sx = 0.82f * s, sy = 0.42f * s, sz = 0.78f * s, colorHex = 0xFFD98A.toInt())
                for (k in 0 until 4) {
                    drawMesh(mSphere, tx = wx + cos(k * 1.4f) * 0.36f * s, ty = wy + 1.2f * s, tz = wz + sin(k * 1.4f) * 0.3f * s, sx = 0.10f * s, sy = 0.05f * s, sz = 0.14f * s, colorHex = 0xFFF8E8.toInt())
                }
            }
            1 -> {
                drawMesh(mBox, tx = wx, ty = wy + 0.75f * s, tz = wz, ry = rotYDeg, sx = 0.78f * s, sy = 1.5f * s, sz = 0.6f * s, colorHex = 0xFFE23D4D.toInt())
                drawMesh(mBox, tx = wx, ty = wy + 0.9f * s, tz = wz + 0.31f * s, ry = rotYDeg, sx = 0.5f * s, sy = 0.45f * s, sz = 0.04f * s, colorHex = 0xFFFFE066.toInt())
                for (k in 0 until 7) {
                    val fx = (k - 3) * 0.14f
                    drawMesh(mBox, tx = wx + fx * s, ty = wy + (1.75f + (k % 3) * 0.12f) * s, tz = wz, ry = rotYDeg, rz = (k - 3) * 5f, sx = 0.12f * s, sy = 0.95f * s, sz = 0.12f * s, colorHex = 0xFFF8D24D.toInt())
                }
            }
            2 -> {
                drawMesh(mSphere, tx = wx, ty = wy + 0.42f * s, tz = wz, ry = rotYDeg, sx = 1.7f * s, sy = 0.5f * s, sz = 0.68f * s, colorHex = 0xD9A05C.toInt())
                drawMesh(mSphere, tx = wx, ty = wy + 0.62f * s, tz = wz, ry = rotYDeg, sx = 1.62f * s, sy = 0.32f * s, sz = 0.38f * s, colorHex = 0xB8503A.toInt())
                drawMesh(mBox, tx = wx, ty = wy + 0.76f * s, tz = wz, ry = rotYDeg, rz = 12f, sx = 1.5f * s, sy = 0.09f * s, sz = 0.14f * s, colorHex = 0xFFE266.toInt())
            }
            3 -> {
                drawMesh(mCylinder, tx = wx, ty = wy + 0.85f * s, tz = wz, sx = 0.62f * s, sy = 1.7f * s, sz = 0.62f * s, colorHex = 0xFFF4E8.toInt())
                drawMesh(mCylinder, tx = wx, ty = wy + 0.85f * s, tz = wz, sx = 0.64f * s, sy = 0.45f * s, sz = 0.64f * s, colorHex = 0xE23D4D.toInt())
                drawMesh(mCylinder, tx = wx, ty = wy + 1.74f * s, tz = wz, sx = 0.7f * s, sy = 0.12f * s, sz = 0.7f * s, colorHex = 0xE8E0F4.toInt())
                drawMesh(mCylinder, tx = wx + 0.18f * s, ty = wy + 2.15f * s, tz = wz, rz = 14f, sx = 0.10f * s, sy = 0.9f * s, sz = 0.10f * s, colorHex = 0xE23D4D.toInt())
            }
            else -> {
                drawMesh(mTorusFull, tx = wx, ty = wy + 0.85f * s, tz = wz, ry = rotYDeg, rx = 90f, sx = 0.95f * s, sy = 0.95f * s, sz = 0.48f * s, colorHex = 0xC27A3A.toInt())
                drawMesh(mTorusFull, tx = wx - 0.32f * s, ty = wy + 0.95f * s, tz = wz, ry = rotYDeg, rz = 55f, rx = 90f, sx = 0.56f * s, sy = 0.56f * s, sz = 0.34f * s, colorHex = 0xB26F32.toInt())
                drawMesh(mTorusFull, tx = wx + 0.32f * s, ty = wy + 1.02f * s, tz = wz, ry = rotYDeg, rz = -55f, rx = 90f, sx = 0.56f * s, sy = 0.56f * s, sz = 0.34f * s, colorHex = 0xB26F32.toInt())
                drawMesh(mSphere, tx = wx, ty = wy + 1.4f * s, tz = wz, sx = 0.08f * s, sy = 0.08f * s, sz = 0.08f * s, colorHex = 0xFFF6E2.toInt(), unlit = true)
                drawMesh(mSphere, tx = wx, ty = wy + 0.4f * s, tz = wz, sx = 0.08f * s, sy = 0.08f * s, sz = 0.08f * s, colorHex = 0xFFF6E2.toInt(), unlit = true)
            }
        }
    }

    /** A cupcake cottage with a warm door and window, as in the chick picture. */
    private fun drawCupcakeHouse(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float) {
        drawMesh(mCylinder, tex = texCane, tx = wx, ty = wy + 1.4f * s, tz = wz, ry = rotYDeg, sx = 2.1f * s, sy = 2.8f * s, sz = 2.1f * s, colorHex = 0xF2B6D6.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 3.3f * s, tz = wz, sx = 2.75f * s, sy = 1.7f * s, sz = 2.75f * s, colorHex = 0xFFF6FA.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 4.65f * s, tz = wz, sx = 1.55f * s, sy = 1.7f * s, sz = 1.55f * s, colorHex = 0xFFF6FA.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 5.45f * s, tz = wz, sx = 0.32f * s, sy = 0.32f * s, sz = 0.32f * s, colorHex = 0xFFE23D4D.toInt())
        val sp = intArrayOf(0xFFE23D4D.toInt(), 0xFFFFD84D.toInt(), 0x5CE1E6.toInt(), 0xC79BFF.toInt())
        for (k in 0 until 8) {
            val a = k * 0.785f
            drawMesh(mSphere, tx = wx + cos(a) * 2.1f * s, ty = wy + (3.55f + (k % 3) * 0.28f) * s, tz = wz + sin(a) * 2.1f * s, sx = 0.18f * s, sy = 0.12f * s, sz = 0.18f * s, colorHex = sp[k % sp.size], unlit = true)
        }
        drawMesh(mBox, tx = wx, ty = wy + 0.95f * s, tz = wz + 2.08f * s, ry = rotYDeg, sx = 0.82f * s, sy = 1.55f * s, sz = 0.16f * s, colorHex = 0x5C2D16.toInt())
        drawMesh(mBox, tx = wx - 1.05f * s, ty = wy + 1.65f * s, tz = wz + 1.9f * s, ry = rotYDeg, sx = 0.55f * s, sy = 0.55f * s, sz = 0.12f * s, colorHex = 0xFFF0A8.toInt(), unlit = true)
        drawMesh(mBox, tx = wx + 1.05f * s, ty = wy + 1.65f * s, tz = wz + 1.9f * s, ry = rotYDeg, sx = 0.55f * s, sy = 0.55f * s, sz = 0.12f * s, colorHex = 0xFFF0A8.toInt(), unlit = true)
        drawChick(wx, wy + 0.15f * s, wz + 2.3f * s, 0.55f * s, rotYDeg, umbrella = false, variant = 0)
    }

    private fun drawObstacle(o: ObstacleObj, segZ: Float) {
        val wx = o.x; val wz = segZ + o.z
        when (o.kind) {
            ObstacleKind.DONUT -> {
                // Iconic Frosted Sprinkle Donut Arch on the track
                drawMesh(mTorusHalf, tex = texDonutGlaze, tx = wx, ty = 0.05f, tz = wz, ry = o.rotY * 57.3f, sx = 1.45f, sy = 1.45f, sz = 2.8f, uvRepX = 2f, uvRepY = 1f)
            }
            ObstacleKind.PEPPERMINT -> {
                // Swirled Red-and-White Peppermint Candy Disc standing vertically
                drawMesh(mCylinder, tex = texPeppermint, tx = wx, ty = 1.45f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.45f, sy = 0.48f, sz = 1.45f)
            }
            ObstacleKind.GUMMY_BEAR -> {
                drawGummyBear(wx, 0f, wz, 1.05f, o.rotY * 57.3f)
            }
            ObstacleKind.CARAMEL_CUBE -> {
                drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, ry = o.rotY * 57.3f, sx = 1.05f, sy = 1.05f, sz = 1.05f, colorHex = 0xC8792B)
                drawMesh(mBox, tx = wx, ty = 1.2f, tz = wz, ry = o.rotY * 57.3f, sx = 1.12f, sy = 0.22f, sz = 1.12f, colorHex = 0xF2C14E)
            }
            ObstacleKind.MARSHMALLOW -> {
                drawMesh(mSphere, tx = wx, ty = 0.7f, tz = wz, sx = 1.0f, sy = 0.7f, sz = 1.0f, colorHex = 0xFFF8FA)
                drawMesh(mSphere, tx = wx, ty = 0.18f, tz = wz, sx = 0.72f, sy = 0.22f, sz = 0.72f, colorHex = 0xFFD6E8)
            }
            ObstacleKind.SOUR_WORM -> {
                for (k in -1..1) {
                    drawMesh(mSphere, tx = wx + k * 0.55f, ty = 0.45f + (if (k == 0) 0.25f else 0f), tz = wz, sx = 0.5f, sy = 0.5f, sz = 0.5f, colorHex = if (k % 2 == 0) 0x7CFF4D else 0xFFE94D)
                }
            }
            ObstacleKind.HARD_CANDY -> {
                drawMesh(mCylinder, tx = wx, ty = 1.2f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.15f, sy = 0.22f, sz = 1.15f, colorHex = 0xFF7AB8)
                drawMesh(mCylinder, tx = wx, ty = 1.2f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 0.8f, sy = 0.24f, sz = 0.8f, colorHex = 0xFFF0A8)
            }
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
                drawMesh(mCylinder, tx = wx, ty = 1.6f, tz = wz, sx = 0.12f, sy = 3.2f, sz = 0.12f, colorHex = 0xFFF8EE)
                val headTex = if (o.variant % 2 == 0) texRainbowLolli else texLolliRed
                drawMesh(mCylinder, tex = headTex, tx = wx, ty = 3.4f, tz = wz, rx = 90f, sx = 1.0f, sy = 0.28f, sz = 1.0f)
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

    /**
     * Draw one eye as a child of the hero model, so it moves and turns with it. The oval eye
     * turns sideways, so it sits on the face at an angle, as in the reference picture.
     */
    private fun drawHeroBall(base: FloatArray, eye: HeroEye, dark: Boolean) {
        val r = eye.radius
        val local = FloatArray(16)
        val child = FloatArray(16)
        val childMvp = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        if (dark) {
            Matrix.translateM(local, 0, eye.x - eye.nx * r * 0.45f, eye.y - eye.ny * r * 0.45f, eye.z - eye.nz * r * 0.45f)
            Matrix.rotateM(local, 0, GltfMeshLoader.EYE_TILT_DEG, eye.nx, eye.ny, eye.nz)
            Matrix.scaleM(local, 0, r * 0.95f, r * 1.15f, r * 0.95f)
            GLES30.glUniform4f(uColor, 0x2A / 255f, 0x21 / 255f, 0x42 / 255f, 1f)
            GLES30.glUniform1f(uUnlit, 0f)
        } else {
            Matrix.translateM(
                local, 0,
                eye.x + eye.nx * r * 0.60f - r * 0.12f,
                eye.y + eye.ny * r * 0.60f + r * 0.36f,
                eye.z + eye.nz * r * 0.60f - r * 0.16f
            )
            Matrix.scaleM(local, 0, r * 0.26f, r * 0.26f, r * 0.26f)
            GLES30.glUniform4f(uColor, 1f, 1f, 1f, 1f)
            GLES30.glUniform1f(uUnlit, 1f)
        }
        Matrix.multiplyMM(child, 0, base, 0, local, 0)
        Matrix.multiplyMM(childMvp, 0, vp, 0, child, 0)
        GLES30.glUniformMatrix4fv(uMvp, 1, false, childMvp, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, child, 0)
        GLES30.glUniform2f(uUvRepeat, 1f, 1f)
        GLES30.glUniform2f(uUvOffset, 0f, 0f)
        GLES30.glUniform3f(uEmissive, 0f, 0f, 0f)
        GLES30.glUniform1f(uHasTex, 0f)
        mSphere.bindAndDraw()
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

            // The eyes are small balls in the fur of the face, not paint. When the head turns,
            // each eye keeps its round shape and stays in its hollow.
            for (eye in info.eyes) {
                drawHeroBall(base = model, eye = eye, dark = true)
                // The white star shine at the top left of each eye.
                drawHeroBall(base = model, eye = eye, dark = false)
            }
        } else {
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, sx = PhysicsConfig.BALL_R, sy = PhysicsConfig.BALL_R * 0.96f, sz = PhysicsConfig.BALL_R, colorHex = 0xB07CF0)
        }

        // Curl shell & Candy-Crushing Fever Aura
        val k = engine.rolloCurl
        if (k > 0.03f) {
            val s = 1f + (1f - k) * 0.45f
            val r = (info?.heroRadius ?: PhysicsConfig.BALL_R) * s
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, sx = r * 1.3f, sy = r * 1.3f, sz = r * 1.3f, colorHex = 0xFFF6C9, alpha = k * 0.28f, unlit = true)
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rz = engine.curlRotZ * 57.2958f, sx = r * 1.55f, sy = r * 1.55f, sz = r * 1.55f, colorHex = 0xFFE98A, alpha = k * 0.9f, unlit = true)
        }
        if (engine.boost > 0.05f || engine.multiplier >= 3 || engine.isPowerUpActive(PowerUpKind.SUGAR_RUSH)) {
            val pulse = 1.28f + kotlin.math.sin(engine.t * 14f) * 0.12f
            val auraCol = if (engine.boost > 0.05f || engine.isPowerUpActive(PowerUpKind.SUGAR_RUSH)) 0x5EE8FF else 0xFF7AD9
            val auraAlpha = if (engine.boost > 0.05f || engine.isPowerUpActive(PowerUpKind.SUGAR_RUSH)) 0.72f else 0.36f
            drawMesh(
                mTorusFull,
                tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ,
                rx = engine.t * 180f, ry = engine.t * 130f,
                sx = PhysicsConfig.BALL_R * pulse, sy = PhysicsConfig.BALL_R * pulse, sz = PhysicsConfig.BALL_R * pulse,
                colorHex = auraCol, alpha = auraAlpha, unlit = true
            )
        }
        val heroR = info?.heroRadius ?: PhysicsConfig.BALL_R
        if (engine.isPowerUpActive(PowerUpKind.MAGNET)) {
            val mPulse = 1.48f + sin(engine.t * 10f) * 0.14f
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rx = 68f, ry = engine.t * 210f, sx = heroR * mPulse, sy = heroR * mPulse, sz = heroR * mPulse, colorHex = 0xFF3E8E, alpha = 0.78f, unlit = true)
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rx = -68f, ry = -engine.t * 180f, sx = heroR * mPulse * 0.92f, sy = heroR * mPulse * 0.92f, sz = heroR * mPulse * 0.92f, colorHex = 0x5EE8FF, alpha = 0.72f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.SHIELD)) {
            val sPulse = 1.48f + sin(engine.t * 6f) * 0.05f
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, sx = heroR * sPulse, sy = heroR * sPulse, sz = heroR * sPulse, colorHex = 0xFF8CD6, alpha = 0.32f, unlit = true)
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rx = 90f, rz = engine.t * 95f, sx = heroR * (sPulse + 0.08f), sy = heroR * (sPulse + 0.08f), sz = heroR * (sPulse + 0.08f), colorHex = 0x9DFBFF, alpha = 0.65f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.DOUBLE_SCORE)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY + heroR * 0.85f, tz = engine.ballZ, rx = 90f, rz = engine.t * 140f, sx = heroR * 1.15f, sy = heroR * 1.15f, sz = heroR * 1.15f, colorHex = 0xFFD84D, alpha = 0.78f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.SUPER_JUMP)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY - heroR * 0.55f, tz = engine.ballZ, rx = 90f, sx = heroR * 1.32f, sy = heroR * 1.32f, sz = heroR * 1.32f, colorHex = 0x6EF5A8, alpha = 0.78f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.PEPPERMINT_FREEZE)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rx = 90f, ry = engine.t * 80f, sx = heroR * 1.62f, sy = heroR * 1.62f, sz = heroR * 1.62f, colorHex = 0x8AF4FF, alpha = 0.65f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.CANDY_RAIN)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY + heroR * 0.45f, tz = engine.ballZ, rx = 35f, ry = -engine.t * 150f, sx = heroR * 1.42f, sy = heroR * 1.42f, sz = heroR * 1.42f, colorHex = 0xB366FF, alpha = 0.65f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.JAWBREAKER)) {
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, sx = heroR * 1.45f, sy = heroR * 1.45f, sz = heroR * 1.45f, colorHex = 0x3D7BFF, alpha = 0.30f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.CARAMEL_GLIDE)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY + heroR * 1.1f, tz = engine.ballZ, rx = 90f, ry = engine.t * 60f, sx = heroR * 1.2f, sy = heroR * 1.2f, sz = heroR * 1.2f, colorHex = 0xFFB347, alpha = 0.75f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.TRIPLE_SPRINKLE)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY + heroR * 0.85f, tz = engine.ballZ, rx = 90f, rz = -engine.t * 160f, sx = heroR * 1.22f, sy = heroR * 1.22f, sz = heroR * 1.22f, colorHex = 0xFF6FD8, alpha = 0.78f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.CANE_COMBO_LOCK)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rx = 20f, ry = engine.t * 120f, sx = heroR * 1.5f, sy = heroR * 1.5f, sz = heroR * 1.5f, colorHex = 0xFF4D6D, alpha = 0.6f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.TURBO_TAFFY)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rx = 90f, ry = engine.t * 240f, sx = heroR * 1.55f, sy = heroR * 1.55f, sz = heroR * 1.55f, colorHex = 0xFF9A3C, alpha = 0.7f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.CANDY_COMET)) {
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ + heroR * 0.6f, sx = heroR * 1.3f, sy = heroR * 1.3f, sz = heroR * 1.3f, colorHex = 0x7AF0FF, alpha = 0.35f, unlit = true)
        }
        if (engine.isPowerUpActive(PowerUpKind.SUGAR_WINGS)) {
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY + heroR * 0.9f, tz = engine.ballZ, rx = 90f, ry = engine.t * 90f, sx = heroR * 1.4f, sy = heroR * 1.4f, sz = heroR * 1.4f, colorHex = 0xB8F0FF, alpha = 0.7f, unlit = true)
        }
        if (engine.rainbowRun) {
            // Rainbow Candy level: a rainbow halo that always rides with the player
            drawMesh(mTorusFull, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, rx = 90f, ry = engine.t * 95f, sx = heroR * 1.7f, sy = heroR * 1.7f, sz = heroR * 1.7f, colorHex = hueToRgb(engine.t * 0.5f), alpha = 0.42f, unlit = true)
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
    private var eyeBallMesh: GpuMesh? = null
    private var desiredTexBmp: Bitmap? = null
    private var texId = 0
    private var defaultTexId = 0
    @Volatile var autoSpin: Boolean = true
    @Volatile private var angleY = -15f
    @Volatile private var angleX = 0f
    @Volatile private var userDragging = false
    private var lastNs = System.nanoTime()
    private val queue = ConcurrentLinkedQueue<() -> Unit>()

    fun setDragging(dragging: Boolean) {
        userDragging = dragging
    }

    fun onDrag(dx: Float, dy: Float) {
        angleY = (angleY + dx * 0.45f) % 360f
        angleX = (angleX + dy * 0.35f).coerceIn(-50f, 50f)
    }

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
        heroMesh = null
        eyeBallMesh = GpuMesh(MeshBuilder.sphere(1f, 16, 12))
        customMesh = customInfo?.let { GpuMesh(it.mesh) }
        if (desiredTexBmp != null) {
            texId = GlHelper.uploadTexture(desiredTexBmp, repeat = false, recycleAfter = false)
        } else if (customInfo?.baseColor != null) {
            texId = GlHelper.uploadTexture(customInfo?.baseColor, repeat = false, recycleAfter = false)
        }
        Thread {
            val info = GltfMeshLoader.loadPuffHero(context)
            queue.add {
                if (info != null) {
                    heroInfo = info
                    heroMesh = GpuMesh(info.mesh)
                    defaultTexId = GlHelper.uploadTexture(info.baseColor, repeat = false, recycleAfter = false)
                    if (texId == 0) texId = defaultTexId
                }
            }
        }.start()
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
        if (autoSpin && !userDragging) {
            angleY = (angleY + dt * 26f) % 360f
        }

        GLES30.glClearColor(0.141f, 0.102f, 0.231f, 1f) // #241a3b
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val mesh = customMesh ?: heroMesh ?: return
        val info = customInfo ?: heroInfo ?: return

        GLES30.glUseProgram(prog)
        Matrix.setLookAtM(view, 0, 0f, 0.2f, 4.2f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        Matrix.setIdentityM(model, 0)
        Matrix.rotateM(model, 0, angleX, 1f, 0f, 0f)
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

        // The same eye balls as in the game, so the preview never shows a blank face.
        val balls = eyeBallMesh ?: return
        for (eye in info.eyes) {
            drawEyeBall(balls, model, eye, dark = true)
            drawEyeBall(balls, model, eye, dark = false)
        }
    }

    /** One eye ball or its white shine, as a child of the model. */
    private fun drawEyeBall(balls: GpuMesh, base: FloatArray, eye: HeroEye, dark: Boolean) {
        val r = eye.radius
        val local = FloatArray(16)
        val child = FloatArray(16)
        val childMvp = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        if (dark) {
            Matrix.translateM(local, 0, eye.x - eye.nx * r * 0.45f, eye.y - eye.ny * r * 0.45f, eye.z - eye.nz * r * 0.45f)
            Matrix.rotateM(local, 0, GltfMeshLoader.EYE_TILT_DEG, eye.nx, eye.ny, eye.nz)
            Matrix.scaleM(local, 0, r * 0.95f, r * 1.15f, r * 0.95f)
            GLES30.glUniform4f(uColor, 0x2A / 255f, 0x21 / 255f, 0x42 / 255f, 1f)
            GLES30.glUniform1f(uUnlit, 0f)
        } else {
            Matrix.translateM(
                local, 0,
                eye.x + eye.nx * r * 0.60f - r * 0.12f,
                eye.y + eye.ny * r * 0.60f + r * 0.36f,
                eye.z + eye.nz * r * 0.60f - r * 0.16f
            )
            Matrix.scaleM(local, 0, r * 0.26f, r * 0.26f, r * 0.26f)
            GLES30.glUniform4f(uColor, 1f, 1f, 1f, 1f)
            GLES30.glUniform1f(uUnlit, 1f)
        }
        Matrix.multiplyMM(child, 0, base, 0, local, 0)
        Matrix.multiplyMM(childMvp, 0, vp, 0, child, 0)
        GLES30.glUniformMatrix4fv(uMvp, 1, false, childMvp, 0)
        GLES30.glUniformMatrix4fv(uModel, 1, false, child, 0)
        GLES30.glUniform2f(uUvRepeat, 1f, 1f)
        GLES30.glUniform2f(uUvOffset, 0f, 0f)
        GLES30.glUniform3f(uEmissive, 0f, 0f, 0f)
        GLES30.glUniform1f(uHasTex, 0f)
        balls.bindAndDraw()
    }
}
