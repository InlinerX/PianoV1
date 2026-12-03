package de.pianoflow.ui.editor

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.pianoflow.audio.ToneSynth
import de.pianoflow.audio.midiName
import de.pianoflow.data.Library
import de.pianoflow.domain.*
import de.pianoflow.ui.keyboard.PianoKeyboard
import de.pianoflow.ui.sheet.SheetView
import de.pianoflow.ui.sheet.measureBeats
import kotlin.math.floor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private data class Snap(val notes: List<NoteEvent>, val cur: Map<Hand, Double>)
private val DURS = listOf("Ganze" to 4.0, "Halbe" to 2.0, "Viertel" to 1.0, "Achtel" to 0.5, "16tel" to 0.25)

private fun endOf(notes: List<NoteEvent>, h: Hand) = notes.filter { it.hand == h }.maxOfOrNull { it.startBeat + it.durBeats } ?: 0.0

/** Song-Editor: Noten per Tastatur eintippen (Cursor je Hand), Akkord-Modus, Pausen, Undo/Redo, Anhören, Speichern. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(songId: String, onBack: () -> Unit) {
    val existing = remember { if (songId == "new") null else Library.find(songId) }
    val id = remember { existing?.id ?: Library.newId() }
    var title by remember { mutableStateOf(existing?.title ?: "Mein Lied") }
    var composer by remember { mutableStateOf(existing?.composer ?: "") }
    var bpm by remember { mutableIntStateOf(existing?.bpm ?: 100) }
    var sig by remember { mutableStateOf(existing?.timeSig ?: "4/4") }
    var snap by remember { mutableStateOf(Snap(existing?.notes ?: emptyList(),
        mapOf(Hand.RIGHT to endOf(existing?.notes ?: emptyList(), Hand.RIGHT), Hand.LEFT to endOf(existing?.notes ?: emptyList(), Hand.LEFT)))) }
    val undo = remember { mutableStateListOf<Snap>() }
    val redo = remember { mutableStateListOf<Snap>() }
    var dur by remember { mutableDoubleStateOf(1.0) }
    var dotted by remember { mutableStateOf(false) }
    var hand by remember { mutableStateOf(Hand.RIGHT) }
    var chord by remember { mutableStateOf(false) }
    var octave by remember { mutableIntStateOf(0) }
    var saved by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf(existing?.key ?: "C-Dur") }
    var lyricText by remember { mutableStateOf(lyricsToText(existing?.lyrics ?: emptyList())) }
    var lyricEdited by remember { mutableStateOf(false) }
    var repFrom by remember { mutableStateOf(existing?.repeatFrom) }
    var repTo by remember { mutableStateOf(existing?.repeatTo) }
    var chordText by remember {
        val bm = beatsPerMeasure(existing?.timeSig ?: "4/4")
        mutableStateOf(Chords.toText(existing?.chords ?: emptyList(), bm, measureCountOf(existing?.notes ?: emptyList(), bm)))
    }
    var chordEdited by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<NoteEvent?>(null) }
    var selMeasure by remember { mutableIntStateOf(0) }
    var clip by remember { mutableStateOf<List<NoteEvent>>(emptyList()) }
    var vol by remember { mutableFloatStateOf(1f) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { ToneSynth.stop() } }

    fun commit(n: Snap) { undo.add(snap); redo.clear(); snap = n; saved = false }
    val d = dur * if (dotted) 1.5 else 1.0

    fun onKey(m: Int) {
        scope.launch(Dispatchers.Default) { ToneSynth.play(ToneSynth.render(listOf(NoteEvent(m, 0.0, 1.0, hand)), 120), vol) }
        val c = snap.cur[hand] ?: 0.0
        val start = if (chord) snap.notes.filter { it.hand == hand }.maxOfOrNull { it.startBeat } ?: c else c
        if (snap.notes.any { it.hand == hand && it.midi == m && it.startBeat == start }) return
        commit(Snap(snap.notes + NoteEvent(m, start, d, hand), if (chord) snap.cur else snap.cur + (hand to c + d)))
    }

    val mb = measureBeats(sig)
    fun inMeasure(n: NoteEvent, m: Int) = n.startBeat >= m * mb - 1e-9 && n.startBeat < (m + 1) * mb - 1e-9
    fun shiftCur(f: (Double) -> Double) = snap.cur.mapValues { f(it.value) }
    val badMeasures = snap.notes.filter { floor(it.startBeat / mb + 1e-9).toInt() != floor((it.startBeat + it.durBeats - 1e-6) / mb).toInt() }
        .map { floor(it.startBeat / mb + 1e-9).toInt() + 1 }.distinct().sorted()
    fun replaceSel(n: NoteEvent) {
        val s0 = selected ?: return
        if (snap.notes.any { it != s0 && it.hand == n.hand && it.midi == n.midi && it.startBeat == n.startBeat }) return
        commit(Snap(snap.notes.map { if (it == s0) n else it }, snap.cur)); selected = n
    }

    val song = Song(id, title, existing?.artist ?: "", composer, existing?.genre ?: "Eigene", bpm, sig, key, snap.notes,
        existing?.addedOrder ?: (System.currentTimeMillis() / 1000).toInt(), existing?.note ?: "",
        if (lyricEdited || existing == null) assignLyrics(snap.notes, lyricText) else existing.lyrics,
        repFrom, repTo,
        chords = if (chordEdited || existing == null) Chords.fromText(chordText, mb) else existing.chords)

    Scaffold(topBar = {
        TopAppBar(title = { Text("Lied erstellen") }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } },
            actions = {
                TextButton(enabled = undo.isNotEmpty(), onClick = { redo.add(snap); snap = undo.removeLast(); saved = false }) { Text("↶") }
                TextButton(enabled = redo.isNotEmpty(), onClick = { undo.add(snap); snap = redo.removeLast(); saved = false }) { Text("↷") }
                TextButton(onClick = { Library.save(song); saved = true }) { Text(if (saved) "Gespeichert ✓" else "Speichern") }
            })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(title, { title = it; saved = false }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Liedname") })
                OutlinedTextField(composer, { composer = it; saved = false }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Komponist") })
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { bpm = (bpm - 5).coerceAtLeast(30); saved = false }) { Text("−") }
                    Text("♩=$bpm", Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
                    OutlinedButton(onClick = { bpm = (bpm + 5).coerceAtMost(240); saved = false }) { Text("+") }
                    listOf("4/4", "3/4", "2/4", "6/8").forEach { FilterChip(sig == it, { sig = it; saved = false }, label = { Text(it) }) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val minor = Keys.isMinor(key); val fi = Keys.fifths(key)
                    FilterChip(minor, { key = Keys.name(fi, !minor); saved = false }, label = { Text("Moll") })
                    for (f in -6..6) FilterChip(fi == f, { key = Keys.name(f, minor); saved = false }, label = { Text(Keys.name(f, minor).substringBefore("-")) })
                }
                OutlinedTextField(lyricText, { lyricText = it; lyricEdited = true; saved = false }, Modifier.fillMaxWidth(),
                    label = { Text("Liedtext (Silben mit Leerzeichen, \"-\" am Ende = Wort geht weiter)") })
                OutlinedTextField(chordText, { chordText = it; chordEdited = true; saved = false }, Modifier.fillMaxWidth(),
                    label = { Text("Akkorde (Takte mit | trennen, z. B. C | G7 | Am F | C)") })
                OutlinedButton(onClick = {
                    chordText = Chords.toText(Chords.suggest(song, mb), mb, measureCountOf(song.notes, mb)); chordEdited = true; saved = false
                }) { Text("Akkorde automatisch vorschlagen") }
                SheetView(song, 1.0f, highlighted = setOfNotNull(selected),
                    onNoteTap = { n -> selected = n; n?.let { selMeasure = floor(it.startBeat / mb + 1e-9).toInt() } })
                val sel = selected
                Text(if (sel == null) "Tippe im Notenblatt auf eine Note, um sie zu bearbeiten."
                     else "Ausgewählt: ${midiName(sel.midi)} · ${if (sel.hand == Hand.RIGHT) "rechte" else "linke"} Hand · Takt ${selMeasure + 1}",
                    style = MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { commit(Snap(snap.notes - it, snap.cur)); selected = null } }) { Text("Löschen") }
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { replaceSel(it.copy(midi = it.midi + 1)) } }) { Text("+½") }
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { replaceSel(it.copy(midi = it.midi - 1)) } }) { Text("−½") }
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { replaceSel(it.copy(midi = it.midi + 12)) } }) { Text("Okt ↑") }
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { replaceSel(it.copy(midi = it.midi - 12)) } }) { Text("Okt ↓") }
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { replaceSel(it.copy(durBeats = d)) } }) { Text("Länge = Auswahl unten") }
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { replaceSel(it.copy(startBeat = maxOf(0.0, it.startBeat - 0.25))) } }) { Text("◀ früher") }
                    OutlinedButton(enabled = sel != null, onClick = { sel?.let { replaceSel(it.copy(startBeat = it.startBeat + 0.25)) } }) { Text("später ▶") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    OutlinedButton(onClick = { selMeasure = (selMeasure - 1).coerceAtLeast(0) }) { Text("◀ Takt") }
                    Text("Takt ${selMeasure + 1}")
                    OutlinedButton(onClick = { selMeasure += 1 }) { Text("Takt ▶") }
                    OutlinedButton(onClick = {   // leeren Takt einfügen: alles ab hier um einen Takt nach hinten
                        val st = selMeasure * mb
                        repFrom = null; repTo = null; chordText = Chords.insertMeasure(chordText, selMeasure); chordEdited = true
                        commit(Snap(snap.notes.map { if (it.startBeat >= st - 1e-9) it.copy(startBeat = it.startBeat + mb) else it },
                            shiftCur { if (it >= st - 1e-9) it + mb else it }))
                    }) { Text("Takt einfügen") }
                    OutlinedButton(onClick = {   // Takt löschen: Noten entfernen, Rest rückt nach vorn
                        val st = selMeasure * mb
                        repFrom = null; repTo = null; chordText = Chords.deleteMeasure(chordText, selMeasure); chordEdited = true
                        commit(Snap(snap.notes.filterNot { inMeasure(it, selMeasure) }
                            .map { if (it.startBeat >= st + mb - 1e-9) it.copy(startBeat = it.startBeat - mb) else it },
                            shiftCur { if (it >= st + mb - 1e-9) it - mb else if (it > st) st else it }))
                        selected = null
                    }) { Text("Takt löschen") }
                    OutlinedButton(onClick = { clip = snap.notes.filter { inMeasure(it, selMeasure) }.map { it.copy(startBeat = it.startBeat - selMeasure * mb) } }) { Text("Takt kopieren") }
                    OutlinedButton(enabled = clip.isNotEmpty(), onClick = {   // Kopie in diesen Takt einsetzen (ersetzt dessen Inhalt)
                        val st = selMeasure * mb
                        val added = clip.map { it.copy(startBeat = it.startBeat + st) }
                        commit(Snap(snap.notes.filterNot { inMeasure(it, selMeasure) } + added,
                            snap.cur.mapValues { maxOf(it.value, st + mb) }))
                    }) { Text("Takt einsetzen") }
                    OutlinedButton(onClick = {
                        val part = snap.notes.filter { inMeasure(it, selMeasure) }.map { it.copy(startBeat = it.startBeat - selMeasure * mb) }
                        scope.launch(Dispatchers.Default) { ToneSynth.play(ToneSynth.render(part, bpm), vol) }
                    }) { Text("Takt anhören") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Wiederholung: " + (if (repFrom != null && repTo != null) "Takt ${repFrom!! + 1}–${repTo!! + 1}" else "keine"), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = { repFrom = selMeasure; if (repTo != null && repTo!! < selMeasure) repTo = selMeasure; saved = false }) { Text("Anfang = Takt ${selMeasure + 1}") }
                    OutlinedButton(onClick = { repTo = selMeasure; if (repFrom == null || repFrom!! > selMeasure) repFrom = selMeasure; saved = false }) { Text("Ende = Takt ${selMeasure + 1}") }
                    OutlinedButton(onClick = { repFrom = null; repTo = null; saved = false }) { Text("Wiederholung weg") }
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("Lautstärke", Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodySmall)
                    Slider(vol, { vol = it }, Modifier.weight(1f), valueRange = 0.1f..1f)
                }
                if (badMeasures.isNotEmpty()) Text("Achtung: Noten über die Taktgrenze in Takt ${badMeasures.joinToString(", ")}.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Text("Tonart oben wählbar (Vorzeichen werden gezeichnet). Pausen = Lücken, werden gezeichnet. Liedtext: Silben der rechten Hand der Reihe nach.",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DURS.forEach { (l, v) -> FilterChip(dur == v, { dur = v }, label = { Text(l) }) }
                    FilterChip(dotted, { dotted = !dotted }, label = { Text("Punkt") })
                    FilterChip(chord, { chord = !chord }, label = { Text("Akkord") })
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(hand == Hand.RIGHT, { hand = Hand.RIGHT }, label = { Text("Rechte Hand") })
                    FilterChip(hand == Hand.LEFT, { hand = Hand.LEFT }, label = { Text("Linke Hand") })
                    OutlinedButton(onClick = { commit(snap.copy(cur = snap.cur + (hand to (snap.cur[hand] ?: 0.0) + d))) }) { Text("Pause") }
                    OutlinedButton(onClick = {
                        val last = snap.notes.lastOrNull { it.hand == hand }
                        if (last != null) commit(Snap(snap.notes - last, snap.cur + (hand to last.startBeat)))
                    }) { Text("⌫ Note") }
                    OutlinedButton(onClick = { octave = (octave - 1).coerceAtLeast(-1) }) { Text("Okt −") }
                    OutlinedButton(onClick = { octave = (octave + 1).coerceAtMost(1) }) { Text("Okt +") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { scope.launch(Dispatchers.Default) { ToneSynth.play(ToneSynth.render(unfoldRepeats(song, mb), bpm), vol) } }) { Text("Anhören") }
                    OutlinedButton(onClick = { ToneSynth.stop() }) { Text("Stopp") }
                }
            }
            PianoKeyboard(Modifier.fillMaxWidth().height(130.dp).padding(8.dp), first = 48 + 12 * octave, last = 83 + 12 * octave, onKey = ::onKey)
        }
    }
}
