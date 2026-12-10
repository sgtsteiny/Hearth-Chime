package com.example.model

import java.util.Calendar
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ChimeVoiceStyle(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String
) {
    BRASS_TUBULAR(
        displayName = "Brass Tubular",
        shortLabel = "Brass",
        subtitle = "Warm tall grandfather clock"
    ),
    STEEL_ROD(
        displayName = "Steel Rod",
        shortLabel = "Steel Rod",
        subtitle = "Crisp Hermle mantel clock"
    ),
    BRONZE_TOWER(
        displayName = "Bronze Tower",
        shortLabel = "Bronze",
        subtitle = "Deep cathedral bell tower"
    );

    companion object {
        fun fromName(name: String?): ChimeVoiceStyle =
            entries.firstOrNull { it.name == name } ?: BRASS_TUBULAR
    }
}

data class ChimeRodSpec(
    val midiNote: Int,
    val badgeLabel: String? = null,
    val isCuckooPipe: Boolean = false
)

enum class ClockMelody(
    val displayName: String,
    val heritageSubtitle: String,
    val description: String,
    val rodCount: Int,
    val homeKeyPitchClass: Int
) {
    WESTMINSTER(
        displayName = "Westminster",
        heritageSubtitle = "Big Ben Cycle · 4 Bells (4·3·2·1)",
        description = "Authentic Big Ben 5-change quarters (:00 = 3124 · 3213 · 1324 · 4213) with resonant 4-rod hour count chimes.",
        rodCount = 4,
        homeKeyPitchClass = 4 // E
    ),
    WHITTINGTON(
        displayName = "Whittington",
        heritageSubtitle = "Bow Bells of London · 8 Bells",
        description = "Bright cascading peals across eight tubular rods with regal melodic momentum.",
        rodCount = 8,
        homeKeyPitchClass = 0 // C
    ),
    ST_MICHAEL(
        displayName = "St. Michael",
        heritageSubtitle = "Historic Charleston · 8 Bells",
        description = "Warm arpeggiated harmony with a gentle, lyrical rise and unhurried cadence.",
        rodCount = 8,
        homeKeyPitchClass = 0 // C
    ),
    BIM_BAM(
        displayName = "Bim-Bam",
        heritageSubtitle = "Classic Parlor Mantel · 2 Chords",
        description = "Rich twin-chord mantel clock strikes with deep mahogany cabinet resonance.",
        rodCount = 4,
        homeKeyPitchClass = 9 // A
    ),
    AVE_MARIA(
        displayName = "Ave Maria",
        heritageSubtitle = "Heritage Triple-Chime · 8 Bells",
        description = "Graceful, lyrical grandfather clock melody beloved in classic European parlor clocks.",
        rodCount = 8,
        homeKeyPitchClass = 0 // C
    ),
    WINCHESTER(
        displayName = "Winchester",
        heritageSubtitle = "British Cathedral · 8 Bells",
        description = "Regal eight-bell English cathedral quarter-hour peals with stately descending cadences.",
        rodCount = 8,
        homeKeyPitchClass = 0 // C
    ),
    CANTERBURY(
        displayName = "Canterbury",
        heritageSubtitle = "English Abbey · 4 Bells",
        description = "Bright traditional four-bell abbey quarters in warm D major with crisp melodic intervals.",
        rodCount = 4,
        homeKeyPitchClass = 2 // D
    ),
    SHIPS_BELL(
        displayName = "Ship's Bell",
        heritageSubtitle = "Maritime Watch · Bronze Bell",
        description = "Authentic nautical twin-bell watch cadence rung on a shimmering spun-bronze ship's bell.",
        rodCount = 2,
        homeKeyPitchClass = 4 // E
    ),
    SIMPLE_GONG(
        displayName = "Simple Gong",
        heritageSubtitle = "Pure Resonance · Single Gong",
        description = "Unhurried, warm cathedral gong strikes with no melody—a soft single bell on quarters and deep hourly count.",
        rodCount = 1,
        homeKeyPitchClass = 4 // E
    ),
    BLACK_FOREST_CUCKOO(
        displayName = "Black Forest Cuckoo",
        heritageSubtitle = "German Alpine Chalet · Bellows & Gong",
        description = "Authentic wooden bellows cuckoo calls paired with a warm coiled gong—and transforms the main clock into a chalet cuckoo clock.",
        rodCount = 2,
        homeKeyPitchClass = 4 // E
    );

    companion object {
        fun fromName(name: String?): ClockMelody =
            entries.firstOrNull { it.name == name } ?: WESTMINSTER
    }
}

