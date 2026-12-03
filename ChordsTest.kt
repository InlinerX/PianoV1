package de.pianoflow

import de.pianoflow.domain.*
import org.junit.Assert.*
import org.junit.Test

class ChordsTest {
    private fun n(m: Int, s: Double, d: Double, h: Hand = Hand.RIGHT) = NoteEvent(m, s, d, h)
    private fun song(notes: List<NoteEvent>, key: String = "C-Dur") = Song("t", "t", "", "", "x", 100, "4/4", key, notes, 0)

    @Test fun suggestFindsTonicAndDominant() {
        // C E G (C-Dur), danach G H D (G-Dur)
        val s = song(listOf(n(60, 0.0, 1.0), n(64, 1.0, 1.0), n(67, 2.0, 1.0), n(67, 4.0, 1.0), n(71, 5.0, 1.0), n(62, 6.0, 1.0)))
        val c = Chords.suggest(s, 4.0)
        assertEquals("C", c.first().symbol)
        assertTrue(c.any { it.symbol == "G" || it.symbol == "G7" })
    }
    @Test fun textRoundTrip() {
        val chords = listOf(ChordMark(0.0, "C"), ChordMark(4.0, "G7"), ChordMark(8.0, "Am"), ChordMark(10.0, "F"))
        val text = Chords.toText(chords, 4.0, 4)
        assertEquals("C | G7 | Am F | -", text)
        assertEquals(chords, Chords.fromText(text, 4.0))
    }
    @Test fun textAtBeat() {
        assertEquals(listOf(ChordMark(1.5, "Am")), Chords.fromText("Am@1.5", 4.0))
    }
    @Test fun germanNames() {
        assertEquals("H", Chords.fromXml("B", 0, "major"))
        assertEquals("B", Chords.fromXml("B", -1, "major"))
        assertEquals("Fism", Chords.fromXml("F", 1, "minor"))
        assertEquals("Es7", Chords.fromXml("E", -1, "dominant"))
        val p = Chords.parse("Cis7")!!
        assertEquals('C', p.step); assertEquals(1, p.alter); assertEquals("dominant", p.kind)
        val b = Chords.parse("B")!!; assertEquals(-1, b.alter)
        val h = Chords.parse("Hm")!!; assertEquals('B', h.step); assertEquals(0, h.alter); assertEquals("minor", h.kind)
        val sus = Chords.parse("Esus4")!!; assertEquals('E', sus.step); assertEquals(0, sus.alter)
    }
    @Test fun insertAndDeleteMeasureInText() {
        assertEquals("C | - | G", Chords.insertMeasure("C | G", 1))
        assertEquals("C | G", Chords.deleteMeasure("C | - | G", 1))
    }
}
