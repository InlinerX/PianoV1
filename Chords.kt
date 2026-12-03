package de.pianoflow.domain

import kotlin.math.*

/** Akkordsymbol ab Beat `startBeat`. */
data class ChordMark(val startBeat: Double, val symbol: String)

fun beatsPerMeasure(sig: String): Double {
    val p = sig.split("/")
    return (p.getOrNull(0)?.toDoubleOrNull() ?: 4.0) * 4.0 / (p.getOrNull(1)?.toDoubleOrNull() ?: 4.0)
}

fun measureCountOf(notes: List<NoteEvent>, bpm: Double): Int =
    ceil((notes.maxOfOrNull { it.startBeat + it.durBeats } ?: bpm) / bpm - 1e-9).toInt().coerceAtLeast(1)

fun Song.withAutoChords(): Song = if (chords.isEmpty()) copy(chords = Chords.suggest(this, beatsPerMeasure(timeSig))) else this

internal class ParsedChord(val step: Char, val alter: Int, val kind: String)

/** Akkorde: Erkennung aus den Noten, Text <-> Akkordliste, MusicXML-Namen. Deutsche Schreibweise (H = B-Dur, B = B♭). */
object Chords {
    private val SHARP_NAMES = arrayOf("C", "Cis", "D", "Dis", "E", "F", "Fis", "G", "Gis", "A", "Ais", "H")
    private val FLAT_NAMES = arrayOf("C", "Des", "D", "Es", "E", "F", "Ges", "G", "As", "A", "B", "H")
    private fun rootName(pc: Int, flats: Boolean) = (if (flats) FLAT_NAMES else SHARP_NAMES)[((pc % 12) + 12) % 12]

    private class Cand(val root: Int, val intervals: IntArray, val suffix: String, val prior: Double)

    private fun candidates(tonic: Int, minor: Boolean): List<Cand> {
        val maj = intArrayOf(0, 4, 7); val min = intArrayOf(0, 3, 7); val dom = intArrayOf(0, 4, 7, 10)
        val l = if (!minor) listOf(
            Cand(tonic, maj, "", 0.15), Cand(tonic + 2, min, "m", 0.0), Cand(tonic + 4, min, "m", 0.0), Cand(tonic + 5, maj, "", 0.1),
            Cand(tonic + 7, maj, "", 0.1), Cand(tonic + 7, dom, "7", 0.05), Cand(tonic + 9, min, "m", 0.05))
        else listOf(
            Cand(tonic, min, "m", 0.15), Cand(tonic + 5, min, "m", 0.1), Cand(tonic + 7, maj, "", 0.1), Cand(tonic + 7, dom, "7", 0.08),
            Cand(tonic + 8, maj, "", 0.05), Cand(tonic + 3, maj, "", 0.05), Cand(tonic + 10, maj, "", 0.03))
        return l.map { Cand(((it.root % 12) + 12) % 12, it.intervals, it.suffix, it.prior) }
    }

    /** Schlägt Akkorde passend zur Tonart vor (Dreiklänge der Tonleiter + Dominantseptakkord), höchstens zwei Wechsel pro Takt. */
    fun suggest(song: Song, bpm: Double): List<ChordMark> {
        if (song.notes.isEmpty()) return emptyList()
        val fifths = Keys.fifths(song.key); val minor = Keys.isMinor(song.key)
        val tonic = if (minor) ((fifths * 7 + 9) % 12 + 12) % 12 else ((fifths * 7) % 12 + 12) % 12
        val flats = fifths < 0
        val cands = candidates(tonic, minor)
        val total = song.notes.maxOf { it.startBeat + it.durBeats }
        val seg = if (bpm >= 4.0 - 1e-9) bpm / 2 else bpm
        val nSeg = ceil(total / seg - 1e-9).toInt().coerceAtLeast(1)
        val scores = Array(nSeg) { DoubleArray(cands.size) }
        val wsum = DoubleArray(nSeg)
        for (n in song.notes) {
            val end = n.startBeat + n.durBeats
            val first = floor(n.startBeat / seg + 1e-9).toInt().coerceIn(0, nSeg - 1)
            val last = floor((end - 1e-9) / seg).toInt().coerceIn(first, nSeg - 1)
            for (k in first..last) {
                val s = k * seg; val e = s + seg
                val ov = min(e, end) - max(s, n.startBeat)
                if (ov <= 1e-9) continue
                var w = ov
                if (abs(n.startBeat - s) < 1e-9) w *= 1.5
                if (n.hand == Hand.LEFT) w *= 1.3
                wsum[k] += w
                val pc = n.midi % 12
                for (c in cands.indices) {
                    val rel = ((pc - cands[c].root) % 12 + 12) % 12
                    scores[k][c] += if (cands[c].intervals.contains(rel)) w * (if (rel == 0) 1.2 else 1.0) else -0.6 * w
                }
            }
        }
        val out = ArrayList<ChordMark>()
        var prev = -1
        for (k in 0 until nSeg) {
            if (wsum[k] <= 1e-9) continue
            fun v(c: Int) = scores[k][c] + cands[c].prior * wsum[k]
            var best = 0
            for (c in cands.indices) if (v(c) > v(best)) best = c
            val chosen = if (prev >= 0 && v(prev) >= v(best) - 0.25 * wsum[k]) prev else best
            if (chosen != prev) { out += ChordMark(k * seg, rootName(cands[chosen].root, flats) + cands[chosen].suffix); prev = chosen }
        }
        return out
    }

