package de.pianoflow

import de.pianoflow.domain.*
import de.pianoflow.learn.PlayAlongSession
import org.junit.Assert.*
import org.junit.Test

class PlayAlongTest {
    private fun song() = Song("t", "t", "", "", "x", 100, "4/4", "C-Dur",
        listOf(NoteEvent(60, 0.0, 1.0, Hand.RIGHT), NoteEvent(62, 1.0, 1.0, Hand.RIGHT)), 0)

    @Test fun hitThenMissThenFinished() {
        val p = PlayAlongSession(song(), setOf(Hand.RIGHT))
        p.onFrame(setOf(60), setOf(60), 0.0); p.onFrame(setOf(60), setOf(60), 0.1)
        assertEquals(1, p.hits)
        p.onFrame(emptySet(), emptySet(), 2.0)
        assertEquals(1, p.misses); assertTrue(p.finished); assertEquals(50, p.accuracy)
    }
    @Test fun wrongStrongNoteCountsAsExtra() {
        val p = PlayAlongSession(song(), setOf(Hand.RIGHT))
        p.onFrame(setOf(70), setOf(70), 0.0)
        assertEquals(1, p.extras)
    }
    @Test fun lateNoteOutsideWindowIsNotAHit() {
        val p = PlayAlongSession(song(), setOf(Hand.RIGHT))
        p.onFrame(setOf(60), setOf(60), 0.8); p.onFrame(setOf(60), setOf(60), 0.9)
        assertEquals(0, p.hits); assertEquals(1, p.misses)
    }
}
