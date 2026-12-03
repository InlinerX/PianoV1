package de.pianoflow.domain

import kotlin.math.abs
import kotlin.math.max

/** Bewertet anhand tatsächlicher Noteninhalte: Polyphonie, Dichte, Sprünge, Hände, Vorzeichen. */
object DifficultyCalculator {
    private val black = setOf(1, 3, 6, 8, 10)

    fun score(s: Song): Double {
        if (s.notes.isEmpty()) return 0.0
        val maxPoly = s.notes.maxOf { n ->
            s.notes.count { it.startBeat < n.startBeat + n.durBeats && it.startBeat + it.durBeats > n.startBeat && it.startBeat <= n.startBeat }
        }
        val totalBeats = max(1.0, s.notes.maxOf { it.startBeat + it.durBeats })
        val notesPerSec = s.notes.size / totalBeats * s.bpm / 60.0
        val leap = s.notes.filter { it.hand == Hand.RIGHT }.sortedBy { it.startBeat }
            .zipWithNext { a, b -> abs(a.midi - b.midi) }.maxOrNull() ?: 0
        val hands = if (s.notes.map { it.hand }.toSet().size > 1) 1.0 else 0.0
        val accRatio = s.notes.count { it.midi % 12 in black }.toDouble() / s.notes.size
        return (maxPoly - 1) * 1.0 + notesPerSec * 0.8 + leap / 12.0 + hands + accRatio * 3.0
    }

    fun rate(s: Song): Difficulty = when {
        score(s) < 4.0 -> Difficulty.EASY
        score(s) < 6.0 -> Difficulty.MEDIUM
        else -> Difficulty.HARD
    }
}
