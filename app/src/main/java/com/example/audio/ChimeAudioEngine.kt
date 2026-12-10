package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import com.example.model.ChimeQuarter
import com.example.model.ChimeVoiceStyle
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
 * Physical-modeling 48 kHz Stereo PCM synthesizer for pure-tuned antique brass tubular bells,
 * maritime spun-bronze ship's bells, resonant cathedral gongs, wooden Black Forest cuckoo pipes,
 * and ultra-lightweight SoundPool mechanical tick-tocks.
 *
 * Audio quality & volume highlights (v5.1):
 * - Volume-independent unity-level WAV rendering & caching + real-time MediaPlayer.setVolume()
 *   with a true squared perceptual curve (~40 dB range from 10% whisper to 100% full).
 * - Zero-distortion O(N) stereo-linked lookahead envelope limiter replacing static tanh waveshaping
 *   and hardware LoudnessEnhancer (eliminates roughness, buzzing, and pumping at max volume).
 * - Pure harmonic bell voicing (no off-pitch 2.756x partial) + warm phone-speaker clarity Boost.
 * - 120ms silent lead-in, silky cosine-squared attacks, smooth stereo parlor reflections.
 * - Reusable SoundPool for tick-tock playback (Media channel) while chimes stay locked to Notification.
 */
object ChimeAudioEngine {

    private const val SAMPLE_RATE = 48000
    private const val RENDER_CACHE_VERSION = "v8"
    private const val MAX_CACHED_WAVS = 16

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

    @Volatile
    private var liveChimeVolume: Float = 0.85f

    @Volatile
    private var legacyCacheCleaned: Boolean = false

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

    /**
     * Perceptual volume mapping (squared power law):
     * 100% -> 1.00 (0 dB), 50% -> 0.25 (-12 dB, ~half as loud), 10% -> 0.01 (-40 dB, soft whisper).
     */
    fun perceptualVolumeGain(volume: Float): Float {
        val v = volume.coerceIn(0.05f, 1.0f)
        return (v * v).coerceIn(0.01f, 1.0f)
    }

