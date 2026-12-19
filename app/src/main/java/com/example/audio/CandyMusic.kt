package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * Applies short edge fades to a synthesized music loop so restarting the PCM buffer
 * does not click at the loop boundary. The returned array is independent of the input.
 */
internal fun fadeMusicLoopEdges(samples: ShortArray, sampleRate: Int, fadeMs: Int = 12): ShortArray {
    if (samples.isEmpty() || sampleRate <= 0 || fadeMs <= 0) return samples.copyOf()
    val fadeSamples = ((sampleRate.toLong() * fadeMs) / 1000L)
        .toInt()
        .coerceAtLeast(1)
        .coerceAtMost(samples.size / 2)
    if (fadeSamples <= 1) return samples.copyOf()
    val faded = samples.copyOf()
    for (i in 0 until fadeSamples) {
        val fadeIn = i / (fadeSamples - 1f)
        val fadeOut = (fadeSamples - 1 - i) / (fadeSamples - 1f)
        faded[i] = (samples[i] * fadeIn).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        val tail = samples.lastIndex - i
        faded[tail] = (samples[tail] * fadeOut).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return faded
}

/**
 * Looping candy background music, synthesized at start-up so the game needs no audio file.
 * A bright pentatonic melody sits over a soft bass line, 8-bit-ish but warm.
 */
class CandyMusic {
    private val sampleRate = 22050
    @Volatile private var themeIndex = 0
    @Volatile private var wantsPlayback = false
    @Volatile private var volume = 0.65f

    private var track: AudioTrack? = null
    private var worker: Thread? = null
    @Volatile private var running = false


    /** Starts the loop, or resumes it if it is already playing. */
    @Synchronized
    fun play() {
        wantsPlayback = true
        val existing = track
        if (running && existing != null) {
            runCatching { existing.play() }
            return
        }
        val t = runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(max(minBuf, 16384))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        t.setVolume(volume)
        track = t
        running = true
        runCatching { t.play() }
        val selectedTheme = themeIndex
        worker = Thread({
            // Synthesize off the game/render thread so a level change cannot hitch gameplay.
            val pcm = buildLoop(selectedTheme)
            while (running && track === t && !Thread.currentThread().isInterrupted) {
                val n = runCatching { t.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING) }
                    .getOrDefault(-1)
                if (n < 0) break
            }
        }, "candy-music").apply {
            isDaemon = true
            start()
        }
    }

    /** Updates music loudness independently of sound effects. */
    @Synchronized
    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        runCatching { track?.setVolume(volume) }
    }

    /** Pauses playback without losing the position in the loop. */
    @Synchronized
    fun pause() {
        wantsPlayback = false
        if (running) runCatching { track?.pause() }
    }

    /** Switches to a distinct theme arrangement without leaving an old music stream running. */
    @Synchronized
    fun setTheme(index: Int) {
        val next = Math.floorMod(index, 256)
        if (next == themeIndex) return
        val resume = wantsPlayback
        release()
        themeIndex = next
        if (resume) play()
    }

    @Synchronized
    fun release() {
        running = false
        wantsPlayback = false
        val oldWorker = worker
        worker = null
        val t = track
        track = null
        oldWorker?.interrupt()
        runCatching {
            t?.pause()
            t?.flush()
            t?.stop()
            t?.release()
        }
    }

    private fun buildLoop(theme: Int): ShortArray {
        // Eight original pentatonic motifs, with their own root, rhythm and bass movement.
        // Levels sharing a biome share its identity; different biome groups sound distinct.
        val phrases = arrayOf(
            intArrayOf(0, 2, 4, 7, 4, 2, 1, -1, 2, 4, 5, 7, 5, 4, 2, -1),
            intArrayOf(2, 3, 5, 7, 5, 3, 2, -1, 1, 3, 5, 6, 5, 3, 1, -1),
            intArrayOf(0, 3, 5, 7, 6, 5, 3, 0, 2, 5, 6, 7, 5, 3, 2, -1),
            intArrayOf(4, 5, 7, 6, 4, 2, 0, -1, 2, 4, 6, 7, 6, 4, 2, -1),
            intArrayOf(0, 2, 3, 5, 7, 5, 3, 2, 0, 3, 5, 6, 7, 6, 5, -1),
            intArrayOf(5, 4, 2, 0, 2, 4, 5, 7, 5, 2, 0, 2, 4, 5, 4, -1),
            intArrayOf(0, 4, 2, 5, 3, 6, 4, 7, 6, 4, 2, 5, 3, 1, 0, -1),
            intArrayOf(7, 6, 5, 4, 2, 0, 2, 4, 5, 7, 5, 4, 2, 1, 0, -1)
        )
        val roots = doubleArrayOf(523.25, 587.33, 493.88, 659.25, 440.0, 554.37, 622.25, 466.16)
        val selected = Math.floorMod(theme, phrases.size)
        val variation = Math.floorDiv(theme, phrases.size)
        val semitoneShift = (variation % 12) - 6
        val root = roots[selected] * Math.pow(2.0, semitoneShift / 12.0)
        val scale = doubleArrayOf(
            root, root * 1.125, root * 1.25, root * 1.5,
            root * 1.667, root * 2.0, root * 2.25, root * 2.5
        )
        val bass = doubleArrayOf(root * 0.25, root * 0.1875, root * 0.21875, root * 0.1875)
        val stepSec = 0.16f + (selected % 4) * 0.014f + (variation % 5) * 0.006f
        val stepSamples = (stepSec * sampleRate).toInt()
        val out = ShortArray(32 * stepSamples)
        for (step in 0 until 32) {
            val phraseOffset = (if (step < 16) 0 else 4) + (variation % 8) * 2
            val degree = phrases[selected][(step + phraseOffset) % 16]
            val freq = if (degree < 0) 0.0 else scale[degree]
            val bassFreq = bass[((step / 8) + variation) % bass.size]
            val base = step * stepSamples
            for (i in 0 until stepSamples) {
                val t = i / sampleRate.toFloat()
                var v = 0.0
                if (freq > 0.0) {
                    val env = (exp(-t * 7.0) * 0.9 + 0.1).toFloat()
                    val ph = 2 * PI * freq * t
                    v += 0.20 * env * (sin(ph) + 0.30 * sin(3 * ph))
                }
                if (step % 2 == 0) {
                    val bEnv = exp(-t * 4.0)
                    v += 0.16 * bEnv * sin(2 * PI * bassFreq * t)
                }
                out[base + i] = (v * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        return fadeMusicLoopEdges(out, sampleRate)
    }
}
