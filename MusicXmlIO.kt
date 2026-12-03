package de.pianoflow.io

import android.util.Xml
import de.pianoflow.domain.*
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import kotlin.math.*

/** MusicXML (unkomprimiert, score-partwise). Schreiben: 1 Part, 2 Systeme. Lesen: Noten, Akkorde, Pausen, Backup/Forward, Bindebögen, Tempo, Taktart. */
object MusicXmlIO {
    private val STEP = arrayOf("C", "C", "D", "D", "E", "F", "F", "G", "G", "A", "A", "B")
    private val ALTER = intArrayOf(0, 1, 0, 1, 0, 0, 1, 0, 1, 0, 1, 0)
    private val STEP_FLAT = arrayOf("C", "D", "D", "E", "E", "F", "G", "G", "A", "A", "B", "B")
    private val ALTER_FLAT = intArrayOf(0, -1, 0, -1, 0, 0, -1, 0, -1, 0, -1, 0)
    private fun harmonyXml(sym: String): String {
        val p = Chords.parse(sym) ?: return ""
        return "<harmony><root><root-step>${p.step}</root-step>" + (if (p.alter != 0) "<root-alter>${p.alter}</root-alter>" else "") +
            "</root><kind>${p.kind}</kind></harmony>"
    }
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    fun write(s: Song): String {
        val div = 4
        val sg = s.timeSig.split("/"); val num = sg.getOrNull(0)?.toIntOrNull() ?: 4; val den = sg.getOrNull(1)?.toIntOrNull() ?: 4
        val mBeats = num * 4.0 / den; val mDiv = (mBeats * div).roundToInt()
        val total = s.notes.maxOfOrNull { it.startBeat + it.durBeats } ?: mBeats
        val mc = ceil(total / mBeats - 1e-9).toInt().coerceAtLeast(1)
        fun qd(x: Double) = (x * div).roundToInt()
        val fifths = Keys.fifths(s.key); val flats = fifths < 0
        val lyr = s.lyrics.sortedBy { it.startBeat }
        val lyricMap = HashMap<Pair<Int, Int>, String>()
        lyr.forEachIndexed { i, l ->
            val cont = l.text.endsWith("-"); val prevCont = i > 0 && lyr[i - 1].text.endsWith("-")
            val syl = when { cont && !prevCont -> "begin"; cont -> "middle"; prevCont -> "end"; else -> "single" }
            val mm = floor(l.startBeat / mBeats + 1e-9).toInt()
            lyricMap[mm to qd(l.startBeat - mm * mBeats)] = "<lyric number=\"1\"><syllabic>$syl</syllabic><text>${esc(l.text.trimEnd('-'))}</text></lyric>"
        }
        val chordsByM = s.chords.map { c -> val mm = floor(c.startBeat / mBeats + 1e-9).toInt(); Triple(mm, qd(c.startBeat - mm * mBeats), c.symbol) }
        val b = StringBuilder()
        b.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<score-partwise version=\"3.1\">\n")
        b.append("<work><work-title>${esc(s.title)}</work-title></work>\n<identification><creator type=\"composer\">${esc(s.composer)}</creator></identification>\n")
        b.append("<part-list><score-part id=\"P1\"><part-name>Klavier</part-name></score-part></part-list>\n<part id=\"P1\">\n")
        for (m in 0 until mc) {
            b.append("<measure number=\"${m + 1}\">")
            if (m == 0) {
                b.append("<attributes><divisions>$div</divisions><key><fifths>$fifths</fifths><mode>${if (Keys.isMinor(s.key)) "minor" else "major"}</mode></key><time><beats>$num</beats><beat-type>$den</beat-type></time><staves>2</staves>")
                b.append("<clef number=\"1\"><sign>G</sign><line>2</line></clef><clef number=\"2\"><sign>F</sign><line>4</line></clef></attributes>")
                b.append("<direction placement=\"above\"><direction-type><metronome><beat-unit>quarter</beat-unit><per-minute>${s.bpm}</per-minute></metronome></direction-type><sound tempo=\"${s.bpm}\"/></direction>")
            }
            for (hand in listOf(Hand.RIGHT, Hand.LEFT)) {
                val staff = if (hand == Hand.RIGHT) 1 else 2
                if (hand == Hand.LEFT) b.append("<backup><duration>$mDiv</duration></backup>")
                fun rest(d: Int) = b.append("<note><rest/><duration>$d</duration><voice>$staff</voice><staff>$staff</staff></note>")
                val groups = s.notes.filter { it.hand == hand && floor(it.startBeat / mBeats + 1e-9).toInt() == m }
                    .groupBy { qd(it.startBeat - m * mBeats) }.toSortedMap()
                var t = 0
                val hc = if (hand == Hand.RIGHT) chordsByM.filter { it.first == m }.sortedBy { it.second } else emptyList()
                var ci = 0
                fun emitChordsBefore(limit: Int) {   // Akkorde (Harmony) an ihrer Zeitposition; mitten in einer Note: am nächsten Anschlag
                    while (ci < hc.size && hc[ci].second < limit) {
                        val cq = hc[ci].second
                        if (cq > t) { rest(cq - t); t = cq }
                        b.append(harmonyXml(hc[ci].third)); ci++
                    }
                }
                for ((st, g) in groups) {
                    val start = max(st, t); if (start >= mDiv) continue
                    emitChordsBefore(start + 1)
                    if (start > t) rest(start - t)
                    val dd = min(g.minOf { qd(it.durBeats) }.coerceAtLeast(1), mDiv - start)
                    g.sortedBy { it.midi }.forEachIndexed { i, n ->
                        b.append("<note>").append(if (i > 0) "<chord/>" else "")
                        val stepName = if (flats) STEP_FLAT[n.midi % 12] else STEP[n.midi % 12]
                        val alt = if (flats) ALTER_FLAT[n.midi % 12] else ALTER[n.midi % 12]
                        b.append("<pitch><step>$stepName</step>")
                        if (alt != 0) b.append("<alter>$alt</alter>")
                        b.append("<octave>${n.midi / 12 - 1}</octave></pitch><duration>$dd</duration><voice>$staff</voice><staff>$staff</staff>")
                        if (i == 0 && hand == Hand.RIGHT) lyricMap[m to st]?.let { b.append(it) }
                        b.append("</note>")
                    }
                    t = start + dd
                }
                emitChordsBefore(mDiv)
                if (t < mDiv) rest(mDiv - t)
            }
            b.append("</measure>\n")
        }
        b.append("</part>\n</score-partwise>\n")
        return b.toString()
    }

    /** Komprimiertes MusicXML (.mxl = ZIP): nimmt die erste XML-Datei außerhalb von META-INF. */
    fun readMxl(bytes: ByteArray, id: String, added: Int): Song? = runCatching {
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes)).use { zin ->
            var e = zin.nextEntry
            var result: Song? = null
            while (e != null && result == null) {
                val n = e.name
                if (!n.startsWith("META-INF") && (n.endsWith(".xml", true) || n.endsWith(".musicxml", true)))
                    result = read(java.io.ByteArrayInputStream(zin.readBytes()), id, added)
                e = zin.nextEntry
            }
            result
        }
    }.getOrNull()

    fun read(input: InputStream, id: String, added: Int): Song? = runCatching {
        val p = Xml.newPullParser(); p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false); p.setInput(input, null)
        var divisions = 1; var beats = 4; var beatType = 4; var bpm = 100; var tempoSet = false
        var title = ""; var composer = ""; var creatorComposer = false
        var partIdx = -1; var pos = 0; var maxPos = 0; var measureStart = 0; var lastStart = 0
        var step = ""; var alter = 0; var octave = 4; var staff = 1; var dur = 0; var lastDur = 0
        var isChord = false; var isRest = false; var isGrace = false; var tieStop = false
        val notes = ArrayList<NoteEvent>()
        val lyrics = ArrayList<Lyric>()
        val chords = ArrayList<ChordMark>()
        var inHarmony = false; var hStep = ""; var hAlter = 0; var hKind = ""; var hStart = 0.0
        var fifths: Int? = null; var minor = false
        var inLyric = false; var lyricVerseOk = true; var lyricText = ""; var syllabic = ""; var noteLyric: String? = null
        var text = ""
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    when (p.name) {
                        "part" -> { partIdx++; measureStart = 0; pos = 0; maxPos = 0 }
                        "measure" -> { pos = 0; maxPos = 0 }
                        "harmony" -> { inHarmony = true; hStep = ""; hAlter = 0; hKind = ""; hStart = (measureStart + pos).toDouble() / divisions }
                        "lyric" -> { inLyric = true; lyricText = ""; syllabic = ""; lyricVerseOk = p.getAttributeValue(null, "number").let { it == null || it == "1" } }
                        "note" -> { noteLyric = null; step = ""; alter = 0; octave = 4; staff = 1; dur = 0; isChord = false; isRest = false; isGrace = false; tieStop = false }
                        "tie" -> if (p.getAttributeValue(null, "type") == "stop") tieStop = true
                        "sound" -> if (!tempoSet) p.getAttributeValue(null, "tempo")?.toDoubleOrNull()?.let { bpm = it.toInt(); tempoSet = true }
                        "creator" -> creatorComposer = p.getAttributeValue(null, "type") == "composer"
                        "rest" -> isRest = true
                        "chord" -> isChord = true
                        "grace" -> isGrace = true
                    }
                    text = ""
                }
                XmlPullParser.TEXT -> text += p.text
                XmlPullParser.END_TAG -> {
                    val t = text.trim()
                    when (p.name) {
                        "divisions" -> divisions = t.toIntOrNull()?.coerceAtLeast(1) ?: 1
                        "beats" -> beats = t.toIntOrNull() ?: 4
                        "beat-type" -> beatType = t.toIntOrNull() ?: 4
                        "step" -> step = t
                        "alter" -> alter = t.toDoubleOrNull()?.roundToInt() ?: 0
                        "octave" -> octave = t.toIntOrNull() ?: 4
                        "staff" -> staff = t.toIntOrNull() ?: 1
                        "duration" -> { dur = t.toIntOrNull() ?: 0; lastDur = dur }
                        "fifths" -> if (fifths == null) fifths = t.toIntOrNull()
                        "mode" -> if (t.equals("minor", true)) minor = true
                        "syllabic" -> if (inLyric) syllabic = t
                        "text" -> if (inLyric && lyricText.isEmpty()) lyricText = t
                        "lyric" -> { if (inLyric && lyricVerseOk && lyricText.isNotBlank() && noteLyric == null)
                                noteLyric = lyricText + if (syllabic == "begin" || syllabic == "middle") "-" else ""
                            inLyric = false }
                        "root-step" -> if (inHarmony) hStep = t
                        "root-alter" -> if (inHarmony) hAlter = t.toDoubleOrNull()?.roundToInt() ?: 0
                        "kind" -> if (inHarmony) hKind = t
                        "harmony" -> { if (inHarmony && partIdx <= 0 && hStep.isNotEmpty()) chords += ChordMark(hStart, Chords.fromXml(hStep, hAlter, hKind)); inHarmony = false }
                        "work-title" -> if (title.isEmpty()) title = t
                        "creator" -> if (creatorComposer && composer.isEmpty()) composer = t
                        "backup" -> pos -= lastDur
                        "forward" -> { pos += lastDur; maxPos = max(maxPos, pos) }
                        "note" -> if (!isGrace) {
                            val start = if (isChord) lastStart else pos
                            if (!isChord) { lastStart = pos; pos += dur; maxPos = max(maxPos, pos) }
                            val base = when (step) { "C" -> 0; "D" -> 2; "E" -> 4; "F" -> 5; "G" -> 7; "A" -> 9; "B" -> 11; else -> -1 }
                            if (!isRest && base >= 0) {
                                val midi = 12 * (octave + 1) + base + alter
                                val hand = if (staff == 2 || partIdx >= 1) Hand.LEFT else Hand.RIGHT
                                val s0 = (measureStart + start).toDouble() / divisions; val d0 = dur.toDouble() / divisions
                                val prev = if (tieStop) notes.indexOfLast { it.midi == midi && it.hand == hand && abs(it.startBeat + it.durBeats - s0) < 1e-6 } else -1
                                if (prev >= 0) notes[prev] = notes[prev].copy(durBeats = notes[prev].durBeats + d0)
                                else { notes += NoteEvent(midi, s0, d0, hand); noteLyric?.let { lyrics += Lyric(s0, it) } }
                            }
                        }
                        "measure" -> measureStart += maxPos
                    }
                    text = ""
                }
            }
            ev = p.next()
        }
        if (notes.isEmpty() || notes.size > 20000) return null
        Song(id, title.ifBlank { "Importiertes Lied" }, "", composer, "Importiert", bpm.coerceIn(30, 300), "$beats/$beatType", Keys.name(fifths ?: 0, minor),
            notes.sortedBy { it.startBeat }, added, "MusicXML-Import",
            lyrics.sortedBy { it.startBeat }.distinctBy { it.startBeat },
            chords = chords.sortedBy { it.startBeat }.distinctBy { it.startBeat })
    }.getOrNull()
}
