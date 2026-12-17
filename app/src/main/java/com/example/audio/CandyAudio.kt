package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import com.example.R
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class WaveType { SINE, TRIANGLE, SQUARE }

private data class ToneSeg(
    val fromHz: Float,
    val toHz: Float,
    val durSec: Float,
    val wave: WaveType,
    val gain: Float,
    val delaySec: Float = 0f
)

class CandyAudio(context: Context? = null) {
    private val executor = Executors.newFixedThreadPool(4)
    private val activeTracks = AtomicInteger(0)
    private val sampleRate = 22050

    private val soundPool: SoundPool?
    private var coinChimeId: Int = 0
    private var jumpBoingId: Int = 0

    @Volatile
    private var coinChimeLoaded = false

    @Volatile
    private var jumpBoingLoaded = false

    @Volatile
    var enabled: Boolean = true

    /** Background music preference, independent of sound effects. */
    @Volatile
    var musicOn: Boolean = true

    @Volatile
    private var appVisible: Boolean = true

    private val music = CandyMusic()

    /** Sets the effects and music preferences together and starts or stops the music to match. */
    fun setSoundState(effects: Boolean, music: Boolean) {
        enabled = effects
        musicOn = music
        refreshMusic()
    }

    /** Changes the synthesized backing track to match the active level biome. */
    fun setMusicTheme(themeIndex: Int) = music.setTheme(themeIndex)

    /** Sets background music gain without changing any sound-effect levels. */
    fun setMusicVolume(volume: Float) = music.setVolume(volume)

    /** Called when the app goes to the background or returns, so music never plays off-screen. */
    fun setAppVisible(visible: Boolean) {
        appVisible = visible
        refreshMusic()
    }

    private fun refreshMusic() {
        if (musicOn && appVisible) this.music.play() else this.music.pause()
    }

    init {
        if (context != null) {
            soundPool = runCatching {
                SoundPool.Builder()
                    .setMaxStreams(6)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .build().apply {
                        setOnLoadCompleteListener { _, sampleId, status ->
                            if (status == 0) {
                                if (sampleId == coinChimeId) coinChimeLoaded = true
                                if (sampleId == jumpBoingId) jumpBoingLoaded = true
                            }
                        }
                        coinChimeId = load(context, R.raw.coin_chime, 1)
                        jumpBoingId = load(context, R.raw.jump_boing, 1)
                    }
            }.getOrNull()
        } else {
            soundPool = null
        }
    }

    fun sfxUiClick() {
        playSegs(
            listOf(
                ToneSeg(520f, 780f, 0.055f, WaveType.TRIANGLE, 0.11f),
                ToneSeg(960f, 1180f, 0.045f, WaveType.SINE, 0.07f, delaySec = 0.015f)
            )
        )
    }

    fun sfxHop() {
        if (!enabled) return
        val pool = soundPool
        if (pool != null && jumpBoingLoaded && jumpBoingId != 0) {
            pool.play(jumpBoingId, 0.85f, 0.85f, 1, 0, 1.0f)
            return
        }
        playSegs(
            listOf(
                ToneSeg(260f, 640f, 0.13f, WaveType.TRIANGLE, 0.14f),
                ToneSeg(520f, 880f, 0.09f, WaveType.SINE, 0.08f, delaySec = 0.02f)
            )
        )
    }

    fun sfxDuck() {
        playSegs(
            listOf(
                ToneSeg(480f, 160f, 0.11f, WaveType.TRIANGLE, 0.13f)
            )
        )
    }

    fun sfxCoin(streak: Int = 0) {
        if (!enabled) return
        val pool = soundPool
        if (pool != null && coinChimeLoaded && coinChimeId != 0) {
            val pitchRate = (1.0f + streak.coerceIn(0, 14) * 0.04f).coerceIn(0.85f, 1.75f)
            pool.play(coinChimeId, 0.82f, 0.82f, 1, 0, pitchRate)
            return
        }
        val notes = floatArrayOf(523.25f, 587.33f, 659.25f, 783.99f, 880.00f, 1046.50f, 1174.66f, 1318.51f)
        val base = notes[streak.coerceIn(0, notes.lastIndex)]
        playSegs(
            listOf(
                ToneSeg(base, base * 1.02f, 0.09f, WaveType.SINE, 0.13f),
                ToneSeg(base * 1.5f, base * 1.5f, 0.10f, WaveType.TRIANGLE, 0.08f, delaySec = 0.035f)
            )
        )
    }

