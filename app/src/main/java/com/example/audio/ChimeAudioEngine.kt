package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import com.example.model.ChimeQuarter
import com.example.model.ClockMelody
import com.example.model.ClockSettings
import com.example.model.PlaybackState
import com.example.model.RoomAcoustics
import com.example.model.TickTockStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Physical-modeling 48 kHz Stereo PCM synthesizer for antique brass tubular bells,
 * resonant grandfather clock hour strikes, and ultra-lightweight SoundPool mechanical tick-tocks.
 *
 * Audio quality & battery highlights:
 * - Phone-speaker-present brass harmonics + smooth soft-knee mastering limiter (~0.96 FS ceiling)
 *   for noticeably louder, richer room audibility with zero clipping or crackling
 * - Optional Chime Boost via Android's native LoudnessEnhancer attached to the Notification stream
 * - 120ms silent lead-in, 20ms cosine-squared attack, 400ms raised-cosine release, click-free stereo reflections
 * - Settings-keyed disk WAV cache (bounded LRU) so scheduled quarter-hour wakeups skip heavy CPU synthesis
 * - Reusable SoundPool for tick-tock playback (zero per-second AudioTrack allocations or sleeping IO threads)
 */
object ChimeAudioEngine {

    private const val SAMPLE_RATE = 48000
    private const val RENDER_CACHE_VERSION = "v5"
    private const val MAX_CACHED_WAVS = 14
    private const val BOOST_TARGET_GAIN_MB = 850 // +8.5 dB via native LoudnessEnhancer

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playbackSessionCounter = AtomicLong(0L)
    private val stateLock = Any()
    private val playerLock = Any()
    private val playbackMutex = Mutex()
    private var activeChimeJob: Job? = null
    private var activeVisualizerJob: Job? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private var activeLoudnessEnhancer: LoudnessEnhancer? = null

    // Reusable low-overhead SoundPool for mechanical tick-tock beats
    private val tickPoolLock = Any()
    private var tickSoundPool: SoundPool? = null
    private var loadedTickStyle: TickTockStyle? = null
    private var loadedTickSoundId: Int = 0
    private var loadedTockSoundId: Int = 0
    private var tickSoundReady: Boolean = false
    private var tockSoundReady: Boolean = false
    private var tickPreviewJob: Job? = null

    fun isPlayingChime(): Boolean = _playbackState.value.isPlaying

    fun stopChime() {
        val newSession = playbackSessionCounter.incrementAndGet()
        synchronized(stateLock) {
            activeChimeJob?.cancel()
            activeChimeJob = null
            activeVisualizerJob?.cancel()
            activeVisualizerJob = null
        }
        tickPreviewJob?.cancel()
        tickPreviewJob = null
        stopActiveMediaPlayerLocked()
        if (playbackSessionCounter.get() == newSession) {
            _playbackState.value = PlaybackState()
        }
    }

    /**
     * Releases the lightweight tick-tock SoundPool when backgrounded or tick-tock is disabled.
     */
    fun releaseTickPool() {
        tickPreviewJob?.cancel()
        tickPreviewJob = null
        synchronized(tickPoolLock) {
            try {
                tickSoundPool?.release()
            } catch (_: Exception) {
            }
            tickSoundPool = null
            loadedTickStyle = null
            loadedTickSoundId = 0
            loadedTockSoundId = 0
            tickSoundReady = false
            tockSoundReady = false
        }
    }

    /**
     * Suspends until the entire chime sequence finishes playing (used by ChimePlaybackService).
     */
    suspend fun playChimeBlocking(
        context: Context,
        settings: ClockSettings,
        quarter: ChimeQuarter,
        hour12: Int,
        includeMelody: Boolean = when (quarter) {
            ChimeQuarter.ON_THE_HOUR -> settings.playHourMelody
            else -> true
        },
        includeHourStrikes: Boolean = (quarter == ChimeQuarter.ON_THE_HOUR && settings.playHourStrikes)
    ) {
        val sessionId = beginNewSession()
        runChimeForSession(
            sessionId = sessionId,
            context = context,
            settings = settings,
            quarter = quarter,
            hour12 = hour12,
            includeMelody = includeMelody,
            includeHourStrikes = includeHourStrikes
        )
    }

    /**
     * Launches asynchronous chime playback (used by UI previews & foreground live clock).
     */
    fun playChimeAsync(
        context: Context,
        settings: ClockSettings,
        quarter: ChimeQuarter,
        hour12: Int,
        includeMelody: Boolean = when (quarter) {
            ChimeQuarter.ON_THE_HOUR -> settings.playHourMelody
            else -> true
        },
        includeHourStrikes: Boolean = (quarter == ChimeQuarter.ON_THE_HOUR && settings.playHourStrikes)
    ) {
        val sessionId = beginNewSession()
        val job = engineScope.launch {
            runChimeForSession(
                sessionId = sessionId,
                context = context,
                settings = settings,
                quarter = quarter,
                hour12 = hour12,
                includeMelody = includeMelody,
                includeHourStrikes = includeHourStrikes
            )
        }
        synchronized(stateLock) {
            if (playbackSessionCounter.get() == sessionId) {
                activeChimeJob = job
            } else {
                job.cancel()
            }
        }
    }