/**
 * Musical key and pitch utilities mapping all 12 keys (C through B) and exact rod notes.
 */
object MusicalKeyMath {
    private val SHARP_NOTES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val FLAT_NOTES = listOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
    val KEY_NAMES = listOf("C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B")

    fun useFlatsForPitchClass(pitchClass: Int): Boolean {
        val pc = ((pitchClass % 12) + 12) % 12
        return pc == 3 || pc == 5 || pc == 8 || pc == 10 // Eb, F, Ab, Bb
    }

    fun transposedKeyPitchClass(melody: ClockMelody, semitoneOffset: Int): Int {
        return ((melody.homeKeyPitchClass + semitoneOffset) % 12 + 12) % 12
    }

    fun keyNameFor(melody: ClockMelody, semitoneOffset: Int): String {
        return KEY_NAMES[transposedKeyPitchClass(melody, semitoneOffset)]
    }

    fun midiToFrequencyHz(midi: Int): Double {
        return 440.0 * 2.0.pow((midi - 69).toDouble() / 12.0)
    }

    fun noteNameForMidi(midi: Int, useFlats: Boolean = false): String {
        val pc = ((midi % 12) + 12) % 12
        val octave = (midi / 12) - 1
        val name = if (useFlats) FLAT_NOTES[pc] else SHARP_NOTES[pc]
        return "$name$octave"
    }

    fun rodsForMelody(melody: ClockMelody): List<ChimeRodSpec> = when (melody) {
        // Westminster ordered lowest/longest on left (Rod 4) to highest/shortest on right (Rod 1)
        ClockMelody.WESTMINSTER -> listOf(
            ChimeRodSpec(midiNote = 59, badgeLabel = "4"), // B3 (lowest)
            ChimeRodSpec(midiNote = 64, badgeLabel = "3"), // E4
            ChimeRodSpec(midiNote = 66, badgeLabel = "2"), // F#4
            ChimeRodSpec(midiNote = 68, badgeLabel = "1")  // G#4 (highest)
        )
        ClockMelody.WHITTINGTON,
        ClockMelody.ST_MICHAEL,
        ClockMelody.AVE_MARIA,
        ClockMelody.WINCHESTER -> listOf(
            ChimeRodSpec(midiNote = 60), // C4
            ChimeRodSpec(midiNote = 62), // D4
            ChimeRodSpec(midiNote = 64), // E4
            ChimeRodSpec(midiNote = 65), // F4
            ChimeRodSpec(midiNote = 67), // G4
            ChimeRodSpec(midiNote = 69), // A4
            ChimeRodSpec(midiNote = 71), // B4
            ChimeRodSpec(midiNote = 72)  // C5
        )
        ClockMelody.CANTERBURY -> listOf(
            ChimeRodSpec(midiNote = 62), // D4
            ChimeRodSpec(midiNote = 66), // F#4
            ChimeRodSpec(midiNote = 67), // G4
            ChimeRodSpec(midiNote = 69)  // A4
        )
        ClockMelody.BIM_BAM -> listOf(
            ChimeRodSpec(midiNote = 59, badgeLabel = "Bam"), // B3
            ChimeRodSpec(midiNote = 62, badgeLabel = "Bam"), // D4
            ChimeRodSpec(midiNote = 64, badgeLabel = "Bim"), // E4
            ChimeRodSpec(midiNote = 69, badgeLabel = "Bim")  // A4
        )
        ClockMelody.SHIPS_BELL -> listOf(
            ChimeRodSpec(midiNote = 76, badgeLabel = "I"),
            ChimeRodSpec(midiNote = 76, badgeLabel = "II")
        )
        ClockMelody.SIMPLE_GONG -> listOf(
            ChimeRodSpec(midiNote = 52, badgeLabel = "Gong") // E3
        )
        ClockMelody.BLACK_FOREST_CUCKOO -> listOf(
            ChimeRodSpec(midiNote = 73, badgeLabel = "-oo", isCuckooPipe = true),  // C#5
            ChimeRodSpec(midiNote = 76, badgeLabel = "Cuck", isCuckooPipe = true)  // E5
        )
    }