    fun sfxGem() {
        if (!enabled) return
        val pool = soundPool
        if (pool != null && coinChimeLoaded && coinChimeId != 0) {
            pool.play(coinChimeId, 0.90f, 0.90f, 1, 0, 1.26f)
        }
        playSegs(
            listOf(
                ToneSeg(784f, 1175f, 0.09f, WaveType.SINE, 0.11f),
                ToneSeg(1175f, 1568f, 0.12f, WaveType.SINE, 0.10f, delaySec = 0.045f)
            )
        )
    }

    fun sfxComboClear(multiplier: Int) {
        if (!enabled) return
        val base = (523.25f + (multiplier - 1).coerceIn(0, 5) * 65f)
        playSegs(
            listOf(
                ToneSeg(base, base * 1.25f, 0.08f, WaveType.TRIANGLE, 0.12f),
                ToneSeg(base * 1.5f, base * 1.5f, 0.10f, WaveType.SINE, 0.10f, delaySec = 0.04f)
            )
        )
    }

    fun sfxCrush(multiplier: Int) {
        if (!enabled) return
        thump(0.18f, 0.24f, 1700f)
        val bell = (587.33f + (multiplier - 1).coerceIn(0, 5) * 80f)
        playSegs(
            listOf(
                ToneSeg(180f, 58f, 0.15f, WaveType.SQUARE, 0.10f),
                ToneSeg(bell, bell * 1.5f, 0.14f, WaveType.SINE, 0.13f, delaySec = 0.03f)
            )
        )
    }

    fun sfxMultiplierUp(multiplier: Int) {
        val root = when (multiplier) {
            2 -> 523.25f
            3 -> 659.25f
            4 -> 783.99f
            5 -> 880.00f
            else -> 1046.50f
        }
        playSegs(
            listOf(
                ToneSeg(root, root, 0.08f, WaveType.TRIANGLE, 0.12f),
                ToneSeg(root * 1.25f, root * 1.25f, 0.08f, WaveType.TRIANGLE, 0.12f, delaySec = 0.06f),
                ToneSeg(root * 1.5f, root * 1.5f, 0.14f, WaveType.SINE, 0.14f, delaySec = 0.12f)
            )
        )
    }

    fun sfxBoostFull() {
        playSegs(
            listOf(
                ToneSeg(392f, 784f, 0.18f, WaveType.TRIANGLE, 0.14f),
                ToneSeg(523.25f, 1046.5f, 0.22f, WaveType.SINE, 0.14f, delaySec = 0.05f),
                ToneSeg(783.99f, 1567.98f, 0.20f, WaveType.SINE, 0.12f, delaySec = 0.11f)
            )
        )
    }

    fun sfxMagnet() {
        if (!enabled) return
        val pool = soundPool
        if (pool != null && coinChimeLoaded && coinChimeId != 0) {
            pool.play(coinChimeId, 0.90f, 0.90f, 1, 0, 1.45f)
        }
        playSegs(
            listOf(
                ToneSeg(330f, 880f, 0.16f, WaveType.TRIANGLE, 0.14f),
                ToneSeg(659.25f, 1318.51f, 0.18f, WaveType.SINE, 0.14f, delaySec = 0.05f),
                ToneSeg(987.77f, 1567.98f, 0.20f, WaveType.SINE, 0.12f, delaySec = 0.11f)
            )
        )
    }