    internal fun parse(sym: String): ParsedChord? {
        val t = sym.trim()
        if (t.isEmpty()) return null
        var step = t[0].uppercaseChar()
        if (step !in 'A'..'H') return null
        val rest = t.substring(1)
        var alter = 0; var i = 1
        when {
            rest.startsWith("is") -> { alter = 1; i = 3 }
            rest.startsWith("sus") -> {}
            rest.startsWith("es") -> { alter = -1; i = 3 }
            rest.startsWith("s") && (step == 'E' || step == 'A') -> { alter = -1; i = 2 }
            rest.startsWith("#") -> { alter = 1; i = 2 }
            rest.startsWith("b") -> { alter = -1; i = 2 }
        }
        if (step == 'H') step = 'B' else if (step == 'B' && alter == 0 && i == 1) alter = -1   // deutsch: B = B♭, H = B
        val kind = when (t.substring(i)) {
            "" -> "major"; "m", "min", "-" -> "minor"; "7" -> "dominant"; "maj7", "M7" -> "major-seventh"
            "m7" -> "minor-seventh"; "dim", "°" -> "diminished"; "aug", "+" -> "augmented"
            "sus4" -> "suspended-fourth"; "sus2" -> "suspended-second"; "6" -> "major-sixth"; "m6" -> "minor-sixth"; "9" -> "dominant-ninth"
            else -> "major"
        }
        return ParsedChord(step, alter, kind)
    }

    /** MusicXML <root-step>/<root-alter>/<kind> -> Symbol. */
    fun fromXml(step: String, alter: Int, kind: String): String {
        val s = step.trim().firstOrNull()?.uppercaseChar() ?: return ""
        val root = when {
            s == 'B' && alter == 0 -> "H"
            s == 'B' && alter == -1 -> "B"
            alter == 1 -> "${s}is"
            alter == -1 -> if (s == 'E' || s == 'A') "${s}s" else "${s}es"
            else -> "$s"
        }
        val suffix = when (kind.trim()) {
            "minor" -> "m"; "dominant" -> "7"; "major-seventh" -> "maj7"; "minor-seventh" -> "m7"; "diminished" -> "dim"
            "augmented" -> "aug"; "suspended-fourth" -> "sus4"; "suspended-second" -> "sus2"; "major-sixth" -> "6"
            "minor-sixth" -> "m6"; "dominant-ninth" -> "9"; else -> ""
        }
        return root + suffix
    }

    private fun fmt(b: Double) = if (abs(b - round(b)) < 1e-9) round(b).toInt().toString() else b.toString()

    /** Textform: Takte durch "|" getrennt, Akkorde im Takt gleichmäßig verteilt; "-" = kein Akkord; "Am@1.5" = Akkord auf Schlag 1.5. */
    fun toText(chords: List<ChordMark>, bpm: Double, measures: Int): String {
        val n = max(measures, (chords.maxOfOrNull { floor(it.startBeat / bpm + 1e-9).toInt() + 1 } ?: 0))
        return (0 until n).joinToString(" | ") { m ->
            val inM = chords.filter { floor(it.startBeat / bpm + 1e-9).toInt() == m }.sortedBy { it.startBeat }
            if (inM.isEmpty()) "-" else {
                val even = inM.withIndex().all { (j, c) -> abs(c.startBeat - m * bpm - j * bpm / inM.size) < 1e-6 }
                if (even) inM.joinToString(" ") { it.symbol } else inM.joinToString(" ") { "${it.symbol}@${fmt(it.startBeat - m * bpm)}" }
            }
        }
    }

    fun fromText(text: String, bpm: Double): List<ChordMark> {
        val out = ArrayList<ChordMark>()
        text.split("|").forEachIndexed { m, part ->
            val tokens = part.trim().split(Regex("\\s+")).filter { it.isNotEmpty() && it != "-" }
            tokens.forEachIndexed { j, tok ->
                val at = tok.indexOf('@')
                if (at > 0) { val b = tok.substring(at + 1).toDoubleOrNull(); if (b != null) out += ChordMark(m * bpm + b, tok.substring(0, at)) }
                else out += ChordMark(m * bpm + j * bpm / tokens.size, tok)
            }
        }
        return out.sortedBy { it.startBeat }
    }

    fun insertMeasure(text: String, idx: Int): String {
        val parts = text.split("|").map { it.trim() }.toMutableList()
        while (parts.size < idx) parts += "-"
        parts.add(idx.coerceAtMost(parts.size), "-")
        return parts.joinToString(" | ")
    }

    fun deleteMeasure(text: String, idx: Int): String {
        val parts = text.split("|").map { it.trim() }.toMutableList()
        if (idx in parts.indices) parts.removeAt(idx)
        return parts.joinToString(" | ")
    }
}
