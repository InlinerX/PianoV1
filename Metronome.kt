package de.pianoflow.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.*

/** Klick als Endlosschleife (2400 Hz, oberhalb des Erkennungsbereichs). Besser mit Kopfhörern nutzen. */
object Metronome {
    private const val SR = 44100
    private var track: AudioTrack? = null

    @Synchronized
    fun start(bpm: Int) {
        stop()
        val frames = (SR * 60.0 / bpm.coerceIn(30, 240)).toInt()
        val buf = ShortArray(frames)
        for (i in 0 until min((0.03 * SR).toInt(), frames)) { val t = i.toDouble() / SR; buf[i] = (sin(2 * PI * 2400 * t) * exp(-t * 120) * 0.6 * Short.MAX_VALUE).toInt().toShort() }
        val tr = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(frames * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        tr.write(buf, 0, frames); tr.setLoopPoints(0, frames, -1); tr.play(); track = tr
    }

    @Synchronized
    fun stop() { track?.let { runCatching { it.stop() }; it.release() }; track = null }
}