    fun sfxShieldPop() {
        if (!enabled) return
        thump(0.16f, 0.22f, 1400f)
        playSegs(
            listOf(
                ToneSeg(920f, 340f, 0.14f, WaveType.TRIANGLE, 0.16f),
                ToneSeg(523.25f, 1046.5f, 0.14f, WaveType.SINE, 0.12f, delaySec = 0.04f)
            )
        )
    }

    fun sfxPowerUp(variant: Int) {
        if (!enabled) return
        val root = when (variant % 7) {
            0 -> 440f
            1 -> 523.25f
            2 -> 587.33f
            3 -> 659.25f
            4 -> 783.99f
            5 -> 698.46f
            else -> 493.88f
        }
        playSegs(
            listOf(
                ToneSeg(root, root * 1.25f, 0.08f, WaveType.TRIANGLE, 0.13f),
                ToneSeg(root * 1.25f, root * 1.5f, 0.09f, WaveType.SINE, 0.13f, delaySec = 0.05f),
                ToneSeg(root * 1.5f, root * 2.0f, 0.16f, WaveType.SINE, 0.15f, delaySec = 0.11f)
            )
        )
    }

    fun sfxLaunch(isPad: Boolean) {
        if (isPad) {
            if (enabled) {
                val pool = soundPool
                if (pool != null && jumpBoingLoaded && jumpBoingId != 0) {
                    pool.play(jumpBoingId, 0.90f, 0.90f, 1, 0, 1.28f)
                }
            }
            playSegs(
                listOf(
                    ToneSeg(320f, 980f, 0.18f, WaveType.TRIANGLE, 0.16f),
                    ToneSeg(660f, 1320f, 0.14f, WaveType.SINE, 0.11f, delaySec = 0.03f)
                )
            )
        } else {
            playSegs(listOf(ToneSeg(240f, 720f, 0.18f, WaveType.TRIANGLE, 0.15f)))
        }
    }

    fun sfxLand(impact: Float) {
        val hard = ((impact - 6f) / 10f).coerceIn(0.25f, 1f)
        beep(170f, 55f, 0.16f, WaveType.SINE, 0.10f + hard * 0.09f)
        thump(0.11f + hard * 0.07f, 0.10f + hard * 0.12f, 700f)
    }

    fun sfxSmash() {
        thump(0.20f, 0.22f, 1600f)
        beep(150f, 48f, 0.18f, WaveType.SQUARE, 0.10f)
    }

    fun sfxCrash() {
        thump(0.24f, 0.24f, 1100f)
        playSegs(
            listOf(
                ToneSeg(360f, 120f, 0.22f, WaveType.SQUARE, 0.11f),
                ToneSeg(220f, 72f, 0.26f, WaveType.TRIANGLE, 0.14f, delaySec = 0.09f)
            )
        )
    }

    fun sfxStageClear() {
        playSegs(
            listOf(
                ToneSeg(523.25f, 523.25f, 0.10f, WaveType.TRIANGLE, 0.13f, delaySec = 0.00f),
                ToneSeg(659.25f, 659.25f, 0.10f, WaveType.TRIANGLE, 0.13f, delaySec = 0.08f),
                ToneSeg(783.99f, 783.99f, 0.10f, WaveType.TRIANGLE, 0.13f, delaySec = 0.16f),
                ToneSeg(1046.50f, 1046.50f, 0.24f, WaveType.SINE, 0.16f, delaySec = 0.24f)
            )
        )
    }

    fun sfxDailyReward() {
        playSegs(
            listOf(
                ToneSeg(523.25f, 523.25f, 0.09f, WaveType.TRIANGLE, 0.14f, delaySec = 0.00f),
                ToneSeg(659.25f, 659.25f, 0.09f, WaveType.TRIANGLE, 0.14f, delaySec = 0.07f),
                ToneSeg(783.99f, 783.99f, 0.09f, WaveType.TRIANGLE, 0.14f, delaySec = 0.14f),
                ToneSeg(1046.50f, 1046.50f, 0.14f, WaveType.SINE, 0.16f, delaySec = 0.21f),
                ToneSeg(1318.51f, 1396.91f, 0.28f, WaveType.SINE, 0.17f, delaySec = 0.30f)
            )
        )
    }

