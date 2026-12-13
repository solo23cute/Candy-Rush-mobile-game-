package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class WaveType { SINE, TRIANGLE, SQUARE }

class CandyAudio {
    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    fun sfxLaunch(isPad: Boolean) {
        if (isPad) {
            beep(320f, 980f, 0.18f, WaveType.TRIANGLE, 0.18f)
            beep(660f, 1320f, 0.10f, WaveType.SINE, 0.08f)
        } else {
            beep(230f, 700f, 0.20f, WaveType.TRIANGLE, 0.16f)
        }
    }

    fun sfxLand(impact: Float) {
        val hard = ((impact - 6f) / 10f).coerceIn(0.25f, 1f)
        beep(170f, 55f, 0.18f, WaveType.SINE, 0.10f + hard * 0.10f)
        thump(0.12f + hard * 0.08f, 0.10f + hard * 0.14f, 700f)
    }

    fun sfxSmash() {
        thump(0.22f, 0.24f, 1600f)
        beep(140f, 45f, 0.20f, WaveType.SQUARE, 0.10f)
    }

    fun sfxGem() {
        beep(740f, 1180f, 0.08f, WaveType.SINE, 0.10f)
    }

    fun sfxPlinkoDrop() = beep(320f, 640f, 0.12f, WaveType.TRIANGLE, 0.14f)
    fun sfxPlinkoPeg() = beep(700f, 500f, 0.05f, WaveType.SQUARE, 0.06f)
    fun sfxPlinkoSlam() = beep(420f, 200f, 0.15f, WaveType.SQUARE, 0.11f)
    fun sfxPlinkoWin() = beep(520f, 880f, 0.25f, WaveType.SINE, 0.16f)

    private fun beep(fromHz: Float, toHz: Float, durSec: Float, wave: WaveType, gain: Float) {
        executor.execute {
            runCatching {
                val count = (sampleRate * durSec).toInt().coerceAtLeast(1)
                val samples = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val u = i.toFloat() / count
                    val freq = if (fromHz == toHz) fromHz else fromHz * (toHz / fromHz).pow(u)
                    phase += 2.0 * PI * freq / sampleRate
                    val raw = when (wave) {
                        WaveType.SINE -> sin(phase)
                        WaveType.SQUARE -> if (sin(phase) >= 0) 1.0 else -1.0
                        WaveType.TRIANGLE -> (2.0 / PI) * kotlin.math.asin(sin(phase))
                    }
                    val env = if (u < 0.08f) u / 0.08f else exp(-4.5 * (u - 0.08)).toFloat()
                    samples[i] = (raw * gain * env * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                playPcm(samples)
            }
        }
    }

    private fun thump(durSec: Float, gain: Float, cutoffHz: Float) {
        executor.execute {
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
        val track = AudioTrack.Builder()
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
        val sleepMs = (samples.size * 1000L / sampleRate) + 30L
        Thread.sleep(sleepMs)
        track.release()
    }

    fun shutdown() {
        executor.shutdownNow()
    }
}
