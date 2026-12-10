package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.CallStateMonitor
import com.example.audio.ChimeAudioEngine
import com.example.background.ChimeAlarmScheduler
import com.example.background.ChimeQuickSettingsTileService
import com.example.data.ClockPreferencesRepository
import com.example.data.GitHubUpdateChecker
import com.example.data.GitHubUpdateState
import com.example.model.AppFontStyle
import com.example.model.AppTheme
import com.example.model.ChimeQuarter
import com.example.model.ChimeVoiceStyle
import com.example.model.ClockMelody
import com.example.model.ClockSettings
import com.example.model.MusicalKeyMath
import com.example.model.NextChimeInfo
import com.example.model.NightstandOrientation
import com.example.model.NightstandStyle
import com.example.model.PlaybackState
import com.example.model.RoomAcoustics
import com.example.model.ScheduleMath
import com.example.model.TickTockStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

data class ClockUiState(
    val settings: ClockSettings = ClockSettings(),
    val playback: PlaybackState = PlaybackState(),
    val currentTimeMillis: Long = System.currentTimeMillis(),
    val nextChime: NextChimeInfo? = null,
    val isQuietNow: Boolean = false,
    val isNightstandMode: Boolean = false,
    val isAppForeground: Boolean = true,
    val isCallActive: Boolean = false,
    val exactAlarmGranted: Boolean = true,
    val notificationPermissionGranted: Boolean = true,
    val isDeviceNotificationMuted: Boolean = false,
    val githubUpdate: GitHubUpdateState = GitHubUpdateState.Idle,
    val lastUpdateCheckMillis: Long? = null
)

class ClockViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = ClockPreferencesRepository(appContext)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val currentTimeMillis = MutableStateFlow(System.currentTimeMillis())
    private val isNightstandMode = MutableStateFlow(false)
    private val isForegroundFlow = MutableStateFlow(true)
    private val isCallActiveFlow = MutableStateFlow(CallStateMonitor.isCallActive(appContext))
    private val exactAlarmGranted = MutableStateFlow(ChimeAlarmScheduler.canScheduleExactAlarms(appContext))
    private val notificationGranted = MutableStateFlow(checkNotificationPermission())
    private val deviceNotifMuted = MutableStateFlow(checkDeviceNotificationMuted())
    private val githubUpdateFlow = MutableStateFlow<GitHubUpdateState>(GitHubUpdateState.Idle)
    private val lastUpdateCheckMillisFlow = MutableStateFlow<Long?>(null)

    private var clockLoopJob: Job? = null
    private var updateCheckJob: Job? = null
    private var unregisterCallModeListener: (() -> Unit)? = null
    private var lastTickSecond = -1L

    // Minute-level memoization so ScheduleMath doesn't scan 680 quarters on every second tick
    private var cachedScheduleMinute: Long = -1L
    private var cachedScheduleSettings: ClockSettings? = null
    private var cachedNextChime: NextChimeInfo? = null
    private var cachedIsQuietNow: Boolean = false

    private data class SystemFlags(
        val exact: Boolean,
        val notif: Boolean,
        val muted: Boolean,
        val foreground: Boolean,
        val callActive: Boolean,
        val githubUpdate: GitHubUpdateState,
        val lastUpdateCheckMillis: Long?
    )

    private val systemFlagsFlow = combine(
        combine(exactAlarmGranted, notificationGranted, deviceNotifMuted) { exact, notif, muted ->
            Triple(exact, notif, muted)
        },
        combine(isForegroundFlow, isCallActiveFlow, githubUpdateFlow, lastUpdateCheckMillisFlow) { fg, call, update, checkedAt ->
            Pair(Pair(fg, call), Pair(update, checkedAt))
        }
    ) { perms, runtime ->
        SystemFlags(
            exact = perms.first,
            notif = perms.second,
            muted = perms.third,
            foreground = runtime.first.first,
            callActive = runtime.first.second,
            githubUpdate = runtime.second.first,
            lastUpdateCheckMillis = runtime.second.second
        )
    }

    val uiState: StateFlow<ClockUiState> = combine(
        repository.settingsFlow,
        ChimeAudioEngine.playbackState,
        currentTimeMillis,
        isNightstandMode,
        systemFlagsFlow
    ) { settings, playback, nowMs, nightstand, sys ->
        val epochMinute = nowMs / 60_000L
        if (epochMinute != cachedScheduleMinute || settings != cachedScheduleSettings) {
            val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
            cachedNextChime = ScheduleMath.computeNextActiveChime(settings, cal)
            cachedIsQuietNow = ScheduleMath.isQuietAt(settings, cal)
            cachedScheduleMinute = epochMinute
            cachedScheduleSettings = settings
        }
        ClockUiState(
            settings = settings,
            playback = playback,
            currentTimeMillis = nowMs,
            nextChime = cachedNextChime,
            isQuietNow = cachedIsQuietNow,
            isNightstandMode = nightstand,
            isAppForeground = sys.foreground,
            isCallActive = sys.callActive,
            exactAlarmGranted = sys.exact,
            notificationPermissionGranted = sys.notif,
            isDeviceNotificationMuted = sys.muted,
            githubUpdate = sys.githubUpdate,
            lastUpdateCheckMillis = sys.lastUpdateCheckMillis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ClockUiState(
            isCallActive = CallStateMonitor.isCallActive(appContext),
            exactAlarmGranted = ChimeAlarmScheduler.canScheduleExactAlarms(appContext),
            notificationPermissionGranted = checkNotificationPermission(),
            isDeviceNotificationMuted = checkDeviceNotificationMuted()
        )
    )

    init {
        viewModelScope.launch {
            val initial = repository.getCurrentSettings()
            ChimeAlarmScheduler.syncSchedule(appContext, initial)
            ChimeQuickSettingsTileService.requestTileUpdate(appContext)
        }
        attachForegroundCallListener()
        startAdaptiveClockLoop()
        checkForGitHubUpdates(force = false)
    }

    /**
     * Battery-optimized adaptive clock loop:
     * - Completely halted (0 Hz) whenever the app is paused / backgrounded (AlarmManager handles background chimes).
     * - Ultra-low-power 1/min wakeup in Nightstand Mode when seconds & nightstand tick-tock are off.
     * - Clean 1 Hz boundary-aligned wakeup on the live Clock screen or when seconds/tick-tock are active.
     */
    private fun startAdaptiveClockLoop() {
        clockLoopJob?.cancel()
        clockLoopJob = viewModelScope.launch {
            while (isActive && isForegroundFlow.value) {
                val nowMs = System.currentTimeMillis()
                currentTimeMillis.value = nowMs

                val nowSec = nowMs / 1000L
                if (nowSec != lastTickSecond) {
                    lastTickSecond = nowSec
                    onClockStep(nowMs, nowSec)
                }

                val state = uiState.value
                val settings = state.settings
                val needsSecondPrecision = if (state.isNightstandMode) {
                    settings.nightstandShowSeconds ||
                        (settings.tickTockEnabled && settings.tickTockInNightstand && !settings.quickMuted)
                } else {
                    true
                }

                val sleepMs = if (needsSecondPrecision) {
                    val rem = 1_000L - (System.currentTimeMillis() % 1_000L)
                    rem.coerceIn(50L, 1_000L)
                } else {
                    val rem = 60_000L - (System.currentTimeMillis() % 60_000L)
                    rem.coerceIn(250L, 60_000L)
                }
                delay(sleepMs)
            }
        }
    }

    private suspend fun onClockStep(nowMs: Long, nowSec: Long) {
        if (!isForegroundFlow.value) return
        val state = uiState.value
        val settings = state.settings
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val second = cal.get(Calendar.SECOND)
        val minute = cal.get(Calendar.MINUTE)

        // Sync active-call state on every foreground step (covers API < 31 alongside API 31+ mode listener)
        val callActive = CallStateMonitor.isCallActive(appContext)
        if (isCallActiveFlow.value != callActive) {
            isCallActiveFlow.value = callActive
            if (callActive) {
                ChimeAudioEngine.stopChime()
            }
        }

        // Check device notification mute periodically (once every 5s or on minute mark) instead of 10x/sec
        if (second % 5 == 0) {
            deviceNotifMuted.value = checkDeviceNotificationMuted()
        }

        // 1. Live foreground quarter-hour chime trigger (deduped via DataStore epochMinute)
        if (second in 0..3 && !callActive) {
            val quarter = ChimeQuarter.fromMinute(minute)
            if (quarter != null && ScheduleMath.shouldChimeAt(settings, cal)) {
                val epochMinute = nowMs / 60_000L
                if (repository.claimQuarterEpochMinute(epochMinute)) {
                    val h24 = cal.get(Calendar.HOUR_OF_DAY)
                    val h12 = when {
                        h24 == 0 -> 12
                        h24 > 12 -> h24 - 12
                        else -> h24
                    }
                    ChimeAudioEngine.playChimeAsync(
                        context = appContext,
                        settings = settings,
                        quarter = quarter,
                        hour12 = h12
                    )
                    ChimeAlarmScheduler.syncSchedule(appContext, settings)
                }
            }
        }

        // 2. Optional foreground mechanical tick-tock via lightweight SoundPool (silenced during active calls)
        val shouldTick = if (callActive) {
            false
        } else if (state.isNightstandMode) {
            settings.tickTockEnabled &&
                settings.tickTockInNightstand &&
                !settings.quickMuted &&
                !ChimeAudioEngine.isPlayingChime()
        } else {
            settings.tickTockEnabled &&
                !settings.quickMuted &&
                !state.isQuietNow &&
                !ChimeAudioEngine.isPlayingChime()
        }

        if (shouldTick) {
            ChimeAudioEngine.playTickTockStep(
                context = appContext,
                style = settings.tickTockStyle,
                isTick = (nowSec % 2L == 0L),
                volume = settings.tickTockVolume
            )
        }
    }

    private fun attachForegroundCallListener() {
        unregisterCallModeListener?.invoke()
        val nowActive = CallStateMonitor.isCallActive(appContext)
        isCallActiveFlow.value = nowActive
        if (nowActive) ChimeAudioEngine.stopChime()
        unregisterCallModeListener = CallStateMonitor.registerModeListener(appContext) { active ->
            isCallActiveFlow.value = active
            if (active) {
                ChimeAudioEngine.stopChime()
            }
        }
    }

    fun checkForGitHubUpdates(force: Boolean = true) {
        val currentState = githubUpdateFlow.value
        if (currentState is GitHubUpdateState.Checking) return
        if (!force) {
            val lastChecked = lastUpdateCheckMillisFlow.value
            val isFreshSuccess = (currentState is GitHubUpdateState.UpdateAvailable ||
                currentState is GitHubUpdateState.UpToDate) &&
                lastChecked != null &&
                (System.currentTimeMillis() - lastChecked) < UPDATE_CHECK_FRESHNESS_MS
            if (isFreshSuccess) return
        }
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            githubUpdateFlow.value = GitHubUpdateState.Checking
            val result = GitHubUpdateChecker.fetchLatestRelease()
            githubUpdateFlow.value = result
            lastUpdateCheckMillisFlow.value = System.currentTimeMillis()
        }
    }

    fun onForegroundChanged(foreground: Boolean) {
        isForegroundFlow.value = foreground
        if (foreground) {
            refreshPermissions()
            attachForegroundCallListener()
            startAdaptiveClockLoop()
        } else {
            // Stop foreground loop, call listener & release SoundPool immediately to eliminate background battery drain
            unregisterCallModeListener?.invoke()
            unregisterCallModeListener = null
            clockLoopJob?.cancel()
            clockLoopJob = null
            ChimeAudioEngine.releaseTickPool()
        }
    }

    fun refreshPermissions() {
        exactAlarmGranted.value = ChimeAlarmScheduler.canScheduleExactAlarms(appContext)
        notificationGranted.value = checkNotificationPermission()
        deviceNotifMuted.value = checkDeviceNotificationMuted()
        viewModelScope.launch {
            ChimeAlarmScheduler.syncSchedule(appContext, repository.getCurrentSettings())
        }
    }

    fun setNightstandMode(enabled: Boolean) {
        isNightstandMode.value = enabled
        if (isForegroundFlow.value) {
            // Restart loop immediately so cadence switches cleanly between 1 Hz and 1/min
            startAdaptiveClockLoop()
        }
    }

    // -------------------------------------------------------------------------
    // Audio Previews
    // -------------------------------------------------------------------------

    fun previewCurrentQuarterOrStop() {
        if (ChimeAudioEngine.isPlayingChime()) {
            ChimeAudioEngine.stopChime()
            return
        }
        val settings = uiState.value.settings
        val cal = Calendar.getInstance()
        val minute = cal.get(Calendar.MINUTE)
        val quarter = when {
            minute < 15 -> ChimeQuarter.ON_THE_HOUR
            minute < 30 -> ChimeQuarter.QUARTER_PAST
            minute < 45 -> ChimeQuarter.HALF_PAST
            else -> ChimeQuarter.QUARTER_TO
        }
        val h24 = cal.get(Calendar.HOUR_OF_DAY)
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        ChimeAudioEngine.playChimeAsync(
            context = appContext,
            settings = settings,
            quarter = quarter,
            hour12 = h12,
            includeMelody = true,
            includeHourStrikes = (quarter == ChimeQuarter.ON_THE_HOUR && settings.playHourStrikes)
        )
    }

    fun previewQuarter(quarter: ChimeQuarter, strikeCount: Int = 4) {
        val settings = uiState.value.settings
        ChimeAudioEngine.playChimeAsync(
            context = appContext,
            settings = settings,
            quarter = quarter,
            hour12 = strikeCount,
            includeMelody = true,
            includeHourStrikes = (quarter == ChimeQuarter.ON_THE_HOUR && settings.playHourStrikes)
        )
    }

    fun stopPreview() {
        ChimeAudioEngine.stopChime()
    }

    fun playTuningReference() {
        val settings = uiState.value.settings
        val keyLabel = MusicalKeyMath.formatKeyLabel(settings.selectedMelody, settings.pitchSemitones)
        ChimeAudioEngine.playReferenceTone(appContext, settings, label = keyLabel)
    }

    fun strikeSingleRod(rodIndex: Int) {
        val settings = uiState.value.settings
        val rods = MusicalKeyMath.rodsForMelody(settings.selectedMelody)
        val notes = MusicalKeyMath.transposedNoteLabels(settings.selectedMelody, settings.pitchSemitones)
        val safeIdx = rodIndex.coerceIn(0, (rods.size - 1).coerceAtLeast(0))
        val noteName = notes.getOrElse(safeIdx) { "" }
        val badge = rods.getOrNull(safeIdx)?.badgeLabel
        val displayNote = if (badge != null) "Bell $badge ($noteName)" else noteName
        ChimeAudioEngine.playSingleRodAsync(
            context = appContext,
            settings = settings,
            rodIndex = safeIdx,
            noteLabel = displayNote
        )
    }

    // -------------------------------------------------------------------------
    // Settings Mutations (Persist -> Sync AlarmManager & Quick Settings Tile)
    // -------------------------------------------------------------------------

    fun selectMelody(melody: ClockMelody, audition: Boolean = true) {
        val updatedPreview = uiState.value.settings.copy(selectedMelody = melody)
        mutateSettings(reschedule = false, syncTile = true) {
            it.copy(selectedMelody = melody)
        }
        if (audition) {
            // Full hour preview with 4 o'clock chimes across all styles
            ChimeAudioEngine.playChimeAsync(
                context = appContext,
                settings = updatedPreview,
                quarter = ChimeQuarter.ON_THE_HOUR,
                hour12 = 4,
                includeMelody = true,
                includeHourStrikes = true
            )
        }
    }

    fun selectChimeVoiceStyle(voiceStyle: ChimeVoiceStyle, audition: Boolean = true) {
        val updatedPreview = uiState.value.settings.copy(chimeVoiceStyle = voiceStyle)
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(chimeVoiceStyle = voiceStyle)
        }
        if (audition) {
            // Full hour preview with 4 o'clock chimes so both phrases and hour strikes are heard
            ChimeAudioEngine.playChimeAsync(
                context = appContext,
                settings = updatedPreview,
                quarter = ChimeQuarter.ON_THE_HOUR,
                hour12 = 4,
                includeMelody = true,
                includeHourStrikes = true
            )
        }
    }

    fun setPitchSemitones(semitones: Float) {
        // Snap cleanly to whole semitones across all 12 musical keys (C through B)
        val snapped = semitones.roundToInt().toFloat().coerceIn(-6f, 6f)
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(pitchSemitones = snapped)
        }
    }

    fun setChimeTempo(tempo: Float) {
        val snapped = (kotlin.math.round(tempo * 20f) / 20f).coerceIn(0.7f, 1.35f)
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(chimeTempo = snapped)
        }
    }

    fun previewTempoChange() {
        val current = uiState.value.settings
        ChimeAudioEngine.playChimeAsync(
            context = appContext,
            settings = current,
            quarter = ChimeQuarter.QUARTER_PAST,
            hour12 = 4,
            includeMelody = true,
            includeHourStrikes = false
        )
    }

    /**
     * Adjusts the playing chime's volume immediately while the user drags the slider (zero disk I/O).
     */
    fun previewLiveVolume(volume: Float) {
        ChimeAudioEngine.updateLiveChimeVolume(volume.coerceIn(0.1f, 1f))
    }

    /**
     * Persists the final chime volume and plays a short reference tone on release if no chime is currently ringing.
     */
    fun commitVolume(volume: Float, previewIfIdle: Boolean = true) {
        val clamped = volume.coerceIn(0.1f, 1f)
        ChimeAudioEngine.updateLiveChimeVolume(clamped)
        val updatedPreview = uiState.value.settings.copy(volume = clamped)
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(volume = clamped)
        }
        if (previewIfIdle && !ChimeAudioEngine.isPlayingChime()) {
            ChimeAudioEngine.playReferenceTone(
                context = appContext,
                settings = updatedPreview,
                label = "Volume preview · ${(clamped * 100).toInt()}%"
            )
        }
    }

    fun setChimeBoostEnabled(enabled: Boolean) {
        val updatedPreview = uiState.value.settings.copy(chimeBoostEnabled = enabled)
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(chimeBoostEnabled = enabled)
        }
        // Play a crisp 1st-quarter phrase so the +8 dB Boost loudness & clarity lift is unmistakable
        ChimeAudioEngine.playChimeAsync(
            context = appContext,
            settings = updatedPreview,
            quarter = ChimeQuarter.QUARTER_PAST,
            hour12 = 4,
            includeMelody = true,
            includeHourStrikes = false
        )
    }

    fun setAcoustics(acoustics: RoomAcoustics) {
        val updatedPreview = uiState.value.settings.copy(acoustics = acoustics)
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(acoustics = acoustics)
        }
        ChimeAudioEngine.playReferenceTone(appContext, updatedPreview)
    }

    fun setTickTockEnabled(enabled: Boolean) {
        if (!enabled) ChimeAudioEngine.releaseTickPool()
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(tickTockEnabled = enabled)
        }
        if (isNightstandMode.value && isForegroundFlow.value) {
            startAdaptiveClockLoop()
        }
    }

    fun selectTickTockStyle(style: TickTockStyle) {
        val volume = uiState.value.settings.tickTockVolume
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(tickTockStyle = style)
        }
        ChimeAudioEngine.previewTickTockStyle(context = appContext, style = style, volume = volume)
    }

    fun setTickTockVolume(volume: Float) {
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(tickTockVolume = volume.coerceIn(0.1f, 1f))
        }
    }

    fun setTickTockInNightstand(enabled: Boolean) {
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(tickTockInNightstand = enabled)
        }
        if (isNightstandMode.value && isForegroundFlow.value) {
            startAdaptiveClockLoop()
        }
    }

    fun setNightstandTickTockActive(enabled: Boolean) {
        if (!enabled) ChimeAudioEngine.releaseTickPool()
        mutateSettings(reschedule = false, syncTile = false) { current ->
            if (enabled) {
                current.copy(tickTockEnabled = true, tickTockInNightstand = true)
            } else {
                current.copy(tickTockInNightstand = false)
            }
        }
        if (isForegroundFlow.value) {
            startAdaptiveClockLoop()
        }
    }

    fun setPlayQuarterChimes(enabled: Boolean) =
        mutateSettings(reschedule = true, syncTile = false) { it.copy(playQuarterChimes = enabled) }

    fun setPlayHalfHourChime(enabled: Boolean) =
        mutateSettings(reschedule = true, syncTile = false) { it.copy(playHalfHourChime = enabled) }

    fun setPlayHourMelody(enabled: Boolean) =
        mutateSettings(reschedule = true, syncTile = false) { it.copy(playHourMelody = enabled) }

    fun setPlayHourStrikes(enabled: Boolean) =
        mutateSettings(reschedule = true, syncTile = false) { it.copy(playHourStrikes = enabled) }

    fun setChimesEnabled(enabled: Boolean) {
        if (!enabled) ChimeAudioEngine.stopChime()
        mutateSettings(reschedule = true, syncTile = true) { it.copy(chimesEnabled = enabled) }
    }

    fun toggleQuickMute() {
        val nextMuted = !uiState.value.settings.quickMuted
        if (nextMuted) ChimeAudioEngine.stopChime()
        // Reschedule = true ensures alarms are cancelled while muted (0 wakeups) and restored on unmute
        mutateSettings(reschedule = true, syncTile = true) { it.copy(quickMuted = nextMuted) }
    }

    fun setSilentScheduleEnabled(enabled: Boolean) =
        mutateSettings(reschedule = true, syncTile = true) { it.copy(silentScheduleEnabled = enabled) }

    fun setSilentStartMinutes(minutes: Int) =
        mutateSettings(reschedule = true, syncTile = true) { it.copy(silentStartMinutes = minutes) }

    fun setSilentEndMinutes(minutes: Int) =
        mutateSettings(reschedule = true, syncTile = true) { it.copy(silentEndMinutes = minutes) }

    fun toggleSilentDay(dayOfWeek: Int) {
        mutateSettings(reschedule = true, syncTile = true) { current ->
            val updatedDays = if (dayOfWeek in current.silentDaysOfWeek) {
                current.silentDaysOfWeek - dayOfWeek
            } else {
                current.silentDaysOfWeek + dayOfWeek
            }
            current.copy(silentDaysOfWeek = updatedDays)
        }
    }

    fun setNightstandStyle(style: NightstandStyle) =
        mutateSettings(reschedule = false, syncTile = false) { it.copy(nightstandStyle = style) }

    fun setNightstandOrientation(orientation: NightstandOrientation) =
        mutateSettings(reschedule = false, syncTile = false) { it.copy(nightstandOrientation = orientation) }

    fun setNightstandBrightness(brightness: Float) =
        mutateSettings(reschedule = false, syncTile = false) {
            it.copy(nightstandBrightness = brightness.coerceIn(0.05f, 1f))
        }

    fun setNightstandShowSeconds(show: Boolean) {
        mutateSettings(reschedule = false, syncTile = false) { it.copy(nightstandShowSeconds = show) }
        if (isNightstandMode.value && isForegroundFlow.value) {
            startAdaptiveClockLoop()
        }
    }

    fun setAppTheme(theme: AppTheme) =
        mutateSettings(reschedule = false, syncTile = false) { it.copy(appTheme = theme) }

    fun setFontStyle(fontStyle: AppFontStyle) =
        mutateSettings(reschedule = false, syncTile = false) { it.copy(fontStyle = fontStyle) }

    private fun mutateSettings(
        reschedule: Boolean,
        syncTile: Boolean,
        transform: (ClockSettings) -> ClockSettings
    ) {
        viewModelScope.launch {
            val updated = repository.updateSettings(transform)
            if (reschedule) {
                ChimeAlarmScheduler.syncSchedule(appContext, updated)
            }
            if (syncTile) {
                ChimeQuickSettingsTileService.requestTileUpdate(appContext)
            }
        }
    }

    private fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun checkDeviceNotificationMuted(): Boolean {
        val am = audioManager ?: return false
        return try {
            am.ringerMode != AudioManager.RINGER_MODE_NORMAL ||
                am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0
        } catch (_: Exception) {
            false
        }
    }

    override fun onCleared() {
        unregisterCallModeListener?.invoke()
        unregisterCallModeListener = null
        clockLoopJob?.cancel()
        updateCheckJob?.cancel()
        ChimeAudioEngine.releaseTickPool()
        super.onCleared()
    }

    companion object {
        private const val UPDATE_CHECK_FRESHNESS_MS = 2 * 60 * 1000L
    }
}
