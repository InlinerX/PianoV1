package de.pianoflow

import de.pianoflow.domain.*
import de.pianoflow.learn.LearnSession
import org.junit.Assert.*
import org.junit.Test

class LearnSessionTest {
    private fun song(vararg m: Int) = Song("t", "t", "", "", "x", 100, "4/4", "C",
        m.mapIndexed { i, x -> NoteEvent(x, i.toDouble(), 1.0, Hand.RIGHT) }, 0)
    private val none = emptySet<Int>()

    @Test fun confirmsAfterTwoFrames() {
        val s = LearnSession(song(60, 64), setOf(Hand.RIGHT))
        assertFalse(s.onFrame(setOf(60), setOf(60)).advanced)
        assertTrue(s.onFrame(setOf(60), setOf(60)).advanced)
        assertEquals(1, s.confirmed.size)
    }
    @Test fun sustainOfPreviousNoteIsNotAMistake() {
        val s = LearnSession(song(60, 64), setOf(Hand.RIGHT))
        s.onFrame(setOf(60), setOf(60)); s.onFrame(setOf(60), setOf(60))
        repeat(4) { assertTrue(s.onFrame(setOf(60), setOf(60)).mistakes.isEmpty()) }
        assertEquals(0, s.mistakes.size)
    }
    @Test fun wrongNoteReportedAfterThreeStrongFrames() {
        val s = LearnSession(song(60), setOf(Hand.RIGHT))
        s.onFrame(setOf(62), setOf(62)); s.onFrame(setOf(62), setOf(62))
        assertEquals(listOf(62), s.onFrame(setOf(62), setOf(62)).mistakes)
        assertEquals(0, s.confirmed.size)
    }
    @Test fun repeatedNoteNeedsNewOnset() {
        val s = LearnSession(song(60, 60), setOf(Hand.RIGHT))
        s.onFrame(setOf(60), setOf(60)); s.onFrame(setOf(60), setOf(60))
        repeat(3) { assertFalse(s.onFrame(setOf(60), setOf(60)).advanced) }
        s.onFrame(none, none)
        s.onFrame(setOf(60), setOf(60))
        assertTrue(s.onFrame(setOf(60), setOf(60)).finished)
    }
    @Test fun weakDetectionNeverMarksWrong() {
        val s = LearnSession(song(60), setOf(Hand.RIGHT))
        repeat(5) { assertTrue(s.onFrame(setOf(62), none).mistakes.isEmpty()) }
    }

    private fun confirm(s: LearnSession, m: Int) { repeat(2) { s.onFrame(setOf(m), setOf(m)) } }

    @Test fun loopReturnsToMeasureStart() {
        val s = LearnSession(song(60, 62, 64, 65, 67), setOf(Hand.RIGHT), beatsPerMeasure = 2.0)
        s.loopMeasure = 0
        confirm(s, 60); confirm(s, 62)
        assertEquals(0, s.index); assertTrue(s.confirmed.isEmpty())
    }
    @Test fun seekMeasureJumpsToFirstStepOfMeasure() {
        val s = LearnSession(song(60, 62, 64, 65, 67), setOf(Hand.RIGHT), beatsPerMeasure = 2.0)
        s.seekMeasure(1)
        assertEquals(2, s.index); assertEquals(1, s.currentMeasure())
    }
    @Test fun skipIsCounted() {
        val s = LearnSession(song(60, 62), setOf(Hand.RIGHT))
        s.skip(); assertEquals(1, s.skipped)
    }
    @Test fun lateStepIsReported() {
        val s = LearnSession(song(60, 62), setOf(Hand.RIGHT)); s.tempoBpm = 60
        s.onFrame(setOf(60), setOf(60), 0L); s.onFrame(setOf(60), setOf(60), 0L)
        s.onFrame(setOf(62), setOf(62), 3000L); s.onFrame(setOf(62), setOf(62), 3000L)
        assertEquals(1, s.lateCount)
    }
}
