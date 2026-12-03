package de.pianoflow.learn

import de.pianoflow.domain.*

class PlayAlongUpdate(val changed: Boolean)

/**
 * Tempo-Modus (ohne Warten): Die Zeit läuft im eingestellten Tempo (Metronom). Jeder Anschlag hat ein Zeitfenster von
 * ±`tol` Schlägen. Töne im Fenster = Treffer, Fenster vorbei ohne Treffer = verpasst, starke Töne, die gerade nicht
 * erwartet werden = Zusatzton. Der Aufrufer liefert die aktuelle Position in Schlägen (negativ = Vorzähler).
 */
class PlayAlongSession(song: Song, hands: Set<Hand>, private val tol: Double = 0.5) {
    class Step(val beat: Double, val notes: List<NoteEvent>) {
        val midis: Set<Int> = notes.map { it.midi }.toSet()
        val maxDur: Double = notes.maxOf { it.durBeats }
    }

    val steps: List<Step> = song.notes.filter { it.hand in hands }.groupBy { it.startBeat }.toSortedMap().map { (b, l) -> Step(b, l) }
    val confirmed = LinkedHashSet<NoteEvent>()
    val missedNotes = LinkedHashSet<NoteEvent>()
    var hits = 0; private set
    var misses = 0; private set
    var extras = 0; private set
    var finished = false; private set
    private val ok = IntArray(steps.size)
    private val done = BooleanArray(steps.size)
    private var nextCheck = 0
    private var lastExtraBeat = -10.0

    val accuracy: Int get() = if (hits + misses == 0) 0 else 100 * hits / (hits + misses)

    @Synchronized fun reset() {
        confirmed.clear(); missedNotes.clear(); hits = 0; misses = 0; extras = 0; finished = false
        ok.fill(0); done.fill(false); nextCheck = 0; lastExtraBeat = -10.0
    }

    @Synchronized fun onFrame(all: Set<Int>, strong: Set<Int>, beatNow: Double): PlayAlongUpdate {
        if (finished) return PlayAlongUpdate(false)
        var changed = false
        // Treffer: Schritte, deren Zeitfenster gerade offen ist
        for (i in nextCheck until steps.size) {
            val st = steps[i]
            if (st.beat - tol > beatNow) break
            if (!done[i] && beatNow <= st.beat + tol && all.containsAll(st.midis)) {
                ok[i]++
                if (ok[i] >= 2) { done[i] = true; hits++; confirmed += st.notes; changed = true }
            }
        }
        // verpasst: Fenster vorbei
        while (nextCheck < steps.size && steps[nextCheck].beat + tol < beatNow) {
            if (!done[nextCheck]) { done[nextCheck] = true; misses++; missedNotes += steps[nextCheck].notes; changed = true }
            nextCheck++
        }
        // Zusatzton: stark erkannt, aber in keinem aktuellen Schritt (inkl. nachklingender Noten) erwartet
        if (strong.isNotEmpty() && beatNow >= -tol) {
            val expected = HashSet<Int>()
            for (k in maxOf(0, nextCheck - 8) until steps.size) {
                val st = steps[k]
                if (st.beat - tol > beatNow) break
                if (beatNow <= st.beat + st.maxDur + tol) expected += st.midis
            }
            val wrong = strong - expected
            if (wrong.isNotEmpty() && beatNow - lastExtraBeat > 0.5) { extras += wrong.size; lastExtraBeat = beatNow; changed = true }
        }
        if (nextCheck >= steps.size) finished = true
        return PlayAlongUpdate(changed)
    }
}
