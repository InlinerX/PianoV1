package de.pianoflow.ui.song
import de.pianoflow.data.DisplayMode
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.withContext
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.platform.LocalContext
import de.pianoflow.audio.ToneSynth
import de.pianoflow.io.MidiIO
import de.pianoflow.io.MusicXmlIO
import de.pianoflow.io.PdfExport
import de.pianoflow.data.*
import de.pianoflow.domain.*
import de.pianoflow.ui.keyboard.PianoKeyboard
import de.pianoflow.ui.sheet.SheetView
import de.pianoflow.ui.sheet.measureBeats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** MODUS A: normales Notenblatt. Hier gibt es bewusst KEINE Mikrofonerkennung und KEINE blaue Markierung. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongScreen(song: Song, settings: AppSettings, onBack: () -> Unit, onLearn: () -> Unit, onSearchImage: () -> Unit = {}) {
    var scale by remember { mutableFloatStateOf(settings.noteScale) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val safeName = song.title.replace(Regex("[^A-Za-z0-9ÄÖÜäöüß _-]"), "_")
    val midiOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/midi")) { uri ->
        uri?.let { u -> ctx.contentResolver.openOutputStream(u)?.use { it.write(MidiIO.write(song)) } }
    }
    val xmlOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/xml")) { uri ->
        uri?.let { u -> ctx.contentResolver.openOutputStream(u)?.use { it.write(MusicXmlIO.write(song).toByteArray()) } }
    }
    val pdfOut = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        uri?.let { u -> ctx.contentResolver.openOutputStream(u)?.use { PdfExport.write(song, it) } }
    }
    var imgRefresh by remember { mutableIntStateOf(0) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }?.let { SongImages.save(ctx, song.id, it) } != null }.getOrDefault(false)
            }
            if (ok) imgRefresh++ else Toast.makeText(ctx, "Das war kein Bild.", Toast.LENGTH_SHORT).show()
        }
    }
    DisposableEffect(Unit) { onDispose { ToneSynth.stop() } }

    Scaffold(topBar = {
        TopAppBar(title = { Text(song.title) }, navigationIcon = { TextButton(onClick = onBack) { Text("Zurück") } },
            actions = {
                TextButton(onClick = { scale = (scale - 0.15f).coerceAtLeast(0.6f) }) { Text("A−") }
                TextButton(onClick = { scale = (scale + 0.15f).coerceAtMost(2.0f) }) { Text("A+") }
            })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (song.note.startsWith("Quelle:")) Text(song.note, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSearchImage) { Text("🔎 Text/Noten als Bild suchen") }
                OutlinedButton(onClick = { pickImage.launch("image/*") }) { Text("🖼️ Bild aus Galerie") }
            }
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { scope.launch(Dispatchers.Default) { ToneSynth.play(ToneSynth.render(unfoldRepeats(song, measureBeats(song.timeSig)), song.bpm)) } }) { Text("Anhören") }
                OutlinedButton(onClick = { ToneSynth.stop() }) { Text("Stopp") }
                OutlinedButton(onClick = onLearn) { Text("Lernmodus") }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { midiOut.launch("$safeName.mid") }) { Text("Export MIDI") }
                OutlinedButton(onClick = { xmlOut.launch("$safeName.musicxml") }) { Text("Export MusicXML") }
                OutlinedButton(onClick = { pdfOut.launch("$safeName.pdf") }) { Text("Export PDF") }
            }
            Text("${song.composer} · ${song.key} · ${song.timeSig} · ♩=${song.bpm}",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
            val tap: (Int) -> Unit = { m -> scope.launch(Dispatchers.Default) {
                ToneSynth.play(ToneSynth.render(listOf(NoteEvent(m, 0.0, 1.0, Hand.RIGHT)), 120)) } }
            when (settings.displayMode) {
                DisplayMode.SHEET -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    SheetView(song, scale)
                    SongImagesBlock(song.id, imgRefresh) { imgRefresh++ }
                }
                DisplayMode.KEYS -> PianoKeyboard(Modifier.fillMaxWidth().weight(1f).padding(8.dp), onKey = tap)
                DisplayMode.COMBINED -> {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    SheetView(song, scale)
                    SongImagesBlock(song.id, imgRefresh) { imgRefresh++ }
                }
                    PianoKeyboard(Modifier.fillMaxWidth().height(140.dp).padding(8.dp), onKey = tap)
                }
            }
        }
    }
}

/** Eigene Bilder zum Lied (Liedtext, Noten, Akkorde als Foto/Screenshot) – unter dem Notenblatt. */
@Composable
private fun SongImagesBlock(songId: String, refresh: Int, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val files = remember(songId, refresh) { SongImages.list(ctx, songId) }
    if (files.isEmpty()) return
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Meine Bilder (Text & Noten)", style = MaterialTheme.typography.titleSmall)
        for (f in files) {
            key(f.name) {
                val bmp by produceState<ImageBitmap?>(null, f) { value = withContext(Dispatchers.IO) { SongImages.decode(f, 1800)?.asImageBitmap() } }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val b = bmp
                    if (b != null) Image(b, contentDescription = "Gespeichertes Bild", modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                    TextButton(onClick = { f.delete(); onChanged() }) { Text("Bild löschen") }
                }
            }
        }
    }
}
