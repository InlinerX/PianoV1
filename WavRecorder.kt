package de.pianoflow.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Nimmt vom Mikrofon als 16-bit-Mono-WAV auf. Nur lokal in eine Datei; Aufrufer muss RECORD_AUDIO vorher geprüft haben. */
class WavRecorder(private val sampleRate: Int = 44100) {
    @Volatile private var running = false
    private var thread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start(file: File): Boolean {
        if (running) return true
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return false
        val rec = AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf * 2)
        if (rec.state != AudioRecord.STATE_INITIALIZED) { rec.release(); return false }
        running = true
        rec.startRecording()
        thread = Thread {
            val buf = ShortArray(minBuf)
            val bytes = ByteArray(buf.size * 2)
            val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            var total = 0L
            RandomAccessFile(file, "rw").use { raf ->
                raf.setLength(0)
                raf.write(ByteArray(44))
                try {
                    while (running) {
                        val n = rec.read(buf, 0, buf.size)
                        if (n <= 0) continue
                        bb.clear()
                        for (i in 0 until n) bb.putShort(buf[i])
                        raf.write(bytes, 0, n * 2)
                        total += n * 2
                    }
                } finally { runCatching { rec.stop() }; rec.release() }
                val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
                h.put("RIFF".toByteArray()); h.putInt((36 + total).toInt()); h.put("WAVE".toByteArray())
                h.put("fmt ".toByteArray()); h.putInt(16); h.putShort(1); h.putShort(1)
                h.putInt(sampleRate); h.putInt(sampleRate * 2); h.putShort(2); h.putShort(16)
                h.put("data".toByteArray()); h.putInt(total.toInt())
                raf.seek(0); raf.write(h.array())
            }
        }.also { it.start() }
        return true
    }

    fun stop() { running = false; thread?.join(2000); thread = null }
}
