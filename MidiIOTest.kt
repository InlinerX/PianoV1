package de.pianoflow

import de.pianoflow.data.SeedSongs
import de.pianoflow.io.MidiIO
import org.junit.Assert.*
import org.junit.Test

class MidiIOTest {
    @Test fun roundTripKeepsNotes() {
        for (s in SeedSongs.all) {
            val back = MidiIO.read(MidiIO.write(s), "x", 0)!!
            val a = s.notes.map { listOf(it.midi.toDouble(), it.startBeat, it.durBeats, it.hand.ordinal.toDouble()) }.sortedBy { it[1] * 1000 + it[0] }
            val b = back.notes.map { listOf(it.midi.toDouble(), it.startBeat, it.durBeats, it.hand.ordinal.toDouble()) }.sortedBy { it[1] * 1000 + it[0] }
            assertEquals(s.title, a, b)
            assertEquals(s.bpm, back.bpm)
            assertEquals(s.timeSig, back.timeSig)
        }
    }
}