    fun sfxUnlock() {
        playSegs(
            listOf(
                ToneSeg(659.25f, 659.25f, 0.08f, WaveType.SINE, 0.12f, delaySec = 0.00f),
                ToneSeg(880.00f, 880.00f, 0.10f, WaveType.SINE, 0.13f, delaySec = 0.06f),
                ToneSeg(1174.66f, 1318.51f, 0.20f, WaveType.TRIANGLE, 0.14f, delaySec = 0.12f)
            )
        )
    }

    fun sfxPlinkoDrop() = beep(320f, 640f, 0.12f, WaveType.TRIANGLE, 0.14f)
    fun sfxPlinkoPeg() = beep(700f, 500f, 0.05f, WaveType.SQUARE, 0.06f)
    fun sfxPlinkoSlam() = beep(420f, 200f, 0.15f, WaveType.SQUARE, 0.11f)
    fun sfxPlinkoWin() = sfxStageClear()

    private fun beep(fromHz: Float, toHz: Float, durSec: Float, wave: WaveType, gain: Float) {
        playSegs(listOf(ToneSeg(fromHz, toHz, durSec, wave, gain)))
    }

    private fun playSegs(segs: List<ToneSeg>) {
        if (!enabled || activeTracks.get() >= 6) return
        executor.execute {
            if (!enabled) return@execute
            runCatching {
                val totalDur = segs.maxOf { it.delaySec + it.durSec }
                val totalCount = (sampleRate * totalDur).toInt().coerceAtLeast(1)
                val mix = FloatArray(totalCount)
                for (seg in segs) {
                    val startIdx = (seg.delaySec * sampleRate).toInt().coerceAtLeast(0)
                    val len = (seg.durSec * sampleRate).toInt().coerceAtLeast(1)
                    var phase = 0.0
                    for (i in 0 until len) {
                        val targetIdx = startIdx + i
                        if (targetIdx >= totalCount) break
                        val u = i.toFloat() / len
                        val freq = if (seg.fromHz == seg.toHz) seg.fromHz else seg.fromHz * (seg.toHz / seg.fromHz).pow(u)
                        phase += 2.0 * PI * freq / sampleRate
                        val raw = when (seg.wave) {
                            WaveType.SINE -> sin(phase)
                            WaveType.SQUARE -> if (sin(phase) >= 0) 1.0 else -1.0
                            WaveType.TRIANGLE -> (2.0 / PI) * asin(sin(phase))
                        }
                        val env = if (u < 0.08f) u / 0.08f else exp(-4.5 * (u - 0.08)).toFloat()
                        mix[targetIdx] += (raw * seg.gain * env).toFloat()
                    }
                }
                val samples = ShortArray(totalCount) { idx ->
                    (mix[idx] * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                }
                playPcm(samples)
            }
        }
    }

    private fun thump(durSec: Float, gain: Float, cutoffHz: Float) {
        if (!enabled || activeTracks.get() >= 6) return
        executor.execute {
            if (!enabled) return@execute
            runCatching {
                val count = (sampleRate * durSec).toInt().coerceAtLeast(1)
                val samples = ShortArray(count)
                val alpha = (cutoffHz / (cutoffHz + sampleRate / (2.0 * PI))).toFloat()
                var lp = 0f
                for (i in 0 until count) {
                    val k = 1f - i.toFloat() / count
                    val noise = (Random.nextFloat() * 2f - 1f) * k * k
                    lp += alpha * (noise - lp)
                    samples[i] = (lp * gain * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                }
                playPcm(samples)
            }
        }
    }

    private fun playPcm(samples: ShortArray) {
        activeTracks.incrementAndGet()
        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / sampleRate) + 25L
            Thread.sleep(sleepMs)
        } finally {
            runCatching { track?.release() }
            activeTracks.decrementAndGet()
        }
    }

    fun shutdown() {
        music.release()
        runCatching { soundPool?.release() }
        executor.shutdownNow()
    }
}
