package com.grumpy.alarm

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.sin
import kotlin.math.sign

/**
 * Procedurally generated alarm tones. No audio assets = tiny APK and
 * no licensing nonsense. Each personality gets its own "voice".
 */
class AlarmTone(private val personality: Int) {

    private val sampleRate = 44100
    @Volatile private var running = false
    private var thread: Thread? = null
    private var track: AudioTrack? = null

    fun start() {
        if (running) return
        running = true
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(sampleRate / 2)

        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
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
            .setBufferSizeInBytes(minBuf * 2)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        track = t
        t.play()

        thread = Thread {
            val buf = ShortArray(1024)
            var n = 0L
            while (running) {
                fill(buf, n)
                n += buf.size
                try {
                    t.write(buf, 0, buf.size)
                } catch (e: Exception) {
                    break
                }
            }
        }.also { it.isDaemon = true; it.start() }
    }

    private fun fill(buf: ShortArray, startSample: Long) {
        for (i in buf.indices) {
            val s = startSample + i
            val tSec = s.toDouble() / sampleRate
            val v = when (personality) {
                0 -> gentle(tSec)
                1 -> cheesy(tSec)
                else -> siren(tSec)
            }
            buf[i] = (v * 0.55 * Short.MAX_VALUE).toInt().toShort()
        }
    }

    // Soft rising two-tone chime, 2s cycle with a breath.
    private fun gentle(t: Double): Double {
        val c = t % 2.4
        if (c > 1.6) return 0.0
        val f = if (c < 0.8) 660.0 else 880.0
        val env = envelope(c % 0.8, 0.02, 0.6)
        return sin(2 * Math.PI * f * t) * env * 0.6
    }

    // The classic "bee-bee-bee-bee" digital watch nag.
    private fun cheesy(t: Double): Double {
        val c = t % 1.6
        val on = c < 0.14 || (c > 0.3 && c < 0.44) || (c > 0.6 && c < 0.74) || (c > 0.9 && c < 1.04)
        if (!on) return 0.0
        val sq = sign(sin(2 * Math.PI * 1180.0 * t))
        return sq * 0.5
    }

    // Drill sergeant: rising/falling siren, unrelenting.
    private fun siren(t: Double): Double {
        val c = t % 0.9
        val f = 520.0 + 380.0 * sin(2 * Math.PI * (c / 0.9))
        val sq = sign(sin(2 * Math.PI * f * t))
        val env = if (c > 0.82) (0.9 - c) / 0.08 else 1.0
        return sq * 0.45 * env
    }

    private fun envelope(phase: Double, attack: Double, len: Double): Double {
        if (phase < 0 || phase > len) return 0.0
        return if (phase < attack) phase / attack else {
            val r = (len - phase) / (len - attack)
            r.coerceIn(0.0, 1.0)
        }
    }

    fun stop() {
        running = false
        runCatching { thread?.join(400) }
        runCatching { track?.stop() }
        runCatching { track?.release() }
        track = null
        thread = null
    }
}
