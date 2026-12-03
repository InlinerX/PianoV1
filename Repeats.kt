package de.pianoflow.domain

/** Noten fürs Abspielen: der Wiederholungsabschnitt wird einmal doppelt gespielt. */
fun unfoldRepeats(song: Song, beatsPerMeasure: Double): List<NoteEvent> {
    val from = song.repeatFrom; val to = song.repeatTo
    if (from == null || to == null || to < from || from < 0) return song.notes
    val s = from * beatsPerMeasure
    val e = (to + 1) * beatsPerMeasure
    val len = e - s
    val out = ArrayList<NoteEvent>()
    for (n in song.notes) out += if (n.startBeat < e - 1e-9) n else n.copy(startBeat = n.startBeat + len)
    for (n in song.notes) if (n.startBeat >= s - 1e-9 && n.startBeat < e - 1e-9) out += n.copy(startBeat = n.startBeat + len)
    return out.sortedBy { it.startBeat }
}
