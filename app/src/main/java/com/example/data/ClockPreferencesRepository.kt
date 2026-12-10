package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppFontStyle
import com.example.model.AppTheme
import com.example.model.ChimeVoiceStyle
import com.example.model.ClockMelody
import com.example.model.ClockSettings
import com.example.model.NightstandOrientation
import com.example.model.NightstandStyle
import com.example.model.RoomAcoustics
import com.example.model.TickTockStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

private val Context.hearthChimeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hearth_chime_settings"
)

class ClockPreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.hearthChimeDataStore

    private object Keys {
        val CHIMES_ENABLED = booleanPreferencesKey("chimes_enabled")
        val QUICK_MUTED = booleanPreferencesKey("quick_muted")
        val SELECTED_MELODY = stringPreferencesKey("selected_melody")
        val CHIME_VOICE_STYLE = stringPreferencesKey("chime_voice_style")
        val PITCH_SEMITONES = floatPreferencesKey("pitch_semitones")
        val CHIME_TEMPO = floatPreferencesKey("chime_tempo")
        val VOLUME = floatPreferencesKey("volume")
        val CHIME_BOOST_ENABLED = booleanPreferencesKey("chime_boost_enabled")
        val ACOUSTICS = stringPreferencesKey("acoustics")
        val TICK_TOCK_ENABLED = booleanPreferencesKey("tick_tock_enabled")
        val TICK_TOCK_STYLE = stringPreferencesKey("tick_tock_style")
        val TICK_TOCK_VOLUME = floatPreferencesKey("tick_tock_volume")
        val TICK_TOCK_IN_NIGHTSTAND = booleanPreferencesKey("tick_tock_in_nightstand")
        val PLAY_QUARTER_CHIMES = booleanPreferencesKey("play_quarter_chimes")
        val PLAY_HALF_HOUR = booleanPreferencesKey("play_half_hour")
        val PLAY_HOUR_MELODY = booleanPreferencesKey("play_hour_melody")
        val PLAY_HOUR_STRIKES = booleanPreferencesKey("play_hour_strikes")
        val SILENT_SCHEDULE_ENABLED = booleanPreferencesKey("silent_schedule_enabled")
        val SILENT_START_MINUTES = intPreferencesKey("silent_start_minutes")
        val SILENT_END_MINUTES = intPreferencesKey("silent_end_minutes")
        val SILENT_DAYS = stringSetPreferencesKey("silent_days")
        val NIGHTSTAND_STYLE = stringPreferencesKey("nightstand_style")
        val NIGHTSTAND_ORIENTATION = stringPreferencesKey("nightstand_orientation")
        val NIGHTSTAND_BRIGHTNESS = floatPreferencesKey("nightstand_brightness")
        val NIGHTSTAND_SHOW_SECONDS = booleanPreferencesKey("nightstand_show_seconds")
        val APP_THEME = stringPreferencesKey("app_theme")
        val FONT_STYLE = stringPreferencesKey("font_style")
        val LAST_PLAYED_EPOCH_MINUTE = longPreferencesKey("last_played_epoch_minute")
    }

    val settingsFlow: Flow<ClockSettings> = dataStore.data.map { prefs ->
        mapPreferencesToSettings(prefs)
    }

    suspend fun getCurrentSettings(): ClockSettings =
        mapPreferencesToSettings(dataStore.data.first())

    suspend fun updateSettings(transform: (ClockSettings) -> ClockSettings): ClockSettings {
        var updated = ClockSettings()
        dataStore.edit { prefs ->
            val current = mapPreferencesToSettings(prefs)
            updated = transform(current)
            prefs[Keys.CHIMES_ENABLED] = updated.chimesEnabled
            prefs[Keys.QUICK_MUTED] = updated.quickMuted
            prefs[Keys.SELECTED_MELODY] = updated.selectedMelody.name
            prefs[Keys.CHIME_VOICE_STYLE] = updated.chimeVoiceStyle.name
            prefs[Keys.PITCH_SEMITONES] = updated.pitchSemitones.roundToInt().toFloat().coerceIn(-6f, 6f)
            prefs[Keys.CHIME_TEMPO] = updated.chimeTempo
            prefs[Keys.VOLUME] = updated.volume
            prefs[Keys.CHIME_BOOST_ENABLED] = updated.chimeBoostEnabled
            prefs[Keys.ACOUSTICS] = updated.acoustics.name
            prefs[Keys.TICK_TOCK_ENABLED] = updated.tickTockEnabled
            prefs[Keys.TICK_TOCK_STYLE] = updated.tickTockStyle.name
            prefs[Keys.TICK_TOCK_VOLUME] = updated.tickTockVolume
            prefs[Keys.TICK_TOCK_IN_NIGHTSTAND] = updated.tickTockInNightstand
            prefs[Keys.PLAY_QUARTER_CHIMES] = updated.playQuarterChimes
            prefs[Keys.PLAY_HALF_HOUR] = updated.playHalfHourChime
            prefs[Keys.PLAY_HOUR_MELODY] = updated.playHourMelody
            prefs[Keys.PLAY_HOUR_STRIKES] = updated.playHourStrikes
            prefs[Keys.SILENT_SCHEDULE_ENABLED] = updated.silentScheduleEnabled
            prefs[Keys.SILENT_START_MINUTES] = updated.silentStartMinutes
            prefs[Keys.SILENT_END_MINUTES] = updated.silentEndMinutes
            prefs[Keys.SILENT_DAYS] = updated.silentDaysOfWeek.map { it.toString() }.toSet()
            prefs[Keys.NIGHTSTAND_STYLE] = updated.nightstandStyle.name
            prefs[Keys.NIGHTSTAND_ORIENTATION] = updated.nightstandOrientation.name
            prefs[Keys.NIGHTSTAND_BRIGHTNESS] = updated.nightstandBrightness
            prefs[Keys.NIGHTSTAND_SHOW_SECONDS] = updated.nightstandShowSeconds
            prefs[Keys.APP_THEME] = updated.appTheme.name
            prefs[Keys.FONT_STYLE] = updated.fontStyle.name
        }
        return updated
    }

    /**
     * Atomically claims an epoch-minute slot so foreground ticker and background AlarmManager
     * never double-trigger the same quarter-hour chime.
     */
    suspend fun claimQuarterEpochMinute(epochMinute: Long): Boolean {
        var claimed = false
        dataStore.edit { prefs ->
            val last = prefs[Keys.LAST_PLAYED_EPOCH_MINUTE] ?: -1L
            if (last != epochMinute) {
                prefs[Keys.LAST_PLAYED_EPOCH_MINUTE] = epochMinute
                claimed = true
            }
        }
        return claimed
    }

    private fun mapPreferencesToSettings(prefs: Preferences): ClockSettings {
        val savedDays = prefs[Keys.SILENT_DAYS]
            ?.mapNotNull { it.toIntOrNull() }
            ?.filter { it in 1..7 }
            ?.toSet()
            ?: ClockSettings.ALL_DAYS

        return ClockSettings(
            chimesEnabled = prefs[Keys.CHIMES_ENABLED] ?: true,
            quickMuted = prefs[Keys.QUICK_MUTED] ?: false,
            selectedMelody = ClockMelody.fromName(prefs[Keys.SELECTED_MELODY]),
            chimeVoiceStyle = ChimeVoiceStyle.fromName(prefs[Keys.CHIME_VOICE_STYLE]),
            pitchSemitones = (prefs[Keys.PITCH_SEMITONES] ?: 0f).roundToInt().toFloat().coerceIn(-6f, 6f),
            chimeTempo = (prefs[Keys.CHIME_TEMPO] ?: 1.0f).coerceIn(0.7f, 1.35f),
            volume = (prefs[Keys.VOLUME] ?: 0.85f).coerceIn(0.1f, 1f),
            chimeBoostEnabled = prefs[Keys.CHIME_BOOST_ENABLED] ?: false,
            acoustics = RoomAcoustics.fromName(prefs[Keys.ACOUSTICS]),
            tickTockEnabled = prefs[Keys.TICK_TOCK_ENABLED] ?: false,
            tickTockStyle = TickTockStyle.fromName(prefs[Keys.TICK_TOCK_STYLE]),
            tickTockVolume = (prefs[Keys.TICK_TOCK_VOLUME] ?: 0.45f).coerceIn(0.1f, 1f),
            tickTockInNightstand = prefs[Keys.TICK_TOCK_IN_NIGHTSTAND] ?: false,
            playQuarterChimes = prefs[Keys.PLAY_QUARTER_CHIMES] ?: true,
            playHalfHourChime = prefs[Keys.PLAY_HALF_HOUR] ?: true,
            playHourMelody = prefs[Keys.PLAY_HOUR_MELODY] ?: true,
            playHourStrikes = prefs[Keys.PLAY_HOUR_STRIKES] ?: true,
            silentScheduleEnabled = prefs[Keys.SILENT_SCHEDULE_ENABLED] ?: true,
            silentStartMinutes = prefs[Keys.SILENT_START_MINUTES] ?: (22 * 60),
            silentEndMinutes = prefs[Keys.SILENT_END_MINUTES] ?: (7 * 60),
            silentDaysOfWeek = savedDays,
            nightstandStyle = NightstandStyle.fromName(prefs[Keys.NIGHTSTAND_STYLE]),
            nightstandOrientation = NightstandOrientation.fromName(prefs[Keys.NIGHTSTAND_ORIENTATION]),
            nightstandBrightness = (prefs[Keys.NIGHTSTAND_BRIGHTNESS] ?: 0.30f).coerceIn(0.05f, 1f),
            nightstandShowSeconds = prefs[Keys.NIGHTSTAND_SHOW_SECONDS] ?: false,
            appTheme = AppTheme.fromName(prefs[Keys.APP_THEME]),
            fontStyle = AppFontStyle.fromName(prefs[Keys.FONT_STYLE])
        )
    }
}
