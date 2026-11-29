package com.example.ui.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundType {
    BUTTON_CLICK,
    HINT_REVEAL,
    SUCCESS_FANFARE,
    ERROR_BUZZ,
    LEVEL_UNLOCK,
    BOSS_ATTACK,
    PURCHASE_SUCCESS
}

object SoundManager {
    private const val TAG = "SoundManager"
    private const val SAMPLE_RATE = 22050
    private val sfxExecutor = Executors.newCachedThreadPool()

    @Volatile
    private var isMusicRunning = false
    @Volatile
    private var isMusicPaused = false
    private var musicThread: Thread? = null
    private var musicTrack: AudioTrack? = null

    // Cache pre-generated SFX buffers to ensure zero latency
    private val sfxCache = mutableMapOf<SoundType, ShortArray>()

    init {
        try {
            generateSfxCache()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to pre-cache SFX: ${e.message}")
        }
    }

    private fun generateSfxCache() {
        sfxCache[SoundType.BUTTON_CLICK] = generateButtonClick()
        sfxCache[SoundType.HINT_REVEAL] = generateHintReveal()
        sfxCache[SoundType.SUCCESS_FANFARE] = generateSuccessFanfare()
        sfxCache[SoundType.ERROR_BUZZ] = generateErrorBuzz()
        sfxCache[SoundType.LEVEL_UNLOCK] = generateLevelUnlock()
        sfxCache[SoundType.BOSS_ATTACK] = generateBossAttack()
        sfxCache[SoundType.PURCHASE_SUCCESS] = generatePurchaseSuccess()
    }

    fun playSound(type: SoundType, enabled: Boolean) {
        if (!enabled) return
        sfxExecutor.execute {
            try {
                val buffer = sfxCache[type] ?: when (type) {
                    SoundType.BUTTON_CLICK -> generateButtonClick()
                    SoundType.HINT_REVEAL -> generateHintReveal()
                    SoundType.SUCCESS_FANFARE -> generateSuccessFanfare()
                    SoundType.ERROR_BUZZ -> generateErrorBuzz()
                    SoundType.LEVEL_UNLOCK -> generateLevelUnlock()
                    SoundType.BOSS_ATTACK -> generateBossAttack()
                    SoundType.PURCHASE_SUCCESS -> generatePurchaseSuccess()
                }

                playBuffer(buffer)
            } catch (e: Exception) {
                Log.w(TAG, "Error playing sound effect: ${e.message}")
            }
        }
    }

    private fun playBuffer(buffer: ShortArray) {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val bufSize = buffer.size.coerceAtLeast(minBuf)

            track = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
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
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufSize * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                AudioTrack(
                    AudioManager.STREAM_MUSIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSize * 2,
                    AudioTrack.MODE_STATIC
                )
            }

            track.write(buffer, 0, buffer.size)
            track.play()