    fun transposedNoteLabels(melody: ClockMelody, pitchSemitones: Float): List<String> {
        val semitones = pitchSemitones.roundToInt().coerceIn(-6, 6)
        val useFlats = useFlatsForPitchClass(transposedKeyPitchClass(melody, semitones))
        return rodsForMelody(melody).map { rod ->
            noteNameForMidi(rod.midiNote + semitones, useFlats = useFlats)
        }
    }

    fun formatKeyLabel(melody: ClockMelody, pitchSemitones: Float): String {
        val semitones = pitchSemitones.roundToInt().coerceIn(-6, 6)
        val keyName = keyNameFor(melody, semitones)
        return when {
            semitones == 0 -> "Key of $keyName · Classic"
            semitones > 0 -> "Key of $keyName (+$semitones st)"
            else -> "Key of $keyName ($semitones st)"
        }
    }
}

enum class ChimeQuarter(
    val minuteMark: Int,
    val shortLabel: String,
    val displayLabel: String
) {
    QUARTER_PAST(15, ":15", "1st Quarter"),
    HALF_PAST(30, ":30", "Half Hour"),
    QUARTER_TO(45, ":45", "3rd Quarter"),
    ON_THE_HOUR(0, ":00", "Full Hour");

    companion object {
        fun fromMinute(minute: Int): ChimeQuarter? = when (minute) {
            15 -> QUARTER_PAST
            30 -> HALF_PAST
            45 -> QUARTER_TO
            0 -> ON_THE_HOUR
            else -> null
        }
    }
}

enum class RoomAcoustics(
    val displayName: String,
    val subtitle: String,
    val decayMultiplier: Float,
    val warmthBlend: Float
) {
    COZY_PARLOR("Cozy Parlor", "Intimate & crisp", 0.72f, 0.25f),
    GRAND_HALLWAY("Grand Hallway", "Warm heirloom ring", 1.0f, 0.45f),
    CATHEDRAL("Cathedral", "Lush deep sustain", 1.38f, 0.65f);

    companion object {
        fun fromName(name: String?): RoomAcoustics =
            entries.firstOrNull { it.name == name } ?: GRAND_HALLWAY
    }
}

enum class NightstandStyle(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String
) {
    MINIMALIST_ANALOG(
        displayName = "Minimalist Analog",
        shortLabel = "Analog AOD",
        subtitle = "Pure OLED black with slender luminous clock hands"
    ),
    MINIMALIST_DIGITAL(
        displayName = "Minimalist Digital",
        shortLabel = "Digital AOD",
        subtitle = "Pure OLED black with crisp ultra-dim digital numerals"
    );

    companion object {
        fun fromName(name: String?): NightstandStyle =
            entries.firstOrNull { it.name == name } ?: MINIMALIST_ANALOG
    }
}

