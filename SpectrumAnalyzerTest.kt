package de.pianoflow

import de.pianoflow.audio.SpectrumAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.*

class SpectrumAnalyzerTest {
    private fun tone(midis: List<Int>): FloatArray {
        val sr = 44100
        return FloatArray(8192) { i ->
            midis.sumOf { m ->
                val f = 440.0 * 2.0.pow((m - 69) / 12.0)
                (1..3).sumOf { h -> sin(2 * PI * f * h * i / sr) / h }
            }.toFloat() * 0.2f
        }
    }
    private fun midis(m: List<Int>) = SpectrumAnalyzer().analyze(tone(m)).map { it.midi }.toSet()

    @Test fun singleNote() = assertEquals(setOf(69), midis(listOf(69)))
    @Test fun cMajorChord() = assertEquals(setOf(60, 64, 67), midis(listOf(60, 64, 67)))
    @Test fun twoHands() = assertEquals(setOf(48, 64), midis(listOf(48, 64)))
}
