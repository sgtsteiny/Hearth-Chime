package com.example.audio

import com.example.model.ChimeQuarter
import com.example.model.ClockMelody

/**
 * Distinct acoustic voice profiles rendered by [ChimeAudioEngine].
 */
enum class BellTimbre {
    TUBULAR_BELL,
    HOUR_GONG,
    SHIPS_BRONZE_BELL,
    CUCKOO_PIPE,
    CUCKOO_GONG
}

/**
 * Single struck bell or wooden cuckoo pipe event inside a chime sequence.
 * [frequenciesHz] holds 1 frequency for single-rod/pipe strikes or 2-3 frequencies for chords/gongs.
 * [startMs] is the onset offset from sequence start.
 * [durationMs] is the nominal decay/hold duration before room-acoustics scaling.
 * [rodIndex] maps to the visual chime-rod / cuckoo-call indicator (0..7).
 */
data class BellStrikeEvent(
    val frequenciesHz: List<Double>,
    val startMs: Long,
    val durationMs: Long,
    val amplitude: Float,
    val rodIndex: Int,
    val timbre: BellTimbre = BellTimbre.TUBULAR_BELL,
    val isHourStrike: Boolean = false,
    val strikeNumber: Int = 0
)

/**
 * Authentic heritage transcriptions of 10 classic grandfather, mantel, abbey, maritime, and cuckoo chimes.
 */
object MelodyLibrary {

    // Musical pitch reference frequencies (Hz) in warm grandfather clock register
    private const val B3 = 246.94
    private const val C4 = 261.63
    private const val CS4 = 277.18
    private const val D4 = 293.66
    private const val E4 = 329.63
    private const val F4 = 349.23
    private const val FS4 = 369.99
    private const val G4 = 392.00
    private const val GS4 = 415.30
    private const val A4 = 440.00
    private const val B4 = 493.88
    private const val C5 = 523.25
    private const val CS5 = 554.37
    private const val D5 = 587.33
    private const val E5 = 659.25

    // Deep resonant grandfather clock hour-strike rod chords
    private val WESTMINSTER_HOUR_CHORD = listOf(164.81, 246.94, 329.63) // E3 + B3 + E4
    private val BRIGHT_HOUR_CHORD = listOf(174.61, 261.63, 349.23)      // F3 + C4 + F4
    private val C_MAJOR_HOUR_CHORD = listOf(130.81, 196.00, 261.63)     // C3 + G3 + C4
    private val CANTERBURY_HOUR_CHORD = listOf(146.83, 220.00, 293.66)  // D3 + A3 + D4
    private val BIM_BAM_HOUR_CHORD = listOf(196.00, 293.66, 392.00)     // G3 + D4 + G4
    private val CUCKOO_COIL_GONG = listOf(220.00, 329.63)               // Warm A3 + E4 cabinet spring gong

    fun buildChimeEvents(
        melody: ClockMelody,
        quarter: ChimeQuarter,
        hour12: Int,
        tempo: Float = 1.0f,
        includeMelody: Boolean = true,
        includeHourStrikes: Boolean = (quarter == ChimeQuarter.ON_THE_HOUR)
    ): List<BellStrikeEvent> {
        val safeTempo = tempo.coerceIn(0.7f, 1.35f).toDouble()

        val rawEvents: List<BellStrikeEvent> = when (melody) {
            ClockMelody.SHIPS_BELL -> buildShipsBell(
                quarter = quarter,
                hour12 = hour12,
                includeMelody = includeMelody,
                includeHourStrikes = includeHourStrikes
            )

            ClockMelody.SIMPLE_GONG -> buildSimpleGong(
                quarter = quarter,
                hour12 = hour12,
                includeMelody = includeMelody,
                includeHourStrikes = includeHourStrikes
            )

            ClockMelody.BLACK_FOREST_CUCKOO -> buildBlackForestCuckoo(
                quarter = quarter,
                hour12 = hour12,
                includeMelody = includeMelody,
                includeHourStrikes = includeHourStrikes
            )

            else -> buildStandardMelodyAndStrikes(
                melody = melody,
                quarter = quarter,
                hour12 = hour12,
                includeMelody = includeMelody,
                includeHourStrikes = includeHourStrikes
            )
        }

        if (safeTempo == 1.0) return rawEvents

        // Scale note timing by 1 / tempo; gently adapt sustain duration so slow tempos stay lush
        // and brisk tempos stay crisp without muddiness. Keep cuckoo pipe puffs natural.
        val durationScale = (1.0 / safeTempo).coerceIn(0.82, 1.22)
        return rawEvents.map { ev ->
            val evDurScale = if (ev.timbre == BellTimbre.CUCKOO_PIPE) {
                (1.0 / safeTempo).coerceIn(0.88, 1.12)
            } else {
                durationScale
            }
            ev.copy(
                startMs = (ev.startMs / safeTempo).toLong(),
                durationMs = (ev.durationMs * evDurScale).toLong()
            )
        }
    }