enum class AppTheme(
    val displayName: String,
    val subtitle: String,
    val isLight: Boolean
) {
    HEIRLOOM_WALNUT(
        displayName = "Heirloom Walnut",
        subtitle = "Warm espresso cabinet & antique brass",
        isLight = false
    ),
    MIDNIGHT_BRASS(
        displayName = "Midnight Brass",
        subtitle = "Deep observatory navy & champagne gold",
        isLight = false
    ),
    PARLOR_EMERALD(
        displayName = "Parlor Emerald",
        subtitle = "Heritage forest green & warm copper",
        isLight = false
    ),
    OBSIDIAN_AMBER(
        displayName = "Obsidian Amber",
        subtitle = "Minimal charcoal slate & candlelit amber",
        isLight = false
    ),
    IVORY_PARCHMENT(
        displayName = "Ivory Parchment",
        subtitle = "Sunlit linen cream & espresso bronze",
        isLight = true
    );

    companion object {
        fun fromName(name: String?): AppTheme =
            entries.firstOrNull { it.name == name } ?: HEIRLOOM_WALNUT
    }
}

enum class AppFontStyle(
    val displayName: String,
    val subtitle: String,
    val sampleNumerals: String
) {
    CLASSIC(
        displayName = "Classic",
        subtitle = "Carved Cormorant numerals & clean sans controls",
        sampleNumerals = "XII · III · VI · IX"
    ),
    SERIF(
        displayName = "Serif",
        subtitle = "Stately Playfair & Lora editorial watchmaker type",
        sampleNumerals = "12:00 · Heritage"
    ),
    MONOSPACED(
        displayName = "Monospaced",
        subtitle = "Precision JetBrains Mono chronometer typography",
        sampleNumerals = "12:00:00 · +0.0s"
    );

    companion object {
        fun fromName(name: String?): AppFontStyle =
            entries.firstOrNull { it.name == name } ?: CLASSIC
    }
}

enum class TickTockStyle(
    val displayName: String,
    val subtitle: String
) {
    GRANDFATHER_PENDULUM(
        displayName = "Grandfather Pendulum",
        subtitle = "Deep hollow walnut cabinet resonance"
    ),
    MANTEL_CLOCK(
        displayName = "Antique Mantel",
        subtitle = "Crisp oak and brass escapement"
    ),
    POCKET_WATCH(
        displayName = "Heirloom Watch",
        subtitle = "Delicate fine-jewel metallic tick"
    ),
    SOFT_WOOD(
        displayName = "Whisper Wood",
        subtitle = "Gentle muted pulse for quiet rooms"
    ),
    CLASSIC_WALL_CLOCK(
        displayName = "Basic Clock",
        subtitle = "Clean, crisp everyday wall clock tick"
    ),
    HUSHED_FELT(
        displayName = "Hushed Felt",
        subtitle = "Ultra-quiet cushioned bedside tick"
    );

    companion object {
        fun fromName(name: String?): TickTockStyle =
            entries.firstOrNull { it.name == name } ?: GRANDFATHER_PENDULUM
    }
}