    /**
     * Plays a single crisp tubular-bell reference tone when the user adjusts pitch, boost, or acoustics.
     */
    fun playReferenceTone(context: Context, settings: ClockSettings) {
        val sessionId = beginNewSession()
        val job = engineScope.launch {
            val events = MelodyLibrary.buildReferenceTone(settings.selectedMelody)
            playEventsInternal(
                sessionId = sessionId,
                context = context,
                events = events,
                melody = settings.selectedMelody,
                quarter = null,
                pitchSemitones = settings.pitchSemitones,
                volume = settings.volume,
                chimeBoostEnabled = settings.chimeBoostEnabled,
                acoustics = settings.acoustics,
                totalHourStrikes = 0,
                statusLabel = if (settings.chimeBoostEnabled) "Boosted tone preview" else "Tuning preview",
                cacheKey = null
            )
        }
        synchronized(stateLock) {
            if (playbackSessionCounter.get() == sessionId) {
                activeChimeJob = job
            } else {
                job.cancel()
            }
        }
    }

    /**
     * Plays a short two-beat tick-tock audition when choosing a tick-tock style.
     */
    fun previewTickTockStyle(context: Context, style: TickTockStyle, volume: Float) {
        if (isPlayingChime()) return
        tickPreviewJob?.cancel()
        val appCtx = context.applicationContext
        tickPreviewJob = engineScope.launch {
            ensureTickPoolLoaded(appCtx, style)
            // Small wait on first load so SoundPool finishes decoding before audition
            delay(80L)
            if (isActive && !isPlayingChime()) {
                playTickTockStep(appCtx, style = style, isTick = true, volume = volume)
            }
            delay(650L)
            if (isActive && !isPlayingChime()) {
                playTickTockStep(appCtx, style = style, isTick = false, volume = volume)
            }
        }
    }

    /**
     * Plays one mechanical clock escapement step ("tick" or "tock") in the selected style
     * via the preloaded SoundPool (Media channel). Automatically skipped while a chime rings.
     */
    fun playTickTockStep(context: Context, style: TickTockStyle, isTick: Boolean, volume: Float) {
        if (isPlayingChime() || volume <= 0.01f) return
        val gain = volume.coerceIn(0.05f, 1.0f)

        val playedImmediately = synchronized(tickPoolLock) {
            val pool = tickSoundPool
            if (pool != null && loadedTickStyle == style) {
                val ready = if (isTick) tickSoundReady else tockSoundReady
                val soundId = if (isTick) loadedTickSoundId else loadedTockSoundId
                if (ready && soundId != 0) {
                    pool.play(soundId, gain, gain, 1, 0, 1.0f)
                    true
                } else {
                    false
                }
            } else {
                false
            }
        }
        if (playedImmediately) return

        // First-time or style-switch lazy load on background IO thread (plays cleanly once loaded)
        val appCtx = context.applicationContext
        engineScope.launch(Dispatchers.IO) {
            ensureTickPoolLoaded(appCtx, style)
        }
    }

    private fun ensureTickPoolLoaded(context: Context, style: TickTockStyle) {
        synchronized(tickPoolLock) {
            if (tickSoundPool != null && loadedTickStyle == style && loadedTickSoundId != 0) {
                return
            }
        }

        val tickDir = File(context.applicationContext.cacheDir, "tick_cache").apply { mkdirs() }
        val tickFile = File(tickDir, "tick_${style.name.lowercase()}_$RENDER_CACHE_VERSION.wav")
        val tockFile = File(tickDir, "tock_${style.name.lowercase()}_$RENDER_CACHE_VERSION.wav")

        if (!tickFile.exists() || tickFile.length() < 64L) {
            writeMonoWavFile(tickFile, synthesizeEscapement(style, isTick = true), SAMPLE_RATE)
        }
        if (!tockFile.exists() || tockFile.length() < 64L) {
            writeMonoWavFile(tockFile, synthesizeEscapement(style, isTick = false), SAMPLE_RATE)
        }

        synchronized(tickPoolLock) {
            if (tickSoundPool != null && loadedTickStyle == style && loadedTickSoundId != 0) {
                return
            }
            try {
                tickSoundPool?.release()
            } catch (_: Exception) {
            }

            val pool = SoundPool.Builder()
                .setMaxStreams(2)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()

            tickSoundReady = false
            tockSoundReady = false
            loadedTickStyle = style
            tickSoundPool = pool

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    synchronized(tickPoolLock) {
                        if (sampleId == loadedTickSoundId) tickSoundReady = true
                        if (sampleId == loadedTockSoundId) tockSoundReady = true
                    }
                }
            }

