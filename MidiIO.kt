package de.pianoflow.io

import de.pianoflow.domain.*
import java.io.ByteArrayOutputStream
import kotlin.math.*

/** Standard-MIDI-Datei (Format 1): Track 0 = Tempo/Taktart, Track 1 = rechte Hand, Track 2 = linke Hand. */
object MidiIO {
    private const val PPQ = 480

    private fun vlq(n: Int, o: ByteArrayOutputStream) {
        var v = n; val b = ArrayList<Int>(); b.add(v and 0x7F); v = v shr 7
        while (v > 0) { b.add((v and 0x7F) or 0x80); v = v shr 7 }
        b.reversed().forEach { o.write(it) }
    }
    private fun u16(n: Int, o: ByteArrayOutputStream) { o.write(n shr 8); o.write(n) }
    private fun u32(n: Int, o: ByteArrayOutputStream) { u16(n ushr 16, o); u16(n and 0xFFFF, o) }
    private fun chunk(body: ByteArray, o: ByteArrayOutputStream) { o.write("MTrk".toByteArray()); u32(body.size, o); o.write(body) }

    fun write(s: Song): ByteArray {
        val sig = s.timeSig.split("/")
        val num = sig.getOrNull(0)?.toIntOrNull() ?: 4
        val den = sig.getOrNull(1)?.toIntOrNull() ?: 4
        val out = ByteArrayOutputStream()
        out.write("MThd".toByteArray()); u32(6, out); u16(1, out); u16(3, out); u16(PPQ, out)
        val t0 = ByteArrayOutputStream()
        val name = s.title.toByteArray(Charsets.UTF_8)
        vlq(0, t0); t0.write(0xFF); t0.write(0x03); vlq(name.size, t0); t0.write(name)
        vlq(0, t0); t0.write(0xFF); t0.write(0x51); t0.write(3)
        val us = 60_000_000 / s.bpm.coerceAtLeast(1)
        t0.write(us shr 16); t0.write(us shr 8); t0.write(us)
        vlq(0, t0); t0.write(0xFF); t0.write(0x58); t0.write(4)
        t0.write(num); t0.write(log2(den.toDouble()).roundToInt()); t0.write(24); t0.write(8)
        vlq(0, t0); t0.write(0xFF); t0.write(0x2F); t0.write(0)
        chunk(t0.toByteArray(), out)
        for (hand in listOf(Hand.RIGHT, Hand.LEFT)) {
            val ch = if (hand == Hand.RIGHT) 0 else 1
            val ev = ArrayList<Triple<Int, Int, IntArray>>() // tick, order(0=off,1=on), bytes
            s.notes.filter { it.hand == hand }.forEach {
                val a = (it.startBeat * PPQ).roundToInt()
                val b = max(a + 1, ((it.startBeat + it.durBeats) * PPQ).roundToInt())
                ev += Triple(a, 1, intArrayOf(0x90 or ch, it.midi, 80))
                ev += Triple(b, 0, intArrayOf(0x80 or ch, it.midi, 0))
            }
            val body = ByteArrayOutputStream(); var last = 0
            ev.sortedWith(compareBy({ it.first }, { it.second })).forEach { (t, _, bytes) ->
                vlq(t - last, body); last = t; bytes.forEach { body.write(it) }
            }
            vlq(0, body); body.write(0xFF); body.write(0x2F); body.write(0)
            chunk(body.toByteArray(), out)
        }
        return out.toByteArray()
    }

    private class RawNote(val midi: Int, val start: Long, val end: Long)

    fun isMidi(b: ByteArray) = b.size > 14 && String(b, 0, 4, Charsets.ISO_8859_1) == "MThd"

    fun read(bytes: ByteArray, id: String, added: Int): Song? = runCatching {
        var p = 0
        fun u8() = bytes[p++].toInt() and 0xFF
        fun u16() = (u8() shl 8) or u8()
        fun u32() = (u16() shl 16) or u16()
        fun v(): Int { var r = 0; while (true) { val b = u8(); r = (r shl 7) or (b and 0x7F); if (b and 0x80 == 0) return r } }
        if (!isMidi(bytes)) return null
        p = 8; u16(); val nTracks = u16(); val div = u16()
        if (div and 0x8000 != 0 || div == 0) return null
        var us = 500_000; var tempoSet = false; var sig = "4/4"
        val tracks = ArrayList<List<RawNote>>()
        repeat(nTracks) {
            if (p + 8 > bytes.size) return@repeat
            p += 4; val len = u32(); val endP = p + len
            val active = HashMap<Int, Long>(); val notes = ArrayList<RawNote>()
            var tick = 0L; var running = 0
            while (p < endP) {
                tick += v()
                var st = bytes[p].toInt() and 0xFF
                if (st < 0x80) st = running else { p++; if (st < 0xF0) running = st }
                when {
                    st == 0xFF -> {
                        val type = u8(); val l = v()
                        if (type == 0x51 && l == 3 && !tempoSet) { us = (u8() shl 16) or (u8() shl 8) or u8(); tempoSet = true; p += 0 }
                        else if (type == 0x58 && l >= 2 && sig == "4/4") { val n = u8(); val d = 1 shl u8(); sig = "$n/$d"; p += l - 2 }
                        else p += l
                    }
                    st == 0xF0 || st == 0xF7 -> p += v()
                    else -> {
                        val hi = st and 0xF0; val d1 = u8(); val d2 = if (hi == 0xC0 || hi == 0xD0) 0 else u8()
                        if (hi == 0x90 && d2 > 0) active[d1] = tick
                        else if (hi == 0x80 || (hi == 0x90 && d2 == 0)) active.remove(d1)?.let { notes += RawNote(d1, it, tick) }
                    }
                }
            }
            p = endP
            if (notes.isNotEmpty()) tracks += notes
        }
        if (tracks.isEmpty()) return null
        fun q(t: Long) = (t.toDouble() / div * 16).roundToInt() / 16.0
        val events = ArrayList<NoteEvent>()
        tracks.forEachIndexed { i, list ->
            list.forEach { n ->
                val hand = if (tracks.size == 2) (if (i == 0) Hand.RIGHT else Hand.LEFT) else (if (n.midi < 60) Hand.LEFT else Hand.RIGHT)
                events += NoteEvent(n.midi, q(n.start), max(0.125, q(n.end - n.start)), hand)
            }
        }
        if (events.size > 20000) return null
        Song(id, "Importiertes Lied", "", "", "Importiert", (60_000_000 / us), sig, "C-Dur", events.sortedBy { it.startBeat }, added, "MIDI-Import")
    }.getOrNull()
}
