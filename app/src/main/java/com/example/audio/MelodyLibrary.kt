package com.example.audio

import com.example.model.ChimeQuarter
import com.example.model.ClockMelody

/**
 * Single struck bell event inside a chime melody.
 * [frequenciesHz] holds 1 frequency for single-rod strikes or 2-3 frequencies for chorded strikes (Bim-Bam / Hour Gong).
 * [startMs] is the onset offset from sequence start.
 * [durationMs] is the nominal decay duration before room-acoustics scaling.
 * [rodIndex] maps to the visual chime-rod indicator (0..7).
 */
data class BellStrikeEvent(
    val frequenciesHz: List<Double>,
    val startMs: Long,
    val durationMs: Long,
    val amplitude: Float,
    val rodIndex: Int,
    val isHourStrike: Boolean = false,
    val strikeNumber: Int = 0
)

/**
 * Authentic heritage transcriptions of classic grandfather and mantel clock chimes.
 */
object MelodyLibrary {

    // Musical pitch reference frequencies (Hz) tuned in warm grandfather clock register (E major / C major)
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

    // Deep resonant grandfather clock hour-strike rod chord (E3 + B3 + E4 harmonic fullness)
    private val WESTMINSTER_HOUR_CHORD = listOf(164.81, 246.94, 329.63)
    private val BRIGHT_HOUR_CHORD = listOf(174.61, 261.63, 349.23)
    private val BIM_BAM_HOUR_CHORD = listOf(196.00, 293.66, 392.00)

    fun buildChimeEvents(
        melody: ClockMelody,
        quarter: ChimeQuarter,
        hour12: Int,
        tempo: Float = 1.0f,
        includeMelody: Boolean = true,
        includeHourStrikes: Boolean = (quarter == ChimeQuarter.ON_THE_HOUR)
    ): List<BellStrikeEvent> {
        val safeTempo = tempo.coerceIn(0.7f, 1.35f).toDouble()
        val rawEvents = mutableListOf<BellStrikeEvent>()
        var cursorMs = 0L

        if (includeMelody) {
            val melodyEvents = when (melody) {
                ClockMelody.WESTMINSTER -> buildWestminster(quarter)
                ClockMelody.WHITTINGTON -> buildWhittington(quarter)
                ClockMelody.ST_MICHAEL -> buildStMichael(quarter)
                ClockMelody.BIM_BAM -> buildBimBam(quarter)
            }
            rawEvents.addAll(melodyEvents)
            val lastStart = melodyEvents.maxOfOrNull { it.startMs } ?: 0L
            cursorMs = lastStart + 1850L
        }

        if (quarter == ChimeQuarter.ON_THE_HOUR && includeHourStrikes) {
            val count = hour12.coerceIn(1, 12)
            val strikeChord = when (melody) {
                ClockMelody.WESTMINSTER -> WESTMINSTER_HOUR_CHORD
                ClockMelody.WHITTINGTON, ClockMelody.ST_MICHAEL -> BRIGHT_HOUR_CHORD
                ClockMelody.BIM_BAM -> BIM_BAM_HOUR_CHORD
            }
            val strikeIntervalMs = 1520L
            for (i in 1..count) {
                val isFinal = i == count
                rawEvents.add(
                    BellStrikeEvent(
                        frequenciesHz = strikeChord,
                        startMs = cursorMs + (i - 1) * strikeIntervalMs,
                        durationMs = if (isFinal) 4200L else 3000L,
                        amplitude = if (isFinal) 1.0f else 0.92f,
                        rodIndex = 0,
                        isHourStrike = true,
                        strikeNumber = i
                    )
                )
            }
        }

        if (safeTempo == 1.0) return rawEvents

        // Scale note timing by 1 / tempo; gently adapt note ring duration so slow tempos stay lush
        // and brisk tempos stay clear without muddiness.
        val durationScale = (1.0 / safeTempo).coerceIn(0.82, 1.22)
        return rawEvents.map { ev ->
            ev.copy(
                startMs = (ev.startMs / safeTempo).toLong(),
                durationMs = (ev.durationMs * durationScale).toLong()
            )
        }
    }

