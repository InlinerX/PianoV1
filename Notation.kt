package de.pianoflow.ui.sheet

import de.pianoflow.domain.*
import kotlin.math.*

/** Notenname: letter 0..6 = C D E F G A B, alter −1/0/+1. */
internal class Spelled(val letter: Int, val alter: Int, val octave: Int) {
    val diatonic: Int get() = octave * 7 + letter
}

private val SHARP_SP = arrayOf(0 to 0, 0 to 1, 1 to 0, 1 to 1, 2 to 0, 3 to 0, 3 to 1, 4 to 0, 4 to 1, 5 to 0, 5 to 1, 6 to 0)
private val FLAT_SP = arrayOf(0 to 0, 1 to -1, 1 to 0, 2 to -1, 2 to 0, 3 to 0, 4 to -1, 4 to 0, 5 to -1, 5 to 0, 6 to -1, 6 to 0)

internal fun spell(midi: Int, flats: Boolean): Spelled {
    val (l, a) = (if (flats) FLAT_SP else SHARP_SP)[midi % 12]
    return Spelled(l, a, midi / 12 - 1)
}

private val SHARP_ORDER = intArrayOf(3, 0, 4, 1, 5, 2, 6) // F C G D A E B
private val FLAT_ORDER = intArrayOf(6, 2, 5, 1, 4, 0, 3)  // B E A D G C F

/** Vorzeichen der Tonart je Buchstabe (C..B). */
internal fun keyAlterations(fifths: Int): IntArray {
    val a = IntArray(7)
    if (fifths > 0) for (i in 0 until min(fifths, 7)) a[SHARP_ORDER[i]] = 1
    if (fifths < 0) for (i in 0 until min(-fifths, 7)) a[FLAT_ORDER[i]] = -1
    return a
}

/** Linienposition (0 = unterste Linie, halbe Linienabstände) der Vorzeichen im Violin-/Bassschlüssel. */
internal fun keySigPositions(fifths: Int, bass: Boolean): List<Int> {
    val sharpT = listOf(8, 5, 9, 6, 3, 7, 4); val flatT = listOf(4, 7, 3, 6, 2, 5, 1)
    val sharpB = listOf(6, 3, 7, 4, 1, 5, 2); val flatB = listOf(2, 5, 1, 4, 0, 3, -1)
    val n = min(abs(fifths), 7)
    val l = if (fifths > 0) (if (bass) sharpB else sharpT) else (if (bass) flatB else flatT)
    return l.take(n)
}

/** Welche Note braucht ein Vorzeichen (♯ ♭ ♮)? Wert = anzuzeigende Veränderung (−1/0/+1). Taktweise zurückgesetzt. */
internal fun computeAccidentals(notes: List<NoteEvent>, flats: Boolean, keyAlt: IntArray, bpm: Double): Map<NoteEvent, Int> {
    val out = HashMap<NoteEvent, Int>()
    for (hand in Hand.values()) {
        val state = HashMap<Int, Int>()
        var curM = -1
        for (n in notes.filter { it.hand == hand }.sortedBy { it.startBeat }) {
            val m = floor(n.startBeat / bpm + 1e-9).toInt()
            if (m != curM) { state.clear(); curM = m }
            val sp = spell(n.midi, flats)
            val key = sp.diatonic
            val cur = state[key] ?: keyAlt[sp.letter]
            if (sp.alter != cur) { out[n] = sp.alter; state[key] = sp.alter }
        }
    }
    return out
}

internal class RestMark(val hand: Hand, val measure: Int, val start: Double, val len: Double, val whole: Boolean)

/** Pausen = Lücken in einer Hand (nur für Hände, die im Lied überhaupt vorkommen). */
internal fun computeRests(notes: List<NoteEvent>, bpm: Double, measures: Int): List<RestMark> {
    val out = ArrayList<RestMark>()
    val min = 0.25 - 1e-6
    for (hand in Hand.values()) {
        val hn = notes.filter { it.hand == hand }
        if (hn.isEmpty()) continue
        for (m in 0 until measures) {
            val ms = m * bpm; val me = ms + bpm
            val iv = hn.mapNotNull { n ->
                val s = max(n.startBeat, ms); val e = min(n.startBeat + n.durBeats, me)
                if (e - s > 1e-6) (s - ms) to (e - ms) else null
            }.sortedBy { it.first }
            var t = 0.0
            val gaps = ArrayList<Pair<Double, Double>>()
            for ((s, e) in iv) { if (s - t > min) gaps += t to s; t = max(t, e) }
            if (bpm - t > min) gaps += t to bpm
            if (gaps.size == 1 && gaps[0].first < 1e-6 && bpm - gaps[0].second < 1e-6) {
                out += RestMark(hand, m, 0.0, bpm, true); continue
            }
            for ((s, e) in gaps) {
                var p = s
                while (e - p > min) {
                    val len = listOf(4.0, 2.0, 1.0, 0.5, 0.25).first { it <= e - p + 1e-6 }
                    out += RestMark(hand, m, p, len, false); p += len
                }
            }
        }
    }
    return out
}

/** Ein gezeichneter Notenkopf: Noten über Taktgrenzen werden geteilt und mit Haltebogen verbunden. */
internal class Engraved(val note: NoteEvent, val start: Double, val dur: Double, val tieIn: Boolean, val tieOut: Boolean)

internal fun engrave(notes: List<NoteEvent>, bpm: Double): List<Engraved> {
    val out = ArrayList<Engraved>()
    for (n in notes) {
        val end = n.startBeat + n.durBeats
        var cur = n.startBeat
        while (cur < end - 1e-6) {
            val mEnd = (floor(cur / bpm + 1e-9) + 1) * bpm
            val segEnd = min(end, mEnd)
            out += Engraved(n, cur, segEnd - cur, cur > n.startBeat + 1e-9, segEnd < end - 1e-6)
            cur = segEnd
        }
    }
    return out
}

internal class BeamGroup(val items: List<Engraved>, val up: Boolean)

/** Balken für aufeinanderfolgende Achtel/16tel (Einzelnoten, je eine Hand, innerhalb eines Schlags). */
internal fun computeBeams(eng: List<Engraved>, flats: Boolean): List<BeamGroup> {
    val out = ArrayList<BeamGroup>()
    for (hand in Hand.values()) {
        val single = eng.filter { it.note.hand == hand && !it.tieIn && !it.tieOut && it.dur < 1.0 - 1e-6 && it.dur > 0.25 - 1e-6 }
            .groupBy { it.start }.filter { it.value.size == 1 }.map { it.value[0] }.sortedBy { it.start }
        var run = ArrayList<Engraved>()
        fun flush() {
            if (run.size >= 2) {
                val ref = if (hand == Hand.LEFT) 18 else 30
                val avg = run.map { spell(it.note.midi, flats).diatonic - ref }.average()
                out += BeamGroup(run.toList(), avg < 4)
            }
            run = ArrayList()
        }
        for (e in single) {
            val last = run.lastOrNull()
            if (last != null && (abs(last.start + last.dur - e.start) > 1e-6 || floor(last.start + 1e-9) != floor(e.start + 1e-9))) flush()
            run.add(e)
        }
        flush()
    }
    return out
}