enum class NightstandOrientation(
    val displayName: String,
    val shortLabel: String
) {
    AUTO("Auto Rotate", "Auto"),
    PORTRAIT("Lock Portrait", "Portrait"),
    LANDSCAPE("Lock Landscape", "Landscape");

    companion object {
        fun fromName(name: String?): NightstandOrientation =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

data class ClockSettings(
    val chimesEnabled: Boolean = true,
    val quickMuted: Boolean = false,
    val selectedMelody: ClockMelody = ClockMelody.WESTMINSTER,
    val chimeVoiceStyle: ChimeVoiceStyle = ChimeVoiceStyle.BRASS_TUBULAR,
    val pitchSemitones: Float = 0f,
    val chimeTempo: Float = 1.0f,
    val volume: Float = 0.85f,
    val chimeBoostEnabled: Boolean = false,
    val acoustics: RoomAcoustics = RoomAcoustics.GRAND_HALLWAY,
    val tickTockEnabled: Boolean = false,
    val tickTockStyle: TickTockStyle = TickTockStyle.GRANDFATHER_PENDULUM,
    val tickTockVolume: Float = 0.45f,
    val tickTockInNightstand: Boolean = false,
    val playQuarterChimes: Boolean = true,
    val playHalfHourChime: Boolean = true,
    val playHourMelody: Boolean = true,
    val playHourStrikes: Boolean = true,
    val silentScheduleEnabled: Boolean = true,
    val silentStartMinutes: Int = 22 * 60, // 10:00 PM
    val silentEndMinutes: Int = 7 * 60,    // 7:00 AM
    val silentDaysOfWeek: Set<Int> = ALL_DAYS,
    val nightstandStyle: NightstandStyle = NightstandStyle.MINIMALIST_ANALOG,
    val nightstandOrientation: NightstandOrientation = NightstandOrientation.AUTO,
    val nightstandBrightness: Float = 0.30f,
    val nightstandShowSeconds: Boolean = false,
    val appTheme: AppTheme = AppTheme.HEIRLOOM_WALNUT,
    val fontStyle: AppFontStyle = AppFontStyle.CLASSIC
) {
    companion object {
        // Calendar.SUNDAY (1) .. Calendar.SATURDAY (7)
        val ALL_DAYS: Set<Int> = setOf(
            Calendar.SUNDAY,
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY,
            Calendar.SATURDAY
        )
    }

    fun isQuarterEnabled(quarter: ChimeQuarter): Boolean = when (quarter) {
        ChimeQuarter.QUARTER_PAST, ChimeQuarter.QUARTER_TO -> playQuarterChimes
        ChimeQuarter.HALF_PAST -> playHalfHourChime
        ChimeQuarter.ON_THE_HOUR -> playHourMelody || playHourStrikes
    }

    fun anyQuarterEnabled(): Boolean =
        playQuarterChimes || playHalfHourChime || playHourMelody || playHourStrikes
}

data class PlaybackState(
    val isPlaying: Boolean = false,
    val activeMelody: ClockMelody? = null,
    val activeQuarter: ChimeQuarter? = null,
    val activeRodIndex: Int = -1,
    val activeRodIndices: Set<Int> = emptySet(),
    val activeStrikeCount: Int = 0,
    val totalHourStrikes: Int = 0,
    val statusLabel: String = ""
)

data class NextChimeInfo(
    val triggerTimeMillis: Long,
    val quarter: ChimeQuarter,
    val hour12: Int,
    val formattedTime: String,
    val isSilencedNow: Boolean
)

object ScheduleMath {

    fun isQuietAt(settings: ClockSettings, calendar: Calendar): Boolean {
        if (!settings.silentScheduleEnabled) return false
        if (settings.silentDaysOfWeek.isEmpty()) return false

        val start = settings.silentStartMinutes
        val end = settings.silentEndMinutes
        if (start == end) return false

        val currentMinutes = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        val today = calendar.get(Calendar.DAY_OF_WEEK)

        return if (start < end) {
            // Same-day window (e.g., 1:00 PM - 3:00 PM)
            today in settings.silentDaysOfWeek && currentMinutes in start until end
        } else {
            // Overnight wrap-around window (e.g., 10:00 PM - 7:00 AM)
            val yesterday = if (today == Calendar.SUNDAY) Calendar.SATURDAY else today - 1
            (today in settings.silentDaysOfWeek && currentMinutes >= start) ||
                (yesterday in settings.silentDaysOfWeek && currentMinutes < end)
        }
    }

    fun shouldChimeAt(settings: ClockSettings, calendar: Calendar): Boolean {
        if (!settings.chimesEnabled || settings.quickMuted) return false
        val quarter = ChimeQuarter.fromMinute(calendar.get(Calendar.MINUTE)) ?: return false
        if (!settings.isQuarterEnabled(quarter)) return false
        if (isQuietAt(settings, calendar)) return false
        return true
    }

    fun computeNextQuarterCalendar(now: Calendar = Calendar.getInstance()): Calendar {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentMin = next.get(Calendar.MINUTE)
        val nextQuarterMin = ((currentMin / 15) + 1) * 15
        if (nextQuarterMin >= 60) {
            next.add(Calendar.HOUR_OF_DAY, 1)
            next.set(Calendar.MINUTE, 0)
        } else {
            next.set(Calendar.MINUTE, nextQuarterMin)
        }
        return next
    }

    fun computeNextActiveChime(
        settings: ClockSettings,
        now: Calendar = Calendar.getInstance()
    ): NextChimeInfo? {
        if (!settings.chimesEnabled || !settings.anyQuarterEnabled()) return null

        val candidate = computeNextQuarterCalendar(now)
        // Search up to 7 days + 1 hour (680 quarters)
        for (i in 0 until 680) {
            val quarter = ChimeQuarter.fromMinute(candidate.get(Calendar.MINUTE))
            if (quarter != null && settings.isQuarterEnabled(quarter) && !isQuietAt(settings, candidate)) {
                val h24 = candidate.get(Calendar.HOUR_OF_DAY)
                val h12 = when {
                    h24 == 0 -> 12
                    h24 > 12 -> h24 - 12
                    else -> h24
                }
                return NextChimeInfo(
                    triggerTimeMillis = candidate.timeInMillis,
                    quarter = quarter,
                    hour12 = h12,
                    formattedTime = formatCalendarTime(candidate),
                    isSilencedNow = settings.quickMuted || isQuietAt(settings, now)
                )
            }
            candidate.add(Calendar.MINUTE, 15)
        }
        return null
    }

    fun formatMinutesAsTime(minutesFromMidnight: Int): String {
        val safe = ((minutesFromMidnight % 1440) + 1440) % 1440
        val hour24 = safe / 60
        val minute = safe % 60
        val period = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, minute, period)
    }

    fun formatCalendarTime(calendar: Calendar): String {
        val mins = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return formatMinutesAsTime(mins)
    }

    fun formatDaysSummary(days: Set<Int>): String {
        if (days.isEmpty()) return "No days selected"
        if (days.size == 7) return "Every day"
        val weekdays = setOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY
        )
        val weekends = setOf(Calendar.SATURDAY, Calendar.SUNDAY)
        if (days == weekdays) return "Weekdays (Mon–Fri)"
        if (days == weekends) return "Weekends (Sat–Sun)"
        val ordered = listOf(
            Calendar.SUNDAY to "Sun",
            Calendar.MONDAY to "Mon",
            Calendar.TUESDAY to "Tue",
            Calendar.WEDNESDAY to "Wed",
            Calendar.THURSDAY to "Thu",
            Calendar.FRIDAY to "Fri",
            Calendar.SATURDAY to "Sat"
        )
        return ordered.filter { it.first in days }.joinToString(", ") { it.second }
    }

    fun formatPitchLabel(semitones: Float): String {
        val rounded = (semitones * 2f).roundToInt() / 2f
        val descriptor = when {
            rounded <= -3.5f -> "Deep Cathedral"
            rounded <= -1.0f -> "Warm Baritone"
            rounded < 1.0f -> "Classic Heirloom"
            rounded < 3.5f -> "Crisp Parlor"
            else -> "Bright Mantel"
        }
        val sign = if (rounded > 0f) "+" else ""
        val numText = if (rounded % 1f == 0f) {
            "${sign}${rounded.toInt()} st"
        } else {
            String.format(Locale.getDefault(), "%s%.1f st", sign, rounded)
        }
        return "$descriptor ($numText)"
    }

    fun formatTempoLabel(tempo: Float): String {
        val snapped = (tempo * 20f).roundToInt() / 20f
        val descriptor = when {
            snapped <= 0.78f -> "Stately"
            snapped <= 0.92f -> "Unhurried"
            snapped <= 1.08f -> "Classic"
            snapped <= 1.22f -> "Lively"
            else -> "Brisk"
        }
        return String.format(Locale.getDefault(), "%s (%.2f×)", descriptor, snapped)
    }
}
