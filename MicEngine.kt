package de.pianoflow.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import kotlin.math.*

data class MicFrame(val rmsDb: Double, val notes: List<DetectedNote>)

/**
 * Mikrofon-Aufnahme NUR im Speicher (Ringpuffer), nichts wird gespeichert oder übertragen.
 * Aufrufer muss RECORD_AUDIO vorher geprüft haben. Rückruf kommt im Hauptthread.
 */
class MicEngine(private val sampleRate: Int = 44100) {
    @Volatile private var running = false
    private var thread: Thread? = null
    private val main = Handler(Looper.getMainLooper())

    @SuppressLint("MissingPermission")
    fun start(gateDb: () -> Double, onFrame: (MicFrame) -> Unit): Boolean {
        if (running) return true
        val analyzer = SpectrumAnalyzer(sampleRate)
        val n = analyzer.size; val hop = 2048
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false
        val bufSize = max(minBuf, hop * 4)
        fun make(src: Int) = AudioRecord(src, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize)
        var rec = make(MediaRecorder.AudioSource.UNPROCESSED) // ohne Auto-Gain/Rauschfilter, falls verfügbar
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); rec = make(MediaRecorder.AudioSource.MIC) }
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return false }
        running = true
        rec.startRecording()
        thread = Thread {
            val shorts = ShortArray(hop); val ring = FloatArray(n); var filled = 0
            try {
                while (running) {
                    val r = rec.read(shorts, 0, hop)
                    if (r <= 0) continue
                    System.arraycopy(ring, r, ring, 0, n - r)
                    var sum = 0.0
                    for (i in 0 until r) { val v = shorts[i] / 32768f; ring[n - r + i] = v; sum += v * v }
                    filled = min(n, filled + r)
                    val db = 20 * log10(sqrt(sum / r) + 1e-9)
                    val notes = if (filled >= n && db >= gateDb()) analyzer.analyze(ring) else emptyList()
                    val f = MicFrame(db, notes)
                    main.post { if (running) onFrame(f) }
                }
            } finally { runCatching { rec.stop() }; rec.release() }
        }.also { it.start() }
        return true
    }

    fun stop() { running = false; thread?.join(600); thread = null }
}
