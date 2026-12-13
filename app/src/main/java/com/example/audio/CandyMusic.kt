package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * Looping candy background music, synthesized at start-up so the game needs no audio file.
 * A bright pentatonic melody sits over a soft bass line, 8-bit-ish but warm.
 */
class CandyMusic {
    private val sampleRate = 22050
    private val stepSec = 0.2f

    private var track: AudioTrack? = null
    private var worker: Thread? = null
    @Volatile private var running = false

    private val loop: ShortArray by lazy { buildLoop() }

    /** Starts the loop, or resumes it if it is already playing. */
    @Synchronized
    fun play() {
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

        t.setVolume(0.42f)
        track = t
        running = true
        runCatching { t.play() }
        val pcm = loop
        worker = Thread({
            while (running && track === t) {
                val n = runCatching { t.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING) }
                    .getOrDefault(-1)
                if (n < 0) break
            }
        }, "candy-music").apply {
            isDaemon = true
            start()
        }
    }

    /** Pauses playback without losing the position in the loop. */
    @Synchronized
    fun pause() {
        if (running) runCatching { track?.pause() }
    }

    @Synchronized
    fun release() {
        running = false
        val t = track
        track = null
        runCatching {
            t?.pause()
            t?.flush()
            t?.stop()
            t?.release()
        }
    }

    private fun buildLoop(): ShortArray {
        // Melody steps (Hz, 0 = rest). C major pentatonic with a little lift at the top.
        val melody = doubleArrayOf(
            523.25, 659.25, 783.99, 1046.5, 880.0, 783.99, 659.25, 0.0,
            587.33, 783.99, 880.0, 1174.66, 880.0, 783.99, 587.33, 0.0,
            523.25, 659.25, 783.99, 1046.5, 1318.5, 1046.5, 880.0, 783.99,
            659.25, 587.33, 523.25, 0.0, 587.33, 659.25, 783.99, 0.0
        )
        // One bass note per 8 steps: C3, G2, A2, G2
        val bass = doubleArrayOf(130.81, 98.0, 110.0, 98.0)

        val stepSamples = (stepSec * sampleRate).toInt()
        val out = ShortArray(melody.size * stepSamples)
        for (step in melody.indices) {
            val base = step * stepSamples
            val freq = melody[step]
            val bassFreq = bass[(step / 8) % bass.size]
            for (i in 0 until stepSamples) {
                val t = i / sampleRate.toFloat()
                var v = 0.0
                if (freq > 0.0) {
                    val env = (exp(-t * 7.0) * 0.9 + 0.1).toFloat()
                    val ph = 2 * PI * freq * t
                    v += 0.20 * env * (sin(ph) + 0.30 * sin(3 * ph))
                }
                // Bass pulses on every other step
                if (step % 2 == 0) {
                    val bEnv = exp(-t * 4.0)
                    v += 0.16 * bEnv * sin(2 * PI * bassFreq * t)
                }
                val idx = base + i
                out[idx] = (v * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        return out
    }
}