    /**
     * Single crisp chime-rod reference tone played when adjusting pitch or acoustics.
     */
    fun buildReferenceTone(melody: ClockMelody): List<BellStrikeEvent> {
        val freqs = when (melody) {
            ClockMelody.WESTMINSTER -> listOf(GS4)
            ClockMelody.WHITTINGTON -> listOf(C5)
            ClockMelody.ST_MICHAEL -> listOf(A4)
            ClockMelody.BIM_BAM -> listOf(E4, G4)
        }
        return listOf(
            BellStrikeEvent(
                frequenciesHz = freqs,
                startMs = 0L,
                durationMs = 2400L,
                amplitude = 0.85f,
                rodIndex = 2
            )
        )
    }

    // -------------------------------------------------------------------------
    // 1. Westminster Quarters (Classic 4-bell phrases: G#4, F#4, E4, B3)
    // -------------------------------------------------------------------------
    private fun buildWestminster(quarter: ChimeQuarter): List<BellStrikeEvent> {
        // Phrase definitions: pairs of (freq, rodIndex)
        val p1 = listOf(GS4 to 3, FS4 to 2, E4 to 1, B3 to 0)
        val p2 = listOf(E4 to 1, GS4 to 3, FS4 to 2, B3 to 0)
        val p3 = listOf(E4 to 1, FS4 to 2, GS4 to 3, E4 to 1)
        val p4 = listOf(GS4 to 3, E4 to 1, FS4 to 2, B3 to 0)
        val p5 = listOf(B3 to 0, FS4 to 2, GS4 to 3, E4 to 1)

        val phrases = when (quarter) {
            ChimeQuarter.QUARTER_PAST -> listOf(p1)
            ChimeQuarter.HALF_PAST -> listOf(p2, p3)
            ChimeQuarter.QUARTER_TO -> listOf(p4, p5, p1)
            ChimeQuarter.ON_THE_HOUR -> listOf(p2, p3, p4, p5)
        }

        val events = mutableListOf<BellStrikeEvent>()
        val beatMs = 660L
        var cursorMs = 0L

        phrases.forEachIndexed { phraseIndex, phrase ->
            val isLastPhrase = phraseIndex == phrases.lastIndex
            phrase.forEachIndexed { idx, (freq, rod) ->
                val isPhraseEnd = idx == phrase.lastIndex
                events.add(
                    BellStrikeEvent(
                        frequenciesHz = listOf(freq),
                        startMs = cursorMs,
                        durationMs = if (isLastPhrase && isPhraseEnd) 3600L else if (isPhraseEnd) 2600L else 2100L,
                        amplitude = if (isPhraseEnd) 0.92f else 0.82f,
                        rodIndex = rod
                    )
                )
                cursorMs += if (isPhraseEnd) (beatMs * 2) else beatMs
            }
            if (!isLastPhrase) {
                cursorMs += 180L
            }
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 2. Whittington Chimes (8-bell cascading Bow Bells melody)
    // -------------------------------------------------------------------------
    private fun buildWhittington(quarter: ChimeQuarter): List<BellStrikeEvent> {
        // 8 bells in C major: C5(7), B4(6), A4(5), G4(4), F4(3), E4(2), D4(1), C4(0)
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
                        durationMs = if (isLastPhrase && isPhraseEnd) 3500L else if (isPhraseEnd) 2500L else 1800L,
                        amplitude = if (isPhraseEnd) 0.9f else 0.78f,
                        rodIndex = rod
                    )
                )
                cursorMs += if (isPhraseEnd) (beatMs * 2) else beatMs
            }
            if (!isLastPhrase) cursorMs += 140L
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
            if (!isLastPhrase) cursorMs += 160L
        }
        return events
    }

    // -------------------------------------------------------------------------
    // 4. Bim-Bam (Classic two-chord German/English mantel clock strike)
    // -------------------------------------------------------------------------
    private fun buildBimBam(quarter: ChimeQuarter): List<BellStrikeEvent> {
        val bimChord = listOf(CS4, E4, A4)   // Warm upper chime chord
        val bamChord = listOf(B3, D4, FS4)   // Warm lower reply chord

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
}
