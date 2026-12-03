package de.pianoflow

import de.pianoflow.domain.*
import de.pianoflow.ui.sheet.*
import org.junit.Assert.*
import org.junit.Test

class NotationTest {
    private fun n(m: Int, s: Double, d: Double, h: Hand = Hand.RIGHT) = NoteEvent(m, s, d, h)

    @Test fun keyParsing() {
        assertEquals(1, Keys.fifths("G-Dur")); assertEquals(-2, Keys.fifths("B-Dur"))
        assertEquals(0, Keys.fifths("a-Moll")); assertEquals(-1, Keys.fifths("d-Moll"))
        assertEquals("Es-Dur", Keys.name(-3, false)); assertEquals("fis-Moll", Keys.name(3, true))
    }
    @Test fun lyricsFollowRightHandOnsets() {
        val notes = listOf(n(60, 0.0, 1.0), n(62, 1.0, 1.0), n(40, 0.0, 4.0, Hand.LEFT))
        val l = assignLyrics(notes, "Al- le")
        assertEquals(listOf(Lyric(0.0, "Al-"), Lyric(1.0, "le")), l)
        assertEquals("Al- le", lyricsToText(l))
    }
    @Test fun fSharpInGMajorNeedsNoAccidental() {
        val note = n(66, 0.0, 1.0)
        assertTrue(computeAccidentals(listOf(note), false, keyAlterations(1), 4.0).isEmpty())
    }
    @Test fun naturalFInGMajorGetsNatural() {
        val note = n(65, 0.0, 1.0)
        assertEquals(0, computeAccidentals(listOf(note), false, keyAlterations(1), 4.0)[note])
    }
    @Test fun flatKeySpellsBbWithoutAccidental() {
        val note = n(70, 0.0, 1.0)
        assertTrue(computeAccidentals(listOf(note), true, keyAlterations(-1), 4.0).isEmpty())
    }
    @Test fun accidentalOnlyOncePerMeasure() {
        val a = n(61, 0.0, 1.0); val b = n(61, 1.0, 1.0); val c = n(61, 4.0, 1.0)
        val acc = computeAccidentals(listOf(a, b, c), false, keyAlterations(0), 4.0)
        assertEquals(1, acc[a]); assertNull(acc[b]); assertEquals(1, acc[c])
    }
    @Test fun emptyMeasureGivesWholeRest() {
        val r = computeRests(listOf(n(60, 0.0, 4.0)), 4.0, 2)
        assertEquals(1, r.size); assertTrue(r[0].whole); assertEquals(1, r[0].measure)
    }
    @Test fun gapGivesRest() {
        val r = computeRests(listOf(n(60, 0.0, 1.0), n(62, 3.0, 1.0)), 4.0, 1)
        assertEquals(1, r.size); assertEquals(2.0, r[0].len, 1e-9); assertEquals(1.0, r[0].start, 1e-9)
    }
    @Test fun handWithoutNotesGetsNoRests() {
        assertTrue(computeRests(listOf(n(60, 0.0, 4.0)), 4.0, 1).none { it.hand == Hand.LEFT })
    }

    @Test fun noteAcrossBarlineIsSplitAndTied() {
        val e = engrave(listOf(n(60, 3.0, 2.0)), 4.0)
        assertEquals(2, e.size)
        assertEquals(1.0, e[0].dur, 1e-9); assertTrue(e[0].tieOut); assertFalse(e[0].tieIn)
        assertEquals(4.0, e[1].start, 1e-9); assertEquals(1.0, e[1].dur, 1e-9); assertTrue(e[1].tieIn)
    }
    @Test fun eighthsInOneBeatAreBeamed() {
        val e = engrave(listOf(n(60, 0.0, 0.5), n(62, 0.5, 0.5), n(64, 1.0, 0.5), n(65, 1.5, 0.5)), 4.0)
        val g = computeBeams(e, false)
        assertEquals(2, g.size); assertEquals(2, g[0].items.size)
    }
    @Test fun chordsAndQuartersAreNotBeamed() {
        val e = engrave(listOf(n(60, 0.0, 0.5), n(64, 0.0, 0.5), n(62, 0.5, 0.5), n(65, 1.0, 1.0)), 4.0)
        assertTrue(computeBeams(e, false).isEmpty())
    }

    @Test fun repeatSectionIsPlayedTwice() {
        val song = Song("t", "t", "", "", "x", 100, "4/4", "C-Dur",
            listOf(n(60, 0.0, 4.0), n(62, 4.0, 4.0), n(64, 8.0, 4.0)), 0, "", emptyList(), 1, 1)
        val u = unfoldRepeats(song, 4.0)
        assertEquals(listOf(60, 62, 62, 64), u.map { it.midi })
        assertEquals(12.0, u.last().startBeat, 1e-9)
    }
}