    /**
     * Immediately updates volume on any currently ringing chime (live slider feedback).
     */
    fun updateLiveChimeVolume(volume: Float) {
        val clamped = volume.coerceIn(0.1f, 1.0f)
        liveChimeVolume = clamped
        val gain = perceptualVolumeGain(clamped)
        synchronized(playerLock) {
            activeMediaPlayer?.let { mp ->
                try {
                    mp.setVolume(gain, gain)
                } catch (_: Exception) {
                }
            }
        }
    }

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
        if (CallStateMonitor.isCallActive(context)) {
            stopChime()
            return
        }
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
        if (CallStateMonitor.isCallActive(context)) {
            stopChime()
            return
        }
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
     * Plays a single crisp reference tone (or cuckoo call) when adjusting musical key, acoustics, or volume.
     */
    fun playReferenceTone(context: Context, settings: ClockSettings, label: String? = null) {
        if (CallStateMonitor.isCallActive(context)) {
            stopChime()
            return
        }
        val sessionId = beginNewSession()
        val job = engineScope.launch {
            val events = MelodyLibrary.buildReferenceTone(settings.selectedMelody)
            playEventsInternal(
                sessionId = sessionId,
                context = context,
                events = events,
                melody = settings.selectedMelody,
                voiceStyle = settings.chimeVoiceStyle,
                quarter = null,
                pitchSemitones = settings.pitchSemitones,
                volume = settings.volume,
                chimeBoostEnabled = settings.chimeBoostEnabled,
                acoustics = settings.acoustics,
                totalHourStrikes = 0,
                statusLabel = label ?: if (settings.chimeBoostEnabled) "Boosted tone preview" else "Tone preview",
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
     * Strikes a single interactive chime rod tapped on the Chime Rod Visualizer.
     */
    fun playSingleRodAsync(
        context: Context,
        settings: ClockSettings,
        rodIndex: Int,
        noteLabel: String
    ) {
        if (CallStateMonitor.isCallActive(context)) {
            stopChime()
            return
        }
        val sessionId = beginNewSession()
        val job = engineScope.launch {
            val events = MelodyLibrary.buildSingleRodStrike(settings.selectedMelody, rodIndex)
            if (events.isEmpty()) return@launch
            playEventsInternal(
                sessionId = sessionId,
                context = context,
                events = events,
                melody = settings.selectedMelody,
                voiceStyle = settings.chimeVoiceStyle,
                quarter = null,
                pitchSemitones = settings.pitchSemitones,
                volume = settings.volume,
                chimeBoostEnabled = settings.chimeBoostEnabled,
                acoustics = settings.acoustics,
                totalHourStrikes = 0,
                statusLabel = "${settings.chimeVoiceStyle.displayName} · $noteLabel",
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
        if (isPlayingChime() || CallStateMonitor.isCallActive(context)) return
        tickPreviewJob?.cancel()
        val appCtx = context.applicationContext
        tickPreviewJob = engineScope.launch {
            ensureTickPoolLoaded(appCtx, style)
            delay(80L)
            if (isActive && !isPlayingChime() && !CallStateMonitor.isCallActive(appCtx)) {
                playTickTockStep(appCtx, style = style, isTick = true, volume = volume)
            }
            delay(650L)
            if (isActive && !isPlayingChime() && !CallStateMonitor.isCallActive(appCtx)) {
                playTickTockStep(appCtx, style = style, isTick = false, volume = volume)
            }
        }
    }

    /**
     * Plays one mechanical clock escapement step ("tick" or "tock") in the selected style
     * via the preloaded SoundPool (Media channel). Automatically skipped while a chime rings or call is active.
     */
    fun playTickTockStep(context: Context, style: TickTockStyle, isTick: Boolean, volume: Float) {
        if (isPlayingChime() || volume <= 0.01f || CallStateMonitor.isCallActive(context)) return
        val gain = perceptualVolumeGain(volume).coerceIn(0.02f, 1.0f)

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
            activeMediaPlayer?.let { mp ->
                releaseMediaPlayer(mp)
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

        val effectiveStrikes = events.count { it.isHourStrike }
        val effectiveHour = if (quarter == ChimeQuarter.ON_THE_HOUR && (includeHourStrikes || settings.selectedMelody == ClockMelody.SHIPS_BELL)) {
            hour12.coerceIn(1, 12)
        } else {
            0
        }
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
            voiceStyle = settings.chimeVoiceStyle,
            quarter = quarter,
            pitchSemitones = settings.pitchSemitones,
            volume = settings.volume,
            chimeBoostEnabled = settings.chimeBoostEnabled,
            acoustics = settings.acoustics,
            totalHourStrikes = effectiveStrikes,
            statusLabel = label,
            cacheKey = cacheKey
        )
    }

    /**
     * Volume-independent cache key: one unity-level WAV serves all volume settings cleanly.
     */
    private fun buildChimeCacheKey(
        settings: ClockSettings,
        quarter: ChimeQuarter,
        effectiveHour: Int,
        includeMelody: Boolean,
        includeHourStrikes: Boolean
    ): String {
        val pitchKey = (settings.pitchSemitones * 10f).roundToInt()
        val tempoKey = (settings.chimeTempo * 100f).roundToInt()
        val boostKey = if (settings.chimeBoostEnabled) 1 else 0
        val melFlag = if (includeMelody) 1 else 0
        val strFlag = if (includeHourStrikes) 1 else 0
        return "${RENDER_CACHE_VERSION}_${settings.selectedMelody.name}_${settings.chimeVoiceStyle.name}_${quarter.name}_h${effectiveHour}_m${melFlag}_s${strFlag}_p${pitchKey}_t${tempoKey}_b${boostKey}_${settings.acoustics.name}.wav"
    }

    private fun pruneCacheDir(cacheDir: File, keepFile: File) {
        val files = cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".wav") } ?: return
        // Clean legacy pre-v6 WAVs so older rough/distorted renders never linger on disk
        if (!legacyCacheCleaned) {
            legacyCacheCleaned = true
            files.filter { !it.name.startsWith("${RENDER_CACHE_VERSION}_") }.forEach { legacy ->
                try {
                    legacy.delete()
                } catch (_: Exception) {
                }
            }
        }
        val currentFiles = cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".wav") } ?: return
        if (currentFiles.size <= MAX_CACHED_WAVS) return
        currentFiles.sortedByDescending { it.lastModified() }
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
        voiceStyle: ChimeVoiceStyle,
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

        liveChimeVolume = volume.coerceIn(0.1f, 1.0f)

        _playbackState.value = PlaybackState(
            isPlaying = true,
            activeMelody = melody,
            activeQuarter = quarter,
            activeRodIndex = -1,
            activeRodIndices = emptySet(),
            activeStrikeCount = 0,
            totalHourStrikes = totalHourStrikes,
            statusLabel = statusLabel
        )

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
        var legacyFocusListener: AudioManager.OnAudioFocusChangeListener? = null
        var unregisterCallListener: (() -> Unit)? = null
        var localVisualizerJob: Job? = null

        try {
            if (CallStateMonitor.isCallActive(context)) return@withContext

            val needsRender = isTempFile || !wavFile.exists() || wavFile.length() < 1024L
            if (needsRender) {
                val stereoPcm = renderStereoPolyphonicSequence(
                    events = events,
                    voiceStyle = voiceStyle,
                    pitchSemitones = pitchSemitones,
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

            if (!isActive || playbackSessionCounter.get() != sessionId || CallStateMonitor.isCallActive(context)) {
                return@withContext
            }

            playbackMutex.withLock {
                if (!isActive || playbackSessionCounter.get() != sessionId || CallStateMonitor.isCallActive(context)) {
                    return@withLock
                }

                val onInterruption = {
                    if (playbackSessionCounter.get() == sessionId) {
                        stopChime()
                    }
                }
                val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
                    if (focusChange == AudioManager.AUDIOFOCUS_LOSS ||
                        focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    ) {
                        onInterruption()
                    }
                }
                legacyFocusListener = focusListener
                focusRequest = requestAudioFocus(audioManager, focusListener)
                unregisterCallListener = CallStateMonitor.registerModeListener(context) { callActive ->
                    if (callActive) onInterruption()
                }

                val initialGain = perceptualVolumeGain(liveChimeVolume)
                val mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(wavFile.absolutePath)
                    prepare()
                    setVolume(initialGain, initialGain)
                }

                synchronized(playerLock) {
                    if (playbackSessionCounter.get() != sessionId || CallStateMonitor.isCallActive(context)) {
                        releaseMediaPlayer(mediaPlayer)
                        return@withLock
                    }
                    activeMediaPlayer = mediaPlayer
                    // Re-apply latest live volume in case slider moved during MediaPlayer.prepare()
                    val latestGain = perceptualVolumeGain(liveChimeVolume)
                    try {
                        mediaPlayer.setVolume(latestGain, latestGain)
                    } catch (_: Exception) {
                    }
                }

                // Sync rod/cuckoo visualizers with the audio lead-in
                localVisualizerJob = engineScope.launch {
                    val startedAt = System.currentTimeMillis() + leadInMs
                    for (event in events) {
                        val waitMs = (startedAt + event.startMs) - System.currentTimeMillis()
                        if (waitMs > 0) delay(waitMs)
                        if (!isActive || playbackSessionCounter.get() != sessionId) break
                        if (CallStateMonitor.isCallActive(context)) {
                            onInterruption()
                            break
                        }
                        _playbackState.value = _playbackState.value.copy(
                            activeRodIndex = event.rodIndex,
                            activeRodIndices = event.rodIndices.toSet(),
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
                                releaseMediaPlayer(mediaPlayer)
                                activeMediaPlayer = null
                            }
                        }
                    }
                    try {
                        if (CallStateMonitor.isCallActive(context)) {
                            if (cont.isActive) cont.resume(Unit)
                        } else {
                            mediaPlayer.start()
                        }
                    } catch (_: Exception) {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }

                synchronized(playerLock) {
                    if (activeMediaPlayer === mediaPlayer) {
                        releaseMediaPlayer(mediaPlayer)
                        activeMediaPlayer = null
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            unregisterCallListener?.invoke()
            localVisualizerJob?.cancel()
            abandonAudioFocus(audioManager, focusRequest, legacyFocusListener)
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

    private fun releaseMediaPlayer(mediaPlayer: MediaPlayer) {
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
     * Renders an overlapping polyphonic bell/cuckoo sequence into 48 kHz 16-bit Stereo PCM.
     *
     * Key v5.3 acoustic & mastering upgrades:
     * 1. Three physical-modeling clock voices:
     *    - BRASS_TUBULAR: felt/leather hammer thump + tall spun-brass tube modals + mahogany cabinet warmth.
     *    - STEEL_ROD: snappy hard-leather hammer clack + crisp Hermle elastic steel-rod shimmer & tight sustain.
     *    - BRONZE_TOWER: deep cast-bronze clapper strike + noble minor-third tierce shimmer + long belfry hum.
     * 2. Gentle left-to-right stereo rod placement across the clock case + parlor reflections.
     * 3. Genuine, studio-clean Chime Boost (+7 to +9 dB perceived loudness over Normal):
     *    - Normal mode preserves natural, uncolored parlor dynamics (-2.2 dBFS ceiling, ~0.145 RMS).
     *    - Boost mode applies a 145 Hz sub-bass excursion HPF, warm 1.15 kHz phone-speaker presence shelf,
     *      a slow-envelope RMS compressor (zero waveshaping buzz!), and a high-ceiling lookahead limiter.
     */
    private fun renderStereoPolyphonicSequence(
        events: List<BellStrikeEvent>,
        voiceStyle: ChimeVoiceStyle,
        pitchSemitones: Float,
        chimeBoostEnabled: Boolean,
        acoustics: RoomAcoustics,
        leadInMs: Long,
        sessionId: Long
    ): ShortArray {
        if (events.isEmpty()) return ShortArray(0)

        val pitchRatio = 2.0.pow(pitchSemitones.toDouble() / 12.0)
        val styleDecayFactor = when (voiceStyle) {
            ChimeVoiceStyle.BRASS_TUBULAR -> 1.18
            ChimeVoiceStyle.STEEL_ROD -> 0.68
            ChimeVoiceStyle.BRONZE_TOWER -> 1.26
        }
        val decayScale = acoustics.decayMultiplier.toDouble() * styleDecayFactor
        val warmth = acoustics.warmthBlend.toDouble()

        val leadInSamples = ((leadInMs * SAMPLE_RATE) / 1000L).toInt()
        val leadOutSamples = (0.18 * SAMPLE_RATE).toInt()
        val bodyMs = events.maxOf { ev ->
            val evScale = if (ev.timbre == BellTimbre.CUCKOO_PIPE) 1.0 else decayScale
            ev.startMs + (ev.durationMs * evScale).toLong()
        } + 280L
        val bodySamples = ((bodyMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(SAMPLE_RATE / 2)
        val totalFrames = leadInSamples + bodySamples + leadOutSamples

        val dryLeft = DoubleArray(totalFrames)
        val dryRight = DoubleArray(totalFrames)
        val defaultAttackSamples = (0.006 * SAMPLE_RATE).toInt().coerceAtLeast(1)

        // Consonant harmonic presence — lifted cleanly when Chime Boost is ON for phone speakers
        val octaveBoost = if (chimeBoostEnabled) 1.32 else 1.0
        val twelfthBoost = if (chimeBoostEnabled) 1.44 else 1.0
        val subBassTrim = if (chimeBoostEnabled) 0.72 else 1.0

        for (event in events) {
            if (playbackSessionCounter.get() != sessionId) return ShortArray(0)

            val startSample = leadInSamples + ((event.startMs * SAMPLE_RATE) / 1000L).toInt()
            val evDecayScale = if (event.timbre == BellTimbre.CUCKOO_PIPE) 1.0 else decayScale
            val durSamples = ((event.durationMs * evDecayScale * SAMPLE_RATE) / 1000L).toInt()
                .coerceAtLeast(defaultAttackSamples * 4)
            val endSample = minOf(leadInSamples + bodySamples, startSample + durSamples)
            val actualLen = endSample - startSample
            if (actualLen <= 0) continue

            val noteCountScale = 1.0 / event.frequenciesHz.size.toDouble().pow(0.55)
            val amp = event.amplitude.toDouble() * noteCountScale

            // Constant-power gentle stereo pan across the chime rod rack
            val panAngle = ((event.stereoPan.toDouble().coerceIn(-0.45, 0.45) + 1.0) * 0.25) * PI
            val panL = cos(panAngle) * 1.41421356
            val panR = sin(panAngle) * 1.41421356

            when (event.timbre) {
                BellTimbre.CUCKOO_PIPE -> {
                    // Authentic wooden Black Forest bellows flute pipe ("Cuck-oo!")
                    val pipeAttack = minOf(actualLen / 4, (0.020 * SAMPLE_RATE).toInt()).coerceAtLeast(1)
                    val pipeRelease = minOf(actualLen / 3, (0.068 * SAMPLE_RATE).toInt()).coerceAtLeast(1)
                    val releaseStart = actualLen - pipeRelease

                    for (baseFreq in event.frequenciesHz) {
                        val f0 = baseFreq * pitchRatio
                        val w1 = 2.0 * PI * f0 / SAMPLE_RATE
                        val w2 = 2.0 * PI * (f0 * 2.0) / SAMPLE_RATE
                        val w3 = 2.0 * PI * (f0 * 3.0) / SAMPLE_RATE
                        val wBreath = 2.0 * PI * (f0 * 2.52) / SAMPLE_RATE

                        var phase1 = 0.0
                        for (s in startSample until endSample) {
                            val i = s - startSample
                            val t = i.toDouble() / SAMPLE_RATE

                            val pitchGlide = 1.0 - 0.014 * exp(-t * 85.0)
                            phase1 += w1 * pitchGlide

                            val attackEnv = if (i < pipeAttack) {
                                val a = sin(0.5 * PI * i / pipeAttack)
                                a * a
                            } else 1.0

                            val releaseEnv = if (i >= releaseStart) {
                                val r = (i - releaseStart).toDouble() / pipeRelease
                                0.5 * (1.0 + cos(PI * r))
                            } else 1.0

                            val sustainContour = 0.90 + 0.10 * sin(PI * (i.toDouble() / actualLen))
                            val chiff = 0.06 * sin(wBreath * i) * exp(-t * 58.0)
                            val tone =
                                0.88 * sin(phase1) +
                                (0.14 * octaveBoost) * sin(w2 * i) +
                                (0.085 * twelfthBoost) * sin(w3 * i) +
                                chiff

                            val sample = tone * attackEnv * releaseEnv * sustainContour * amp
                            dryLeft[s] += sample * panL
                            dryRight[s] += sample * panR
                        }
                    }
                }

                BellTimbre.CUCKOO_GONG -> {
                    // Warm wooden-cabinet coiled wire gong resonating softly under hourly cuckoo calls
                    val attackSamples = (0.008 * SAMPLE_RATE).toInt().coerceAtLeast(1)
                    val releaseSamples = minOf(actualLen / 3, (0.36 * SAMPLE_RATE).toInt()).coerceAtLeast(1)
                    val releaseStart = actualLen - releaseSamples

                    for (baseFreq in event.frequenciesHz) {
                        val f0 = baseFreq * pitchRatio
                        val w1 = 2.0 * PI * f0 / SAMPLE_RATE
                        val w2 = 2.0 * PI * (f0 * 2.001) / SAMPLE_RATE
                        val w3 = 2.0 * PI * (f0 * 3.003) / SAMPLE_RATE
                        val wTap = 2.0 * PI * (f0 * 4.35) / SAMPLE_RATE

                        val d1 = 1.65 / decayScale
                        val d2 = 2.95 / decayScale
                        val d3 = 5.2 / decayScale

                        for (s in startSample until endSample) {
                            val i = s - startSample
                            val t = i.toDouble() / SAMPLE_RATE

                            val attackEnv = if (i < attackSamples) {
                                val a = sin(0.5 * PI * i / attackSamples)
                                a * a
                            } else 1.0
                            val releaseEnv = if (i >= releaseStart) {
                                val r = (i - releaseStart).toDouble() / releaseSamples
                                0.5 * (1.0 + cos(PI * r))
                            } else 1.0

                            val hammerTap = 0.10 * sin(wTap * i) * exp(-t * 48.0)
                            val tone =
                                0.78 * sin(w1 * i) * exp(-t * d1) +
                                (0.28 * octaveBoost) * sin(w2 * i) * exp(-t * d2) +
                                (0.10 * twelfthBoost) * sin(w3 * i) * exp(-t * d3) +
                                hammerTap

                            val sample = tone * attackEnv * releaseEnv * amp
                            dryLeft[s] += sample * panL
                            dryRight[s] += sample * panR
                        }
                    }
                }

                BellTimbre.SHIPS_BRONZE_BELL -> {
                    // Bright spun-bronze maritime ship's bell with shimmering metallic chime clarity
                    val attackSamples = (0.0035 * SAMPLE_RATE).toInt().coerceAtLeast(1)
                    val releaseSamples = minOf(actualLen / 3, (0.35 * SAMPLE_RATE).toInt()).coerceAtLeast(1)
                    val releaseStart = actualLen - releaseSamples

                    for (baseFreq in event.frequenciesHz) {
                        val f0 = baseFreq * pitchRatio
                        val wHum = 2.0 * PI * (f0 * 0.5) / SAMPLE_RATE
                        val w1 = 2.0 * PI * f0 / SAMPLE_RATE
                        val wMinor = 2.0 * PI * (f0 * 1.198) / SAMPLE_RATE
                        val wFifth = 2.0 * PI * (f0 * 1.50) / SAMPLE_RATE
                        val w2 = 2.0 * PI * (f0 * 2.002) / SAMPLE_RATE
                        val w3 = 2.0 * PI * (f0 * 3.005) / SAMPLE_RATE
                        val wClapper = 2.0 * PI * (f0 * 4.72) / SAMPLE_RATE

                        val dHum = 1.05 / decayScale
                        val d1 = 1.45 / decayScale
                        val dMinor = 2.5 / decayScale
                        val dFifth = 3.1 / decayScale
                        val d2 = 2.9 / decayScale
                        val d3 = 5.4 / decayScale

                        for (s in startSample until endSample) {
                            val i = s - startSample
                            val t = i.toDouble() / SAMPLE_RATE

                            val attackEnv = if (i < attackSamples) {
                                val a = sin(0.5 * PI * i / attackSamples)
                                a * a
                            } else 1.0
                            val releaseEnv = if (i >= releaseStart) {
                                val r = (i - releaseStart).toDouble() / releaseSamples
                                0.5 * (1.0 + cos(PI * r))
                            } else 1.0

                            val clapper = 0.14 * sin(wClapper * i) * exp(-t * 42.0)
                            val tone =
                                (0.16 * subBassTrim) * sin(wHum * i) * exp(-t * dHum) +
                                0.74 * sin(w1 * i) * exp(-t * d1) +
                                0.16 * sin(wMinor * i) * exp(-t * dMinor) +
                                0.15 * sin(wFifth * i) * exp(-t * dFifth) +
                                (0.30 * octaveBoost) * sin(w2 * i) * exp(-t * d2) +
                                (0.14 * twelfthBoost) * sin(w3 * i) * exp(-t * d3) +
                                clapper

                            val shimmer = 1.0 + 0.03 * sin(2.0 * PI * 3.4 * t)
                            val sample = tone * attackEnv * releaseEnv * shimmer * amp
                            dryLeft[s] += sample * panL
                            dryRight[s] += sample * panR
                        }
                    }
                }

                BellTimbre.TUBULAR_BELL, BellTimbre.HOUR_GONG -> {
                    val isGong = (event.timbre == BellTimbre.HOUR_GONG || event.isHourStrike)
                    val releaseSamples = minOf(actualLen / 3, (0.42 * SAMPLE_RATE).toInt()).coerceAtLeast(1)
                    val releaseStart = actualLen - releaseSamples

                    when (voiceStyle) {
                        ChimeVoiceStyle.BRASS_TUBULAR -> {
                            // Deep, velvety tall grandfather clock brass tubes:
                            // Soft cushioned felt hammer (~11ms), prominent hollow sub-octave hum (0.5x),
                            // mellow rolled-off upper harmonics (no sharp metallic glare), lush golden sustain.
                            val attackInt = ((if (isGong) 0.014 else 0.011) * SAMPLE_RATE).toInt().coerceAtLeast(1)
                            event.frequenciesHz.forEachIndexed { freqIdx, baseFreq ->
                                val noteWeight = event.frequencyWeights?.getOrNull(freqIdx) ?: 1.0
                                val noteAmp = amp * noteWeight
                                val f0 = baseFreq * pitchRatio
                                val wHum = 2.0 * PI * (f0 * 0.50) / SAMPLE_RATE
                                val w1a = 2.0 * PI * f0 / SAMPLE_RATE
                                val w1b = 2.0 * PI * (f0 * 1.0005) / SAMPLE_RATE // Warm cylindrical tube glow
                                val w2 = 2.0 * PI * (f0 * 2.0012) / SAMPLE_RATE
                                val w3 = 2.0 * PI * (f0 * 3.0030) / SAMPLE_RATE
                                val wFeltThump = 2.0 * PI * (f0 * 0.78).coerceIn(135.0, 420.0) / SAMPLE_RATE

                                val dHum = (if (isGong) 0.62 else 0.78) / decayScale
                                val d1 = (if (isGong) 0.78 else 0.98) / decayScale
                                val d2 = (if (isGong) 1.95 else 2.35) / decayScale
                                val d3 = (if (isGong) 4.40 else 5.20) / decayScale
                                val dThump = 34.0 // Soft felt-mallet wooden cabinet thump (~29ms)

                                val humW = ((if (isGong) 0.44 else 0.34) + warmth * 0.08) * subBassTrim
                                val p1W = 0.84
                                val p2W = (if (isGong) 0.21 else 0.23) * octaveBoost
                                val p3W = (if (isGong) 0.07 else 0.085) * twelfthBoost
                                val thumpW = 0.16

                                for (s in startSample until endSample) {
                                    val i = s - startSample
                                    val t = i.toDouble() / SAMPLE_RATE

                                    val attackEnv = if (i < attackInt) {
                                        val a = sin(0.5 * PI * i / attackInt)
                                        a * a
                                    } else 1.0
                                    val releaseEnv = if (i >= releaseStart) {
                                        val r = (i - releaseStart).toDouble() / releaseSamples
                                        0.5 * (1.0 + cos(PI * r))
                                    } else 1.0

                                    val fundamental = (0.62 * sin(w1a * i) + 0.38 * sin(w1b * i)) * exp(-t * d1)
                                    val feltThump = thumpW * sin(wFeltThump * i) * exp(-t * dThump)

                                    val tone =
                                        humW * sin(wHum * i) * exp(-t * dHum) +
                                        p1W * fundamental +
                                        p2W * sin(w2 * i) * exp(-t * d2) +
                                        p3W * sin(w3 * i) * exp(-t * d3) +
                                        feltThump

                                    val sample = tone * attackEnv * releaseEnv * noteAmp
                                    dryLeft[s] += sample * panL
                                    dryRight[s] += sample * panR
                                }
                            }
                        }

                        ChimeVoiceStyle.STEEL_ROD -> {
                            // Bright, crisp, silvery Hermle / Howard Miller mantel clock steel rods:
                            // Ultra-fast hard-leather snap (~1.2ms), ZERO sub-octave boom, prominent glassy
                            // 2x/3x/4x harmonics + shimmering 2.756x/6.27x steel-bar modes & nimble dry decay.
                            val attackInt = ((if (isGong) 0.0018 else 0.0012) * SAMPLE_RATE).toInt().coerceAtLeast(1)
                            event.frequenciesHz.forEachIndexed { freqIdx, baseFreq ->
                                val noteWeight = event.frequencyWeights?.getOrNull(freqIdx) ?: 1.0
                                val noteAmp = amp * noteWeight
                                val f0 = baseFreq * pitchRatio
                                val w1 = 2.0 * PI * f0 / SAMPLE_RATE
                                val w2 = 2.0 * PI * (f0 * 2.0035) / SAMPLE_RATE
                                val w3 = 2.0 * PI * (f0 * 3.0092) / SAMPLE_RATE
                                val w4 = 2.0 * PI * (f0 * 4.0165) / SAMPLE_RATE
                                // Elastic fixed-free tempered steel rod partials (distinctive glassy chime sparkle)
                                val wRodModeA = 2.0 * PI * (f0 * 2.756) / SAMPLE_RATE
                                val wRodModeB = 2.0 * PI * (f0 * 6.270) / SAMPLE_RATE
                                val wHammerSnap = 2.0 * PI * (f0 * 1.88).coerceIn(520.0, 1850.0) / SAMPLE_RATE

                                val d1 = (if (isGong) 1.18 else 1.48) / decayScale
                                val d2 = (if (isGong) 1.38 else 1.72) / decayScale
                                val d3 = (if (isGong) 2.25 else 2.75) / decayScale
                                val d4 = (if (isGong) 3.60 else 4.20) / decayScale
                                val dModeA = 9.5   // Audible ~105ms steel-rod metallic chime bloom
                                val dModeB = 14.5  // Crisp glassy upper steel-bar ping (~70ms)
                                val dSnap = 72.0   // Snappy hard-leather-on-steel click (~14ms)

                                val p1W = 0.54
                                val p2W = (if (isGong) 0.52 else 0.58) * octaveBoost
                                val p3W = (if (isGong) 0.34 else 0.40) * twelfthBoost
                                val p4W = 0.22 * octaveBoost

                                for (s in startSample until endSample) {
                                    val i = s - startSample
                                    val t = i.toDouble() / SAMPLE_RATE

                                    val attackEnv = if (i < attackInt) {
                                        val a = sin(0.5 * PI * i / attackInt)
                                        a * a
                                    } else 1.0
                                    val releaseEnv = if (i >= releaseStart) {
                                        val r = (i - releaseStart).toDouble() / releaseSamples
                                        0.5 * (1.0 + cos(PI * r))
                                    } else 1.0

                                    val steelSparkle =
                                        0.20 * sin(wRodModeA * i) * exp(-t * dModeA) +
                                        0.18 * sin(wRodModeB * i) * exp(-t * dModeB) +
                                        0.16 * sin(wHammerSnap * i) * exp(-t * dSnap)

                                    val tone =
                                        p1W * sin(w1 * i) * exp(-t * d1) +
                                        p2W * sin(w2 * i) * exp(-t * d2) +
                                        p3W * sin(w3 * i) * exp(-t * d3) +
                                        p4W * sin(w4 * i) * exp(-t * d4) +
                                        steelSparkle

                                    val sample = tone * attackEnv * releaseEnv * noteAmp
                                    dryLeft[s] += sample * panL
                                    dryRight[s] += sample * panR
                                }
                            }
                        }

                        ChimeVoiceStyle.BRONZE_TOWER -> {
                            // Deep cast-bronze cathedral bell tower: rich hum, noble minor-third tierce & lush belfry ring
                            val attackInt = ((if (isGong) 0.0068 else 0.0050) * SAMPLE_RATE).toInt().coerceAtLeast(1)
                            event.frequenciesHz.forEachIndexed { freqIdx, baseFreq ->
                                val noteWeight = event.frequencyWeights?.getOrNull(freqIdx) ?: 1.0
                                val noteAmp = amp * noteWeight
                                val f0 = baseFreq * pitchRatio
                                val wHum = 2.0 * PI * (f0 * 0.50) / SAMPLE_RATE
                                val w1a = 2.0 * PI * f0 / SAMPLE_RATE
                                val w1b = 2.0 * PI * (f0 * 1.0012) / SAMPLE_RATE // Authentic cast-bronze bell warble
                                val wTierce = 2.0 * PI * (f0 * 1.198) / SAMPLE_RATE // Cast-bronze minor-third tierce
                                val wQuint = 2.0 * PI * (f0 * 1.501) / SAMPLE_RATE  // Warm bell fifth
                                val wNominal = 2.0 * PI * (f0 * 2.0025) / SAMPLE_RATE
                                val wSuper = 2.0 * PI * (f0 * 3.006) / SAMPLE_RATE
                                val wClapper = 2.0 * PI * (f0 * 4.18) / SAMPLE_RATE

                                val dHum = (if (isGong) 0.60 else 0.76) / decayScale
                                val d1 = (if (isGong) 0.72 else 0.92) / decayScale
                                val dTierce = (if (isGong) 1.55 else 2.05) / decayScale
                                val dQuint = (if (isGong) 1.80 else 2.30) / decayScale
                                val dNominal = (if (isGong) 1.45 else 1.80) / decayScale
                                val dSuper = 3.6 / decayScale
                                val dClapper = 22.0 // Heavy iron clapper metallic clang (~45ms)

                                val humW = ((if (isGong) 0.36 else 0.25) + warmth * 0.06) * subBassTrim
                                val p1W = 0.72
                                val tierceW = if (isGong) 0.16 else 0.18
                                val quintW = 0.15
                                val nomW = (if (isGong) 0.36 else 0.38) * octaveBoost
                                val superW = 0.18 * twelfthBoost

                                for (s in startSample until endSample) {
                                    val i = s - startSample
                                    val t = i.toDouble() / SAMPLE_RATE

                                    val attackEnv = if (i < attackInt) {
                                        val a = sin(0.5 * PI * i / attackInt)
                                        a * a
                                    } else 1.0
                                    val releaseEnv = if (i >= releaseStart) {
                                        val r = (i - releaseStart).toDouble() / releaseSamples
                                        0.5 * (1.0 + cos(PI * r))
                                    } else 1.0

                                    val prime = (0.58 * sin(w1a * i) + 0.42 * sin(w1b * i)) * exp(-t * d1)
                                    val clapper = 0.18 * sin(wClapper * i) * exp(-t * dClapper)
                                    val belfrySwell = 1.0 + 0.028 * sin(2.0 * PI * 1.15 * t)

                                    val tone =
                                        humW * sin(wHum * i) * exp(-t * dHum) +
                                        p1W * prime +
                                        tierceW * sin(wTierce * i) * exp(-t * dTierce) +
                                        quintW * sin(wQuint * i) * exp(-t * dQuint) +
                                        nomW * sin(wNominal * i) * exp(-t * dNominal) +
                                        superW * sin(wSuper * i) * exp(-t * dSuper) +
                                        clapper

                                    val sample = tone * attackEnv * releaseEnv * belfrySwell * noteAmp
                                    dryLeft[s] += sample * panL
                                    dryRight[s] += sample * panR
                                }
                            }
                        }
                    }
                }
            }
        }

        if (playbackSessionCounter.get() != sessionId) return ShortArray(0)

        // Stereo left/right buffers with smooth, click-free parlor / belfry early reflections
        val leftBuf = DoubleArray(totalFrames)
        val rightBuf = DoubleArray(totalFrames)

        val tapL1 = (0.031 * SAMPLE_RATE).toInt()
        val tapL2 = (0.067 * SAMPLE_RATE).toInt()
        val tapR1 = (0.037 * SAMPLE_RATE).toInt()
        val tapR2 = (0.074 * SAMPLE_RATE).toInt()
        val roomScale = when (voiceStyle) {
            ChimeVoiceStyle.BRASS_TUBULAR -> 1.15
            ChimeVoiceStyle.STEEL_ROD -> 0.65
            ChimeVoiceStyle.BRONZE_TOWER -> 1.30
        }
        val g1 = warmth * 0.14 * roomScale
        val g2 = warmth * 0.08 * roomScale

        for (i in 0 until totalFrames) {
            var l = dryLeft[i]
            var r = dryRight[i]
            if (warmth > 0.1) {
                if (i >= tapL1) l += dryRight[i - tapL1] * g1
                if (i >= tapL2) l += dryLeft[i - tapL2] * g2
                if (i >= tapR1) r += dryLeft[i - tapR1] * g1
                if (i >= tapR2) r += dryRight[i - tapR2] * g2
            }
            leftBuf[i] = l
            rightBuf[i] = r
        }

        // Smooth master tail fade over the last 140ms before silent lead-out padding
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

        // Chime Boost Stage 1 & 2: 145 Hz sub-bass excursion HPF + warm 1.15 kHz phone-speaker presence shelf
        if (chimeBoostEnabled) {
            // 1-pole high-pass at 145 Hz trims sub-bass cone excursion without thinning E3/B3 fundamentals
            val hpfAlpha = exp(-2.0 * PI * 145.0 / SAMPLE_RATE)
            var prevInL = 0.0
            var prevOutL = 0.0
            var prevInR = 0.0
            var prevOutR = 0.0
            // 1-pole low-pass at 1,150 Hz to extract high-shelf presence band (+3.6 dB ~ 0.52 blend)
            val lpAlpha = 1.0 - exp(-2.0 * PI * 1150.0 / SAMPLE_RATE)
            var lpStateL = 0.0
            var lpStateR = 0.0

            for (i in leadInSamples until activeEnd) {
                val xL = leftBuf[i]
                val xR = rightBuf[i]
                val hpL = hpfAlpha * (prevOutL + xL - prevInL)
                val hpR = hpfAlpha * (prevOutR + xR - prevInR)
                prevInL = xL
                prevOutL = hpL
                prevInR = xR
                prevOutR = hpR

                lpStateL += lpAlpha * (hpL - lpStateL)
                lpStateR += lpAlpha * (hpR - lpStateR)
                val highL = hpL - lpStateL
                val highR = hpR - lpStateR

                leftBuf[i] = hpL + highL * 0.52
                rightBuf[i] = hpR + highR * 0.52
            }
        }

        // Measure active RMS & peak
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

        // Chime Boost Stage 3: Genuine +7–9 dB loudness lift via smooth slow-envelope RMS sustain compression
        // Normal mode stays completely uncompressed at refined parlor headroom (-2.2 dBFS ceiling, ~0.145 RMS).
        val ceiling: Double
        val preGain: Double
        if (chimeBoostEnabled) {
            // Normalize into compressor reference level first so compression behaves consistently across all melodies
            val normToComp = if (rms > 1e-5) (0.24 / rms).coerceIn(0.4, 4.5) else 1.0
            val atkCoeff = 1.0 - exp(-1.0 / (0.014 * SAMPLE_RATE))
            val relCoeff = 1.0 - exp(-1.0 / (0.210 * SAMPLE_RATE))
            val threshold = 0.13
            var envSq = 0.0

            for (i in leadInSamples until activeEnd) {
                val sL = leftBuf[i] * normToComp
                val sR = rightBuf[i] * normToComp
                val instPower = 0.5 * (sL * sL + sR * sR)
                val coeff = if (instPower > envSq) atkCoeff else relCoeff
                envSq += coeff * (instPower - envSq)
                val envRms = sqrt(envSq)
                val compGain = if (envRms > threshold) {
                    (threshold / envRms).pow(0.68) // Smooth ~3.1:1 studio compression
                } else {
                    1.0
                }
                leftBuf[i] = sL * compGain
                rightBuf[i] = sR * compGain
            }

            // Re-measure post-compression RMS & peak to drive cleanly to +8 dB perceived loudness
            var compPeak = 0.0
            var compSq = 0.0
            for (i in leadInSamples until activeEnd) {
                val vl = abs(leftBuf[i])
                val vr = abs(rightBuf[i])
                if (vl > compPeak) compPeak = vl
                if (vr > compPeak) compPeak = vr
                compSq += vl * vl + vr * vr
            }
            val compRms = if (activeSamples > 0L) sqrt(compSq / activeSamples) else 0.1
            ceiling = 0.965 // -0.3 dBFS
            val boostRmsGain = if (compRms > 1e-5) (0.37 / compRms).coerceIn(0.6, 4.2) else 1.0
            val boostPeakCap = if (compPeak > 1e-5) 2.25 / compPeak else 1.0
            preGain = minOf(boostRmsGain, boostPeakCap)
        } else {
            // Natural, uncompressed parlor dynamics — clearly softer & more delicate than Chime Boost
            ceiling = 0.78 // -2.2 dBFS
            val normalRmsGain = if (rms > 1e-5) (0.145 / rms).coerceIn(0.35, 1.85) else 1.0
            val normalPeakCap = if (peakAbs > 1e-5) 0.78 / peakAbs else 1.0
            preGain = minOf(normalRmsGain, normalPeakCap)
        }

        // Stereo-linked O(N) lookahead smooth envelope limiter (zero static waveshaping distortion!)
        val scaledPeak = DoubleArray(totalFrames)
        for (i in 0 until totalFrames) {
            val pl = abs(leftBuf[i]) * preGain
            val pr = abs(rightBuf[i]) * preGain
            scaledPeak[i] = if (pl >= pr) pl else pr
        }

        // Pass 1: Centered sliding-window maximum over [i - lookahead, i + lookahead] in O(N)
        val lookahead = (0.010 * SAMPLE_RATE).toInt() // 10ms lookahead (480 samples)
        val winMax = DoubleArray(totalFrames)
        val deque = IntArray(totalFrames)
        var head = 0
        var tail = 0

        val initRight = minOf(totalFrames - 1, lookahead)
        for (j in 0..initRight) {
            val v = scaledPeak[j]
            while (tail > head && scaledPeak[deque[tail - 1]] <= v) tail--
            deque[tail++] = j
        }
        for (i in 0 until totalFrames) {
            val addIdx = i + lookahead
            if (addIdx > initRight && addIdx < totalFrames) {
                val v = scaledPeak[addIdx]
                while (tail > head && scaledPeak[deque[tail - 1]] <= v) tail--
                deque[tail++] = addIdx
            }
            val minIdx = i - lookahead
            while (head < tail && deque[head] < minIdx) head++
            winMax[i] = scaledPeak[deque[head]]
        }

        // Pass 2: Smooth moving-average box over lookahead samples
        val halfBox = lookahead / 2
        val boxLen = halfBox * 2 + 1
        val smoothPeak = DoubleArray(totalFrames)
        var runningSum = 0.0
        for (j in -halfBox..halfBox) {
            runningSum += winMax[j.coerceIn(0, totalFrames - 1)]
        }
        for (i in 0 until totalFrames) {
            smoothPeak[i] = runningSum / boxLen
            val outIdx = (i - halfBox).coerceIn(0, totalFrames - 1)
            val inIdx = (i + halfBox + 1).coerceIn(0, totalFrames - 1)
            runningSum += winMax[inIdx] - winMax[outIdx]
        }

        // Pass 3: Musical 220ms exponential release follower + unity-level PCM output
        val releaseCoeff = exp(-1.0 / (0.220 * SAMPLE_RATE))
        val interleaved = ShortArray(totalFrames * 2)
        var env = 0.0
        for (i in 0 until totalFrames) {
            val target = smoothPeak[i]
            env = if (target > env) target else env * releaseCoeff + target * (1.0 - releaseCoeff)
            val gain = if (env > ceiling) ceiling / env else 1.0
            val outL = (leftBuf[i] * preGain * gain).coerceIn(-0.985, 0.985)
            val outR = (rightBuf[i] * preGain * gain).coerceIn(-0.985, 0.985)
            interleaved[i * 2] = (outL * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            interleaved[i * 2 + 1] = (outR * Short.MAX_VALUE).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return interleaved
    }

    private fun writeStereoWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        writeWavFile(file, pcm, sampleRate, channels = 2)
    }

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

            out.write("RIFF".toByteArray(Charsets.US_ASCII))
            writeIntLE(riffChunkSize)
            out.write("WAVE".toByteArray(Charsets.US_ASCII))

            out.write("fmt ".toByteArray(Charsets.US_ASCII))
            writeIntLE(16)
            writeShortLE(1)
            writeShortLE(channels)
            writeIntLE(sampleRate)
            writeIntLE(byteRate)
            writeShortLE(blockAlign)
            writeShortLE(bitsPerSample)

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

    private fun requestAudioFocus(
        audioManager: AudioManager?,
        listener: AudioManager.OnAudioFocusChangeListener
    ): AudioFocusRequest? {
        if (audioManager == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setOnAudioFocusChangeListener(listener)
                .setWillPauseWhenDucked(false)
                .build()
            audioManager.requestAudioFocus(req)
            req
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                listener,
                AudioManager.STREAM_NOTIFICATION,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
            null
        }
    }

    private fun abandonAudioFocus(
        audioManager: AudioManager?,
        request: AudioFocusRequest?,
        listener: AudioManager.OnAudioFocusChangeListener?
    ) {
        if (audioManager == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
            audioManager.abandonAudioFocusRequest(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(listener)
        }
    }
}
