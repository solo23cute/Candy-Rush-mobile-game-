package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.data.CandyCrystalDef
import com.example.data.CandyWeather
import com.example.data.CrystalCharacterDef
import com.example.data.CrystalCrownKind
import com.example.data.CrystalRarity
import com.example.data.CrystalShape
import com.example.data.GameCatalog
import com.example.data.GameMode
import com.example.data.PetBodyKind
import com.example.data.PhysicsConfig
import com.example.data.RushFeatures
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
    // Bundled approved Companion Puffle GLBs, uploaded lazily on the GL thread.
    private val companionModelMeshes = mutableMapOf<String, GpuMesh>()
    private val companionModelTextures = mutableMapOf<String, Int>()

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
        companionModelMeshes.clear()
        companionModelTextures.clear()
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
            if (GameCatalog.isPictureTheme(engine.activeThemeIndex) || GameCatalog.isFestivalLevel(engine.activeLevelIndex)) drawNewThemeLife()
            if (cycleActive && cycleNight > 0.25f) drawCycleNightLife()
            if (cycleNight > 0.05f) drawCycleNightLights()
            drawHero()
            drawPet()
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
            ti == GameCatalog.GINGERBREAD_THEME_INDEX || ti == GameCatalog.NEON_ARCADE_THEME_INDEX ||
            ti == GameCatalog.GUMMY_JUNGLE_THEME_INDEX || ti == GameCatalog.CHURRO_CANYON_THEME_INDEX ||
            ti == GameCatalog.PANCAKE_HILLS_THEME_INDEX || ti == GameCatalog.COTTON_CARNIVAL_THEME_INDEX ||
            ti == GameCatalog.COVE_BOARDWALK_THEME_INDEX || ti == GameCatalog.DONUT_FACTORY_THEME_INDEX ||
            ti == GameCatalog.PATISSERIE_CITY_THEME_INDEX ||
            ti == GameCatalog.FROST_GROTTO_THEME_INDEX ||
            ti == GameCatalog.CLOUD_KINGDOM_THEME_INDEX ||
            ti == GameCatalog.MUSHROOM_GROVE_THEME_INDEX ||
            ti == GameCatalog.RAINBOW_FALLS_THEME_INDEX ||
            ti == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX ||
            ti == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX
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
                    GameCatalog.GUMMY_JUNGLE_THEME_INDEX -> 0xFF8FE2F0.toInt()
                    GameCatalog.CHURRO_CANYON_THEME_INDEX -> 0xFFF8CFA0.toInt()
                    GameCatalog.PANCAKE_HILLS_THEME_INDEX -> 0xFFFFD9A0.toInt()
                    GameCatalog.COTTON_CARNIVAL_THEME_INDEX -> 0xFFA6DCFA.toInt()
                    GameCatalog.COVE_BOARDWALK_THEME_INDEX -> 0xFF9BE4FA.toInt()
                    GameCatalog.DONUT_FACTORY_THEME_INDEX -> 0xFFEAC6AA.toInt()
                    GameCatalog.PATISSERIE_CITY_THEME_INDEX -> 0xFFB6E0FA.toInt()
                    GameCatalog.FROST_GROTTO_THEME_INDEX -> 0xFF12285A.toInt()
                    GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> 0xFF7CC8FF.toInt()
                    GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> 0xFF123848.toInt()
                    GameCatalog.RAINBOW_FALLS_THEME_INDEX -> 0xFFA6DCFF.toInt()
                    GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> 0xFF1A1454.toInt()
                    GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> 0xFFFFD2A0.toInt()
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
        } else if (ti == GameCatalog.GUMMY_JUNGLE_THEME_INDEX) {
            drawGummyJungleSky(cx, cz)
        } else if (ti == GameCatalog.CHURRO_CANYON_THEME_INDEX) {
            drawChurroSky(cx, cz)
        } else if (ti == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
            drawPancakeSky(cx, cz)
        } else if (ti == GameCatalog.COTTON_CARNIVAL_THEME_INDEX) {
            drawCarnivalSky(cx, cz)
        } else if (ti == GameCatalog.COVE_BOARDWALK_THEME_INDEX) {
            drawCoveBoardwalkSky(cx, cz)
        } else if (ti == GameCatalog.DONUT_FACTORY_THEME_INDEX) {
            drawDonutFactorySky(cx, cz)
        } else if (ti == GameCatalog.PATISSERIE_CITY_THEME_INDEX) {
            drawPatisserieCitySky(cx, cz)
        } else if (ti == GameCatalog.FROST_GROTTO_THEME_INDEX) {
            drawFrostGrottoSky(cx, cz)
        } else if (ti == GameCatalog.CLOUD_KINGDOM_THEME_INDEX) {
            drawCloudKingdomSky(cx, cz)
        } else if (ti == GameCatalog.MUSHROOM_GROVE_THEME_INDEX) {
            drawMushroomGroveSky(cx, cz)
        } else if (ti == GameCatalog.RAINBOW_FALLS_THEME_INDEX) {
            drawRainbowFallsSky(cx, cz)
        } else if (ti == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX) {
            drawStarlightDreamlandSky(cx, cz)
        } else if (ti == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX) {
            drawCelestialTempleSky(cx, cz)
        } else {
            // Pastel rainbow arch on right & center horizon
            val rainbowCols = intArrayOf(0xFF8AA5, 0xFFB784, 0xFFEA8A, 0x9DF0B8, 0x8BE2FF, 0xC7B8FF)
            rainbowCols.forEachIndexed { i, c ->
                val r = 46f - i * 2.2f
                drawMesh(mTorusHalf, tx = cx + 28f, ty = -2f, tz = cz - 225f, sx = r, sy = r * 0.85f, sz = 4f, colorHex = decorCol(c), alpha = 0.72f, unlit = true)
            }
            if (ti == GameCatalog.ICE_CREAM_THEME_INDEX) drawIceCreamSky(cx, cz)
        }
        if (cycleActive && ti != GameCatalog.DONUT_FACTORY_THEME_INDEX && ti != GameCatalog.COVE_BOARDWALK_THEME_INDEX &&
            ti != GameCatalog.PATISSERIE_CITY_THEME_INDEX &&
            ti != GameCatalog.FROST_GROTTO_THEME_INDEX &&
            ti != GameCatalog.CLOUD_KINGDOM_THEME_INDEX &&
            ti != GameCatalog.MUSHROOM_GROVE_THEME_INDEX &&
            ti != GameCatalog.RAINBOW_FALLS_THEME_INDEX &&
            ti != GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX &&
            ti != GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX
        ) {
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
            ti != GameCatalog.GINGERBREAD_THEME_INDEX && ti != GameCatalog.NEON_ARCADE_THEME_INDEX && ti != GameCatalog.GUMMY_JUNGLE_THEME_INDEX &&
            ti != GameCatalog.CHURRO_CANYON_THEME_INDEX && ti != GameCatalog.PANCAKE_HILLS_THEME_INDEX && ti != GameCatalog.COTTON_CARNIVAL_THEME_INDEX &&
            ti != GameCatalog.COVE_BOARDWALK_THEME_INDEX && ti != GameCatalog.DONUT_FACTORY_THEME_INDEX && ti != GameCatalog.PATISSERIE_CITY_THEME_INDEX &&
            ti != GameCatalog.FROST_GROTTO_THEME_INDEX && ti != GameCatalog.CLOUD_KINGDOM_THEME_INDEX &&
            ti != GameCatalog.MUSHROOM_GROVE_THEME_INDEX && ti != GameCatalog.RAINBOW_FALLS_THEME_INDEX &&
            ti != GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX && ti != GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX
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
            ti != GameCatalog.GINGERBREAD_THEME_INDEX && ti != GameCatalog.NEON_ARCADE_THEME_INDEX && ti != GameCatalog.COTTON_CARNIVAL_THEME_INDEX &&
            ti != GameCatalog.COVE_BOARDWALK_THEME_INDEX && ti != GameCatalog.DONUT_FACTORY_THEME_INDEX && ti != GameCatalog.PATISSERIE_CITY_THEME_INDEX &&
            ti != GameCatalog.FROST_GROTTO_THEME_INDEX && ti != GameCatalog.CLOUD_KINGDOM_THEME_INDEX &&
            ti != GameCatalog.MUSHROOM_GROVE_THEME_INDEX && ti != GameCatalog.RAINBOW_FALLS_THEME_INDEX &&
            ti != GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX && ti != GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX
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

        // Three themed material bands form the candy road; six fine guides subdivide them
        // into seven full-width steering lanes later in this segment renderer.
        val laneW = PhysicsConfig.ROAD_W / 3f
        val artDirectedFestival = GameCatalog.isFestivalLevel(engine.activeLevelIndex)
        val iceCreamTheme = ti == GameCatalog.ICE_CREAM_THEME_INDEX
        val bobaTheme = ti == GameCatalog.BOBA_THEME_INDEX
        val marshTheme = ti == GameCatalog.MARSHMALLOW_THEME_INDEX
        val crystalTheme = ti == GameCatalog.CRYSTAL_CAVE_THEME_INDEX
        val gingerTheme = ti == GameCatalog.GINGERBREAD_THEME_INDEX
        val neonTheme = ti == GameCatalog.NEON_ARCADE_THEME_INDEX
        val jungleTheme = ti == GameCatalog.GUMMY_JUNGLE_THEME_INDEX
        val churroTheme = ti == GameCatalog.CHURRO_CANYON_THEME_INDEX
        val pancakeTheme = ti == GameCatalog.PANCAKE_HILLS_THEME_INDEX
        val carnivalTheme = ti == GameCatalog.COTTON_CARNIVAL_THEME_INDEX
        val coveTheme = ti == GameCatalog.COVE_BOARDWALK_THEME_INDEX
        val factoryTheme = ti == GameCatalog.DONUT_FACTORY_THEME_INDEX
        val patisserieTheme = ti == GameCatalog.PATISSERIE_CITY_THEME_INDEX
        val frostTheme = ti == GameCatalog.FROST_GROTTO_THEME_INDEX
        val cloudTheme = ti == GameCatalog.CLOUD_KINGDOM_THEME_INDEX
        val mushroomTheme = ti == GameCatalog.MUSHROOM_GROVE_THEME_INDEX
        val fallsTheme = ti == GameCatalog.RAINBOW_FALLS_THEME_INDEX
        val starlightTheme = ti == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX
        val templeTheme = ti == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX
        val extendedTheme = ti in GameCatalog.NEW_SETS_THEME_FIRST..80
        val crystalFamily = GameCatalog.isCrystalTheme(ti)
        val newestTheme = frostTheme || cloudTheme || mushroomTheme || fallsTheme || starlightTheme || templeTheme
        val pictureTheme = iceCreamTheme || bobaTheme || marshTheme || crystalTheme || gingerTheme || neonTheme ||
            jungleTheme || churroTheme || pancakeTheme || carnivalTheme || coveTheme || factoryTheme || patisserieTheme ||
            newestTheme || extendedTheme || artDirectedFestival || crystalFamily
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
                jungleTheme -> 0xFF4CC85C.toInt()
                churroTheme -> 0xFFD9984C.toInt()
                pancakeTheme -> 0xFFE3B36C.toInt()
                carnivalTheme -> 0xFFF28FB6.toInt()
                coveTheme -> 0xFFF4A6C4.toInt()
                factoryTheme -> 0xFF7A4A2E.toInt()
                patisserieTheme -> 0xFFF7E4C4.toInt()
                frostTheme -> 0xFFDCEBFF.toInt()
                cloudTheme -> 0xFFBFE8FF.toInt()
                mushroomTheme -> 0xFF2E6A4A.toInt()
                fallsTheme -> 0xFFB8F0D0.toInt()
                starlightTheme -> 0xFFC8B8F0.toInt()
                templeTheme -> 0xFFD8B88A.toInt()
                extendedTheme || artDirectedFestival || crystalFamily -> GameCatalog.THEMES[ti].sponge
                else -> 0xFF9FD8FF.toInt()
            }
            val centerCol = when {
                iceCreamTheme -> 0xFFF7D9A8.toInt()
                bobaTheme -> 0xFFC89A6A.toInt()
                marshTheme -> 0xFFE8B87A.toInt()
                gingerTheme -> 0xFFF8FBFF.toInt()
                neonTheme -> 0xFF241250.toInt()
                jungleTheme -> 0xFFE8455E.toInt()
                churroTheme -> 0xFFE6AE60.toInt()
                pancakeTheme -> 0xFFF0C983.toInt()
                carnivalTheme -> 0xFFF6A6C4.toInt()
                coveTheme -> 0xFFF7E6B0.toInt()
                factoryTheme -> 0xFF6B3E26.toInt()
                patisserieTheme -> 0xFFFBEFD6.toInt()
                frostTheme -> 0xFF9FD8FF.toInt()
                cloudTheme -> 0xFF8FD8FF.toInt()
                mushroomTheme -> 0xFF4E7A5A.toInt()
                fallsTheme -> 0xFF8FE8C8.toInt()
                starlightTheme -> 0xFFA898E8.toInt()
                templeTheme -> 0xFFF0D8B0.toInt()
                extendedTheme || artDirectedFestival || crystalFamily -> GameCatalog.THEMES[ti].spongeLight
                else -> 0xFFC8B0FF.toInt()
            }
            if (gingerTheme || jungleTheme || churroTheme || pancakeTheme || carnivalTheme || coveTheme || factoryTheme || patisserieTheme || newestTheme || extendedTheme || artDirectedFestival || crystalFamily) {
                // Flat jelly, churro, pancake or carnival plank lanes.
                drawMesh(mBox, tx = -laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = outerCol, unlit = true)
                drawMesh(mBox, tx = 0f, ty = -0.01f, tz = sz, sx = laneW, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = centerCol, unlit = true)
                drawMesh(mBox, tx = laneW, ty = -0.02f, tz = sz, sx = laneW, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = outerCol, unlit = true)
                if (gingerTheme) {
                    // Soft blue groove at each lane edge.
                    for (d in intArrayOf(-1, 1)) {
                        drawMesh(mBox, tx = d * laneW * 0.96f, ty = 0.075f, tz = sz, sx = 0.16f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFC6DAF2.toInt(), alpha = 0.7f, unlit = true)
                    }
                } else if (jungleTheme) {
                    // Glossy jelly highlight stripe down the center of each lane.
                    for (lx in floatArrayOf(-laneW, 0f, laneW)) {
                        drawMesh(mBox, tx = lx - 0.55f, ty = 0.10f, tz = sz, sx = 0.16f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.22f, unlit = true)
                    }
                } else if (churroTheme) {
                    // Ridged golden churro sticks running along each lane.
                    for (lx in floatArrayOf(-laneW, 0f, laneW)) {
                        for (k in -1..1) {
                            drawMesh(mCylinder, tx = lx + k * 0.68f - 0.28f, ty = 0.10f, tz = sz, rx = 90f, sx = 0.30f, sy = PhysicsConfig.SEG_LEN, sz = 0.30f, colorHex = 0xFFB87A36.toInt(), unlit = true)
                            drawMesh(mCylinder, tx = lx + k * 0.68f + 0.10f, ty = 0.11f, tz = sz, rx = 90f, sx = 0.22f, sy = PhysicsConfig.SEG_LEN, sz = 0.22f, colorHex = 0xFFF2C88A.toInt(), unlit = true)
                        }
                    }
                } else if (pancakeTheme) {
                    // Golden pancake surface with amber syrup swirls and soft pancake rings.
                    for (lx in floatArrayOf(-laneW, 0f, laneW)) {
                        drawMesh(mBox, tx = lx, ty = 0.10f, tz = sz, sx = 0.12f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFC98A3E.toInt(), alpha = 0.55f, unlit = true)
                        val ringZ = sz + (if (lx == 0f) 0.8f else -0.8f)
                        drawMesh(mCylinder, tx = lx + (if (lx == 0f) 0f else 0.1f * (if (lx < 0) -1 else 1)), ty = 0.10f, tz = ringZ, sx = laneW * 0.72f, sy = 0.03f, sz = 0.55f, colorHex = 0xFFD9A052.toInt(), alpha = 0.5f, unlit = true)
                    }
                } else if (carnivalTheme) {
                    // Pink wooden planks with cross seams and light blue boards.
                    for (k in 0 until 3) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 3f) * (k + 0.5f)
                        drawMesh(mBox, tx = 0f, ty = 0.10f, tz = zz, sx = PhysicsConfig.ROAD_W - 0.1f, sy = 0.03f, sz = 0.10f, colorHex = 0xFFD66C98.toInt(), alpha = 0.6f, unlit = true)
                    }
                    val segIdx = Math.round(-sz / PhysicsConfig.SEG_LEN)
                    if (segIdx % 2 == 0) {
                        drawMesh(mBox, tx = 0f, ty = 0.105f, tz = sz, sx = laneW - 0.55f, sy = 0.035f, sz = 1.5f, colorHex = 0xFF9FD6EE.toInt(), unlit = true)
                    } else {
                        drawMesh(mBox, tx = laneW * (if (segIdx % 4 == 1) 1f else -1f), ty = 0.105f, tz = sz, sx = laneW - 0.55f, sy = 0.035f, sz = 1.5f, colorHex = 0xFF9FD6EE.toInt(), unlit = true)
                    }
                } else if (coveTheme) {
                    // Pastel boardwalk planks: blue, pink and pale yellow boards across each lane.
                    val segIdx = Math.round(-sz / PhysicsConfig.SEG_LEN)
                    for (k in 0 until 3) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 3f) * (k + 0.5f)
                        for (d in intArrayOf(-1, 1)) {
                            val col = if ((segIdx + k + (if (d > 0) 1 else 0)) % 2 == 0) 0xFF8FD9E8.toInt() else 0xFFF4A6C4.toInt()
                            drawMesh(mBox, tx = d * laneW, ty = 0.105f, tz = zz, sx = laneW - 0.22f, sy = 0.035f, sz = 1.35f, colorHex = col, unlit = true)
                        }
                        drawMesh(mBox, tx = 0f, ty = 0.105f, tz = zz, sx = laneW - 0.22f, sy = 0.03f, sz = 0.10f, colorHex = 0xFFD9B87A.toInt(), alpha = 0.55f, unlit = true)
                    }
                } else if (factoryTheme) {
                    // Glossy chocolate lanes with soft ripples.
                    for (lx in floatArrayOf(-laneW, 0f, laneW)) {
                        drawMesh(mBox, tx = lx, ty = 0.10f, tz = sz, sx = laneW - 0.55f, sy = 0.03f, sz = 0.22f, colorHex = 0xFF9A623E.toInt(), alpha = 0.55f, unlit = true)
                        drawMesh(mBox, tx = lx - 0.35f, ty = 0.105f, tz = sz - 1.2f, sx = laneW * 0.55f, sy = 0.03f, sz = 0.10f, colorHex = 0xFFA66C46.toInt(), alpha = 0.5f, unlit = true)
                    }
                } else if (patisserieTheme) {
                    // Vanilla cream lanes with wafer plank insets and cream seams.
                    val segIdx = Math.round(-sz / PhysicsConfig.SEG_LEN)
                    for (k in 0 until 2) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 2f) * (k + 0.5f)
                        for (d in intArrayOf(-1, 1)) {
                            drawMesh(mBox, tex = texWafer, tx = d * laneW, ty = 0.105f, tz = zz, sx = laneW - 0.3f, sy = 0.035f, sz = 2.1f, colorHex = 0xFFF2D9A8.toInt(), uvRepX = 2f, uvRepY = 1.4f, unlit = true)
                        }
                        if ((k + segIdx) % 2 == 0) {
                            drawMesh(mBox, tex = texWafer, tx = 0f, ty = 0.105f, tz = zz, sx = laneW - 0.3f, sy = 0.035f, sz = 2.1f, colorHex = 0xFFF2D9A8.toInt(), uvRepX = 2f, uvRepY = 1.4f, unlit = true)
                        }
                    }
                    drawMesh(mBox, tx = 0f, ty = 0.10f, tz = sz, sx = laneW - 0.6f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFF6E2.toInt(), alpha = 0.4f, unlit = true)
                }
            } else if (newestTheme) {
                drawNewestLanes(sz, laneW, ti)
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

        if (crystalFamily) drawCrystalSegmentDesign(sz, ti)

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
                jungleTheme -> 0xFFFFF3D6.toInt()
                churroTheme -> 0xFF9A6428.toInt()
                pancakeTheme -> 0xFFFFE9B8.toInt()
                carnivalTheme -> 0xFFE62B47.toInt()
                frostTheme -> 0xFF6AC8FF.toInt()
                cloudTheme -> 0xFFFFD166.toInt()
                mushroomTheme -> 0xFF4A8A4A.toInt()
                fallsTheme -> 0xFFFF7AD8.toInt()
                starlightTheme -> 0xFFFFE08A.toInt()
                templeTheme -> 0xFFE8C078.toInt()
                else -> 0xFF8FE8FF.toInt()
            }
            val divColR = when {
                iceCreamTheme -> 0xFFFFC2DC.toInt()
                bobaTheme -> 0xFFE8C8A0.toInt()
                marshTheme -> 0xFFFF8FB8.toInt()
                gingerTheme -> 0xFFE62B47.toInt()
                neonTheme -> 0xFFFF4DDA.toInt()
                jungleTheme -> 0xFFFFF3D6.toInt()
                churroTheme -> 0xFF9A6428.toInt()
                pancakeTheme -> 0xFFFFE9B8.toInt()
                carnivalTheme -> 0xFFE62B47.toInt()
                frostTheme -> 0xFF9FE0FF.toInt()
                cloudTheme -> 0xFF9FDCFF.toInt()
                mushroomTheme -> 0xFF8CFF9E.toInt()
                fallsTheme -> 0xFF7AD8FF.toInt()
                starlightTheme -> 0xFFFFF3B0.toInt()
                templeTheme -> 0xFF58E0FF.toInt()
                else -> 0xFFFF8FD8.toInt()
            }
            if (gingerTheme || jungleTheme || churroTheme || pancakeTheme || carnivalTheme || coveTheme || factoryTheme || patisserieTheme || newestTheme) {
                // New picture themes: rope, churro ridge, pancake cream, candy ropes or sprinkle borders between lanes.
                if (newestTheme) {
                    drawNewestDivider(sz, laneW, ti)
                } else {
                    for (d in intArrayOf(-1, 1)) {
                        val bx = d * laneW * 0.5f
                        if (factoryTheme) {
                        // Pink icing strip with rainbow sprinkles along each lane edge.
                        drawMesh(mBox, tx = bx, ty = 0.10f, tz = sz, sx = 0.40f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFF48FB0.toInt(), unlit = true)
                        val spCols = intArrayOf(0xFF7FD8E8.toInt(), 0xFFFFF0A8.toInt(), 0xFFB6E8B0.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt())
                        for (k in 0 until 5) {
                            val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 5f) * (k + 0.5f)
                            drawMesh(mBox, tx = bx + (if (k % 2 == 0) 0.08f else -0.10f), ty = 0.16f, tz = zz, ry = (k * 53f + d * 30f), rz = 70f, sx = 0.30f, sy = 0.07f, sz = 0.09f, colorHex = spCols[(k + if (d > 0) 2 else 0) % spCols.size], unlit = true)
                        }
                    } else if (coveTheme || patisserieTheme) {
                        // Twisted pastel candy rope between the lanes.
                        drawMesh(mCylinder, tex = texCane, tx = bx, ty = 0.16f, tz = sz, rx = 90f, sx = 0.22f, sy = PhysicsConfig.SEG_LEN, sz = 0.22f, colorHex = if (patisserieTheme) 0xFFFFE6EE.toInt() else 0xFFFFF0E2.toInt(), uvRepX = 1f, uvRepY = 5f)
                    } else if (gingerTheme || carnivalTheme) {
                        drawMesh(mCylinder, tex = texCane, tx = bx, ty = 0.16f, tz = sz, rx = 90f, sx = 0.20f, sy = PhysicsConfig.SEG_LEN, sz = 0.20f, uvRepX = 1f, uvRepY = 5f)
                    } else if (jungleTheme) {
                        drawMesh(mBox, tx = bx, ty = 0.10f, tz = sz, sx = 0.20f, sy = 0.07f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFEFFFD8.toInt(), alpha = 0.85f, unlit = true)
                        drawMesh(mBox, tx = bx, ty = 0.09f, tz = sz, sx = 0.52f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF2E8B3E.toInt(), alpha = 0.35f, unlit = true)
                    } else if (churroTheme) {
                        drawMesh(mCylinder, tx = bx - 0.14f, ty = 0.14f, tz = sz, rx = 90f, sx = 0.24f, sy = PhysicsConfig.SEG_LEN, sz = 0.24f, colorHex = 0xFF9A6428.toInt(), unlit = true)
                        drawMesh(mCylinder, tx = bx + 0.14f, ty = 0.16f, tz = sz, rx = 90f, sx = 0.20f, sy = PhysicsConfig.SEG_LEN, sz = 0.20f, colorHex = 0xFFF2C88A.toInt(), unlit = true)
                    } else {
                        drawMesh(mCylinder, tx = bx - 0.12f, ty = 0.13f, tz = sz, rx = 90f, sx = 0.22f, sy = PhysicsConfig.SEG_LEN, sz = 0.22f, colorHex = 0xFFFFE9B8.toInt(), unlit = true)
                        drawMesh(mCylinder, tx = bx + 0.12f, ty = 0.13f, tz = sz, rx = 90f, sx = 0.22f, sy = PhysicsConfig.SEG_LEN, sz = 0.22f, colorHex = 0xFFFFE9B8.toInt(), unlit = true)
                        drawMesh(mBox, tx = bx, ty = 0.11f, tz = sz, sx = 0.20f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFB5651D.toInt(), unlit = true)
                    }
                }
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
                jungleTheme -> 0xFFFFF0D0.toInt()
                churroTheme -> 0xFFFFF0D0.toInt()
                pancakeTheme -> 0xFFFFE6B0.toInt()
                carnivalTheme -> 0xFFFFF0F6.toInt()
                coveTheme -> 0xFFFFF6EC.toInt()
                factoryTheme -> 0xFFF48FB0.toInt()
                patisserieTheme -> 0xFFFFE6EE.toInt()
                frostTheme -> 0xFFB8D0F0.toInt()
                cloudTheme -> 0xFFFFD166.toInt()
                mushroomTheme -> 0xFFB08A5A.toInt()
                fallsTheme -> 0xFF7AD8FF.toInt()
                starlightTheme -> 0xFFD8B47A.toInt()
                templeTheme -> 0xFFB8A88A.toInt()
                else -> 0xFF3A2A5A.toInt()
            }
            val glowCol = when {
                iceCreamTheme -> 0xFFFFC2DC.toInt()
                bobaTheme -> 0xFFFFB347.toInt()
                marshTheme -> 0xFFFF6FA8.toInt()
                gingerTheme -> 0xFFFF5A5A.toInt()
                neonTheme -> 0xFF32F5FF.toInt()
                jungleTheme -> 0xFFFFE066.toInt()
                churroTheme -> 0xFFFFD9A0.toInt()
                pancakeTheme -> 0xFFB5651D.toInt()
                carnivalTheme -> 0xFFFF7AB8.toInt()
                coveTheme -> 0xFFFFFFFF.toInt()
                factoryTheme -> 0xFFFFF0F8.toInt()
                patisserieTheme -> 0xFFFFC2DC.toInt()
                frostTheme -> 0xFF7AD8FF.toInt()
                cloudTheme -> 0xFF7AD8FF.toInt()
                mushroomTheme -> 0xFFFFB84A.toInt()
                fallsTheme -> 0xFFFF9EE0.toInt()
                starlightTheme -> 0xFFFFE066.toInt()
                templeTheme -> 0xFF58E0FF.toInt()
                else -> 0xFF8FE8FF.toInt()
            }
            for (s in intArrayOf(-1, 1)) {
                if (coveTheme) {
                    // White rope fence with round posts along the boardwalk edge.
                    drawMesh(mCylinder, tx = s * (halfW + 0.36f), ty = 0.62f, tz = sz, rx = 90f, sx = 0.16f, sy = PhysicsConfig.SEG_LEN, sz = 0.16f, colorHex = 0xFFFFF6EC.toInt())
                    for (p in 0 until 5) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 5f) * (p + 0.5f)
                        drawMesh(mCylinder, tx = s * (halfW + 0.36f), ty = 0.55f, tz = zz, sx = 0.34f, sy = 1.1f, sz = 0.34f, colorHex = 0xFFF5EAE2.toInt())
                        drawMesh(mSphere, tx = s * (halfW + 0.36f), ty = 1.20f, tz = zz, sx = 0.40f, sy = 0.34f, sz = 0.40f, colorHex = 0xFFFFFBF6.toInt())
                    }
                } else if (factoryTheme) {
                    // Pink sprinkle trim along the chocolate lanes.
                    drawMesh(mBox, tx = s * (halfW + 0.30f), ty = 0.16f, tz = sz, sx = 0.46f, sy = 0.26f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFF48FB0.toInt())
                    val spCols = intArrayOf(0xFF7FD8E8.toInt(), 0xFFFFF0A8.toInt(), 0xFFB6E8B0.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt())
                    for (k in 0 until 9) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 9f) * (k + 0.5f)
                        drawMesh(mBox, tx = s * (halfW + 0.30f), ty = 0.30f, tz = zz, rz = 68f, sx = 0.30f, sy = 0.08f, sz = 0.09f, colorHex = spCols[(k + if (s > 0) 2 else 0) % spCols.size], unlit = true)
                    }
                } else if (gingerTheme || jungleTheme || churroTheme || carnivalTheme || patisserieTheme) {
                    // Red-and-white candy cane rope rails along the track edge.
                    drawMesh(
                        mCylinder, tex = texCane,
                        tx = s * (halfW + 0.32f), ty = 0.24f, tz = sz,
                        rx = 90f, sx = 0.42f, sy = PhysicsConfig.SEG_LEN, sz = 0.42f,
                        colorHex = railCol, uvRepX = 1f, uvRepY = 6f
                    )
                } else if (newestTheme) {
                    drawNewestRail(s, halfW, sz, ti, glowCol)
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
            } else if (jungleTheme) {
                // Dense rows of rainbow jellybeans along both track edges.
                val beanCols = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 0xFF4CC9F0.toInt(), 0xFF06D6A0.toInt(), 0xFFFF8A3D.toInt(), 0xFFB07CFF.toInt())
                for (s in intArrayOf(-1, 1)) {
                    for (k in 0 until 9) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 9f) * (k + 0.5f)
                        val col = beanCols[(k * 2 + (if (s > 0) 3 else 0)) % beanCols.size]
                        drawMesh(mSphere, tx = s * (halfW + 0.95f + (k % 2) * 0.28f), ty = 0.24f, tz = zz, ry = k * 47f + s * 25f, sx = 0.42f, sy = 0.26f, sz = 0.28f, colorHex = col, unlit = true)
                        if (k % 2 == 0) {
                            drawMesh(mSphere, tx = s * (halfW + 1.42f), ty = 0.20f, tz = zz + 0.4f, ry = k * 33f, sx = 0.34f, sy = 0.22f, sz = 0.24f, colorHex = beanCols[(k * 2 + 1 + (if (s > 0) 2 else 0)) % beanCols.size], unlit = true)
                        }
                    }
                }
            } else if (carnivalTheme) {
                // Pink strands of tiny lights hanging under the rails.
                val bulbs = intArrayOf(0xFFFFF3B0.toInt(), 0xFFFF9EC4.toInt(), 0xFF9DF3FF.toInt(), 0xFFFFFFFF.toInt())
                for (s in intArrayOf(-1, 1)) {
                    for (k in 0 until 4) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 4f) * (k + 0.5f)
                        drawMesh(mSphere, tx = s * (halfW + 0.62f), ty = 0.36f, tz = zz, sx = 0.14f, sy = 0.14f, sz = 0.14f, colorHex = bulbs[(k + if (s > 0) 2 else 0) % bulbs.size], unlit = true)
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
        if (coveTheme) {
            // Sparkling turquoise sea with white foam lines beside the boardwalk.
            drawMesh(mPlane, tx = 0f, ty = -0.32f, tz = sz, rx = -90f, sx = 180f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFF3FC8DE.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 7.6f, ty = -0.27f, tz = sz, sx = 0.9f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFBFF2F6.toInt(), alpha = 0.65f, unlit = true)
                drawMesh(mBox, tx = s * 10.4f, ty = -0.27f, tz = sz, sx = 0.5f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF9AE6EE.toInt(), alpha = 0.5f, unlit = true)
                drawMesh(mBox, tx = s * 21.5f, ty = -0.28f, tz = sz, sx = 12f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF57D2E4.toInt(), unlit = true)
            }
        } else if (factoryTheme) {
            // Warm factory floor with tiled seams and chocolate splashes.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFD9B89A.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 10.8f, ty = -0.04f, tz = sz, sx = 2.2f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFC8A688.toInt(), unlit = true)
                drawMesh(mBox, tx = s * 12.4f, ty = -0.04f, tz = sz, sx = 0.2f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF9A7A60.toInt(), alpha = 0.7f, unlit = true)
            }
        } else if (patisserieTheme) {
            // Pastel cream street and pink sidewalks beside the cake street.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFF6E2D2.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 9.6f, ty = -0.03f, tz = sz, sx = 4.8f, sy = 0.06f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFD6E4.toInt(), unlit = true)
                drawMesh(mBox, tx = s * 7.35f, ty = 0.02f, tz = sz, sx = 0.42f, sy = 0.12f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFA6C4.toInt(), unlit = true)
                drawMesh(mBox, tx = s * 12.1f, ty = 0.02f, tz = sz, sx = 0.30f, sy = 0.10f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFC2DC.toInt(), unlit = true)
            }
        } else if (jungleTheme) {
            // Bright green jungle grass with a chocolate-brown river running along both banks.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFF58C85A.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 17.6f, ty = -0.06f, tz = sz, sx = 4.2f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF7A4A24.toInt(), unlit = true)
                drawMesh(mBox, tx = s * 17.0f, ty = -0.04f, tz = sz, sx = 0.7f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF9A5E30.toInt(), alpha = 0.8f, unlit = true)
                drawMesh(mBox, tx = s * 10.6f, ty = -0.03f, tz = sz, sx = 1.6f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF4BB352.toInt(), unlit = true)
            }
        } else if (churroTheme) {
            // Golden sand banks with a dark chocolate river on both sides.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFE8B56A.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 15.8f, ty = -0.06f, tz = sz, sx = 4.6f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF6B3E22.toInt(), unlit = true)
                drawMesh(mBox, tx = s * 15.1f, ty = -0.04f, tz = sz, sx = 0.7f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF8A532E.toInt(), alpha = 0.85f, unlit = true)
                drawMesh(mBox, tx = s * 10.5f, ty = -0.03f, tz = sz, sx = 1.5f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFD9A052.toInt(), unlit = true)
            }
        } else if (pancakeTheme) {
            // Autumn orange fields with amber syrup rivers on both sides.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFE8A83E.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 15.4f, ty = -0.06f, tz = sz, sx = 4.6f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFB5651D.toInt(), unlit = true)
                drawMesh(mBox, tx = s * 14.7f, ty = -0.04f, tz = sz, sx = 0.8f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFE08A2E.toInt(), alpha = 0.85f, unlit = true)
                drawMesh(mBox, tx = s * 10.5f, ty = -0.03f, tz = sz, sx = 1.5f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFD99A3E.toInt(), unlit = true)
            }
        } else if (carnivalTheme) {
            // Pastel cotton candy cloud floor.
            drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFFFD9EC.toInt(), unlit = true)
            for (s in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = s * 18.2f, ty = -0.05f, tz = sz, sx = 5.2f, sy = 0.03f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFBDE0FE.toInt(), unlit = true)
                drawMesh(mBox, tx = s * 10.4f, ty = -0.03f, tz = sz, sx = 1.4f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFF0F8.toInt(), unlit = true)
            }
        } else if (gingerTheme) {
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
        } else if (newestTheme) {
            drawNewestGround(sz, ti)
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
                    val tiPad = engine.activeThemeIndex
                    if (tiPad == GameCatalog.COVE_BOARDWALK_THEME_INDEX || tiPad == GameCatalog.DONUT_FACTORY_THEME_INDEX || tiPad == GameCatalog.PATISSERIE_CITY_THEME_INDEX ||
                        tiPad == GameCatalog.FROST_GROTTO_THEME_INDEX || tiPad == GameCatalog.CLOUD_KINGDOM_THEME_INDEX ||
                        tiPad == GameCatalog.MUSHROOM_GROVE_THEME_INDEX || tiPad == GameCatalog.RAINBOW_FALLS_THEME_INDEX ||
                        tiPad == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX || tiPad == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX) {
                        if (tiPad == GameCatalog.FROST_GROTTO_THEME_INDEX || tiPad == GameCatalog.CLOUD_KINGDOM_THEME_INDEX ||
                            tiPad == GameCatalog.MUSHROOM_GROVE_THEME_INDEX || tiPad == GameCatalog.RAINBOW_FALLS_THEME_INDEX ||
                            tiPad == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX || tiPad == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX) {
                            drawNewestChevronPad(wx, wz, tiPad)
                        } else {
                            drawThemeChevronPad(wx, wz, tiPad)
                        }
                    } else {
                        drawMesh(mBox, tex = texChevronPad, tx = wx, ty = 0.13f, tz = wz, sx = 2.4f, sy = 0.12f, sz = 3.0f, unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.10f, tz = wz, sx = 2.75f, sy = 0.06f, sz = 3.35f, colorHex = 0xFFFFB830.toInt(), alpha = 0.45f, unlit = true)
                    }
                }
                BoosterKind.RAMP -> {
                    drawMesh(mRamp, tex = texWafer, tx = wx, ty = 0f, tz = wz)
                }
                BoosterKind.SUGAR_RAIL -> {
                    val pulse = 0.75f + abs(sin(engine.t * 5f)) * 0.25f
                    drawMesh(mBox, tx = wx, ty = 0.12f, tz = wz, sx = 2.7f, sy = 0.16f, sz = 3.4f, colorHex = 0xFF754BDB.toInt(), unlit = true)
                    for (k in -1..1) drawMesh(mBox, tx = wx + k * 0.72f, ty = 0.24f, tz = wz, rz = 0f, sx = 0.18f, sy = 0.12f, sz = 2.8f, colorHex = if (k == 0) 0xFFFFFFFF.toInt() else 0xFF75F0FF.toInt(), alpha = pulse, unlit = true)
                }
                BoosterKind.SPRING_COIL -> {
                    val pulse = 1f + abs(sin(engine.t * 6f)) * 0.12f
                    drawMesh(mCylinder, tx = wx, ty = 0.25f, tz = wz, sx = 1.0f * pulse, sy = 0.35f, sz = 1.0f * pulse, colorHex = 0xFFFF8AC6.toInt())
                    for (k in 0 until 4) drawMesh(mTorusFull, tx = wx, ty = 0.42f + k * 0.28f, tz = wz, rx = 90f, sx = 0.7f, sy = 0.7f, sz = 0.16f, colorHex = 0xFFFFE66D.toInt(), unlit = true)
                    drawMesh(mSphere, tx = wx, ty = 1.55f, tz = wz, sx = 0.38f, sy = 0.38f, sz = 0.38f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                }
                BoosterKind.BOUNCY -> {
                    val s = b.scale
                    val tiBoost = engine.activeThemeIndex
                    if (tiBoost == GameCatalog.GUMMY_JUNGLE_THEME_INDEX || tiBoost == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
                        // Round bouncy trampoline with a striped rim and short legs.
                        val rim = if (tiBoost == GameCatalog.GUMMY_JUNGLE_THEME_INDEX) 0xFFFF8A3D.toInt() else 0xFFE8963A.toInt()
                        val top = if (tiBoost == GameCatalog.GUMMY_JUNGLE_THEME_INDEX) 0xFFFFD166.toInt() else 0xFFFFE9A8.toInt()
                        for (k in 0 until 4) {
                            val a = k * 1.57f + 0.78f
                            drawMesh(mCylinder, tx = wx + cos(a) * 0.95f * s, ty = 0.16f * s, tz = wz + sin(a) * 0.95f * s, sx = 0.18f * s, sy = 0.34f * s, sz = 0.18f * s, colorHex = 0xFFF8F0E0.toInt())
                        }
                        drawMesh(mCylinder, tx = wx, ty = 0.42f * s, tz = wz, sx = 1.35f * s, sy = 0.26f * s, sz = 1.35f * s, colorHex = rim)
                        drawMesh(mCylinder, tx = wx, ty = 0.56f * s, tz = wz, sx = 1.18f * s, sy = 0.18f * s, sz = 1.18f * s, colorHex = top, unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 0.58f * s, tz = wz, sx = 0.85f * s, sy = 0.16f * s, sz = 0.85f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.22f, unlit = true)
                    } else {
                        // Rainbow Candy levels: the cupcake frosting becomes a rainbow swirl
                        val frostCol = if (engine.rainbowRun) hueToRgb(engine.t * 0.5f + wz * 0.02f) else 0xFFCF6E
                        drawMesh(mCylinder, tex = texChoco, tx = wx, ty = 0.17f * s, tz = wz, sx = 1.4f * s, sy = 0.34f * s, sz = 1.4f * s)
                        drawMesh(mCylinder, tx = wx, ty = 0.55f * s, tz = wz, sx = 1.05f * s, sy = 1.1f * s, sz = 1.05f * s, colorHex = frostCol)
                        drawMesh(mSphere, tex = texChoco, tx = wx, ty = 1.15f * s, tz = wz, sx = 1.1f * s, sy = 1.1f * s, sz = 1.1f * s)
                        drawMesh(mSphere, tx = wx, ty = 1.72f * s, tz = wz, sx = 1.0f * s, sy = 0.9f * s, sz = 1.0f * s, colorHex = 0xC8875C)
                    }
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
                    val coinSpin = sin(engine.t * 2.5f + wz * 0.2f) * 22f
                    val coinPulse = 0.9f + 0.1f * sin(engine.t * 5.2f + wz * 0.35f)
                    // A restrained animated halo gives coins stronger contrast against busy scenery.
                    drawMesh(
                        mTorusFull, tx = wx, ty = wy, tz = wz + 0.025f,
                        ry = coinSpin, sx = coinPulse * magPulse, sy = coinPulse * magPulse,
                        sz = 0.16f, colorHex = 0xFFFFD84D.toInt(), alpha = 0.34f, unlit = true
                    )
                    drawMesh(mPlane, tex = tex, tx = wx, ty = wy, tz = wz, ry = coinSpin, sx = 1.65f * magPulse, sy = 1.65f * magPulse, sz = 1f, unlit = true)
                }
                PickupKind.CRYSTAL -> {
                    val def = GameCatalog.candyCrystalById(p.crystalId)
                    if (def != null) drawCandyCrystalPickup(def, wx, wy, wz, magPulse)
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
                        PowerUpKind.DOUBLE_COINS -> {
                            // Twin gold coins: every coin pays double
                            drawMesh(mCylinder, tx = wx - 0.30f, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.62f, sy = 0.20f, sz = 0.62f, colorHex = 0xFFE94D, unlit = true)
                            drawMesh(mCylinder, tx = wx + 0.30f, ty = wy + bob + 0.18f, tz = wz, rx = 90f, ry = -spin, sx = 0.62f, sy = 0.20f, sz = 0.62f, colorHex = 0xFFB02E, unlit = true)
                            drawMesh(mSphere, tx = wx, ty = wy + bob + 0.52f, tz = wz, sx = 0.18f, sy = 0.18f, sz = 0.18f, colorHex = 0xFFFFFF, unlit = true)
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
                        PowerUpKind.BERRY_BONUS -> {
                            // Berry trio marks the three-times candy reward.
                            drawMesh(mSphere, tx = wx - 0.28f, ty = wy + bob, tz = wz, sx = 0.34f, sy = 0.42f, sz = 0.34f, colorHex = 0xFF477E)
                            drawMesh(mSphere, tx = wx + 0.28f, ty = wy + bob, tz = wz, sx = 0.34f, sy = 0.42f, sz = 0.34f, colorHex = 0xFF6A9A)
                            drawMesh(mBox, tx = wx, ty = wy + bob + 0.42f, tz = wz, rz = -18f, sx = 0.12f, sy = 0.30f, sz = 0.10f, colorHex = 0x62C96B, unlit = true)
                        }
                        PowerUpKind.STAR_STOMP -> {
                            // Bright star core with a rotating golden impact ring.
                            drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 0.52f, sy = 0.52f, sz = 0.52f, colorHex = 0x9B7BFF, unlit = true)
                            drawMesh(mTorusFull, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin, sx = 0.82f, sy = 0.82f, sz = 0.82f, colorHex = 0xFFF2A6, unlit = true)
                        }
                        PowerUpKind.MARSHMALLOW_FLOAT -> {
                            // Soft floating marshmallow with a pair of pastel puffs.
                            drawMesh(mBox, tx = wx, ty = wy + bob, tz = wz, ry = spin * 0.35f, sx = 0.62f, sy = 0.46f, sz = 0.42f, colorHex = 0xFFFFDDF2.toInt())
                            drawMesh(mSphere, tx = wx - 0.42f, ty = wy + bob + 0.34f, tz = wz, sx = 0.22f, sy = 0.22f, sz = 0.22f, colorHex = 0xFFFFFF, unlit = true)
                            drawMesh(mSphere, tx = wx + 0.42f, ty = wy + bob + 0.34f, tz = wz, sx = 0.22f, sy = 0.22f, sz = 0.22f, colorHex = 0xFFFFFF, unlit = true)
                        }
                        PowerUpKind.CARAMEL_TIME -> {
                            // Caramel clock face communicates the slowdown effect.
                            drawMesh(mCylinder, tx = wx, ty = wy + bob, tz = wz, rx = 90f, ry = spin * 0.45f, sx = 0.66f, sy = 0.18f, sz = 0.66f, colorHex = 0xB97842)
                            drawMesh(mBox, tx = wx, ty = wy + bob + 0.12f, tz = wz, rz = 35f, sx = 0.08f, sy = 0.42f, sz = 0.10f, colorHex = 0xFFFFD49A.toInt(), unlit = true)
                        }

                    }
                    if (p.magnetized) {
                        drawMesh(mSphere, tx = wx, ty = wy + bob, tz = wz, sx = 1.0f, sy = 1.0f, sz = 1.0f, colorHex = primaryRgb, alpha = 0.25f, unlit = true)
                    }
                }
            }
        }

        // Seven clearly readable candy-running lanes span the wider road.
        for (divider in -3..3) {
            if (divider == 0) continue
            // Match the seven 2.8-unit lane centers (-8.4..8.4): each guide
            // sits halfway between adjacent lanes, not through a lane center.
            val x = divider * 2.8f - kotlin.math.sign(divider.toFloat()) * 1.4f
            drawMesh(
                mBox, tx = x, ty = 0.105f, tz = sz,
                sx = 0.045f, sy = 0.035f, sz = PhysicsConfig.SEG_LEN,
                colorHex = 0xFFFFF4E8.toInt(), alpha = 0.42f, unlit = true
            )
        }

        // Weather stages have lightweight, theme-colored 3D particles around the runner.
        val weather = GameCatalog.weatherForLevel(engine.activeLevelIndex)
        val weatherPhase = engine.t * 2.2f + sz * 0.07f
        when (weather) {
            CandyWeather.RAIN, CandyWeather.THUNDER -> repeat(3) { i ->
                val x = sin(weatherPhase + i * 2.1f) * 10.4f
                val z = sz + (i - 1) * 5.8f
                drawMesh(mBox, tx = x, ty = 4.2f + i * 0.35f, tz = z, rz = -18f,
                    sx = 0.035f, sy = 0.72f, sz = 0.035f,
                    colorHex = if (weather == CandyWeather.THUNDER) 0xFFB8D9FF.toInt() else 0xFF9DDCFF.toInt(),
                    alpha = 0.48f, unlit = true)
            }
            CandyWeather.SNOW -> repeat(3) { i ->
                val x = sin(weatherPhase * 0.55f + i * 2.4f) * 10.2f
                drawMesh(mSphere, tx = x, ty = 2.7f + sin(weatherPhase + i) * 0.8f,
                    tz = sz + (i - 1) * 5.5f, sx = 0.16f, sy = 0.16f, sz = 0.16f,
                    colorHex = 0xFFEAF7FF.toInt(), alpha = 0.78f, unlit = true)
            }
            CandyWeather.WIND -> repeat(3) { i ->
                val x = sin(weatherPhase + i * 2f) * 9.8f
                drawMesh(mTorusHalf, tx = x, ty = 2.3f + i * 0.45f, tz = sz + (i - 1) * 5f,
                    ry = engine.t * 90f + i * 70f, sx = 0.28f, sy = 0.18f, sz = 0.12f,
                    colorHex = 0xFFB9F3D0.toInt(), alpha = 0.52f, unlit = true)
            }
            CandyWeather.SANDSTORM -> repeat(3) { i ->
                val x = sin(weatherPhase * 0.8f + i * 1.7f) * 10f
                drawMesh(mSphere, tx = x, ty = 1.9f + i * 0.5f, tz = sz + (i - 1) * 5.2f,
                    sx = 0.22f, sy = 0.12f, sz = 0.16f,
                    colorHex = 0xFFE8C58A.toInt(), alpha = 0.44f, unlit = true)
            }
            CandyWeather.METEOR -> repeat(2) { i ->
                val x = sin(weatherPhase * 0.42f + i * 2.6f) * 9.2f
                drawMesh(mBox, tx = x, ty = 8.2f, tz = sz + (i - 1) * 7f,
                    rz = -34f, sx = 0.10f, sy = 1.35f, sz = 0.10f,
                    colorHex = 0xFFFFC47A.toInt(), alpha = 0.78f, unlit = true)
            }
            CandyWeather.CLEAR -> Unit
        }

        val segmentIndex = Math.round(-sz / PhysicsConfig.SEG_LEN)
        if (createBranchRoutePlan(engine.activeLevelIndex, segmentIndex) != null) {
            drawBranchJunction(sz, engine.activeLevelIndex, segmentIndex)
        }
    }

    /**
     * Surface guides make the route choice readable before the runner reaches a junction.
     * The lanes remain inside the existing collision-safe road; the route planner owns
     * which lane is closed and which lane carries the bonus / jump reward.
     */
    private fun drawBranchJunction(segmentZ: Float, levelIndex: Int, segmentIndex: Int) {
        val plan = createBranchRoutePlan(levelIndex, segmentIndex) ?: return
        val laneX = PhysicsConfig.RUNNER_LANE_CENTERS
        val startZ = segmentZ + 9.0f
        val endZ = segmentZ - 9.0f

        // Dark junction bed masks the ordinary straight road for this segment. The four
        // raised ribbons fan outward from a shared entry, making the route split visible.
        drawMesh(
            mBox, tx = 0f, ty = 0.16f, tz = segmentZ,
            sx = PhysicsConfig.ROAD_W - 0.15f, sy = 0.18f, sz = PhysicsConfig.SEG_LEN,
            colorHex = 0xFF38263B.toInt(), unlit = true
        )
        // A tall, high-contrast entrance gantry makes the split readable from a distance.
        val gateZ = startZ + 1.2f
        for (side in intArrayOf(-1, 1)) {
            drawMesh(
                mBox, tx = side * 8.7f, ty = 2.0f, tz = gateZ,
                sx = 0.34f, sy = 3.8f, sz = 0.42f,
                colorHex = 0xFFFFD166.toInt(), unlit = true
            )
            drawMesh(
                mBox, tx = side * 8.7f, ty = 3.95f, tz = gateZ,
                sx = 0.62f, sy = 0.18f, sz = 0.58f,
                colorHex = 0xFFFFF4E8.toInt(), unlit = true
            )
        }
        drawMesh(
            mBox, tx = 0f, ty = 3.85f, tz = gateZ,
            sx = 8.9f, sy = 0.48f, sz = 0.48f,
            colorHex = 0xFF8A3FC7.toInt(), unlit = true
        )
        drawMesh(
            mBox, tx = 0f, ty = 4.13f, tz = gateZ,
            sx = 8.9f, sy = 0.12f, sz = 0.52f,
            colorHex = 0xFFFFD166.toInt(), unlit = true
        )

        for ((routeIndex, laneIndex) in plan.openLaneIndices.withIndex()) {
            val endX = laneX[laneIndex] * 0.88f
            val routeColor = when (routeIndex) {
                plan.bonusRouteIndex -> 0xFFFFC928.toInt()
                plan.airborneRouteIndex -> 0xFF22DFFF.toInt()
                plan.secretRouteIndex -> 0xFFB66DFF.toInt()
                else -> 0xFFFFFFFF.toInt()
            }
            // Build each route from short, eased mesh sections. The same deterministic curve
            // is used by engine pickups, so the candy trail follows the visible winding deck.
            val points = (0..8).map { step ->
                val t = step / 8f
                val x = branchRouteCenterX(laneX[laneIndex], t, levelIndex, segmentIndex, routeIndex)
                val z = startZ + (endZ - startZ) * t
                x to z
            }
            for (step in 0 until points.lastIndex) {
                val (x0, z0) = points[step]
                val (x1, z1) = points[step + 1]
                val midX = (x0 + x1) * 0.5f
                val midZ = (z0 + z1) * 0.5f
                val dx = x1 - x0
                val dz = z1 - z0
                val length = kotlin.math.sqrt(dx * dx + dz * dz) + 0.12f
                val angle = Math.toDegrees(Math.atan2(dx.toDouble(), dz.toDouble())).toFloat()
                drawMesh(
                    mBox, tx = midX, ty = 0.34f, tz = midZ, ry = angle,
                    sx = 2.52f, sy = 0.24f, sz = length,
                    colorHex = routeColor, unlit = true
                )
                val angleRadians = Math.toRadians(angle.toDouble())
                for (side in intArrayOf(-1, 1)) {
                    val edgeX = midX + side * 1.28f * Math.cos(angleRadians).toFloat()
                    val edgeZ = midZ - side * 1.28f * Math.sin(angleRadians).toFloat()
                    drawMesh(
                        mBox, tx = edgeX, ty = 0.50f, tz = edgeZ, ry = angle,
                        sx = 0.13f, sy = 0.25f, sz = length,
                        colorHex = 0xFFFFFFFF.toInt(), alpha = 0.92f, unlit = true
                    )
                }
            }
            // Three arrows sit on the curved centerline rather than on a straight chord.
            for (marker in 1..3) {
                val t = marker / 4f
                val markX = branchRouteCenterX(laneX[laneIndex], t, levelIndex, segmentIndex, routeIndex)
                val markZ = startZ + (endZ - startZ) * t
                val aheadX = branchRouteCenterX(laneX[laneIndex], (t + 0.04f).coerceAtMost(1f), levelIndex, segmentIndex, routeIndex)
                val angle = Math.toDegrees(Math.atan2((aheadX - markX).toDouble(), (endZ - startZ).toDouble())).toFloat()
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(
                        mBox, tx = markX + side * 0.28f, ty = 0.51f, tz = markZ,
                        ry = angle + side * 32f,
                        sx = 0.18f, sy = 0.08f, sz = 0.78f,
                        colorHex = 0xFF4B245F.toInt(), unlit = true
                    )
                }
            }
            // Secret routes use a violet beacon and a subtle portal halo as a discovery cue.
            drawMesh(
                mBox, tx = endX, ty = 1.45f, tz = endZ,
                sx = 0.34f, sy = 1.9f, sz = 0.34f,
                colorHex = routeColor, unlit = true
            )
            drawMesh(
                mBox, tx = endX, ty = 2.48f, tz = endZ,
                sx = if (routeIndex == plan.secretRouteIndex) 1.18f else 0.92f,
                sy = 0.18f, sz = 0.52f,
                colorHex = routeColor, unlit = true
            )
            if (routeIndex == plan.secretRouteIndex) {
                drawMesh(
                    mTorusHalf, tx = endX, ty = 2.9f, tz = endZ,
                    sx = 1.15f, sy = 1.45f, sz = 0.22f,
                    colorHex = 0xFFCB9CFF.toInt(), alpha = 0.78f, unlit = true
                )
            }
        }
        // The unavailable lane is marked with a red stop bar at the route entrance.
        val blockedX = laneX[plan.blockedLaneIndex]
        drawMesh(
            mBox, tx = blockedX, ty = 0.39f, tz = segmentZ + 7.0f,
            sx = 2.25f, sy = 0.08f, sz = 0.24f,
            colorHex = 0xFFFF5263.toInt(), unlit = true
        )
    }

    private fun drawScenery(sc: SceneryObj, segZ: Float) {
        val motion = sceneryMotion(sc.kind, engine.t, sc.z * 0.17f + sc.variant * 0.61f)
        val wx = sc.x + motion.lateral; val wy = sc.y + motion.vertical; val wz = segZ + sc.z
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
            SceneryKind.RUN_TUNNEL_FRAME -> {
                val tint = intArrayOf(0xFF8E5BB8.toInt(), 0xFF5AAFC4.toInt(), 0xFFE39A56.toInt(), 0xFFDC78A8.toInt())[sc.variant % 4]
                // Repeating portal ribs frame the road like a colorful high-speed tunnel.
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCylinder, tx = side * 8.1f, ty = 3.0f * s, tz = wz, sx = 0.48f * s, sy = 6.0f * s, sz = 0.48f * s, colorHex = tint)
                    drawMesh(mSphere, tx = side * 8.1f, ty = 5.95f * s, tz = wz, sx = 0.68f * s, sy = 0.68f * s, sz = 0.68f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.72f, unlit = true)
                }
                drawMesh(mTorusHalf, tx = 0f, ty = 5.9f * s, tz = wz, sx = 8.1f * s, sy = 3.0f * s, sz = 0.62f * s, colorHex = tint)
                drawMesh(mTorusHalf, tx = 0f, ty = 5.9f * s, tz = wz - 0.35f, sx = 7.5f * s, sy = 2.75f * s, sz = 0.28f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.28f, unlit = true)
            }
            SceneryKind.RUN_CAVE_ROCK -> {
                val rock = intArrayOf(0xFF47365F.toInt(), 0xFF31536B.toInt(), 0xFF53627A.toInt(), 0xFF694C70.toInt())[sc.variant % 4]
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = side * 9.5f, ty = 2.0f * s, tz = wz, sx = 3.2f * s, sy = 4.0f * s, sz = 8.5f * s, colorHex = rock)
                    drawMesh(mCrystal, tx = side * 7.7f, ty = 3.4f * s, tz = wz - 1.2f, sx = 0.8f * s, sy = 1.8f * s, sz = 0.8f * s, colorHex = 0x76E8FF, alpha = 0.82f, unlit = true)
                }
                drawMesh(mTorusHalf, tx = 0f, ty = 5.5f * s, tz = wz, sx = 8.2f * s, sy = 3.3f * s, sz = 1.1f * s, colorHex = rock)
            }
            SceneryKind.RUN_BRIDGE_SUPPORT -> {
                val bridge = intArrayOf(0xFF9B6B48.toInt(), 0xFF6B91A8.toInt(), 0xFF9D79B8.toInt())[sc.variant % 3]
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCylinder, tx = side * 7.7f, ty = -1.2f * s, tz = wz, sx = 0.55f * s, sy = 4.2f * s, sz = 0.55f * s, colorHex = bridge)
                    drawMesh(mBox, tx = side * 7.7f, ty = 0.75f * s, tz = wz, sx = 0.95f * s, sy = 0.28f * s, sz = 2.1f * s, colorHex = 0xFFFFE5B8.toInt())
                }
                drawMesh(mBox, tx = 0f, ty = 2.25f * s, tz = wz, sx = 8.2f * s, sy = 0.22f * s, sz = 1.0f * s, colorHex = bridge)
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
            // Festival stages add this canopy once per side; the mesh spans both sides, so draw it once. Boba's centered entry is kept.
            SceneryKind.LANTERN_STRING -> if (sc.x == 0f || sc.side < 0) drawLanternString(segZ)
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
            SceneryKind.GUMMY_TREE -> drawGummyTree(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant, sc.side)
            SceneryKind.GUMMY_BEAR_STATUE -> drawGummyBearStatue(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.JELLO_HILL -> drawJelloHill(wx, wy, wz, s, sc.variant)
            SceneryKind.JUNGLE_MUSHROOM -> drawJungleMushroom(wx, wy, wz, s, sc.variant)
            SceneryKind.JELLY_BEAN_ROW -> drawJellyBeanRow(wx, wy, wz, s, sc.side)
            SceneryKind.JUNGLE_FALLS -> drawJungleFalls(wx, wy, wz, s, sc.variant)
            SceneryKind.CHURRO_CACTUS -> drawChurroCactus(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.CHURRO_COLUMN -> drawChurroColumn(wx, wy, wz, s, sc.variant, sc.side)
            SceneryKind.CHURRO_STAR -> drawChurroStar(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.WAFFLE_FENCE -> drawWaffleFence(wx, wy, wz, s, sc.side)
            SceneryKind.CHURRO_PILE -> drawChurroPile(wx, wy, wz, s, sc.variant)
            SceneryKind.PANCAKE_STACK -> drawPancakeStack(wx, wy, wz, s, sc.variant)
            SceneryKind.AUTUMN_TREE -> drawAutumnTree(wx, wy, wz, s, sc.variant)
            SceneryKind.BUTTER_CUBE -> drawButterCube(wx, wy, wz, s, sc.variant)
            SceneryKind.BLUEBERRY_BUSH -> drawBlueberryBush(wx, wy, wz, s, sc.variant)
            SceneryKind.CANDY_SWIRL_POST -> drawCandySwirlPost(wx, wy, wz, s, sc.side)
            SceneryKind.COTTON_TREE -> drawCottonTree(wx, wy, wz, s, sc.variant)
            SceneryKind.CARNIVAL_TENT -> drawCarnivalTent(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.CARNIVAL_LIGHTS -> drawCarnivalLights(wx, wy, wz, s, sc.side)
            SceneryKind.SWIRL_PUFF -> drawSwirlPuff(wx, wy, wz, s, sc.variant)
            SceneryKind.CORAL_ARCH -> drawCoralArch(wx, wy, wz, s, sc.rotY * 57.3f, sc.side)
            SceneryKind.CORAL_ROCK -> drawCoralRock(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.JELLYFISH -> drawJellyfish(wx, wy, wz, s, sc.variant)
            SceneryKind.PEARL_CLUSTER -> drawPearlCluster(wx, wy, wz, s, sc.variant)
            SceneryKind.BEACH_UMBRELLA -> drawBeachUmbrella(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.PALM_TREE -> drawPalmTree(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.SEA_ISLAND -> drawSeaIsland(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant, sc.side)
            SceneryKind.SWIM_RING -> drawSwimRing(wx, wy, wz, s, sc.variant)
            SceneryKind.FACTORY_GEAR -> drawFactoryGear(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.MIXING_BOWL -> drawMixingBowl(wx, wy, wz, s, sc.variant)
            SceneryKind.CONVEYOR_BELT -> drawConveyorBelt(wx, wy, wz, s, sc.variant, sc.side)
            SceneryKind.ICING_TANK -> drawIcingTank(wx, wy, wz, s, sc.variant)
            SceneryKind.DONUT_OVEN -> drawDonutOven(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.FACTORY_LAMP -> drawFactoryLamps(segZ)
            SceneryKind.FACTORY_PIPE -> drawFactoryPipe(wx, wy, wz, s, sc.variant)
            SceneryKind.DONUT_PILE -> drawDonutPile(wx, wy, wz, s, sc.variant)
            SceneryKind.PASTRY_BUILDING -> drawPastryBuilding(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant, sc.side)
            SceneryKind.MACARON_TOWER -> drawMacaronTower(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.CREAM_TOWER -> drawCreamTower(wx, wy, wz, s, sc.variant)
            SceneryKind.PASTRY_LAMP -> drawPastryLamp(wx, wy, wz, s, sc.side)
            SceneryKind.MACARON_PILE -> drawMacaronPile(wx, wy, wz, s, sc.variant)
            SceneryKind.WAFFLE_KIOSK -> drawWaffleKiosk(wx, wy, wz, s, sc.rotY * 57.3f, sc.variant)
            SceneryKind.PASTRY_SKYSCRAPER -> drawPastrySkyscraper(wx, wy, wz, s, sc.variant)
            SceneryKind.FROST_ICE_SPIRE -> drawFrostIceSpire(wx, wy, wz, s, sc.variant)
            SceneryKind.FROST_LANTERN_POST -> drawFrostLanternPost(wx, wy, wz, s, sc.side)
            SceneryKind.FROST_CRYSTAL_CLUSTER -> drawFrostCrystalCluster(wx, wy, wz, s, sc.variant)
            SceneryKind.FROST_SNOW_PINE -> drawFrostSnowPine(wx, wy, wz, s, sc.variant)
            SceneryKind.FROST_ICE_ARCH -> drawFrostIceArch(wx, wy, wz, s, sc.rotY)
            SceneryKind.CLOUD_ISLAND -> drawCloudIsland(wx, wy, wz, s, sc.rotY, sc.variant, sc.side)
            SceneryKind.CLOUD_RAINBOW_ARCH -> drawCloudRainbowArch(wx, wy, wz, s, sc.rotY, sc.variant)
            SceneryKind.CLOUD_STAR_PILLAR -> drawCloudStarPillar(wx, wy, wz, s, sc.side)
            SceneryKind.CLOUD_BALLOON -> drawCloudBalloon(wx, wy, wz, s, sc.variant)
            SceneryKind.CLOUD_PALACE -> drawCloudPalace(wx, wy, wz, s, sc.variant)
            SceneryKind.MUSHROOM_GIANT -> drawMushroomGiant(wx, wy, wz, s, sc.variant)
            SceneryKind.MUSHROOM_LANTERN -> drawMushroomLantern(wx, wy, wz, s, sc.side)
            SceneryKind.MUSHROOM_LOG -> drawMushroomLog(wx, wy, wz, s, sc.rotY, sc.variant)
            SceneryKind.MUSHROOM_WATERFALL -> drawMushroomWaterfall(wx, wy, wz, s, sc.side)
            SceneryKind.MUSHROOM_TREE -> drawMushroomTree(wx, wy, wz, s, sc.rotY, sc.variant)
            SceneryKind.FALLS_CRYSTAL_SPIRE -> drawFallsCrystalSpire(wx, wy, wz, s, sc.variant)
            SceneryKind.FALLS_CRYSTAL_CLUSTER -> drawFallsCrystalCluster(wx, wy, wz, s, sc.variant)
            SceneryKind.FALLS_ISLAND -> drawFallsIsland(wx, wy, wz, s, sc.variant, sc.side)
            SceneryKind.FALLS_RAINBOW_FALL -> drawFallsRainbowFall(wx, wy, wz, s, sc.side)
            SceneryKind.FALLS_BRIDGE -> drawFallsBridge(wx, wy, wz, s, sc.rotY)
            SceneryKind.STAR_CLOUD_CASTLE -> drawStarCloudCastle(wx, wy, wz, s, sc.variant, sc.side)
            SceneryKind.STAR_MOON_ARCH -> drawStarMoonArch(wx, wy, wz, s, sc.rotY, sc.variant)
            SceneryKind.STAR_PILLAR -> drawStarPillar(wx, wy, wz, s, sc.side)
            SceneryKind.STAR_SLEEP_CLOUD -> drawStarSleepCloud(wx, wy, wz, s, sc.variant)
            SceneryKind.STAR_HANGING_STAR -> drawStarHangingStar(wx, wy, wz, s, sc.variant)
            SceneryKind.TEMPLE_GUARDIAN -> drawTempleGuardian(wx, wy, wz, s, sc.rotY, sc.variant, sc.side)
            SceneryKind.TEMPLE_ARCH -> drawTempleArch(wx, wy, wz, s, sc.rotY, sc.variant)
            SceneryKind.TEMPLE_RUNE_BLOCK -> drawTempleRuneBlock(wx, wy, wz, s, sc.side)
            SceneryKind.TEMPLE_LANTERN -> drawTempleLantern(wx, wy, wz, s, sc.side)
            SceneryKind.TEMPLE_ISLAND -> drawTempleIsland(wx, wy, wz, s, sc.variant, sc.side)
            SceneryKind.TEMPLE_PORTAL -> drawTemplePortal(wx, wy, wz, s, sc.rotY)
            SceneryKind.PRISM_CRYSTAL_TOWER -> {
                val cols = intArrayOf(0xFF73E8FF.toInt(), 0xFFFF8DCE.toInt(), 0xFFB69BFF.toInt(), 0xFFFFD66E.toInt())
                val c = cols[Math.floorMod(sc.variant, cols.size)]
                drawMesh(mCylinder, tx = wx, ty = wy + 0.7f * s, tz = wz, sx = 1.05f * s, sy = 1.4f * s, sz = 1.05f * s, colorHex = 0xFF655B91.toInt())
                for (k in 0 until 5) {
                    val a = k * (2f * PI.toFloat() / 5f)
                    drawMesh(mCrystal, tx = wx + cos(a) * 0.78f * s, ty = wy + (2.4f + (k % 2) * 0.5f) * s, tz = wz + sin(a) * 0.78f * s, ry = engine.t * 18f + k * 72f, sx = 0.48f * s, sy = (1.8f + (k % 2) * 0.35f) * s, sz = 0.48f * s, colorHex = c, alpha = 0.92f, unlit = true)
                }
                drawMesh(mSphere, tx = wx, ty = wy + 2.2f * s, tz = wz, sx = 0.55f * s, sy = 0.55f * s, sz = 0.55f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
            }
            SceneryKind.GUMMY_GEAR_ORBIT -> {
                val c = intArrayOf(0xFFFF75B7.toInt(), 0xFF75E7D2.toInt(), 0xFFFFD36E.toInt())[Math.floorMod(sc.variant, 3)]
                drawMesh(mCylinder, tx = wx, ty = wy + 0.35f * s, tz = wz, sx = 1.5f * s, sy = 0.7f * s, sz = 1.5f * s, colorHex = 0xFF76508C.toInt())
                drawMesh(mTorusFull, tx = wx, ty = wy + 2.0f * s, tz = wz, rx = 90f, ry = engine.t * 30f, sx = 1.8f * s, sy = 1.8f * s, sz = 0.3f * s, colorHex = c, unlit = true)
                for (k in 0 until 4) {
                    val a = engine.t * 1.2f + k * 1.5708f
                    drawMesh(mSphere, tx = wx + cos(a) * 1.8f * s, ty = wy + 2.0f * s + sin(a) * 0.8f * s, tz = wz + sin(a) * 1.8f * s, sx = 0.52f * s, sy = 0.52f * s, sz = 0.52f * s, colorHex = c, unlit = true)
                }
            }
            SceneryKind.RAINBOW_FOUNTAIN -> {
                val cols = intArrayOf(0xFFFF5F9E.toInt(), 0xFFFFC857.toInt(), 0xFF7BE0A3.toInt(), 0xFF64CFFF.toInt(), 0xFFAE8CFF.toInt())
                drawMesh(mCylinder, tx = wx, ty = wy + 0.22f * s, tz = wz, sx = 2.1f * s, sy = 0.44f * s, sz = 2.1f * s, colorHex = 0xFF8D6AB8.toInt())
                drawMesh(mSphere, tx = wx, ty = wy + 0.72f * s, tz = wz, sx = 1.2f * s, sy = 0.62f * s, sz = 1.2f * s, colorHex = 0xFFB8F5FF.toInt(), alpha = 0.72f, unlit = true)
                for (k in 0 until 5) {
                    val a = k * (2f * PI.toFloat() / 5f) + engine.t * 0.35f
                    val h = 1.3f + abs(sin(engine.t * 2.1f + k)) * 1.3f
                    drawMesh(mSphere, tx = wx + cos(a) * 0.8f * s, ty = wy + h * s, tz = wz + sin(a) * 0.8f * s, sx = 0.24f * s, sy = 0.48f * s, sz = 0.24f * s, colorHex = cols[k], alpha = 0.82f, unlit = true)
                }
            }
            SceneryKind.CANDY_UFO -> {
                // Candy UFO: frosting saucer, glass dome with a puffle pilot,
                // lollipop lights around the rim and a soft sprinkle beam.
                val cols = intArrayOf(0xFFFF5C8A.toInt(), 0xFF5CE0A8.toInt(), 0xFF7AF0FF.toInt(), 0xFFFFD93D.toInt())
                val c = cols[Math.floorMod(sc.variant, cols.size)]
                val bob = sin(engine.t * 1.8f + wz * 0.3f) * 0.35f * s
                val uy = wy + bob
                drawMesh(mSphere, tx = wx, ty = uy, tz = wz, sx = 2.6f * s, sy = 0.62f * s, sz = 2.6f * s, colorHex = 0xFFF4E8FF.toInt())
                drawMesh(mTorusFull, tx = wx, ty = uy - 0.08f * s, tz = wz, rx = 90f, sx = 2.55f * s, sy = 2.55f * s, sz = 0.55f * s, colorHex = c, unlit = true)
                drawMesh(mSphere, tx = wx, ty = uy + 0.55f * s, tz = wz, sx = 1.25f * s, sy = 0.95f * s, sz = 1.25f * s, colorHex = 0xFFB8F2FF.toInt(), alpha = 0.55f, unlit = true)
                // Puffle pilot: same round fluff body + eyes as the pets.
                drawMesh(mSphere, tx = wx, ty = uy + 0.42f * s, tz = wz, sx = 0.72f * s, sy = 0.66f * s, sz = 0.72f * s, colorHex = c)
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = wx + side * 0.26f * s, ty = uy + 0.58f * s, tz = wz - 0.62f * s, sx = 0.11f * s, sy = 0.15f * s, sz = 0.08f * s, colorHex = 0xFF241A33.toInt(), unlit = true)
                    drawMesh(mCylinder, tx = wx + side * 0.34f * s, ty = uy + 1.28f * s, tz = wz, sx = 0.05f * s, sy = 0.55f * s, sz = 0.05f * s, colorHex = c, rz = -side * 22f)
                    drawMesh(mSphere, tx = wx + side * 0.55f * s, ty = uy + 1.62f * s, tz = wz, sx = 0.17f * s, sy = 0.17f * s, sz = 0.17f * s, colorHex = 0xFFFFE94D.toInt(), unlit = true)
                }
                for (k in 0 until 8) {
                    val a = k * (2f * PI.toFloat() / 8f) + engine.t * 1.4f
                    drawMesh(mSphere, tx = wx + cos(a) * 2.45f * s, ty = uy - 0.22f * s, tz = wz + sin(a) * 2.45f * s, sx = 0.24f * s, sy = 0.24f * s, sz = 0.24f * s, colorHex = cols[k % cols.size], unlit = true)
                }
                drawMesh(mCone, tx = wx, ty = uy - 2.6f * s, tz = wz, rx = 180f, sx = 1.7f * s, sy = 4.6f * s, sz = 1.7f * s, colorHex = 0xFFB8FFD8.toInt(), alpha = 0.16f, unlit = true)
                drawGlow(mSphere, wx, uy, wz, 3.4f * s, 1.6f * s, 3.4f * s, c, 0.18f)
            }
            SceneryKind.SUGAR_PLANET -> {
                // Ringed sugar planet with frosting bands and sprinkles.
                val cols = intArrayOf(0xFFFF8FE3.toInt(), 0xFF7AF0FF.toInt(), 0xFFB07CFF.toInt(), 0xFF5CE07A.toInt())
                val c = cols[Math.floorMod(sc.variant, cols.size)]
                drawMesh(mSphere, tx = wx, ty = wy, tz = wz, sx = 3.4f * s, sy = 3.4f * s, sz = 3.4f * s, colorHex = c)
                drawMesh(mSphere, tx = wx, ty = wy + 1.1f * s, tz = wz - 2.2f * s, sx = 2.2f * s, sy = 0.7f * s, sz = 1.4f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.75f, unlit = true)
                drawMesh(mTorusFull, tx = wx, ty = wy, tz = wz, rx = 78f, ry = engine.t * 6f, sx = 5.2f * s, sy = 5.2f * s, sz = 0.5f * s, colorHex = 0xFFFFD166.toInt(), alpha = 0.9f, unlit = true)
                drawMesh(mTorusFull, tx = wx, ty = wy, tz = wz, rx = 78f, ry = engine.t * 6f, sx = 6.3f * s, sy = 6.3f * s, sz = 0.35f * s, colorHex = 0xFFFF8FE3.toInt(), alpha = 0.7f, unlit = true)
                for (k in 0 until 7) {
                    val a = k * 0.9f + sc.variant
                    drawMesh(mSphere, tx = wx + cos(a) * 2.9f * s, ty = wy + sin(a * 2f) * 2.2f * s, tz = wz - 1.6f * s, sx = 0.28f * s, sy = 0.16f * s, sz = 0.16f * s, colorHex = cols[k % cols.size], unlit = true)
                }
                drawGlow(mSphere, wx, wy, wz, 5f * s, 5f * s, 5f * s, c, 0.14f)
            }
            SceneryKind.SPACE_CANDY_CRYSTAL -> {
                val cols = intArrayOf(0xFF5EE8FF.toInt(), 0xFFFF8FE3.toInt(), 0xFFB07CFF.toInt(), 0xFF5CE07A.toInt())
                val c = cols[Math.floorMod(sc.variant, cols.size)]
                for (k in -1..1) {
                    drawMesh(mCrystal, tx = wx + k * 0.85f * s, ty = wy + (1.5f - abs(k) * 0.45f) * s, tz = wz, ry = engine.t * 12f + k * 40f, rz = k * -18f, sx = 0.62f * s, sy = (2.6f - abs(k) * 0.7f) * s, sz = 0.62f * s, colorHex = c, alpha = 0.92f, unlit = true)
                }
                drawMesh(mSphere, tx = wx, ty = wy + 0.25f * s, tz = wz, sx = 1.6f * s, sy = 0.5f * s, sz = 1.6f * s, colorHex = 0xFFF4E8FF.toInt())
                drawGlow(mSphere, wx, wy + 1.6f * s, wz, 2.6f * s, 3f * s, 2.6f * s, c, 0.20f)
            }
            SceneryKind.ALIEN_PUFFLE_STATUE -> {
                // Alien puffle: classic round puffle body/eyes/fluff ears,
                // plus antennae with glowing orbs and a mini UFO ring.
                val cols = intArrayOf(0xFF7AE08A.toInt(), 0xFFFF8FC8.toInt(), 0xFF5EC8FF.toInt(), 0xFF9B5DE5.toInt())
                val c = cols[Math.floorMod(sc.variant, cols.size)]
                val bob = sin(engine.t * 2.4f + wz * 0.4f) * 0.14f * s
                val by = wy + 1.15f * s + bob
                drawMesh(mSphere, tx = wx, ty = by, tz = wz, sx = 1.15f * s, sy = 1.05f * s, sz = 1.15f * s, colorHex = c)
                drawMesh(mSphere, tx = wx, ty = by - 0.3f * s, tz = wz - 0.62f * s, sx = 0.62f * s, sy = 0.56f * s, sz = 0.45f * s, colorHex = 0xFFF4E8FF.toInt())
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = wx + side * 0.38f * s, ty = by + 0.28f * s, tz = wz - 1.02f * s, sx = 0.15f * s, sy = 0.2f * s, sz = 0.1f * s, colorHex = 0xFF241A33.toInt(), unlit = true)
                    drawMesh(mSphere, tx = wx + side * 0.66f * s, ty = by + 0.98f * s, tz = wz, sx = 0.34f * s, sy = 0.48f * s, sz = 0.34f * s, colorHex = c) // fluff ear
                    drawMesh(mCylinder, tx = wx + side * 0.42f * s, ty = by + 1.45f * s, tz = wz, sx = 0.06f * s, sy = 0.7f * s, sz = 0.06f * s, colorHex = c, rz = -side * 24f)
                    drawMesh(mSphere, tx = wx + side * 0.72f * s, ty = by + 1.88f * s, tz = wz, sx = 0.2f * s, sy = 0.2f * s, sz = 0.2f * s, colorHex = 0xFFFFE94D.toInt(), unlit = true)
                }
                drawMesh(mTorusFull, tx = wx, ty = by - 1.02f * s, tz = wz, rx = 90f, ry = engine.t * 24f, sx = 1.45f * s, sy = 1.45f * s, sz = 0.4f * s, colorHex = 0xFFB8F2FF.toInt(), alpha = 0.85f, unlit = true)
                drawGlow(mSphere, wx, by + 0.6f * s, wz, 2.4f * s, 2.4f * s, 2.4f * s, c, 0.16f)
            }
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
        val dayTi = engine.activeThemeIndex
        if (o.kind == ObstacleKind.CANDY_BOSS) {
            val bossColor = intArrayOf(0xFFFF4D9E.toInt(), 0xFF8D5CFF.toInt(), 0xFFFFA52E.toInt())[Math.floorMod(o.variant, 3)]
            drawMesh(mSphere, tx = wx, ty = 2.25f, tz = wz, sx = 2.25f, sy = 2.25f, sz = 1.65f, colorHex = bossColor)
            drawGummyBear(wx, 0.15f, wz, 2.15f, o.rotY * 57.3f)
            drawMesh(mSphere, tx = wx - 0.58f, ty = 2.95f, tz = wz + 1.36f, sx = 0.34f, sy = 0.25f, sz = 0.14f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
            drawMesh(mSphere, tx = wx + 0.58f, ty = 2.95f, tz = wz + 1.36f, sx = 0.34f, sy = 0.25f, sz = 0.14f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
            drawGlow(mSphere, wx, 2.0f, wz, 3.4f, 3.4f, 2.6f, bossColor, 0.18f * nightGlow())
            return
        }
        if (GameCatalog.isCrystalTheme(dayTi) && drawCrystalObstacle(o, wx, wz)) return
        if (dayTi == GameCatalog.COVE_BOARDWALK_THEME_INDEX || dayTi == GameCatalog.DONUT_FACTORY_THEME_INDEX || dayTi == GameCatalog.PATISSERIE_CITY_THEME_INDEX ||
            dayTi == GameCatalog.FROST_GROTTO_THEME_INDEX || dayTi == GameCatalog.CLOUD_KINGDOM_THEME_INDEX ||
            dayTi == GameCatalog.MUSHROOM_GROVE_THEME_INDEX || dayTi == GameCatalog.RAINBOW_FALLS_THEME_INDEX ||
            dayTi == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX || dayTi == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX) {
            drawNewestObstacle(o, wx, wz)
            return
        }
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
                } else if (ti == GameCatalog.GUMMY_JUNGLE_THEME_INDEX) {
                    drawGummyBear(wx, 0f, wz, 1.15f, o.rotY * 57.3f)
                } else if (ti == GameCatalog.COTTON_CARNIVAL_THEME_INDEX) {
                    drawGummyBear(wx, 0f, wz, 1.0f, o.rotY * 57.3f)
                } else {
                    drawGummyBear(wx, 0f, wz, 1.05f, o.rotY * 57.3f)
                }
            }
            ObstacleKind.CARAMEL_CUBE -> {
                val ti = engine.activeThemeIndex
                if (ti == GameCatalog.CHURRO_CANYON_THEME_INDEX) {
                    drawChurroBundle(wx, wz, o.rotY * 57.3f)
                } else if (ti == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
                    drawButterPat(wx, wz)
                } else if (ti == GameCatalog.MARSHMALLOW_THEME_INDEX) {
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
                if (fenceTi == GameCatalog.CHURRO_CANYON_THEME_INDEX || fenceTi == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
                    drawWaffleObstacle(wx, wz, o.rotY * 57.3f)
                } else if (fenceTi == GameCatalog.GUMMY_JUNGLE_THEME_INDEX) {
                    drawBlackHurdle(wx, wz)
                } else if (fenceTi == GameCatalog.COTTON_CARNIVAL_THEME_INDEX) {
                    for (s in intArrayOf(-1, 1)) drawMesh(mBox, tex = texCane, tx = wx + s * 1.5f, ty = 0.7f, tz = wz, sx = 0.22f, sy = 1.4f, sz = 0.22f, uvRepX = 1f, uvRepY = 2f)
                    drawMesh(mBox, tex = texCane, tx = wx, ty = 0.55f, tz = wz, sx = 3.3f, sy = 0.22f, sz = 0.2f, uvRepX = 4f, uvRepY = 1f)
                    drawMesh(mBox, tex = texCane, tx = wx, ty = 1.08f, tz = wz, sx = 3.3f, sy = 0.22f, sz = 0.2f, uvRepX = 4f, uvRepY = 1f)
                    drawMesh(mSphere, tx = wx - 0.9f, ty = 1.36f, tz = wz, sx = 0.32f, sy = 0.32f, sz = 0.32f, colorHex = 0xFFFFB0D0.toInt(), unlit = true)
                    drawMesh(mSphere, tx = wx + 0.9f, ty = 1.36f, tz = wz, sx = 0.32f, sy = 0.32f, sz = 0.32f, colorHex = 0xFF9DF3FF.toInt(), unlit = true)
                } else if (engine.activeThemeIndex == GameCatalog.GINGERBREAD_THEME_INDEX) {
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
                val macTi = engine.activeThemeIndex
                if (macTi == GameCatalog.GUMMY_JUNGLE_THEME_INDEX) {
                    // Cluster of bright jellybeans.
                    val jc = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 0xFF4CC9F0.toInt(), 0xFF06D6A0.toInt(), 0xFFFF8A3D.toInt(), 0xFFB07CFF.toInt())
                    for (k in 0 until 6) {
                        val a = k * 1.05f
                        drawMesh(mSphere, tx = wx + cos(a) * 0.62f * (if (k < 3) 1f else 0.25f), ty = 0.42f + (if (k == 0) 1.25f else 0f) + (if (k < 3) 0f else 0.35f), tz = wz + sin(a) * 0.5f, ry = k * 40f, rz = 20f * (if (k % 2 == 0) 1f else -1f), sx = 0.62f, sy = 0.42f, sz = 0.42f, colorHex = jc[k % jc.size])
                    }
                } else if (macTi == GameCatalog.CHURRO_CANYON_THEME_INDEX) {
                    drawCinnamonStar(wx, wz, o.rotY * 57.3f)
                } else if (macTi == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
                    drawBlueberry(wx, wz)
                } else if (macTi == GameCatalog.COTTON_CARNIVAL_THEME_INDEX) {
                    drawCottonPuffObstacle(wx, wz)
                } else {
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
                val chocTi = engine.activeThemeIndex
                if (chocTi == GameCatalog.CHURRO_CANYON_THEME_INDEX) {
                    drawPuddle(wx, wz, 0xFF4A2612.toInt(), 0xFF7A4526.toInt())
                } else if (chocTi == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
                    drawPuddle(wx, wz, 0xFFC9721E.toInt(), 0xFFE8963A.toInt())
                } else {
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
                if (ti == GameCatalog.PANCAKE_HILLS_THEME_INDEX) {
                    drawSpatulaGate(wx, wz)
                } else if (ti == GameCatalog.GUMMY_JUNGLE_THEME_INDEX || ti == GameCatalog.CHURRO_CANYON_THEME_INDEX || ti == GameCatalog.COTTON_CARNIVAL_THEME_INDEX) {
                    // Red-and-white candy cane hurdle gate: slide under it.
                    for (s in intArrayOf(-1, 1)) {
                        drawMesh(mCylinder, tex = texCane, tx = wx + s * 1.4f, ty = 0.57f, tz = wz, sx = 0.24f, sy = 1.15f, sz = 0.24f, uvRepX = 1f, uvRepY = 2f)
                    }
                    drawMesh(mBox, tex = texCane, tx = wx, ty = 1.75f, tz = wz, sx = 3.3f, sy = 0.5f, sz = 0.4f, uvRepX = 4f, uvRepY = 1f)
                    drawMesh(mSphere, tx = wx, ty = 2.05f, tz = wz, sx = 0.26f, sy = 0.26f, sz = 0.26f, colorHex = if (ti == GameCatalog.COTTON_CARNIVAL_THEME_INDEX) 0xFFFFD166.toInt() else 0xFFFFF3D6.toInt())
                } else if (ti == GameCatalog.GINGERBREAD_THEME_INDEX) {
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
            ObstacleKind.CANDY_BOSS -> {
                // Oversized gummy guardian used by the boss-run chase encounters.
                val bossColor = intArrayOf(0xFFFF4D9E.toInt(), 0xFF8D5CFF.toInt(), 0xFFFFA52E.toInt())[Math.floorMod(o.variant, 3)]
                drawMesh(mSphere, tx = wx, ty = 2.25f, tz = wz, sx = 2.25f, sy = 2.25f, sz = 1.65f, colorHex = bossColor)
                drawGummyBear(wx, 0.15f, wz, 2.15f, o.rotY * 57.3f)
                drawMesh(mSphere, tx = wx - 0.58f, ty = 2.95f, tz = wz + 1.36f, sx = 0.34f, sy = 0.25f, sz = 0.14f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                drawMesh(mSphere, tx = wx + 0.58f, ty = 2.95f, tz = wz + 1.36f, sx = 0.34f, sy = 0.25f, sz = 0.14f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                drawGlow(mSphere, wx, 2.0f, wz, 3.4f, 3.4f, 2.6f, bossColor, 0.18f * nightGlow())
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
        // Dark lacquered support poles frame the lantern canopy.
        for (side in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = side * 8.9f, ty = 4.6f, tz = segZ, sx = 0.22f, sy = 9.2f, sz = 0.22f, colorHex = 0xFF4A2E1E.toInt())
            drawMesh(mSphere, tx = side * 8.9f, ty = 9.15f, tz = segZ, sx = 0.34f, sy = 0.24f, sz = 0.34f, colorHex = 0xFFFFD166.toInt(), unlit = true)
        }
        for (i in 0 until 7) {
            val u = i / 6f
            val x = -8.9f + u * 17.8f
            val sag = 1.6f * sin(u * PI.toFloat())
            val y = 8.9f - sag
            val ly = y - 0.55f
            val lcol = if (i % 2 == 0) 0xFFFF5548.toInt() else 0xFFFFA52F.toInt()
            val pulse = 0.82f + 0.18f * sin(engine.t * 2.2f + i * 0.9f)
            drawGlow(mSphere, x, ly, segZ, (0.55f + 0.25f * g) * pulse, (0.65f + 0.25f * g) * pulse, (0.55f + 0.25f * g) * pulse, 0xFFFFD166.toInt(), 0.28f + 0.24f * g)
            // A softly rounded cylindrical silk lantern reads as a hanging paper lantern,
            // rather than a floating orb; the gold fittings and tassel finish its silhouette.
            drawMesh(mCylinder, tx = x, ty = ly, tz = segZ, sx = 0.34f, sy = 0.54f, sz = 0.34f, colorHex = lcol, unlit = true)
            drawMesh(mCylinder, tx = x, ty = ly + 0.31f, tz = segZ, sx = 0.30f, sy = 0.10f, sz = 0.30f, colorHex = 0xFFFFD166.toInt(), unlit = true)
            drawMesh(mCylinder, tx = x, ty = ly - 0.43f, tz = segZ, sx = 0.045f, sy = 0.30f, sz = 0.045f, colorHex = 0xFFFFD166.toInt(), unlit = true)
            drawGlow(mSphere, x, ly, segZ, (1.1f + 0.7f * g) * pulse, (1.1f + 0.7f * g) * pulse, (1.1f + 0.7f * g) * pulse, 0xFFFF8A3A.toInt(), 0.18f * g)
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

    // ---- Candy Cove Boardwalk scenery ----
    private val coralCols = intArrayOf(0xFFF48FB8.toInt(), 0xFFFFA65C.toInt(), 0xFF8FD8E0.toInt(), 0xFFB89AE8.toInt(), 0xFFFFD166.toInt(), 0xFF7FD8B0.toInt())

    /** Big sandy rock arch with coral and a small palm on top. */
    private fun drawCoralArch(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, side: Int) {
        val rock = 0xFFD9A878.toInt()
        val light = 0xFFEEC49A.toInt()
        drawMesh(mSphere, tx = wx - 3.2f * s, ty = 2.4f * s, tz = wz, sx = 3.2f * s, sy = 4.8f * s, sz = 3.0f * s, colorHex = rock)
        drawMesh(mSphere, tx = wx + 3.2f * s, ty = 2.0f * s, tz = wz, sx = 2.8f * s, sy = 4.0f * s, sz = 2.8f * s, colorHex = rock)
        drawMesh(mSphere, tx = wx - 0.4f * s, ty = 5.4f * s, tz = wz, sx = 4.4f * s, sy = 2.4f * s, sz = 2.8f * s, colorHex = light)
        drawMesh(mSphere, tx = wx + 2.8f * s, ty = 3.2f * s, tz = wz + 1.0f * s, sx = 1.5f * s, sy = 1.6f * s, sz = 1.0f * s, colorHex = light, alpha = 0.7f)
        for (k in 0 until 5) {
            val a = k * 1.26f + 0.4f
            val c = coralCols[k % coralCols.size]
            drawMesh(mCylinder, tx = wx + cos(a) * 2.6f * s, ty = 6.4f * s + (k % 2) * 0.3f * s, tz = wz + sin(a) * 0.8f * s, rz = (k - 2) * 8f, sx = 0.45f * s, sy = 1.5f * s, sz = 0.45f * s, colorHex = c)
            drawMesh(mSphere, tx = wx + cos(a) * 2.6f * s, ty = 7.2f * s + (k % 2) * 0.3f * s, tz = wz + sin(a) * 0.8f * s, sx = 0.42f * s, sy = 0.42f * s, sz = 0.42f * s, colorHex = c)
        }
        // Tiny palm on top.
        drawMesh(mCylinder, tx = wx - 1.4f * s, ty = 7.6f * s, tz = wz, rz = -8f, sx = 0.3f * s, sy = 2.4f * s, sz = 0.3f * s, colorHex = 0xFF8A6A42.toInt())
        for (k in 0 until 6) {
            val a = k * 1.047f
            drawMesh(mSphere, tx = wx - 1.4f * s + cos(a) * 1.2f * s, ty = 8.7f * s + sin(a) * 0.3f * s, tz = wz + sin(a) * 0.4f * s, ry = a * 57.3f, rz = 22f, sx = 1.8f * s, sy = 0.32f * s, sz = 0.7f * s, colorHex = 0xFF4FB86A.toInt())
        }
    }

    /** Pastel branching coral formation with polyps and a pearl at its base. */
    private fun drawCoralRock(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val main = coralCols[Math.floorMod(variant, coralCols.size)]
        val second = coralCols[Math.floorMod(variant + 2, coralCols.size)]
        val third = coralCols[Math.floorMod(variant + 4, coralCols.size)]
        drawMesh(mSphere, tx = wx, ty = 0.35f * s, tz = wz, sx = 2.3f * s, sy = 0.7f * s, sz = 2.0f * s, colorHex = 0xFFF2D8A8.toInt())
        // Main branching coral: thick trunk and three arms.
        drawMesh(mCylinder, tx = wx, ty = 2.0f * s, tz = wz, rz = (variant - 1) * 5f, sx = 0.95f * s, sy = 4.0f * s, sz = 0.95f * s, colorHex = main)
        drawMesh(mCylinder, tx = wx - 1.0f * s, ty = 2.6f * s, tz = wz, rz = 38f, sx = 0.65f * s, sy = 2.6f * s, sz = 0.65f * s, colorHex = main)
        drawMesh(mCylinder, tx = wx + 1.1f * s, ty = 3.0f * s, tz = wz, rz = -34f, sx = 0.65f * s, sy = 2.8f * s, sz = 0.65f * s, colorHex = main)
        drawMesh(mSphere, tx = wx - 1.8f * s, ty = 3.7f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.62f * s, colorHex = main)
        drawMesh(mSphere, tx = wx + 1.9f * s, ty = 4.2f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.62f * s, colorHex = main)
        drawMesh(mSphere, tx = wx, ty = 4.2f * s, tz = wz, sx = 0.7f * s, sy = 0.7f * s, sz = 0.7f * s, colorHex = second)
        // Small tube corals around the base.
        for (k in 0 until 4) {
            val a = k * 1.57f + 0.5f
            drawMesh(mCylinder, tx = wx + cos(a) * 1.5f * s, ty = 0.9f * s, tz = wz + sin(a) * 1.2f * s, rz = (k - 1) * 10f, sx = 0.38f * s, sy = 1.5f * s + (k % 2) * 0.5f * s, sz = 0.38f * s, colorHex = if (k % 2 == 0) third else second)
            drawMesh(mSphere, tx = wx + cos(a) * 1.5f * s, ty = 1.7f * s + (k % 2) * 0.3f * s, tz = wz + sin(a) * 1.2f * s, sx = 0.3f * s, sy = 0.28f * s, sz = 0.3f * s, colorHex = if (k % 2 == 0) third else second)
        }
        drawMesh(mSphere, tx = wx + 1.4f * s, ty = 0.55f * s, tz = wz + 1.5f * s, sx = 0.6f * s, sy = 0.6f * s, sz = 0.6f * s, colorHex = 0xFFFFF6EC.toInt())
        drawMesh(mSphere, tx = wx + 1.25f * s, ty = 0.75f * s, tz = wz + 1.78f * s, sx = 0.2f * s, sy = 0.16f * s, sz = 0.1f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.8f, unlit = true)
    }

    /** Floating translucent jellyfish with a soft glow and trailing tentacles. */
    private fun drawJellyfish(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFB0D8.toInt(), 0xFFC7A6FF.toInt(), 0xFFA6E2FF.toInt())
        val c = cols[Math.floorMod(variant, cols.size)]
        val bob = sin(engine.t * 1.4f + wx * 0.4f + wz * 0.2f) * 0.4f
        val y = wy + 4.2f * s + bob
        drawMesh(mSphere, tx = wx, ty = y, tz = wz, sx = 1.25f * s, sy = 1.05f * s, sz = 1.25f * s, colorHex = c, alpha = 0.62f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = y - 0.35f * s, tz = wz, sx = 1.05f * s, sy = 0.55f * s, sz = 1.05f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.35f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = y + 0.15f * s, tz = wz, sx = 1.55f * s, sy = 1.35f * s, sz = 1.55f * s, colorHex = c, alpha = 0.14f, unlit = true)
        for (k in 0 until 4) {
            val ox = (k - 1.5f) * 0.45f * s
            val wave = sin(engine.t * 2f + k * 1.1f) * 0.25f * s
            drawMesh(mCylinder, tx = wx + ox + wave, ty = y - 1.5f * s, tz = wz, rz = sin(engine.t * 1.5f + k) * 12f, sx = 0.14f * s, sy = 2.0f * s, sz = 0.14f * s, colorHex = c, alpha = 0.6f, unlit = true)
        }
    }

    /** Small sand mound with two or three shiny pearls. */
    private fun drawPearlCluster(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        drawMesh(mSphere, tx = wx, ty = 0.22f * s, tz = wz, sx = 1.7f * s, sy = 0.5f * s, sz = 1.5f * s, colorHex = 0xFFF2D8A8.toInt())
        val pearls = arrayOf(floatArrayOf(0f, 0.7f, 0.2f, 0.62f), floatArrayOf(-0.7f, 0.5f, -0.3f, 0.48f), floatArrayOf(0.75f, 0.45f, 0.3f, 0.42f))
        for ((i, p) in pearls.withIndex()) {
            if (i == 2 && variant % 2 == 0) continue
            val r = p[3] * s
            drawMesh(mSphere, tx = wx + p[0] * s, ty = p[1] * s, tz = wz + p[2] * s, sx = r, sy = r, sz = r, colorHex = 0xFFFFF6EC.toInt())
            drawMesh(mSphere, tx = wx + p[0] * s - r * 0.3f, ty = p[1] * s + r * 0.35f, tz = wz + p[2] * s + r * 0.8f, sx = r * 0.34f, sy = r * 0.24f, sz = r * 0.14f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.85f, unlit = true)
        }
    }

    /** Striped beach parasol with a towel on the sand. */
    private fun drawBeachUmbrella(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val c1 = intArrayOf(0xFFFF8FB8.toInt(), 0xFFFFD166.toInt(), 0xFF8FD9E8.toInt())[Math.floorMod(variant, 3)]
        drawMesh(mCylinder, tx = wx, ty = 1.7f * s, tz = wz, rz = 8f, sx = 0.14f * s, sy = 3.4f * s, sz = 0.14f * s, colorHex = 0xFFFFF6EC.toInt())
        drawMesh(mSphere, tx = wx + 0.25f * s, ty = 3.35f * s, tz = wz, sx = 2.1f * s, sy = 0.55f * s, sz = 2.1f * s, colorHex = c1)
        drawMesh(mCylinder, tx = wx + 0.25f * s, ty = 3.16f * s, tz = wz, sx = 2.2f * s, sy = 0.12f * s, sz = 2.2f * s, colorHex = 0xFFFFFBF6.toInt())
        drawMesh(mSphere, tx = wx + 0.25f * s, ty = 3.62f * s, tz = wz, sx = 0.35f * s, sy = 0.25f * s, sz = 0.35f * s, colorHex = 0xFFFFFBF6.toInt())
        // Striped towel on the sand.
        for (k in 0 until 4) {
            drawMesh(mBox, tx = wx + 1.6f * s + k * 0.36f * s, ty = 0.10f * s, tz = wz + 1.0f * s, ry = rotYDeg, sx = 0.36f * s, sy = 0.07f * s, sz = 2.2f * s, colorHex = if (k % 2 == 0) c1 else 0xFFFFFBF6.toInt(), unlit = true)
        }
    }

    /** Curved palm tree with wide green fronds and coconuts. */
    private fun drawPalmTree(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val lean = if (variant % 2 == 0) 1f else -1f
        drawMesh(mCylinder, tx = wx, ty = 1.5f * s, tz = wz, rz = -lean * 6f, sx = 0.62f * s, sy = 3.2f * s, sz = 0.62f * s, colorHex = 0xFF8A6A42.toInt())
        drawMesh(mCylinder, tx = wx + lean * 0.35f * s, ty = 4.2f * s, tz = wz, rz = -lean * 12f, sx = 0.54f * s, sy = 2.8f * s, sz = 0.54f * s, colorHex = 0xFF9A7A4E.toInt())
        drawMesh(mCylinder, tx = wx + lean * 0.85f * s, ty = 6.5f * s, tz = wz, rz = -lean * 18f, sx = 0.48f * s, sy = 2.4f * s, sz = 0.48f * s, colorHex = 0xFF8A6A42.toInt())
        val topX = wx + lean * 1.35f * s
        val topY = 7.7f * s
        for (k in 0 until 7) {
            val a = k * 0.898f + 0.3f
            drawMesh(mSphere, tx = topX + cos(a) * 1.7f * s, ty = topY + sin(a) * 0.7f * s, tz = wz + sin(a) * 1.2f * s, ry = a * 57.3f, rz = 28f * sin(a), sx = 2.5f * s, sy = 0.34f * s, sz = 0.95f * s, colorHex = if (k % 2 == 0) 0xFF4FB86A.toInt() else 0xFF63C878.toInt())
        }
        for (k in 0 until 3) {
            val a = k * 2.1f
            drawMesh(mSphere, tx = topX + cos(a) * 0.42f * s, ty = topY - 0.3f * s, tz = wz + sin(a) * 0.42f * s, sx = 0.42f * s, sy = 0.42f * s, sz = 0.42f * s, colorHex = 0xFF6B4A28.toInt())
        }
    }

    /** Low sandy island mound with a little grass and coral. */
    private fun drawSeaIsland(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int, side: Int) {
        drawMesh(mSphere, tx = wx, ty = 0.25f * s, tz = wz, sx = 5.2f * s, sy = 1.5f * s, sz = 4.2f * s, colorHex = 0xFFF2D8A8.toInt())
        drawMesh(mSphere, tx = wx - side * 0.8f * s, ty = 0.05f * s, tz = wz + 1.2f * s, sx = 4.0f * s, sy = 0.9f * s, sz = 3.0f * s, colorHex = 0xFFE8C890.toInt())
        for (k in 0 until 3) {
            val a = k * 2.1f + variant
            drawMesh(mSphere, tx = wx + cos(a) * 2.2f * s, ty = 0.85f * s, tz = wz + sin(a) * 1.6f * s, sx = 0.5f * s, sy = 0.44f * s, sz = 0.5f * s, colorHex = coralCols[(variant + k) % coralCols.size])
        }
        drawMesh(mSphere, tx = wx + 1.8f * s, ty = 0.55f * s, tz = wz + 1.5f * s, sx = 0.55f * s, sy = 0.5f * s, sz = 0.55f * s, colorHex = 0xFFFFF6EC.toInt())
    }

    /** Striped swim ring bobbing on the sea. */
    private fun drawSwimRing(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val c = if (variant % 2 == 0) 0xFFFF8FB8.toInt() else 0xFF8FD9E8.toInt()
        val bob = sin(engine.t * 1.8f + wx) * 0.08f
        drawMesh(mTorusFull, tx = wx, ty = wy + 0.32f * s + bob, tz = wz, rx = 90f, sx = 1.1f * s, sy = 1.1f * s, sz = 0.55f * s, colorHex = c, unlit = true)
        for (k in 0 until 4) {
            val a = k * 1.57f + 0.4f
            drawMesh(mTorusHalf, tx = wx + cos(a) * 1.1f * s, ty = wy + 0.34f * s + bob, tz = wz + sin(a) * 1.1f * s, ry = a * 57.3f, rx = 90f, sx = 0.44f * s, sy = 0.44f * s, sz = 0.5f * s, colorHex = 0xFFFFFBF6.toInt(), unlit = true)
        }
    }

    // ---- Donut Factory scenery ----
    /** Wall gear shaped like a donut or chocolate cog with teeth. */
    private fun drawFactoryGear(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val cols = intArrayOf(0xFFB87A36.toInt(), 0xFFF48FB0.toInt(), 0xFFE8A86A.toInt())
        val c = cols[Math.floorMod(variant, 3)]
        val spin = engine.t * 16f * (if (variant % 2 == 0) 1f else -1f)
        drawMesh(mCylinder, tx = wx, ty = 3.4f * s, tz = wz, rx = 90f, rz = rotYDeg + spin, sx = 2.3f * s, sy = 0.55f * s, sz = 2.3f * s, colorHex = c)
        drawMesh(mCylinder, tx = wx, ty = 3.4f * s, tz = wz + 0.32f * s, rx = 90f, rz = rotYDeg + spin, sx = 1.3f * s, sy = 0.3f * s, sz = 1.3f * s, colorHex = 0xFF4A3428.toInt())
        for (k in 0 until 8) {
            val a = k * 0.7854f + spin * 0.01745f
            drawMesh(mBox, tx = wx + cos(a) * 2.55f * s, ty = 3.4f * s + sin(a) * 2.55f * s, tz = wz, rz = a * 57.3f + 90f, sx = 0.75f * s, sy = 0.65f * s, sz = 0.5f * s, colorHex = c)
        }
        if (variant % 3 == 1) {
            for (k in 0 until 6) {
                val a = k * 1.05f
                drawMesh(mBox, tx = wx + cos(a) * 1.7f * s, ty = 3.4f * s + sin(a) * 1.7f * s, tz = wz + 0.42f * s, rz = a * 57.3f + 40f, sx = 0.36f * s, sy = 0.10f * s, sz = 0.08f * s, colorHex = jellybeanPalette[k % jellybeanPalette.size], unlit = true)
            }
        }
        drawMesh(mCylinder, tx = wx, ty = 3.4f * s, tz = wz - 0.1f * s, rx = 90f, rz = rotYDeg, sx = 0.6f * s, sy = 0.8f * s, sz = 0.6f * s, colorHex = 0xFF9AA0A8.toInt())
    }

    /** Big metal mixing bowl filled with pink icing, dripping over the rim, with a whisk. */
    private fun drawMixingBowl(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val metal = 0xFFB8BEC8.toInt()
        val dark = 0xFF8A909A.toInt()
        val pink = 0xFFF48FB0.toInt()
        for (k in 0 until 4) {
            val a = k * 1.57f + 0.78f
            drawMesh(mCylinder, tx = wx + cos(a) * 1.3f * s, ty = 0.35f * s, tz = wz + sin(a) * 1.1f * s, sx = 0.34f * s, sy = 0.7f * s, sz = 0.34f * s, colorHex = dark)
        }
        drawMesh(mCylinder, tx = wx, ty = 1.5f * s, tz = wz, sx = 2.9f * s, sy = 2.2f * s, sz = 2.9f * s, colorHex = metal)
        drawMesh(mSphere, tx = wx, ty = 2.4f * s, tz = wz, sx = 2.95f * s, sy = 0.9f * s, sz = 2.95f * s, colorHex = pink)
        for (k in 0 until 6) {
            val a = k * 1.047f + 0.3f
            val dl = (0.8f + (k % 3) * 0.45f) * s
            drawMesh(mCylinder, tx = wx + cos(a) * 1.42f * s, ty = 2.35f * s - dl * 0.5f, tz = wz + sin(a) * 1.42f * s, sx = 0.42f * s, sy = dl, sz = 0.42f * s, colorHex = pink)
            drawMesh(mSphere, tx = wx + cos(a) * 1.42f * s, ty = 2.35f * s - dl, tz = wz + sin(a) * 1.42f * s, sx = 0.28f * s, sy = 0.32f * s, sz = 0.28f * s, colorHex = pink)
        }
        // Whisk rising from the bowl.
        drawMesh(mCylinder, tx = wx + 0.5f * s, ty = 5.0f * s, tz = wz, rx = 90f, rz = 18f, sx = 0.22f * s, sy = 4.0f * s, sz = 0.22f * s, colorHex = 0xFF8A909A.toInt())
        for (k in 0 until 3) {
            drawMesh(mBox, tx = wx + 0.1f * s + k * 0.2f * s, ty = 3.3f * s, tz = wz, rx = 90f, rz = 18f + (k - 1) * 14f, sx = 0.12f * s, sy = 2.4f * s, sz = 0.42f * s, colorHex = 0xFFC8CED8.toInt())
        }
        // Steam puffs.
        for (k in 0 until 3) {
            val rise = (engine.t * 0.8f + k * 0.5f) % 1.5f
            drawMesh(mSphere, tx = wx - 0.6f * s + sin(engine.t + k) * 0.3f * s, ty = 3.4f * s + rise * 1.6f * s, tz = wz, sx = 0.8f * s, sy = 0.6f * s, sz = 0.8f * s, colorHex = 0xFFFFF6F0.toInt(), alpha = 0.35f * (1f - rise / 1.6f), unlit = true)
        }
    }

    /** Factory conveyor belt carrying glazed donuts along the side. */
    private fun drawConveyorBelt(wx: Float, wy: Float, wz: Float, s: Float, variant: Int, side: Int) {
        val body = 0xFF6B6B78.toInt()
        val top = 0xFF8A8A96.toInt()
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + k * 1.0f * s, ty = 0.6f * s, tz = wz, sx = 0.3f * s, sy = 1.2f * s, sz = 0.3f * s, colorHex = 0xFF4A4A54.toInt())
        }
        drawMesh(mBox, tx = wx, ty = 1.15f * s, tz = wz, sx = 2.6f * s, sy = 0.5f * s, sz = PhysicsConfig.SEG_LEN * 0.96f, colorHex = body)
        drawMesh(mBox, tx = wx, ty = 1.44f * s, tz = wz, sx = 2.3f * s, sy = 0.12f * s, sz = PhysicsConfig.SEG_LEN * 0.96f, colorHex = top, unlit = true)
        for (k in 0 until 4) {
            val roll = ((engine.t * 2.2f + k * 2f + if (variant == 0) 0.8f else 0f) % 4f) - 2f
            val zz = wz + roll * 1.8f
            val dy = 1.74f * s
            val dough = 0xFFE8B56A.toInt()
            drawMesh(mTorusFull, tx = wx, ty = dy, tz = zz, sx = 0.72f * s, sy = 0.72f * s, sz = 0.42f * s, colorHex = dough)
            val icing = if ((k + variant) % 3 == 0) 0xFF6B3E22.toInt() else 0xFFF48FB0.toInt()
            drawMesh(mTorusFull, tx = wx, ty = dy + 0.14f * s, tz = zz, sx = 0.68f * s, sy = 0.68f * s, sz = 0.22f * s, colorHex = icing)
            for (j in 0 until 3) {
                val a = j * 2.1f + k
                drawMesh(mBox, tx = wx + cos(a) * 0.44f * s, ty = dy + 0.26f * s, tz = zz + sin(a) * 0.44f * s, ry = j * 50f, rz = 65f, sx = 0.22f * s, sy = 0.06f * s, sz = 0.07f * s, colorHex = jellybeanPalette[(j + k) % jellybeanPalette.size], unlit = true)
            }
        }
    }

    /** Metal icing tank with pink icing dripping over the rim and sprinkles in the hopper. */
    private fun drawIcingTank(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val metal = 0xFFB8BEC8.toInt()
        drawMesh(mCylinder, tx = wx, ty = 2.4f * s, tz = wz, sx = 2.8f * s, sy = 4.6f * s, sz = 2.8f * s, colorHex = metal)
        drawMesh(mSphere, tx = wx, ty = 4.8f * s, tz = wz, sx = 2.8f * s, sy = 1.2f * s, sz = 2.8f * s, colorHex = 0xFFC8CED8.toInt())
        drawMesh(mCylinder, tx = wx, ty = 5.5f * s, tz = wz, sx = 1.2f * s, sy = 1.2f * s, sz = 1.2f * s, colorHex = 0xFF9AA0A8.toInt())
        // Glass hopper with sprinkles on top.
        drawMesh(mCylinder, tx = wx, ty = 6.9f * s, tz = wz, sx = 2.0f * s, sy = 1.7f * s, sz = 2.0f * s, colorHex = 0xFF8FD9F2.toInt(), alpha = 0.55f)
        for (k in 0 until 8) {
            val a = k * 0.8f
            drawMesh(mBox, tx = wx + cos(a) * 0.7f * s, ty = 6.6f * s + (k % 3) * 0.42f * s, tz = wz + sin(a) * 0.7f * s, ry = k * 40f, rz = 60f, sx = 0.28f * s, sy = 0.08f * s, sz = 0.1f * s, colorHex = jellybeanPalette[k % jellybeanPalette.size], unlit = true)
        }
        // Pink icing rim and drips.
        drawMesh(mCylinder, tx = wx, ty = 4.9f * s, tz = wz, sx = 3.0f * s, sy = 0.45f * s, sz = 3.0f * s, colorHex = 0xFFF48FB0.toInt())
        for (k in 0 until 5) {
            val a = k * 1.26f + 0.4f
            val dl = (0.7f + (k % 2) * 0.5f) * s
            drawMesh(mCylinder, tx = wx + cos(a) * 1.46f * s, ty = 4.8f * s - dl * 0.4f, tz = wz + sin(a) * 1.46f * s, sx = 0.42f * s, sy = dl, sz = 0.42f * s, colorHex = 0xFFF48FB0.toInt())
        }
        // Side pipe.
        drawMesh(mCylinder, tx = wx + 2.0f * s, ty = 2.0f * s, tz = wz, rz = 90f, sx = 0.6f * s, sy = 2.2f * s, sz = 0.6f * s, colorHex = 0xFF9AA0A8.toInt())
    }

    /** Big glowing factory oven with donuts on the racks. */
    private fun drawDonutOven(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val metal = 0xFFA8AEB8.toInt()
        drawMesh(mBox, tx = wx, ty = 2.4f * s, tz = wz, ry = rotYDeg, sx = 4.2f * s, sy = 4.8f * s, sz = 3.0f * s, colorHex = metal)
        drawMesh(mBox, tx = wx, ty = 4.95f * s, tz = wz, ry = rotYDeg, sx = 4.4f * s, sy = 0.35f * s, sz = 3.2f * s, colorHex = 0xFF8A909A.toInt())
        drawMesh(mBox, tx = wx, ty = 2.7f * s, tz = wz + 1.5f * s, ry = rotYDeg, sx = 2.6f * s, sy = 2.0f * s, sz = 0.14f * s, colorHex = 0xFFFFB04D.toInt(), unlit = true)
        drawMesh(mBox, tx = wx, ty = 2.7f * s, tz = wz + 1.56f * s, ry = rotYDeg, sx = 2.2f * s, sy = 1.6f * s, sz = 0.08f * s, colorHex = 0xFFFFE0A0.toInt(), unlit = true)
        for (k in 0 until 3) {
            drawMesh(mTorusFull, tx = wx + (k - 1) * 0.72f * s, ty = 2.5f * s + (k % 2) * 0.45f * s, tz = wz + 1.66f * s, ry = rotYDeg, rx = 90f, sx = 0.34f * s, sy = 0.34f * s, sz = 0.2f * s, colorHex = 0xFFB87A36.toInt())
        }
        drawMesh(mCylinder, tx = wx + 1.2f * s, ty = 5.6f * s, tz = wz, sx = 0.8f * s, sy = 1.4f * s, sz = 0.8f * s, colorHex = 0xFF8A909A.toInt())
        drawMesh(mCylinder, tx = wx - 1.3f * s, ty = 3.6f * s, tz = wz + 1.52f * s, rx = 90f, sx = 0.3f * s, sy = 0.25f * s, sz = 0.3f * s, colorHex = 0xFFE86A8A.toInt())
        drawMesh(mSphere, tx = wx, ty = 5.0f * s, tz = wz + 1.0f * s, sx = 4.6f * s, sy = 2.2f * s, sz = 3.2f * s, colorHex = 0xFFFFE0A0.toInt(), alpha = 0.12f, unlit = true)
    }

    /** Two warm hanging factory lamps above every track segment. */
    private fun drawFactoryLamps(segZ: Float) {
        val cx = engine.camPos[0]
        for (s in intArrayOf(-1, 1)) {
            val lx = cx + s * 6.4f
            val lz = segZ - 1f
            drawMesh(mBox, tx = lx, ty = 13.5f, tz = lz, sx = 0.09f, sy = 3.4f, sz = 0.09f, colorHex = 0xFF4A3A34.toInt())
            drawMesh(mCylinder, tx = lx, ty = 11.7f, tz = lz, sx = 1.5f, sy = 0.55f, sz = 1.5f, colorHex = 0xFF6B4A44.toInt())
            drawMesh(mSphere, tx = lx, ty = 11.35f, tz = lz, sx = 0.55f, sy = 0.45f, sz = 0.55f, colorHex = 0xFFFFE9B8.toInt(), unlit = true)
            drawMesh(mSphere, tx = lx, ty = 11.3f, tz = lz, sx = 2.2f, sy = 1.6f, sz = 2.2f, colorHex = 0xFFFFD08A.toInt(), alpha = 0.2f, unlit = true)
        }
    }

    /** Tall silver factory pipe running from the floor to the roof. */
    private fun drawFactoryPipe(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val metal = 0xFFA8AEB8.toInt()
        val dark = 0xFF8A909A.toInt()
        drawMesh(mCylinder, tx = wx, ty = 5.5f * s, tz = wz, sx = 1.15f * s, sy = 11f * s, sz = 1.15f * s, colorHex = if (variant % 2 == 0) metal else dark)
        for (k in 0 until 3) {
            drawMesh(mCylinder, tx = wx, ty = (2.6f + k * 3.4f) * s, tz = wz, sx = 1.42f * s, sy = 0.32f * s, sz = 1.42f * s, colorHex = 0xFF7A808A.toInt())
        }
        drawMesh(mCylinder, tx = wx - 1.6f * s, ty = 9.5f * s, tz = wz, rz = 90f, sx = 0.95f * s, sy = 3.2f * s, sz = 0.95f * s, colorHex = metal)
    }

    /** Pile of glazed donuts stacked on the factory floor. */
    private fun drawDonutPile(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val icings = intArrayOf(0xFFF48FB0.toInt(), 0xFF6B3E22.toInt(), 0xFF8FD9F2.toInt())
        for (k in 0 until 5) {
            val ox = ((k % 3) - 1) * 0.9f * s
            val oz = (if (k < 3) 0f else 0.55f) * s
            val y = (if (k < 3) 0.34f else 0.85f) * s
            drawMesh(mTorusFull, tx = wx + ox, ty = y, tz = wz + oz, sx = 0.86f * s, sy = 0.86f * s, sz = 0.5f * s, colorHex = 0xFFE8B56A.toInt())
            drawMesh(mTorusFull, tx = wx + ox, ty = y + 0.16f * s, tz = wz + oz, sx = 0.8f * s, sy = 0.8f * s, sz = 0.24f * s, colorHex = icings[(k + variant) % icings.size])
        }
    }

    // ---- Patisserie City scenery ----
    /** Pastel townhouse with icing roof, cream peaks, arched windows and a striped awning. */
    private fun drawPastryBuilding(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int, side: Int) {
        val walls = intArrayOf(0xFFF8B8D0.toInt(), 0xFFFFF0D8.toInt(), 0xFFD8C4F0.toInt(), 0xFFB8E8D8.toInt())
        val awn = intArrayOf(0xFFFF8FB8.toInt(), 0xFFFFD166.toInt(), 0xFF8FD9E8.toInt(), 0xFFB89AE8.toInt())
        val wall = walls[Math.floorMod(variant, walls.size)]
        val c1 = awn[Math.floorMod(variant, awn.size)]
        val h = 8.2f * s
        val dir = if (side < 0) 1f else -1f
        drawMesh(mBox, tx = wx, ty = h * 0.5f, tz = wz, ry = rotYDeg, sx = 4.4f * s, sy = h, sz = 3.6f * s, colorHex = wall)
        drawMesh(mBox, tx = wx, ty = 0.35f * s, tz = wz, ry = rotYDeg, sx = 4.6f * s, sy = 0.7f * s, sz = 3.8f * s, colorHex = if (variant % 2 == 0) 0xFFFFE6EE.toInt() else 0xFFFFF6E8.toInt())
        // White icing roof band and whipped cream peaks.
        drawMesh(mBox, tx = wx, ty = h + 0.15f * s, tz = wz, ry = rotYDeg, sx = 4.7f * s, sy = 0.5f * s, sz = 3.9f * s, colorHex = 0xFFFFFBF6.toInt())
        for (k in 0 until 4) {
            val ox = (k - 1.5f) * 1.1f * s
            drawMesh(mSphere, tx = wx + ox, ty = h + 0.65f * s, tz = wz + dir * 1.4f * s, sx = 0.62f * s, sy = 0.85f * s, sz = 0.62f * s, colorHex = 0xFFFFFBF6.toInt())
        }
        // Arched windows on two floors facing the track.
        for (fl in 0 until 2) {
            for (k in 0 until 2) {
                val ox = (k - 0.5f) * 1.7f * s
                val wyy = (2.9f + fl * 2.4f) * s
                drawMesh(mBox, tx = wx + ox, ty = wyy, tz = wz + dir * 1.82f * s, ry = rotYDeg, sx = 1.02f * s, sy = 1.55f * s, sz = 0.12f * s, colorHex = 0xFFFFFBF6.toInt())
                drawMesh(mBox, tx = wx + ox, ty = wyy, tz = wz + dir * 1.87f * s, ry = rotYDeg, sx = 0.78f * s, sy = 1.3f * s, sz = 0.10f * s, colorHex = 0xFF8FA0C8.toInt(), unlit = true)
                drawMesh(mSphere, tx = wx + ox, ty = wyy + 0.78f * s, tz = wz + dir * 1.86f * s, sx = 0.80f * s, sy = 0.72f * s, sz = 0.22f * s, colorHex = 0xFF8FA0C8.toInt(), unlit = true)
                drawMesh(mBox, tx = wx + ox, ty = wyy - 0.78f * s, tz = wz + dir * 1.93f * s, ry = rotYDeg, sx = 1.18f * s, sy = 0.16f * s, sz = 0.26f * s, colorHex = 0xFFFFFBF6.toInt())
            }
        }
        // Striped awning over the ground floor.
        for (k in 0 until 6) {
            val ox = (k - 2.5f) * 0.72f * s
            drawMesh(mBox, tx = wx + ox, ty = 1.75f * s, tz = wz + dir * 2.05f * s, ry = rotYDeg, rx = 24f, sx = 0.72f * s, sy = 0.12f * s, sz = 1.3f * s, colorHex = if (k % 2 == 0) c1 else 0xFFFFFBF6.toInt())
        }
        drawMesh(mBox, tx = wx, ty = 1.25f * s, tz = wz + dir * 1.84f * s, ry = rotYDeg, sx = 1.1f * s, sy = 1.7f * s, sz = 0.12f * s, colorHex = 0xFFE8B56A.toInt())
        // Flower box.
        drawMesh(mBox, tx = wx + 1.5f * s, ty = 0.85f * s, tz = wz + dir * 2.1f * s, ry = rotYDeg, sx = 0.9f * s, sy = 0.35f * s, sz = 0.4f * s, colorHex = 0xFF6BA85A.toInt())
        for (k in 0 until 3) {
            drawMesh(mSphere, tx = wx + (1.2f + k * 0.3f) * s, ty = 1.12f * s, tz = wz + dir * 2.14f * s, sx = 0.22f * s, sy = 0.2f * s, sz = 0.2f * s, colorHex = jellybeanPalette[(k + variant) % jellybeanPalette.size])
        }
    }

    /** Tall stack of pastel macarons. */
    private fun drawMacaronTower(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFB0D0.toInt(), 0xFFC7A6FF.toInt(), 0xFFA6E8C8.toInt(), 0xFFFFE08A.toInt(), 0xFFA6D8F2.toInt())
        val n = 7 + (variant % 3)
        for (k in 0 until n) {
            val y = (0.5f + k * 0.95f) * s
            val c = cols[(k + variant) % cols.size]
            val r = (2.1f - k * 0.04f) * s
            drawMesh(mSphere, tx = wx, ty = y + 0.26f * s, tz = wz, sx = r, sy = 0.5f * s, sz = r * 0.85f, colorHex = c)
            drawMesh(mCylinder, tx = wx, ty = y + 0.52f * s, tz = wz, sx = r * 0.88f, sy = 0.24f * s, sz = r * 0.75f, colorHex = 0xFFFFFBF2.toInt())
            drawMesh(mSphere, tx = wx, ty = y + 0.80f * s, tz = wz, sx = r, sy = 0.46f * s, sz = r * 0.85f, colorHex = c)
        }
        val topY = (0.5f + n * 0.95f) * s
        drawMesh(mSphere, tx = wx, ty = topY, tz = wz, sx = 1.1f * s, sy = 0.8f * s, sz = 1.0f * s, colorHex = 0xFFFFFBF6.toInt())
        drawMesh(mSphere, tx = wx, ty = topY + 0.55f * s, tz = wz, sx = 0.4f * s, sy = 0.35f * s, sz = 0.4f * s, colorHex = 0xFFFF8FB8.toInt())
    }

    /** Pastry tower with a whipped cream swirl top and berry. */
    private fun drawCreamTower(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val base = if (variant % 2 == 0) 0xFFFFE0B8.toInt() else 0xFFF8C8DC.toInt()
        drawMesh(mCylinder, tx = wx, ty = 2.2f * s, tz = wz, sx = 2.2f * s, sy = 4.4f * s, sz = 2.2f * s, colorHex = base)
        for (k in 0 until 5) {
            drawMesh(mCylinder, tx = wx, ty = (0.9f + k * 0.95f) * s, tz = wz, sx = 2.28f * s, sy = 0.22f * s, sz = 2.28f * s, colorHex = 0xFFFFFBF6.toInt())
        }
        for (k in 0 until 4) {
            val r = (1.8f - k * 0.34f) * s
            drawMesh(mSphere, tx = wx + sin(k * 1.3f) * 0.12f * s, ty = (5.1f + k * 0.72f) * s, tz = wz, sx = r, sy = 0.75f * s, sz = r, colorHex = 0xFFFFFBF6.toInt())
        }
        drawMesh(mSphere, tx = wx, ty = (7.95f) * s, tz = wz, sx = 0.5f * s, sy = 0.5f * s, sz = 0.5f * s, colorHex = 0xFFE8455E.toInt())
    }

    /** Teal street lamp with a warm glowing lantern. */
    private fun drawPastryLamp(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        val teal = 0xFF3FA8A8.toInt()
        val dir = if (side < 0) 1f else -1f
        drawMesh(mCylinder, tx = wx, ty = 0.25f * s, tz = wz, sx = 0.7f * s, sy = 0.5f * s, sz = 0.7f * s, colorHex = teal)
        drawMesh(mCylinder, tx = wx, ty = 2.2f * s, tz = wz, sx = 0.34f * s, sy = 4.0f * s, sz = 0.34f * s, colorHex = teal)
        drawMesh(mBox, tx = wx + dir * 0.28f * s, ty = 4.2f * s, tz = wz, rz = dir * -24f, sx = 0.75f * s, sy = 0.16f * s, sz = 0.16f * s, colorHex = teal)
        drawMesh(mCylinder, tx = wx + dir * 0.62f * s, ty = 4.0f * s, tz = wz, sx = 0.62f * s, sy = 0.75f * s, sz = 0.62f * s, colorHex = 0xFFFFF0C8.toInt(), unlit = true)
        drawMesh(mCylinder, tx = wx + dir * 0.62f * s, ty = 4.48f * s, tz = wz, sx = 0.8f * s, sy = 0.22f * s, sz = 0.8f * s, colorHex = teal)
        drawMesh(mSphere, tx = wx + dir * 0.62f * s, ty = 4.05f * s, tz = wz, sx = 1.3f * s, sy = 1.3f * s, sz = 1.3f * s, colorHex = 0xFFFFE9A8.toInt(), alpha = 0.22f, unlit = true)
    }

    /** Loose pile of pastel macarons on the kerb. */
    private fun drawMacaronPile(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFB0D0.toInt(), 0xFFC7A6FF.toInt(), 0xFFA6E8C8.toInt(), 0xFFFFE08A.toInt(), 0xFFA6D8F2.toInt())
        val pts = arrayOf(floatArrayOf(0f, 0.42f, 0f), floatArrayOf(-0.62f, 0.36f, 0.3f), floatArrayOf(0.62f, 0.36f, 0.25f), floatArrayOf(-0.1f, 1.02f, 0.1f), floatArrayOf(0.45f, 0.95f, -0.2f))
        for ((i, p) in pts.withIndex()) {
            if (i == 4 && variant % 2 == 0) continue
            val r = 0.62f * s
            val c = cols[(i + variant) % cols.size]
            drawMesh(mSphere, tx = wx + p[0] * s, ty = p[1] * s, tz = wz + p[2] * s, ry = i * 30f, sx = r, sy = 0.22f * s, sz = r * 0.9f, colorHex = c)
            drawMesh(mSphere, tx = wx + p[0] * s, ty = (p[1] + 0.26f) * s, tz = wz + p[2] * s, ry = i * 30f, sx = r * 0.88f, sy = 0.14f * s, sz = r * 0.78f, colorHex = 0xFFFFFBF2.toInt())
            drawMesh(mSphere, tx = wx + p[0] * s, ty = (p[1] + 0.46f) * s, tz = wz + p[2] * s, ry = i * 30f, sx = r, sy = 0.2f * s, sz = r * 0.9f, colorHex = c)
        }
    }

    /** Waffle cone kiosk with a striped awning and cream top. */
    private fun drawWaffleKiosk(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        drawMesh(mBox, tex = texWafer, tx = wx, ty = 1.9f * s, tz = wz, ry = rotYDeg, sx = 3.4f * s, sy = 3.8f * s, sz = 2.8f * s, colorHex = 0xFFE8B56A.toInt(), uvRepX = 2f, uvRepY = 2f)
        drawMesh(mBox, tx = wx, ty = 2.0f * s, tz = wz, ry = rotYDeg, sx = 2.0f * s, sy = 1.2f * s, sz = 2.9f * s, colorHex = 0xFF7A4A2A.toInt())
        val c1 = if (variant % 2 == 0) 0xFFFF8FB8.toInt() else 0xFF8FD9E8.toInt()
        for (k in 0 until 5) {
            val ox = (k - 2f) * 0.72f * s
            drawMesh(mCylinder, tx = wx + ox, ty = 3.1f * s, tz = wz, sx = 0.96f * s, sy = 0.5f * s, sz = 2.9f * s, colorHex = if (k % 2 == 0) c1 else 0xFFFFFBF6.toInt())
        }
        drawMesh(mSphere, tx = wx, ty = 4.35f * s, tz = wz, sx = 1.5f * s, sy = 0.6f * s, sz = 1.2f * s, colorHex = 0xFFFFFBF6.toInt())
        drawMesh(mSphere, tx = wx, ty = 4.8f * s, tz = wz, sx = 0.5f * s, sy = 0.45f * s, sz = 0.5f * s, colorHex = 0xFFE8455E.toInt())
    }

    /** Tall pastel skyscraper with cream swirl top in the distance. */
    private fun drawPastrySkyscraper(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFD6E8.toInt(), 0xFFD8E6FA.toInt(), 0xFFE6D8FA.toInt(), 0xFFD8F2E4.toInt())
        val c = cols[Math.floorMod(variant, cols.size)]
        val h = (16f + (variant % 3) * 4f) * s
        drawMesh(mBox, tx = wx, ty = h * 0.5f, tz = wz, sx = 4.2f * s, sy = h, sz = 3.8f * s, colorHex = c)
        for (k in 0 until 6) {
            drawMesh(mBox, tx = wx, ty = (2.2f + k * (h - 3f) / 5.5f), tz = wz + 1.93f * s, sx = 3.5f * s, sy = 0.9f * s, sz = 0.1f * s, colorHex = if (k % 2 == 0) 0xFFFFFBF6.toInt() else 0xFFA8B8D8.toInt(), alpha = 0.8f, unlit = true)
        }
        drawMesh(mBox, tx = wx, ty = h + 0.3f * s, tz = wz, sx = 4.6f * s, sy = 0.6f * s, sz = 4.2f * s, colorHex = 0xFFFFFBF6.toInt())
        for (k in 0 until 3) {
            drawMesh(mSphere, tx = wx, ty = (h + 0.9f + k * 0.65f) * s, tz = wz, sx = (1.6f - k * 0.35f) * s, sy = 0.65f * s, sz = (1.6f - k * 0.35f) * s, colorHex = 0xFFFFFBF6.toInt())
        }
    }

    // ---- Gummy Jungle scenery ----
    private val jellybeanPalette = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFD166.toInt(), 0xFF4CC9F0.toInt(), 0xFF06D6A0.toInt(), 0xFFFF8A3D.toInt(), 0xFFB07CFF.toInt(), 0xFFFFFFFF.toInt())

    /** Big jungle tree with a broad green canopy and hanging jellybeans on vines. */
    private fun drawGummyTree(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = 3.6f * s, tz = wz, sx = 1.5f * s, sy = 7.2f * s, sz = 1.5f * s, colorHex = 0xFF6B4226.toInt())
        drawMesh(mSphere, tx = wx, ty = 0.5f * s, tz = wz, sx = 2.4f * s, sy = 0.9f * s, sz = 2.4f * s, colorHex = 0xFF5A3520.toInt())
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + k * 1.7f * s, ty = 6.4f * s, tz = wz, rz = k * 38f, sx = 0.65f * s, sy = 3.2f * s, sz = 0.65f * s, colorHex = 0xFF6B4226.toInt())
        }
        // Canopy puffs.
        val canopy = arrayOf(
            floatArrayOf(0f, 8.6f, 0f, 3.4f), floatArrayOf(-2.8f, 8.0f, 0.4f, 2.5f), floatArrayOf(2.8f, 8.1f, -0.3f, 2.5f),
            floatArrayOf(-1.4f, 10.2f, 0.2f, 2.3f), floatArrayOf(1.5f, 10.3f, 0f, 2.3f), floatArrayOf(0.2f, 7.5f, 1.8f, 2.2f)
        )
        for ((i, p) in canopy.withIndex()) {
            val col = if (i % 2 == 0) 0xFF3DA84A.toInt() else 0xFF58C85A.toInt()
            drawMesh(mSphere, tx = wx + p[0] * s, ty = p[1] * s, tz = wz + p[2] * s, sx = p[3] * s, sy = p[3] * 0.82f * s, sz = p[3] * s, colorHex = col)
        }
        // Green vines hanging down from the canopy.
        for (k in 0 until 3) {
            val ax = (k - 1) * 2.2f * s + (if (variant % 2 == 0) 0.4f else -0.4f)
            drawMesh(mBox, tx = wx + ax, ty = 6.2f * s, tz = wz + 0.5f * s, rz = (k - 1) * 9f, sx = 0.10f * s, sy = 3.0f * s, sz = 0.10f * s, colorHex = 0xFF4CAF50.toInt())
        }
        // Dangling jellybeans around the canopy rim.
        for (k in 0 until 9) {
            val a = k * 0.698f + variant * 0.6f
            val r = (3.0f + (k % 2) * 0.45f) * s
            val bx = wx + cos(a) * r
            val bz = wz + sin(a) * r * 0.8f
            val by = (6.1f + (k % 3) * 0.7f) * s
            val col = jellybeanPalette[(k + variant * 2) % jellybeanPalette.size]
            drawMesh(mSphere, tx = bx, ty = by, tz = bz + 0.5f * s, ry = k * 35f, rz = (k % 2) * 18f, sx = 0.62f * s, sy = 0.92f * s, sz = 0.58f * s, colorHex = col, unlit = true)
        }
    }

    /** Giant translucent gummy bear statue sitting on the grass. */
    private fun drawGummyBearStatue(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFC93C.toInt(), 0xFFE84545.toInt(), 0xFFFF9A3D.toInt(), 0xFF7CDB5A.toInt())
        val statScale = s
        val c = cols[Math.floorMod(variant, cols.size)]
        val dark = when (Math.floorMod(variant, cols.size)) {
            0 -> 0xFFE0A020.toInt()
            1 -> 0xFFC23030.toInt()
            2 -> 0xFFE07820.toInt()
            else -> 0xFF5AB83E.toInt()
        }
        // Legs and feet.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.8f * s, ty = 0.65f * s, tz = wz + 0.35f * s, sx = 0.95f * s, sy = 1.0f * s, sz = 1.2f * s, colorHex = c, alpha = 0.96f)
            drawMesh(mSphere, tx = wx + k * 0.8f * s, ty = 0.35f * s, tz = wz + 0.9f * s, sx = 0.62f * s, sy = 0.42f * s, sz = 0.5f * s, colorHex = dark, alpha = 0.96f)
        }
        // Body and lighter belly.
        drawMesh(mSphere, tx = wx, ty = 2.25f * s, tz = wz, sx = 1.7f * s, sy = 2.0f * s, sz = 1.35f * s, colorHex = c, alpha = 0.95f)
        drawMesh(mSphere, tx = wx, ty = 2.1f * s, tz = wz + 0.78f * s, sx = 1.05f * s, sy = 1.25f * s, sz = 0.62f * s, colorHex = 0xFFFFF3C4.toInt(), alpha = 0.75f)
        // Arms.
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 1.6f * s, ty = 2.7f * s, tz = wz + 0.2f * s, sx = 0.68f * s, sy = 1.25f * s, sz = 0.72f * s, colorHex = c, alpha = 0.95f)
        }
        // Head, ears, muzzle and face.
        drawMesh(mSphere, tx = wx, ty = 4.55f * s, tz = wz + 0.1f * s, sx = 1.3f * s, sy = 1.2f * s, sz = 1.2f * s, colorHex = c, alpha = 0.95f)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 0.88f * s, ty = 5.5f * s, tz = wz, sx = 0.46f * s, sy = 0.46f * s, sz = 0.4f * s, colorHex = c, alpha = 0.95f)
            drawMesh(mSphere, tx = wx + k * 0.88f * s, ty = 5.5f * s, tz = wz + 0.15f * s, sx = 0.24f * s, sy = 0.24f * s, sz = 0.24f * s, colorHex = dark, alpha = 0.95f)
            drawMesh(mSphere, tx = wx + k * 0.42f * s, ty = 4.75f * s, tz = wz + 1.12f * s, sx = 0.13f * s, sy = 0.15f * s, sz = 0.08f * s, colorHex = 0xFF2A1A12.toInt())
        }
        drawMesh(mSphere, tx = wx, ty = 4.3f * s, tz = wz + 1.02f * s, sx = 0.55f * s, sy = 0.42f * s, sz = 0.42f * s, colorHex = 0xFFFFF3C4.toInt(), alpha = 0.9f)
        drawMesh(mSphere, tx = wx, ty = 4.42f * s, tz = wz + 1.38f * s, sx = 0.18f * s, sy = 0.14f * s, sz = 0.14f * s, colorHex = 0xFF6B4226.toInt())
        // Glossy highlight.
        drawMesh(mSphere, tx = wx - 0.55f * s, ty = 5.25f * s, tz = wz + 0.55f * s, sx = 0.42f * s, sy = 0.26f * s, sz = 0.18f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.28f, unlit = true)
    }

    /** Fluted molded jello dome on the grass. */
    private fun drawJelloHill(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFC33C.toInt(), 0xFFE8455E.toInt(), 0xFFFF7AB8.toInt(), 0xFF7CDB5A.toInt())
        val c = cols[Math.floorMod(variant, cols.size)]
        val r = 2.2f * s
        // Fluted base: ring of short ridges around the dome.
        for (k in 0 until 10) {
            val a = k * 0.628f
            drawMesh(mCylinder, tx = wx + cos(a) * r * 0.82f, ty = 0.75f * s, tz = wz + sin(a) * r * 0.82f, sx = 0.62f * s, sy = 1.5f * s, sz = 0.62f * s, colorHex = c, alpha = 0.96f)
        }
        drawMesh(mCylinder, tx = wx, ty = 0.75f * s, tz = wz, sx = r * 1.7f, sy = 1.5f * s, sz = r * 1.7f, colorHex = c, alpha = 0.96f)
        drawMesh(mSphere, tx = wx, ty = 1.5f * s, tz = wz, sx = r * 0.92f, sy = 1.25f * s, sz = r * 0.92f, colorHex = c, alpha = 0.96f)
        // Glossy highlights.
        drawMesh(mSphere, tx = wx - r * 0.32f, ty = 2.0f * s, tz = wz + r * 0.42f, sx = r * 0.34f, sy = r * 0.30f, sz = 0.18f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.42f, unlit = true)
        drawMesh(mSphere, tx = wx + r * 0.28f, ty = 2.2f * s, tz = wz + r * 0.36f, sx = r * 0.12f, sy = r * 0.12f, sz = 0.10f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
    }

    /** Big spotted jungle mushroom. */
    private fun drawJungleMushroom(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val caps = intArrayOf(0xFFFF8A3D.toInt(), 0xFFE84545.toInt(), 0xFFFFB347.toInt())
        val c = caps[Math.floorMod(variant, caps.size)]
        drawMesh(mCylinder, tx = wx, ty = 0.8f * s, tz = wz, sx = 0.52f * s, sy = 1.6f * s, sz = 0.52f * s, colorHex = 0xFFFFE9C8.toInt())
        drawMesh(mSphere, tx = wx, ty = 1.85f * s, tz = wz, sx = 1.25f * s, sy = 0.82f * s, sz = 1.25f * s, colorHex = c)
        drawMesh(mCylinder, tx = wx, ty = 1.52f * s, tz = wz, sx = 1.2f * s, sy = 0.16f * s, sz = 1.2f * s, colorHex = 0xFFFFE2B8.toInt())
        val dots = arrayOf(floatArrayOf(0.4f, 2.15f, 0.72f), floatArrayOf(-0.55f, 2.05f, 0.5f), floatArrayOf(0.05f, 2.35f, 0.18f), floatArrayOf(-0.3f, 1.95f, -0.8f), floatArrayOf(0.7f, 1.9f, -0.4f))
        for (d in dots) {
            drawMesh(mSphere, tx = wx + d[0] * s, ty = d[1] * s, tz = wz + d[2] * s, sx = 0.26f * s, sy = 0.16f * s, sz = 0.24f * s, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
        }
    }

    /** Small pile of rainbow jellybeans beside the track. */
    private fun drawJellyBeanRow(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        for (k in 0 until 7) {
            val zz = wz + (k - 3) * 0.82f * s
            val xx = wx + sin(k * 1.7f + side) * 0.38f * s
            val yy = 0.26f * s + (if (k % 3 == 0) 0.28f * s else 0f)
            drawMesh(mSphere, tx = xx, ty = yy, tz = zz, ry = k * 37f + side * 20f, rz = 18f * (if (k % 2 == 0) 1f else -1f), sx = 0.40f * s, sy = 0.27f * s, sz = 0.52f * s, colorHex = jellybeanPalette[(k + side + 7) % jellybeanPalette.size], unlit = true)
        }
    }

    /** Rock cliff with a falling chocolate waterfall and white mist at the base. */
    private fun drawJungleFalls(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        drawMesh(mBox, tx = wx, ty = 5f * s, tz = wz, sx = 9f * s, sy = 10f * s, sz = 8f * s, colorHex = 0xFF8A7A5A.toInt())
        drawMesh(mBox, tx = wx + 4.2f * s, ty = 3.4f * s, tz = wz + 2.6f * s, sx = 4f * s, sy = 6.8f * s, sz = 4.6f * s, colorHex = 0xFF75654A.toInt())
        drawMesh(mSphere, tx = wx, ty = 10.3f * s, tz = wz, sx = 5.2f * s, sy = 1.6f * s, sz = 4.6f * s, colorHex = 0xFF4BA357.toInt())
        // Chocolate waterfall sheet with lighter foam streaks.
        drawMesh(mBox, tx = wx - 3.4f * s, ty = 5.2f * s, tz = wz + 2.3f * s, sx = 2.4f * s, sy = 10.2f * s, sz = 0.6f * s, colorHex = 0xFF7A4A24.toInt())
        for (k in 0 until 3) {
            val wob = sin(engine.t * 2.2f + k * 1.4f) * 0.12f
            drawMesh(mBox, tx = wx - 3.4f * s + (k - 1) * 0.62f * s + wob, ty = 5.2f * s, tz = wz + 2.66f * s, sx = 0.34f * s, sy = 9.6f * s, sz = 0.22f * s, colorHex = 0xFFB07A48.toInt())
        }
        for (k in 0 until 4) {
            drawMesh(mSphere, tx = wx - 3.4f * s + (k - 1.5f) * 0.9f * s, ty = 0.7f * s + sin(engine.t * 2f + k) * 0.15f, tz = wz + 3.4f * s, sx = 1.1f * s, sy = 0.8f * s, sz = 1.0f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
        }
    }

    // ---- Churro Canyon scenery ----
    /** Sugar-dusted churro saguaro cactus. */
    private fun drawChurroCactus(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val base = 0xFFD9984C.toInt()
        val light = 0xFFF2C88A.toInt()
        val dark = 0xFFB87A36.toInt()
        drawMesh(mCylinder, tx = wx, ty = 2.4f * s, tz = wz, sx = 0.95f * s, sy = 4.8f * s, sz = 0.95f * s, colorHex = base)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + k * 0.30f * s, ty = 2.4f * s, tz = wz + 0.26f * s, sx = 0.26f * s, sy = 4.7f * s, sz = 0.26f * s, colorHex = light)
        }
        drawMesh(mSphere, tx = wx, ty = 4.8f * s, tz = wz, sx = 0.48f * s, sy = 0.42f * s, sz = 0.48f * s, colorHex = base)
        // Two arms curving up.
        drawMesh(mCylinder, tx = wx - 1.25f * s, ty = 2.5f * s, tz = wz, rz = 90f, sx = 0.62f * s, sy = 1.5f * s, sz = 0.62f * s, colorHex = base)
        drawMesh(mCylinder, tx = wx - 1.95f * s, ty = 3.4f * s, tz = wz, sx = 0.62f * s, sy = 2.2f * s, sz = 0.62f * s, colorHex = base)
        drawMesh(mCylinder, tx = wx + 1.15f * s, ty = 1.7f * s, tz = wz, rz = 90f, sx = 0.58f * s, sy = 1.4f * s, sz = 0.58f * s, colorHex = dark)
        drawMesh(mCylinder, tx = wx + 1.85f * s, ty = 2.5f * s, tz = wz, sx = 0.58f * s, sy = 2.0f * s, sz = 0.58f * s, colorHex = dark)
        // Sugar granules.
        for (k in 0 until 8) {
            val a = k * 1.3f + variant
            drawMesh(mSphere, tx = wx + cos(a) * (0.35f + (k % 2) * 0.22f) * s, ty = (0.8f + k * 0.52f) * s, tz = wz + sin(a) * 0.42f * s, sx = 0.13f * s, sy = 0.10f * s, sz = 0.12f * s, colorHex = 0xFFFFF3D6.toInt(), unlit = true)
        }
    }

    /** Tall ridged churro rock column or stubby bundle. */
    private fun drawChurroColumn(wx: Float, wy: Float, wz: Float, s: Float, variant: Int, side: Int) {
        val base = 0xFFD9984C.toInt()
        val light = 0xFFF2C88A.toInt()
        val dark = 0xFFB87A36.toInt()
        val h = (if (variant == 2) 5.5f else if (variant == 1) 8.5f else 11.5f) * s
        val rad = if (variant == 2) 1.5f else 1.35f
        // Bundle of three churro sticks standing together.
        for (k in intArrayOf(-1, 0, 1)) {
            val ox = k * rad * 0.82f * s
            val hh = h * (if (k == 0) 1f else 0.82f)
            drawMesh(mCylinder, tx = wx + ox, ty = hh * 0.5f, tz = wz + (if (k == 0) 0f else 0.3f * s), sx = rad * 0.95f * s, sy = hh, sz = rad * 0.95f * s, colorHex = if (k == 0) base else dark)
            drawMesh(mCylinder, tx = wx + ox, ty = hh * 0.5f, tz = wz + 0.38f * s, sx = rad * 0.28f * s, sy = hh * 0.98f, sz = rad * 0.28f * s, colorHex = light)
            drawMesh(mSphere, tx = wx + ox, ty = hh + 0.1f * s, tz = wz + (if (k == 0) 0f else 0.3f * s), sx = rad * 0.48f * s, sy = rad * 0.36f * s, sz = rad * 0.48f * s, colorHex = base)
            for (j in 0 until 4) {
                drawMesh(mSphere, tx = wx + ox + (-0.3f + j * 0.2f) * s, ty = hh * (0.35f + j * 0.17f), tz = wz + rad * 0.42f * s, sx = 0.13f * s, sy = 0.10f * s, sz = 0.10f * s, colorHex = 0xFFFFF3D6.toInt(), unlit = true)
            }
        }
    }

    /** Star-shaped churro sculpture standing in the sand. */
    private fun drawChurroStar(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val base = 0xFFD9984C.toInt()
        val light = 0xFFF2C88A.toInt()
        val cy = 3.0f * s
        val outer = 2.3f * s
        val inner = 1.0f * s
        val pts = Array(10) { i ->
            val r = if (i % 2 == 0) outer else inner
            val a = -1.5708f + i * 0.6283f
            floatArrayOf(cos(a) * r, sin(a) * r)
        }
        for (i in 0 until 10) {
            val a = pts[i]; val b = pts[(i + 1) % 10]
            val mx = wx + (a[0] + b[0]) * 0.5f
            val my = cy + (a[1] + b[1]) * 0.5f
            val dx = b[0] - a[0]; val dy = b[1] - a[1]
            val len = kotlin.math.sqrt(dx * dx + dy * dy)
            val ang = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat() * 57.2958f
            drawMesh(mBox, tx = mx, ty = my, tz = wz, ry = rotYDeg, rz = ang, sx = len + 0.25f * s, sy = 0.52f * s, sz = 0.62f * s, colorHex = if (i % 2 == 0) base else light)
        }
        drawMesh(mCylinder, tx = wx, ty = cy, tz = wz, rx = 90f, sx = 0.55f * s, sy = 0.7f * s, sz = 0.55f * s, colorHex = 0xFFB87A36.toInt())
        drawMesh(mSphere, tx = wx, ty = 0.35f * s, tz = wz, sx = 1.05f * s, sy = 0.4f * s, sz = 0.85f * s, colorHex = 0xFFD9A052.toInt())
    }

    /** Leaning waffle ice cream sandwich fence panels. */
    private fun drawWaffleFence(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tex = texWafer, tx = wx + k * 1.45f * s, ty = 1.0f * s, tz = wz + k * 0.2f, ry = -side * 16f, rz = k * 14f, sx = 0.34f * s, sy = 2.0f * s, sz = 1.85f * s, colorHex = 0xFFE8B56A.toInt(), uvRepX = 1.4f, uvRepY = 1.5f)
            drawMesh(mBox, tx = wx + k * 1.45f * s, ty = 1.0f * s, tz = wz + k * 0.2f, ry = -side * 16f, rz = k * 14f, sx = 0.38f * s, sy = 1.6f * s, sz = 1.45f * s, colorHex = 0xFFFFF0D0.toInt(), alpha = 0.55f)
        }
        drawMesh(mBox, tx = wx, ty = 0.25f * s, tz = wz, sx = 0.28f * s, sy = 0.5f * s, sz = 3.6f * s, colorHex = 0xFFB87A36.toInt())
    }

    /** Bundle of churro sticks resting on the sand. */
    private fun drawChurroPile(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        for (k in 0 until 3) {
            val col = if (k % 2 == 0) 0xFFD9984C.toInt() else 0xFFB87A36.toInt()
            drawMesh(mCylinder, tx = wx + (k - 1) * 0.25f * s, ty = (0.32f + (if (k == 1) 0.35f else 0f)) * s, tz = wz + (k - 1) * 0.45f * s, rx = 90f, ry = k * 14f - 14f + variant * 20f, rz = 8f, sx = 0.62f * s, sy = 2.8f * s, sz = 0.62f * s, colorHex = col)
            drawMesh(mCylinder, tx = wx + (k - 1) * 0.25f * s, ty = (0.32f + (if (k == 1) 0.35f else 0f)) * s, tz = wz + (k - 1) * 0.45f * s, rx = 90f, ry = k * 14f - 14f + variant * 20f, rz = 8f, sx = 0.26f * s, sy = 2.78f * s, sz = 0.26f * s, colorHex = 0xFFF2C88A.toInt())
        }
    }

    // ---- Pancake Hills scenery ----
    /** Tall stack of golden pancakes with dripping syrup, butter and blueberries. */
    private fun drawPancakeStack(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val layers = if (variant == 0) 6 else if (variant == 1) 8 else 5
        val baseR = 2.5f * s
        drawMesh(mCylinder, tx = wx, ty = 0.16f * s, tz = wz, sx = baseR * 1.12f, sy = 0.3f * s, sz = baseR * 1.12f, colorHex = 0xFFC98A3E.toInt())
        var topY = 0f
        for (i in 0 until layers) {
            val y = 0.36f * s + i * 0.34f * s
            val r = baseR * (1f - i * 0.025f) + sin(i * 1.7f + variant) * 0.09f * s
            val col = if (i % 2 == 0) 0xFFF2C98A.toInt() else 0xFFE8B56A.toInt()
            drawMesh(mCylinder, tx = wx + sin(i * 1.3f) * 0.10f * s, ty = y, tz = wz + cos(i * 1.1f) * 0.08f * s, sx = r, sy = 0.42f * s, sz = r, colorHex = col)
            topY = y
        }
        // Syrup cap and drips.
        val syrupY = topY + 0.22f * s
        drawMesh(mCylinder, tx = wx, ty = syrupY, tz = wz, sx = baseR * 0.86f, sy = 0.2f * s, sz = baseR * 0.86f, colorHex = 0xFFC9721E.toInt())
        drawMesh(mSphere, tx = wx, ty = syrupY + 0.06f * s, tz = wz, sx = baseR * 0.8f, sy = 0.24f * s, sz = baseR * 0.8f, colorHex = 0xFFD98A2E.toInt())
        for (k in 0 until 5) {
            val a = k * 1.26f + variant
            val r = baseR * 0.82f
            val dx = wx + cos(a) * r; val dz = wz + sin(a) * r
            val dripH = (0.9f + (k % 3) * 0.55f) * s
            drawMesh(mCylinder, tx = dx, ty = syrupY - dripH * 0.4f, tz = dz, sx = 0.36f * s, sy = dripH, sz = 0.36f * s, colorHex = 0xFFC9721E.toInt())
            drawMesh(mSphere, tx = dx, ty = syrupY - dripH * 0.9f, tz = dz, sx = 0.26f * s, sy = 0.34f * s, sz = 0.26f * s, colorHex = 0xFFC9721E.toInt())
        }
        // Butter pat on top and a few blueberries.
        drawMesh(mBox, tx = wx - 0.15f * s, ty = syrupY + 0.42f * s, tz = wz, ry = 14f, rz = 6f, sx = 0.95f * s, sy = 0.42f * s, sz = 0.85f * s, colorHex = 0xFFFFE066.toInt())
        drawMesh(mBox, tx = wx - 0.15f * s, ty = syrupY + 0.62f * s, tz = wz, ry = 14f, sx = 0.9f * s, sy = 0.10f * s, sz = 0.8f * s, colorHex = 0xFFFFF0A8.toInt(), unlit = true)
        val berryCols = intArrayOf(0xFF3A4E9E.toInt(), 0xFFD94A6A.toInt())
        for (k in 0 until 3) {
            val a = k * 2.1f + 0.4f
            drawMesh(mSphere, tx = wx + cos(a) * baseR * 0.55f, ty = syrupY + 0.28f * s, tz = wz + sin(a) * baseR * 0.55f, sx = 0.34f * s, sy = 0.34f * s, sz = 0.34f * s, colorHex = berryCols[k % 2])
        }
    }

    /** Autumn tree with a fluffy orange, red or yellow canopy. */
    private fun drawAutumnTree(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFE8742B.toInt(), 0xFFD94A2B.toInt(), 0xFFF2B33D.toInt())
        val c = cols[Math.floorMod(variant, cols.size)]
        drawMesh(mCylinder, tx = wx, ty = 2.4f * s, tz = wz, sx = 0.7f * s, sy = 4.8f * s, sz = 0.7f * s, colorHex = 0xFF6B4226.toInt())
        drawMesh(mCylinder, tx = wx + 0.7f * s, ty = 4.2f * s, tz = wz, rz = -32f, sx = 0.4f * s, sy = 2.2f * s, sz = 0.4f * s, colorHex = 0xFF6B4226.toInt())
        drawMesh(mCylinder, tx = wx - 0.7f * s, ty = 4.3f * s, tz = wz, rz = 32f, sx = 0.4f * s, sy = 2.2f * s, sz = 0.4f * s, colorHex = 0xFF6B4226.toInt())
        val puffs = arrayOf(
            floatArrayOf(0f, 6.2f, 0f, 2.1f), floatArrayOf(-1.7f, 5.5f, 0.3f, 1.6f), floatArrayOf(1.7f, 5.6f, -0.2f, 1.6f),
            floatArrayOf(-0.8f, 7.3f, 0.2f, 1.5f), floatArrayOf(0.9f, 7.2f, 0.1f, 1.5f)
        )
        for ((i, p) in puffs.withIndex()) {
            val pc = if (i % 2 == 0) c else if (variant == 2) 0xFFF2C84D.toInt() else 0xFFFF9A3D.toInt()
            drawMesh(mSphere, tx = wx + p[0] * s, ty = p[1] * s, tz = wz + p[2] * s, sx = p[3] * s, sy = p[3] * 0.85f * s, sz = p[3] * s, colorHex = pc)
        }
    }

    /** Butter or milk cube sitting in syrup with a melted skirt. */
    private fun drawButterCube(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cube = if (variant == 0) 0xFFFFE066.toInt() else 0xFFFFFBF2.toInt()
        val top = if (variant == 0) 0xFFFFF0A8.toInt() else 0xFFFFFFFF.toInt()
        drawMesh(mSphere, tx = wx, ty = 0.16f * s, tz = wz, sx = 1.45f * s, sy = 0.3f * s, sz = 1.45f * s, colorHex = if (variant == 0) 0xFFC9721E.toInt() else 0xFFE8A83E.toInt(), alpha = 0.9f)
        drawMesh(mBox, tx = wx, ty = 0.62f * s, tz = wz, ry = 12f * variant, sx = 1.25f * s, sy = 0.85f * s, sz = 1.15f * s, colorHex = cube)
        drawMesh(mBox, tx = wx, ty = 0.62f * s, tz = wz, ry = 12f * variant, sx = 1.31f * s, sy = 0.22f * s, sz = 1.21f * s, colorHex = top, alpha = 0.7f, unlit = true)
    }

    /** Small green bush dotted with big blueberries. */
    private fun drawBlueberryBush(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        for (k in 0 until 3) {
            val a = k * 2.1f + variant
            drawMesh(mSphere, tx = wx + cos(a) * 0.8f * s, ty = 0.7f * s, tz = wz + sin(a) * 0.6f * s, sx = 1.1f * s, sy = 0.9f * s, sz = 1.1f * s, colorHex = 0xFF4E9A4A.toInt())
        }
        for (k in 0 until 4) {
            val a = k * 1.57f + 0.5f
            drawMesh(mSphere, tx = wx + cos(a) * 0.95f * s, ty = (0.75f + (k % 2) * 0.45f) * s, tz = wz + sin(a) * 0.65f * s, sx = 0.5f * s, sy = 0.5f * s, sz = 0.5f * s, colorHex = 0xFF3A4E9E.toInt())
        }
    }

    // ---- Cotton Candy Carnival scenery ----
    /** Candy cane post with a gold ball top and curled pink swirl. */
    private fun drawCandySwirlPost(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mCylinder, tex = texCane, tx = wx, ty = 1.65f * s, tz = wz, sx = 0.42f * s, sy = 3.3f * s, sz = 0.42f * s, uvRepX = 1f, uvRepY = 4f)
        drawMesh(mSphere, tx = wx, ty = 3.48f * s, tz = wz, sx = 0.52f * s, sy = 0.52f * s, sz = 0.52f * s, colorHex = 0xFFFFD166.toInt())
        // Pink ribbon curl wrapping around the post.
        drawMesh(mTorusHalf, tx = wx, ty = 2.3f * s, tz = wz, ry = side * 70f, rx = 90f, sx = 0.95f * s, sy = 0.95f * s, sz = 0.42f * s, colorHex = 0xFFFF8FC4.toInt())
        drawMesh(mSphere, tx = wx - side * 0.85f * s, ty = 2.95f * s, tz = wz + 0.2f * s, sx = 0.5f * s, sy = 0.5f * s, sz = 0.44f * s, colorHex = 0xFF9DF3FF.toInt())
    }

    /** Candy floss tree: pastel pink, blue or green puff on a stick. */
    private fun drawCottonTree(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFB0D0.toInt(), 0xFFA6E2FF.toInt(), 0xFFB0E8C8.toInt())
        val c = cols[Math.floorMod(variant, cols.size)]
        drawMesh(mCylinder, tx = wx, ty = 1.5f * s, tz = wz, sx = 0.22f * s, sy = 3.0f * s, sz = 0.22f * s, colorHex = 0xFFFFF3E8.toInt())
        drawMesh(mSphere, tx = wx, ty = 3.5f * s, tz = wz, sx = 1.5f * s, sy = 1.35f * s, sz = 1.5f * s, colorHex = c)
        drawMesh(mSphere, tx = wx - 0.85f * s, ty = 3.15f * s, tz = wz + 0.2f * s, sx = 1.0f * s, sy = 0.95f * s, sz = 1.0f * s, colorHex = c)
        drawMesh(mSphere, tx = wx + 0.85f * s, ty = 3.2f * s, tz = wz - 0.2f * s, sx = 1.05f * s, sy = 0.95f * s, sz = 1.05f * s, colorHex = c)
        drawMesh(mSphere, tx = wx, ty = 4.45f * s, tz = wz, sx = 0.95f * s, sy = 0.85f * s, sz = 0.95f * s, colorHex = 0xFFFFF4FA.toInt())
        drawMesh(mSphere, tx = wx - 0.3f * s, ty = 3.9f * s, tz = wz + 1.1f * s, sx = 0.55f * s, sy = 0.45f * s, sz = 0.3f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.35f, unlit = true)
    }

    /** Small striped carnival tent with a flag. */
    private fun drawCarnivalTent(wx: Float, wy: Float, wz: Float, s: Float, rotYDeg: Float, variant: Int) {
        val c1 = if (variant % 2 == 0) 0xFFFF8FB8.toInt() else 0xFF9DF3FF.toInt()
        drawMesh(mBox, tx = wx, ty = 1.1f * s, tz = wz, sx = 2.8f * s, sy = 2.2f * s, sz = 2.6f * s, colorHex = 0xFFFFF3E8.toInt())
        drawMesh(mBox, tx = wx, ty = 1.1f * s, tz = wz + 1.32f * s, sx = 0.9f * s, sy = 1.6f * s, sz = 0.1f * s, colorHex = 0xFFFFD166.toInt())
        for (k in 0 until 5) {
            val r = 2.35f * s - k * 0.42f * s
            drawMesh(mCylinder, tx = wx, ty = (2.35f + k * 0.42f) * s, tz = wz, sx = r, sy = 0.44f * s, sz = r * 0.94f, colorHex = if (k % 2 == 0) c1 else 0xFFFFFFFF.toInt())
        }
        drawMesh(mCylinder, tx = wx, ty = 4.95f * s, tz = wz, sx = 0.08f * s, sy = 0.9f * s, sz = 0.08f * s, colorHex = 0xFFFFD166.toInt())
        drawMesh(mSphere, tx = wx, ty = 5.35f * s, tz = wz, sx = 0.24f * s, sy = 0.24f * s, sz = 0.24f * s, colorHex = 0xFFFFD166.toInt())
    }

    /** String of pastel fairy light bulbs beside the track. */
    private fun drawCarnivalLights(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        val bulbs = intArrayOf(0xFFFFF3B0.toInt(), 0xFFFF9EC4.toInt(), 0xFF9DF3FF.toInt(), 0xFFC7F0B0.toInt())
        for (k in 0 until 4) {
            val zz = wz + (k - 1.5f) * 4.0f
            val sag = 0.35f * sin((k + 0.5f) / 4f * 3.1416f)
            val y = 3.55f * s - sag
            drawMesh(mSphere, tx = wx, ty = y, tz = zz, sx = 0.26f * s, sy = 0.30f * s, sz = 0.26f * s, colorHex = bulbs[k % bulbs.size], unlit = true)
            drawMesh(mSphere, tx = wx, ty = y, tz = zz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.62f * s, colorHex = bulbs[k % bulbs.size], alpha = 0.18f, unlit = true)
        }
        drawMesh(mCylinder, tx = wx, ty = 1.9f * s, tz = wz - 6f, sx = 0.28f * s, sy = 3.8f * s, sz = 0.28f * s, colorHex = 0xFFFFE6F0.toInt())
        drawMesh(mCylinder, tx = wx, ty = 1.9f * s, tz = wz + 6f, sx = 0.28f * s, sy = 3.8f * s, sz = 0.28f * s, colorHex = 0xFFFFE6F0.toInt())
        drawMesh(mBox, tx = wx, ty = 3.42f * s, tz = wz, rz = 90f, rx = 90f, sx = 0.06f * s, sy = 12f, sz = 0.06f * s, colorHex = 0xFFFFD9EC.toInt(), alpha = 0.7f, unlit = true)
    }

    /** Pastel swirled frosting puff on the ground. */
    private fun drawSwirlPuff(wx: Float, wy: Float, wz: Float, s: Float, variant: Int) {
        val cols = intArrayOf(0xFFFFB0D0.toInt(), 0xFFA6E2FF.toInt(), 0xFFFFF4FA.toInt())
        drawMesh(mSphere, tx = wx, ty = 0.42f * s, tz = wz, sx = 1.15f * s, sy = 0.75f * s, sz = 1.15f * s, colorHex = cols[variant % 3])
        drawMesh(mSphere, tx = wx + 0.1f * s, ty = 0.95f * s, tz = wz, sx = 0.88f * s, sy = 0.65f * s, sz = 0.88f * s, colorHex = cols[(variant + 1) % 3])
        drawMesh(mSphere, tx = wx - 0.06f * s, ty = 1.38f * s, tz = wz, sx = 0.6f * s, sy = 0.52f * s, sz = 0.6f * s, colorHex = cols[(variant + 2) % 3])
        drawMesh(mSphere, tx = wx, ty = 1.78f * s, tz = wz, sx = 0.34f * s, sy = 0.36f * s, sz = 0.34f * s, colorHex = 0xFFFFFFFF.toInt())
    }

    // ---- New theme obstacle helpers ----
    /** Bundle of churro sticks obstacle with a darker rim and sugar dust. */
    private fun drawChurroBundle(wx: Float, wz: Float, rotYDeg: Float) {
        val base = 0xFFD9984C.toInt()
        val light = 0xFFF2C88A.toInt()
        val dark = 0xFFB87A36.toInt()
        for (k in 0 until 3) {
            val ox = (k - 1) * 0.62f
            val yy = if (k == 1) 0.95f else 0.5f
            drawMesh(mCylinder, tx = wx + ox, ty = 0.5f + yy * 0.3f, tz = wz, ry = rotYDeg, rx = 90f, sx = 0.58f, sy = 1.45f, sz = 0.58f, colorHex = if (k == 1) base else dark)
            drawMesh(mCylinder, tx = wx + ox, ty = 0.5f + yy * 0.3f, tz = wz, ry = rotYDeg, rx = 90f, sx = 0.24f, sy = 1.46f, sz = 0.24f, colorHex = light)
        }
        drawMesh(mCylinder, tx = wx, ty = 1.32f, tz = wz, ry = rotYDeg, rx = 90f, sx = 0.6f, sy = 0.9f, sz = 0.6f, colorHex = base)
        for (k in 0 until 4) {
            drawMesh(mSphere, tx = wx + (k - 1.5f) * 0.35f, ty = 1.35f + (k % 2) * 0.12f, tz = wz + 0.5f, sx = 0.11f, sy = 0.09f, sz = 0.08f, colorHex = 0xFFFFF3D6.toInt(), unlit = true)
        }
    }

    /** Butter pat slab on a syrup puddle (Pancake Hills obstacle). */
    private fun drawButterPat(wx: Float, wz: Float) {
        drawMesh(mSphere, tx = wx, ty = 0.14f, tz = wz, sx = 1.55f, sy = 0.26f, sz = 1.25f, colorHex = 0xFFC9721E.toInt())
        drawMesh(mBox, tx = wx, ty = 0.68f, tz = wz, ry = 12f, sx = 1.25f, sy = 0.9f, sz = 1.15f, colorHex = 0xFFFFE066.toInt())
        drawMesh(mBox, tx = wx, ty = 1.15f, tz = wz, ry = 12f, sx = 1.3f, sy = 0.14f, sz = 1.2f, colorHex = 0xFFFFF0A8.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx - 0.42f, ty = 0.95f, tz = wz + 0.62f, sx = 0.28f, sy = 0.2f, sz = 0.1f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.45f, unlit = true)
    }

    /** Two waffle sandwich panels braced with a wooden rail (jump obstacle). */
    private fun drawWaffleObstacle(wx: Float, wz: Float, rotYDeg: Float) {
        for (s in intArrayOf(-1, 1)) {
            drawMesh(mBox, tex = texWafer, tx = wx + s * 1.35f, ty = 0.68f, tz = wz + s * 0.18f, ry = rotYDeg, rz = s * 14f, sx = 0.34f, sy = 1.45f, sz = 1.55f, colorHex = 0xFFE8B56A.toInt(), uvRepX = 1.4f, uvRepY = 1.4f)
            drawMesh(mBox, tx = wx + s * 1.35f, ty = 0.68f, tz = wz + s * 0.18f, ry = rotYDeg, rz = s * 14f, sx = 0.38f, sy = 1.1f, sz = 1.2f, colorHex = 0xFFFFF0D0.toInt(), alpha = 0.5f)
        }
        drawMesh(mBox, tx = wx, ty = 0.34f, tz = wz, ry = rotYDeg, sx = 3.3f, sy = 0.26f, sz = 0.3f, colorHex = 0xFFB87A36.toInt())
        drawMesh(mBox, tx = wx, ty = 1.18f, tz = wz, ry = rotYDeg, sx = 3.2f, sy = 0.22f, sz = 0.26f, colorHex = 0xFF8A5526.toInt())
    }

    /** Low black wooden jungle hurdle (jump obstacle). */
    private fun drawBlackHurdle(wx: Float, wz: Float) {
        for (s in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = wx + s * 1.4f, ty = 0.5f, tz = wz, sx = 0.24f, sy = 1.0f, sz = 0.24f, colorHex = 0xFF2A241E.toInt())
            drawMesh(mBox, tx = wx + s * 1.4f, ty = 0.08f, tz = wz, sx = 0.5f, sy = 0.16f, sz = 0.9f, colorHex = 0xFF1E1A16.toInt())
        }
        drawMesh(mBox, tx = wx, ty = 0.92f, tz = wz, sx = 3.2f, sy = 0.24f, sz = 0.22f, colorHex = 0xFF2E2620.toInt())
        drawMesh(mBox, tx = wx, ty = 0.52f, tz = wz, sx = 3.0f, sy = 0.16f, sz = 0.16f, colorHex = 0xFF3A2E24.toInt())
        for (k in -1..1) {
            drawMesh(mSphere, tx = wx + k * 0.9f, ty = 0.92f, tz = wz + 0.16f, sx = 0.14f, sy = 0.14f, sz = 0.08f, colorHex = 0xFF6B5A48.toInt(), unlit = true)
        }
    }

    /** Brown cinnamon star cookie obstacle. */
    private fun drawCinnamonStar(wx: Float, wz: Float, rotYDeg: Float) {
        val brown = 0xFF9A6428.toInt()
        val light = 0xFFD9A052.toInt()
        val cy = 1.35f
        val outer = 1.3f
        val inner = 0.58f
        val pts = Array(10) { i ->
            val r = if (i % 2 == 0) outer else inner
            val a = -1.5708f + i * 0.6283f
            floatArrayOf(cos(a) * r, sin(a) * r)
        }
        for (i in 0 until 10) {
            val a = pts[i]; val b = pts[(i + 1) % 10]
            val mx = wx + (a[0] + b[0]) * 0.5f
            val my = cy + (a[1] + b[1]) * 0.5f
            val dx = b[0] - a[0]; val dy = b[1] - a[1]
            val len = kotlin.math.sqrt(dx * dx + dy * dy)
            val ang = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat() * 57.2958f
            drawMesh(mBox, tx = mx, ty = my, tz = wz, ry = rotYDeg, rz = ang, sx = len + 0.18f, sy = 0.42f, sz = 0.5f, colorHex = if (i % 2 == 0) brown else light)
        }
        drawMesh(mCylinder, tx = wx, ty = cy, tz = wz, rx = 90f, ry = rotYDeg, sx = 0.5f, sy = 0.62f, sz = 0.5f, colorHex = 0xFF7A4E1E.toInt())
        drawMesh(mSphere, tx = wx, ty = cy, tz = wz + 0.3f, sx = 0.2f, sy = 0.2f, sz = 0.1f, colorHex = 0xFFC98A3E.toInt())
    }

    /** Giant glossy blueberry with a small crown. */
    private fun drawBlueberry(wx: Float, wz: Float) {
        drawMesh(mSphere, tx = wx, ty = 0.85f, tz = wz, sx = 1.0f, sy = 0.95f, sz = 1.0f, colorHex = 0xFF3A4E9E.toInt())
        drawMesh(mSphere, tx = wx, ty = 0.85f, tz = wz, sx = 1.02f, sy = 0.97f, sz = 1.02f, colorHex = 0xFF4E64C4.toInt(), alpha = 0.35f)
        drawMesh(mSphere, tx = wx - 0.34f, ty = 1.22f, tz = wz + 0.62f, sx = 0.32f, sy = 0.22f, sz = 0.12f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.5f, unlit = true)
        for (k in 0 until 5) {
            val a = k * 1.2566f
            drawMesh(mBox, tx = wx + cos(a) * 0.22f, ty = 1.76f, tz = wz + sin(a) * 0.22f, ry = k * 72f, rz = 25f, sx = 0.34f, sy = 0.10f, sz = 0.16f, colorHex = 0xFF2A3A7A.toInt())
        }
        drawMesh(mSphere, tx = wx, ty = 1.76f, tz = wz, sx = 0.24f, sy = 0.14f, sz = 0.24f, colorHex = 0xFF2A3A7A.toInt())
    }

    /** Pastel cotton candy puff on a stick obstacle. */
    private fun drawCottonPuffObstacle(wx: Float, wz: Float) {
        drawMesh(mCylinder, tx = wx, ty = 0.8f, tz = wz, sx = 0.18f, sy = 1.6f, sz = 0.18f, colorHex = 0xFFFFF3E8.toInt())
        drawMesh(mSphere, tx = wx, ty = 1.95f, tz = wz, sx = 1.25f, sy = 1.15f, sz = 1.25f, colorHex = 0xFFFFB0D0.toInt())
        drawMesh(mSphere, tx = wx - 0.7f, ty = 1.65f, tz = wz + 0.2f, sx = 0.8f, sy = 0.78f, sz = 0.8f, colorHex = 0xFFA6E2FF.toInt())
        drawMesh(mSphere, tx = wx + 0.7f, ty = 1.7f, tz = wz - 0.2f, sx = 0.82f, sy = 0.78f, sz = 0.82f, colorHex = 0xFFB0E8C8.toInt())
        drawMesh(mSphere, tx = wx, ty = 2.75f, tz = wz, sx = 0.75f, sy = 0.7f, sz = 0.75f, colorHex = 0xFFFFF4FA.toInt())
        drawMesh(mSphere, tx = wx - 0.3f, ty = 2.2f, tz = wz + 0.95f, sx = 0.42f, sy = 0.34f, sz = 0.22f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.4f, unlit = true)
    }

    /** Flat glossy chocolate or syrup puddle obstacle. */
    private fun drawPuddle(wx: Float, wz: Float, col: Int, hi: Int) {
        drawMesh(mSphere, tx = wx, ty = 0.08f, tz = wz, sx = 1.75f, sy = 0.26f, sz = 1.28f, colorHex = col)
        drawMesh(mSphere, tx = wx - 0.75f, ty = 0.10f, tz = wz + 0.55f, sx = 0.78f, sy = 0.20f, sz = 0.66f, colorHex = col)
        drawMesh(mSphere, tx = wx + 0.85f, ty = 0.10f, tz = wz - 0.35f, sx = 0.70f, sy = 0.20f, sz = 0.62f, colorHex = col)
        drawMesh(mSphere, tx = wx - 0.1f, ty = 0.24f, tz = wz, sx = 1.25f, sy = 0.14f, sz = 0.85f, colorHex = hi, alpha = 0.75f)
        drawMesh(mSphere, tx = wx - 0.5f, ty = 0.31f, tz = wz + 0.42f, sx = 0.5f, sy = 0.08f, sz = 0.22f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.45f, unlit = true)
        drawMesh(mSphere, tx = wx + 0.62f, ty = 0.31f, tz = wz - 0.38f, sx = 0.32f, sy = 0.07f, sz = 0.16f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.38f, unlit = true)
    }

    /** Wooden slide gate with a silver spatula blade (Pancake Hills). */
    private fun drawSpatulaGate(wx: Float, wz: Float) {
        val wood = 0xFF8A5526.toInt()
        for (s in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + s * 1.42f, ty = 0.62f, tz = wz, sx = 0.24f, sy = 1.25f, sz = 0.24f, colorHex = wood)
            drawMesh(mSphere, tx = wx + s * 1.42f, ty = 1.28f, tz = wz, sx = 0.34f, sy = 0.2f, sz = 0.34f, colorHex = 0xFFF2E2C8.toInt())
        }
        drawMesh(mBox, tx = wx, ty = 1.28f, tz = wz, sx = 3.1f, sy = 0.26f, sz = 0.26f, colorHex = wood)
        drawMesh(mBox, tx = wx, ty = 0.72f, tz = wz, sx = 3.1f, sy = 0.22f, sz = 0.22f, colorHex = 0xFF6B3E1C.toInt())
        // Silver spatula blade hanging across the gate.
        drawMesh(mBox, tx = wx - 0.25f, ty = 1.72f, tz = wz, rz = -4f, sx = 2.1f, sy = 0.5f, sz = 0.12f, colorHex = 0xFFD9DEE8.toInt())
        drawMesh(mBox, tx = wx - 0.25f, ty = 1.86f, tz = wz + 0.07f, rz = -4f, sx = 1.7f, sy = 0.08f, sz = 0.04f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.7f, unlit = true)
        drawMesh(mBox, tx = wx + 1.3f, ty = 1.68f, tz = wz, rz = -4f, sx = 0.9f, sy = 0.22f, sz = 0.18f, colorHex = 0xFF8A5526.toInt())
        // Maple leaf garnish.
        drawMesh(mBox, tx = wx - 1.0f, ty = 1.42f, tz = wz + 0.2f, rz = 30f, sx = 0.36f, sy = 0.06f, sz = 0.26f, colorHex = 0xFFE8742B.toInt())
    }

    // ---- New theme skies ----
    /** Bright gummy jungle horizon: sun, misty jungle hills, palm silhouettes and a chocolate waterfall cliff. */
    private fun drawGummyJungleSky(cx: Float, cz: Float) {
        // Soft warm sun halo.
        drawMesh(mSphere, tx = cx - 46f, ty = 78f, tz = cz - 248f, sx = 26f, sy = 26f, sz = 2f, colorHex = 0xFFFFF3C4.toInt(), alpha = 0.28f, unlit = true)
        drawMesh(mSphere, tx = cx - 46f, ty = 78f, tz = cz - 247f, sx = 11f, sy = 11f, sz = 2f, colorHex = 0xFFFFFBE0.toInt(), alpha = 0.9f, unlit = true)
        // Hazy turquoise jungle hills.
        for (i in 0 until 5) {
            val mx = cx - 132f + i * 66f
            val mh = 16f + (i % 2) * 7f
            drawMesh(mSphere, tx = mx, ty = -2f, tz = cz - 212f, sx = 58f, sy = mh, sz = 12f, colorHex = 0xFF7FC8B8.toInt(), alpha = 0.75f, unlit = true)
        }
        // Distant rounded gummy-tree canopies and soft mist puffs along the horizon.
        for (i in 0 until 9) {
            val px = cx - 152f + i * 38f
            val ph = 18f + (i % 3) * 5f
            drawMesh(mSphere, tx = px, ty = ph + 8f, tz = cz - 196f, sx = 17f, sy = 13f, sz = 9f, colorHex = if (i % 2 == 0) 0xFF4CB88A.toInt() else 0xFF3FA87C.toInt(), alpha = 0.82f, unlit = true)
            drawMesh(mSphere, tx = px - 9f, ty = ph + 4f, tz = cz - 196f, sx = 11f, sy = 9f, sz = 8f, colorHex = 0xFF5CC898.toInt(), alpha = 0.78f, unlit = true)
            drawMesh(mSphere, tx = px + 10f, ty = ph + 5f, tz = cz - 196f, sx = 12f, sy = 9f, sz = 8f, colorHex = 0xFF4CB88A.toInt(), alpha = 0.78f, unlit = true)
        }
        // Cliff with two chocolate waterfalls on the right.
        drawMesh(mBox, tx = cx + 96f, ty = 26f, tz = cz - 200f, sx = 58f, sy = 56f, sz = 10f, colorHex = 0xFF8A8A6A.toInt(), alpha = 0.92f, unlit = true)
        drawMesh(mSphere, tx = cx + 96f, ty = 54f, tz = cz - 199f, sx = 34f, sy = 9f, sz = 8f, colorHex = 0xFF4BA357.toInt(), alpha = 0.92f, unlit = true)
        for (k in intArrayOf(0, 1)) {
            val fx = cx + 78f + k * 26f
            drawMesh(mBox, tx = fx, ty = 24f, tz = cz - 194f, sx = 11f, sy = 50f, sz = 2f, colorHex = 0xFF7A4A24.toInt(), alpha = 0.92f, unlit = true)
            drawMesh(mBox, tx = fx - 2f, ty = 24f, tz = cz - 193f, sx = 2.4f, sy = 48f, sz = 1f, colorHex = 0xFFB07A48.toInt(), alpha = 0.85f, unlit = true)
            drawMesh(mSphere, tx = fx, ty = 2f, tz = cz - 190f, sx = 13f, sy = 6f, sz = 5f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
        }
        // Hanging vine garland across the top of the sky.
        for (i in 0 until 22) {
            val x = cx - 150f + i * 14f
            val sag = 12f + 7f * sin(i * 0.72f + 0.4f)
            drawMesh(mBox, tx = x, ty = 82f - sag * 0.4f, tz = cz - 220f, rz = (i % 3 - 1) * 8f, sx = 15f, sy = 1.6f, sz = 1.6f, colorHex = 0xFF3DA84A.toInt(), alpha = 0.8f, unlit = true)
            if (i % 4 == 1) drawMesh(mSphere, tx = x, ty = 80f - sag * 0.45f, tz = cz - 219f, ry = i * 30f, rz = 20f, sx = 2.6f, sy = 4.2f, sz = 2.6f, colorHex = jellybeanPalette[i % jellybeanPalette.size], unlit = true)
        }
    }

    /** Warm golden churro canyon horizon with mesas, churro saguaros and a star churro monument. */
    private fun drawChurroSky(cx: Float, cz: Float) {
        // Low warm sun.
        drawMesh(mSphere, tx = cx + 64f, ty = 62f, tz = cz - 250f, sx = 54f, sy = 54f, sz = 2f, colorHex = 0xFFFFE2B0.toInt(), alpha = 0.32f, unlit = true)
        drawMesh(mSphere, tx = cx + 64f, ty = 62f, tz = cz - 249f, sx = 17f, sy = 17f, sz = 2f, colorHex = 0xFFFFF3D6.toInt(), alpha = 0.9f, unlit = true)
        // Layered canyon mesas on both sides.
        val mesas = arrayOf(
            floatArrayOf(-126f, 22f, 58f, 44f), floatArrayOf(-76f, 15f, 38f, 30f),
            floatArrayOf(118f, 26f, 62f, 52f), floatArrayOf(74f, 16f, 40f, 32f),
            floatArrayOf(-24f, 9f, 30f, 18f), floatArrayOf(26f, 8f, 28f, 16f)
        )
        val mesaCols = intArrayOf(0xFFD9984C.toInt(), 0xFFC98A3E.toInt(), 0xFFD9984C.toInt(), 0xFFC98A3E.toInt(), 0xFFE2B06A.toInt(), 0xFFE2B06A.toInt())
        for ((mi, m) in mesas.withIndex()) {
            val col = mesaCols[mi]
            drawMesh(mBox, tx = cx + m[0], ty = m[1], tz = cz - 212f, sx = m[2], sy = m[3], sz = 10f, colorHex = col, alpha = 0.92f, unlit = true)
            drawMesh(mBox, tx = cx + m[0], ty = m[1] + m[3] * 0.5f + 1.5f, tz = cz - 211f, sx = m[2] * 0.72f, sy = 3f, sz = 9f, colorHex = 0xFF6B3E22.toInt(), alpha = 0.85f, unlit = true)
        }
        // Distant star churro and saguaros on the horizon line.
        val starX = cx - 36f; val starY = 36f; val sz2 = cz - 196f
        for (k in 0 until 10) {
            val r1 = if (k % 2 == 0) 15f else 6.5f
            val a1 = -1.5708f + k * 0.6283f
            val a2 = -1.5708f + (k + 1) * 0.6283f
            val r2 = if ((k + 1) % 2 == 0) 15f else 6.5f
            val x1 = starX + cos(a1) * r1; val y1 = starY + sin(a1) * r1
            val x2 = starX + cos(a2) * r2; val y2 = starY + sin(a2) * r2
            val len = kotlin.math.sqrt((x2 - x1) * (x2 - x1) + (y2 - y1) * (y2 - y1))
            val ang = kotlin.math.atan2((y2 - y1).toDouble(), (x2 - x1).toDouble()).toFloat() * 57.2958f
            drawMesh(mBox, tx = (x1 + x2) * 0.5f, ty = (y1 + y2) * 0.5f, tz = sz2, rz = ang, sx = len + 2f, sy = 3.4f, sz = 1.5f, colorHex = 0xFFD9984C.toInt(), alpha = 0.9f, unlit = true)
        }
        for (i in 0 until 5) {
            val px = cx + 12f + i * 26f
            val ph = 18f + (i % 2) * 6f
            drawMesh(mCylinder, tx = px, ty = ph * 0.5f, tz = cz - 198f, sx = 5.5f, sy = ph, sz = 5.5f, colorHex = 0xFFD9984C.toInt(), alpha = 0.88f, unlit = true)
            drawMesh(mCylinder, tx = px - 5.5f, ty = ph * 0.45f, tz = cz - 198f, rz = 70f, sx = 3.2f, sy = 7f, sz = 3.2f, colorHex = 0xFFD9984C.toInt(), alpha = 0.88f, unlit = true)
            drawMesh(mCylinder, tx = px - 8.5f, ty = ph * 0.62f, tz = cz - 198f, sx = 3.2f, sy = 9f, sz = 3.2f, colorHex = 0xFFD9984C.toInt(), alpha = 0.88f, unlit = true)
        }
    }

    /** Golden autumn pancake horizon: sun, rolling fields, pancake stacks, autumn trees and syrup falls. */
    private fun drawPancakeSky(cx: Float, cz: Float) {
        drawMesh(mSphere, tx = cx - 66f, ty = 70f, tz = cz - 250f, sx = 56f, sy = 56f, sz = 2f, colorHex = 0xFFFFE2B0.toInt(), alpha = 0.34f, unlit = true)
        drawMesh(mSphere, tx = cx - 66f, ty = 70f, tz = cz - 249f, sx = 18f, sy = 18f, sz = 2f, colorHex = 0xFFFFF6E0.toInt(), alpha = 0.9f, unlit = true)
        // Rolling orange hills.
        for (i in 0 until 5) {
            val mx = cx - 130f + i * 64f
            val mh = 15f + (i % 2) * 6f
            drawMesh(mSphere, tx = mx, ty = -1f, tz = cz - 214f, sx = 62f, sy = mh, sz = 12f, colorHex = 0xFFE8A83E.toInt(), alpha = 0.82f, unlit = true)
            drawMesh(mSphere, tx = mx + 10f, ty = 4f, tz = cz - 212f, sx = 36f, sy = mh * 0.7f, sz = 10f, colorHex = 0xFFF2C05A.toInt(), alpha = 0.6f, unlit = true)
        }
        // Distant pancake stacks.
        for (i in 0 until 4) {
            val px = cx - 104f + i * 70f
            val baseY = 16f + (i % 2) * 4f
            val ps = if (i % 2 == 0) 11f else 7.5f
            for (k in 0 until 5) {
                drawMesh(mCylinder, tx = px, ty = baseY + k * 2.0f, tz = cz - 202f, sx = ps, sy = 2.1f, sz = ps * 0.8f, colorHex = if (k % 2 == 0) 0xFFF2C98A.toInt() else 0xFFE0A85A.toInt(), alpha = 0.9f, unlit = true)
            }
            drawMesh(mSphere, tx = px, ty = baseY + 10.2f, tz = cz - 202f, sx = ps * 1.0f, sy = 2.4f, sz = ps * 0.82f, colorHex = 0xFFC9721E.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mBox, tx = px, ty = baseY + 12.4f, tz = cz - 201f, ry = 15f, rz = 8f, sx = ps * 0.42f, sy = 2.6f, sz = ps * 0.36f, colorHex = 0xFFFFE066.toInt(), alpha = 0.95f, unlit = true)
        }
        // Distant autumn trees (trunks and puffy canopies).
        val leafCols = intArrayOf(0xFFE8742B.toInt(), 0xFFD94A2B.toInt(), 0xFFF2B33D.toInt())
        for (i in 0 until 9) {
            val txp = cx - 146f + i * 36f + (i % 2) * 9f
            val th = 15f + (i % 3) * 4f
            drawMesh(mCylinder, tx = txp, ty = th * 0.5f, tz = cz - 190f, sx = 3.2f, sy = th, sz = 3.2f, colorHex = 0xFF6B4226.toInt(), alpha = 0.85f, unlit = true)
            for (k in 0 until 3) {
                drawMesh(mSphere, tx = txp + (k - 1) * 6f, ty = th + (k % 2) * 3f, tz = cz - 190f, sx = 15f, sy = 12f, sz = 10f, colorHex = leafCols[(i + k) % leafCols.size], alpha = 0.86f, unlit = true)
            }
        }
        // Syrup waterfall on a pancake cliff.
        drawMesh(mBox, tx = cx + 92f, ty = 18f, tz = cz - 204f, sx = 52f, sy = 36f, sz = 9f, colorHex = 0xFFE0A85A.toInt(), alpha = 0.9f, unlit = true)
        drawMesh(mBox, tx = cx + 80f, ty = 18f, tz = cz - 199f, sx = 10f, sy = 36f, sz = 2f, colorHex = 0xFFC9721E.toInt(), alpha = 0.92f, unlit = true)
        drawMesh(mBox, tx = cx + 78f, ty = 18f, tz = cz - 198f, sx = 2.2f, sy = 34f, sz = 1f, colorHex = 0xFFE8963A.toInt(), alpha = 0.85f, unlit = true)
    }

    /** Pink roller coaster track running across the carnival sky. */
    private fun drawCoasterTrack(cx: Float, cz: Float, side: Int, zOff: Float) {
        val n = 22
        var prevX = 0f; var prevY = 0f
        for (i in 0..n) {
            val k = i / n.toFloat()
            val x = cx + side * (26f + k * 112f)
            val hill = sin(k * 3.1416f * 2.2f + if (side < 0) 0.4f else 1.1f)
            val y = 30f + hill * 14f + k * 5f
            if (i > 0) {
                val dx = x - prevX; val dy = y - prevY
                val len = kotlin.math.sqrt(dx * dx + dy * dy)
                val ang = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat() * 57.2958f
                val mx = (x + prevX) * 0.5f; val my = (y + prevY) * 0.5f
                drawMesh(mBox, tx = mx, ty = my, tz = cz - 178f + zOff, rz = ang, sx = len + 1.5f, sy = 2.2f, sz = 2.2f, colorHex = 0xFFFF7FAE.toInt(), unlit = true)
                drawMesh(mBox, tx = mx, ty = my + 2.0f, tz = cz - 178f + zOff, rz = ang, sx = len + 1.5f, sy = 0.7f, sz = 1.6f, colorHex = 0xFFFFF0F6.toInt(), unlit = true)
                drawMesh(mBox, tx = mx, ty = my - 2.0f, tz = cz - 178f + zOff, rz = ang, sx = len + 1.5f, sy = 0.7f, sz = 1.6f, colorHex = 0xFFFFF0F6.toInt(), unlit = true)
                // White support posts down to the cloud floor.
                if (i % 3 == 0) {
                    val postH = my + 8f
                    drawMesh(mBox, tx = x, ty = my - postH * 0.5f, tz = cz - 177f + zOff, sx = 1.6f, sy = postH, sz = 1.6f, colorHex = 0xFFF6E6F2.toInt(), unlit = true)
                }
            }
            prevX = x; prevY = y
        }
    }

    /** Pastel cotton candy carnival sky: ferris wheel, roller coasters, tents, clouds and candy trees. */
    private fun drawCarnivalSky(cx: Float, cz: Float) {
        val t = engine.t
        // Soft sun glow top left.
        drawMesh(mSphere, tx = cx - 96f, ty = 92f, tz = cz - 250f, sx = 56f, sy = 56f, sz = 2f, colorHex = 0xFFFFF6E0.toInt(), alpha = 0.35f, unlit = true)
        drawMesh(mSphere, tx = cx - 96f, ty = 92f, tz = cz - 249f, sx = 16f, sy = 16f, sz = 2f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.75f, unlit = true)
        // Puffy pastel clouds stacked along both sides and the horizon.
        val cloudCols = intArrayOf(0xFFFFC4DC.toInt(), 0xFFBFE6FF.toInt(), 0xFFE6D4FF.toInt(), 0xFFFFFFFF.toInt())
        for (i in 0 until 18) {
            val cxp = cx + (((i * 53) % 150) - 75) * 1.9f + (if (i % 2 == 0) -18f else 18f)
            val cyp = 14f + ((i * 29) % 52) + (if (i > 11) 26f else 0f)
            val base = 11f + (i % 3) * 4.5f
            val col = cloudCols[i % cloudCols.size]
            val zc = cz - 215f + (i % 4) * 6f
            drawMesh(mSphere, tx = cxp, ty = cyp, tz = zc, sx = base * 1.5f, sy = base * 0.85f, sz = base * 0.7f, colorHex = col, alpha = 0.9f, unlit = true)
            drawMesh(mSphere, tx = cxp - base * 0.85f, ty = cyp - 2.5f, tz = zc, sx = base, sy = base * 0.7f, sz = base * 0.6f, colorHex = col, alpha = 0.86f, unlit = true)
            drawMesh(mSphere, tx = cxp + base * 0.9f, ty = cyp - 2.0f, tz = zc, sx = base * 1.05f, sy = base * 0.72f, sz = base * 0.6f, colorHex = col, alpha = 0.86f, unlit = true)
            drawMesh(mSphere, tx = cxp + base * 0.2f, ty = cyp + base * 0.42f, tz = zc, sx = base * 0.9f, sy = base * 0.62f, sz = base * 0.6f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.9f, unlit = true)
        }
        // Giant pastel Ferris wheel, left of center on the horizon.
        val fx = cx - 16f; val fy = 50f; val fz = cz - 188f; val wheelR = 22f
        val spin = t * 12f
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = fx + k * 8.5f, ty = fy - 22f, tz = fz + 1f, rz = -k * 12f, sx = 1.6f, sy = 44f, sz = 1.6f, colorHex = 0xFFFFF0F6.toInt(), unlit = true)
        }
        drawMesh(mTorusFull, tx = fx, ty = fy, tz = fz, sx = wheelR, sy = wheelR, sz = wheelR, colorHex = 0xFFFF8FB8.toInt(), unlit = true)
        drawMesh(mTorusFull, tx = fx, ty = fy, tz = fz + 0.7f, sx = wheelR * 0.86f, sy = wheelR * 0.86f, sz = wheelR * 0.86f, colorHex = 0xFFFFF0F6.toInt(), alpha = 0.85f, unlit = true)
        for (s in 0 until 12) {
            val a = s * 0.5236f + spin * 0.01745f
            drawMesh(mBox, tx = fx, ty = fy, tz = fz, rz = a * 57.2958f, sx = 0.6f, sy = wheelR * 2f, sz = 0.6f, colorHex = 0xFFFFF0F6.toInt(), unlit = true)
            val cab = intArrayOf(0xFFFFB0D0.toInt(), 0xFF9DF3FF.toInt(), 0xFFFFE27A.toInt(), 0xFFC7A6FF.toInt())[s % 4]
            drawMesh(mSphere, tx = fx + cos(a) * wheelR, ty = fy + sin(a) * wheelR, tz = fz + 0.6f, sx = 3.2f, sy = 3.0f, sz = 2.8f, colorHex = cab, unlit = true)
            drawMesh(mSphere, tx = fx + cos(a) * wheelR, ty = fy + sin(a) * wheelR, tz = fz + 2.0f, sx = 2.0f, sy = 1.9f, sz = 1.6f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
        }
        drawMesh(mTorusFull, tx = fx, ty = fy, tz = fz + 1.6f, sx = wheelR * 0.26f, sy = wheelR * 0.26f, sz = wheelR * 2f, colorHex = 0xFFFFD166.toInt(), unlit = true)
        drawMesh(mSphere, tx = fx, ty = fy, tz = fz + 1.6f, sx = 2.6f, sy = 2.6f, sz = 2.6f, colorHex = 0xFFFFF0F6.toInt(), unlit = true)
        // Pink roller coaster tracks looping across both sides of the sky.
        drawCoasterTrack(cx, cz, -1, 4f)
        drawCoasterTrack(cx, cz, 1, 8f)
        // Small pastel carnival tents and candy trees near the horizon.
        for (i in 0 until 4) {
            val txp = cx - 62f + i * 42f
            drawMesh(mCylinder, tx = txp, ty = 15f, tz = cz - 176f, sx = 9f, sy = 4f, sz = 9f, colorHex = 0xFFFFF0F6.toInt(), unlit = true)
            drawMesh(mCylinder, tx = txp, ty = 19f, tz = cz - 176f, sx = 10f, sy = 3f, sz = 10f, colorHex = if (i % 2 == 0) 0xFFFF8FB8.toInt() else 0xFF9DF3FF.toInt(), unlit = true)
            drawMesh(mCylinder, tx = txp, ty = 22f, tz = cz - 176f, sx = 5.5f, sy = 3.4f, sz = 5.5f, colorHex = 0xFFFFF0F6.toInt(), unlit = true)
            drawMesh(mSphere, tx = txp, ty = 24.4f, tz = cz - 176f, sx = 1.8f, sy = 1.8f, sz = 1.8f, colorHex = 0xFFFFD166.toInt(), unlit = true)
        }
        for (i in 0 until 8) {
            val px = cx - 150f + i * 43f + (i % 2) * 8f
            val ph = 23f + (i % 3) * 4f
            val col = intArrayOf(0xFFFFC4DC.toInt(), 0xFFA6E2FF.toInt(), 0xFFFFF4FA.toInt())[i % 3]
            drawMesh(mCylinder, tx = px, ty = ph * 0.5f + 8f, tz = cz - 184f, sx = 3.2f, sy = ph, sz = 3.2f, colorHex = 0xFFFFF3E8.toInt(), unlit = true)
            drawMesh(mSphere, tx = px, ty = ph + 12f, tz = cz - 184f, sx = 12f, sy = 10f, sz = 9f, colorHex = col, unlit = true)
            drawMesh(mSphere, tx = px - 5f, ty = ph + 9f, tz = cz - 184f, sx = 8f, sy = 7f, sz = 7f, colorHex = col, unlit = true)
            drawMesh(mSphere, tx = px + 5.5f, ty = ph + 9.5f, tz = cz - 184f, sx = 8f, sy = 7f, sz = 7f, colorHex = col, unlit = true)
        }
        // Twinkling string lights strung across the sky.
        val lightCols = intArrayOf(0xFFFFE27A.toInt(), 0xFFFF9EC4.toInt(), 0xFF9DF3FF.toInt(), 0xFFFFFFFF.toInt())
        for (i in 0 until 26) {
            val k = i / 25f
            val lx = cx - 150f + k * 300f
            val ly = 72f + sin(k * 3.1416f * 2f) * 7f + sin(t * 1.4f + i) * 0.3f
            drawMesh(mSphere, tx = lx, ty = ly, tz = cz - 206f, sx = 1.0f, sy = 1.2f, sz = 1.0f, colorHex = lightCols[i % lightCols.size], alpha = 0.85f, unlit = true)
        }
    }

    // ---- New day theme obstacles and boost pads ----
    /** Obstacles for Candy Cove Boardwalk, Donut Factory and Patisserie City. */
    // ===================== Newest picture themes (levels 269-274) =====================

    private fun drawFrostIceSpire(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val cols = intArrayOf(0xFF5AB8FF.toInt(), 0xFF8F7CFF.toInt(), 0xFF7FE8FF.toInt(), 0xFFC0A8FF.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 0.15f * s, tz = wz, sx = 2.4f * s, sy = 0.5f * s, sz = 2.2f * s, colorHex = 0xFFE8F4FF.toInt())
        drawMesh(mCrystal, tx = wx, ty = wy + 2.0f * s, tz = wz, rz = 4f, sx = 1.25f * s, sy = 2.3f * s, sz = 1.25f * s, colorHex = cols[v % cols.size])
        drawMesh(mCrystal, tx = wx + 0.75f * s, ty = wy + 1.3f * s, tz = wz + 0.25f * s, rz = -20f, sx = 0.8f * s, sy = 1.5f * s, sz = 0.8f * s, colorHex = cols[(v + 1) % cols.size])
        drawMesh(mCrystal, tx = wx - 0.7f * s, ty = wy + 1.15f * s, tz = wz + 0.3f * s, rz = 22f, sx = 0.75f * s, sy = 1.3f * s, sz = 0.75f * s, colorHex = cols[(v + 2) % cols.size])
        drawMesh(mSphere, tx = wx, ty = wy + 2.0f * s, tz = wz, sx = 2.4f * s, sy = 2.8f * s, sz = 2.4f * s, colorHex = 0xFF8FD8FF.toInt(), alpha = 0.14f, unlit = true)
    }

    private fun drawFrostCrystalCluster(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val cols = intArrayOf(0xFF7AD8FF.toInt(), 0xFFB07CFF.toInt(), 0xFFFF9AD8.toInt(), 0xFF9FE8FF.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 0.15f * s, tz = wz, sx = 2.2f * s, sy = 0.55f * s, sz = 2.0f * s, colorHex = 0xFFE0EEFF.toInt())
        for (k in 0 until 4) {
            val ox = (k - 1.5f) * 0.48f * s
            drawMesh(mCrystal, tx = wx + ox, ty = wy + (0.75f + (k % 2) * 0.35f) * s, tz = wz + (k % 2) * 0.25f * s, rz = (k - 1.5f) * 16f, sx = 0.62f * s, sy = (1.1f + (k % 3) * 0.55f) * s, sz = 0.62f * s, colorHex = cols[(v + k) % cols.size])
        }
        drawMesh(mSphere, tx = wx, ty = wy + 1.0f * s, tz = wz, sx = 2.4f * s, sy = 1.8f * s, sz = 2.2f * s, colorHex = 0xFF9FD8FF.toInt(), alpha = 0.14f, unlit = true)
    }

    private fun drawFrostSnowPine(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 0.55f * s, tz = wz, sx = 0.42f * s, sy = 1.1f * s, sz = 0.42f * s, colorHex = 0xFF6A4428.toInt())
        for (k in 0 until 3) {
            val r = (1.45f - k * 0.34f) * s
            val y = wy + (1.15f + k * 1.0f) * s
            drawMesh(mCone, tx = wx, ty = y, tz = wz, sx = r, sy = 1.35f * s, sz = r, colorHex = 0xFF2F6A52.toInt())
            drawMesh(mCone, tx = wx, ty = y + 0.3f * s, tz = wz, sx = r * 0.88f, sy = 0.55f * s, sz = r * 0.88f, colorHex = 0xFFF2F8FF.toInt())
        }
        drawMesh(mSphere, tx = wx, ty = wy + 0.2f * s, tz = wz, sx = 1.4f * s, sy = 0.4f * s, sz = 1.4f * s, colorHex = 0xFFE8F4FF.toInt())
    }

    private fun drawFrostLanternPost(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mBox, tx = wx, ty = wy + 1.15f * s, tz = wz, sx = 0.72f * s, sy = 2.3f * s, sz = 0.72f * s, colorHex = 0xFF7890B8.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 2.35f * s, tz = wz, sx = 0.96f * s, sy = 0.22f * s, sz = 0.96f * s, colorHex = 0xFFF2F8FF.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 2.9f * s, tz = wz, sx = 0.62f * s, sy = 0.8f * s, sz = 0.62f * s, colorHex = 0xFFFFC45A.toInt(), unlit = true)
        drawMesh(mBox, tx = wx, ty = wy + 2.9f * s, tz = wz, sx = 0.72f * s, sy = 0.10f * s, sz = 0.72f * s, colorHex = 0xFF5A4A3A.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 3.52f * s, tz = wz, sx = 0.62f * s, sy = 0.5f * s, sz = 0.62f * s, colorHex = 0xFF4A5A78.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 2.9f * s, tz = wz, sx = 1.9f * s, sy = 1.9f * s, sz = 1.9f * s, colorHex = 0xFFFFB84A.toInt(), alpha = 0.22f, unlit = true)
        drawMesh(mBox, tx = wx, ty = wy + 2.2f * s, tz = wz - side * 0.28f * s, sx = 0.36f * s, sy = 0.9f * s, sz = 0.12f * s, colorHex = 0xFF3A78D8.toInt(), unlit = true)
    }

    private fun drawFrostIceArch(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float) {
        val ry = rotY * 57.3f
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCrystal, tx = wx + k * 2.2f * s, ty = wy + 2.4f * s, tz = wz, ry = ry, sx = 0.85f * s, sy = 2.7f * s, sz = 0.85f * s, colorHex = 0xFF6FC8FF.toInt())
        }
        drawMesh(mTorusHalf, tx = wx, ty = wy + 4.2f * s, tz = wz, ry = ry, sx = 2.9f * s, sy = 2.0f * s, sz = 1.2f * s, colorHex = 0xFF9FE0FF.toInt(), alpha = 0.9f, unlit = true)
        for (k in -2..2) {
            drawMesh(mCone, tx = wx + k * 0.7f * s, ty = wy + 4.5f * s, tz = wz, rz = 180f, ry = ry, sx = 0.22f * s, sy = 0.9f * s, sz = 0.22f * s, colorHex = 0xFFE0F4FF.toInt(), unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = wy + 4.6f * s, tz = wz, sx = 4.2f * s, sy = 2.6f * s, sz = 2.4f * s, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.16f, unlit = true)
    }

    private fun drawCloudIsland(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float, v: Int, side: Int) {
        val ry = rotY * 57.3f
        drawMesh(mCylinder, tx = wx, ty = wy + 1.2f * s, tz = wz, sx = 4.6f * s, sy = 0.55f * s, sz = 4.2f * s, colorHex = 0xFF7EDB6A.toInt())
        drawMesh(mCone, tx = wx, ty = wy - 1.4f * s, tz = wz, rz = 180f, sx = 4.2f * s, sy = 3.6f * s, sz = 3.8f * s, colorHex = 0xFFB08A6A.toInt())
        drawMesh(mCone, tx = wx + 0.3f * s, ty = wy - 0.4f * s, tz = wz + 0.2f * s, rz = 180f, sx = 4.8f * s, sy = 2.0f * s, sz = 4.4f * s, colorHex = 0xFF8A6A50.toInt())
        drawMesh(mBox, tx = wx + side * 0.9f * s, ty = wy - 1.4f * s, tz = wz + 2.3f * s, ry = ry, sx = 1.5f * s, sy = 3.8f * s, sz = 0.18f * s, colorHex = 0xFF8FE0FF.toInt(), alpha = 0.72f, unlit = true)
        drawMesh(mBox, tx = wx + side * 0.9f * s, ty = wy - 3.1f * s, tz = wz + 2.3f * s, ry = ry, sx = 2.4f * s, sy = 0.6f * s, sz = 2.0f * s, colorHex = 0xFFE8F6FF.toInt(), alpha = 0.6f, unlit = true)
        if (v % 2 == 0) {
            drawMesh(mCylinder, tx = wx - side * 1.2f * s, ty = wy + 2.1f * s, tz = wz, sx = 0.34f * s, sy = 1.6f * s, sz = 0.34f * s, colorHex = 0xFF8A5A32.toInt())
            drawMesh(mSphere, tx = wx - side * 1.2f * s, ty = wy + 3.5f * s, tz = wz, sx = 1.9f * s, sy = 1.6f * s, sz = 1.9f * s, colorHex = 0xFF4EC85A.toInt())
        } else {
            drawMesh(mSphere, tx = wx - side * 1.1f * s, ty = wy + 1.8f * s, tz = wz, sx = 3.0f * s, sy = 0.7f * s, sz = 3.0f * s, colorHex = 0xFFFFFFFF.toInt())
            drawMesh(mCylinder, tx = wx - side * 1.5f * s, ty = wy + 3.0f * s, tz = wz, sx = 0.55f * s, sy = 2.2f * s, sz = 0.55f * s, colorHex = 0xFFFFF6E6.toInt())
            drawMesh(mCone, tx = wx - side * 1.5f * s, ty = wy + 4.6f * s, tz = wz, sx = 1.0f * s, sy = 1.2f * s, sz = 1.0f * s, colorHex = 0xFF3A78E0.toInt())
            drawMesh(mSphere, tx = wx - side * 1.5f * s, ty = wy + 5.3f * s, tz = wz, sx = 0.34f * s, sy = 0.34f * s, sz = 0.34f * s, colorHex = 0xFFFFD84D.toInt(), unlit = true)
        }
        drawMesh(mSphere, tx = wx - side * 0.4f * s, ty = wy + 1.7f * s, tz = wz + 2.4f * s, sx = 2.2f * s, sy = 0.8f * s, sz = 1.2f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.9f, unlit = true)
    }

    private fun drawCloudRainbowArch(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float, v: Int) {
        val ry = rotY * 57.3f
        val cols = intArrayOf(0xFFFF7AB8.toInt(), 0xFFFFD84D.toInt(), 0xFF6FE0C8.toInt(), 0xFF8FC8FF.toInt())
        for (k in 0 until 4) {
            val r = (2.7f - k * 0.28f) * s
            drawMesh(mTorusHalf, tx = wx, ty = wy + 0.4f * s, tz = wz + k * 0.08f * s, ry = ry, sx = r, sy = r * 0.95f, sz = 0.55f * s, colorHex = cols[(k + v) % cols.size], unlit = true)
        }
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 2.6f * s, ty = wy + 0.6f * s, tz = wz, sx = 1.7f * s, sy = 1.1f * s, sz = 1.4f * s, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
            drawMesh(mSphere, tx = wx + k * 1.9f * s, ty = wy + 0.3f * s, tz = wz + 0.4f * s, sx = 1.2f * s, sy = 0.8f * s, sz = 1.0f * s, colorHex = 0xFFF2F8FF.toInt(), unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = wy + 2.8f * s, tz = wz, sx = 2.0f * s, sy = 2.0f * s, sz = 1.2f * s, colorHex = 0xFFFFF0D0.toInt(), alpha = 0.2f, unlit = true)
    }

    private fun drawCloudStarPillar(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 0.3f * s, tz = wz, sx = 0.9f * s, sy = 0.6f * s, sz = 0.9f * s, colorHex = 0xFFFFFFFF.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 1.6f * s, tz = wz, sx = 0.42f * s, sy = 2.4f * s, sz = 0.42f * s, colorHex = 0xFFFFE6B0.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 2.85f * s, tz = wz, sx = 0.62f * s, sy = 0.22f * s, sz = 0.62f * s, colorHex = 0xFFE8B84A.toInt())
        drawMesh(mCrystal, tx = wx, ty = wy + 3.25f * s, tz = wz, sx = 0.48f * s, sy = 0.62f * s, sz = 0.48f * s, colorHex = 0xFF3AA8FF.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 3.25f * s, tz = wz, sx = 1.3f * s, sy = 1.3f * s, sz = 1.3f * s, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.22f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 4.15f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.24f * s, colorHex = 0xFFFFD84D.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 0.75f * s, tz = wz - side * 0.1f * s, sx = 1.15f * s, sy = 0.65f * s, sz = 1.0f * s, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
    }

    private fun drawCloudBalloon(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val cols = intArrayOf(0xFFFF9EC4.toInt(), 0xFF9FDCFF.toInt(), 0xFFC7A6FF.toInt(), 0xFFFFE08A.toInt())
        val c1 = cols[v % cols.size]
        val c2 = cols[(v + 2) % cols.size]
        drawMesh(mSphere, tx = wx, ty = wy + 3.0f * s, tz = wz, sx = 2.1f * s, sy = 2.5f * s, sz = 2.1f * s, colorHex = c1)
        drawMesh(mSphere, tx = wx + 0.5f * s, ty = wy + 3.0f * s, tz = wz + 0.9f * s, sx = 1.0f * s, sy = 2.2f * s, sz = 1.0f * s, colorHex = c2, alpha = 0.9f)
        drawMesh(mCone, tx = wx, ty = wy + 0.9f * s, tz = wz, rz = 180f, sx = 0.9f * s, sy = 0.8f * s, sz = 0.9f * s, colorHex = c2)
        drawMesh(mBox, tx = wx, ty = wy + 0.1f * s, tz = wz, sx = 0.85f * s, sy = 0.65f * s, sz = 0.85f * s, colorHex = 0xFFB0784A.toInt())
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + k * 0.4f * s, ty = wy + 0.55f * s, tz = wz, sx = 0.06f * s, sy = 0.7f * s, sz = 0.06f * s, colorHex = 0xFFFFF6E0.toInt())
        }
    }

    private fun drawCloudPalace(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val roofs = intArrayOf(0xFF3A8CFF.toInt(), 0xFFFF9EC4.toInt(), 0xFF9F7CFF.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 0.9f * s, tz = wz, sx = 5.5f * s, sy = 1.3f * s, sz = 4.2f * s, colorHex = 0xFFFFFFFF.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 3.0f * s, tz = wz, sx = 2.1f * s, sy = 5.4f * s, sz = 2.1f * s, colorHex = 0xFFFFF4E6.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 6.8f * s, tz = wz, sx = 2.0f * s, sy = 2.8f * s, sz = 2.0f * s, colorHex = roofs[v % roofs.size])
        drawMesh(mCrystal, tx = wx, ty = wy + 9.3f * s, tz = wz, sx = 0.5f * s, sy = 1.1f * s, sz = 0.5f * s, colorHex = 0xFFC7A6FF.toInt(), unlit = true)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + k * 2.2f * s, ty = wy + 2.2f * s, tz = wz + 0.3f * s, sx = 1.1f * s, sy = 3.8f * s, sz = 1.1f * s, colorHex = 0xFFFFF0DC.toInt())
            drawMesh(mCone, tx = wx + k * 2.2f * s, ty = wy + 4.8f * s, tz = wz + 0.3f * s, sx = 1.15f * s, sy = 1.8f * s, sz = 1.15f * s, colorHex = roofs[(v + 1) % roofs.size])
            drawMesh(mBox, tx = wx + k * 1.05f * s, ty = wy + 2.8f * s, tz = wz - 1.05f * s, sx = 0.42f * s, sy = 0.9f * s, sz = 0.1f * s, colorHex = 0xFF7FD8FF.toInt(), unlit = true)
        }
        drawMesh(mBox, tx = wx, ty = wy + 2.0f * s, tz = wz - 1.08f * s, sx = 0.9f * s, sy = 1.8f * s, sz = 0.12f * s, colorHex = 0xFF7FD8FF.toInt(), unlit = true)
    }

    private fun drawMushroomGiant(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val caps = intArrayOf(0xFFB45CFF.toInt(), 0xFF4A9CFF.toInt(), 0xFFFF6AC8.toInt(), 0xFF7A58FF.toInt())
        val cap = caps[v % caps.size]
        drawMesh(mCylinder, tx = wx, ty = wy + 1.9f * s, tz = wz, sx = 1.0f * s, sy = 3.8f * s, sz = 1.0f * s, colorHex = 0xFFFFD8EC.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 3.65f * s, tz = wz, sx = 1.5f * s, sy = 0.3f * s, sz = 1.5f * s, colorHex = 0xFFE8A6D8.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 4.6f * s, tz = wz, sx = 4.4f * s, sy = 1.5f * s, sz = 4.2f * s, colorHex = cap)
        drawMesh(mSphere, tx = wx, ty = wy + 4.2f * s, tz = wz, sx = 3.6f * s, sy = 0.8f * s, sz = 3.5f * s, colorHex = 0xFF3A1E58.toInt(), alpha = 0.35f)
        for (k in 0 until 5) {
            val a = k * 1.257f
            val rx = cos(a) * 1.35f * s
            val rz = sin(a) * 1.25f * s + 0.5f * s
            drawMesh(mSphere, tx = wx + rx, ty = wy + 5.15f * s, tz = wz + rz, sx = 0.55f * s, sy = 0.2f * s, sz = 0.55f * s, colorHex = 0xFFE8F8FF.toInt(), unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = wy + 4.4f * s, tz = wz, sx = 5.8f * s, sy = 3.0f * s, sz = 5.6f * s, colorHex = cap, alpha = 0.20f, unlit = true)
    }

    private fun drawMushroomTree(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float, v: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 3.4f * s, tz = wz, sx = 1.7f * s, sy = 6.8f * s, sz = 1.7f * s, colorHex = 0xFF5A4030.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 6.2f * s, tz = wz, rz = 180f, sx = 2.2f * s, sy = 1.6f * s, sz = 2.2f * s, colorHex = 0xFF6A4A36.toInt())
        val leaves = intArrayOf(0xFF1A6A6A.toInt(), 0xFF2A8A7A.toInt(), 0xFF1A5A78.toInt())
        for (k in 0 until 4) {
            val a = k * 1.57f + v
            drawMesh(mSphere, tx = wx + cos(a) * 2.0f * s, ty = wy + (7.2f + (k % 2) * 0.9f) * s, tz = wz + sin(a) * 2.0f * s, sx = 3.2f * s, sy = 2.2f * s, sz = 3.2f * s, colorHex = leaves[(k + v) % leaves.size])
        }
        for (k in 0 until 3) {
            drawMesh(mBox, tx = wx + (k - 1) * 1.1f * s, ty = wy + 4.4f * s, tz = wz + 0.9f * s, sx = 0.10f * s, sy = 5.0f * s, sz = 0.10f * s, colorHex = 0xFF3A8A5A.toInt(), unlit = true)
        }
    }

    private fun drawMushroomLantern(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 1.25f * s, tz = wz, sx = 0.42f * s, sy = 2.5f * s, sz = 0.42f * s, colorHex = 0xFF5A4030.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 0.15f * s, tz = wz, sx = 0.85f * s, sy = 0.3f * s, sz = 0.85f * s, colorHex = 0xFF4A6A3A.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 2.75f * s, tz = wz, sx = 0.62f * s, sy = 0.8f * s, sz = 0.62f * s, colorHex = 0xFFFFC860.toInt(), unlit = true)
        drawMesh(mCone, tx = wx, ty = wy + 3.35f * s, tz = wz, sx = 0.7f * s, sy = 0.5f * s, sz = 0.7f * s, colorHex = 0xFF5A4030.toInt())
        drawMesh(mBox, tx = wx + side * 0.5f * s, ty = wy + 2.4f * s, tz = wz, sx = 0.7f * s, sy = 0.12f * s, sz = 0.12f * s, colorHex = 0xFF5A4030.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 2.75f * s, tz = wz, sx = 2.0f * s, sy = 2.0f * s, sz = 2.0f * s, colorHex = 0xFFFFB84A.toInt(), alpha = 0.25f, unlit = true)
    }

    private fun drawMushroomLog(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float, v: Int) {
        val ry = rotY * 57.3f
        drawMesh(mCylinder, tx = wx, ty = wy + 0.55f * s, tz = wz, ry = ry, rz = 90f, sx = 1.1f * s, sy = 3.6f * s, sz = 1.1f * s, colorHex = 0xFF7A4E2E.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 0.55f * s, tz = wz, ry = ry, rz = 90f, sx = 1.0f * s, sy = 3.62f * s, sz = 1.0f * s, colorHex = 0xFFB07A4A.toInt(), alpha = 0.55f)
        for (k in 0 until 4) {
            val ox = (k - 1.5f) * 0.75f * s
            drawMesh(mSphere, tx = wx + cos(ry) * ox, ty = wy + 1.12f * s, tz = wz - sin(ry) * ox, sx = 0.9f * s, sy = 0.34f * s, sz = 0.7f * s, colorHex = 0xFF3E9A4E.toInt())
            if (k % 2 == v % 2) {
                drawMesh(mSphere, tx = wx + cos(ry) * (ox + 0.3f), ty = wy + 1.28f * s, tz = wz - sin(ry) * (ox + 0.3f), sx = 0.28f * s, sy = 0.2f * s, sz = 0.28f * s, colorHex = 0xFFFF8AD0.toInt(), unlit = true)
            }
        }
    }

    private fun drawMushroomWaterfall(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 2.4f * s, tz = wz, sx = 5.2f * s, sy = 4.8f * s, sz = 4.6f * s, colorHex = 0xFF3A5250.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 4.9f * s, tz = wz, sx = 5.4f * s, sy = 0.6f * s, sz = 4.8f * s, colorHex = 0xFF2E7A5A.toInt())
        drawMesh(mBox, tx = wx - side * 1.2f * s, ty = wy + 2.2f * s, tz = wz + 2.35f * s, sx = 1.9f * s, sy = 4.8f * s, sz = 0.16f * s, colorHex = 0xFF5AE0F0.toInt(), alpha = 0.78f, unlit = true)
        drawMesh(mBox, tx = wx - side * 1.2f * s, ty = wy + 2.5f * s, tz = wz + 2.45f * s, sx = 0.5f * s, sy = 4.4f * s, sz = 0.10f * s, colorHex = 0xFFD8FFFF.toInt(), alpha = 0.7f, unlit = true)
        drawMesh(mSphere, tx = wx - side * 1.2f * s, ty = wy + 0.2f * s, tz = wz + 2.5f * s, sx = 3.2f * s, sy = 0.9f * s, sz = 2.2f * s, colorHex = 0xFFB8F8FF.toInt(), alpha = 0.55f, unlit = true)
        drawMesh(mSphere, tx = wx - side * 1.2f * s, ty = wy + 2.2f * s, tz = wz + 2.6f * s, sx = 3.8f * s, sy = 5.2f * s, sz = 1.2f * s, colorHex = 0xFF5AE0F0.toInt(), alpha = 0.14f, unlit = true)
    }
    private fun drawFallsCrystalSpire(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val cols = intArrayOf(0xFF4A9CFF.toInt(), 0xFFFF6AC8.toInt(), 0xFFA66CFF.toInt(), 0xFFFFB45A.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 0.2f * s, tz = wz, sx = 2.6f * s, sy = 0.7f * s, sz = 2.4f * s, colorHex = 0xFF6A8A5A.toInt())
        drawMesh(mCrystal, tx = wx, ty = wy + 2.7f * s, tz = wz, rz = 5f, sx = 1.45f * s, sy = 3.0f * s, sz = 1.45f * s, colorHex = cols[v % cols.size])
        drawMesh(mCrystal, tx = wx + 0.9f * s, ty = wy + 1.7f * s, tz = wz + 0.3f * s, rz = -24f, sx = 0.95f * s, sy = 1.9f * s, sz = 0.95f * s, colorHex = cols[(v + 1) % cols.size])
        drawMesh(mCrystal, tx = wx - 0.85f * s, ty = wy + 1.45f * s, tz = wz + 0.35f * s, rz = 26f, sx = 0.85f * s, sy = 1.6f * s, sz = 0.85f * s, colorHex = cols[(v + 2) % cols.size])
        drawMesh(mCrystal, tx = wx + 0.2f * s, ty = wy + 1.0f * s, tz = wz - 0.6f * s, rz = 8f, sx = 0.65f * s, sy = 1.1f * s, sz = 0.65f * s, colorHex = cols[(v + 3) % cols.size])
        drawMesh(mSphere, tx = wx, ty = wy + 2.6f * s, tz = wz, sx = 4.2f * s, sy = 4.6f * s, sz = 4.0f * s, colorHex = cols[v % cols.size], alpha = 0.16f, unlit = true)
    }

    private fun drawFallsCrystalCluster(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val cols = intArrayOf(0xFFFF6AC8.toInt(), 0xFF5AC8FF.toInt(), 0xFFB07CFF.toInt(), 0xFFFFD166.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 0.15f * s, tz = wz, sx = 2.4f * s, sy = 0.55f * s, sz = 2.2f * s, colorHex = 0xFF6A9A5A.toInt())
        for (k in 0 until 4) {
            val ox = (k - 1.5f) * 0.52f * s
            drawMesh(mCrystal, tx = wx + ox, ty = wy + (0.85f + (k % 2) * 0.4f) * s, tz = wz + (k % 2) * 0.25f * s, rz = (k - 1.5f) * 18f, sx = 0.65f * s, sy = (1.2f + (k % 3) * 0.55f) * s, sz = 0.65f * s, colorHex = cols[(v + k) % cols.size])
        }
        drawMesh(mSphere, tx = wx, ty = wy + 1.1f * s, tz = wz, sx = 2.8f * s, sy = 2.0f * s, sz = 2.4f * s, colorHex = cols[v % cols.size], alpha = 0.15f, unlit = true)
    }

    private fun drawFallsIsland(wx: Float, wy: Float, wz: Float, s: Float, v: Int, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 2.2f * s, tz = wz, sx = 4.8f * s, sy = 0.6f * s, sz = 4.4f * s, colorHex = 0xFF5AC86A.toInt())
        drawMesh(mCone, tx = wx, ty = wy - 0.6f * s, tz = wz, rz = 180f, sx = 4.6f * s, sy = 4.2f * s, sz = 4.2f * s, colorHex = 0xFF9A7A6A.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 0.5f * s, tz = wz, rz = 180f, sx = 4.9f * s, sy = 1.8f * s, sz = 4.5f * s, colorHex = 0xFFB08A72.toInt())
        val cols = intArrayOf(0xFF4A9CFF.toInt(), 0xFFFF6AC8.toInt(), 0xFFA66CFF.toInt(), 0xFFFFB45A.toInt())
        for (k in 0 until 3) {
            drawMesh(mCrystal, tx = wx + (k - 1) * 0.95f * s, ty = wy + 2.9f * s, tz = wz + 0.3f * s, rz = (k - 1) * 20f, sx = 0.7f * s, sy = (1.6f - k % 2 * 0.4f) * s, sz = 0.7f * s, colorHex = cols[(v + k) % cols.size])
        }
        drawMesh(mBox, tx = wx + side * 0.6f * s, ty = wy + 0.2f * s, tz = wz + 2.5f * s, sx = 3.0f * s, sy = 3.6f * s, sz = 0.16f * s, colorHex = if (v % 2 == 0) 0xFF6AD8FF.toInt() else 0xFFFFA6E0.toInt(), alpha = 0.75f, unlit = true)
        drawMesh(mSphere, tx = wx + side * 0.6f * s, ty = wy - 1.5f * s, tz = wz + 2.6f * s, sx = 3.8f * s, sy = 1.0f * s, sz = 2.4f * s, colorHex = 0xFFE8F8FF.toInt(), alpha = 0.55f, unlit = true)
    }

    private fun drawFallsRainbowFall(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 5.2f * s, tz = wz, sx = 5.0f * s, sy = 2.2f * s, sz = 4.4f * s, colorHex = 0xFF8A6A5A.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 6.4f * s, tz = wz, sx = 5.2f * s, sy = 0.5f * s, sz = 4.6f * s, colorHex = 0xFF5AC86A.toInt())
        val bands = intArrayOf(0xFFFF6AC8.toInt(), 0xFFFFD166.toInt(), 0xFF6AE8A8.toInt(), 0xFF5AC8FF.toInt(), 0xFFB07CFF.toInt())
        for (k in bands.indices) {
            val ox = (k - 2f) * 0.62f * s
            drawMesh(mBox, tx = wx + ox, ty = wy + 2.8f * s, tz = wz + 2.3f * s, sx = 0.68f * s, sy = 7.2f * s, sz = 0.14f * s, colorHex = bands[k], alpha = 0.72f, unlit = true)
        }
        drawMesh(mBox, tx = wx, ty = wy + 3.1f * s, tz = wz + 2.45f * s, sx = 0.45f * s, sy = 6.6f * s, sz = 0.08f * s, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.6f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy - 1.0f * s, tz = wz + 2.55f * s, sx = 4.4f * s, sy = 1.3f * s, sz = 2.4f * s, colorHex = 0xFFE8F8FF.toInt(), alpha = 0.6f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 3.0f * s, tz = wz + 2.6f * s, sx = 4.6f * s, sy = 7.2f * s, sz = 1.4f * s, colorHex = 0xFFFFA6E0.toInt(), alpha = 0.10f, unlit = true)
    }

    private fun drawFallsBridge(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float) {
        val ry = rotY * 57.3f
        drawMesh(mTorusHalf, tx = wx, ty = wy + 1.2f * s, tz = wz, ry = ry, sx = 4.0f * s, sy = 3.2f * s, sz = 1.8f * s, colorHex = 0xFFB89A8A.toInt())
        drawMesh(mTorusHalf, tx = wx, ty = wy + 1.6f * s, tz = wz, ry = ry, sx = 4.0f * s, sy = 3.2f * s, sz = 0.9f * s, colorHex = 0xFFFFE0A8.toInt())
        for (k in -2..2) {
            val ox = k * 1.3f * s
            drawMesh(mCylinder, tx = wx + cos(ry) * ox, ty = wy + 4.2f * s - abs(k) * 0.45f * s, tz = wz - sin(ry) * ox, sx = 0.22f * s, sy = 1.2f * s, sz = 0.22f * s, colorHex = 0xFFFFE6B0.toInt())
        }
        drawMesh(mBox, tx = wx, ty = wy + 0.4f * s, tz = wz, ry = ry, sx = 6.4f * s, sy = 1.0f * s, sz = 0.16f * s, colorHex = 0xFF6AD8FF.toInt(), alpha = 0.72f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 1.2f * s, tz = wz, sx = 2.0f * s, sy = 2.0f * s, sz = 2.0f * s, colorHex = 0xFFFFC8F0.toInt(), alpha = 0.15f, unlit = true)
    }

    private fun drawStarCloudCastle(wx: Float, wy: Float, wz: Float, s: Float, v: Int, side: Int) {
        val roofs = intArrayOf(0xFFB48CFF.toInt(), 0xFFFF9AD0.toInt(), 0xFF8FB8FF.toInt())
        for (k in 0 until 5) {
            val ox = (k - 2f) * 1.25f * s
            drawMesh(mSphere, tx = wx + ox, ty = wy + 0.8f * s + (k % 2) * 0.35f * s, tz = wz + (k % 2) * 0.4f * s, sx = 2.6f * s, sy = 1.5f * s, sz = 2.4f * s, colorHex = if (k % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFE8DCFF.toInt())
        }
        drawMesh(mCylinder, tx = wx, ty = wy + 3.0f * s, tz = wz, sx = 2.0f * s, sy = 4.8f * s, sz = 2.0f * s, colorHex = 0xFFE8D8FF.toInt())
        drawMesh(mCone, tx = wx, ty = wy + 6.2f * s, tz = wz, sx = 1.9f * s, sy = 2.6f * s, sz = 1.9f * s, colorHex = roofs[v % roofs.size])
        drawMesh(mSphere, tx = wx, ty = wy + 8.1f * s, tz = wz, sx = 0.62f * s, sy = 0.62f * s, sz = 0.24f * s, colorHex = 0xFFFFE066.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 8.1f * s, tz = wz, sx = 1.6f * s, sy = 1.6f * s, sz = 1.6f * s, colorHex = 0xFFFFE066.toInt(), alpha = 0.25f, unlit = true)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = wx + k * 2.2f * s, ty = wy + 2.3f * s, tz = wz + 0.2f * s, sx = 0.9f * s, sy = 3.4f * s, sz = 0.9f * s, colorHex = 0xFFD8C4FF.toInt())
            drawMesh(mCone, tx = wx + k * 2.2f * s, ty = wy + 4.5f * s, tz = wz + 0.2f * s, sx = 0.95f * s, sy = 1.7f * s, sz = 0.95f * s, colorHex = roofs[(v + 1) % roofs.size])
            drawMesh(mBox, tx = wx + k * 1.0f * s, ty = wy + 2.8f * s, tz = wz - 1.02f * s, sx = 0.38f * s, sy = 0.85f * s, sz = 0.1f * s, colorHex = 0xFFFFE08A.toInt(), unlit = true)
        }
        drawMesh(mBox, tx = wx, ty = wy + 2.2f * s, tz = wz - 1.04f * s, sx = 0.8f * s, sy = 1.6f * s, sz = 0.12f * s, colorHex = 0xFFFFE08A.toInt(), unlit = true)
        drawMesh(mBox, tx = wx + side * 0.4f * s, ty = wy - 0.6f * s, tz = wz + 1.8f * s, sx = 1.4f * s, sy = 3.2f * s, sz = 0.14f * s, colorHex = 0xFF9FD8FF.toInt(), alpha = 0.68f, unlit = true)
    }

    private fun drawStarPillar(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 0.25f * s, tz = wz, sx = 0.9f * s, sy = 0.5f * s, sz = 0.9f * s, colorHex = 0xFFFFE6B0.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 1.6f * s, tz = wz, sx = 0.44f * s, sy = 2.8f * s, sz = 0.44f * s, colorHex = 0xFFD8B47A.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 3.0f * s, tz = wz, sx = 0.64f * s, sy = 0.22f * s, sz = 0.64f * s, colorHex = 0xFFFFE08A.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 3.7f * s, tz = wz, sx = 1.15f * s, sy = 1.15f * s, sz = 0.5f * s, colorHex = 0xFFFFE066.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 3.7f * s, tz = wz, sx = 2.4f * s, sy = 2.4f * s, sz = 1.2f * s, colorHex = 0xFFFFE066.toInt(), alpha = 0.28f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 0.7f * s, tz = wz, sx = 1.4f * s, sy = 0.7f * s, sz = 1.3f * s, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
        // Curved gold arm toward the track.
        drawMesh(mTorusHalf, tx = wx + side * 0.5f * s, ty = wy + 1.5f * s, tz = wz, ry = 90f, sx = 1.3f * s, sy = 1.8f * s, sz = 0.35f * s, colorHex = 0xFFE8C070.toInt())
    }

    private fun drawStarMoonArch(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float, v: Int) {
        val ry = rotY * 57.3f
        drawMesh(mTorusHalf, tx = wx, ty = wy + 0.4f * s, tz = wz, ry = ry, sx = 3.2f * s, sy = 2.5f * s, sz = 0.9f * s, colorHex = 0xFFD8B47A.toInt())
        drawMesh(mTorusHalf, tx = wx, ty = wy + 0.5f * s, tz = wz, ry = ry, sx = 3.2f * s, sy = 2.5f * s, sz = 0.48f * s, colorHex = 0xFFFFE08A.toInt(), unlit = true)
        // Crescent moon topper: bright disc with an offset shadow disc.
        drawMesh(mSphere, tx = wx, ty = wy + 3.4f * s, tz = wz, sx = 1.5f * s, sy = 1.5f * s, sz = 0.32f * s, colorHex = 0xFFFFF3B0.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx + 0.34f * s, ty = wy + 3.5f * s, tz = wz - 0.16f * s, sx = 1.25f * s, sy = 1.25f * s, sz = 0.28f * s, colorHex = 0xFF2A2468.toInt(), unlit = true)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mSphere, tx = wx + k * 2.5f * s, ty = wy + 0.5f * s, tz = wz, sx = 1.7f * s, sy = 1.1f * s, sz = 1.4f * s, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
            drawMesh(mSphere, tx = wx + k * 2.2f * s, ty = wy + 1.15f * s, tz = wz, sx = 0.52f * s, sy = 0.52f * s, sz = 0.22f * s, colorHex = 0xFFFFE066.toInt(), unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = wy + 2.4f * s, tz = wz, sx = 3.0f * s, sy = 2.4f * s, sz = 1.4f * s, colorHex = 0xFFFFE066.toInt(), alpha = 0.16f, unlit = true)
    }

    private fun drawStarSleepCloud(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        for (k in 0 until 5) {
            val ox = (k - 2f) * 0.85f * s
            drawMesh(mSphere, tx = wx + ox, ty = wy + 1.0f * s + (if (k % 2 == 0) 0.35f else 0f) * s, tz = wz, sx = 2.0f * s, sy = 1.6f * s, sz = 1.8f * s, colorHex = if (k % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFE8DCFF.toInt())
        }
        drawMesh(mBox, tx = wx - 0.55f * s, ty = wy + 1.25f * s, tz = wz + 0.9f * s, rz = 8f, sx = 0.42f * s, sy = 0.09f * s, sz = 0.1f * s, colorHex = 0xFF6A5A9A.toInt(), unlit = true)
        drawMesh(mBox, tx = wx + 0.55f * s, ty = wy + 1.25f * s, tz = wz + 0.9f * s, rz = -8f, sx = 0.42f * s, sy = 0.09f * s, sz = 0.1f * s, colorHex = 0xFF6A5A9A.toInt(), unlit = true)
        drawMesh(mBox, tx = wx, ty = wy + 0.85f * s, tz = wz + 0.92f * s, sx = 0.34f * s, sy = 0.10f * s, sz = 0.1f * s, colorHex = 0xFF6A5A9A.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 2.4f * s, tz = wz, sx = 0.5f * s, sy = 0.5f * s, sz = 0.2f * s, colorHex = 0xFFFFE066.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 1.1f * s, tz = wz, sx = 6.0f * s, sy = 3.2f * s, sz = 3.0f * s, colorHex = 0xFFC7A6FF.toInt(), alpha = 0.16f, unlit = true)
    }

    private fun drawStarHangingStar(wx: Float, wy: Float, wz: Float, s: Float, v: Int) {
        val cols = intArrayOf(0xFFFFE066.toInt(), 0xFFFF9AD0.toInt(), 0xFF9FD8FF.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 4.5f * s, tz = wz, sx = 0.05f * s, sy = 7.0f * s, sz = 0.05f * s, colorHex = 0xFFFFE6B0.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 1.0f * s, tz = wz, sx = 1.15f * s, sy = 1.15f * s, sz = 0.42f * s, colorHex = cols[v % cols.size], unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 1.0f * s, tz = wz, sx = 2.4f * s, sy = 2.4f * s, sz = 1.2f * s, colorHex = cols[v % cols.size], alpha = 0.24f, unlit = true)
        drawMesh(mCrystal, tx = wx, ty = wy - 0.7f * s, tz = wz, rz = 180f, sx = 0.28f * s, sy = 0.42f * s, sz = 0.28f * s, colorHex = cols[(v + 1) % cols.size], unlit = true)
    }
    private fun drawTempleGuardian(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float, v: Int, side: Int) {
        val ry = rotY * 57.3f
        // Floating stone island and stepped pedestal.
        drawMesh(mCone, tx = wx, ty = wy - 0.5f * s, tz = wz, rz = 180f, sx = 4.8f * s, sy = 3.0f * s, sz = 4.4f * s, colorHex = 0xFFB0987A.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 1.1f * s, tz = wz, sx = 4.2f * s, sy = 0.7f * s, sz = 4.0f * s, colorHex = 0xFFC8B494.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 1.8f * s, tz = wz, ry = ry, sx = 4.8f * s, sy = 0.8f * s, sz = 4.4f * s, colorHex = 0xFFD8C4A0.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 2.3f * s, tz = wz, ry = ry, sx = 5.0f * s, sy = 0.20f * s, sz = 4.6f * s, colorHex = 0xFFE8C078.toInt())
        // Stone guardian body, head, ears and wings.
        val stone = 0xFFD8C8AE.toInt()
        drawMesh(mSphere, tx = wx, ty = wy + 3.7f * s, tz = wz, sx = 2.5f * s, sy = 2.8f * s, sz = 2.1f * s, colorHex = stone)
        drawMesh(mSphere, tx = wx, ty = wy + 5.6f * s, tz = wz + side * 0.25f * s, sx = 2.0f * s, sy = 1.8f * s, sz = 1.9f * s, colorHex = stone)
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mCone, tx = wx + k * 0.85f * s, ty = wy + 6.85f * s, tz = wz + side * 0.25f * s, rz = -k * 14f, sx = 0.55f * s, sy = 1.2f * s, sz = 0.5f * s, colorHex = stone)
            drawMesh(mSphere, tx = wx + k * 0.62f * s, ty = wy + 5.9f * s, tz = wz + side * 1.15f * s, sx = 0.36f * s, sy = 0.28f * s, sz = 0.16f * s, colorHex = 0xFF58E0FF.toInt(), unlit = true)
            drawMesh(mSphere, tx = wx + k * 0.62f * s, ty = wy + 5.9f * s, tz = wz + side * 1.25f * s, sx = 1.0f * s, sy = 1.0f * s, sz = 0.8f * s, colorHex = 0xFF58E0FF.toInt(), alpha = 0.25f, unlit = true)
            drawMesh(mBox, tx = wx + k * 2.1f * s, ty = wy + 4.4f * s, tz = wz, rz = k * 28f, sx = 0.35f * s, sy = 2.6f * s, sz = 1.7f * s, colorHex = 0xFFC8B494.toInt())
            drawMesh(mSphere, tx = wx + k * 2.75f * s, ty = wy + 5.3f * s, tz = wz, sx = 0.8f * s, sy = 1.5f * s, sz = 1.4f * s, colorHex = 0xFFE0D0B4.toInt())
            drawMesh(mSphere, tx = wx + k * 0.72f * s, ty = wy + 2.9f * s, tz = wz + side * 1.3f * s, sx = 0.75f * s, sy = 1.4f * s, sz = 0.85f * s, colorHex = stone)
        }
        // Glowing spiral on the chest.
        drawMesh(mTorusHalf, tx = wx, ty = wy + 4.1f * s, tz = wz + side * 1.12f * s, ry = ry, sx = 0.62f * s, sy = 0.62f * s, sz = 0.30f * s, colorHex = 0xFF58E0FF.toInt(), unlit = true)
        drawMesh(mTorusHalf, tx = wx, ty = wy + 4.1f * s, tz = wz + side * 1.2f * s, ry = ry + 180f, sx = 0.34f * s, sy = 0.34f * s, sz = 0.26f * s, colorHex = 0xFF9FF0FF.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 4.0f * s, tz = wz + side * 1.2f * s, sx = 1.5f * s, sy = 1.5f * s, sz = 0.8f * s, colorHex = 0xFF58E0FF.toInt(), alpha = 0.22f, unlit = true)
        // Golden halo ring behind the head.
        drawMesh(mTorusHalf, tx = wx, ty = wy + 5.9f * s, tz = wz - side * 0.5f * s, ry = ry, sx = 1.9f * s, sy = 1.9f * s, sz = 0.26f * s, colorHex = 0xFFFFD87A.toInt(), unlit = true)
        // Moss patches.
        for (k in 0 until 3) {
            drawMesh(mSphere, tx = wx + (k - 1) * 1.4f * s, ty = wy + 1.3f * s, tz = wz + 1.6f * s, sx = 1.1f * s, sy = 0.45f * s, sz = 0.8f * s, colorHex = 0xFF5A9A4A.toInt())
        }
    }

    private fun drawTempleArch(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float, v: Int) {
        val ry = rotY * 57.3f
        for (k in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = wx + k * 2.2f * s, ty = wy + 1.8f * s, tz = wz, ry = ry, sx = 0.9f * s, sy = 3.6f * s, sz = 0.9f * s, colorHex = 0xFFC8B494.toInt())
            drawMesh(mBox, tx = wx + k * 2.2f * s, ty = wy + 3.65f * s, tz = wz, ry = ry, sx = 1.15f * s, sy = 0.28f * s, sz = 1.15f * s, colorHex = 0xFFE8C078.toInt())
            drawMesh(mCylinder, tx = wx + k * 2.2f * s, ty = wy + 0.25f * s, tz = wz, sx = 1.05f * s, sy = 0.5f * s, sz = 1.05f * s, colorHex = 0xFFB0987A.toInt())
        }
        drawMesh(mTorusHalf, tx = wx, ty = wy + 3.4f * s, tz = wz, ry = ry, sx = 2.9f * s, sy = 2.2f * s, sz = 1.0f * s, colorHex = 0xFFD8C4A0.toInt())
        drawMesh(mTorusHalf, tx = wx, ty = wy + 3.55f * s, tz = wz, ry = ry, sx = 2.95f * s, sy = 2.25f * s, sz = 0.45f * s, colorHex = 0xFFE8C078.toInt(), unlit = true)
        drawMesh(mBox, tx = wx, ty = wy + 5.85f * s, tz = wz, rx = 45f, ry = ry, sx = 0.8f * s, sy = 0.8f * s, sz = 0.65f * s, colorHex = 0xFF58E0FF.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 5.85f * s, tz = wz, sx = 1.9f * s, sy = 1.9f * s, sz = 1.4f * s, colorHex = 0xFF58E0FF.toInt(), alpha = 0.25f, unlit = true)
        drawMesh(mBox, tx = wx, ty = wy + 3.9f * s, tz = wz, ry = ry, sx = 4.8f * s, sy = 2.4f * s, sz = 0.5f * s, colorHex = 0xFFFFD8A0.toInt(), alpha = 0.12f, unlit = true)
    }

    private fun drawTempleRuneBlock(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mBox, tx = wx, ty = wy + 1.1f * s, tz = wz, sx = 1.7f * s, sy = 2.2f * s, sz = 1.5f * s, colorHex = 0xFFB8A88A.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 2.2f * s, tz = wz, sx = 1.85f * s, sy = 0.22f * s, sz = 1.65f * s, colorHex = 0xFFE8C078.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 0.1f * s, tz = wz, sx = 1.9f * s, sy = 0.3f * s, sz = 1.7f * s, colorHex = 0xFF9A8A6A.toInt())
        drawMesh(mBox, tx = wx, ty = wy + 1.15f * s, tz = wz - side * 0.78f * s, rx = 0f, rz = 45f, sx = 0.78f * s, sy = 0.78f * s, sz = 0.14f * s, colorHex = 0xFF58E0FF.toInt(), unlit = true)
        drawMesh(mBox, tx = wx, ty = wy + 1.15f * s, tz = wz - side * 0.86f * s, rz = 45f, sx = 0.42f * s, sy = 0.42f * s, sz = 0.14f * s, colorHex = 0xFFB8F6FF.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 1.15f * s, tz = wz - side * 0.9f * s, sx = 2.0f * s, sy = 2.0f * s, sz = 1.0f * s, colorHex = 0xFF58E0FF.toInt(), alpha = 0.24f, unlit = true)
        drawMesh(mSphere, tx = wx - 0.5f * s, ty = wy + 2.35f * s, tz = wz, sx = 0.7f * s, sy = 0.3f * s, sz = 0.6f * s, colorHex = 0xFF5A9A4A.toInt())
    }

    private fun drawTempleLantern(wx: Float, wy: Float, wz: Float, s: Float, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 1.2f * s, tz = wz, sx = 0.08f * s, sy = 2.4f * s, sz = 0.08f * s, colorHex = 0xFFE8C078.toInt())
        drawMesh(mSphere, tx = wx, ty = wy + 1.0f * s, tz = wz, sx = 1.1f * s, sy = 1.2f * s, sz = 1.1f * s, colorHex = 0xFF58E0FF.toInt(), alpha = 0.9f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 1.0f * s, tz = wz, sx = 2.4f * s, sy = 2.4f * s, sz = 2.0f * s, colorHex = 0xFF58E0FF.toInt(), alpha = 0.25f, unlit = true)
        drawMesh(mCone, tx = wx, ty = wy + 1.95f * s, tz = wz, sx = 0.95f * s, sy = 0.7f * s, sz = 0.95f * s, colorHex = 0xFFE8C078.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 2.38f * s, tz = wz, sx = 0.42f * s, sy = 0.18f * s, sz = 0.42f * s, colorHex = 0xFFFFD87A.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy - 0.05f * s, tz = wz, sx = 0.6f * s, sy = 0.16f * s, sz = 0.6f * s, colorHex = 0xFFE8C078.toInt())
        drawMesh(mCrystal, tx = wx, ty = wy - 0.5f * s, tz = wz, rz = 180f, sx = 0.28f * s, sy = 0.45f * s, sz = 0.28f * s, colorHex = 0xFF58E0FF.toInt(), unlit = true)
        drawMesh(mBox, tx = wx + side * 0.5f * s, ty = wy + 3.0f * s, tz = wz, sx = 1.2f * s, sy = 0.18f * s, sz = 0.5f * s, colorHex = 0xFFB0987A.toInt())
    }

    private fun drawTempleIsland(wx: Float, wy: Float, wz: Float, s: Float, v: Int, side: Int) {
        drawMesh(mCylinder, tx = wx, ty = wy + 2.2f * s, tz = wz, sx = 5.0f * s, sy = 0.9f * s, sz = 4.6f * s, colorHex = 0xFFA89878.toInt())
        drawMesh(mCylinder, tx = wx, ty = wy + 2.75f * s, tz = wz, sx = 4.4f * s, sy = 0.4f * s, sz = 4.0f * s, colorHex = 0xFF5A9A4A.toInt())
        drawMesh(mCone, tx = wx, ty = wy - 0.4f * s, tz = wz, rz = 180f, sx = 4.6f * s, sy = 4.2f * s, sz = 4.2f * s, colorHex = 0xFF9A8468.toInt())
        for (k in 0 until 3) {
            val ox = (k - 1) * 1.1f * s
            drawMesh(mBox, tx = wx + ox, ty = wy + 3.9f * s, tz = wz + 0.6f * s, sx = 0.6f * s, sy = 1.8f * s - (k % 2) * 0.5f * s, sz = 0.6f * s, colorHex = 0xFFC8B494.toInt())
        }
        drawMesh(mBox, tx = wx, ty = wy + 4.8f * s, tz = wz + 0.6f * s, sx = 3.0f * s, sy = 0.3f * s, sz = 0.8f * s, colorHex = 0xFFE8C078.toInt())
        drawMesh(mBox, tx = wx + side * 0.7f * s, ty = wy + 0.7f * s, tz = wz + 2.5f * s, sx = 2.0f * s, sy = 3.6f * s, sz = 0.16f * s, colorHex = 0xFF9FE8FF.toInt(), alpha = 0.75f, unlit = true)
        drawMesh(mSphere, tx = wx + side * 0.7f * s, ty = wy - 1.1f * s, tz = wz + 2.6f * s, sx = 2.8f * s, sy = 0.8f * s, sz = 2.0f * s, colorHex = 0xFFF2FAFF.toInt(), alpha = 0.55f, unlit = true)
        if (v % 2 == 0) {
            drawMesh(mBox, tx = wx - side * 1.2f * s, ty = wy + 2.1f * s, tz = wz + 2.2f * s, sx = 0.24f * s, sy = 2.8f * s, sz = 0.24f * s, colorHex = 0xFF4A9A4A.toInt())
            drawMesh(mSphere, tx = wx - side * 1.2f * s, ty = wy + 1.8f * s, tz = wz + 2.2f * s, sx = 1.9f * s, sy = 0.35f * s, sz = 1.2f * s, colorHex = 0xFF4A9A4A.toInt())
        }
    }

    private fun drawTemplePortal(wx: Float, wy: Float, wz: Float, s: Float, rotY: Float) {
        val ry = rotY * 57.3f
        drawMesh(mTorusHalf, tx = wx, ty = wy + 2.5f * s, tz = wz, ry = ry, sx = 3.1f * s, sy = 3.4f * s, sz = 1.1f * s, colorHex = 0xFFE8C078.toInt())
        drawMesh(mTorusHalf, tx = wx, ty = wy + 2.5f * s, tz = wz, ry = ry, sx = 2.6f * s, sy = 2.9f * s, sz = 0.7f * s, colorHex = 0xFF58E0FF.toInt(), unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 2.4f * s, tz = wz, sx = 2.0f * s, sy = 2.6f * s, sz = 0.35f * s, colorHex = 0xFFC48CFF.toInt(), alpha = 0.85f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 2.4f * s, tz = wz, sx = 1.3f * s, sy = 1.7f * s, sz = 0.3f * s, colorHex = 0xFFE8F8FF.toInt(), alpha = 0.8f, unlit = true)
        drawMesh(mSphere, tx = wx, ty = wy + 2.4f * s, tz = wz, sx = 4.6f * s, sy = 4.8f * s, sz = 2.0f * s, colorHex = 0xFFC48CFF.toInt(), alpha = 0.18f, unlit = true)
        drawMesh(mBox, tx = wx, ty = wy + 0.2f * s, tz = wz, ry = ry, sx = 6.6f * s, sy = 0.4f * s, sz = 2.4f * s, colorHex = 0xFFD8C4A0.toInt())
    }
    private fun drawNewestLanes(sz: Float, laneW: Float, ti: Int) {
        val segIdx = Math.round(-sz / PhysicsConfig.SEG_LEN)
        val t = engine.t
        when (ti) {
            GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                // Glossy ice tiles with white snowflake motifs on the centre lane.
                for (lx in floatArrayOf(-laneW, 0f, laneW)) {
                    drawMesh(mBox, tx = lx, ty = 0.10f, tz = sz, sx = laneW - 0.5f, sy = 0.035f, sz = 2.4f, colorHex = 0xFF9FD8FF.toInt(), alpha = 0.35f, unlit = true)
                    drawMesh(mBox, tx = lx, ty = 0.105f, tz = sz + 2.2f, sx = laneW - 0.5f, sy = 0.03f, sz = 0.12f, colorHex = 0xFFD8F0FF.toInt(), alpha = 0.55f, unlit = true)
                }
                if (segIdx % 2 == 0) {
                    val sc = 0xFFE8F6FF.toInt()
                    drawMesh(mBox, tx = 0f, ty = 0.13f, tz = sz, sx = 0.16f, sy = 0.03f, sz = 2.1f, colorHex = sc, alpha = 0.8f, unlit = true)
                    drawMesh(mBox, tx = 0f, ty = 0.13f, tz = sz, ry = 60f, sx = 0.16f, sy = 0.03f, sz = 2.1f, colorHex = sc, alpha = 0.8f, unlit = true)
                    drawMesh(mBox, tx = 0f, ty = 0.13f, tz = sz, ry = 120f, sx = 0.16f, sy = 0.03f, sz = 2.1f, colorHex = sc, alpha = 0.8f, unlit = true)
                    drawMesh(mBox, tx = 0f, ty = 0.14f, tz = sz, ry = 45f, sx = 0.42f, sy = 0.03f, sz = 0.42f, colorHex = sc, alpha = 0.85f, unlit = true)
                }
                for (d in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = d * laneW * 0.5f, ty = 0.12f, tz = sz, sx = 0.12f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFD8F0FF.toInt(), alpha = 0.6f, unlit = true)
                }
            }
            GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                // Pastel pink, blue and purple tiles with white clouds and gold stars.
                val tileCols = intArrayOf(0xFFFF9EC8.toInt(), 0xFF8FD4FF.toInt(), 0xFFC7A6FF.toInt(), 0xFFFFB8DC.toInt())
                val lanes = floatArrayOf(-laneW, 0f, laneW)
                for (li in lanes.indices) {
                    val lx = lanes[li]
                    val col = tileCols[(segIdx + li) % tileCols.size]
                    drawMesh(mBox, tx = lx, ty = 0.105f, tz = sz, sx = laneW - 0.42f, sy = 0.04f, sz = 2.3f, colorHex = col, alpha = 0.78f, unlit = true)
                    drawMesh(mBox, tx = lx, ty = 0.11f, tz = sz, sx = laneW - 0.62f, sy = 0.035f, sz = 2.1f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.22f, unlit = true)
                    drawMesh(mBox, tx = lx, ty = 0.12f, tz = sz + 2.35f, sx = laneW - 0.42f, sy = 0.035f, sz = 0.12f, colorHex = 0xFFFFE08A.toInt(), alpha = 0.85f, unlit = true)
                }
                if (segIdx % 2 == 0) {
                    drawMesh(mSphere, tx = 0f, ty = 0.16f, tz = sz, sx = 1.25f, sy = 0.16f, sz = 0.85f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                    drawMesh(mSphere, tx = -0.35f, ty = 0.17f, tz = sz + 0.15f, sx = 0.75f, sy = 0.15f, sz = 0.65f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                    drawMesh(mSphere, tx = 0.35f, ty = 0.17f, tz = sz - 0.1f, sx = 0.75f, sy = 0.15f, sz = 0.65f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                } else {
                    drawMesh(mSphere, tx = 0f, ty = 0.16f, tz = sz, sx = 0.95f, sy = 0.14f, sz = 0.95f, colorHex = 0xFFFFE066.toInt(), unlit = true)
                }
            }
            GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                // Purple stone slabs with mossy seams and tiny pink flowers.
                for (lx in floatArrayOf(-laneW, 0f, laneW)) {
                    drawMesh(mBox, tx = lx, ty = 0.105f, tz = sz, sx = laneW - 0.5f, sy = 0.04f, sz = 2.2f, colorHex = 0xFF8A78B8.toInt(), alpha = 0.55f, unlit = true)
                    drawMesh(mBox, tx = lx + 0.35f, ty = 0.12f, tz = sz + 0.4f, sx = laneW * 0.5f, sy = 0.03f, sz = 0.10f, colorHex = 0xFF6A5A98.toInt(), alpha = 0.6f, unlit = true)
                }
                for (d in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = d * laneW * 0.5f, ty = 0.12f, tz = sz, sx = 0.18f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF4A8A4A.toInt(), alpha = 0.85f, unlit = true)
                    drawMesh(mBox, tx = d * (laneW * 1.5f - 0.25f), ty = 0.12f, tz = sz, sx = 0.22f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF3E7A44.toInt(), alpha = 0.8f, unlit = true)
                }
                if (segIdx % 2 == 0) {
                    drawMesh(mSphere, tx = -0.5f, ty = 0.16f, tz = sz + 0.6f, sx = 0.26f, sy = 0.14f, sz = 0.26f, colorHex = 0xFFFF8AD0.toInt(), unlit = true)
                    drawMesh(mSphere, tx = 0.55f, ty = 0.16f, tz = sz - 0.5f, sx = 0.22f, sy = 0.12f, sz = 0.22f, colorHex = 0xFFFFB0E0.toInt(), unlit = true)
                }
            }
            GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                // Iridescent gem mosaic: cyan-yellow centre lane, pink and purple side lanes.
                val gemCols = intArrayOf(0xFF5AE8E0.toInt(), 0xFFFFE066.toInt(), 0xFF6AD8FF.toInt(), 0xFF8FF0C8.toInt())
                for (k in 0 until 2) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.25f + k * PhysicsConfig.SEG_LEN * 0.5f
                    drawMesh(mBox, tx = 0f, ty = 0.105f, tz = zz, sx = laneW - 0.45f, sy = 0.04f, sz = 2.0f, colorHex = gemCols[(segIdx + k) % gemCols.size], alpha = 0.72f, unlit = true)
                    drawMesh(mBox, tx = 0f, ty = 0.115f, tz = zz, ry = 45f, sx = 1.05f, sy = 0.03f, sz = 1.05f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.28f, unlit = true)
                    for (d in intArrayOf(-1, 1)) {
                        drawMesh(mBox, tx = d * laneW, ty = 0.105f, tz = zz, sx = laneW - 0.45f, sy = 0.04f, sz = 2.0f, colorHex = if (d < 0) 0xFFFF7AD8.toInt() else 0xFFB07CFF.toInt(), alpha = 0.72f, unlit = true)
                        drawMesh(mBox, tx = d * laneW, ty = 0.115f, tz = zz, ry = 45f, sx = 0.95f, sy = 0.03f, sz = 0.95f, colorHex = 0xFFFFE8FF.toInt(), alpha = 0.26f, unlit = true)
                    }
                }
            }
            GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                // Lavender, pink and blue cloud tiles with golden stars and sparkles.
                val tileCols = intArrayOf(0xFFB8A0F0.toInt(), 0xFFFFA6D8.toInt(), 0xFF9FC8FF.toInt(), 0xFFD8B8FF.toInt())
                val lanes = floatArrayOf(-laneW, 0f, laneW)
                for (li in lanes.indices) {
                    val lx = lanes[li]
                    drawMesh(mBox, tx = lx, ty = 0.105f, tz = sz, sx = laneW - 0.42f, sy = 0.04f, sz = 2.3f, colorHex = tileCols[(segIdx + li) % tileCols.size], alpha = 0.72f, unlit = true)
                    drawMesh(mSphere, tx = lx, ty = 0.14f, tz = sz + 0.6f, sx = 1.2f, sy = 0.14f, sz = 0.8f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.35f, unlit = true)
                    drawMesh(mBox, tx = lx, ty = 0.12f, tz = sz + 2.35f, sx = laneW - 0.42f, sy = 0.035f, sz = 0.10f, colorHex = 0xFFFFE08A.toInt(), alpha = 0.75f, unlit = true)
                }
                if (segIdx % 2 == 0) {
                    drawMesh(mSphere, tx = 0f, ty = 0.16f, tz = sz, sx = 0.9f, sy = 0.14f, sz = 0.9f, colorHex = 0xFFFFE066.toInt(), unlit = true)
                    drawMesh(mSphere, tx = 0f, ty = 0.16f, tz = sz, sx = 1.8f, sy = 0.5f, sz = 1.8f, colorHex = 0xFFFFE066.toInt(), alpha = 0.22f, unlit = true)
                } else {
                    drawMesh(mSphere, tx = 0f, ty = 0.16f, tz = sz, sx = 1.25f, sy = 0.14f, sz = 0.85f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.8f, unlit = true)
                }
            }
            GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> {
                // Warm stone tiles with gold diamond rune inlays and cyan centre gems.
                for (lx in floatArrayOf(-laneW, 0f, laneW)) {
                    drawMesh(mBox, tx = lx, ty = 0.105f, tz = sz, sx = laneW - 0.5f, sy = 0.04f, sz = 2.3f, colorHex = 0xFFD8C4A0.toInt(), alpha = 0.72f, unlit = true)
                    drawMesh(mBox, tx = lx, ty = 0.12f, tz = sz + 2.35f, sx = laneW - 0.5f, sy = 0.035f, sz = 0.12f, colorHex = 0xFFE8C078.toInt(), alpha = 0.9f, unlit = true)
                }
                if (segIdx % 2 == 0) {
                    drawMesh(mBox, tx = 0f, ty = 0.14f, tz = sz, ry = 45f, sx = 1.25f, sy = 0.03f, sz = 1.25f, colorHex = 0xFFE8C078.toInt(), unlit = true)
                    drawMesh(mBox, tx = 0f, ty = 0.15f, tz = sz, ry = 45f, sx = 0.72f, sy = 0.03f, sz = 0.72f, colorHex = 0xFF58E0FF.toInt(), unlit = true)
                    drawMesh(mSphere, tx = 0f, ty = 0.18f, tz = sz, sx = 1.5f, sy = 0.3f, sz = 1.5f, colorHex = 0xFF58E0FF.toInt(), alpha = 0.22f, unlit = true)
                } else {
                    drawMesh(mBox, tx = 0f, ty = 0.14f, tz = sz, ry = 45f, sx = 0.95f, sy = 0.03f, sz = 0.95f, colorHex = 0xFFE8C078.toInt(), unlit = true)
                    drawMesh(mBox, tx = 0f, ty = 0.15f, tz = sz, ry = 45f, sx = 0.48f, sy = 0.03f, sz = 0.48f, colorHex = 0xFFFFF0B0.toInt(), unlit = true)
                }
            }
        }
    }

    private fun drawNewestDivider(sz: Float, laneW: Float, ti: Int) {
        for (d in intArrayOf(-1, 1)) {
            val bx = d * laneW * 0.5f
            when (ti) {
                GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                    drawMesh(mBox, tx = bx, ty = 0.12f, tz = sz, sx = 0.26f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF6AC8FF.toInt(), unlit = true)
                    drawMesh(mBox, tx = bx, ty = 0.11f, tz = sz, sx = 0.72f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF6AC8FF.toInt(), alpha = 0.30f, unlit = true)
                }
                GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                    drawMesh(mBox, tx = bx, ty = 0.12f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFD166.toInt(), unlit = true)
                    for (k in 0 until 3) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 3f) * (k + 0.5f)
                        drawMesh(mSphere, tx = bx, ty = 0.20f, tz = zz, sx = 0.34f, sy = 0.26f, sz = 0.34f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                    }
                }
                GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                    drawMesh(mBox, tx = bx, ty = 0.12f, tz = sz, sx = 0.26f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF4A8A4A.toInt(), unlit = true)
                    drawMesh(mBox, tx = bx, ty = 0.11f, tz = sz, sx = 0.68f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF8CFF9E.toInt(), alpha = 0.22f, unlit = true)
                    for (k in 0 until 2) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.25f + k * PhysicsConfig.SEG_LEN * 0.5f
                        drawMesh(mSphere, tx = bx, ty = 0.20f, tz = zz, sx = 0.24f, sy = 0.22f, sz = 0.24f, colorHex = 0xFFB07CFF.toInt(), unlit = true)
                    }
                }
                GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                    drawMesh(mBox, tx = bx, ty = 0.12f, tz = sz, sx = 0.26f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = if (d < 0) 0xFFFF7AD8.toInt() else 0xFFB07CFF.toInt(), unlit = true)
                    drawMesh(mBox, tx = bx, ty = 0.11f, tz = sz, sx = 0.72f, sy = 0.04f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.32f, unlit = true)
                }
                GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                    drawMesh(mBox, tx = bx, ty = 0.12f, tz = sz, sx = 0.24f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFE08A.toInt(), unlit = true)
                    for (k in 0 until 3) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 3f) * (k + 0.5f)
                        drawMesh(mSphere, tx = bx, ty = 0.20f, tz = zz, sx = 0.30f, sy = 0.30f, sz = 0.30f, colorHex = 0xFFFFF3B0.toInt(), unlit = true)
                    }
                }
                GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> {
                    drawMesh(mBox, tx = bx, ty = 0.12f, tz = sz, sx = 0.28f, sy = 0.08f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFE8C078.toInt(), unlit = true)
                    for (k in 0 until 3) {
                        val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 3f) * (k + 0.5f)
                        drawMesh(mBox, tx = bx, ty = 0.17f, tz = zz, ry = 45f, sx = 0.30f, sy = 0.04f, sz = 0.30f, colorHex = 0xFF58E0FF.toInt(), unlit = true)
                    }
                }
            }
        }
    }

    private fun drawNewestRail(s: Int, halfW: Float, sz: Float, ti: Int, glowCol: Int) {
        val px = s * (halfW + 0.55f)
        when (ti) {
            GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                // Snow-topped stone rail with glowing ice-blue crystal posts.
                drawMesh(mBox, tx = px, ty = 0.55f, tz = sz, sx = 0.55f, sy = 0.85f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFB8D0F0.toInt())
                drawMesh(mBox, tx = px, ty = 1.02f, tz = sz, sx = 0.70f, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFF2F8FF.toInt())
                drawMesh(mBox, tx = s * (halfW + 0.18f), ty = 0.62f, tz = sz, sx = 0.16f, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF6AC8FF.toInt(), unlit = true)
                for (k in 0 until 2) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.25f + k * PhysicsConfig.SEG_LEN * 0.5f
                    drawMesh(mCrystal, tx = px, ty = 1.55f, tz = zz, sx = 0.34f, sy = 0.72f, sz = 0.34f, colorHex = 0xFF7AD8FF.toInt())
                    drawMesh(mSphere, tx = px, ty = 1.55f, tz = zz, sx = 1.1f, sy = 1.1f, sz = 1.1f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.22f, unlit = true)
                }
            }
            GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                // Gold rail with white cloud puffs and gold posts with blue crystal tops.
                drawMesh(mBox, tx = px, ty = 0.55f, tz = sz, sx = 0.22f, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFD166.toInt())
                drawMesh(mBox, tx = px, ty = 0.42f, tz = sz, sx = 0.42f, sy = 0.10f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFE8A8.toInt(), alpha = 0.6f, unlit = true)
                for (k in 0 until 3) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 3f) * (k + 0.5f)
                    drawMesh(mSphere, tx = px - s * 0.15f, ty = 0.72f, tz = zz, sx = 0.95f, sy = 0.62f, sz = 0.95f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                }
                val zPost = sz - PhysicsConfig.SEG_LEN * 0.5f + (if (Math.round(-sz / PhysicsConfig.SEG_LEN) % 2 == 0) 0.4f else 3.6f)
                drawMesh(mCylinder, tx = px, ty = 1.15f, tz = zPost, sx = 0.42f, sy = 2.3f, sz = 0.42f, colorHex = 0xFFFFF4E0.toInt())
                drawMesh(mCylinder, tx = px, ty = 2.25f, tz = zPost, sx = 0.58f, sy = 0.22f, sz = 0.58f, colorHex = 0xFFFFD166.toInt())
                drawMesh(mCrystal, tx = px, ty = 2.72f, tz = zPost, sx = 0.42f, sy = 0.55f, sz = 0.42f, colorHex = 0xFF3AA8FF.toInt())
                drawMesh(mSphere, tx = px, ty = 2.72f, tz = zPost, sx = 1.2f, sy = 1.2f, sz = 1.2f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.22f, unlit = true)
            }
            GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                // Wooden posts with rope rails and hanging warm lanterns.
                drawMesh(mCylinder, tx = px, ty = 0.62f, tz = sz, rx = 90f, sx = 0.16f, sy = PhysicsConfig.SEG_LEN, sz = 0.16f, colorHex = 0xFFB08A5A.toInt())
                drawMesh(mCylinder, tx = px, ty = 0.36f, tz = sz, rx = 90f, sx = 0.12f, sy = PhysicsConfig.SEG_LEN, sz = 0.12f, colorHex = 0xFF8A6A44.toInt())
                for (k in 0 until 2) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.25f + k * PhysicsConfig.SEG_LEN * 0.5f
                    drawMesh(mCylinder, tx = px, ty = 0.9f, tz = zz, sx = 0.34f, sy = 1.8f, sz = 0.34f, colorHex = 0xFF6A4A2E.toInt())
                    drawMesh(mSphere, tx = px, ty = 1.85f, tz = zz, sx = 0.42f, sy = 0.34f, sz = 0.42f, colorHex = 0xFF3E9A4E.toInt())
                    if (k == 0) {
                        drawMesh(mBox, tx = px - s * 0.25f, ty = 1.45f, tz = zz, sx = 0.34f, sy = 0.46f, sz = 0.34f, colorHex = 0xFFFFC860.toInt(), unlit = true)
                        drawMesh(mSphere, tx = px - s * 0.25f, ty = 1.45f, tz = zz, sx = 1.3f, sy = 1.3f, sz = 1.3f, colorHex = 0xFFFFB84A.toInt(), alpha = 0.24f, unlit = true)
                    }
                }
            }
            GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                // Crystal fence: blue crystal posts with glowing cyan bars.
                drawMesh(mBox, tx = px, ty = 0.42f, tz = sz, sx = 0.30f, sy = 0.22f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.85f, unlit = true)
                drawMesh(mBox, tx = px, ty = 0.40f, tz = sz, sx = 0.62f, sy = 0.10f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.28f, unlit = true)
                for (k in 0 until 2) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.25f + k * PhysicsConfig.SEG_LEN * 0.5f
                    drawMesh(mBox, tx = px, ty = 0.10f, tz = zz, sx = 0.62f, sy = 0.20f, sz = 0.62f, colorHex = 0xFF3A3A5A.toInt())
                    drawMesh(mCrystal, tx = px, ty = 1.05f, tz = zz, sx = 0.40f, sy = 0.95f, sz = 0.40f, colorHex = if (k == 0) 0xFF5AC8FF.toInt() else 0xFFB07CFF.toInt())
                    drawMesh(mSphere, tx = px, ty = 1.05f, tz = zz, sx = 1.3f, sy = 1.3f, sz = 1.3f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.22f, unlit = true)
                }
            }
            GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                // Gold rail with cloud puffs and posts topped by glowing stars.
                drawMesh(mBox, tx = px, ty = 0.55f, tz = sz, sx = 0.22f, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFE8C070.toInt())
                drawMesh(mBox, tx = px, ty = 0.42f, tz = sz, sx = 0.42f, sy = 0.10f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFE08A.toInt(), alpha = 0.55f, unlit = true)
                for (k in 0 until 3) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 3f) * (k + 0.5f)
                    drawMesh(mSphere, tx = px - s * 0.15f, ty = 0.72f, tz = zz, sx = 0.95f, sy = 0.62f, sz = 0.95f, colorHex = 0xFFF2E8FF.toInt(), unlit = true)
                }
                val zPost = sz - PhysicsConfig.SEG_LEN * 0.5f + (if (Math.round(-sz / PhysicsConfig.SEG_LEN) % 2 == 0) 0.4f else 3.6f)
                drawMesh(mCylinder, tx = px, ty = 1.15f, tz = zPost, sx = 0.40f, sy = 2.3f, sz = 0.40f, colorHex = 0xFFD8B47A.toInt())
                drawMesh(mCylinder, tx = px, ty = 2.25f, tz = zPost, sx = 0.56f, sy = 0.22f, sz = 0.56f, colorHex = 0xFFFFE08A.toInt())
                drawMesh(mSphere, tx = px, ty = 2.85f, tz = zPost, sx = 0.95f, sy = 0.95f, sz = 0.42f, colorHex = 0xFFFFE066.toInt(), unlit = true)
                drawMesh(mSphere, tx = px, ty = 2.85f, tz = zPost, sx = 2.0f, sy = 2.0f, sz = 1.2f, colorHex = 0xFFFFE066.toInt(), alpha = 0.26f, unlit = true)
            }
            GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> {
                // Gold-trimmed stone rail with glowing cyan rune panels and gold posts.
                drawMesh(mBox, tx = px, ty = 0.55f, tz = sz, sx = 0.55f, sy = 0.85f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFB8A88A.toInt())
                drawMesh(mBox, tx = px, ty = 1.02f, tz = sz, sx = 0.70f, sy = 0.16f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFE8C078.toInt())
                drawMesh(mBox, tx = s * (halfW + 0.18f), ty = 0.62f, tz = sz, sx = 0.16f, sy = 0.18f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF58E0FF.toInt(), unlit = true)
                for (k in 0 until 2) {
                    val zz = sz - PhysicsConfig.SEG_LEN * 0.25f + k * PhysicsConfig.SEG_LEN * 0.5f
                    drawMesh(mBox, tx = px, ty = 1.45f, tz = zz, sx = 0.62f, sy = 0.62f, sz = 0.62f, colorHex = 0xFFC8B494.toInt())
                    drawMesh(mBox, tx = px, ty = 1.45f, tz = zz, ry = 45f, sx = 0.38f, sy = 0.38f, sz = 0.68f, colorHex = 0xFF58E0FF.toInt(), unlit = true)
                    drawMesh(mSphere, tx = px, ty = 1.45f, tz = zz, sx = 1.3f, sy = 1.3f, sz = 1.3f, colorHex = 0xFF58E0FF.toInt(), alpha = 0.22f, unlit = true)
                }
            }
        }
    }

    private fun drawNewestGround(sz: Float, ti: Int) {
        when (ti) {
            GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFF2A5A9A.toInt(), unlit = true)
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = s * 10.2f, ty = 0.0f, tz = sz, sx = 2.2f, sy = 0.22f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFE0EEFF.toInt(), unlit = true)
                    drawMesh(mBox, tx = s * 16.5f, ty = -0.04f, tz = sz, sx = 8.0f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF4A8FD8.toInt(), unlit = true)
                }
            }
            GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFBFE4FF.toInt(), unlit = true)
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = s * 10.4f, ty = 0.0f, tz = sz, sx = 2.0f, sy = 0.20f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                    drawMesh(mBox, tx = s * 15.5f, ty = -0.04f, tz = sz, sx = 7.0f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF9FD8FF.toInt(), unlit = true)
                    drawMesh(mSphere, tx = s * 12.5f, ty = 0.3f, tz = sz, sx = 3.2f, sy = 1.2f, sz = PhysicsConfig.SEG_LEN * 0.9f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.85f, unlit = true)
                }
            }
            GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFF1E4A40.toInt(), unlit = true)
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = s * 10.4f, ty = 0.0f, tz = sz, sx = 2.0f, sy = 0.20f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF3E7A44.toInt(), unlit = true)
                    drawMesh(mBox, tx = s * 16.0f, ty = -0.04f, tz = sz, sx = 7.0f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF2A8A9A.toInt(), unlit = true)
                }
            }
            GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFC8ECFF.toInt(), unlit = true)
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = s * 10.4f, ty = 0.0f, tz = sz, sx = 2.0f, sy = 0.20f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF8FE8A8.toInt(), unlit = true)
                    drawMesh(mBox, tx = s * 16.0f, ty = -0.04f, tz = sz, sx = 7.0f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFF7AD8FF.toInt(), unlit = true)
                }
            }
            GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFF5A4A9A.toInt(), unlit = true)
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = s * 10.4f, ty = 0.0f, tz = sz, sx = 2.2f, sy = 0.22f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFF2E8FF.toInt(), unlit = true)
                    drawMesh(mSphere, tx = s * 13.5f, ty = 0.3f, tz = sz, sx = 4.0f, sy = 1.4f, sz = PhysicsConfig.SEG_LEN * 0.9f, colorHex = 0xFFE8DCFF.toInt(), alpha = 0.85f, unlit = true)
                }
            }
            GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> {
                drawMesh(mPlane, tx = 0f, ty = -0.07f, tz = sz, rx = -90f, sx = 160f, sy = PhysicsConfig.SEG_LEN, sz = 1f, colorHex = 0xFFFFE4C0.toInt(), unlit = true)
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mBox, tx = s * 10.4f, ty = 0.0f, tz = sz, sx = 2.0f, sy = 0.20f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFD8C4A0.toInt(), unlit = true)
                    drawMesh(mBox, tx = s * 10.4f, ty = 0.14f, tz = sz, sx = 0.35f, sy = 0.10f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFE8C078.toInt(), unlit = true)
                    drawMesh(mBox, tx = s * 16.0f, ty = -0.04f, tz = sz, sx = 7.0f, sy = 0.05f, sz = PhysicsConfig.SEG_LEN, colorHex = 0xFFE8D0A8.toInt(), unlit = true)
                }
            }
        }
    }
    private fun drawNewestObstacle(o: ObstacleObj, wx: Float, wz: Float) {
        val ti = engine.activeThemeIndex
        val ry = o.rotY * 57.3f
        when (o.kind) {
            ObstacleKind.BAR -> {
                // Overhead gate that spans the lane.
                when (ti) {
                    GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCrystal, tx = wx + s * 1.25f, ty = 1.15f, tz = wz, sx = 0.42f, sy = 1.25f, sz = 0.42f, colorHex = 0xFF6AC8FF.toInt())
                            drawMesh(mBox, tx = wx + s * 1.25f, ty = 0.08f, tz = wz, sx = 0.62f, sy = 0.16f, sz = 0.62f, colorHex = 0xFF3A4A6A.toInt())
                        }
                        drawMesh(mBox, tx = wx, ty = 2.05f, tz = wz, sx = 3.0f, sy = 0.36f, sz = 0.42f, colorHex = 0xFF9FE0FF.toInt(), alpha = 0.9f, unlit = true)
                        drawMesh(mBox, tx = wx, ty = 2.05f, tz = wz, sx = 0.9f, sy = 0.9f, sz = 0.46f, ry = 45f, colorHex = 0xFFE8F6FF.toInt(), unlit = true)
                        for (k in -2..2) {
                            drawMesh(mCone, tx = wx + k * 0.55f, ty = 1.72f, tz = wz, rz = 180f, sx = 0.16f, sy = 0.55f, sz = 0.16f, colorHex = 0xFFE0F4FF.toInt(), unlit = true)
                        }
                        drawMesh(mSphere, tx = wx, ty = 2.05f, tz = wz, sx = 3.6f, sy = 1.4f, sz = 1.4f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.20f, unlit = true)
                    }
                    GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                        val cols = intArrayOf(0xFFFF7AB8.toInt(), 0xFFFFD84D.toInt(), 0xFF6FE0C8.toInt(), 0xFF8FC8FF.toInt())
                        for (k in 0 until 4) {
                            val r = 1.55f - k * 0.16f
                            drawMesh(mTorusHalf, tx = wx, ty = 0.6f, tz = wz + k * 0.05f, ry = ry, sx = r, sy = r * 1.15f, sz = 0.42f, colorHex = cols[k], unlit = true)
                        }
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mSphere, tx = wx + s * 1.55f, ty = 0.55f, tz = wz, sx = 1.0f, sy = 0.75f, sz = 0.9f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                            drawMesh(mCylinder, tx = wx + s * 1.55f, ty = 1.05f, tz = wz, sx = 0.34f, sy = 1.2f, sz = 0.34f, colorHex = 0xFFFFE6B0.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.55f, ty = 1.85f, tz = wz, sx = 0.55f, sy = 0.55f, sz = 0.24f, colorHex = 0xFFFFD84D.toInt(), unlit = true)
                        }
                    }
                    GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCylinder, tx = wx + s * 1.25f, ty = 1.0f, tz = wz, sx = 0.38f, sy = 2.0f, sz = 0.38f, colorHex = 0xFF6A4A2E.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.25f, ty = 2.0f, tz = wz, sx = 0.62f, sy = 0.42f, sz = 0.62f, colorHex = 0xFF3E9A4E.toInt())
                        }
                        drawMesh(mCylinder, tx = wx, ty = 2.05f, tz = wz, rz = 90f, sx = 0.36f, sy = 3.0f, sz = 0.36f, colorHex = 0xFF7A4E2E.toInt())
                        for (k in -1..1) {
                            drawMesh(mSphere, tx = wx + k * 0.85f, ty = 1.75f, tz = wz, sx = 0.55f, sy = 0.35f, sz = 0.5f, colorHex = 0xFF3E9A4E.toInt())
                            drawMesh(mSphere, tx = wx + k * 0.85f, ty = 1.55f, tz = wz, sx = 0.28f, sy = 0.28f, sz = 0.28f, colorHex = 0xFFB07CFF.toInt(), unlit = true)
                        }
                    }
                    GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mBox, tx = wx + s * 1.25f, ty = 0.08f, tz = wz, sx = 0.62f, sy = 0.16f, sz = 0.62f, colorHex = 0xFF3A3A5A.toInt())
                            drawMesh(mCrystal, tx = wx + s * 1.25f, ty = 1.15f, tz = wz, sx = 0.42f, sy = 1.25f, sz = 0.42f, colorHex = if (s < 0) 0xFF5AC8FF.toInt() else 0xFFB07CFF.toInt())
                        }
                        drawMesh(mBox, tx = wx, ty = 2.05f, tz = wz, sx = 3.0f, sy = 0.36f, sz = 0.42f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.9f, unlit = true)
                        drawMesh(mBox, tx = wx, ty = 2.05f, tz = wz, sx = 0.9f, sy = 0.9f, sz = 0.46f, ry = 45f, colorHex = 0xFFFF9EE0.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 2.05f, tz = wz, sx = 3.6f, sy = 1.4f, sz = 1.4f, colorHex = 0xFFFF9EE0.toInt(), alpha = 0.20f, unlit = true)
                    }
                    GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCylinder, tx = wx + s * 1.25f, ty = 1.0f, tz = wz, sx = 0.38f, sy = 2.0f, sz = 0.38f, colorHex = 0xFFD8B47A.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.25f, ty = 2.15f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.28f, colorHex = 0xFFFFE066.toInt(), unlit = true)
                            drawMesh(mSphere, tx = wx + s * 1.25f, ty = 0.25f, tz = wz, sx = 0.9f, sy = 0.55f, sz = 0.9f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        }
                        drawMesh(mBox, tx = wx, ty = 1.65f, tz = wz, sx = 2.1f, sy = 0.85f, sz = 0.22f, colorHex = 0xFF8FB8FF.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 1.65f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.28f, colorHex = 0xFFFFF3B0.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx + 0.16f, ty = 1.68f, tz = wz - 0.14f, sx = 0.52f, sy = 0.52f, sz = 0.24f, colorHex = 0xFF8FB8FF.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 1.65f, tz = wz, sx = 2.8f, sy = 1.6f, sz = 1.2f, colorHex = 0xFFFFE066.toInt(), alpha = 0.18f, unlit = true)
                    }
                    else -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mBox, tx = wx + s * 1.25f, ty = 1.0f, tz = wz, sx = 0.62f, sy = 2.0f, sz = 0.62f, colorHex = 0xFFC8B494.toInt())
                            drawMesh(mBox, tx = wx + s * 1.25f, ty = 2.05f, tz = wz, sx = 0.78f, sy = 0.20f, sz = 0.78f, colorHex = 0xFFE8C078.toInt())
                        }
                        drawMesh(mBox, tx = wx, ty = 2.25f, tz = wz, sx = 3.0f, sy = 0.40f, sz = 0.55f, colorHex = 0xFFD8C4A0.toInt())
                        drawMesh(mBox, tx = wx, ty = 2.25f, tz = wz, sx = 3.1f, sy = 0.12f, sz = 0.62f, colorHex = 0xFFE8C078.toInt())
                        drawMesh(mBox, tx = wx, ty = 2.25f, tz = wz, ry = 45f, sx = 0.62f, sy = 0.62f, sz = 0.62f, colorHex = 0xFF58E0FF.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 2.25f, tz = wz, sx = 2.4f, sy = 1.4f, sz = 1.4f, colorHex = 0xFF58E0FF.toInt(), alpha = 0.22f, unlit = true)
                    }
                }
            }
            ObstacleKind.FENCE -> {
                // Low hurdle to jump over.
                when (ti) {
                    GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCrystal, tx = wx + s * 1.05f, ty = 0.55f, tz = wz, sx = 0.34f, sy = 0.62f, sz = 0.34f, colorHex = 0xFF7AD8FF.toInt())
                        }
                        drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, sx = 2.4f, sy = 0.26f, sz = 0.30f, colorHex = 0xFF9FE0FF.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.82f, tz = wz, sx = 2.5f, sy = 0.12f, sz = 0.42f, colorHex = 0xFFF2F8FF.toInt())
                    }
                    GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                        for (k in -2..2) {
                            drawMesh(mSphere, tx = wx + k * 0.55f, ty = 0.55f, tz = wz, sx = 0.95f, sy = 0.72f, sz = 0.9f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        }
                        drawMesh(mSphere, tx = wx, ty = 0.95f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.24f, colorHex = 0xFFFFD84D.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 0.6f, tz = wz, sx = 3.2f, sy = 1.4f, sz = 1.6f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.20f, unlit = true)
                    }
                    GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                        drawMesh(mCylinder, tx = wx, ty = 0.55f, tz = wz, rz = 90f, sx = 0.42f, sy = 2.6f, sz = 0.42f, colorHex = 0xFF7A4E2E.toInt())
                        drawMesh(mCylinder, tx = wx, ty = 0.55f, tz = wz, rz = 90f, sx = 0.34f, sy = 2.62f, sz = 0.34f, colorHex = 0xFFB07A4A.toInt(), alpha = 0.55f)
                        for (k in -1..1) {
                            drawMesh(mSphere, tx = wx + k * 0.8f, ty = 0.95f, tz = wz, sx = 0.62f, sy = 0.30f, sz = 0.55f, colorHex = 0xFF3E9A4E.toInt())
                        }
                        drawMesh(mSphere, tx = wx + 0.3f, ty = 1.05f, tz = wz, sx = 0.26f, sy = 0.20f, sz = 0.26f, colorHex = 0xFFFF8AD0.toInt(), unlit = true)
                    }
                    GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCrystal, tx = wx + s * 1.05f, ty = 0.55f, tz = wz, sx = 0.34f, sy = 0.62f, sz = 0.34f, colorHex = if (s < 0) 0xFF5AC8FF.toInt() else 0xFFB07CFF.toInt())
                        }
                        drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, sx = 2.4f, sy = 0.26f, sz = 0.30f, colorHex = 0xFFFF9EE0.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, ry = 45f, sx = 0.55f, sy = 0.55f, sz = 0.36f, colorHex = 0xFF7AD8FF.toInt(), unlit = true)
                    }
                    GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                        for (k in -2..2) {
                            drawMesh(mSphere, tx = wx + k * 0.55f, ty = 0.55f, tz = wz, sx = 0.95f, sy = 0.72f, sz = 0.9f, colorHex = if (k % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFE8DCFF.toInt(), unlit = true)
                        }
                        drawMesh(mSphere, tx = wx, ty = 0.95f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.24f, colorHex = 0xFFFFE066.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 0.6f, tz = wz, sx = 3.2f, sy = 1.4f, sz = 1.6f, colorHex = 0xFFFFE066.toInt(), alpha = 0.18f, unlit = true)
                    }
                    else -> {
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mBox, tx = wx + s * 1.05f, ty = 0.55f, tz = wz, sx = 0.42f, sy = 1.1f, sz = 0.42f, colorHex = 0xFFC8B494.toInt())
                            drawMesh(mBox, tx = wx + s * 1.05f, ty = 1.15f, tz = wz, sx = 0.56f, sy = 0.16f, sz = 0.56f, colorHex = 0xFFE8C078.toInt())
                        }
                        drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, sx = 2.4f, sy = 0.62f, sz = 0.42f, colorHex = 0xFFB8A88A.toInt())
                        drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, sx = 2.5f, sy = 0.12f, sz = 0.48f, colorHex = 0xFFE8C078.toInt())
                        drawMesh(mBox, tx = wx, ty = 0.62f, tz = wz, ry = 45f, sx = 0.42f, sy = 0.42f, sz = 0.48f, colorHex = 0xFF58E0FF.toInt(), unlit = true)
                    }
                }
            }
            ObstacleKind.MACARON -> {
                // Floating crystal cluster in the lane.
                val cols = when (ti) {
                    GameCatalog.FROST_GROTTO_THEME_INDEX -> intArrayOf(0xFFB07CFF.toInt(), 0xFF7AD8FF.toInt(), 0xFFE0A6FF.toInt())
                    GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> intArrayOf(0xFFB07CFF.toInt(), 0xFF7AD8FF.toInt(), 0xFFFF9EE0.toInt())
                    GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> intArrayOf(0xFFB07CFF.toInt(), 0xFFFF6AC8.toInt(), 0xFF7A58FF.toInt())
                    GameCatalog.RAINBOW_FALLS_THEME_INDEX -> intArrayOf(0xFFFF6AC8.toInt(), 0xFF5AC8FF.toInt(), 0xFFB07CFF.toInt())
                    GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> intArrayOf(0xFFFF8AD8.toInt(), 0xFFB07CFF.toInt(), 0xFF9FC8FF.toInt())
                    else -> intArrayOf(0xFFB07CFF.toInt(), 0xFFE08AFF.toInt(), 0xFF7AD8FF.toInt())
                }
                drawMesh(mBox, tx = wx, ty = 0.12f, tz = wz, sx = 1.6f, sy = 0.18f, sz = 0.9f, colorHex = if (ti == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX) 0xFFE8C078.toInt() else 0xFF4A4A6A.toInt())
                drawMesh(mCrystal, tx = wx, ty = 1.05f, tz = wz, sx = 0.62f, sy = 1.05f, sz = 0.62f, colorHex = cols[0])
                drawMesh(mCrystal, tx = wx + 0.42f, ty = 0.72f, tz = wz + 0.15f, rz = -20f, sx = 0.36f, sy = 0.62f, sz = 0.36f, colorHex = cols[1])
                drawMesh(mCrystal, tx = wx - 0.42f, ty = 0.68f, tz = wz + 0.15f, rz = 22f, sx = 0.34f, sy = 0.58f, sz = 0.34f, colorHex = cols[2])
                drawMesh(mSphere, tx = wx, ty = 1.0f, tz = wz, sx = 2.0f, sy = 2.0f, sz = 1.6f, colorHex = cols[0], alpha = 0.22f, unlit = true)
            }
            ObstacleKind.CARAMEL_CUBE -> {
                // Lane block: ice cube, log, cloud cushion, crystal block or rune block.
                when (ti) {
                    GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                        drawMesh(mBox, tx = wx, ty = 0.92f, tz = wz, sx = 1.9f, sy = 1.75f, sz = 1.7f, colorHex = 0xFF8FD8FF.toInt(), alpha = 0.85f)
                        drawMesh(mBox, tx = wx, ty = 0.92f, tz = wz, sx = 1.6f, sy = 1.45f, sz = 1.4f, colorHex = 0xFFD8F4FF.toInt(), alpha = 0.45f, unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz - 0.88f, sx = 0.16f, sy = 1.0f, sz = 0.08f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz - 0.88f, ry = 60f, sx = 0.16f, sy = 1.0f, sz = 0.08f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz - 0.88f, ry = 120f, sx = 0.16f, sy = 1.0f, sz = 0.08f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 1.85f, tz = wz, sx = 2.0f, sy = 0.16f, sz = 1.8f, colorHex = 0xFFF2F8FF.toInt())
                    }
                    GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                        drawMesh(mBox, tx = wx, ty = 0.85f, tz = wz, sx = 1.8f, sy = 1.6f, sz = 1.6f, colorHex = 0xFFFFE6F2.toInt())
                        for (k in 0 until 4) {
                            drawMesh(mSphere, tx = wx + (k - 1.5f) * 0.45f, ty = 1.72f, tz = wz, sx = 0.9f, sy = 0.62f, sz = 0.9f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        }
                        drawMesh(mSphere, tx = wx, ty = 0.95f, tz = wz - 0.84f, sx = 0.72f, sy = 0.72f, sz = 0.22f, colorHex = 0xFFFFD84D.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.12f, tz = wz, sx = 2.0f, sy = 0.18f, sz = 1.8f, colorHex = 0xFFFFD166.toInt())
                    }
                    GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                        drawMesh(mCylinder, tx = wx, ty = 0.72f, tz = wz, rz = 90f, sx = 0.78f, sy = 2.1f, sz = 0.78f, colorHex = 0xFF7A4E2E.toInt())
                        drawMesh(mCylinder, tx = wx, ty = 0.72f, tz = wz, rz = 90f, sx = 0.66f, sy = 2.12f, sz = 0.66f, colorHex = 0xFFB07A4A.toInt(), alpha = 0.55f)
                        for (k in 0 until 4) {
                            val ox = (k - 1.5f) * 0.48f
                            drawMesh(mSphere, tx = wx + ox, ty = 1.42f, tz = wz, sx = 0.72f, sy = 0.32f, sz = 0.62f, colorHex = 0xFF3E9A4E.toInt())
                            if (k % 2 == 0) drawMesh(mSphere, tx = wx + ox + 0.15f, ty = 1.58f, tz = wz - 0.2f, sx = 0.24f, sy = 0.18f, sz = 0.24f, colorHex = 0xFFFF8AD0.toInt(), unlit = true)
                        }
                    }
                    GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                        drawMesh(mBox, tx = wx, ty = 0.85f, tz = wz, sx = 1.85f, sy = 1.65f, sz = 1.65f, colorHex = 0xFFB8A6E8.toInt(), alpha = 0.9f)
                        drawMesh(mBox, tx = wx, ty = 0.85f, tz = wz, sx = 1.95f, sy = 0.16f, sz = 1.75f, colorHex = 0xFF5AC8FF.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.85f, tz = wz - 0.86f, ry = 45f, sx = 0.95f, sy = 0.95f, sz = 0.14f, colorHex = 0xFF7AD8FF.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.85f, tz = wz - 0.92f, ry = 45f, sx = 0.55f, sy = 0.55f, sz = 0.14f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 0.9f, tz = wz, sx = 2.4f, sy = 2.2f, sz = 2.0f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.18f, unlit = true)
                    }
                    GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                        drawMesh(mBox, tx = wx, ty = 0.82f, tz = wz, sx = 1.8f, sy = 1.55f, sz = 1.6f, colorHex = 0xFFE8DCFF.toInt())
                        for (k in 0 until 4) {
                            drawMesh(mSphere, tx = wx + (k - 1.5f) * 0.45f, ty = 1.66f, tz = wz, sx = 0.9f, sy = 0.62f, sz = 0.9f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                        }
                        drawMesh(mSphere, tx = wx, ty = 0.95f, tz = wz - 0.84f, sx = 0.68f, sy = 0.68f, sz = 0.22f, colorHex = 0xFFFFE066.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.12f, tz = wz, sx = 2.0f, sy = 0.18f, sz = 1.8f, colorHex = 0xFFE8C070.toInt())
                    }
                    else -> {
                        drawMesh(mBox, tx = wx, ty = 0.9f, tz = wz, sx = 1.9f, sy = 1.75f, sz = 1.7f, colorHex = 0xFFB8A88A.toInt())
                        drawMesh(mBox, tx = wx, ty = 1.78f, tz = wz, sx = 2.05f, sy = 0.20f, sz = 1.85f, colorHex = 0xFFE8C078.toInt())
                        drawMesh(mBox, tx = wx, ty = 0.1f, tz = wz, sx = 2.1f, sy = 0.22f, sz = 1.9f, colorHex = 0xFF9A8A6A.toInt())
                        drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz - 0.88f, ry = 45f, sx = 0.95f, sy = 0.95f, sz = 0.14f, colorHex = 0xFF58E0FF.toInt(), unlit = true)
                        drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz - 0.94f, ry = 45f, sx = 0.52f, sy = 0.52f, sz = 0.14f, colorHex = 0xFFB8F6FF.toInt(), unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 0.95f, tz = wz, sx = 2.4f, sy = 2.2f, sz = 2.0f, colorHex = 0xFF58E0FF.toInt(), alpha = 0.18f, unlit = true)
                    }
                }
            }
            ObstacleKind.JAWBREAKER -> {
                // Round themed orb on the track.
                val col = when (ti) {
                    GameCatalog.FROST_GROTTO_THEME_INDEX -> 0xFF9FE8FF.toInt()
                    GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> 0xFFFFD84D.toInt()
                    GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> 0xFFB07CFF.toInt()
                    GameCatalog.RAINBOW_FALLS_THEME_INDEX -> 0xFFFF7AD8.toInt()
                    GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> 0xFFFFE066.toInt()
                    else -> 0xFF58E0FF.toInt()
                }
                drawMesh(mSphere, tx = wx, ty = 0.75f, tz = wz, sx = 1.35f, sy = 1.35f, sz = 1.35f, colorHex = col)
                drawMesh(mSphere, tx = wx, ty = 0.75f, tz = wz, sx = 2.6f, sy = 2.6f, sz = 2.6f, colorHex = col, alpha = 0.22f, unlit = true)
                drawMesh(mCylinder, tx = wx, ty = 0.12f, tz = wz, sx = 1.1f, sy = 0.24f, sz = 1.1f, colorHex = if (ti == GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX) 0xFFE8C078.toInt() else 0xFF4A4A6A.toInt())
                if (ti == GameCatalog.MUSHROOM_GROVE_THEME_INDEX) {
                    drawMesh(mCylinder, tx = wx, ty = 0.35f, tz = wz, sx = 0.42f, sy = 0.6f, sz = 0.42f, colorHex = 0xFFFFD8EC.toInt())
                }
            }
            ObstacleKind.DONUT -> {
                // Rainbow arch gate.
                val cols = if (ti == GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX) intArrayOf(0xFFFFE08A.toInt(), 0xFFFFB0E0.toInt(), 0xFFB0C8FF.toInt())
                else intArrayOf(0xFFFF7AB8.toInt(), 0xFFFFD84D.toInt(), 0xFF6FE0C8.toInt(), 0xFF8FC8FF.toInt())
                for (k in cols.indices) {
                    val r = 1.55f - k * 0.18f
                    drawMesh(mTorusHalf, tx = wx, ty = 0.55f, tz = wz + k * 0.06f, ry = ry, sx = r, sy = r * 1.1f, sz = 0.46f, colorHex = cols[k], unlit = true)
                }
                for (s in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = wx + s * 1.55f, ty = 0.55f, tz = wz, sx = 1.0f, sy = 0.75f, sz = 0.9f, colorHex = 0xFFFFFFFF.toInt(), unlit = true)
                }
            }
            ObstacleKind.GUMMY_BEAR -> {
                // Small themed creature or star buddy on the track.
                when (ti) {
                    GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                        drawMesh(mSphere, tx = wx, ty = 0.75f, tz = wz, sx = 1.2f, sy = 1.2f, sz = 1.1f, colorHex = 0xFFFFE08A.toInt())
                        drawMesh(mSphere, tx = wx, ty = 1.45f, tz = wz, sx = 0.72f, sy = 0.72f, sz = 0.66f, colorHex = 0xFFFFF0B8.toInt())
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mSphere, tx = wx + s * 0.42f, ty = 1.85f, tz = wz, sx = 0.32f, sy = 0.32f, sz = 0.3f, colorHex = 0xFFFFE08A.toInt())
                            drawMesh(mSphere, tx = wx + s * 0.24f, ty = 1.5f, tz = wz - 0.32f, sx = 0.12f, sy = 0.14f, sz = 0.1f, colorHex = 0xFF3A2A4A.toInt(), unlit = true)
                        }
                    }
                    GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                        for (k in 0 until 4) {
                            drawMesh(mSphere, tx = wx + (k - 1.5f) * 0.42f, ty = 0.62f, tz = wz, sx = 0.9f, sy = 0.72f, sz = 0.85f, colorHex = if (k % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFE8DCFF.toInt(), unlit = true)
                        }
                        drawMesh(mSphere, tx = wx, ty = 1.25f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.24f, colorHex = 0xFFFFE066.toInt(), unlit = true)
                    }
                    else -> {
                        drawMesh(mCylinder, tx = wx, ty = 0.55f, tz = wz, sx = 0.55f, sy = 1.1f, sz = 0.55f, colorHex = 0xFFFFD8EC.toInt())
                        drawMesh(mSphere, tx = wx, ty = 1.35f, tz = wz, sx = 1.5f, sy = 0.85f, sz = 1.5f, colorHex = 0xFFB45CFF.toInt())
                        for (k in 0 until 3) {
                            drawMesh(mSphere, tx = wx + (k - 1) * 0.45f, ty = 1.68f, tz = wz + 0.2f, sx = 0.26f, sy = 0.14f, sz = 0.26f, colorHex = 0xFFE8F8FF.toInt(), unlit = true)
                        }
                        drawMesh(mSphere, tx = wx, ty = 1.3f, tz = wz, sx = 2.2f, sy = 1.8f, sz = 2.0f, colorHex = 0xFFB45CFF.toInt(), alpha = 0.20f, unlit = true)
                    }
                }
            }
            else -> {
                drawMesh(mSphere, tx = wx, ty = 0.8f, tz = wz, sx = 1.3f, sy = 1.3f, sz = 1.3f, colorHex = 0xFFB07CFF.toInt())
            }
        }
    }
    private fun drawFrostGrottoSky(cx: Float, cz: Float) {
        val t = engine.t
        // Aurora bands across the night sky.
        val auroraCols = intArrayOf(0xFF55F0B8.toInt(), 0xFF4AD8FF.toInt(), 0xFFB07CFF.toInt(), 0xFFFF8AD8.toInt())
        for (band in 0 until 3) {
            for (i in 0 until 5) {
                val x = cx - 120f + i * 42f + band * 22f + sin(t * 0.35f + i + band) * 10f
                val h = 26f + (i % 2) * 8f
                val y = 68f + band * 10f + cos(t * 0.4f + i * 1.3f) * 4f
                drawMesh(mBox, tx = x, ty = y, tz = cz - 235f - band * 4f, rz = (i - 2) * 5f, sx = 46f, sy = h, sz = 1.2f, colorHex = auroraCols[(i + band) % auroraCols.size], alpha = 0.22f, unlit = true)
            }
        }
        // Snowy peaks at the horizon.
        for (i in 0 until 7) {
            val mx = cx - 150f + i * 50f
            val mh = 26f + (i % 3) * 9f
            drawMesh(mCone, tx = mx, ty = 8f, tz = cz - 225f, sx = 36f, sy = mh, sz = 22f, colorHex = 0xFF3A6AA8.toInt(), alpha = 0.85f, unlit = true)
            drawMesh(mCone, tx = mx, ty = 8f + mh * 0.42f, tz = cz - 224f, sx = 15f, sy = mh * 0.42f, sz = 10f, colorHex = 0xFFE0F0FF.toInt(), alpha = 0.9f, unlit = true)
        }
        // Distant crystal palace in the middle of the horizon.
        drawMesh(mCylinder, tx = cx, ty = 24f, tz = cz - 228f, sx = 22f, sy = 32f, sz = 10f, colorHex = 0xFF3A6AC8.toInt(), alpha = 0.8f, unlit = true)
        for (i in 0 until 5) {
            val ox = (i - 2) * 6.5f
            val h = 30f - abs(i - 2) * 6f
            drawMesh(mCrystal, tx = cx + ox, ty = 40f + h * 0.35f, tz = cz - 226f, sx = 6.2f, sy = h, sz = 5f, colorHex = if (i % 2 == 0) 0xFF7AD8FF.toInt() else 0xFFB07CFF.toInt(), alpha = 0.9f, unlit = true)
        }
        drawMesh(mSphere, tx = cx, ty = 42f, tz = cz - 226f, sx = 60f, sy = 40f, sz = 8f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.18f, unlit = true)
        // Cave ice arch at the top corners.
        for (s in intArrayOf(-1, 1)) {
            drawMesh(mTorusHalf, tx = cx + s * 110f, ty = 44f, tz = cz - 110f, ry = 90f, rz = -s * 20f, sx = 44f, sy = 52f, sz = 10f, colorHex = 0xFF3A6AC8.toInt(), alpha = 0.85f, unlit = true)
            for (k in 0 until 5) {
                drawMesh(mCone, tx = cx + s * (92f - k * 13f), ty = 56f + (k % 2) * 6f, tz = cz - 100f, rz = 180f, sx = 3.0f, sy = 15f + (k % 3) * 5f, sz = 3.0f, colorHex = 0xFF9FE0FF.toInt(), alpha = 0.8f, unlit = true)
            }
        }
        // Twinkling stars over the aurora.
        for (i in 0 until 30) {
            val x = cx + (((i * 53) % 200) - 100) * 1.3f
            val y = 46f + ((i * 29) % 60)
            val tw = 0.5f + 0.5f * sin(t * 2.0f + i)
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 240f, sx = 0.7f + tw, sy = 0.7f + tw, sz = 0.7f + tw, colorHex = 0xFFE8F8FF.toInt(), alpha = 0.5f + 0.4f * tw, unlit = true)
        }
    }

    private fun drawCloudKingdomSky(cx: Float, cz: Float) {
        val t = engine.t
        // Bright sun upper left.
        drawMesh(mSphere, tx = cx - 78f, ty = 88f, tz = cz - 252f, sx = 34f, sy = 34f, sz = 2f, colorHex = 0xFFFFF6D8.toInt(), alpha = 0.35f, unlit = true)
        drawMesh(mSphere, tx = cx - 78f, ty = 88f, tz = cz - 251f, sx = 12f, sy = 12f, sz = 2f, colorHex = 0xFFFFFBE8.toInt(), alpha = 0.9f, unlit = true)
        // White and blue palace on the horizon.
        drawMesh(mCylinder, tx = cx, ty = 26f, tz = cz - 234f, sx = 20f, sy = 40f, sz = 11f, colorHex = 0xFFFFF6FF.toInt(), alpha = 0.95f, unlit = true)
        drawMesh(mCone, tx = cx, ty = 56f, tz = cz - 234f, sx = 13f, sy = 28f, sz = 12f, colorHex = 0xFF8FD0FF.toInt(), unlit = true)
        drawMesh(mCrystal, tx = cx, ty = 76f, tz = cz - 234f, sx = 6.2f, sy = 15f, sz = 5f, colorHex = 0xFFC7A6FF.toInt(), unlit = true)
        for (i in 0 until 6) {
            val s = if (i % 2 == 0) -1 else 1
            val ox = s * (9f + (i / 2) * 8f)
            val h = 26f + (i % 3) * 9f
            drawMesh(mCylinder, tx = cx + ox, ty = 22f + h * 0.4f, tz = cz - 230f, sx = 5.5f, sy = h, sz = 5.5f, colorHex = 0xFFFFF4F8.toInt(), alpha = 0.95f, unlit = true)
            drawMesh(mCone, tx = cx + ox, ty = 22f + h * 0.4f + h * 0.62f, tz = cz - 230f, sx = 6.2f, sy = h * 0.65f, sz = 6.2f, colorHex = if (i % 2 == 0) 0xFF7CC8FF.toInt() else 0xFFFFA6D8.toInt(), unlit = true)
        }
        drawMesh(mTorusHalf, tx = cx, ty = 10f, tz = cz - 228f, sx = 32f, sy = 24f, sz = 3.5f, colorHex = 0xFF7FD8FF.toInt(), alpha = 0.7f, unlit = true)
        // Cloud banks across the horizon and floating islands.
        for (i in 0 until 12) {
            val x = cx + ((((i * 47) % 200) - 100) * 1.55f)
            val y = 10f + (i % 4) * 7f + sin(t * 0.3f + i) * 1.5f
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 212f - (i % 3) * 6f, sx = 34f + (i % 3) * 8f, sy = 10f + (i % 2) * 5f, sz = 16f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.85f, unlit = true)
        }
        for (i in 0 until 5) {
            val x = cx + (if (i % 2 == 0) -1 else 1) * (44f + (i / 2) * 26f)
            val y = 48f + (i % 3) * 10f
            drawMesh(mCylinder, tx = x, ty = y, tz = cz - 205f, sx = 20f, sy = 4f, sz = 14f, colorHex = 0xFF6FD86A.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mCone, tx = x, ty = y - 10f, tz = cz - 205f, rz = 180f, sx = 18f, sy = 16f, sz = 13f, colorHex = 0xFFB08A6A.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mBox, tx = x, ty = y - 8f, tz = cz - 198f, sx = 3.5f, sy = 20f, sz = 0.8f, colorHex = 0xFF7FD8FF.toInt(), alpha = 0.7f, unlit = true)
            drawMesh(mCone, tx = x - 4f, ty = y + 5f, tz = cz - 205f, sx = 6f, sy = 8f, sz = 6f, colorHex = 0xFFB8E0FF.toInt(), alpha = 0.85f, unlit = true)
        }
        // Hot-air balloons far away.
        for (i in 0 until 3) {
            val x = cx + (if (i % 2 == 0) -1 else 1) * (38f + i * 22f)
            val y = 58f + i * 8f + sin(t * 0.5f + i) * 2f
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 190f, sx = 7f, sy = 8.5f, sz = 7f, colorHex = if (i % 2 == 0) 0xFFFF9EC4.toInt() else 0xFF9FDCFF.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mBox, tx = x, ty = y - 9f, tz = cz - 190f, sx = 2.6f, sy = 2.2f, sz = 2.6f, colorHex = 0xFFB0784A.toInt(), unlit = true)
        }
        // Distant rainbow over the track.
        val rb = intArrayOf(0xFFFF7AB8.toInt(), 0xFFFFD84D.toInt(), 0xFF6FE0C8.toInt(), 0xFF8FC8FF.toInt())
        for (k in rb.indices) {
            drawMesh(mTorusHalf, tx = cx, ty = 18f, tz = cz - 185f, sx = 34f - k * 2.2f, sy = 26f - k * 1.6f, sz = 2.0f, colorHex = rb[k], alpha = 0.62f, unlit = true)
        }
    }

    private fun drawMushroomGroveSky(cx: Float, cz: Float) {
        val t = engine.t
        // Glowing blue cave opening in the far distance.
        drawMesh(mSphere, tx = cx, ty = 20f, tz = cz - 235f, sx = 44f, sy = 34f, sz = 6f, colorHex = 0xFF2A7AC8.toInt(), alpha = 0.9f, unlit = true)
        drawMesh(mSphere, tx = cx, ty = 18f, tz = cz - 232f, sx = 26f, sy = 24f, sz = 4f, colorHex = 0xFF9FE8FF.toInt(), alpha = 0.85f, unlit = true)
        drawMesh(mSphere, tx = cx, ty = 22f, tz = cz - 228f, sx = 70f, sy = 44f, sz = 8f, colorHex = 0xFF7AD8FF.toInt(), alpha = 0.18f, unlit = true)
        // Huge dark tree trunks framing both sides.
        for (s in intArrayOf(-1, 1)) {
            drawMesh(mCylinder, tx = cx + s * 104f, ty = 45f, tz = cz - 195f, sx = 26f, sy = 92f, sz = 24f, colorHex = 0xFF3A3A32.toInt(), alpha = 0.95f, unlit = true)
            drawMesh(mCylinder, tx = cx + s * 76f, ty = 40f, tz = cz - 210f, sx = 14f, sy = 82f, sz = 14f, colorHex = 0xFF32463A.toInt(), alpha = 0.9f, unlit = true)
            for (k in 0 until 5) {
                val ox = s * (28f + k * 18f)
                drawMesh(mSphere, tx = cx + ox, ty = 76f + (k % 2) * 9f, tz = cz - 205f, sx = 36f, sy = 24f, sz = 26f, colorHex = if (k % 2 == 0) 0xFF1A5A6A.toInt() else 0xFF247A78.toInt(), alpha = 0.75f, unlit = true)
            }
            // Hanging vines with tiny glows.
            for (k in 0 until 6) {
                val vx = cx + s * (32f + k * 10f)
                val len = 26f + (k % 3) * 10f
                drawMesh(mBox, tx = vx, ty = 76f - len * 0.5f, tz = cz - 202f, sx = 1.2f, sy = len, sz = 1.0f, colorHex = 0xFF2E6A4A.toInt(), alpha = 0.8f, unlit = true)
                drawMesh(mSphere, tx = vx, ty = 76f - len, tz = cz - 202f, sx = 2.2f, sy = 2.2f, sz = 2.2f, colorHex = if (k % 2 == 0) 0xFFB07CFF.toInt() else 0xFFFFD166.toInt(), alpha = 0.8f, unlit = true)
            }
        }
        // Distant stone bridge and huge glowing mushrooms.
        drawMesh(mTorusHalf, tx = cx, ty = 16f, tz = cz - 215f, sx = 46f, sy = 26f, sz = 4f, colorHex = 0xFF5A7A7A.toInt(), alpha = 0.85f, unlit = true)
        for (i in 0 until 8) {
            val s = if (i % 2 == 0) -1 else 1
            val x = cx + s * (26f + (i / 2) * 18f)
            val y = 22f + (i % 4) * 9f
            val cap = when (i % 3) { 0 -> 0xFFB45CFF.toInt(); 1 -> 0xFF4A9CFF.toInt(); else -> 0xFFFF6AC8.toInt() }
            drawMesh(mCylinder, tx = x, ty = y, tz = cz - 205f - (i % 3) * 4f, sx = 4.2f, sy = 22f, sz = 4.2f, colorHex = 0xFFFFD8EC.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mSphere, tx = x, ty = y + 13f, tz = cz - 205f - (i % 3) * 4f, sx = 15f, sy = 6f, sz = 14f, colorHex = cap, alpha = 0.82f, unlit = true)
            drawMesh(mSphere, tx = x, ty = y + 13f, tz = cz - 202f - (i % 3) * 4f, sx = 24f, sy = 12f, sz = 12f, colorHex = cap, alpha = 0.18f, unlit = true)
        }
        // Faint canopy glow and drifting specks.
        drawMesh(mSphere, tx = cx, ty = 84f, tz = cz - 230f, sx = 130f, sy = 26f, sz = 2f, colorHex = 0xFF2AB8A8.toInt(), alpha = 0.16f, unlit = true)
        for (i in 0 until 26) {
            val x = cx + (((i * 37) % 180) - 90) * 1.2f + sin(t * 0.7f + i) * 2f
            val y = 14f + (i * 13 % 48)
            val tw = 0.5f + 0.5f * sin(t * 2.6f + i * 1.7f)
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 190f - (i % 5) * 10f, sx = 1.2f + tw * 1.2f, sy = 1.2f + tw * 1.2f, sz = 1.2f + tw * 1.2f, colorHex = if (i % 3 == 0) 0xFF5AD8FF.toInt() else 0xFFB07CFF.toInt(), alpha = 0.3f + 0.5f * tw, unlit = true)
        }
    }

    private fun drawRainbowFallsSky(cx: Float, cz: Float) {
        val t = engine.t
        // Bright sun and clouds.
        drawMesh(mSphere, tx = cx - 82f, ty = 86f, tz = cz - 250f, sx = 36f, sy = 36f, sz = 2f, colorHex = 0xFFFFF6D8.toInt(), alpha = 0.35f, unlit = true)
        for (i in 0 until 10) {
            val x = cx + (((i * 43) % 200) - 100) * 1.5f
            val y = 16f + (i % 4) * 8f + sin(t * 0.25f + i) * 1.5f
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 215f - (i % 3) * 5f, sx = 32f + (i % 3) * 8f, sy = 10f + (i % 2) * 5f, sz = 16f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.8f, unlit = true)
        }
        // Snowy mountain peaks behind the palace.
        for (i in 0 until 6) {
            val mx = cx - 115f + i * 46f
            val mh = 28f + (i % 2) * 12f
            drawMesh(mCone, tx = mx, ty = 26f, tz = cz - 236f, sx = 30f, sy = mh, sz = 20f, colorHex = 0xFF7FA8D8.toInt(), alpha = 0.8f, unlit = true)
            drawMesh(mCone, tx = mx, ty = 26f + mh * 0.42f, tz = cz - 235f, sx = 12f, sy = mh * 0.42f, sz = 8f, colorHex = 0xFFF2FAFF.toInt(), alpha = 0.9f, unlit = true)
        }
        // Crystal palace with the great rainbow arch and waterfall.
        drawMesh(mCylinder, tx = cx, ty = 36f, tz = cz - 226f, sx = 18f, sy = 32f, sz = 9f, colorHex = 0xFFB8A8E8.toInt(), alpha = 0.9f, unlit = true)
        for (i in 0 until 5) {
            val ox = (i - 2) * 7f
            val h = 34f - abs(i - 2) * 7f
            drawMesh(mCrystal, tx = cx + ox, ty = 58f + h * 0.25f, tz = cz - 226f, sx = 5.6f, sy = h, sz = 4.8f, colorHex = if (i % 2 == 0) 0xFFB07CFF.toInt() else 0xFFFF8AD8.toInt(), alpha = 0.9f, unlit = true)
        }
        drawMesh(mTorusHalf, tx = cx, ty = 36f, tz = cz - 222f, sx = 15f, sy = 18f, sz = 2.8f, colorHex = 0xFFFFE08A.toInt(), unlit = true)
        val rb = intArrayOf(0xFFFF6AC8.toInt(), 0xFFFFD166.toInt(), 0xFF6AE8C8.toInt(), 0xFF6AD8FF.toInt(), 0xFFB07CFF.toInt())
        for (k in rb.indices) {
            drawMesh(mBox, tx = cx + (k - 2f) * 2.2f, ty = 24f, tz = cz - 218f, sx = 2.4f, sy = 26f, sz = 0.5f, colorHex = rb[k], alpha = 0.72f, unlit = true)
        }
        // Rainbow waterfalls on both sides of the horizon.
        for (i in 0 until 4) {
            val s = if (i % 2 == 0) -1 else 1
            val x = cx + s * (52f + (i / 2) * 26f)
            val y = 54f - (i / 2) * 8f
            drawMesh(mCylinder, tx = x, ty = y + 4f, tz = cz - 205f, sx = 18f, sy = 8f, sz = 12f, colorHex = 0xFF7A9A6A.toInt(), alpha = 0.85f, unlit = true)
            for (k in rb.indices) {
                drawMesh(mBox, tx = x + (k - 2f) * 2.4f, ty = y - 18f, tz = cz - 202f, sx = 2.6f, sy = 34f, sz = 0.5f, colorHex = rb[k], alpha = 0.62f, unlit = true)
            }
            drawMesh(mSphere, tx = x, ty = y - 32f, tz = cz - 200f, sx = 15f, sy = 5f, sz = 10f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.5f, unlit = true)
        }
        drawMesh(mSphere, tx = cx, ty = 66f, tz = cz - 235f, sx = 150f, sy = 34f, sz = 2f, colorHex = 0xFFB8E4FF.toInt(), alpha = 0.14f, unlit = true)
    }

    private fun drawStarlightDreamlandSky(cx: Float, cz: Float) {
        val t = engine.t
        // Huge glowing crescent moon in the centre of the sky.
        drawMesh(mSphere, tx = cx + 4f, ty = 96f, tz = cz - 244f, sx = 30f, sy = 30f, sz = 3f, colorHex = 0xFFFFF0B0.toInt(), alpha = 0.32f, unlit = true)
        drawMesh(mSphere, tx = cx, ty = 94f, tz = cz - 242f, sx = 25f, sy = 25f, sz = 3f, colorHex = 0xFFFFF2B8.toInt(), unlit = true)
        drawMesh(mSphere, tx = cx + 10f, ty = 98f, tz = cz - 240f, sx = 21f, sy = 21f, sz = 3f, colorHex = 0xFF1A1454.toInt(), unlit = true)
        // Star field.
        val starCols = intArrayOf(0xFFFFFFFF.toInt(), 0xFF9FDCFF.toInt(), 0xFFFFB0E8.toInt(), 0xFFFFF3A0.toInt(), 0xFFC7B0FF.toInt())
        for (i in 0 until 60) {
            val x = cx + (((i * 67) % 220) - 110) * 1.25f
            val y = 34f + ((i * 31) % 84)
            val tw = 0.5f + 0.5f * sin(t * 2.2f + i * 1.4f)
            val sz = 0.6f + (i % 3) * 0.45f + tw * 0.7f
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 238f, sx = sz, sy = sz, sz = sz, colorHex = starCols[i % starCols.size], alpha = 0.45f + 0.5f * tw, unlit = true)
        }
        // Pastel cloud banks with distant castles.
        for (i in 0 until 14) {
            val x = cx + (((i * 41) % 200) - 100) * 1.55f
            val y = 20f + (i % 4) * 7f + sin(t * 0.3f + i) * 1.5f
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 214f - (i % 3) * 6f, sx = 34f + (i % 3) * 8f, sy = 11f + (i % 2) * 5f, sz = 17f, colorHex = if (i % 2 == 0) 0xFFE8DCFF.toInt() else 0xFFFFFFFF.toInt(), alpha = 0.82f, unlit = true)
        }
        for (i in 0 until 4) {
            val s = if (i % 2 == 0) -1 else 1
            val x = cx + s * (46f + (i / 2) * 34f)
            val y = 50f + (i % 2) * 10f
            drawMesh(mCylinder, tx = x, ty = y + 4f, tz = cz - 204f, sx = 20f, sy = 5f, sz = 14f, colorHex = 0xFF6A5A8A.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mCylinder, tx = x, ty = y + 16f, tz = cz - 204f, sx = 7f, sy = 20f, sz = 7f, colorHex = 0xFFD8C4FF.toInt(), alpha = 0.92f, unlit = true)
            drawMesh(mCone, tx = x, ty = y + 29f, tz = cz - 204f, sx = 7.5f, sy = 11f, sz = 7.5f, colorHex = 0xFFFF9AD0.toInt(), alpha = 0.9f, unlit = true)
            for (k in intArrayOf(-1, 1)) {
                drawMesh(mCylinder, tx = x + k * 8f, ty = y + 11f, tz = cz - 204f, sx = 4f, sy = 12f, sz = 4f, colorHex = 0xFFC8B0FF.toInt(), alpha = 0.9f, unlit = true)
                drawMesh(mCone, tx = x + k * 8f, ty = y + 20f, tz = cz - 204f, sx = 4.4f, sy = 7f, sz = 4.4f, colorHex = 0xFF9FC8FF.toInt(), alpha = 0.9f, unlit = true)
            }
            drawMesh(mSphere, tx = x, ty = y + 36f, tz = cz - 204f, sx = 3f, sy = 3f, sz = 1.2f, colorHex = 0xFFFFE066.toInt(), unlit = true)
            drawMesh(mBox, tx = x, ty = y + 6f, tz = cz - 197f, sx = 2.5f, sy = 16f, sz = 0.8f, colorHex = 0xFF9FD8FF.toInt(), alpha = 0.68f, unlit = true)
        }
        // Hanging golden stars from the upper sky.
        for (i in 0 until 9) {
            val x = cx + (((i * 59) % 190) - 95) * 1.55f
            val len = 22f + (i % 3) * 10f
            val y = 120f - len + sin(t * 0.5f + i) * 2f
            drawMesh(mCylinder, tx = x, ty = 120f - len * 0.5f, tz = cz - 190f, sx = 0.4f, sy = len, sz = 0.4f, colorHex = 0xFFFFE6B0.toInt(), alpha = 0.7f, unlit = true)
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 190f, sx = 6.5f, sy = 6.5f, sz = 2f, colorHex = 0xFFFFE066.toInt(), unlit = true)
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 190f, sx = 14f, sy = 14f, sz = 5f, colorHex = 0xFFFFE066.toInt(), alpha = 0.25f, unlit = true)
        }
    }

    private fun drawCelestialTempleSky(cx: Float, cz: Float) {
        val t = engine.t
        // Warm sunset sun low on the horizon.
        drawMesh(mSphere, tx = cx + 20f, ty = 66f, tz = cz - 250f, sx = 42f, sy = 42f, sz = 2f, colorHex = 0xFFFFE0A8.toInt(), alpha = 0.4f, unlit = true)
        drawMesh(mSphere, tx = cx + 20f, ty = 66f, tz = cz - 249f, sx = 14f, sy = 14f, sz = 2f, colorHex = 0xFFFFF6E0.toInt(), alpha = 0.9f, unlit = true)
        // Golden sky rays.
        for (i in 0 until 7) {
            drawMesh(mBox, tx = cx + 20f + (i - 3) * 26f, ty = 56f, tz = cz - 244f, rz = (i - 3) * 9f, sx = 8f, sy = 90f, sz = 0.6f, colorHex = 0xFFFFE8B8.toInt(), alpha = 0.16f, unlit = true)
        }
        // Warm clouds.
        for (i in 0 until 12) {
            val x = cx + (((i * 43) % 200) - 100) * 1.55f
            val y = 16f + (i % 4) * 8f + sin(t * 0.3f + i) * 1.5f
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 214f - (i % 3) * 6f, sx = 34f + (i % 3) * 8f, sy = 11f + (i % 2) * 5f, sz = 17f, colorHex = if (i % 2 == 0) 0xFFFFE8D0.toInt() else 0xFFFFF4E4.toInt(), alpha = 0.82f, unlit = true)
        }
        // Distant golden temple with the glowing portal.
        drawMesh(mCylinder, tx = cx, ty = 34f, tz = cz - 232f, sx = 22f, sy = 40f, sz = 10f, colorHex = 0xFFD8B88A.toInt(), alpha = 0.92f, unlit = true)
        for (i in 0 until 5) {
            val ox = (i - 2) * 8.5f
            val h = 40f - abs(i - 2) * 8f
            drawMesh(mBox, tx = cx + ox, ty = 46f + h * 0.3f, tz = cz - 230f, sx = 5.2f, sy = h, sz = 5.2f, colorHex = 0xFFC8A878.toInt(), alpha = 0.92f, unlit = true)
            drawMesh(mCone, tx = cx + ox, ty = 46f + h * 0.3f + h * 0.55f, tz = cz - 230f, sx = 3.2f, sy = h * 0.36f, sz = 3.2f, colorHex = 0xFFE8C078.toInt(), alpha = 0.95f, unlit = true)
        }
        drawMesh(mTorusHalf, tx = cx, ty = 26f, tz = cz - 226f, sx = 7f, sy = 10f, sz = 2f, colorHex = 0xFFE8C078.toInt(), unlit = true)
        drawMesh(mSphere, tx = cx, ty = 34f, tz = cz - 226f, sx = 6f, sy = 8f, sz = 1.2f, colorHex = 0xFFC48CFF.toInt(), unlit = true)
        drawMesh(mSphere, tx = cx, ty = 34f, tz = cz - 226f, sx = 13f, sy = 17f, sz = 4f, colorHex = 0xFFC48CFF.toInt(), alpha = 0.28f, unlit = true)
        // Floating temple islands with waterfalls and golden arches.
        for (i in 0 until 6) {
            val s = if (i % 2 == 0) -1 else 1
            val x = cx + s * (40f + (i / 2) * 26f)
            val y = 44f + (i % 3) * 9f
            drawMesh(mCylinder, tx = x, ty = y + 4f, tz = cz - 205f, sx = 20f, sy = 5f, sz = 13f, colorHex = 0xFFA89878.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mCone, tx = x, ty = y - 10f, tz = cz - 205f, rz = 180f, sx = 18f, sy = 16f, sz = 12f, colorHex = 0xFF8A7660.toInt(), alpha = 0.9f, unlit = true)
            for (k in 0 until 3) {
                drawMesh(mBox, tx = x + (k - 1) * 5f, ty = y + 12f, tz = cz - 203f, sx = 2.2f, sy = 12f - (k % 2) * 4f, sz = 2.2f, colorHex = 0xFFC8B494.toInt(), alpha = 0.9f, unlit = true)
            }
            drawMesh(mBox, tx = x, ty = y + 20f, tz = cz - 203f, sx = 13f, sy = 1.6f, sz = 3f, colorHex = 0xFFE8C078.toInt(), alpha = 0.92f, unlit = true)
            drawMesh(mBox, tx = x, ty = y - 6f, tz = cz - 198f, sx = 5f, sy = 20f, sz = 0.8f, colorHex = 0xFF9FE8FF.toInt(), alpha = 0.72f, unlit = true)
            drawMesh(mSphere, tx = x, ty = y - 16f, tz = cz - 197f, sx = 9f, sy = 3f, sz = 5f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.5f, unlit = true)
        }
        // Golden dust in the distance.
        for (i in 0 until 22) {
            val x = cx + (((i * 37) % 180) - 90) * 1.3f + sin(t * 0.5f + i) * 2f
            val y = 20f + ((i * 19) % 60)
            val tw = 0.5f + 0.5f * sin(t * 2.4f + i)
            drawMesh(mSphere, tx = x, ty = y, tz = cz - 196f - (i % 4) * 8f, sx = 1.0f + tw, sy = 1.0f + tw, sz = 1.0f + tw, colorHex = if (i % 3 == 0) 0xFF58E0FF.toInt() else 0xFFFFE08A.toInt(), alpha = 0.3f + 0.45f * tw, unlit = true)
        }
    }

    private fun drawNewestChevronPad(wx: Float, wz: Float, ti: Int) {
        val base = when (ti) {
            GameCatalog.FROST_GROTTO_THEME_INDEX -> 0xFF8FD8FF.toInt()
            GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> 0xFFFFB0E0.toInt()
            GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> 0xFF8A5AD8.toInt()
            GameCatalog.RAINBOW_FALLS_THEME_INDEX -> 0xFF7FE8FF.toInt()
            GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> 0xFF9FB8FF.toInt()
            else -> 0xFFE8C078.toInt()
        }
        val edge = when (ti) {
            GameCatalog.FROST_GROTTO_THEME_INDEX -> 0xFFE8F6FF.toInt()
            GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> 0xFFFFD166.toInt()
            GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> 0xFFFFD166.toInt()
            GameCatalog.RAINBOW_FALLS_THEME_INDEX -> 0xFFFF9EE0.toInt()
            GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> 0xFFFFE08A.toInt()
            else -> 0xFF58E0FF.toInt()
        }
        drawMesh(mBox, tx = wx, ty = 0.10f, tz = wz, sx = 2.8f, sy = 0.12f, sz = 3.2f, colorHex = edge)
        drawMesh(mBox, tx = wx, ty = 0.16f, tz = wz, sx = 2.4f, sy = 0.10f, sz = 2.8f, colorHex = base, unlit = true)
        for (k in 0 until 3) {
            drawMesh(mBox, tx = wx, ty = 0.22f, tz = wz - 0.8f + k * 0.8f, sx = 1.3f - k * 0.15f, sy = 0.06f, sz = 0.30f, colorHex = edge, unlit = true)
        }
        drawMesh(mSphere, tx = wx, ty = 0.25f, tz = wz, sx = 3.2f, sy = 0.4f, sz = 3.6f, colorHex = base, alpha = 0.24f, unlit = true)
    }


    private fun drawNewDayObstacle(o: ObstacleObj, wx: Float, wz: Float) {
        val ti = engine.activeThemeIndex
        when (o.kind) {
            ObstacleKind.FENCE -> {
                when (ti) {
                    GameCatalog.COVE_BOARDWALK_THEME_INDEX -> {
                        // Wooden boardwalk fence with rope rails.
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCylinder, tx = wx + s * 1.5f, ty = 0.72f, tz = wz, sx = 0.26f, sy = 1.45f, sz = 0.26f, colorHex = 0xFF8A5A32.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.5f, ty = 1.46f, tz = wz, sx = 0.30f, sy = 0.26f, sz = 0.30f, colorHex = 0xFFA66C3E.toInt())
                        }
                        drawMesh(mBox, tx = wx, ty = 0.95f, tz = wz, sx = 3.2f, sy = 0.20f, sz = 0.18f, colorHex = 0xFF9A6A3E.toInt())
                        drawMesh(mBox, tx = wx, ty = 0.50f, tz = wz, sx = 3.2f, sy = 0.18f, sz = 0.16f, colorHex = 0xFF8A5A32.toInt())
                        drawMesh(mCylinder, tx = wx, ty = 0.72f, tz = wz + 0.12f, rx = 90f, rz = 90f, sx = 0.09f, sy = 3.0f, sz = 0.09f, colorHex = 0xFFFFF1E2.toInt())
                    }
                    GameCatalog.DONUT_FACTORY_THEME_INDEX -> {
                        // Pink-and-white striped metal hurdle.
                        for (s in intArrayOf(-1, 1)) drawMesh(mBox, tx = wx + s * 1.45f, ty = 0.52f, tz = wz, sx = 0.22f, sy = 1.04f, sz = 0.26f, colorHex = 0xFF9AA0A8.toInt())
                        for (k in 0 until 6) {
                            drawMesh(mBox, tx = wx - 1.25f + k * 0.5f, ty = 0.88f, tz = wz, sx = 0.5f, sy = 0.34f, sz = 0.24f, colorHex = if (k % 2 == 0) 0xFFF48FB0.toInt() else 0xFFFFFBF6.toInt(), unlit = true)
                        }
                    }
                    else -> {
                        // Patisserie low striped bar with cream posts and macaron tops.
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCylinder, tx = wx + s * 1.48f, ty = 0.55f, tz = wz, sx = 0.26f, sy = 1.1f, sz = 0.26f, colorHex = 0xFFFFF6E8.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.48f, ty = 1.22f, tz = wz, sx = 0.36f, sy = 0.26f, sz = 0.36f, colorHex = 0xFFFFB0D0.toInt())
                        }
                        for (k in 0 until 6) {
                            drawMesh(mBox, tx = wx - 1.25f + k * 0.5f, ty = 0.82f, tz = wz, sx = 0.5f, sy = 0.26f, sz = 0.2f, colorHex = if (k % 2 == 0) 0xFFFF8FB8.toInt() else 0xFFFFFBF6.toInt(), unlit = true)
                        }
                    }
                }
            }
            ObstacleKind.BAR -> {
                when (ti) {
                    GameCatalog.COVE_BOARDWALK_THEME_INDEX -> {
                        // Red-and-white candy cane arch gate with cream posts.
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCylinder, tx = wx + s * 1.42f, ty = 0.62f, tz = wz, sx = 0.28f, sy = 1.25f, sz = 0.28f, colorHex = 0xFFFFF6EC.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.42f, ty = 1.30f, tz = wz, sx = 0.34f, sy = 0.3f, sz = 0.34f, colorHex = 0xFFFFF6EC.toInt())
                        }
                        drawMesh(mTorusHalf, tex = texCane, tx = wx, ty = 1.15f, tz = wz, sx = 1.65f, sy = 1.45f, sz = 0.65f, uvRepX = 4f, uvRepY = 1f)
                        drawMesh(mBox, tex = texCane, tx = wx, ty = 1.10f, tz = wz, sx = 3.2f, sy = 0.3f, sz = 0.26f, uvRepX = 4f, uvRepY = 1f)
                    }
                    GameCatalog.DONUT_FACTORY_THEME_INDEX -> {
                        // Metal sprinkle gate: slide under it.
                        for (s in intArrayOf(-1, 1)) drawMesh(mBox, tx = wx + s * 1.42f, ty = 0.62f, tz = wz, sx = 0.24f, sy = 1.25f, sz = 0.24f, colorHex = 0xFF9AA0A8.toInt())
                        drawMesh(mBox, tx = wx, ty = 1.62f, tz = wz, sx = 3.2f, sy = 0.48f, sz = 0.34f, colorHex = 0xFFF48FB0.toInt())
                        for (k in 0 until 6) {
                            drawMesh(mBox, tx = wx - 1.25f + k * 0.5f, ty = 1.62f, tz = wz + 0.19f, sx = 0.42f, sy = 0.34f, sz = 0.08f, colorHex = if (k % 2 == 0) 0xFFFFFBF6.toInt() else 0xFFF48FB0.toInt(), unlit = true)
                        }
                        drawMesh(mBox, tx = wx, ty = 1.15f, tz = wz, sx = 3.0f, sy = 0.22f, sz = 0.22f, colorHex = 0xFFD0D6DE.toInt())
                    }
                    else -> {
                        // Patisserie pink-and-white slide gate with cream posts.
                        for (s in intArrayOf(-1, 1)) {
                            drawMesh(mCylinder, tx = wx + s * 1.42f, ty = 0.62f, tz = wz, sx = 0.26f, sy = 1.25f, sz = 0.26f, colorHex = 0xFFFFF6E8.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.42f, ty = 1.30f, tz = wz, sx = 0.34f, sy = 0.3f, sz = 0.34f, colorHex = 0xFFFFB0D0.toInt())
                        }
                        for (k in 0 until 6) {
                            drawMesh(mBox, tx = wx - 1.25f + k * 0.5f, ty = 1.65f, tz = wz, sx = 0.5f, sy = 0.46f, sz = 0.34f, colorHex = if (k % 2 == 0) 0xFFFF8FB8.toInt() else 0xFFFFFBF6.toInt(), unlit = true)
                        }
                    }
                }
            }
            ObstacleKind.MACARON -> {
                when (ti) {
                    GameCatalog.COVE_BOARDWALK_THEME_INDEX -> {
                        // Orange starfish lying across the lane.
                        val c = if (o.variant % 2 == 0) 0xFFFF8A4D.toInt() else 0xFFFF6A6A.toInt()
                        for (k in 0 until 5) {
                            val a = k * 72f
                            val rad = a * 0.01745f
                            drawMesh(mSphere, tx = wx + cos(rad) * 0.62f, ty = 0.32f, tz = wz + sin(rad) * 0.62f, ry = a, rz = 90f, sx = 0.95f, sy = 0.36f, sz = 0.86f, colorHex = c)
                        }
                        drawMesh(mSphere, tx = wx, ty = 0.42f, tz = wz, sx = 0.9f, sy = 0.22f, sz = 0.9f, colorHex = 0xFFFFB07A.toInt())
                        for (k in 0 until 5) {
                            val a = k * 72f + 36f
                            val rad = a * 0.01745f
                            drawMesh(mSphere, tx = wx + cos(rad) * 0.45f, ty = 0.56f, tz = wz + sin(rad) * 0.45f, sx = 0.14f, sy = 0.08f, sz = 0.14f, colorHex = 0xFFFFF6EC.toInt())
                        }
                    }
                    GameCatalog.DONUT_FACTORY_THEME_INDEX -> {
                        // Ring donut with glossy icing and sprinkles.
                        val icing = if (o.variant % 2 == 0) 0xFFF48FB0.toInt() else 0xFF6B3E22.toInt()
                        drawMesh(mTorusFull, tx = wx, ty = 1.15f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.15f, sy = 1.15f, sz = 0.55f, colorHex = 0xFFE8B56A.toInt())
                        drawMesh(mTorusFull, tx = wx, ty = 1.15f, tz = wz + 0.22f, rx = 90f, rz = o.rotY * 57.3f, sx = 1.08f, sy = 1.08f, sz = 0.34f, colorHex = icing)
                        for (k in 0 until 5) {
                            val a = k * 1.25f
                            drawMesh(mBox, tx = wx + cos(a) * 0.82f, ty = 1.15f + sin(a) * 0.82f, tz = wz + 0.36f, rz = k * 40f, sx = 0.3f, sy = 0.09f, sz = 0.08f, colorHex = jellybeanPalette[k % jellybeanPalette.size], unlit = true)
                        }
                    }
                    else -> {
                        // Small stack of three pastel macarons.
                        val cols = intArrayOf(0xFFFFB0D0.toInt(), 0xFFC7A6FF.toInt(), 0xFFA6E8C8.toInt(), 0xFFFFE08A.toInt())
                        for (k in 0 until 3) {
                            val y = 0.36f + k * 0.62f
                            val c = cols[(k + o.variant) % cols.size]
                            val ox = (k - 1) * 0.08f
                            drawMesh(mSphere, tx = wx + ox, ty = y, tz = wz, sx = 1.35f, sy = 0.36f, sz = 1.2f, colorHex = c)
                            drawMesh(mCylinder, tx = wx + ox, ty = y + 0.2f, tz = wz, sx = 1.18f, sy = 0.2f, sz = 1.05f, colorHex = 0xFFFFFBF2.toInt())
                            drawMesh(mSphere, tx = wx + ox, ty = y + 0.42f, tz = wz, sx = 1.35f, sy = 0.34f, sz = 1.2f, colorHex = c)
                        }
                    }
                }
            }
            ObstacleKind.CARAMEL_CUBE -> {
                when (ti) {
                    GameCatalog.COVE_BOARDWALK_THEME_INDEX -> {
                        // Giant shiny pearl resting on a little sand shell.
                        drawMesh(mSphere, tx = wx, ty = 0.85f, tz = wz, sx = 1.15f, sy = 1.12f, sz = 1.15f, colorHex = 0xFFFFF8F0.toInt())
                        drawMesh(mSphere, tx = wx, ty = 0.85f, tz = wz, sx = 1.18f, sy = 1.15f, sz = 1.18f, colorHex = 0xFFFFE0EE.toInt(), alpha = 0.3f)
                        drawMesh(mSphere, tx = wx - 0.38f, ty = 1.35f, tz = wz + 0.72f, sx = 0.42f, sy = 0.28f, sz = 0.14f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.85f, unlit = true)
                        drawMesh(mSphere, tx = wx, ty = 0.14f, tz = wz, sx = 1.3f, sy = 0.26f, sz = 1.2f, colorHex = 0xFFF2D8A8.toInt())
                    }
                    else -> {
                        // Patisserie cream pastry: wafer block topped with cream dollops.
                        drawMesh(mBox, tex = texWafer, tx = wx, ty = 0.56f, tz = wz, ry = o.rotY * 57.3f, sx = 1.9f, sy = 0.95f, sz = 1.1f, colorHex = 0xFFE8B56A.toInt(), uvRepX = 1.6f, uvRepY = 1.4f)
                        drawMesh(mBox, tx = wx, ty = 1.10f, tz = wz, ry = o.rotY * 57.3f, sx = 1.96f, sy = 0.16f, sz = 1.16f, colorHex = 0xFFFFFBF2.toInt())
                        for (k in intArrayOf(-1, 0, 1)) {
                            drawMesh(mSphere, tx = wx + k * 0.5f, ty = 1.5f + (if (k == 0) 0.12f else 0f), tz = wz, sx = 0.48f, sy = 0.62f, sz = 0.48f, colorHex = 0xFFFFFBF6.toInt())
                        }
                        drawMesh(mSphere, tx = wx, ty = 2.05f, tz = wz, sx = 0.28f, sy = 0.3f, sz = 0.28f, colorHex = 0xFFFF8FB8.toInt())
                    }
                }
            }
            ObstacleKind.CHOCOLATE -> {
                if (ti == GameCatalog.DONUT_FACTORY_THEME_INDEX) {
                    // Glossy pink icing puddle with sprinkles.
                    drawPuddle(wx, wz, 0xFFF48FB0.toInt(), 0xFFFFB0D0.toInt())
                    for (k in 0 until 5) {
                        val a = k * 1.3f
                        drawMesh(mBox, tx = wx + cos(a) * 0.85f, ty = 0.26f, tz = wz + sin(a) * 0.6f, ry = k * 40f, rz = 65f, sx = 0.34f, sy = 0.07f, sz = 0.09f, colorHex = jellybeanPalette[k % jellybeanPalette.size], unlit = true)
                    }
                } else {
                    drawPuddle(wx, wz, 0xFF6B3E22.toInt(), 0xFF8A532E.toInt())
                }
            }
            ObstacleKind.DONUT -> {
                if (ti == GameCatalog.PATISSERIE_CITY_THEME_INDEX) {
                    // Pastel macaron arch: jump through it.
                    val cols = intArrayOf(0xFFFFB0D0.toInt(), 0xFFC7A6FF.toInt(), 0xFFA6E8C8.toInt(), 0xFFFFE08A.toInt())
                    for (s in intArrayOf(-1, 1)) {
                        for (k in 0 until 3) {
                            val c = cols[(k + (if (s > 0) 1 else 0)) % cols.size]
                            drawMesh(mSphere, tx = wx + s * 1.55f, ty = 0.5f + k * 0.85f, tz = wz, sx = 0.9f, sy = 0.42f, sz = 0.85f, colorHex = c)
                            drawMesh(mCylinder, tx = wx + s * 1.55f, ty = 0.92f + k * 0.85f, tz = wz, sx = 0.78f, sy = 0.2f, sz = 0.72f, colorHex = 0xFFFFFBF2.toInt())
                            drawMesh(mSphere, tx = wx + s * 1.55f, ty = 1.28f + k * 0.85f, tz = wz, sx = 0.9f, sy = 0.42f, sz = 0.85f, colorHex = c)
                        }
                    }
                    for (k in 0..4) {
                        val a = 3.1416f * k / 4f
                        val mx = wx + cos(a) * 1.55f
                        val my = 3.05f + sin(a) * 1.35f
                        val c = cols[k % cols.size]
                        drawMesh(mSphere, tx = mx, ty = my, tz = wz, sx = 0.92f, sy = 0.9f, sz = 0.86f, colorHex = c)
                        drawMesh(mSphere, tx = mx, ty = my, tz = wz + 0.12f, sx = 0.8f, sy = 0.22f, sz = 0.66f, colorHex = 0xFFFFFBF2.toInt())
                    }
                } else {
                    // Donut factory donut arch with pink icing and sprinkles.
                    drawMesh(mTorusHalf, tx = wx, ty = 0.05f, tz = wz, ry = o.rotY * 57.3f, sx = 1.5f, sy = 1.5f, sz = 2.4f, colorHex = 0xFFE8B56A.toInt())
                    drawMesh(mTorusHalf, tx = wx, ty = 0.05f, tz = wz + 0.55f, ry = o.rotY * 57.3f, sx = 1.42f, sy = 1.42f, sz = 2.3f, colorHex = 0xFFF48FB0.toInt())
                    for (k in 0 until 7) {
                        val a = k * 0.45f
                        val px = wx + cos(a) * 2.2f
                        val py = 0.6f + sin(a) * 2.5f
                        drawMesh(mBox, tx = px, ty = py, tz = wz + 0.95f, rz = k * 45f, sx = 0.34f, sy = 0.10f, sz = 0.09f, colorHex = jellybeanPalette[k % jellybeanPalette.size], unlit = true)
                    }
                }
            }
            ObstacleKind.PEPPERMINT -> drawMesh(mCylinder, tex = texPeppermint, tx = wx, ty = 1.45f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.45f, sy = 0.48f, sz = 1.45f)
            ObstacleKind.GUMMY_BEAR -> drawGummyBear(wx, 0f, wz, 1.05f, o.rotY * 57.3f)
            ObstacleKind.LOLLIPOP -> {
                drawMesh(mCylinder, tx = wx, ty = 1.6f, tz = wz, sx = 0.12f, sy = 3.2f, sz = 0.12f, colorHex = 0xFFFFF8EE.toInt())
                drawMesh(mCylinder, tex = texLolliRed, tx = wx, ty = 3.4f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.05f, sy = 0.28f, sz = 1.05f)
            }
            else -> drawMesh(mBox, tx = wx, ty = 0.8f, tz = wz, sx = 2.2f, sy = 1.6f, sz = 1.4f, colorHex = 0xFFF2C88A.toInt())
        }
    }

    /** Chevron speed pad in the style of the newest three picture levels. */
    private fun drawThemeChevronPad(wx: Float, wz: Float, ti: Int) {
        when (ti) {
            GameCatalog.DONUT_FACTORY_THEME_INDEX -> {
                drawMesh(mBox, tx = wx, ty = 0.10f, tz = wz, sx = 3.0f, sy = 0.12f, sz = 3.5f, colorHex = 0xFF9AA0A8.toInt())
                drawMesh(mBox, tx = wx, ty = 0.16f, tz = wz, sx = 2.5f, sy = 0.10f, sz = 3.0f, colorHex = 0xFFF48FB0.toInt(), unlit = true)
                drawMesh(mBox, tx = wx, ty = 0.15f, tz = wz, sx = 3.4f, sy = 0.05f, sz = 3.9f, colorHex = 0xFFFFD0E0.toInt(), alpha = 0.3f, unlit = true)
                for (c in 0 until 2) {
                    val zc = wz - 0.45f + c * 0.95f
                    for (d in intArrayOf(-1, 1)) {
                        drawMesh(mBox, tx = wx + d * 0.46f, ty = 0.24f, tz = zc, ry = d * 36f, sx = 0.24f, sy = 0.05f, sz = 1.15f, colorHex = 0xFFFFFBF6.toInt(), unlit = true)
                    }
                }
            }
            GameCatalog.COVE_BOARDWALK_THEME_INDEX -> {
                drawMesh(mBox, tx = wx, ty = 0.10f, tz = wz, sx = 2.9f, sy = 0.10f, sz = 3.4f, colorHex = 0xFFE8EEF2.toInt())
                drawMesh(mBox, tx = wx, ty = 0.16f, tz = wz, sx = 2.4f, sy = 0.10f, sz = 2.9f, colorHex = 0xFF3A9EB8.toInt(), unlit = true)
                drawMesh(mBox, tx = wx, ty = 0.15f, tz = wz, sx = 3.3f, sy = 0.05f, sz = 3.8f, colorHex = 0xFF8FE4F2.toInt(), alpha = 0.3f, unlit = true)
                for (c in 0 until 2) {
                    val zc = wz - 0.45f + c * 0.95f
                    for (d in intArrayOf(-1, 1)) {
                        drawMesh(mBox, tx = wx + d * 0.44f, ty = 0.24f, tz = zc, ry = d * 36f, sx = 0.24f, sy = 0.05f, sz = 1.1f, colorHex = if (c == 0) 0xFFFFFBF6.toInt() else 0xFFFFD6EC.toInt(), unlit = true)
                    }
                }
            }
            else -> {
                drawMesh(mBox, tx = wx, ty = 0.10f, tz = wz, sx = 2.9f, sy = 0.10f, sz = 3.4f, colorHex = 0xFFFFFBF6.toInt())
                drawMesh(mBox, tx = wx, ty = 0.16f, tz = wz, sx = 2.4f, sy = 0.10f, sz = 2.9f, colorHex = 0xFFFFD6E8.toInt(), unlit = true)
                drawMesh(mBox, tx = wx, ty = 0.15f, tz = wz, sx = 3.3f, sy = 0.05f, sz = 3.8f, colorHex = 0xFFFFC2E0.toInt(), alpha = 0.3f, unlit = true)
                val cols = intArrayOf(0xFFFF8FB8.toInt(), 0xFFFFD166.toInt(), 0xFF8FD9E8.toInt())
                for (c in 0 until 2) {
                    val zc = wz - 0.45f + c * 0.95f
                    for (d in intArrayOf(-1, 1)) {
                        drawMesh(mBox, tx = wx + d * 0.44f, ty = 0.24f, tz = zc, ry = d * 36f, sx = 0.24f, sy = 0.05f, sz = 1.1f, colorHex = cols[(c + (if (d > 0) 1 else 0)) % cols.size], unlit = true)
                    }
                }
            }
        }
    }

    // ---- New theme skies ----
    /** Bright seaside sky with clouds, rock arches, palm islands and a red-white lighthouse. */
    private fun drawCoveBoardwalkSky(cx: Float, cz: Float) {
        val t = engine.t
        // Warm sun glow top left.
        drawMesh(mSphere, tx = cx - 84f, ty = 88f, tz = cz - 250f, sx = 42f, sy = 42f, sz = 2f, colorHex = 0xFFFFF6D0.toInt(), alpha = 0.32f, unlit = true)
        drawMesh(mSphere, tx = cx - 84f, ty = 88f, tz = cz - 249f, sx = 14f, sy = 14f, sz = 2f, colorHex = 0xFFFFFCE8.toInt(), alpha = 0.9f, unlit = true)
        // Fluffy white clouds.
        val clouds = arrayOf(
            floatArrayOf(-96f, 82f, 16f), floatArrayOf(-24f, 90f, 13f), floatArrayOf(44f, 84f, 17f),
            floatArrayOf(104f, 76f, 14f), floatArrayOf(-140f, 70f, 12f), floatArrayOf(140f, 68f, 12f), floatArrayOf(10f, 74f, 9f)
        )
        for ((i, c) in clouds.withIndex()) {
            val base = c[2]
            val zc = cz - 236f
            drawMesh(mSphere, tx = cx + c[0], ty = c[1], tz = zc, sx = base * 1.6f, sy = base * 0.8f, sz = base * 0.6f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.95f, unlit = true)
            drawMesh(mSphere, tx = cx + c[0] - base * 0.9f, ty = c[1] - 1.5f, tz = zc, sx = base * 1.0f, sy = base * 0.62f, sz = base * 0.55f, colorHex = 0xFFF6FCFF.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mSphere, tx = cx + c[0] + base * 0.95f, ty = c[1] - 1.2f, tz = zc, sx = base * 1.05f, sy = base * 0.64f, sz = base * 0.55f, colorHex = 0xFFF6FCFF.toInt(), alpha = 0.9f, unlit = true)
            drawMesh(mSphere, tx = cx + c[0] + base * 0.15f, ty = c[1] + base * 0.42f, tz = zc, sx = base * 0.9f, sy = base * 0.55f, sz = base * 0.55f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.9f, unlit = true)
        }
        // Distant island with the red-and-white lighthouse on the right.
        val lx = cx + 34f; val lz = cz - 196f
        drawMesh(mSphere, tx = lx, ty = 11f, tz = lz, sx = 26f, sy = 8f, sz = 10f, colorHex = 0xFFE8D2A2.toInt(), alpha = 0.9f, unlit = true)
        drawMesh(mSphere, tx = lx + 12f, ty = 12f, tz = lz, sx = 18f, sy = 9f, sz = 9f, colorHex = 0xFFC8B47E.toInt(), alpha = 0.85f, unlit = true)
        for (k in 0 until 7) {
            val y = 15f + k * 4.4f
            drawMesh(mCylinder, tx = lx, ty = y, tz = lz, sx = 7.4f - k * 0.42f, sy = 4.6f, sz = 7.4f - k * 0.42f, colorHex = if (k % 2 == 0) 0xFFF6F0E8.toInt() else 0xFFE85050.toInt(), unlit = true)
        }
        drawMesh(mCylinder, tx = lx, ty = 48.5f, tz = lz, sx = 6.6f, sy = 2.4f, sz = 6.6f, colorHex = 0xFF4A4A54.toInt(), unlit = true)
        drawMesh(mCylinder, tx = lx, ty = 52.5f, tz = lz, sx = 5.8f, sy = 5.5f, sz = 5.8f, colorHex = 0xFFE85050.toInt(), unlit = true)
        drawMesh(mSphere, tx = lx, ty = 57f, tz = lz, sx = 3.6f, sy = 3.6f, sz = 3.6f, colorHex = 0xFFFFE9A8.toInt(), unlit = true)
        drawMesh(mSphere, tx = lx, ty = 57f, tz = lz - 0.5f, sx = 12f, sy = 12f, sz = 3f, colorHex = 0xFFFFE9A8.toInt(), alpha = 0.22f, unlit = true)
        // Two big sandy rock arches framing the horizon, left and right.
        for (side in intArrayOf(-1, 1)) {
            val ax = cx + side * 86f; val az = cz - 176f
            drawMesh(mSphere, tx = ax - 17f, ty = 22f, tz = az, sx = 16f, sy = 26f, sz = 10f, colorHex = 0xFFD9A878.toInt(), unlit = true)
            drawMesh(mSphere, tx = ax + 17f, ty = 20f, tz = az, sx = 15f, sy = 22f, sz = 10f, colorHex = 0xFFD9A878.toInt(), unlit = true)
            drawMesh(mSphere, tx = ax, ty = 38f, tz = az, sx = 24f, sy = 12f, sz = 10f, colorHex = 0xFFEEC49A.toInt(), unlit = true)
            for (k in 0 until 4) {
                val cc = coralCols[(k + (if (side > 0) 2 else 0)) % coralCols.size]
                drawMesh(mSphere, tx = ax + (k - 1.5f) * 9f, ty = 45f, tz = az + 1f, sx = 4.5f, sy = 5f, sz = 4f, colorHex = cc, unlit = true)
            }
            // Palm silhouettes on the arch.
            drawMesh(mCylinder, tx = ax + side * 12f, ty = 46f, tz = az, rz = -side * 10f, sx = 2.2f, sy = 14f, sz = 2.2f, colorHex = 0xFF8A6A42.toInt(), unlit = true)
            for (k in 0 until 5) {
                val a = k * 1.15f
                drawMesh(mSphere, tx = ax + side * 12f + cos(a) * 8f, ty = 52f + sin(a) * 2f, tz = az + 1f, rz = 24f, sx = 14f, sy = 2.6f, sz = 4f, colorHex = 0xFF4FB86A.toInt(), unlit = true)
            }
        }
        // Distant sea strip and sailing seagulls.
        drawMesh(mBox, tx = cx, ty = 7f, tz = cz - 238f, sx = 360f, sy = 10f, sz = 1f, colorHex = 0xFF57D2E4.toInt(), alpha = 0.8f, unlit = true)
        for (i in 0 until 5) {
            val gx = cx + ((i * 47) % 120 - 60) + sin(t * 0.6f + i) * 8f
            val gy = 66f + (i % 2) * 9f + sin(t * 1.4f + i * 1.3f) * 1.8f
            val gz = cz - 210f
            for (d in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = gx + d * 1.5f, ty = gy + 0.5f, tz = gz, rz = d * 22f, sx = 3.0f, sy = 0.42f, sz = 0.5f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.9f, unlit = true)
            }
        }
    }

    /** Indoor donut factory sky: back wall, glowing windows, roof trusses, hanging lamps, pipes and gears. */
    private fun drawDonutFactorySky(cx: Float, cz: Float) {
        val wallZ = cz - 210f
        // Back wall and upper wall panels.
        drawMesh(mBox, tx = cx, ty = 40f, tz = wallZ, sx = 360f, sy = 130f, sz = 2f, colorHex = 0xFFF2D2B8.toInt(), unlit = true)
        drawMesh(mBox, tx = cx, ty = 74f, tz = wallZ + 1f, sx = 360f, sy = 6f, sz = 2f, colorHex = 0xFFC88A78.toInt(), unlit = true)
        drawMesh(mBox, tx = cx, ty = 22f, tz = wallZ + 1f, sx = 360f, sy = 12f, sz = 2f, colorHex = 0xFFE0B098.toInt(), unlit = true)
        // Arched glowing windows on the left wall of the backdrop.
        for (side in intArrayOf(-1, 1)) {
            for (k in 0 until 2) {
                val wx0 = cx + side * (84f + k * 38f)
                drawMesh(mBox, tx = wx0, ty = 40f, tz = wallZ + 2.5f, sx = 26f, sy = 34f, sz = 1.5f, colorHex = 0xFFFFF3D6.toInt(), unlit = true)
                drawMesh(mSphere, tx = wx0, ty = 57f, tz = wallZ + 2.5f, sx = 26f, sy = 22f, sz = 1.5f, colorHex = 0xFFFFF3D6.toInt(), unlit = true)
                drawMesh(mBox, tx = wx0, ty = 40f, tz = wallZ + 3.2f, sx = 1.4f, sy = 34f, sz = 1.4f, colorHex = 0xFFC88A78.toInt(), unlit = true)
                drawMesh(mBox, tx = wx0, ty = 40f, tz = wallZ + 3.2f, sx = 26f, sy = 1.4f, sz = 1.4f, colorHex = 0xFFC88A78.toInt(), unlit = true)
            }
        }
        // Red-brown roof trusses and cross braces.
        for (k in -2..2) {
            val bx = cx + k * 62f
            drawMesh(mBox, tx = bx, ty = 80f, tz = cz - 190f, sx = 6f, sy = 60f, sz = 5f, colorHex = 0xFF9A5A4E.toInt(), unlit = true)
            drawMesh(mBox, tx = bx + 34f, ty = 70f, tz = cz - 188f, rz = 32f, sx = 5f, sy = 82f, sz = 4f, colorHex = 0xFFA86A5A.toInt(), unlit = true)
            drawMesh(mBox, tx = bx + 34f, ty = 70f, tz = cz - 188f, rz = -32f, sx = 5f, sy = 82f, sz = 4f, colorHex = 0xFFA86A5A.toInt(), unlit = true)
        }
        drawMesh(mBox, tx = cx, ty = 92f, tz = cz - 188f, sx = 360f, sy = 5f, sz = 5f, colorHex = 0xFF8A4A40.toInt(), unlit = true)
        // Big donut gears and pipes on the back wall.
        for (k in 0 until 4) {
            val gx = cx - 60f + k * 40f
            val gy = 34f + (k % 2) * 14f
            val c = if (k % 2 == 0) 0xFFF48FB0.toInt() else 0xFFC88A5E.toInt()
            drawMesh(mTorusFull, tx = gx, ty = gy, tz = wallZ + 3f, sx = 13f, sy = 13f, sz = 4.5f, colorHex = c, alpha = 0.85f, unlit = true)
            drawMesh(mCylinder, tx = gx, ty = gy, tz = wallZ + 3f, rx = 90f, sx = 5f, sy = 2f, sz = 5f, colorHex = 0xFF8A909A.toInt(), unlit = true)
        }
        for (side in intArrayOf(-1, 1)) {
            drawMesh(mBox, tx = cx + side * 138f, ty = 40f, tz = cz - 186f, sx = 7f, sy = 100f, sz = 6f, colorHex = 0xFFA8AEB8.toInt(), unlit = true)
            drawMesh(mBox, tx = cx + side * 100f, ty = 62f, tz = cz - 186f, sx = 80f, sy = 6f, sz = 6f, colorHex = 0xFF9AA0A8.toInt(), unlit = true)
        }
        // Hanging pendant lamps with warm glow.
        for (k in 0 until 5) {
            val lx = cx - 112f + k * 56f
            val ly = 52f + (k % 2) * 8f
            val lz = cz - 168f + (k % 2) * 6f
            drawMesh(mBox, tx = lx, ty = ly + 13f, tz = lz, sx = 1.2f, sy = 26f, sz = 1.2f, colorHex = 0xFF4A3A34.toInt(), unlit = true)
            drawMesh(mCylinder, tx = lx, ty = ly, tz = lz, sx = 13f, sy = 5f, sz = 13f, colorHex = 0xFF6B4A44.toInt(), unlit = true)
            drawMesh(mSphere, tx = lx, ty = ly - 3.2f, tz = lz, sx = 5.2f, sy = 4.4f, sz = 5.2f, colorHex = 0xFFFFE9B8.toInt(), unlit = true)
            drawMesh(mSphere, tx = lx, ty = ly - 4f, tz = lz, sx = 26f, sy = 20f, sz = 16f, colorHex = 0xFFFFD08A.toInt(), alpha = 0.2f, unlit = true)
        }
        // Far doorway arch with warm light.
        drawMesh(mBox, tx = cx, ty = 30f, tz = wallZ + 2f, sx = 34f, sy = 44f, sz = 1.6f, colorHex = 0xFFFFE9C8.toInt(), unlit = true)
        drawMesh(mSphere, tx = cx, ty = 52f, tz = wallZ + 2f, sx = 34f, sy = 24f, sz = 1.6f, colorHex = 0xFFFFE9C8.toInt(), unlit = true)
    }

    /** Pastel city sky with clouds and a skyline of cream-topped patisserie towers. */
    private fun drawPatisserieCitySky(cx: Float, cz: Float) {
        val t = engine.t
        // Soft sun top right.
        drawMesh(mSphere, tx = cx + 78f, ty = 86f, tz = cz - 250f, sx = 44f, sy = 44f, sz = 2f, colorHex = 0xFFFFF6D8.toInt(), alpha = 0.35f, unlit = true)
        drawMesh(mSphere, tx = cx + 78f, ty = 86f, tz = cz - 249f, sx = 14f, sy = 14f, sz = 2f, colorHex = 0xFFFFFBE8.toInt(), alpha = 0.9f, unlit = true)
        // Puffy pastel clouds.
        val clouds = arrayOf(floatArrayOf(-92f, 84f, 13f), floatArrayOf(-30f, 92f, 10f), floatArrayOf(40f, 88f, 12f), floatArrayOf(106f, 80f, 11f), floatArrayOf(-140f, 72f, 10f))
        for ((i, c) in clouds.withIndex()) {
            val base = c[2]
            val zc = cz - 238f
            val col = if (i % 2 == 0) 0xFFFFFFFF.toInt() else 0xFFFFE6F2.toInt()
            drawMesh(mSphere, tx = cx + c[0], ty = c[1], tz = zc, sx = base * 1.6f, sy = base * 0.8f, sz = base * 0.6f, colorHex = col, alpha = 0.9f, unlit = true)
            drawMesh(mSphere, tx = cx + c[0] - base * 0.9f, ty = c[1] - 1.5f, tz = zc, sx = base * 1.0f, sy = base * 0.62f, sz = base * 0.55f, colorHex = col, alpha = 0.85f, unlit = true)
            drawMesh(mSphere, tx = cx + c[0] + base * 0.95f, ty = c[1] - 1.2f, tz = zc, sx = base * 1.05f, sy = base * 0.64f, sz = base * 0.55f, colorHex = col, alpha = 0.85f, unlit = true)
        }
        // Distant skyline of pastel towers with cream tops and macaron spires.
        val cols = intArrayOf(0xFFFFC8E0.toInt(), 0xFFC8E4FA.toInt(), 0xFFE4D0FA.toInt(), 0xFFD0F2E2.toInt(), 0xFFFFF0C8.toInt(), 0xFFF8C8A8.toInt())
        for (i in -9..9) {
            if (i == 0) continue
            val x = cx + i * 17f + (if (i % 2 == 0) 3f else -2f)
            val dist = kotlin.math.abs(i)
            val h = (28f + ((i * 37).let { if (it < 0) -it else it } % 34)).toFloat() + (if (dist > 3) 14f else 0f)
            val w = 11f + (dist % 3) * 2f
            val c = cols[Math.floorMod(i, cols.size)]
            val z = cz - 214f + (dist % 2) * 5f
            drawMesh(mBox, tx = x, ty = 12f + h * 0.5f, tz = z, sx = w, sy = h, sz = 8f, colorHex = c, alpha = 0.92f, unlit = true)
            drawMesh(mBox, tx = x, ty = 12f + h + 1.2f, tz = z, sx = w + 1.6f, sy = 2.4f, sz = 8.6f, colorHex = 0xFFFFFBF6.toInt(), alpha = 0.95f, unlit = true)
            for (k in 0 until 3) {
                val r = 3.4f - k * 0.8f
                drawMesh(mSphere, tx = x, ty = 12f + h + 3.4f + k * 2.6f, tz = z, sx = r, sy = 2.8f, sz = 6f, colorHex = if (i % 3 == 0) 0xFFFFD6EC.toInt() else 0xFFFFFBF6.toInt(), alpha = 0.95f, unlit = true)
            }
            if (i % 3 == 0) {
                drawMesh(mSphere, tx = x, ty = 12f + h + 10.4f, tz = z, sx = 2.2f, sy = 2.2f, sz = 4f, colorHex = 0xFFFF8FB8.toInt(), alpha = 0.95f, unlit = true)
            }
            for (k in 0 until 4) {
                drawMesh(mBox, tx = x, ty = 14f + k * (h * 0.22f), tz = z + 4.2f, sx = w - 3f, sy = 1.6f, sz = 0.6f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
            }
        }
        // Floating pastel petals in the sky.
        for (i in 0 until 14) {
            val px = cx + ((i * 43) % 170 - 85) + sin(t * 0.5f + i) * 4f
            val py = 58f + (i * 29 % 34) + sin(t * 0.8f + i) * 1.5f
            drawMesh(mBox, tx = px, ty = py, tz = cz - 198f, ry = (t * 40f + i * 30f) % 360f, rz = 25f, sx = 2.2f, sy = 0.4f, sz = 1.3f, colorHex = if (i % 2 == 0) 0xFFFFC2DC.toInt() else 0xFFFFF0F8.toInt(), alpha = 0.75f, unlit = true)
        }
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
        if (GameCatalog.isCrystalTheme(ti)) {
            // Drifting crystal motes / prism sparkles inside the crystal worlds.
            val theme = GameCatalog.THEMES[ti]
            val cols = intArrayOf(theme.rail, theme.hurdle, 0xFFFFFFFF.toInt())
            for (i in 0 until 30) {
                val side = if (i % 2 == 0) -1f else 1f
                val rise = (t * 0.85f + i * 0.61f) % 5.5f
                val k = rise / 5.5f
                val x = cx + side * (7f + ((i * 9) % 16)) + sin(t * 0.8f + i) * 0.5f
                val z = cz - 4f - ((i * 17) % 54)
                val y = 1.6f + rise
                val tw = 0.5f + 0.5f * sin(t * 2.6f + i * 1.4f)
                val ms = 0.13f + 0.10f * tw
                drawMesh(mCrystal, tx = x, ty = y, tz = z, ry = (t * 75f + i * 43f) % 360f, sx = ms, sy = ms * 1.8f, sz = ms, colorHex = cols[i % cols.size], alpha = (1f - k) * (0.35f + 0.55f * tw), unlit = true)
            }
            GLES30.glDepthMask(true)
            return
        }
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
            GameCatalog.GUMMY_JUNGLE_THEME_INDEX -> {
                // Floating fireflies and drifting jellybean sparkles in the jungle air.
                val cols = intArrayOf(0xFFFFF3A0.toInt(), 0xFFB8FF6B.toInt(), 0xFFFFB0D0.toInt())
                for (i in 0 until 22) {
                    val x = cx + (((i * 43) % 46) - 23) * 1.05f + sin(t * 0.8f + i * 1.1f) * 1.4f
                    val z = cz - 5f - ((i * 19) % 52)
                    val y = 2.0f + 4.5f * (0.5f + 0.5f * sin(t * 0.9f + i * 1.7f))
                    val tw = 0.5f + 0.5f * sin(t * 2.6f + i)
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.10f + 0.06f * tw, sy = 0.10f + 0.06f * tw, sz = 0.10f + 0.06f * tw, colorHex = cols[i % cols.size], alpha = 0.35f + 0.5f * tw, unlit = true)
                }
            }
            GameCatalog.CHURRO_CANYON_THEME_INDEX -> {
                // Warm sugar sparkles drifting across the canyon.
                val cols = intArrayOf(0xFFFFF0D0.toInt(), 0xFFFFD08A.toInt(), 0xFFFFFFFF.toInt())
                for (i in 0 until 26) {
                    val x = cx + (((i * 37) % 48) - 24) * 1.05f + sin(t * 0.6f + i) * 1.0f
                    val z = cz - 5f - ((i * 21) % 50)
                    val y = 1.2f + 6f * (0.5f + 0.5f * sin(t * 0.7f + i * 2.1f))
                    val tw = 0.5f + 0.5f * sin(t * 2.2f + i * 1.3f)
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.09f + 0.07f * tw, sy = 0.09f + 0.07f * tw, sz = 0.09f + 0.07f * tw, colorHex = cols[i % cols.size], alpha = 0.3f + 0.45f * tw, unlit = true)
                }
            }
            GameCatalog.PANCAKE_HILLS_THEME_INDEX -> {
                // Falling autumn leaves and soft golden dust.
                val cols = intArrayOf(0xFFE8742B.toInt(), 0xFFF2B33D.toInt(), 0xFFD94A2B.toInt(), 0xFFFFD98A.toInt())
                for (i in 0 until 30) {
                    val fall = (t * (1.2f + (i % 3) * 0.35f) + i * 0.71f) % 11f
                    val x = cx + (((i * 39) % 46) - 23) * 1.05f + sin(t * 0.9f + i * 1.4f) * 1.6f
                    val z = cz - 5f - ((i * 17) % 48)
                    val y = 11f - fall
                    val tw = 0.5f + 0.5f * sin(t * 2.0f + i)
                    if (i % 3 == 0) {
                        drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 50f + i * 37f) % 360f, rz = 25f, sx = 0.26f, sy = 0.04f, sz = 0.16f, colorHex = cols[i % cols.size], alpha = 0.7f + 0.25f * tw, unlit = true)
                    } else {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.09f + 0.05f * tw, sy = 0.09f + 0.05f * tw, sz = 0.09f + 0.05f * tw, colorHex = cols[i % cols.size], alpha = 0.3f + 0.45f * tw, unlit = true)
                    }
                }
            }
            GameCatalog.COTTON_CARNIVAL_THEME_INDEX -> {
                // Drifting pastel confetti and sparkles over the cloud banks.
                val cols = intArrayOf(0xFFFF8FC4.toInt(), 0xFF8FDFFF.toInt(), 0xFFFFE27A.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt())
                for (i in 0 until 34) {
                    val x = cx + (((i * 41) % 48) - 24) * 1.05f + sin(t * 0.7f + i * 1.2f) * 1.5f
                    val z = cz - 4f - ((i * 13) % 50)
                    val y = 1.5f + (((t * (0.7f + (i % 3) * 0.25f) + i * 0.9f) % 9f))
                    val tw = 0.5f + 0.5f * sin(t * 2.5f + i * 1.5f)
                    if (i % 2 == 0) {
                        drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 70f + i * 43f) % 360f, rz = 30f, sx = 0.18f, sy = 0.04f, sz = 0.12f, colorHex = cols[i % cols.size], alpha = 0.75f + 0.2f * tw, unlit = true)
                    } else {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.10f + 0.06f * tw, sy = 0.10f + 0.06f * tw, sz = 0.10f + 0.06f * tw, colorHex = cols[i % cols.size], alpha = 0.35f + 0.45f * tw, unlit = true)
                    }
                }
            }
            GameCatalog.COVE_BOARDWALK_THEME_INDEX -> {
                // Bubbles, sea sparkles and tiny floating hearts over the boardwalk.
                val cols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFC8F6FF.toInt(), 0xFFFFD6EC.toInt())
                for (i in 0 until 26) {
                    val x = cx + (((i * 43) % 48) - 24) * 1.05f + sin(t * 0.7f + i * 1.2f) * 1.0f
                    val z = cz - 5f - ((i * 17) % 52)
                    val y = 0.8f + (((t * (0.4f + (i % 3) * 0.2f) + i * 0.8f) % 8f))
                    val tw = 0.5f + 0.5f * sin(t * 2.2f + i)
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.12f + 0.06f * tw, sy = 0.12f + 0.06f * tw, sz = 0.12f + 0.06f * tw, colorHex = cols[i % cols.size], alpha = 0.32f + 0.34f * tw, unlit = true)
                }
            }
            GameCatalog.DONUT_FACTORY_THEME_INDEX -> {
                // Rainbow sprinkles drifting down through the factory air.
                val cols = intArrayOf(0xFFF48FB0.toInt(), 0xFFFFE066.toInt(), 0xFF7FD8E8.toInt(), 0xFFB6E8B0.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt())
                for (i in 0 until 30) {
                    val fall = (t * (1.1f + (i % 3) * 0.3f) + i * 0.67f) % 10f
                    val x = cx + (((i * 37) % 46) - 23) * 1.05f + sin(t * 0.6f + i) * 0.5f
                    val z = cz - 4f - ((i * 19) % 48)
                    val y = 10.5f - fall
                    drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 80f + i * 41f) % 360f, rz = 50f + (i % 3) * 20f, sx = 0.24f, sy = 0.08f, sz = 0.08f, colorHex = cols[i % cols.size], unlit = true)
                }
            }
            GameCatalog.PATISSERIE_CITY_THEME_INDEX -> {
                // Soft pastel confetti and cream sparkles floating along the street.
                val cols = intArrayOf(0xFFFFA6CE.toInt(), 0xFF9FD8F2.toInt(), 0xFFFFE08A.toInt(), 0xFFC7A6FF.toInt(), 0xFFFFFFFF.toInt())
                for (i in 0 until 28) {
                    val x = cx + (((i * 41) % 46) - 23) * 1.05f + sin(t * 0.6f + i * 1.3f) * 1.2f
                    val z = cz - 5f - ((i * 17) % 50)
                    val y = 1.0f + (((t * (0.5f + (i % 3) * 0.2f) + i * 0.9f) % 9f))
                    val tw = 0.5f + 0.5f * sin(t * 2.0f + i)
                    drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 55f + i * 37f) % 360f, rz = 30f, sx = 0.22f, sy = 0.05f, sz = 0.14f, colorHex = cols[i % cols.size], alpha = 0.65f + 0.25f * tw, unlit = true)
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
            GameCatalog.FROST_GROTTO_THEME_INDEX -> {
                // Falling snowflakes and icy sparkles around the track.
                val cols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFB8E8FF.toInt(), 0xFF9FD0FF.toInt())
                for (i in 0 until 34) {
                    val fall = (t * (0.9f + (i % 3) * 0.3f) + i * 0.71f) % 12f
                    val x = cx + (((i * 47) % 52) - 26) * 0.95f + sin(t * 0.7f + i) * 1.2f
                    val z = cz - 4f - ((i * 19) % 54)
                    val y = 12f - fall
                    val tw = 0.5f + 0.5f * sin(t * 2.2f + i * 1.3f)
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.22f + 0.10f * tw, sy = 0.22f + 0.10f * tw, sz = 0.22f + 0.10f * tw, colorHex = if (i % 5 == 0) 0xFF7AD8FF.toInt() else cols[i % cols.size], alpha = 0.55f + 0.3f * tw, unlit = true)
                    if (i % 8 == 0) {
                        drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 50f + i * 37f) % 360f, sx = 0.42f, sy = 0.08f, sz = 0.08f, colorHex = 0xFFFFFFFF.toInt(), alpha = 0.55f, unlit = true)
                    }
                }
            }
            GameCatalog.CLOUD_KINGDOM_THEME_INDEX -> {
                // Pastel sparkles and soft petals drifting upward on the breeze.
                val cols = intArrayOf(0xFFFF9EC4.toInt(), 0xFFFFE08A.toInt(), 0xFF9FDCFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFC7A6FF.toInt())
                for (i in 0 until 30) {
                    val rise = (t * (0.6f + (i % 3) * 0.25f) + i * 0.67f) % 9f
                    val x = cx + (((i * 43) % 50) - 25) * 1.0f + sin(t * 0.8f + i * 1.2f) * 1.6f
                    val z = cz - 5f - ((i * 17) % 50)
                    val y = 0.8f + rise
                    val tw = 0.5f + 0.5f * sin(t * 2.4f + i)
                    if (i % 4 == 0) {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.34f, sy = 0.34f, sz = 0.36f, colorHex = cols[i % cols.size], alpha = 0.55f + 0.3f * tw, unlit = true)
                    } else {
                        drawMesh(mBox, tx = x, ty = y, tz = z, ry = (t * 65f + i * 41f) % 360f, rz = 32f, sx = 0.24f, sy = 0.06f, sz = 0.14f, colorHex = cols[i % cols.size], alpha = 0.55f + 0.3f * tw, unlit = true)
                    }
                }
            }
            GameCatalog.MUSHROOM_GROVE_THEME_INDEX -> {
                // Fireflies and glowing spores floating through the grove.
                val cols = intArrayOf(0xFFB07CFF.toInt(), 0xFF5AD8FF.toInt(), 0xFFFF7AD0.toInt(), 0xFFFFE066.toInt())
                for (i in 0 until 36) {
                    val k = (i % 6) / 6f
                    val x = cx + (((i * 41) % 48) - 24) * 1.05f + sin(t * 0.7f + i * 1.1f) * 1.6f
                    val z = cz - 4f - ((i * 21) % 52)
                    val y = 0.6f + k * 6.5f + sin(t * 1.1f + i) * 0.5f
                    val tw = 0.5f + 0.5f * sin(t * 2.8f + i * 1.5f)
                    val col = cols[i % cols.size]
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.22f + 0.12f * tw, sy = 0.22f + 0.12f * tw, sz = 0.22f + 0.12f * tw, colorHex = col, alpha = 0.4f + 0.5f * tw, unlit = true)
                    if (i % 5 == 0) {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 1.0f + tw, sy = 1.0f + tw, sz = 1.0f + tw, colorHex = col, alpha = 0.12f, unlit = true)
                    }
                }
            }
            GameCatalog.RAINBOW_FALLS_THEME_INDEX -> {
                // Rainbow gems and water sparkles drifting beside the falls.
                val cols = intArrayOf(0xFFFF6AC8.toInt(), 0xFFFFD166.toInt(), 0xFF6AE8C8.toInt(), 0xFF5AC8FF.toInt(), 0xFFB07CFF.toInt())
                for (i in 0 until 32) {
                    val rise = (t * (0.8f + (i % 3) * 0.3f) + i * 0.63f) % 10f
                    val x = cx + (((i * 47) % 50) - 25) * 1.0f + sin(t * 0.7f + i) * 1.2f
                    val z = cz - 4f - ((i * 23) % 52)
                    val y = 0.8f + rise
                    val tw = 0.5f + 0.5f * sin(t * 2.6f + i)
                    val col = cols[i % cols.size]
                    if (i % 3 == 0) {
                        drawMesh(mCrystal, tx = x, ty = y, tz = z, rz = 12f * sin(t + i), sx = 0.20f, sy = 0.34f, sz = 0.20f, colorHex = col, alpha = 0.6f + 0.3f * tw, unlit = true)
                    } else {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.20f + 0.10f * tw, sy = 0.20f + 0.10f * tw, sz = 0.20f + 0.10f * tw, colorHex = col, alpha = 0.5f + 0.4f * tw, unlit = true)
                    }
                }
            }
            GameCatalog.STARLIGHT_DREAMLAND_THEME_INDEX -> {
                // Twinkling golden stars and pastel sparkles falling slowly.
                val cols = intArrayOf(0xFFFFE066.toInt(), 0xFFFFB0E0.toInt(), 0xFFB0C8FF.toInt(), 0xFFFFFFFF.toInt())
                for (i in 0 until 34) {
                    val fall = (t * (0.5f + (i % 3) * 0.22f) + i * 0.69f) % 11f
                    val x = cx + (((i * 43) % 52) - 26) * 0.95f + sin(t * 0.6f + i * 1.2f) * 1.4f
                    val z = cz - 4f - ((i * 19) % 52)
                    val y = 11.5f - fall
                    val tw = 0.5f + 0.5f * sin(t * 2.6f + i * 1.4f)
                    val col = cols[i % cols.size]
                    drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.26f + 0.14f * tw, sy = 0.26f + 0.14f * tw, sz = 0.22f, colorHex = col, alpha = 0.5f + 0.4f * tw, unlit = true)
                    if (i % 4 == 0) {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 1.2f + tw, sy = 1.2f + tw, sz = 0.6f, colorHex = col, alpha = 0.14f, unlit = true)
                    }
                }
            }
            in GameCatalog.NEW_SETS_THEME_FIRST..80 -> {
                // Each illustrated biome gets subtle ambient sparkles from its own color palette.
                val palette = GameCatalog.THEMES[ti].sprinkles
                for (i in 0 until 28) {
                    val rise = (t * (0.55f + (i % 4) * 0.12f) + i * 0.73f) % 8f
                    val x = cx + (((i * 43) % 48) - 24) * 1.0f + sin(t * 0.65f + i) * 0.9f
                    val z = cz - 4f - ((i * 19) % 52)
                    val y = 0.8f + rise
                    val twinkle = 0.45f + 0.55f * sin(t * 2.1f + i * 1.4f)
                    val size = 0.09f + 0.07f * twinkle
                    drawMesh(
                        mSphere, tx = x, ty = y, tz = z,
                        sx = size, sy = size, sz = size,
                        colorHex = palette[i % palette.size],
                        alpha = 0.28f + 0.42f * twinkle,
                        unlit = true
                    )
                }
            }
            GameCatalog.CELESTIAL_TEMPLE_THEME_INDEX -> {
                // Rising cyan rune motes and golden dust.
                val cols = intArrayOf(0xFF58E0FF.toInt(), 0xFFFFE08A.toInt(), 0xFFFFF3C0.toInt(), 0xFFC48CFF.toInt())
                for (i in 0 until 32) {
                    val rise = (t * (0.8f + (i % 3) * 0.3f) + i * 0.73f) % 9f
                    val x = cx + (((i * 41) % 50) - 25) * 1.05f + sin(t * 0.6f + i) * 1.2f
                    val z = cz - 4f - ((i * 17) % 52)
                    val y = 0.7f + rise
                    val tw = 0.5f + 0.5f * sin(t * 2.4f + i * 1.2f)
                    val col = cols[i % cols.size]
                    if (i % 4 == 0) {
                        drawMesh(mBox, tx = x, ty = y, tz = z, ry = 45f, rz = 45f, sx = 0.26f, sy = 0.26f, sz = 0.10f, colorHex = col, alpha = 0.55f + 0.35f * tw, unlit = true)
                    } else {
                        drawMesh(mSphere, tx = x, ty = y, tz = z, sx = 0.22f + 0.10f * tw, sy = 0.22f + 0.10f * tw, sz = 0.22f + 0.10f * tw, colorHex = col, alpha = 0.45f + 0.4f * tw, unlit = true)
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
    private fun drawHeroBall(base: FloatArray, eye: HeroEye, dark: Boolean, blinkScale: Float = 1f) {
        val r = eye.radius
        val local = FloatArray(16)
        val child = FloatArray(16)
        val childMvp = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        if (dark) {
            Matrix.translateM(local, 0, eye.x - eye.nx * r * 0.45f, eye.y - eye.ny * r * 0.45f, eye.z - eye.nz * r * 0.45f)
            Matrix.rotateM(local, 0, GltfMeshLoader.EYE_TILT_DEG, eye.nx, eye.ny, eye.nz)
            Matrix.scaleM(local, 0, r * 0.95f, r * 1.15f * blinkScale, r * 0.95f)
            GLES30.glUniform4f(uColor, 0x2A / 255f, 0x21 / 255f, 0x42 / 255f, 1f)
            GLES30.glUniform1f(uUnlit, 0f)
        } else {
            Matrix.translateM(
                local, 0,
                eye.x + eye.nx * r * 0.60f - r * 0.12f,
                eye.y + eye.ny * r * 0.60f + r * 0.36f,
                eye.z + eye.nz * r * 0.60f - r * 0.16f
            )
            Matrix.scaleM(local, 0, r * 0.26f, r * 0.26f * blinkScale, r * 0.26f)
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

    /**
     * Pet companion: a small distinct 3D buddy following beside the runner.
     * While running it curls up and spin-dashes (original rolling pose from
     * [PetSpinDashState]): every body part orbits the pet center about the
     * forward axis, with squash/stretch and speed-line trail behind it.
     * Gameplay and the pet's follow position are unchanged.
     */
    private fun drawPet() {
        val pet = engine.activePet
        val x = engine.petX; val y = engine.petY; val z = engine.petZ
        val s = pet.scale
        val pose = engine.petSpinPose
        // Idle bob squash fades out as the spin-dash squash takes over.
        val squash = 1f + kotlin.math.sin(engine.t * pet.bobSpeed * 2f) * 0.06f * (1f - pose.curl)

        // Draw one body part from its pet-local offset, rolled about the
        // center. Offsets and part sizes take the pose squash/stretch, and
        // the part itself rotates with the roll.
        fun part(
            mesh: GpuMesh, dx: Float, dy: Float, dz: Float,
            sx: Float, sy: Float, sz: Float, colorHex: Int,
            alpha: Float = 1f, unlit: Boolean = false,
            rxExtra: Float = 0f, ry: Float = 0f, rz: Float = 0f
        ) {
            val localY = dy * pose.scaleY
            val localZ = dz * pose.scaleZ
            drawMesh(
                mesh,
                tx = x + dx * pose.scaleX,
                ty = y + PetSpinDashMath.rotateOffsetY(localY, localZ, pose.angleRad),
                tz = z + PetSpinDashMath.rotateOffsetZ(localY, localZ, pose.angleRad),
                rx = pose.angleDeg + rxExtra, ry = ry, rz = rz,
                sx = sx * pose.scaleX, sy = sy * pose.scaleY, sz = sz * pose.scaleZ,
                colorHex = colorHex, alpha = alpha, unlit = unlit
            )
        }
        fun glow(dx: Float, dy: Float, dz: Float, scale: Float, colorHex: Int, alpha: Float) {
            val localY = dy * pose.scaleY
            val localZ = dz * pose.scaleZ
            drawGlow(
                mSphere,
                x + dx * pose.scaleX,
                y + PetSpinDashMath.rotateOffsetY(localY, localZ, pose.angleRad),
                z + PetSpinDashMath.rotateOffsetZ(localY, localZ, pose.angleRad),
                s * scale, s * scale, s * scale, colorHex, alpha
            )
        }

        // Shadow (stretches a little along the road while rolling fast)
        drawMesh(mCircle, tx = x, ty = PhysicsConfig.groundY(x) + 0.03f, tz = z, rx = -90f,
            sx = s * 0.9f, sy = s * 0.9f * (1f + pose.curl * 0.35f), sz = 1f,
            colorHex = 0x8A3B66, alpha = 0.16f + pose.curl * 0.06f, unlit = true)

        // Ground-painted trail behind the rolling pet: flat stamps on the
        // track surface following the pet, tapering and fading with age.
        // (Was floating speed-lines at body height; now it paints the ground
        // like the runner trail, with no ground clipping.)
        if (pose.trailParticleCount > 0) {
            for (i in 0 until pose.trailParticleCount) {
                val phaseRaw = engine.t * (2f + 3f * pose.trailIntensity) + i * 0.37f
                val phase = phaseRaw - floor(phaseRaw)
                val tz = z + s * (1.0f + phase * 3.6f)
                val (taperW, taperA) = RushFeatures.groundTrailTaper(1f - phase)
                drawMesh(
                    mPlane,
                    tx = x + sin(i * 2.39f) * s * 0.30f * taperW,
                    ty = PhysicsConfig.groundY(x) + 0.05f,
                    tz = tz, rx = 90f,
                    sx = s * 1.15f * taperW, sy = s * 1.7f * taperW, sz = 1f,
                    colorHex = pet.accent,
                    alpha = taperA * 0.55f * pose.trailIntensity,
                    unlit = true
                )
            }
        }

        // Approved Companion Puffle variants use their real bundled GLB
        // instead of the generic procedural round-pet placeholder.
        val companionAsset = pet.modelAsset
        if (companionAsset.startsWith("models/companion_") && companionAsset.endsWith(".glb")) {
            val info = GltfMeshLoader.loadModelFromAsset(context, companionAsset)
            if (info != null) {
                val companionMesh = companionModelMeshes.getOrPut(companionAsset) {
                    GpuMesh(info.mesh)
                }
                val companionTexture = companionModelTextures.getOrPut(companionAsset) {
                    info.baseColor?.let {
                        GlHelper.uploadTexture(it, repeat = false, recycleAfter = false)
                    } ?: 0
                }
                val localY = info.offsetY * s * info.scale
                val localZ = info.offsetZ * s * info.scale
                drawMesh(
                    companionMesh,
                    tex = companionTexture,
                    tx = x + info.offsetX * s * info.scale,
                    ty = y + PetSpinDashMath.rotateOffsetY(localY, localZ, pose.angleRad),
                    tz = z + PetSpinDashMath.rotateOffsetZ(localY, localZ, pose.angleRad),
                    rx = pose.angleDeg,
                    sx = s * info.scale * pose.scaleX,
                    sy = s * info.scale * pose.scaleY,
                    sz = s * info.scale * pose.scaleZ,
                    colorHex = 0xFFFFFF
                )
                return
            }
        }

        // ---- Original procedural 3D pets (27 distinct body designs) ----
        // Each kind builds its own model from spheres/boxes/cones/cylinders/
        // tori/crystals: different body shape, ears/horns/wings/tails and
        // accessories. All parts go through part()/glow(), so bobbing and
        // the spin-dash roll apply exactly like the classic round pets.
        fun eyes(dx: Float, dy: Float, dz: Float, r: Float, colorHex: Int = 0x241A33) {
            for (side in intArrayOf(-1, 1)) {
                part(mSphere, side * dx, dy, dz, r, r * 1.25f, r * 0.8f, colorHex, unlit = true)
            }
        }
        fun cheeks(dx: Float, dy: Float, dz: Float, r: Float, colorHex: Int) {
            for (side in intArrayOf(-1, 1)) {
                part(mSphere, side * dx, dy, dz, r, r * 0.7f, r * 0.5f, colorHex, alpha = 0.85f, unlit = true)
            }
        }
        val flap = sin(engine.t * 10f) * 28f
        val flutter = sin(engine.t * 26f) * 35f
        val sway = sin(engine.t * 4f) * 0.12f
        when (pet.body) {
            PetBodyKind.ROUND -> Unit // classic body below
            PetBodyKind.DRAGON -> {
                part(mSphere, 0f, -s * 0.1f, s * 0.25f, s * 0.85f, s * 0.8f, s * 1.15f, pet.color) // long body
                part(mSphere, 0f, s * 0.35f, -s * 0.95f, s * 0.62f, s * 0.55f, s * 0.62f, pet.color) // head
                part(mBox, 0f, s * 0.18f, -s * 1.5f, s * 0.42f, s * 0.3f, s * 0.45f, pet.accent) // snout
                part(mSphere, 0f, -s * 0.35f, -s * 0.35f, s * 0.55f, s * 0.55f, s * 0.8f, 0xFFF3C4) // belly
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * s * 0.42f, s * 0.95f, -s * 0.85f, s * 0.18f, s * 0.55f, s * 0.18f, pet.accent, rz = -side * 18f) // horns
                    part(mSphere, side * s * 1.25f, s * 0.55f, s * 0.35f, s * 0.85f, s * 0.12f, s * 0.55f, pet.accent, rz = side * (22f + flap * 0.4f)) // wings
                    part(mSphere, side * s * 0.55f, -s * 0.85f, -s * 0.4f, s * 0.28f, s * 0.3f, s * 0.4f, pet.color) // feet
                }
                for (i in 0..2) part(mCone, 0f, s * (0.72f - i * 0.14f), s * (-0.5f + i * 0.55f), s * 0.2f, s * 0.42f, s * 0.2f, pet.accent) // back spikes
                part(mCone, 0f, -s * 0.15f, s * 1.75f, s * 0.34f, s * 1.1f, s * 0.34f, pet.color, rxExtra = 105f) // tail
                part(mCone, 0f, s * 0.05f, s * 2.35f, s * 0.3f, s * 0.55f, s * 0.12f, pet.accent, rxExtra = 90f) // tail spade
                eyes(s * 0.3f, s * 0.5f, -s * 1.48f, s * 0.11f)
                return
            }
            PetBodyKind.UNICORN -> {
                part(mSphere, 0f, -s * 0.15f, s * 0.3f, s * 0.8f, s * 0.75f, s * 1.1f, pet.color) // body
                part(mSphere, 0f, s * 0.45f, -s * 0.9f, s * 0.58f, s * 0.6f, s * 0.62f, pet.color) // head
                part(mSphere, 0f, s * 0.28f, -s * 1.45f, s * 0.36f, s * 0.3f, s * 0.4f, 0xFFFFFF) // muzzle
                part(mCone, 0f, s * 1.35f, -s * 1.05f, s * 0.17f, s * 0.85f, s * 0.17f, 0xFFD166, rxExtra = -16f, unlit = true) // horn
                glow(0f, s * 1.5f, -s * 1.1f, 1.3f, 0xFFD166, 0.2f)
                val mane = intArrayOf(0xFF6FC4, 0xFFD166, 0x7AF0FF, 0xB07CFF)
                for (i in 0..3) part(mSphere, 0f, s * (0.95f - i * 0.34f), s * (-0.55f + i * 0.3f), s * 0.34f, s * 0.42f, s * 0.34f, mane[i]) // rainbow mane
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * s * 0.4f, s * 1.0f, -s * 0.8f, s * 0.18f, s * 0.45f, s * 0.18f, pet.color, rz = -side * 14f) // ears
                    part(mCylinder, side * s * 0.45f, -s * 0.95f, -s * 0.45f, s * 0.2f, s * 0.55f, s * 0.2f, pet.color) // front legs
                    part(mCylinder, side * s * 0.45f, -s * 0.95f, s * 0.95f, s * 0.2f, s * 0.55f, s * 0.2f, pet.color) // back legs
                    part(mSphere, side * s * 0.45f, -s * 1.25f, -s * 0.45f, s * 0.22f, s * 0.14f, s * 0.22f, pet.accent) // hooves
                }
                for (i in 0..2) part(mSphere, sway * s, s * (0.25f - i * 0.4f), s * (1.45f + i * 0.12f), s * 0.3f, s * 0.45f, s * 0.3f, mane[i + 1]) // tail
                eyes(s * 0.28f, s * 0.58f, -s * 1.42f, s * 0.11f)
                cheeks(s * 0.42f, s * 0.32f, -s * 1.38f, s * 0.14f, 0xFF9AD5)
                return
            }
            PetBodyKind.PHOENIX -> {
                part(mSphere, 0f, 0f, s * 0.15f, s * 0.72f, s * 0.85f, s * 0.95f, pet.color) // teardrop body
                part(mSphere, 0f, s * 0.72f, -s * 0.55f, s * 0.5f, s * 0.48f, s * 0.5f, pet.color) // head
                part(mCone, 0f, s * 0.62f, -s * 1.15f, s * 0.2f, s * 0.55f, s * 0.2f, pet.accent, rxExtra = -95f) // beak
                for (i in -1..1) part(mCone, i * s * 0.28f, s * 1.3f, -s * 0.45f, s * 0.16f, s * (0.7f - abs(i) * 0.18f), s * 0.16f, pet.accent, rz = -i * 22f, unlit = true) // crest flames
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 1.15f, s * 0.35f, s * 0.25f, s * 0.9f, s * 0.14f, s * 0.6f, pet.accent, rz = side * (30f + flap)) // wings
                    part(mSphere, side * s * 1.35f, s * 0.05f, s * 0.55f, s * 0.7f, s * 0.12f, s * 0.45f, 0xE83A5C, rz = side * (18f + flap)) // wing tips
                }
                for (i in -2..2) part(mCone, i * s * 0.3f, -s * 0.35f, s * 1.55f, s * 0.18f, s * (1.25f - abs(i) * 0.2f), s * 0.1f, if (i % 2 == 0) pet.accent else 0xE83A5C, rxExtra = 115f, rz = -i * 12f, unlit = true) // tail feathers
                glow(0f, 0f, s * 0.4f, 2.4f, pet.accent, 0.16f)
                eyes(s * 0.24f, s * 0.82f, -s * 1.0f, s * 0.1f)
                return
            }
            PetBodyKind.KITSUNE -> {
                part(mSphere, 0f, -s * 0.15f, s * 0.3f, s * 0.78f, s * 0.72f, s * 1.05f, pet.color) // body
                part(mSphere, 0f, s * 0.4f, -s * 0.85f, s * 0.6f, s * 0.55f, s * 0.58f, pet.color) // head
                part(mCone, 0f, s * 0.22f, -s * 1.45f, s * 0.3f, s * 0.6f, s * 0.3f, pet.accent, rxExtra = -95f) // pointed muzzle
                part(mSphere, 0f, -s * 0.4f, -s * 0.3f, s * 0.52f, s * 0.5f, s * 0.75f, pet.accent) // chest fluff
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * s * 0.42f, s * 1.1f, -s * 0.8f, s * 0.26f, s * 0.75f, s * 0.2f, pet.color, rz = -side * 12f) // tall ears
                    part(mCone, side * s * 0.42f, s * 1.05f, -s * 0.92f, s * 0.14f, s * 0.5f, s * 0.1f, 0xFF9AD5, rz = -side * 12f) // inner ears
                    part(mCylinder, side * s * 0.42f, -s * 0.9f, -s * 0.4f, s * 0.19f, s * 0.5f, s * 0.19f, pet.accent) // legs
                }
                for (i in -4..4) { // nine fanned tails
                    val spread = i * 0.34f
                    part(mSphere, spread * s, s * (0.35f - abs(i) * 0.07f), s * 1.55f, s * 0.3f, s * 0.75f, s * 0.42f, pet.color, rz = -i * 13f)
                    part(mSphere, spread * s * 1.25f, s * (0.95f - abs(i) * 0.12f), s * 1.65f, s * 0.24f, s * 0.34f, s * 0.3f, pet.accent, rz = -i * 13f)
                }
                eyes(s * 0.27f, s * 0.52f, -s * 1.36f, s * 0.1f)
                return
            }
            PetBodyKind.AXOLOTL -> {
                part(mSphere, 0f, -s * 0.1f, s * 0.2f, s * 0.9f, s * 0.68f, s * 1.15f, pet.color) // wide flat body
                part(mSphere, 0f, -s * 0.35f, -s * 0.55f, s * 0.62f, s * 0.42f, s * 0.6f, 0xFFE0F0) // belly
                for (side in intArrayOf(-1, 1)) {
                    for (i in 0..2) part(mCone, side * s * (1.0f + i * 0.12f), s * (0.42f - i * 0.34f), -s * 0.55f, s * 0.17f, s * 0.55f, s * 0.17f, pet.accent, rz = side * (75f - i * 28f)) // feathery gills
                    part(mSphere, side * s * 0.72f, -s * 0.72f, -s * 0.55f, s * 0.3f, s * 0.18f, s * 0.42f, pet.color) // feet
                }
                part(mSphere, 0f, -s * 0.05f, s * 1.55f, s * 0.16f, s * 0.55f, s * 0.85f, pet.accent, alpha = 0.8f) // tail fin
                eyes(s * 0.36f, s * 0.22f, -s * 1.05f, s * 0.12f)
                cheeks(s * 0.58f, -s * 0.05f, -s * 0.95f, s * 0.17f, pet.accent)
                return
            }
            PetBodyKind.CAPYBARA -> {
                part(mBox, 0f, -s * 0.1f, s * 0.25f, s * 0.95f, s * 0.8f, s * 1.25f, pet.color) // blocky barrel body
                part(mBox, 0f, s * 0.28f, -s * 1.05f, s * 0.62f, s * 0.58f, s * 0.62f, pet.color) // square head
                part(mBox, 0f, s * 0.1f, -s * 1.62f, s * 0.5f, s * 0.42f, s * 0.35f, pet.accent) // blunt muzzle
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.48f, s * 0.88f, -s * 0.95f, s * 0.2f, s * 0.2f, s * 0.14f, pet.accent) // tiny round ears
                    part(mCylinder, side * s * 0.55f, -s * 0.95f, -s * 0.55f, s * 0.24f, s * 0.45f, s * 0.24f, pet.accent) // legs
                    part(mCylinder, side * s * 0.55f, -s * 0.95f, s * 1.05f, s * 0.24f, s * 0.45f, s * 0.24f, pet.accent)
                }
                part(mSphere, 0f, s * 1.05f, -s * 0.7f, s * 0.3f, s * 0.3f, s * 0.3f, 0xFF9A2F) // orange on head
                part(mSphere, s * 0.12f, s * 1.32f, -s * 0.7f, s * 0.16f, s * 0.08f, s * 0.22f, 0x2EA85C, rz = -25f) // leaf
                eyes(s * 0.34f, s * 0.45f, -s * 1.62f, s * 0.1f)
                return
            }
            PetBodyKind.RED_PANDA -> {
                part(mSphere, 0f, -s * 0.12f, s * 0.25f, s * 0.85f, s * 0.78f, s * 1.05f, pet.color) // body
                part(mSphere, 0f, s * 0.38f, -s * 0.85f, s * 0.64f, s * 0.58f, s * 0.6f, pet.color) // head
                part(mSphere, 0f, s * 0.3f, -s * 1.3f, s * 0.5f, s * 0.42f, s * 0.35f, pet.accent) // white face mask
                part(mSphere, 0f, s * 0.12f, -s * 1.55f, s * 0.2f, s * 0.16f, s * 0.18f, 0x3A2E2E) // nose
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * s * 0.52f, s * 0.98f, -s * 0.8f, s * 0.3f, s * 0.55f, s * 0.18f, pet.accent, rz = -side * 18f) // white-edged ears
                    part(mCylinder, side * s * 0.48f, -s * 0.9f, -s * 0.4f, s * 0.22f, s * 0.48f, s * 0.22f, 0x5A3A2A) // dark legs
                }
                for (i in 0..3) part(mSphere, sway * s * (i + 1) * 0.4f, s * (-0.25f + i * 0.38f), s * (1.35f + i * 0.16f), s * 0.36f, s * 0.36f, s * 0.36f, if (i % 2 == 0) pet.color else pet.accent) // ringed tail
                eyes(s * 0.27f, s * 0.48f, -s * 1.58f, s * 0.1f)
                return
            }
            PetBodyKind.OWL -> {
                part(mSphere, 0f, -s * 0.05f, 0f, s * 0.85f, s * 1.0f, s * 0.8f, pet.color) // tall egg body
                part(mSphere, 0f, -s * 0.35f, -s * 0.55f, s * 0.58f, s * 0.68f, s * 0.4f, 0xE8D8FF) // belly
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.34f, s * 0.42f, -s * 0.68f, s * 0.34f, s * 0.36f, s * 0.2f, 0xFFFFFF) // eye discs
                    part(mCone, side * s * 0.55f, s * 1.05f, 0f, s * 0.2f, s * 0.5f, s * 0.16f, pet.color, rz = -side * 16f) // ear tufts
                    part(mSphere, side * s * 0.92f, -s * 0.1f, s * 0.1f, s * 0.26f, s * 0.72f, s * 0.5f, pet.accent, rz = side * (10f + flap * 0.5f)) // folded wings
                    part(mCone, side * s * 0.32f, -s * 1.12f, -s * 0.2f, s * 0.16f, s * 0.32f, s * 0.16f, pet.accent, rxExtra = 180f) // feet
                }
                part(mCone, 0f, s * 0.12f, -s * 0.85f, s * 0.18f, s * 0.4f, s * 0.18f, pet.accent, rxExtra = -100f) // beak
                eyes(s * 0.34f, s * 0.42f, -s * 0.88f, s * 0.15f)
                return
            }
            PetBodyKind.JELLYFISH -> {
                part(mSphere, 0f, s * 0.35f, 0f, s * 0.95f, s * 0.85f, s * 0.95f, pet.color, alpha = 0.72f) // translucent dome
                part(mSphere, 0f, s * 0.3f, 0f, s * 0.55f, s * 0.5f, s * 0.55f, pet.accent, alpha = 0.85f, unlit = true) // glowing core
                part(mTorusFull, 0f, -s * 0.28f, 0f, s * 0.88f, s * 0.88f, s * 0.88f, pet.accent, rxExtra = 90f, alpha = 0.9f) // frill rim
                for (i in 0..5) {
                    val a = i * 1.047f
                    val tx = kotlin.math.cos(a) * s * 0.62f
                    val tz = kotlin.math.sin(a) * s * 0.62f
                    part(mCylinder, tx + sway * s, -s * 0.85f, tz, s * 0.11f, s * 0.65f, s * 0.11f, pet.color, alpha = 0.8f, rz = sway * 30f) // tentacles
                    part(mSphere, tx + sway * s * 1.6f, -s * 1.5f, tz, s * 0.15f, s * 0.15f, s * 0.15f, pet.accent, unlit = true) // tentacle tips
                }
                glow(0f, s * 0.3f, 0f, 2.5f, pet.color, 0.18f)
                eyes(s * 0.32f, s * 0.45f, -s * 0.88f, s * 0.11f)
                cheeks(s * 0.52f, s * 0.2f, -s * 0.8f, s * 0.15f, pet.accent)
                return
            }
            PetBodyKind.ROBOT -> {
                part(mBox, 0f, -s * 0.25f, 0f, s * 0.85f, s * 0.8f, s * 0.7f, pet.color) // boxy torso
                part(mBox, 0f, s * 0.72f, 0f, s * 0.78f, s * 0.62f, s * 0.68f, 0xC8DCEA) // boxy head
                part(mBox, 0f, s * 0.68f, -s * 0.66f, s * 0.62f, s * 0.42f, s * 0.08f, 0x241A33) // face screen
                part(mCylinder, 0f, s * 1.45f, 0f, s * 0.07f, s * 0.4f, s * 0.07f, pet.accent) // antenna
                part(mSphere, 0f, s * 1.78f, 0f, s * 0.17f, s * 0.17f, s * 0.17f, 0xFF4D6D, unlit = true, alpha = 0.65f + 0.35f * sin(engine.t * 6f)) // blinking light
                part(mSphere, 0f, -s * 0.2f, -s * 0.72f, s * 0.26f, s * 0.26f, s * 0.12f, pet.accent, unlit = true) // chest core
                for (side in intArrayOf(-1, 1)) {
                    part(mCylinder, side * s * 0.85f, s * 0.72f, 0f, s * 0.14f, s * 0.3f, s * 0.3f, pet.accent, rz = 90f) // ear dials
                    part(mCylinder, side * s * 1.05f, -s * 0.35f, 0f, s * 0.16f, s * 0.6f, s * 0.16f, pet.color, rz = side * 18f) // arms
                    part(mSphere, side * s * 1.22f, -s * 0.85f, 0f, s * 0.22f, s * 0.22f, s * 0.22f, pet.accent) // claw hands
                    part(mCylinder, side * s * 0.42f, -s * 0.95f, 0f, s * 0.2f, s * 0.4f, s * 0.2f, pet.color) // legs
                    part(mBox, side * s * 0.42f, -s * 1.2f, -s * 0.12f, s * 0.34f, s * 0.16f, s * 0.55f, pet.accent) // feet
                }
                eyes(s * 0.3f, s * 0.75f, -s * 0.76f, s * 0.13f, 0x7AF0FF)
                return
            }
            PetBodyKind.ALIEN -> {
                part(mSphere, 0f, s * 0.45f, 0f, s * 0.95f, s * 0.9f, s * 0.85f, pet.color) // huge head
                part(mSphere, 0f, -s * 0.75f, s * 0.1f, s * 0.5f, s * 0.55f, s * 0.45f, pet.color) // small body
                part(mSphere, 0f, -s * 0.8f, -s * 0.35f, s * 0.34f, s * 0.4f, s * 0.28f, 0xD8FFD8) // belly
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.38f, s * 0.5f, -s * 0.78f, s * 0.24f, s * 0.36f, s * 0.14f, 0x241A33, rz = side * 24f, unlit = true) // big slanted eyes
                    part(mCylinder, side * s * 0.4f, s * 1.45f, 0f, s * 0.06f, s * 0.42f, s * 0.06f, pet.color, rz = -side * 20f) // antennae
                    part(mSphere, side * s * 0.58f, s * 1.82f, 0f, s * 0.16f, s * 0.16f, s * 0.16f, pet.accent, unlit = true) // antenna orbs
                    part(mCylinder, side * s * 0.68f, -s * 0.75f, 0f, s * 0.13f, s * 0.55f, s * 0.13f, pet.color, rz = side * 32f) // skinny arms
                    part(mSphere, side * s * 0.95f, -s * 1.1f, 0f, s * 0.18f, s * 0.18f, s * 0.18f, pet.color) // hands
                }
                glow(0f, s * 1.7f, 0f, 1.8f, pet.accent, 0.16f + 0.08f * sin(engine.t * 5f))
                return
            }
            PetBodyKind.DINO -> {
                part(mSphere, 0f, -s * 0.2f, s * 0.3f, s * 0.85f, s * 0.85f, s * 1.1f, pet.color) // chunky body
                part(mSphere, 0f, s * 0.55f, -s * 0.85f, s * 0.62f, s * 0.58f, s * 0.62f, pet.color) // head
                part(mBox, 0f, s * 0.38f, -s * 1.45f, s * 0.5f, s * 0.36f, s * 0.42f, pet.accent) // snout
                part(mSphere, 0f, -s * 0.45f, -s * 0.35f, s * 0.58f, s * 0.6f, s * 0.8f, pet.accent) // belly
                for (i in 0..3) part(mSphere, 0f, s * (1.05f - i * 0.24f), s * (-0.75f + i * 0.55f), s * 0.14f, s * 0.34f, s * 0.3f, 0xFF8C42) // back plates
                for (side in intArrayOf(-1, 1)) {
                    part(mCylinder, side * s * 0.55f, -s * 0.95f, s * 0.75f, s * 0.3f, s * 0.5f, s * 0.3f, pet.color) // big back legs
                    part(mSphere, side * s * 0.62f, -s * 0.35f, -s * 0.75f, s * 0.18f, s * 0.3f, s * 0.18f, pet.color) // tiny arms
                }
                part(mCone, 0f, -s * 0.35f, s * 1.8f, s * 0.42f, s * 1.25f, s * 0.42f, pet.color, rxExtra = 100f) // thick tail
                eyes(s * 0.3f, s * 0.72f, -s * 1.4f, s * 0.11f)
                cheeks(s * 0.48f, s * 0.42f, -s * 1.32f, s * 0.14f, 0xFF9AD5)
                return
            }
            PetBodyKind.SEAHORSE -> {
                part(mSphere, 0f, s * 0.75f, -s * 0.35f, s * 0.52f, s * 0.55f, s * 0.52f, pet.color) // head
                part(mCylinder, 0f, s * 0.62f, -s * 1.05f, s * 0.16f, s * 0.55f, s * 0.16f, pet.accent, rxExtra = 90f) // tube snout
                part(mSphere, 0f, s * 0.05f, s * 0.05f, s * 0.62f, s * 0.85f, s * 0.6f, pet.color) // upright belly body
                part(mSphere, 0f, -s * 0.05f, -s * 0.45f, s * 0.44f, s * 0.68f, s * 0.35f, pet.accent) // belly patch
                for (i in 0..3) part(mTorusFull, 0f, s * (0.55f - i * 0.38f), s * 0.05f, s * 0.62f, s * 0.62f, s * 0.62f, pet.accent, rxExtra = 90f) // body rings
                for (i in 0..2) part(mCone, 0f, s * (0.75f - i * 0.5f), s * 0.62f, s * 0.16f, s * 0.42f, s * 0.16f, pet.accent, rxExtra = 35f) // back spines
                part(mCone, 0f, s * 1.35f, -s * 0.25f, s * 0.3f, s * 0.5f, s * 0.12f, pet.accent) // coronet fin
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.72f, s * 0.35f, s * 0.25f, s * 0.42f, s * 0.1f, s * 0.34f, 0xBFEFFF, alpha = 0.75f, rz = side * (25f + flutter * 0.6f)) // flutter fins
                }
                part(mTorusHalf, 0f, -s * 1.05f, s * 0.35f, s * 0.5f, s * 0.5f, s * 0.5f, pet.color, ry = 90f) // curled tail
                part(mSphere, 0f, -s * 0.85f, s * 0.85f, s * 0.2f, s * 0.2f, s * 0.2f, pet.accent) // tail tip
                eyes(s * 0.28f, s * 0.9f, -s * 0.82f, s * 0.11f)
                return
            }
            PetBodyKind.GOLEM -> {
                part(mBox, 0f, -s * 0.2f, 0f, s * 1.0f, s * 0.95f, s * 0.85f, pet.color) // rocky torso
                part(mBox, 0f, s * 0.78f, -s * 0.1f, s * 0.66f, s * 0.55f, s * 0.6f, 0xA8B8CC) // block head
                part(mBox, 0f, s * 0.52f, -s * 0.62f, s * 0.5f, s * 0.22f, s * 0.2f, pet.color) // jaw
                part(mCrystal, 0f, s * 1.45f, s * 0.15f, s * 0.42f, s * 0.85f, s * 0.42f, pet.accent, alpha = 0.92f, unlit = true) // head crystal
                part(mCrystal, -s * 0.55f, s * 0.75f, s * 0.55f, s * 0.34f, s * 0.7f, s * 0.34f, pet.accent, rz = 22f, alpha = 0.9f) // shoulder crystals
                part(mCrystal, s * 0.55f, s * 0.75f, s * 0.55f, s * 0.34f, s * 0.7f, s * 0.34f, pet.accent, rz = -22f, alpha = 0.9f)
                part(mSphere, 0f, -s * 0.15f, -s * 0.88f, s * 0.3f, s * 0.3f, s * 0.14f, pet.accent, unlit = true) // core gem
                for (side in intArrayOf(-1, 1)) {
                    part(mBox, side * s * 1.15f, -s * 0.35f, 0f, s * 0.42f, s * 0.95f, s * 0.5f, pet.color, rz = side * 8f) // massive arms
                    part(mBox, side * s * 1.28f, -s * 1.05f, 0f, s * 0.52f, s * 0.42f, s * 0.58f, 0xA8B8CC) // fists
                    part(mBox, side * s * 0.5f, -s * 1.05f, 0f, s * 0.45f, s * 0.5f, s * 0.55f, pet.color) // legs
                }
                glow(0f, s * 0.6f, 0f, 2.3f, pet.accent, 0.14f)
                eyes(s * 0.26f, s * 0.85f, -s * 0.72f, s * 0.11f, pet.accent)
                return
            }
            PetBodyKind.MUSHROOM -> {
                part(mCylinder, 0f, -s * 0.45f, 0f, s * 0.62f, s * 0.85f, s * 0.62f, pet.color) // stem body
                part(mSphere, 0f, s * 0.55f, 0f, s * 1.15f, s * 0.62f, s * 1.15f, pet.accent) // wide cap
                part(mTorusFull, 0f, s * 0.28f, 0f, s * 1.02f, s * 1.02f, s * 1.02f, 0xFF8FA8, rxExtra = 90f) // cap rim
                part(mSphere, -s * 0.5f, s * 0.98f, -s * 0.45f, s * 0.3f, s * 0.16f, s * 0.3f, 0xFFFFFF, unlit = true) // cap spots
                part(mSphere, s * 0.55f, s * 0.92f, s * 0.3f, s * 0.24f, s * 0.14f, s * 0.24f, 0xFFFFFF, unlit = true)
                part(mSphere, s * 0.1f, s * 1.12f, -s * 0.15f, s * 0.2f, s * 0.12f, s * 0.2f, 0xFFFFFF, unlit = true)
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.72f, -s * 0.55f, 0f, s * 0.2f, s * 0.34f, s * 0.2f, pet.color, rz = side * 24f) // arms
                    part(mSphere, side * s * 0.4f, -s * 1.18f, -s * 0.15f, s * 0.3f, s * 0.16f, s * 0.42f, pet.accent) // shoes
                }
                eyes(s * 0.28f, -s * 0.25f, -s * 0.6f, s * 0.11f)
                cheeks(s * 0.45f, -s * 0.5f, -s * 0.55f, s * 0.15f, 0xFF9AD5)
                return
            }
            PetBodyKind.BEE -> {
                part(mSphere, 0f, 0f, s * 0.2f, s * 0.85f, s * 0.8f, s * 1.1f, pet.color) // oval body
                for (i in 0..2) part(mTorusFull, 0f, 0f, s * (-0.15f + i * 0.5f), s * 0.84f, s * 0.84f, s * 0.84f, pet.accent) // stripes
                part(mCone, 0f, 0f, s * 1.55f, s * 0.24f, s * 0.55f, s * 0.24f, pet.accent, rxExtra = 95f) // stinger
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.85f, s * 0.85f, s * 0.15f, s * 0.72f, s * 0.1f, s * 0.45f, 0xD8F8FF, alpha = 0.65f, rz = side * (35f + flutter)) // buzzing wings
                    part(mCylinder, side * s * 0.3f, s * 0.95f, -s * 0.55f, s * 0.06f, s * 0.4f, s * 0.06f, pet.accent, rz = -side * 22f) // antennae
                    part(mSphere, side * s * 0.48f, s * 1.28f, -s * 0.55f, s * 0.13f, s * 0.13f, s * 0.13f, pet.accent) // antenna tips
                }
                eyes(s * 0.34f, s * 0.25f, -s * 0.85f, s * 0.13f)
                cheeks(s * 0.52f, -s * 0.05f, -s * 0.78f, s * 0.15f, 0xFF9A5C)
                return
            }
            PetBodyKind.BUTTERFLY -> {
                part(mSphere, 0f, 0f, s * 0.15f, s * 0.45f, s * 0.85f, s * 0.55f, 0x4A3A6B) // slim body
                part(mSphere, 0f, s * 0.85f, -s * 0.25f, s * 0.42f, s * 0.42f, s * 0.42f, 0x4A3A6B) // head
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 1.15f, s * 0.55f, s * 0.3f, s * 0.95f, s * 0.85f, s * 0.1f, pet.color, rz = side * (18f + flap * 1.4f), ry = side * 18f) // upper wings
                    part(mSphere, side * s * 1.0f, -s * 0.55f, s * 0.4f, s * 0.75f, s * 0.65f, s * 0.1f, pet.accent, rz = side * (-14f + flap * 1.4f), ry = side * 18f) // lower wings
                    part(mSphere, side * s * 1.25f, s * 0.65f, s * 0.18f, s * 0.3f, s * 0.3f, s * 0.08f, 0xFFFFFF, rz = side * (18f + flap * 1.4f), unlit = true) // wing spots
                    part(mCylinder, side * s * 0.22f, s * 1.45f, -s * 0.3f, s * 0.05f, s * 0.42f, s * 0.05f, 0x4A3A6B, rz = -side * 26f) // antennae
                    part(mSphere, side * s * 0.42f, s * 1.82f, -s * 0.3f, s * 0.13f, s * 0.13f, s * 0.13f, pet.accent, unlit = true)
                }
                eyes(s * 0.2f, s * 0.92f, -s * 0.62f, s * 0.1f, 0xFFFFFF)
                return
            }
            PetBodyKind.TURTLE -> {
                part(mSphere, 0f, s * 0.05f, s * 0.25f, s * 1.0f, s * 0.62f, s * 1.1f, pet.color) // shell dome
                part(mSphere, 0f, s * 0.42f, s * 0.25f, s * 0.62f, s * 0.4f, s * 0.68f, 0x2E7A4A) // shell top
                for (i in -1..1) part(mSphere, i * s * 0.48f, s * 0.55f, s * 0.25f, s * 0.22f, s * 0.14f, s * 0.3f, pet.accent) // shell pattern
                part(mSphere, 0f, -s * 0.45f, s * 0.2f, s * 0.85f, s * 0.4f, s * 0.95f, 0xFFF3C4) // plastron
                part(mSphere, 0f, s * 0.15f, -s * 1.05f, s * 0.45f, s * 0.42f, s * 0.48f, 0x7AC46B) // head
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 1.05f, -s * 0.45f, -s * 0.55f, s * 0.42f, s * 0.16f, s * 0.55f, 0x7AC46B, rz = side * (12f + flap * 0.5f)) // front flippers
                    part(mSphere, side * s * 1.0f, -s * 0.45f, s * 0.95f, s * 0.38f, s * 0.16f, s * 0.5f, 0x7AC46B, rz = side * (-10f - flap * 0.5f)) // back flippers
                }
                part(mCone, 0f, -s * 0.2f, s * 1.5f, s * 0.2f, s * 0.45f, s * 0.2f, 0x7AC46B, rxExtra = 95f) // tail
                eyes(s * 0.22f, s * 0.3f, -s * 1.45f, s * 0.1f)
                cheeks(s * 0.36f, s * 0.05f, -s * 1.4f, s * 0.13f, 0xFF9AD5)
                return
            }
            PetBodyKind.FROG -> {
                part(mSphere, 0f, -s * 0.15f, s * 0.15f, s * 0.95f, s * 0.72f, s * 0.95f, pet.color) // squat wide body
                part(mSphere, 0f, -s * 0.45f, -s * 0.45f, s * 0.62f, s * 0.45f, s * 0.55f, pet.accent) // belly
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.45f, s * 0.62f, -s * 0.45f, s * 0.3f, s * 0.3f, s * 0.3f, pet.color) // eye bumps
                    part(mSphere, side * s * 0.45f, s * 0.66f, -s * 0.68f, s * 0.2f, s * 0.2f, s * 0.14f, 0xFFFFFF) // eye whites
                    part(mSphere, side * s * 0.95f, -s * 0.65f, s * 0.55f, s * 0.42f, s * 0.35f, s * 0.65f, pet.color) // folded back legs
                    part(mSphere, side * s * 0.85f, -s * 0.85f, -s * 0.55f, s * 0.4f, s * 0.15f, s * 0.5f, pet.color) // webbed feet
                }
                part(mTorusHalf, 0f, -s * 0.05f, -s * 0.88f, s * 0.42f, s * 0.42f, s * 0.42f, 0x2E7A4A, rxExtra = 180f) // wide smile
                part(mSphere, 0f, s * 0.88f, -s * 0.1f, s * 0.22f, s * 0.1f, s * 0.3f, 0xFF9AD5, rz = 20f) // lily pad on head
                part(mSphere, s * 0.18f, s * 0.98f, -s * 0.1f, s * 0.13f, s * 0.13f, s * 0.13f, 0xFF6FA8, unlit = true) // pad flower
                eyes(s * 0.45f, s * 0.68f, -s * 0.82f, s * 0.11f)
                cheeks(s * 0.68f, -s * 0.1f, -s * 0.78f, s * 0.16f, 0xFF9AD5)
                return
            }
            PetBodyKind.CAT -> {
                part(mSphere, 0f, -s * 0.18f, s * 0.3f, s * 0.78f, s * 0.72f, s * 1.0f, pet.color) // body
                part(mSphere, 0f, s * 0.42f, -s * 0.85f, s * 0.62f, s * 0.58f, s * 0.58f, pet.color) // head
                part(mSphere, 0f, s * 0.22f, -s * 1.35f, s * 0.34f, s * 0.28f, s * 0.3f, 0xFFF3E0) // muzzle
                part(mCone, 0f, s * 0.32f, -s * 1.6f, s * 0.13f, s * 0.2f, s * 0.1f, pet.accent, rxExtra = -90f) // nose
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * s * 0.45f, s * 1.08f, -s * 0.85f, s * 0.3f, s * 0.6f, s * 0.16f, pet.color, rz = -side * 14f) // triangle ears
                    part(mCone, side * s * 0.45f, s * 1.02f, -s * 0.97f, s * 0.17f, s * 0.38f, s * 0.08f, pet.accent, rz = -side * 14f) // inner ears
                    part(mCylinder, side * s * 0.42f, -s * 0.9f, -s * 0.45f, s * 0.19f, s * 0.48f, s * 0.19f, pet.color) // legs
                    part(mSphere, side * s * 0.42f, -s * 1.18f, -s * 0.52f, s * 0.22f, s * 0.14f, s * 0.3f, 0xFFF3E0) // paws
                    for (w in 0..1) part(mCylinder, side * s * 0.62f, s * (0.28f - w * 0.14f), -s * 1.45f, s * 0.025f, s * 0.5f, s * 0.025f, 0xFFFFFF, rz = side * (78f + w * 14f)) // whiskers
                }
                part(mTorusHalf, sway * s, s * 0.45f, s * 1.45f, s * 0.55f, s * 0.55f, s * 0.55f, pet.color, ry = 90f) // curled-up tail
                part(mSphere, sway * s, s * 1.0f, s * 1.45f, s * 0.2f, s * 0.2f, s * 0.2f, pet.accent) // tail tip
                part(mTorusFull, 0f, s * 0.05f, -s * 0.72f, s * 0.52f, s * 0.52f, s * 0.52f, pet.accent, rxExtra = 65f) // collar
                eyes(s * 0.27f, s * 0.55f, -s * 1.38f, s * 0.11f)
                return
            }
            PetBodyKind.DOG -> {
                part(mSphere, 0f, -s * 0.18f, s * 0.3f, s * 0.8f, s * 0.74f, s * 1.05f, pet.color) // body
                part(mSphere, 0f, s * 0.42f, -s * 0.85f, s * 0.62f, s * 0.58f, s * 0.58f, pet.color) // head
                part(mBox, 0f, s * 0.2f, -s * 1.42f, s * 0.44f, s * 0.34f, s * 0.45f, 0xFFF3E0) // snout
                part(mSphere, 0f, s * 0.32f, -s * 1.85f, s * 0.17f, s * 0.14f, s * 0.14f, 0x3A2E2E) // nose
                part(mSphere, 0f, -s * 0.05f, -s * 1.6f, s * 0.16f, s * 0.28f, s * 0.1f, 0xFF8FA8) // tongue
                part(mSphere, s * 0.3f, s * 0.62f, -s * 1.28f, s * 0.3f, s * 0.34f, s * 0.18f, pet.accent) // eye patch
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.68f, s * 0.55f, -s * 0.8f, s * 0.24f, s * 0.62f, s * 0.34f, pet.accent, rz = side * 14f) // floppy ears
                    part(mCylinder, side * s * 0.44f, -s * 0.92f, -s * 0.45f, s * 0.21f, s * 0.5f, s * 0.21f, pet.color) // legs
                    part(mCylinder, side * s * 0.44f, -s * 0.92f, s * 1.0f, s * 0.21f, s * 0.5f, s * 0.21f, pet.color)
                }
                part(mCylinder, sway * s * 2f, s * 0.35f, s * 1.5f, s * 0.14f, s * 0.7f, s * 0.14f, pet.color, rxExtra = 45f, rz = sway * 40f) // wagging tail
                part(mTorusFull, 0f, s * 0.02f, -s * 0.7f, s * 0.54f, s * 0.54f, s * 0.54f, 0xE83A5C, rxExtra = 65f) // collar
                eyes(s * 0.27f, s * 0.58f, -s * 1.4f, s * 0.11f)
                return
            }
            PetBodyKind.BEAR -> {
                part(mSphere, 0f, -s * 0.15f, s * 0.15f, s * 0.95f, s * 0.9f, s * 0.9f, pet.color) // big round body
                part(mSphere, 0f, -s * 0.35f, -s * 0.62f, s * 0.6f, s * 0.62f, s * 0.42f, pet.accent) // belly
                part(mSphere, 0f, s * 0.68f, -s * 0.55f, s * 0.62f, s * 0.58f, s * 0.58f, pet.color) // head
                part(mSphere, 0f, s * 0.5f, -s * 1.08f, s * 0.36f, s * 0.3f, s * 0.3f, pet.accent) // muzzle
                part(mSphere, 0f, s * 0.62f, -s * 1.34f, s * 0.16f, s * 0.13f, s * 0.13f, 0x3A2E2E) // nose
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.5f, s * 1.22f, -s * 0.5f, s * 0.28f, s * 0.28f, s * 0.16f, pet.color) // round ears
                    part(mSphere, side * s * 0.5f, s * 1.22f, -s * 0.64f, s * 0.16f, s * 0.16f, s * 0.08f, pet.accent) // inner ears
                    part(mSphere, side * s * 1.0f, -s * 0.25f, -s * 0.2f, s * 0.3f, s * 0.55f, s * 0.3f, pet.color, rz = side * 18f) // arms
                    part(mSphere, side * s * 0.55f, -s * 1.0f, -s * 0.45f, s * 0.36f, s * 0.24f, s * 0.55f, pet.color) // feet
                }
                part(mCylinder, s * 0.95f, -s * 0.85f, -s * 0.75f, s * 0.3f, s * 0.45f, s * 0.3f, 0xC85A32) // honey pot
                part(mSphere, s * 0.95f, -s * 0.52f, -s * 0.75f, s * 0.3f, s * 0.16f, s * 0.3f, 0xFFD93D, unlit = true) // honey top
                eyes(s * 0.27f, s * 0.82f, -s * 1.08f, s * 0.11f)
                return
            }
            PetBodyKind.CUPCAKE -> {
                part(mCylinder, 0f, -s * 0.55f, 0f, s * 0.78f, s * 0.75f, s * 0.78f, 0xE8A87C) // wrapper
                for (i in 0..7) {
                    val a = i * 0.785f
                    part(mBox, kotlin.math.cos(a) * s * 0.78f, -s * 0.55f, kotlin.math.sin(a) * s * 0.78f, s * 0.12f, s * 0.72f, s * 0.12f, 0xC97A4A, ry = -a * 57.3f) // wrapper ridges
                }
                part(mSphere, 0f, s * 0.28f, 0f, s * 0.95f, s * 0.55f, s * 0.95f, pet.color) // frosting base
                part(mSphere, 0f, s * 0.68f, 0f, s * 0.68f, s * 0.45f, s * 0.68f, pet.color) // frosting swirl
                part(mSphere, 0f, s * 1.02f, 0f, s * 0.4f, s * 0.36f, s * 0.4f, pet.accent) // frosting tip
                part(mSphere, 0f, s * 1.42f, 0f, s * 0.26f, s * 0.26f, s * 0.26f, 0xE83A5C, unlit = true) // cherry
                part(mCylinder, s * 0.14f, s * 1.72f, 0f, s * 0.04f, s * 0.3f, s * 0.04f, 0x2E7A4A, rz = -24f) // cherry stem
                val sprinkles = intArrayOf(0xFFD166, 0x7AF0FF, 0xB07CFF, 0x63D66B, 0xFF4D6D, 0xFFFFFF)
                for (i in 0..5) {
                    val a = i * 1.047f + 0.5f
                    part(mBox, kotlin.math.cos(a) * s * 0.72f, s * 0.55f, kotlin.math.sin(a) * s * 0.72f, s * 0.16f, s * 0.06f, s * 0.07f, sprinkles[i], ry = a * 57.3f, unlit = true)
                }
                for (side in intArrayOf(-1, 1)) part(mSphere, side * s * 0.45f, -s * 1.12f, -s * 0.2f, s * 0.26f, s * 0.16f, s * 0.38f, 0xE83A5C) // shoes
                eyes(s * 0.3f, -s * 0.4f, -s * 0.78f, s * 0.11f)
                cheeks(s * 0.5f, -s * 0.62f, -s * 0.72f, s * 0.14f, 0xFF9AD5)
                return
            }
            PetBodyKind.GUMBALL -> {
                part(mCylinder, 0f, -s * 0.95f, 0f, s * 0.62f, s * 0.55f, s * 0.62f, pet.accent) // machine base
                part(mBox, 0f, -s * 0.95f, -s * 0.6f, s * 0.4f, s * 0.34f, s * 0.12f, 0xC8DCEA) // dispenser flap
                part(mSphere, 0f, -s * 1.32f, -s * 0.55f, s * 0.2f, s * 0.2f, s * 0.2f, 0xFFD166, unlit = true) // dispensed gumball
                val balls = intArrayOf(0xFF4D6D, 0xFFD166, 0x63D66B, 0x4DC3FF, 0xB07CFF, 0xFF9A2F, 0xFF6FC4, 0x7AF0FF)
                for (i in 0..7) {
                    val a = i * 0.785f + engine.t * 0.6f
                    val ring = if (i % 2 == 0) 0.48f else 0.3f
                    part(mSphere, kotlin.math.cos(a) * s * ring, s * (0.05f + (i % 3) * 0.34f), kotlin.math.sin(a) * s * ring, s * 0.27f, s * 0.27f, s * 0.27f, balls[i]) // gumballs inside
                }
                part(mSphere, 0f, s * 0.42f, 0f, s * 0.92f, s * 0.92f, s * 0.92f, pet.color, alpha = 0.32f) // glass globe
                part(mCylinder, 0f, s * 1.38f, 0f, s * 0.42f, s * 0.22f, s * 0.42f, pet.accent) // lid
                part(mSphere, 0f, s * 1.58f, 0f, s * 0.2f, s * 0.2f, s * 0.2f, 0xFFD166, unlit = true) // lid knob
                eyes(s * 0.3f, -s * 0.85f, -s * 0.68f, s * 0.1f)
                return
            }
            PetBodyKind.JELLYBEAN -> {
                part(mSphere, -s * 0.22f, s * 0.42f, 0f, s * 0.72f, s * 0.78f, s * 0.72f, pet.color, rz = 18f) // bean top curve
                part(mSphere, s * 0.24f, -s * 0.42f, 0f, s * 0.72f, s * 0.78f, s * 0.72f, pet.color, rz = 18f) // bean bottom curve
                part(mSphere, -s * 0.45f, s * 0.55f, -s * 0.5f, s * 0.28f, s * 0.42f, s * 0.2f, 0xFFC2D9, alpha = 0.85f, unlit = true, rz = 24f) // glossy highlight
                part(mSphere, s * 0.3f, -s * 0.55f, -s * 0.55f, s * 0.34f, s * 0.4f, s * 0.28f, pet.accent, alpha = 0.9f) // sugar patch
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.85f, -s * 0.05f, 0f, s * 0.18f, s * 0.36f, s * 0.18f, pet.color, rz = side * (28f + flap * 0.6f)) // stubby arms
                    part(mSphere, side * s * 0.42f, -s * 1.18f, -s * 0.15f, s * 0.28f, s * 0.15f, s * 0.4f, pet.accent) // shoes
                }
                part(mSphere, -s * 0.35f, s * 1.28f, 0f, s * 0.2f, s * 0.2f, s * 0.2f, pet.accent, unlit = true) // sugar crystal on top
                eyes(s * 0.26f, s * 0.5f, -s * 0.68f, s * 0.11f)
                cheeks(s * 0.46f, s * 0.24f, -s * 0.64f, s * 0.14f, 0xFF9AD5)
                return
            }
            PetBodyKind.LOLLIPOP -> {
                part(mCylinder, 0f, -s * 0.95f, 0f, s * 0.13f, s * 0.95f, s * 0.13f, 0xFFFFFF) // stick
                part(mSphere, 0f, s * 0.45f, 0f, s * 1.0f, s * 1.0f, s * 0.34f, pet.color) // candy disc
                part(mTorusFull, 0f, s * 0.45f, -s * 0.3f, s * 0.78f, s * 0.78f, s * 0.78f, pet.accent) // swirl rings
                part(mTorusFull, 0f, s * 0.45f, -s * 0.34f, s * 0.5f, s * 0.5f, s * 0.5f, pet.accent)
                part(mTorusFull, 0f, s * 0.45f, -s * 0.36f, s * 0.24f, s * 0.24f, s * 0.24f, pet.accent)
                part(mSphere, 0f, s * 0.45f, -s * 0.38f, s * 0.14f, s * 0.14f, s * 0.1f, pet.color, unlit = true) // swirl center
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * s * 0.72f, -s * 0.42f, 0f, s * 0.34f, s * 0.6f, s * 0.12f, pet.accent, rz = side * 115f) // wrapper twist
                    part(mSphere, side * s * 0.42f, -s * 1.85f, -s * 0.1f, s * 0.26f, s * 0.15f, s * 0.38f, pet.color) // shoes
                }
                eyes(s * 0.34f, s * 0.72f, -s * 0.42f, s * 0.11f)
                cheeks(s * 0.56f, s * 0.45f, -s * 0.4f, s * 0.15f, 0xFF9AD5)
                return
            }
            PetBodyKind.MARSHMALLOW -> {
                part(mCylinder, 0f, 0f, 0f, s * 0.82f, s * 1.05f, s * 0.82f, pet.color) // pillowy cylinder body
                part(mSphere, 0f, s * 0.52f, 0f, s * 0.82f, s * 0.42f, s * 0.82f, pet.color) // rounded top
                part(mSphere, 0f, -s * 0.52f, 0f, s * 0.82f, s * 0.42f, s * 0.82f, pet.color) // rounded bottom
                part(mSphere, 0f, s * 0.78f, 0f, s * 0.55f, s * 0.26f, s * 0.55f, pet.accent) // toasted top
                part(mSphere, s * 0.3f, s * 0.68f, -s * 0.35f, s * 0.3f, s * 0.18f, s * 0.3f, 0xE88A4A) // toast patch
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.9f, -s * 0.1f, 0f, s * 0.2f, s * 0.42f, s * 0.2f, pet.color, rz = side * (24f + flap * 0.5f)) // squishy arms
                    part(mSphere, side * s * 0.42f, -s * 1.05f, -s * 0.15f, s * 0.3f, s * 0.16f, s * 0.42f, pet.accent) // slippers
                }
                part(mCylinder, -s * 0.55f, s * 0.95f, s * 0.3f, s * 0.07f, s * 0.75f, s * 0.07f, 0x8A5A33, rz = 32f, rxExtra = 18f) // roasting stick
                eyes(s * 0.3f, s * 0.18f, -s * 0.8f, s * 0.11f)
                cheeks(s * 0.52f, -s * 0.08f, -s * 0.76f, s * 0.16f, 0xFFB3A8)
                return
            }
        }

        // Body
        part(mSphere, 0f, 0f, 0f, s, s * 0.92f * squash, s, pet.color)
        // Belly / accent patch
        part(mSphere, 0f, -s * 0.25f, -s * 0.55f, s * 0.55f, s * 0.5f, s * 0.4f, pet.accent)
        // Eyes
        for (side in intArrayOf(-1, 1)) {
            part(mSphere, side * s * 0.34f, s * 0.22f, -s * 0.82f,
                s * 0.13f, s * 0.16f, s * 0.1f, 0x241A33, unlit = true)
        }
        // Distinct ears / horns / crest per pet model
        when (pet.id) {
            "pet_bunny" -> for (side in intArrayOf(-1, 1)) {
                part(mSphere, side * s * 0.4f, s * 1.25f, 0f,
                    s * 0.22f, s * 0.75f, s * 0.22f, pet.color)
                part(mSphere, side * s * 0.4f, s * 1.25f, -s * 0.12f,
                    s * 0.11f, s * 0.5f, s * 0.1f, pet.accent)
            }
            "pet_galaxy_ram" -> for (side in intArrayOf(-1, 1)) {
                part(mTorusFull, side * s * 0.85f, s * 0.55f, 0f,
                    s * 0.5f, s * 0.5f, s * 0.5f, pet.accent, ry = 90f)
            }
            "pet_crystal" -> {
                part(mSphere, 0f, s * 1.15f, 0f, s * 0.3f, s * 0.8f, s * 0.3f, pet.accent, alpha = 0.9f)
                glow(0f, 0f, 0f, 2.2f, pet.accent, 0.16f)
            }
            "pet_donut" -> {
                part(mTorusFull, 0f, s * 0.15f, 0f,
                    s * 0.85f, s * 0.85f, s * 0.85f, pet.accent, rxExtra = 90f)
            }
            "pet_penguin" -> {
                part(mSphere, 0f, s * 0.05f, -s * 0.95f,
                    s * 0.22f, s * 0.14f, s * 0.25f, pet.accent)
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.95f, 0f, 0f,
                        s * 0.28f, s * 0.6f, s * 0.4f, pet.color)
                }
            }
            "pet_christmas", "pet_birthday" -> { // Santa / party hat cone
                part(mSphere, 0f, s * 1.05f, 0f, s * 0.55f, s * 0.35f, s * 0.55f, 0xFFFFFF)
                part(mSphere, s * 0.18f, s * 1.45f, 0f, s * 0.38f, s * 0.62f, s * 0.38f, pet.accent)
                part(mSphere, s * 0.38f, s * 1.95f, 0f, s * 0.2f, s * 0.2f, s * 0.2f, 0xFFFFFF)
            }
            "pet_halloween" -> { // pumpkin stem + glow
                part(mSphere, 0f, s * 1.0f, 0f, s * 0.16f, s * 0.42f, s * 0.16f, 0x2E8A4A)
                glow(0f, 0f, 0f, 2.4f, 0xFF8C1A, 0.18f)
            }
            "pet_easter" -> for (side in intArrayOf(-1, 1)) { // bunny ears
                part(mSphere, side * s * 0.4f, s * 1.3f, 0f,
                    s * 0.22f, s * 0.8f, s * 0.22f, pet.color)
                part(mSphere, side * s * 0.4f, s * 1.3f, -s * 0.12f,
                    s * 0.11f, s * 0.55f, s * 0.1f, pet.accent)
            }
            "pet_valentine", "pet_stpatricks", "pet_rainbow", "pet_golden", "pet_galaxy", "pet_fireworks" -> {
                // Floating heart/clover/star sparkle crest
                val crestDy = s * 1.35f + kotlin.math.sin(engine.t * 5f) * s * 0.15f
                part(mSphere, 0f, crestDy, 0f, s * 0.34f, s * 0.34f, s * 0.2f, pet.accent, unlit = true)
                glow(0f, crestDy, 0f, 1.6f, pet.accent, 0.22f)
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.55f, s * 0.85f, 0f,
                        s * 0.3f, s * 0.42f, s * 0.3f, pet.accent)
                }
            }
            "pet_ice", "pet_lava" -> { // crystal / flame crest
                part(mSphere, 0f, s * 1.2f, 0f, s * 0.3f, s * 0.85f, s * 0.3f, pet.accent, alpha = 0.92f)
                glow(0f, 0f, 0f, 2.3f, pet.color, 0.18f)
            }
            "pet_alien_puffle_mint", "pet_alien_puffle_berry", "pet_alien_puffle_soda",
            "pet_alien_puffle_grape", "pet_alien_puffle_lemon", "pet_alien_puffle_cola",
            "pet_alien_puffle_ufo", "pet_alien_puffle_nebula", "pet_alien_puffle_crystal",
            "pet_alien_puffle_rainbow", "pet_alien_puffle_golden_ufo",
            "pet_alien_puffle_galaxy_queen" -> {
                // Alien puffle: the classic round puffle body/eyes/fluff
                // above, with alien traits on that same model -- antennae
                // with glowing candy orbs, fluff ears, a mini UFO saucer
                // ring around the base and a soft glow.
                for (side in intArrayOf(-1, 1)) {
                    part(mSphere, side * s * 0.55f, s * 0.85f, 0f,
                        s * 0.3f, s * 0.42f, s * 0.3f, pet.accent) // fluff ear
                    part(mCylinder, side * s * 0.36f, s * 1.28f, 0f,
                        s * 0.06f, s * 0.62f, s * 0.06f, pet.color, rz = -side * 24f) // antenna
                    part(mSphere, side * s * 0.62f, s * 1.66f, 0f,
                        s * 0.18f, s * 0.18f, s * 0.18f, pet.accent, unlit = true,
                        alpha = 0.75f + 0.25f * sin(engine.t * 6f + side)) // glowing orb
                }
                part(mTorusFull, 0f, -s * 0.88f, 0f,
                    s * 1.18f, s * 1.18f, s * 1.18f, pet.accent, rxExtra = 90f,
                    alpha = 0.9f, unlit = true) // mini UFO saucer ring
                for (k in 0 until 6) {
                    val a = k * 1.047f + engine.t * 2.2f
                    part(mSphere, cos(a) * s * 1.18f, -s * 0.88f, sin(a) * s * 1.18f,
                        s * 0.11f, s * 0.11f, s * 0.11f, 0xFFE94D, unlit = true) // saucer lights
                }
                glow(0f, s * 0.5f, 0f, 2.3f, pet.accent, 0.18f + 0.06f * sin(engine.t * 5f))
            }
            else -> for (side in intArrayOf(-1, 1)) { // puffle / fluffy ears
                part(mSphere, side * s * 0.55f, s * 0.85f, 0f,
                    s * 0.3f, s * 0.42f, s * 0.3f, pet.accent)
            }
        }
    }

    /**
     * One candy crystal collectible: distinct 3D shape, colors and glow per
     * type, spinning and bobbing over the track. Rarer types are bigger.
     */
    private fun drawCandyCrystalPickup(def: CandyCrystalDef, wx: Float, wy: Float, wz: Float, magPulse: Float) {
        val bob = sin(engine.t * 3.6f + wz * 0.35f) * 0.18f
        val y = wy + bob
        val spin = engine.t * 140f + wz * 18f
        val rarityScale = when (def.rarity) {
            CrystalRarity.COMMON -> 0.85f
            CrystalRarity.RARE -> 1.0f
            CrystalRarity.EPIC -> 1.18f
            CrystalRarity.LEGENDARY -> 1.38f
        }
        val sc = rarityScale * magPulse
        val mainCol = if (def.shape == CrystalShape.TEARDROP || def.shape == CrystalShape.ORB) {
            hueToRgb(engine.t * 0.45f + wz * 0.02f)
        } else def.color
        // Glow halo + ground sparkle ring so crystals read as premium pickups.
        drawMesh(mSphere, tx = wx, ty = y, tz = wz, sx = 1.05f * sc, sy = 1.05f * sc, sz = 1.05f * sc, colorHex = def.accent, alpha = 0.20f, unlit = true)
        drawMesh(mTorusFull, tx = wx, ty = y - 0.72f * sc, tz = wz, rx = 90f, ry = spin * 0.6f, sx = 0.62f * sc, sy = 0.62f * sc, sz = 0.62f * sc, colorHex = def.accent, alpha = 0.55f, unlit = true)
        when (def.shape) {
            CrystalShape.SHARD -> {
                drawMesh(mCrystal, tx = wx, ty = y, tz = wz, ry = spin, rz = 14f, sx = 0.42f * sc, sy = 0.95f * sc, sz = 0.42f * sc, colorHex = mainCol, alpha = 0.92f)
                drawMesh(mCrystal, tx = wx + 0.3f * sc, ty = y - 0.28f * sc, tz = wz, ry = spin, rz = -22f, sx = 0.26f * sc, sy = 0.55f * sc, sz = 0.26f * sc, colorHex = def.accent, alpha = 0.9f, unlit = true)
            }
            CrystalShape.POINT -> {
                drawMesh(mCone, tx = wx, ty = y + 0.18f * sc, tz = wz, ry = spin, sx = 0.48f * sc, sy = 1.05f * sc, sz = 0.48f * sc, colorHex = mainCol, alpha = 0.94f)
                drawMesh(mCylinder, tx = wx, ty = y - 0.42f * sc, tz = wz, ry = spin, sx = 0.4f * sc, sy = 0.3f * sc, sz = 0.4f * sc, colorHex = def.accent, unlit = true)
            }
            CrystalShape.SPIKE -> {
                for (k in -1..1) {
                    drawMesh(mCrystal, tx = wx + k * 0.34f * sc, ty = y - abs(k) * 0.16f * sc, tz = wz, ry = spin, rz = k * -20f, sx = 0.3f * sc, sy = (0.95f - abs(k) * 0.25f) * sc, sz = 0.3f * sc, colorHex = if (k == 0) mainCol else def.accent, alpha = 0.92f)
                }
            }
            CrystalShape.PRISM -> {
                drawMesh(mBox, tx = wx, ty = y, tz = wz, ry = spin, rz = 45f, sx = 0.72f * sc, sy = 0.72f * sc, sz = 0.5f * sc, colorHex = mainCol, alpha = 0.9f)
                drawMesh(mBox, tx = wx, ty = y, tz = wz, ry = spin, rz = 45f, sx = 0.4f * sc, sy = 0.4f * sc, sz = 0.56f * sc, colorHex = def.accent, alpha = 0.95f, unlit = true)
            }
            CrystalShape.CLUSTER -> {
                drawMesh(mCrystal, tx = wx, ty = y + 0.1f * sc, tz = wz, ry = spin, sx = 0.4f * sc, sy = 0.85f * sc, sz = 0.4f * sc, colorHex = mainCol, alpha = 0.94f)
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCrystal, tx = wx + side * 0.38f * sc, ty = y - 0.22f * sc, tz = wz + 0.1f * sc, ry = spin, rz = side * -28f, sx = 0.28f * sc, sy = 0.6f * sc, sz = 0.28f * sc, colorHex = def.accent, alpha = 0.92f)
                }
                drawMesh(mSphere, tx = wx, ty = y - 0.48f * sc, tz = wz, sx = 0.5f * sc, sy = 0.3f * sc, sz = 0.5f * sc, colorHex = mainCol)
            }
            CrystalShape.HEART -> {
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mSphere, tx = wx + side * 0.26f * sc, ty = y + 0.28f * sc, tz = wz, ry = spin, sx = 0.36f * sc, sy = 0.36f * sc, sz = 0.3f * sc, colorHex = mainCol, alpha = 0.94f)
                }
                drawMesh(mCone, tx = wx, ty = y - 0.28f * sc, tz = wz, ry = spin, rz = 180f, sx = 0.52f * sc, sy = 0.85f * sc, sz = 0.34f * sc, colorHex = mainCol, alpha = 0.94f)
                drawMesh(mSphere, tx = wx - 0.18f * sc, ty = y + 0.38f * sc, tz = wz + 0.24f * sc, sx = 0.13f * sc, sy = 0.13f * sc, sz = 0.1f * sc, colorHex = 0xFFFFFF, alpha = 0.9f, unlit = true)
            }
            CrystalShape.GEODE -> {
                drawMesh(mSphere, tx = wx, ty = y, tz = wz, ry = spin, sx = 0.62f * sc, sy = 0.68f * sc, sz = 0.62f * sc, colorHex = 0x5A4A6A, alpha = 0.96f)
                for (k in 0 until 5) {
                    val a = k * 1.256f
                    drawMesh(mCrystal, tx = wx + cos(a) * 0.3f * sc, ty = y + sin(a) * 0.3f * sc, tz = wz + 0.42f * sc, ry = spin, rz = k * 35f, sx = 0.18f * sc, sy = 0.42f * sc, sz = 0.18f * sc, colorHex = if (k % 2 == 0) mainCol else def.accent, unlit = true)
                }
            }
            CrystalShape.CHUNK -> {
                drawMesh(mBox, tx = wx, ty = y, tz = wz, ry = spin, rx = 18f, rz = 24f, sx = 0.78f * sc, sy = 0.66f * sc, sz = 0.7f * sc, colorHex = mainCol, alpha = 0.96f)
                drawMesh(mCrystal, tx = wx + 0.2f * sc, ty = y + 0.42f * sc, tz = wz, ry = spin, rz = -18f, sx = 0.24f * sc, sy = 0.55f * sc, sz = 0.24f * sc, colorHex = def.accent, unlit = true)
            }
            CrystalShape.ORB -> {
                drawMesh(mSphere, tx = wx, ty = y, tz = wz, sx = 0.58f * sc, sy = 0.58f * sc, sz = 0.58f * sc, colorHex = mainCol, alpha = 0.78f, unlit = true)
                drawMesh(mSphere, tx = wx, ty = y, tz = wz, sx = 0.3f * sc, sy = 0.3f * sc, sz = 0.3f * sc, colorHex = 0xFFFFFF, alpha = 0.95f, unlit = true)
                drawMesh(mTorusFull, tx = wx, ty = y, tz = wz, rx = 68f, ry = spin, sx = 0.82f * sc, sy = 0.82f * sc, sz = 0.82f * sc, colorHex = def.accent, alpha = 0.8f, unlit = true)
            }
            CrystalShape.STAR -> {
                drawMesh(mBox, tx = wx, ty = y, tz = wz, ry = spin, sx = 0.28f * sc, sy = 1.25f * sc, sz = 0.28f * sc, colorHex = mainCol, alpha = 0.95f, unlit = true)
                drawMesh(mBox, tx = wx, ty = y, tz = wz, ry = spin, rz = 90f, sx = 0.28f * sc, sy = 1.25f * sc, sz = 0.28f * sc, colorHex = mainCol, alpha = 0.95f, unlit = true)
                drawMesh(mCrystal, tx = wx, ty = y, tz = wz, ry = spin, sx = 0.34f * sc, sy = 0.55f * sc, sz = 0.34f * sc, colorHex = def.accent, unlit = true)
            }
            CrystalShape.CRESCENT -> {
                drawMesh(mTorusHalf, tx = wx, ty = y, tz = wz, ry = spin, rz = 90f, sx = 0.72f * sc, sy = 0.82f * sc, sz = 0.4f * sc, colorHex = mainCol, alpha = 0.95f, unlit = true)
                drawMesh(mCrystal, tx = wx + 0.42f * sc, ty = y + 0.3f * sc, tz = wz, ry = spin, sx = 0.2f * sc, sy = 0.45f * sc, sz = 0.2f * sc, colorHex = def.accent, unlit = true)
            }
            CrystalShape.TEARDROP -> {
                drawMesh(mSphere, tx = wx, ty = y - 0.28f * sc, tz = wz, sx = 0.52f * sc, sy = 0.58f * sc, sz = 0.52f * sc, colorHex = mainCol, alpha = 0.9f, unlit = true)
                drawMesh(mCone, tx = wx, ty = y + 0.42f * sc, tz = wz, ry = spin, sx = 0.4f * sc, sy = 0.85f * sc, sz = 0.4f * sc, colorHex = mainCol, alpha = 0.9f, unlit = true)
                drawMesh(mSphere, tx = wx, ty = y - 0.28f * sc, tz = wz, sx = 0.26f * sc, sy = 0.3f * sc, sz = 0.26f * sc, colorHex = 0xFFFFFF, alpha = 0.95f, unlit = true)
                drawMesh(mTorusFull, tx = wx, ty = y, tz = wz, rx = 90f, ry = -spin, sx = 0.88f * sc, sy = 0.88f * sc, sz = 0.88f * sc, colorHex = def.accent, alpha = 0.75f, unlit = true)
            }
        }
        // Twinkle cross
        val tw = 0.6f + 0.4f * sin(engine.t * 6f + wz)
        drawMesh(mBox, tx = wx, ty = y + 0.75f * sc, tz = wz, sx = 0.5f * sc * tw, sy = 0.07f * sc, sz = 0.07f * sc, colorHex = 0xFFFFFF, alpha = 0.85f, unlit = true)
        drawMesh(mBox, tx = wx, ty = y + 0.75f * sc, tz = wz, sx = 0.07f * sc, sy = 0.5f * sc * tw, sz = 0.07f * sc, colorHex = 0xFFFFFF, alpha = 0.85f, unlit = true)
    }

    /**
     * In-level crystal world design for one track segment: faceted seams and
     * glowing gem inlays in the track, crystal shard rails, glowing side
     * formations and a geode arch over the road. All inside the playable
     * level, colored from the theme so each crystal world reads differently.
     */
    private fun drawCrystalSegmentDesign(sz: Float, ti: Int) {
        val theme = GameCatalog.THEMES[ti]
        val segIdx = Math.round(-sz / PhysicsConfig.SEG_LEN)
        val halfW = PhysicsConfig.HALF_W
        val prism = ti == GameCatalog.PRISM_FALLS_THEME_INDEX
        // Faceted diagonal seams across the crystal track surface.
        for (k in 0 until 4) {
            val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + (PhysicsConfig.SEG_LEN / 4f) * (k + 0.5f)
            val seamCol = if (prism) hueToRgb(engine.t * 0.3f + k * 0.22f + segIdx * 0.1f) else theme.rail
            drawMesh(mBox, tx = 0f, ty = 0.115f, tz = zz, ry = if ((segIdx + k) % 2 == 0) 24f else -24f, sx = PhysicsConfig.ROAD_W * 0.92f, sy = 0.03f, sz = 0.14f, colorHex = seamCol, alpha = 0.38f, unlit = true)
        }
        // Glowing gem inlays set into the lanes.
        val laneXs = floatArrayOf(-7f, -3.5f, 0f, 3.5f, 7f)
        for ((i, lx) in laneXs.withIndex()) {
            if ((segIdx + i) % 2 != 0) continue
            val zz = sz + ((i % 3) - 1) * 5.5f
            val gemCol = if (prism) hueToRgb(i * 0.2f + segIdx * 0.13f) else theme.sprinkles[i % theme.sprinkles.size]
            drawMesh(mBox, tx = lx, ty = 0.12f, tz = zz, ry = 45f, sx = 0.62f, sy = 0.05f, sz = 0.62f, colorHex = gemCol, alpha = 0.85f, unlit = true)
            drawMesh(mSphere, tx = lx, ty = 0.16f, tz = zz, sx = 0.55f, sy = 0.12f, sz = 0.55f, colorHex = gemCol, alpha = 0.25f, unlit = true)
        }
        // Crystal shard rails along both track edges.
        for (side in intArrayOf(-1, 1)) {
            for (k in 0 until 5) {
                val zz = sz - PhysicsConfig.SEG_LEN * 0.5f + k * (PhysicsConfig.SEG_LEN / 5f) + 2f
                val h = 0.55f + ((segIdx + k + if (side > 0) 2 else 0) % 3) * 0.22f
                drawMesh(mCrystal, tx = side * (halfW + 0.45f), ty = h * 0.5f, tz = zz, rz = side * -12f, sx = 0.3f, sy = h, sz = 0.3f, colorHex = if (k % 2 == 0) theme.rail else theme.hurdle, alpha = 0.95f)
            }
            // Glowing side formations: big crystal clusters off the road.
            val fx = side * (15.5f + (Math.floorMod(segIdx, 3)) * 1.6f)
            val fz = sz + if (side > 0) 3.5f else -3.5f
            val baseH = 3.2f + Math.floorMod(segIdx + if (side > 0) 1 else 0, 3) * 0.9f
            drawMesh(mCrystal, tx = fx, ty = baseH * 0.5f - 0.4f, tz = fz, rz = side * -10f, sx = 1.15f, sy = baseH, sz = 1.15f, colorHex = theme.hurdle, alpha = 0.94f)
            drawMesh(mCrystal, tx = fx + side * 1.7f, ty = baseH * 0.32f - 0.4f, tz = fz + 1.2f, rz = side * -24f, sx = 0.8f, sy = baseH * 0.64f, sz = 0.8f, colorHex = theme.rail, alpha = 0.94f)
            drawMesh(mCrystal, tx = fx - side * 1.5f, ty = baseH * 0.24f - 0.4f, tz = fz - 1f, rz = side * 18f, sx = 0.62f, sy = baseH * 0.48f, sz = 0.62f, colorHex = theme.sprinkles[Math.floorMod(segIdx, theme.sprinkles.size)], alpha = 0.92f, unlit = true)
            drawMesh(mSphere, tx = fx, ty = baseH * 0.55f, tz = fz, sx = 2.6f, sy = 2.2f, sz = 2.6f, colorHex = theme.rail, alpha = 0.14f, unlit = true)
        }
        // Geode arch over the road every other segment, with hanging gems
        // and translucent prism light beams.
        if (Math.floorMod(segIdx, 2) == 0) {
            drawMesh(mTorusHalf, tx = 0f, ty = 0.2f, tz = sz, sx = halfW + 1.1f, sy = 6.4f, sz = 0.85f, colorHex = theme.spongeDark, alpha = 0.97f)
            drawMesh(mTorusHalf, tx = 0f, ty = 0.2f, tz = sz + 0.35f, sx = halfW + 0.55f, sy = 5.9f, sz = 0.5f, colorHex = theme.hurdle, alpha = 0.85f, unlit = true)
            for (k in -3..3) {
                val gx = k * 2.9f
                val gy = 5.9f - abs(k) * 0.55f
                val gemCol = if (prism) hueToRgb(k * 0.16f + engine.t * 0.25f) else theme.sprinkles[Math.floorMod(k + segIdx, theme.sprinkles.size)]
                drawMesh(mCone, tx = gx, ty = gy, tz = sz, rz = 180f, sx = 0.34f, sy = 1.05f, sz = 0.34f, colorHex = gemCol, alpha = 0.95f, unlit = true)
                drawMesh(mSphere, tx = gx, ty = gy - 0.4f, tz = sz, sx = 0.7f, sy = 0.7f, sz = 0.7f, colorHex = gemCol, alpha = 0.18f, unlit = true)
            }
            for (side in intArrayOf(-1, 1)) {
                drawMesh(mBox, tx = side * 4.6f, ty = 3.1f, tz = sz - 1.6f, rz = side * 32f, sx = 1.5f, sy = 6.4f, sz = 0.08f, colorHex = theme.rail, alpha = 0.10f, unlit = true)
            }
        }
    }

    /** Crystal shard / geode hazards for the crystal worlds. True if drawn. */
    private fun drawCrystalObstacle(o: ObstacleObj, wx: Float, wz: Float): Boolean {
        val theme = GameCatalog.THEMES[engine.activeThemeIndex]
        val main = theme.hurdle
        val accent = theme.rail
        when (o.kind) {
            ObstacleKind.FENCE -> {
                // Shard fence: a row of crystal spikes on a stone base.
                drawMesh(mBox, tx = wx, ty = 0.16f, tz = wz, sx = 3.4f, sy = 0.32f, sz = 0.7f, colorHex = theme.spongeDark)
                for (k in -2..2) {
                    val h = 1.25f - abs(k) * 0.16f
                    drawMesh(mCrystal, tx = wx + k * 0.68f, ty = h * 0.5f + 0.25f, tz = wz, rz = k * -7f, sx = 0.34f, sy = h, sz = 0.34f, colorHex = if (k % 2 == 0) main else accent, alpha = 0.95f)
                }
            }
            ObstacleKind.BAR, ObstacleKind.NEON_GATE -> {
                // Geode gate: crystal pillars and a gem beam to slide under.
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCrystal, tx = wx + side * 1.5f, ty = 1.05f, tz = wz, rz = side * -8f, sx = 0.46f, sy = 2.1f, sz = 0.46f, colorHex = main, alpha = 0.96f)
                }
                drawMesh(mBox, tx = wx, ty = 2.15f, tz = wz, sx = 3.5f, sy = 0.42f, sz = 0.55f, colorHex = theme.spongeDark)
                for (k in -2..2) {
                    drawMesh(mCone, tx = wx + k * 0.66f, ty = 1.72f, tz = wz, rz = 180f, sx = 0.2f, sy = 0.62f, sz = 0.2f, colorHex = if (k % 2 == 0) accent else main, alpha = 0.95f, unlit = true)
                }
                drawMesh(mSphere, tx = wx, ty = 2.15f, tz = wz, sx = 2.2f, sy = 0.8f, sz = 0.8f, colorHex = accent, alpha = 0.16f, unlit = true)
            }
            ObstacleKind.HARD_CANDY -> {
                // Crystal chunk with a glowing core.
                drawMesh(mCrystal, tx = wx, ty = 0.85f, tz = wz, ry = o.rotY * 57.3f, sx = 0.85f, sy = 1.7f, sz = 0.85f, colorHex = main, alpha = 0.94f)
                drawMesh(mSphere, tx = wx, ty = 0.8f, tz = wz, sx = 0.42f, sy = 0.42f, sz = 0.42f, colorHex = accent, alpha = 0.9f, unlit = true)
                for (side in intArrayOf(-1, 1)) {
                    drawMesh(mCrystal, tx = wx + side * 0.85f, ty = 0.45f, tz = wz + 0.2f, rz = side * -26f, sx = 0.36f, sy = 0.9f, sz = 0.36f, colorHex = accent, alpha = 0.92f)
                }
            }
            ObstacleKind.PEPPERMINT -> {
                // Spinning crystal disc.
                drawMesh(mCylinder, tx = wx, ty = 1.45f, tz = wz, rx = 90f, rz = o.rotY * 57.3f, sx = 1.4f, sy = 0.42f, sz = 1.4f, colorHex = main, alpha = 0.92f)
                drawMesh(mCylinder, tx = wx, ty = 1.45f, tz = wz, rx = 90f, rz = -o.rotY * 57.3f, sx = 0.95f, sy = 0.48f, sz = 0.95f, colorHex = accent, alpha = 0.95f, unlit = true)
                drawMesh(mCrystal, tx = wx, ty = 1.45f, tz = wz + 0.3f, sx = 0.3f, sy = 0.65f, sz = 0.3f, colorHex = 0xFFFFFF, unlit = true)
            }
            ObstacleKind.JAWBREAKER -> {
                // Rolling geode orb with a glowing heart.
                drawMesh(mSphere, tx = wx, ty = 1.28f, tz = wz, rx = o.rotY * 57.3f, sx = 1.28f, sy = 1.28f, sz = 1.28f, colorHex = theme.spongeDark, alpha = 0.97f)
                drawMesh(mSphere, tx = wx, ty = 1.28f, tz = wz, sx = 0.62f, sy = 0.62f, sz = 0.62f, colorHex = accent, alpha = 0.9f, unlit = true)
                drawMesh(mTorusFull, tx = wx, ty = 1.28f, tz = wz, rx = 90f, rz = o.rotY * 40f, sx = 1.38f, sy = 1.38f, sz = 1.38f, colorHex = main, alpha = 0.8f, unlit = true)
                for (k in 0 until 6) {
                    val a = k * 1.047f + o.rotY
                    drawMesh(mCrystal, tx = wx + cos(a) * 1.25f, ty = 1.28f + sin(a) * 1.25f, tz = wz, rz = -a * 57.3f, sx = 0.22f, sy = 0.5f, sz = 0.22f, colorHex = main, alpha = 0.95f)
                }
            }
            else -> return false
        }
        return true
    }

    /**
     * One crystal-gummy character as a real procedural 3D model: translucent
     * faceted gummy body, glowing inner core, belly gem, facet shard ring,
     * gummy arms, eyes/cheeks and its own crown geometry. Parts roll, jump
     * and squash with the hero pose (run spin, slide duck, jump stretch).
     */
    private fun drawCrystalCharacter(def: CrystalCharacterDef) {
        val cx = engine.ballX
        val cy = engine.heroRenderY + engine.heroBobY
        val cz = engine.ballZ
        val roll = engine.heroRotX
        val yaw = engine.heroGroupRotY + engine.heroRotY
        val lean = engine.heroGroupRotZ
        val r = PhysicsConfig.BALL_R
        fun part(
            mesh: GpuMesh, dx: Float, dy: Float, dz: Float,
            sx: Float, sy: Float, sz: Float, colorHex: Int,
            alpha: Float = 1f, unlit: Boolean = false,
            rxE: Float = 0f, ryE: Float = 0f, rzE: Float = 0f
        ) {
            val x1 = dx * cos(yaw) + dz * sin(yaw)
            val z1 = -dx * sin(yaw) + dz * cos(yaw)
            val y2 = dy * cos(roll) - z1 * sin(roll)
            val z2 = dy * sin(roll) + z1 * cos(roll)
            val x3 = x1 * cos(lean) - y2 * sin(lean)
            val y3 = x1 * sin(lean) + y2 * cos(lean)
            drawMesh(
                mesh,
                tx = cx + x3 * engine.heroScaleX,
                ty = cy + y3 * engine.heroScaleY,
                tz = cz + z2 * engine.heroScaleZ,
                rx = roll * 57.2958f + rxE, ry = yaw * 57.2958f + ryE, rz = lean * 57.2958f + rzE,
                sx = sx * engine.heroScaleX, sy = sy * engine.heroScaleY, sz = sz * engine.heroScaleZ,
                colorHex = colorHex, alpha = alpha, unlit = unlit
            )
        }
        val accent = if (def.id == "crystal_opal") hueToRgb(engine.t * 0.35f) else def.accentColor
        val pulse = 1f + sin(engine.t * 5f) * 0.06f
        // Soft glow, glowing inner core, then the translucent gummy body.
        part(mSphere, 0f, 0f, 0f, r * 1.28f, r * 1.28f, r * 1.28f, accent, alpha = 0.16f, unlit = true)
        part(mSphere, 0f, 0f, 0f, r * 0.55f * def.bodyWidth * pulse, r * 0.55f * def.bodyHeight * pulse, r * 0.55f * pulse, def.coreColor, unlit = true)
        part(mSphere, 0f, 0f, 0f, r * def.bodyWidth, r * def.bodyHeight, r * 0.98f, def.bodyColor, alpha = 0.82f)
        // Facet shard ring around the equator.
        for (i in 0 until def.facetCount) {
            val a = i * (2f * PI.toFloat()) / def.facetCount
            part(
                mCrystal,
                cos(a) * r * 0.94f * def.bodyWidth, sin(a) * r * 0.94f * def.bodyHeight, 0f,
                0.17f, 0.36f, 0.17f,
                if (i % 2 == 0) accent else def.coreColor,
                alpha = 0.95f, rzE = -a * 57.2958f + 90f
            )
        }
        // Belly gem, eyes, cheeks and gummy arms (face toward -Z, the run direction).
        part(mCrystal, 0f, -r * 0.18f, -r * 0.86f, 0.3f, 0.46f, 0.2f, accent, unlit = true, rxE = 180f)
        val blink = heroBlinkScale(engine.t)
        for (side in intArrayOf(-1, 1)) {
            part(mSphere, side * r * 0.34f, r * 0.2f, -r * 0.84f, 0.14f, 0.19f * blink, 0.1f, 0x241A33, unlit = true)
            part(mSphere, side * r * 0.3f, r * 0.3f, -r * 0.92f, 0.05f, 0.05f * blink, 0.04f, 0xFFFFFF, unlit = true)
            part(mSphere, side * r * 0.58f, -r * 0.08f, -r * 0.78f, 0.16f, 0.1f, 0.08f, accent, alpha = 0.8f, unlit = true)
            part(mSphere, side * r * 1.04f, -r * 0.12f, 0f, 0.23f, 0.36f, 0.23f, def.bodyColor, alpha = 0.9f, rzE = side * 28f)
            part(mCrystal, side * r * 1.22f, -r * 0.42f, 0f, 0.14f, 0.3f, 0.14f, accent, alpha = 0.95f, rzE = side * 35f)
        }
        // Crown / shard hair: a different geometry per character.
        val topY = r * def.bodyHeight
        when (def.crown) {
            CrystalCrownKind.MOHAWK -> {
                for (k in -2..2) {
                    val h = 0.85f - abs(k) * 0.16f
                    part(mCrystal, 0f, topY + h * 0.32f, k * r * 0.34f, 0.2f, h, 0.3f, if (k % 2 == 0) accent else def.coreColor, alpha = 0.96f, rxE = k * 14f)
                }
            }
            CrystalCrownKind.GEM_CROWN -> {
                part(mTorusFull, 0f, topY * 0.82f, 0f, r * 0.66f, r * 0.66f, r * 0.66f, accent, unlit = true, rxE = 90f)
                for (k in 0 until 6) {
                    val a = k * 1.047f
                    part(mCrystal, cos(a) * r * 0.62f, topY * 0.82f + 0.3f, sin(a) * r * 0.62f, 0.18f, 0.52f, 0.18f, if (k % 2 == 0) def.coreColor else accent, alpha = 0.97f, rzE = cos(a) * -18f, rxE = sin(a) * 18f)
                }
            }
            CrystalCrownKind.FIN_CREST -> {
                for (k in -1..1) {
                    part(mCone, 0f, topY + 0.34f - abs(k) * 0.12f, k * r * 0.4f, 0.14f, 0.8f - abs(k) * 0.2f, 0.52f, if (k == 0) accent else def.coreColor, alpha = 0.94f, rxE = k * 22f)
                }
            }
            CrystalCrownKind.HORNS -> {
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * r * 0.62f, topY * 0.92f, 0f, 0.3f, 0.95f, 0.3f, accent, alpha = 0.96f, rzE = side * -38f)
                    part(mCrystal, side * r * 0.95f, topY * 1.18f, 0f, 0.16f, 0.42f, 0.16f, def.coreColor, unlit = true, rzE = side * -55f)
                }
            }
            CrystalCrownKind.STAR_ANTENNA -> {
                part(mCylinder, 0f, topY + 0.3f, 0f, 0.09f, 0.65f, 0.09f, accent, unlit = true)
                part(mBox, 0f, topY + 0.78f, 0f, 0.16f, 0.85f, 0.16f, def.coreColor, unlit = true, ryE = engine.t * 160f)
                part(mBox, 0f, topY + 0.78f, 0f, 0.85f, 0.16f, 0.16f, def.coreColor, unlit = true, ryE = engine.t * 160f)
                part(mSphere, 0f, topY + 0.78f, 0f, 0.2f, 0.2f, 0.2f, accent, unlit = true)
            }
            CrystalCrownKind.BLOOM -> {
                for (k in 0 until 6) {
                    val a = k * 1.047f
                    part(mSphere, cos(a) * r * 0.52f, topY * 0.9f, sin(a) * r * 0.52f, 0.34f, 0.18f, 0.34f, if (k % 2 == 0) accent else def.coreColor, alpha = 0.95f)
                }
                part(mCrystal, 0f, topY * 0.98f, 0f, 0.26f, 0.55f, 0.26f, accent, unlit = true)
            }
            CrystalCrownKind.BUBBLES -> {
                val sizes = floatArrayOf(0.42f, 0.3f, 0.5f, 0.26f, 0.34f)
                for (k in sizes.indices) {
                    val a = k * 1.256f + sin(engine.t * 2.4f + k) * 0.15f
                    part(mSphere, cos(a) * r * 0.5f, topY * 0.92f + (k % 2) * 0.22f, sin(a) * r * 0.5f, sizes[k], sizes[k], sizes[k], if (k % 2 == 0) accent else def.coreColor, alpha = 0.55f, unlit = true)
                }
            }
            CrystalCrownKind.BACK_SPIKES -> {
                for (k in 0 until 4) {
                    val h = 0.95f - k * 0.16f
                    part(mCrystal, 0f, topY * (0.95f - k * 0.34f), r * (0.45f + k * 0.3f), 0.24f, h, 0.24f, if (k % 2 == 0) accent else def.coreColor, alpha = 0.97f, rxE = 42f + k * 10f)
                }
                for (side in intArrayOf(-1, 1)) {
                    part(mCone, side * r * 0.55f, topY * 0.95f, r * 0.2f, 0.24f, 0.7f, 0.24f, accent, alpha = 0.96f, rzE = side * -30f, rxE = 24f)
                }
            }
            CrystalCrownKind.HALO -> {
                part(mTorusFull, 0f, topY + 0.55f + sin(engine.t * 3f) * 0.07f, 0f, r * 0.72f, r * 0.72f, r * 0.72f, accent, alpha = 0.9f, unlit = true, rxE = 90f)
                for (k in 0 until 5) {
                    val a = k * 1.256f + engine.t * 1.8f
                    part(mCrystal, cos(a) * r * 0.72f, topY + 0.55f + sin(engine.t * 3f) * 0.07f, sin(a) * r * 0.72f, 0.15f, 0.36f, 0.15f, hueToRgb(k * 0.2f + engine.t * 0.3f), unlit = true)
                }
            }
            CrystalCrownKind.DIAMOND_CROWN -> {
                part(mTorusFull, 0f, topY * 0.8f, 0f, r * 0.7f, r * 0.7f, r * 0.7f, accent, unlit = true, rxE = 90f)
                part(mCrystal, 0f, topY + 0.42f, 0f, 0.52f, 1.15f, 0.52f, def.coreColor, alpha = 0.97f, unlit = true, ryE = engine.t * 90f)
                for (side in intArrayOf(-1, 1)) {
                    part(mCrystal, side * r * 0.68f, topY * 0.95f, 0f, 0.26f, 0.7f, 0.26f, accent, alpha = 0.96f, rzE = side * -24f)
                }
            }
        }
        // Orbiting sparkle shards in the character's accent color.
        for (i in 0 until 3) {
            val a = engine.t * 2.2f + i * 2.094f
            drawMesh(
                mCrystal,
                tx = cx + cos(a) * r * 1.5f,
                ty = cy + sin(engine.t * 3f + i * 1.7f) * 0.28f,
                tz = cz + sin(a) * r * 1.5f,
                ry = engine.t * 200f + i * 60f,
                sx = 0.13f, sy = 0.27f, sz = 0.13f,
                colorHex = accent, alpha = 0.92f, unlit = true
            )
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
        val crystalChar = GameCatalog.crystalCharacterById(engine.save.skin)
        if (crystalChar != null) {
            // Crystal-gummy character: its own procedural 3D model, rolling /
            // jumping / sliding with the same hero pose as the Puff.
            drawCrystalCharacter(crystalChar)
        } else if (heroMesh != null && info != null) {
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
            val blinkScale = heroBlinkScale(engine.t)
            for (eye in info.eyes) {
                drawHeroBall(base = model, eye = eye, dark = true, blinkScale = blinkScale)
                // The white star shine at the top left of each eye blinks with the pupil.
                drawHeroBall(base = model, eye = eye, dark = false, blinkScale = blinkScale)
            }
        } else {
            drawMesh(mSphere, tx = engine.ballX, ty = engine.heroRenderY, tz = engine.ballZ, sx = PhysicsConfig.BALL_R, sy = PhysicsConfig.BALL_R * 0.96f, sz = PhysicsConfig.BALL_R, colorHex = 0xB07CF0)
        }

        // Curl shell & Candy-Crushing Fever Aura
        val k = engine.puffleCurl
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
            val tex = texTrails[dot.kind] ?: 0
            if (!dot.groundLocked) {
                // Combo bursts only; trails are always ground-painted below.
                val sc = dot.size * (0.3f + 0.7f * k)
                val alpha = dot.opacity * (k * 1.4f).coerceAtMost(1f)
                drawMesh(mPlane, tex = tex, tx = dot.x, ty = dot.y, tz = dot.z,
                    rz = dot.rotZ * 57.2958f, sx = sc, sy = sc, sz = 1f,
                    colorHex = dot.color, alpha = alpha, unlit = true)
                continue
            }
            // Painted ground trail: a bright stamp laid flat on the track at
            // the runner's path, widest/brightest under the runner and
            // tapering + fading to a soft tip behind (smooth lane-change
            // following comes from stamps laid along the real steering path).
            val (taperW, taperA) = RushFeatures.groundTrailTaper(k)
            val pulse = 0.90f + 0.10f * sin(dot.pulsePhase)
            val alpha = dot.opacity * taperA * pulse
            val width = dot.size * dot.contactWidth * taperW *
                when (dot.kind) {
                    TrailKind.GROUND_RIBBON, TrailKind.FIRE, TrailKind.LIGHTNING -> 1.55f
                    else -> 1.05f
                }
            val length = dot.size * dot.contactLength * (0.75f + 0.65f * k) *
                when (dot.kind) {
                    TrailKind.GROUND_RIBBON, TrailKind.FIRE, TrailKind.LIGHTNING -> 2.3f
                    else -> 1.35f
                }
            val angleDeg = dot.contactAngle * 57.2958f
            // Soft outer glow paint, then the bright core paint.
            drawMesh(mPlane, tx = dot.x, ty = dot.y - 0.020f, tz = dot.z + 0.10f,
                rx = 90f, rz = angleDeg, sx = width * 1.65f, sy = length * 1.25f, sz = 1f,
                colorHex = dot.color, alpha = alpha * 0.30f, unlit = true)
            drawMesh(mPlane, tx = dot.x, ty = dot.y - 0.008f, tz = dot.z + 0.05f,
                rx = 90f, rz = angleDeg, sx = width, sy = length, sz = 1f,
                colorHex = dot.color, alpha = alpha * 0.78f, unlit = true)
            // Textured stamp on top for sprinkle/star/heart-style trails.
            if (dot.kind != TrailKind.GROUND_RIBBON) {
                val sc = dot.size * taperW
                drawMesh(mPlane, tex = tex, tx = dot.x, ty = dot.y + 0.012f, tz = dot.z,
                    rx = 90f, rz = dot.rotZ * 57.2958f, sx = sc, sy = sc, sz = 1f,
                    colorHex = dot.color, alpha = alpha, unlit = true)
            } else {
                // Ribbon core: a thinner, near-white hot centre line.
                drawMesh(mPlane, tx = dot.x, ty = dot.y + 0.006f, tz = dot.z + 0.05f,
                    rx = 90f, rz = angleDeg, sx = width * 0.34f, sy = length * 0.92f, sz = 1f,
                    colorHex = 0xFFFFFF, alpha = alpha * 0.55f, unlit = true)
            }
            when (dot.kind) {
                TrailKind.FIRE -> {
                    // Flickering flames licking up from the ground paint:
                    // deterministic per-stamp phase, taller/brighter when
                    // fresh, dying down as the trail tapers away.
                    for (f in 0 until 3) {
                        val flick = 0.65f + 0.35f * sin(dot.pulsePhase * 3.1f + f * 2.13f + engine.t * 17f)
                        val fh = (0.55f + 0.75f * k) * flick * dot.size
                        drawMesh(mCone,
                            tx = dot.x + sin(dot.pulsePhase + f * 2.4f) * width * 0.26f,
                            ty = dot.y + fh * 0.5f,
                            tz = dot.z + (f - 1) * length * 0.22f,
                            sx = width * 0.30f * taperW, sy = fh, sz = width * 0.30f * taperW,
                            colorHex = dot.color, alpha = alpha * 0.72f, unlit = true)
                        drawGlow(mSphere, dot.x, dot.y + fh * 0.55f, dot.z,
                            width * 0.85f, fh * 0.9f, width * 0.85f, dot.color, alpha * 0.22f)
                    }
                }
                TrailKind.LIGHTNING -> {
                    // Jagged electric arcs crawling over the ground paint:
                    // thin bright segments at alternating angles + sparks.
                    for (a in 0 until 3) {
                        val jitter = sin(dot.pulsePhase * 5.7f + a * 3.31f + engine.t * 23f)
                        drawMesh(mBox,
                            tx = dot.x + jitter * width * 0.30f,
                            ty = dot.y + 0.10f + 0.10f * k,
                            tz = dot.z + (a - 1) * length * 0.26f,
                            ry = jitter * 48f, rz = jitter * 22f,
                            sx = 0.07f, sy = 0.07f, sz = length * 0.42f * taperW,
                            colorHex = 0xFFFFFF, alpha = alpha * 0.95f, unlit = true)
                        drawMesh(mSphere,
                            tx = dot.x - jitter * width * 0.42f,
                            ty = dot.y + 0.16f + 0.22f * k * (0.5f + 0.5f * jitter),
                            tz = dot.z + (a - 1) * length * 0.30f,
                            sx = 0.11f, sy = 0.11f, sz = 0.11f,
                            colorHex = dot.color, alpha = alpha, unlit = true)
                    }
                    drawGlow(mSphere, dot.x, dot.y + 0.22f, dot.z,
                        width * 1.1f, 0.5f, length * 0.8f, dot.color, alpha * 0.25f)
                }
                else -> {}
            }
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
