package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.sin

class EngineAudioSynth {
    @Volatile private var running = false
    private var thread: Thread? = null

    @Volatile var rpmFraction: Float = 0.12f
    @Volatile var throttle: Float = 0f
    @Volatile var drifting: Boolean = false
    @Volatile var hornPressed: Boolean = false
    @Volatile var muted: Boolean = false

    fun start() {
        if (running) return
        running = true
        thread = Thread({
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)
            val track = try {
                AudioTrack.Builder()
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
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                running = false
                return@Thread
            }

            try {
                track.play()
                val samples = ShortArray(512)
                var phase1 = 0.0
                var phase2 = 0.0
                var hornPhaseA = 0.0
                var hornPhaseB = 0.0
                var noiseSeed = 1234567

                while (running) {
                    if (muted) {
                        samples.fill(0)
                        track.write(samples, 0, samples.size)
                        Thread.sleep(20)
                        continue
                    }
                    val rpm = rpmFraction.coerceIn(0.08f, 1.05f)
                    val baseFreq = 58.0 + rpm * 195.0
                    val loadGain = 0.10 + throttle * 0.16
                    val driftAmt = if (drifting) 0.10 else 0.0
                    val hornOn = hornPressed

                    for (i in samples.indices) {
                        phase1 += (2.0 * PI * baseFreq) / sampleRate
                        phase2 += (2.0 * PI * baseFreq * 2.01) / sampleRate
                        if (phase1 > 2.0 * PI) phase1 -= 2.0 * PI
                        if (phase2 > 2.0 * PI) phase2 -= 2.0 * PI

                        var sig = (sin(phase1) * 0.65 + sin(phase2) * 0.35 + sin(phase1 * 0.5) * 0.25) * loadGain

                        if (driftAmt > 0.0) {
                            noiseSeed = noiseSeed * 1664525 + 1013904223
                            val white = ((noiseSeed ushr 16) and 0x7FFF) / 16384.0 - 1.0
                            sig += white * driftAmt * 0.55
                        }

                        if (hornOn) {
                            hornPhaseA += (2.0 * PI * 440.0) / sampleRate
                            hornPhaseB += (2.0 * PI * 554.37) / sampleRate
                            sig += (sin(hornPhaseA) + sin(hornPhaseB)) * 0.14
                        }

                        samples[i] = (sig.coerceIn(-0.9, 0.9) * Short.MAX_VALUE).toInt().toShort()
                    }
                    track.write(samples, 0, samples.size)
                }
            } catch (_: Exception) {
                // Swallow audio tear-down exceptions cleanly
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }, "ApexEngineAudio")
        thread?.isDaemon = true
        thread?.start()
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }
}