            // Calculate duration in ms
            val durationMs = (buffer.size * 1000L) / SAMPLE_RATE
            Thread.sleep(durationMs + 40)
        } catch (e: Exception) {
            // Ignored on headless test runners
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Exception) {}
        }
    }

    // ==========================================
    // BACKGROUND MUSIC (BGM) SYNTHESIZER
    // ==========================================
    fun startMusic(enabled: Boolean) {
        if (!enabled) {
            stopMusic()
            return
        }
        if (isMusicRunning) {
            isMusicPaused = false
            return
        }

        isMusicRunning = true
        isMusicPaused = false

        musicThread = Thread {
            try {
                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferSize = minBuf.coerceAtLeast(SAMPLE_RATE / 4)

                musicTrack = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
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
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(bufferSize * 2)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()
                } else {
                    @Suppress("DEPRECATION")
                    AudioTrack(
                        AudioManager.STREAM_MUSIC,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize * 2,
                        AudioTrack.MODE_STREAM
                    )
                }

                musicTrack?.play()

                // Generate Zen / Ninja Pentatonic Melodic Sequence (16-beat loop)
                // Notes in D-minor Pentatonic: D4, F4, G4, A4, C5, D5
                val notes = doubleArrayOf(
                    293.66, 0.0, 349.23, 392.00,
                    440.00, 0.0, 523.25, 440.00,
                    392.00, 349.23, 293.66, 0.0,
                    440.00, 523.25, 587.33, 440.00
                )
                val beatDuration = 0.35 // seconds per beat
                val samplesPerBeat = (SAMPLE_RATE * beatDuration).toInt()
                val chunk = ShortArray(samplesPerBeat)

                var beatIndex = 0

                while (isMusicRunning) {
                    if (isMusicPaused) {
                        Thread.sleep(100)
                        continue
                    }

                    val freq = notes[beatIndex % notes.size]
                    val droneFreq = 146.83 // Low D3 ambient drone

                    for (i in chunk.indices) {
                        val t = i.toDouble() / SAMPLE_RATE
                        // Pluck envelope for melody note
                        val env = if (freq > 0.0) exp(-4.0 * t / beatDuration) else 0.0
                        val melody = if (freq > 0.0) sin(2.0 * PI * freq * t) * env * 0.35 else 0.0

                        // Soft warm ambient drone harmonic
                        val drone = (sin(2.0 * PI * droneFreq * t) * 0.08 + sin(2.0 * PI * droneFreq * 2 * t) * 0.04)

                        // Combined sample with soft clipping
                        val combined = (melody + drone) * 0.7
                        chunk[i] = (combined.coerceIn(-0.95, 0.95) * 32767.0).toInt().toShort()
                    }

                    musicTrack?.write(chunk, 0, chunk.size)
                    beatIndex++
                }
            } catch (e: Exception) {
                Log.w(TAG, "Music engine paused/interrupted: ${e.message}")
            } finally {
                try {
                    musicTrack?.stop()
                    musicTrack?.release()
                } catch (_: Exception) {}
                musicTrack = null
            }
        }.apply {
            isDaemon = true
            name = "WebtopiaBGMThread"
            start()
        }
    }

    fun pauseMusic() {
        isMusicPaused = true
    }

    fun resumeMusic(enabled: Boolean) {
        if (!enabled) return
        if (!isMusicRunning || musicThread == null || !musicThread!!.isAlive) {
            startMusic(enabled)
        } else {
            isMusicPaused = false
        }
    }

    fun stopMusic() {
        isMusicRunning = false
        isMusicPaused = false
        try {
            musicThread?.interrupt()
        } catch (_: Exception) {}
        musicThread = null
    }

    // ==========================================
    // SFX WAVEFORM GENERATORS
    // ==========================================

    private fun generateButtonClick(): ShortArray {
        val duration = 0.045
        val samples = (SAMPLE_RATE * duration).toInt()
        val buffer = ShortArray(samples)
        for (i in 0 until samples) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-60.0 * t)
            val s = (sin(2.0 * PI * 880.0 * t) + sin(2.0 * PI * 1760.0 * t) * 0.5) * env * 0.8
            buffer[i] = (s * 32767.0).toInt().toShort()
        }
        return buffer
    }

    private fun generateHintReveal(): ShortArray {
        // Magical shimmering chime (3 arpeggiated bells)
        val duration = 0.35
        val samples = (SAMPLE_RATE * duration).toInt()
        val buffer = ShortArray(samples)
        val freqs = doubleArrayOf(587.33, 880.0, 1174.66, 1760.0) // D5, A5, D6, A6

        for (i in 0 until samples) {
            val t = i.toDouble() / SAMPLE_RATE
            var sample = 0.0
            for ((idx, f) in freqs.withIndex()) {
                val delay = idx * 0.06
                if (t >= delay) {
                    val dt = t - delay
                    val env = exp(-12.0 * dt)
                    sample += sin(2.0 * PI * f * dt) * env * 0.25
                }
            }
            buffer[i] = (sample.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
        return buffer
    }

    private fun generateSuccessFanfare(): ShortArray {
        // Heroic triumphant 4-note ascending fanfare (C5, E5, G5, C6)
        val duration = 0.55
        val samples = (SAMPLE_RATE * duration).toInt()
        val buffer = ShortArray(samples)
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)

        for (i in 0 until samples) {
            val t = i.toDouble() / SAMPLE_RATE
            var sample = 0.0
            for ((idx, f) in notes.withIndex()) {
                val delay = idx * 0.09
                if (t >= delay) {
                    val dt = t - delay
                    val env = exp(-7.0 * dt)
                    sample += (sin(2.0 * PI * f * dt) + 0.3 * sin(2.0 * PI * f * 2 * dt)) * env * 0.28
                }
            }
            buffer[i] = (sample.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
        return buffer
    }

    private fun generateErrorBuzz(): ShortArray {
        // Glitch dissonant low buzz
        val duration = 0.22
        val samples = (SAMPLE_RATE * duration).toInt()
        val buffer = ShortArray(samples)
        for (i in 0 until samples) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-8.0 * t)
            val freq = 130.0 - (t * 120.0)
            // Square wave approximation
            val raw = if (sin(2.0 * PI * freq * t) > 0) 0.6 else -0.6
            val sample = raw * env * 0.7
            buffer[i] = (sample * 32767.0).toInt().toShort()
        }
        return buffer
    }

    private fun generateLevelUnlock(): ShortArray {
        // Deep resonant dojo gong
        val duration = 0.60
        val samples = (SAMPLE_RATE * duration).toInt()
        val buffer = ShortArray(samples)
        for (i in 0 until samples) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-4.5 * t)
            val s = (sin(2.0 * PI * 180.0 * t) * 0.5 +
                    sin(2.0 * PI * 360.0 * t) * 0.3 +
                    sin(2.0 * PI * 540.0 * t) * 0.15 +
                    sin(2.0 * PI * 920.0 * t) * 0.1) * env * 0.8
            buffer[i] = (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
        return buffer
    }

    private fun generateBossAttack(): ShortArray {
        // Dramatic ninja sword slash swish & metallic impact
        val duration = 0.30
        val samples = (SAMPLE_RATE * duration).toInt()
        val buffer = ShortArray(samples)
        for (i in 0 until samples) {
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-10.0 * t)
            val noise = (Math.random() * 2.0 - 1.0) * 0.4
            val metallic = sin(2.0 * PI * (1200.0 - 800.0 * t) * t) * 0.5
            val s = (noise + metallic) * env * 0.85
            buffer[i] = (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
        return buffer
    }

    private fun generatePurchaseSuccess(): ShortArray {
        // Dual golden coin jingle
        val duration = 0.38
        val samples = (SAMPLE_RATE * duration).toInt()
        val buffer = ShortArray(samples)
        for (i in 0 until samples) {
            val t = i.toDouble() / SAMPLE_RATE
            val env1 = exp(-10.0 * t)
            val s1 = sin(2.0 * PI * 1318.51 * t) * env1 * 0.4 // E6

            var s2 = 0.0
            if (t >= 0.08) {
                val dt = t - 0.08
                val env2 = exp(-9.0 * dt)
                s2 = sin(2.0 * PI * 1975.53 * dt) * env2 * 0.5 // B6
            }

            val s = (s1 + s2) * 0.85
            buffer[i] = (s.coerceIn(-1.0, 1.0) * 32767.0).toInt().toShort()
        }
        return buffer
    }
}