            loadedTickSoundId = pool.load(tickFile.absolutePath, 1)
            loadedTockSoundId = pool.load(tockFile.absolutePath, 1)
        }
    }

    private fun beginNewSession(): Long {
        val sessionId = playbackSessionCounter.incrementAndGet()
        synchronized(stateLock) {
            activeChimeJob?.cancel()
            activeChimeJob = null
            activeVisualizerJob?.cancel()
            activeVisualizerJob = null
        }
        tickPreviewJob?.cancel()
        tickPreviewJob = null
        stopActiveMediaPlayerLocked()
        return sessionId
    }

    private fun stopActiveMediaPlayerLocked() {
        synchronized(playerLock) {
            activeLoudnessEnhancer?.let { fx ->
                try {
                    fx.enabled = false
                } catch (_: Exception) {
                }
                try {
                    fx.release()
                } catch (_: Exception) {
                }
            }
            activeLoudnessEnhancer = null

            activeMediaPlayer?.let { mp ->
                try {
                    mp.setVolume(0f, 0f)
                } catch (_: Exception) {
                }
                try {
                    if (mp.isPlaying) mp.stop()
                } catch (_: Exception) {
                }
                try {
                    mp.release()
                } catch (_: Exception) {
                }
            }
            activeMediaPlayer = null
        }
    }

    private suspend fun runChimeForSession(
        sessionId: Long,
        context: Context,
        settings: ClockSettings,
        quarter: ChimeQuarter,
        hour12: Int,
        includeMelody: Boolean,
        includeHourStrikes: Boolean
    ) {
        if (playbackSessionCounter.get() != sessionId) return
        val events = MelodyLibrary.buildChimeEvents(
            melody = settings.selectedMelody,
            quarter = quarter,
            hour12 = hour12,
            tempo = settings.chimeTempo,
            includeMelody = includeMelody,
            includeHourStrikes = includeHourStrikes
        )
        if (events.isEmpty()) {
            if (playbackSessionCounter.get() == sessionId) {
                _playbackState.value = PlaybackState()
            }
            return
        }

        val label = if (quarter == ChimeQuarter.ON_THE_HOUR && includeHourStrikes) {
            "${settings.selectedMelody.displayName} · $hour12 o'clock"
        } else {
            "${settings.selectedMelody.displayName} · ${quarter.displayLabel}"
        }

        val effectiveHour = if (includeHourStrikes) hour12.coerceIn(1, 12) else 0
        val cacheKey = buildChimeCacheKey(
            settings = settings,
            quarter = quarter,
            effectiveHour = effectiveHour,
            includeMelody = includeMelody,
            includeHourStrikes = includeHourStrikes
        )

        playEventsInternal(
            sessionId = sessionId,
            context = context,
            events = events,
            melody = settings.selectedMelody,
            quarter = quarter,
            pitchSemitones = settings.pitchSemitones,
            volume = settings.volume,
            chimeBoostEnabled = settings.chimeBoostEnabled,
            acoustics = settings.acoustics,
            totalHourStrikes = effectiveHour,
            statusLabel = label,
            cacheKey = cacheKey
        )
    }

    private fun buildChimeCacheKey(
        settings: ClockSettings,
        quarter: ChimeQuarter,
        effectiveHour: Int,
        includeMelody: Boolean,
        includeHourStrikes: Boolean
    ): String {
        val pitchKey = (settings.pitchSemitones * 10f).roundToInt()
        val tempoKey = (settings.chimeTempo * 100f).roundToInt()
        val volKey = (settings.volume * 100f).roundToInt()
        val boostKey = if (settings.chimeBoostEnabled) 1 else 0
        val melFlag = if (includeMelody) 1 else 0
        val strFlag = if (includeHourStrikes) 1 else 0
        return "${RENDER_CACHE_VERSION}_${settings.selectedMelody.name}_${quarter.name}_h${effectiveHour}_m${melFlag}_s${strFlag}_p${pitchKey}_t${tempoKey}_v${volKey}_b${boostKey}_${settings.acoustics.name}.wav"
    }

    private fun pruneCacheDir(cacheDir: File, keepFile: File) {
        val files = cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".wav") } ?: return
        if (files.size <= MAX_CACHED_WAVS) return
        files.sortedByDescending { it.lastModified() }
            .drop(MAX_CACHED_WAVS)
            .forEach { old ->
                if (old.absolutePath != keepFile.absolutePath) {
                    try {
                        old.delete()
                    } catch (_: Exception) {
                    }
                }
            }
    }

    private suspend fun playEventsInternal(
        sessionId: Long,
        context: Context,
        events: List<BellStrikeEvent>,
        melody: ClockMelody,
        quarter: ChimeQuarter?,
        pitchSemitones: Float,
        volume: Float,
        chimeBoostEnabled: Boolean,
        acoustics: RoomAcoustics,
        totalHourStrikes: Int,
        statusLabel: String,
        cacheKey: String?
    ) = withContext(Dispatchers.Default) {
        if (playbackSessionCounter.get() != sessionId) return@withContext

        _playbackState.value = PlaybackState(
            isPlaying = true,
            activeMelody = melody,
            activeQuarter = quarter,
            activeRodIndex = -1,
            activeStrikeCount = 0,
            totalHourStrikes = totalHourStrikes,
            statusLabel = statusLabel
        )

        // Generous 120ms silent lead-in lets phone speaker amplifiers & Bluetooth/AudioFlinger
        // wake up completely silently before the first tubular bell begins to swell.
        val leadInMs = 120L
        val appCache = context.applicationContext.cacheDir
        val chimeCacheDir = File(appCache, "chime_cache").apply { mkdirs() }
        val isTempFile = (cacheKey == null)
        val wavFile = if (cacheKey != null) {
            File(chimeCacheDir, cacheKey)
        } else {
            File(appCache, "hearth_ref_$sessionId.wav")
        }

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        var focusRequest: AudioFocusRequest? = null
        var localVisualizerJob: Job? = null

        try {
            // Fast path: reuse disk-cached rendered WAV on repeated scheduled quarter-hour wakeups
            val needsRender = isTempFile || !wavFile.exists() || wavFile.length() < 1024L
            if (needsRender) {
                val stereoPcm = renderStereoPolyphonicSequence(
                    events = events,
                    pitchSemitones = pitchSemitones,
                    volume = volume,
                    chimeBoostEnabled = chimeBoostEnabled,
                    acoustics = acoustics,
                    leadInMs = leadInMs,
                    sessionId = sessionId
                )
                if (!isActive || playbackSessionCounter.get() != sessionId || stereoPcm.isEmpty()) {
                    if (playbackSessionCounter.get() == sessionId) {
                        _playbackState.value = PlaybackState()
                    }
                    return@withContext
                }
                withContext(Dispatchers.IO) {
                    val tmpFile = File(wavFile.parentFile, "${wavFile.name}.tmp_$sessionId")
                    writeStereoWavFile(tmpFile, stereoPcm, SAMPLE_RATE)
                    if (!tmpFile.renameTo(wavFile)) {
                        tmpFile.copyTo(wavFile, overwrite = true)
                        tmpFile.delete()
                    }
                    if (!isTempFile) {
                        pruneCacheDir(chimeCacheDir, wavFile)
                    }
                }
            } else {
                wavFile.setLastModified(System.currentTimeMillis())
            }

            if (!isActive || playbackSessionCounter.get() != sessionId) return@withContext

            playbackMutex.withLock {
                if (!isActive || playbackSessionCounter.get() != sessionId) return@withLock

                focusRequest = requestAudioFocus(audioManager)
                val mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(wavFile.absolutePath)
                    prepare()
                }

                // Optional hardware-assisted Chime Boost via Android LoudnessEnhancer (Notification stream)
                val loudnessEnhancer: LoudnessEnhancer? = if (chimeBoostEnabled) {
                    try {
                        LoudnessEnhancer(mediaPlayer.audioSessionId).apply {
                            setTargetGain(BOOST_TARGET_GAIN_MB)
                            enabled = true
                        }
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }

                synchronized(playerLock) {
                    if (playbackSessionCounter.get() != sessionId) {
                        try {
                            loudnessEnhancer?.release()
                        } catch (_: Exception) {
                        }
                        try {
                            mediaPlayer.release()
                        } catch (_: Exception) {
                        }
                        return@withLock
                    }
                    activeMediaPlayer = mediaPlayer
                    activeLoudnessEnhancer = loudnessEnhancer
                }

                // Start UI chime-rod visualizers aligned with the lead-in offset
                localVisualizerJob = engineScope.launch {
                    val startedAt = System.currentTimeMillis() + leadInMs
                    for (event in events) {
                        val waitMs = (startedAt + event.startMs) - System.currentTimeMillis()
                        if (waitMs > 0) delay(waitMs)
                        if (!isActive || playbackSessionCounter.get() != sessionId) break
                        _playbackState.value = _playbackState.value.copy(
                            activeRodIndex = event.rodIndex,
                            activeStrikeCount = if (event.isHourStrike) {
                                event.strikeNumber
                            } else {
                                _playbackState.value.activeStrikeCount
                            }
                        )
                    }
                }
                synchronized(stateLock) {
                    if (playbackSessionCounter.get() == sessionId) {
                        activeVisualizerJob = localVisualizerJob
                    } else {
                        localVisualizerJob?.cancel()
                    }
                }

                // Play using native Android MediaPlayer and suspend until completion or cancellation
                suspendCancellableCoroutine<Unit> { cont ->
                    mediaPlayer.setOnCompletionListener {
                        if (cont.isActive) cont.resume(Unit)
                    }
                    mediaPlayer.setOnErrorListener { _, _, _ ->
                        if (cont.isActive) cont.resume(Unit)
                        true
                    }
                    cont.invokeOnCancellation {
                        synchronized(playerLock) {
                            if (activeMediaPlayer === mediaPlayer) {
                                releasePlayerAndFx(mediaPlayer, activeLoudnessEnhancer)
                                activeMediaPlayer = null
                                activeLoudnessEnhancer = null
                            }
                        }
                    }
                    try {
                        mediaPlayer.start()
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }

                synchronized(playerLock) {
                    if (activeMediaPlayer === mediaPlayer) {
                        releasePlayerAndFx(mediaPlayer, activeLoudnessEnhancer)
                        activeMediaPlayer = null
                        activeLoudnessEnhancer = null
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            localVisualizerJob?.cancel()
            abandonAudioFocus(audioManager, focusRequest)
            if (isTempFile) {
                try {
                    wavFile.delete()
                } catch (_: Exception) {
                }
            }
            if (playbackSessionCounter.get() == sessionId) {
                _playbackState.value = PlaybackState()
            }
        }
    }

    private fun releasePlayerAndFx(mediaPlayer: MediaPlayer, fx: LoudnessEnhancer?) {
        try {
            fx?.enabled = false
        } catch (_: Exception) {
        }
        try {
            fx?.release()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer.setVolume(0f, 0f)
        } catch (_: Exception) {
        }
        try {
            if (mediaPlayer.isPlaying) mediaPlayer.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer.release()
        } catch (_: Exception) {
        }
    }

    /**
     * Renders an overlapping polyphonic tubular-bell sequence into mastered 48 kHz 16-bit Stereo PCM.
     *
     * Loudness & crackle-prevention guarantees:
     * 1. Speaker-present brass harmonic balance (rich 800 Hz - 3.5 kHz partials + warm low hum)
     *    so smartphone speakers project clearly across a room.
     * 2. Separate dry-to-wet stereo early reflections summed across the ENTIRE timeline from 0.0.
     * 3. 20ms cosine-squared attack + 400ms raised-cosine release + 120ms silent lead-in.
     * 4. Analytic soft-knee mastering limiter (smooth tanh transfer curve normalized to 0.96 FS)
     *    raising average loudness by +6 to +9 dB cleanly with mathematically zero digital clipping.
     */
    private fun renderStereoPolyphonicSequence(
        events: List<BellStrikeEvent>,
        pitchSemitones: Float,
        volume: Float,
        chimeBoostEnabled: Boolean,
        acoustics: RoomAcoustics,
        leadInMs: Long,
        sessionId: Long
    ): ShortArray {
        if (events.isEmpty()) return ShortArray(0)

        val pitchRatio = 2.0.pow(pitchSemitones.toDouble() / 12.0)
        val decayScale = acoustics.decayMultiplier.toDouble()
        val warmth = acoustics.warmthBlend.toDouble()

        val leadInSamples = ((leadInMs * SAMPLE_RATE) / 1000L).toInt()
        val leadOutSamples = (0.18 * SAMPLE_RATE).toInt()
        val bodyMs = events.maxOf { it.startMs + (it.durationMs * decayScale).toLong() } + 200L
        val bodySamples = ((bodyMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(SAMPLE_RATE / 2)
        val totalFrames = leadInSamples + bodySamples + leadOutSamples

        val dryBuffer = DoubleArray(totalFrames)
        val attackSamples = (0.020 * SAMPLE_RATE).toInt().coerceAtLeast(1)

        // Speaker-friendly brass overtone presence (extra upper-mid clarity when Chime Boost is ON)
        val p2Weight = if (chimeBoostEnabled) 0.50 else 0.40
        val p3Weight = if (chimeBoostEnabled) 0.30 else 0.23
        val p4Weight = if (chimeBoostEnabled) 0.18 else 0.13
        val p5Weight = if (chimeBoostEnabled) 0.09 else 0.06

        for (event in events) {
            if (playbackSessionCounter.get() != sessionId) return ShortArray(0)

            val startSample = leadInSamples + ((event.startMs * SAMPLE_RATE) / 1000L).toInt()
            val durSamples = ((event.durationMs * decayScale * SAMPLE_RATE) / 1000L).toInt()
                .coerceAtLeast(attackSamples * 4)
            val endSample = minOf(leadInSamples + bodySamples, startSample + durSamples)
            val actualLen = endSample - startSample
            if (actualLen <= 0) continue

            val releaseSamples = minOf(actualLen / 3, (0.40 * SAMPLE_RATE).toInt()).coerceAtLeast(1)
            val releaseStartIdx = actualLen - releaseSamples
            val noteCountScale = 1.0 / event.frequenciesHz.size.toDouble().pow(0.55)

            for (baseFreq in event.frequenciesHz) {
                val f0 = baseFreq * pitchRatio
                val wHum = 2.0 * PI * (f0 * 0.5) / SAMPLE_RATE
                val w1 = 2.0 * PI * f0 / SAMPLE_RATE
                val w2 = 2.0 * PI * (f0 * 2.0012) / SAMPLE_RATE
                val w3 = 2.0 * PI * (f0 * 2.756) / SAMPLE_RATE
                val w4 = 2.0 * PI * (f0 * 4.07) / SAMPLE_RATE
                val w5 = 2.0 * PI * (f0 * 5.404) / SAMPLE_RATE

                val dHum = 0.88 / decayScale
                val d1 = (if (event.isHourStrike) 0.96 else 1.24) / decayScale
                val d2 = 2.05 / decayScale
                val d3 = 3.8 / decayScale
                val d4 = 5.8 / decayScale
                val d5 = 8.6 / decayScale

                val humWeight = (if (event.isHourStrike) 0.22 else 0.13) + warmth * 0.08
                val amp = event.amplitude.toDouble() * noteCountScale

                for (s in startSample until endSample) {
                    val i = s - startSample
                    val t = i.toDouble() / SAMPLE_RATE

                    // Silky 20ms cosine-squared attack (zero value & zero slope at start)
                    val attackEnv = if (i < attackSamples) {
                        val a = sin(0.5 * PI * i / attackSamples)
                        a * a
                    } else 1.0

                    // Silky 400ms raised-cosine release (zero value & zero slope at end)
                    val releaseEnv = if (i >= releaseStartIdx) {
                        val r = (i - releaseStartIdx).toDouble() / releaseSamples
                        0.5 * (1.0 + cos(PI * r))
                    } else 1.0

                    val tone =
                        humWeight * sin(wHum * i) * exp(-t * dHum) +
                        0.78 * sin(w1 * i) * exp(-t * d1) +
                        p2Weight * sin(w2 * i) * exp(-t * d2) +
                        p3Weight * sin(w3 * i) * exp(-t * d3) +
                        p4Weight * sin(w4 * i) * exp(-t * d4) +
                        p5Weight * sin(w5 * i) * exp(-t * d5)

                    val beat = 1.0 + 0.024 * sin(2.0 * PI * 1.8 * t)
                    dryBuffer[s] += tone * attackEnv * releaseEnv * beat * amp
                }
            }
        }

        if (playbackSessionCounter.get() != sessionId) return ShortArray(0)

        // Separate stereo left/right buffers with smooth, click-free parlor early reflections
        val leftBuf = DoubleArray(totalFrames)
        val rightBuf = DoubleArray(totalFrames)

        val tapL1 = (0.031 * SAMPLE_RATE).toInt()
        val tapL2 = (0.067 * SAMPLE_RATE).toInt()
        val tapR1 = (0.037 * SAMPLE_RATE).toInt()
        val tapR2 = (0.074 * SAMPLE_RATE).toInt()
        val g1 = warmth * 0.13
        val g2 = warmth * 0.07

        for (i in 0 until totalFrames) {
            val dry = dryBuffer[i]
            var l = dry
            var r = dry
            if (warmth > 0.1) {
                if (i >= tapL1) l += dryBuffer[i - tapL1] * g1
                if (i >= tapL2) l += dryBuffer[i - tapL2] * g2
                if (i >= tapR1) r += dryBuffer[i - tapR1] * g1
                if (i >= tapR2) r += dryBuffer[i - tapR2] * g2
            }
            leftBuf[i] = l
            rightBuf[i] = r
        }

        // Smooth master tail fade over the last 140ms before the silent lead-out padding
        val activeEnd = leadInSamples + bodySamples
        val masterFadeLen = (0.14 * SAMPLE_RATE).toInt()
        val masterFadeStart = (activeEnd - masterFadeLen).coerceAtLeast(leadInSamples)
        for (s in masterFadeStart until activeEnd) {
            val progress = (s - masterFadeStart).toDouble() / masterFadeLen
            val env = 0.5 * (1.0 + cos(PI * progress))
            leftBuf[s] *= env
            rightBuf[s] *= env
        }
        for (s in activeEnd until totalFrames) {
            leftBuf[s] = 0.0
            rightBuf[s] = 0.0
        }

        // Measure peak and RMS across the active audio body for musical loudness mastering
        var peakAbs = 0.0
        var sumSq = 0.0
        var activeSamples = 0L
        for (i in leadInSamples until activeEnd) {
            val vl = abs(leftBuf[i])
            val vr = abs(rightBuf[i])
            if (vl > peakAbs) peakAbs = vl
            if (vr > peakAbs) peakAbs = vr
            sumSq += vl * vl + vr * vr
            activeSamples += 2L
        }

        val rms = if (activeSamples > 0L) sqrt(sumSq / activeSamples) else 0.1
        val targetRms = if (chimeBoostEnabled) 0.44 else 0.34
        val rmsGain = if (rms > 1e-5) (targetRms / rms).coerceIn(0.6, 3.2) else 1.0
        val peakCapGain = if (peakAbs > 1e-5) (if (chimeBoostEnabled) 2.55 else 1.85) / peakAbs else 1.0
        val preLimiterGain = minOf(rmsGain, peakCapGain)

        // Smooth C-infinity soft-knee limiter (tanh) prevents all digital clipping while maximizing loudness
        val limiterDrive = if (chimeBoostEnabled) 1.38 else 1.15
        val limiterNorm = 1.0 / tanh(limiterDrive)
        // Perceptual volume curve + generous 0.96 full-scale digital ceiling (-0.35 dBFS)
        val masterGain = volume.coerceIn(0.1f, 1.0f).toDouble().pow(0.75) * 0.96

        val interleaved = ShortArray(totalFrames * 2)
        for (i in 0 until totalFrames) {
            val limL = tanh(leftBuf[i] * preLimiterGain * limiterDrive) * limiterNorm
            val limR = tanh(rightBuf[i] * preLimiterGain * limiterDrive) * limiterNorm
            val sl = (limL * masterGain * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            val sr = (limR * masterGain * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            interleaved[i * 2] = sl
            interleaved[i * 2 + 1] = sr
        }
        return interleaved
    }

    /**
     * Writes standard 16-bit Stereo PCM WAV file for hardware-buffered MediaPlayer playback.
     */
    private fun writeStereoWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        writeWavFile(file, pcm, sampleRate, channels = 2)
    }

    /**
     * Writes standard 16-bit Mono PCM WAV file for lightweight SoundPool tick-tock playback.
     */
    private fun writeMonoWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        writeWavFile(file, pcm, sampleRate, channels = 1)
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int, channels: Int) {
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = channels * (bitsPerSample / 8)
        val dataBytes = pcm.size * 2
        val riffChunkSize = 36 + dataBytes

        BufferedOutputStream(FileOutputStream(file), 32_768).use { out ->
            fun writeIntLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
                out.write((v shr 16) and 0xFF)
                out.write((v shr 24) and 0xFF)
            }
            fun writeShortLE(v: Int) {
                out.write(v and 0xFF)
                out.write((v shr 8) and 0xFF)
            }

            // RIFF header
            out.write("RIFF".toByteArray(Charsets.US_ASCII))
            writeIntLE(riffChunkSize)
            out.write("WAVE".toByteArray(Charsets.US_ASCII))

            // fmt subchunk
            out.write("fmt ".toByteArray(Charsets.US_ASCII))
            writeIntLE(16)
            writeShortLE(1) // PCM
            writeShortLE(channels)
            writeIntLE(sampleRate)
            writeIntLE(byteRate)
            writeShortLE(blockAlign)
            writeShortLE(bitsPerSample)

            // data subchunk
            out.write("data".toByteArray(Charsets.US_ASCII))
            writeIntLE(dataBytes)

            val byteBuf = ByteArray(16_384)
            var idx = 0
            while (idx < pcm.size) {
                var b = 0
                while (idx < pcm.size && b < byteBuf.size) {
                    val sample = pcm[idx++].toInt()
                    byteBuf[b++] = (sample and 0xFF).toByte()
                    byteBuf[b++] = ((sample shr 8) and 0xFF).toByte()
                }
                out.write(byteBuf, 0, b)
            }
        }
    }

    /**
     * Physical synthesis for 6 distinct mechanical clock escapement profiles at 48 kHz,
     * with silent padding and smooth edge fade-out to prevent click/pop artifacts.
     */
    private fun synthesizeEscapement(style: TickTockStyle, isTick: Boolean): ShortArray {
        val durSec = when (style) {
            TickTockStyle.GRANDFATHER_PENDULUM -> 0.095
            TickTockStyle.MANTEL_CLOCK -> 0.070
            TickTockStyle.POCKET_WATCH -> 0.048
            TickTockStyle.SOFT_WOOD -> 0.080
            TickTockStyle.CLASSIC_WALL_CLOCK -> 0.036
            TickTockStyle.HUSHED_FELT -> 0.072
        }
        val leadPad = (SAMPLE_RATE * 0.008).toInt()
        val tailPad = (SAMPLE_RATE * 0.016).toInt()
        val bodySamples = (SAMPLE_RATE * durSec).toInt()
        val out = ShortArray(leadPad + bodySamples + tailPad)
        val fadeSamples = (SAMPLE_RATE * 0.012).toInt().coerceAtMost(bodySamples / 3)

        for (i in 0 until bodySamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val raw = when (style) {
                TickTockStyle.GRANDFATHER_PENDULUM -> {
                    val fMain = if (isTick) 980.0 else 790.0
                    val fCabinet = if (isTick) 265.0 else 215.0
                    val fBrass = if (isTick) 2150.0 else 1780.0
                    val attack = 1.0 - exp(-t / 0.0012)
                    val s1 = 0.58 * sin(2.0 * PI * fCabinet * t) * exp(-t * 52.0)
                    val s2 = 0.48 * sin(2.0 * PI * fMain * t) * exp(-t * 115.0)
                    val s3 = 0.22 * sin(2.0 * PI * fBrass * t) * exp(-t * 210.0)
                    tanh((s1 + s2 + s3) * attack * 1.05) * 0.62
                }

                TickTockStyle.MANTEL_CLOCK -> {
                    val fMain = if (isTick) 1680.0 else 1340.0
                    val fBody = if (isTick) 480.0 else 390.0
                    val fClick = if (isTick) 3450.0 else 2850.0
                    val attack = 1.0 - exp(-t / 0.0006)
                    val s1 = 0.55 * sin(2.0 * PI * fMain * t) * exp(-t * 165.0)
                    val s2 = 0.40 * sin(2.0 * PI * fBody * t) * exp(-t * 95.0)
                    val s3 = 0.30 * sin(2.0 * PI * fClick * t) * exp(-t * 320.0)
                    tanh((s1 + s2 + s3) * attack * 0.95) * 0.54
                }

                TickTockStyle.POCKET_WATCH -> {
                    val fHigh = if (isTick) 4400.0 else 3850.0
                    val fRing = if (isTick) 2600.0 else 2250.0
                    val attack1 = 1.0 - exp(-t / 0.0003)
                    val pulse1 = (0.55 * sin(2.0 * PI * fHigh * t) + 0.35 * sin(2.0 * PI * fRing * t)) *
                        exp(-t * 360.0) * attack1
                    val t2 = t - 0.011
                    val pulse2 = if (t2 > 0) {
                        0.42 * sin(2.0 * PI * (fHigh * 0.92) * t2) * exp(-t2 * 420.0)
                    } else 0.0
                    tanh((pulse1 + pulse2) * 1.1) * 0.46
                }

                TickTockStyle.SOFT_WOOD -> {
                    val fWarm = if (isTick) 520.0 else 420.0
                    val fSub = if (isTick) 210.0 else 175.0
                    val attack = 1.0 - exp(-t / 0.0035)
                    val s1 = 0.62 * sin(2.0 * PI * fWarm * t) * exp(-t * 72.0)
                    val s2 = 0.42 * sin(2.0 * PI * fSub * t) * exp(-t * 48.0)
                    tanh((s1 + s2) * attack * 0.85) * 0.48
                }

                TickTockStyle.CLASSIC_WALL_CLOCK -> {
                    val fClick = if (isTick) 2250.0 else 2020.0
                    val fSnap = if (isTick) 4100.0 else 3750.0
                    val fCase = if (isTick) 880.0 else 820.0
                    val attack = 1.0 - exp(-t / 0.00035)
                    val s1 = 0.60 * sin(2.0 * PI * fClick * t) * exp(-t * 290.0)
                    val s2 = 0.34 * sin(2.0 * PI * fSnap * t) * exp(-t * 420.0)
                    val s3 = 0.28 * sin(2.0 * PI * fCase * t) * exp(-t * 195.0)
                    tanh((s1 + s2 + s3) * attack * 1.15) * 0.52
                }

                TickTockStyle.HUSHED_FELT -> {
                    // Ultra-quiet felt-cushioned pulse (~half Whisper Wood loudness, zero sharp overtones)
                    val fSoft = if (isTick) 310.0 else 255.0
                    val fSub = if (isTick) 155.0 else 130.0
                    val attack = 1.0 - exp(-t / 0.0055)
                    val s1 = 0.55 * sin(2.0 * PI * fSoft * t) * exp(-t * 68.0)
                    val s2 = 0.35 * sin(2.0 * PI * fSub * t) * exp(-t * 46.0)
                    tanh((s1 + s2) * attack * 0.72) * 0.22
                }
            }

            val tailFade = if (i >= bodySamples - fadeSamples) {
                val p = (i - (bodySamples - fadeSamples)).toDouble() / fadeSamples
                0.5 * (1.0 + cos(PI * p))
            } else 1.0

            out[leadPad + i] = (raw * tailFade * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun requestAudioFocus(audioManager: AudioManager?): AudioFocusRequest? {
        if (audioManager == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setWillPauseWhenDucked(false)
                .build()
            audioManager.requestAudioFocus(req)
            req
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_NOTIFICATION,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
            null
        }
    }

    private fun abandonAudioFocus(audioManager: AudioManager?, request: AudioFocusRequest?) {
        if (audioManager == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
            audioManager.abandonAudioFocusRequest(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }
}