    /**
     * Crisp reference preview played when adjusting pitch, acoustics, volume (on release), or Chime Boost.
     */
    fun buildReferenceTone(melody: ClockMelody): List<BellStrikeEvent> {
        return when (melody) {
            ClockMelody.BLACK_FOREST_CUCKOO -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(E5),
                    startMs = 0L,
                    durationMs = 195L,
                    amplitude = 0.92f,
                    rodIndex = 1,
                    timbre = BellTimbre.CUCKOO_PIPE
                ),
                BellStrikeEvent(
                    frequenciesHz = listOf(CS5),
                    startMs = 245L,
                    durationMs = 370L,
                    amplitude = 0.96f,
                    rodIndex = 0,
                    timbre = BellTimbre.CUCKOO_PIPE
                ),
                BellStrikeEvent(
                    frequenciesHz = CUCKOO_COIL_GONG,
                    startMs = 245L,
                    durationMs = 1750L,
                    amplitude = 0.56f,
                    rodIndex = 0,
                    timbre = BellTimbre.CUCKOO_GONG
                )
            )

            ClockMelody.SHIPS_BELL -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(E5),
                    startMs = 0L,
                    durationMs = 1650L,
                    amplitude = 0.90f,
                    rodIndex = 0,
                    timbre = BellTimbre.SHIPS_BRONZE_BELL
                ),
                BellStrikeEvent(
                    frequenciesHz = listOf(E5),
                    startMs = 320L,
                    durationMs = 2200L,
                    amplitude = 0.94f,
                    rodIndex = 1,
                    timbre = BellTimbre.SHIPS_BRONZE_BELL
                )
            )

            ClockMelody.SIMPLE_GONG -> listOf(
                BellStrikeEvent(
                    frequenciesHz = WESTMINSTER_HOUR_CHORD,
                    startMs = 0L,
                    durationMs = 2800L,
                    amplitude = 0.92f,
                    rodIndex = 0,
                    timbre = BellTimbre.HOUR_GONG
                )
            )

            ClockMelody.CANTERBURY -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(A4),
                    startMs = 0L,
                    durationMs = 2300L,
                    amplitude = 0.88f,
                    rodIndex = 3
                )
            )

            ClockMelody.AVE_MARIA, ClockMelody.WINCHESTER -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(C5),
                    startMs = 0L,
                    durationMs = 2300L,
                    amplitude = 0.88f,
                    rodIndex = 4
                )
            )

            ClockMelody.WESTMINSTER -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(GS4),
                    startMs = 0L,
                    durationMs = 2300L,
                    amplitude = 0.88f,
                    rodIndex = 3
                )
            )

            ClockMelody.WHITTINGTON -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(C5),
                    startMs = 0L,
                    durationMs = 2300L,
                    amplitude = 0.88f,
                    rodIndex = 2
                )
            )

            ClockMelody.ST_MICHAEL -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(A4),
                    startMs = 0L,
                    durationMs = 2300L,
                    amplitude = 0.88f,
                    rodIndex = 2
                )
            )

            ClockMelody.BIM_BAM -> listOf(
                BellStrikeEvent(
                    frequenciesHz = listOf(E4, G4),
                    startMs = 0L,
                    durationMs = 2300L,
                    amplitude = 0.88f,
                    rodIndex = 2
                )
            )
        }
    }

    private fun buildStandardMelodyAndStrikes(
        melody: ClockMelody,
        quarter: ChimeQuarter,
        hour12: Int,
        includeMelody: Boolean,
        includeHourStrikes: Boolean
    ): List<BellStrikeEvent> {
        val rawEvents = mutableListOf<BellStrikeEvent>()
        var cursorMs = 0L

        if (includeMelody) {
            val melodyEvents = when (melody) {
                ClockMelody.WESTMINSTER -> buildWestminster(quarter)
                ClockMelody.WHITTINGTON -> buildWhittington(quarter)
                ClockMelody.ST_MICHAEL -> buildStMichael(quarter)
                ClockMelody.BIM_BAM -> buildBimBam(quarter)
                ClockMelody.AVE_MARIA -> buildAveMaria(quarter)
                ClockMelody.WINCHESTER -> buildWinchester(quarter)
                ClockMelody.CANTERBURY -> buildCanterbury(quarter)
                else -> emptyList()
            }
            rawEvents.addAll(melodyEvents)
            val lastStart = melodyEvents.maxOfOrNull { it.startMs } ?: 0L
            // Poised breath after the final phrase bell settles before the deep hour gong enters
            val pauseBeforeGong = if (melody == ClockMelody.WESTMINSTER) 2450L else 2100L
            cursorMs = lastStart + pauseBeforeGong
        }

        if (quarter == ChimeQuarter.ON_THE_HOUR && includeHourStrikes) {
            val count = hour12.coerceIn(1, 12)
            val strikeChord = when (melody) {
                ClockMelody.WESTMINSTER -> WESTMINSTER_HOUR_CHORD
                ClockMelody.CANTERBURY -> CANTERBURY_HOUR_CHORD
                ClockMelody.AVE_MARIA, ClockMelody.WINCHESTER -> C_MAJOR_HOUR_CHORD
                ClockMelody.WHITTINGTON, ClockMelody.ST_MICHAEL -> BRIGHT_HOUR_CHORD
                ClockMelody.BIM_BAM -> BIM_BAM_HOUR_CHORD
                else -> WESTMINSTER_HOUR_CHORD
            }
            val strikeIntervalMs = 1580L
            for (i in 1..count) {
                val isFinal = i == count
                rawEvents.add(
                    BellStrikeEvent(
                        frequenciesHz = strikeChord,
                        startMs = cursorMs + (i - 1) * strikeIntervalMs,
                        durationMs = if (isFinal) 4200L else 3000L,
                        amplitude = if (isFinal) 1.0f else 0.92f,
                        rodIndex = 0,
                        timbre = BellTimbre.HOUR_GONG,
                        isHourStrike = true,
                        strikeNumber = i
                    )
                )
            }
        }
        return rawEvents
    }

    // -------------------------------------------------------------------------
    // 1. Westminster Quarters — Reworked Classic Parlor Grandfather Clock (E Major)
    //    Steady 6/4 cadence: 3 quarter beats + clean 3-beat dotted-half hold
    // -------------------------------------------------------------------------
    private fun buildWestminster(quarter: ChimeQuarter): List<BellStrikeEvent> {
        val pA = listOf(GS4 to 3, FS4 to 2, E4 to 1, B3 to 0) // Iconic descending opening
        val pB = listOf(E4 to 1, FS4 to 2, GS4 to 3, E4 to 1) // Warm rising answer to tonic E
        val pC = listOf(GS4 to 3, E4 to 1, FS4 to 2, B3 to 0) // Stately parlor turn
        val pD = listOf(B3 to 0, FS4 to 2, GS4 to 3, E4 to 1) // Classic closing cadence on tonic E

        val phrases = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> listOf(pA)
            ChimeQuarter.HALF_PAST -> listOf(pA, pB)
            ChimeQuarter.QUARTER_TO -> listOf(pC, pD, pA)
            ChimeQuarter.ON_THE_HOUR -> listOf(pA, pB, pC, pD)
        }

        val events = mutableListOf<BellStrikeEvent>()
        val beatMs = 580L
        var cursorMs = 0L

        phrases.forEachIndexed { phraseIndex, phrase ->
            val isLastPhrase = phraseIndex == phrases.lastIndex
            phrase.forEachIndexed { idx, (freq, rod) ->
                val isPhraseEnd = idx == phrase.lastIndex
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = listOf(freq),
                        startMs = cursorMs,
                        durationMs = if (isLastPhrase && isPhraseEnd) 3600L else if (isPhraseEnd) 2750L else 2100L,
                        amplitude = if (isPhraseEnd) 0.93f else 0.84f,
                        rodIndex = rod,
                        timbre = BellTimbre.TUBULAR_BELL
                    )
                )
                // Clean 3-beat dotted-half hold at phrase end (1 - 2 - 3 - hold(4, 5, 6))
                cursorMs += if (isPhraseEnd) (beatMs * 3) else beatMs
            }
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 2. Whittington Chimes (8-bell cascading Bow Bells melody)
    // -------------------------------------------------------------------------
    private fun buildWhittington(quarter: ChimeQuarter): List<BellStrikeEvent> {
        val p1 = listOf(C5 to 7, B4 to 6, A4 to 5, G4 to 4, F4 to 3, E4 to 2, D4 to 1, C4 to 0)
        val p2 = listOf(C5 to 7, A4 to 5, B4 to 6, G4 to 4, A4 to 5, F4 to 3, G4 to 4, E4 to 2)
        val p3 = listOf(C5 to 7, G4 to 4, A4 to 5, F4 to 3, G4 to 4, E4 to 2, F4 to 3, D4 to 1)
        val p4 = listOf(E4 to 2, F4 to 3, G4 to 4, A4 to 5, B4 to 6, G4 to 4, A4 to 5, C4 to 0)

        val phrases = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> listOf(p1)
            ChimeQuarter.HALF_PAST -> listOf(p2, p1)
            ChimeQuarter.QUARTER_TO -> listOf(p3, p2, p1)
            ChimeQuarter.ON_THE_HOUR -> listOf(p1, p2, p3, p4)
        }

        val events = mutableListOf<BellStrikeEvent>()
        val beatMs = 430L
        var cursorMs = 0L

        phrases.forEachIndexed { phraseIndex, phrase ->
            val isLastPhrase = phraseIndex == phrases.lastIndex
            phrase.forEachIndexed { idx, (freq, rod) ->
                val isPhraseEnd = idx == phrase.lastIndex
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = listOf(freq),
                        startMs = cursorMs,
                        durationMs = if (isLastPhrase && isPhraseEnd) 3500L else if (isPhraseEnd) 2500L else 1850L,
                        amplitude = if (isPhraseEnd) 0.90f else 0.78f,
                        rodIndex = rod
                    )
                )
                cursorMs += if (isPhraseEnd) (beatMs * 2) else beatMs
            }
            if (!isLastPhrase) cursorMs += 160L
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 3. St. Michael's Chimes (Warm 8-bell lyrical Charleston cadence)
    // -------------------------------------------------------------------------
    private fun buildStMichael(quarter: ChimeQuarter): List<BellStrikeEvent> {
        val p1 = listOf(C5 to 7, A4 to 5, G4 to 4, E4 to 2, F4 to 3, D4 to 1, E4 to 2, C4 to 0)
        val p2 = listOf(G4 to 4, A4 to 5, B4 to 6, C5 to 7, A4 to 5, G4 to 4, F4 to 3, E4 to 2)
        val p3 = listOf(E4 to 2, G4 to 4, F4 to 3, A4 to 5, G4 to 4, B4 to 6, A4 to 5, G4 to 4)
        val p4 = listOf(C5 to 7, B4 to 6, A4 to 5, G4 to 4, E4 to 2, F4 to 3, D4 to 1, C4 to 0)

        val phrases = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> listOf(p1)
            ChimeQuarter.HALF_PAST -> listOf(p2, p1)
            ChimeQuarter.QUARTER_TO -> listOf(p2, p3, p1)
            ChimeQuarter.ON_THE_HOUR -> listOf(p1, p2, p3, p4)
        }

        val events = mutableListOf<BellStrikeEvent>()
        val beatMs = 480L
        var cursorMs = 0L

        phrases.forEachIndexed { phraseIndex, phrase ->
            val isLastPhrase = phraseIndex == phrases.lastIndex
            phrase.forEachIndexed { idx, (freq, rod) ->
                val isPhraseEnd = idx == phrase.lastIndex
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = listOf(freq),
                        startMs = cursorMs,
                        durationMs = if (isLastPhrase && isPhraseEnd) 3600L else if (isPhraseEnd) 2600L else 1900L,
                        amplitude = if (isPhraseEnd) 0.90f else 0.78f,
                        rodIndex = rod
                    )
                )
                cursorMs += if (isPhraseEnd) (beatMs * 2) else beatMs
            }
            if (!isLastPhrase) cursorMs += 180L
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 4. Bim-Bam (Classic two-chord German/English mantel clock strike)
    // -------------------------------------------------------------------------
    private fun buildBimBam(quarter: ChimeQuarter): List<BellStrikeEvent> {
        val bimChord = listOf(CS4, E4, A4)
        val bamChord = listOf(B3, D4, FS4)

        val pairs = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> 1
            ChimeQuarter.HALF_PAST -> 2
            ChimeQuarter.QUARTER_TO -> 3
            ChimeQuarter.ON_THE_HOUR -> 4
        }

        val events = mutableListOf<BellStrikeEvent>()
        var cursorMs = 0L
        for (i in 0 until pairs) {
            val isLast = i == pairs - 1
            events.add(
                BellStrikeEvent(
                    frequenciesHz = bimChord,
                    startMs = cursorMs,
                    durationMs = 2200L,
                    amplitude = 0.85f,
                    rodIndex = 3
                )
            )
            cursorMs += 620L
            events.add(
                BellStrikeEvent(
                    frequenciesHz = bamChord,
                    startMs = cursorMs,
                    durationMs = if (isLast) 3600L else 2500L,
                    amplitude = 0.92f,
                    rodIndex = 1
                )
            )
            cursorMs += 1150L
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 5. Ave Maria (Lyrical Hermle/Howard Miller Parlor Grandfather Melody, C Major)
    // -------------------------------------------------------------------------
    private fun buildAveMaria(quarter: ChimeQuarter): List<BellStrikeEvent> {
        // Flowing 6-note phrases with lyrical durations (in quarter-beat units)
        data class Note(val freq: Double, val rod: Int, val beats: Double)

        val p1 = listOf(
            Note(C5, 7, 1.5), Note(B4, 6, 0.75), Note(C5, 7, 0.75),
            Note(A4, 5, 1.0), Note(G4, 4, 1.0), Note(E4, 2, 2.2)
        )
        val p2 = listOf(
            Note(G4, 4, 1.25), Note(A4, 5, 0.75), Note(G4, 4, 1.0),
            Note(F4, 3, 1.0), Note(E4, 2, 1.0), Note(D4, 1, 2.2)
        )
        val p3 = listOf(
            Note(E4, 2, 1.0), Note(G4, 4, 1.0), Note(C5, 7, 1.5),
            Note(B4, 6, 0.75), Note(A4, 5, 0.75), Note(G4, 4, 2.2)
        )
        val p4 = listOf(
            Note(A4, 5, 1.0), Note(G4, 4, 1.0), Note(F4, 3, 1.0),
            Note(E4, 2, 1.0), Note(D4, 1, 1.0), Note(C4, 0, 2.8)
        )

        val phrases = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> listOf(p1)
            ChimeQuarter.HALF_PAST -> listOf(p1, p2)
            ChimeQuarter.QUARTER_TO -> listOf(p1, p2, p3)
            ChimeQuarter.ON_THE_HOUR -> listOf(p1, p2, p3, p4)
        }

        val events = mutableListOf<BellStrikeEvent>()
        val beatMs = 520.0
        var cursorMs = 0L

        phrases.forEachIndexed { pIdx, phrase ->
            val isLastPhrase = pIdx == phrases.lastIndex
            phrase.forEachIndexed { nIdx, note ->
                val isPhraseEnd = nIdx == phrase.lastIndex
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = listOf(note.freq),
                        startMs = cursorMs,
                        durationMs = if (isLastPhrase && isPhraseEnd) 3800L else if (isPhraseEnd) 2700L else 2050L,
                        amplitude = if (isPhraseEnd) 0.91f else 0.80f,
                        rodIndex = note.rod
                    )
                )
                cursorMs += (note.beats * beatMs).toLong()
            }
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 6. Winchester (Regal 8-Bell British Cathedral Quarters, C Major)
    // -------------------------------------------------------------------------
    private fun buildWinchester(quarter: ChimeQuarter): List<BellStrikeEvent> {
        val p1 = listOf(C5 to 7, G4 to 4, A4 to 5, F4 to 3, E4 to 2, G4 to 4, F4 to 3, D4 to 1)
        val p2 = listOf(E4 to 2, C4 to 0, D4 to 1, G4 to 4, A4 to 5, B4 to 6, C5 to 7, G4 to 4)
        val p3 = listOf(C5 to 7, B4 to 6, A4 to 5, G4 to 4, F4 to 3, E4 to 2, D4 to 1, E4 to 2)
        val p4 = listOf(G4 to 4, A4 to 5, F4 to 3, G4 to 4, E4 to 2, F4 to 3, D4 to 1, C4 to 0)

        val phrases = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> listOf(p1)
            ChimeQuarter.HALF_PAST -> listOf(p1, p2)
            ChimeQuarter.QUARTER_TO -> listOf(p1, p2, p3)
            ChimeQuarter.ON_THE_HOUR -> listOf(p1, p2, p3, p4)
        }

        val events = mutableListOf<BellStrikeEvent>()
        val beatMs = 460L
        var cursorMs = 0L

        phrases.forEachIndexed { pIdx, phrase ->
            val isLastPhrase = pIdx == phrases.lastIndex
            phrase.forEachIndexed { idx, (freq, rod) ->
                val isPhraseEnd = idx == phrase.lastIndex
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = listOf(freq),
                        startMs = cursorMs,
                        durationMs = if (isLastPhrase && isPhraseEnd) 3600L else if (isPhraseEnd) 2600L else 1950L,
                        amplitude = if (isPhraseEnd) 0.91f else 0.80f,
                        rodIndex = rod
                    )
                )
                cursorMs += if (isPhraseEnd) (beatMs * 3) else beatMs
            }
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 7. Canterbury (Bright 4-Bell English Abbey Quarters, D Major)
    // -------------------------------------------------------------------------
    private fun buildCanterbury(quarter: ChimeQuarter): List<BellStrikeEvent> {
        val p1 = listOf(A4 to 3, G4 to 2, FS4 to 1, D4 to 0)
        val p2 = listOf(FS4 to 1, A4 to 3, G4 to 2, D4 to 0)
        val p3 = listOf(D4 to 0, FS4 to 1, G4 to 2, A4 to 3)
        val p4 = listOf(G4 to 2, FS4 to 1, A4 to 3, D4 to 0)

        val phrases = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> listOf(p1)
            ChimeQuarter.HALF_PAST -> listOf(p1, p2)
            ChimeQuarter.QUARTER_TO -> listOf(p1, p2, p3)
            ChimeQuarter.ON_THE_HOUR -> listOf(p1, p2, p3, p4)
        }

        val events = mutableListOf<BellStrikeEvent>()
        val beatMs = 540L
        var cursorMs = 0L

        phrases.forEachIndexed { pIdx, phrase ->
            val isLastPhrase = pIdx == phrases.lastIndex
            phrase.forEachIndexed { idx, (freq, rod) ->
                val isPhraseEnd = idx == phrase.lastIndex
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = listOf(freq),
                        startMs = cursorMs,
                        durationMs = if (isLastPhrase && isPhraseEnd) 3500L else if (isPhraseEnd) 2600L else 2000L,
                        amplitude = if (isPhraseEnd) 0.92f else 0.82f,
                        rodIndex = rod
                    )
                )
                cursorMs += if (isPhraseEnd) (beatMs * 3) else beatMs
            }
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 8. Ship's Bell (Traditional Maritime Watch Bronze Twin-Bell Cadence)
    // -------------------------------------------------------------------------
    private fun buildShipsBell(
        quarter: ChimeQuarter,
        hour12: Int,
        includeMelody: Boolean,
        includeHourStrikes: Boolean
    ): List<BellStrikeEvent> {
        val bellPitch = E5 // Bright spun-bronze maritime bell
        val bellCount = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> if (includeMelody) 1 else 0
            ChimeQuarter.HALF_PAST -> if (includeMelody) 3 else 0 // Classic half-hour watch: ding-ding ... ding
            ChimeQuarter.QUARTER_TO -> if (includeMelody) 2 else 0 // Twin brisk pair: ding-ding
            ChimeQuarter.ON_THE_HOUR -> {
                if (!includeMelody && !includeHourStrikes) {
                    0
                } else {
                    // Authentic 4-hour nautical watch cycle: 1->2, 2->4, 3->6, 4/8/12->8 bells
                    val mod = hour12.coerceIn(1, 12) % 4
                    if (mod == 0) 8 else mod * 2
                }
            }
        }
        if (bellCount <= 0) return emptyList()

        val events = mutableListOf<BellStrikeEvent>()
        var cursorMs = 0L
        for (i in 1..bellCount) {
            val isSecondOfPair = (i % 2 == 0)
            val isFinal = (i == bellCount)
            events.add(
                BellStrikeEvent(
                    frequenciesHz = listOf(bellPitch),
                    startMs = cursorMs,
                    durationMs = if (isFinal) 3100L else if (isSecondOfPair) 2200L else 1600L,
                    amplitude = if (isFinal) 0.96f else 0.90f,
                    rodIndex = if (isSecondOfPair) 1 else 0,
                    timbre = BellTimbre.SHIPS_BRONZE_BELL,
                    isHourStrike = (quarter == ChimeQuarter.ON_THE_HOUR),
                    strikeNumber = if (quarter == ChimeQuarter.ON_THE_HOUR) i else 0
                )
            )
            // Classic nautical rhythm: rapid twin strike ("ding-ding"), then clear pause between pairs
            cursorMs += if (isSecondOfPair) 880L else 330L
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 9. Simple Gong (Pure Deep Resonant Strikes, No Melody)
    // -------------------------------------------------------------------------
    private fun buildSimpleGong(
        quarter: ChimeQuarter,
        hour12: Int,
        includeMelody: Boolean,
        includeHourStrikes: Boolean
    ): List<BellStrikeEvent> {
        val events = mutableListOf<BellStrikeEvent>()
        when (quarter) {
            ChimeQuarter.QUARTER_PAST, ChimeQuarter.HALF_PAST, ChimeQuarter.QUARTER_TO -> {
                if (!includeMelody) return emptyList()
                val count = if (quarter == ChimeQuarter.HALF_PAST) 1 else 1
                for (i in 1..count) {
                    events.add(
                        BellStrikeEvent(
                            frequenciesHz = WESTMINSTER_HOUR_CHORD,
                            startMs = 0L,
                            durationMs = if (quarter == ChimeQuarter.HALF_PAST) 3400L else 2800L,
                            amplitude = if (quarter == ChimeQuarter.HALF_PAST) 0.86f else 0.76f,
                            rodIndex = 0,
                            timbre = BellTimbre.HOUR_GONG
                        )
                    )
                }
            }

            ChimeQuarter.ON_THE_HOUR -> {
                val count = when {
                    includeHourStrikes -> hour12.coerceIn(1, 12)
                    includeMelody -> 1
                    else -> 0
                }
                val intervalMs = 1580L
                for (i in 1..count) {
                    val isFinal = i == count
                    events.add(
                        BellStrikeEvent(
                            frequenciesHz = WESTMINSTER_HOUR_CHORD,
                            startMs = (i - 1) * intervalMs,
                            durationMs = if (isFinal) 4200L else 3000L,
                            amplitude = if (isFinal) 1.0f else 0.92f,
                            rodIndex = 0,
                            timbre = BellTimbre.HOUR_GONG,
                            isHourStrike = includeHourStrikes,
                            strikeNumber = if (includeHourStrikes) i else 0
                        )
                    )
                }
            }
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 10. Black Forest Cuckoo (Authentic German Wooden Bellows Pipes + Coil Gong)
    // -------------------------------------------------------------------------
    private fun buildBlackForestCuckoo(
        quarter: ChimeQuarter,
        hour12: Int,
        includeMelody: Boolean,
        includeHourStrikes: Boolean
    ): List<BellStrikeEvent> {
        val callCount = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> if (includeMelody) 1 else 0
            ChimeQuarter.HALF_PAST -> if (includeMelody) 2 else 0
            ChimeQuarter.QUARTER_TO -> if (includeMelody) 3 else 0
            ChimeQuarter.ON_THE_HOUR -> when {
                includeHourStrikes -> hour12.coerceIn(1, 12)
                includeMelody -> 2
                else -> 0
            }
        }
        if (callCount <= 0) return emptyList()

        val withGong = (quarter == ChimeQuarter.ON_THE_HOUR && includeHourStrikes)
        val events = mutableListOf<BellStrikeEvent>()
        val callSpacingMs = 1140L

        for (i in 1..callCount) {
            val baseMs = (i - 1) * callSpacingMs
            val isFinal = (i == callCount)

            // High bellows pipe: "Cuck-" (E5)
            events.add(
                BellStrikeEvent(
                    frequenciesHz = listOf(E5),
                    startMs = baseMs,
                    durationMs = 195L,
                    amplitude = 0.90f,
                    rodIndex = 1,
                    timbre = BellTimbre.CUCKOO_PIPE,
                    isHourStrike = withGong,
                    strikeNumber = if (withGong) i else 0
                )
            )
            // Low bellows pipe: "-oo!" (C#5, classic Black Forest minor-third drop)
            events.add(
                BellStrikeEvent(
                    frequenciesHz = listOf(CS5),
                    startMs = baseMs + 245L,
                    durationMs = if (isFinal) 420L else 355L,
                    amplitude = 0.96f,
                    rodIndex = 0,
                    timbre = BellTimbre.CUCKOO_PIPE
                )
            )
            // Authentic Black Forest coiled wire gong resonates with the second syllable on the hour
            if (withGong) {
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = CUCKOO_COIL_GONG,
                        startMs = baseMs + 245L,
                        durationMs = if (isFinal) 2500L else 1700L,
                        amplitude = 0.56f,
                        rodIndex = 0,
                        timbre = BellTimbre.CUCKOO_GONG
                    )
                )
            }
        }
        return events
    }
}
