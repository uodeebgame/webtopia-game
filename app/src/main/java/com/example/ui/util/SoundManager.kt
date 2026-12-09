package com.example.ui.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import androidx.annotation.RawRes
import com.example.data.model.TempleType
import java.util.concurrent.ConcurrentHashMap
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
    private const val BGM_VOLUME = 0.75f

    private val sfxExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "WebtopiaSFXThread").apply { isDaemon = true }
    }

    private val bgmLock = Any()
    private var storedAppContext: Context? = null
    private var bgmPlayer: MediaPlayer? = null
    private var currentTemple: TempleType? = null
    private var activeBgmResId: Int? = null
    private var isPrepared: Boolean = false
    private var isPreparing: Boolean = false
    private var prepareGeneration: Int = 0

    @Volatile
    private var isMusicEnabledSetting: Boolean = true

    @Volatile
    private var isAppForeground: Boolean = true

    @Volatile
    private var isFullScreenAdShowing: Boolean = false

    @Volatile
    private var isModalDialogVisible: Boolean = false

    // Thread-safe cache of pre-generated SFX buffers to ensure zero latency
    private val sfxCache = ConcurrentHashMap<SoundType, ShortArray>()

    init {
        try {
            generateSfxCache()
        } catch (e: Throwable) {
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
        try {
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
                } catch (e: Throwable) {
                    Log.w(TAG, "Error playing sound effect: ${e.message}")
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Unable to schedule SFX playback: ${e.message}")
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
            if (minBuf <= 0) return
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

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                return
            }

            track.write(buffer, 0, buffer.size)
            track.play()

            // Calculate duration in ms
            val durationMs = (buffer.size * 1000L) / SAMPLE_RATE
            Thread.sleep(durationMs + 40)
        } catch (_: Throwable) {
            // Ignored on headless/restricted audio devices
        } finally {
            try {
                if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track?.release()
            } catch (_: Throwable) {}
        }
    }

    // ====================================================
    // TEMPLE BACKGROUND MUSIC (ON-DEMAND MEDIAPLAYER)
    // ====================================================

    @RawRes
    fun resolveBgmResForTemple(temple: TempleType): Int = temple.bgmRes

    fun canPlayTempleBgm(): Boolean = synchronized(bgmLock) { shouldPlayLocked() }

    private fun shouldPlayLocked(): Boolean {
        return currentTemple != null &&
            isMusicEnabledSetting &&
            isAppForeground &&
            !isFullScreenAdShowing &&
            !isModalDialogVisible
    }

    fun enterTemple(context: Context, temple: TempleType, musicEnabled: Boolean) {
        synchronized(bgmLock) {
            storedAppContext = context.applicationContext
            isMusicEnabledSetting = musicEnabled

            if (currentTemple != null && currentTemple != temple) {
                // Switching temples: stop and release previous player first
                releaseBgmPlayerLocked()
            }
            currentTemple = temple

            if (!isMusicEnabledSetting) {
                releaseBgmPlayerLocked()
                return
            }

            syncPlaybackStateLocked(context.applicationContext)
        }
    }

    fun leaveTemple() {
        synchronized(bgmLock) {
            currentTemple = null
            releaseBgmPlayerLocked()
        }
    }

    fun setMusicEnabled(context: Context?, enabled: Boolean) {
        synchronized(bgmLock) {
            if (context != null) {
                storedAppContext = context.applicationContext
            }
            isMusicEnabledSetting = enabled
            if (!enabled) {
                releaseBgmPlayerLocked()
            } else {
                syncPlaybackStateLocked(context?.applicationContext ?: storedAppContext)
            }
        }
    }

    fun onActivityStarted(context: Context, musicEnabled: Boolean) {
        synchronized(bgmLock) {
            storedAppContext = context.applicationContext
            isAppForeground = true
            isMusicEnabledSetting = musicEnabled
            syncPlaybackStateLocked(context.applicationContext)
        }
    }

    fun onActivityResumed(context: Context, musicEnabled: Boolean) {
        synchronized(bgmLock) {
            storedAppContext = context.applicationContext
            isAppForeground = true
            isMusicEnabledSetting = musicEnabled
            syncPlaybackStateLocked(context.applicationContext)
        }
    }

    fun onActivityPaused() {
        synchronized(bgmLock) {
            isAppForeground = false
            pauseIfPlayingLocked()
        }
    }

    fun onActivityStopped() {
        synchronized(bgmLock) {
            isAppForeground = false
            pauseIfPlayingLocked()
        }
    }

    fun setFullScreenAdShowing(context: Context?, showing: Boolean) {
        synchronized(bgmLock) {
            if (context != null) {
                storedAppContext = context.applicationContext
            }
            isFullScreenAdShowing = showing
            syncPlaybackStateLocked(context?.applicationContext ?: storedAppContext)
        }
    }

    fun setModalDialogVisible(context: Context?, visible: Boolean) {
        synchronized(bgmLock) {
            if (context != null) {
                storedAppContext = context.applicationContext
            }
            isModalDialogVisible = visible
            syncPlaybackStateLocked(context?.applicationContext ?: storedAppContext)
        }
    }

    fun stopMusic() {
        leaveTemple()
    }

    private fun syncPlaybackStateLocked(appContext: Context?) {
        val temple = currentTemple
        if (temple == null || !isMusicEnabledSetting) {
            releaseBgmPlayerLocked()
            return
        }

        if (!shouldPlayLocked()) {
            pauseIfPlayingLocked()
            return
        }

        val targetResId = temple.bgmRes
        val existingPlayer = bgmPlayer
        if (existingPlayer != null && activeBgmResId == targetResId) {
            if (isPrepared) {
                try {
                    if (!existingPlayer.isPlaying) {
                        existingPlayer.start()
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "Unable to resume existing BGM player safely: ${e.message}")
                    releaseBgmPlayerLocked()
                    if (appContext != null) {
                        prepareAndStartTempleLocked(appContext, temple)
                    }
                }
            }
            return
        }

        releaseBgmPlayerLocked()
        if (appContext != null) {
            prepareAndStartTempleLocked(appContext, temple)
        }
    }

    private fun prepareAndStartTempleLocked(appContext: Context, temple: TempleType) {
        val resId = temple.bgmRes
        val generation = ++prepareGeneration
        var player: MediaPlayer? = null
        var afd: android.content.res.AssetFileDescriptor? = null
        try {
            afd = appContext.resources.openRawResourceFd(resId) ?: return
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                isLooping = true
                setVolume(BGM_VOLUME, BGM_VOLUME)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)

                setOnPreparedListener { preparedPlayer ->
                    synchronized(bgmLock) {
                        if (generation != prepareGeneration || preparedPlayer !== bgmPlayer) {
                            safelyReleasePlayer(preparedPlayer)
                            return@synchronized
                        }
                        isPrepared = true
                        isPreparing = false
                        if (shouldPlayLocked()) {
                            try {
                                preparedPlayer.start()
                            } catch (e: Throwable) {
                                Log.w(TAG, "Error starting prepared BGM player: ${e.message}")
                                releaseBgmPlayerLocked()
                            }
                        }
                    }
                }

                setOnErrorListener { errorPlayer, what, extra ->
                    Log.w(TAG, "MediaPlayer BGM error (what=$what, extra=$extra)")
                    synchronized(bgmLock) {
                        if (errorPlayer === bgmPlayer) {
                            releaseBgmPlayerLocked()
                        } else {
                            safelyReleasePlayer(errorPlayer)
                        }
                    }
                    true
                }
            }

            bgmPlayer = player
            activeBgmResId = resId
            isPrepared = false
            isPreparing = true
            player.prepareAsync()
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to load temple BGM on demand for ${temple.id}: ${e.message}")
            safelyReleasePlayer(player)
            if (bgmPlayer === player) {
                bgmPlayer = null
                activeBgmResId = null
                isPrepared = false
                isPreparing = false
            }
        } finally {
            try {
                afd?.close()
            } catch (_: Throwable) {}
        }
    }

    private fun pauseIfPlayingLocked() {
        val player = bgmPlayer ?: return
        if (!isPrepared) return
        try {
            if (player.isPlaying) {
                player.pause()
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Unable to pause BGM cleanly: ${e.message}")
            releaseBgmPlayerLocked()
        }
    }

    private fun releaseBgmPlayerLocked() {
        prepareGeneration++
        val player = bgmPlayer
        bgmPlayer = null
        activeBgmResId = null
        isPrepared = false
        isPreparing = false
        safelyReleasePlayer(player)
    }

    private fun safelyReleasePlayer(player: MediaPlayer?) {
        if (player == null) return
        try {
            if (player.isPlaying) {
                player.stop()
            }
        } catch (_: Throwable) {
            // Ignore IllegalStateException if player was not started/prepared
        }
        try {
            player.reset()
        } catch (_: Throwable) {}
        try {
            player.release()
        } catch (_: Throwable) {}
    }

    // Testing & diagnostic helpers
    fun getActiveTempleForTesting(): TempleType? = synchronized(bgmLock) { currentTemple }

    fun getActiveBgmResIdForTesting(): Int? = synchronized(bgmLock) { activeBgmResId }

    fun isPlayerAllocatedForTesting(): Boolean = synchronized(bgmLock) { bgmPlayer != null }

    fun setTempleForTesting(temple: TempleType?) {
        synchronized(bgmLock) {
            currentTemple = temple
        }
    }

    fun resetForTesting() {
        synchronized(bgmLock) {
            currentTemple = null
            storedAppContext = null
            isMusicEnabledSetting = true
            isAppForeground = true
            isFullScreenAdShowing = false
            isModalDialogVisible = false
            releaseBgmPlayerLocked()
        }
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
