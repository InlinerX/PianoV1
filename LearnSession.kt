package de.pianoflow.learn

import de.pianoflow.domain.*
import kotlin.math.floor
import kotlin.math.min

data class LearnStep(val beat: Double, val notes: List<NoteEvent>) { val midis: Set<Int> = notes.map { it.midi }.toSet() }
data class LearnUpdate(val advanced: Boolean, val mistakes: List<Int>, val finished: Boolean)

/**
 * Warte-Modus: Die App wartet, bis alle erwarteten Töne des aktuellen Schritts (Akkord/beide Hände) in
 * `confirmFrames` aufeinanderfolgenden Mikrofon-Frames erkannt wurden, markiert sie dann als richtig und geht weiter.
 * Unsichere Erkennung führt nie zu einer Markierung. Falsche Töne zählen erst nach `wrongFrames` Frames mit hoher Stärke.
 * Noch NICHT enthalten: Taktprüfung (zu früh/zu spät), Tempo, Metronom.
 */
class LearnSession(song: Song, hands: Set<Hand>, private val confirmFrames: Int = 2, private val wrongFrames: Int = 3,
                   private val beatsPerMeasure: Double = 4.0) {
    val steps: List<LearnStep> = song.notes.filter { it.hand in hands }.groupBy { it.startBeat }.toSortedMap().map { (b, l) -> LearnStep(b, l) }
    var index = 0; private set
    val confirmed = LinkedHashSet<NoteEvent>()
    val mistakes = ArrayList<Pair<Int, Int>>() // (Schrittindex, MIDI)
    val finished: Boolean get() = index >= steps.size

    /** Takt-Wiederholung (0-basiert) und Tempo-Prüfung (nur wenn onFrame eine Uhrzeit bekommt). */
    var loopMeasure: Int? = null
    var tempoBpm = 100
    var skipped = 0; private set
    var lateCount = 0; private set
    var earlyCount = 0; private set
    var lastTiming: Double? = null; private set   // > 0 = zu spät, < 0 = zu früh (in Schlägen, relativ zum Vorschritt)
    private var prevT = -1L
    private var prevBeat = 0.0

    private fun measureOf(i: Int) = floor(steps[i].beat / beatsPerMeasure + 1e-9).toInt()
    private fun firstIndexOfMeasure(m: Int): Int {
        if (steps.isEmpty()) return 0
        val i = steps.indexOfFirst { it.beat >= m * beatsPerMeasure - 1e-9 }
        return if (i < 0) steps.size - 1 else i
    }
    fun currentMeasure(): Int = if (steps.isEmpty()) 0 else measureOf(min(index, steps.lastIndex))
    fun maxMeasure(): Int = if (steps.isEmpty()) 0 else measureOf(steps.lastIndex)

    /** Springt an den Anfang des Takts m (0-basiert); Markierungen ab diesem Takt werden gelöscht. */
    fun seekMeasure(m: Int) {
        val mm = m.coerceIn(0, maxMeasure())
        index = firstIndexOfMeasure(mm)
        confirmed.removeAll { it.startBeat >= mm * beatsPerMeasure - 1e-9 }
        okRun = 0; wrongRun.clear(); needFresh.clear(); ignore.clear(); prevT = -1L
    }

    private var okRun = 0
    private val wrongRun = HashMap<Int, Int>()
    private val needFresh = HashSet<Int>()   // gleicher Ton wie im Vorschritt: muss erst zwischendurch verschwinden
    private val ignore = HashSet<Int>()      // Nachklang des Vorschritts
    private val overtoneDiffs = setOf(12, 19, 24, 28, 31, 34, 36)

    fun onFrame(all: Set<Int>, strong: Set<Int>, nowMs: Long = -1L, onset: Boolean = false): LearnUpdate {
        if (finished) return LearnUpdate(false, emptyList(), true)
        if (onset) needFresh.clear()   // neuer Anschlag erkannt (Lautstärkesprung): gleicher Ton darf erneut zählen
        val step = steps[index]
        needFresh.retainAll(all); ignore.retainAll(all)
        okRun = if (step.midis.all { it in all && it !in needFresh }) okRun + 1 else 0
        val wrongNow = strong.filter { m -> m !in step.midis && m !in ignore && step.midis.none { e -> (m - e) in overtoneDiffs } }.toSet()
        wrongRun.keys.retainAll(wrongNow)
        val fresh = ArrayList<Int>()
        for (m in wrongNow) { val c = (wrongRun[m] ?: 0) + 1; wrongRun[m] = c; if (c == wrongFrames) fresh += m }
        fresh.forEach { mistakes += index to it }
        if (okRun >= confirmFrames) { advance(true, nowMs); return LearnUpdate(true, fresh, finished) }
        return LearnUpdate(false, fresh, false)
    }

    fun skip() { if (!finished) { skipped++; prevT = -1L; advance(false, -1L) } }

    fun restart() { index = 0; skipped = 0; lateCount = 0; earlyCount = 0; lastTiming = null; prevT = -1L; confirmed.clear(); mistakes.clear(); okRun = 0; wrongRun.clear(); needFresh.clear(); ignore.clear() }

    private fun advance(confirm: Boolean, nowMs: Long) {
        val prev = steps[index].midis
        if (confirm) {
            confirmed += steps[index].notes
            if (nowMs >= 0) {
                if (prevT >= 0) {
                    val d = (nowMs - prevT) / 1000.0 * tempoBpm / 60.0 - (steps[index].beat - prevBeat)
                    lastTiming = d
                    if (d > 0.5) lateCount++ else if (d < -0.5) earlyCount++
                }
                prevT = nowMs; prevBeat = steps[index].beat
            }
        }
        index++; okRun = 0; wrongRun.clear(); needFresh.clear(); ignore.clear()
        loopMeasure?.let { lm ->
            if (finished || measureOf(index) != lm) {
                confirmed.removeAll { it.startBeat >= lm * beatsPerMeasure - 1e-9 && it.startBeat < (lm + 1) * beatsPerMeasure - 1e-9 }
                index = firstIndexOfMeasure(lm); prevT = -1L
            }
        }
        if (!finished) { val next = steps[index].midis; needFresh += next.intersect(prev); ignore += prev - next }
    }
}
