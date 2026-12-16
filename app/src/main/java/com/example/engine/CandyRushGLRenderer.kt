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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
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
        uniform vec3 uAmbientColor;
        uniform vec3 uSunColor;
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
                vec3 amb = mix(vec3(0.48, 0.29, 0.17), vec3(1.0, 0.91, 0.96), hemi) * uAmbientColor;
                vec3 diff = uSunColor * ndl;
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
    private var uAmbientColor = 0; private var uSunColor = 0

    // Day and night cycle values, updated every frame from engine.dayCycle.
    private val cycleFog = FloatArray(3)
    private val cycleSky = FloatArray(3)
    private val cycleWater = FloatArray(3)
    private val cycleAmbient = FloatArray(3)
    private val cycleSun = FloatArray(3)
    private val cycleLightDir = FloatArray(3)
    private var cycleActive = true
    private var cycleDay = 1f
    private var cycleNight = 0f
    private var cycleSunset = 0f
    private var cycleDecorDim = 1f
    private var cycleDecorWarm = 0f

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

    /** Twinkling stars for the day/night cycle sky: x, y, size, phase, twinkle speed and colour index. */
    private val cycleStars: List<FloatArray> = run {
        val r = Random(31)
        List(64) {
            floatArrayOf(
                r.nextFloat() * 180f - 90f,
                34f + r.nextFloat() * 96f,
                0.9f + r.nextFloat() * r.nextFloat() * 2.7f,
                r.nextFloat() * 6.28f,
                1.4f + r.nextFloat() * 2.8f,
                r.nextInt(5).toFloat()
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
    private var texLolliGreen = 0
    private var texSky = 0
    private var texPoster = 0
    private var texGrass = 0
    private var texSidewalk = 0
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
        uAmbientColor = GLES30.glGetUniformLocation(prog, "uAmbientColor")
        uSunColor = GLES30.glGetUniformLocation(prog, "uSunColor")

        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        // Reset GL IDs on new EGL surface
        mHero = null
        mCustomHero = null
        frostingTex.fill(0)
        spongeTex.fill(0)
        signTex.fill(0)
        texSky = 0; texPoster = 0; texSidewalk = 0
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
        texSidewalk = GlHelper.uploadTexture(TexturePainter.sidewalkBitmap(), repeat = true, recycleAfter = true)
        texCane = GlHelper.uploadTexture(TexturePainter.stripeBitmap(0xFFE62B47.toInt(), 0xFFFFF8F5.toInt()), repeat = true, recycleAfter = true)
        texLolliRed = GlHelper.uploadTexture(TexturePainter.discBitmap(0xFFFF3B5C.toInt(), 0xFFFFF6F2.toInt()), repeat = false, recycleAfter = true)
        texLolliBlue = GlHelper.uploadTexture(TexturePainter.discBitmap(0xFF3BA9FF.toInt(), 0xFFFFFFFF.toInt()), repeat = false, recycleAfter = true)
        texLolliGreen = GlHelper.uploadTexture(TexturePainter.discBitmap(0x06D6A0, 0xFFFFFFFF.toInt()), repeat = false, recycleAfter = true)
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
        updateDayNightCycle()

        GLES30.glClearColor(cycleFog[0], cycleFog[1], cycleFog[2], 1f)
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

        GLES30.glUniform3f(uLightDir, cycleLightDir[0], cycleLightDir[1], cycleLightDir[2])
        GLES30.glUniform3f(uAmbientColor, cycleAmbient[0], cycleAmbient[1], cycleAmbient[2])
        GLES30.glUniform3f(uSunColor, cycleSun[0], cycleSun[1], cycleSun[2])
        GLES30.glUniform3f(uCamPos, engine.camPos[0], engine.camPos[1], engine.camPos[2])
        GLES30.glUniform3f(uFogColor, cycleFog[0], cycleFog[1], cycleFog[2])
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
            if (GameCatalog.isNightTheme(engine.activeThemeIndex)) drawNightLife()
            if (engine.activeThemeIndex == GameCatalog.RAINY_THEME_INDEX) drawRain()
            if (GameCatalog.isCityTheme(engine.activeThemeIndex)) drawCityLife()
            if (GameCatalog.isPictureTheme(engine.activeThemeIndex)) drawNewThemeLife()
            if (cycleActive && cycleNight > 0.25f) drawCycleNightLife()
            if (cycleNight > 0.05f) drawCycleNightLights()
            drawHero()
            drawDustRing()
            drawTrails()
        }
    }

    private fun drawSkyAndFarLand() {
        val cx = engine.camPos[0]
        val cz = engine.camPos[2]
        val ti = engine.activeThemeIndex
        val city = GameCatalog.isCityTheme(ti)

        // Sky backdrop (no fog)
        GLES30.glUniform1f(uFogFar, 0f)
        GLES30.glDepthMask(false)
        if (ti == GameCatalog.BOBA_THEME_INDEX || ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX ||
            ti == GameCatalog.GINGERBREAD_THEME_INDEX || ti == GameCatalog.NEON_ARCADE_THEME_INDEX
        ) {
            // Night market, crystal cave, gingerbread aurora and neon arcade: a deep solid night
            // backdrop behind the stars and theme sky details.
            drawMesh(
                mPlane,
                tx = cx, ty = 85f, tz = cz - 260f,
                sx = 420f, sy = 170f, sz = 1f,
                colorHex = when (ti) {
                    GameCatalog.BOBA_THEME_INDEX -> 0x1A1440
                    GameCatalog.CRYSTAL_CAVE_THEME_INDEX -> 0x1E1238
                    GameCatalog.GINGERBREAD_THEME_INDEX -> 0x12264C
                    else -> 0x160B3A
                },
                unlit = true
            )
        } else {
            drawMesh(
                mPlane, tex = texSky,
                tx = cx, ty = 85f, tz = cz - 260f,
                sx = 420f, sy = 170f, sz = 1f,
                colorRgb = floatArrayOf(cycleSky[0], cycleSky[1], cycleSky[2]),
                uvRepX = 0.5f, uvRepY = 0.66f, uvOffX = 0.25f, uvOffY = 0.0f,
                unlit = true
            )
        }

        if (GameCatalog.isNightTheme(ti)) {
            // Night level: two thick neon rainbows in the sky, a field of stars and a pale moon.
            val neon = intArrayOf(0xFF4D6D, 0xFFB347, 0xFFE64D, 0x5CE07A, 0x4DD2FF, 0x8C6BFF)
            for (arc in 0 until 2) {
                val bx = cx + if (arc == 0) -38f else 48f
                neon.forEachIndexed { i, c ->
                    val r = 60f - i * 3.6f + arc * 7f
                    drawMesh(
                        mTorusHalf, tx = bx, ty = -2f, tz = cz - 232f,
                        sx = r, sy = r * 0.9f, sz = 5f,
                        colorHex = decorCol(c), alpha = 0.85f, unlit = true
                    )
                }
            }
            // Stars: pastel lights that sit far behind the track and twinkle. Every seventh
            // star is a big sparkle with a soft halo and a four-point glint, as in the banners.
            val starCols = intArrayOf(0xFFFFFF, 0xD8F2FF, 0xFFE0F4, 0xFFF3B0, 0xE0D4FF)
            nightStars.forEachIndexed { i, st ->
                val tw = 0.5f + 0.5f * sin(engine.t * 2.1f + i * 1.7f)
                val size = st[3] * (0.7f + 0.55f * tw)
                val col = starCols[i % starCols.size]
                drawMesh(
                    mSphere, tx = cx + st[0], ty = st[1], tz = cz - 210f + st[2],
                    sx = size, sy = size, sz = size,
                    colorHex = decorCol(col), alpha = 0.55f + 0.45f * tw, unlit = true
                )
                if (i % 7 == 0) {
                    val glint = size * (2.2f + 1.4f * tw)
                    val arm = size * 4.4f
                    val ga = 0.4f + 0.5f * tw
                    drawMesh(mSphere, tx = cx + st[0], ty = st[1], tz = cz - 209.5f + st[2], sx = glint, sy = glint, sz = glint, colorHex = decorCol(col), alpha = 0.16f + 0.16f * tw, unlit = true)
                    drawMesh(mBox, tx = cx + st[0], ty = st[1], tz = cz - 209f + st[2], sx = arm, sy = 0.24f, sz = 0.24f, colorHex = decorCol(col), alpha = ga, unlit = true)
                    drawMesh(mBox, tx = cx + st[0], ty = st[1], tz = cz - 209f + st[2], sx = 0.24f, sy = arm, sz = 0.24f, colorHex = decorCol(col), alpha = ga, unlit = true)
                }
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
                        colorHex = decorCol(0xFFF3B0), alpha = 0.9f - j * 0.16f, unlit = true
                    )
                }
            }
            // Moon with a soft lavender halo and pale craters.
            drawMesh(mSphere, tx = cx + 104f, ty = 82f, tz = cz - 246f, sx = 24f, sy = 24f, sz = 24f, colorHex = decorCol(0xFFF3D6), alpha = 0.11f, unlit = true)
            drawMesh(mSphere, tx = cx + 104f, ty = 82f, tz = cz - 245f, sx = 15f, sy = 15f, sz = 15f, colorHex = decorCol(0xFFF6E0), unlit = true)
            drawMesh(mSphere, tx = cx + 100f, ty = 79f, tz = cz - 244f, sx = 18f, sy = 18f, sz = 18f, colorHex = decorCol(0x8F7ADA), alpha = 0.18f, unlit = true)
            drawMesh(mSphere, tx = cx + 99f, ty = 86f, tz = cz - 240f, sx = 4.2f, sy = 3.8f, sz = 5f, colorHex = decorCol(0xE8D2C2), alpha = 0.42f, unlit = true)
            drawMesh(mSphere, tx = cx + 109f, ty = 75f, tz = cz - 240f, sx = 3.0f, sy = 2.8f, sz = 5f, colorHex = decorCol(0xE8D2C2), alpha = 0.38f, unlit = true)
            drawMesh(mSphere, tx = cx + 97f, ty = 76f, tz = cz - 240f, sx = 2.2f, sy = 2.0f, sz = 5f, colorHex = decorCol(0xE8D2C2), alpha = 0.36f, unlit = true)
            drawMesh(mSphere, tx = cx + 106f, ty = 90f, tz = cz - 240f, sx = 1.8f, sy = 1.6f, sz = 5f, colorHex = decorCol(0xE8D2C2), alpha = 0.34f, unlit = true)
        } else if (ti == GameCatalog.BOBA_THEME_INDEX) {
            drawBobaSky(cx, cz)
        } else if (ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
            drawCrystalCaveSky(cx, cz)
        } else if (ti == GameCatalog.MARSHMALLOW_THEME_INDEX) {
            drawMarshmallowSky(cx, cz)
        } else if (ti == GameCatalog.GINGERBREAD_THEME_INDEX) {
            drawGingerbreadSky(cx, cz)
        } else if (ti == GameCatalog.NEON_ARCADE_THEME_INDEX) {
            drawNeonArcadeSky(cx, cz)
        } else {
            // Pastel rainbow arch on right & center horizon
            val rainbowCols = intArrayOf(0xFF8AA5, 0xFFB784, 0xFFEA8A, 0x9DF0B8, 0x8BE2FF, 0xC7B8FF)
            rainbowCols.forEachIndexed { i, c ->
                val r = 46f - i * 2.2f
                drawMesh(mTorusHalf, tx = cx + 28f, ty = -2f, tz = cz - 225f, sx = r, sy = r * 0.85f, sz = 4f, colorHex = decorCol(c), alpha = 0.72f, unlit = true)
            }
            if (ti == GameCatalog.ICE_CREAM_THEME_INDEX) drawIceCreamSky(cx, cz)
        }
        if (cycleActive) {
            // Day and night cycle: the sun and the moon cross the sky, and the stars fade in at night.
            val ang = engine.dayCycle * 2f * PI.toFloat()
            val sunX = cx + cos(ang) * 95f
            val sunY = 18f + max(0f, sin(ang)) * 85f
            if (cycleDay > 0.05f) {
                drawMesh(mSphere, tx = sunX, ty = sunY, tz = cz - 240f, sx = 15f, sy = 15f, sz = 15f, colorHex = 0xFFFFF3B0.toInt(), alpha = cycleDay, unlit = true)
                drawMesh(mSphere, tx = sunX, ty = sunY, tz = cz - 240f, sx = 27f, sy = 27f, sz = 27f, colorHex = 0xFFFFD166.toInt(), alpha = 0.22f * cycleDay, unlit = true)
            }
            val moonX = cx - cos(ang) * 82f + 18f
            val moonY = 18f + max(0f, -sin(ang)) * 70f
            if (cycleNight > 0.05f) {
                // Clear pale moon with a soft glow halo and darker craters.
                drawMesh(mSphere, tx = moonX, ty = moonY, tz = cz - 241f, sx = 62f, sy = 62f, sz = 62f, colorHex = 0xFFF6E0, alpha = 0.10f * cycleNight, unlit = true)
                drawMesh(mSphere, tx = moonX, ty = moonY, tz = cz - 240.5f, sx = 36f, sy = 36f, sz = 36f, colorHex = 0xFFF6E0, alpha = 0.20f * cycleNight, unlit = true)
                drawMesh(mSphere, tx = moonX, ty = moonY, tz = cz - 240f, sx = 32f, sy = 32f, sz = 32f, colorHex = 0xFFFFF7D6.toInt(), alpha = cycleNight, unlit = true)
                drawMesh(mSphere, tx = moonX - 5.5f, ty = moonY + 4.5f, tz = cz - 238f, sx = 7.5f, sy = 6.5f, sz = 7f, colorHex = 0xFFE6D3A3.toInt(), alpha = 0.75f * cycleNight, unlit = true)
                drawMesh(mSphere, tx = moonX + 5.0f, ty = moonY - 5.0f, tz = cz - 238f, sx = 5.5f, sy = 5.0f, sz = 6f, colorHex = 0xFFE6D3A3.toInt(), alpha = 0.70f * cycleNight, unlit = true)
                drawMesh(mSphere, tx = moonX - 0.5f, ty = moonY - 8.5f, tz = cz - 238f, sx = 3.6f, sy = 3.2f, sz = 5f, colorHex = 0xFFE6D3A3.toInt(), alpha = 0.65f * cycleNight, unlit = true)
                drawMesh(mSphere, tx = moonX + 7.5f, ty = moonY + 6.5f, tz = cz - 238f, sx = 3.0f, sy = 2.8f, sz = 5f, colorHex = 0xFFE6D3A3.toInt(), alpha = 0.60f * cycleNight, unlit = true)
            }
            if (cycleNight > 0.08f) {
                // Twinkling stars: small stars pulse softly, big stars get a halo and a four-point glint.
                val starCols = intArrayOf(0xFFFFFF, 0xFFE8F4FF.toInt(), 0xFFFFF3B0.toInt(), 0xFFFFD9F2.toInt(), 0xFFE0D4FF.toInt())
                cycleStars.forEachIndexed { i, st ->
                    val tw = 0.5f + 0.5f * sin(engine.t * st[4] + st[3])
                    val base = st[2]
                    val col = starCols[st[5].toInt() % starCols.size]
                    val sx = cx + st[0]
                    val sy = st[1]
                    val sz = cz - 213f - (i % 3) * 2f
                    val size = base * (0.72f + 0.50f * tw)
                    val alpha = cycleNight * (0.35f + 0.65f * tw)
                    if (base > 2.0f) {
                        val arm = base * (3.6f + 3.4f * tw)
                        val ga = cycleNight * (0.35f + 0.55f * tw)
                        drawMesh(mSphere, tx = sx, ty = sy, tz = sz - 0.4f, sx = size * 3.0f, sy = size * 3.0f, sz = size * 3.0f, colorHex = col, alpha = 0.13f * tw * cycleNight, unlit = true)
                        drawMesh(mBox, tx = sx, ty = sy, tz = sz, sx = arm, sy = 0.20f, sz = 0.20f, colorHex = col, alpha = ga, unlit = true)
                        drawMesh(mBox, tx = sx, ty = sy, tz = sz, sx = 0.20f, sy = arm, sz = 0.20f, colorHex = col, alpha = ga, unlit = true)
                    } else {
                        drawMesh(mSphere, tx = sx, ty = sy, tz = sz - 0.3f, sx = size * 2.1f, sy = size * 2.1f, sz = size * 2.1f, colorHex = col, alpha = 0.11f * (0.4f + 0.6f * tw) * cycleNight, unlit = true)
                    }
                    drawMesh(mSphere, tx = sx, ty = sy, tz = sz, sx = size, sy = size, sz = size, colorHex = col, alpha = alpha, unlit = true)
                }
            }
        }
        GLES30.glDepthMask(true)
        GLES30.glUniform1f(uFogNear, 105f)
        GLES30.glUniform1f(uFogFar, 235f)

        // Towering Waffle Cone Mountains & Frosted Chocolate Peaks on Horizon.
        // The city levels have no cone mountains; the skyline and landmarks frame them instead.
        if (!city && ti != GameCatalog.BOBA_THEME_INDEX && ti != GameCatalog.CRYSTAL_CAVE_THEME_INDEX && ti != GameCatalog.MARSHMALLOW_THEME_INDEX &&
            ti != GameCatalog.GINGERBREAD_THEME_INDEX && ti != GameCatalog.NEON_ARCADE_THEME_INDEX
        ) {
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
        }

        // Sugar Metropolis and Candy Critter Kingdom: a giant peppermint Ferris wheel turns on the horizon.
        if (engine.activeThemeIndex == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX ||
            engine.activeThemeIndex == GameCatalog.CRITTER_KINGDOM_THEME_INDEX
        ) {
            val fx = cx + 74f
            val fy = 41f
            val fz = cz - 168f
            val wheelR = 21f
            val spin = engine.t * 14f
            for (k in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = fx + k * 8f, ty = fy - 20f, tz = fz + 1f, rz = -k * 12f, sx = 1.4f, sy = 40f, sz = 1.4f, colorHex = decorCol(0xFFF6FA), unlit = true)
            }
            drawMesh(mTorusFull, tx = fx, ty = fy, tz = fz, sx = wheelR, sy = wheelR, sz = wheelR, colorHex = decorCol(0xFF4D94), unlit = true)
            for (s in 0 until 12) {
                val a = s * 0.5236f + spin * 0.01745f
                drawMesh(mBox, tx = fx, ty = fy, tz = fz, rz = a * 57.2958f, sx = 0.5f, sy = wheelR * 2f, sz = 0.5f, colorHex = decorCol(0xFFF6FA), alpha = 0.9f, unlit = true)
                drawMesh(mSphere, tx = fx + cos(a) * wheelR, ty = fy + sin(a) * wheelR, tz = fz, sx = 2.3f, sy = 2.3f, sz = 2.3f, colorHex = decorCol(if (s % 2 == 0) 0xFFD166 else 0x4CC9F0), unlit = true)
            }
            drawMesh(mTorusFull, tx = fx, ty = fy, tz = fz + 1.5f, sx = wheelR * 0.3f, sy = wheelR * 0.3f, sz = wheelR * 2.2f, colorHex = decorCol(0xFFD166), unlit = true)
            if (GameCatalog.isCritterCity(engine.activeThemeIndex)) {
                // Marshmallow candy blimp drifts across the sky over the critter towers.
                val bx = cx - 30f + sin(engine.t * 0.35f) * 12f
                val by = 34f + sin(engine.t * 1.2f) * 1.2f
                val bz = cz - 150f
                drawMesh(mSphere, tx = bx, ty = by, tz = bz, sx = 10.5f, sy = 4.0f, sz = 4.0f, colorHex = decorCol(0xFFF0F6), unlit = true)
                drawMesh(mSphere, tx = bx, ty = by, tz = bz, sx = 10.6f, sy = 4.1f, sz = 4.1f, colorHex = decorCol(0xFF70A6), alpha = 0.32f, unlit = true)
                drawMesh(mBox, tx = bx, ty = by - 4.2f, tz = bz, sx = 4.2f, sy = 1.1f, sz = 1.4f, colorHex = decorCol(0xFF2A7A), unlit = true)
            }
        }

        // Sky clouds lit with warm pink cotton glow
        if (ti != GameCatalog.BOBA_THEME_INDEX && ti != GameCatalog.CRYSTAL_CAVE_THEME_INDEX && ti != GameCatalog.MARSHMALLOW_THEME_INDEX &&
            ti != GameCatalog.GINGERBREAD_THEME_INDEX && ti != GameCatalog.NEON_ARCADE_THEME_INDEX
        ) {
            for (cl in skyClouds) {
                for (p in cl.puffs) {
                    drawMesh(mSphere, tx = cx + cl.x + p[0], ty = cl.y + p[1], tz = cz - 220f + cl.z + p[2], sx = p[3] * 1.4f, sy = p[3] * 0.95f, sz = p[3], colorHex = decorCol(0xFFF4F9), unlit = true)
                }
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
        if (GameCatalog.isNightTheme(engine.activeThemeIndex)) {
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

    /** Moving details for the two daytime city levels: sugar sparkles and golden-hour dust. */
    private fun drawCityLife() {
        val cz = engine.camPos[2]
        val t = engine.t
        GLES30.glDepthMask(false)
        if (engine.activeThemeIndex == GameCatalog.SUGAR_BOULEVARD_THEME_INDEX) {
            // Pastel sugar sparkles float and twinkle over the boulevard.
            val cols = intArrayOf(0xFFFFFF, 0xFF9ECD, 0xFFD166, 0x4CC9F0, 0x06D6A0)
            for (i in 0 until 30) {
                val side = if (i % 2 == 0) -1f else 1f
                val ph = t * 1.1f + i * 0.83f
                val x = side * (17.5f + ((i * 9) % 14)) + sin(ph * 0.5f) * 0.6f
                val z = cz - 4f - ((i * 17) % 54)
                val y = 3.2f + 2.6f * (0.5f + 0.5f * sin(ph))
                val tw = 0.5f + 0.5f * sin(ph * 2.7f)
                val sz = 0.10f + 0.10f * tw
                drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.35f + 0.55f * tw, unlit = true)
            }
        } else if (engine.activeThemeIndex == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX) {
            // Sugar Metropolis: golden-hour sparkles and candy dust drift up between the towers.
            val cols = intArrayOf(0xFFD166, 0xFFF3B0, 0xFF70A6, 0x4CC9F0, 0x06D6A0)
            for (i in 0 until 32) {
                val side = if (i % 2 == 0) -1f else 1f
                val rise = (t * 1.4f + i * 0.77f) % 6f
                val k = rise / 6f
                val x = side * (16.8f + ((i * 11) % 15)) + sin(t + i) * 0.4f
                val z = cz - 4f - ((i * 13) % 56)
                val y = 2.8f + rise
                val tw = 0.5f + 0.5f * sin(t * 3.1f + i * 1.9f)
                val sz = (0.08f + 0.07f * tw) * (1f - 0.3f * k)
                drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = (1f - k) * (0.35f + 0.55f * tw), unlit = true)
            }
        } else {
            // Candy Critter Kingdom: pastel sugar sparkles hop and twinkle over the tiled sidewalks.
            val cols = intArrayOf(0xFFFFFF, 0xFF70A6, 0x06D6A0, 0xFFD166, 0x4CC9F0, 0xBDE0FE)
            for (i in 0 until 30) {
                val side = if (i % 2 == 0) -1f else 1f
                val hop = abs(sin(t * 1.9f + i * 0.91f))
                val x = side * (17.5f + ((i * 7) % 15)) + sin(t + i) * 0.5f
                val z = cz - 4f - ((i * 19) % 54)
                val y = 3.4f + hop * 2.4f
                val tw = 0.5f + 0.5f * sin(t * 2.6f + i * 1.3f)
                val sz = 0.11f + 0.10f * tw
                drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.35f + 0.55f * tw, unlit = true)
            }
        }
        GLES30.glDepthMask(true)
    }

    /** Moving ambient details for every night theme: snow, gems, fireflies, leaves, steam and sparks. */
    private fun drawNightLife() {
        val cx = engine.camPos[0]
        val cz = engine.camPos[2]
        val t = engine.t
        GLES30.glDepthMask(false)
        when (engine.activeThemeIndex) {
            GameCatalog.MIDNIGHT_THEME_INDEX -> {
                // Soft sugar snow drifts down over the Midnight Candy Cane road.
                val cols = intArrayOf(0xFFFFFF, 0xFFE0F4, 0xD8F2FF, 0xFFF3B0)
                for (i in 0 until 30) {
                    val fall = (t * 1.6f + i * 0.83f) % 10f
                    val x = cx + (((i * 41) % 46) - 23) * 1.05f + sin(t * 0.7f + i) * 0.7f
                    val z = cz - 4f - ((i * 17) % 52)
                    val y = 11.5f - fall
                    val tw = 0.5f + 0.5f * sin(t * 2.4f + i * 1.3f)
                    val sz = 0.08f + 0.06f * tw
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.35f + 0.5f * tw, unlit = true)
                }
            }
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
            GameCatalog.RUNWAY_THEME_INDEX -> {
                // Faceted candy-gem glints and pastel sparkles float beside the runway.
                val cols = intArrayOf(0xFF6FD8, 0x5CE1E6, 0xFFE45C, 0xB07CFF, 0xFFFFFF)
                for (i in 0 until 16) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 0.75f + i * 0.63f) % 4.6f
                    val k = rise / 4.6f
                    val x = side * (18.6f + ((i * 7) % 10)) + sin(t * 0.8f + i) * 0.45f
                    val z = cz - 5f - ((i * 19) % 52)
                    val y = 3.0f + rise
                    val sz = 0.26f * (1f - 0.3f * k)
                    drawMesh(mCrystal, tx = x, ty = y, tz = z, ry = (t * 70f + i * 35f) % 360f, sx = sz * 0.8f, sy = sz * 1.5f, sz = sz * 0.8f, colorHex = cols[i % cols.size], alpha = (1f - k) * 0.9f, unlit = true)
                }
                for (i in 0 until 20) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val ph = t * 1.3f + i * 0.87f
                    val x = side * (18.2f + ((i * 11) % 11))
                    val z = cz - 4f - ((i * 13) % 54)
                    val y = 3.4f + 1.7f * (0.5f + 0.5f * sin(ph))
                    val tw = 0.5f + 0.5f * sin(ph * 2.2f)
                    val sz = 0.11f + 0.09f * tw
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[(i + 1) % cols.size], alpha = 0.35f + 0.6f * tw, unlit = true)
                }
            }
            GameCatalog.BURGER_THEME_INDEX -> {
                // Small steam puffs drift off the boulevard stands and golden sesame sparks rise.
                for (i in 0 until 14) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 1.5f + i * 1.17f) % 4.4f
                    val k = rise / 4.4f
                    val x = side * (18f + ((i * 9) % 12)) + sin(t + i) * 0.4f
                    val z = cz - 4f - ((i * 15) % 50)
                    val y = 3.6f + rise
                    val sz = 0.34f + k * 0.46f
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = 0xFFFFFF, alpha = 0.24f * (1f - k), unlit = true)
                }
                val cols = intArrayOf(0xFFD24D, 0xFFE45C, 0xFF8A3D, 0xFFF3A8)
                for (i in 0 until 24) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val ph = t * 1.9f + i * 1.07f
                    val x = side * (17.4f + ((i * 7) % 12)) + sin(ph * 0.5f) * 0.5f
                    val z = cz - 5f - ((i * 17) % 52)
                    val y = 3.3f + 2.0f * (0.5f + 0.5f * sin(ph))
                    val tw = 0.5f + 0.5f * sin(ph * 2.6f)
                    val sz = 0.10f + 0.09f * tw
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.35f + 0.6f * tw, unlit = true)
                }
            }
            GameCatalog.GOLDEN_COOP_THEME_INDEX -> {
                // Warm lantern motes float up around the coop cottage and nests.
                val cols = intArrayOf(0xFFD24D, 0xFFE066, 0xFFF0A8, 0xFF9ACB)
                for (i in 0 until 26) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val ph = t * 0.85f + i * 1.21f
                    val x = side * (17.8f + sin(ph * 0.55f + i) * 5.5f)
                    val z = cz - 4f - ((i * 11) % 52)
                    val y = 3.6f + 2.6f * (0.5f + 0.5f * sin(ph * 1.1f))
                    val glow = 0.5f + 0.5f * sin(ph * 2.4f)
                    val sz = 0.13f + 0.08f * glow
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.35f + 0.55f * glow, unlit = true)
                }
            }
            GameCatalog.GUMMY_PARADE_THEME_INDEX -> {
                // Rainbow sugar confetti falls gently and flutters over the parade.
                val cols = intArrayOf(0xFF4D6D, 0xFFD24D, 0x5BE07A, 0x3B8CFF, 0xB05BFF, 0xFF7AC2, 0x5CE1E6)
                for (i in 0 until 34) {
                    val fall = (t * 2.0f + i * 0.71f) % 11f
                    val x = cx + (((i * 37) % 40) - 20) * 1.02f + sin(t * 1.2f + i) * 0.6f
                    val z = cz - 3f - ((i * 13) % 54)
                    val y = 11.6f - fall
                    drawMesh(
                        mBox, tx = x, ty = y, tz = z,
                        ry = (t * 120f + i * 53f) % 360f, rx = (t * 70f + i * 29f) % 360f,
                        sx = 0.26f, sy = 0.06f, sz = 0.18f,
                        colorHex = cols[i % cols.size], alpha = 0.9f, unlit = true
                    )
                }
            }
            GameCatalog.CRYSTAL_NEST_THEME_INDEX -> {
                // Crystal glints rise from the nests and spin as they fade.
                val cols = intArrayOf(0x5CE1E6, 0xFF6FD8, 0xFFE45C, 0xB07CFF, 0xFFFFFF)
                for (i in 0 until 18) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 0.9f + i * 0.57f) % 4.8f
                    val k = rise / 4.8f
                    val x = side * (18.4f + ((i * 9) % 10)) + sin(t * 0.9f + i) * 0.35f
                    val z = cz - 4f - ((i * 17) % 52)
                    val y = 2.9f + rise
                    val sz = 0.24f * (1f - 0.25f * k)
                    drawMesh(mCrystal, tx = x, ty = y, tz = z, ry = (t * 80f + i * 47f) % 360f, rz = 12f * sin(t + i), sx = sz, sy = sz * 1.7f, sz = sz, colorHex = cols[i % cols.size], alpha = (1f - k) * 0.85f, unlit = true)
                }
                for (i in 0 until 20) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val ph = t * 1.6f + i * 1.31f
                    val x = side * (17.6f + ((i * 7) % 13))
                    val z = cz - 5f - ((i * 19) % 50)
                    val y = 3.2f + 1.5f * (0.5f + 0.5f * sin(ph))
                    val tw = 0.5f + 0.5f * sin(ph * 2.5f)
                    val sz = 0.10f + 0.08f * tw
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.3f + 0.6f * tw, unlit = true)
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
            colorRgb = cycleWater,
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
        // Left & Right lanes = warm diagonal striped wafer planks (metropolis: all chocolate road)
        // Center lane = segmented beveled chocolate slabs
        val laneW = PhysicsConfig.ROAD_W / 3f
        val iceCreamTheme = ti == GameCatalog.ICE_CREAM_THEME_INDEX
        val bobaTheme = ti == GameCatalog.BOBA_THEME_INDEX
        val marshTheme = ti == GameCatalog.MARSHMALLOW_THEME_INDEX
        val crystalTheme = ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX
        val gingerTheme = ti == GameCatalog.GINGERBREAD_THEME_INDEX
        val neonTheme = ti == GameCatalog.NEON_ARCADE_THEME_INDEX
        val pictureTheme = iceCreamTheme || bobaTheme || marshTheme || crystalTheme || gingerTheme || neonTheme
        val metropolisRoad = ti == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX || ti == GameCatalog.CRITTER_KINGDOM_THEME_INDEX
        val outerLaneTex = if (metropolisRoad) texChocoRoad else texWafer
        val outerRepX = if (metropolisRoad) 1f else 1.6f
        val outerRepY = if (metropolisRoad) 2.0f else 2.6f
        if (pictureTheme) {
            // Each picture level has its own track surface: waffle, stone street, graham cracker or gem tiles.
            val outerCol = when {
                iceCreamTheme -> 0xFFF2C88A.toInt()
                bobaTheme -> 0xFFB88A5A.toInt()
                marshTheme -> 0xFFD9A066.toInt()
                gingerTheme -> 0xFFEAF3FF.toInt()
                neonTheme -> 0xFF1A1040.toInt()
                else -> 0xFF9FD8FF.toInt()
            }
            val centerCol = when {
                iceCreamTheme -> 0xFFF7D9A8.toInt()
                bobaTheme -> 0xFFC89A6A.toInt()
                marshTheme -> 0xFFE8B87A.toInt()
                gingerTheme -> 0xFFF8FBFF.toInt()
                neonTheme -> 0xFF241250.toInt()
                else -> 0xFFC8B0FF.toInt()
            }
            if (gingerTheme) {
                // Snow track: flat snow lanes with soft blue grooves at each lane edge.
                drawMesh(mBox, tx = -laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = outerCol, unlit = true)
                drawMesh(mBox, tx = 0f, ty = -0.01f, tz = sz, sx = laneW, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = centerCol, unlit = true)
                drawMesh(mBox, tx = laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = outerCol, unlit = true)
                for (d in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = d * laneW * 0.96f, ty = 0.075f, tz = sz, sx = 0.16f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFC6DAF2.toInt(), alpha = 0.7f, unlit = true)
                }
            } else {
                drawMesh(mBox, tex = texWafer, tx = -laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = outerCol, uvRepX = 2.4f, uvRepY = 3.2f)
                drawMesh(mBox, tex = texWafer, tx = 0f, ty = -0.01f, tz = sz, sx = laneW, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = centerCol, uvRepX = 2.4f, uvRepY = 3.2f)
                drawMesh(mBox, tex = texWafer, tx = laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = outerCol, uvRepX = 2.4f, uvRepY = 3.2f)
            }
        } else {
            drawMesh(mBox, tex = outerLaneTex, tx = -laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, uvRepX = outerRepX, uvRepY = outerRepY)
            drawMesh(mBox, tex = texChocoRoad, tx = 0f, ty = -0.01f, tz = sz, sx = laneW, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, uvRepX = 1f, uvRepY = 2.0f)
            drawMesh(mBox, tex = outerLaneTex, tx = laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, uvRepX = outerRepX, uvRepY = outerRepY)
        }

        val rainbowRun = engine.rainbowRun
        if (ti == GameCatalog.SUGAR_BOULEVARD_THEME_INDEX) {
            // Sugar Boulevard: pink frosting dashes between the lanes and rainbow sprinkle tiles on the edges.
            val dashes = 5
            val step = PhysicsConfig.SEG_LEN / dashes
            val sprinkleCols = intArrayOf(0xFF4D94, 0xFFD166, 0x06D6A0, 0x4CC9F0, 0xFFFFFF)
            for (d in intArrayOf(-1, 1)) {
                val dx = d * laneW * 0.5f
                for (k in 0 until dashes) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + step * (k + 0.5f)
                    drawMesh(mBox, tx = dx, ty = 0.10f, tz = zz, sx = 0.30f, sy = 0.07f, sz = 1.9f, colorHex = 0xFF9ECD, unlit = true)
                }
                for (k in 0 until 8) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 8f) * (k + 0.5f)
                    drawMesh(mBox, tx = d * (halfW - 0.75f), ty = 0.09f, tz = zz, sx = 0.34f, sy = 0.06f, sz = 1.1f, colorHex = sprinkleCols[(k + if (d > 0) 2 else 0) % sprinkleCols.size], unlit = true)
                }
            }
        } else if (metropolisRoad) {
            // Sugar Metropolis: white frosting lane dashes, lemon-drop edge lines and peppermint crosswalks.
            val dashes = 5
            val step = PhysicsConfig.SEG_LEN / dashes
            for (d in intArrayOf(-1, 1)) {
                val dx = d * laneW * 0.5f
                for (k in 0 until dashes) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + step * (k + 0.5f)
                    drawMesh(mBox, tx = dx, ty = 0.10f, tz = zz, sx = 0.30f, sy = 0.07f, sz = 2.1f, colorHex = 0xFFF5FA, unlit = true)
                }
                drawMesh(mBox, tx = d * (halfW - 0.42f), ty = 0.085f, tz = sz, sx = 0.16f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFD166, unlit = true)
            }
            val segIdx = Math.round(-sz / PhysicsConfig.SEG_LEN)
            if (segIdx % 2 == 0) {
                val crossZ = sz + PhysicsConfig.SEG_LEN * 0.5f - 1.6f
                for (k in -5..5) {
                    drawMesh(mBox, tx = k * 1.42f, ty = 0.105f, tz = crossZ, sx = 0.95f, sy = 0.06f, sz = 2.4f, colorHex = if (k % 2 == 0) 0xFFFFFF else 0xFF4D94, unlit = true)
                }
            }
        } else if (pictureTheme) {
            // Picture level lane dividers: pink frosting, cream swirl, pink lava glow or crystal glow.
            val divLeft = -laneW * 0.5f
            val divRight = laneW * 0.5f
            val divColL = when {
                iceCreamTheme -> 0xFFFF9EC4.toInt()
                bobaTheme -> 0xFFE8C8A0.toInt()
                marshTheme -> 0xFFFF6FA8.toInt()
                gingerTheme -> 0xFFE62B47.toInt()
                neonTheme -> 0xFF32F5FF.toInt()
                else -> 0xFF8FE8FF.toInt()
            }
            val divColR = when {
                iceCreamTheme -> 0xFFFFC2DC.toInt()
                bobaTheme -> 0xFFE8C8A0.toInt()
                marshTheme -> 0xFFFF8FB8.toInt()
                gingerTheme -> 0xFFE62B47.toInt()
                neonTheme -> 0xFFFF4DDA.toInt()
                else -> 0xFFFF8FD8.toInt()
            }
            if (gingerTheme) {
                // Snow track: red-and-white candy cane rope dividers between the lanes.
                for (d in intArrayOf(-1, 1)) {
                    drawMesh(mCylinder, tex = texCane, tx = d * laneW * 0.5f, ty = 0.16f, tz = sz, rx = 90f, sx = 0.20f, sy = PhysicsConfig.SEG_LEN, sz = 0.20f, uvRepX = 1f, uvRepY = 5f)
                }
            } else if (neonTheme) {
                // Neon arcade: glowing cyan and magenta lane lines on a dark glossy floor.
                drawMesh(mBox, tx = divLeft, ty = 0.10f, tz = sz, sx = 0.20f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, unlit = true)
                drawMesh(mBox, tx = divLeft, ty = 0.09f, tz = sz, sx = 0.62f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, alpha = 0.32f, unlit = true)
                drawMesh(mBox, tx = divRight, ty = 0.10f, tz = sz, sx = 0.20f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, unlit = true)
                drawMesh(mBox, tx = divRight, ty = 0.09f, tz = sz, sx = 0.62f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, alpha = 0.32f, unlit = true)
                // Cross grid seams every few units.
                for (k in 0 until 4) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 4f) * (k + 0.5f)
                    drawMesh(mBox, tx = 0f, ty = 0.095f, tz = zz, sx = PhysicsConfig.ROAD_W - 0.2f, sy = 0.03f, sz = 0.07f, colorHex = 0xFF6A3DE8.toInt(), alpha = 0.55f, unlit = true)
                }
            } else {
                drawMesh(mBox, tx = divLeft, ty = 0.10f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, unlit = true)
                drawMesh(mBox, tx = divLeft, ty = 0.09f, tz = sz, sx = 0.56f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, alpha = 0.35f, unlit = true)
                drawMesh(mBox, tx = divRight, ty = 0.10f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, unlit = true)
                drawMesh(mBox, tx = divRight, ty = 0.09f, tz = sz, sx = 0.56f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, alpha = 0.35f, unlit = true)
            }
        } else {
            // Luminous Cyan (left) & Magenta (right) neon divider strips between the 3 lanes
            // (Rainbow Candy levels: both strips cycle through the rainbow as the track rolls)
            val divLeft = -laneW * 0.5f
            val divRight = laneW * 0.5f
            val divColL = if (rainbowRun) hueToRgb(engine.t * 0.45f - sz * 0.004f) else 0x3BF4FF
            val divColR = if (rainbowRun) hueToRgb(engine.t * 0.45f - sz * 0.004f + 0.5f) else 0xFF5CD1
            drawMesh(mBox, tx = divLeft, ty = 0.10f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, unlit = true)
            drawMesh(mBox, tx = divLeft, ty = 0.09f, tz = sz, sx = 0.56f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColL, alpha = 0.35f, unlit = true)
            drawMesh(mBox, tx = divRight, ty = 0.10f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, unlit = true)
            drawMesh(mBox, tx = divRight, ty = 0.09f, tz = sz, sx = 0.56f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = divColR, alpha = 0.35f, unlit = true)
        }

        // Outer Candy-Cane Striped Border Rails (cylindrical along track edges)
        if (GameCatalog.isNightTheme(ti)) {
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
        } else if (GameCatalog.isCritterCity(ti)) {
            // Candy Critter Kingdom: lush mint meadow foundation, wide pink-and-cream tiled
            // sidewalks and strawberry frosting curbs, as in the Candy City Dash source file.
            val sidewalkInner = halfW + 0.7f
            val sidewalkOuter = 15.6f
            val sidewalkW = sidewalkOuter - sidewalkInner
            val sidewalkCx = (sidewalkInner + sidewalkOuter) * 0.5f
            // Unlit, so the mint meadow and pink-and-cream tiles keep their exact source colors in the bright sun.
            drawMesh(mPlane, tx = 0f, ty = -0.55f, tz = sz, rx = -90f, sx = 420f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0x80ED99, unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tex = texSidewalk, tx = s * sidewalkCx, ty = -0.17f, tz = sz, sx = sidewalkW, sy = 0.9f, sz = PhysicsConfig.SEG_LEN, uvRepX = 1.75f, uvRepY = 4.4f, unlit = true)
                drawMesh(mBox, tx = s * (halfW + 0.35f), ty = -0.13f, tz = sz, sx = 0.7f, sy = 0.9f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF5D9E)
            }
        } else if (pictureTheme) {
            // Picture level rails: pink frosting, dark wood, chocolate rock or purple cave rock.
            val railCol = when {
                iceCreamTheme -> 0xFFFF9EC4.toInt()
                bobaTheme -> 0xFF5A3A22.toInt()
                marshTheme -> 0xFF5A3A2A.toInt()
                gingerTheme -> 0xFFFFFFFF.toInt()
                neonTheme -> 0xFF140A32.toInt()
                else -> 0xFF3A2A5A.toInt()
            }
            val glowCol = when {
                iceCreamTheme -> 0xFFFFC2DC.toInt()
                bobaTheme -> 0xFFFFB347.toInt()
                marshTheme -> 0xFFFF6FA8.toInt()
                gingerTheme -> 0xFFFF5A5A.toInt()
                neonTheme -> 0xFF32F5FF.toInt()
                else -> 0xFF8FE8FF.toInt()
            }
            for (s in intArrayOf(-1, 1)) {
                if (gingerTheme) {
                    // Red-and-white candy cane rope rails along the track edge.
                    drawMesh(
                        mCylinder, tex = texCane,
                        tx = s * (halfW + 0.32f), ty = 0.24f, tz = sz,
                        rx = 90f, sx = 0.42f, sy = PhysicsConfig.SEG_LEN, sz = 0.42f,
                        colorHex = railCol, uvRepX = 1f, uvRepY = 6f
                    )
                } else {
                    drawMesh(
                        mCylinder,
                        tx = s * (halfW + 0.32f), ty = 0.18f, tz = sz,
                        rx = 90f, sx = 0.42f, sy = PhysicsConfig.SEG_LEN, sz = 0.42f,
                        colorHex = railCol
                    )
                }
                drawMesh(
                    mBox,
                    tx = s * (halfW - 0.02f), ty = 0.14f, tz = sz,
                    sx = if (neonTheme) 0.15f else 0.10f, sy = 0.10f, sz = PhysicsConfig.SEG_LEN,
                    colorHex = if (neonTheme && s > 0) 0xFFFF4DDA.toInt() else glowCol, unlit = true
                )
            }
            if (iceCreamTheme) {
                val spCols = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(), 0xFF4CC9F0.toInt(), 0xFFB07CFF.toInt(), 0xFFFFFFFF.toInt())
                for (s in intArrayOf(-1, 1)) {
                    for (k in 0 until 6) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 6f) * (k + 0.5f)
                        drawMesh(mBox, tx = s * (halfW + 0.32f), ty = 0.44f, tz = zz, ry = (k * 37f + s * 20f), rz = 28f, sx = 0.34f, sy = 0.09f, sz = 0.12f, colorHex = spCols[(k + if (s > 0) 3 else 0) % spCols.size], unlit = true)
                    }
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

        // Ground beside the track for the newest picture levels.
        if (gingerTheme) {
            // Deep snow banks on both sides of the snowy village road.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 150f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFE8F2FF.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 9.6f, ty = 0.0f, tz = sz, sx = 2.0f, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFD8E8FB.toInt(), unlit = true)
            }
        } else if (neonTheme) {
            // Dark synthwave floor with glowing cyan and magenta grid lines.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 150f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFF120A2C.toInt(), unlit = true)
            val gridCols = intArrayOf(0xFF3BF4FF.toInt(), 0xFFFF4DDA.toInt())
            for (k in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = k * 10.2f, ty = -0.035f, tz = sz, sx = 0.16f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = gridCols[if (k < 0) 0 else 1], unlit = true)
                drawMesh(mBox, tx = k * 14.6f, ty = -0.035f, tz = sz, sx = 0.11f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = gridCols[if (k < 0) 1 else 0], alpha = 0.7f, unlit = true)
                drawMesh(mBox, tx = k * 19.6f, ty = -0.035f, tz = sz, sx = 0.10f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = gridCols[if (k < 0) 0 else 1], alpha = 0.5f, unlit = true)
            }
            for (k in 0 until 4) {
                val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 4f) * (k + 0.5f)
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = s * 14.9f, ty = -0.035f, tz = zz, sx = 9.6f, sy = 0.04f, sz = 0.10f, colorHex = gridCols[(k + if (s > 0) 1 else 0) % 2], alpha = 0.6f, unlit = true)
                }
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
                if (GameCatalog.isNightTheme(engine.activeThemeIndex)) {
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
                val nightTree = GameCatalog.isNightTheme(engine.activeThemeIndex)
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
                // Luminous Faceted Candy Crystals: amber gold, ice cyan, candy pink and violet.
                val c = when (Math.floorMod(sc.variant, 4)) {
                    0 -> 0xFFBD42
                    1 -> 0x5EE8FF
                    2 -> 0xFF6FD8
                    else -> 0xB07CFF
                }
                // Night level: the crystals glow from inside, like the picture.
                if (GameCatalog.isNightTheme(engine.activeThemeIndex)) {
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
                drawMesh(mPlane, tex = signTex[sc.variant % signTex.size], tx = 0f, ty = 6.2f, tz = wz + 0.25f, sx = 4.8f, sy = 1.5f, sz = 1f, colorHex = decorCol(0xFFFFFF), unlit = true)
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
            SceneryKind.FAIRY_LIGHTS -> drawFairyLights(wx, wy, wz, s, sc.variant)
            SceneryKind.SPRINKLE_TREE -> drawSprinkleTree(wx, wy, wz, s, sc.variant)
            SceneryKind.LOLLIPOP_TREE -> drawLollipopTree(wx, wy, wz, s, sc.variant)
            SceneryKind.CANDY_BUILDING -> drawCandyBuilding(wx, wy, wz, s, sc.variant)
            SceneryKind.COTTON_CLOUD -> drawCottonCloud(wx, wy, wz, s, sc.variant)
            SceneryKind.SKYSCRAPER -> drawSkyscraper(wx, wy, wz, s, sc.variant)
            SceneryKind.STREET_LAMP -> drawStreetLamp(wx, wy, wz, s, sc.side)
            SceneryKind.TRAFFIC_LIGHT -> drawTrafficLight(wx, wy, wz, s, sc.side)
            SceneryKind.CITY_PROP -> drawCityProp(wx, wy, wz, s, sc.variant, sc.side)
            SceneryKind.CRITTER_TREE -> drawCritterTree(wx, wy, wz, s, sc.variant)
            SceneryKind.CRITTER -> drawCritter(wx, wy, wz, s, sc.variant)
            SceneryKind.MONORAIL -> drawMonorail(segZ)
            SceneryKind.ICE_CREAM_SUNDAE -> drawIceCreamSundae(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.BALLOON -> drawBalloon(wx, wy, wz, s, sc.variant)
            SceneryKind.CHERRY_DECOR -> drawCherryDecor(wx, wy, wz, s, sc.variant)
            SceneryKind.BOBA_STALL -> drawBobaStall(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.BOBA_CUP -> drawBobaCupBig(wx, wy, wz, s, sc.variant)
            SceneryKind.LANTERN_STRING -> drawLanternString(segZ)
            SceneryKind.MARSHMALLOW_GEYSER -> drawMarshmallowGeyser(wx, wy, wz, s, sc.variant)
            SceneryKind.GRAHAM_ROCK -> drawGrahamRock(wx, wy, wz, s, sc.variant)
            SceneryKind.VOLCANO -> drawVolcano(engine.camPos[0], engine.camPos[2])
            SceneryKind.CRYSTAL_CAVE_WALL -> drawCrystalCaveWall(wx, wy, wz, s, sc.variant)
            SceneryKind.CRYSTAL_CEILING -> drawCrystalCeiling(segZ)
            SceneryKind.GINGER_COTTAGE -> drawGingerCottage(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant, sc.side)
            SceneryKind.SNOW_PINE -> drawSnowPine(wx, wy, wz, s, sc.variant)
            SceneryKind.GIANT_LOLLIPOP -> drawGiantLollipop(wx, wy, wz, s, sc.variant)
            SceneryKind.CANDY_FENCE -> drawCandyFence(wx, wy, wz, s)
            SceneryKind.SNOW_MOUND -> drawSnowMound(wx, wy, wz, s, sc.variant)
            SceneryKind.ARCADE_CABINET -> drawArcadeCabinet(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant, sc.side)
            SceneryKind.NEON_CANE -> drawNeonCane(wx, wy, wz, s, sc.side)
            SceneryKind.WIRE_MOUNTAIN -> drawWireMountain(wx, wy, wz, s, sc.variant)
            SceneryKind.ARCADE_PAD -> drawArcadePad(wx, wy, wz, s, sc.variant)
            SceneryKind.NEON_LOLLIPOP -> drawNeonLollipop(wx, wy, wz, s, sc.variant)
            else -> {}
        }
    }

    /** Tall frosted gingerbread man obstacle with icing trim, gumdrop buttons and a warm glow. */
    private fun drawGingerbreadMan(wx: Float, wz: Float, rotYDeg: Float) {
        val g = nightGlow()
        val body = 0xFFB97A45.toInt()
        val icing = 0xFFFBF8FF.toInt()
        // Legs.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.42f, ty = 0.45f, tz = wz, ry = rotYDeg, rz = k * 18f, sx = 0.42f, sy = 0.70f, sz = 0.38f, colorHex = body)
            drawMesh(mBox, tx = wx + k * 0.52f, ty = 0.34f, tz = wz + 0.30f, ry = rotYDeg, rz = k * 18f, sx = 0.30f, sy = 0.08f, sz = 0.10f, colorHex = icing, unlit = true)
        }
        // Body.
        drawMesh(mSphere, tx = wx, ty = 1.28f, tz = wz, ry = rotYDeg, sx = 0.86f, sy = 1.02f, sz = 0.66f, colorHex = body)
        // Arms.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.88f, ty = 1.62f, tz = wz, ry = rotYDeg, rz = k * 55f, sx = 0.40f, sy = 0.78f, sz = 0.34f, colorHex = body)
            drawMesh(mBox, tx = wx + k * 0.92f, ty = 1.70f, tz = wz + 0.30f, ry = rotYDeg, rz = k * 55f, sx = 0.30f, sy = 0.08f, sz = 0.08f, colorHex = icing, unlit = true)
        }
        // Head.
        drawMesh(mSphere, tx = wx, ty = 2.48f, tz = wz, ry = rotYDeg, sx = 0.68f, sy = 0.68f, sz = 0.62f, colorHex = body)
        // Icing wavy trim on arms and legs.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.24f, ty = 0.78f, tz = wz + 0.28f, sx = 0.10f, sy = 0.10f, sz = 0.08f, colorHex = icing, unlit = true)
            drawMesh(mSphere, tx = wx + k * 0.80f, ty = 1.22f, tz = wz + 0.28f, sx = 0.10f, sy = 0.10f, sz = 0.08f, colorHex = icing, unlit = true)
        }
        // Eyes, smile and gumdrop buttons on the front.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.22f, ty = 2.56f, tz = wz + 0.56f, sx = 0.10f, sy = 0.13f, sz = 0.08f, colorHex = 0xFF2A1408.toInt(), unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = 2.38f, tz = wz + 0.58f, sx = 0.16f, sy = 0.07f, sz = 0.06f, colorHex = 0xFF2A1408.toInt(), unlit = true)
        val btn = intArrayOf(0xFFE62B47.toInt(), 0xFF2E8B57.toInt(), 0xFFFFD166.toInt())
        for (i in 0 until 3) {
            drawMesh(mSphere, tx = wx, ty = (1.55f - i * 0.34f), tz = wz + 0.64f, sx = 0.14f, sy = 0.14f, sz = 0.08f, colorHex = btn[i], unlit = true)
        }
        drawGlow(mSphere, wx, 1.6f, wz, 1.7f, 2.0f, 1.3f, 0xFFFFC66E.toInt(), 0.22f * g)
    }

    private fun drawGummyBear(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int = 0) {
        // Rainbow Candy levels: every gummy bear cycles through the rainbow down the track
        val night = GameCatalog.isNightTheme(engine.activeThemeIndex)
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

    /** Two candy posts with a sagging string of glowing bulbs. */
    private fun drawFairyLights(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFF3A8, 0xFF9ACB, 0x9BE8FF, 0x8CFFB0, 0xC9A6FF)
        val post = 1.7f * s
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + k * post, ty = wy + 0.95f * s, tz = wz, sx = 0.12f * s, sy = 1.9f * s, sz = 0.12f * s, colorHex = 0xFFF6E8.toInt())
        }
        val g = nightGlow()
        for (b in 0 until 5) {
            val u = (b + 0.5f) / 5f
            val sag = 0.55f * sin(u * PI.toFloat())
            val bx = wx + (u * 2f - 1f) * post
            val by = wy + (1.86f - sag) * s
            val col = cols[(variant + b) % cols.size]
            // Glow first, then the bright bulb and its white shine.
            drawGlow(mSphere, bx, by, wz, (0.40f + 0.35f * g) * s, (0.42f + 0.35f * g) * s, (0.40f + 0.35f * g) * s, col, 0.24f + 0.24f * g)
            if (g > 0.02f) {
                drawGlow(mSphere, bx, by, wz, (0.80f + 0.45f * g) * s, (0.82f + 0.45f * g) * s, (0.80f + 0.45f * g) * s, col, 0.15f * g)
            }
            drawMesh(mSphere, tx = bx, ty = by, tz = wz, sx = (0.17f + 0.04f * g) * s, sy = (0.20f + 0.04f * g) * s, sz = (0.17f + 0.04f * g) * s, colorHex = 0xFFFFFF, unlit = true)
            drawMesh(mSphere, tx = bx, ty = by + 0.08f * s, tz = wz + 0.10f * s, sx = 0.08f * s, sy = 0.12f * s, sz = 0.08f * s, colorHex = 0xFFFFFF, alpha = 0.85f, unlit = true)
        }
    }

    /** A frosted cone tree dotted with bright sprinkles. */
    private fun drawSprinkleTree(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val crownCols = intArrayOf(0xFFFFF3FA.toInt(), 0xFFFFD6EC.toInt(), 0xFFE6D4FF.toInt(), 0xFFFFE6C8.toInt())
        val crown = crownCols[Math.floorMod(variant, crownCols.size)]
        val sp = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFD84D.toInt(), 0x5CE1E6, 0x8CFFB0, 0xB07CFF)
        drawMesh(mCylinder, tx = wx, ty = wy + 0.55f * s, tz = wz, sx = 0.24f * s, sy = 1.1f * s, sz = 0.24f * s, colorHex = 0xFFD3AE.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 2.35f * s, tz = wz, sx = 1.25f * s, sy = 2.9f * s, sz = 1.25f * s, colorHex = crown)
        drawMesh(mSphere, tx = wx, ty = wy + 3.25f * s, tz = wz, sx = 0.9f * s, sy = 0.55f * s, sz = 0.9f * s, colorHex = crown)
        for (k in 0 until 8) {
            val a = k * 2.1f
            val h = 1.0f + (k % 4) * 0.55f
            val rad = 1.25f * (1f - (h - 0.9f) / 2.9f) * s
            drawMesh(
                mSphere, tx = wx + cos(a) * rad, ty = wy + h * s, tz = wz + sin(a) * rad,
                sx = 0.13f * s, sy = 0.09f * s, sz = 0.13f * s,
                colorHex = sp[k % sp.size], unlit = true
            )
        }
    }

    /** A swirl lollipop tree on a white stick, as on Sugar Boulevard. */
    private fun drawLollipopTree(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 1.9f * s, tz = wz, sx = 0.18f * s, sy = 3.8f * s, sz = 0.18f * s, colorHex = 0xFFFBF7)
        val headTex = when (Math.floorMod(variant, 3)) {
            0 -> texLolliRed
            1 -> texLolliGreen
            else -> texLolliBlue
        }
        drawMesh(mCylinder, tex = headTex, tx = wx, ty = wy + 4.0f * s, tz = wz, rx = 90f, sx = 1.45f * s, sy = 0.46f * s, sz = 1.45f * s)
    }

    /** A pastel wafer building with a whipped-cream cone roof and a cherry on top. */
    private fun drawCandyBuilding(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val w: Float
        val h: Float
        val col: Int
        when (Math.floorMod(variant, 5)) {
            0 -> { w = 3.6f; h = 6.0f; col = 0xFFB3C6 }
            1 -> { w = 4.2f; h = 7.8f; col = 0xBDE0FE }
            2 -> { w = 3.4f; h = 5.4f; col = 0xFFC8DD }
            3 -> { w = 4.6f; h = 9.2f; col = 0xCDB4DB }
            else -> { w = 3.8f; h = 8.0f; col = 0xFFD166 }
        }
        val ws = w * s
        val hs = h * s
        val frontZ = wz + ws * 0.5f + 0.03f
        drawMesh(mBox, tx = wx, ty = wy + hs * 0.5f, tz = wz, sx = ws, sy = hs, sz = ws, colorHex = col)
        drawMesh(mBox, tex = texWafer, tx = wx, ty = wy + hs * 0.56f, tz = frontZ, sx = ws * 0.72f, sy = hs * 0.6f, sz = 0.06f, uvRepX = 1.4f, uvRepY = 2.6f)
        drawMesh(mBox, tx = wx, ty = wy + 0.7f * s, tz = frontZ + 0.02f, sx = 0.72f * s, sy = 1.4f * s, sz = 0.08f, colorHex = 0x6B3B22)
        drawMesh(mBox, tx = wx - ws * 0.3f, ty = wy + hs * 0.55f, tz = frontZ + 0.04f, sx = 0.62f * s, sy = 0.72f * s, sz = 0.06f, colorHex = 0xFFF3B0, unlit = true)
        drawMesh(mBox, tx = wx + ws * 0.3f, ty = wy + hs * 0.55f, tz = frontZ + 0.04f, sx = 0.62f * s, sy = 0.72f * s, sz = 0.06f, colorHex = 0xFFF3B0, unlit = true)
        drawMesh(mCone, tx = wx, ty = wy + hs + 1.1f * s, tz = wz, ry = 45f, sx = ws * 0.78f, sy = 2.2f * s, sz = ws * 0.78f, colorHex = 0xFFFBF8)
        drawMesh(mSphere, tx = wx, ty = wy + hs + 2.35f * s, tz = wz, sx = 0.46f * s, sy = 0.46f * s, sz = 0.46f * s, colorHex = 0xFF1E56)
    }

    /** A cotton candy cloud that floats beside Sugar Boulevard. */
    private fun drawCottonCloud(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val col = if (variant % 2 == 0) 0xFFFFFF else 0xFFE0F0
        val y = wy + sin(engine.t * 0.9f + wz * 0.15f) * 0.45f
        drawMesh(mSphere, tx = wx, ty = y, tz = wz, sx = 1.7f * s, sy = 1.5f * s, sz = 1.6f * s, colorHex = col, alpha = 0.96f, unlit = true)
        drawMesh(mSphere, tx = wx - 1.5f * s, ty = y - 0.25f * s, tz = wz, sx = 1.15f * s, sy = 1.05f * s, sz = 1.1f * s, colorHex = col, alpha = 0.96f, unlit = true)
        drawMesh(mSphere, tx = wx + 1.5f * s, ty = y - 0.2f * s, tz = wz, sx = 1.25f * s, sy = 1.1f * s, sz = 1.2f * s, colorHex = col, alpha = 0.96f, unlit = true)
        drawMesh(mSphere, tx = wx + 0.7f * s, ty = y + 0.8f * s, tz = wz, sx = 1.05f * s, sy = 0.95f * s, sz = 1.0f * s, colorHex = col, alpha = 0.96f, unlit = true)
        drawMesh(mSphere, tx = wx - 0.7f * s, ty = y + 0.7f * s, tz = wz, sx = 1.0f * s, sy = 0.9f * s, sz = 0.95f * s, colorHex = col, alpha = 0.96f, unlit = true)
    }

    /** One tower of the Sugar Metropolis skyline; variant picks the style. */
    private fun drawSkyscraper(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val seed = Math.floorMod(Math.round(wx * 13f) * 31 + Math.round(wz * 7f) * 17 + variant * 5, 997)
        val h = (15f + (seed % 9)) * s
        val w = (5.0f + (seed / 9 % 3) * 0.7f) * s
        val inner = if (wx < 0f) 1f else -1f
        when (Math.floorMod(variant, 4)) {
            0 -> {
                // Wafer-bar high-rise with glowing floors, frosting crown, spire and a neon billboard.
                drawMesh(mBox, tx = wx, ty = wy + h * 0.5f, tz = wz, sx = w, sy = h, sz = w, colorHex = 0xC96A3B)
                for (row in 0 until 4) {
                    drawMesh(mBox, tx = wx, ty = wy + h * (0.2f + row * 0.19f), tz = wz, sx = w + 0.04f, sy = h * 0.055f, sz = w + 0.04f, colorHex = if (row % 2 == 0) 0xFFF3B0 else 0x6F3216, unlit = row % 2 == 0)
                }
                drawMesh(mBox, tx = wx, ty = wy + h + 0.4f * s, tz = wz, sx = w + 0.4f * s, sy = 0.8f * s, sz = w + 0.4f * s, colorHex = 0xFFF0F6)
                if (GameCatalog.isCritterCity(engine.activeThemeIndex)) {
                    // Critter city: giant candy-striped cat ears on the roof instead of a spire.
                    for (ez in intArrayOf(-1, 1)) {
                        drawMesh(mCone, tex = texCane, tx = wx, ty = wy + h + 2.0f * s, tz = wz + ez * w * 0.28f, sx = 1.2f * s, sy = 2.9f * s, sz = 1.2f * s, uvRepX = 1f, uvRepY = 2f)
                    }
                } else {
                    drawMesh(mCylinder, tex = texCane, tx = wx, ty = wy + h + 2.8f * s, tz = wz, sx = 0.22f * s, sy = 4.5f * s, sz = 0.22f * s)
                }
                val bx = wx + inner * (w * 0.5f + 0.3f * s)
                val accents = intArrayOf(0xFF70A6, 0x4CC9F0, 0xFFD166, 0x06D6A0)
                drawMesh(mBox, tx = bx, ty = wy + h * 0.58f, tz = wz, sx = 0.34f * s, sy = 2.4f * s, sz = 4.4f * s, colorHex = 0x2B0938)
                drawMesh(mBox, tx = bx + inner * 0.19f * s, ty = wy + h * 0.58f + 0.45f * s, tz = wz, sx = 0.08f * s, sy = 0.55f * s, sz = 3.5f * s, colorHex = accents[seed % accents.size], unlit = true)
                drawMesh(mBox, tx = bx + inner * 0.19f * s, ty = wy + h * 0.58f - 0.45f * s, tz = wz, sx = 0.08f * s, sy = 0.55f * s, sz = 2.6f * s, colorHex = accents[(seed + 1) % accents.size], unlit = true)
            }
            1 -> {
                // Stacked macaron and layer-cake tower with whipped cream balcony rings.
                val tierCols = intArrayOf(0xD90429, 0x8338EC, 0x0096C7)
                var currentY = wy
                for (t in 0 until 3) {
                    val k = 1f - t * 0.2f
                    val tH = (h / 3f) * (if (t == 0) 1.2f else 0.9f)
                    val tr = w * 0.58f * k
                    drawMesh(mCylinder, tx = wx, ty = currentY + tH * 0.5f, tz = wz, sx = tr, sy = tH, sz = tr, colorHex = tierCols[t % tierCols.size])
                    drawMesh(mTorusFull, tx = wx, ty = currentY + tH, tz = wz, rx = 90f, sx = tr * 1.06f, sy = tr * 1.06f, sz = tr * 1.5f, colorHex = 0xFFFBF8)
                    currentY += tH
                }
                if (GameCatalog.isCritterCity(engine.activeThemeIndex)) {
                    // Critter city: a giant golden gummy bear statue crowns the layer-cake tower.
                    drawMesh(mSphere, tx = wx, ty = currentY + 1.3f * s, tz = wz, sx = 1.5f * s, sy = 1.4f * s, sz = 1.5f * s, colorHex = 0xFFBE0B)
                    for (ez in intArrayOf(-1, 1)) {
                        drawMesh(mSphere, tx = wx, ty = currentY + 2.55f * s, tz = wz + ez * 0.95f * s, sx = 0.62f * s, sy = 0.62f * s, sz = 0.62f * s, colorHex = 0xFFBE0B)
                    }
                    drawMesh(mSphere, tx = wx, ty = currentY + 1.05f * s, tz = wz + 0.62f * s, sx = 0.55f * s, sy = 0.42f * s, sz = 0.5f * s, colorHex = 0xFFE08A)
                } else {
                    drawMesh(mCone, tx = wx, ty = currentY + 1.1f * s, tz = wz, sx = w * 0.26f, sy = 2.2f * s, sz = w * 0.26f, colorHex = 0xFFFBF8)
                }
            }
            2 -> {
                // Soda-pop glass tower with a glowing jelly core.
                val jelloCols = intArrayOf(0x4CC9F0, 0xF72585, 0x7209B7, 0x06D6A0)
                val col = jelloCols[seed % jelloCols.size]
                drawMesh(mBox, tx = wx, ty = wy + h * 0.5f, tz = wz, sx = w * 0.72f, sy = h * 0.96f, sz = w * 0.72f, colorHex = 0xE8FBFF, alpha = 0.9f, unlit = true)
                drawMesh(mBox, tx = wx, ty = wy + h * 0.5f, tz = wz, sx = w, sy = h, sz = w, colorHex = col, alpha = 0.42f, unlit = true)
                drawMesh(mBox, tx = wx, ty = wy + h + 0.25f * s, tz = wz, sx = w * 0.9f, sy = 0.5f * s, sz = w * 0.9f, colorHex = 0xFFF0F6)
            }
            else -> {
                // Art-deco peppermint tower with a spinning swirl lollipop sign on the roof.
                drawMesh(mBox, tx = wx, ty = wy + h * 0.5f, tz = wz, sx = w, sy = h, sz = w, colorHex = 0x8338EC)
                for (row in 0 until 4) {
                    drawMesh(mBox, tx = wx, ty = wy + h * (0.2f + row * 0.19f), tz = wz, sx = w + 0.04f, sy = h * 0.05f, sz = w + 0.04f, colorHex = 0xFFBE0B, unlit = true)
                }
                drawMesh(mBox, tx = wx, ty = wy + h + 1.1f * s, tz = wz, sx = w * 0.65f, sy = 2.2f * s, sz = w * 0.65f, colorHex = 0xFF70A6)
                val signTex = when (seed % 3) {
                    0 -> texLolliRed
                    1 -> texLolliGreen
                    else -> texLolliBlue
                }
                val spin = (engine.t * 90f + seed * 17f) % 360f
                drawMesh(mCylinder, tex = signTex, tx = wx, ty = wy + h + 4.3f * s, tz = wz + 0.25f * s, rx = 90f, ry = spin, sx = 2.3f * s, sy = 0.5f * s, sz = 2.3f * s)
            }
        }
    }

    /** How strong extra night glow is: 0 by day, 1 at deep night and on fixed night levels. */
    private fun nightGlow(): Float = if (cycleActive) cycleNight else 1f

    /** Soft see-through glow. It does not write depth, so it never hides props behind it. */
    private fun drawGlow(mesh: GpuMesh, tx: Float, ty: Float, tz: Float, sx: Float, sy: Float, sz: Float, colorHex: Int, alpha: Float) {
        if (alpha <= 0.01f) return
        GLES30.glDepthMask(false)
        drawMesh(mesh, tx = tx, ty = ty, tz = tz, sx = sx, sy = sy, sz = sz, colorHex = colorHex, alpha = alpha, unlit = true)
        GLES30.glDepthMask(true)
    }

    /** A warm pool of light on the road under a lamp or lantern. */
    private fun drawLightPool(x: Float, z: Float, rx: Float, rz: Float, alpha: Float, colorHex: Int) {
        if (alpha <= 0.01f) return
        GLES30.glDepthMask(false)
        drawMesh(mCylinder, tx = x, ty = 0.07f, tz = z, sx = rx, sy = 0.02f, sz = rz, colorHex = colorHex, alpha = alpha, unlit = true)
        GLES30.glDepthMask(true)
    }

    /** A candy cane street lamp with a warm glowing gumdrop bulb that shines brighter at night. */
    private fun drawStreetLamp(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        val dir = if (side < 0) -1f else 1f
        val g = nightGlow()
        drawMesh(mCylinder, tex = texCane, tx = wx, ty = wy + 2.6f * s, tz = wz, sx = 0.16f * s, sy = 5.2f * s, sz = 0.16f * s, uvRepX = 1f, uvRepY = 4f)
        drawMesh(mBox, tx = wx - dir * 0.55f * s, ty = wy + 5.1f * s, tz = wz, sx = 1.3f * s, sy = 0.14f * s, sz = 0.14f * s, colorHex = 0xFFFBF8)
        val bx = wx - dir * 1.1f * s
        val by = wy + 4.85f * s
        drawMesh(mSphere, tx = bx, ty = by, tz = wz, sx = (0.34f + 0.10f * g) * s, sy = (0.38f + 0.10f * g) * s, sz = (0.34f + 0.10f * g) * s, colorHex = 0xFFFFF6C8.toInt(), unlit = true)
        drawGlow(mSphere, bx, by, wz, (0.85f + 0.45f * g) * s, (0.85f + 0.45f * g) * s, (0.85f + 0.45f * g) * s, 0xFFB703, 0.22f + 0.24f * g)
        if (g > 0.02f) {
            drawGlow(mSphere, bx, by, wz, (1.5f + 1.0f * g) * s, (1.5f + 1.0f * g) * s, (1.5f + 1.0f * g) * s, 0xFFD166, 0.20f * g)
            drawLightPool(side * 6.2f, wz, 5.2f, 5.6f, 0.26f * g, 0xFFFFD08A.toInt())
        }
        if (GameCatalog.isCritterCity(engine.activeThemeIndex)) {
            // Critter city: bunny ear shades on the street lamp.
            for (ez in intArrayOf(-1, 1)) {
                drawMesh(mCone, tx = wx - dir * 1.1f * s, ty = wy + 5.28f * s, tz = wz + ez * 0.2f * s, sx = 0.2f * s, sy = 0.5f * s, sz = 0.2f * s, colorHex = 0xFF70A6)
            }
        }
    }

    /** A lollipop traffic light; the active gumdrop bulb cycles red, yellow, green. */
    private fun drawTrafficLight(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        val dir = if (side < 0) -1f else 1f
        val bx = wx - dir * 0.36f * s
        drawMesh(mCylinder, tx = wx, ty = wy + 2.4f * s, tz = wz, sx = 0.16f * s, sy = 4.8f * s, sz = 0.16f * s, colorHex = 0x4A2312)
        drawMesh(mBox, tx = bx, ty = wy + 4.3f * s, tz = wz, sx = 0.62f * s, sy = 1.6f * s, sz = 0.62f * s, colorHex = 0x2B0938)
        if (GameCatalog.isCritterCity(engine.activeThemeIndex)) {
            // Critter city: little bear ears on the traffic light housing.
            for (ez in intArrayOf(-1, 1)) {
                drawMesh(mSphere, tx = bx, ty = wy + 5.18f * s, tz = wz + ez * 0.2f * s, sx = 0.24f * s, sy = 0.24f * s, sz = 0.24f * s, colorHex = 0xFF70A6)
            }
        }
        val cols = intArrayOf(0xFF2A6D, 0xFFD166, 0x06D6A0)
        val active = Math.floorMod((engine.t * 0.8f).toInt(), 3)
        val g = nightGlow()
        for (idx in 0 until 3) {
            val on = idx == active
            drawMesh(mSphere, tx = bx, ty = wy + (4.75f - idx * 0.45f) * s, tz = wz + 0.32f * s, sx = (if (on) 0.24f else 0.20f) * s, sy = (if (on) 0.24f else 0.20f) * s, sz = (if (on) 0.24f else 0.20f) * s, colorHex = cols[idx], alpha = if (on) 1f else 0.3f, unlit = on)
            if (on) {
                val hy = wy + (4.75f - idx * 0.45f) * s
                drawGlow(mSphere, bx, hy, wz + 0.34f * s, (0.55f + 0.35f * g) * s, (0.55f + 0.35f * g) * s, (0.55f + 0.35f * g) * s, cols[idx], 0.28f + 0.26f * g)
                if (g > 0.02f) {
                    drawGlow(mSphere, bx, hy, wz + 0.34f * s, (0.9f + 0.6f * g) * s, (0.9f + 0.6f * g) * s, (0.9f + 0.6f * g) * s, cols[idx], 0.24f * g)
                    drawLightPool(side * 5.6f, wz, 4.6f, 5.2f, 0.20f * g, cols[idx])
                }
            }
        }
    }

    /** Sugar Metropolis street prop: 0 is a candy striped hydrant, 1 is a marshmallow bus stop. */
    private fun drawCityProp(wx: Float, wy: Float, wz: Float, s: Float, variant: Int, side: Int) {
        val dir = if (side < 0) -1f else 1f
        if (variant % 2 == 0) {
            drawMesh(mCylinder, tex = texCane, tx = wx, ty = wy + 0.42f * s, tz = wz, sx = 0.24f * s, sy = 0.85f * s, sz = 0.24f * s, uvRepX = 1f, uvRepY = 2f)
            drawMesh(mSphere, tx = wx, ty = wy + 0.86f * s, tz = wz, sx = 0.26f * s, sy = 0.24f * s, sz = 0.26f * s, colorHex = 0xFFD166)
            for (k in intArrayOf(-1, 1)) {
                drawMesh(mSphere, tx = wx + k * 0.28f * s, ty = wy + 0.5f * s, tz = wz, sx = 0.16f * s, sy = 0.16f * s, sz = 0.16f * s, colorHex = 0xFFD166)
            }
        } else {
            drawMesh(mBox, tx = wx + dir * 0.6f * s, ty = wy + 1.3f * s, tz = wz, sx = 0.22f * s, sy = 2.6f * s, sz = 3.2f * s, colorHex = 0x4CC9F0, alpha = 0.55f)
            drawMesh(mBox, tx = wx + dir * 0.1f * s, ty = wy + 2.65f * s, tz = wz, sx = 1.6f * s, sy = 0.3f * s, sz = 3.5f * s, colorHex = 0xFF70A6)
            drawMesh(mBox, tx = wx + dir * 0.25f * s, ty = wy + 0.25f * s, tz = wz, sx = 0.65f * s, sy = 0.45f * s, sz = 2.4f * s, colorHex = 0xFFFBF8)
        }
    }

    /** Candy Critter Kingdom street tree: wafer trunk, pastel cotton-candy puffs and a lollipop fruit. */
    private fun drawCritterTree(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val puffCols = intArrayOf(0xFF85A1, 0x72EFDD, 0xFFBE0B, 0xC77DFF)
        val col = puffCols[Math.floorMod(variant, puffCols.size)]
        drawMesh(mCylinder, tex = texWafer, tx = wx, ty = wy + 1.15f * s, tz = wz, sx = 0.4f * s, sy = 2.3f * s, sz = 0.4f * s, uvRepX = 1f, uvRepY = 2f)
        drawMesh(mSphere, tx = wx, ty = wy + 2.95f * s, tz = wz, sx = 1.28f * s, sy = 1.18f * s, sz = 1.28f * s, colorHex = col)
        drawMesh(mSphere, tx = wx + 0.35f * s, ty = wy + 3.85f * s, tz = wz + 0.15f * s, sx = 0.86f * s, sy = 0.82f * s, sz = 0.86f * s, colorHex = col)
        drawMesh(mSphere, tx = wx - 0.85f * s, ty = wy + 2.55f * s, tz = wz - 0.1f * s, sx = 0.7f * s, sy = 0.68f * s, sz = 0.7f * s, colorHex = col)
        val lolli = when (Math.floorMod(variant, 3)) {
            0 -> texLolliRed
            1 -> texLolliGreen
            else -> texLolliBlue
        }
        drawMesh(mCylinder, tex = lolli, tx = wx + 0.95f * s, ty = wy + 3.35f * s, tz = wz + 0.55f * s, rx = 90f, sx = 0.44f * s, sy = 0.16f * s, sz = 0.44f * s)
    }

    /** Hopping sidewalk gummy critter: a mint frog with big eyes or a pink bunny with tall ears. */
    private fun drawCritter(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val hop = abs(sin(engine.t * 3.4f + wz * 0.35f)) * 0.42f * s
        val y = wy + hop
        val frog = variant % 2 == 0
        val col = if (frog) 0x06D6A0 else 0xFF9ECD
        drawMesh(mSphere, tx = wx, ty = y + 0.62f * s, tz = wz, sx = 0.64f * s, sy = 0.62f * s, sz = 0.58f * s, colorHex = col)
        drawMesh(mSphere, tx = wx - 0.2f * s, ty = y + 1.05f * s, tz = wz + 0.34f * s, sx = 0.19f * s, sy = 0.19f * s, sz = 0.19f * s, colorHex = 0xFFFFFF)
        drawMesh(mSphere, tx = wx + 0.2f * s, ty = y + 1.05f * s, tz = wz + 0.34f * s, sx = 0.19f * s, sy = 0.19f * s, sz = 0.19f * s, colorHex = 0xFFFFFF)
        drawMesh(mSphere, tx = wx - 0.2f * s, ty = y + 1.06f * s, tz = wz + 0.49f * s, sx = 0.09f * s, sy = 0.09f * s, sz = 0.09f * s, colorHex = 0x1F1118)
        drawMesh(mSphere, tx = wx + 0.2f * s, ty = y + 1.06f * s, tz = wz + 0.49f * s, sx = 0.09f * s, sy = 0.09f * s, sz = 0.09f * s, colorHex = 0x1F1118)
        if (!frog) {
            for (ex in intArrayOf(-1, 1)) {
                drawMesh(mCylinder, tx = wx + ex * 0.22f * s, ty = y + 1.48f * s, tz = wz, sx = 0.13f * s, sy = 0.72f * s, sz = 0.13f * s, colorHex = col)
            }
        }
        // Small feet on the sidewalk.
        drawMesh(mSphere, tx = wx - 0.32f * s, ty = wy + 0.2f * s, tz = wz + 0.5f * s, sx = 0.3f * s, sy = 0.22f * s, sz = 0.38f * s, colorHex = col)
        drawMesh(mSphere, tx = wx + 0.32f * s, ty = wy + 0.2f * s, tz = wz + 0.5f * s, sx = 0.3f * s, sy = 0.22f * s, sz = 0.38f * s, colorHex = col)
    }

    /** Elevated candy monorail bridge with wafer pillars and a gliding pink-and-cyan gummy train. */
    private fun drawMonorail(segZ: Float) {
        val wz = segZ
        val beamY = 11.2f
        drawMesh(mBox, tx = 0f, ty = beamY, tz = wz, sx = 46f, sy = 1.4f, sz = 2.4f, colorHex = 0xFFF0F6)
        drawMesh(mBox, tex = texCane, tx = 0f, ty = beamY, tz = wz, sx = 46.2f, sy = 0.42f, sz = 2.55f, uvRepX = 12f, uvRepY = 1f)
        for (px in intArrayOf(-11, 11)) {
            drawMesh(mCylinder, tex = texWafer, tx = px.toFloat(), ty = beamY * 0.5f, tz = wz, sx = 0.95f, sy = beamY, sz = 0.95f, uvRepX = 1f, uvRepY = 4f)
        }
        val shift = sin(engine.t * 0.55f) * 16f
        for (c in 0 until 4) {
            val carX = shift + c * 4.9f - 7.35f
            val col = if (c % 2 == 0) 0xFF2A7A else 0x4CC9F0
            drawMesh(mBox, tx = carX, ty = beamY + 1.7f, tz = wz, sx = 4.4f, sy = 1.65f, sz = 1.9f, colorHex = col)
            drawMesh(mBox, tx = carX, ty = beamY + 1.9f, tz = wz + 0.2f, sx = 3.5f, sy = 0.62f, sz = 1.98f, colorHex = 0xFFF3B0, unlit = true)
        }
    }

    private fun drawObstacle(o: ObstacleObj, segZ: Float) {
        val wx = o.x; val wz = segZ + o.z
        when (o.kind) {
            ObstacleKind.DONUT -> {
                // Iconic Frosted Sprinkle Donut Arch on the track
                drawMesh(mTorusHalf, tex = texDonutGlaze, tx = wx, ty = 0.05f, tz = wz, ry = o.rotY * 57.3f, sx = 1.45f, sy = 1.45f, sz = 2.8f, uvRepX = 2f, uvRepY = 1f)
            }
            ObstacleKind.PEPPERMINT -> {
                if (engine.activeThemeIndex == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
                    // Glowing crystal disc.
                    drawMesh(mCylinder, tx = wx, ty = 1.45f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.45f, sy = 0.48f, sz = 1.45f, colorHex = 0xFF8FE8FF.toInt())
                    drawMesh(mCylinder, tx = wx, ty = 1.45f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.0f, sy = 0.52f, sz = 1.0f, colorHex = 0xFFC7A6FF.toInt())
                } else if (engine.activeThemeIndex == GameCatalog.NEON_ARCADE_THEME_INDEX) {
                    // Glowing neon ring disc.
                    val g = nightGlow()
                    drawMesh(mTorusFull, tx = wx, ty = 1.45f, tz = wz, rz = o.rotY * 57.3f, sx = 1.25f, sy = 1.25f, sz = 1.25f, colorHex = 0xFF3BF4FF.toInt(), unlit = true)
                    drawMesh(mTorusFull, tx = wx, ty = 1.45f, tz = wz, rz = o.rotY * 57.3f, sx = 0.78f, sy = 0.78f, sz = 0.78f, colorHex = 0xFFFF4DDA.toInt(), unlit = true)
                    drawMesh(mSphere, tx = wx, ty = 1.45f, tz = wz, sx = 0.36f, sy = 0.36f, sz = 0.36f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                    drawGlow(mSphere, wx, 1.45f, wz, 1.7f, 1.7f, 1.2f, 0xFF3BF4FF.toInt(), 0.32f * g)
                    drawGlow(mSphere, wx, 1.45f, wz, 2.5f, 2.5f, 1.4f, 0xFFFF4DDA.toInt(), 0.16f * g)
                    drawLightPool((if (wx < 0f) -1f else 1f) * 5.8f, wz, 3.8f, 4.4f, 0.16f * g, 0xFF3BF4FF.toInt())
                } else {
                    // Swirled Red-and-White Peppermint Candy Disc standing vertically
                    drawMesh(mCylinder, tex = texPeppermint, tx = wx, ty = 1.45f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.45f, sy = 0.48f, sz = 1.45f)
                }
            }
            ObstacleKind.GUMMY_BEAR -> {
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.GINGERBREAD_THEME_INDEX) {
                    drawGingerbreadMan(wx, wz, o.rotY * 57.3f)
                } else {
                    drawGummyBear(wx, 0f, wz, 1.05f, o.rotY * 57.3f)
                }
            }
            ObstacleKind.CARAMEL_CUBE -> {
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.MARSHMALLOW_THEME_INDEX) {                } else if (ti == GameCatalog.MARSHMALLOW_THEME_INDEX) {
                    // Graham cracker slab.
                    drawMesh(mBox, tex = texWafer, tx = wx, ty = 0.62f, tz = wz, ry = o.rotY * 57.3f, sx = 1.05f, sy = 1.05f, sz = 1.05f, colorHex = 0xFFE0B070.toInt(), uvRepX = 1.5f, uvRepY = 1.5f)
                    drawMesh(mBox, tx = wx, ty = 1.18f, tz = wz, ry = o.rotY * 57.3f, sx = 1.12f, sy = 0.2f, sz = 1.12f, colorHex = 0xFFC89050.toInt())
                } else if (ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
                    // Glowing gem block.
                    drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, ry = o.rotY * 57.3f, sx = 1.05f, sy = 1.05f, sz = 1.05f, colorHex = 0xFF8FE8FF.toInt())
                    drawMesh(mBox, tx = wx, ty = 1.2f, tz = wz, ry = o.rotY * 57.3f, sx = 1.12f, sy = 0.22f, sz = 1.12f, colorHex = 0xFFC7A6FF.toInt())
                } else {
                    drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, ry = o.rotY * 57.3f, sx = 1.05f, sy = 1.05f, sz = 1.05f, colorHex = 0xC8792B)
                    drawMesh(mBox, tx = wx, ty = 1.2f, tz = wz, ry = o.rotY * 57.3f, sx = 1.12f, sy = 0.22f, sz = 1.12f, colorHex = 0xF2C14E)
                }
            }
            ObstacleKind.MARSHMALLOW -> {
                if (engine.activeThemeIndex == GameCatalog.MARSHMALLOW_THEME_INDEX) {
                    // White marshmallow cube with a soft pink base.
                    drawMesh(mBox, tx = wx, ty = 0.52f, tz = wz, ry = o.rotY * 57.3f, sx = 1.45f, sy = 0.95f, sz = 1.45f, colorHex = 0xFFFFFBF8.toInt())
                    drawMesh(mBox, tx = wx, ty = 0.12f, tz = wz, ry = o.rotY * 57.3f, sx = 1.5f, sy = 0.22f, sz = 1.5f, colorHex = 0xFFFFD6E8.toInt())
                } else {
                    drawMesh(mSphere, tx = wx, ty = 0.7f, tz = wz, sx = 1.0f, sy = 0.7f, sz = 1.0f, colorHex = 0xFFF8FA)
                    drawMesh(mSphere, tx = wx, ty = 0.18f, tz = wz, sx = 0.72f, sy = 0.22f, sz = 0.72f, colorHex = 0xFFD6E8)
                }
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
                val fenceTi = engine.activeThemeIndex
                if (fenceTi == GameCatalog.GINGERBREAD_THEME_INDEX) {                } else if (engine.activeThemeIndex == GameCatalog.GINGERBREAD_THEME_INDEX) {
                    // Candy cane fence: jump over the striped rails and snow caps.
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tex = texCane, tx = wx + s * 1.5f, ty = 0.9f, tz = wz, sx = 0.24f, sy = 1.85f, sz = 0.24f, uvRepX = 1f, uvRepY = 3f)
                        drawMesh(mSphere, tx = wx + s * 1.5f, ty = 1.88f, tz = wz, sx = 0.26f, sy = 0.20f, sz = 0.26f, colorHex = 0xFFF8FBFF.toInt(), unlit = true)
                    }
                    drawMesh(mBox, tex = texCane, tx = wx, ty = 0.62f, tz = wz, sx = 3.3f, sy = 0.20f, sz = 0.18f, uvRepX = 4f, uvRepY = 1f)
                    drawMesh(mBox, tex = texCane, tx = wx, ty = 1.20f, tz = wz, sx = 3.3f, sy = 0.20f, sz = 0.18f, uvRepX = 4f, uvRepY = 1f)
                    drawMesh(mBox, tx = wx, ty = 1.33f, tz = wz, sx = 3.2f, sy = 0.07f, sz = 0.20f, colorHex = 0xFFF8FBFF.toInt(), unlit = true)
                } else if (engine.activeThemeIndex == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
                    // Crystal fence: glowing crystal posts and bars.
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCrystal, tx = wx + s * 1.5f, ty = 0.9f, tz = wz, sx = 0.42f, sy = 1.8f, sz = 0.42f, colorHex = 0xFF8FE8FF.toInt())
                    }
                    drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, sx = 3.3f, sy = 0.2f, sz = 0.16f, colorHex = 0xFFC7A6FF.toInt())
                    drawMesh(mBox, tx = wx, ty = 1.2f, tz = wz, sx = 3.3f, sy = 0.2f, sz = 0.16f, colorHex = 0xFFFF8FD8.toInt())
                } else {
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mBox, tex = texCane, tx = wx + s * 1.5f, ty = 0.85f, tz = wz, sx = 0.22f, sy = 1.75f, sz = 0.22f)
                    }
                    drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, sx = 3.3f, sy = 0.2f, sz = 0.16f, colorRgb = engine.hurdleRgb)
                    drawMesh(mBox, tx = wx, ty = 1.2f, tz = wz, sx = 3.3f, sy = 0.2f, sz = 0.16f, colorRgb = engine.hurdleRgb)
                }
            }
            ObstacleKind.MACARON -> {
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.GINGERBREAD_THEME_INDEX) {
                    // Big round snowball with soft snow puffs.
                    drawMesh(mSphere, tx = wx, ty = 0.82f, tz = wz, sx = 1.05f, sy = 1.02f, sz = 1.05f, colorHex = 0xFFF4FAFF.toInt())
                    drawMesh(mSphere, tx = wx - 0.30f, ty = 1.12f, tz = wz + 0.42f, sx = 0.62f, sy = 0.55f, sz = 0.55f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.75f, unlit = true)
                    drawMesh(mSphere, tx = wx, ty = 0.12f, tz = wz, sx = 1.22f, sy = 0.22f, sz = 1.12f, colorHex = 0xFFD6E6FA.toInt())
                } else if (ti == GameCatalog.NEON_ARCADE_THEME_INDEX) {
                    // Glowing arcade dome with a neon rim.
                    val c = if (Math.floorMod(o.variant, 2) == 0) 0xFF4D9DFF.toInt() else 0xFFFF5CC8.toInt()
                    val g = nightGlow()
                    drawMesh(mCylinder, tx = wx, ty = 0.18f, tz = wz, sx = 1.25f, sy = 0.36f, sz = 1.25f, colorHex = 0xFF1B0E3A.toInt())
                    drawMesh(mTorusFull, tx = wx, ty = 0.42f, tz = wz, sx = 1.02f, sy = 1.02f, sz = 0.72f, colorHex = c, unlit = true)
                    drawMesh(mSphere, tx = wx, ty = 0.62f, tz = wz, sx = 0.92f, sy = 0.72f, sz = 0.92f, colorHex = c, unlit = true)
                    drawMesh(mSphere, tx = wx - 0.28f, ty = 0.92f, tz = wz + 0.30f, sx = 0.36f, sy = 0.22f, sz = 0.30f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.7f, unlit = true)
                    drawGlow(mSphere, wx, 0.75f, wz, 1.6f, 1.3f, 1.4f, c, 0.30f * g)
                    drawLightPool((if (wx < 0f) -1f else 1f) * 5.8f, wz, 3.6f, 4.2f, 0.16f * g, c)
                } else if (ti == GameCatalog.ICE_CREAM_THEME_INDEX) {
                    // Ice cream scoop with caramel puddle and a cherry on top.
                    val col = intArrayOf(0xFFFFF3D6.toInt(), 0xFFFFB3D1.toInt(), 0xFF9C6446.toInt())[Math.floorMod(o.variant, 3)]
                    drawMesh(mSphere, tx = wx, ty = 0.85f, tz = wz, sx = 1.05f, sy = 0.95f, sz = 1.05f, colorHex = col)
                    drawMesh(mSphere, tx = wx, ty = 0.22f, tz = wz, sx = 1.25f, sy = 0.22f, sz = 1.25f, colorHex = 0xFFB5651D.toInt())
                    drawMesh(mSphere, tx = wx, ty = 1.78f, tz = wz, sx = 0.26f, sy = 0.26f, sz = 0.26f, colorHex = 0xFFE62B47.toInt())
                    drawMesh(mCylinder, tx = wx + 0.05f, ty = 2.08f, tz = wz, rz = 18f, sx = 0.05f, sy = 0.4f, sz = 0.05f, colorHex = 0xFF5A7A2A.toInt())
                } else if (ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
                    // Small glowing geode cluster.
                    val cols = intArrayOf(0xFF8FE8FF.toInt(), 0xFFFF8FD8.toInt(), 0xFFC7A6FF.toInt())
                    for (k in 0 until 3) {
                        drawMesh(mCrystal, tx = wx + (k - 1) * 0.55f, ty = 0.85f, tz = wz + (k % 2) * 0.2f, rz = (k - 1) * 16f, sx = 0.62f, sy = 1.5f, sz = 0.62f, colorHex = cols[(o.variant + k) % 3])
                    }
                } else {
                    val col = intArrayOf(0xFF8FC0, 0xA8E6A1, 0xFFCF6E)[o.variant % 3]
                    drawMesh(mSphere, tx = wx, ty = 1.0f, tz = wz, sx = 0.95f, sy = 0.55f, sz = 0.95f, colorHex = col)
                    drawMesh(mSphere, tx = wx, ty = 0.34f, tz = wz, sx = 0.95f, sy = 0.55f, sz = 0.95f, colorHex = col)
                    drawMesh(mCylinder, tx = wx, ty = 0.67f, tz = wz, sx = 0.78f, sy = 0.3f, sz = 0.78f, colorHex = 0xFFF6E2)
                }
            }
            ObstacleKind.LOLLIPOP -> {
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.GINGERBREAD_THEME_INDEX) {
                    // Peppermint swirl lollipop with a soft warm halo.
                    val g = nightGlow()
                    drawMesh(mCylinder, tx = wx, ty = 1.6f, tz = wz, sx = 0.12f, sy = 3.2f, sz = 0.12f, colorHex = 0xFFFBF8F2.toInt())
                    drawMesh(mCylinder, tex = texLolliRed, tx = wx, ty = 3.4f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.05f, sy = 0.28f, sz = 1.05f)
                    drawGlow(mSphere, wx, 3.4f, wz, 1.4f, 1.4f, 1.0f, 0xFFFFD9A0.toInt(), 0.24f * g)
                    drawLightPool((if (wx < 0f) -1f else 1f) * 5.8f, wz, 3.2f, 3.8f, 0.12f * g, 0xFFFFD08A.toInt())
                } else if (ti == GameCatalog.NEON_ARCADE_THEME_INDEX) {
                    // Neon ring lollipop that glows pink and cyan.
                    val g = nightGlow()
                    drawMesh(mCylinder, tx = wx, ty = 1.6f, tz = wz, sx = 0.12f, sy = 3.2f, sz = 0.12f, colorHex = 0xFF2A1650.toInt())
                    drawMesh(mTorusFull, tx = wx, ty = 3.4f, tz = wz, rz = o.rotY * 57.3f, sx = 1.0f, sy = 1.0f, sz = 0.8f, colorHex = 0xFFFF5CC8.toInt(), unlit = true)
                    drawMesh(mTorusFull, tx = wx, ty = 3.4f, tz = wz, rz = o.rotY * 57.3f, sx = 0.55f, sy = 0.55f, sz = 0.7f, colorHex = 0xFF3BF4FF.toInt(), unlit = true)
                    drawGlow(mSphere, wx, 3.4f, wz, 1.5f, 1.5f, 1.0f, 0xFFFF5CC8.toInt(), 0.28f * g)
                    drawGlow(mSphere, wx, 3.4f, wz, 2.2f, 2.2f, 1.2f, 0xFF3BF4FF.toInt(), 0.14f * g)
                    drawLightPool((if (wx < 0f) -1f else 1f) * 5.8f, wz, 3.2f, 3.8f, 0.14f * g, 0xFFFF5CC8.toInt())
                } else if (ti == GameCatalog.ICE_CREAM_THEME_INDEX) {
                    // Cherry lollipop.
                    drawMesh(mCylinder, tx = wx, ty = 1.6f, tz = wz, sx = 0.12f, sy = 3.2f, sz = 0.12f, colorHex = 0xFFFFF8EE.toInt())
                    drawMesh(mSphere, tx = wx, ty = 3.4f, tz = wz, sx = 1.0f, sy = 1.0f, sz = 0.7f, colorHex = 0xFFE62B47.toInt())
                    drawMesh(mCylinder, tx = wx + 0.1f, ty = 4.35f, tz = wz, rz = 18f, sx = 0.08f, sy = 0.6f, sz = 0.08f, colorHex = 0xFF5A7A2A.toInt())
                } else if (ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
                    // Tall glowing crystal spire.
                    val cols = intArrayOf(0xFF8FE8FF.toInt(), 0xFFFF8FD8.toInt(), 0xFFC7A6FF.toInt())
                    for (k in 0 until 3) {
                        drawMesh(mCrystal, tx = wx + (k - 1) * 0.35f, ty = 1.9f, tz = wz + (k % 2) * 0.2f, rz = (k - 1) * 10f, sx = 0.55f, sy = 3.8f - k * 0.5f, sz = 0.55f, colorHex = cols[(o.variant + k) % 3])
                    }
                } else {
                    drawMesh(mCylinder, tx = wx, ty = 1.6f, tz = wz, sx = 0.12f, sy = 3.2f, sz = 0.12f, colorHex = 0xFFF8EE)
                    val headTex = if (o.variant % 2 == 0) texRainbowLolli else texLolliRed
                    drawMesh(mCylinder, tex = headTex, tx = wx, ty = 3.4f, tz = wz, rx = 90f, sx = 1.0f, sy = 0.28f, sz = 1.0f)
                }
            }
            ObstacleKind.CHOCOLATE -> {
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.ICE_CREAM_THEME_INDEX) {
                    // Wafer block.
                    drawMesh(mBox, tex = texWafer, tx = wx, ty = 0.95f, tz = wz, ry = o.rotY * 57.3f, sx = 2.6f, sy = 1.9f, sz = 1.3f, colorHex = 0xFFF2C88A.toInt(), uvRepX = 2f, uvRepY = 2f)
                } else if (ti == GameCatalog.BOBA_THEME_INDEX) {
                    // Wooden crate.
                    drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz, ry = o.rotY * 57.3f, sx = 2.6f, sy = 1.9f, sz = 1.3f, colorHex = 0xFF8A5A32.toInt())
                    drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz + 0.68f, ry = o.rotY * 57.3f, sx = 2.4f, sy = 0.22f, sz = 0.08f, colorHex = 0xFF5A3A22.toInt())
                    drawMesh(mBox, tx = wx, ty = 1.55f, tz = wz + 0.68f, ry = o.rotY * 57.3f, sx = 0.22f, sy = 1.7f, sz = 0.08f, colorHex = 0xFF5A3A22.toInt())
                    drawMesh(mBox, tx = wx, ty = 0.35f, tz = wz + 0.68f, ry = o.rotY * 57.3f, sx = 0.22f, sy = 1.7f, sz = 0.08f, colorHex = 0xFF5A3A22.toInt())
                } else if (ti == GameCatalog.MARSHMALLOW_THEME_INDEX) {
                    // Dark chocolate cookie block with chips.
                    drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz, ry = o.rotY * 57.3f, sx = 2.6f, sy = 1.9f, sz = 1.3f, colorHex = 0xFF5A3220.toInt())
                    for (k in 0 until 4) {
                        drawMesh(mSphere, tx = wx + (k - 1.5f) * 0.55f, ty = 1.35f - (k % 2) * 0.6f, tz = wz + 0.68f, sx = 0.18f, sy = 0.18f, sz = 0.08f, colorHex = 0xFF2A140C.toInt())
                    }
                } else {
                    drawMesh(mBox, tex = texChoco, tx = wx, ty = 0.95f, tz = wz, ry = o.rotY * 57.3f, sx = 2.6f, sy = 1.9f, sz = 1.3f, uvRepX = 2f, uvRepY = 2f)
                }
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
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.GINGERBREAD_THEME_INDEX) {                } else if (ti == GameCatalog.GINGERBREAD_THEME_INDEX) {
                    // Candy cane slide gate: red and white stripes with a snow top.
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tex = texCane, tx = wx + s * 1.4f, ty = 0.57f, tz = wz, sx = 0.24f, sy = 1.15f, sz = 0.24f, uvRepX = 1f, uvRepY = 2f)
                    }
                    drawMesh(mBox, tx = wx, ty = 1.75f, tz = wz, sx = 3.3f, sy = 0.5f, sz = 0.4f, colorHex = 0xFFE62B47.toInt())
                    drawMesh(mBox, tx = wx, ty = 1.75f, tz = wz, sx = 3.32f, sy = 0.2f, sz = 0.42f, colorHex = 0xFFFFF8F5.toInt())
                    drawMesh(mBox, tx = wx, ty = 2.02f, tz = wz, sx = 3.24f, sy = 0.08f, sz = 0.44f, colorHex = 0xFFF8FBFF.toInt(), unlit = true)
                } else if (ti == GameCatalog.NEON_ARCADE_THEME_INDEX) {
                    // Neon slide gate with pink and cyan glowing stripes.
                    val g = nightGlow()
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tx = wx + s * 1.4f, ty = 0.57f, tz = wz, sx = 0.24f, sy = 1.15f, sz = 0.24f, colorHex = 0xFF2A1650.toInt())
                    }
                    drawMesh(mBox, tx = wx, ty = 1.75f, tz = wz, sx = 3.3f, sy = 0.5f, sz = 0.4f, colorHex = 0xFF1B0E3A.toInt())
                    for (k in 0 until 6) {
                        drawMesh(mBox, tx = wx - 1.35f + k * 0.54f, ty = 1.75f, tz = wz + 0.04f, sx = 0.34f, sy = 0.42f, sz = 0.42f, colorHex = if (k % 2 == 0) 0xFFFF4DDA.toInt() else 0xFF3BF4FF.toInt(), unlit = true)
                    }
                    drawGlow(mSphere, wx, 1.75f, wz, 2.0f, 1.0f, 1.0f, 0xFFFF4DDA.toInt(), 0.24f * g)
                    drawGlow(mSphere, wx, 1.75f, wz, 2.8f, 1.4f, 1.2f, 0xFF3BF4FF.toInt(), 0.12f * g)
                    drawLightPool((if (wx < 0f) -1f else 1f) * 5.8f, wz, 3.8f, 4.4f, 0.15f * g, if (o.variant % 2 == 0) 0xFFFF4DDA.toInt() else 0xFF3BF4FF.toInt())
                } else if (ti == GameCatalog.ICE_CREAM_THEME_INDEX) {
                    // Rainbow candy gate: slide under it.
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tx = wx + s * 1.4f, ty = 0.57f, tz = wz, sx = 0.24f, sy = 1.15f, sz = 0.24f, colorHex = 0xFFFF8FB8.toInt())
                    }
                    val cols = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(), 0xFF4CC9F0.toInt(), 0xFFB07CFF.toInt())
                    for (k in 0 until 5) {
                        drawMesh(mBox, tx = wx - 1.2f + k * 0.6f, ty = 1.75f, tz = wz, sx = 0.6f, sy = 0.5f, sz = 0.4f, colorHex = cols[k], unlit = true)
                    }
                } else if (ti == GameCatalog.MARSHMALLOW_THEME_INDEX) {
                    // Candy cane gate: slide under it.
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tex = texCane, tx = wx + s * 1.4f, ty = 0.57f, tz = wz, sx = 0.24f, sy = 1.15f, sz = 0.24f, uvRepX = 1f, uvRepY = 2f)
                    }
                    drawMesh(mBox, tex = texCane, tx = wx, ty = 1.75f, tz = wz, sx = 3.3f, sy = 0.5f, sz = 0.4f, uvRepX = 4f, uvRepY = 1f)
                } else if (ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX) {
                    // Crystal gate: slide under it.
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCrystal, tx = wx + s * 1.4f, ty = 0.62f, tz = wz, sx = 0.42f, sy = 1.25f, sz = 0.42f, colorHex = 0xFF8FE8FF.toInt())
                    }
                    drawMesh(mBox, tx = wx, ty = 1.75f, tz = wz, sx = 3.3f, sy = 0.5f, sz = 0.4f, colorHex = 0xFFC7A6FF.toInt())
                    drawMesh(mBox, tx = wx, ty = 1.75f, tz = wz + 0.22f, sx = 3.0f, sy = 0.16f, sz = 0.06f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                } else {
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mBox, tex = texCane, tx = wx + s * 1.4f, ty = 0.57f, tz = wz, sx = 0.24f, sy = 1.15f, sz = 0.24f)
                    }
                    drawMesh(mBox, tx = wx, ty = 1.75f, tz = wz, sx = 3.3f, sy = 0.5f, sz = 0.4f, colorRgb = engine.hurdleRgb)
                }
            }
            ObstacleKind.TRAFFIC_BARRIER -> {
                // Striped road traffic barrier: jump over it.
                val ti = engine.activeThemeIndex
                val planks = if (ti == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX) intArrayOf(0xFFD166, 0x2B0938) else intArrayOf(0xFF4D94, 0xFFF5FA)
                // Posts reach x +/-1.48 and the lights reach y 1.78 (hitRadius 1.48, top 1.78).
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tex = texCane, tx = wx + side * 1.38f, ty = 0.8f, tz = wz, sx = 0.2f, sy = 1.6f, sz = 0.2f)
                    drawMesh(mSphere, tx = wx + side * 1.38f, ty = 1.64f, tz = wz, sx = 0.14f, sy = 0.14f, sz = 0.14f, colorHex = 0xFFB830, unlit = true)
                }
                drawMesh(mBox, tx = wx, ty = 1.22f, tz = wz, sx = 2.96f, sy = 0.3f, sz = 0.14f, colorHex = planks[0])
                drawMesh(mBox, tx = wx, ty = 0.74f, tz = wz, sx = 2.96f, sy = 0.3f, sz = 0.14f, colorHex = planks[1])
                for (k in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = wx + k * 0.85f, ty = 1.22f, tz = wz + 0.08f, sx = 0.42f, sy = 0.3f, sz = 0.06f, colorHex = planks[1], unlit = true)
                    drawMesh(mBox, tx = wx + k * 0.85f, ty = 0.74f, tz = wz + 0.08f, sx = 0.42f, sy = 0.3f, sz = 0.06f, colorHex = planks[0], unlit = true)
                }
            }
            ObstacleKind.DELIVERY_VAN -> {
                // Tall delivery van: too tall to jump. Steer around it or crush it with a power-up.
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.BOBA_THEME_INDEX) {
                    // Giant boba tea cup: too tall to jump. Steer around it.
                    val tea = intArrayOf(0xFFE8C8A0.toInt(), 0xFFD9A066.toInt(), 0xFFF0D8B8.toInt())[Math.floorMod(o.variant, 3)]
                    drawMesh(mCylinder, tx = wx, ty = 1.45f, tz = wz, sx = 2.7f, sy = 2.5f, sz = 2.7f, colorHex = tea)
                    drawMesh(mSphere, tx = wx, ty = 2.85f, tz = wz, sx = 2.8f, sy = 1.1f, sz = 2.8f, colorHex = 0xFFE8F4FF.toInt(), alpha = 0.8f)
                    drawMesh(mCylinder, tx = wx + 0.5f, ty = 3.7f, tz = wz, rz = 14f, sx = 0.36f, sy = 2.2f, sz = 0.36f, colorHex = 0xFF6BE8A0.toInt())
                    for (i in 0 until 5) {
                        val a = i * 1.25f
                        drawMesh(mSphere, tx = wx + cos(a) * 0.85f, ty = 0.55f + (i % 2) * 0.25f, tz = wz + sin(a) * 0.85f, sx = 0.34f, sy = 0.34f, sz = 0.34f, colorHex = 0xFF2A1A12.toInt())
                    }
                    drawMesh(mSphere, tx = wx - 0.55f, ty = 1.85f, tz = wz + 1.32f, sx = 0.2f, sy = 0.24f, sz = 0.1f, colorHex = 0xFF2A1A12.toInt(), unlit = true)
                    drawMesh(mSphere, tx = wx + 0.55f, ty = 1.85f, tz = wz + 1.32f, sx = 0.2f, sy = 0.24f, sz = 0.1f, colorHex = 0xFF2A1A12.toInt(), unlit = true)
                } else {
                val bodyCol = when (ti) {
                    GameCatalog.SUGAR_BOULEVARD_THEME_INDEX -> intArrayOf(0xFFC8DD, 0xBDE0FE, 0xFFE5F1)[Math.floorMod(o.variant, 3)]
                    GameCatalog.SUGAR_METROPOLIS_THEME_INDEX -> 0x8A4B2A
                    else -> 0x9C5632
                }
                val roofCol = if (ti == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX) 0xFFD166 else 0xFFFBF8
                val accent = if (ti == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX) 0xFF4D94 else 0xFF70A6
                // Body is 3.0 wide (hitRadius 1.50) and the roof top is at 3.10 (top 3.10).
                drawMesh(mBox, tx = wx, ty = 1.15f, tz = wz, sx = 3.0f, sy = 1.9f, sz = 2.4f, colorHex = bodyCol)
                drawMesh(mBox, tx = wx, ty = 2.60f, tz = wz - 0.05f, sx = 2.8f, sy = 1.0f, sz = 2.2f, colorHex = roofCol)
                drawMesh(mBox, tx = wx, ty = 2.85f, tz = wz + 1.06f, sx = 1.5f, sy = 0.34f, sz = 0.16f, colorHex = accent, unlit = true)
                // Rear doors with glowing windows and a candy emblem instead of letters.
                drawMesh(mBox, tx = wx, ty = 1.55f, tz = wz + 1.22f, sx = 2.2f, sy = 0.8f, sz = 0.08f, colorHex = 0xFFF3B0, unlit = true)
                drawMesh(mBox, tx = wx, ty = 1.55f, tz = wz + 1.27f, sx = 0.08f, sy = 0.8f, sz = 0.05f, colorHex = 0x6B3B22)
                drawMesh(mSphere, tx = wx, ty = 0.72f, tz = wz + 1.24f, sx = 0.24f, sy = 0.24f, sz = 0.12f, colorHex = accent)
                // Rear bumper across the back, below the doors.
                drawMesh(mBox, tx = wx, ty = 0.36f, tz = wz + 1.20f, sx = 3.0f, sy = 0.22f, sz = 0.16f, colorHex = accent)
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = wx + side * 1.22f, ty = 0.85f, tz = wz + 1.22f, sx = 0.16f, sy = 0.18f, sz = 0.10f, colorHex = 0xFF2A6D, unlit = true)
                }
                }
            }
            ObstacleKind.JELLYBEAN_TAXI -> {
                // Jellybean taxi: a low, rounded candy car you can jump over or steer around.
                val ti = engine.activeThemeIndex
                val cols = when (ti) {
                    GameCatalog.SUGAR_BOULEVARD_THEME_INDEX -> intArrayOf(0xFF70A6, 0x06D6A0, 0xFFD166)
                    GameCatalog.SUGAR_METROPOLIS_THEME_INDEX -> intArrayOf(0xFFD166, 0x4CC9F0, 0xFF4D94)
                    else -> intArrayOf(0x9BE564, 0xFF70A6, 0xFFD166)
                }
                val col = cols[Math.floorMod(o.variant, cols.size)]
                // Body is 2.96 wide (hitRadius 1.48) and the roof sign top is at 1.85 (top 1.85).
                drawMesh(mSphere, tx = wx, ty = 0.82f, tz = wz, sx = 1.48f, sy = 0.58f, sz = 0.82f, colorHex = col)
                drawMesh(mSphere, tx = wx, ty = 1.40f, tz = wz - 0.08f, sx = 0.72f, sy = 0.36f, sz = 0.58f, colorHex = 0x2B3A55)
                drawMesh(mBox, tx = wx, ty = 1.77f, tz = wz - 0.08f, sx = 0.52f, sy = 0.16f, sz = 0.26f, colorHex = 0xFFF3B0, unlit = true)
                // White stripe and pink tail lights sit in front of the rear body face (+Z),
                // so they are fully visible from the chase camera.
                drawMesh(mBox, tx = wx, ty = 0.90f, tz = wz + 0.84f, sx = 1.24f, sy = 0.18f, sz = 0.12f, colorHex = 0xFFFFFF, unlit = true)
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = wx + side * 0.80f, ty = 0.97f, tz = wz + 0.71f, sx = 0.14f, sy = 0.15f, sz = 0.10f, colorHex = 0xFF2A6D, unlit = true)
                }
                // Four wheels reach x +/-1.48 (hitRadius 1.48) and stand below the body sides,
                // so the tires and light hubs show at the lower corners of the car.
                for (side in intArrayOf(-1, 1)) {
                    for (fz in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tx = wx + side * 1.28f, ty = 0.32f, tz = wz + fz * 0.50f, rz = 90f, sx = 0.32f, sy = 0.36f, sz = 0.32f, colorHex = 0x2B1A12)
                        drawMesh(mCylinder, tx = wx + side * 1.445f, ty = 0.32f, tz = wz + fz * 0.50f, rz = 90f, sx = 0.16f, sy = 0.07f, sz = 0.16f, colorHex = 0xD8D0E8, unlit = true)
                    }
                }
            }
            ObstacleKind.CHOCO_TURTLE -> {
                // Chocolate turtle with a peppermint-swirl shell: jump over it.
                val shellTex = when (Math.floorMod(o.variant, 3)) {
                    0 -> texLolliGreen
                    1 -> texLolliBlue
                    else -> texLolliRed
                }
                // Shell reaches y 1.62 at the top (top 1.62) and x +/-1.12; the head, eyes and
                // feet sit in front of the shell on the camera-facing side, within x +/-1.25 and
                // z +1.25 (hitRadius 1.25).
                drawMesh(mSphere, tex = shellTex, tx = wx, ty = 0.70f, tz = wz, sx = 1.12f, sy = 0.92f, sz = 0.80f)
                // Mint head is fully in front of the shell face (shell front z 0.80, head z 0.56..1.16).
                drawMesh(mSphere, tx = wx, ty = 0.62f, tz = wz + 0.86f, sx = 0.30f, sy = 0.30f, sz = 0.30f, colorHex = 0x06D6A0)
                for (ex in intArrayOf(-1, 1)) {
                    // Eye whites and pupils sit on the front of the head (front z 1.22 and 1.23).
                    drawMesh(mSphere, tx = wx + ex * 0.12f, ty = 0.70f, tz = wz + 1.15f, sx = 0.10f, sy = 0.11f, sz = 0.07f, colorHex = 0xFFFFFF, unlit = true)
                    drawMesh(mSphere, tx = wx + ex * 0.12f, ty = 0.70f, tz = wz + 1.20f, sx = 0.05f, sy = 0.055f, sz = 0.03f, colorHex = 0x1F1118, unlit = true)
                }
                // Two front feet under the head (in front of the shell) and two side feet out
                // at x +/-1.03 (outer edge 1.25 = hit radius) below the shell.
                for (fx in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = wx + fx * 0.55f, ty = 0.18f, tz = wz + 0.96f, sx = 0.22f, sy = 0.18f, sz = 0.26f, colorHex = 0x06D6A0)
                    drawMesh(mSphere, tx = wx + fx * 1.03f, ty = 0.18f, tz = wz + 0.28f, sx = 0.22f, sy = 0.18f, sz = 0.24f, colorHex = 0x06D6A0)
                }
            }
            ObstacleKind.NEON_GATE -> {
                // Overhead neon candy-critter highway sign gate: slide under it.
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.BOBA_THEME_INDEX) {
                    // Lantern gate: slide under it.
                    for (side in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tx = wx + side * 1.42f, ty = 1.5f, tz = wz, sx = 0.22f, sy = 3.0f, sz = 0.22f, colorHex = 0xFF5A3A22.toInt())
                    }
                    drawMesh(mBox, tx = wx, ty = 2.62f, tz = wz, sx = 3.1f, sy = 0.26f, sz = 0.34f, colorHex = 0xFF6B4A38.toInt())
                    drawMesh(mBox, tx = wx, ty = 1.58f, tz = wz, sx = 3.1f, sy = 0.22f, sz = 0.34f, colorHex = 0xFF6B4A38.toInt())
                    for (k in -1..1) {
                        drawMesh(mSphere, tx = wx + k * 0.85f, ty = 2.15f, tz = wz + 0.2f, sx = 0.42f, sy = 0.52f, sz = 0.42f, colorHex = 0xFFFF8A3D.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx + k * 0.85f, ty = 2.55f, tz = wz + 0.2f, sx = 0.22f, sy = 0.08f, sz = 0.22f, colorHex = 0xFFFFD166.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx + k * 0.85f, ty = 1.72f, tz = wz + 0.2f, sx = 0.08f, sy = 0.24f, sz = 0.08f, colorHex = 0xFFFFD166.toInt(), unlit = true)
                    }
                } else {
                val accent = if (ti == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX) 0x4CC9F0 else 0xFF70A6
                val accent2 = if (ti == GameCatalog.SUGAR_METROPOLIS_THEME_INDEX) 0xFFD166 else 0x06D6A0
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCylinder, tex = texCane, tx = wx + side * 1.42f, ty = 1.5f, tz = wz, sx = 0.2f, sy = 3.0f, sz = 0.2f, uvRepX = 1f, uvRepY = 3f)
                }
                // Sign board spans y 1.45 to 2.75, posts reach x +/-1.62 (hitRadius 1.62, top 2.75).
                drawMesh(mBox, tx = wx, ty = 2.10f, tz = wz, sx = 2.95f, sy = 1.30f, sz = 0.46f, colorHex = 0x2B0938)
                drawMesh(mBox, tx = wx, ty = 2.70f, tz = wz + 0.25f, sx = 2.85f, sy = 0.10f, sz = 0.08f, colorHex = accent, unlit = true)
                drawMesh(mBox, tx = wx, ty = 1.50f, tz = wz + 0.25f, sx = 2.85f, sy = 0.10f, sz = 0.08f, colorHex = accent, unlit = true)
                // Blank glowing sign shapes: a lollipop disc and two candy bars, no letters.
                drawMesh(mCylinder, tex = texLolliRed, tx = wx - 0.78f, ty = 2.10f, tz = wz + 0.26f, rx = 90f, sx = 0.62f, sy = 0.16f, sz = 0.62f)
                drawMesh(mBox, tx = wx + 0.62f, ty = 2.34f, tz = wz + 0.27f, sx = 1.40f, sy = 0.22f, sz = 0.08f, colorHex = accent2, unlit = true)
                drawMesh(mBox, tx = wx + 0.62f, ty = 1.88f, tz = wz + 0.27f, sx = 1.05f, sy = 0.22f, sz = 0.08f, colorHex = 0xFFF3B0, unlit = true)
                }
            }
            ObstacleKind.JAWBREAKER -> {
                if (engine.activeThemeIndex == GameCatalog.BOBA_THEME_INDEX) {
                    // Giant glossy tapioca pearl.
                    drawMesh(mSphere, tx = wx, ty = 1.28f, tz = wz, sx = 1.28f, sy = 1.28f, sz = 1.28f, colorHex = 0xFF2A1A12.toInt())
                    drawMesh(mSphere, tx = wx - 0.4f, ty = 1.75f, tz = wz + 0.95f, sx = 0.32f, sy = 0.22f, sz = 0.12f, colorHex = 0xFFFFFF, alpha = 0.55f, unlit = true)
                } else if (engine.activeThemeIndex == GameCatalog.NEON_ARCADE_THEME_INDEX) {
                    // Glowing neon arcade orb.
                    val g = nightGlow()
                    val c = intArrayOf(0xFF3BF4FF.toInt(), 0xFFFF4DDA.toInt(), 0xFF9D6BFF.toInt())[Math.floorMod(o.variant, 3)]
                    drawMesh(mSphere, tx = wx, ty = 1.28f, tz = wz, sx = 1.28f, sy = 1.28f, sz = 1.28f, colorHex = c, unlit = true)
                    drawMesh(mSphere, tx = wx - 0.38f, ty = 1.72f, tz = wz + 0.92f, sx = 0.42f, sy = 0.28f, sz = 0.16f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
                    drawGlow(mSphere, wx, 1.28f, wz, 1.9f, 1.9f, 1.5f, c, 0.30f * g)
                    drawGlow(mSphere, wx, 1.28f, wz, 2.7f, 2.7f, 1.8f, c, 0.14f * g)
                    drawLightPool((if (wx < 0f) -1f else 1f) * 5.8f, wz, 3.6f, 4.2f, 0.16f * g, c)
                } else {
                    // Rolling striped jawbreaker ball: jump over it or steer around it.
                    val rollTex = when (Math.floorMod(o.variant, 3)) {
                        0 -> texLolliBlue
                        1 -> texLolliGreen
                        else -> texRainbowLolli
                    }
                    val spin = (engine.t * 230f + wz * 40f) % 360f
                    // Ball radius is 1.28 and its top is at 2.56 (hitRadius 1.28, top 2.56).
                    drawMesh(mSphere, tex = rollTex, tx = wx, ty = 1.28f, tz = wz, ry = spin, sx = 1.28f, sy = 1.28f, sz = 1.28f)
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Picture level scenery: Ice Cream Cloudland, Boba Lantern Lane,
    // Marshmallow Meltdown and Crystal Cavern.
    // ------------------------------------------------------------------
    private fun drawIceCreamSundae(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        // Giant waffle cone on a cloud puff, with three scoops, chocolate drip, cherry and wafer sticks.
        drawMesh(mSphere, tx = wx, ty = wy + 0.2f * s, tz = wz, sx = 3.6f * s, sy = 0.9f * s, sz = 3.0f * s, colorHex = 0xFFFDF6FA.toInt())
        drawMesh(mSphere, tx = wx - 1.6f * s, ty = wy + 0.1f * s, tz = wz + 0.4f * s, sx = 2.0f * s, sy = 0.8f * s, sz = 2.0f * s, colorHex = 0xFFFFF0F8.toInt())
        drawMesh(mSphere, tx = wx + 1.6f * s, ty = wy + 0.1f * s, tz = wz - 0.3f * s, sx = 2.1f * s, sy = 0.8f * s, sz = 2.1f * s, colorHex = 0xFFFFF0F8.toInt())
        drawMesh(mCone, tex = texWaffleCone, tx = wx, ty = wy + 2.6f * s, tz = wz, rx = 180f, ry = rotYDeg, sx = 2.6f * s, sy = 4.2f * s, sz = 2.6f * s, uvRepX = 2f, uvRepY = 2f)
        drawMesh(mCylinder, tx = wx, ty = wy + 4.55f * s, tz = wz, sx = 2.75f * s, sy = 0.35f * s, sz = 2.75f * s, colorHex = 0xFF6B3A23.toInt())
        drawMesh(mSphere, tx = wx - 1.1f * s, ty = wy + 4.25f * s, tz = wz + 0.9f * s, sx = 0.55f * s, sy = 0.9f * s, sz = 0.55f * s, colorHex = 0xFF6B3A23.toInt())
        drawMesh(mSphere, tx = wx + 1.0f * s, ty = wy + 4.3f * s, tz = wz - 0.8f * s, sx = 0.5f * s, sy = 0.8f * s, sz = 0.5f * s, colorHex = 0xFF6B3A23.toInt())
        val scoopA = when (Math.floorMod(variant, 3)) { 0 -> 0xFFFFB3D1.toInt(); 1 -> 0xFFFFF3D6.toInt(); else -> 0xFF9C6446.toInt() }
        drawMesh(mSphere, tx = wx - 0.95f * s, ty = wy + 5.55f * s, tz = wz + 0.2f * s, sx = 1.45f * s, sy = 1.35f * s, sz = 1.45f * s, colorHex = scoopA)
        drawMesh(mSphere, tx = wx + 0.95f * s, ty = wy + 5.65f * s, tz = wz - 0.1f * s, sx = 1.5f * s, sy = 1.4f * s, sz = 1.5f * s, colorHex = 0xFFFFF3D6.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 6.85f * s, tz = wz, sx = 1.55f * s, sy = 1.45f * s, sz = 1.55f * s, colorHex = 0xFFFFE8C8.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 8.35f * s, tz = wz, sx = 0.5f * s, sy = 0.5f * s, sz = 0.5f * s, colorHex = 0xFFE62B47.toInt())
        drawMesh(mCylinder, tx = wx + 0.1f * s, ty = wy + 8.95f * s, tz = wz, rz = 18f, sx = 0.08f * s, sy = 0.75f * s, sz = 0.08f * s, colorHex = 0xFF5A7A2A.toInt())
        drawMesh(mCylinder, tx = wx - 1.35f * s, ty = wy + 7.5f * s, tz = wz, rz = 24f, sx = 0.28f * s, sy = 2.4f * s, sz = 0.28f * s, colorHex = 0xFFD9A066.toInt())
        drawMesh(mCylinder, tx = wx + 1.4f * s, ty = wy + 7.4f * s, tz = wz, rz = -22f, sx = 0.28f * s, sy = 2.3f * s, sz = 0.28f * s, colorHex = 0xFFD9A066.toInt())
        val sp = intArrayOf(0xFFFF4D6D.toInt(), 0xFF4CC9F0.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(), 0xFFB07CFF.toInt())
        for (i in 0 until 7) {
            val a = i * 0.9f
            drawMesh(mBox, tx = wx + cos(a) * 1.15f * s, ty = wy + (5.9f + (i % 3) * 0.55f) * s, tz = wz + sin(a) * 1.15f * s, ry = i * 37f, rz = 25f, sx = 0.28f * s, sy = 0.09f * s, sz = 0.09f * s, colorHex = sp[i % sp.size], unlit = true)
        }
    }

    private fun drawBalloon(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFF5C7A.toInt(), 0xFFFF8FB8.toInt(), 0xFFFFB347.toInt(), 0xFF9BE8FF.toInt(), 0xFFC7A6FF.toInt())
        val c = cols[Math.floorMod(variant, cols.size)]
        val bob = sin(engine.t * 1.3f + wx * 0.3f) * 0.35f
        drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 1.15f * s, sy = 1.45f * s, sz = 1.15f * s, colorHex = c)
        drawMesh(mCone, tx = wx, ty = wy + bob - 1.5f * s, tz = wz, sx = 0.35f * s, sy = 0.4f * s, sz = 0.35f * s, colorHex = c)
        drawMesh(mCylinder, tx = wx, ty = wy + bob - 3.2f * s, tz = wz, sx = 0.04f * s, sy = 3.2f * s, sz = 0.04f * s, colorHex = 0xFFFFFFFF.toInt())
        drawMesh(mSphere, tx = wx - 0.35f * s, ty = wy + bob + 0.45f * s, tz = wz + 0.5f * s, sx = 0.22f * s, sy = 0.32f * s, sz = 0.12f * s, colorHex = 0xFFFFFF, alpha = 0.6f, unlit = true)
    }

    private fun drawCherryDecor(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        if (variant % 2 == 0) {
            drawMesh(mCylinder, tx = wx, ty = wy + 1.3f * s, tz = wz, sx = 0.1f * s, sy = 2.6f * s, sz = 0.1f * s, colorHex = 0xFFFFF8EE.toInt())
            drawMesh(mSphere, tx = wx, ty = wy + 2.9f * s, tz = wz, sx = 0.75f * s, sy = 0.75f * s, sz = 0.75f * s, colorHex = 0xFFE62B47.toInt())
            drawMesh(mCylinder, tx = wx + 0.1f * s, ty = wy + 3.75f * s, tz = wz, rz = 20f, sx = 0.07f * s, sy = 0.6f * s, sz = 0.07f * s, colorHex = 0xFF5A7A2A.toInt())
        } else {
            drawMesh(mSphere, tx = wx, ty = wy + 0.45f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.62f * s, colorHex = 0xFFE62B47.toInt())
            drawMesh(mCylinder, tx = wx + 0.1f * s, ty = wy + 1.1f * s, tz = wz, rz = 20f, sx = 0.06f * s, sy = 0.7f * s, sz = 0.06f * s, colorHex = 0xFF5A7A2A.toInt())
        }
    }

    private fun drawBobaStall(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val awning = intArrayOf(0xFFFFB347.toInt(), 0xFFFF8FB8.toInt(), 0xFF9BE8FF.toInt())[Math.floorMod(variant, 3)]
        drawMesh(mBox, tx = wx, ty = wy + 0.9f * s, tz = wz, ry = rotYDeg, sx = 4.2f * s, sy = 1.8f * s, sz = 2.2f * s, colorHex = 0xFF8A5A32.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 1.95f * s, tz = wz, ry = rotYDeg, sx = 4.5f * s, sy = 0.25f * s, sz = 2.5f * s, colorHex = 0xFFB07A44.toInt())
        for (side in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = wx + side * 1.9f * s, ty = wy + 2.9f * s, tz = wz, ry = rotYDeg, sx = 0.22f * s, sy = 3.8f * s, sz = 0.22f * s, colorHex = 0xFF5A3A22.toInt())
        }
        drawMesh(mBox, tx = wx, ty = wy + 4.75f * s, tz = wz, ry = rotYDeg, rz = 8f, sx = 4.9f * s, sy = 0.28f * s, sz = 3.0f * s, colorHex = awning)
        drawMesh(mBox, tx = wx, ty = wy + 4.55f * s, tz = wz + 1.35f * s, ry = rotYDeg, sx = 4.9f * s, sy = 0.5f * s, sz = 0.18f * s, colorHex = 0xFFFFF3E0.toInt())
        for (k in -1..1) {
            val cx2 = wx + k * 1.15f * s
            drawMesh(mCylinder, tx = cx2, ty = wy + 2.55f * s, tz = wz + 0.7f * s, sx = 0.42f * s, sy = 0.85f * s, sz = 0.42f * s, colorHex = 0xFFE8C8A0.toInt())
            drawMesh(mSphere, tx = cx2, ty = wy + 2.95f * s, tz = wz + 0.7f * s, sx = 0.36f * s, sy = 0.22f * s, sz = 0.36f * s, colorHex = 0xFF4A2A1A.toInt())
            drawMesh(mCylinder, tx = cx2 + 0.08f * s, ty = wy + 3.35f * s, tz = wz + 0.7f * s, rz = 12f, sx = 0.08f * s, sy = 0.75f * s, sz = 0.08f * s, colorHex = if (k == 0) 0xFF6BE8A0.toInt() else 0xFFFF8FB8.toInt())
        }
        val g = nightGlow()
        for (k in -1..1) {
            val lx = wx + k * 1.55f * s
            val ly = wy + 4.05f * s
            drawMesh(mSphere, tx = lx, ty = ly, tz = wz + 1.15f * s, sx = (0.36f + 0.10f * g) * s, sy = (0.44f + 0.10f * g) * s, sz = (0.36f + 0.10f * g) * s, colorHex = 0xFFFF7A4D.toInt(), unlit = true)
            drawGlow(mSphere, lx, ly, wz + 1.15f * s, (0.95f + 0.55f * g) * s, (0.95f + 0.55f * g) * s, (0.95f + 0.55f * g) * s, 0xFFFF6A3D.toInt(), 0.26f + 0.22f * g)
            drawGlow(mSphere, lx, ly, wz + 1.15f * s, (1.6f + 1.0f * g) * s, (1.6f + 1.0f * g) * s, (1.6f + 1.0f * g) * s, 0xFFFFB347.toInt(), 0.16f * g)
            drawMesh(mBox, tx = lx, ty = wy + 4.42f * s, tz = wz + 1.15f * s, sx = 0.2f * s, sy = 0.08f * s, sz = 0.2f * s, colorHex = 0xFFFFD166.toInt(), unlit = true)
        }
    }

    private fun drawBobaCupBig(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val tea = intArrayOf(0xFFE8C8A0.toInt(), 0xFFD9A066.toInt(), 0xFFF0D8B8.toInt())[Math.floorMod(variant, 3)]
        val straw = intArrayOf(0xFF6BE8A0.toInt(), 0xFFFF8FB8.toInt(), 0xFF9BE8FF.toInt())[Math.floorMod(variant, 3)]
        drawMesh(mCylinder, tx = wx, ty = wy + 3.4f * s, tz = wz, sx = 2.6f * s, sy = 5.2f * s, sz = 2.6f * s, colorHex = tea, alpha = 0.92f)
        drawMesh(mSphere, tx = wx, ty = wy + 6.1f * s, tz = wz, sx = 2.7f * s, sy = 1.2f * s, sz = 2.7f * s, colorHex = 0xFFE8F4FF.toInt(), alpha = 0.75f)
        drawMesh(mCylinder, tx = wx + 0.5f * s, ty = wy + 7.4f * s, tz = wz, rz = 14f, sx = 0.38f * s, sy = 3.2f * s, sz = 0.38f * s, colorHex = straw)
        for (i in 0 until 6) {
            val a = i * 1.05f
            drawMesh(mSphere, tx = wx + cos(a) * 0.85f * s, ty = wy + (1.1f + (i % 2) * 0.35f) * s, tz = wz + sin(a) * 0.85f * s, sx = 0.36f * s, sy = 0.36f * s, sz = 0.36f * s, colorHex = 0xFF2A1A12.toInt())
        }
        drawMesh(mSphere, tx = wx - 0.55f * s, ty = wy + 4.1f * s, tz = wz + 1.28f * s, sx = 0.2f * s, sy = 0.24f * s, sz = 0.1f * s, colorHex = 0xFF2A1A12.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx + 0.55f * s, ty = wy + 4.1f * s, tz = wz + 1.28f * s, sx = 0.2f * s, sy = 0.24f * s, sz = 0.1f * s, colorHex = 0xFF2A1A12.toInt(), unlit = true)
    }

    private fun drawLanternString(segZ: Float) {
        val g = nightGlow()
        for (side in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = side * 8.9f, ty = 4.6f, tz = segZ, sx = 0.22f, sy = 9.2f, sz = 0.22f, colorHex = 0xFF4A2E1E.toInt())
        }
        for (i in 0 until 7) {
            val u = i / 6f
            val x = -8.9f + u * 17.8f
            val sag = 1.6f * sin(u * PI.toFloat())
            val y = 8.9f - sag
            val ly = y - 0.55f
            val lcol = if (i % 2 == 0) 0xFFFF6A4A.toInt() else 0xFFFFB347.toInt()
            drawGlow(mSphere, x, ly, segZ, (0.55f + 0.25f * g), (0.65f + 0.25f * g), (0.55f + 0.25f * g), 0xFFFFD166.toInt(), 0.28f + 0.24f * g)
            drawMesh(mSphere, tx = x, ty = ly, tz = segZ, sx = (0.42f + 0.08f * g), sy = (0.52f + 0.08f * g), sz = (0.42f + 0.08f * g), colorHex = lcol, unlit = true)
            drawGlow(mSphere, x, ly, segZ, (1.1f + 0.7f * g), (1.1f + 0.7f * g), (1.1f + 0.7f * g), 0xFFFF8A3A.toInt(), 0.18f * g)
            drawMesh(mBox, tx = x, ty = y - 0.08f, tz = segZ, sx = 0.22f, sy = 0.08f, sz = 0.22f, colorHex = 0xFFFFD166.toInt(), unlit = true)
            drawMesh(mBox, tx = x, ty = y - 1.05f, tz = segZ, sx = 0.08f, sy = 0.28f, sz = 0.08f, colorHex = 0xFFFFD166.toInt(), unlit = true)
            drawLightPool(x * 0.78f, segZ - 0.25f, 2.6f, 2.8f, 0.20f * g, 0xFFFFC66E.toInt())
        }
    }

    private fun drawMarshmallowGeyser(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val h = 9.5f * s
        drawMesh(mCylinder, tx = wx, ty = wy + h * 0.5f, tz = wz, sx = 1.15f * s, sy = h, sz = 1.15f * s, colorHex = 0xFFFF8FB8.toInt(), alpha = 0.92f)
        drawMesh(mCylinder, tx = wx, ty = wy + h * 0.5f, tz = wz, sx = 0.55f * s, sy = h, sz = 0.55f * s, colorHex = 0xFFFFD6E8.toInt(), alpha = 0.8f)
        val top = wy + h
        drawMesh(mSphere, tx = wx, ty = top, tz = wz, sx = 2.3f * s, sy = 1.5f * s, sz = 2.3f * s, colorHex = 0xFFFFF0F6.toInt())
        drawMesh(mSphere, tx = wx - 1.2f * s, ty = top - 0.35f * s, tz = wz + 0.3f * s, sx = 1.3f * s, sy = 1.0f * s, sz = 1.3f * s, colorHex = 0xFFFFE0EE.toInt())
        drawMesh(mSphere, tx = wx + 1.2f * s, ty = top - 0.35f * s, tz = wz - 0.3f * s, sx = 1.3f * s, sy = 1.0f * s, sz = 1.3f * s, colorHex = 0xFFFFE0EE.toInt())
        for (i in 0 until 4) {
            val rise = (engine.t * 2.2f + i * 1.3f) % 4f
            drawMesh(mSphere, tx = wx + (if (i % 2 == 0) 1.5f else -1.5f) * s, ty = wy + 2f + rise * s, tz = wz + 0.4f * s, sx = 0.28f * s, sy = 0.28f * s, sz = 0.28f * s, colorHex = 0xFFFFD6E8.toInt(), alpha = 0.7f, unlit = true)
        }
    }

    private fun drawGrahamRock(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        drawMesh(mSphere, tx = wx, ty = wy + 0.25f * s, tz = wz, sx = 2.6f * s, sy = 0.9f * s, sz = 2.0f * s, colorHex = 0xFF4A2E22.toInt())
        drawMesh(mBox, tex = texWafer, tx = wx, ty = wy + 0.95f * s, tz = wz, ry = 18f + variant * 25f, sx = 1.7f * s, sy = 0.32f * s, sz = 1.2f * s, colorHex = 0xFFE0B070.toInt(), uvRepX = 1.5f, uvRepY = 1.5f)
        val c = intArrayOf(0xFFFFD166.toInt(), 0xFFFF8FB8.toInt(), 0xFF8FE8FF.toInt(), 0xFFC7A6FF.toInt())[Math.floorMod(variant, 4)]
        drawMesh(mSphere, tx = wx + 0.7f * s, ty = wy + 1.35f * s, tz = wz + 0.3f * s, sx = 0.32f * s, sy = 0.32f * s, sz = 0.32f * s, colorHex = c)
    }

    private fun drawVolcano(cx: Float, cz: Float) {
        val vx = cx - 6f
        val vz = cz - 190f
        drawMesh(mCone, tx = vx, ty = 26f, tz = vz, sx = 46f, sy = 52f, sz = 46f, colorHex = 0xFF5A3A2A.toInt())
        drawMesh(mCone, tx = vx, ty = 44f, tz = vz, sx = 20f, sy = 18f, sz = 20f, colorHex = 0xFFFF6FA8.toInt(), unlit = true)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = vx + k * 7f, ty = 30f, tz = vz + 14f, rz = k * 18f, sx = 2.4f, sy = 26f, sz = 2.4f, colorHex = 0xFFFF8FB8.toInt(), unlit = true)
        }
        for (i in 0 until 5) {
            val ph = engine.t * 0.6f + i * 1.1f
            drawMesh(mSphere, tx = vx + sin(ph) * 4f, ty = 56f + i * 3.2f, tz = vz, sx = 7f + i * 1.6f, sy = 5f + i * 1.2f, sz = 6f, colorHex = 0xFFE8D8E0.toInt(), alpha = 0.55f, unlit = true)
        }
    }

    private fun drawCrystalCaveWall(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        drawMesh(mSphere, tx = wx, ty = wy + 2.5f * s, tz = wz, sx = 4.2f * s, sy = 5.5f * s, sz = 4.0f * s, colorHex = 0xFF2A1B4A.toInt())
        val cols = intArrayOf(0xFF8FE8FF.toInt(), 0xFFFF8FD8.toInt(), 0xFFC7A6FF.toInt(), 0xFF6FA8FF.toInt())
        for (i in 0 until 4) {
            val c = cols[(variant + i) % cols.size]
            val ox = (i - 1.5f) * 1.1f * s
            drawMesh(mCrystal, tx = wx + ox, ty = wy + (2.4f + (i % 2) * 0.8f) * s, tz = wz + 1.2f * s, rz = (i - 1.5f) * 14f, sx = 1.1f * s, sy = (2.2f + (i % 2) * 0.7f) * s, sz = 1.1f * s, colorHex = c, alpha = 0.92f)
        }
        drawMesh(mTorusFull, tx = wx, ty = wy + 4.6f * s, tz = wz + 1.5f * s, rx = 90f, sx = 1.5f * s, sy = 1.5f * s, sz = 1.5f * s, colorHex = 0xFF4A3A7A.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 4.6f * s, tz = wz + 1.6f * s, sx = 1.1f * s, sy = 1.1f * s, sz = 0.5f * s, colorHex = 0xFFB07CFF.toInt(), unlit = true)
    }

    private fun drawCrystalCeiling(segZ: Float) {
        val cols = intArrayOf(0xFF8FE8FF.toInt(), 0xFFFF8FD8.toInt(), 0xFFC7A6FF.toInt(), 0xFF6FA8FF.toInt())
        for (i in 0 until 7) {
            val x = -9f + i * 3f + sin(i * 1.7f) * 0.8f
            val len = 2.2f + (i % 3) * 1.1f
            drawMesh(mCrystal, tx = x, ty = 12.5f - len * 0.5f, tz = segZ + (i % 2) * 3f, rx = 180f, rz = (i - 3) * 6f, sx = 0.75f, sy = len, sz = 0.75f, colorHex = cols[i % cols.size], alpha = 0.9f)
        }
    }

    // ------------------------------------------------------------------
    // Gingerbread Aurora scenery (level 260)
    // ------------------------------------------------------------------

    /** Snowy gingerbread cottage with an iced roof, glowing windows, a wreath door and warm light. */
    private fun drawGingerCottage(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int, side: Int) {
        val rot = rotYDeg * 0.0174533f
        val c = cos(rot); val sn = sin(rot)
        fun px(lx: Float, lz: Float) = wx + lx * c + lz * sn
        fun pz(lx: Float, lz: Float) = wz - lx * sn + lz * c
        val wallCol = intArrayOf(0xFFB97A45.toInt(), 0xFFC4874E.toInt(), 0xFFAD6E3C.toInt())[Math.floorMod(variant, 3)]
        val roofCol = 0xFF9A5F32.toInt()
        val snowCol = 0xFFF8FBFF.toInt()
        // Snow drift under the cottage.
        drawMesh(mSphere, tx = wx, ty = wy + 0.05f * s, tz = wz, sx = 3.3f * s, sy = 0.45f * s, sz = 2.9f * s, colorHex = 0xFFEAF3FF.toInt(), unlit = true)
        // Walls and dark gingerbread base.
        drawMesh(mBox, tx = wx, ty = wy + 1.45f * s, tz = wz, ry = rotYDeg, sx = 4.4f * s, sy = 2.7f * s, sz = 3.6f * s, colorHex = wallCol)
        drawMesh(mBox, tx = wx, ty = wy + 0.18f * s, tz = wz, ry = rotYDeg, sx = 4.55f * s, sy = 0.36f * s, sz = 3.75f * s, colorHex = 0xFF8A5526.toInt())
        // Icing trim corners.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = px(k * 2.16f * s, 1.82f * s), ty = wy + 1.45f * s, tz = pz(k * 2.16f * s, 1.82f * s), ry = rotYDeg, sx = 0.20f * s, sy = 2.75f * s, sz = 0.18f * s, colorHex = snowCol, unlit = true)
        }
        // Gable roof: two slanted slabs with thick snow icing.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = px(k * 1.08f * s, 0f), ty = wy + 3.42f * s, tz = wz, ry = rotYDeg, rz = -k * 34f, sx = 2.95f * s, sy = 0.30f * s, sz = 4.15f * s, colorHex = roofCol)
            drawMesh(mBox, tx = px(k * 0.98f * s, 0f), ty = wy + 3.66f * s, tz = wz, ry = rotYDeg, rz = -k * 34f, sx = 2.75f * s, sy = 0.20f * s, sz = 4.22f * s, colorHex = snowCol, unlit = true)
            // Icicles along the eave.
            for (i in 0 until 4) {
                val lz = (-1.5f + i * 1.0f) * s
                drawMesh(mCone, tx = px(k * 2.22f * s, lz), ty = wy + 2.92f * s, tz = pz(k * 2.22f * s, lz), rx = 180f, sx = 0.16f * s, sy = 0.42f * s, sz = 0.16f * s, colorHex = 0xFFDCEBFF.toInt(), unlit = true)
            }
        }
        // Snow ridge blobs along the roof peak.
        for (i in 0 until 5) {
            val lz = (-1.8f + i * 0.9f) * s
            drawMesh(mSphere, tx = px(0f, lz), ty = wy + 4.22f * s, tz = pz(0f, lz), sx = 0.62f * s, sy = 0.34f * s, sz = 0.70f * s, colorHex = snowCol, unlit = true)
        }
        // Chimney with snow cap.
        drawMesh(mBox, tx = px(1.35f * s, -0.85f * s), ty = wy + 4.65f * s, tz = pz(1.35f * s, -0.85f * s), ry = rotYDeg, sx = 0.72f * s, sy = 1.55f * s, sz = 0.72f * s, colorHex = roofCol)
        drawMesh(mSphere, tx = px(1.35f * s, -0.85f * s), ty = wy + 5.48f * s, tz = pz(1.35f * s, -0.85f * s), sx = 0.50f * s, sy = 0.24f * s, sz = 0.50f * s, colorHex = snowCol, unlit = true)
        // Glowing warm windows with icing frames on the road-facing wall.
        val winCol = 0xFFFFDC8A.toInt()
        for (k in intArrayOf(-1, 1)) {
            val lx = k * 1.25f * s; val lz = 1.84f * s
            drawMesh(mBox, tx = px(lx, lz), ty = wy + 1.62f * s, tz = pz(lx, lz), ry = rotYDeg, sx = 1.02f * s, sy = 1.08f * s, sz = 0.10f * s, colorHex = 0xFF6B3B22.toInt())
            drawMesh(mBox, tx = px(lx, lz + 0.04f * s), ty = wy + 1.62f * s, tz = pz(lx, lz + 0.04f * s), ry = rotYDeg, sx = 0.84f * s, sy = 0.90f * s, sz = 0.08f * s, colorHex = winCol, unlit = true)
            drawMesh(mBox, tx = px(lx, lz + 0.08f * s), ty = wy + 1.62f * s, tz = pz(lx, lz + 0.08f * s), ry = rotYDeg, sx = 0.09f * s, sy = 0.90f * s, sz = 0.06f * s, colorHex = 0xFFB97A45.toInt())
            drawMesh(mBox, tx = px(lx, lz + 0.08f * s), ty = wy + 1.62f * s, tz = pz(lx, lz + 0.08f * s), ry = rotYDeg, sx = 0.84f * s, sy = 0.10f * s, sz = 0.06f * s, colorHex = 0xFFB97A45.toInt())
            for (dx in intArrayOf(-1, 1)) for (dy in intArrayOf(-1, 1)) {
                drawMesh(mSphere, tx = px(lx + dx * 0.50f * s, lz + 0.06f * s), ty = wy + (1.62f + dy * 0.50f) * s, tz = pz(lx + dx * 0.50f * s, lz + 0.06f * s), sx = 0.10f * s, sy = 0.10f * s, sz = 0.09f * s, colorHex = snowCol, unlit = true)
            }
        }
        // Door with candy cane frame and a green wreath.
        val doorZ = 1.84f * s
        drawMesh(mBox, tx = px(0f, doorZ), ty = wy + 1.05f * s, tz = pz(0f, doorZ), ry = rotYDeg, sx = 1.02f * s, sy = 1.82f * s, sz = 0.12f * s, colorHex = 0xFF6B3B22.toInt())
        drawMesh(mSphere, tx = px(0.30f * s, doorZ + 0.08f * s), ty = wy + 1.0f * s, tz = pz(0.30f * s, doorZ + 0.08f * s), sx = 0.07f * s, sy = 0.07f * s, sz = 0.05f * s, colorHex = 0xFFFFD166.toInt(), unlit = true)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tex = texCane, tx = px(k * 0.68f * s, doorZ + 0.05f * s), ty = wy + 1.05f * s, tz = pz(k * 0.68f * s, doorZ + 0.05f * s), sx = 0.16f * s, sy = 2.0f * s, sz = 0.16f * s, uvRepX = 1f, uvRepY = 2f)
        }
        drawMesh(mTorusFull, tx = px(0f, doorZ + 0.10f * s), ty = wy + 1.86f * s, tz = pz(0f, doorZ + 0.10f * s), sx = 0.34f * s, sy = 0.34f * s, sz = 0.22f * s, colorHex = 0xFF2E8B57.toInt())
        drawMesh(mSphere, tx = px(0f, doorZ + 0.20f * s), ty = wy + 1.68f * s, tz = pz(0f, doorZ + 0.20f * s), sx = 0.14f * s, sy = 0.14f * s, sz = 0.08f * s, colorHex = 0xFFE62B47.toInt(), unlit = true)
        // Gumdrops around the base.
        val gumCols = intArrayOf(0xFFE84D8A.toInt(), 0xFFFF8A3D.toInt(), 0xFF5CE07A.toInt(), 0xFF4DD2FF.toInt(), 0xFFFFD84D.toInt())
        for (i in 0 until 5) {
            val lx = (-2.1f + i * 1.02f) * s
            val lz = 2.15f * s
            val col = gumCols[(i + variant) % gumCols.size]
            drawMesh(mSphere, tx = px(lx, lz), ty = wy + 0.26f * s, tz = pz(lx, lz), sx = 0.30f * s, sy = 0.34f * s, sz = 0.30f * s, colorHex = col)
            drawMesh(mBox, tx = px(lx, lz), ty = wy + 0.06f * s, tz = pz(lx, lz), ry = rotYDeg, sx = 0.46f * s, sy = 0.12f * s, sz = 0.46f * s, colorHex = 0xFFEAF3FF.toInt(), unlit = true)
        }
        // Warm window glow and a pool of warm light on the road.
        val g = nightGlow()
        drawGlow(mSphere, px(0f, 1.5f * s), wy + 1.70f * s, pz(0f, 1.5f * s), 2.5f * s, 2.1f * s, 1.8f * s, 0xFFFFC66E.toInt(), 0.26f * g)
        drawGlow(mSphere, px(0f, 1.9f * s), wy + 1.5f * s, pz(0f, 1.9f * s), 3.5f * s, 2.7f * s, 2.3f * s, 0xFFFFB347.toInt(), 0.13f * g)
        if (side != 0) drawLightPool(side * 6.0f, wz, 4.8f, 5.4f, 0.16f * g, 0xFFFFD08A.toInt())
    }

    /** Frosted snow pine with snow caps and bright ornament balls. */
    private fun drawSnowPine(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 0.55f * s, tz = wz, sx = 0.34f * s, sy = 1.1f * s, sz = 0.34f * s, colorHex = 0xFF6B3B22.toInt())
        val green = intArrayOf(0xFF2E6F55.toInt(), 0xFF35805F.toInt(), 0xFF28624C.toInt())[Math.floorMod(variant, 3)]
        val tierY = floatArrayOf(1.5f, 2.55f, 3.55f)
        val tierH = floatArrayOf(2.0f, 1.75f, 1.45f)
        val tierR = floatArrayOf(1.75f, 1.40f, 1.05f)
        for (i in 0 until 3) {
            drawMesh(mCone, tx = wx, ty = wy + tierY[i] * s, tz = wz, sx = tierR[i] * s, sy = tierH[i] * s, sz = tierR[i] * s, colorHex = green)
            drawMesh(mCone, tx = wx, ty = wy + (tierY[i] + 0.30f) * s, tz = wz, sx = tierR[i] * 0.80f * s, sy = tierH[i] * 0.68f * s, sz = tierR[i] * 0.80f * s, colorHex = 0xFFF4FAFF.toInt(), unlit = true)
        }
        val orn = intArrayOf(0xFFE62B47.toInt(), 0xFFFFD166.toInt(), 0xFF4DD2FF.toInt(), 0xFFFF8FB8.toInt(), 0xFF5CE07A.toInt())
        for (i in 0 until 6) {
            val a = i * 1.13f + variant
            val y = wy + (1.25f + (i % 3) * 0.82f) * s
            val rad = (1.62f - (i % 3) * 0.32f) * s
            drawMesh(mSphere, tx = wx + cos(a) * rad, ty = y, tz = wz + sin(a) * rad, sx = 0.18f * s, sy = 0.18f * s, sz = 0.18f * s, colorHex = orn[(i + variant) % orn.size], unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = wy + 4.42f * s, tz = wz, sx = 0.30f * s, sy = 0.26f * s, sz = 0.30f * s, colorHex = 0xFFF4FAFF.toInt(), unlit = true)
    }

    /** Giant swirl lollipop that glows softly in the night air. */
    private fun drawGiantLollipop(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val g = nightGlow()
        drawMesh(mCylinder, tx = wx, ty = wy + 2.3f * s, tz = wz, sx = 0.14f * s, sy = 4.6f * s, sz = 0.14f * s, colorHex = 0xFFFBF8F2.toInt())
        val headTex = when (Math.floorMod(variant, 3)) { 0 -> texLolliRed; 1 -> texLolliGreen; else -> texRainbowLolli }
        drawMesh(mCylinder, tex = headTex, tx = wx, ty = wy + 5.0f * s, tz = wz, rx = 90f, sx = 1.15f * s, sy = 0.24f * s, sz = 1.15f * s)
        drawMesh(mSphere, tx = wx - 0.28f * s, ty = wy + 5.32f * s, tz = wz + 0.16f * s, sx = 0.24f * s, sy = 0.20f * s, sz = 0.08f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.7f, unlit = true)
        drawGlow(mSphere, wx, wy + 5.0f * s, wz, 1.7f * s, 1.7f * s, 1.7f * s, 0xFFFFD9A0.toInt(), 0.20f * g)
        drawGlow(mSphere, wx, wy + 5.0f * s, wz + 0.1f * s, 2.6f * s, 2.6f * s, 2.6f * s, 0xFFFF8FB8.toInt(), 0.10f * g)
    }

    /** Low snow-topped wooden fence with candy canes at the ends. */
    private fun drawCandyFence(wx: Float, wy: Float, wz: Float, s: Float) {
        val wood = 0xFF9A5F32.toInt()
        val snow = 0xFFF8FBFF.toInt()
        drawMesh(mSphere, tx = wx, ty = wy + 0.04f * s, tz = wz, sx = 1.8f * s, sy = 0.30f * s, sz = 0.8f * s, colorHex = 0xFFEAF3FF.toInt(), unlit = true)
        for (k in -1..1) {
            drawMesh(mBox, tx = wx + k * 1.1f * s, ty = wy + 0.52f * s, tz = wz, sx = 0.18f * s, sy = 1.05f * s, sz = 0.18f * s, colorHex = wood)
            drawMesh(mSphere, tx = wx + k * 1.1f * s, ty = wy + 1.10f * s, tz = wz, sx = 0.19f * s, sy = 0.14f * s, sz = 0.19f * s, colorHex = snow, unlit = true)
        }
        for (y in floatArrayOf(0.42f, 0.82f)) {
            drawMesh(mBox, tx = wx, ty = wy + y * s, tz = wz, sx = 2.8f * s, sy = 0.16f * s, sz = 0.12f * s, colorHex = wood)
            drawMesh(mBox, tx = wx, ty = wy + (y + 0.10f) * s, tz = wz, sx = 2.6f * s, sy = 0.09f * s, sz = 0.14f * s, colorHex = snow, unlit = true)
        }
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tex = texCane, tx = wx + k * 1.45f * s, ty = wy + 0.8f * s, tz = wz + 0.1f * s, rz = -k * 8f, sx = 0.17f * s, sy = 1.65f * s, sz = 0.17f * s, uvRepX = 1f, uvRepY = 2f)
            drawMesh(mSphere, tx = wx + k * 1.55f * s, ty = wy + 1.66f * s, tz = wz + 0.1f * s, sx = 0.24f * s, sy = 0.24f * s, sz = 0.24f * s, colorHex = snow, unlit = true)
        }
    }

    /** Snow mound topped with bright gumdrops. */
    private fun drawSnowMound(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        drawMesh(mSphere, tx = wx, ty = wy + 0.30f * s, tz = wz, sx = 1.6f * s, sy = 0.62f * s, sz = 1.15f * s, colorHex = 0xFFF4FAFF.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx - 0.55f * s, ty = wy + 0.16f * s, tz = wz + 0.25f * s, sx = 0.85f * s, sy = 0.42f * s, sz = 0.80f * s, colorHex = 0xFFE8F2FF.toInt(), unlit = true)
        val set = arrayOf(
            intArrayOf(0xFFE84D8A.toInt(), 0xFFFF8A3D.toInt(), 0xFF5CE07A.toInt()),
            intArrayOf(0xFF4DD2FF.toInt(), 0xFFFFD84D.toInt(), 0xFFE84D8A.toInt()),
            intArrayOf(0xFF5CE07A.toInt(), 0xFFFF8A3D.toInt(), 0xFFB07CFF.toInt()),
            intArrayOf(0xFFFFD84D.toInt(), 0xFF4DD2FF.toInt(), 0xFF5CE07A.toInt())
        )[Math.floorMod(variant, 4)]
        for (i in 0 until 3) {
            val a = i * 2.1f + variant
            val gx = wx + cos(a) * 0.75f * s
            val gz = wz + sin(a) * 0.42f * s
            drawMesh(mSphere, tx = gx, ty = wy + (0.55f + (i % 2) * 0.12f) * s, tz = gz, sx = 0.36f * s, sy = 0.40f * s, sz = 0.36f * s, colorHex = set[i])
            drawMesh(mSphere, tx = gx - 0.08f * s, ty = wy + (0.70f + (i % 2) * 0.12f) * s, tz = gz + 0.1f * s, sx = 0.12f * s, sy = 0.10f * s, sz = 0.10f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.7f, unlit = true)
        }
        drawMesh(mSphere, tx = wx + 0.3f * s, ty = wy + 0.58f * s, tz = wz, sx = 0.95f * s, sy = 0.26f * s, sz = 0.80f * s, colorHex = 0xFFF8FBFF.toInt(), unlit = true)
    }

    // ------------------------------------------------------------------
    // Neon Candy Arcade scenery (level 261)
    // ------------------------------------------------------------------

    /** Glowing retro arcade cabinet with a bright screen, marquee, joystick and coloured light pool. */
    private fun drawArcadeCabinet(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int, side: Int) {
        val rot = rotYDeg * 0.0174533f
        val c = cos(rot); val sn = sin(rot)
        fun px(lx: Float, lz: Float) = wx + lx * c + lz * sn
        fun pz(lx: Float, lz: Float) = wz - lx * sn + lz * c
        val screenCols = intArrayOf(0xFF3BF4FF.toInt(), 0xFFFF4DDA.toInt(), 0xFFFFD84D.toInt(), 0xFF8CFF6B.toInt())
        val screenCol = screenCols[Math.floorMod(variant, screenCols.size)]
        val trimA = if (variant % 2 == 0) 0xFF3BF4FF.toInt() else 0xFFFF4DDA.toInt()
        val trimB = if (variant % 2 == 0) 0xFFFF4DDA.toInt() else 0xFF3BF4FF.toInt()
        val body = 0xFF2A1650.toInt()
        val g = nightGlow()
        drawMesh(mBox, tx = wx, ty = wy + 0.12f * s, tz = wz, ry = rotYDeg, sx = 1.8f * s, sy = 0.24f * s, sz = 1.3f * s, colorHex = 0xFF160B32.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 1.45f * s, tz = wz, ry = rotYDeg, sx = 1.6f * s, sy = 2.9f * s, sz = 1.05f * s, colorHex = body)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = px(k * 0.80f * s, 0.52f * s), ty = wy + 1.55f * s, tz = pz(k * 0.80f * s, 0.52f * s), ry = rotYDeg, sx = 0.10f * s, sy = 2.35f * s, sz = 0.10f * s, colorHex = if (k < 0) trimA else trimB, unlit = true)
        }
        // Marquee sign.
        drawMesh(mBox, tx = px(0f, 0.54f * s), ty = wy + 2.94f * s, tz = pz(0f, 0.54f * s), ry = rotYDeg, sx = 1.42f * s, sy = 0.42f * s, sz = 0.14f * s, colorHex = 0xFF160B32.toInt())
        drawMesh(mBox, tx = px(0f, 0.59f * s), ty = wy + 2.94f * s, tz = pz(0f, 0.59f * s), ry = rotYDeg, sx = 1.18f * s, sy = 0.22f * s, sz = 0.08f * s, colorHex = screenCol, unlit = true)
        // Screen with a bright pixel motif.
        drawMesh(mBox, tx = px(0f, 0.55f * s), ty = wy + 2.08f * s, tz = pz(0f, 0.55f * s), ry = rotYDeg, sx = 1.26f * s, sy = 1.05f * s, sz = 0.10f * s, colorHex = 0xFF0C0620.toInt())
        drawMesh(mBox, tx = px(0f, 0.60f * s), ty = wy + 2.08f * s, tz = pz(0f, 0.60f * s), ry = rotYDeg, sx = 1.06f * s, sy = 0.84f * s, sz = 0.06f * s, colorHex = screenCol, unlit = true)
        drawMesh(mBox, tx = px(0f, 0.64f * s), ty = wy + 2.08f * s, tz = pz(0f, 0.64f * s), ry = rotYDeg, sx = 0.45f * s, sy = 0.45f * s, sz = 0.05f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.78f, unlit = true)
        for (i in 0 until 3) {
            drawMesh(mBox, tx = px((-0.32f + i * 0.32f) * s, 0.66f * s), ty = wy + (1.86f - (i % 2) * 0.28f) * s, tz = pz((-0.32f + i * 0.32f) * s, 0.66f * s), ry = rotYDeg, sx = 0.18f * s, sy = 0.18f * s, sz = 0.05f * s, colorHex = trimB, unlit = true)
        }
        // Sloped control panel with joystick and buttons.
        drawMesh(mBox, tx = px(0f, 0.72f * s), ty = wy + 1.42f * s, tz = pz(0f, 0.72f * s), ry = rotYDeg, rx = -24f, sx = 1.46f * s, sy = 0.22f * s, sz = 0.62f * s, colorHex = 0xFF1E0F3E.toInt())
        drawMesh(mCylinder, tx = px(-0.38f * s, 0.86f * s), ty = wy + 1.74f * s, tz = pz(-0.38f * s, 0.86f * s), sx = 0.06f * s, sy = 0.42f * s, sz = 0.06f * s, colorHex = 0xFFDDDDEE.toInt())
        drawMesh(mSphere, tx = px(-0.38f * s, 0.86f * s), ty = wy + 1.98f * s, tz = pz(-0.38f * s, 0.86f * s), sx = 0.14f * s, sy = 0.14f * s, sz = 0.14f * s, colorHex = 0xFFFF4D6D.toInt(), unlit = true)
        val btnCols = intArrayOf(0xFFFFD84D.toInt(), 0xFF3BF4FF.toInt(), 0xFFFF4DDA.toInt())
        for (i in 0 until 3) {
            drawMesh(mCylinder, tx = px((-0.02f + i * 0.26f) * s, 0.88f * s), ty = wy + 1.56f * s, tz = pz((-0.02f + i * 0.26f) * s, 0.88f * s), sx = 0.11f * s, sy = 0.08f * s, sz = 0.11f * s, colorHex = btnCols[i], unlit = true)
        }
        // Lower coin door glow.
        drawMesh(mBox, tx = px(0f, 0.54f * s), ty = wy + 0.72f * s, tz = pz(0f, 0.54f * s), ry = rotYDeg, sx = 0.72f * s, sy = 0.52f * s, sz = 0.08f * s, colorHex = 0xFF160B32.toInt())
        drawMesh(mBox, tx = px(0f, 0.59f * s), ty = wy + 0.74f * s, tz = pz(0f, 0.59f * s), ry = rotYDeg, sx = 0.42f * s, sy = 0.14f * s, sz = 0.05f * s, colorHex = trimA, unlit = true)
        // Glow halos and a coloured pool on the road.
        drawGlow(mSphere, px(0f, 0.9f * s), wy + 2.1f * s, pz(0f, 0.9f * s), 1.9f * s, 1.7f * s, 1.5f * s, screenCol, 0.30f * g)
        drawGlow(mSphere, px(0f, 0.9f * s), wy + 2.94f * s, pz(0f, 0.9f * s), 1.4f * s, 1.0f * s, 1.0f * s, trimB, 0.28f * g)
        if (side != 0) drawLightPool(side * 6.0f, wz, 4.6f, 5.2f, 0.22f * g, screenCol)
    }

    /** Giant striped candy cane arching over the edge of the neon track, with a neon glow. */
    private fun drawNeonCane(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        val dir = if (side < 0) -1f else 1f
        val g = nightGlow()
        val pink = 0xFFFF5CC8.toInt()
        val cyan = 0xFF3BF4FF.toInt()
        val col = if (side < 0) pink else cyan
        drawMesh(mCylinder, tex = texCane, tx = wx, ty = wy + 2.6f * s, tz = wz, sx = 0.34f * s, sy = 5.2f * s, sz = 0.34f * s, uvRepX = 1f, uvRepY = 4f)
        drawGlow(mSphere, wx, wy + 3.0f * s, wz, 1.5f * s, 3.2f * s, 0.9f * s, col, 0.16f * g)
        val cx = wx + dir * 1.25f * s
        val cy = wy + 5.2f * s
        drawMesh(mTorusHalf, tex = texCane, tx = cx, ty = cy, tz = wz, sx = 1.25f * s, sy = 1.25f * s, sz = 1.25f * s, uvRepX = 4f, uvRepY = 1f)
        drawMesh(mCylinder, tex = texCane, tx = wx + dir * 2.5f * s, ty = wy + 4.55f * s, tz = wz, sx = 0.34f * s, sy = 1.3f * s, sz = 0.34f * s, uvRepX = 1f, uvRepY = 2f)
        drawGlow(mSphere, wx + dir * 1.9f * s, wy + 5.5f * s, wz, 1.6f * s, 1.4f * s, 1.0f * s, col, 0.18f * g)
        // Base pad at the foot of the cane.
        drawMesh(mCylinder, tx = wx, ty = wy + 0.10f * s, tz = wz, sx = 0.75f * s, sy = 0.20f * s, sz = 0.75f * s, colorHex = 0xFF1B0E3A.toInt())
        drawMesh(mTorusFull, tx = wx, ty = wy + 0.22f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.30f * s, colorHex = col, unlit = true)
    }

    /** Low-poly glowing wireframe mountain in neon cyan and magenta. */
    private fun drawWireMountain(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val colA = when (Math.floorMod(variant, 3)) { 0 -> 0xFF3BF4FF.toInt(); 1 -> 0xFFFF4DDA.toInt(); else -> 0xFF9D6BFF.toInt() }
        val colB = when (Math.floorMod(variant, 3)) { 0 -> 0xFFFF4DDA.toInt(); 1 -> 0xFF3BF4FF.toInt(); else -> 0xFFFF4DDA.toInt() }
        val g = nightGlow()
        drawMesh(mCone, tx = wx, ty = wy + 2.9f * s, tz = wz, sx = 3.8f * s, sy = 5.8f * s, sz = 3.8f * s, colorHex = 0xFF200E48.toInt(), alpha = 0.92f, unlit = true)
        val ringY = floatArrayOf(0.9f, 2.1f, 3.3f, 4.5f)
        val ringR = floatArrayOf(3.0f, 2.4f, 1.7f, 1.0f)
        for (i in ringY.indices) {
            drawMesh(mTorusFull, tx = wx, ty = wy + ringY[i] * s, tz = wz, sx = ringR[i] * s, sy = ringR[i] * s, sz = ringR[i] * 0.55f * s, colorHex = if (i % 2 == 0) colA else colB, alpha = 0.85f, unlit = true)
        }
        for (k in 0 until 4) {
            val a = k * 1.5708f + 0.4f
            val dx = cos(a) * 1.45f * s
            val dz = sin(a) * 1.45f * s
            drawMesh(mBox, tx = wx + dx, ty = wy + 2.8f * s, tz = wz + dz, rz = -dx / (1.45f * s) * 22f, ry = -a * 57.3f + 90f, sx = 0.09f * s, sy = 4.6f * s, sz = 0.09f * s, colorHex = colA, unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = wy + 5.85f * s, tz = wz, sx = 0.22f * s, sy = 0.22f * s, sz = 0.22f * s, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 0.12f * s, tz = wz, sx = 3.9f * s, sy = 0.30f * s, sz = 3.0f * s, colorHex = colB, alpha = 0.22f, unlit = true)
        drawGlow(mSphere, wx, wy + 3.0f * s, wz, 2.8f * s, 3.2f * s, 2.0f * s, colA, 0.14f * g)
    }

    /** Big glowing arcade button on the floor beside the neon track. */
    private fun drawArcadePad(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val domeCols = intArrayOf(0xFF4D9DFF.toInt(), 0xFFFF5CC8.toInt(), 0xFFFFC94D.toInt())
        val col = domeCols[Math.floorMod(variant, 3)]
        val g = nightGlow()
        val padSide = if (wx < 0f) -1f else 1f
        drawMesh(mCylinder, tx = wx, ty = wy + 0.12f * s, tz = wz, sx = 1.15f * s, sy = 0.24f * s, sz = 1.15f * s, colorHex = 0xFF1B0E3A.toInt())
        drawMesh(mTorusFull, tx = wx, ty = wy + 0.26f * s, tz = wz, sx = 1.05f * s, sy = 1.05f * s, sz = 0.55f * s, colorHex = col, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 0.36f * s, tz = wz, sx = 0.86f * s, sy = 0.44f * s, sz = 0.86f * s, colorHex = col, unlit = true)
        drawMesh(mSphere, tx = wx - 0.25f * s, ty = wy + 0.62f * s, tz = wz + 0.22f * s, sx = 0.34f * s, sy = 0.16f * s, sz = 0.28f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.7f, unlit = true)
        drawGlow(mSphere, wx, wy + 0.55f * s, wz, 1.5f * s, 1.1f * s, 1.5f * s, col, 0.28f * g)
        drawLightPool(padSide * 6.0f, wz, 3.4f, 4.0f, 0.14f * g, col)
    }

    /** Glowing pixel-ring neon lollipop. */
    private fun drawNeonLollipop(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFF5CC8.toInt(), 0xFF3BF4FF.toInt(), 0xFFFFD84D.toInt())
        val col = cols[Math.floorMod(variant, 3)]
        val col2 = cols[(variant + 1) % 3]
        val g = nightGlow()
        drawMesh(mCylinder, tx = wx, ty = wy + 1.9f * s, tz = wz, sx = 0.13f * s, sy = 3.8f * s, sz = 0.13f * s, colorHex = 0xFF2A1650.toInt())
        drawMesh(mTorusFull, tx = wx, ty = wy + 4.55f * s, tz = wz, sx = 0.92f * s, sy = 0.92f * s, sz = 0.40f * s, colorHex = col, unlit = true)
        drawMesh(mTorusFull, tx = wx, ty = wy + 4.55f * s, tz = wz + 0.05f * s, sx = 0.52f * s, sy = 0.52f * s, sz = 0.34f * s, colorHex = col2, unlit = true)
        drawMesh(mCylinder, tx = wx, ty = wy + 4.55f * s, tz = wz, rx = 90f, sx = 0.26f * s, sy = 0.22f * s, sz = 0.26f * s, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
        for (k in 0 until 4) {
            val a = k * 1.5708f + 0.78f
            drawMesh(mBox, tx = wx + cos(a) * 0.70f * s, ty = wy + 4.55f * s + sin(a) * 0.70f * s, tz = wz + 0.22f * s, ry = 45f, sx = 0.20f * s, sy = 0.20f * s, sz = 0.12f * s, colorHex = col2, unlit = true)
        }
        drawGlow(mSphere, wx, wy + 4.55f * s, wz, 1.8f * s, 1.8f * s, 1.0f * s, col, 0.28f * g)
        drawGlow(mSphere, wx, wy + 4.55f * s, wz, 2.8f * s, 2.8f * s, 1.2f * s, col2, 0.12f * g)
    }

































































    /** Starry night sky with green aurora curtains and snowy peaks for Gingerbread Aurora. */
    private fun drawGingerbreadSky(cx: Float, cz: Float) {
        val starCols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFD8F2FF.toInt(), 0xFFFFF3B0.toInt(), 0xFFBFE8FF.toInt())
        nightStars.forEachIndexed { i, st ->
            if (i % 3 != 2) {
                val tw = 0.5f + 0.5f * sin(engine.t * 2.0f + i * 1.3f)
                val size = st[3] * (0.6f + 0.5f * tw)
                drawMesh(mSphere, tx = cx + st[0], ty = st[1] * 0.92f + 6f, tz = cz - 230f + st[2], sx = size, sy = size, sz = size, colorHex = starCols[i % starCols.size], alpha = 0.5f + 0.5f * tw, unlit = true)
            }
        }
        // Aurora borealis: shimmering green and teal curtains across the upper sky.
        val auroraCols = intArrayOf(0xFF35E39B.toInt(), 0xFF3BD6C8.toInt(), 0xFF7CFFB0.toInt(), 0xFF5AA8FF.toInt())
        for (band in 0 until 3) {
            val z0 = cz - 236f - band * 6f
            for (i in 0 until 30) {
                val x = cx - 145f + i * 10f
                val wave = sin(i * 0.42f + engine.t * 0.35f + band * 1.7f) * 7f
                val h = (30f + 12f * sin(i * 0.31f + band * 2.1f + engine.t * 0.22f)) * (1f - band * 0.18f)
                val y = 96f + wave * 0.7f + band * 7f
                val col = auroraCols[(i / 5 + band) % auroraCols.size]
                drawMesh(mBox, tx = x, ty = y, tz = z0, rz = (i % 5 - 2) * 3f, sx = 7.5f, sy = h, sz = 1.2f, colorHex = col, alpha = 0.24f, unlit = true)
                drawMesh(mBox, tx = x + 2f, ty = y - 2f, tz = z0 + 0.6f, rz = (i % 5 - 2) * 3f, sx = 3.2f, sy = h * 0.82f, sz = 0.9f, colorHex = auroraCols[(i / 5 + band + 1) % auroraCols.size], alpha = 0.30f, unlit = true)
            }
        }
        drawMesh(mSphere, tx = cx, ty = 78f, tz = cz - 246f, sx = 150f, sy = 30f, sz = 2f, colorHex = 0xFF55E6B0.toInt(), alpha = 0.10f, unlit = true)
        // Soft rounded snow hills along the horizon.
        for (i in 0 until 4) {
            val mx = cx - 108f + i * 72f
            val mh = 15f + (i % 2) * 6f
            drawMesh(mSphere, tx = mx, ty = 2f, tz = cz - 205f, sx = 36f, sy = mh, sz = 16f, colorHex = 0xFF8FADDC.toInt(), alpha = 0.7f, unlit = true)
            drawMesh(mSphere, tx = mx - 8f, ty = 6f, tz = cz - 204f, sx = 17f, sy = mh * 0.75f, sz = 12f, colorHex = 0xFFE4F0FF.toInt(), alpha = 0.88f, unlit = true)
        }
    }

    /** Synthwave sky for Neon Candy Arcade: stars, neon ceiling grid panels, constellation and pixel candy. */
    private fun drawNeonArcadeSky(cx: Float, cz: Float) {
        val starCols = intArrayOf(0xFFFFFFFF.toInt(), 0xFF9DF3FF.toInt(), 0xFFFFB0F0.toInt(), 0xFFFFF3A0.toInt(), 0xFFC7B0FF.toInt())
        nightStars.forEachIndexed { i, st ->
            if (i % 2 == 0) {
                val tw = 0.5f + 0.5f * sin(engine.t * 2.2f + i * 1.5f)
                val size = st[3] * (0.55f + 0.5f * tw)
                drawMesh(mSphere, tx = cx + st[0], ty = st[1], tz = cz - 215f + st[2], sx = size, sy = size, sz = size, colorHex = starCols[i % starCols.size], alpha = 0.45f + 0.5f * tw, unlit = true)
            }
        }
        // Floating neon grid ceiling panels overhead.
        val panelCols = intArrayOf(0xFF3BF4FF.toInt(), 0xFFFF4DDA.toInt())
        data class Panel(val py: Float, val x: Float, val z: Float, val rx: Float, val rz: Float, val ci: Int, val w: Float, val d: Float)
        val panels = listOf(
            Panel(39f, -27f, cz - 105f, 14f, -10f, 0, 40f, 15f),
            Panel(38f, 28f, cz - 100f, 16f, 9f, 1, 38f, 14f),
            Panel(54f, 0f, cz - 175f, 8f, 0f, 2, 42f, 14f)
        )
        for (p in panels) {
            val pc = panelCols[p.ci % panelCols.size]
            drawMesh(mBox, tx = cx + p.x, ty = p.py, tz = p.z, rx = p.rx, rz = p.rz, sx = p.w, sy = 0.20f, sz = p.d, colorHex = 0xFF140A32.toInt(), alpha = 0.9f, unlit = true)
            for (k in -2..2) {
                val offX = k * p.w / 5.4f
                drawMesh(mBox, tx = cx + p.x + offX, ty = p.py - 0.14f, tz = p.z, rx = p.rx, rz = p.rz, sx = 0.28f, sy = 0.10f, sz = p.d, colorHex = pc, alpha = 0.9f, unlit = true)
            }
            for (k in -2..2) {
                val offZ = k * p.d / 5.2f
                drawMesh(mBox, tx = cx + p.x, ty = p.py - 0.14f, tz = p.z + offZ, rx = p.rx, rz = p.rz, sx = p.w, sy = 0.10f, sz = 0.28f, colorHex = pc, alpha = 0.9f, unlit = true)
            }
            drawMesh(mSphere, tx = cx + p.x, ty = p.py - 2f, tz = p.z, sx = p.w * 0.6f, sy = 5f, sz = p.d * 0.6f, colorHex = pc, alpha = 0.10f, unlit = true)
        }
        // Constellation lines between bright stars.
        val pts = arrayOf(
            floatArrayOf(-22f, 58f), floatArrayOf(-6f, 66f), floatArrayOf(12f, 61f),
            floatArrayOf(25f, 70f), floatArrayOf(10f, 75f), floatArrayOf(-3f, 71f)
        )
        val links = arrayOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 1 to 5, 2 to 4)
        for ((a, b) in links) {
            val ax = cx + pts[a][0]; val ay = pts[a][1]
            val bx = cx + pts[b][0]; val by = pts[b][1]
            val len = kotlin.math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay))
            val ang = kotlin.math.atan2((by - ay).toDouble(), (bx - ax).toDouble()).toFloat() * 57.2958f
            drawMesh(mBox, tx = (ax + bx) * 0.5f, ty = (ay + by) * 0.5f, tz = cz - 228f, rz = ang, sx = len, sy = 0.16f, sz = 0.16f, colorHex = 0xFF9DF3FF.toInt(), alpha = 0.55f, unlit = true)
        }
        for ((idx, p) in pts.withIndex()) {
            val tw = 0.6f + 0.4f * sin(engine.t * 2.4f + idx * 1.2f)
            drawMesh(mSphere, tx = cx + p[0], ty = p[1], tz = cz - 227f, sx = 1.5f * tw, sy = 1.5f * tw, sz = 1.5f * tw, colorHex = 0xFFFFF3A0.toInt(), unlit = true)
            drawMesh(mSphere, tx = cx + p[0], ty = p[1], tz = cz - 227.5f, sx = 3.2f * tw, sy = 3.2f * tw, sz = 1.5f, colorHex = 0xFFFFD84D.toInt(), alpha = 0.16f, unlit = true)
        }
        // Floating pixel candy and neon stars.
        val floatCols = intArrayOf(0xFF3BF4FF.toInt(), 0xFFFF4DDA.toInt(), 0xFFFFD84D.toInt(), 0xFF9D6BFF.toInt())
        for (i in 0 until 14) {
            val bx = cx + ((i * 47) % 190 - 95) * 1.05f
            val by = 50f + ((i * 29) % 52) + sin(engine.t * 0.9f + i) * 1.8f
            val bz = cz - 175f - (i % 3) * 14f
            val col = floatCols[i % floatCols.size]
            if (i % 3 == 0) {
                drawMesh(mBox, tx = bx, ty = by, tz = bz, rx = 45f, sx = 2.4f, sy = 0.9f, sz = 0.5f, colorHex = col, unlit = true)
                drawMesh(mBox, tx = bx, ty = by, tz = bz, rx = 45f, rz = 90f, sx = 0.9f, sy = 2.4f, sz = 0.5f, colorHex = col, unlit = true)
            } else {
                drawMesh(mSphere, tx = bx, ty = by, tz = bz, sx = 1.3f, sy = 1.3f, sz = 1.3f, colorHex = col, unlit = true)
            }
        }
    }

    private fun drawCrystalCaveSky(cx: Float, cz: Float) {
        drawMesh(mBox, tx = cx, ty = 58f, tz = cz - 150f, sx = 300f, sy = 26f, sz = 120f, colorHex = 0xFF1E1238.toInt(), unlit = true)
        val cols = intArrayOf(0xFF8FE8FF.toInt(), 0xFFFF8FD8.toInt(), 0xFFC7A6FF.toInt(), 0xFF6FA8FF.toInt())
        for (i in 0 until 16) {
            val x = cx - 105f + i * 14f
            val len = 10f + (i % 4) * 5f
            drawMesh(mCrystal, tx = x, ty = 46f - len * 0.5f, tz = cz - 120f - (i % 3) * 14f, rx = 180f, rz = (i % 5 - 2) * 8f, sx = 3.2f, sy = len, sz = 3.2f, colorHex = cols[i % cols.size], alpha = 0.9f)
        }
        for (side in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = cx + side * 62f, ty = 20f, tz = cz - 150f, sx = 40f, sy = 90f, sz = 140f, colorHex = 0xFF241A3A.toInt(), unlit = true)
            for (i in 0 until 6) {
                drawMesh(mCrystal, tx = cx + side * (40f + (i % 2) * 5f), ty = 8f + i * 7f, tz = cz - 110f - i * 9f, rz = side * (10f + i * 3f), sx = 4.5f, sy = 13f + (i % 3) * 4f, sz = 4.5f, colorHex = cols[(i + (if (side < 0) 1 else 2)) % cols.size], alpha = 0.9f)
            }
        }
    }

    private fun drawBobaSky(cx: Float, cz: Float) {
        val starCols = intArrayOf(0xFFFFFF, 0xFFE8D8FF.toInt(), 0xFFFFE0B0.toInt(), 0xFFB8E8FF.toInt())
        nightStars.forEachIndexed { i, st ->
            if (i % 2 == 0) {
                val tw = 0.5f + 0.5f * sin(engine.t * 2.0f + i * 1.3f)
                val size = st[3] * (0.6f + 0.5f * tw)
                drawMesh(mSphere, tx = cx + st[0], ty = st[1], tz = cz - 210f + st[2], sx = size, sy = size, sz = size, colorHex = starCols[i % starCols.size], alpha = 0.5f + 0.5f * tw, unlit = true)
            }
        }
        drawMesh(mSphere, tx = cx + 78f, ty = 86f, tz = cz - 235f, sx = 16f, sy = 16f, sz = 16f, colorHex = 0xFFFFE8B0.toInt(), unlit = true)
        drawMesh(mSphere, tx = cx + 78f, ty = 86f, tz = cz - 234f, sx = 24f, sy = 24f, sz = 24f, colorHex = 0xFFFFD166.toInt(), alpha = 0.16f, unlit = true)
        for (i in 0 until 7) {
            val x = cx - 96f + i * 32f
            val h = 22f + (i % 3) * 7f
            drawMesh(mBox, tx = x, ty = h * 0.5f, tz = cz - 190f, sx = 20f, sy = h, sz = 10f, colorHex = 0xFF2A1B3A.toInt(), unlit = true)
            drawMesh(mCone, tx = x, ty = h + 4f, tz = cz - 190f, sx = 26f, sy = 8f, sz = 14f, colorHex = 0xFF3A2448.toInt(), unlit = true)
        }
        for (row in 0 until 3) {
            val y0 = 62f - row * 9f
            val z0 = cz - 170f - row * 14f
            for (i in 0 until 11) {
                val u = i / 10f
                val x = cx - 95f + u * 190f
                val y = y0 - 4f * sin(u * PI.toFloat())
                drawMesh(mSphere, tx = x, ty = y, tz = z0, sx = 1.5f, sy = 1.9f, sz = 1.5f, colorHex = if (i % 2 == 0) 0xFFFF8A3D.toInt() else 0xFFFFC04D.toInt(), unlit = true)
                drawMesh(mSphere, tx = x, ty = y, tz = z0, sx = 2.6f, sy = 2.6f, sz = 2.6f, colorHex = 0xFFFFB347.toInt(), alpha = 0.16f, unlit = true)
            }
        }
    }

    private fun drawMarshmallowSky(cx: Float, cz: Float) {
        drawVolcano(cx, cz)
        for (side in intArrayOf(-1, 1)) {
            for (k in 0 until 2) {
                val x = cx + side * (46f + k * 26f)
                val z = cz - 150f - k * 24f
                val h = 44f - k * 8f
                drawMesh(mCylinder, tx = x, ty = h * 0.5f, tz = z, sx = 4.5f, sy = h, sz = 4.5f, colorHex = decorCol(0xFFFF9EC4.toInt()), alpha = 0.9f, unlit = true)
                drawMesh(mSphere, tx = x, ty = h, tz = z, sx = 11f, sy = 7f, sz = 11f, colorHex = decorCol(0xFFFFF0F6.toInt()), unlit = true)
                drawMesh(mSphere, tx = x - 5f, ty = h - 2f, tz = z, sx = 6f, sy = 4.5f, sz = 6f, colorHex = decorCol(0xFFFFE0EE.toInt()), unlit = true)
                drawMesh(mSphere, tx = x + 5f, ty = h - 2f, tz = z, sx = 6f, sy = 4.5f, sz = 6f, colorHex = decorCol(0xFFFFE0EE.toInt()), unlit = true)
            }
        }
    }

    private fun drawIceCreamSky(cx: Float, cz: Float) {
        val rainbowCols = intArrayOf(0xFFFF8AA5.toInt(), 0xFFFFB784.toInt(), 0xFFFFEA8A.toInt(), 0xFF9DF0B8.toInt(), 0xFF8BE2FF.toInt(), 0xFFC7B8FF.toInt())
        for (arc in 0 until 2) {
            val bx = cx + if (arc == 0) -62f else 66f
            rainbowCols.forEachIndexed { i, c ->
                val r = 34f - i * 1.7f + arc * 4f
                drawMesh(mTorusHalf, tx = bx, ty = 4f, tz = cz - 190f, sx = r, sy = r * 0.8f, sz = 3f, colorHex = decorCol(c), alpha = 0.8f, unlit = true)
            }
        }
        for (side in intArrayOf(-1, 1)) {
            val bx = cx + side * 44f
            val by = 20f
            val bz = cz - 118f
            drawMesh(mSphere, tx = bx, ty = by - 10f, tz = bz, sx = 26f, sy = 7f, sz = 14f, colorHex = decorCol(0xFFFFF4FA.toInt()), unlit = true)
            drawMesh(mSphere, tx = bx - 10f, ty = by - 11f, tz = bz + 2f, sx = 14f, sy = 5f, sz = 10f, colorHex = decorCol(0xFFFFF4FA.toInt()), unlit = true)
            drawMesh(mSphere, tx = bx + 10f, ty = by - 11f, tz = bz - 2f, sx = 14f, sy = 5f, sz = 10f, colorHex = decorCol(0xFFFFF4FA.toInt()), unlit = true)
            drawMesh(mCone, tex = texWaffleCone, tx = bx, ty = by - 1f, tz = bz, rx = 180f, sx = 15f, sy = 22f, sz = 15f, uvRepX = 3f, uvRepY = 3f)
            drawMesh(mCylinder, tx = bx, ty = by + 9.5f, tz = bz, sx = 16f, sy = 2.2f, sz = 16f, colorHex = 0xFF6B3A23.toInt())
            drawMesh(mSphere, tx = bx - 6f, ty = by + 14f, tz = bz + 1f, sx = 8.5f, sy = 8f, sz = 8.5f, colorHex = 0xFFFFB3D1.toInt())
            drawMesh(mSphere, tx = bx + 6f, ty = by + 14.5f, tz = bz - 1f, sx = 8.5f, sy = 8f, sz = 8.5f, colorHex = 0xFFFFF3D6.toInt())
            drawMesh(mSphere, tx = bx, ty = by + 21f, tz = bz, sx = 9f, sy = 8.5f, sz = 9f, colorHex = 0xFFFFE8C8.toInt())
            drawMesh(mSphere, tx = bx, ty = by + 29f, tz = bz, sx = 2.8f, sy = 2.8f, sz = 2.8f, colorHex = 0xFFE62B47.toInt())
            drawMesh(mCylinder, tx = bx + 0.6f, ty = by + 32.5f, tz = bz, rz = 18f, sx = 0.5f, sy = 4.2f, sz = 0.5f, colorHex = 0xFF5A7A2A.toInt())
            drawMesh(mCylinder, tx = bx - 8f, ty = by + 24f, tz = bz, rz = 24f, sx = 1.4f, sy = 13f, sz = 1.4f, colorHex = 0xFFD9A066.toInt())
            drawMesh(mCylinder, tx = bx + 8f, ty = by + 24f, tz = bz, rz = -22f, sx = 1.4f, sy = 13f, sz = 1.4f, colorHex = 0xFFD9A066.toInt())
        }
        val bCols = intArrayOf(0xFFFF5C7A.toInt(), 0xFFFF8FB8.toInt(), 0xFFFFB347.toInt(), 0xFF9BE8FF.toInt())
        for (i in 0 until 7) {
            val bx = cx + ((i * 47) % 150 - 75) * 1.05f
            val by = 58f + ((i * 23) % 34) + sin(engine.t * 1.1f + i) * 2.2f
            val bz = cz - 160f - (i % 3) * 16f
            drawMesh(mSphere, tx = bx, ty = by, tz = bz, sx = 3.4f, sy = 4.4f, sz = 3.4f, colorHex = decorCol(bCols[i % bCols.size]), unlit = true)
            drawMesh(mCylinder, tx = bx, ty = by - 6f, tz = bz, sx = 0.12f, sy = 8f, sz = 0.12f, colorHex = decorCol(0xFFFFFFFF.toInt()), alpha = 0.6f, unlit = true)
        }
    }

    /** Dims and warms unlit sky colours (clouds, rainbows, balloons) with the time of day. */
    private fun decorCol(hex: Int): Int {
        if (!cycleActive) return hex
        val dim = cycleDecorDim
        val warm = cycleDecorWarm * 0.45f
        var r = ((hex shr 16) and 0xFF) / 255f
        var g = ((hex shr 8) and 0xFF) / 255f
        var b = (hex and 0xFF) / 255f
        r = (r * (1f - warm) + 1.00f * warm) * dim
        g = (g * (1f - warm) + 0.56f * warm) * dim
        b = (b * (1f - warm) + 0.42f * warm) * dim
        return (0xFF shl 24) or
            (r.coerceIn(0f, 1f) * 255f).toInt().shl(16) or
            (g.coerceIn(0f, 1f) * 255f).toInt().shl(8) or
            (b.coerceIn(0f, 1f) * 255f).toInt()
    }

    /** Smooth 0..1 ramp. */
    private fun smooth01(x: Float): Float {
        val c = x.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    /** 1 during the day, 0 during the night, with smooth sunrise and sunset ramps. */
    private fun dayAmount(t: Float): Float = when {
        t < 0.08f -> smooth01((t + 0.08f) / 0.16f)
        t <= 0.42f -> 1f
        t < 0.58f -> 1f - smooth01((t - 0.42f) / 0.16f)
        t <= 0.92f -> 0f
        else -> smooth01((t - 0.92f) / 0.16f)
    }

    /**
     * Works out the sky, fog, water and light colours for the current time of day.
     * Night themes, Boba Lantern Lane and Crystal Cavern keep their own fixed look.
     */
    private fun updateDayNightCycle() {
        val ti = engine.activeThemeIndex
        val t = engine.dayCycle
        val fixedCave = ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX
        val fixedNight = GameCatalog.isFixedNightTheme(ti) && !fixedCave
        cycleActive = !fixedNight && !fixedCave
        if (!cycleActive) {
            cycleDay = if (fixedCave) 1f else 0f
            cycleNight = if (fixedNight) 1f else 0f
            cycleSunset = 0f
            cycleDecorDim = 1f
            cycleDecorWarm = 0f
            engine.fogRgb.copyInto(cycleFog)
            engine.skyTintRgb.copyInto(cycleSky)
            engine.waterRgb.copyInto(cycleWater)
            cycleAmbient[0] = 0.72f; cycleAmbient[1] = 0.72f; cycleAmbient[2] = 0.72f
            cycleSun[0] = 0.85f; cycleSun[1] = 0.81f; cycleSun[2] = 0.76f
            cycleLightDir[0] = -0.45f; cycleLightDir[1] = 0.85f; cycleLightDir[2] = 0.35f
            return
        }
        val day = dayAmount(t)
        val night = 1f - day
        val sunset = (max(0f, 1f - abs(t - 0.5f) / 0.11f) + max(0f, 1f - min(t, 1f - t) / 0.09f)).coerceIn(0f, 1f)
        cycleDay = day
        cycleNight = night
        cycleSunset = sunset
        cycleDecorDim = 0.38f + 0.62f * day
        cycleDecorWarm = sunset

        // Sky tint: theme colour by day, warm at sunset, deep blue at night.
        val nightSky = floatArrayOf(0.18f, 0.20f, 0.42f)
        val sunsetSky = floatArrayOf(1.0f, 0.72f, 0.62f)
        for (i in 0..2) {
            val base = engine.skyTintRgb[i]
            val c = base * day + base * nightSky[i] * night
            cycleSky[i] = c * (1f - 0.35f * sunset) + base * sunsetSky[i] * 0.35f * sunset
        }

        // Fog: theme fog by day, warm at sunset, dark blue at night.
        val nightFog = floatArrayOf(0.10f, 0.12f, 0.30f)
        val sunsetFog = floatArrayOf(0.95f, 0.55f, 0.45f)
        for (i in 0..2) {
            val c = engine.fogRgb[i] * day + nightFog[i] * night
            cycleFog[i] = c * (1f - 0.35f * sunset) + sunsetFog[i] * 0.35f * sunset
        }

        // Water: theme water by day, dark blue at night.
        val nightWater = floatArrayOf(0.25f, 0.30f, 0.55f)
        for (i in 0..2) {
            val w = engine.waterRgb[i]
            cycleWater[i] = w * day + w * nightWater[i] * night
        }

        // Ambient and sun/moon light colours.
        val ambDay = floatArrayOf(0.72f, 0.72f, 0.72f)
        val ambNight = floatArrayOf(0.30f, 0.34f, 0.54f)
        val ambSunset = floatArrayOf(0.62f, 0.42f, 0.36f)
        val sunDay = floatArrayOf(0.85f, 0.81f, 0.76f)
        val sunNight = floatArrayOf(0.22f, 0.26f, 0.46f)
        val sunSunset = floatArrayOf(0.95f, 0.55f, 0.32f)
        for (i in 0..2) {
            val a = ambDay[i] * day + ambNight[i] * night
            cycleAmbient[i] = a * (1f - 0.5f * sunset) + ambSunset[i] * 0.5f * sunset
            val s = sunDay[i] * day + sunNight[i] * night
            cycleSun[i] = s * (1f - 0.6f * sunset) + sunSunset[i] * 0.6f * sunset
        }

        // Light direction: the sun moves across the sky by day, the moon takes over at night.
        val ang = t * 2f * PI.toFloat()
        val sunX = cos(ang) * 0.75f
        val sunY = 0.30f + 0.70f * max(0f, sin(ang))
        val sunZ = 0.35f
        val lx = sunX * day + 0.40f * night
        val ly = sunY * day + 0.78f * night
        val lz = sunZ * day + 0.42f * night
        val len = kotlin.math.sqrt(lx * lx + ly * ly + lz * lz).coerceAtLeast(0.001f)
        cycleLightDir[0] = lx / len
        cycleLightDir[1] = ly / len
        cycleLightDir[2] = lz / len
    }

    /** Small warm road lanterns and pools of light along the track on cycle levels at night. */
    private fun drawCycleNightLights() {
        if (!cycleActive) return
        val a = smooth01((cycleNight - 0.05f) / 0.45f)
        if (a <= 0.01f) return
        val cz = engine.camPos[2]
        val startZ = floor((cz - 4f) / 12f) * 12f
        for (i in 0 until 13) {
            val z = startZ - i * 12f
            for (side in intArrayOf(-1, 1)) {
                val x = side * 11.2f
                val sway = sin(engine.t * 1.6f + z * 0.25f + side) * 0.12f
                val oy = 3.15f + sway
                // Post on the curb, then the warm glowing lantern.
                drawMesh(mCylinder, tx = x, ty = 2.0f, tz = z, sx = 0.14f, sy = 1.9f, sz = 0.14f, colorHex = 0xFF7A4A3A.toInt(), alpha = 0.9f)
                drawMesh(mSphere, tx = x, ty = oy, tz = z, sx = 0.42f, sy = 0.50f, sz = 0.42f, colorHex = 0xFFFFF0B0.toInt(), alpha = a, unlit = true)
                drawGlow(mSphere, x, oy, z, 1.15f, 1.15f, 1.15f, 0xFFFFB347.toInt(), 0.34f * a)
                drawGlow(mSphere, x, oy, z, 2.1f, 2.1f, 2.1f, 0xFFFF9A3D.toInt(), 0.14f * a)
                // Warm pool on the road beside each lantern, so the lanes stay easy to read.
                drawLightPool(side * 5.6f, z, 4.2f, 5.2f, 0.22f * a, 0xFFFFD08A.toInt())
            }
        }
    }

    /** Fireflies that glow beside the track on cycle levels at night. */
    private fun drawCycleNightLife() {
        val cx = engine.camPos[0]
        val cz = engine.camPos[2]
        val t = engine.t
        val a = ((cycleNight - 0.25f) / 0.75f).coerceIn(0f, 1f)
        GLES30.glDepthMask(false)
        for (i in 0 until 24) {
            val side = if (i % 2 == 0) -1f else 1f
            val ph = t * 0.9f + i * 1.37f
            val x = cx + side * (12f + ((i * 7) % 14)) + sin(ph * 0.6f) * 0.8f
            val z = cz - 4f - ((i * 13) % 50)
            val y = 2.2f + 2.2f * (0.5f + 0.5f * sin(ph * 1.2f))
            val glow = 0.5f + 0.5f * sin(ph * 2.4f)
            val sz = 0.10f + 0.07f * glow
            drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = if (i % 3 == 0) 0xFFFFF3B0.toInt() else 0xFFFFE066.toInt(), alpha = a * (0.35f + 0.55f * glow), unlit = true)
        }
        GLES30.glDepthMask(true)
    }

    private fun drawNewThemeLife() {
        val cx = engine.camPos[0]
        val cz = engine.camPos[2]
        val t = engine.t
        val ti = engine.activeThemeIndex
        GLES30.glDepthMask(false)
        when (ti) {
            GameCatalog.ICE_CREAM_THEME_INDEX -> {
                val cols = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 0xFF4CC9F0.toInt(), 0xFF06D6A0.toInt(), 0xFFB07CFF.toInt(), 0xFFFFFFFF.toInt())
                for (i in 0 until 30) {
                    val fall = (t * 1.8f + i * 0.83f) % 11f
                    val x = cx + (((i * 41) % 44) - 22) * 1.0f + sin(t * 0.8f + i) * 0.6f
                    val z = cz - 4f - ((i * 17) % 52)
                    val y = 11.5f - fall
                    drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 80f + i * 37f) % 360f, rz = 30f + sin(t * 2f + i) * 25f, sx = 0.28f, sy = 0.09f, sz = 0.12f, colorHex = cols[i % cols.size], unlit = true)
                }
            }
            GameCatalog.BOBA_THEME_INDEX -> {
                val cols = intArrayOf(0xFFFFD166.toInt(), 0xFFFF8A3D.toInt(), 0xFFFF5C5C.toInt(), 0xFFFFE8B0.toInt())
                for (i in 0 until 28) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 0.9f + i * 0.77f) % 5f
                    val k = rise / 5f
                    val x = side * (16.8f + ((i * 9) % 12)) + sin(t * 0.7f + i) * 0.5f
                    val z = cz - 4f - ((i * 15) % 52)
                    val y = 3.2f + rise
                    val tw = 0.5f + 0.5f * sin(t * 2.8f + i * 1.7f)
                    val sz = 0.12f + 0.10f * tw
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = (1f - k) * (0.4f + 0.5f * tw), unlit = true)
                }
            }
            GameCatalog.MARSHMALLOW_THEME_INDEX -> {
                val cols = intArrayOf(0xFFFFB3D1.toInt(), 0xFFFF8FB8.toInt(), 0xFFFFF0F6.toInt(), 0xFFFFD166.toInt())
                for (i in 0 until 28) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 1.5f + i * 0.91f) % 5.5f
                    val k = rise / 5.5f
                    val x = side * (13.5f + ((i * 11) % 16)) + sin(t + i) * 0.4f
                    val z = cz - 4f - ((i * 13) % 54)
                    val y = 1.0f + rise
                    val sz = 0.16f + 0.12f * (1f - k)
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = 0.55f * (1f - k * 0.6f), unlit = true)
                }
            }
            GameCatalog.CRYSTAL_CAVE_THEME_INDEX -> {
                val cols = intArrayOf(0x8FE8FF, 0xFF8FD8, 0xC7A6FF, 0x6FA8FF, 0xFFFFFF)
                for (i in 0 until 26) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * 0.8f + i * 0.63f) % 5f
                    val k = rise / 5f
                    val x = side * (13.5f + ((i * 9) % 14)) + sin(t * 0.8f + i) * 0.4f
                    val z = cz - 4f - ((i * 17) % 52)
                    val y = 2.2f + rise
                    val tw = 0.5f + 0.5f * sin(t * 2.4f + i * 1.3f)
                    val sz = 0.16f + 0.10f * tw
                    drawMesh(mCrystal, tx = x, ty = y, tz = z, ry = (t * 70f + i * 43f) % 360f, sx = sz, sy = sz * 1.7f, sz = sz, colorHex = cols[i % cols.size], alpha = (1f - k) * (0.4f + 0.5f * tw), unlit = true)
                }
            }
            GameCatalog.GINGERBREAD_THEME_INDEX -> {
                // Soft falling snow and tiny shimmering aurora sparkles.
                val flakeCols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFE8F4FF.toInt(), 0xFFD6ECFF.toInt())
                for (i in 0 until 42) {
                    val fall = (t * (1.7f + (i % 3) * 0.4f) + i * 0.83f) % 12f
                    val x = cx + (((i * 41) % 44) - 22) * 1.05f + sin(t * 0.8f + i * 1.3f) * 0.9f
                    val z = cz - 4f - ((i * 17) % 54)
                    val y = 12.5f - fall
                    val sz = 0.10f + (i % 3) * 0.04f
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = flakeCols[i % flakeCols.size], alpha = 0.55f + 0.3f * sin(t * 2f + i), unlit = true)
                }
                for (i in 0 until 10) {
                    val tw = 0.5f + 0.5f * sin(t * 1.6f + i * 1.1f)
                    val x = cx + ((i * 37) % 60 - 30) * 1.2f
                    val z = cz - 20f - ((i * 23) % 40)
                    val y = 8f + sin(t * 0.7f + i) * 2.5f
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.12f + 0.08f * tw, sy = 0.12f + 0.08f * tw, sz = 0.12f + 0.08f * tw, colorHex = 0xFF6BFFB8.toInt(), alpha = 0.35f * tw, unlit = true)
                }
            }
            GameCatalog.NEON_ARCADE_THEME_INDEX -> {
                // Rising neon pixels and sparkles beside the track.
                val cols = intArrayOf(0xFF3BF4FF.toInt(), 0xFFFF4DDA.toInt(), 0xFFFFD84D.toInt(), 0xFF9D6BFF.toInt())
                for (i in 0 until 30) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val rise = (t * (0.9f + (i % 3) * 0.3f) + i * 0.77f) % 6f
                    val k = rise / 6f
                    val x = side * (11.5f + ((i * 9) % 14)) + sin(t * 0.6f + i) * 0.4f
                    val z = cz - 4f - ((i * 15) % 52)
                    val y = 0.6f + rise
                    val tw = 0.5f + 0.5f * sin(t * 3f + i * 1.7f)
                    val sz = 0.10f + 0.08f * tw
                    if (i % 4 == 0) {
                        drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 90f + i * 31f) % 360f, sx = sz * 2.2f, sy = sz * 2.2f, sz = sz * 2.2f, colorHex = cols[i % cols.size], alpha = (1f - k) * (0.5f + 0.4f * tw), unlit = true)
                    } else {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = sz, sy = sz, sz = sz, colorHex = cols[i % cols.size], alpha = (1f - k) * (0.45f + 0.45f * tw), unlit = true)
                    }
                }
            }
        }
        GLES30.glDepthMask(true)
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
    private var uAmbientColor = 0; private var uSunColor = 0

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
        uAmbientColor = GLES30.glGetUniformLocation(prog, "uAmbientColor")
        uSunColor = GLES30.glGetUniformLocation(prog, "uSunColor")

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
        GLES30.glUniform3f(uAmbientColor, 0.72f, 0.72f, 0.72f)
        GLES30.glUniform3f(uSunColor, 0.85f, 0.81f, 0.76f)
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
