package de.pianoflow.audio

import kotlin.math.*

object Fft {
    /** In-place Radix-2-FFT; Länge muss Zweierpotenz sein. */
    fun transform(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val tr = re[i]; re[i] = re[j]; re[j] = tr; val ti = im[i]; im[i] = im[j]; im[j] = ti }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len; val wr = cos(ang); val wi = sin(ang)
            var i = 0
            while (i < n) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until len / 2) {
                    val a = i + k; val b = a + len / 2
                    val vr = re[b] * cr - im[b] * ci; val vi = re[b] * ci + im[b] * cr
                    re[b] = re[a] - vr; im[b] = im[a] - vi; re[a] += vr; im[a] += vi
                    val nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr
                }
                i += len
            }
            len = len shl 1
        }
    }
}

data class DetectedNote(val midi: Int, val strength: Double)

private val NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
fun midiName(m: Int) = NAMES[m % 12] + (m / 12 - 1)

/**
 * Erste polyphone Erkennung: Hann-Fenster, FFT, Spitzensuche mit Interpolation,
 * Obertöne (2.–8. Vielfache) bereits akzeptierter tieferer Töne werden verworfen.
 * Bekannte Grenzen: Oktaven (Oberton = echter Ton) werden unterdrückt, tiefe Töne unter ~C3 sind bei 8192er Fenster ungenau,
 * dichte Akkorde und Hall führen zu Fehlern. Ergebnis NUR Kandidaten – der Lernmodus muss zusätzlich gegen die erwarteten Noten prüfen.
 */
class SpectrumAnalyzer(private val sampleRate: Int = 44100, val size: Int = 8192) {
    private val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / (size - 1)) }
    private val re = DoubleArray(size); private val im = DoubleArray(size)

    fun analyze(samples: FloatArray, relThreshold: Double = 0.15, maxNotes: Int = 8): List<DetectedNote> {
        for (i in 0 until size) { re[i] = samples[i] * window[i]; im[i] = 0.0 }
        Fft.transform(re, im)
        val half = size / 2
        val mag = DoubleArray(half) { hypot(re[it], im[it]) }
        val binHz = sampleRate.toDouble() / size
        val lo = (60 / binHz).toInt().coerceAtLeast(2); val hi = min(half - 2, (2200 / binHz).toInt())
        var maxMag = 0.0
        for (k in lo..hi) if (mag[k] > maxMag) maxMag = mag[k]
        if (maxMag < 1e-3) return emptyList()
        val thr = maxMag * relThreshold
        val peaks = ArrayList<Pair<Double, Double>>() // freq, mag
        for (k in lo..hi) {
            if (mag[k] > thr && mag[k] > mag[k - 1] && mag[k] >= mag[k + 1]) {
                val a = ln(mag[k - 1] + 1e-12); val b = ln(mag[k] + 1e-12); val c = ln(mag[k + 1] + 1e-12)
                val d = 0.5 * (a - c) / (a - 2 * b + c)
                peaks += (k + d.coerceIn(-0.5, 0.5)) * binHz to mag[k]
            }
        }
        val fundamentals = ArrayList<Pair<Double, Double>>()
        for ((f, m) in peaks.sortedBy { it.first }) {
            val isHarm = fundamentals.any { (f0, _) -> (2..8).any { h -> abs(12 * log2(f / (h * f0))) < 0.45 } }
            if (!isHarm) fundamentals += f to m
        }
        return fundamentals.map { (f, m) -> DetectedNote(Math.round(69 + 12 * log2(f / 440.0)).toInt(), m / maxMag) }
            .filter { it.midi in 36..96 }.groupBy { it.midi }.map { (_, g) -> g.maxBy { it.strength } }
            .sortedByDescending { it.strength }.take(maxNotes).sortedBy { it.midi }
    }
}
