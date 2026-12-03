package de.pianoflow.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import de.pianoflow.domain.NoteEvent
import kotlin.math.*

/** Einfacher additiver Klavier-ähnlicher Synthesizer (lokal, offline). */
object ToneSynth {
    private const val SR = 44100
    @Volatile private var current: AudioTrack? = null

    fun render(notes: List<NoteEvent>, bpm: Int, tailSec: Double = 1.0): ShortArray {
        if (notes.isEmpty()) return ShortArray(0)
        val spb = 60.0 / bpm
        val end = notes.maxOf { (it.startBeat + it.durBeats) * spb } + tailSec
        val buf = FloatArray((end * SR).toInt() + 1)
        for (n in notes) {
            val f = 440.0 * 2.0.pow((n.midi - 69) / 12.0)
            val dur = n.durBeats * spb
            val start = (n.startBeat * spb * SR).toInt()
            val len = ((dur + 0.5) * SR).toInt()
            for (i in 0 until len) {
                val idx = start + i
                if (idx >= buf.size) break
                val t = i.toDouble() / SR
                var env = min(1.0, t / 0.004) * exp(-t * 2.2)
                if (t > dur) env *= exp(-(t - dur) * 14.0)
                val w = 2 * PI * f * t
                val s = sin(w) + 0.5 * sin(2 * w) + 0.25 * sin(3 * w) + 0.12 * sin(4 * w)
                buf[idx] += (s * env * 0.18).toFloat()
            }
        }
        val peak = buf.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        val gain = if (peak > 0.85f) 0.85f / peak else 1f
        return ShortArray(buf.size) { (buf[it] * gain * Short.MAX_VALUE).toInt().toShort() }
    }

    @Synchronized
    fun play(samples: ShortArray, volume: Float = 1f) {
        stop()
        if (samples.isEmpty()) return
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(samples.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC).build()
        track.write(samples, 0, samples.size)
        track.setVolume(volume)
        track.play()
        current = track
    }

    @Synchronized
    fun stop() {
        current?.let { runCatching { it.stop() }; it.release() }
        current = null
    }
}
